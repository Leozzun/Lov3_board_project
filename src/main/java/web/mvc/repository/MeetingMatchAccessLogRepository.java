package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.MeetingMatchAccessLog;

import java.time.LocalDateTime;
import java.util.List;

public interface MeetingMatchAccessLogRepository extends JpaRepository<MeetingMatchAccessLog, Long> {

    List<MeetingMatchAccessLog> findTop200ByOrderByRegDateDesc();

    // 보관 기간 (U8): 모임 시각이 cutoff보다 이전인 매칭의 관리자 열람 기록
    @Modifying
    @Query("DELETE FROM MeetingMatchAccessLog l WHERE l.meetingMatchId IN (SELECT mm.meetingMatchId FROM MeetingMatch mm WHERE mm.meeting.meetAt < :cutoff)")
    int deleteOfOldMatches(@Param("cutoff") LocalDateTime cutoff);
}
