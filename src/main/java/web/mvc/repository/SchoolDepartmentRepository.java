package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import web.mvc.domain.SchoolDepartment;

import java.util.List;
import java.util.Optional;

public interface SchoolDepartmentRepository extends JpaRepository<SchoolDepartment, Long> {

    List<SchoolDepartment> findBySchoolSchoolIdOrderByDepartmentNameAsc(Long schoolId);

    Optional<SchoolDepartment> findBySchoolSchoolIdAndNameKey(Long schoolId, String nameKey);

    Optional<SchoolDepartment> findBySchoolDepartmentIdAndSchoolSchoolId(Long schoolDepartmentId, Long schoolId);

    // 회원 학과 목록: 숨기지 않은 것만, 이름순
    List<SchoolDepartment> findBySchoolSchoolIdAndHiddenFalseOrderByDepartmentNameAsc(Long schoolId);
}
