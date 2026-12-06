package itec.backoffice.service.impl;

import itec.backoffice.dao.Conexion;
import itec.backoffice.dao.TeacherJpaController;
import itec.backoffice.dao.UserJpaController;
import itec.backoffice.model.PersonStatus;
import itec.backoffice.model.Role;
import itec.backoffice.model.Teacher;
import itec.backoffice.security.Session;
import itec.backoffice.service.NotFoundException;
import itec.backoffice.service.StudentService.PersonData;
import itec.backoffice.service.StudentService.PersonUpdate;
import itec.backoffice.service.TeacherService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

public class TeacherServiceImpl implements TeacherService {

    private final TeacherJpaController teacherDao;
    private final UserJpaController userDao;
    private final PasswordEncoder passwordEncoder;

    public TeacherServiceImpl() {
        this(new TeacherJpaController(Conexion.getEmf()), new UserJpaController(Conexion.getEmf()),
                new BCryptPasswordEncoder());
    }

    TeacherServiceImpl(TeacherJpaController teacherDao, UserJpaController userDao, PasswordEncoder passwordEncoder) {
        this.teacherDao = teacherDao;
        this.userDao = userDao;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public List<Teacher> list() {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        return teacherDao.findAll();
    }

    @Override
    public Teacher get(Long id) {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        return teacherDao.findById(id).orElseThrow(() -> new NotFoundException("Teacher not found"));
    }

    @Override
    public Teacher create(PersonData data) {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        Teacher teacher = new Teacher();
        teacher.setUser(StudentServiceImpl.newUser(data, Role.TEACHER, userDao, passwordEncoder));
        teacher.setStatus(PersonStatus.ACTIVE);
        return teacherDao.save(teacher);
    }

    @Override
    public Teacher modify(Long id, PersonUpdate data) {
        Teacher teacher = get(id);
        teacher.setUser(StudentServiceImpl.updateUser(teacher.getUser(), data, userDao));
        return teacher;
    }

    @Override
    public Teacher drop(Long id) {
        Teacher teacher = get(id);
        teacher.setStatus(PersonStatus.INACTIVE);
        teacher.setUser(StudentServiceImpl.touch(teacher.getUser(), userDao));
        return teacherDao.save(teacher);
    }
}
