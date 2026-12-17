package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.TimetableShareHidden;

import java.time.LocalDateTime;
import java.util.Optional;

public interface TimetableShareHiddenRepository extends JpaRepository<TimetableShareHidden, Long> {

    @Query("SELECT h FROM TimetableShareHidden h WHERE h.schoolId = :schoolId AND h.year = :year AND h.term = :term "
            + "AND h.departmentKey = :departmentKey AND h.shareHash = :hash")
    Optional<TimetableShareHidden> findGroup(@Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term,
                                             @Param("departmentKey") String departmentKey, @Param("hash") String hash);

    // 보관 기간: 숨긴 지 1년 지난 기록 (학기 행의 숨김 표시는 DB FK ON DELETE SET NULL로 같이 풀림)
    @Modifying
    @Query("DELETE FROM TimetableShareHidden h WHERE h.hiddenDate < :cutoff")
    int deleteOld(@Param("cutoff") LocalDateTime cutoff);
}
