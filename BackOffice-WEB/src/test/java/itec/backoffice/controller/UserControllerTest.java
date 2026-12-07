package itec.backoffice.controller;

import itec.backoffice.model.Role;
import itec.backoffice.model.User;
import itec.backoffice.security.SecurityConfig;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.NotFoundException;
import itec.backoffice.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret!",
        "app.cors.allowed-origins=http://localhost:3000"
})
class UserControllerTest {

    private static final String CREATE_BODY = """
            {"username":"jdoe","password":"secret1","name":"John","lastName":"Doe","dni":"12345678",
             "email":"jdoe@itec.edu","phone":null,"roles":["TEACHER"]}""";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UserService userService;

    private static User user() {
        User u = new User();
        u.setId(1L);
        u.setUsername("jdoe");
        u.setPassword("$2a$hash");
        u.setName("John");
        u.setLastName("Doe");
        u.setDni("12345678");
        u.setEmail("jdoe@itec.edu");
        u.setRoles(Set.of(Role.TEACHER));
        u.setActive(true);
        return u;
    }

    @Test
    void listReturnsUsersInEnvelopeWithoutPassword() throws Exception {
        when(userService.list(Role.TEACHER)).thenReturn(List.of(user()));

        mvc.perform(get("/users").param("role", "TEACHER").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.method").value("GET"))
                .andExpect(jsonPath("$.data[0].username").value("jdoe"))
                .andExpect(jsonPath("$.data[0].roles[0]").value("TEACHER"))
                .andExpect(jsonPath("$.data[0].password").doesNotExist())
                .andExpect(jsonPath("$.errors").isEmpty());
    }

    @Test
    void createReturnsCreatedUserAsObject() throws Exception {
        when(userService.create(eq("jdoe"), eq("secret1"), any())).thenReturn(user());

        mvc.perform(post("/users").contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.method").value("POST"))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.password").doesNotExist());
    }

    @Test
    void teacherIsForbidden() throws Exception {
        mvc.perform(get("/users").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TEACHER"))))
                .andExpect(status().isForbidden());
        verifyNoInteractions(userService);
    }

    @Test
    void duplicateReturns409() throws Exception {
        when(userService.create(eq("jdoe"), eq("secret1"), any()))
                .thenThrow(new ConflictException("Ya existe un usuario con esos datos"));

        mvc.perform(post("/users").contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors[0]").value("Ya existe un usuario con esos datos"));
    }

    @Test
    void changeStatusOfUnknownUserReturns404() throws Exception {
        when(userService.changeStatus(7L, false)).thenThrow(new NotFoundException("Usuario no encontrado"));

        mvc.perform(patch("/users/7/status").contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void resetPasswordDelegatesToService() throws Exception {
        when(userService.resetPassword(1L, "newSecret")).thenReturn(user());

        mvc.perform(patch("/users/1/password").contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"newSecret\"}")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.method").value("PATCH"))
                .andExpect(jsonPath("$.data.password").doesNotExist());
        verify(userService).resetPassword(1L, "newSecret");
    }
}
