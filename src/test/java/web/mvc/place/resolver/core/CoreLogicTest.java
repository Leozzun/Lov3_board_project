package web.mvc.place.resolver.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Spring 없이 돌아가는 핵심 로직 테스트 (place-resolver-lab에서 가져옴). 점수 가중치나 규칙을 바꾸고 나면 이걸 먼저 돌려보세요. */
class CoreLogicTest {

    private final ScoringConfig cfg = ScoringConfig.defaults();
    private final Scorer scorer = new Scorer(cfg);

    private static PlaceCandidate place(String id, String name, String code, String addr, double lat, double lng) {
        return new PlaceCandidate(id, name, code, "", addr, addr, lat, lng, "", "");
    }

    @Test
    void 지점명과_공백은_이름_비교에서_무시된다() {
        assertThat(KoreanText.baseName("어니언 성수점")).isEqualTo("어니언");
        assertThat(KoreanText.baseName("성수점")).isEqualTo("성수점");
        assertThat(Similarity.nameSimilarity("어니언 성수", "어니언성수")).isGreaterThanOrEqualTo(0.99);
        assertThat(Similarity.nameSimilarity("스타벅스", "스타벅스 성수역점")).isGreaterThanOrEqualTo(0.9);
        assertThat(Similarity.nameSimilarity("어니언 성수", "대림창고")).isLessThan(0.5);
    }

    @Test
    void 동네_별칭과_접미사를_주소와_맞춰본다() {
        assertThat(RegionAliases.matchFraction("성수동", "서울 성동구 성수동2가")).isEqualTo(1.0);
        assertThat(RegionAliases.matchFraction("홍대", "서울 마포구 서교동")).isEqualTo(1.0);
        assertThat(RegionAliases.matchFraction("", "서울 성동구")).isNull();
        // Google 도로명 주소(동 이름 없음)도 구 이름으로 맞춤
        assertThat(RegionAliases.matchFraction("성수동", "대한민국 서울특별시 성동구 아차산로9길 8")).isEqualTo(1.0);
        assertThat(RegionAliases.matchFraction("성수동", "대한민국 서울특별시 종로구 계동길 5")).isEqualTo(0.0);
    }

    @Test
    void 지역과_카테고리가_맞는_후보가_더_높은_점수를_받는다() {
        Mention onion = new Mention("어니언", "성수동", "카페", "");
        ScoredCandidate good = scorer.score(onion, place("1", "어니언 성수", "CE7", "서울 성동구 성수동2가", 37.5446, 127.0560));
        ScoredCandidate wrongRegion = scorer.score(onion, place("2", "어니언 안국", "CE7", "서울 종로구 계동", 37.5780, 126.9860));
        assertThat(good.total()).isGreaterThan(wrongRegion.total());
    }

    @Test
    void 동점_지점은_코스_중심에서_가까운_쪽이_선택된다() {
        Mention m1 = new Mention("대림창고", "성수동", "카페", "");
        Mention m2 = new Mention("서울숲", "성수동", "관광", "");
        Mention m3 = new Mention("OO베이커리", "", "", "");

        List<ScoredCandidate> l1 = new ArrayList<>(List.of(
                scorer.score(m1, place("a1", "대림창고", "CE7", "서울 성동구 성수동2가", 37.5420, 127.0640))));
        List<ScoredCandidate> l2 = new ArrayList<>(List.of(
                scorer.score(m2, place("b1", "서울숲", "AT4", "서울 성동구 성수동1가", 37.5444, 127.0374))));
        List<ScoredCandidate> l3 = new ArrayList<>(List.of(
                scorer.score(m3, place("c1", "OO베이커리", "FD6", "부산 해운대구", 35.1631, 129.1635)),
                scorer.score(m3, place("c2", "OO베이커리", "FD6", "서울 성동구 성수동2가", 37.5450, 127.0560))));
        l3.sort(ScoredCandidate.BY_TOTAL_DESC);

        assertThat(Classifier.classify(l3, cfg)).isEqualTo(Confidence.MEDIUM);

        List<List<ScoredCandidate>> out = new ClusterAdjuster(cfg).adjust(List.of(l1, l2, l3));
        assertThat(out.get(2).get(0).candidate().id()).isEqualTo("c2");
        assertThat(Classifier.classify(out.get(2), cfg)).isEqualTo(Confidence.HIGH);
    }

    @Test
    void 관련_없는_후보만_있으면_LOW_결과가_없으면_NOT_FOUND() {
        ScoredCandidate weak = scorer.score(new Mention("어니언", "성수동", "카페", ""),
                place("9", "전혀 다른 곳", "FD6", "부산", 35.0, 129.0));
        assertThat(Classifier.classify(List.of(weak), cfg)).isEqualTo(Confidence.LOW);
        assertThat(Classifier.classify(List.of(), cfg)).isEqualTo(Confidence.NOT_FOUND);
    }

    @Test
    void 검색어는_지역을_앞에_붙이고_최대_3개다() {
        List<String> q = QueryBuilder.build(new Mention("어니언 성수점", "서울 성수동", "카페", ""));
        assertThat(q).hasSizeLessThanOrEqualTo(3);
        assertThat(q.get(0)).isEqualTo("성수동 어니언 성수점");
    }

    @Test
    void LOV3는_검색어를_최대_2개만_만든다() {
        List<String> q = QueryBuilder.build(new Mention("어니언 성수점", "서울 성수동", "카페", ""), 2);
        assertThat(q).containsExactly("성수동 어니언 성수점", "어니언 성수점");
    }
}
