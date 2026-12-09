package web.mvc.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import web.mvc.domain.AnonymousRevealLog;

import java.util.List;

// 익명 작성자 확인 기록: 서비스는 저장·조회만 (지우는 API 없음)
public interface AnonymousRevealLogRepository extends JpaRepository<AnonymousRevealLog, Long> {

    List<AnonymousRevealLog> findAllByOrderByAnonymousRevealLogIdDesc(Pageable pageable);
}
