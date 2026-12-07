package web.mvc.dto.ai;

import lombok.Getter;

import java.util.Map;

// 관리자 AI 연결 확인: Lambda까지 왕복 결과, Lambda에 설정된 모델 ID, 오늘 호출 수와 한도
@Getter
public class AiStatusResDto {

    private final boolean ok;
    private final String functionName;
    private final Map<String, String> models;     // task → 모델 ID (Lambda 환경변수)
    private final long elapsedMs;
    private final String message;                 // 실패 이유 (화면 표시용)
    private final Map<String, Integer> todayCounts;
    private final Map<String, Integer> limits;    // 기능별 + TOTAL

    public AiStatusResDto(boolean ok, String functionName, Map<String, String> models, long elapsedMs, String message,
                          Map<String, Integer> todayCounts, Map<String, Integer> limits) {
        this.ok = ok;
        this.functionName = functionName;
        this.models = models;
        this.elapsedMs = elapsedMs;
        this.message = message;
        this.todayCounts = todayCounts;
        this.limits = limits;
    }
}
