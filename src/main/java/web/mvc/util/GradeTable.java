package web.mvc.util;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 성적 글자 → 점수 (U4-3, SPEC 7-5). 학교마다 다를 수 있어서 기본표 하나씩만 둠
 * - 4.5 만점(기본): A+ 4.5 / A0 4.0 / B+ 3.5 / B0 3.0 / C+ 2.5 / C0 2.0 / D+ 1.5 / D0 1.0 / F 0
 * - 4.3 만점: A+ 4.3 / A0 4.0 / A- 3.7 / B+ 3.3 / B0 3.0 / B- 2.7 / C+ 2.3 / C0 2.0 / C- 1.7 / D+ 1.3 / D0 1.0 / D- 0.7 / F 0
 * - P/NP: 평점 제외 (P는 취득 학점에 포함, NP는 아님)
 */
public final class GradeTable {

    private GradeTable() {
    }

    public static final BigDecimal SCALE_45 = new BigDecimal("4.5");
    public static final BigDecimal SCALE_43 = new BigDecimal("4.3");
    public static final String PASS = "P";
    public static final String NON_PASS = "NP";
    public static final String FAIL = "F";
    public static final Set<String> PASS_FAIL = Set.of(PASS, NON_PASS);

    private static final Map<String, BigDecimal> TABLE_45 = table(
            "A+", "4.5", "A0", "4.0", "B+", "3.5", "B0", "3.0", "C+", "2.5", "C0", "2.0", "D+", "1.5", "D0", "1.0", "F", "0");
    private static final Map<String, BigDecimal> TABLE_43 = table(
            "A+", "4.3", "A0", "4.0", "A-", "3.7", "B+", "3.3", "B0", "3.0", "B-", "2.7", "C+", "2.3", "C0", "2.0", "C-", "1.7",
            "D+", "1.3", "D0", "1.0", "D-", "0.7", "F", "0");

    public static boolean isScale(BigDecimal scale) {
        return scale != null && (scale.compareTo(SCALE_45) == 0 || scale.compareTo(SCALE_43) == 0);
    }

    // 그 만점표의 글자 (높은 순) + P, NP
    public static List<String> lettersOf(BigDecimal scale) {
        List<String> letters = new java.util.ArrayList<>(tableOf(scale).keySet());
        letters.add(PASS);
        letters.add(NON_PASS);
        return letters;
    }

    public static boolean isValid(String grade, BigDecimal scale) {
        return grade != null && (PASS_FAIL.contains(grade) || tableOf(scale).containsKey(grade));
    }

    // 평점에 들어가는 글자의 점수 (P/NP·모르는 글자면 null)
    public static BigDecimal pointsOf(String grade, BigDecimal scale) {
        return grade == null ? null : tableOf(scale).get(grade);
    }

    private static Map<String, BigDecimal> tableOf(BigDecimal scale) {
        return scale != null && scale.compareTo(SCALE_43) == 0 ? TABLE_43 : TABLE_45;
    }

    private static Map<String, BigDecimal> table(String... pairs) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) m.put(pairs[i], new BigDecimal(pairs[i + 1]));
        return m;
    }
}
