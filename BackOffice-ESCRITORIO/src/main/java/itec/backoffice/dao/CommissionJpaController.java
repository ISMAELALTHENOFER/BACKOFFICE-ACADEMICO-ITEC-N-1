package itec.backoffice.dao;

import itec.backoffice.model.Commission;
import java.util.List;
import jakarta.persistence.EntityManagerFactory;

public class CommissionJpaController extends AbstractJpaController<Commission> {

    public CommissionJpaController(EntityManagerFactory emf) {
        super(emf, Commission.class);
    }

    /** Every filter is optional: a null value does not restrict the result. */
    public List<Commission> search(Long subjectId, Long semesterId, Long teacherUserId) {
        return list("""
                SELECT c FROM Commission c
                WHERE (?1 IS NULL OR c.subject.id = ?1)
                  AND (?2 IS NULL OR c.semester.id = ?2)
                  AND (?3 IS NULL OR c.teacher.user.id = ?3)
                ORDER BY c.id""", subjectId, semesterId, teacherUserId);
    }
}
