package itec.backoffice.controller;

import itec.backoffice.model.PersonStatus;
import itec.backoffice.model.Teacher;
import itec.backoffice.model.User;
import itec.backoffice.service.StudentService.PersonData;
import itec.backoffice.service.StudentService.PersonUpdate;
import itec.backoffice.service.TeacherService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/teachers")
public class TeacherController {

    public record CreateTeacherRequest(String username, String password, String name, String lastName,
                                       String dni, String email, String phone) {
    }

    public record UpdateTeacherRequest(String name, String lastName, String email, String phone) {
    }

    public record TeacherResponse(Long id, Long userId, String username, String name, String lastName,
                                  String dni, String email, String phone, PersonStatus status,
                                  LocalDateTime updatedAt) {
        static TeacherResponse of(Teacher t) {
            User u = t.getUser();
            return new TeacherResponse(t.getId(), u.getId(), u.getUsername(), u.getName(), u.getLastName(),
                    u.getDni(), u.getEmail(), u.getPhone(), t.getStatus(), u.getUpdatedAt());
        }
    }

    private final TeacherService teacherService;

    public TeacherController(TeacherService teacherService) {
        this.teacherService = teacherService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<List<TeacherResponse>> list() {
        return ApiResponse.ok("GET", "Listado de profesores",
                teacherService.list().stream().map(TeacherResponse::of).toList());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<TeacherResponse> get(@PathVariable Long id) {
        return ApiResponse.ok("GET", "Profesor obtenido", TeacherResponse.of(teacherService.get(id)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<TeacherResponse> create(@RequestBody CreateTeacherRequest r) {
        Teacher teacher = teacherService.create(new PersonData(r.username(), r.password(), r.name(),
                r.lastName(), r.dni(), r.email(), r.phone()));
        return ApiResponse.ok("POST", "Profesor creado", TeacherResponse.of(teacher));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<TeacherResponse> modify(@PathVariable Long id, @RequestBody UpdateTeacherRequest r) {
        Teacher teacher = teacherService.modify(id, new PersonUpdate(r.name(), r.lastName(), r.email(), r.phone()));
        return ApiResponse.ok("PUT", "Profesor actualizado", TeacherResponse.of(teacher));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<TeacherResponse> drop(@PathVariable Long id) {
        return ApiResponse.ok("DELETE", "Profesor dado de baja", TeacherResponse.of(teacherService.drop(id)));
    }
}
