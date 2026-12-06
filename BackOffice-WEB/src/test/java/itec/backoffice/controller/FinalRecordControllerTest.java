package itec.backoffice.controller;

import itec.backoffice.model.Commission;
import itec.backoffice.model.Exam;
import itec.backoffice.model.FinalRecord;
import itec.backoffice.model.RecordStatus;
import itec.backoffice.security.SecurityConfig;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.FinalRecordService;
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

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(FinalRecordController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret!",
        "app.cors.allowed-origins=http://localhost:3000"
})
class FinalRecordControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private FinalRecordService finalRecordService;

    private static FinalRecord record(RecordStatus status) {
        Commission commission = new Commission();
        commission.setId(1L);
        Exam exam = new Exam();
        exam.setId(20L);
        exam.setCommission(commission);
        exam.setDate(LocalDate.of(2026, 7, 1));
        FinalRecord r = new FinalRecord();
        r.setId(30L);
        r.setExam(exam);
        r.setStatus(status);
        return r;
    }

    @Test
    void staffReopensRecordInsideEnvelope() throws Exception {
        when(finalRecordService.reopen(30L, "Typo")).thenReturn(record(RecordStatus.OPEN));

        mvc.perform(post("/final-records/30/reopen").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Typo\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.method").value("POST"))
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.examId").value(20));
    }

    @Test
    void teacherCannotReopen() throws Exception {
        mvc.perform(post("/final-records/30/reopen").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TEACHER")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Typo\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void closeWithMissingGradesReturns400() throws Exception {
        when(finalRecordService.close(30L)).thenThrow(new BusinessRuleException("Students without final grade: Diaz Ana"));

        mvc.perform(post("/final-records/30/close").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TEACHER"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0]").value("Students without final grade: Diaz Ana"));
    }
}
