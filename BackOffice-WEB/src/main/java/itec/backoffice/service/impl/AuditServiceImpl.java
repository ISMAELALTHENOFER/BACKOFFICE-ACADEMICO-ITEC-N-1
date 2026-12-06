package itec.backoffice.service.impl;

import itec.backoffice.model.AuditLog;
import itec.backoffice.repository.AuditLogRepository;
import itec.backoffice.security.CurrentUser;
import itec.backoffice.service.AuditService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class AuditServiceImpl implements AuditService {

    private final AuditLogRepository auditLogRepository;
    private final CurrentUser currentUser;

    public AuditServiceImpl(AuditLogRepository auditLogRepository, CurrentUser currentUser) {
        this.auditLogRepository = auditLogRepository;
        this.currentUser = currentUser;
    }

    @Override
    public void record(String action, String entity, Long entityId, String oldValue, String newValue, String reason) {
        AuditLog log = new AuditLog();
        log.setAction(action);
        log.setEntity(entity);
        log.setEntityId(entityId);
        log.setOldValue(oldValue);
        log.setNewValue(newValue);
        log.setReason(reason);
        log.setUser(currentUser.get());
        log.setDate(LocalDateTime.now());
        auditLogRepository.save(log);
    }
}
