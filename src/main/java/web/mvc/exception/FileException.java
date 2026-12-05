package web.mvc.exception;

import org.springframework.http.HttpStatus;

public class FileException extends RuntimeException {

    private final HttpStatus httpStatus;

    public FileException(String message) {
        super(message);
        this.httpStatus = HttpStatus.BAD_REQUEST;
    }

    public FileException(String message, HttpStatus httpStatus) {
        super(message);
        this.httpStatus = httpStatus;
    }

    public HttpStatus getStatus() {
        return httpStatus;
    }
}
