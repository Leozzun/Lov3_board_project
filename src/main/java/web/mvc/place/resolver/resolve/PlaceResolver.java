package web.mvc.place.resolver.resolve;

import web.mvc.place.resolver.core.ClusterAdjuster;
import web.mvc.place.resolver.core.Classifier;
import web.mvc.place.resolver.core.Confidence;
import web.mvc.place.resolver.core.Mention;
import web.mvc.place.resolver.core.PlaceCandidate;
import web.mvc.place.resolver.core.QueryBuilder;
import web.mvc.place.resolver.core.ScoredCandidate;
import web.mvc.place.resolver.core.Scorer;
import web.mvc.place.resolver.core.ScoringConfig;
import web.mvc.place.resolver.extract.ExtractionResult;
import web.mvc.place.resolver.extract.PlaceExtractor;
import web.mvc.place.resolver.search.PlaceSearchClient;
import web.mvc.place.resolver.search.SearchAuthException;
import web.mvc.place.resolver.search.SearchQuota;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 글 → (AI 추출) → 검색어 변형으로 후보 검색(병렬) → 점수 계산 → 코스 거리 보정 → 신뢰도 분류.
 * place-resolver-lab에서 가져옴. 바뀐 점: 검색어 수를 설정으로(place-resolver.max-queries), 로그에 검색어(글에서 뽑은 이름)를 남기지 않음,
 * 하루 검색 한도(SearchQuota): 검색어마다 보내기 전에 1회 차감. 모자라면 장소마다 첫 검색어부터 돌아가며 보낼 수 있는 만큼만
 * → 검색어를 다 보내지 못했는데 후보가 없으면 NOT_FOUND가 아니라 LOW + searchLimited (직접 검색)
 */
@Service
public class PlaceResolver {

    private static final Logger log = LoggerFactory.getLogger(PlaceResolver.class);
    /** 보정 계산에 쓰는 후보 수 (화면에는 topN개만 내려줘요) */
    private static final int KEEP_FOR_ADJUST = 10;

    private final PlaceExtractor extractor;
    private final PlaceSearchClient searchClient;
    private final Scorer scorer;
    private final ClusterAdjuster adjuster;
    private final ScoringConfig cfg;
    private final ExecutorService executor;
    private final int maxQueries;
    private final SearchQuota quota;

    public PlaceResolver(PlaceExtractor extractor, PlaceSearchClient searchClient, Scorer scorer,
                         ClusterAdjuster adjuster, ScoringConfig cfg,
                         @Qualifier("placeSearchExecutor") ExecutorService executor,
                         @Value("${place-resolver.max-queries}") int maxQueries, SearchQuota quota) {
        this.extractor = extractor;
        this.searchClient = searchClient;
        this.scorer = scorer;
        this.adjuster = adjuster;
        this.cfg = cfg;
        this.executor = executor;
        this.maxQueries = maxQueries;
        this.quota = quota;
    }

    public ResolveResult resolve(String text, int topN) {
        long t0 = System.nanoTime();

        // 1) AI 추출
        ExtractionResult extraction = extractor.extract(text);
        long t1 = System.nanoTime();

        // 2) 검색: 장소마다 검색어 변형을 모두 동시에 보냄
        //    한도는 1번째 검색어를 모든 장소에, 그다음 2번째 … 순서로 차감 (한도가 모자라도 최대한 많은 장소를 검색)
        List<Mention> mentions = extraction.mentions();
        List<List<String>> queriesPerMention = new ArrayList<>();
        List<List<CompletableFuture<List<PlaceCandidate>>>> futures = new ArrayList<>();
        boolean[] limited = new boolean[mentions.size()];
        int rounds = 0;
        for (Mention m : mentions) {
            List<String> queries = QueryBuilder.build(m, maxQueries);
            queriesPerMention.add(queries);
            futures.add(new ArrayList<>());
            rounds = Math.max(rounds, queries.size());
        }
        boolean quotaLeft = true;
        for (int round = 0; round < rounds; round++) {
            for (int i = 0; i < mentions.size(); i++) {
                List<String> queries = queriesPerMention.get(i);
                if (round >= queries.size()) {
                    continue;
                }
                if (quotaLeft && !quota.tryAcquire()) {
                    quotaLeft = false;
                }
                if (!quotaLeft) {
                    limited[i] = true;
                    continue;
                }
                String query = queries.get(round);
                futures.get(i).add(CompletableFuture.supplyAsync(() -> safeSearch(query), executor));
            }
        }
        List<Map<String, PlaceCandidate>> merged = new ArrayList<>();
        try {
            for (List<CompletableFuture<List<PlaceCandidate>>> perMention : futures) {
                Map<String, PlaceCandidate> byId = new LinkedHashMap<>();
                for (CompletableFuture<List<PlaceCandidate>> f : perMention) {
                    for (PlaceCandidate c : f.join()) {
                        byId.putIfAbsent(c.id(), c);
                    }
                }
                merged.add(byId);
            }
        } catch (CompletionException e) {
            if (e.getCause() instanceof SearchAuthException auth) {
                throw auth;
            }
            throw e;
        }
        long t2 = System.nanoTime();

        // 3) 점수 계산 → 4) 코스 거리 보정 → 5) 신뢰도 분류
        List<List<ScoredCandidate>> scored = new ArrayList<>();
        for (int i = 0; i < mentions.size(); i++) {
            Mention m = mentions.get(i);
            List<ScoredCandidate> list = new ArrayList<>();
            for (PlaceCandidate c : merged.get(i).values()) {
                list.add(scorer.score(m, c));
            }
            list.sort(ScoredCandidate.BY_TOTAL_DESC);
            scored.add(list.size() > KEEP_FOR_ADJUST ? new ArrayList<>(list.subList(0, KEEP_FOR_ADJUST)) : list);
        }
        List<List<ScoredCandidate>> adjusted = adjuster.adjust(scored);

        List<ResolvedMention> items = new ArrayList<>();
        for (int i = 0; i < mentions.size(); i++) {
            List<ScoredCandidate> list = adjusted.get(i);
            Confidence confidence = limited[i] && list.isEmpty() ? Confidence.LOW : Classifier.classify(list, cfg);
            items.add(new ResolvedMention(
                    mentions.get(i),
                    confidence,
                    list.size() > topN ? new ArrayList<>(list.subList(0, topN)) : list,
                    limited[i]));
        }
        long t3 = System.nanoTime();

        Timings timings = new Timings(ms(t0, t1), ms(t1, t2), ms(t2, t3), ms(t0, t3));
        return new ResolveResult(items, extraction.overallRegion(), timings);
    }

    private List<PlaceCandidate> safeSearch(String query) {
        try {
            return searchClient.search(query);
        } catch (SearchAuthException e) {
            throw e;
        } catch (RuntimeException e) {
            log.warn("장소 검색 실패: {}", e.getClass().getSimpleName());
            return List.of();
        }
    }

    private static long ms(long fromNano, long toNano) {
        return (toNano - fromNano) / 1_000_000;
    }
}
