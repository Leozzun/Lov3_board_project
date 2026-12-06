package web.mvc.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

// 현재 시각을 빈으로 주입 → 테스트에서 시간을 고정·이동할 수 있음 (만료, 재발송 간격 등)
@Configuration
public class TimeConfig {

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
