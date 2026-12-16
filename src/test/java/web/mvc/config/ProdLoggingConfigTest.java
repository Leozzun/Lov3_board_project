package web.mvc.config;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

// 운영 로그 (2026-12-16): prod 설정에 DEBUG·TRACE 로그 수준이 없어야 함 (Security FilterChainProxy가 요청마다 찍히던 것)
class ProdLoggingConfigTest {

    @Test
    void prod_설정의_로그_수준은_INFO_이상() throws Exception {
        Properties prod = new Properties();
        try (InputStream in = getClass().getResourceAsStream("/application-prod.properties")) {
            prod.load(in);
        }
        assertThat(prod.getProperty("logging.level.org.springframework.security")).isEqualTo("INFO");
        prod.stringPropertyNames().stream().filter(k -> k.startsWith("logging.level."))
                .forEach(k -> assertThat(prod.getProperty(k).strip().toUpperCase()).as(k).isNotIn("DEBUG", "TRACE", "ALL"));
    }
}
