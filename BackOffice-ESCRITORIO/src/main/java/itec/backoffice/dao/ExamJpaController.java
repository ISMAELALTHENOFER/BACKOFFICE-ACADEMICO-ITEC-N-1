package itec.backoffice.dao;

import itec.backoffice.model.AssessmentType;
import itec.backoffice.model.Exam;
import java.util.List;
import jakarta.persistence.EntityManagerFactory;

public class ExamJpaController extends AbstractJpaController<Exam> {

    public ExamJpaController(EntityManagerFactory emf) {
        super(emf, Exam.class);
    }

    public List<Exam> findByCommissionId(Long commissionId) {
        return list("SELECT e FROM Exam e WHERE e.commission.id = ?1 ORDER BY e.date, e.id", commissionId);
    }

    public long countByCommissionIdAndType(Long commissionId, AssessmentType type) {
        return count("SELECT COUNT(e) FROM Exam e WHERE e.commission.id = ?1 AND e.type = ?2", commissionId, type);
    }

    public boolean existsByMakeupOfId(Long midtermId) {
        return exists("SELECT COUNT(e) FROM Exam e WHERE e.makeupOf.id = ?1", midtermId);
    }
}
