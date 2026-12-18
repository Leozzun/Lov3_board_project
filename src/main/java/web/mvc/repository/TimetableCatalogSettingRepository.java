package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.TimetableCatalogSetting;

public interface TimetableCatalogSettingRepository extends JpaRepository<TimetableCatalogSetting, Long> {

    // 지표: "쓰지 않기"를 켠 회원 수 (학교는 회원의 지금 학교, schoolId가 null이면 전체)
    @Query("SELECT COUNT(s) FROM TimetableCatalogSetting s, Member m WHERE m.memberNo = s.memberNo AND s.excluded = true "
            + "AND (:schoolId IS NULL OR m.school.schoolId = :schoolId)")
    long countExcluded(@Param("schoolId") Long schoolId);

    @Modifying
    @Query("DELETE FROM TimetableCatalogSetting s WHERE s.memberNo = :memberNo")
    int deleteByMemberNo(@Param("memberNo") Long memberNo);
}
