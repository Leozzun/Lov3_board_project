package web.mvc.crypto;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 연락처 암호화 (AES-256-GCM)
class ContactCipherTest {

    private static String key(String seed32) {
        return Base64.getEncoder().encodeToString(seed32.getBytes());
    }

    private final ContactCipher cipher = new ContactCipher(key("0123456789abcdef0123456789abcdef"));

    @Test
    void 암호화했다가_풀면_원래_값() {
        String stored = cipher.encrypt("lov3_user.22");

        assertThat(stored).startsWith("v1:").doesNotContain("lov3_user");
        assertThat(cipher.decrypt(stored)).isEqualTo("lov3_user.22");
        assertThat(cipher.encrypt(null)).isNull();
        assertThat(cipher.decrypt(null)).isNull();
    }

    @Test
    void 같은_값도_매번_다른_암호문() {
        assertThat(cipher.encrypt("same")).isNotEqualTo(cipher.encrypt("same"));
    }

    @Test
    void 다른_키나_손상된_값은_풀리지_않고_평문을_메시지에_넣지_않는다() {
        String stored = cipher.encrypt("secret_id");
        ContactCipher other = new ContactCipher(key("ffffffffffffffffffffffffffffffff"));

        assertThatThrownBy(() -> other.decrypt(stored)).isInstanceOf(IllegalStateException.class)
                .hasMessageNotContaining("secret_id");
        String tampered = stored.substring(0, stored.length() - 4) + "AAAA";
        assertThatThrownBy(() -> cipher.decrypt(tampered)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> cipher.decrypt("plain-text")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 운영에서_dev_고정_키면_시작_실패_dev에서는_사용_가능() {
        assertThatThrownBy(() -> new ContactCipher(ContactCipher.DEV_ONLY_KEY, true))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("dev 고정 키");
        assertThat(new ContactCipher(ContactCipher.DEV_ONLY_KEY, false).decrypt(
                new ContactCipher(ContactCipher.DEV_ONLY_KEY).encrypt("x"))).isEqualTo("x");
        // 운영에서 다른 키는 정상
        assertThat(new ContactCipher(key("0123456789abcdef0123456789abcdef"), true).encrypt("x")).startsWith("v1:");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "not-base64!!", "c2hvcnQ="})
    void 키가_없거나_32바이트가_아니면_시작_실패(String badKey) {
        assertThatThrownBy(() -> new ContactCipher(badKey)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("contact.encryption-key");
    }
}
