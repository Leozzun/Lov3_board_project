package web.mvc.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import web.mvc.ai.AiClient;
import web.mvc.ai.AiUnavailableException;
import web.mvc.ai.AiUsageLimiter;
import web.mvc.dto.ai.AiStatusResDto;
import web.mvc.service.AiAdminService;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AiAdminServiceImpl implements AiAdminService {

    private final AiClient aiClient;
    private final AiUsageLimiter usageLimiter;

    @Override
    public AiStatusResDto ping() {
        Map<String, Integer> limits = new LinkedHashMap<>();
        usageLimiter.limits().forEach((feature, limit) -> limits.put(feature.name(), limit));
        limits.put("TOTAL", usageLimiter.totalLimit());

        long started = System.currentTimeMillis();
        try {
            JsonNode body = aiClient.ping();
            Map<String, String> models = new LinkedHashMap<>();
            body.path("models").fields().forEachRemaining(e -> models.put(e.getKey(), e.getValue().asText()));
            return new AiStatusResDto(true, aiClient.functionName(), models, System.currentTimeMillis() - started, null,
                    usageLimiter.todayCounts(), limits);
        } catch (AiUnavailableException e) {
            return new AiStatusResDto(false, aiClient.functionName(), Map.of(), System.currentTimeMillis() - started,
                    e.getReason().name(), usageLimiter.todayCounts(), limits);
        }
    }
}
