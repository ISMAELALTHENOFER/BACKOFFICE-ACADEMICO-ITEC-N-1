package itec.backoffice.controller;

import itec.backoffice.model.Attendance;
import itec.backoffice.model.AttendanceStatus;
import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Enrollment;
import itec.backoffice.service.AttendanceService;
import itec.backoffice.service.AttendanceService.AttendanceHistory;
import itec.backoffice.service.AttendanceService.Mark;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
public class AttendanceController {

    public record RegisterRequest(Long scheduleId, LocalDate date, List<Mark> marks) {
    }

    public record JustificationRequest(String reason, String certificate) {
    }

    public record ReopenRequest(String reason) {
    }

    public record AttendanceResponse(Long id, Long enrollmentId, Long scheduleId, LocalDate date,
                                     AttendanceStatus status, String reason, String certificate) {

        static AttendanceResponse of(Attendance a) {
            return new AttendanceResponse(a.getId(), a.getEnrollment().getId(), a.getSchedule().getId(), a.getDate(),
                    a.getStatus(), a.getReason(), a.getCertificate());
        }
    }

    public record HistoryResponse(Long enrollmentId, int classesHeld, long present, long absent, long justified,
                                  BigDecimal percentage, String condition, List<AttendanceResponse> attendances) {

        static HistoryResponse of(AttendanceHistory h) {
            return new HistoryResponse(h.enrollment().getId(), h.classesHeld(), h.present(), h.absent(),
                    h.justified(), h.percentage(), h.condition(),
                    h.attendances().stream().map(AttendanceResponse::of).toList());
        }
    }

    public record CourseConditionResponse(Long enrollmentId, CourseStatus status, BigDecimal attendancePercentage) {

        static CourseConditionResponse of(Enrollment e) {
            return new CourseConditionResponse(e.getId(), e.getStatus(), e.getAttendancePercentage());
        }
    }

    private final AttendanceService attendanceService;

    public AttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @PostMapping("/attendance")
    @PreAuthorize("hasRole('TEACHER')")
    public ApiResponse<List<AttendanceResponse>> register(@RequestBody RegisterRequest request) {
        List<AttendanceResponse> data = attendanceService
                .register(request.scheduleId(), request.date(), request.marks()).stream()
                .map(AttendanceResponse::of).toList();
        return ApiResponse.ok("POST", "Asistencia registrada", data);
    }

    @PutMapping("/attendance/{id}/justification")
    @PreAuthorize("hasAnyRole('TEACHER','STAFF','ADMIN')")
    public ApiResponse<AttendanceResponse> justify(@PathVariable Long id, @RequestBody JustificationRequest request) {
        Attendance a = attendanceService.justify(id, request.reason(), request.certificate());
        return ApiResponse.ok("PUT", "Inasistencia justificada", AttendanceResponse.of(a));
    }

    @GetMapping("/enrollments/{id}/attendance")
    @PreAuthorize("hasAnyRole('TEACHER','STAFF','ADMIN')")
    public ApiResponse<HistoryResponse> history(@PathVariable Long id) {
        return ApiResponse.ok("GET", "Historial de asistencia", HistoryResponse.of(attendanceService.history(id)));
    }

    @PostMapping("/commissions/{id}/attendance/close")
    @PreAuthorize("hasRole('TEACHER')")
    public ApiResponse<List<CourseConditionResponse>> close(@PathVariable Long id) {
        List<CourseConditionResponse> data = attendanceService.close(id).stream()
                .map(CourseConditionResponse::of).toList();
        return ApiResponse.ok("POST", "Asistencia cerrada", data);
    }

    @PostMapping("/commissions/{id}/attendance/reopen")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<List<CourseConditionResponse>> reopen(@PathVariable Long id, @RequestBody ReopenRequest request) {
        List<CourseConditionResponse> data = attendanceService.reopen(id, request.reason()).stream()
                .map(CourseConditionResponse::of).toList();
        return ApiResponse.ok("POST", "Asistencia reabierta", data);
    }
}
