package itec.backoffice.controller;

import itec.backoffice.service.ReportService;
import itec.backoffice.service.ReportService.AtRiskStudent;
import itec.backoffice.service.ReportService.AttendanceReport;
import itec.backoffice.service.ReportService.CourseResult;
import itec.backoffice.service.ReportService.PerformanceReport;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Reports (DS 70-75); teachers are limited to their own commissions inside the service. */
@RestController
@RequestMapping("/reports")
public class ReportController {

    private static final String REPORT_ROLES = "hasAnyRole('ADMIN','STAFF','TEACHER')";

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/attendance")
    @PreAuthorize(REPORT_ROLES)
    public ApiResponse<AttendanceReport> attendance(@RequestParam Long commissionId) {
        AttendanceReport report = reportService.attendanceReport(commissionId);
        return ApiResponse.ok("GET", report.message() != null ? report.message() : "Reporte de asistencia", report);
    }

    @GetMapping("/performance")
    @PreAuthorize(REPORT_ROLES)
    public ApiResponse<PerformanceReport> performance(@RequestParam Long studentId) {
        PerformanceReport report = reportService.performanceReport(studentId);
        return ApiResponse.ok("GET", report.message() != null ? report.message() : "Reporte de rendimiento", report);
    }

    @GetMapping("/at-risk")
    @PreAuthorize(REPORT_ROLES)
    public ApiResponse<List<AtRiskStudent>> atRisk(@RequestParam Long commissionId) {
        return ApiResponse.ok("GET", "Reporte de alumnos en riesgo", reportService.atRiskStudents(commissionId));
    }

    @GetMapping("/record-book")
    @PreAuthorize(REPORT_ROLES)
    public ApiResponse<List<CourseResult>> recordBook(@RequestParam Long commissionId) {
        return ApiResponse.ok("GET", "Libro de actas", reportService.recordBook(commissionId));
    }

    @GetMapping("/record-book/export")
    @PreAuthorize(REPORT_ROLES)
    public ResponseEntity<String> exportRecordBook(@RequestParam Long commissionId) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"record-book-" + commissionId + ".csv\"")
                .body(reportService.exportRecordBookCsv(commissionId));
    }
}
