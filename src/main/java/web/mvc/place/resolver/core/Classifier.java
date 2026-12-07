package web.mvc.place.resolver.core;

import java.util.List;

public final class Classifier {

    private Classifier() {
    }

    /** 점수 내림차순으로 정렬된 후보 리스트의 신뢰도. */
    public static Confidence classify(List<ScoredCandidate> sorted, ScoringConfig cfg) {
        if (sorted.isEmpty()) {
            return Confidence.NOT_FOUND;
        }
        double top = sorted.get(0).total();
        boolean clearWinner = sorted.size() == 1 || top - sorted.get(1).total() >= cfg.highMargin();
        if (top >= cfg.highThreshold() && clearWinner) {
            return Confidence.HIGH;
        }
        if (top >= cfg.mediumThreshold()) {
            return Confidence.MEDIUM;
        }
        return Confidence.LOW;
    }
}
