package itec.backoffice.service.impl;

import itec.backoffice.dao.AuditLogJpaController;
import itec.backoffice.dao.Conexion;
import itec.backoffice.model.Role;
import itec.backoffice.security.Session;
import itec.backoffice.service.AuditQueryService;

import java.time.LocalDate;
import java.util.List;

public class AuditQueryServiceImpl implements AuditQueryService {

    private final AuditLogJpaController auditLogDao;

    public AuditQueryServiceImpl() {
        this(new AuditLogJpaController(Conexion.getEmf()));
    }

    AuditQueryServiceImpl(AuditLogJpaController auditLogDao) {
        this.auditLogDao = auditLogDao;
    }

    @Override
    public List<AuditEntry> search(LocalDate from, LocalDate to, String username, String entity) {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        return auditLogDao.search(from == null ? null : from.atStartOfDay(),
                        to == null ? null : to.plusDays(1).atStartOfDay(), username, entity).stream()
                .map(a -> new AuditEntry(a.getId(), a.getAction(), a.getEntity(), a.getEntityId(), a.getOldValue(),
                        a.getNewValue(), a.getReason(), a.getUser().getUsername(), a.getDate()))
                .toList();
    }
}
