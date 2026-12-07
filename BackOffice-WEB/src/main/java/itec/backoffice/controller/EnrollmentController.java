package itec.backoffice.controller;

import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Enrollment;
import itec.backoffice.model.User;
import itec.backoffice.service.EnrollmentService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/enrollments")
public class EnrollmentController {

    public record EnrollmentRequest(Long studentCareerId, Long commissionId) {
    }

    public record EnrollmentResponse(Long id, Long studentCareerId, Long studentId, String studentName,
                                     Long commissionId, Long subjectId, String subjectName, CourseStatus status,
                                     BigDecimal attendancePercentage, LocalDateTime enrolledAt) {

        static EnrollmentResponse of(Enrollment e) {
            User user = e.getStudentCareer().getStudent().getUser();
            return new EnrollmentResponse(e.getId(), e.getStudentCareer().getId(),
                    e.getStudentCareer().getStudent().getId(), user.getName() + " " + user.getLastName(),
                    e.getCommission().getId(), e.getCommission().getSubject().getId(),
                    e.getCommission().getSubject().getName(), e.getStatus(), e.getAttendancePercentage(),
                    e.getEnrolledAt());
        }
    }

    private final EnrollmentService enrollmentService;

    public EnrollmentController(EnrollmentService enrollmentService) {
        this.enrollmentService = enrollmentService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<EnrollmentResponse> enroll(@RequestBody EnrollmentRequest request) {
        Enrollment e = enrollmentService.enroll(request.studentCareerId(), request.commissionId());
        return ApiResponse.ok("POST", "Alumno inscripto", EnrollmentResponse.of(e));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<List<EnrollmentResponse>> list(@RequestParam(required = false) Long commissionId,
                                                      @RequestParam(required = false) Long studentId) {
        List<EnrollmentResponse> data = enrollmentService.list(commissionId, studentId).stream()
                .map(EnrollmentResponse::of).toList();
        return ApiResponse.ok("GET", "Inscripciones listadas", data);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<EnrollmentResponse> get(@PathVariable Long id) {
        return ApiResponse.ok("GET", "Inscripción encontrada", EnrollmentResponse.of(enrollmentService.get(id)));
    }
}
