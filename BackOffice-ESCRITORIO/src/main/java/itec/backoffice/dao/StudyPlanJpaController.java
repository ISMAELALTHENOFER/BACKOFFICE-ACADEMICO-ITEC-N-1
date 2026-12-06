package itec.backoffice.dao;

import itec.backoffice.model.StudyPlan;
import java.util.List;
import jakarta.persistence.EntityManagerFactory;

public class StudyPlanJpaController extends AbstractJpaController<StudyPlan> {

    public StudyPlanJpaController(EntityManagerFactory emf) {
        super(emf, StudyPlan.class);
    }

    public List<StudyPlan> findByCareerId(Long careerId) {
        return list("SELECT p FROM StudyPlan p WHERE p.career.id = ?1 ORDER BY p.id", careerId);
    }
}
