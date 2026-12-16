package web.mvc.place.resolver.extract;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import web.mvc.ai.AiClient;
import web.mvc.ai.AiFeature;
import web.mvc.place.resolver.core.Mention;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 글 → 장소 언급 목록 (Lambda task "place_extract"를 AiClient로 호출)
 * - 시스템 프롬프트·출력 형식은 Lambda 코드(lambda/lov3_ai)에 있음. 여기서는 모델 출력(body.text) 파싱만
 * - AI를 못 쓰면(설정 없음, 바쁨, 하루 한도, 시간 초과, 실패) AiUnavailableException이 그대로 올라감 → 호출한 쪽이 대체 동작
 * - 예외 메시지에 모델 출력을 넣지 않음 (글 내용이 들어 있을 수 있어서)
 */
@Component
public class LambdaPlaceExtractor implements PlaceExtractor {

    static final int MAX_INPUT_CHARS = 6000;    // Lambda의 PLACE_MAX_INPUT_CHARS와 같음
    static final int MAX_PLACES = 8;

    // 앞뒤 코드블록 표시: ```json, ``` (프롬프트에서 쓰지 말라고 해도 실제로 붙어 옴, 6단계 실측)
    private static final Pattern FENCE_START = Pattern.compile("^\\s*```[a-zA-Z]*\\s*");
    private static final Pattern FENCE_END = Pattern.compile("\\s*```\\s*$");

    private final AiClient aiClient;
    private final ObjectMapper mapper;

    public LambdaPlaceExtractor(AiClient aiClient, ObjectMapper mapper) {
        this.aiClient = aiClient;
        this.mapper = mapper;
    }

    @Override
    public ExtractionResult extract(String text) {
        String input = text.length() > MAX_INPUT_CHARS ? text.substring(0, MAX_INPUT_CHARS) : text;
        JsonNode body = aiClient.invoke(AiFeature.PLACE_EXTRACT, Map.of("text", input));
        try {
            return parse(body.path("text").asText(""));
        } catch (ExtractionException e) {
            aiClient.recordFormatError(AiFeature.PLACE_EXTRACT);
            throw e;
        }
    }

    /** 코드블록 표시를 벗기고, 모델이 앞뒤에 말을 덧붙여도 JSON 부분만 떼어 파싱해요. */
    ExtractionResult parse(String raw) {
        String stripped = FENCE_END.matcher(FENCE_START.matcher(raw).replaceFirst("")).replaceFirst("");
        int start = stripped.indexOf('{');
        int end = stripped.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new ExtractionException("모델 응답에서 JSON을 찾지 못했어요.");
        }
        try {
            JsonNode root = mapper.readTree(stripped.substring(start, end + 1));
            String overall = root.path("overall_region").asText("");

            List<Mention> mentions = new ArrayList<>();
            for (JsonNode p : root.path("places")) {
                String name = p.path("name").asText("").trim();
                if (name.isEmpty()) {
                    continue;
                }
                String region = p.path("region").asText("").trim();
                if (region.isEmpty()) {
                    region = overall;   // 장소별 지역이 없으면 글 전체 지역을 대신 사용
                }
                mentions.add(new Mention(name, region, p.path("category").asText(""), p.path("evidence").asText("")));
                if (mentions.size() >= MAX_PLACES) {
                    break;
                }
            }
            return new ExtractionResult(mentions, overall);
        } catch (Exception e) {
            throw new ExtractionException("모델 응답 JSON 파싱에 실패했어요.", e);
        }
    }
}
