package itec.backoffice.dao;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

import java.util.Map;

public class Conexion {

    private static final String PERSISTENCE_UNIT = "BackOfficePU";
    private static final String DEFAULT_URL = "jdbc:mysql://localhost:3306/back_office_itec";

    private static EntityManagerFactory emf;

    private Conexion() {
    }

    public static synchronized EntityManagerFactory getEmf() {
        if (emf == null) {
            emf = Persistence.createEntityManagerFactory(PERSISTENCE_UNIT, Map.of(
                    "jakarta.persistence.jdbc.url", env("DB_URL", DEFAULT_URL),
                    "jakarta.persistence.jdbc.user", env("DB_USER", null),
                    "jakarta.persistence.jdbc.password", env("DB_PASSWORD", "")));
        }
        return emf;
    }

    public static EntityManager getEntityManager() {
        return getEmf().createEntityManager();
    }

    public static synchronized void close() {
        if (emf != null && emf.isOpen()) {
            emf.close();
        }
        emf = null;
    }

    private static String env(String name, String defaultValue) {
        String value = System.getenv(name);
        if (value != null && !value.isBlank()) {
            return value;
        }
        if (defaultValue == null) {
            throw new IllegalStateException("Missing environment variable " + name);
        }
        return defaultValue;
    }
}
