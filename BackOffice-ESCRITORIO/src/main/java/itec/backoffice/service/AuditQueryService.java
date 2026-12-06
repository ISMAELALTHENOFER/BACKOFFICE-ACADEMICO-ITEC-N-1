package itec.backoffice.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Audit log query (DS 76); writing stays in AuditService. */
public interface AuditQueryService {

    record AuditEntry(Long id, String action, String entity, Long entityId, String oldValue, String newValue,
                      String reason, String username, LocalDateTime date) {
    }

    /** Every filter is optional; dates are inclusive days. */
    List<AuditEntry> search(LocalDate from, LocalDate to, String username, String entity);
}
