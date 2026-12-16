package web.mvc.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.core.exception.ApiCallTimeoutException;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvokeRequest;
import software.amazon.awssdk.services.lambda.model.InvokeResponse;

import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

// 6단계: AI 호출 (Lambda는 Mock, 하루 제한은 로컬 MySQL ai_daily_usage)
@SpringBootTest
@TestPropertySource(properties = "ai.limit.place-extract=2")
class AiClientTest {

    @Autowired private AiClient aiClient;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AiUsageLimiter usageLimiter;
    @MockBean private LambdaClient lambdaClient;

    @BeforeEach
    @AfterEach
    void clearToday() {
        jdbcTemplate.update("DELETE FROM ai_daily_usage WHERE usage_date = ?", LocalDate.now());
    }

    private static InvokeResponse lambdaReturns(String envelopeJson) {
        return InvokeResponse.builder().statusCode(200).payload(SdkBytes.fromUtf8String(envelopeJson)).build();
    }

    private void reasonIs(Runnable call, AiUnavailableException.Reason reason) {
        assertThatThrownBy(call::run).isInstanceOf(AiUnavailableException.class)
                .satisfies(e -> assertThat(((AiUnavailableException) e).getReason()).isEqualTo(reason));
    }

    @Test
    void 응답_body를_한_번_더_파싱하고_task를_붙여_보낸다() throws Exception {
        given(lambdaClient.invoke(any(InvokeRequest.class))).willReturn(lambdaReturns(
                "{\"statusCode\":200,\"body\":\"{\\\"text\\\":\\\"결과\\\",\\\"inputTokens\\\":12}\"}"));

        JsonNode body = aiClient.invoke(AiFeature.PLACE_EXTRACT, Map.of("text", "성수 카페"));

        assertThat(body.get("text").asText()).isEqualTo("결과");
        ArgumentCaptor<InvokeRequest> request = ArgumentCaptor.forClass(InvokeRequest.class);
        verify(lambdaClient).invoke(request.capture());
        assertThat(request.getValue().functionName()).isEqualTo("lov3-ai-dev");
        JsonNode sent = objectMapper.readTree(request.getValue().payload().asByteArray());
        assertThat(sent.get("task").asText()).isEqualTo("place_extract");
        assertThat(sent.get("text").asText()).isEqualTo("성수 카페");
    }

    @Test
    void Lambda_오류_응답_함수_오류_시간_초과는_대체_동작용_예외() {
        given(lambdaClient.invoke(any(InvokeRequest.class)))
                .willReturn(lambdaReturns("{\"statusCode\":502,\"body\":\"{\\\"error\\\":\\\"BEDROCK_ERROR\\\"}\"}"))
                .willReturn(InvokeResponse.builder().statusCode(200).functionError("Unhandled")
                        .payload(SdkBytes.fromUtf8String("{\"errorMessage\":\"boom\"}")).build())
                .willThrow(ApiCallTimeoutException.create(35000))
                .willReturn(lambdaReturns("not json"));

        jdbcTemplate.update("DELETE FROM ai_daily_usage WHERE usage_date = ?", LocalDate.now());
        reasonIs(() -> aiClient.invoke(AiFeature.SAFETY_CHECK, Map.of()), AiUnavailableException.Reason.FAILED);
        reasonIs(() -> aiClient.invoke(AiFeature.SAFETY_CHECK, Map.of()), AiUnavailableException.Reason.FAILED);
        reasonIs(() -> aiClient.invoke(AiFeature.SAFETY_CHECK, Map.of()), AiUnavailableException.Reason.TIMEOUT);
        reasonIs(() -> aiClient.invoke(AiFeature.SAFETY_CHECK, Map.of()), AiUnavailableException.Reason.FAILED);
    }

    private int count(String key) {
        return jdbcTemplate.queryForObject("SELECT COALESCE(SUM(call_count), 0) FROM ai_daily_usage WHERE usage_date = ? AND feature = ?",
                Integer.class, LocalDate.now(), key);
    }

    // U8 관리자 지표: 종류별 키로 세고, 호출 수·하루 한도·관리자 오늘 횟수에는 안 섞임
    @Test
    void 실패는_종류별로_세고_한도_계산에는_섞이지_않는다() {
        given(lambdaClient.invoke(any(InvokeRequest.class)))
                .willReturn(lambdaReturns("{\"statusCode\":502,\"body\":\"{}\"}"))
                .willThrow(ApiCallTimeoutException.create(35000))
                .willReturn(lambdaReturns("not json"))
                .willReturn(lambdaReturns("{}"))
                .willReturn(lambdaReturns("{\"statusCode\":200,\"body\":\"{}\"}"));
        for (int i = 0; i < 4; i++) {
            assertThatThrownBy(() -> aiClient.invoke(AiFeature.SAFETY_CHECK, Map.of())).isInstanceOf(AiUnavailableException.class);
        }
        aiClient.invoke(AiFeature.SAFETY_CHECK, Map.of());

        assertThat(count("SAFETY_CHECK")).isEqualTo(5);
        assertThat(count("SAFETY_CHECK_FAILED")).isEqualTo(1);
        assertThat(count("SAFETY_CHECK_TIMEOUT")).isEqualTo(1);
        assertThat(count("SAFETY_CHECK_FORMAT")).isEqualTo(2);       // 깨진 JSON, statusCode 없음
        assertThat(count("SAFETY_CHECK_REJECTED")).isZero();
        assertThat(usageLimiter.todayCounts()).containsOnlyKeys("SAFETY_CHECK");

        // 실패 키가 아무리 커도 전체 한도(호출 수 합)에 안 걸림
        jdbcTemplate.update("UPDATE ai_daily_usage SET call_count = 100000 WHERE usage_date = ? AND feature = 'SAFETY_CHECK_FAILED'", LocalDate.now());
        assertThat(aiClient.invoke(AiFeature.SAFETY_CHECK, Map.of())).isNotNull();
    }

