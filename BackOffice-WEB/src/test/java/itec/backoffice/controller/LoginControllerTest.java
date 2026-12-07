package itec.backoffice.controller;

import itec.backoffice.security.SecurityConfig;
import itec.backoffice.service.AuthService;
import itec.backoffice.service.InvalidCredentialsException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LoginController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret!",
        "app.cors.allowed-origins=http://localhost:3000"
})
class LoginControllerTest {

    private static final String BODY = "{\"username\":\"jdoe\",\"password\":\"secret\"}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AuthService authService;

    @Test
    void loginReturnsTokenInsideApiResponseEnvelope() throws Exception {
        when(authService.login("jdoe", "secret")).thenReturn("the.jwt.token");

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.method").value("POST"))
                .andExpect(jsonPath("$.data[0].token").value("the.jwt.token"));
    }

    @Test
    void loginIgnoresStaleOrInvalidBearerToken() throws Exception {
        when(authService.login("jdoe", "secret")).thenReturn("the.jwt.token");

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(BODY)
                        .header("Authorization", "Bearer null"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].token").value("the.jwt.token"));
    }

    @Test
    void protectedEndpointWithInvalidTokenStillReturns401() throws Exception {
        mvc.perform(get("/students").header("Authorization", "Bearer null")).andExpect(status().isUnauthorized());
    }

    @Test
    void wrongCredentialsReturn401WithMessage() throws Exception {
        when(authService.login("jdoe", "secret")).thenThrow(new InvalidCredentialsException());

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.meta.operation").value("Usuario o contraseña incorrectos"));
    }

    @Test
    void inactiveUserReturns403WithMessage() throws Exception {
        when(authService.login("jdoe", "secret")).thenThrow(new AccessDeniedException("inactive"));

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.meta.operation").value("Usuario inactivo o sin permisos"));
    }

    @Test
    void protectedEndpointWithoutTokenReturns401() throws Exception {
        mvc.perform(get("/students")).andExpect(status().isUnauthorized());
    }

    @Test
    void corsPreflightFromFrontendIsAllowed() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options("/auth/login")
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk());
    }
}
