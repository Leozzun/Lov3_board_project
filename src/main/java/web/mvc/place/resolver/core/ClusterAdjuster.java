package web.mvc.place.resolver.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 한 코스의 장소들은 대체로 같은 동네에 모여 있다는 가정으로,
 * "확실한 장소"들의 중심에서 멀리 떨어진 후보의 점수를 깎아요.
 * 같은 이름의 다른 지점이 섞여 나올 때 특히 효과가 커요.
 */
public final class ClusterAdjuster {

    private final ScoringConfig cfg;

    public ClusterAdjuster(ScoringConfig cfg) {
        this.cfg = cfg;
    }

    /** 각 리스트는 점수 내림차순으로 정렬돼 있어야 해요. 조정 후 다시 정렬해서 돌려줘요. */
    public List<List<ScoredCandidate>> adjust(List<List<ScoredCandidate>> perMention) {
        List<Double> lats = new ArrayList<>();
        List<Double> lngs = new ArrayList<>();
        for (List<ScoredCandidate> list : perMention) {
            if (isAnchor(list)) {
                lats.add(list.get(0).candidate().lat());
                lngs.add(list.get(0).candidate().lng());
            }
        }
        if (lats.isEmpty()) {
            return perMention;
        }
        double cLat = median(lats);
        double cLng = median(lngs);

        List<List<ScoredCandidate>> out = new ArrayList<>();
        for (List<ScoredCandidate> list : perMention) {
            List<ScoredCandidate> adjusted = new ArrayList<>();
            for (ScoredCandidate sc : list) {
                double km = Geo.haversineKm(cLat, cLng, sc.candidate().lat(), sc.candidate().lng());
                adjusted.add(sc.withClusterPenalty(penaltyForKm(km)));
            }
            adjusted.sort(ScoredCandidate.BY_TOTAL_DESC);
            out.add(adjusted);
        }
        return out;
    }

    public double penaltyForKm(double km) {
        if (km <= cfg.clusterFreeKm()) {
            return 0.0;
        }
        double span = Math.max(0.0001, cfg.clusterMaxKm() - cfg.clusterFreeKm());
        double ratio = Math.min(1.0, (km - cfg.clusterFreeKm()) / span);
        return cfg.clusterMaxPenalty() * ratio;
    }

    private boolean isAnchor(List<ScoredCandidate> list) {
        if (list.isEmpty()) {
            return false;
        }
        double top = list.get(0).total();
        if (top < cfg.highThreshold()) {
            return false;
        }
        return list.size() == 1 || top - list.get(1).total() >= cfg.highMargin();
    }

    private static double median(List<Double> values) {
        List<Double> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int n = sorted.size();
        return n % 2 == 1 ? sorted.get(n / 2) : (sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2.0;
    }
}
