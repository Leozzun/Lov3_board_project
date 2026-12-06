package web.mvc.exception;

import org.springframework.http.HttpStatus;

public class EmailVerificationException extends RuntimeException {

    private final HttpStatus httpStatus;

    public EmailVerificationException(String message) {
        super(message);
        this.httpStatus = HttpStatus.BAD_REQUEST;
    }

    public EmailVerificationException(String message, HttpStatus httpStatus) {
        super(message);
        this.httpStatus = httpStatus;
    }

    public HttpStatus getStatus() {
        return httpStatus;
    }
}
