package web.mvc.ai;

/**
 * AI를 지금 쓸 수 없음 → 기능마다 대체 동작 (장소 추출은 안내, 매칭은 규칙 기반)
 * 화면에 그대로 보여줘도 되는 문구만 메시지로 (내부 오류 내용은 로그에만)
 */
public class AiUnavailableException extends RuntimeException {

    public enum Reason {
        NOT_CONFIGURED,   // 함수 이름 설정 없음
        BUSY,             // 동시 호출 한도
        DAILY_LIMIT,      // 하루 호출 한도 (기능별 또는 전체)
        TIMEOUT,          // 시간 초과
        FAILED            // Lambda·Bedrock 오류, 응답 형식 오류
    }

    private final Reason reason;

    public AiUnavailableException(Reason reason) {
        super(reason == Reason.DAILY_LIMIT
                ? "오늘 AI 사용 한도를 다 썼어요. 내일 다시 시도해 주세요."
                : "지금은 AI 기능을 사용할 수 없어요. 잠시 후 다시 시도해 주세요.");
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}
