package itec.backoffice.controller;

import itec.backoffice.model.Enrollment;
import itec.backoffice.model.Exam;
import itec.backoffice.model.Grade;
import itec.backoffice.security.SecurityConfig;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.GradeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GradeController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret!",
        "app.cors.allowed-origins=http://localhost:3000"
})
class GradeControllerTest {

    private static final SimpleGrantedAuthority TEACHER = new SimpleGrantedAuthority("ROLE_TEACHER");

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private GradeService gradeService;

    private static Grade grade(Long id, String value) {
        Exam exam = new Exam();
        exam.setId(10L);
        Enrollment enrollment = new Enrollment();
        enrollment.setId(100L);
        Grade g = new Grade();
        g.setId(id);
        g.setExam(exam);
        g.setEnrollment(enrollment);
        g.setValue(new BigDecimal(value));
        g.setDate(LocalDateTime.of(2026, 5, 1, 10, 0));
        return g;
    }

    @Test
    void bulkLoadReportsSavedGradesAndRejections() throws Exception {
        when(gradeService.registerGrade(10L, 100L, new BigDecimal("7.5"))).thenReturn(grade(1L, "7.5"));
        when(gradeService.registerGrade(eq(10L), eq(101L), any()))
                .thenThrow(new ConflictException("El alumno ya tiene una nota para esta evaluación"));

        mvc.perform(post("/exams/10/grades").with(jwt().authorities(TEACHER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"enrollmentId\":100,\"value\":7.5},{\"enrollmentId\":101,\"value\":8}]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.method").value("POST"))
                .andExpect(jsonPath("$.data[0].gradeId").value(1))
                .andExpect(jsonPath("$.data[0].error").doesNotExist())
                .andExpect(jsonPath("$.data[1].error").value("El alumno ya tiene una nota para esta evaluación"));
    }

    @Test
    void staffCannotModifyGrade() throws Exception {
        mvc.perform(put("/grades/1").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"value\":6}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void modifyInClosedRecordReturns409() throws Exception {
        when(gradeService.modifyGrade(eq(1L), any())).thenThrow(new ConflictException("El acta de final está cerrada"));

        mvc.perform(put("/grades/1").with(jwt().authorities(TEACHER))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"value\":6}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.meta.method").value("PUT"));
    }

    @Test
    void modifyReturnsUpdatedGrade() throws Exception {
        when(gradeService.modifyGrade(eq(1L), any())).thenReturn(grade(1L, "6.0"));

        mvc.perform(put("/grades/1").with(jwt().authorities(TEACHER))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"value\":6}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.value").value(6.0));
    }
}
