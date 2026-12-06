package itec.backoffice.service.impl;

import itec.backoffice.dao.ClassScheduleJpaController;
import itec.backoffice.dao.CommissionJpaController;
import itec.backoffice.dao.SemesterJpaController;
import itec.backoffice.dao.SubjectJpaController;
import itec.backoffice.dao.TeacherJpaController;
import itec.backoffice.dao.TimeSlotJpaController;
import itec.backoffice.model.ClassSchedule;
import itec.backoffice.model.Commission;
import itec.backoffice.model.PersonStatus;
import itec.backoffice.model.Role;
import itec.backoffice.model.Semester;
import itec.backoffice.model.Subject;
import itec.backoffice.model.SubjectStatus;
import itec.backoffice.model.Teacher;
import itec.backoffice.model.TimeSlot;
import itec.backoffice.model.User;
import itec.backoffice.security.Session;
import itec.backoffice.service.AccessDeniedException;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.NotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CommissionServiceImplTest {

    private CommissionJpaController commissions;
    private SubjectJpaController subjects;
    private SemesterJpaController semesters;
    private TeacherJpaController teachers;
    private TimeSlotJpaController slots;
    private CommissionServiceImpl service;

    @BeforeEach
    void setUp() {
        commissions = mock(CommissionJpaController.class);
        ClassScheduleJpaController schedules = mock(ClassScheduleJpaController.class);
        subjects = mock(SubjectJpaController.class);
        semesters = mock(SemesterJpaController.class);
        teachers = mock(TeacherJpaController.class);
        slots = mock(TimeSlotJpaController.class);
        service = new CommissionServiceImpl(commissions, schedules, subjects, semesters, teachers, slots);
        when(commissions.save(any())).then(returnsFirstArg());
        when(schedules.save(any())).then(returnsFirstArg());
        when(semesters.findById(1L)).thenReturn(Optional.of(new Semester()));
        user(1L, Role.STAFF);
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    private void subject(SubjectStatus status) {
        Subject s = new Subject();
        s.setStatus(status);
        when(subjects.findById(1L)).thenReturn(Optional.of(s));
    }

    private Teacher teacher(PersonStatus status) {
        Teacher t = new Teacher();
        t.setStatus(status);
        when(teachers.findById(1L)).thenReturn(Optional.of(t));
        return t;
    }

    private Commission commission(SubjectStatus subjectStatus) {
        Commission c = new Commission();
        Subject s = new Subject();
        s.setStatus(subjectStatus);
        c.setSubject(s);
        when(commissions.findById(5L)).thenReturn(Optional.of(c));
        return c;
    }

    private static User user(long id, Role role) {
        User u = new User();
        u.setId(id);
        u.setRoles(Set.of(role));
        Session.start(u);
        return u;
    }

    @Test
    void createRejectsTeacherRole() {
        user(7L, Role.TEACHER);

        assertThatThrownBy(() -> service.create(1L, 1L, 1L)).isInstanceOf(AccessDeniedException.class);
        verify(commissions, never()).save(any());
    }

    @Test
    void listRejectsStudent() {
        user(7L, Role.STUDENT);

        assertThatThrownBy(() -> service.list(null, null)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void createSavesCommissionWithAttendanceOpen() {
        subject(SubjectStatus.ACTIVE);
        Teacher t = teacher(PersonStatus.ACTIVE);

        Commission c = service.create(1L, 1L, 1L);

        assertThat(c.getTeacher()).isSameAs(t);
        assertThat(c.isAttendanceClosed()).isFalse();
        verify(commissions).save(c);
    }

    @Test
    void createRejectsInactiveSubject() {
        subject(SubjectStatus.INACTIVE);
        teacher(PersonStatus.ACTIVE);

        assertThatThrownBy(() -> service.create(1L, 1L, 1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("The subject is inactive");
        verify(commissions, never()).save(any());
    }

    @Test
    void createRejectsInactiveTeacher() {
        subject(SubjectStatus.ACTIVE);
        teacher(PersonStatus.INACTIVE);

        assertThatThrownBy(() -> service.create(1L, 1L, 1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("The teacher is inactive");
    }

    @Test
    void createRejectsUnknownSemester() {
        subject(SubjectStatus.ACTIVE);
        teacher(PersonStatus.ACTIVE);
        when(semesters.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(1L, 1L, 1L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Semester not found");
    }

    @Test
    void assignTeacherReplacesTeacher() {
        Commission c = commission(SubjectStatus.ACTIVE);
        Teacher t = teacher(PersonStatus.ACTIVE);

        service.assignTeacher(5L, 1L);

        assertThat(c.getTeacher()).isSameAs(t);
        verify(commissions).save(c);
    }

    @Test
    void assignTeacherRejectsInactiveTeacher() {
        commission(SubjectStatus.ACTIVE);
        teacher(PersonStatus.INACTIVE);

        assertThatThrownBy(() -> service.assignTeacher(5L, 1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("The teacher is inactive");
    }

    @Test
    void assignTeacherRejectsInactiveSubject() {
        commission(SubjectStatus.INACTIVE);
        teacher(PersonStatus.ACTIVE);

        assertThatThrownBy(() -> service.assignTeacher(5L, 1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("The subject is inactive");
    }

    @Test
    void addScheduleSavesWeekdayWithSlots() {
        Commission c = commission(SubjectStatus.ACTIVE);
        TimeSlot slot = new TimeSlot();
        when(slots.findAllById(List.of(1L))).thenReturn(List.of(slot));

        ClassSchedule schedule = service.addSchedule(5L, DayOfWeek.MONDAY, List.of(1L));

        assertThat(schedule.getCommission()).isSameAs(c);
        assertThat(schedule.getDayOfWeek()).isEqualTo(DayOfWeek.MONDAY);
        assertThat(schedule.getTimeSlots()).containsExactly(slot);
    }

    @Test
    void addScheduleRejectsWeekend() {
        assertThatThrownBy(() -> service.addSchedule(5L, DayOfWeek.SATURDAY, List.of(1L)))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void addScheduleRejectsMissingTimeSlots() {
        assertThatThrownBy(() -> service.addSchedule(5L, DayOfWeek.MONDAY, List.of()))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void addScheduleRejectsUnknownTimeSlot() {
        commission(SubjectStatus.ACTIVE);
        when(slots.findAllById(List.of(1L, 2L))).thenReturn(List.of(new TimeSlot()));

        assertThatThrownBy(() -> service.addSchedule(5L, DayOfWeek.MONDAY, List.of(1L, 2L)))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Time slot not found");
    }

    @Test
    void listForTeacherOnlyReturnsOwnCommissions() {
        user(7L, Role.TEACHER);

        service.list(null, 1L);

        verify(commissions).search(null, 1L, 7L);
    }

    @Test
    void listForStaffReturnsAllCommissions() {
        user(7L, Role.STAFF);

        service.list(2L, null);

        verify(commissions).search(2L, null, null);
    }

    @Test
    void getRejectsTeacherOfAnotherCommission() {
        Commission c = commission(SubjectStatus.ACTIVE);
        User owner = new User();
        owner.setId(1L);
        Teacher t = new Teacher();
        t.setUser(owner);
        c.setTeacher(t);
        user(7L, Role.TEACHER);

        assertThatThrownBy(() -> service.get(5L)).isInstanceOf(AccessDeniedException.class);
    }
}
