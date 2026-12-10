package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import web.mvc.domain.MeetingMatchAccessLog;

import java.util.List;

public interface MeetingMatchAccessLogRepository extends JpaRepository<MeetingMatchAccessLog, Long> {

    List<MeetingMatchAccessLog> findTop200ByOrderByRegDateDesc();
}
