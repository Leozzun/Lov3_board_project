package web.mvc.crypto;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// U2: 이메일 해시 (HMAC-SHA256, 서버 비밀키)
@SpringBootTest
class EmailHasherTest {

    @Value("${email.hash-key}")
    private String devKey;

    private static String key(String seed32) {
        return Base64.getEncoder().encodeToString(seed32.getBytes());
    }

    private final EmailHasher hasher = new EmailHasher(key("0123456789abcdef0123456789abcdef"), false);

    @Test
    void 같은_메일은_같은_해시_대소문자_공백_무시_용도별로_다름() {
        String a = hasher.hash(EmailHasher.SCHOOL_EMAIL, "20261234@g.shingu.ac.kr");
        assertThat(a).hasSize(64).isEqualTo(hasher.hash(EmailHasher.SCHOOL_EMAIL, "  20261234@G.SHINGU.AC.KR "));
        assertThat(hasher.hash(EmailHasher.BLOCKED_EMAIL, "20261234@g.shingu.ac.kr")).isNotEqualTo(a);
    }

    @Test
    void 키가_다르면_해시도_다르다_키_없는_SHA256과도_다르다() {
        EmailHasher other = new EmailHasher(key("ffffffffffffffffffffffffffffffff"), false);
        assertThat(other.hash(EmailHasher.SCHOOL_EMAIL, "a@snu.ac.kr")).isNotEqualTo(hasher.hash(EmailHasher.SCHOOL_EMAIL, "a@snu.ac.kr"));
        assertThat(hasher.hash(EmailHasher.SCHOOL_EMAIL, "a@snu.ac.kr")).isNotEqualTo(web.mvc.util.HashUtil.sha256("a@snu.ac.kr"));
    }

    @Test
    void 운영에서_dev_고정_키면_시작_실패_키가_없거나_길이가_틀려도_실패() {
        assertThatThrownBy(() -> new EmailHasher(EmailHasher.DEV_ONLY_KEY, true))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("dev 고정 키");
        assertThat(new EmailHasher(EmailHasher.DEV_ONLY_KEY, false).hash(EmailHasher.SCHOOL_EMAIL, "x@y.kr")).hasSize(64);
        assertThatThrownBy(() -> new EmailHasher("", false)).isInstanceOf(IllegalStateException.class).hasMessageContaining("email.hash-key");
        assertThatThrownBy(() -> new EmailHasher("c2hvcnQ=", false)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new EmailHasher("not-base64!!", false)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void dev_설정의_키와_상수가_같다() {
        assertThat(devKey).isEqualTo(EmailHasher.DEV_ONLY_KEY);    // 다르면 운영 검사가 dev 키를 못 잡음
    }
}
