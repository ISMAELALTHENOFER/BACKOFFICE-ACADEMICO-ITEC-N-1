package itec.backoffice.service;

public interface AuditService {

    /** Records who changed what; values are free text (e.g. "7.5"), reason is mandatory for reopenings. */
    void record(String action, String entity, Long entityId, String oldValue, String newValue, String reason);
}
