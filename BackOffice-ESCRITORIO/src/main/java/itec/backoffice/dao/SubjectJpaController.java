package itec.backoffice.dao;

import itec.backoffice.model.Subject;
import jakarta.persistence.EntityManagerFactory;

public class SubjectJpaController extends AbstractJpaController<Subject> {

    public SubjectJpaController(EntityManagerFactory emf) {
        super(emf, Subject.class);
    }

    public boolean existsByCode(String code) {
        return exists("SELECT COUNT(s) FROM Subject s WHERE s.code = ?1", code);
    }

    public boolean existsByCodeAndIdNot(String code, Long id) {
        return exists("SELECT COUNT(s) FROM Subject s WHERE s.code = ?1 AND s.id <> ?2", code, id);
    }
}
