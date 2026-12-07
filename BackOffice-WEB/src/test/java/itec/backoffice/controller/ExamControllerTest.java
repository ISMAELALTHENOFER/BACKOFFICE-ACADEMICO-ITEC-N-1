package itec.backoffice.controller;

import itec.backoffice.model.AssessmentType;
import itec.backoffice.model.Commission;
import itec.backoffice.model.Exam;
import itec.backoffice.security.SecurityConfig;
import itec.backoffice.service.BusinessRuleException;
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

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ExamController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret!",
        "app.cors.allowed-origins=http://localhost:3000"
})
class ExamControllerTest {

    private static final String BODY =
            "{\"commissionId\":1,\"type\":\"MIDTERM\",\"date\":\"2026-05-01\",\"description\":\"First\"}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private GradeService gradeService;

    @Test
    void teacherCreatesExamInsideEnvelope() throws Exception {
        Commission commission = new Commission();
        commission.setId(1L);
        Exam exam = new Exam();
        exam.setId(10L);
        exam.setCommission(commission);
        exam.setType(AssessmentType.MIDTERM);
        exam.setDate(LocalDate.of(2026, 5, 1));
        when(gradeService.createExam(eq(1L), eq(AssessmentType.MIDTERM), any(), eq("First"), any())).thenReturn(exam);

        mvc.perform(post("/exams").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TEACHER")))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.method").value("POST"))
                .andExpect(jsonPath("$.data.id").value(10))
                .andExpect(jsonPath("$.data.commissionId").value(1));
    }

    @Test
    void studentCannotCreateExam() throws Exception {
        mvc.perform(post("/exams").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STUDENT")))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
    }

    @Test
    void businessRuleViolationReturns400() throws Exception {
        when(gradeService.createExam(any(), any(), any(), any(), any()))
                .thenThrow(new BusinessRuleException("Una comisión puede tener como máximo dos parciales"));

        mvc.perform(post("/exams").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TEACHER")))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0]").value("Una comisión puede tener como máximo dos parciales"));
    }
}
