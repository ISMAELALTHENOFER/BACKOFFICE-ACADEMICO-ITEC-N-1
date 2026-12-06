package itec.backoffice.service.impl;

import itec.backoffice.model.PersonStatus;
import itec.backoffice.model.Role;
import itec.backoffice.model.Student;
import itec.backoffice.model.StudentCareer;
import itec.backoffice.model.StudyPlan;
import itec.backoffice.model.User;
import itec.backoffice.repository.StudentCareerRepository;
import itec.backoffice.repository.StudentRepository;
import itec.backoffice.repository.StudyPlanRepository;
import itec.backoffice.repository.UserRepository;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.NotFoundException;
import itec.backoffice.service.StudentService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
public class StudentServiceImpl implements StudentService {

    private final StudentRepository studentRepository;
    private final UserRepository userRepository;
    private final StudentCareerRepository studentCareerRepository;
    private final StudyPlanRepository studyPlanRepository;
    private final PasswordEncoder passwordEncoder;

    public StudentServiceImpl(StudentRepository studentRepository, UserRepository userRepository,
                              StudentCareerRepository studentCareerRepository,
                              StudyPlanRepository studyPlanRepository, PasswordEncoder passwordEncoder) {
        this.studentRepository = studentRepository;
        this.userRepository = userRepository;
        this.studentCareerRepository = studentCareerRepository;
        this.studyPlanRepository = studyPlanRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public List<Student> list() {
        return studentRepository.findAll();
    }

    @Override
    public Student get(Long id) {
        return studentRepository.findById(id).orElseThrow(() -> new NotFoundException("Student not found"));
    }

    @Override
    public Student getByDni(String dni) {
        return studentRepository.findByUserDni(dni).orElseThrow(() -> new NotFoundException("Student not found"));
    }

    @Override
    @Transactional
    public Student create(PersonData data) {
        Student student = new Student();
        student.setUser(newUser(data, Role.STUDENT, userRepository, passwordEncoder));
        student.setStatus(PersonStatus.ACTIVE);
        return studentRepository.save(student);
    }

    @Override
    @Transactional
    public Student modify(Long id, PersonUpdate data) {
        Student student = get(id);
        updateUser(student.getUser(), data, userRepository);
        return student;
    }

    @Override
    @Transactional
    public Student drop(Long id) {
        Student student = get(id);
        student.setStatus(PersonStatus.INACTIVE);
        touch(student.getUser(), userRepository);
        return studentRepository.save(student);
    }

    @Override
    @Transactional
    public StudentCareer enrollInCareer(Long studentId, Long studyPlanId, Integer enrollmentYear) {
        Student student = get(studentId);
        if (student.getStatus() != PersonStatus.ACTIVE) {
            throw new BusinessRuleException("Inactive students cannot be enrolled");
        }
        if (enrollmentYear == null) {
            throw new BusinessRuleException("enrollmentYear is required");
        }
        StudyPlan plan = studyPlanId == null ? null : studyPlanRepository.findById(studyPlanId).orElse(null);
        if (plan == null) {
            throw new NotFoundException("Study plan not found");
        }
        if (studentCareerRepository.existsByStudentIdAndCareerId(studentId, plan.getCareer().getId())) {
            throw new ConflictException("The student is already enrolled in that career");
        }
        StudentCareer studentCareer = new StudentCareer();
        studentCareer.setStudent(student);
        studentCareer.setCareer(plan.getCareer());
        studentCareer.setStudyPlan(plan);
        studentCareer.setEnrollmentYear(enrollmentYear);
        return studentCareerRepository.save(studentCareer);
    }

    @Override
    public List<StudentCareer> careers(Long studentId) {
        get(studentId);
        return studentCareerRepository.findByStudentId(studentId);
    }

    // Shared with TeacherServiceImpl: validates RN-04 and creates the user with its role (RN-05)
    static User newUser(PersonData data, Role role, UserRepository userRepository, PasswordEncoder encoder) {
        required(data.username(), "username", 50);
        required(data.password(), "password", 255);
        required(data.dni(), "dni", 8);
        if (!data.dni().matches("\\d{7,8}")) {
            throw new BusinessRuleException("DNI must have 7 or 8 digits");
        }
        validate(data.name(), data.lastName(), data.email(), data.phone());
        if (userRepository.existsByUsername(data.username())) {
            throw new ConflictException("Username already registered");
        }
        if (userRepository.existsByDni(data.dni())) {
            throw new ConflictException("DNI already registered");
        }
        if (userRepository.existsByEmail(data.email())) {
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
        return userRepository.save(user);
    }

    static void updateUser(User user, PersonUpdate data, UserRepository userRepository) {
        validate(data.name(), data.lastName(), data.email(), data.phone());
        if (!data.email().equals(user.getEmail()) && userRepository.existsByEmail(data.email())) {
            throw new ConflictException("Email already registered");
        }
        user.setName(data.name());
        user.setLastName(data.lastName());
        user.setEmail(data.email());
        user.setPhone(blankToNull(data.phone()));
        touch(user, userRepository);
    }

    static void touch(User user, UserRepository userRepository) {
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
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
