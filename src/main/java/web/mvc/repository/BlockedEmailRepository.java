package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.BlockedEmail;

import java.time.LocalDateTime;

public interface BlockedEmailRepository extends JpaRepository<BlockedEmail, Long> {

    boolean existsByEmailHash(String emailHash);

    // 보관 기간 (U8): cutoff보다 이전에 차단한 메일 해시
    @Modifying
    @Query("DELETE FROM BlockedEmail b WHERE b.regDate < :cutoff")
    int deleteOld(@Param("cutoff") LocalDateTime cutoff);
}
