package web.mvc.service;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

// 운영에 나가는 IP 발송 제한 기본값 (발표 때 같은 와이파이에서 여러 명이 가입해도 걸리지 않게)
class EmailVerificationConfigTest {

    @Test
    void IP_제한_기본값은_1시간_30번_24시간_100번() throws Exception {
        Properties props = PropertiesLoaderUtils.loadProperties(new ClassPathResource("application.properties"));

        assertThat(props.getProperty("email-verification.ip-hourly-limit")).isEqualTo("30");
        assertThat(props.getProperty("email-verification.ip-daily-limit")).isEqualTo("100");
    }
}
