package itec.backoffice.controller;

import itec.backoffice.model.Grade;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.GradeService;
import itec.backoffice.service.NotFoundException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@RestController
public class GradeController {

    public record GradeRequest(Long enrollmentId, BigDecimal value) {
    }

    public record ValueRequest(BigDecimal value) {
    }

    public record GradeView(Long id, Long examId, Long enrollmentId, BigDecimal value, LocalDateTime date) {
        static GradeView of(Grade g) {
            return new GradeView(g.getId(), g.getExam().getId(), g.getEnrollment().getId(), g.getValue(), g.getDate());
        }
    }

    /** One line per requested grade: saved (gradeId) or rejected (error). */
    public record GradeResult(Long enrollmentId, Long gradeId, BigDecimal value, String error) {
    }

    private final GradeService gradeService;

    public GradeController(GradeService gradeService) {
        this.gradeService = gradeService;
    }

    // DS 61: each grade is registered on its own, so one rejection does not discard the others
    @PostMapping("/exams/{examId}/grades")
    @PreAuthorize("hasRole('TEACHER')")
    public ApiResponse<List<GradeResult>> register(@PathVariable Long examId, @RequestBody List<GradeRequest> grades) {
        List<GradeResult> results = new ArrayList<>();
        for (GradeRequest request : grades) {
            try {
                Grade g = gradeService.registerGrade(examId, request.enrollmentId(), request.value());
                results.add(new GradeResult(request.enrollmentId(), g.getId(), g.getValue(), null));
            } catch (BusinessRuleException | ConflictException | NotFoundException ex) {
                results.add(new GradeResult(request.enrollmentId(), null, request.value(), ex.getMessage()));
            }
        }
        return ApiResponse.ok("POST", "Notas registradas", results);
    }

    @GetMapping("/exams/{examId}/grades")
    @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN', 'STAFF')")
    public ApiResponse<List<GradeView>> list(@PathVariable Long examId) {
        return ApiResponse.ok("GET", "Notas de la evaluación",
                gradeService.listGrades(examId).stream().map(GradeView::of).toList());
    }

    @PutMapping("/grades/{id}")
    @PreAuthorize("hasRole('TEACHER')")
    public ApiResponse<GradeView> modify(@PathVariable Long id, @RequestBody ValueRequest request) {
        return ApiResponse.ok("PUT", "Nota modificada", GradeView.of(gradeService.modifyGrade(id, request.value())));
    }
}
