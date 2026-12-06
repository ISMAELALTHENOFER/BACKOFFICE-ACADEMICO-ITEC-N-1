package itec.backoffice.controller;

import itec.backoffice.security.SecurityConfig;
import itec.backoffice.service.AuditQueryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuditLogController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret!",
        "app.cors.allowed-origins=http://localhost:3000"
})
class AuditLogControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AuditQueryService auditQueryService;

    @Test
    void staffQueriesAuditLogWithFilters() throws Exception {
        when(auditQueryService.search(LocalDate.of(2026, 5, 1), null, "teacher", "Grade")).thenReturn(List.of(
                new AuditQueryService.AuditEntry(1L, "UPDATE_GRADE", "Grade", 3L, "6.0", "7.5", null, "teacher",
                        LocalDateTime.of(2026, 5, 2, 10, 0))));

        mvc.perform(get("/audit-logs").param("from", "2026-05-01").param("username", "teacher")
                        .param("entity", "Grade").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.method").value("GET"))
                .andExpect(jsonPath("$.data[0].newValue").value("7.5"))
                .andExpect(jsonPath("$.data[0].username").value("teacher"));
    }

    @Test
    void teacherCannotQueryAuditLog() throws Exception {
        mvc.perform(get("/audit-logs").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TEACHER"))))
                .andExpect(status().isForbidden());
    }
}
