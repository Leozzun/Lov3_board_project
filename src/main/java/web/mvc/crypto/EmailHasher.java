package web.mvc.crypto;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

/**
 * 이메일 해시 (HMAC-SHA256, 서버 비밀키)
 * - 학교 메일은 "학번@도메인"처럼 형식이 뻔해서 키 없는 SHA-256은 대입으로 되돌릴 수 있음 → 키가 있어야 같은 값을 만들 수 있게
 * - 키: email.hash-key (base64 32바이트). 운영은 환경변수 EMAIL_HASH_KEY, 없거나 길이가 틀리거나 dev 고정 키면 앱 시작 실패
 * - 쓰는 곳마다 purpose를 앞에 붙여서 같은 메일이라도 용도별로 다른 해시 (학교 메일 / 가입 차단 이메일)
 * - 키를 바꾸면 저장된 해시와 더 이상 맞지 않음 → 키는 비밀번호 관리자에 보관
 */
@Component
public class EmailHasher {

    // purpose 값
    public static final String SCHOOL_EMAIL = "school-email";      // 회원의 학교 메일 (member.school_email_hash), 학교 메일 차단
    public static final String BLOCKED_EMAIL = "blocked-email";    // 가입 차단 이메일 (blocked_email)

    // application-dev.properties의 로컬·테스트 전용 키 (저장소에 공개됨). 운영(prod)에서 이 키면 시작 실패
    public static final String DEV_ONLY_KEY = "dW5pdjMtZGV2LW9ubHktZW1haWwtaGFzaC1rZXktMDA=";

    private final SecretKeySpec key;

    @Autowired
    public EmailHasher(@Value("${email.hash-key:}") String base64Key, Environment environment) {
        this(base64Key, environment.acceptsProfiles(Profiles.of("prod")));
    }

    EmailHasher(String base64Key, boolean production) {
        if (production && DEV_ONLY_KEY.equals(base64Key.strip())) {
            throw new IllegalStateException("운영(prod)에서 email.hash-key에 dev 고정 키를 쓸 수 없어요. EMAIL_HASH_KEY를 확인하세요.");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(base64Key.strip());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("email.hash-key가 base64 형식이 아니에요.");
        }
        if (bytes.length != 32) {
            throw new IllegalStateException("email.hash-key는 base64로 인코딩한 32바이트여야 해요. (openssl rand -base64 32)");
        }
        this.key = new SecretKeySpec(bytes, "HmacSHA256");
    }

    // 소문자·앞뒤 공백 제거 후 HMAC-SHA256(purpose:email), 16진수 64자
    public String hash(String purpose, String email) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            byte[] out = mac.doFinal((purpose + ":" + email.strip().toLowerCase(Locale.ROOT)).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(out);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("이메일 해시 실패");
        }
    }
}
