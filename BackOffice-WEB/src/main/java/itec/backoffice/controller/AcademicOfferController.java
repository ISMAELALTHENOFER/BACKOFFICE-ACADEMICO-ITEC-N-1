package itec.backoffice.controller;

import itec.backoffice.model.Career;
import itec.backoffice.model.Semester;
import itec.backoffice.model.StudyPlan;
import itec.backoffice.model.TimeSlot;
import itec.backoffice.service.AcademicOfferService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@RestController
public class AcademicOfferController {

    public record CareerRequest(String name) {
    }

    public record CareerResponse(Long id, String name) {
        static CareerResponse of(Career c) {
            return new CareerResponse(c.getId(), c.getName());
        }
    }

    public record StudyPlanRequest(Long careerId, String name, LocalDate startDate, LocalDate endDate) {
    }

    public record StudyPlanResponse(Long id, Long careerId, String name, LocalDate startDate, LocalDate endDate) {
        static StudyPlanResponse of(StudyPlan p) {
            return new StudyPlanResponse(p.getId(), p.getCareer().getId(), p.getName(), p.getStartDate(), p.getEndDate());
        }
    }

    public record SemesterRequest(Integer year, Integer number, LocalDate startDate, LocalDate endDate) {
    }

    public record SemesterResponse(Long id, Integer year, Integer number, LocalDate startDate, LocalDate endDate) {
        static SemesterResponse of(Semester s) {
            return new SemesterResponse(s.getId(), s.getYear(), s.getNumber(), s.getStartDate(), s.getEndDate());
        }
    }

    public record TimeSlotRequest(Integer number, LocalTime startTime, LocalTime endTime) {
    }

    public record TimeSlotResponse(Long id, int number, LocalTime startTime, LocalTime endTime) {
        static TimeSlotResponse of(TimeSlot t) {
            return new TimeSlotResponse(t.getId(), t.getNumber(), t.getStartTime(), t.getEndTime());
        }
    }

    private static final String MUTATE = "hasAnyRole('ADMIN','STAFF')";

    private final AcademicOfferService academicOfferService;

    public AcademicOfferController(AcademicOfferService academicOfferService) {
        this.academicOfferService = academicOfferService;
    }

    @GetMapping("/careers")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<CareerResponse>> listCareers() {
        return ApiResponse.ok("GET", "Carreras listadas",
                academicOfferService.listCareers().stream().map(CareerResponse::of).toList());
    }

    @PostMapping("/careers")
    @PreAuthorize(MUTATE)
    public ApiResponse<CareerResponse> createCareer(@RequestBody CareerRequest r) {
        return ApiResponse.ok("POST", "Carrera creada", CareerResponse.of(academicOfferService.createCareer(r.name())));
    }

    @GetMapping("/study-plans")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<StudyPlanResponse>> listStudyPlans(@RequestParam(required = false) Long careerId) {
        return ApiResponse.ok("GET", "Planes de estudio listados",
                academicOfferService.listStudyPlans(careerId).stream().map(StudyPlanResponse::of).toList());
    }

    @PostMapping("/study-plans")
    @PreAuthorize(MUTATE)
    public ApiResponse<StudyPlanResponse> createStudyPlan(@RequestBody StudyPlanRequest r) {
        StudyPlan plan = academicOfferService.createStudyPlan(r.careerId(), r.name(), r.startDate(), r.endDate());
        return ApiResponse.ok("POST", "Plan de estudios creado", StudyPlanResponse.of(plan));
    }

    @GetMapping("/semesters")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<SemesterResponse>> listSemesters() {
        return ApiResponse.ok("GET", "Cuatrimestres listados",
                academicOfferService.listSemesters().stream().map(SemesterResponse::of).toList());
    }

    @PostMapping("/semesters")
    @PreAuthorize(MUTATE)
    public ApiResponse<SemesterResponse> createSemester(@RequestBody SemesterRequest r) {
        Semester semester = academicOfferService.createSemester(r.year(), r.number(), r.startDate(), r.endDate());
        return ApiResponse.ok("POST", "Cuatrimestre creado", SemesterResponse.of(semester));
    }

    @GetMapping("/time-slots")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<TimeSlotResponse>> listTimeSlots() {
        return ApiResponse.ok("GET", "Módulos horarios listados",
                academicOfferService.listTimeSlots().stream().map(TimeSlotResponse::of).toList());
    }

    @PostMapping("/time-slots")
    @PreAuthorize(MUTATE)
    public ApiResponse<TimeSlotResponse> createTimeSlot(@RequestBody TimeSlotRequest r) {
        TimeSlot slot = academicOfferService.createTimeSlot(r.number(), r.startTime(), r.endTime());
        return ApiResponse.ok("POST", "Módulo horario creado", TimeSlotResponse.of(slot));
    }
}
