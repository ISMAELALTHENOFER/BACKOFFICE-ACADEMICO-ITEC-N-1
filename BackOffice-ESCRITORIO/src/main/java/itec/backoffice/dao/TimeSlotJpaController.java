package itec.backoffice.dao;

import itec.backoffice.model.TimeSlot;
import java.util.List;
import jakarta.persistence.EntityManagerFactory;

public class TimeSlotJpaController extends AbstractJpaController<TimeSlot> {

    public TimeSlotJpaController(EntityManagerFactory emf) {
        super(emf, TimeSlot.class);
    }

    public List<TimeSlot> findAllById(List<Long> ids) {
        return list("SELECT t FROM TimeSlot t WHERE t.id IN ?1 ORDER BY t.number", ids);
    }
}
