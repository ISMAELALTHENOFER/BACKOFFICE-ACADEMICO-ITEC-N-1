package itec.backoffice.controller;

import itec.backoffice.model.Commission;
import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Enrollment;
import itec.backoffice.model.Student;
import itec.backoffice.model.StudentCareer;
import itec.backoffice.model.Subject;
import itec.backoffice.model.User;
import itec.backoffice.security.SecurityConfig;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.EnrollmentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(EnrollmentController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret!",
        "app.cors.allowed-origins=http://localhost:3000"
})
class EnrollmentControllerTest {

    private static final String BODY = "{\"studentCareerId\":100,\"commissionId\":200}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private EnrollmentService enrollmentService;

    private static Enrollment enrollment() {
        User user = new User();
        user.setName("Ana");
        user.setLastName("Perez");
        Student student = new Student();
        student.setId(10L);
        student.setUser(user);
        StudentCareer sc = new StudentCareer();
        sc.setId(100L);
        sc.setStudent(student);
        Subject subject = new Subject();
        subject.setId(20L);
        subject.setName("Math II");
        Commission commission = new Commission();
        commission.setId(200L);
        commission.setSubject(subject);
        Enrollment e = new Enrollment();
        e.setId(1L);
        e.setStudentCareer(sc);
        e.setCommission(commission);
        e.setStatus(CourseStatus.IN_PROGRESS);
        e.setEnrolledAt(LocalDateTime.of(2026, 3, 1, 10, 0));
        return e;
    }

    @Test
    void staffEnrollsStudentInsideEnvelope() throws Exception {
        when(enrollmentService.enroll(100L, 200L)).thenReturn(enrollment());

        mvc.perform(post("/enrollments").contentType(MediaType.APPLICATION_JSON).content(BODY)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.meta.method").value("POST"))
                .andExpect(jsonPath("$.meta.operation").value("Alumno inscripto"))
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.studentName").value("Ana Perez"))
                .andExpect(jsonPath("$.data.subjectName").value("Math II"));
    }

    @Test
    void teacherCannotEnroll() throws Exception {
        mvc.perform(post("/enrollments").contentType(MediaType.APPLICATION_JSON).content(BODY)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TEACHER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void missingPrerequisitesReturn400WithMessage() throws Exception {
        when(enrollmentService.enroll(100L, 200L)).thenThrow(new BusinessRuleException("Correlativas faltantes: MAT1 Math I"));

        mvc.perform(post("/enrollments").contentType(MediaType.APPLICATION_JSON).content(BODY)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0]").value("Correlativas faltantes: MAT1 Math I"));
    }

    @Test
    void duplicateEnrollmentReturns409() throws Exception {
        when(enrollmentService.enroll(100L, 200L)).thenThrow(new ConflictException("duplicate"));

        mvc.perform(post("/enrollments").contentType(MediaType.APPLICATION_JSON).content(BODY)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF"))))
                .andExpect(status().isConflict());
    }

    @Test
    void listsByCommission() throws Exception {
        when(enrollmentService.list(200L, null)).thenReturn(List.of(enrollment()));

        mvc.perform(get("/enrollments").param("commissionId", "200")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.method").value("GET"))
                .andExpect(jsonPath("$.data[0].id").value(1));
    }
}
