package itec.backoffice.service.impl;

import itec.backoffice.model.PersonStatus;
import itec.backoffice.model.Role;
import itec.backoffice.model.Teacher;
import itec.backoffice.repository.TeacherRepository;
import itec.backoffice.repository.UserRepository;
import itec.backoffice.service.NotFoundException;
import itec.backoffice.service.StudentService.PersonData;
import itec.backoffice.service.StudentService.PersonUpdate;
import itec.backoffice.service.TeacherService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TeacherServiceImpl implements TeacherService {

    private final TeacherRepository teacherRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public TeacherServiceImpl(TeacherRepository teacherRepository, UserRepository userRepository,
                              PasswordEncoder passwordEncoder) {
        this.teacherRepository = teacherRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public List<Teacher> list() {
        return teacherRepository.findAll();
    }

    @Override
    public Teacher get(Long id) {
        return teacherRepository.findById(id).orElseThrow(() -> new NotFoundException("Profesor no encontrado"));
    }

    @Override
    @Transactional
    public Teacher create(PersonData data) {
        Teacher teacher = new Teacher();
        teacher.setUser(StudentServiceImpl.newUser(data, Role.TEACHER, userRepository, passwordEncoder));
        teacher.setStatus(PersonStatus.ACTIVE);
        return teacherRepository.save(teacher);
    }

    @Override
    @Transactional
    public Teacher modify(Long id, PersonUpdate data) {
        Teacher teacher = get(id);
        StudentServiceImpl.updateUser(teacher.getUser(), data, userRepository);
        return teacher;
    }

    @Override
    @Transactional
    public Teacher drop(Long id) {
        Teacher teacher = get(id);
        teacher.setStatus(PersonStatus.INACTIVE);
        StudentServiceImpl.touch(teacher.getUser(), userRepository);
        return teacherRepository.save(teacher);
    }
}
