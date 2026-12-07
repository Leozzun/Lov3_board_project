package web.mvc.exception;

import org.springframework.http.HttpStatus;

public class VerificationException extends RuntimeException {

    private final HttpStatus httpStatus;

    public VerificationException(String message) {
        super(message);
        this.httpStatus = HttpStatus.BAD_REQUEST;
    }

    public VerificationException(String message, HttpStatus httpStatus) {
        super(message);
        this.httpStatus = httpStatus;
    }

    public HttpStatus getStatus() {
        return httpStatus;
    }
}
