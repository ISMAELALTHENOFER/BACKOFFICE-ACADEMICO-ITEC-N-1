package itec.backoffice.dao;

import itec.backoffice.model.AuditLog;
import java.time.LocalDateTime;
import java.util.List;
import jakarta.persistence.EntityManagerFactory;

public class AuditLogJpaController extends AbstractJpaController<AuditLog> {

    public AuditLogJpaController(EntityManagerFactory emf) {
        super(emf, AuditLog.class);
    }

    /** A null parameter disables its filter; "to" is exclusive. */
    public List<AuditLog> search(LocalDateTime from, LocalDateTime to, String username, String entity) {
        return list("""
                SELECT a FROM AuditLog a
                WHERE (?1 IS NULL OR a.date >= ?1)
                  AND (?2 IS NULL OR a.date < ?2)
                  AND (?3 IS NULL OR a.user.username = ?3)
                  AND (?4 IS NULL OR a.entity = ?4)
                ORDER BY a.date DESC""", from, to, username, entity);
    }
}
