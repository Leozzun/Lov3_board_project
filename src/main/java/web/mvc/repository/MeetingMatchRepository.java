package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.MeetingMatch;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MeetingMatchRepository extends JpaRepository<MeetingMatch, Long> {

    @Query("SELECT DISTINCT mt FROM MeetingMatch mt JOIN FETCH mt.meeting LEFT JOIN FETCH mt.members mm LEFT JOIN FETCH mm.member WHERE mt.meetingMatchId = :id")
    Optional<MeetingMatch> findWithMembers(@Param("id") Long id);

    @Query("SELECT DISTINCT mt FROM MeetingMatch mt LEFT JOIN FETCH mt.members mm LEFT JOIN FETCH mm.member WHERE mt.meeting.meetingId = :meetingId ORDER BY mt.meetingMatchId")
    List<MeetingMatch> findByMeetingWithMembers(@Param("meetingId") Long meetingId);

    // 관리자 숫자: 상태별 [status, count]
    @Query("SELECT mt.status, COUNT(mt) FROM MeetingMatch mt WHERE mt.meeting.meetingId = :meetingId GROUP BY mt.status")
    List<Object[]> countByStatus(@Param("meetingId") Long meetingId);

    // 관리자 목록: 모임별 매칭 수 (취소된 매칭 포함). 0이면 취소 모임을 지울 수 있음
    @Query("SELECT mt.meeting.meetingId, COUNT(mt) FROM MeetingMatch mt WHERE mt.meeting.meetingId IN :ids GROUP BY mt.meeting.meetingId")
    List<Object[]> countByMeetingIds(@Param("ids") Collection<Long> ids);

    // 이전에 같은 매칭에 있던 두 사람 (취소된 매칭 포함 → 다시 풀로 돌아가도 같은 사람끼리 바로 다시 묶이지 않음) [작은 번호, 큰 번호]
    @Query(value = "SELECT a.member_no, b.member_no FROM meeting_match_member a JOIN meeting_match_member b "
            + "ON a.meeting_match_id = b.meeting_match_id AND a.member_no < b.member_no "
            + "WHERE a.member_no IN (:ids) AND b.member_no IN (:ids)", nativeQuery = true)
    List<Object[]> findPreviousPairs(@Param("ids") Collection<Long> ids);

    // 링크 마감이 지난 매칭 (U5-3 상태 작업)
    @Query("SELECT mt.meetingMatchId FROM MeetingMatch mt WHERE mt.status = 'PENDING_LINK' AND mt.linkDeadline <= :now ORDER BY mt.linkDeadline")
    List<Long> findLinkExpired(@Param("now") LocalDateTime now);

    // 마감 취소: 아직 링크를 안 올렸고 마감이 지났을 때만 (한 번만 처리) → 바뀐 행 수
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE MeetingMatch mt SET mt.status = 'CANCELED', mt.cancelReason = :reason, mt.cancelDate = :now, mt.modDate = :now "
            + "WHERE mt.meetingMatchId = :id AND mt.status = 'PENDING_LINK' AND mt.linkDeadline <= :now")
    int cancelLinkExpired(@Param("id") Long id, @Param("reason") String reason, @Param("now") LocalDateTime now);

    // 링크 등록: 마감 전, 아직 링크 전일 때만 CONFIRMED로 → 바뀐 행 수
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE MeetingMatch mt SET mt.status = 'CONFIRMED', mt.openChatUrl = :url, mt.linkDate = :now, mt.modDate = :now "
            + "WHERE mt.meetingMatchId = :id AND mt.status = 'PENDING_LINK' AND mt.linkDeadline > :now")
    int confirmLink(@Param("id") Long id, @Param("url") String url, @Param("now") LocalDateTime now);

    // 참가자 취소 (U5-4): 아직 살아 있는 매칭(링크 전·확정)일 때만 → 바뀐 행 수
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE MeetingMatch mt SET mt.status = 'CANCELED', mt.cancelReason = :reason, mt.cancelDate = :now, mt.modDate = :now "
            + "WHERE mt.meetingMatchId = :id AND mt.status IN ('PENDING_LINK', 'CONFIRMED')")
    int cancelActive(@Param("id") Long id, @Param("reason") String reason, @Param("now") LocalDateTime now);

    // 보관 기간 (U8): 모임 시각이 cutoff보다 이전인 매칭의 멤버 → 매칭 순서로 (신청·경고·노쇼·열람 기록을 먼저 지운 뒤)
    @Modifying
    @Query("DELETE FROM MeetingMatchMember x WHERE x.match.meetingMatchId IN (SELECT mm.meetingMatchId FROM MeetingMatch mm WHERE mm.meeting.meetAt < :cutoff)")
    int deleteMembersOfOldMatches(@Param("cutoff") LocalDateTime cutoff);

    @Modifying
    @Query("DELETE FROM MeetingMatch mt WHERE mt.meeting.meetingId IN (SELECT m.meetingId FROM Meeting m WHERE m.meetAt < :cutoff)")
    int deleteOld(@Param("cutoff") LocalDateTime cutoff);
}
