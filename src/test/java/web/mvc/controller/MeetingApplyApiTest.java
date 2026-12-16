package web.mvc.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import web.mvc.domain.Member;
import web.mvc.repository.MemberRepository;
import web.mvc.service.EmailSender;
import web.mvc.service.MeetingAdminService;
import web.mvc.support.MeetingFixtures;
import web.mvc.support.TestMembers;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U5-2: 미팅 신청 조건·성별 정원·한 주에 하나·즉시 매칭·진행 단계·매칭 결과·인원 표시·만료·차단·메일·생년월일
@SpringBootTest
@AutoConfigureMockMvc
class MeetingApplyApiTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime WED = LocalDateTime.of(2026, 12, 16, 10, 0);
    private static final LocalDateTime FRI = LocalDateTime.of(2026, 12, 25, 18, 0);

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private MeetingFixtures fx;
    @Autowired private MeetingAdminService meetingAdminService;
    @Autowired private MemberRepository memberRepository;
    @Autowired private JdbcTemplate jdbcTemplate;
    @MockBean private EmailSender emailSender;
    @MockBean private Clock clock;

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

    private ResultActions apply(Member m, Long meetingId) throws Exception {
        return mockMvc.perform(post("/meetings/" + meetingId + "/applications").header("Authorization", testMembers.bearer(m)));
    }

    private JsonNode read(ResultActions r) throws Exception {
        return objectMapper.readTree(r.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private Long dept2() {
        return fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI, null);
    }

    @Test
    void 신청_조건_학교_나이_성별_사진_학과_모임_상태() throws Exception {
        Long id = dept2();
        Member ok = fx.applicant("신구대학교", "MALE", "컴소과");

        Member noBirth = fx.applicant("신구대학교", "MALE", "컴소과");
        noBirth.setBirthDate(null);
        memberRepository.save(noBirth);
        apply(noBirth, id).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("생년월일을 먼저 입력해 주세요."));

        Member young = fx.applicant("신구대학교", "MALE", "컴소과");
        young.setBirthDate(LocalDate.of(2008, 1, 1));                       // 만 18세
        memberRepository.save(young);
        apply(young, id).andExpect(status().isForbidden());

        Member noDept = fx.applicant("신구대학교", "MALE", null);
        apply(noDept, id).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("과팅은 학과를 먼저 입력해 주세요."));

        Member noPhoto = fx.applicant("신구대학교", "FEMALE", "경영과");
        jdbcTemplate.update("DELETE FROM member_photo WHERE member_no = ?", noPhoto.getMemberNo());
        apply(noPhoto, id).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("대표 사진을 먼저 올려 주세요."));

        Member other = fx.applicant("서울대학교", "MALE", "컴퓨터공학부");
        apply(other, id).andExpect(status().isForbidden());

        Member unverified = testMembers.createUnverified();
        apply(unverified, id).andExpect(status().isForbidden());

        // 모집 중이 아닌 모임(초안)
        var dto = new web.mvc.dto.meeting.MeetingReqDto();
        dto.setKind("DEPT"); dto.setTeamSize(3); dto.setSchoolIds(List.of(fx.schoolId("신구대학교"))); dto.setMeetAt(FRI);
        Long draft = meetingAdminService.create(null, dto).getMeetingId();
        apply(ok, draft).andExpect(status().isConflict());

        apply(ok, id).andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("WAITING"))
                .andExpect(jsonPath("$.classNotice").value("NO_TIMETABLE"));                 // 시간표 없으면 안내 한 줄
    }

    @Test
    void 성별_정원은_짝_없는_대기만_세고_차면_그_성별만_마감() throws Exception {
        Long id = fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI, 2);
        apply(fx.applicant("신구대학교", "MALE", "컴소과"), id).andExpect(status().isCreated());
        apply(fx.applicant("신구대학교", "MALE", "기계과"), id).andExpect(status().isCreated());
        Member third = fx.applicant("신구대학교", "MALE", "전기과");
        apply(third, id).andExpect(status().isConflict());
        apply(fx.applicant("신구대학교", "FEMALE", "경영과"), id).andExpect(status().isCreated());     // 여성은 아직 열림
        mockMvc.perform(get("/meetings/" + id + "/stats").header("Authorization", testMembers.bearer(third)))
                .andExpect(jsonPath("$.myGenderClosed").value(true));
    }

    @Test
    void 한_주에_하나만_취소하면_다시_신청() throws Exception {
        Long a = dept2();
        Long b = fx.openMeeting("DEPT", 3, List.of("신구대학교"), FRI.minusHours(1), null);
        Member m = fx.applicant("신구대학교", "MALE", "컴소과");
        Long appId = read(apply(m, a).andExpect(status().isCreated())).get("applicationId").asLong();
        apply(m, b).andExpect(status().isConflict());
        mockMvc.perform(delete("/meetings/applications/" + appId).header("Authorization", testMembers.bearer(m))).andExpect(status().isNoContent());
        mockMvc.perform(delete("/meetings/applications/" + appId).header("Authorization", testMembers.bearer(m))).andExpect(status().isConflict());
        apply(m, b).andExpect(status().isCreated());
        // 남의 신청은 못 지움
        Member x = fx.applicant("신구대학교", "MALE", "컴소과");
        mockMvc.perform(delete("/meetings/applications/" + appId).header("Authorization", testMembers.bearer(x))).andExpect(status().isNotFound());
    }

    @Test
    void 과_대_과가_모이면_바로_매칭_진행_단계_매칭_결과는_참가자만_메일은_상대_정보_없이() throws Exception {
        Long id = dept2();
        Member m1 = fx.applicant("신구대학교", "MALE", "컴소과");
        Member f1 = fx.applicant("신구대학교", "FEMALE", "경영과");
        Member m2 = fx.applicant("신구대학교", "MALE", "컴소과");
        Member f2 = fx.applicant("신구대학교", "FEMALE", "경영과");
        apply(m1, id); apply(f1, id); apply(m2, id);
        mockMvc.perform(get("/meetings/my").header("Authorization", testMembers.bearer(m1)))
                .andExpect(jsonPath("$[0].status").value("WAITING")).andExpect(jsonPath("$[0].step").value(2));

        JsonNode res = read(apply(f2, id).andExpect(status().isCreated()));
        assertThat(res.get("status").asText()).isEqualTo("MATCHED");
        long matchId = res.get("matchId").asLong();

        mockMvc.perform(get("/meetings/my").header("Authorization", testMembers.bearer(m1)))
                .andExpect(jsonPath("$[0].status").value("MATCHED")).andExpect(jsonPath("$[0].step").value(3))
                .andExpect(jsonPath("$[0].leader").value(true))                                     // 가장 먼저 신청
                .andExpect(jsonPath("$[0].linkDeadline").value("2026-12-16T22:00:00"));              // 매칭 + 12시간
        mockMvc.perform(get("/meetings/matches/" + matchId).header("Authorization", testMembers.bearer(f2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teamA.length()").value(2)).andExpect(jsonPath("$.teamB.length()").value(2))
                .andExpect(jsonPath("$.myTeam").value("B"))
                .andExpect(jsonPath("$.leaderMemberNo").value(m1.getMemberNo()))
                .andExpect(jsonPath("$.teamA[0].department").value("컴소과"))
                .andExpect(jsonPath("$.teamA[0].profile.email").doesNotExist());
        Member outsider = fx.applicant("신구대학교", "MALE", "컴소과");
        mockMvc.perform(get("/meetings/matches/" + matchId).header("Authorization", testMembers.bearer(outsider))).andExpect(status().isForbidden());
        mockMvc.perform(get("/meetings/matches/" + matchId).header("Authorization", testMembers.bearer("ROLE_ADMIN"))).andExpect(status().isForbidden());
        // 매칭 뒤에는 짝 전 취소 불가
        long m1App = read(mockMvc.perform(get("/meetings/my").header("Authorization", testMembers.bearer(m1)))).get(0).get("applicationId").asLong();
        mockMvc.perform(delete("/meetings/applications/" + m1App).header("Authorization", testMembers.bearer(m1))).andExpect(status().isConflict());

        // 메일: 4명, 대표에게만 링크 마감 안내, 상대 이름·학과 없음
        verify(emailSender, timeout(3000)).send(eq(m1.getEmail()), anyString(), argThat(t -> t.contains("대표") && t.contains("12월 16일")), anyString());
        verify(emailSender, timeout(3000)).send(eq(f2.getEmail()), anyString(), argThat(t -> !t.contains("대표예요") && !t.contains(m1.getName()) && !t.contains("컴소과")), anyString());
        verify(emailSender, never()).send(eq(outsider.getEmail()), anyString(), anyString(), anyString());
    }

    @Test
    void 신청_인원은_3명_이상인_과만_이름_우리_과도_3명_미만이면_숨김_성별_숫자_없음() throws Exception {
        Long id = fx.openMeeting("DEPT", 4, List.of("신구대학교"), FRI, null);
        Member me = fx.applicant("신구대학교", "MALE", "컴소과");
        apply(me, id);
        apply(fx.applicant("신구대학교", "MALE", "컴소과"), id);
        for (int i = 0; i < 3; i++) apply(fx.applicant("신구대학교", "MALE", "경영과"), id);
        apply(fx.applicant("신구대학교", "FEMALE", "간호과"), id);
        apply(fx.applicant("신구대학교", "FEMALE", "디자인과"), id);
        String body = mockMvc.perform(get("/meetings/" + id + "/stats").header("Authorization", testMembers.bearer(me)))
                .andExpect(jsonPath("$.total").value(7))
                .andExpect(jsonPath("$.myGroup").value("컴소과"))
                .andExpect(jsonPath("$.myGroupCount").doesNotExist())
                .andExpect(jsonPath("$.myGroupUnder3").value(true))
                .andExpect(jsonPath("$.groups.length()").value(1))
                .andExpect(jsonPath("$.groups[0].label").value("경영과"))
                .andExpect(jsonPath("$.groups[0].count").value(3))
                .andExpect(jsonPath("$.otherCount").value(2))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(body).doesNotContain("MALE").doesNotContain("간호과").doesNotContain("디자인과");
        mockMvc.perform(get("/meetings/" + id + "/stats").header("Authorization", testMembers.bearer(fx.applicant("서울대학교", "MALE", "x"))))
                .andExpect(status().isForbidden());

        // 관리자 숫자 화면: 숫자만 (개인 목록 없음)
        mockMvc.perform(get("/admin/meetings/" + id + "/stats").header("Authorization", testMembers.bearer("ROLE_ADMIN")))
                .andExpect(jsonPath("$.waitingMale").value(5)).andExpect(jsonPath("$.waitingFemale").value(2))
                .andExpect(jsonPath("$.applications.WAITING").value(7))
                .andExpect(jsonPath("$.waitingGroups[?(@.label == '컴소과')].count").value(2));
    }

    @Test
    void 마감까지_짝이_없으면_만료_진행_단계_대신_이유() throws Exception {
        Long id = dept2();
        Member m = fx.applicant("신구대학교", "MALE", "컴소과");
        apply(m, id);
        at(LocalDateTime.of(2026, 12, 23, 18, 0));                                              // 마감 = 이틀 전
        assertThat(meetingAdminService.updateStatuses()).containsExactly(1, 0, 0, 1);
        assertThat(meetingAdminService.updateStatuses()).containsExactly(0, 0, 0, 0);
        mockMvc.perform(get("/meetings/my").header("Authorization", testMembers.bearer(m)))
                .andExpect(jsonPath("$[0].status").value("EXPIRED")).andExpect(jsonPath("$[0].cancelReason").value("NO_MATCH"))
                .andExpect(jsonPath("$[0].step").value(0));
    }

    @Test
    void 관리자가_모집_중_모임을_취소하면_대기_신청도_취소_매칭이_있으면_못_취소() throws Exception {
        Long id = dept2();
        Member m = fx.applicant("신구대학교", "MALE", "컴소과");
        apply(m, id);
        String admin = testMembers.bearer("ROLE_ADMIN");
        mockMvc.perform(post("/admin/meetings/" + id + "/cancel").header("Authorization", admin)).andExpect(status().isOk());
        mockMvc.perform(get("/meetings/my").header("Authorization", testMembers.bearer(m)))
                .andExpect(jsonPath("$[0].status").value("CANCELED")).andExpect(jsonPath("$[0].cancelReason").value("MEETING_CANCELED"));

        Long id2 = dept2();
        for (String[] s : new String[][]{{"MALE", "컴소과"}, {"MALE", "컴소과"}, {"FEMALE", "경영과"}, {"FEMALE", "경영과"}}) apply(fx.applicant("신구대학교", s[0], s[1]), id2);
        mockMvc.perform(post("/admin/meetings/" + id2 + "/cancel").header("Authorization", admin)).andExpect(status().isConflict());
    }

    @Test
    void 차단한_사람과는_같은_매칭에_안_묶이고_다음_사람과() throws Exception {
        Long id = dept2();
        Member m1 = fx.applicant("신구대학교", "MALE", "컴소과");
        Member m2 = fx.applicant("신구대학교", "MALE", "컴소과");
        Member f1 = fx.applicant("신구대학교", "FEMALE", "경영과");
        Member f2 = fx.applicant("신구대학교", "FEMALE", "경영과");
        Member f3 = fx.applicant("신구대학교", "FEMALE", "경영과");
        mockMvc.perform(post("/blocks").header("Authorization", testMembers.bearer(f1)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberNo\":" + m2.getMemberNo() + "}")).andExpect(status().isNoContent());
        mockMvc.perform(get("/blocks").header("Authorization", testMembers.bearer(f1))).andExpect(jsonPath("$[0].memberNo").value(m2.getMemberNo()));
        apply(m1, id); apply(m2, id); apply(f1, id);
        JsonNode r = read(apply(f2, id));
        assertThat(r.get("status").asText()).isEqualTo("WAITING");                               // f1은 m2를 차단 → 아직 안 됨
        JsonNode r3 = read(apply(f3, id));
        assertThat(r3.get("status").asText()).isEqualTo("MATCHED");                              // f2·f3과 매칭
        mockMvc.perform(get("/meetings/my").header("Authorization", testMembers.bearer(f1))).andExpect(jsonPath("$[0].status").value("WAITING"));
        mockMvc.perform(delete("/blocks/" + m2.getMemberNo()).header("Authorization", testMembers.bearer(f1))).andExpect(status().isNoContent());
        mockMvc.perform(get("/blocks").header("Authorization", testMembers.bearer(f1))).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(post("/blocks").header("Authorization", testMembers.bearer(f1)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberNo\":" + f1.getMemberNo() + "}")).andExpect(status().isBadRequest());
    }

    @Test
    void 학팅은_학교_대_학교() throws Exception {
        Long id = fx.openMeeting("SCHOOL", 2, List.of("신구대학교", "서울대학교"), FRI, null);
        apply(fx.applicant("신구대학교", "MALE", null), id).andExpect(status().isCreated());         // 학팅은 학과 없어도 됨
        apply(fx.applicant("신구대학교", "MALE", "경영과"), id);
        apply(fx.applicant("신구대학교", "FEMALE", "간호과"), id);
        JsonNode same = read(apply(fx.applicant("신구대학교", "FEMALE", "간호과"), id));
        assertThat(same.get("status").asText()).isEqualTo("WAITING");                            // 같은 학교끼리는 안 됨
        apply(fx.applicant("서울대학교", "FEMALE", "a"), id);
        JsonNode r = read(apply(fx.applicant("서울대학교", "FEMALE", "b"), id));
        assertThat(r.get("status").asText()).isEqualTo("MATCHED");
    }

    @Test
    void 생년월일은_한_번만_만_14세_미만이면_정지() throws Exception {
        Member m = fx.applicant("신구대학교", "MALE", "컴소과");
        m.setBirthDate(null);
        memberRepository.save(m);
        String token = testMembers.bearer(m);
        mockMvc.perform(put("/members/my/birth-date").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"birthDate\":\"2001-03-04\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.birthDate").value("2001-03-04"));
        mockMvc.perform(put("/members/my/birth-date").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"birthDate\":\"2001-03-04\"}")).andExpect(status().isBadRequest());

        Member kid = fx.applicant("신구대학교", "MALE", "컴소과");
        kid.setBirthDate(null);
        memberRepository.save(kid);
        mockMvc.perform(put("/members/my/birth-date").header("Authorization", testMembers.bearer(kid)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"birthDate\":\"2014-01-01\"}")).andExpect(status().isForbidden());
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM member WHERE member_no = ?", String.class, kid.getMemberNo())).isEqualTo("SUSPENDED");
    }

    // ── 관리자 볼 학교 (2026-12-16) ──
    private long schoolIdOf(String name) {
        return jdbcTemplate.queryForObject("SELECT school_id FROM school WHERE school_name = ?", Long.class, name);
    }

    @Test
    void 관리자는_schoolId로_그_학교_모집_중_모임을_보기만_신청은_403_회원은_schoolId를_보내도_본인_학교() throws Exception {
        Long mine = dept2();                                                                     // 신구대학교
        Long other = fx.openMeeting("DEPT", 3, List.of("서울대학교"), FRI, null);
        Member admin = testMembers.create("ROLE_ADMIN");
        String adminBearer = testMembers.bearer(admin);
        mockMvc.perform(get("/meetings").param("kind", "DEPT").param("schoolId", String.valueOf(schoolIdOf("서울대학교"))).header("Authorization", adminBearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meetings.length()").value(1))
                .andExpect(jsonPath("$.meetings[0].meetingId").value(other))
                .andExpect(jsonPath("$.meetings[0].classAtMeeting").doesNotExist())
                .andExpect(jsonPath("$.restriction").doesNotExist());
        mockMvc.perform(get("/meetings").param("kind", "DEPT").header("Authorization", adminBearer))     // 안 고르면 빈 목록 (전과 같음)
                .andExpect(jsonPath("$.meetings.length()").value(0));
        mockMvc.perform(get("/meetings").param("kind", "DEPT").param("schoolId", "99999999").header("Authorization", adminBearer))   // 없는 학교 = 안 고름
                .andExpect(status().isOk()).andExpect(jsonPath("$.meetings.length()").value(0));
        mockMvc.perform(post("/meetings/" + other + "/applications").header("Authorization", adminBearer)).andExpect(status().isForbidden());

        Member student = fx.applicant("신구대학교", "MALE", "컴소과");
        mockMvc.perform(get("/meetings").param("kind", "DEPT").param("schoolId", String.valueOf(schoolIdOf("서울대학교"))).header("Authorization", testMembers.bearer(student)))
                .andExpect(jsonPath("$.meetings.length()").value(1))
                .andExpect(jsonPath("$.meetings[0].meetingId").value(mine));
    }

    @Test
    void 관리자_모임_인원은_내_그룹_없이_작은_그룹은_합친_숫자만() throws Exception {
        Long id = dept2();
        for (int i = 0; i < 3; i++) apply(fx.applicant("신구대학교", "MALE", "컴소과"), id);
        apply(fx.applicant("신구대학교", "FEMALE", "간호과"), id);
        String body = mockMvc.perform(get("/meetings/" + id + "/stats").header("Authorization", testMembers.bearer("ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myGroup").doesNotExist())
                .andExpect(jsonPath("$.myGenderClosed").value(false))
                .andExpect(jsonPath("$.groups[0].label").value("컴소과"))
                .andExpect(jsonPath("$.otherCount").value(1))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(body).doesNotContain("간호과").doesNotContain("MALE");
    }
}
