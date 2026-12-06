package itec.backoffice.dao;

import itec.backoffice.model.FinalRecord;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.EntityManagerFactory;

public class FinalRecordJpaController extends AbstractJpaController<FinalRecord> {

    public FinalRecordJpaController(EntityManagerFactory emf) {
        super(emf, FinalRecord.class);
    }

    public Optional<FinalRecord> findByExamId(Long examId) {
        return first("SELECT f FROM FinalRecord f WHERE f.exam.id = ?1", examId);
    }

    public List<FinalRecord> findByExamCommissionId(Long commissionId) {
        return list("SELECT f FROM FinalRecord f WHERE f.exam.commission.id = ?1 ORDER BY f.id", commissionId);
    }
}
