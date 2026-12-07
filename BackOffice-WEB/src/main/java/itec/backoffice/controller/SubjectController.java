package itec.backoffice.controller;

import itec.backoffice.model.Subject;
import itec.backoffice.model.SubjectStatus;
import itec.backoffice.service.SubjectService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/subjects")
public class SubjectController {

    public record SubjectRequest(String code, String name, Long studyPlanId, Integer year, Integer semester) {
    }

    public record PrerequisiteRequest(Long prerequisiteId) {
    }

    public record SubjectResponse(Long id, String code, String name, Long studyPlanId, Integer year,
                                  Integer semester, SubjectStatus status) {
        static SubjectResponse of(Subject s) {
            return new SubjectResponse(s.getId(), s.getCode(), s.getName(), s.getStudyPlan().getId(),
                    s.getYear(), s.getSemester(), s.getStatus());
        }
    }

    public record PrerequisiteResponse(Long id, String code, String name) {
        static List<PrerequisiteResponse> of(List<Subject> subjects) {
            return subjects.stream().map(s -> new PrerequisiteResponse(s.getId(), s.getCode(), s.getName())).toList();
        }
    }

    private static final String MUTATE = "hasAnyRole('ADMIN','STAFF')";

    private final SubjectService subjectService;

    public SubjectController(SubjectService subjectService) {
        this.subjectService = subjectService;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<SubjectResponse>> list() {
        return ApiResponse.ok("GET", "Materias listadas", subjectService.list().stream().map(SubjectResponse::of).toList());
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<SubjectResponse> get(@PathVariable Long id) {
        return ApiResponse.ok("GET", "Materia encontrada", SubjectResponse.of(subjectService.get(id)));
    }

    @PostMapping
    @PreAuthorize(MUTATE)
    public ApiResponse<SubjectResponse> create(@RequestBody SubjectRequest r) {
        Subject s = subjectService.create(r.code(), r.name(), r.studyPlanId(), r.year(), r.semester());
        return ApiResponse.ok("POST", "Materia creada", SubjectResponse.of(s));
    }

    @PutMapping("/{id}")
    @PreAuthorize(MUTATE)
    public ApiResponse<SubjectResponse> update(@PathVariable Long id, @RequestBody SubjectRequest r) {
        Subject s = subjectService.update(id, r.code(), r.name(), r.studyPlanId(), r.year(), r.semester());
        return ApiResponse.ok("PUT", "Materia actualizada", SubjectResponse.of(s));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(MUTATE)
    public ApiResponse<SubjectResponse> deactivate(@PathVariable Long id) {
        return ApiResponse.ok("DELETE", "Materia desactivada", SubjectResponse.of(subjectService.deactivate(id)));
    }

    @GetMapping("/{id}/prerequisites")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<PrerequisiteResponse>> prerequisites(@PathVariable Long id) {
        return ApiResponse.ok("GET", "Correlativas listadas", PrerequisiteResponse.of(subjectService.prerequisites(id)));
    }

    @PostMapping("/{id}/prerequisites")
    @PreAuthorize(MUTATE)
    public ApiResponse<List<PrerequisiteResponse>> addPrerequisite(@PathVariable Long id,
                                                                   @RequestBody PrerequisiteRequest r) {
        return ApiResponse.ok("POST", "Correlativa agregada",
                PrerequisiteResponse.of(subjectService.addPrerequisite(id, r.prerequisiteId())));
    }

    @DeleteMapping("/{id}/prerequisites/{prerequisiteId}")
    @PreAuthorize(MUTATE)
    public ApiResponse<List<PrerequisiteResponse>> removePrerequisite(@PathVariable Long id,
                                                                      @PathVariable Long prerequisiteId) {
        return ApiResponse.ok("DELETE", "Correlativa eliminada",
                PrerequisiteResponse.of(subjectService.removePrerequisite(id, prerequisiteId)));
    }
}
