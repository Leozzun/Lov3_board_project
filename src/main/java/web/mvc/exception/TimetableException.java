package web.mvc.exception;

import org.springframework.http.HttpStatus;

public class TimetableException extends RuntimeException {

    private final HttpStatus httpStatus;

    public TimetableException(String message) {
        super(message);
        this.httpStatus = HttpStatus.BAD_REQUEST;
    }

    public TimetableException(String message, HttpStatus httpStatus) {
        super(message);
        this.httpStatus = httpStatus;
    }

    public HttpStatus getStatus() {
        return httpStatus;
    }
}
