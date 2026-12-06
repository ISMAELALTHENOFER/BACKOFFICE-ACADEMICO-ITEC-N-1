package itec.backoffice.service.impl;

import itec.backoffice.model.PersonStatus;
import itec.backoffice.model.Role;
import itec.backoffice.model.Teacher;
import itec.backoffice.dao.TeacherJpaController;
import itec.backoffice.dao.UserJpaController;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.NotFoundException;
import itec.backoffice.service.StudentService.PersonData;
import itec.backoffice.service.StudentService.PersonUpdate;
import itec.backoffice.security.Session;
import itec.backoffice.service.AccessDeniedException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TeacherServiceImplTest {

    private static final PersonData VALID =
            new PersonData("prof", "secret", "Ada", "Lovelace", "1234567", "ada@mail.com", null);

    private UserJpaController users;
    private TeacherJpaController teachers;
    private TeacherServiceImpl service;

    @BeforeEach
    void setUp() {
        users = mock(UserJpaController.class);
        teachers = mock(TeacherJpaController.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.encode("secret")).thenReturn("hash");
        when(users.save(any())).thenAnswer(i -> i.getArgument(0));
        when(teachers.save(any())).thenAnswer(i -> i.getArgument(0));
        service = new TeacherServiceImpl(teachers, users, encoder);
        Session.start(StudentServiceImplTest.userWithRole(Role.ADMIN));
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    @Test
    void studentCannotManageTeachers() {
        Session.start(StudentServiceImplTest.userWithRole(Role.STUDENT));

        assertThatThrownBy(() -> service.create(VALID)).isInstanceOf(AccessDeniedException.class);
        verify(teachers, never()).save(any());
    }

    @Test
    void createBuildsActiveTeacherWithTeacherRole() {
        Teacher teacher = service.create(VALID);

        assertThat(teacher.getStatus()).isEqualTo(PersonStatus.ACTIVE);
        assertThat(teacher.getUser().getRoles()).containsExactly(Role.TEACHER);
        assertThat(teacher.getUser().getPassword()).isEqualTo("hash");
        verify(teachers).save(teacher);
    }

    @Test
    void createRejectsDuplicateDni() {
        when(users.existsByDni("1234567")).thenReturn(true);

        assertThatThrownBy(() -> service.create(VALID))
                .isInstanceOf(ConflictException.class).hasMessage("DNI already registered");
        verify(teachers, never()).save(any());
    }

    @Test
    void createRejectsInvalidEmail() {
        PersonData data = new PersonData("prof", "secret", "Ada", "Lovelace", "1234567", "ada@", null);

        assertThatThrownBy(() -> service.create(data))
                .isInstanceOf(BusinessRuleException.class).hasMessage("Invalid email");
    }

    @Test
    void modifyUpdatesPersonalData() {
        Teacher teacher = teacher();
        when(teachers.findById(2L)).thenReturn(Optional.of(teacher));

        service.modify(2L, new PersonUpdate("Ada", "King", "ada@mail.com", "123456"));

        assertThat(teacher.getUser().getLastName()).isEqualTo("King");
        assertThat(teacher.getUser().getPhone()).isEqualTo("123456");
        assertThat(teacher.getUser().getUpdatedAt()).isNotNull();
        verify(users).save(teacher.getUser());
    }

    @Test
    void modifyNotFound() {
        when(teachers.findById(2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.modify(2L, new PersonUpdate("Ada", "King", "ada@mail.com", null)))
                .isInstanceOf(NotFoundException.class).hasMessage("Teacher not found");
    }

    @Test
    void dropIsLogical() {
        Teacher teacher = teacher();
        when(teachers.findById(2L)).thenReturn(Optional.of(teacher));

        service.drop(2L);

        assertThat(teacher.getStatus()).isEqualTo(PersonStatus.INACTIVE);
        verify(teachers).save(teacher);
    }

    private static Teacher teacher() {
        Teacher teacher = new Teacher();
        teacher.setId(2L);
        teacher.setUser(StudentServiceImplTest.student(PersonStatus.ACTIVE).getUser());
        teacher.setStatus(PersonStatus.ACTIVE);
        return teacher;
    }
}
