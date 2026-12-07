package web.mvc.place.resolver.core;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 지역 힌트가 주소에 들어 있는지 확인할 때 쓰는 도우미.
 * "홍대", "성수" 같은 동네 이름은 실제 주소(서교동, 성수동2가)에 없어서 별칭 표가 필요해요.
 * 아래 표는 예시예요. 테스트셋을 돌리며 빠진 동네를 직접 채워 넣으세요.
 * LOV3: Google 주소는 도로명("서울특별시 성동구 아차산로9길 8")이라 동 이름이 없는 경우가 많아서 별칭마다 구 이름도 넣음
 */
public final class RegionAliases {

    private static final Pattern SPLIT = Pattern.compile("[\\s,/·#>]+");

    private static final Map<String, List<String>> ALIASES = Map.ofEntries(
            Map.entry("홍대", List.of("서교동", "동교동", "상수동", "합정동", "연남동", "마포구")),
            Map.entry("연남", List.of("연남동", "마포구")),
            Map.entry("성수", List.of("성수동", "성동구")),
            Map.entry("강남", List.of("강남구")),
            Map.entry("건대", List.of("화양동", "자양동", "광진구")),
            Map.entry("이태원", List.of("이태원동", "용산구")),
            Map.entry("한남", List.of("한남동", "용산구")),
            Map.entry("신촌", List.of("창천동", "대현동", "신촌동", "서대문구")),
            Map.entry("망원", List.of("망원동", "마포구")),
            Map.entry("망리단길", List.of("망원동", "마포구")),
            Map.entry("해방촌", List.of("용산동", "용산구")),
            Map.entry("서촌", List.of("통의동", "체부동", "누상동", "누하동", "옥인동", "효자동", "종로구")),
            Map.entry("북촌", List.of("가회동", "삼청동", "재동", "계동", "종로구")),
            Map.entry("익선동", List.of("익선동", "낙원동", "종로구")),
            Map.entry("압구정", List.of("압구정동", "신사동", "강남구")),
            Map.entry("합정", List.of("합정동", "서교동", "마포구"))
    );

    private RegionAliases() {
    }

    /** 힌트 문자열을 의미 있는 토큰(2글자 이상)으로 쪼갬. */
    public static List<String> tokens(String hint) {
        List<String> out = new ArrayList<>();
        if (hint == null || hint.isBlank()) {
            return out;
        }
        for (String t : SPLIT.split(hint.trim())) {
            if (t.length() >= 2) {
                out.add(t);
            }
        }
        return out;
    }

    /** 토큰 하나가 주소에서 찾아볼 만한 모든 형태 (원형, 뒤 접미사 제거형, 별칭). */
    public static Set<String> variants(String token) {
        Set<String> out = new LinkedHashSet<>();
        out.add(token);
        String stripped = stripSuffix(token);
        out.add(stripped);
        out.addAll(ALIASES.getOrDefault(token, List.of()));
        out.addAll(ALIASES.getOrDefault(stripped, List.of()));
        return out;
    }

    /**
     * 힌트의 토큰 중 주소에서 발견된 비율 (0.0 ~ 1.0). 토큰이 없으면 null.
     */
    public static Double matchFraction(String hint, String haystack) {
        List<String> toks = tokens(hint);
        if (toks.isEmpty()) {
            return null;
        }
        int matched = 0;
        for (String t : toks) {
            for (String v : variants(t)) {
                if (haystack.contains(v)) {
                    matched++;
                    break;
                }
            }
        }
        return (double) matched / toks.size();
    }

    private static String stripSuffix(String token) {
        if (token.length() > 2) {
            char last = token.charAt(token.length() - 1);
            if (last == '동' || last == '역' || last == '구' || last == '시') {
                return token.substring(0, token.length() - 1);
            }
        }
        return token;
    }
}
