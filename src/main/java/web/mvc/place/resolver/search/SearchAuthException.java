package web.mvc.place.resolver.search;

/** 키 없음·키 거부·할당량 초과처럼 "다시 시도해도 소용없는" 오류. 조용히 넘기지 않고 화면에 그대로 알려줘요. */
public class SearchAuthException extends RuntimeException {

    public SearchAuthException(String message) {
        super(message);
    }
}
