package itec.backoffice.service.impl;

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
import itec.backoffice.service.UserService.UserData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServiceImplTest {

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private UserJpaController users;
    private StudentJpaController students;
    private TeacherJpaController teachers;
    private UserServiceImpl service;

    @BeforeEach
    void setUp() {
        users = mock(UserJpaController.class);
        students = mock(StudentJpaController.class);
        teachers = mock(TeacherJpaController.class);
        when(users.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(students.findByUserUsername(any())).thenReturn(Optional.empty());
        when(teachers.findByUserUsername(any())).thenReturn(Optional.empty());
        service = new UserServiceImpl(users, students, teachers, encoder);
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    private static void actingAs(Role... roles) {
        User me = new User();
        me.setId(99L);
        me.setRoles(Set.of(roles));
        Session.start(me);
    }

    private static UserData data(Role... roles) {
        return new UserData("John", "Doe", "12345678", "jdoe@itec.edu", "3511234567", Set.of(roles));
    }

    private User existing(Role... roles) {
        User u = new User();
        u.setId(1L);
        u.setUsername("jdoe");
        u.setRoles(new HashSet<>(Set.of(roles)));
        u.setActive(true);
        when(users.findById(1L)).thenReturn(Optional.of(u));
        return u;
    }

    @Test
    void createHashesPasswordAndCreatesActiveUser() {
        actingAs(Role.STAFF);

        User created = service.create("jdoe", "secret1", data(Role.TEACHER));

        assertThat(created.isActive()).isTrue();
        assertThat(created.getPassword()).isNotEqualTo("secret1");
        assertThat(encoder.matches("secret1", created.getPassword())).isTrue();
        assertThat(created.getRoles()).containsExactly(Role.TEACHER);
    }

    @Test
    void createWithStudentAndTeacherRolesCreatesActiveAssociates() {
        actingAs(Role.ADMIN);

        service.create("jdoe", "secret1", data(Role.STUDENT, Role.TEACHER));

        ArgumentCaptor<Student> student = ArgumentCaptor.forClass(Student.class);
        ArgumentCaptor<Teacher> teacher = ArgumentCaptor.forClass(Teacher.class);
        verify(students).save(student.capture());
        verify(teachers).save(teacher.capture());
        assertThat(student.getValue().getStatus()).isEqualTo(PersonStatus.ACTIVE);
        assertThat(teacher.getValue().getStatus()).isEqualTo(PersonStatus.ACTIVE);
    }

    @Test
    void staffCannotCreateAdminOrStaffUsers() {
        actingAs(Role.STAFF);

        assertThatThrownBy(() -> service.create("jdoe", "secret1", data(Role.STAFF)))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.create("jdoe", "secret1", data(Role.ADMIN)))
                .isInstanceOf(AccessDeniedException.class);
        verify(users, never()).save(any());
    }

    @Test
    void adminCanCreateStaffUsers() {
        actingAs(Role.ADMIN);

        assertThat(service.create("jdoe", "secret1", data(Role.STAFF)).getRoles()).containsExactly(Role.STAFF);
    }

    @Test
    void createRejectsDuplicateUsernameDniOrEmail() {
        actingAs(Role.ADMIN);
        when(users.existsByDni("12345678")).thenReturn(true);

        assertThatThrownBy(() -> service.create("jdoe", "secret1", data(Role.STUDENT)))
                .isInstanceOf(ConflictException.class);
        verify(users, never()).save(any());
    }

    @Test
    void createRejectsInvalidFields() {
        actingAs(Role.ADMIN);

        assertThatThrownBy(() -> service.create("", "secret1", data(Role.STUDENT)))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> service.create("jdoe", "", data(Role.STUDENT)))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> service.create("jdoe", "secret1",
                new UserData("John", "Doe", "123", "jdoe@itec.edu", null, Set.of(Role.STUDENT))))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> service.create("jdoe", "secret1",
                new UserData("John", "Doe", "12345678", "not-an-email", null, Set.of(Role.STUDENT))))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> service.create("jdoe", "secret1",
                new UserData("John", "Doe", "12345678", "jdoe@itec.edu", "12", Set.of(Role.STUDENT))))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> service.create("jdoe", "secret1",
                new UserData("John", "Doe", "12345678", "jdoe@itec.edu", null, Set.of())))
                .isInstanceOf(BusinessRuleException.class);
        verify(users, never()).save(any());
    }

    @Test
    void modifyUpdatesDataAndCreatesMissingAssociate() {
        actingAs(Role.STAFF);
        User u = existing(Role.TEACHER);

        service.modify(1L, data(Role.TEACHER, Role.STUDENT));

        assertThat(u.getEmail()).isEqualTo("jdoe@itec.edu");
        assertThat(u.getRoles()).containsExactlyInAnyOrder(Role.TEACHER, Role.STUDENT);
        verify(students).save(any(Student.class));
        verify(teachers).save(any(Teacher.class));
    }

    @Test
    void modifyRejectsDuplicateOfAnotherUser() {
        actingAs(Role.ADMIN);
        existing(Role.STUDENT);
        when(users.existsByEmailAndIdNot("jdoe@itec.edu", 1L)).thenReturn(true);

        assertThatThrownBy(() -> service.modify(1L, data(Role.STUDENT))).isInstanceOf(ConflictException.class);
        verify(users, never()).save(any());
    }

    @Test
    void staffCannotModifyAdminOrStaffUser() {
        actingAs(Role.STAFF);
        existing(Role.STAFF);

        assertThatThrownBy(() -> service.modify(1L, data(Role.TEACHER))).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void changeStatusDeactivatesUser() {
        actingAs(Role.STAFF);
        User u = existing(Role.STUDENT);

        service.changeStatus(1L, false);

        assertThat(u.isActive()).isFalse();
        verify(users).save(u);
    }

    @Test
    void staffCannotChangeStatusOfAdminUser() {
        actingAs(Role.STAFF);
        existing(Role.ADMIN);

        assertThatThrownBy(() -> service.changeStatus(1L, false)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void resetPasswordStoresHash() {
        actingAs(Role.ADMIN);
        User u = existing(Role.STAFF);

        service.resetPassword(1L, "newSecret");

        assertThat(encoder.matches("newSecret", u.getPassword())).isTrue();
        verify(users).save(u);
    }

    @Test
    void staffCannotResetPasswordOfStaffUser() {
        actingAs(Role.STAFF);
        existing(Role.STAFF);

        assertThatThrownBy(() -> service.resetPassword(1L, "newSecret")).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void unknownUserThrowsNotFound() {
        actingAs(Role.ADMIN);
        when(users.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(7L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.changeStatus(7L, true)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.resetPassword(7L, "x12345")).isInstanceOf(NotFoundException.class);
    }

    @Test
    void listFiltersByRole() {
        actingAs(Role.STAFF);
        User teacher = new User();
        teacher.setRoles(Set.of(Role.TEACHER));
        User student = new User();
        student.setRoles(Set.of(Role.STUDENT));
        when(users.findAll()).thenReturn(List.of(teacher, student));

        assertThat(service.list(Role.TEACHER)).containsExactly(teacher);
        assertThat(service.list(null)).containsExactly(teacher, student);
    }

    @Test
    void teacherCannotManageUsers() {
        actingAs(Role.TEACHER);

        assertThatThrownBy(() -> service.list(null)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.create("jdoe", "secret1", data(Role.STUDENT)))
                .isInstanceOf(AccessDeniedException.class);
        verify(users, never()).findAll();
        verify(users, never()).save(any());
    }
}
