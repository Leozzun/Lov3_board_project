package web.mvc.advice;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import web.mvc.dto.common.ErrorResDto;
import web.mvc.ai.AiUnavailableException;
import web.mvc.exception.FeatureDisabledException;
import web.mvc.exception.BoardException;
import web.mvc.exception.TimetableException;
import web.mvc.exception.MeetingException;
import web.mvc.exception.EmailVerificationException;
import web.mvc.exception.FileException;
import web.mvc.exception.MemberException;
import web.mvc.exception.PlaceException;
import web.mvc.exception.TagException;
import web.mvc.exception.VerificationException;

/**
 * 전역 예외 처리 - 모든 오류 응답을 ErrorResDto 형식으로 통일
 *
 * 1. 도메인 예외(Member/Board/Place/File/EmailVerification 등): 예외에 담긴 상태 코드 + 메시지
 * 2. Spring MVC 기본 예외(잘못된 JSON, 파라미터 누락, 없는 URL, 지원 안 하는 메서드, 업로드 용량 초과 등):
 *    ResponseEntityExceptionHandler가 알맞은 상태 코드를 정하고, handleExceptionInternal에서 형식만 바꿈
 * 3. 그 밖의 예외: 500. 내부 오류 내용은 응답에 넣지 않고 로그에만 남김
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionAdvice extends ResponseEntityExceptionHandler {

    @ExceptionHandler(MemberException.class)
    public ResponseEntity<ErrorResDto> handleMemberException(MemberException e, HttpServletRequest request) {

        return ResponseEntity.status(e.getStatus()).body(new ErrorResDto(e.getStatus(), e.getMessage(), request));
    }

    @ExceptionHandler(BoardException.class)
    public ResponseEntity<ErrorResDto> handleBoardException(BoardException e, HttpServletRequest request) {

        return ResponseEntity.status(e.getStatus()).body(new ErrorResDto(e.getStatus(), e.getMessage(), request));
    }

    @ExceptionHandler(TimetableException.class)
    public ResponseEntity<ErrorResDto> handleTimetableException(TimetableException e, HttpServletRequest request) {

        return ResponseEntity.status(e.getStatus()).body(new ErrorResDto(e.getStatus(), e.getMessage(), request));
    }

    @ExceptionHandler(MeetingException.class)
    public ResponseEntity<ErrorResDto> handleMeetingException(MeetingException e, HttpServletRequest request) {

        return ResponseEntity.status(e.getStatus()).body(new ErrorResDto(e.getStatus(), e.getMessage(), request));
    }

    @ExceptionHandler(PlaceException.class)
    public ResponseEntity<ErrorResDto> handlePlaceException(PlaceException e, HttpServletRequest request) {

        return ResponseEntity.status(e.getStatus()).body(new ErrorResDto(e.getStatus(), e.getMessage(), request));
    }

    @ExceptionHandler(TagException.class)
    public ResponseEntity<ErrorResDto> handleTagException(TagException e, HttpServletRequest request) {

        return ResponseEntity.status(e.getStatus()).body(new ErrorResDto(e.getStatus(), e.getMessage(), request));
    }

    // AI를 지금 쓸 수 없음 (시간 초과, 한도, 오류). 각 기능이 대체 동작을 못 하는 경우에만 여기까지 옴
    @ExceptionHandler(AiUnavailableException.class)
    public ResponseEntity<ErrorResDto> handleAiUnavailableException(AiUnavailableException e, HttpServletRequest request) {

        HttpStatus status = e.getReason() == AiUnavailableException.Reason.DAILY_LIMIT ? HttpStatus.TOO_MANY_REQUESTS : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status).body(new ErrorResDto(status, e.getMessage(), request));
    }

    @ExceptionHandler(VerificationException.class)
    public ResponseEntity<ErrorResDto> handleVerificationException(VerificationException e, HttpServletRequest request) {

        return ResponseEntity.status(e.getStatus()).body(new ErrorResDto(e.getStatus(), e.getMessage(), request));
    }

    @ExceptionHandler(FileException.class)
    public ResponseEntity<ErrorResDto> handleFileException(FileException e, HttpServletRequest request) {

        return ResponseEntity.status(e.getStatus()).body(new ErrorResDto(e.getStatus(), e.getMessage(), request));
    }

    @ExceptionHandler(EmailVerificationException.class)
    public ResponseEntity<ErrorResDto> handleEmailVerificationException(EmailVerificationException e, HttpServletRequest request) {

        return ResponseEntity.status(e.getStatus()).body(new ErrorResDto(e.getStatus(), e.getMessage(), request));
    }

    // 꺼진 기능 (FeatureFlags) → 없는 주소와 같은 404
    @ExceptionHandler(FeatureDisabledException.class)
    public ResponseEntity<ErrorResDto> handleFeatureDisabledException(FeatureDisabledException e, HttpServletRequest request) {

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResDto(HttpStatus.NOT_FOUND, e.getMessage(), request));
    }

    // 처리하지 못한 모든 예외 → 500
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResDto> handleException(Exception e, HttpServletRequest request) {

        log.error("처리되지 않은 예외: {} {}", request.getMethod(), request.getRequestURI(), e);

        HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;
        return ResponseEntity.status(status).body(new ErrorResDto(status, "서버 오류가 발생했습니다.", request));
    }

    // Spring MVC 기본 예외의 응답 본문을 ErrorResDto로 바꿈
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception e, Object body, HttpHeaders headers,
                                                             HttpStatusCode statusCode, WebRequest webRequest) {

        HttpStatus status = HttpStatus.valueOf(statusCode.value());
        HttpServletRequest request = ((ServletWebRequest) webRequest).getRequest();

        return ResponseEntity.status(status).headers(headers).body(new ErrorResDto(status, messageOf(status), request));
    }

    private String messageOf(HttpStatus status) {
        return switch (status) {
            case NOT_FOUND -> "요청한 주소를 찾을 수 없습니다.";
            case METHOD_NOT_ALLOWED -> "지원하지 않는 요청 방식입니다.";
            case PAYLOAD_TOO_LARGE -> "파일은 10MB 이하만 올릴 수 있습니다.";
            case UNSUPPORTED_MEDIA_TYPE -> "지원하지 않는 요청 형식입니다.";
            default -> status.is5xxServerError() ? "서버 오류가 발생했습니다." : "요청 형식이 올바르지 않습니다.";
        };
    }
}
