package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import web.mvc.domain.School;

import java.util.List;
import java.util.Optional;

public interface SchoolRepository extends JpaRepository<School, Long> {

    boolean existsBySchoolName(String schoolName);

    Optional<School> findBySchoolName(String schoolName);

    boolean existsBySchoolNameAndSchoolIdNot(String schoolName, Long schoolId);

    // 관리자 목록: 지역·도메인까지 한 번에, 이름순
    @Query("SELECT DISTINCT s FROM School s JOIN FETCH s.region LEFT JOIN FETCH s.domains ORDER BY s.schoolName")
    List<School> findAllForAdmin();

    // 매주 과팅 초안을 만들 학교 (U5-1): 사용 중 + 미팅 켬
    List<School> findByActiveTrueAndMeetingEnabledTrueOrderBySchoolId();
}
