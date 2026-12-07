package web.mvc.place.resolver.resolve;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import web.mvc.place.resolver.core.ClusterAdjuster;
import web.mvc.place.resolver.core.Confidence;
import web.mvc.place.resolver.core.Mention;
import web.mvc.place.resolver.core.PlaceCandidate;
import web.mvc.place.resolver.core.Scorer;
import web.mvc.place.resolver.core.ScoringConfig;
import web.mvc.place.resolver.extract.ExtractionResult;
import web.mvc.place.resolver.search.SearchAuthException;
import web.mvc.place.resolver.search.SearchQuota;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 7-1: 추출 → 검색 → 점수 → 신뢰도 흐름 (추출·검색은 가짜)
class PlaceResolverTest {

    private final ScoringConfig cfg = ScoringConfig.defaults();
    private final ExecutorService executor = Executors.newFixedThreadPool(4);
    private final List<String> queries = new CopyOnWriteArrayList<>();

    @AfterEach
    void shutdown() {
        executor.shutdown();
    }

    private PlaceResolver resolver(List<Mention> mentions, Map<String, List<PlaceCandidate>> results) {
        return new PlaceResolver(
                text -> new ExtractionResult(mentions, "성수"),
                query -> {
                    queries.add(query);
                    if (query.contains("오류")) {
                        throw new IllegalStateException("검색 실패");
                    }
                    return results.getOrDefault(query, List.of());
                },
                new Scorer(cfg), new ClusterAdjuster(cfg), cfg, executor, 2, SearchQuota.UNLIMITED);
    }

    private static PlaceCandidate place(String id, String name, String code, String addr) {
        return new PlaceCandidate(id, name, code, "", addr, "", 37.5446, 127.0560, "", "");
    }

    @Test
    void 장소마다_검색어_2개로_찾고_신뢰도를_매긴다() {
        PlaceCandidate onion = place("g-onion", "어니언 성수", "CE7", "대한민국 서울특별시 성동구 성수동2가");
        PlaceResolver resolver = resolver(
                List.of(new Mention("어니언 성수점", "성수동", "카페", ""), new Mention("없는가게", "", "", "")),
                Map.of("성수동 어니언 성수점", List.of(onion), "어니언 성수점", List.of(onion)));

        ResolveResult result = resolver.resolve("글", 3);

        assertThat(queries).containsExactlyInAnyOrder("성수동 어니언 성수점", "어니언 성수점", "없는가게");
        assertThat(result.items()).hasSize(2);
        assertThat(result.items().get(0).confidence()).isEqualTo(Confidence.HIGH);
        assertThat(result.items().get(0).candidates()).extracting(c -> c.candidate().id()).containsExactly("g-onion");   // 같은 id는 하나로
        assertThat(result.items().get(1).confidence()).isEqualTo(Confidence.NOT_FOUND);
        assertThat(result.overallRegion()).isEqualTo("성수");
    }

    @Test
    void 검색_일부가_실패해도_나머지로_진행한다() {
        PlaceResolver resolver = resolver(List.of(new Mention("오류나는가게", "", "", "")), Collections.emptyMap());
        assertThat(resolver.resolve("글", 3).items().get(0).confidence()).isEqualTo(Confidence.NOT_FOUND);
    }

    @Test
    void 검색_한도가_모자라면_장소마다_첫_검색어부터_보내고_못_보낸_장소는_LOW() {
        PlaceCandidate onion = place("g-onion", "어니언 성수", "CE7", "대한민국 서울특별시 성동구 성수동2가");
        AtomicInteger left = new AtomicInteger(2);
        PlaceResolver resolver = new PlaceResolver(
                text -> new ExtractionResult(List.of(
                        new Mention("어니언", "성수동", "카페", ""),
                        new Mention("서울숲", "성수동", "관광", ""),
                        new Mention("대림창고", "성수동", "카페", "")), "성수"),
                query -> {
                    queries.add(query);
                    return query.contains("어니언") ? List.of(onion) : List.of();
                },
                new Scorer(cfg), new ClusterAdjuster(cfg), cfg, executor, 2, () -> left.getAndDecrement() > 0);

        ResolveResult result = resolver.resolve("글", 3);

        // 한도 2: 1·2번째 장소의 첫 검색어만 보냄 (3번째 장소와 두 번째 검색어들은 못 보냄)
        assertThat(queries).containsExactlyInAnyOrder("성수동 어니언", "성수동 서울숲");
        assertThat(result.items()).extracting(ResolvedMention::searchLimited).containsExactly(true, true, true);
        assertThat(result.items().get(0).candidates()).hasSize(1);
        // 결과가 없는데 검색어를 다 보내지 못했으면 NOT_FOUND가 아니라 LOW (직접 검색)
        assertThat(result.items().get(1).confidence()).isEqualTo(Confidence.LOW);
        assertThat(result.items().get(2).confidence()).isEqualTo(Confidence.LOW);
        assertThat(result.items().get(2).candidates()).isEmpty();
    }

    @Test
    void 키_문제는_전체를_멈추고_그대로_알린다() {
        PlaceResolver resolver = new PlaceResolver(
                text -> new ExtractionResult(List.of(new Mention("어니언", "", "", "")), ""),
                query -> { throw new SearchAuthException("키 없음"); },
                new Scorer(cfg), new ClusterAdjuster(cfg), cfg, executor, 2, SearchQuota.UNLIMITED);
        assertThatThrownBy(() -> resolver.resolve("글", 3)).isInstanceOf(SearchAuthException.class);
    }
}
