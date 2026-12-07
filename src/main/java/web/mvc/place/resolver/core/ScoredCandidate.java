package web.mvc.place.resolver.core;

import java.util.Comparator;

/**
 * 점수가 매겨진 후보. regionScore/categoryScore가 null이면 그 힌트가 없어서 계산에서 빠졌다는 뜻.
 */
public record ScoredCandidate(
        PlaceCandidate candidate,
        double nameScore,
        Double regionScore,
        Double categoryScore,
        double clusterPenalty,
        double total) {

    public static final Comparator<ScoredCandidate> BY_TOTAL_DESC = Comparator
            .comparingDouble(ScoredCandidate::total).reversed()
            .thenComparing(Comparator.comparingDouble(ScoredCandidate::nameScore).reversed())
            .thenComparing(sc -> sc.candidate().id() == null ? "" : sc.candidate().id());

    public ScoredCandidate withClusterPenalty(double penalty) {
        double newTotal = Math.max(0.0, total - penalty);
        return new ScoredCandidate(candidate, nameScore, regionScore, categoryScore, penalty, newTotal);
    }
}
