package web.mvc.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.AnonymousRevealLog;

import java.time.LocalDateTime;
import java.util.List;

// 익명 작성자 확인 기록: 서비스는 저장·조회만 (지우는 API 없음)
public interface AnonymousRevealLogRepository extends JpaRepository<AnonymousRevealLog, Long> {

    List<AnonymousRevealLog> findAllByOrderByAnonymousRevealLogIdDesc(Pageable pageable);

    // 보관 기간 (U8): cutoff보다 이전의 익명 작성자 확인 기록 (매일 정리 작업만 지움)
    @Modifying
    @Query("DELETE FROM AnonymousRevealLog l WHERE l.regDate < :cutoff")
    int deleteOld(@Param("cutoff") LocalDateTime cutoff);
}