    @Test
    void 실패_키는_모두_feature_칸_30자_안이고_기능_이름과_겹치지_않는다() {
        for (AiFeature f : AiFeature.values()) {
            assertThat(AiOutcome.isOutcomeKey(f.name())).isFalse();
            for (AiOutcome o : AiOutcome.values()) assertThat(o.key(f)).hasSizeLessThanOrEqualTo(30);
        }
        assertThat(AiOutcome.isOutcomeKey("GOOGLE_TEXT_SEARCH")).isFalse();
    }

    @Test
    void 기능별_하루_한도를_넘으면_Lambda를_부르지_않는다_실패해도_횟수는_차감() {
        given(lambdaClient.invoke(any(InvokeRequest.class)))
                .willReturn(lambdaReturns("{\"statusCode\":502,\"body\":\"{}\"}"))
                .willReturn(lambdaReturns("{\"statusCode\":200,\"body\":\"{}\"}"));

        reasonIs(() -> aiClient.invoke(AiFeature.PLACE_EXTRACT, Map.of()), AiUnavailableException.Reason.FAILED);
        aiClient.invoke(AiFeature.PLACE_EXTRACT, Map.of());
        reasonIs(() -> aiClient.invoke(AiFeature.PLACE_EXTRACT, Map.of()), AiUnavailableException.Reason.DAILY_LIMIT);

        verify(lambdaClient, times(2)).invoke(any(InvokeRequest.class));
        assertThat(jdbcTemplate.queryForObject("SELECT call_count FROM ai_daily_usage WHERE usage_date = ? AND feature = 'PLACE_EXTRACT'",
                Integer.class, LocalDate.now())).isEqualTo(2);
        assertThat(count("PLACE_EXTRACT_REJECTED")).isEqualTo(1);    // 거절은 호출 수에 안 섞임
    }

    @Test
    void 전체_하루_한도를_넘으면_다른_기능도_막는다() {
        jdbcTemplate.update("INSERT INTO ai_daily_usage (usage_date, feature, call_count) VALUES (?, 'SAFETY_CHECK', 1000)", LocalDate.now());

        reasonIs(() -> aiClient.invoke(AiFeature.GROUP_INTRO, Map.of()), AiUnavailableException.Reason.DAILY_LIMIT);
        verify(lambdaClient, never()).invoke(any(InvokeRequest.class));
    }

    @Test
    void ping은_하루_한도에_세지_않는다() {
        given(lambdaClient.invoke(any(InvokeRequest.class))).willReturn(lambdaReturns(
                "{\"statusCode\":200,\"body\":\"{\\\"models\\\":{\\\"place_extract\\\":\\\"m\\\"}}\"}"));

        assertThat(aiClient.ping().path("models").path("place_extract").asText()).isEqualTo("m");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ai_daily_usage WHERE usage_date = ?", Integer.class, LocalDate.now())).isZero();
    }

    // ---------- 스프링 없이 ----------

    @Test
    void 동시_호출_한도를_넘으면_기다리지_않고_바로_거절_함수_이름이_없으면_거절() throws Exception {
        LambdaClient slowLambda = mock(LambdaClient.class);
        AiUsageLimiter limiter = mock(AiUsageLimiter.class);
        given(limiter.tryAcquire(any())).willReturn(true);
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        given(slowLambda.invoke(any(InvokeRequest.class))).willAnswer(inv -> {
            entered.countDown();
            release.await(5, TimeUnit.SECONDS);
            return lambdaReturns("{\"statusCode\":200,\"body\":\"{}\"}");
        });
        AiClient client = new AiClient(slowLambda, limiter, objectMapper, "fn", 1);

        Thread first = new Thread(() -> client.invoke(AiFeature.PLACE_EXTRACT, Map.of()));
        first.start();
        assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();
        long started = System.currentTimeMillis();
        reasonIs(() -> client.invoke(AiFeature.PLACE_EXTRACT, Map.of()), AiUnavailableException.Reason.BUSY);
        assertThat(System.currentTimeMillis() - started).isLessThan(1000);
        verify(limiter).record(AiFeature.PLACE_EXTRACT, AiOutcome.REJECTED);
        release.countDown();
        first.join();
        client.invoke(AiFeature.PLACE_EXTRACT, Map.of());   // 끝나면 다시 가능

        AiClient notConfigured = new AiClient(slowLambda, limiter, objectMapper, " ", 3);
        reasonIs(() -> notConfigured.invoke(AiFeature.PLACE_EXTRACT, Map.of()), AiUnavailableException.Reason.NOT_CONFIGURED);
    }
}
