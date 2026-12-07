package web.mvc.place.resolver.core;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** 한글 장소명 비교를 위한 문자열 정리 도구. */
public final class KoreanText {

    private static final Pattern NON_WORD = Pattern.compile("[^\\p{L}\\p{N}]");
    /** " 성수점", " 본점", " 강남역점" 같은 뒤쪽 지점명 */
    private static final Pattern BRANCH_SUFFIX =
            Pattern.compile("\\s+(?:[가-힣A-Za-z0-9]{1,6}(?:점|지점|호점)|본관|신관)$");

    private KoreanText() {
    }

    /** 소문자화 + 공백/기호/이모지 제거. */
    public static String normalize(String s) {
        if (s == null) {
            return "";
        }
        String n = Normalizer.normalize(s, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        return NON_WORD.matcher(n).replaceAll("");
    }

    /** 한글을 자모 단위로 분해. 받침 하나 차이를 글자 전체 차이로 보지 않게 해줘요. */
    public static String jamo(String s) {
        return Normalizer.normalize(normalize(s), Normalizer.Form.NFD);
    }

    /** 뒤쪽 지점명을 뗀 이름. 떼고 나서 비면 원본을 그대로 돌려줘요. */
    public static String baseName(String s) {
        if (s == null) {
            return "";
        }
        String t = s.trim();
        String stripped = BRANCH_SUFFIX.matcher(t).replaceFirst("").trim();
        return stripped.isEmpty() ? t : stripped;
    }
}
