package web.mvc.crypto;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 연락처 암호화 (AES-256-GCM)
 * - 키: contact.encryption-key (base64 32바이트). 운영은 환경변수 CONTACT_ENCRYPTION_KEY, 없거나 길이가 틀리거나 dev 고정 키면 앱 시작 실패
 * - 값마다 IV(12바이트)를 새로 만들어서 같은 ID도 매번 다른 암호문
 * - 저장 형식: "v1:" + base64(IV + 암호문). 키를 바꿀 때 버전으로 구분
 * - 예외 메시지에 평문·키를 넣지 않음
 */
@Component
public class ContactCipher {

    private static final String VERSION = "v1:";
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;

    // application-dev.properties의 로컬·테스트 전용 키 (저장소에 공개됨). 운영(prod)에서 이 키면 시작 실패
    public static final String DEV_ONLY_KEY = "bG92My1kZXYtb25seS1jb250YWN0LWtleS0wMDAwMDA=";

    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    @Autowired
    public ContactCipher(@Value("${contact.encryption-key:}") String base64Key, Environment environment) {
        this(base64Key, environment.acceptsProfiles(Profiles.of("prod")));
    }

    public ContactCipher(String base64Key) {
        this(base64Key, false);
    }

    ContactCipher(String base64Key, boolean production) {
        if (production && DEV_ONLY_KEY.equals(base64Key.strip())) {
            throw new IllegalStateException("운영(prod)에서 contact.encryption-key에 dev 고정 키를 쓸 수 없어요. CONTACT_ENCRYPTION_KEY를 확인하세요.");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(base64Key.strip());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("contact.encryption-key가 base64 형식이 아니에요.");
        }
        if (bytes.length != 32) {
            throw new IllegalStateException("contact.encryption-key는 base64로 인코딩한 32바이트여야 해요. (openssl rand -base64 32)");
        }
        this.key = new SecretKeySpec(bytes, "AES");
    }

    public String encrypt(String plain) {
        if (plain == null) {
            return null;
        }
        try {
            byte[] iv = new byte[IV_LENGTH];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] joined = ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array();
            return VERSION + Base64.getEncoder().encodeToString(joined);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("연락처 암호화 실패");
        }
    }

    public String decrypt(String stored) {
        if (stored == null) {
            return null;
        }
        if (!stored.startsWith(VERSION)) {
            throw new IllegalStateException("알 수 없는 연락처 암호문 형식");
        }
        try {
            byte[] joined = Base64.getDecoder().decode(stored.substring(VERSION.length()));
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, joined, 0, IV_LENGTH));
            return new String(cipher.doFinal(joined, IV_LENGTH, joined.length - IV_LENGTH), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("연락처 복호화 실패 (키가 다르거나 값이 손상됨)");
        }
    }
}
