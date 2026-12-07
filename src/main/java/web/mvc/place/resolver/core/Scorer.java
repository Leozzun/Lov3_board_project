package web.mvc.place.resolver.core;

import java.util.Map;

/** 언급(Mention) 하나와 후보 장소 하나가 얼마나 맞는지 0~1 점수로 계산. */
public final class Scorer {

    private final ScoringConfig cfg;

    public Scorer(ScoringConfig cfg) {
        this.cfg = cfg;
    }

    public ScoredCandidate score(Mention mention, PlaceCandidate c) {
        double name = Similarity.nameSimilarity(mention.name(), c.name());

        String haystack = ((c.address() == null ? "" : c.address()) + " "
                + (c.roadAddress() == null ? "" : c.roadAddress()));
        Double region = RegionAliases.matchFraction(mention.region(), haystack);

        Map<String, Double> credits = CategoryHints.creditsFor(mention.category());
        Double category = credits.isEmpty()
                ? null
                : credits.getOrDefault(c.categoryGroupCode() == null ? "" : c.categoryGroupCode(), 0.0);

        // 힌트가 없는 항목은 가중치에서 빼고 나머지로 정규화
        double weightSum = cfg.wName();
        double acc = cfg.wName() * name;
        if (region != null) {
            weightSum += cfg.wRegion();
            acc += cfg.wRegion() * region;
        }
        if (category != null) {
            weightSum += cfg.wCategory();
            acc += cfg.wCategory() * category;
        }
        double total = acc / weightSum;
        return new ScoredCandidate(c, name, region, category, 0.0, total);
    }
}
