package web.mvc.place.resolver.extract;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import web.mvc.ai.AiClient;
import web.mvc.ai.AiFeature;
import web.mvc.ai.AiUnavailableException;
import web.mvc.place.resolver.core.Mention;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

// 7-1: Lambda 장소 추출 결과 파싱 (AiClient는 Mock)
class LambdaPlaceExtractorTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final AiClient aiClient = mock(AiClient.class);
    private final LambdaPlaceExtractor extractor = new LambdaPlaceExtractor(aiClient, mapper);

    private static final String JSON = """
            {"overall_region":"성수","places":[{"name":"어니언","region":"성수동","category":"카페","evidence":"어니언 갔다가"},\
            {"name":"서울숲","region":"","category":"관광","evidence":"서울숲 산책"}]}""";

    @Test
    void 순수_JSON() {
        ExtractionResult r = extractor.parse(JSON);
        assertThat(r.overallRegion()).isEqualTo("성수");
        assertThat(r.mentions()).containsExactly(
                new Mention("어니언", "성수동", "카페", "어니언 갔다가"),
                new Mention("서울숲", "성수", "관광", "서울숲 산책"));   // 장소별 지역이 없으면 글 전체 지역
    }

    @Test
    void 코드블록으로_감싸져_와도_파싱한다() {
        assertThat(extractor.parse("```json\n" + JSON + "\n```").mentions()).hasSize(2);
        assertThat(extractor.parse("```\n" + JSON + "\n```\n").mentions()).hasSize(2);
        assertThat(extractor.parse("  ```JSON " + JSON + "```").mentions()).hasSize(2);
    }

    @Test
    void 코드블록_앞뒤에_설명_문장이_있어도_파싱한다() {
        String raw = "다음은 추출 결과입니다.\n```json\n" + JSON + "\n```\n이상입니다.";
        assertThat(extractor.parse(raw).mentions()).extracting(Mention::name).containsExactly("어니언", "서울숲");
    }

    @Test
    void JSON이_없거나_깨지면_예외_메시지에_모델_출력을_넣지_않는다() {
        assertThatThrownBy(() -> extractor.parse("장소를 찾지 못했어요 비밀메모"))
                .isInstanceOf(ExtractionException.class).hasMessageNotContaining("비밀메모");
        assertThatThrownBy(() -> extractor.parse("```json\n{\"places\": [비밀메모}\n```"))
                .isInstanceOf(ExtractionException.class).hasMessageNotContaining("비밀메모");
    }

    @Test
    void 이름이_빈_장소는_건너뛰고_최대_8개() {
        StringBuilder places = new StringBuilder("{\"name\":\"  \"}");
        for (int i = 1; i <= 10; i++) {
            places.append(",{\"name\":\"가게").append(i).append("\"}");
        }
        ExtractionResult r = extractor.parse("{\"places\":[" + places + "]}");
        assertThat(r.mentions()).hasSize(8);
        assertThat(r.mentions().get(0).name()).isEqualTo("가게1");
        assertThat(r.overallRegion()).isEmpty();
        assertThat(extractor.parse("{\"overall_region\":\"\",\"places\":[]}").mentions()).isEmpty();
    }

    @Test
    void AiClient로_글을_보내고_body_text를_파싱한다_긴_글은_6000자로_자른다() {
        given(aiClient.invoke(eq(AiFeature.PLACE_EXTRACT), any())).willReturn(mapper.valueToTree(Map.of("text", "```json\n" + JSON + "\n```")));

        assertThat(extractor.extract("성수 카페 어니언").mentions()).hasSize(2);
        verify(aiClient).invoke(AiFeature.PLACE_EXTRACT, Map.of("text", "성수 카페 어니언"));

        extractor.extract("가".repeat(7000));
        verify(aiClient).invoke(AiFeature.PLACE_EXTRACT, Map.of("text", "가".repeat(6000)));
    }

    @Test
    void 모델_출력을_못_읽으면_형식_오류로_센다() {
        given(aiClient.invoke(eq(AiFeature.PLACE_EXTRACT), any())).willReturn(mapper.valueToTree(Map.of("text", "장소가 없어요")));
        assertThatThrownBy(() -> extractor.extract("글")).isInstanceOf(ExtractionException.class);
        verify(aiClient).recordFormatError(AiFeature.PLACE_EXTRACT);
    }

    @Test
    void AI를_못_쓰면_AiUnavailableException이_그대로_올라간다() {
        given(aiClient.invoke(eq(AiFeature.PLACE_EXTRACT), any()))
                .willThrow(new AiUnavailableException(AiUnavailableException.Reason.DAILY_LIMIT));
        assertThatThrownBy(() -> extractor.extract("글")).isInstanceOf(AiUnavailableException.class);
    }
}
