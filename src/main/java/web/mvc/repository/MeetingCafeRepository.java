package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.MeetingCafe;

import java.util.List;

public interface MeetingCafeRepository extends JpaRepository<MeetingCafe, MeetingCafe.Key> {

    List<MeetingCafe> findByMeetingIdOrderBySortOrder(Long meetingId);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM MeetingCafe c WHERE c.meetingId = :meetingId")
    int deleteByMeeting(@Param("meetingId") Long meetingId);

    // 같은 기준 학교·같은 주(만나는 날 기준 월~일)의 다른 모임이 이미 받아 둔 추천 → 다시 조회하지 않고 씀
    @Query("SELECT c FROM MeetingCafe c, Meeting m JOIN m.schools s WHERE c.meetingId = m.meetingId AND m.meetingId <> :meetingId "
            + "AND s.schoolId = :schoolId AND m.meetAt >= :from AND m.meetAt < :to ORDER BY c.meetingId, c.sortOrder")
    List<MeetingCafe> findSharedInWeek(@Param("meetingId") Long meetingId, @Param("schoolId") Long schoolId,
                                       @Param("from") java.time.LocalDateTime from, @Param("to") java.time.LocalDateTime to);
}
