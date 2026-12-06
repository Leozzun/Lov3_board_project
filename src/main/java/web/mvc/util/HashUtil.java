package web.mvc.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

// SHA-256 해시 (인증 코드·가입 토큰·차단 이메일 저장용)
public final class HashUtil {

    private HashUtil() {
    }

    public static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // 이메일 해시: 소문자·앞뒤 공백 제거 후 해시 (가입·인증과 같은 기준)
    public static String emailHash(String email) {
        return sha256(email.trim().toLowerCase(Locale.ROOT));
    }
}
