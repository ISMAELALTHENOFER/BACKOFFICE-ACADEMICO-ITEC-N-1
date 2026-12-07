package itec.backoffice.controller;

import itec.backoffice.model.PersonStatus;
import itec.backoffice.model.Teacher;
import itec.backoffice.model.User;
import itec.backoffice.security.SecurityConfig;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.TeacherService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TeacherController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret!",
        "app.cors.allowed-origins=http://localhost:3000"
})
class TeacherControllerTest {

    private static final String BODY = "{\"username\":\"prof\",\"password\":\"secret\",\"name\":\"Ada\","
            + "\"lastName\":\"Lovelace\",\"dni\":\"1234567\",\"email\":\"ada@mail.com\"}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private TeacherService service;

    private static RequestPostProcessor as(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void createReturnsTeacherInEnvelopeWithoutPassword() throws Exception {
        when(service.create(any())).thenReturn(teacher());

        mvc.perform(post("/teachers").with(as("STAFF")).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.method").value("POST"))
                .andExpect(jsonPath("$.data.dni").value("1234567"))
                .andExpect(jsonPath("$.data.password").doesNotExist());
    }

    @Test
    void getReturnsTeacher() throws Exception {
        when(service.get(2L)).thenReturn(teacher());

        mvc.perform(get("/teachers/2").with(as("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    void studentRoleIsForbidden() throws Exception {
        mvc.perform(get("/teachers").with(as("STUDENT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidEmailReturns400() throws Exception {
        when(service.modify(eq(2L), any())).thenThrow(new BusinessRuleException("Correo electrónico inválido"));

        mvc.perform(put("/teachers/2").with(as("STAFF")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ada\",\"lastName\":\"King\",\"email\":\"bad\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0]").value("Correo electrónico inválido"));
    }

    private static Teacher teacher() {
        User user = new User();
        user.setId(11L);
        user.setUsername("prof");
        user.setPassword("hash");
        user.setName("Ada");
        user.setLastName("Lovelace");
        user.setDni("1234567");
        user.setEmail("ada@mail.com");
        Teacher teacher = new Teacher();
        teacher.setId(2L);
        teacher.setUser(user);
        teacher.setStatus(PersonStatus.ACTIVE);
        return teacher;
    }
}
