package web.mvc.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import web.mvc.domain.Member;
import web.mvc.place.google.GoogleMeetingPlacesClient;
import web.mvc.service.EmailSender;
import web.mvc.service.MeetingMatchService;
import web.mvc.support.MeetingFixtures;
import web.mvc.support.TestMembers;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U5-4: 매칭 후 취소(24시간 경계·경고·풀 복귀·그 주 재신청 불가), 노쇼 신고(2명 확정·중복·범위·시간), 경고 제한(90일·30일·관리자 취소), 관리자 열람 기록, 동시 신고
@SpringBootTest
@AutoConfigureMockMvc
class MeetingWarningApiTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime WED = LocalDateTime.of(2026, 12, 16, 10, 0);
    private static final LocalDateTime FRI_NEXT = LocalDateTime.of(2026, 12, 25, 18, 0);   // 모집 마감 12/23 18:00

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private MeetingFixtures fx;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private MeetingMatchService matchService;

    @MockBean private EmailSender emailSender;
    @MockBean private Clock clock;
    @MockBean private GoogleMeetingPlacesClient google;

    private final AtomicReference<Instant> now = new AtomicReference<>();

    @BeforeEach
    void setUp() {
        given(clock.getZone()).willReturn(ZONE);
        given(clock.instant()).willAnswer(inv -> now.get());
        at(WED);
        fx.cleanUp();
    }

    @AfterEach
    void cleanUp() {
        fx.cleanUp();
    }

    private void at(LocalDateTime t) {
        now.set(t.atZone(ZONE).toInstant());
    }

    private String bearer(Member m) {
        return testMembers.bearer(m);
    }

    private JsonNode read(ResultActions r) throws Exception {
        return objectMapper.readTree(r.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    // 2:2 매칭 하나: [대표(남, 가장 먼저), 남, 여, 여]
    private List<Member> matched(Long meetingId) throws Exception {
        List<Member> people = new ArrayList<>();
        for (String[] s : new String[][]{{"MALE", "컴소과"}, {"MALE", "컴소과"}, {"FEMALE", "경영과"}, {"FEMALE", "경영과"}}) {
            Member m = fx.applicant("신구대학교", s[0], s[1]);
            mockMvc.perform(post("/meetings/" + meetingId + "/applications").header("Authorization", bearer(m))).andExpect(status().isCreated());
            people.add(m);
        }
        return people;
    }

    private long matchId(Member m) throws Exception {
        return read(mockMvc.perform(get("/meetings/my").header("Authorization", bearer(m)))).get(0).get("matchId").asLong();
    }

    private void confirm(Member leader, long matchId) throws Exception {
        mockMvc.perform(put("/meetings/matches/" + matchId + "/open-chat").header("Authorization", bearer(leader))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of("openChatUrl", "https://open.kakao.com/o/test01"))))
                .andExpect(status().isNoContent());
    }

    private ResultActions leave(Member m, long matchId) throws Exception {
        return mockMvc.perform(post("/meetings/matches/" + matchId + "/leave").header("Authorization", bearer(m)));
    }

    private ResultActions report(Member reporter, long matchId, Member target) throws Exception {
        return mockMvc.perform(post("/meetings/matches/" + matchId + "/noshow").header("Authorization", bearer(reporter))
                .contentType(MediaType.APPLICATION_JSON).content("{\"targetMemberNo\":" + target.getMemberNo() + "}"));
    }

    private List<Map<String, Object>> warnings(Member m) {
        return jdbcTemplate.queryForList("SELECT reason, `count`, canceled_date FROM meeting_warning WHERE member_no = ?", m.getMemberNo());
    }

    private String appStatus(Member m) {
        return jdbcTemplate.queryForObject("SELECT CONCAT(status, ':', COALESCE(cancel_reason, '')) FROM meeting_application WHERE member_no = ? ORDER BY meeting_application_id DESC LIMIT 1",
                String.class, m.getMemberNo());
    }

    // ── 1. 매칭 후 취소 ──

    @Test
    void 미팅_24시간_전_취소는_경고_없음_남은_사람은_풀로_취소한_사람은_그_주_재신청_불가() throws Exception {
        Long meetingId = fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI_NEXT, null);
        List<Member> p = matched(meetingId);
        long id = matchId(p.get(1));
        at(LocalDateTime.of(2026, 12, 22, 10, 0));                                        // 미팅 3일 전, 모집 마감 전 → 경고 없음 + 남은 사람 풀로
        mockMvc.perform(get("/meetings/matches/" + id).header("Authorization", bearer(p.get(1))))
                .andExpect(jsonPath("$.canLeave").value(true)).andExpect(jsonPath("$.lateCancel").value(false));
        leave(p.get(1), id).andExpect(status().isOk()).andExpect(jsonPath("$.warned").value(false));

        assertThat(jdbcTemplate.queryForObject("SELECT CONCAT(status, ':', cancel_reason) FROM meeting_match WHERE meeting_match_id = ?", String.class, id))
                .isEqualTo("CANCELED:MEMBER_LEFT");
        assertThat(warnings(p.get(1))).isEmpty();
        assertThat(appStatus(p.get(1))).isEqualTo("CANCELED:MATCH_LEFT");
        for (Member other : List.of(p.get(0), p.get(2), p.get(3))) assertThat(appStatus(other)).isEqualTo("WAITING:");
        leave(p.get(1), id).andExpect(status().isConflict());                               // 한 번만
        mockMvc.perform(post("/meetings/" + meetingId + "/applications").header("Authorization", bearer(p.get(1))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("이번 주에는 다시 신청할 수 없어요")));

        // 남은 사람 메일에 취소한 사람 정보 없음
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(emailSender, timeout(3000).atLeast(3)).send(anyString(), eq("[UNIV3] 미팅 매칭이 취소됐어요"), text.capture(), anyString());
        assertThat(text.getAllValues()).allSatisfy(t -> assertThat(t).doesNotContain(p.get(1).getName()).contains("참가자 한 명이"));
    }

    @Test
    void 미팅_24시간_안_취소는_경고_1회_남은_사람은_신청_취소() throws Exception {
        List<Member> p = matched(fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI_NEXT, null));
        long id = matchId(p.get(2));
        at(FRI_NEXT.minusHours(24).plusMinutes(1));
        mockMvc.perform(get("/meetings/matches/" + id).header("Authorization", bearer(p.get(2)))).andExpect(jsonPath("$.lateCancel").value(true));
        leave(p.get(2), id).andExpect(jsonPath("$.warned").value(true));
        assertThat(warnings(p.get(2))).singleElement().satisfies(w -> {
            assertThat(w.get("reason")).isEqualTo("LATE_CANCEL");
            assertThat(((Number) w.get("count")).intValue()).isEqualTo(1);
        });
        for (Member other : List.of(p.get(0), p.get(1), p.get(3))) assertThat(appStatus(other)).isEqualTo("CANCELED:MATCH_CANCELED");
        verify(emailSender, timeout(3000)).send(eq(p.get(2).getEmail()), eq("[UNIV3] 미팅 경고가 쌓였어요"), anyString(), anyString());
    }

    @Test
    void 미팅_시각이_지나면_취소_불가_다른_매칭_사람은_취소_불가() throws Exception {
        List<Member> p = matched(fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI_NEXT, null));
        long id = matchId(p.get(0));
        leave(fx.applicant("신구대학교", "MALE", "x"), id).andExpect(status().isForbidden());
        at(FRI_NEXT);
        leave(p.get(0), id).andExpect(status().isConflict());
    }

    // ── 2. 노쇼 신고 ──

    @Test
    void 노쇼는_서로_다른_2명이면_확정_경고_2회_같은_사람_중복은_1명() throws Exception {
        List<Member> p = matched(fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI_NEXT, null));
        long id = matchId(p.get(0));
        confirm(p.get(0), id);
        Member target = p.get(3);

        report(p.get(0), id, target).andExpect(status().isConflict());                    // 미팅 전
        at(FRI_NEXT.plusHours(1));
        mockMvc.perform(get("/meetings/matches/" + id).header("Authorization", bearer(p.get(0)))).andExpect(jsonPath("$.reportOpen").value(true));
        report(p.get(0), id, target).andExpect(status().isNoContent());
        report(p.get(0), id, target).andExpect(status().isNoContent());                   // 같은 사람 두 번 = 1명
        assertThat(warnings(target)).isEmpty();
        mockMvc.perform(get("/meetings/matches/" + id).header("Authorization", bearer(p.get(0))))
                .andExpect(jsonPath("$.myReports[0]").value(target.getMemberNo()));
        mockMvc.perform(get("/meetings/matches/" + id).header("Authorization", bearer(target)))
                .andExpect(jsonPath("$.myReports.length()").value(0));                      // 대상은 누가 신고했는지 모름

        report(p.get(2), id, target).andExpect(status().isNoContent());                   // 같은 팀 사람도 신고 가능, 서로 다른 2명 → 확정
        assertThat(warnings(target)).singleElement().satisfies(w -> {
            assertThat(w.get("reason")).isEqualTo("NO_SHOW");
            assertThat(((Number) w.get("count")).intValue()).isEqualTo(2);
        });
        report(p.get(1), id, target).andExpect(status().isNoContent());                   // 3번째 신고자: 경고는 그대로 한 줄
        assertThat(warnings(target)).hasSize(1);
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(emailSender, timeout(3000)).send(eq(target.getEmail()), eq("[UNIV3] 미팅 경고가 쌓였어요"), text.capture(), anyString());
        assertThat(text.getValue()).contains("경고 2회", "최근 90일 경고: 2회").doesNotContain(p.get(0).getName(), p.get(2).getName());
    }

    @Test
    void 노쇼_신고는_본인_다른_매칭_사람_24시간_뒤_거부_확정_안_된_신고는_기록만() throws Exception {
        Long meetingId = fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI_NEXT, null);
        List<Member> p = matched(meetingId);
        long id = matchId(p.get(0));
        confirm(p.get(0), id);
        List<Member> other = matched(meetingId);
        long otherId = matchId(other.get(0));
        confirm(other.get(0), otherId);

        at(FRI_NEXT.plusHours(23).plusMinutes(59));
        report(p.get(0), id, p.get(0)).andExpect(status().isBadRequest());               // 본인
        report(p.get(0), id, other.get(3)).andExpect(status().isForbidden());            // 다른 매칭 사람
        report(other.get(0), id, p.get(3)).andExpect(status().isForbidden());            // 다른 매칭 사람이 이 매칭에 신고
        report(p.get(0), id, p.get(3)).andExpect(status().isNoContent());                // 1명만 → 확정 안 됨

        at(FRI_NEXT.plusHours(24));                                                       // 24시간이 지나면 신고 마감
        report(p.get(1), id, p.get(3)).andExpect(status().isConflict());
        mockMvc.perform(get("/meetings/matches/" + id).header("Authorization", bearer(p.get(1)))).andExpect(jsonPath("$.reportOpen").value(false));
        assertThat(warnings(p.get(3))).isEmpty();                                         // 효력 없음
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM meeting_noshow_report WHERE meeting_match_id = ?", Integer.class, id)).isEqualTo(1);   // 기록은 남음
    }

    // 동시성: 두 신고자가 동시에 같은 대상을 신고해도 경고는 한 줄
    @RepeatedTest(3)
    void 두_신고자가_동시에_신고해도_경고는_한_번() throws Exception {
        List<Member> p = matched(fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI_NEXT, null));
        long id = matchId(p.get(0));
        confirm(p.get(0), id);
        at(FRI_NEXT.plusHours(2));
        Member target = p.get(3);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<?>> fs = new ArrayList<>();
            for (Member reporter : List.of(p.get(0), p.get(1))) {
                fs.add(pool.submit(() -> {
                    start.await();
                    matchService.reportNoShow(reporter.getMemberNo(), id, target.getMemberNo());
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> f : fs) f.get(10, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(DISTINCT reporter_member_no) FROM meeting_noshow_report WHERE meeting_match_id = ?", Integer.class, id)).isEqualTo(2);
        assertThat(warnings(target)).hasSize(1);
    }

    // ── 3. 경고 제한 ──

    private void warning(Member m, String reason, int count, LocalDateTime at) {
        jdbcTemplate.update("INSERT INTO meeting_warning (member_no, reason, `count`, meeting_match_id, reg_date) VALUES (?, ?, ?, NULL, ?)",
                m.getMemberNo(), reason, count, at);
    }

    @Test
    void 경고_90일이_지나면_셈에서_빠지고_3회면_30일_제한_관리자가_취소하면_풀림() throws Exception {
        Long meetingId = fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI_NEXT, null);
        Member m = fx.applicant("신구대학교", "MALE", "컴소과");
        warning(m, "LINK_MISSED", 1, WED.minusDays(100));                                // 90일 지남 → 셈에서 빠짐
        warning(m, "LATE_CANCEL", 1, WED.minusDays(10));
        warning(m, "LINK_MISSED", 1, WED.minusDays(5));
        mockMvc.perform(get("/meetings").header("Authorization", bearer(m)))
                .andExpect(jsonPath("$.restriction.restrictedUntil").doesNotExist())
                .andExpect(jsonPath("$.restriction.total").value(2))
                .andExpect(jsonPath("$.restriction.warnings.length()").value(2));

        warning(m, "LATE_CANCEL", 1, WED.minusDays(1));                                  // 3회째 → 그 시각부터 30일
        mockMvc.perform(get("/meetings").header("Authorization", bearer(m)))
                .andExpect(jsonPath("$.restriction.restrictedUntil").value("2027-01-14T10:00:00"))
                .andExpect(jsonPath("$.restriction.total").value(3))
                .andExpect(jsonPath("$.restriction.warnings[0].reason").value("LATE_CANCEL"));
        mockMvc.perform(post("/meetings/" + meetingId + "/applications").header("Authorization", bearer(m)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("1월 14일")));

        // 관리자가 잘못된 경고를 취소하면 바로 풀림
        String admin = testMembers.bearer("ROLE_ADMIN");
        JsonNode list = read(mockMvc.perform(get("/admin/meeting-warnings").param("memberNo", String.valueOf(m.getMemberNo())).header("Authorization", admin)));
        assertThat(list).hasSize(4);
        assertThat(list.get(0).get("restrictedUntil").asText()).isEqualTo("2027-01-14T10:00:00");
        long latest = list.get(0).get("warningId").asLong();
        mockMvc.perform(post("/admin/meeting-warnings/" + latest + "/cancel").header("Authorization", testMembers.bearer("ROLE_USER"))).andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/meeting-warnings/" + latest + "/cancel").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.canceledDate").isNotEmpty()).andExpect(jsonPath("$.restrictedUntil").doesNotExist());
        mockMvc.perform(post("/admin/meeting-warnings/" + latest + "/cancel").header("Authorization", admin)).andExpect(status().isConflict());
        mockMvc.perform(post("/meetings/" + meetingId + "/applications").header("Authorization", bearer(m))).andExpect(status().isCreated());
    }

    @Test
    void 제한은_30일이_지나면_끝나고_노쇼_2회와_1회도_3회로_셈() throws Exception {
        Member m = fx.applicant("신구대학교", "FEMALE", "경영과");
        warning(m, "NO_SHOW", 2, WED.minusDays(40));
        warning(m, "LINK_MISSED", 1, WED.minusDays(31));                                 // 3회째 = 31일 전 → 제한은 어제 끝남
        mockMvc.perform(get("/meetings").header("Authorization", bearer(m))).andExpect(jsonPath("$.restriction.restrictedUntil").doesNotExist());
        warning(m, "LATE_CANCEL", 1, WED.minusDays(2));                                  // 다시 3 이상 → 새 제한
        mockMvc.perform(get("/meetings").header("Authorization", bearer(m))).andExpect(jsonPath("$.restriction.restrictedUntil").value("2027-01-13T10:00:00"));
    }

    // ── 4. 관리자: 숫자만, 신고 들어온 매칭만 열람 + 기록 ──

    @Test
    void 관리자는_신고_들어온_매칭만_열어_보고_열람_기록이_남는다() throws Exception {
        Long meetingId = fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI_NEXT, null);
        List<Member> p = matched(meetingId);
        long id = matchId(p.get(0));
        confirm(p.get(0), id);
        List<Member> quiet = matched(meetingId);
        long quietId = matchId(quiet.get(0));
        at(FRI_NEXT.plusHours(1));
        report(p.get(0), id, p.get(3));
        report(p.get(1), id, p.get(3));

        String admin = testMembers.bearer("ROLE_ADMIN");
        mockMvc.perform(get("/admin/meeting-noshow").header("Authorization", admin))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].matchId").value(id)).andExpect(jsonPath("$[0].reporters").value(2))
                .andExpect(jsonPath("$[0].targets").value(1)).andExpect(jsonPath("$[0].confirmed").value(true))
                .andExpect(jsonPath("$[0].members").doesNotExist());
        mockMvc.perform(get("/admin/meeting-noshow/" + quietId).header("Authorization", admin)).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/meeting-noshow/" + id).header("Authorization", testMembers.bearer("ROLE_USER"))).andExpect(status().isForbidden());
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM meeting_match_access_log", Integer.class)).isZero();

        mockMvc.perform(get("/admin/meeting-noshow/" + id).header("Authorization", admin))
                .andExpect(jsonPath("$.members.length()").value(4)).andExpect(jsonPath("$.reports.length()").value(2))
                .andExpect(jsonPath("$.warnings[0].reason").value("NO_SHOW"))
                .andExpect(jsonPath("$.openChatUrl").doesNotExist()).andExpect(jsonPath("$.cafePlaceId").doesNotExist());
        mockMvc.perform(get("/admin/meeting-noshow/" + id).header("Authorization", admin));
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM meeting_match_access_log WHERE meeting_match_id = ?", Integer.class, id)).isEqualTo(2);
        mockMvc.perform(get("/admin/meeting-noshow/access-logs").header("Authorization", admin))
                .andExpect(jsonPath("$[0].matchId").value(id)).andExpect(jsonPath("$[0].adminMemberNo").isNotEmpty());
    }
}
