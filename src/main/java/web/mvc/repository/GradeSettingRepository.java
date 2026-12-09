package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import web.mvc.domain.GradeSetting;

public interface GradeSettingRepository extends JpaRepository<GradeSetting, Long> {
}
