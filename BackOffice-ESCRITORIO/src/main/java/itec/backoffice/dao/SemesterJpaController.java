package itec.backoffice.dao;

import itec.backoffice.model.Semester;
import jakarta.persistence.EntityManagerFactory;

public class SemesterJpaController extends AbstractJpaController<Semester> {

    public SemesterJpaController(EntityManagerFactory emf) {
        super(emf, Semester.class);
    }

    public boolean existsByYearAndNumber(Integer year, Integer number) {
        return exists("SELECT COUNT(s) FROM Semester s WHERE s.year = ?1 AND s.number = ?2", year, number);
    }
}
