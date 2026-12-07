package itec.backoffice.controller;

import itec.backoffice.model.AssessmentType;
import itec.backoffice.model.Exam;
import itec.backoffice.service.GradeService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/exams")
public class ExamController {

    public record ExamRequest(Long commissionId, AssessmentType type, LocalDate date, String description,
                              Long makeupOfId) {
    }

    public record ExamView(Long id, Long commissionId, AssessmentType type, LocalDate date, String description,
                           Long makeupOfId) {
        static ExamView of(Exam e) {
            return new ExamView(e.getId(), e.getCommission().getId(), e.getType(), e.getDate(), e.getDescription(),
                    e.getMakeupOf() == null ? null : e.getMakeupOf().getId());
        }
    }

    private final GradeService gradeService;

    public ExamController(GradeService gradeService) {
        this.gradeService = gradeService;
    }

    @PostMapping
    @PreAuthorize("hasRole('TEACHER')")
    public ApiResponse<ExamView> create(@RequestBody ExamRequest request) {
        Exam exam = gradeService.createExam(request.commissionId(), request.type(), request.date(),
                request.description(), request.makeupOfId());
        return ApiResponse.ok("POST", "Evaluación creada", ExamView.of(exam));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN', 'STAFF')")
    public ApiResponse<List<ExamView>> list(@RequestParam Long commissionId) {
        return ApiResponse.ok("GET", "Evaluaciones de la comisión",
                gradeService.listExams(commissionId).stream().map(ExamView::of).toList());
    }
}
