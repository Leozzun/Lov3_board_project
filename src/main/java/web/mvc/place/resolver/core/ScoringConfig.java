package web.mvc.place.resolver.core;

public record ScoringConfig(
        double wName,
        double wRegion,
        double wCategory,
        double highThreshold,
        double highMargin,
        double mediumThreshold,
        double clusterFreeKm,
        double clusterMaxKm,
        double clusterMaxPenalty) {

    public static ScoringConfig defaults() {
        return new ScoringConfig(0.55, 0.25, 0.20, 0.85, 0.10, 0.60, 5.0, 20.0, 0.25);
    }
}
