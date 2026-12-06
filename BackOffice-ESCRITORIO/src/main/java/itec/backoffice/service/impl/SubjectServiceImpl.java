package itec.backoffice.service.impl;

import itec.backoffice.dao.Conexion;
import itec.backoffice.dao.EnrollmentJpaController;
import itec.backoffice.dao.StudyPlanJpaController;
import itec.backoffice.dao.SubjectJpaController;
import itec.backoffice.model.Role;
import itec.backoffice.model.StudyPlan;
import itec.backoffice.model.Subject;
import itec.backoffice.model.SubjectStatus;
import itec.backoffice.rule.PrerequisiteValidator;
import itec.backoffice.security.Session;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.NotFoundException;
import itec.backoffice.service.SubjectService;

import java.util.List;

public class SubjectServiceImpl implements SubjectService {

    private final SubjectJpaController subjectDao;
    private final StudyPlanJpaController studyPlanDao;
    private final PrerequisiteValidator prerequisiteValidator;

    public SubjectServiceImpl() {
        this(new SubjectJpaController(Conexion.getEmf()), new StudyPlanJpaController(Conexion.getEmf()));
    }

    private SubjectServiceImpl(SubjectJpaController subjectDao, StudyPlanJpaController studyPlanDao) {
        this(subjectDao, studyPlanDao,
                new PrerequisiteValidator(new EnrollmentJpaController(Conexion.getEmf()), subjectDao));
    }

    SubjectServiceImpl(SubjectJpaController subjectDao, StudyPlanJpaController studyPlanDao,
                       PrerequisiteValidator prerequisiteValidator) {
        this.subjectDao = subjectDao;
        this.studyPlanDao = studyPlanDao;
        this.prerequisiteValidator = prerequisiteValidator;
    }

    @Override
    public List<Subject> list() {
        Session.get();
        return subjectDao.findAll();
    }

    @Override
    public Subject get(Long id) {
        Session.get();
        return find(id);
    }

    @Override
    public Subject create(String code, String name, Long studyPlanId, Integer year, Integer semester) {
        requireMutate();
        validate(code, name, studyPlanId, year, semester);
        if (subjectDao.existsByCode(code.trim())) {
            throw new ConflictException("A subject with that code already exists");
        }
        Subject subject = new Subject();
        subject.setStatus(SubjectStatus.ACTIVE);
        apply(subject, code, name, findPlan(studyPlanId), year, semester);
        return subjectDao.save(subject);
    }

    @Override
    public Subject update(Long id, String code, String name, Long studyPlanId, Integer year, Integer semester) {
        requireMutate();
        validate(code, name, studyPlanId, year, semester);
        Subject subject = find(id);
        if (subjectDao.existsByCodeAndIdNot(code.trim(), id)) {
            throw new ConflictException("A subject with that code already exists");
        }
        apply(subject, code, name, findPlan(studyPlanId), year, semester);
        return subjectDao.save(subject);
    }

    @Override
    public Subject deactivate(Long id) {
        requireMutate();
        Subject subject = find(id);
        subject.setStatus(SubjectStatus.INACTIVE);
        return subjectDao.save(subject);
    }

    @Override
    public List<Subject> prerequisites(Long id) {
        Session.get();
        return List.copyOf(find(id).getPrerequisites());
    }

    @Override
    public List<Subject> addPrerequisite(Long id, Long prerequisiteId) {
        requireMutate();
        Subject subject = find(id);
        Subject prerequisite = find(prerequisiteId);
        if (subject.getId().equals(prerequisite.getId())) {
            throw new BusinessRuleException("A subject cannot be its own prerequisite");
        }
        if (prerequisiteValidator.createsCycle(subject, prerequisite)) {
            throw new BusinessRuleException("The prerequisite creates a cycle");
        }
        subject.getPrerequisites().add(prerequisite);
        return List.copyOf(subjectDao.save(subject).getPrerequisites());
    }

    @Override
    public List<Subject> removePrerequisite(Long id, Long prerequisiteId) {
        requireMutate();
        Subject subject = find(id);
        subject.getPrerequisites().removeIf(p -> p.getId().equals(prerequisiteId));
        return List.copyOf(subjectDao.save(subject).getPrerequisites());
    }

    private Subject find(Long id) {
        return subjectDao.findById(id).orElseThrow(() -> new NotFoundException("Subject not found"));
    }

    private StudyPlan findPlan(Long id) {
        return studyPlanDao.findById(id).orElseThrow(() -> new NotFoundException("Study plan not found"));
    }

    private static void requireMutate() {
        Session.requireRole(Role.ADMIN, Role.STAFF);
    }

    private static void validate(String code, String name, Long studyPlanId, Integer year, Integer semester) {
        if (code == null || code.isBlank() || name == null || name.isBlank()
                || studyPlanId == null || year == null || semester == null) {
            throw new BusinessRuleException("Code, name, study plan, year and semester are required");
        }
        if (year < 1 || (semester != 1 && semester != 2)) {
            throw new BusinessRuleException("Year must be positive and semester must be 1 or 2");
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
