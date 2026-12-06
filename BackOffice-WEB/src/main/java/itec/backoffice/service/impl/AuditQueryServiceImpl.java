package itec.backoffice.service.impl;

import itec.backoffice.repository.AuditLogRepository;
import itec.backoffice.service.AuditQueryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class AuditQueryServiceImpl implements AuditQueryService {

    private final AuditLogRepository auditLogRepository;

    public AuditQueryServiceImpl(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    public List<AuditEntry> search(LocalDate from, LocalDate to, String username, String entity) {
        return auditLogRepository.search(from == null ? null : from.atStartOfDay(),
                        to == null ? null : to.plusDays(1).atStartOfDay(), username, entity).stream()
                .map(a -> new AuditEntry(a.getId(), a.getAction(), a.getEntity(), a.getEntityId(), a.getOldValue(),
                        a.getNewValue(), a.getReason(), a.getUser().getUsername(), a.getDate()))
                .toList();
    }
}
