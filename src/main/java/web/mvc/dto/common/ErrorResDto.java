package web.mvc.dto.common;

import jakarta.servlet.http.HttpServletRequest;
import lombok.Getter;
import org.springframework.http.HttpStatus;

// 공통 오류 응답 DTO
// 형식: {"error": "BAD_REQUEST", "message": "...", "method": "GET", "uri": "/boards/1"}
// 프론트는 message를 화면에 보여줌
@Getter
public class ErrorResDto {

    private String error;      // HTTP 상태 이름 (BAD_REQUEST, UNAUTHORIZED, ...)
    private String message;    // 사용자에게 보여줄 메시지
    private String method;     // 요청 메서드
    private String uri;        // 요청 경로

    public ErrorResDto(HttpStatus status, String message, HttpServletRequest request) {
        this.error = status.name();
        this.message = message;
        this.method = request.getMethod();
        this.uri = request.getRequestURI();
    }
}
