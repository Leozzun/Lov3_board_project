package web.mvc.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

// @Scheduled 작업 사용 (5단계 본인확인 만료, 이후 코스 마감 매칭)
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
