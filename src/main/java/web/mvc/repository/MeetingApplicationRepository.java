package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.MeetingApplication;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface MeetingApplicationRepository extends JpaRepository<MeetingApplication, Long> {

    // 매칭 후보: 그 모임의 짝 찾는 중 신청 (정상 회원만), 신청 순서대로
    @Query("SELECT a FROM MeetingApplication a JOIN FETCH a.member m WHERE a.meeting.meetingId = :meetingId AND a.status = 'WAITING' "
            + "AND m.status = 'ACTIVE' ORDER BY a.applyDate, a.meetingApplicationId")
    List<MeetingApplication> findWaitingForMatch(@Param("meetingId") Long meetingId);

    // 학과 비교값 채우기·다시 계산 (U4-7): 짝을 찾는 중인 신청만 (끝난 매칭은 건드리지 않음). schoolId가 null이면 모든 학교
    @Query("SELECT DISTINCT a.meeting.meetingId FROM MeetingApplication a WHERE a.status = 'WAITING' AND a.department IS NOT NULL "
            + "AND (:schoolId IS NULL OR a.schoolId = :schoolId) AND (:onlyMissing = false OR a.departmentKey IS NULL) ORDER BY a.meeting.meetingId")
    List<Long> findMeetingsWithWaitingDepartment(@Param("schoolId") Long schoolId, @Param("onlyMissing") boolean onlyMissing);

    @Query("SELECT a FROM MeetingApplication a JOIN FETCH a.member WHERE a.meeting.meetingId = :meetingId AND a.status = 'WAITING' AND a.department IS NOT NULL "
            + "AND (:schoolId IS NULL OR a.schoolId = :schoolId) AND (:onlyMissing = false OR a.departmentKey IS NULL)")
    List<MeetingApplication> findWaitingWithDepartment(@Param("meetingId") Long meetingId, @Param("schoolId") Long schoolId, @Param("onlyMissing") boolean onlyMissing);

    // 성별 정원: 짝이 없는 WAITING만 셈
    long countByMeeting_MeetingIdAndStatusAndGender(Long meetingId, String status, String gender);

    // 한 사람 한 주에 하나 (DB UNIQUE가 최종 방어, 이건 친절한 안내용)
    @Query("SELECT COUNT(a) > 0 FROM MeetingApplication a WHERE a.member.memberNo = :memberNo AND a.weekStart = :weekStart AND a.status IN ('WAITING', 'MATCHED')")
    boolean existsActiveInWeek(@Param("memberNo") Long memberNo, @Param("weekStart") LocalDate weekStart);

    // 이번 주에 매칭 후 본인이 취소한 신청이 있으면 그 주는 다시 신청 못 함 (U5-4)
    @Query("SELECT COUNT(a) > 0 FROM MeetingApplication a WHERE a.member.memberNo = :memberNo AND a.weekStart = :weekStart "
            + "AND a.status = 'CANCELED' AND a.cancelReason = 'MATCH_LEFT'")
    boolean existsLeftInWeek(@Param("memberNo") Long memberNo, @Param("weekStart") LocalDate weekStart);

    // 매칭: 아직 WAITING인 것만 MATCHED로 (바뀐 행 수가 사람 수와 다르면 서비스가 롤백)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE MeetingApplication a SET a.status = 'MATCHED', a.meetingMatchId = :matchId, a.modDate = :now "
            + "WHERE a.meetingApplicationId IN :ids AND a.status = 'WAITING'")
    int markMatched(@Param("ids") Collection<Long> ids, @Param("matchId") Long matchId, @Param("now") LocalDateTime now);

    // 짝 전 본인 취소 (조건부)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE MeetingApplication a SET a.status = 'CANCELED', a.cancelReason = :reason, a.modDate = :now "
            + "WHERE a.meetingApplicationId = :id AND a.status = 'WAITING'")
    int cancelWaiting(@Param("id") Long id, @Param("reason") String reason, @Param("now") LocalDateTime now);

    // 관리자가 모임 취소 → 그 모임의 짝 찾는 중 신청 모두 취소
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE MeetingApplication a SET a.status = 'CANCELED', a.cancelReason = :reason, a.modDate = :now "
            + "WHERE a.meeting.meetingId = :meetingId AND a.status = 'WAITING'")
    int cancelWaitingByMeeting(@Param("meetingId") Long meetingId, @Param("reason") String reason, @Param("now") LocalDateTime now);

    // 마감(기본 모임 이틀 전)까지 짝이 안 생긴 신청 → EXPIRED (조건부, 여러 번 돌아도 한 번만)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE MeetingApplication a SET a.status = 'EXPIRED', a.cancelReason = 'NO_MATCH', a.modDate = :now "
            + "WHERE a.status = 'WAITING' AND a.meeting.meetingId IN (SELECT m.meetingId FROM Meeting m WHERE m.applyEnd <= :now)")
    int expireUnmatched(@Param("now") LocalDateTime now);

    // 내 신청 (모임이 끝난 지 7일 안), 최근 것부터
    @Query("SELECT a FROM MeetingApplication a JOIN FETCH a.meeting m WHERE a.member.memberNo = :memberNo AND m.endAt >= :since "
            + "ORDER BY a.applyDate DESC")
    List<MeetingApplication> findMine(@Param("memberNo") Long memberNo, @Param("since") LocalDateTime since);

    // 신청 인원: 그 모임의 WAITING을 성별·학과·학교별로 [gender, department, schoolId, count, departmentKey]
    @Query("SELECT a.gender, a.department, a.schoolId, COUNT(a), a.departmentKey FROM MeetingApplication a "
            + "WHERE a.meeting.meetingId = :meetingId AND a.status = 'WAITING' GROUP BY a.gender, a.department, a.schoolId, a.departmentKey")
    List<Object[]> countWaitingGroups(@Param("meetingId") Long meetingId);

    // 관리자 숫자: 상태별 [status, count]
    @Query("SELECT a.status, COUNT(a) FROM MeetingApplication a WHERE a.meeting.meetingId = :meetingId GROUP BY a.status")
    List<Object[]> countByStatus(@Param("meetingId") Long meetingId);

    // dev 신청 목록 (운영 화면에서는 쓰지 않음)
    @Query("SELECT a FROM MeetingApplication a JOIN FETCH a.member WHERE a.meeting.meetingId = :meetingId ORDER BY a.applyDate, a.meetingApplicationId")
    List<MeetingApplication> findAllForDev(@Param("meetingId") Long meetingId);

    // 매칭 취소 뒤: 그 매칭의 MATCHED 신청을 짝 찾는 중으로 되돌림 (처음 신청 시각 그대로, U5-3)
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE MeetingApplication a SET a.status = 'WAITING', a.meetingMatchId = NULL, a.modDate = :now "
            + "WHERE a.meetingMatchId = :matchId AND a.status = 'MATCHED' AND a.member.memberNo IN (:memberNos)")
    int repool(@Param("matchId") Long matchId, @Param("memberNos") Collection<Long> memberNos, @Param("now") LocalDateTime now);

    // 매칭 취소 뒤: 그 매칭의 MATCHED 신청을 취소 (대표 LINK_MISSED, 이틀 전이 지난 나머지 MATCH_CANCELED)
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE MeetingApplication a SET a.status = 'CANCELED', a.cancelReason = :reason, a.modDate = :now "
            + "WHERE a.meetingMatchId = :matchId AND a.status = 'MATCHED' AND a.member.memberNo IN (:memberNos)")
    int cancelMatched(@Param("matchId") Long matchId, @Param("memberNos") Collection<Long> memberNos, @Param("reason") String reason,
                      @Param("now") LocalDateTime now);

    // 보관 기간 (U8): 모임 시각이 cutoff보다 이전인 모임의 신청 (모임 행은 남김)
    @Modifying
    @Query("DELETE FROM MeetingApplication a WHERE a.meeting.meetingId IN (SELECT mt.meetingId FROM Meeting mt WHERE mt.meetAt < :cutoff)")
    int deleteOfOldMeetings(@Param("cutoff") LocalDateTime cutoff);
}
