package web.mvc.dto.home;

// 홈 섹션 하나 (U6). 실패하면 data=null, error="UNAVAILABLE" → 화면은 그 자리만 "불러오지 못했어요", 나머지 섹션은 그대로
// 섹션을 쓰지 않는 경우(관리자의 시간표 등)는 섹션 자체가 null
public record HomeSection<T>(T data, String error) {

    public static final String UNAVAILABLE = "UNAVAILABLE";

    public static <T> HomeSection<T> ok(T data) {
        return new HomeSection<>(data, null);
    }

    public static <T> HomeSection<T> failed() {
        return new HomeSection<>(null, UNAVAILABLE);
    }
}
