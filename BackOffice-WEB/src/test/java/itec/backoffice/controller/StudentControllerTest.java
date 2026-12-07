package itec.backoffice.controller;

import itec.backoffice.model.Career;
import itec.backoffice.model.PersonStatus;
import itec.backoffice.model.Student;
import itec.backoffice.model.StudentCareer;
import itec.backoffice.model.StudyPlan;
import itec.backoffice.model.User;
import itec.backoffice.security.SecurityConfig;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.NotFoundException;
import itec.backoffice.service.StudentService;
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

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(StudentController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret!",
        "app.cors.allowed-origins=http://localhost:3000"
})
class StudentControllerTest {

    private static final String BODY = "{\"username\":\"jdoe\",\"password\":\"secret\",\"name\":\"John\","
            + "\"lastName\":\"Doe\",\"dni\":\"12345678\",\"email\":\"jdoe@mail.com\"}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private StudentService service;

    private static RequestPostProcessor as(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void createReturnsStudentInEnvelopeWithoutPassword() throws Exception {
        when(service.create(any())).thenReturn(student());

        mvc.perform(post("/students").with(as("STAFF")).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.method").value("POST"))
                .andExpect(jsonPath("$.data.dni").value("12345678"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andExpect(jsonPath("$.errors").isEmpty());
    }

    @Test
    void getByDniReturnsStudent() throws Exception {
        when(service.getByDni("12345678")).thenReturn(student());

        mvc.perform(get("/students").param("dni", "12345678").with(as("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("jdoe"));
    }

    @Test
    void listReturnsStudents() throws Exception {
        when(service.list()).thenReturn(List.of(student()));

        mvc.perform(get("/students").with(as("STAFF")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(1));
    }

    @Test
    void studentRoleIsForbidden() throws Exception {
        mvc.perform(get("/students").with(as("STUDENT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void unknownStudentReturns404() throws Exception {
        when(service.get(9L)).thenThrow(new NotFoundException("Alumno no encontrado"));

        mvc.perform(get("/students/9").with(as("STAFF")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errors[0]").value("Alumno no encontrado"));
    }

    @Test
    void duplicateDniReturns409() throws Exception {
        when(service.create(any())).thenThrow(new ConflictException("El DNI ya está registrado"));

        mvc.perform(post("/students").with(as("STAFF")).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isConflict());
    }

    @Test
    void dropReturnsInactiveStudent() throws Exception {
        Student student = student();
        student.setStatus(PersonStatus.INACTIVE);
        when(service.drop(1L)).thenReturn(student);

        mvc.perform(delete("/students/1").with(as("STAFF")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.method").value("DELETE"))
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
    }

    @Test
    void enrollInCareerReturnsEnrollment() throws Exception {
        when(service.enrollInCareer(1L, 5L, 2026)).thenReturn(studentCareer());

        mvc.perform(post("/students/1/careers").with(as("STAFF")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studyPlanId\":5,\"enrollmentYear\":2026}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.careerId").value(7))
                .andExpect(jsonPath("$.data.studyPlanId").value(5));
    }

    @Test
    void inactiveStudentEnrollmentReturns400() throws Exception {
        when(service.enrollInCareer(1L, 5L, 2026))
                .thenThrow(new BusinessRuleException("No se puede inscribir a alumnos inactivos"));

        mvc.perform(post("/students/1/careers").with(as("STAFF")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studyPlanId\":5,\"enrollmentYear\":2026}"))
                .andExpect(status().isBadRequest());
    }

    private static Student student() {
        User user = new User();
        user.setId(10L);
        user.setUsername("jdoe");
        user.setPassword("hash");
        user.setName("John");
        user.setLastName("Doe");
        user.setDni("12345678");
        user.setEmail("jdoe@mail.com");
        Student student = new Student();
        student.setId(1L);
        student.setUser(user);
        student.setStatus(PersonStatus.ACTIVE);
        return student;
    }

    private static StudentCareer studentCareer() {
        Career career = new Career();
        career.setId(7L);
        career.setName("Software");
        StudyPlan plan = new StudyPlan();
        plan.setId(5L);
        plan.setName("2026");
        plan.setCareer(career);
        StudentCareer sc = new StudentCareer();
        sc.setId(3L);
        sc.setStudent(student());
        sc.setCareer(career);
        sc.setStudyPlan(plan);
        sc.setEnrollmentYear(2026);
        return sc;
    }

    @Test
    void malformedPathVariableReturnsEnvelopeWithoutStackTrace() throws Exception {
        mvc.perform(get("/students/abc").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0]").value("Valor inválido para el parámetro 'id'"))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }
}
