package itec.backoffice.controller;

import itec.backoffice.model.ClassSchedule;
import itec.backoffice.model.Commission;
import itec.backoffice.model.TimeSlot;
import itec.backoffice.model.User;
import itec.backoffice.service.CommissionService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.DayOfWeek;
import java.util.List;

@RestController
@RequestMapping("/commissions")
public class CommissionController {

    public record CommissionRequest(Long subjectId, Long semesterId, Long teacherId) {
    }

    public record ScheduleRequest(DayOfWeek dayOfWeek, List<Long> timeSlotIds) {
    }

    public record TeacherRequest(Long teacherId) {
    }

    public record CommissionResponse(Long id, Long subjectId, String subjectCode, String subjectName,
                                     Long semesterId, Integer semesterYear, Integer semesterNumber,
                                     Long teacherId, String teacherName, boolean attendanceClosed) {
        static CommissionResponse of(Commission c) {
            User u = c.getTeacher().getUser();
            return new CommissionResponse(c.getId(), c.getSubject().getId(), c.getSubject().getCode(),
                    c.getSubject().getName(), c.getSemester().getId(), c.getSemester().getYear(),
                    c.getSemester().getNumber(), c.getTeacher().getId(), u.getName() + " " + u.getLastName(),
                    c.isAttendanceClosed());
        }
    }

    public record ScheduleResponse(Long id, Long commissionId, DayOfWeek dayOfWeek, List<Long> timeSlotIds) {
        static ScheduleResponse of(ClassSchedule s) {
            return new ScheduleResponse(s.getId(), s.getCommission().getId(), s.getDayOfWeek(),
                    s.getTimeSlots().stream().map(TimeSlot::getId).sorted().toList());
        }
    }

    private static final String MUTATE = "hasAnyRole('ADMIN','STAFF')";
    private static final String READ = "hasAnyRole('ADMIN','STAFF','TEACHER')";

    private final CommissionService commissionService;

    public CommissionController(CommissionService commissionService) {
        this.commissionService = commissionService;
    }

    @GetMapping
    @PreAuthorize(READ)
    public ApiResponse<List<CommissionResponse>> list(@RequestParam(required = false) Long subjectId,
                                                      @RequestParam(required = false) Long semesterId) {
        return ApiResponse.ok("GET", "Comisiones listadas",
                commissionService.list(subjectId, semesterId).stream().map(CommissionResponse::of).toList());
    }

    @GetMapping("/{id}")
    @PreAuthorize(READ)
    public ApiResponse<CommissionResponse> get(@PathVariable Long id) {
        return ApiResponse.ok("GET", "Comisión encontrada", CommissionResponse.of(commissionService.get(id)));
    }

    @PostMapping
    @PreAuthorize(MUTATE)
    public ApiResponse<CommissionResponse> create(@RequestBody CommissionRequest r) {
        Commission c = commissionService.create(r.subjectId(), r.semesterId(), r.teacherId());
        return ApiResponse.ok("POST", "Comisión creada", CommissionResponse.of(c));
    }

    @PostMapping("/{id}/schedules")
    @PreAuthorize(MUTATE)
    public ApiResponse<ScheduleResponse> addSchedule(@PathVariable Long id, @RequestBody ScheduleRequest r) {
        ClassSchedule s = commissionService.addSchedule(id, r.dayOfWeek(), r.timeSlotIds());
        return ApiResponse.ok("POST", "Horario agregado", ScheduleResponse.of(s));
    }

    @GetMapping("/{id}/schedules")
    @PreAuthorize(READ)
    public ApiResponse<List<ScheduleResponse>> schedules(@PathVariable Long id) {
        return ApiResponse.ok("GET", "Horarios listados",
                commissionService.schedules(id).stream().map(ScheduleResponse::of).toList());
    }

    @PutMapping("/{id}/teacher")
    @PreAuthorize(MUTATE)
    public ApiResponse<CommissionResponse> assignTeacher(@PathVariable Long id, @RequestBody TeacherRequest r) {
        return ApiResponse.ok("PUT", "Profesor asignado",
                CommissionResponse.of(commissionService.assignTeacher(id, r.teacherId())));
    }
}
