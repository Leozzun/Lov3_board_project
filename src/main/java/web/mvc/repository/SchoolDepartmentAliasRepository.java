package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import web.mvc.domain.SchoolDepartmentAlias;

import java.util.List;
import java.util.Optional;

public interface SchoolDepartmentAliasRepository extends JpaRepository<SchoolDepartmentAlias, Long> {

    Optional<SchoolDepartmentAlias> findBySchoolIdAndAliasKey(Long schoolId, String aliasKey);

    List<SchoolDepartmentAlias> findBySchoolIdAndSchoolDepartmentId(Long schoolId, Long schoolDepartmentId);
}
