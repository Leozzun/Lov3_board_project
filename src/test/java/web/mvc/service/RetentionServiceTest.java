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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

// U8: 보관 기간 정리. 기준 시각 1초 전은 지우고, 딱 기준 시각·1초 뒤는 남김. 남아야 하는 것(대기 중 신고·활동 회원 등)은 그대로, 두 번째 실행은 0건
@SpringBootTest
class RetentionServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 16, 4, 30);
    private static final LocalDateTime YEAR_AGO = NOW.minusYears(1);
    private static final String MARK = "retention-test";

    @Autowired private RetentionService retentionService;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private TestMembers testMembers;
    @Autowired private MeetingFixtures fx;
    @Autowired private BoardRepository boardRepository;

    @MockBean private Clock clock;

    private final List<Long> boards = new ArrayList<>();

    @BeforeEach
    void setUp() {
        given(clock.getZone()).willReturn(ZONE);
        given(clock.instant()).willReturn(NOW.atZone(ZONE).toInstant());
    }

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM report WHERE detail = ?", MARK);
        jdbcTemplate.update("DELETE FROM school_domain_request WHERE domain LIKE ?", "%." + MARK);
        jdbcTemplate.update("DELETE FROM anonymous_reveal_log WHERE reason = ?", MARK);
        jdbcTemplate.update("DELETE FROM blocked_email WHERE block_reason = ?", MARK);
        jdbcTemplate.update("DELETE FROM email_verification WHERE request_ip = ?", MARK);
        jdbcTemplate.update("DELETE FROM member_daily_usage WHERE feature = ?", MARK);
        boards.forEach(id -> jdbcTemplate.update("DELETE FROM board WHERE board_id = ?", id));
        boards.clear();
        fx.cleanUp();   // 미팅·경고·열람 기록·테스트 회원(동의 기록 포함)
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

    private long count(String sql, Object... args) {
        return jdbcTemplate.queryForObject(sql, Long.class, args);
    }

    private Member member() {
        return testMembers.create("ROLE_USER");
    }

    private Member withdrawn(LocalDateTime at) {
        Member m = member();
        jdbcTemplate.update("UPDATE member SET status = 'WITHDRAWN', withdraw_date = ?, status_reason = 'ADMIN' WHERE member_no = ?", at, m.getMemberNo());
        return m;
    }

    private static String hex64() {
        return (UUID.randomUUID().toString() + UUID.randomUUID()).replace("-", "");
    }

    // ── 1. 미팅 기록 ──

    // 모임 하나 + 매칭(멤버 2) + 신청 2 + 경고 + 노쇼 신고 + 관리자 열람 기록. 매칭 번호를 돌려줌
    private int weeks = 0;   // 회원당 그 주 신청 1개(UNIQUE) → 모임마다 다른 주

    private long meetingWithRecords(LocalDateTime meetAt, Member a, Member b, Member admin) {
        LocalDate week = meetAt.toLocalDate().plusWeeks(weeks++);
        long meetingId = insert("INSERT INTO meeting (kind, team_size, meet_at, end_at, apply_end, week_start, gender_cap, status, reg_date, mod_date) "
                        + "VALUES ('DEPT', 1, ?, ?, ?, ?, 0, 'DONE', ?, ?)",
                meetAt, meetAt.plusHours(2), meetAt.minusDays(2), week, meetAt.minusDays(7), meetAt.minusDays(7));
        long matchId = insert("INSERT INTO meeting_match (meeting_id, leader_member_no, link_deadline, team_a_key, team_b_key, reg_date, mod_date) "
                + "VALUES (?, ?, ?, 'A', 'B', ?, ?)", meetingId, a.getMemberNo(), meetAt.minusDays(1), meetAt.minusDays(2), meetAt.minusDays(2));
        Long schoolId = a.getSchool().getSchoolId();
        for (Member m : List.of(a, b)) {
            jdbcTemplate.update("INSERT INTO meeting_match_member (meeting_match_id, member_no, team) VALUES (?, ?, ?)", matchId, m.getMemberNo(), m == a ? "A" : "B");
            insert("INSERT INTO meeting_application (meeting_id, member_no, week_start, gender, school_id, status, meeting_match_id, apply_date, mod_date) "
                    + "VALUES (?, ?, ?, 'MALE', ?, 'MATCHED', ?, ?, ?)", meetingId, m.getMemberNo(), week, schoolId, matchId, meetAt.minusDays(5), meetAt.minusDays(5));
        }
        insert("INSERT INTO meeting_warning (member_no, reason, `count`, meeting_match_id, reg_date) VALUES (?, 'NO_SHOW', 2, ?, ?)", b.getMemberNo(), matchId, meetAt.plusDays(1));
        insert("INSERT INTO meeting_noshow_report (meeting_match_id, reporter_member_no, target_member_no, reg_date) VALUES (?, ?, ?, ?)", matchId, a.getMemberNo(), b.getMemberNo(), meetAt.plusHours(3));
        insert("INSERT INTO meeting_match_access_log (admin_member_no, meeting_match_id, reg_date) VALUES (?, ?, ?)", admin.getMemberNo(), matchId, meetAt.plusDays(1));
        return matchId;
    }

    private long recordsOfMatch(long matchId) {
        return count("SELECT (SELECT COUNT(*) FROM meeting_match WHERE meeting_match_id = ?) + (SELECT COUNT(*) FROM meeting_match_member WHERE meeting_match_id = ?) "
                        + "+ (SELECT COUNT(*) FROM meeting_application WHERE meeting_match_id = ?) + (SELECT COUNT(*) FROM meeting_warning WHERE meeting_match_id = ?) "
                        + "+ (SELECT COUNT(*) FROM meeting_noshow_report WHERE meeting_match_id = ?) + (SELECT COUNT(*) FROM meeting_match_access_log WHERE meeting_match_id = ?)",
                matchId, matchId, matchId, matchId, matchId, matchId);
    }

    private long meetingOfMatch(long matchId) {
        return jdbcTemplate.queryForObject("SELECT meeting_id FROM meeting_match WHERE meeting_match_id = ?", Long.class, matchId);
    }

    @Test
    void 모임_시각에서_1년_지난_미팅_기록만_지우고_모임_행은_남긴다() {
        Member a = member(), b = member(), admin = testMembers.create("ROLE_ADMIN");
        long oldMatch = meetingWithRecords(YEAR_AGO.minusSeconds(1), a, b, admin);
        long oldMeeting = meetingOfMatch(oldMatch);
        long edgeMatch = meetingWithRecords(YEAR_AGO, a, b, admin);
        long newMatch = meetingWithRecords(YEAR_AGO.plusSeconds(1), a, b, admin);
        assertThat(recordsOfMatch(oldMatch)).isEqualTo(8);   // 매칭 1 + 멤버 2 + 신청 2 + 경고 1 + 노쇼 1 + 열람 1
        // 매칭 없는 경고(관리자가 넣은 것 등)는 받은 시각 기준
        long oldLoose = insert("INSERT INTO meeting_warning (member_no, reason, `count`, reg_date) VALUES (?, 'LINK_MISSED', 1, ?)", a.getMemberNo(), YEAR_AGO.minusSeconds(1));
        long edgeLoose = insert("INSERT INTO meeting_warning (member_no, reason, `count`, reg_date) VALUES (?, 'LINK_MISSED', 1, ?)", b.getMemberNo(), YEAR_AGO);

        assertThat(retentionService.purgeOldMeetingRecords()).isGreaterThanOrEqualTo(9);

        assertThat(recordsOfMatch(oldMatch)).isZero();
        assertThat(count("SELECT COUNT(*) FROM meeting_application WHERE meeting_id = ?", oldMeeting)).isZero();
        assertThat(count("SELECT COUNT(*) FROM meeting WHERE meeting_id = ?", oldMeeting)).isEqualTo(1);   // 모임 행(개인정보 없음)은 남김
        assertThat(recordsOfMatch(edgeMatch)).isEqualTo(8);
        assertThat(recordsOfMatch(newMatch)).isEqualTo(8);
        assertThat(count("SELECT COUNT(*) FROM meeting_warning WHERE meeting_warning_id = ?", oldLoose)).isZero();
        assertThat(count("SELECT COUNT(*) FROM meeting_warning WHERE meeting_warning_id = ?", edgeLoose)).isEqualTo(1);

        assertThat(retentionService.purgeOldMeetingRecords()).isZero();
    }

    // ── 2. 이메일 인증 기록 (24시간) ──

    @Test
    void 만든_지_24시간_지난_인증_기록을_지운다() {
        LocalDateTime edge = NOW.minusHours(24);
        long[] ids = new long[3];
        LocalDateTime[] at = {edge.minusSeconds(1), edge, edge.plusSeconds(1)};
        for (int i = 0; i < 3; i++) {
            ids[i] = insert("INSERT INTO email_verification (email, code_hash, request_ip, expire_date, reg_date, verified_date) VALUES (?, ?, ?, ?, ?, ?)",
                    "rt" + i + TestMembers.EMAIL_DOMAIN, hex64(), MARK, at[i].plusMinutes(10), at[i], at[i].plusMinutes(1));
        }

        assertThat(retentionService.purgeOldEmailVerifications()).isGreaterThanOrEqualTo(1);

        assertThat(count("SELECT COUNT(*) FROM email_verification WHERE verification_id = ?", ids[0])).isZero();   // 끝난(인증 성공) 기록도 지움
        assertThat(count("SELECT COUNT(*) FROM email_verification WHERE verification_id IN (?, ?)", ids[1], ids[2])).isEqualTo(2);
        assertThat(retentionService.purgeOldEmailVerifications()).isZero();
    }

    // ── 3·4. 가입 차단 메일, 익명 확인 기록 (1년) ──

    @Test
    void 일년_지난_가입_차단_메일과_익명_확인_기록을_지운다() {
        Member admin = testMembers.create("ROLE_ADMIN");
        Member writer = member();
        LocalDateTime[] at = {YEAR_AGO.minusSeconds(1), YEAR_AGO, YEAR_AGO.plusSeconds(1)};
        long[] blocked = new long[3];
        long[] reveal = new long[3];
        for (int i = 0; i < 3; i++) {
            blocked[i] = insert("INSERT INTO blocked_email (email_hash, block_reason, reg_date) VALUES (?, ?, ?)", hex64(), MARK, at[i]);
            reveal[i] = insert("INSERT INTO anonymous_reveal_log (admin_member_no, target_type, target_id, writer_member_no, reason, reg_date) VALUES (?, 'BOARD', 1, ?, ?, ?)",
                    admin.getMemberNo(), writer.getMemberNo(), MARK, at[i]);
        }

        assertThat(retentionService.purgeOldBlockedEmails()).isGreaterThanOrEqualTo(1);
        assertThat(retentionService.purgeOldRevealLogs()).isGreaterThanOrEqualTo(1);

        assertThat(count("SELECT COUNT(*) FROM blocked_email WHERE blocked_email_id = ?", blocked[0])).isZero();
        assertThat(count("SELECT COUNT(*) FROM blocked_email WHERE blocked_email_id IN (?, ?)", blocked[1], blocked[2])).isEqualTo(2);
        assertThat(count("SELECT COUNT(*) FROM anonymous_reveal_log WHERE anonymous_reveal_log_id = ?", reveal[0])).isZero();
        assertThat(count("SELECT COUNT(*) FROM anonymous_reveal_log WHERE anonymous_reveal_log_id IN (?, ?)", reveal[1], reveal[2])).isEqualTo(2);
        assertThat(retentionService.purgeOldBlockedEmails()).isZero();
        assertThat(retentionService.purgeOldRevealLogs()).isZero();
    }

    // ── 5·6. 탈퇴 1년 뒤 동의 기록 삭제, 정지 이유 비우기 ──

    private void agreement(Member m) {
        jdbcTemplate.update("INSERT INTO member_agreement (member_no, agreement_type, agreement_version, agree_date) VALUES (?, 'TERMS_OF_SERVICE', 'v1', ?)",
                m.getMemberNo(), NOW.minusYears(3));
    }

    @Test
    void 탈퇴_1년_지난_회원의_동의_기록을_지우고_정지_이유를_비운다() {
        Member old = withdrawn(YEAR_AGO.minusSeconds(1));
        Member edge = withdrawn(YEAR_AGO);
        Member recent = withdrawn(YEAR_AGO.plusSeconds(1));
        Member active = member();
        jdbcTemplate.update("UPDATE member SET status = 'SUSPENDED', status_reason = 'ADMIN' WHERE member_no = ?", active.getMemberNo());
        for (Member m : List.of(old, edge, recent, active)) agreement(m);

        assertThat(retentionService.purgeWithdrawnAgreements()).isGreaterThanOrEqualTo(1);
        assertThat(retentionService.clearWithdrawnStatusReasons()).isGreaterThanOrEqualTo(1);

        assertThat(count("SELECT COUNT(*) FROM member_agreement WHERE member_no = ?", old.getMemberNo())).isZero();
        for (Member m : List.of(edge, recent, active)) {
            assertThat(count("SELECT COUNT(*) FROM member_agreement WHERE member_no = ?", m.getMemberNo())).isEqualTo(1);
        }
        assertThat(jdbcTemplate.queryForObject("SELECT status_reason FROM member WHERE member_no = ?", String.class, old.getMemberNo())).isNull();
        // 회원 번호·탈퇴 시각은 남김
        assertThat(count("SELECT COUNT(*) FROM member WHERE member_no = ? AND withdraw_date IS NOT NULL", old.getMemberNo())).isEqualTo(1);
        for (Member m : List.of(edge, recent, active)) {
            assertThat(jdbcTemplate.queryForObject("SELECT status_reason FROM member WHERE member_no = ?", String.class, m.getMemberNo())).isEqualTo("ADMIN");
        }
        assertThat(retentionService.purgeWithdrawnAgreements()).isZero();
        assertThat(retentionService.clearWithdrawnStatusReasons()).isZero();
    }

    // ── 7. 하루 사용 횟수 (30일) ──

    @Test
    void 삼십일_지난_하루_사용_횟수를_지운다() {
        Member m = member();
        LocalDate today = NOW.toLocalDate();
        for (int days : new int[]{31, 30, 29}) {
            jdbcTemplate.update("INSERT INTO member_daily_usage (usage_date, member_no, feature, call_count) VALUES (?, ?, ?, 1)", today.minusDays(days), m.getMemberNo(), MARK);
        }

        assertThat(retentionService.purgeOldDailyUsage()).isGreaterThanOrEqualTo(1);

        assertThat(jdbcTemplate.queryForList("SELECT usage_date FROM member_daily_usage WHERE member_no = ? ORDER BY usage_date", LocalDate.class, m.getMemberNo()))
                .containsExactly(today.minusDays(30), today.minusDays(29));
        assertThat(retentionService.purgeOldDailyUsage()).isZero();
    }

    // ── 1·8. 예전에 탈퇴한 회원의 차단·익명 번호 ──

    @Test
    void 이미_탈퇴한_회원의_차단과_익명_번호를_지운다() {
        Member gone = withdrawn(NOW.minusDays(3));
        Member a = member(), b = member();
        jdbcTemplate.update("INSERT INTO member_block (member_no, blocked_member_no, reg_date) VALUES (?, ?, NOW(6)), (?, ?, NOW(6)), (?, ?, NOW(6))",
                gone.getMemberNo(), a.getMemberNo(), a.getMemberNo(), gone.getMemberNo(), a.getMemberNo(), b.getMemberNo());
        Board board = new Board();
        board.setTitle("t");
        board.setContent("c");
        board.setMember(a);
        long boardId = boardRepository.save(board).getBoardId();
        boards.add(boardId);
        jdbcTemplate.update("INSERT INTO board_anonymous (board_id, member_no, anonymous_no) VALUES (?, ?, 1), (?, ?, 2)", boardId, gone.getMemberNo(), boardId, b.getMemberNo());

        assertThat(retentionService.purgeWithdrawnBlocks()).isGreaterThanOrEqualTo(2);
        assertThat(retentionService.purgeWithdrawnAnonymousNos()).isGreaterThanOrEqualTo(1);

        assertThat(count("SELECT COUNT(*) FROM member_block WHERE member_no = ? OR blocked_member_no = ?", gone.getMemberNo(), gone.getMemberNo())).isZero();
        assertThat(count("SELECT COUNT(*) FROM member_block WHERE member_no = ? AND blocked_member_no = ?", a.getMemberNo(), b.getMemberNo())).isEqualTo(1);
        assertThat(jdbcTemplate.queryForList("SELECT member_no FROM board_anonymous WHERE board_id = ?", Long.class, boardId)).containsExactly(b.getMemberNo());
        assertThat(retentionService.purgeWithdrawnBlocks()).isZero();
        assertThat(retentionService.purgeWithdrawnAnonymousNos()).isZero();
    }

    // ── 9. 처리한 신고 (1년), 처리한 학교 추가 요청 (90일) ──

    @Test
    void 처리_후_기간이_지난_신고와_학교_요청만_지우고_대기_중인_것은_남긴다() {
        Member m = member();
        LocalDateTime[] reportAt = {YEAR_AGO.minusSeconds(1), YEAR_AGO, YEAR_AGO.plusSeconds(1)};
        long[] reports = new long[3];
        for (int i = 0; i < 3; i++) {
            reports[i] = insert("INSERT INTO report (target_type, target_id, member_no, reason, detail, status, handled_date, reg_date) VALUES ('BOARD', ?, ?, 'SPAM', ?, 'HANDLED', ?, ?)",
                    900_000_000L + i, m.getMemberNo(), MARK, reportAt[i], NOW.minusYears(2));
        }
        long pending = insert("INSERT INTO report (target_type, target_id, member_no, reason, detail, status, reg_date) VALUES ('BOARD', 900000009, ?, 'SPAM', ?, 'PENDING', ?)",
                m.getMemberNo(), MARK, NOW.minusYears(2));

        LocalDateTime edge = NOW.minusDays(90);
        LocalDateTime[] reqAt = {edge.minusSeconds(1), edge, edge.plusSeconds(1)};
        long[] requests = new long[3];
        for (int i = 0; i < 3; i++) {
            requests[i] = insert("INSERT INTO school_domain_request (domain, member_no, status, handled_date, reg_date) VALUES (?, ?, 'IGNORED', ?, ?)",
                    "r" + i + "." + MARK, m.getMemberNo(), reqAt[i], NOW.minusYears(1));
        }
        long pendingReq = insert("INSERT INTO school_domain_request (domain, member_no, status, reg_date) VALUES (?, ?, 'PENDING', ?)",
                "p." + MARK, m.getMemberNo(), NOW.minusYears(1));

        assertThat(retentionService.purgeHandledReports()).isGreaterThanOrEqualTo(1);
        assertThat(retentionService.purgeHandledDomainRequests()).isGreaterThanOrEqualTo(1);

        assertThat(count("SELECT COUNT(*) FROM report WHERE report_id = ?", reports[0])).isZero();
        assertThat(count("SELECT COUNT(*) FROM report WHERE report_id IN (?, ?, ?)", reports[1], reports[2], pending)).isEqualTo(3);
        assertThat(count("SELECT COUNT(*) FROM school_domain_request WHERE school_domain_request_id = ?", requests[0])).isZero();
        assertThat(count("SELECT COUNT(*) FROM school_domain_request WHERE school_domain_request_id IN (?, ?, ?)", requests[1], requests[2], pendingReq)).isEqualTo(3);
        assertThat(retentionService.purgeHandledReports()).isZero();
        assertThat(retentionService.purgeHandledDomainRequests()).isZero();
    }
}
