package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.MeetingWarning;

import java.time.LocalDateTime;
import java.util.List;

public interface MeetingWarningRepository extends JpaRepository<MeetingWarning, Long> {

    boolean existsByMemberNoAndMeetingMatchIdAndReason(Long memberNo, Long meetingMatchId, String reason);

    // 경고 넣기 (U5-4): UNIQUE(회원, 매칭, 이유) + IGNORE → 두 신고자가 동시에 확정시켜도 한 줄만. 1 = 새로 넣음
    @Modifying
    @Query(nativeQuery = true, value = "INSERT IGNORE INTO meeting_warning (member_no, reason, `count`, meeting_match_id, reg_date) "
            + "VALUES (:memberNo, :reason, :count, :matchId, :now)")
    int insertIgnore(@Param("memberNo") Long memberNo, @Param("reason") String reason, @Param("count") int count,
                     @Param("matchId") Long matchId, @Param("now") LocalDateTime now);

    // 유효한 경고 합 (since 이후, 관리자가 취소한 것 제외)
    @Query("SELECT COALESCE(SUM(w.count), 0) FROM MeetingWarning w WHERE w.memberNo = :memberNo AND w.regDate >= :since AND w.canceledDate IS NULL")
    long sumActive(@Param("memberNo") Long memberNo, @Param("since") LocalDateTime since);

    List<MeetingWarning> findByMemberNoOrderByRegDateDesc(Long memberNo);

    List<MeetingWarning> findByMeetingMatchIdOrderByRegDate(Long meetingMatchId);

    @Query("SELECT COUNT(w) > 0 FROM MeetingWarning w WHERE w.meetingMatchId = :matchId AND w.reason = :reason")
    boolean existsByMatchAndReason(@Param("matchId") Long matchId, @Param("reason") String reason);

    // 제한 계산용: 관리자가 취소하지 않은 경고, 받은 순서대로 (since 이후만 보면 충분: 제한 30일 + 창 90일)
    @Query("SELECT w FROM MeetingWarning w WHERE w.memberNo = :memberNo AND w.canceledDate IS NULL AND w.regDate >= :since ORDER BY w.regDate, w.meetingWarningId")
    List<MeetingWarning> findActiveSince(@Param("memberNo") Long memberNo, @Param("since") LocalDateTime since);

    // 관리자 경고 목록: 최근부터 (회원 번호를 주면 그 회원만)
    @Query("SELECT w FROM MeetingWarning w WHERE (:memberNo IS NULL OR w.memberNo = :memberNo) ORDER BY w.regDate DESC, w.meetingWarningId DESC")
    List<MeetingWarning> findForAdmin(@Param("memberNo") Long memberNo, org.springframework.data.domain.Pageable page);

    // 관리자가 잘못된 경고를 취소 (한 번만)
    @Modifying(clearAutomatically = true)
    @Query("UPDATE MeetingWarning w SET w.canceledDate = :now WHERE w.meetingWarningId = :id AND w.canceledDate IS NULL")
    int cancel(@Param("id") Long id, @Param("now") LocalDateTime now);

    // 보관 기간 (U8): 모임 시각이 cutoff보다 이전인 매칭의 경고 + 매칭이 없는 경고는 받은 시각 기준
    @Modifying
    @Query("DELETE FROM MeetingWarning w WHERE w.meetingMatchId IN (SELECT mm.meetingMatchId FROM MeetingMatch mm WHERE mm.meeting.meetAt < :cutoff) "
            + "OR (w.meetingMatchId IS NULL AND w.regDate < :cutoff)")
    int deleteOld(@Param("cutoff") LocalDateTime cutoff);
}
