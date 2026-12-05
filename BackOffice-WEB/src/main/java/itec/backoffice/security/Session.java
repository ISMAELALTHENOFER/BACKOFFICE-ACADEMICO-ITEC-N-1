package itec.backoffice.security;

import itec.backoffice.model.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Stateless session: starting a session means issuing a signed JWT.
 * Ending it (logout) is done by the client discarding the token.
 */
@Component
public class Session {

    private final JwtEncoder jwtEncoder;
    private final Duration expiration;

    public Session(JwtEncoder jwtEncoder, @Value("${app.jwt.expiration-minutes}") long expirationMinutes) {
        this.jwtEncoder = jwtEncoder;
        this.expiration = Duration.ofMinutes(expirationMinutes);
    }

    public String start(User user) {
        Instant now = Instant.now();
        // Claim names are the contract consumed by the frontend (hooks/use-auth.tsx)
        Map<String, Object> personalData = new LinkedHashMap<>();
        personalData.put("nombre", user.getName());
        personalData.put("apellido", user.getLastName());
        personalData.put("dni", user.getDni());
        personalData.put("email", user.getEmail());
        personalData.put("telefono", user.getPhone() == null ? "" : user.getPhone());

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(user.getUsername())
                .issuedAt(now)
                .expiresAt(now.plus(expiration))
                .claim("username", user.getUsername())
                .claim("roles", user.getRoles().stream().map(Enum::name).sorted().toList())
                .claim("datos_personales", personalData)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
