package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.MeetingNoShowReport;

import java.time.LocalDateTime;
import java.util.List;

public interface MeetingNoShowReportRepository extends JpaRepository<MeetingNoShowReport, Long> {

    // 같은 신고자가 같은 대상을 두 번 신고해도 한 줄만 (UNIQUE + IGNORE, 동시에 눌러도 예외 없음). 1 = 새로 넣음
    @Modifying
    @Query(nativeQuery = true, value = "INSERT IGNORE INTO meeting_noshow_report (meeting_match_id, reporter_member_no, target_member_no, reg_date) "
            + "VALUES (:matchId, :reporterNo, :targetNo, :now)")
    int insertIgnore(@Param("matchId") Long matchId, @Param("reporterNo") Long reporterNo, @Param("targetNo") Long targetNo, @Param("now") LocalDateTime now);

    // 대상을 신고한 서로 다른 사람 수
    @Query("SELECT COUNT(DISTINCT r.reporterMemberNo) FROM MeetingNoShowReport r WHERE r.meetingMatchId = :matchId AND r.targetMemberNo = :targetNo")
    long countReporters(@Param("matchId") Long matchId, @Param("targetNo") Long targetNo);

    // 내가 이 매칭에서 신고한 대상 (화면에서 "신고함" 표시)
    @Query("SELECT r.targetMemberNo FROM MeetingNoShowReport r WHERE r.meetingMatchId = :matchId AND r.reporterMemberNo = :reporterNo")
    List<Long> findTargetsByReporter(@Param("matchId") Long matchId, @Param("reporterNo") Long reporterNo);

    List<MeetingNoShowReport> findByMeetingMatchIdOrderByRegDate(Long meetingMatchId);

    boolean existsByMeetingMatchId(Long meetingMatchId);

    // 관리자 숫자 목록: 매칭별 신고 수·신고자 수·대상 수 (누가인지는 안 보임)
    @Query("SELECT r.meetingMatchId, COUNT(r), COUNT(DISTINCT r.reporterMemberNo), COUNT(DISTINCT r.targetMemberNo), MAX(r.regDate) "
            + "FROM MeetingNoShowReport r GROUP BY r.meetingMatchId ORDER BY MAX(r.regDate) DESC")
    List<Object[]> summarizeByMatch();

    // 보관 기간 (U8): 모임 시각이 cutoff보다 이전인 매칭의 노쇼 신고
    @Modifying
    @Query("DELETE FROM MeetingNoShowReport r WHERE r.meetingMatchId IN (SELECT mm.meetingMatchId FROM MeetingMatch mm WHERE mm.meeting.meetAt < :cutoff)")
    int deleteOfOldMatches(@Param("cutoff") LocalDateTime cutoff);
}
