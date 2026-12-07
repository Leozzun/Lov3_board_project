package web.mvc.place.resolver.core;

/** 장소 이름 유사도 (0.0 ~ 1.0). */
public final class Similarity {

    private Similarity() {
    }

    public static double levenshteinRatio(String a, String b) {
        if (a.isEmpty() && b.isEmpty()) {
            return 1.0;
        }
        if (a.isEmpty() || b.isEmpty()) {
            return 0.0;
        }
        int[] prev = new int[b.length() + 1];
        int[] curr = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            curr[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                curr[j] = Math.min(Math.min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] tmp = prev;
            prev = curr;
            curr = tmp;
        }
        int dist = prev[b.length()];
        return 1.0 - (double) dist / Math.max(a.length(), b.length());
    }

    /**
     * 자모 단위 편집 거리 + 지점명 제거 비교 + 포함 관계를 종합한 이름 유사도.
     * 예: "어니언 성수" vs "어니언성수" → 1.0, "스타벅스" vs "스타벅스 성수역점" → 0.97
     */
    public static double nameSimilarity(String a, String b) {
        String na = KoreanText.normalize(a);
        String nb = KoreanText.normalize(b);
        if (na.isEmpty() || nb.isEmpty()) {
            return 0.0;
        }

        double best = levenshteinRatio(KoreanText.jamo(a), KoreanText.jamo(b));

        String baseA = KoreanText.baseName(a);
        String baseB = KoreanText.baseName(b);
        double baseRatio = levenshteinRatio(KoreanText.jamo(baseA), KoreanText.jamo(baseB));
        best = Math.max(best, baseRatio * 0.97);

        String shorter = na.length() <= nb.length() ? na : nb;
        String longer = na.length() <= nb.length() ? nb : na;
        if (shorter.length() >= 2 && longer.contains(shorter)) {
            double coverage = (double) shorter.length() / longer.length();
            double floor = shorter.length() >= 3 ? 0.80 : 0.60;
            best = Math.max(best, floor + 0.15 * coverage);
        }
        return Math.min(best, 1.0);
    }
}
