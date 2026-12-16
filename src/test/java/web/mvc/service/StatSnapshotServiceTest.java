package web.mvc.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import web.mvc.domain.Board;
import web.mvc.domain.Member;
import web.mvc.repository.BoardRepository;
import web.mvc.support.MeetingFixtures;
import web.mvc.support.TestMembers;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

// U8 관리자 지표 집계: 다른 테스트가 남긴 행과 안 섞이게 먼 미래 날짜(2031년)로 셈
@SpringBootTest
class StatSnapshotServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDate TODAY = LocalDate.of(2031, 3, 12);       // 수요일
    private static final LocalDate YESTERDAY = TODAY.minusDays(1);
    private static final LocalDate WEEK = LocalDate.of(2031, 3, 10);        // 이번 주 월요일
    private static final String OTHER_SCHOOL = "가천대학교";

    @Autowired private StatSnapshotService statSnapshotService;
    @Autowired private RetentionService retentionService;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private TestMembers testMembers;
    @Autowired private MeetingFixtures fx;
    @Autowired private BoardRepository boardRepository;
    @MockBean private Clock clock;

    private final List<Long> boards = new ArrayList<>();
    private long school;
    private long other;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM stat_daily");
        today(TODAY);
        school = fx.schoolId(TestMembers.DEFAULT_SCHOOL);
        other = fx.schoolId(OTHER_SCHOOL);
    }

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM stat_daily");
        jdbcTemplate.update("DELETE FROM report WHERE detail = 'stat-test'");
        boards.forEach(id -> jdbcTemplate.update("DELETE FROM board WHERE board_id = ?", id));
        fx.cleanUp();
    }

    private void today(LocalDate date) {
        given(clock.getZone()).willReturn(ZONE);
        given(clock.instant()).willReturn(date.atTime(4, 10).atZone(ZONE).toInstant());
    }

    private long insert(String sql, Object... args) {
        KeyHolder key = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            return ps;
        }, key);
        return key.getKey().longValue();
    }

    // 없는 칸은 0
    private int stat(LocalDate date, String metric, long schoolId) {
        return jdbcTemplate.queryForObject("SELECT COALESCE(SUM(value), 0) FROM stat_daily WHERE stat_date = ? AND metric = ? AND school_id = ?",
                Integer.class, date, metric, schoolId);
    }

    private Member signedUp(LocalDateTime at) {
        Member m = testMembers.create("ROLE_USER");
        jdbcTemplate.update("UPDATE member SET reg_date = ? WHERE member_no = ?", at, m.getMemberNo());
        return m;
    }

    private long board(Member writer, boolean schoolBoard, LocalDateTime at) {
        Board b = new Board();
        b.setTitle("통계");
        b.setContent("통계");
        b.setMember(writer);
        if (schoolBoard) b.setSchool(writer.getSchool());
        long id = boardRepository.save(b).getBoardId();
        boards.add(id);
        jdbcTemplate.update("UPDATE board SET reg_date = ? WHERE board_id = ?", at, id);
        return id;
    }

    private long meeting(String kind, LocalDate week, String status, long... schools) {
        LocalDateTime meetAt = week.plusDays(4).atTime(19, 0);
        long id = insert("INSERT INTO meeting (kind, team_size, meet_at, end_at, apply_end, week_start, gender_cap, status, reg_date, mod_date) VALUES (?, 2, ?, ?, ?, ?, 0, ?, ?, ?)",
                kind, meetAt, meetAt.plusHours(2), meetAt.minusDays(2), week, status, week.atStartOfDay(), week.atStartOfDay());
        for (long s : schools) jdbcTemplate.update("INSERT INTO meeting_school (meeting_id, school_id) VALUES (?, ?)", id, s);
        return id;
    }

    private long match(long meetingId, Member leader) {
        LocalDateTime at = WEEK.atStartOfDay();
        return insert("INSERT INTO meeting_match (meeting_id, leader_member_no, link_deadline, team_a_key, team_b_key, reg_date, mod_date) VALUES (?, ?, ?, 'A', 'B', ?, ?)",
                meetingId, leader.getMemberNo(), at, at, at);
    }

    private void apply(long meetingId, LocalDate week, long schoolId, String status, String reason, Long matchId) {
        Member m = testMembers.create("ROLE_USER");
        insert("INSERT INTO meeting_application (meeting_id, member_no, week_start, gender, school_id, status, cancel_reason, meeting_match_id, apply_date, mod_date) "
                + "VALUES (?, ?, ?, 'MALE', ?, ?, ?, ?, ?, ?)", meetingId, m.getMemberNo(), week, schoolId, status, reason, matchId, week.atStartOfDay(), week.atStartOfDay());
    }

    @Test
    void 어제_0시부터_오늘_0시_전까지만_어제로_세고_학교와_전체로_나눈다() {
        Member a = signedUp(YESTERDAY.atStartOfDay());
        signedUp(TODAY.atStartOfDay().minusSeconds(1));
        signedUp(TODAY.atStartOfDay());                        // 오늘 → 아직 안 셈
        signedUp(YESTERDAY.atStartOfDay().minusSeconds(1));    // 그제
        Member gone = signedUp(YESTERDAY.minusDays(5).atStartOfDay());
        jdbcTemplate.update("UPDATE member SET status = 'WITHDRAWN', withdraw_date = ?, school_id = NULL WHERE member_no = ?", YESTERDAY.atTime(12, 0), gone.getMemberNo());

        long schoolPost = board(a, true, YESTERDAY.atTime(9, 0));
        board(a, false, YESTERDAY.atTime(10, 0));              // 전체 게시판
        insert("INSERT INTO board_comment (board_id, member_no, content, reg_date) VALUES (?, ?, '댓글', ?)", schoolPost, a.getMemberNo(), YESTERDAY.atTime(11, 0));
        insert("INSERT INTO report (target_type, target_id, member_no, reason, detail, reg_date) VALUES ('BOARD', ?, ?, 'ETC', 'stat-test', ?)", schoolPost, a.getMemberNo(), YESTERDAY.atTime(12, 0));
        insert("INSERT INTO meeting_warning (member_no, reason, `count`, reg_date, canceled_date) VALUES (?, 'NO_SHOW', 2, ?, ?)", a.getMemberNo(), YESTERDAY.atTime(1, 0), YESTERDAY.atTime(2, 0));

        statSnapshotService.snapshot();

        assertThat(stat(YESTERDAY, "SIGNUP", 0)).isEqualTo(2);
        assertThat(stat(YESTERDAY, "SIGNUP", school)).isEqualTo(2);
        assertThat(stat(YESTERDAY.minusDays(1), "SIGNUP", 0)).isEqualTo(1);
        assertThat(stat(TODAY, "SIGNUP", 0)).isZero();
        assertThat(stat(YESTERDAY, "WITHDRAW", 0)).isEqualTo(1);
        assertThat(stat(YESTERDAY, "POST", 0)).isEqualTo(2);
        assertThat(stat(YESTERDAY, "POST", school)).isEqualTo(1);     // 전체 게시판 글은 전체에만
        assertThat(stat(YESTERDAY, "COMMENT", school)).isEqualTo(1);
        assertThat(stat(YESTERDAY, "REPORT", school)).isEqualTo(1);
        assertThat(stat(YESTERDAY, "WARNING_NO_SHOW", school)).isEqualTo(1);   // 경고 2회짜리도 한 건
        assertThat(stat(YESTERDAY, "WARNING_CANCELED", school)).isEqualTo(1);
        assertThat(stat(YESTERDAY, "MEMBER_TOTAL", 0)).isGreaterThanOrEqualTo(4);
        assertThat(stat(YESTERDAY, "VERIFIED_TOTAL", school)).isGreaterThanOrEqualTo(4);
    }

    @Test
    void 미팅은_과팅과_학팅을_나누고_매칭_뒤_취소는_본인과_함께_취소를_따로_센다() {
        long dept = meeting("DEPT", WEEK, "OPEN", school);
        meeting("DEPT", WEEK, "DRAFT", school);                // 초안·취소 모임은 안 셈
        meeting("DEPT", WEEK, "CANCELED", school);
        Member leader = testMembers.create("ROLE_USER");
        Long matchId = match(dept, leader);
        apply(dept, WEEK, school, "MATCHED", null, matchId);
        apply(dept, WEEK, school, "CANCELED", "MATCH_LEFT", matchId);
        apply(dept, WEEK, school, "CANCELED", "MATCH_CANCELED", matchId);
        apply(dept, WEEK, school, "CANCELED", "LINK_MISSED", matchId);
        apply(dept, WEEK, school, "CANCELED", "USER", null);
        apply(dept, WEEK, school, "EXPIRED", "NO_MATCH", null);
        long both = meeting("SCHOOL", WEEK.plusWeeks(1), "OPEN", school, other);
        apply(both, WEEK.plusWeeks(1), other, "WAITING", null, null);

        statSnapshotService.snapshot();

        assertThat(stat(WEEK, "MEET_DEPT_MEETINGS", 0)).isEqualTo(1);
        assertThat(stat(WEEK, "MEET_DEPT_APPLY", 0)).isEqualTo(6);
        assertThat(stat(WEEK, "MEET_DEPT_USER_CANCEL", 0)).isEqualTo(1);
        assertThat(stat(WEEK, "MEET_DEPT_MATCHED", school)).isEqualTo(4);
        assertThat(stat(WEEK, "MEET_DEPT_LEFT", school)).isEqualTo(1);
        assertThat(stat(WEEK, "MEET_DEPT_OTHER_CANCEL", school)).isEqualTo(2);
        assertThat(stat(WEEK, "MEET_SCHOOL_APPLY", 0)).isZero();
        LocalDate next = WEEK.plusWeeks(1);
        assertThat(stat(next, "MEET_SCHOOL_MEETINGS", 0)).isEqualTo(1);        // 학교 둘이어도 전체는 1
        assertThat(stat(next, "MEET_SCHOOL_MEETINGS", school)).isEqualTo(1);
        assertThat(stat(next, "MEET_SCHOOL_MEETINGS", other)).isEqualTo(1);
        assertThat(stat(next, "MEET_SCHOOL_APPLY", school)).isZero();
        assertThat(stat(next, "MEET_SCHOOL_APPLY", other)).isEqualTo(1);
    }

    @Test
    void 두_번_돌려도_같은_값이고_줄어든_건수는_다시_세며_서로_다른_날을_건드리지_않는다() {
        signedUp(YESTERDAY.atTime(3, 0));
        long d = meeting("DEPT", WEEK, "OPEN", school);
        apply(d, WEEK, school, "WAITING", null, null);
        statSnapshotService.snapshot();
        List<?> first = jdbcTemplate.queryForList("SELECT * FROM stat_daily ORDER BY stat_date, metric, school_id");
        statSnapshotService.snapshot();
        assertThat(jdbcTemplate.queryForList("SELECT * FROM stat_daily ORDER BY stat_date, metric, school_id")).isEqualTo(first);
        assertThat(statSnapshotService.isUpToDate()).isTrue();

        // 0건이 되면 옛 값이 남지 않음
        jdbcTemplate.update("DELETE FROM meeting WHERE meeting_id = ?", d);
        statSnapshotService.snapshot();
        assertThat(stat(WEEK, "MEET_DEPT_APPLY", 0)).isZero();
        assertThat(stat(YESTERDAY, "SIGNUP", 0)).isEqualTo(1);
    }

    @Test
    void 며칠_꺼져_있었으면_빠진_날부터_채운다() {
        statSnapshotService.snapshot();
        LocalDate later = TODAY.plusDays(3);
        signedUp(TODAY.atTime(8, 0));
        signedUp(TODAY.plusDays(2).atTime(8, 0));
        today(later);
        assertThat(statSnapshotService.isUpToDate()).isFalse();

        statSnapshotService.snapshot();

        assertThat(stat(TODAY, "SIGNUP", 0)).isEqualTo(1);
        assertThat(stat(TODAY.plusDays(2), "SIGNUP", 0)).isEqualTo(1);
        assertThat(statSnapshotService.isUpToDate()).isTrue();
    }

    @Test
    void 원본이_보관_기간_뒤_지워져도_지난_숫자는_남는다() {
        long d = meeting("DEPT", WEEK, "DONE", school);
        apply(d, WEEK, school, "MATCHED", null, match(d, testMembers.create("ROLE_USER")));
        long post = board(testMembers.create("ROLE_USER"), true, YESTERDAY.atTime(9, 0));
        statSnapshotService.snapshot();

        // 1년 넘게 지난 뒤: 미팅 기록과 글이 지워지고 다음 집계
        LocalDate later = TODAY.plusDays(400);
        today(later.minusDays(1));
        statSnapshotService.snapshot();
        retentionService.purgeOldMeetingRecords();
        jdbcTemplate.update("DELETE FROM board WHERE board_id = ?", post);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM meeting_application WHERE meeting_id = ?", Integer.class, d)).isZero();
        today(later);
        statSnapshotService.snapshot();

        assertThat(stat(WEEK, "MEET_DEPT_APPLY", 0)).isEqualTo(1);
        assertThat(stat(WEEK, "MEET_DEPT_MATCHED", school)).isEqualTo(1);
        assertThat(stat(YESTERDAY, "POST", school)).isEqualTo(1);
    }
}
