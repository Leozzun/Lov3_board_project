package web.mvc.crypto;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

// ContactCipher.DEV_ONLY_KEY가 application-dev.properties의 키와 같은지 (다르면 운영 검사가 dev 키를 못 잡음)
@SpringBootTest
class ContactCipherProfileTest {

    @Value("${contact.encryption-key}")
    private String devKey;

    @Test
    void dev_설정의_키와_상수가_같다() {
        assertThat(devKey).isEqualTo(ContactCipher.DEV_ONLY_KEY);
    }
}
