package itec.backoffice.controller;

import itec.backoffice.security.SecurityConfig;
import itec.backoffice.service.ReportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ReportController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret!",
        "app.cors.allowed-origins=http://localhost:3000"
})
class ReportControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ReportService reportService;

    private static SimpleGrantedAuthority role(String role) {
        return new SimpleGrantedAuthority("ROLE_" + role);
    }

    @Test
    void attendanceReportReturnsEnvelopeWithSinRegistrosMessage() throws Exception {
        when(reportService.attendanceReport(10L))
                .thenReturn(new ReportService.AttendanceReport(ReportService.NO_RECORDS, List.of()));

        mvc.perform(get("/reports/attendance").param("commissionId", "10").with(jwt().authorities(role("TEACHER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.method").value("GET"))
                .andExpect(jsonPath("$.meta.operation").value("Sin registros"))
                .andExpect(jsonPath("$.data.message").value("Sin registros"));
    }

    @Test
    void performanceReportReturnsSinCalificacionesMessage() throws Exception {
        when(reportService.performanceReport(1L))
                .thenReturn(new ReportService.PerformanceReport(ReportService.NO_GRADES, List.of()));

        mvc.perform(get("/reports/performance").param("studentId", "1").with(jwt().authorities(role("STAFF"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.operation").value("Sin calificaciones registradas"));
    }

    @Test
    void atRiskReportReturnsList() throws Exception {
        when(reportService.atRiskStudents(10L)).thenReturn(List.of(new ReportService.AtRiskStudent(1L, "Doe, John",
                null, null, List.of(ReportService.ACADEMIC_RISK))));

        mvc.perform(get("/reports/at-risk").param("commissionId", "10").with(jwt().authorities(role("ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].risks[0]").value("Riesgo académico"));
    }

    @Test
    void recordBookExportReturnsCsvAttachment() throws Exception {
        when(reportService.exportRecordBookCsv(10L)).thenReturn("Alumno,Parciales,Recuperatorios,Final,Condición\n");

        mvc.perform(get("/reports/record-book/export").param("commissionId", "10")
                        .with(jwt().authorities(role("TEACHER"))))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"record-book-10.csv\""))
                .andExpect(content().string("Alumno,Parciales,Recuperatorios,Final,Condición\n"));
    }

    @Test
    void studentCannotAccessReports() throws Exception {
        mvc.perform(get("/reports/record-book").param("commissionId", "10").with(jwt().authorities(role("STUDENT"))))
                .andExpect(status().isForbidden());
        mvc.perform(get("/reports/performance").param("studentId", "2").with(jwt().authorities(role("STUDENT"))))
                .andExpect(status().isForbidden());
    }
}
