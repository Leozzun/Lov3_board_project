package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.MeetingWarning;

import java.time.LocalDateTime;
import java.util.List;

public interface MeetingWarningRepository extends JpaRepository<MeetingWarning, Long> {

    boolean existsByMemberNoAndMeetingMatchIdAndReason(Long memberNo, Long meetingMatchId, String reason);

    // 유효한 경고 합 (since 이후, 관리자가 취소한 것 제외). 3회 제한 적용은 U5-4
    @Query("SELECT COALESCE(SUM(w.count), 0) FROM MeetingWarning w WHERE w.memberNo = :memberNo AND w.regDate >= :since AND w.canceledDate IS NULL")
    long sumActive(@Param("memberNo") Long memberNo, @Param("since") LocalDateTime since);

    List<MeetingWarning> findByMemberNoOrderByRegDateDesc(Long memberNo);
}
