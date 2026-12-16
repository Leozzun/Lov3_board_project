package web.mvc.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.core.exception.ApiCallAttemptTimeoutException;
import software.amazon.awssdk.core.exception.ApiCallTimeoutException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvokeRequest;
import software.amazon.awssdk.services.lambda.model.InvokeResponse;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Semaphore;

/**
 * AI 호출 (Spring → Lambda → Bedrock)
 * - 함수 이름으로 호출 (ARN·계정 ID는 설정·저장소에 두지 않음), 모델 ID는 Lambda 환경변수
 * - 응답 {"statusCode":200,"body":"<JSON 문자열>"} → body를 한 번 더 파싱해서 반환
 * - 사이트가 멈추지 않게: 동시 호출 제한(기다리지 않고 바로 거절), 하루 호출 제한, 시간 제한(LambdaClient 설정)
 *   실패하면 AiUnavailableException → 호출한 기능이 대체 동작
 * - 로그에 요청·응답 내용(사용자 글, 모델 출력)은 남기지 않음
 */
@Slf4j
@Component
public class AiClient {

    private final LambdaClient lambdaClient;
    private final AiUsageLimiter usageLimiter;
    private final ObjectMapper objectMapper;
    private final String functionName;
    private final Semaphore slots;

    public AiClient(LambdaClient lambdaClient, AiUsageLimiter usageLimiter, ObjectMapper objectMapper,
                    @Value("${ai.lambda.function-name:}") String functionName,
                    @Value("${ai.max-concurrent}") int maxConcurrent) {
        this.lambdaClient = lambdaClient;
        this.usageLimiter = usageLimiter;
        this.objectMapper = objectMapper;
        this.functionName = functionName.strip();
        this.slots = new Semaphore(maxConcurrent);
    }

    // 기능 호출: payload에 task를 붙여 보냄. 성공하면 body(JSON)
    public JsonNode invoke(AiFeature feature, Map<String, Object> payload) {
        return call(feature.getTask(), payload, feature);
    }

    // 연결 확인: Lambda가 Bedrock을 부르지 않고 설정된 모델 ID만 돌려줌 (하루 제한에 세지 않음)
    public JsonNode ping() {
        return call("ping", Map.of(), null);
    }

    public String functionName() {
        return functionName;
    }

    private JsonNode call(String task, Map<String, Object> payload, AiFeature feature) {
        if (functionName.isEmpty()) {
            throw new AiUnavailableException(AiUnavailableException.Reason.NOT_CONFIGURED);
        }
        if (!slots.tryAcquire()) {
            log.warn("AI 호출 거절 (동시 호출 한도): task={}", task);
            record(feature, AiOutcome.REJECTED);
            throw new AiUnavailableException(AiUnavailableException.Reason.BUSY);
        }
        long started = System.currentTimeMillis();
        try {
            if (feature != null && !usageLimiter.tryAcquire(feature)) {
                log.warn("AI 호출 거절 (하루 한도): task={}", task);
                record(feature, AiOutcome.REJECTED);
                throw new AiUnavailableException(AiUnavailableException.Reason.DAILY_LIMIT);
            }
            Map<String, Object> request = new HashMap<>(payload);
            request.put("task", task);
            InvokeResponse response = lambdaClient.invoke(InvokeRequest.builder()
                    .functionName(functionName)
                    .payload(SdkBytes.fromByteArray(objectMapper.writeValueAsBytes(request)))
                    .build());
            return readBody(task, response, started, feature);
        } catch (AiUnavailableException e) {
            throw e;
        } catch (ApiCallTimeoutException | ApiCallAttemptTimeoutException e) {
            log.warn("AI 호출 시간 초과: task={}, {}ms", task, System.currentTimeMillis() - started);
            record(feature, AiOutcome.TIMEOUT);
            throw new AiUnavailableException(AiUnavailableException.Reason.TIMEOUT);
        } catch (JsonProcessingException e) {
            log.warn("AI 응답 형식 오류: task={}, {}", task, e.getClass().getSimpleName());
            record(feature, AiOutcome.FORMAT);
            throw new AiUnavailableException(AiUnavailableException.Reason.FAILED);
        } catch (SdkException | IOException e) {
            log.warn("AI 호출 실패: task={}, {}", task, e.getClass().getSimpleName());
            record(feature, AiOutcome.FAILED);
            throw new AiUnavailableException(AiUnavailableException.Reason.FAILED);
        } finally {
            slots.release();
        }
    }

    // 응답은 정상이지만 기능 쪽에서 모델 출력을 못 읽었을 때 (시간표·장소 파서가 부름)
    public void recordFormatError(AiFeature feature) {
        record(feature, AiOutcome.FORMAT);
    }

    // 건수 기록이 실패해도 AI 기능의 대체 동작은 그대로 (ping은 feature가 없어서 안 셈)
    private void record(AiFeature feature, AiOutcome outcome) {
        if (feature == null) return;
        try {
            usageLimiter.record(feature, outcome);
        } catch (RuntimeException e) {
            log.warn("AI 실패 건수 기록 실패: {} ({})", outcome.key(feature), e.getClass().getSimpleName());
        }
    }

    private JsonNode readBody(String task, InvokeResponse response, long started, AiFeature feature) throws IOException {
        long elapsed = System.currentTimeMillis() - started;
        if (response.functionError() != null) {
            log.warn("AI Lambda 오류: task={}, functionError={}, {}ms", task, response.functionError(), elapsed);
            record(feature, AiOutcome.FAILED);
            throw new AiUnavailableException(AiUnavailableException.Reason.FAILED);
        }
        JsonNode envelope = objectMapper.readTree(response.payload().asByteArray());
        int status = envelope.path("statusCode").asInt(-1);
        JsonNode body = objectMapper.readTree(envelope.path("body").asText("{}"));
        if (status != 200) {
            log.warn("AI 응답 오류: task={}, status={}, error={}, awsCode={}, {}ms",
                    task, status, body.path("error").asText(), body.path("awsCode").asText(""), elapsed);
            record(feature, status == -1 ? AiOutcome.FORMAT : AiOutcome.FAILED);   // -1: statusCode가 없는 응답
            throw new AiUnavailableException(AiUnavailableException.Reason.FAILED);
        }
        log.info("AI 호출: task={}, {}ms, tokens={}/{}", task, elapsed,
                body.path("inputTokens").asInt(0), body.path("outputTokens").asInt(0));
        return body;
    }
}
