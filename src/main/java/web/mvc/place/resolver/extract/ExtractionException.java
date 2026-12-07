package web.mvc.place.resolver.extract;

public class ExtractionException extends RuntimeException {

    public ExtractionException(String message, Throwable cause) {
        super(message, cause);
    }

    public ExtractionException(String message) {
        super(message);
    }
}
