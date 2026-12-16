package web.mvc.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import web.mvc.domain.Member;
import web.mvc.service.AdminStatsService;
import web.mvc.service.StatSnapshotService;
import web.mvc.support.MeetingFixtures;
import web.mvc.support.TestMembers;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U8 관리자 지표 API: 지난 날은 집계 표, 오늘은 원본. 날짜는 다른 테스트와 안 섞이게 2031년
@SpringBootTest
@AutoConfigureMockMvc
class AdminStatsApiTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDate TODAY = LocalDate.of(2031, 3, 12);       // 수요일
    private static final LocalDate WEEK = LocalDate.of(2031, 3, 10);

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private TestMembers testMembers;
    @Autowired private MeetingFixtures fx;
    @Autowired private StatSnapshotService statSnapshotService;
    @Autowired private AdminStatsService adminStatsService;
    @MockBean private Clock clock;

    private long school;

    @BeforeEach
    void setUp() {
        clearStats();
        given(clock.getZone()).willReturn(ZONE);
        given(clock.instant()).willReturn(TODAY.atTime(15, 0).atZone(ZONE).toInstant());
        school = fx.schoolId(TestMembers.DEFAULT_SCHOOL);
    }

    @AfterEach
    void cleanUp() {
        clearStats();
        fx.cleanUp();
    }

    private void clearStats() {
        jdbcTemplate.update("DELETE FROM stat_daily");
        jdbcTemplate.update("DELETE FROM ai_daily_usage WHERE usage_date >= '2031-01-01'");
    }

    private ResultActions stats(String query) throws Exception {
        return mockMvc.perform(get("/admin/stats" + query).header("Authorization", testMembers.bearer("ROLE_ADMIN"))).andExpect(status().isOk());
    }

    private Member signedUp(LocalDateTime at) {
        Member m = testMembers.create("ROLE_USER");
        jdbcTemplate.update("UPDATE member SET reg_date = ? WHERE member_no = ?", at, m.getMemberNo());
        return m;
    }

    private void ai(LocalDate date, String key, int count) {
        jdbcTemplate.update("INSERT INTO ai_daily_usage (usage_date, feature, call_count) VALUES (?, ?, ?)", date, key, count);
    }

    private long meeting(String kind, LocalDate week) {
        LocalDateTime at = week.plusDays(4).atTime(19, 0);
        jdbcTemplate.update("INSERT INTO meeting (kind, team_size, meet_at, end_at, apply_end, week_start, gender_cap, status, reg_date, mod_date) VALUES (?, 2, ?, ?, ?, ?, 0, 'OPEN', ?, ?)",
                kind, at, at.plusHours(2), at.minusDays(2), week, at, at);
        long id = jdbcTemplate.queryForObject("SELECT MAX(meeting_id) FROM meeting", Long.class);
        jdbcTemplate.update("INSERT INTO meeting_school (meeting_id, school_id) VALUES (?, ?)", id, school);
        return id;
    }

    private void apply(long meetingId, LocalDate week, String status, String reason, boolean matched) {
        Member m = testMembers.create("ROLE_USER");
        Long matchId = null;
        if (matched) {
            jdbcTemplate.update("INSERT INTO meeting_match (meeting_id, leader_member_no, link_deadline, team_a_key, team_b_key, reg_date, mod_date) VALUES (?, ?, NOW(6), 'A', 'B', NOW(6), NOW(6))",
                    meetingId, m.getMemberNo());
            matchId = jdbcTemplate.queryForObject("SELECT MAX(meeting_match_id) FROM meeting_match", Long.class);
        }
        jdbcTemplate.update("INSERT INTO meeting_application (meeting_id, member_no, week_start, gender, school_id, status, cancel_reason, meeting_match_id, apply_date, mod_date) "
                + "VALUES (?, ?, ?, 'MALE', ?, ?, ?, ?, NOW(6), NOW(6))", meetingId, m.getMemberNo(), week, school, status, reason, matchId);
    }

    @Test
    void 관리자만_볼_수_있다() throws Exception {
        mockMvc.perform(get("/admin/stats")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/admin/stats").header("Authorization", testMembers.bearer("ROLE_USER"))).andExpect(status().isForbidden());
    }

    @Test
    void 집계가_없어도_보이고_집계한_뒤에도_같은_숫자다() throws Exception {
        signedUp(WEEK.atTime(10, 0));
        signedUp(TODAY.atTime(9, 0));
        signedUp(WEEK.minusDays(1).atTime(23, 59));      // 지난주 일요일
        var before = adminStatsService.getStats(null);
        assertThat(before.recordedFrom()).isNull();
        assertThat(before.members().signupToday()).isEqualTo(1);
        assertThat(before.members().signupThisWeek()).isEqualTo(2);
        assertThat(before.weeks()).hasSize(12);
        assertThat(before.weeks().get(10).signup()).isEqualTo(1);

        assertThat(before.days()).hasSize(30);
        assertThat(before.days().get(29).signup()).isEqualTo(1);      // 오늘
        assertThat(before.days().get(26).signup()).isEqualTo(1);      // 지난주 일요일

        statSnapshotService.snapshot();
        var after = adminStatsService.getStats(null);
        assertThat(after.weeks()).isEqualTo(before.weeks());          // 집계 표 + 오늘 원본을 겹쳐 세지 않음
        assertThat(after.days()).isEqualTo(before.days());
        assertThat(after.meetingWeeks()).isEqualTo(before.meetingWeeks());
        assertThat(after.members()).isEqualTo(before.members());
        assertThat(after.recordedFrom()).isEqualTo(TODAY.minusDays(1));
        stats("").andExpect(jsonPath("$.schoolId").value(nullValue())).andExpect(jsonPath("$.thisWeek").value("2031-03-10"));
    }

    @Test
    void 학교를_고르면_그_학교만_세고_탈퇴_수는_없고_없는_학교는_전체로_본다() throws Exception {
        signedUp(TODAY.atTime(9, 0));
        Member other = signedUp(TODAY.atTime(9, 0));
        testMembers.verifySchool(other, "가천대학교");
        jdbcTemplate.update("UPDATE member SET reg_date = ? WHERE member_no = ?", TODAY.atTime(9, 0), other.getMemberNo());

        stats("?schoolId=" + school).andExpect(jsonPath("$.schoolName").value(TestMembers.DEFAULT_SCHOOL))
                .andExpect(jsonPath("$.members.signupToday").value(1))
                .andExpect(jsonPath("$.members.withdrawThisWeek").value(nullValue()))
                .andExpect(jsonPath("$.weeks[11].withdraw").value(nullValue()));
        stats("?schoolId=99999999").andExpect(jsonPath("$.schoolId").value(nullValue()))
                .andExpect(jsonPath("$.members.signupToday").value(2))
                .andExpect(jsonPath("$.members.withdrawThisWeek").value(0))
                .andExpect(jsonPath("$.topSchools[0].schoolName").isNotEmpty());
    }

    @Test
    void 성사율은_짝_전_본인_취소를_빼고_매칭_후_취소율은_본인_취소만_센다() throws Exception {
        long dept = meeting("DEPT", WEEK);
        apply(dept, WEEK, "MATCHED", null, true);
        apply(dept, WEEK, "CANCELED", "MATCH_LEFT", true);
        apply(dept, WEEK, "CANCELED", "MATCH_CANCELED", true);
        apply(dept, WEEK, "EXPIRED", "NO_MATCH", false);
        apply(dept, WEEK, "CANCELED", "USER", false);
        long next = meeting("SCHOOL", WEEK.plusWeeks(1));
        apply(next, WEEK.plusWeeks(1), "WAITING", null, false);

        stats("?schoolId=" + school).andExpect(jsonPath("$.meetingWeeks.length()").value(12))
                .andExpect(jsonPath("$.meetingWeeks[10].weekStart").value("2031-03-10"))
                .andExpect(jsonPath("$.meetingWeeks[10].dept.matchRate").value(75.0))      // 3 / (5 − 1)
                .andExpect(jsonPath("$.meetingWeeks[10].dept.leaveRate").value(33.3))      // 1 / 3
                .andExpect(jsonPath("$.meetingWeeks[10].dept.otherCanceled").value(1))
                .andExpect(jsonPath("$.meetingWeeks[10].school.matchRate").value(nullValue()))
                .andExpect(jsonPath("$.meetingWeeks[11].school.applied").value(1))
                .andExpect(jsonPath("$.meetingWeeks[11].total.matchRate").value(0.0));
    }

    @Test
    void AI_실패율은_실패를_세기_시작한_날부터만_계산하고_거절과_구글_호출은_뺀다() throws Exception {
        statSnapshotService.snapshot();                       // 집계 시작 = 어제 → 실패는 오늘부터
        ai(TODAY.minusDays(3), "TIMETABLE_TEXT", 100);        // 실패를 안 세던 때
        ai(TODAY, "TIMETABLE_TEXT", 8);
        ai(TODAY, "TIMETABLE_TEXT_FAILED", 1);
        ai(TODAY, "TIMETABLE_TEXT_FORMAT", 1);
        ai(TODAY, "TIMETABLE_TEXT_REJECTED", 5);
        ai(TODAY, "GOOGLE_TEXT_SEARCH", 50);

        stats("").andExpect(jsonPath("$.ai.failTrackedFrom").value("2031-03-12"))
                .andExpect(jsonPath("$.ai.today.calls").value(8))
                .andExpect(jsonPath("$.ai.today.rejected").value(5))
                .andExpect(jsonPath("$.ai.today.failRate").value(25.0))
                .andExpect(jsonPath("$.ai.last30Days.calls").value(108))
                .andExpect(jsonPath("$.ai.last30Days.failRate").value(25.0))
                .andExpect(jsonPath("$.ai.days.length()").value(30))
                .andExpect(jsonPath("$.ai.days[26].count.failRate").value(nullValue()))
                .andExpect(jsonPath("$.ai.features.length()").value(1))
                .andExpect(jsonPath("$.ai.features[0].feature").value("TIMETABLE_TEXT"));
    }
}
