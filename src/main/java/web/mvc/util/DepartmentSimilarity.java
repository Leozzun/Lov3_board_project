package web.mvc.util;

import java.util.HashMap;
import java.util.Map;

/**
 * 학과 이름 비슷한 정도 (U4-7 관리자 합치기 화면의 후보). DepartmentKey.of로 만든 비교값끼리 비교. 0~1, 순수 함수
 * - 한쪽이 다른 쪽을 품음(간호 ⊂ 간호학): 0.6 + 0.4 × 짧은 길이/긴 길이
 * - 줄임말(컴공 → 컴퓨터공학): 짧은 쪽 글자가 긴 쪽에 순서대로 있고 첫 글자가 같으면 0.5
 * - 그 밖: 두 글자 묶음 겹침(Dice)
 * 후보로만 보여 주고 합치기는 관리자가 고름
 */
public final class DepartmentSimilarity {

    public static final double CANDIDATE_MIN = 0.5;

    private DepartmentSimilarity() {
    }

    public static double score(String a, String b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) return 0;
        if (a.equals(b)) return 1;
        String s = a.length() <= b.length() ? a : b;
        String l = s == a ? b : a;
        double dice = dice(a, b);
        if (s.length() >= 2 && l.contains(s)) return Math.max(dice, 0.6 + 0.4 * s.length() / l.length());
        if (s.length() >= 2 && s.charAt(0) == l.charAt(0) && inOrder(s, l)) return Math.max(dice, 0.5);
        return dice;
    }

    private static boolean inOrder(String s, String l) {
        int j = 0;
        for (int i = 0; i < l.length() && j < s.length(); i++) if (l.charAt(i) == s.charAt(j)) j++;
        return j == s.length();
    }

    private static double dice(String a, String b) {
        if (a.length() < 2 || b.length() < 2) return 0;
        Map<String, Integer> grams = new HashMap<>();
        for (int i = 0; i + 1 < a.length(); i++) grams.merge(a.substring(i, i + 2), 1, Integer::sum);
        int common = 0;
        for (int i = 0; i + 1 < b.length(); i++) {
            String g = b.substring(i, i + 2);
            Integer n = grams.get(g);
            if (n != null && n > 0) {
                common++;
                grams.put(g, n - 1);
            }
        }
        return 2.0 * common / (a.length() - 1 + b.length() - 1);
    }
}
