package web.mvc.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.Meeting;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface MeetingRepository extends JpaRepository<Meeting, Long> {

    boolean existsByAutoKey(String autoKey);

    // 신청·취소·매칭은 이 모임(풀) 행을 잠그고 차례로 (U5-2 동시성 ①). 다른 모임은 막히지 않음
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM Meeting m WHERE m.meetingId = :id")
    java.util.Optional<Meeting> findForUpdate(@Param("id") Long id);

    // 관리자 목록: 상태별 (학교까지 한 번에), 만나는 시각·종류·형태 순
    @Query("SELECT DISTINCT m FROM Meeting m LEFT JOIN FETCH m.schools WHERE m.status = :status ORDER BY m.meetAt, m.kind, m.teamSize")
    List<Meeting> findByStatusForAdmin(@Param("status") String status);

    // 관리자 기본 목록: 지난주부터 (끝·취소 포함)
    @Query("SELECT DISTINCT m FROM Meeting m LEFT JOIN FETCH m.schools WHERE m.weekStart >= :from ORDER BY m.meetAt, m.kind, m.teamSize")
    List<Meeting> findFromWeekForAdmin(@Param("from") LocalDate from);

    // 사용자 목록: 우리 학교가 들어간 모집 중 모임
    @Query("SELECT DISTINCT m FROM Meeting m JOIN m.schools s LEFT JOIN FETCH m.schools "
            + "WHERE s.schoolId = :schoolId AND m.kind = :kind AND m.status = 'OPEN' ORDER BY m.meetAt, m.teamSize")
    List<Meeting> findOpenBySchool(@Param("schoolId") Long schoolId, @Param("kind") String kind);

    // 상태 전환 (조건부 UPDATE: 여러 번 돌아도 한 번만 바뀜)
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Meeting m SET m.status = 'CLOSED', m.modDate = :now WHERE m.status = 'OPEN' AND m.applyEnd <= :now")
    int closeExpired(@Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Meeting m SET m.status = 'DONE', m.modDate = :now WHERE m.status = 'CLOSED' AND m.endAt <= :now")
    int finishEnded(@Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Meeting m SET m.status = 'CANCELED', m.modDate = :now WHERE m.status = 'DRAFT' AND m.applyEnd <= :now")
    int cancelUnapprovedDrafts(@Param("now") LocalDateTime now);
}
