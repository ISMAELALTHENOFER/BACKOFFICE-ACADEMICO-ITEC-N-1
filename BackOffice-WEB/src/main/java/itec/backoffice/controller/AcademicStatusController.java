package itec.backoffice.controller;

import itec.backoffice.service.ReportService;
import itec.backoffice.service.ReportService.AcademicStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The authenticated student's own academic situation (DS 77-78); no student id is accepted. */
@RestController
@RequestMapping("/me")
public class AcademicStatusController {

    private final ReportService reportService;

    public AcademicStatusController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/academic-status")
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<AcademicStatus> academicStatus() {
        AcademicStatus status = reportService.myAcademicStatus();
        return ApiResponse.ok("GET", status.message() != null ? status.message() : "Situación académica", status);
    }
}
