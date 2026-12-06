package itec.backoffice.service.impl;

import itec.backoffice.dao.Conexion;
import itec.backoffice.dao.StudentJpaController;
import itec.backoffice.dao.TeacherJpaController;
import itec.backoffice.dao.UserJpaController;
import itec.backoffice.model.PersonStatus;
import itec.backoffice.model.Role;
import itec.backoffice.model.Student;
import itec.backoffice.model.Teacher;
import itec.backoffice.model.User;
import itec.backoffice.security.Session;
import itec.backoffice.service.AccessDeniedException;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.NotFoundException;
import itec.backoffice.service.UserService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.regex.Pattern;

public class UserServiceImpl implements UserService {

    private static final Pattern DNI = Pattern.compile("\\d{7,8}");
    private static final Pattern PHONE = Pattern.compile("\\d{6,15}");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final String DUPLICATE = "A user with that data already exists";

    private final UserJpaController userDao;
    private final StudentJpaController studentDao;
    private final TeacherJpaController teacherDao;
    private final PasswordEncoder passwordEncoder;

    public UserServiceImpl() {
        this(new UserJpaController(Conexion.getEmf()), new StudentJpaController(Conexion.getEmf()),
                new TeacherJpaController(Conexion.getEmf()), new BCryptPasswordEncoder());
    }

    UserServiceImpl(UserJpaController userDao, StudentJpaController studentDao,
                    TeacherJpaController teacherDao, PasswordEncoder passwordEncoder) {
        this.userDao = userDao;
        this.studentDao = studentDao;
        this.teacherDao = teacherDao;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public List<User> list(Role role) {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        return userDao.findAll().stream()
                .filter(u -> role == null || u.getRoles().contains(role))
                .toList();
    }

    @Override
    public User get(Long id) {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        return find(id);
    }

    @Override
    public User create(String username, String password, UserData data) {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        requireAdminFor(data.roles());
        if (isBlank(username)) {
            throw new BusinessRuleException("Username is required");
        }
        requirePassword(password);
        validate(data);
        if (userDao.existsByUsername(username) || userDao.existsByDni(data.dni())
                || userDao.existsByEmail(data.email())) {
            throw new ConflictException(DUPLICATE);
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setActive(true);
        apply(user, data);
        User saved = userDao.save(user);
        createMissingAssociates(saved);
        return saved;
    }

    @Override
    public User modify(Long id, UserData data) {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        User user = find(id);
        requireAdminFor(user.getRoles());
        requireAdminFor(data.roles());
        validate(data);
        if (userDao.existsByDniAndIdNot(data.dni(), id) || userDao.existsByEmailAndIdNot(data.email(), id)) {
            throw new ConflictException(DUPLICATE);
        }
        apply(user, data);
        User saved = userDao.save(user);
        createMissingAssociates(saved);
        return saved;
    }

    @Override
    public User changeStatus(Long id, boolean active) {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        User user = find(id);
        requireAdminFor(user.getRoles());
        user.setActive(active);
        return userDao.save(user);
    }

    @Override
    public User resetPassword(Long id, String password) {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        User user = find(id);
        requireAdminFor(user.getRoles());
        requirePassword(password);
        user.setPassword(passwordEncoder.encode(password));
        return userDao.save(user);
    }

    private User find(Long id) {
        return userDao.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
    }

    // RN-02: only an ADMIN may manage ADMIN or STAFF accounts
    private static void requireAdminFor(Collection<Role> roles) {
        boolean privileged = roles != null && (roles.contains(Role.ADMIN) || roles.contains(Role.STAFF));
        if (privileged && !Session.hasRole(Role.ADMIN)) {
            throw new AccessDeniedException("Operation not allowed");
        }
    }

    // RN-04
    private static void validate(UserData data) {
        if (isBlank(data.name()) || isBlank(data.lastName())) {
            throw new BusinessRuleException("Name and last name are required");
        }
        if (data.dni() == null || !DNI.matcher(data.dni()).matches()) {
            throw new BusinessRuleException("DNI must have 7 or 8 digits");
        }
        if (data.email() == null || !EMAIL.matcher(data.email()).matches()) {
            throw new BusinessRuleException("Invalid email format");
        }
        if (!isBlank(data.phone()) && !PHONE.matcher(data.phone()).matches()) {
            throw new BusinessRuleException("Phone must have 6 to 15 digits");
        }
        if (data.roles() == null || data.roles().isEmpty()) {
            throw new BusinessRuleException("At least one role is required");
        }
    }

    private static void requirePassword(String password) {
        if (isBlank(password)) {
            throw new BusinessRuleException("Password is required");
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

    // RN-05: a STUDENT or TEACHER role always has its associated record.
    // shortcut: the user and its associate are saved in separate transactions (different entity types);
    // if an associate save fails, saving the user again (modify) creates it, since this step is idempotent.
    private void createMissingAssociates(User user) {
        if (user.getRoles().contains(Role.STUDENT) && studentDao.findByUserUsername(user.getUsername()).isEmpty()) {
            Student student = new Student();
            student.setUser(user);
            student.setStatus(PersonStatus.ACTIVE);
            studentDao.save(student);
        }
        if (user.getRoles().contains(Role.TEACHER) && teacherDao.findByUserUsername(user.getUsername()).isEmpty()) {
            Teacher teacher = new Teacher();
            teacher.setUser(user);
            teacher.setStatus(PersonStatus.ACTIVE);
            teacherDao.save(teacher);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
