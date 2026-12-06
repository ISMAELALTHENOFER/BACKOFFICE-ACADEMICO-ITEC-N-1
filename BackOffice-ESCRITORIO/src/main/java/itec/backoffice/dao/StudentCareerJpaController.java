package itec.backoffice.dao;

import itec.backoffice.model.StudentCareer;
import java.util.List;
import jakarta.persistence.EntityManagerFactory;

public class StudentCareerJpaController extends AbstractJpaController<StudentCareer> {

    public StudentCareerJpaController(EntityManagerFactory emf) {
        super(emf, StudentCareer.class);
    }

    public boolean existsByStudentIdAndCareerId(Long studentId, Long careerId) {
        return exists("SELECT COUNT(sc) FROM StudentCareer sc WHERE sc.student.id = ?1 AND sc.career.id = ?2",
                studentId, careerId);
    }

    public List<StudentCareer> findByStudentId(Long studentId) {
        return list("SELECT sc FROM StudentCareer sc WHERE sc.student.id = ?1 ORDER BY sc.id", studentId);
    }
}
