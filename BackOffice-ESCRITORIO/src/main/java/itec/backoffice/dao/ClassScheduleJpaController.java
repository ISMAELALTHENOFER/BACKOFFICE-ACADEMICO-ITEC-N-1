package itec.backoffice.dao;

import itec.backoffice.model.ClassSchedule;
import jakarta.persistence.EntityManagerFactory;

public class ClassScheduleJpaController extends AbstractJpaController<ClassSchedule> {

    public ClassScheduleJpaController(EntityManagerFactory emf) {
        super(emf, ClassSchedule.class);
    }
}
