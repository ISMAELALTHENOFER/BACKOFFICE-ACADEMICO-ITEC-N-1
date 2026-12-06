package itec.backoffice.service;

/** Duplicate or state conflict, e.g. unique DNI or closed record (HTTP 409). */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
