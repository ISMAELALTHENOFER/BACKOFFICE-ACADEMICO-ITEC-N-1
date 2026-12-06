package itec.backoffice.service;

/** A business rule rejected the operation, e.g. invalid grade range. */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
