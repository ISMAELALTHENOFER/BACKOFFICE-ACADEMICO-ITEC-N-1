package itec.backoffice.service.impl;

import itec.backoffice.model.StudyPlan;
import itec.backoffice.model.Subject;
import itec.backoffice.model.SubjectStatus;
import itec.backoffice.repository.StudyPlanRepository;
import itec.backoffice.repository.SubjectRepository;
import itec.backoffice.rule.PrerequisiteValidator;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.NotFoundException;
import itec.backoffice.service.SubjectService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SubjectServiceImpl implements SubjectService {

    private final SubjectRepository subjectRepository;
    private final StudyPlanRepository studyPlanRepository;
    private final PrerequisiteValidator prerequisiteValidator;

    public SubjectServiceImpl(SubjectRepository subjectRepository, StudyPlanRepository studyPlanRepository,
                              PrerequisiteValidator prerequisiteValidator) {
        this.subjectRepository = subjectRepository;
        this.studyPlanRepository = studyPlanRepository;
        this.prerequisiteValidator = prerequisiteValidator;
    }

    @Override
    public List<Subject> list() {
        return subjectRepository.findAll();
    }

    @Override
    public Subject get(Long id) {
        return find(id);
    }

    @Override
    public Subject create(String code, String name, Long studyPlanId, Integer year, Integer semester) {
        validate(code, name, studyPlanId, year, semester);
        if (subjectRepository.existsByCode(code.trim())) {
            throw new ConflictException("Ya existe una materia con ese código");
        }
        Subject subject = new Subject();
        subject.setStatus(SubjectStatus.ACTIVE);
        apply(subject, code, name, findPlan(studyPlanId), year, semester);
        return subjectRepository.save(subject);
    }

    @Override
    public Subject update(Long id, String code, String name, Long studyPlanId, Integer year, Integer semester) {
        validate(code, name, studyPlanId, year, semester);
        Subject subject = find(id);
        if (subjectRepository.existsByCodeAndIdNot(code.trim(), id)) {
            throw new ConflictException("Ya existe una materia con ese código");
        }
        apply(subject, code, name, findPlan(studyPlanId), year, semester);
        return subjectRepository.save(subject);
    }

    @Override
    public Subject deactivate(Long id) {
        Subject subject = find(id);
        subject.setStatus(SubjectStatus.INACTIVE);
        return subjectRepository.save(subject);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Subject> prerequisites(Long id) {
        return List.copyOf(find(id).getPrerequisites());
    }

    @Override
    @Transactional
    public List<Subject> addPrerequisite(Long id, Long prerequisiteId) {
        Subject subject = find(id);
        Subject prerequisite = find(prerequisiteId);
        if (subject.getId().equals(prerequisite.getId())) {
            throw new BusinessRuleException("Una materia no puede ser correlativa de sí misma");
        }
        if (prerequisiteValidator.createsCycle(subject, prerequisite)) {
            throw new BusinessRuleException("La correlativa genera un ciclo");
        }
        subject.getPrerequisites().add(prerequisite);
        return List.copyOf(subjectRepository.save(subject).getPrerequisites());
    }

    @Override
    @Transactional
    public List<Subject> removePrerequisite(Long id, Long prerequisiteId) {
        Subject subject = find(id);
        subject.getPrerequisites().removeIf(p -> p.getId().equals(prerequisiteId));
        return List.copyOf(subjectRepository.save(subject).getPrerequisites());
    }

    private Subject find(Long id) {
        return subjectRepository.findById(id).orElseThrow(() -> new NotFoundException("Materia no encontrada"));
    }

    private StudyPlan findPlan(Long id) {
        return studyPlanRepository.findById(id).orElseThrow(() -> new NotFoundException("Plan de estudios no encontrado"));
    }

    private static void validate(String code, String name, Long studyPlanId, Integer year, Integer semester) {
        if (code == null || code.isBlank() || name == null || name.isBlank()
                || studyPlanId == null || year == null || semester == null) {
            throw new BusinessRuleException("El código, el nombre, el plan de estudios, el año y el cuatrimestre son obligatorios");
        }
        if (year < 1 || (semester != 1 && semester != 2)) {
            throw new BusinessRuleException("El año debe ser positivo y el cuatrimestre debe ser 1 o 2");
        }
    }

    private static void apply(Subject subject, String code, String name, StudyPlan plan, Integer year, Integer semester) {
        subject.setCode(code.trim());
        subject.setName(name.trim());
        subject.setStudyPlan(plan);
        subject.setYear(year);
        subject.setSemester(semester);
    }
}
