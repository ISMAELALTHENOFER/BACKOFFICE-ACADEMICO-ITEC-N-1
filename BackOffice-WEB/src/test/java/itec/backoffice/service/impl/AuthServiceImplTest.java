package itec.backoffice.service.impl;

import itec.backoffice.model.Role;
import itec.backoffice.model.User;
import itec.backoffice.repository.UserRepository;
import itec.backoffice.security.Session;
import itec.backoffice.service.InvalidCredentialsException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthServiceImplTest {

    private static final SecretKey KEY =
            new SecretKeySpec("test-secret-test-secret-test-secret!".getBytes(StandardCharsets.UTF_8), "HmacSHA256");

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private UserRepository repository;
    private AuthServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(UserRepository.class);
        Session session = new Session(new NimbusJwtEncoder(new ImmutableSecret<>(KEY)), 60);
        service = new AuthServiceImpl(repository, encoder, session);
    }

    private User user(boolean active, Role... roles) {
        User u = new User();
        u.setUsername("jdoe");
        u.setPassword(encoder.encode("secret"));
        u.setName("John");
        u.setLastName("Doe");
        u.setDni("12345678");
        u.setEmail("jdoe@itec.local");
        u.setActive(active);
        u.setRoles(Set.of(roles));
        return u;
    }

    @Test
    void validCredentialsReturnTokenWithFrontendClaims() {
        when(repository.findByUsername("jdoe")).thenReturn(Optional.of(user(true, Role.TEACHER, Role.ADMIN)));

        String token = service.login("jdoe", "secret");

        Jwt jwt = NimbusJwtDecoder.withSecretKey(KEY).macAlgorithm(MacAlgorithm.HS256).build().decode(token);
        assertThat(jwt.getClaimAsString("username")).isEqualTo("jdoe");
        assertThat(jwt.getClaimAsStringList("roles")).isEqualTo(List.of("ADMIN", "TEACHER"));
        Map<String, Object> personal = jwt.getClaimAsMap("datos_personales");
        assertThat(personal).containsEntry("nombre", "John").containsEntry("apellido", "Doe")
                .containsEntry("dni", "12345678").containsEntry("email", "jdoe@itec.local").containsEntry("telefono", "");
        assertThat(jwt.getExpiresAt()).isAfter(jwt.getIssuedAt());
    }

    @Test
    void wrongPasswordIsRejected() {
        when(repository.findByUsername("jdoe")).thenReturn(Optional.of(user(true, Role.ADMIN)));

        assertThatThrownBy(() -> service.login("jdoe", "bad"))
                .isInstanceOf(InvalidCredentialsException.class).hasMessage("Usuario o contraseña incorrectos");
    }

    @Test
    void unknownUserIsRejectedWithSameMessage() {
        when(repository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login("ghost", "secret"))
                .isInstanceOf(InvalidCredentialsException.class).hasMessage("Usuario o contraseña incorrectos");
    }

    @Test
    void missingCredentialsAreRejected() {
        assertThatThrownBy(() -> service.login(null, null)).isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void inactiveUserWithValidCredentialsIsDenied() {
        when(repository.findByUsername("jdoe")).thenReturn(Optional.of(user(false, Role.ADMIN)));

        assertThatThrownBy(() -> service.login("jdoe", "secret"))
                .isInstanceOf(AccessDeniedException.class).hasMessage("Usuario inactivo o sin permisos");
    }

    @Test
    void userWithoutRolesIsDenied() {
        when(repository.findByUsername("jdoe")).thenReturn(Optional.of(user(true)));

        assertThatThrownBy(() -> service.login("jdoe", "secret")).isInstanceOf(AccessDeniedException.class);
    }
}
