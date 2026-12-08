package web.mvc.exception;

// 꺼진 기능의 API를 부름 → 404 (없는 주소와 같은 응답, FeatureFlags)
public class FeatureDisabledException extends RuntimeException {

    public FeatureDisabledException() {
        super("요청한 주소를 찾을 수 없습니다.");
    }
}
