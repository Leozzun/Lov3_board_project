package web.mvc.ai;

/**
 * AI 호출이 성공하지 못한 종류 (관리자 지표용, U8). ai_daily_usage에 "기능_종류" 키로 하루 건수만 셈 (회원 정보 없음)
 * 하루 한도는 기능 이름 키만 더하므로 이 키들은 한도에 섞이지 않음
 */
public enum AiOutcome {
    FAILED,      // Lambda까지 간 뒤 오류
    TIMEOUT,     // 시간 초과
    FORMAT,      // 응답은 왔지만 형식이 깨져 못 읽음
    REJECTED;    // 보내기 전 거절 (하루 한도, 동시 호출 한도). 호출 수·실패율에 넣지 않음

    public String key(AiFeature feature) {
        return feature.name() + "_" + name();
    }

    public static boolean isOutcomeKey(String key) {
        for (AiFeature feature : AiFeature.values()) {
            for (AiOutcome outcome : values()) {
                if (outcome.key(feature).equals(key)) return true;
            }
        }
        return false;
    }
}
