package itec.backoffice.service;

/** A business rule rejected the operation, e.g. invalid grade range (HTTP 400). */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
