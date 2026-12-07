package itec.backoffice.controller;

import itec.backoffice.model.PersonStatus;
import itec.backoffice.model.Student;
import itec.backoffice.model.StudentCareer;
import itec.backoffice.model.User;
import itec.backoffice.service.StudentService;
import itec.backoffice.service.StudentService.PersonData;
import itec.backoffice.service.StudentService.PersonUpdate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/students")
public class StudentController {

    public record CreateStudentRequest(String username, String password, String name, String lastName,
                                       String dni, String email, String phone) {
    }

    public record UpdateStudentRequest(String name, String lastName, String email, String phone) {
    }

    public record EnrollInCareerRequest(Long studyPlanId, Integer enrollmentYear) {
    }

    public record StudentResponse(Long id, Long userId, String username, String name, String lastName,
                                  String dni, String email, String phone, PersonStatus status,
                                  LocalDateTime updatedAt) {
        static StudentResponse of(Student s) {
            User u = s.getUser();
            return new StudentResponse(s.getId(), u.getId(), u.getUsername(), u.getName(), u.getLastName(),
                    u.getDni(), u.getEmail(), u.getPhone(), s.getStatus(), u.getUpdatedAt());
        }
    }

    public record StudentCareerResponse(Long id, Long studentId, Long careerId, String careerName,
                                        Long studyPlanId, String studyPlanName, Integer enrollmentYear) {
        static StudentCareerResponse of(StudentCareer sc) {
            return new StudentCareerResponse(sc.getId(), sc.getStudent().getId(), sc.getCareer().getId(),
                    sc.getCareer().getName(), sc.getStudyPlan().getId(), sc.getStudyPlan().getName(),
                    sc.getEnrollmentYear());
        }
    }

    private final StudentService studentService;

    public StudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<List<StudentResponse>> list() {
        return ApiResponse.ok("GET", "Listado de alumnos",
                studentService.list().stream().map(StudentResponse::of).toList());
    }

    @GetMapping(params = "dni")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<StudentResponse> getByDni(@RequestParam String dni) {
        return ApiResponse.ok("GET", "Alumno obtenido por DNI", StudentResponse.of(studentService.getByDni(dni)));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<StudentResponse> get(@PathVariable Long id) {
        return ApiResponse.ok("GET", "Alumno obtenido", StudentResponse.of(studentService.get(id)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<StudentResponse> create(@RequestBody CreateStudentRequest r) {
        Student student = studentService.create(new PersonData(r.username(), r.password(), r.name(),
                r.lastName(), r.dni(), r.email(), r.phone()));
        return ApiResponse.ok("POST", "Alumno creado", StudentResponse.of(student));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<StudentResponse> modify(@PathVariable Long id, @RequestBody UpdateStudentRequest r) {
        Student student = studentService.modify(id, new PersonUpdate(r.name(), r.lastName(), r.email(), r.phone()));
        return ApiResponse.ok("PUT", "Alumno actualizado", StudentResponse.of(student));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<StudentResponse> drop(@PathVariable Long id) {
        return ApiResponse.ok("DELETE", "Alumno dado de baja", StudentResponse.of(studentService.drop(id)));
    }

    @PostMapping("/{id}/careers")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<StudentCareerResponse> enrollInCareer(@PathVariable Long id,
                                                             @RequestBody EnrollInCareerRequest r) {
        return ApiResponse.ok("POST", "Alumno inscripto en la carrera",
                StudentCareerResponse.of(studentService.enrollInCareer(id, r.studyPlanId(), r.enrollmentYear())));
    }

    @GetMapping("/{id}/careers")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<List<StudentCareerResponse>> careers(@PathVariable Long id) {
        return ApiResponse.ok("GET", "Listado de carreras del alumno",
                studentService.careers(id).stream().map(StudentCareerResponse::of).toList());
    }
}
