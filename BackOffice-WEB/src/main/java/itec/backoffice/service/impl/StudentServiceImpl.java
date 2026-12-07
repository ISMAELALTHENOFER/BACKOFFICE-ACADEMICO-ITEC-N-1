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
        return studentRepository.findById(id).orElseThrow(() -> new NotFoundException("Alumno no encontrado"));
    }

    @Override
    public Student getByDni(String dni) {
        return studentRepository.findByUserDni(dni).orElseThrow(() -> new NotFoundException("Alumno no encontrado"));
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
            throw new BusinessRuleException("No se puede inscribir a alumnos inactivos");
        }
        if (enrollmentYear == null) {
            throw new BusinessRuleException("El año de ingreso es obligatorio");
        }
        StudyPlan plan = studyPlanId == null ? null : studyPlanRepository.findById(studyPlanId).orElse(null);
        if (plan == null) {
            throw new NotFoundException("Plan de estudios no encontrado");
        }
        if (studentCareerRepository.existsByStudentIdAndCareerId(studentId, plan.getCareer().getId())) {
            throw new ConflictException("El alumno ya está inscripto en esa carrera");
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
        required(data.username(), "nombre de usuario", 50);
        required(data.password(), "contraseña", 255);
        required(data.dni(), "DNI", 8);
        if (!data.dni().matches("\\d{7,8}")) {
            throw new BusinessRuleException("El DNI debe tener 7 u 8 dígitos");
        }
        validate(data.name(), data.lastName(), data.email(), data.phone());
        if (userRepository.existsByUsername(data.username())) {
            throw new ConflictException("El nombre de usuario ya está registrado");
        }
        if (userRepository.existsByDni(data.dni())) {
            throw new ConflictException("El DNI ya está registrado");
        }
        if (userRepository.existsByEmail(data.email())) {
            throw new ConflictException("El correo electrónico ya está registrado");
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
            throw new ConflictException("El correo electrónico ya está registrado");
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
        required(name, "nombre", 80);
        required(lastName, "apellido", 80);
        required(email, "correo electrónico", 120);
        if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new BusinessRuleException("Correo electrónico inválido");
        }
        if (phone != null && !phone.isBlank() && !phone.replaceAll("[\\s-]", "").matches("\\d{6,15}")) {
            throw new BusinessRuleException("El teléfono debe tener entre 6 y 15 dígitos");
        }
    }

    private static void required(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new BusinessRuleException("El campo " + field + " es obligatorio");
        }
        if (value.length() > maxLength) {
            throw new BusinessRuleException("El campo " + field + " debe tener como máximo " + maxLength + " caracteres");
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
