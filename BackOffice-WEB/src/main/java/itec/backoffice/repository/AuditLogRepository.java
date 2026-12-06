package itec.backoffice.repository;

import itec.backoffice.model.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    // A null parameter disables its filter; "to" is exclusive
    @Query("""
            select a from AuditLog a
            where (:from is null or a.date >= :from)
              and (:to is null or a.date < :to)
              and (:username is null or a.user.username = :username)
              and (:entity is null or a.entity = :entity)
            order by a.date desc""")
    List<AuditLog> search(LocalDateTime from, LocalDateTime to, String username, String entity);
}
