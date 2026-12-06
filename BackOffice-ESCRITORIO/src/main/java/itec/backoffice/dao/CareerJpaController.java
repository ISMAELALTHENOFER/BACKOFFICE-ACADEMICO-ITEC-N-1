package itec.backoffice.dao;

import itec.backoffice.model.Career;
import jakarta.persistence.EntityManagerFactory;

public class CareerJpaController extends AbstractJpaController<Career> {

    public CareerJpaController(EntityManagerFactory emf) {
        super(emf, Career.class);
    }
}
