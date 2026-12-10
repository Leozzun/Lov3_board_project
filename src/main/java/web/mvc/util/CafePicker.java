package web.mvc.util;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * 추천 카페 고르기 (U5-3 보완, SPEC 9-7). 순수 함수 + 단위 테스트
 * - 후보: Nearby Search 인기순(POPULARITY) 최대 20곳. 평점·리뷰 수는 여기서 고를 때만 쓰고 저장하지 않음 (Google 약관)
 * - 대표 사진이 없는 곳은 고르지 않음 (카드에 사진을 보여 주므로)
 * - 1단계: 평점 ≥ minRating, 리뷰 ≥ minReviews → 점수(평점 × ln(리뷰 + 1)) 높은 순
 *   모자라면 2단계: 리뷰 기준만 낮춤(평점 ≥ minRating, 리뷰 ≥ fallbackReviews)
 *   3단계: 평점 기준도 낮춤(평점 ≥ fallbackRating, 리뷰 ≥ fallbackReviews)
 *   4단계: 사진 있는 곳 아무 데나 (Google 인기순 그대로)
 * - 단계마다 앞 단계에서 뽑힌 곳은 빼고 점수 순으로 채움. 점수가 같으면 Google 인기순
 */
public final class CafePicker {

    private CafePicker() {
    }

    public record Candidate(String placeId, Double rating, Integer reviews, boolean hasPhoto) {
    }

    public record Criteria(int count, double minRating, int minReviews, double fallbackRating, int fallbackReviews) {
    }

    public static double score(Candidate c) {
        double r = c.rating() == null ? 0 : c.rating();
        int n = c.reviews() == null ? 0 : c.reviews();
        return r * Math.log(n + 1);
    }

    public static List<String> pick(List<Candidate> candidates, Criteria k) {
        List<Candidate> withPhoto = candidates.stream().filter(c -> c.placeId() != null && c.hasPhoto()).toList();
        Set<String> picked = new LinkedHashSet<>();
        fill(picked, withPhoto, c -> rating(c) >= k.minRating() && reviews(c) >= k.minReviews(), true, k.count());
        fill(picked, withPhoto, c -> rating(c) >= k.minRating() && reviews(c) >= k.fallbackReviews(), true, k.count());
        fill(picked, withPhoto, c -> rating(c) >= k.fallbackRating() && reviews(c) >= k.fallbackReviews(), true, k.count());
        fill(picked, withPhoto, c -> true, false, k.count());
        return new ArrayList<>(picked);
    }

    private static void fill(Set<String> picked, List<Candidate> pool, Predicate<Candidate> ok, boolean byScore, int count) {
        if (picked.size() >= count) return;
        List<Candidate> eligible = new ArrayList<>(pool.stream().filter(c -> !picked.contains(c.placeId()) && ok.test(c)).toList());
        if (byScore) eligible.sort(Comparator.comparingDouble(CafePicker::score).reversed());   // 안정 정렬 → 같은 점수는 인기순
        for (Candidate c : eligible) {
            if (picked.size() >= count) return;
            picked.add(c.placeId());
        }
    }

    private static double rating(Candidate c) {
        return c.rating() == null ? 0 : c.rating();
    }

    private static int reviews(Candidate c) {
        return c.reviews() == null ? 0 : c.reviews();
    }
}
