package itec.backoffice.dao;

import itec.backoffice.model.TimeSlot;
import jakarta.persistence.EntityManagerFactory;

public class TimeSlotJpaController extends AbstractJpaController<TimeSlot> {

    public TimeSlotJpaController(EntityManagerFactory emf) {
        super(emf, TimeSlot.class);
    }
}
