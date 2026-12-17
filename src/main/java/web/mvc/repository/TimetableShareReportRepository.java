package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.TimetableShareReport;

import java.time.LocalDateTime;

public interface TimetableShareReportRepository extends JpaRepository<TimetableShareReport, Long> {

    String GROUP = "r.schoolId = :schoolId AND r.year = :year AND r.term = :term AND r.departmentKey = :departmentKey AND r.shareHash = :hash ";

    // 처리된 신고도 포함 (같은 묶음은 회원당 1번)
    @Query("SELECT COUNT(r) > 0 FROM TimetableShareReport r WHERE " + GROUP + "AND r.memberNo = :memberNo")
    boolean existsOfMember(@Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term,
                           @Param("departmentKey") String departmentKey, @Param("hash") String hash, @Param("memberNo") Long memberNo);

    @Query("SELECT COUNT(r) FROM TimetableShareReport r WHERE " + GROUP + "AND r.status = 'PENDING'")
    long countPending(@Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term,
                      @Param("departmentKey") String departmentKey, @Param("hash") String hash);

    @Modifying
    @Query("UPDATE TimetableShareReport r SET r.status = 'HANDLED' WHERE " + GROUP + "AND r.status = 'PENDING'")
    int handleGroup(@Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term,
                    @Param("departmentKey") String departmentKey, @Param("hash") String hash);

    @Modifying
    @Query("DELETE FROM TimetableShareReport r WHERE r.memberNo = :memberNo")
    int deleteByMemberNo(@Param("memberNo") Long memberNo);

    // 보관 기간: 신고한 지 1년 지난 것 (처리 여부와 상관없이)
    @Modifying
    @Query("DELETE FROM TimetableShareReport r WHERE r.regDate < :cutoff")
    int deleteOld(@Param("cutoff") LocalDateTime cutoff);
}
