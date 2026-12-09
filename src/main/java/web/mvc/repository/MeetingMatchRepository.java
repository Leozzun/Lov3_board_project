package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.MeetingMatch;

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

    // 이전에 같은 매칭에 있던 두 사람 (취소된 매칭 포함 → 다시 풀로 돌아가도 같은 사람끼리 바로 다시 묶이지 않음) [작은 번호, 큰 번호]
    @Query(value = "SELECT a.member_no, b.member_no FROM meeting_match_member a JOIN meeting_match_member b "
            + "ON a.meeting_match_id = b.meeting_match_id AND a.member_no < b.member_no "
            + "WHERE a.member_no IN (:ids) AND b.member_no IN (:ids)", nativeQuery = true)
    List<Object[]> findPreviousPairs(@Param("ids") Collection<Long> ids);
}
