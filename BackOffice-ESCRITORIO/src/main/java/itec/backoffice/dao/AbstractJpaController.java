package itec.backoffice.dao;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.TypedQuery;

import java.io.Serializable;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Common persistence operations; method names match the web app's Spring Data repositories
 * so services keep the same shape in both variants.
 */
public abstract class AbstractJpaController<T> implements Serializable {

    private final EntityManagerFactory emf;
    private final Class<T> type;

    protected AbstractJpaController(EntityManagerFactory emf, Class<T> type) {
        this.emf = emf;
        this.type = type;
    }

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    public Optional<T> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return read(em -> Optional.ofNullable(em.find(type, id)));
    }

    public List<T> findAll() {
        return list("SELECT e FROM " + type.getSimpleName() + " e ORDER BY e.id");
    }

    /** Inserts or updates. Always use the returned instance: it carries the generated id. */
    public T save(T entity) {
        return saveAll(List.of(entity)).get(0);
    }

    /** Saves every entity in one transaction: all of them or none. */
    public List<T> saveAll(List<T> entities) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            List<T> saved = entities.stream().map(em::merge).toList();
            em.getTransaction().commit();
            return saved;
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    /** JPQL with positional parameters (?1, ?2...). */
    protected List<T> list(String jpql, Object... params) {
        return read(em -> bind(em.createQuery(jpql, type), params).getResultList());
    }

    protected Optional<T> first(String jpql, Object... params) {
        return read(em -> bind(em.createQuery(jpql, type), params).setMaxResults(1).getResultStream().findFirst());
    }

    /** jpql must be a SELECT COUNT(...) query. */
    protected long count(String jpql, Object... params) {
        return read(em -> bind(em.createQuery(jpql, Long.class), params).getSingleResult());
    }

    protected boolean exists(String jpql, Object... params) {
        return count(jpql, params) > 0;
    }

    protected <R> R read(Function<EntityManager, R> work) {
        EntityManager em = getEntityManager();
        try {
            return work.apply(em);
        } finally {
            em.close();
        }
    }

    private static <Q> TypedQuery<Q> bind(TypedQuery<Q> query, Object... params) {
        for (int i = 0; i < params.length; i++) {
            query.setParameter(i + 1, params[i]);
        }
        return query;
    }
}
