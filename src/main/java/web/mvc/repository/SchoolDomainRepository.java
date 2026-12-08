package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import web.mvc.domain.SchoolDomain;

import java.util.List;

public interface SchoolDomainRepository extends JpaRepository<SchoolDomain, Long> {

    boolean existsByDomain(String domain);

    // 메일 도메인 판별용: 사용 중인 학교의 도메인 전부 (학교까지 한 번에)
    @Query("SELECT d FROM SchoolDomain d JOIN FETCH d.school s WHERE s.active = true")
    List<SchoolDomain> findAllOfActiveSchools();
}
