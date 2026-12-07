package itec.backoffice.controller;

import itec.backoffice.controller.GradeController.GradeRequest;
import itec.backoffice.controller.GradeController.GradeView;
import itec.backoffice.model.FinalRecord;
import itec.backoffice.model.RecordStatus;
import itec.backoffice.service.FinalRecordService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/final-records")
public class FinalRecordController {

    public record FinalRecordRequest(Long commissionId, LocalDate date, String description) {
    }

    public record ReopenRequest(String reason) {
    }

    public record FinalRecordView(Long id, Long examId, Long commissionId, LocalDate date, String description,
                                  RecordStatus status, LocalDateTime closedAt, String closedBy) {
        static FinalRecordView of(FinalRecord r) {
            return new FinalRecordView(r.getId(), r.getExam().getId(), r.getExam().getCommission().getId(),
                    r.getExam().getDate(), r.getExam().getDescription(), r.getStatus(), r.getClosedAt(),
                    r.getClosedBy() == null ? null : r.getClosedBy().getUsername());
        }
    }

    private final FinalRecordService finalRecordService;

    public FinalRecordController(FinalRecordService finalRecordService) {
        this.finalRecordService = finalRecordService;
    }

    @PostMapping
    @PreAuthorize("hasRole('TEACHER')")
    public ApiResponse<FinalRecordView> create(@RequestBody FinalRecordRequest request) {
        FinalRecord record = finalRecordService.create(request.commissionId(), request.date(), request.description());
        return ApiResponse.ok("POST", "Acta de final creada", FinalRecordView.of(record));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN', 'STAFF')")
    public ApiResponse<List<FinalRecordView>> list(@RequestParam Long commissionId) {
        return ApiResponse.ok("GET", "Actas de final de la comisión",
                finalRecordService.list(commissionId).stream().map(FinalRecordView::of).toList());
    }

    @PostMapping("/{id}/grades")
    @PreAuthorize("hasRole('TEACHER')")
    public ApiResponse<GradeView> registerGrade(@PathVariable Long id, @RequestBody GradeRequest request) {
        return ApiResponse.ok("POST", "Nota final registrada",
                GradeView.of(finalRecordService.registerFinalGrade(id, request.enrollmentId(), request.value())));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasRole('TEACHER')")
    public ApiResponse<FinalRecordView> close(@PathVariable Long id) {
        return ApiResponse.ok("POST", "Acta de final cerrada", FinalRecordView.of(finalRecordService.close(id)));
    }

    @PostMapping("/{id}/reopen")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ApiResponse<FinalRecordView> reopen(@PathVariable Long id, @RequestBody ReopenRequest request) {
        return ApiResponse.ok("POST", "Acta de final reabierta",
                FinalRecordView.of(finalRecordService.reopen(id, request.reason())));
    }
}
