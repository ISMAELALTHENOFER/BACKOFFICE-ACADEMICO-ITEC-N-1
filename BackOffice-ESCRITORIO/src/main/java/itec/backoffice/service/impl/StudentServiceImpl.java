package itec.backoffice.service.impl;

import itec.backoffice.dao.Conexion;
import itec.backoffice.dao.StudentCareerJpaController;
import itec.backoffice.dao.StudentJpaController;
import itec.backoffice.dao.StudyPlanJpaController;
import itec.backoffice.dao.UserJpaController;
import itec.backoffice.model.PersonStatus;
import itec.backoffice.model.Role;
import itec.backoffice.model.Student;
import itec.backoffice.model.StudentCareer;
import itec.backoffice.model.StudyPlan;
import itec.backoffice.model.User;
import itec.backoffice.security.Session;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.NotFoundException;
import itec.backoffice.service.StudentService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

public class StudentServiceImpl implements StudentService {

    private final StudentJpaController studentDao;
    private final UserJpaController userDao;
    private final StudentCareerJpaController studentCareerDao;
    private final StudyPlanJpaController studyPlanDao;
    private final PasswordEncoder passwordEncoder;

    public StudentServiceImpl() {
        this(new StudentJpaController(Conexion.getEmf()), new UserJpaController(Conexion.getEmf()),
                new StudentCareerJpaController(Conexion.getEmf()), new StudyPlanJpaController(Conexion.getEmf()),
                new BCryptPasswordEncoder());
    }

    StudentServiceImpl(StudentJpaController studentDao, UserJpaController userDao,
                       StudentCareerJpaController studentCareerDao, StudyPlanJpaController studyPlanDao,
                       PasswordEncoder passwordEncoder) {
        this.studentDao = studentDao;
        this.userDao = userDao;
        this.studentCareerDao = studentCareerDao;
        this.studyPlanDao = studyPlanDao;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public List<Student> list() {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        return studentDao.findAll();
    }

    @Override
    public Student get(Long id) {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        return studentDao.findById(id).orElseThrow(() -> new NotFoundException("Student not found"));
    }

    @Override
    public Student getByDni(String dni) {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        return studentDao.findByUserDni(dni).orElseThrow(() -> new NotFoundException("Student not found"));
    }

    @Override
    public Student create(PersonData data) {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        Student student = new Student();
        // shortcut: User and Student are saved in two transactions (no cascade between them), an orphan User
        // is possible if the second save fails; upgrade to one EntityManager transaction if that shows up.
        student.setUser(newUser(data, Role.STUDENT, userDao, passwordEncoder));
        student.setStatus(PersonStatus.ACTIVE);
        return studentDao.save(student);
    }

    @Override
    public Student modify(Long id, PersonUpdate data) {
        Student student = get(id);
        student.setUser(updateUser(student.getUser(), data, userDao));
        return student;
    }

    @Override
    public Student drop(Long id) {
        Student student = get(id);
        student.setStatus(PersonStatus.INACTIVE);
        student.setUser(touch(student.getUser(), userDao));
        return studentDao.save(student);
    }

    @Override
    public StudentCareer enrollInCareer(Long studentId, Long studyPlanId, Integer enrollmentYear) {
        Student student = get(studentId);
        if (student.getStatus() != PersonStatus.ACTIVE) {
            throw new BusinessRuleException("Inactive students cannot be enrolled");
        }
        if (enrollmentYear == null) {
            throw new BusinessRuleException("enrollmentYear is required");
        }
        StudyPlan plan = studyPlanId == null ? null : studyPlanDao.findById(studyPlanId).orElse(null);
        if (plan == null) {
            throw new NotFoundException("Study plan not found");
        }
        if (studentCareerDao.existsByStudentIdAndCareerId(studentId, plan.getCareer().getId())) {
            throw new ConflictException("The student is already enrolled in that career");
        }
        StudentCareer studentCareer = new StudentCareer();
        studentCareer.setStudent(student);
        studentCareer.setCareer(plan.getCareer());
        studentCareer.setStudyPlan(plan);
        studentCareer.setEnrollmentYear(enrollmentYear);
        return studentCareerDao.save(studentCareer);
    }

    @Override
    public List<StudentCareer> careers(Long studentId) {
        get(studentId);
        return studentCareerDao.findByStudentId(studentId);
    }

    @Override
    public List<StudyPlan> studyPlans() {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        return studyPlanDao.findAll();
    }

    // Shared with TeacherServiceImpl: validates RN-04 and creates the user with its role (RN-05)
    static User newUser(PersonData data, Role role, UserJpaController userDao, PasswordEncoder encoder) {
        required(data.username(), "username", 50);
        required(data.password(), "password", 255);
        required(data.dni(), "dni", 8);
        if (!data.dni().matches("\\d{7,8}")) {
            throw new BusinessRuleException("DNI must have 7 or 8 digits");
        }
        validate(data.name(), data.lastName(), data.email(), data.phone());
        if (userDao.existsByUsername(data.username())) {
            throw new ConflictException("Username already registered");
        }
        if (userDao.existsByDni(data.dni())) {
            throw new ConflictException("DNI already registered");
        }
        if (userDao.existsByEmail(data.email())) {
            throw new ConflictException("Email already registered");
        }
        User user = new User();
        user.setUsername(data.username());
        user.setPassword(encoder.encode(data.password()));
        user.setName(data.name());
        user.setLastName(data.lastName());
        user.setDni(data.dni());
        user.setEmail(data.email());
        user.setPhone(blankToNull(data.phone()));
        user.setRoles(Set.of(role));
        user.setActive(true);
        return userDao.save(user);
    }

    /** Returns the saved (merged) user: the caller must keep it instead of the detached one. */
    static User updateUser(User user, PersonUpdate data, UserJpaController userDao) {
        validate(data.name(), data.lastName(), data.email(), data.phone());
        if (!data.email().equals(user.getEmail()) && userDao.existsByEmail(data.email())) {
            throw new ConflictException("Email already registered");
        }
        user.setName(data.name());
        user.setLastName(data.lastName());
        user.setEmail(data.email());
        user.setPhone(blankToNull(data.phone()));
        return touch(user, userDao);
    }

    static User touch(User user, UserJpaController userDao) {
        user.setUpdatedAt(LocalDateTime.now());
        return userDao.save(user);
    }

    private static void validate(String name, String lastName, String email, String phone) {
        required(name, "name", 80);
        required(lastName, "lastName", 80);
        required(email, "email", 120);
        if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new BusinessRuleException("Invalid email");
        }
        if (phone != null && !phone.isBlank() && !phone.matches("\\d{6,15}")) {
            throw new BusinessRuleException("Phone must have 6 to 15 digits");
        }
    }

    private static void required(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new BusinessRuleException(field + " is required");
        }
        if (value.length() > maxLength) {
            throw new BusinessRuleException(field + " must have at most " + maxLength + " characters");
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
