package web.mvc.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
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
import web.mvc.place.google.GoogleMeetingPlacesClient;
import web.mvc.place.google.GoogleMeetingPlacesClient.Attribution;
import web.mvc.place.google.GoogleMeetingPlacesClient.LatLng;
import web.mvc.place.google.GoogleMeetingPlacesClient.PlaceHit;
import web.mvc.place.google.GoogleMeetingPlacesClient.CafeCandidate;
import web.mvc.place.google.GoogleMeetingPlacesClient.PlaceInfo;
import web.mvc.place.google.GoogleMeetingPlacesClient.Photo;
import web.mvc.place.resolver.search.SearchAuthException;
import web.mvc.service.EmailSender;
import web.mvc.service.MeetingMatchService;
import web.mvc.service.impl.MeetingScheduler;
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
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U5-3: 대표 안내 확인, 오픈채팅 링크, 링크 마감 처리(취소·경고·풀 복귀), 카페(추천·검색·카드·사진, Google은 가짜), 학교 위치
@SpringBootTest
@AutoConfigureMockMvc
class MeetingLinkApiTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime WED = LocalDateTime.of(2026, 12, 16, 10, 0);
    private static final LocalDateTime FRI_NEXT = LocalDateTime.of(2026, 12, 25, 18, 0);   // 모집 마감 12/23 18:00
    private static final LocalDateTime FRI_THIS = LocalDateTime.of(2026, 12, 18, 18, 0);   // 모집 마감 12/16 18:00
    private static final String SCHOOL_PLACE = "ChIJschool-shingu-0001";
    private static final List<String> CAFES = List.of("ChIJcafe-aaaaaaaa01", "ChIJcafe-bbbbbbbb02", "ChIJcafe-cccccccc03");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private MeetingFixtures fx;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private MeetingScheduler scheduler;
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
        jdbcTemplate.update("DELETE FROM ai_daily_usage WHERE feature LIKE 'GOOGLE\\_%'");
        jdbcTemplate.update("DELETE FROM member_daily_usage WHERE feature LIKE 'GOOGLE\\_%'");
        given(google.location(SCHOOL_PLACE)).willReturn(Optional.of(new LatLng(37.45, 127.16)));
        given(google.nearbyCafes(any(), anyDouble(), anyInt())).willReturn(CAFES.stream().map(id -> new CafeCandidate(id, 4.5, 100, true)).toList());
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

    private void schoolPlace() {
        jdbcTemplate.update("UPDATE school SET google_place_id = ? WHERE school_name = '신구대학교'", SCHOOL_PLACE);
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

    private ResultActions link(Member m, long matchId, String url) throws Exception {
        return mockMvc.perform(put("/meetings/matches/" + matchId + "/open-chat").header("Authorization", bearer(m))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of("openChatUrl", url))));
    }

    @Test
    void 대표_안내_확인은_대표만_한_번_기록_대표_아닌_사람은_대표_이름() throws Exception {
        List<Member> p = matched(fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI_NEXT, null));
        long id = matchId(p.get(0));
        mockMvc.perform(get("/meetings/my").header("Authorization", bearer(p.get(0))))
                .andExpect(jsonPath("$[0].leader").value(true)).andExpect(jsonPath("$[0].leaderAcked").value(false));
        mockMvc.perform(post("/meetings/matches/" + id + "/leader-ack").header("Authorization", bearer(p.get(2)))).andExpect(status().isForbidden());
        mockMvc.perform(post("/meetings/matches/" + id + "/leader-ack").header("Authorization", bearer(p.get(0)))).andExpect(status().isNoContent());
        LocalDateTime first = jdbcTemplate.queryForObject("SELECT leader_ack_date FROM meeting_match_member WHERE meeting_match_id = ? AND member_no = ?",
                LocalDateTime.class, id, p.get(0).getMemberNo());
        assertThat(first).isEqualTo(WED);
        at(WED.plusHours(1));
        mockMvc.perform(post("/meetings/matches/" + id + "/leader-ack").header("Authorization", bearer(p.get(0)))).andExpect(status().isNoContent());
        assertThat(jdbcTemplate.queryForObject("SELECT leader_ack_date FROM meeting_match_member WHERE meeting_match_id = ? AND member_no = ?",
                LocalDateTime.class, id, p.get(0).getMemberNo())).isEqualTo(first);                       // 처음 시각 그대로
        mockMvc.perform(get("/meetings/my").header("Authorization", bearer(p.get(3))))
                .andExpect(jsonPath("$[0].leader").value(false)).andExpect(jsonPath("$[0].leaderAcked").value(true))
                .andExpect(jsonPath("$[0].leaderName").value(p.get(0).getName()));
    }

    @Test
    void 링크는_대표만_오픈채팅_주소만_올리면_확정_나머지에게_메일() throws Exception {
        List<Member> p = matched(fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI_NEXT, null));
        long id = matchId(p.get(0));
        link(p.get(1), id, "https://open.kakao.com/o/gAbC123").andExpect(status().isForbidden());
        link(p.get(0), id, "https://example.com/o/x").andExpect(status().isBadRequest());
        link(p.get(0), id, "http://open.kakao.com/o/gAbC123").andExpect(status().isBadRequest());
        link(p.get(0), id, "https://open.kakao.com/o/gAbC123").andExpect(status().isNoContent());
        mockMvc.perform(get("/meetings/matches/" + id).header("Authorization", bearer(p.get(3))))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.openChatUrl").value("https://open.kakao.com/o/gAbC123"));
        mockMvc.perform(get("/meetings/my").header("Authorization", bearer(p.get(3)))).andExpect(jsonPath("$[0].step").value(4));
        // 고치기는 메일 없이
        link(p.get(0), id, "https://open.kakao.com/o/gFixed9").andExpect(status().isNoContent());
        for (int i = 1; i < 4; i++) {
            verify(emailSender, timeout(3000).times(1)).send(eq(p.get(i).getEmail()), eq("[UNIV3] 오픈채팅 링크가 올라왔어요"),
                    argThat(t -> !t.contains(p.get(0).getName()) && !t.contains("컴소과") && !t.contains("open.kakao.com")), anyString());
        }
        verify(emailSender, never()).send(eq(p.get(0).getEmail()), eq("[UNIV3] 오픈채팅 링크가 올라왔어요"), anyString(), anyString());
    }

    @Test
    void 마감이_지나면_매칭_취소_대표는_경고_나머지는_풀로_한_번만() throws Exception {
        Long meetingId = fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI_NEXT, null);
        List<Member> p = matched(meetingId);
        long id = matchId(p.get(0));
        at(LocalDateTime.of(2026, 12, 16, 21, 59));
        scheduler.updateStatuses();
        assertThat(matchStatus(id)).isEqualTo("PENDING_LINK");                                               // 마감 22:00 전
        at(LocalDateTime.of(2026, 12, 16, 22, 0));
        scheduler.updateStatuses();
        assertThat(matchStatus(id)).isEqualTo("CANCELED");
        assertThat(matchService.expireLink(id)).isFalse();                                              // 한 번만
        link(p.get(0), id, "https://open.kakao.com/o/late1").andExpect(status().isConflict());

        mockMvc.perform(get("/meetings/my").header("Authorization", bearer(p.get(0))))
                .andExpect(jsonPath("$[0].status").value("CANCELED")).andExpect(jsonPath("$[0].cancelReason").value("LINK_MISSED"));
        for (int i = 1; i < 4; i++) {
            mockMvc.perform(get("/meetings/my").header("Authorization", bearer(p.get(i))))
                    .andExpect(jsonPath("$[0].status").value("WAITING")).andExpect(jsonPath("$[0].matchId").doesNotExist());
        }
        assertThat(jdbcTemplate.queryForList("SELECT member_no, reason, count FROM meeting_warning")).hasSize(1)
                .first().satisfies(w -> {
                    assertThat(((Number) w.get("member_no")).longValue()).isEqualTo(p.get(0).getMemberNo());
                    assertThat(w.get("reason")).isEqualTo("LINK_MISSED");
                });
        // 처음 신청 시각 그대로 (순서 유지)
        assertThat(jdbcTemplate.queryForObject("SELECT apply_date FROM meeting_application WHERE member_no = ?", LocalDateTime.class, p.get(1).getMemberNo()))
                .isEqualTo(WED);
        verify(emailSender, timeout(3000)).send(eq(p.get(0).getEmail()), eq("[UNIV3] 미팅 매칭이 취소됐어요"), argThat(t -> t.contains("경고 1회")), anyString());
        verify(emailSender, timeout(3000)).send(eq(p.get(2).getEmail()), eq("[UNIV3] 미팅 매칭이 취소됐어요"),
                argThat(t -> t.contains("다시 짝 찾는 중") && !t.contains(p.get(0).getName())), anyString());

        // 풀로 돌아간 사람 + 새 사람으로 다시 매칭 (이번 매칭 사람과는 같은 팀·상대 팀 모두 다시 안 묶임 → 여1 + 새 여3)
        Member m3 = fx.applicant("신구대학교", "MALE", "기계과");
        Member m4 = fx.applicant("신구대학교", "MALE", "기계과");
        Member f3 = fx.applicant("신구대학교", "FEMALE", "경영과");
        mockMvc.perform(post("/meetings/" + meetingId + "/applications").header("Authorization", bearer(m3)));
        mockMvc.perform(post("/meetings/" + meetingId + "/applications").header("Authorization", bearer(f3)));
        JsonNode r = read(mockMvc.perform(post("/meetings/" + meetingId + "/applications").header("Authorization", bearer(m4))));
        assertThat(r.get("status").asText()).isEqualTo("MATCHED");
        mockMvc.perform(get("/meetings/my").header("Authorization", bearer(p.get(2)))).andExpect(jsonPath("$[0].status").value("MATCHED"));
        mockMvc.perform(get("/meetings/my").header("Authorization", bearer(p.get(1)))).andExpect(jsonPath("$[0].status").value("WAITING"));
        mockMvc.perform(get("/meetings/my").header("Authorization", bearer(p.get(3)))).andExpect(jsonPath("$[0].status").value("WAITING"));
    }

    @Test
    void 모집_마감이_지난_뒤_링크_마감이면_나머지_신청도_취소() throws Exception {
        List<Member> p = matched(fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI_THIS, null));
        long id = matchId(p.get(0));
        at(LocalDateTime.of(2026, 12, 16, 22, 0));                                                    // 모집 마감 18:00 지남
        scheduler.updateStatuses();
        assertThat(matchStatus(id)).isEqualTo("CANCELED");
        mockMvc.perform(get("/meetings/my").header("Authorization", bearer(p.get(3))))
                .andExpect(jsonPath("$[0].status").value("CANCELED")).andExpect(jsonPath("$[0].cancelReason").value("MATCH_CANCELED"));
        verify(emailSender, timeout(3000)).send(eq(p.get(3).getEmail()), eq("[UNIV3] 미팅 매칭이 취소됐어요"), argThat(t -> t.contains("경고는 없어요")), anyString());
    }

    // 링크 등록과 마감 처리가 동시에 → 둘 중 하나만 (마감 직전이면 링크가, 마감 뒤면 취소가)
    @RepeatedTest(5)
    void 링크_등록과_마감_처리가_겹쳐도_하나만() throws Exception {
        List<Member> p = matched(fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI_NEXT, null));
        long id = matchId(p.get(0));
        at(LocalDateTime.of(2026, 12, 16, 22, 0));
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch go = new CountDownLatch(1);
        Future<Integer> post = pool.submit(() -> {
            go.await();
            return link(p.get(0), id, "https://open.kakao.com/o/race1").andReturn().getResponse().getStatus();
        });
        Future<Boolean> expire = pool.submit(() -> {
            go.await();
            return matchService.expireLink(id);
        });
        go.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();
        assertThat(expire.get()).isTrue();
        assertThat(post.get()).isEqualTo(409);
        assertThat(matchStatus(id)).isEqualTo("CANCELED");
        assertThat(jdbcTemplate.queryForObject("SELECT open_chat_url FROM meeting_match WHERE meeting_match_id = ?", String.class, id)).isNull();
        fx.cleanUp();
    }

    @Test
    void 추천_카페는_승인할_때_한_번_같은_학교_같은_주는_다시_조회_안_함_대표에게만() throws Exception {
        schoolPlace();
        Long a = fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI_NEXT, null);
        Long b = fx.openMeeting("DEPT", 3, List.of("신구대학교"), FRI_NEXT, null);
        verify(google, times(1)).nearbyCafes(any(), anyDouble(), anyInt());
        assertThat(jdbcTemplate.queryForList("SELECT google_place_id FROM meeting_cafe WHERE meeting_id = ? ORDER BY sort_order", String.class, b))
                .containsExactlyElementsOf(CAFES);
        String admin = testMembers.bearer("ROLE_ADMIN");
        mockMvc.perform(get("/admin/meetings/" + a + "/cafes").header("Authorization", admin)).andExpect(jsonPath("$.length()").value(3));
        mockMvc.perform(post("/admin/meetings/" + a + "/cafes").header("Authorization", admin)).andExpect(jsonPath("$.count").value(3));
        verify(google, times(2)).nearbyCafes(any(), anyDouble(), anyInt());                           // 다시 찾기는 새로 조회

        List<Member> p = matched(a);
        long id = matchId(p.get(0));
        mockMvc.perform(get("/meetings/matches/" + id).header("Authorization", bearer(p.get(0)))).andExpect(jsonPath("$.recommendedCafes.length()").value(3));
        mockMvc.perform(get("/meetings/matches/" + id).header("Authorization", bearer(p.get(2)))).andExpect(jsonPath("$.recommendedCafes.length()").value(0));
    }

    @Test
    void 학교_위치가_없거나_Google이_실패해도_승인은_되고_추천만_없음() throws Exception {
        Long a = fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI_NEXT, null);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM meeting_cafe WHERE meeting_id = ?", Integer.class, a)).isZero();
        mockMvc.perform(post("/admin/meetings/" + a + "/cafes").header("Authorization", testMembers.bearer("ROLE_ADMIN"))).andExpect(status().isConflict());
        schoolPlace();
        given(google.nearbyCafes(any(), anyDouble(), anyInt())).willThrow(new SearchAuthException("quota"));
        Long b = fx.openMeeting("DEPT", 3, List.of("신구대학교"), FRI_NEXT, null);
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM meeting WHERE meeting_id = ?", String.class, b)).isEqualTo("OPEN");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM meeting_cafe WHERE meeting_id = ?", Integer.class, b)).isZero();
    }

    @Test
    void 카페_카드_사진_고르기_검색() throws Exception {
        schoolPlace();
        List<Member> p = matched(fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI_NEXT, null));
        long id = matchId(p.get(0));
        String cafe = CAFES.get(1);
        given(google.info(cafe)).willReturn(Optional.of(new PlaceInfo(cafe, "카페 둘", "경기도 성남시 중원구", "https://maps.google.com/?cid=2")));
        given(google.photo(eq(cafe), anyInt())).willReturn(Optional.of(new Photo("https://lh3.googleusercontent.com/p/x", List.of(new Attribution("작성자", "https://maps.google.com/contrib/1")))));

        mockMvc.perform(get("/meetings/matches/" + id + "/cafes/" + cafe).header("Authorization", bearer(p.get(3))))
                .andExpect(jsonPath("$.name").value("카페 둘")).andExpect(jsonPath("$.available").value(true));
        mockMvc.perform(get("/meetings/matches/" + id + "/cafes/" + cafe + "/photo").header("Authorization", bearer(p.get(3))))
                .andExpect(jsonPath("$.photoUri").value("https://lh3.googleusercontent.com/p/x"))
                .andExpect(jsonPath("$.authors[0].name").value("작성자"));
        // 이 매칭 카페가 아니면 Google을 부르지 않음
        mockMvc.perform(get("/meetings/matches/" + id + "/cafes/ChIJother-zzzzzzz").header("Authorization", bearer(p.get(3)))).andExpect(status().isForbidden());
        mockMvc.perform(get("/meetings/matches/" + id + "/cafes/" + cafe).header("Authorization", bearer(fx.applicant("신구대학교", "MALE", "x")))).andExpect(status().isForbidden());
        // 실패하면 이름 없이 지도 링크, 사진은 204
        given(google.info(CAFES.get(0))).willThrow(new SearchAuthException("403"));
        given(google.photo(eq(CAFES.get(0)), anyInt())).willThrow(new SearchAuthException("403"));
        mockMvc.perform(get("/meetings/matches/" + id + "/cafes/" + CAFES.get(0)).header("Authorization", bearer(p.get(3))))
                .andExpect(jsonPath("$.available").value(false)).andExpect(jsonPath("$.mapsUrl").isString());
        mockMvc.perform(get("/meetings/matches/" + id + "/cafes/" + CAFES.get(0) + "/photo").header("Authorization", bearer(p.get(3)))).andExpect(status().isNoContent());

        // 검색은 대표만, 학교 근처 카페만
        given(google.searchText(eq("스타벅스"), eq("cafe"), any(), anyDouble(), anyInt()))
                .willReturn(List.of(new PlaceHit("ChIJsearch-star0001", "스타벅스 신구대점", "성남시")));
        mockMvc.perform(get("/meetings/matches/" + id + "/cafes/search").param("q", "스타벅스").header("Authorization", bearer(p.get(2)))).andExpect(status().isForbidden());
        mockMvc.perform(get("/meetings/matches/" + id + "/cafes/search").param("q", "스타벅스").header("Authorization", bearer(p.get(0))))
                .andExpect(jsonPath("$[0].placeId").value("ChIJsearch-star0001"));
        // 고르기: 대표만, 고른 카페는 모두에게 + 카드 조회 가능
        mockMvc.perform(put("/meetings/matches/" + id + "/cafe").header("Authorization", bearer(p.get(2))).contentType(MediaType.APPLICATION_JSON)
                .content("{\"placeId\":\"ChIJsearch-star0001\"}")).andExpect(status().isForbidden());
        mockMvc.perform(put("/meetings/matches/" + id + "/cafe").header("Authorization", bearer(p.get(0))).contentType(MediaType.APPLICATION_JSON)
                .content("{\"placeId\":\"ChIJsearch-star0001\"}")).andExpect(status().isNoContent());
        mockMvc.perform(get("/meetings/matches/" + id).header("Authorization", bearer(p.get(3)))).andExpect(jsonPath("$.cafePlaceId").value("ChIJsearch-star0001"));
        given(google.info("ChIJsearch-star0001")).willReturn(Optional.of(new PlaceInfo("ChIJsearch-star0001", "스타벅스 신구대점", "성남시", null)));
        mockMvc.perform(get("/meetings/matches/" + id + "/cafes/ChIJsearch-star0001").header("Authorization", bearer(p.get(3)))).andExpect(status().isOk());
    }

    @Test
    void 사진은_회원당_하루_10장까지() throws Exception {
        schoolPlace();
        List<Member> p = matched(fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI_NEXT, null));
        long id = matchId(p.get(0));
        given(google.photo(anyString(), anyInt())).willReturn(Optional.of(new Photo("https://lh3.googleusercontent.com/p/y", List.of())));
        for (int i = 0; i < 10; i++) {
            mockMvc.perform(get("/meetings/matches/" + id + "/cafes/" + CAFES.get(0) + "/photo").header("Authorization", bearer(p.get(1)))).andExpect(status().isOk());
        }
        mockMvc.perform(get("/meetings/matches/" + id + "/cafes/" + CAFES.get(0) + "/photo").header("Authorization", bearer(p.get(1)))).andExpect(status().isNoContent());
        mockMvc.perform(get("/meetings/matches/" + id + "/cafes/" + CAFES.get(0) + "/photo").header("Authorization", bearer(p.get(2)))).andExpect(status().isOk());
    }

    @Test
    void 관리자_학교_위치_검색_후_place_id만_저장() throws Exception {
        String admin = testMembers.bearer("ROLE_ADMIN");
        given(google.searchText(eq("신구대학교"), isNull(), isNull(), anyDouble(), anyInt()))
                .willReturn(List.of(new PlaceHit("ChIJschool-picked01", "신구대학교", "경기도 성남시 중원구 광명로 377")));
        mockMvc.perform(get("/admin/meetings/school-places").param("q", "신구대학교").header("Authorization", admin))
                .andExpect(jsonPath("$[0].placeId").value("ChIJschool-picked01")).andExpect(jsonPath("$[0].address").value("경기도 성남시 중원구 광명로 377"));
        mockMvc.perform(get("/admin/meetings/school-places").param("q", "신구대학교").header("Authorization", testMembers.bearer("ROLE_USER"))).andExpect(status().isForbidden());
        Long schoolId = fx.schoolId("신구대학교");
        mockMvc.perform(patch("/admin/schools/" + schoolId).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"googlePlaceId\":\"bad id!\"}")).andExpect(status().isBadRequest());
        mockMvc.perform(patch("/admin/schools/" + schoolId).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"googlePlaceId\":\"ChIJschool-picked01\"}")).andExpect(jsonPath("$.googlePlaceId").value("ChIJschool-picked01"));
        mockMvc.perform(patch("/admin/schools/" + schoolId).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"googlePlaceId\":\"\"}")).andExpect(jsonPath("$.googlePlaceId").doesNotExist());
    }

    @Test
    void 매칭_없던_취소_모임은_신청_추천_카페_학교_연결까지_삭제() throws Exception {
        schoolPlace();
        Long id = fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI_NEXT, null);
        Member m = fx.applicant("신구대학교", "MALE", "컴소과");
        mockMvc.perform(post("/meetings/" + id + "/applications").header("Authorization", bearer(m))).andExpect(status().isCreated());
        String admin = testMembers.bearer("ROLE_ADMIN");
        mockMvc.perform(post("/admin/meetings/" + id + "/cancel").header("Authorization", admin)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/meetings").param("status", "CANCELED").header("Authorization", admin))
                .andExpect(jsonPath("$[0].meetingId").value(id)).andExpect(jsonPath("$[0].matchCount").value(0));
        assertThat(count("meeting_cafe", id)).isEqualTo(3);
        assertThat(count("meeting_application", id)).isEqualTo(1);

        mockMvc.perform(delete("/admin/meetings/" + id).header("Authorization", testMembers.bearer("ROLE_USER"))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/admin/meetings/" + id).header("Authorization", admin)).andExpect(status().isNoContent());
        for (String table : new String[]{"meeting", "meeting_application", "meeting_cafe", "meeting_school"}) {
            assertThat(count(table, id)).as(table).isZero();
        }
        mockMvc.perform(delete("/admin/meetings/" + id).header("Authorization", admin)).andExpect(status().isNotFound());
    }

    @Test
    void 매칭이_있었던_취소_모임과_모집_중_끝난_모임은_삭제_거부() throws Exception {
        String admin = testMembers.bearer("ROLE_ADMIN");
        Long matchedMeeting = fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI_NEXT, null);
        matched(matchedMeeting);
        jdbcTemplate.update("UPDATE meeting_match SET status = 'CANCELED' WHERE meeting_id = ?", matchedMeeting);
        jdbcTemplate.update("UPDATE meeting SET status = 'CANCELED' WHERE meeting_id = ?", matchedMeeting);
        mockMvc.perform(get("/admin/meetings").param("status", "CANCELED").header("Authorization", admin))
                .andExpect(jsonPath("$[0].matchCount").value(1));
        mockMvc.perform(delete("/admin/meetings/" + matchedMeeting).header("Authorization", admin))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("숨겨")));
        assertThat(count("meeting", matchedMeeting)).isEqualTo(1);

        Long open = fx.openMeeting("DEPT", 3, List.of("신구대학교"), FRI_NEXT, null);
        mockMvc.perform(delete("/admin/meetings/" + open).header("Authorization", admin)).andExpect(status().isConflict());
        jdbcTemplate.update("UPDATE meeting SET status = 'DONE' WHERE meeting_id = ?", open);
        mockMvc.perform(delete("/admin/meetings/" + open).header("Authorization", admin)).andExpect(status().isConflict());
        assertThat(count("meeting", open)).isEqualTo(1);
    }

    @Test
    void 매칭이_있었던_취소_모임은_목록에서_숨기고_숨긴_모임_보기에서_다시_보이기() throws Exception {
        String admin = testMembers.bearer("ROLE_ADMIN");
        Long hiddenOne = fx.openMeeting("DEPT", 2, List.of("신구대학교"), FRI_NEXT, null);
        matched(hiddenOne);
        jdbcTemplate.update("UPDATE meeting_match SET status = 'CANCELED' WHERE meeting_id = ?", hiddenOne);
        jdbcTemplate.update("UPDATE meeting SET status = 'CANCELED' WHERE meeting_id = ?", hiddenOne);
        Long open = fx.openMeeting("DEPT", 3, List.of("신구대학교"), FRI_NEXT, null);

        mockMvc.perform(post("/admin/meetings/" + open + "/hide").header("Authorization", admin)).andExpect(status().isConflict());   // 취소 모임만
        mockMvc.perform(post("/admin/meetings/" + hiddenOne + "/hide").header("Authorization", testMembers.bearer("ROLE_USER"))).andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/meetings/" + hiddenOne + "/hide").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.hiddenDate").isNotEmpty()).andExpect(jsonPath("$.matchCount").value(1));

        // 기본 목록·상태별 목록에서 빠지고, 숨긴 모임 보기에만
        mockMvc.perform(get("/admin/meetings").header("Authorization", admin))
                .andExpect(jsonPath("$[?(@.meetingId == " + hiddenOne + ")]").isEmpty())
                .andExpect(jsonPath("$[?(@.meetingId == " + open + ")]").isNotEmpty());
        mockMvc.perform(get("/admin/meetings").param("status", "CANCELED").header("Authorization", admin)).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/admin/meetings").param("hidden", "true").header("Authorization", admin))
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].meetingId").value(hiddenOne));
        assertThat(count("meeting_match", hiddenOne)).isEqualTo(1);                                       // 경고 근거는 그대로

        mockMvc.perform(post("/admin/meetings/" + hiddenOne + "/unhide").header("Authorization", admin)).andExpect(jsonPath("$.hiddenDate").doesNotExist());
        mockMvc.perform(get("/admin/meetings").param("status", "CANCELED").header("Authorization", admin))
                .andExpect(jsonPath("$[0].meetingId").value(hiddenOne));
        mockMvc.perform(get("/admin/meetings").param("hidden", "true").header("Authorization", admin)).andExpect(jsonPath("$.length()").value(0));
    }

    private int count(String table, Long meetingId) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE meeting_id = ?", Integer.class, meetingId);
    }

    private String matchStatus(long matchId) {
        return jdbcTemplate.queryForObject("SELECT status FROM meeting_match WHERE meeting_match_id = ?", String.class, matchId);
    }
}
