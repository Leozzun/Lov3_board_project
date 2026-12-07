package web.mvc.exception;

import org.springframework.http.HttpStatus;

public class TagException extends RuntimeException {

    private final HttpStatus httpStatus;

    public TagException(String message) {
        super(message);
        this.httpStatus = HttpStatus.BAD_REQUEST;
    }

    public TagException(String message, HttpStatus httpStatus) {
        super(message);
        this.httpStatus = httpStatus;
    }

    public HttpStatus getStatus() {
        return httpStatus;
    }
}
