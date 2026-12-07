package web.mvc.service.impl;

import org.junit.jupiter.api.Test;
import web.mvc.domain.Region;
import web.mvc.place.resolver.core.RegionAliases;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// 7-4 보완: Google 주소 → 지역 추천 (수도권은 시/군/구, 비수도권은 시/도 단위)
class RegionSuggestTest {

    private static Region region(long id, String sido, String sigungu) {
        Region r = new Region();
        r.setRegionId(id);
        r.setSido(sido);
        r.setSigungu(sigungu);
        return r;
    }

    private final List<Region> regions = List.of(
            region(1, "서울특별시", "중구"),
            region(2, "서울특별시", "성동구"),
            region(3, "인천광역시", "중구"),
            region(4, "경기도", "수원시"),
            region(10, "부산광역시", Region.WHOLE_SIDO),
            region(11, "경상남도", Region.WHOLE_SIDO),
            region(12, "전북특별자치도", Region.WHOLE_SIDO),
            region(13, "제주특별자치도", Region.WHOLE_SIDO));

    @Test
    void 수도권은_시군구까지_맞춘다() {
        assertThat(AdminPlaceServiceImpl.suggestRegion("대한민국 서울특별시 성동구 아차산로9길 8", regions)).isEqualTo(2L);
        assertThat(AdminPlaceServiceImpl.suggestRegion("대한민국 인천광역시 중구 신포로 1", regions)).isEqualTo(3L);   // 서울 중구와 헷갈리지 않음
        assertThat(AdminPlaceServiceImpl.suggestRegion("대한민국 경기도 수원시 팔달구 정조로 1", regions)).isEqualTo(4L);
    }

    @Test
    void 비수도권은_시도로_맞춘다() {
        assertThat(AdminPlaceServiceImpl.suggestRegion("대한민국 부산광역시 해운대구 해운대해변로 264", regions)).isEqualTo(10L);
        assertThat(AdminPlaceServiceImpl.suggestRegion("대한민국 경상남도 통영시 도남로 1", regions)).isEqualTo(11L);
        assertThat(AdminPlaceServiceImpl.suggestRegion("대한민국 제주특별자치도 제주시 첨단로 1", regions)).isEqualTo(13L);
        // Google 주소에 예전 이름이 나와도
        assertThat(AdminPlaceServiceImpl.suggestRegion("대한민국 전라북도 전주시 완산구 1", regions)).isEqualTo(12L);
    }

    @Test
    void 목록에_없는_시도나_빈_주소는_null() {
        assertThat(AdminPlaceServiceImpl.suggestRegion("대한민국 대구광역시 중구 1", regions)).isNull();
        assertThat(AdminPlaceServiceImpl.suggestRegion("", regions)).isNull();
        assertThat(AdminPlaceServiceImpl.suggestRegion(null, regions)).isNull();
    }

    @Test
    void 표시_이름은_시도_짧은_이름() {
        assertThat(region(1, "서울특별시", "성동구").getDisplayName()).isEqualTo("서울 성동구");
        assertThat(region(1, "부산광역시", Region.WHOLE_SIDO).getDisplayName()).isEqualTo("부산");
        assertThat(region(1, "경상남도", Region.WHOLE_SIDO).getDisplayName()).isEqualTo("경남");
        assertThat(region(1, "충청북도", Region.WHOLE_SIDO).getDisplayName()).isEqualTo("충북");
        assertThat(region(1, "세종특별자치시", Region.WHOLE_SIDO).getDisplayName()).isEqualTo("세종");
        assertThat(region(1, "전북특별자치도", Region.WHOLE_SIDO).getDisplayName()).isEqualTo("전북");
    }

    @Test
    void 장소_점수의_지역_힌트도_비수도권_주소와_맞는다() {
        assertThat(RegionAliases.matchFraction("해운대", "대한민국 부산광역시 해운대구 해운대해변로 264")).isEqualTo(1.0);
        assertThat(RegionAliases.matchFraction("부산", "대한민국 부산광역시 해운대구 해운대해변로 264")).isEqualTo(1.0);
        assertThat(RegionAliases.matchFraction("통영", "대한민국 경상남도 통영시 도남로 1")).isEqualTo(1.0);
    }
}
