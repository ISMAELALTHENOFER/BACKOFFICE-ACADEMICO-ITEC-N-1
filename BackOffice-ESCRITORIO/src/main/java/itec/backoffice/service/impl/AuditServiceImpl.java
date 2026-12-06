package itec.backoffice.service.impl;

import itec.backoffice.dao.AuditLogJpaController;
import itec.backoffice.dao.Conexion;
import itec.backoffice.model.AuditLog;
import itec.backoffice.security.Session;
import itec.backoffice.service.AuditService;

import java.time.LocalDateTime;

public class AuditServiceImpl implements AuditService {

    private final AuditLogJpaController auditLogDao;

    public AuditServiceImpl() {
        this(new AuditLogJpaController(Conexion.getEmf()));
    }

    AuditServiceImpl(AuditLogJpaController auditLogDao) {
        this.auditLogDao = auditLogDao;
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
        log.setUser(Session.get());
        log.setDate(LocalDateTime.now());
        auditLogDao.save(log);
    }
}
