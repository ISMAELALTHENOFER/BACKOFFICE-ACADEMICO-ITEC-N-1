package itec.backoffice.service.impl;

import itec.backoffice.model.PersonStatus;
import itec.backoffice.model.Role;
import itec.backoffice.model.Student;
import itec.backoffice.model.Teacher;
import itec.backoffice.model.User;
import itec.backoffice.repository.StudentRepository;
import itec.backoffice.repository.TeacherRepository;
import itec.backoffice.repository.UserRepository;
import itec.backoffice.security.CurrentUser;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.NotFoundException;
import itec.backoffice.service.UserService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class UserServiceImpl implements UserService {

    private static final Pattern DNI = Pattern.compile("\\d{7,8}");
    private static final Pattern PHONE = Pattern.compile("\\d{6,15}");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final String DUPLICATE = "Ya existe un usuario con esos datos";

    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUser currentUser;

    public UserServiceImpl(UserRepository userRepository, StudentRepository studentRepository,
                           TeacherRepository teacherRepository, PasswordEncoder passwordEncoder,
                           CurrentUser currentUser) {
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.passwordEncoder = passwordEncoder;
        this.currentUser = currentUser;
    }

    @Override
    public List<User> list(Role role) {
        return userRepository.findAll().stream()
                .filter(u -> role == null || u.getRoles().contains(role))
                .toList();
    }

    @Override
    public User get(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new NotFoundException("Usuario no encontrado"));
    }

    @Override
    @Transactional
    public User create(String username, String password, UserData data) {
        requireAdminFor(data.roles());
        if (isBlank(username)) {
            throw new BusinessRuleException("El nombre de usuario es obligatorio");
        }
        requirePassword(password);
        validate(data);
        if (userRepository.existsByUsername(username) || userRepository.existsByDni(data.dni())
                || userRepository.existsByEmail(data.email())) {
            throw new ConflictException(DUPLICATE);
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setActive(true);
        apply(user, data);
        User saved = userRepository.save(user);
        createMissingAssociates(saved);
        return saved;
    }

    @Override
    @Transactional
    public User modify(Long id, UserData data) {
        User user = get(id);
        requireAdminFor(user.getRoles());
        requireAdminFor(data.roles());
        validate(data);
        if (userRepository.existsByDniAndIdNot(data.dni(), id) || userRepository.existsByEmailAndIdNot(data.email(), id)) {
            throw new ConflictException(DUPLICATE);
        }
        apply(user, data);
        User saved = userRepository.save(user);
        createMissingAssociates(saved);
        return saved;
    }

    @Override
    @Transactional
    public User changeStatus(Long id, boolean active) {
        User user = get(id);
        requireAdminFor(user.getRoles());
        user.setActive(active);
        return userRepository.save(user);
    }

    @Override
    @Transactional
    public User resetPassword(Long id, String password) {
        User user = get(id);
        requireAdminFor(user.getRoles());
        requirePassword(password);
        user.setPassword(passwordEncoder.encode(password));
        return userRepository.save(user);
    }

    // RN-02: only an ADMIN may manage ADMIN or STAFF accounts
    private void requireAdminFor(Collection<Role> roles) {
        boolean privileged = roles != null && (roles.contains(Role.ADMIN) || roles.contains(Role.STAFF));
        if (privileged && !currentUser.get().getRoles().contains(Role.ADMIN)) {
            throw new AccessDeniedException("Operación no permitida");
        }
    }

    // RN-04
    private static void validate(UserData data) {
        if (isBlank(data.name()) || isBlank(data.lastName())) {
            throw new BusinessRuleException("El nombre y el apellido son obligatorios");
        }
        if (data.dni() == null || !DNI.matcher(data.dni()).matches()) {
            throw new BusinessRuleException("El DNI debe tener 7 u 8 dígitos");
        }
        if (data.email() == null || !EMAIL.matcher(data.email()).matches()) {
            throw new BusinessRuleException("El formato del correo electrónico es inválido");
        }
        if (!isBlank(data.phone()) && !PHONE.matcher(data.phone().replaceAll("[\\s-]", "")).matches()) {
            throw new BusinessRuleException("El teléfono debe tener entre 6 y 15 dígitos");
        }
        if (data.roles() == null || data.roles().isEmpty()) {
            throw new BusinessRuleException("Debe asignar al menos un rol");
        }
    }

    private static void requirePassword(String password) {
        if (isBlank(password)) {
            throw new BusinessRuleException("La contraseña es obligatoria");
        }
    }

    private static void apply(User user, UserData data) {
        user.setName(data.name());
        user.setLastName(data.lastName());
        user.setDni(data.dni());
        user.setEmail(data.email());
        user.setPhone(isBlank(data.phone()) ? null : data.phone());
        user.setRoles(new HashSet<>(data.roles()));
    }

    // RN-05: a STUDENT or TEACHER role always has its associated record
    private void createMissingAssociates(User user) {
        if (user.getRoles().contains(Role.STUDENT) && studentRepository.findByUserUsername(user.getUsername()).isEmpty()) {
            Student student = new Student();
            student.setUser(user);
            student.setStatus(PersonStatus.ACTIVE);
            studentRepository.save(student);
        }
        if (user.getRoles().contains(Role.TEACHER) && teacherRepository.findByUserUsername(user.getUsername()).isEmpty()) {
            Teacher teacher = new Teacher();
            teacher.setUser(user);
            teacher.setStatus(PersonStatus.ACTIVE);
            teacherRepository.save(teacher);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
