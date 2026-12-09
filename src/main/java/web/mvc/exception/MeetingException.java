package web.mvc.exception;

import org.springframework.http.HttpStatus;

public class MeetingException extends RuntimeException {

    private final HttpStatus httpStatus;

    public MeetingException(String message) {
        super(message);
        this.httpStatus = HttpStatus.BAD_REQUEST;
    }

    public MeetingException(String message, HttpStatus httpStatus) {
        super(message);
        this.httpStatus = httpStatus;
    }

    public HttpStatus getStatus() {
        return httpStatus;
    }
}
