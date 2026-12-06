package itec.backoffice.controller;

import itec.backoffice.model.StudyPlan;
import itec.backoffice.model.Subject;
import itec.backoffice.model.SubjectStatus;
import itec.backoffice.security.SecurityConfig;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.SubjectService;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SubjectController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret!",
        "app.cors.allowed-origins=http://localhost:3000"
})
class SubjectControllerTest {

    private static final String BODY =
            "{\"code\":\"MAT1\",\"name\":\"Math\",\"studyPlanId\":1,\"year\":1,\"semester\":1}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private SubjectService subjectService;

    private static Subject subject(long id, String code) {
        StudyPlan plan = new StudyPlan();
        plan.setId(1L);
        Subject s = new Subject();
        s.setId(id);
        s.setCode(code);
        s.setName("Math");
        s.setStudyPlan(plan);
        s.setYear(1);
        s.setSemester(1);
        s.setStatus(SubjectStatus.ACTIVE);
        return s;
    }

    @Test
    void staffCreatesSubjectInsideEnvelope() throws Exception {
        when(subjectService.create("MAT1", "Math", 1L, 1, 1)).thenReturn(subject(3L, "MAT1"));

        mvc.perform(post("/subjects").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF")))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.method").value("POST"))
                .andExpect(jsonPath("$.meta.operation").value("Subject created"))
                .andExpect(jsonPath("$.data.id").value(3))
                .andExpect(jsonPath("$.data.studyPlanId").value(1))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    void studentCannotCreateSubject() throws Exception {
        mvc.perform(post("/subjects").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STUDENT")))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        verifyNoInteractions(subjectService);
    }

    @Test
    void duplicateCodeReturns409() throws Exception {
        when(subjectService.create(any(), any(), any(), any(), any()))
                .thenThrow(new ConflictException("A subject with that code already exists"));

        mvc.perform(post("/subjects").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors[0]").value("A subject with that code already exists"));
    }

    @Test
    void addPrerequisiteReturnsIdsCodesAndNames() throws Exception {
        when(subjectService.addPrerequisite(3L, 2L)).thenReturn(List.of(subject(2L, "MAT0")));

        mvc.perform(post("/subjects/3/prerequisites").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"prerequisiteId\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(2))
                .andExpect(jsonPath("$.data[0].code").value("MAT0"));
    }

    @Test
    void cyclicPrerequisiteReturns400() throws Exception {
        when(subjectService.addPrerequisite(3L, 2L)).thenThrow(new BusinessRuleException("The prerequisite creates a cycle"));

        mvc.perform(post("/subjects/3/prerequisites").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"prerequisiteId\":2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0]").value("The prerequisite creates a cycle"));
    }
}
