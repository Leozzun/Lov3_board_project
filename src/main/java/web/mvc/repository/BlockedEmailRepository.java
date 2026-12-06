package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import web.mvc.domain.BlockedEmail;

public interface BlockedEmailRepository extends JpaRepository<BlockedEmail, Long> {

    boolean existsByEmailHash(String emailHash);
}
