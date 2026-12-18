package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.TimetableCatalogHidden;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TimetableCatalogHiddenRepository extends JpaRepository<TimetableCatalogHidden, Long> {

    @Query("SELECT h FROM TimetableCatalogHidden h WHERE h.kind = :kind AND h.schoolId = :schoolId AND h.year = :year AND h.term = :term "
            + "AND h.departmentKey = :departmentKey AND h.contentKey = :contentKey")
    Optional<TimetableCatalogHidden> findOne(@Param("kind") String kind, @Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term,
                                             @Param("departmentKey") String departmentKey, @Param("contentKey") String contentKey);

    // 관리자 화면: 그 학교·학기에 숨긴 것 (최근 것 먼저)
    @Query("SELECT h FROM TimetableCatalogHidden h WHERE h.schoolId = :schoolId AND h.year = :year AND h.term = :term "
            + "ORDER BY h.hiddenDate DESC, h.timetableCatalogHiddenId DESC")
    List<TimetableCatalogHidden> findAllOfSemester(@Param("schoolId") Long schoolId, @Param("year") int year, @Param("term") String term);

    // 보관 기간: 숨긴 지 1년 지난 기록
    @Modifying
    @Query("DELETE FROM TimetableCatalogHidden h WHERE h.hiddenDate < :cutoff")
    int deleteOld(@Param("cutoff") LocalDateTime cutoff);

    // 비교값 규칙을 바꾼 뒤: 새 값으로 옮기고 남은 옛 기록
    @Modifying
    @Query("DELETE FROM TimetableCatalogHidden h WHERE h.keyVersion <> :version")
    int deleteOtherVersions(@Param("version") int version);
}
