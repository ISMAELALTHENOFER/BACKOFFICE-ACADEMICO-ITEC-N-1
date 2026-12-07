package itec.backoffice.service.impl;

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
import itec.backoffice.repository.ClassScheduleRepository;
import itec.backoffice.repository.CommissionRepository;
import itec.backoffice.repository.SemesterRepository;
import itec.backoffice.repository.SubjectRepository;
import itec.backoffice.repository.TeacherRepository;
import itec.backoffice.repository.TimeSlotRepository;
import itec.backoffice.security.Authorizer;
import itec.backoffice.security.CurrentUser;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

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

    private CommissionRepository commissions;
    private SubjectRepository subjects;
    private SemesterRepository semesters;
    private TeacherRepository teachers;
    private TimeSlotRepository slots;
    private ClassScheduleRepository schedules;
    private CurrentUser currentUser;
    private CommissionServiceImpl service;

    @BeforeEach
    void setUp() {
        commissions = mock(CommissionRepository.class);
        schedules = mock(ClassScheduleRepository.class);
        subjects = mock(SubjectRepository.class);
        semesters = mock(SemesterRepository.class);
        teachers = mock(TeacherRepository.class);
        slots = mock(TimeSlotRepository.class);
        currentUser = mock(CurrentUser.class);
        service = new CommissionServiceImpl(commissions, schedules, subjects, semesters, teachers, slots,
                currentUser, new Authorizer(currentUser));
        when(commissions.save(any())).then(returnsFirstArg());
        when(schedules.save(any())).then(returnsFirstArg());
        when(semesters.findById(1L)).thenReturn(Optional.of(new Semester()));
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

    private User user(long id, Role role) {
        User u = new User();
        u.setId(id);
        u.setRoles(Set.of(role));
        when(currentUser.get()).thenReturn(u);
        return u;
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
                .hasMessage("La materia está inactiva");
        verify(commissions, never()).save(any());
    }

    @Test
    void createRejectsInactiveTeacher() {
        subject(SubjectStatus.ACTIVE);
        teacher(PersonStatus.INACTIVE);

        assertThatThrownBy(() -> service.create(1L, 1L, 1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("El profesor está inactivo");
    }

    @Test
    void createRejectsUnknownSemester() {
        subject(SubjectStatus.ACTIVE);
        teacher(PersonStatus.ACTIVE);
        when(semesters.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(1L, 1L, 1L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Cuatrimestre no encontrado");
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
                .hasMessage("El profesor está inactivo");
    }

    @Test
    void assignTeacherRejectsInactiveSubject() {
        commission(SubjectStatus.INACTIVE);
        teacher(PersonStatus.ACTIVE);

        assertThatThrownBy(() -> service.assignTeacher(5L, 1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("La materia está inactiva");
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
                .hasMessage("Módulo horario no encontrado");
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

    private Commission commissionTaughtBy(long teacherUserId) {
        Commission c = commission(SubjectStatus.ACTIVE);
        User teacherUser = new User();
        teacherUser.setId(teacherUserId);
        Teacher t = new Teacher();
        t.setUser(teacherUser);
        c.setTeacher(t);
        return c;
    }

    private ClassSchedule schedule(DayOfWeek day) {
        ClassSchedule s = new ClassSchedule();
        s.setDayOfWeek(day);
        return s;
    }

    @Test
    void schedulesReturnsCommissionSchedulesOrderedByDay() {
        commissionTaughtBy(7L);
        user(7L, Role.TEACHER);
        ClassSchedule wednesday = schedule(DayOfWeek.WEDNESDAY);
        ClassSchedule monday = schedule(DayOfWeek.MONDAY);
        when(schedules.findByCommissionId(5L)).thenReturn(List.of(wednesday, monday));

        assertThat(service.schedules(5L)).containsExactly(monday, wednesday);
    }

    @Test
    void schedulesRejectsTeacherOfAnotherCommission() {
        commissionTaughtBy(7L);
        user(8L, Role.TEACHER);

        assertThatThrownBy(() -> service.schedules(5L)).isInstanceOf(AccessDeniedException.class);
        verify(schedules, never()).findByCommissionId(any());
    }

    @Test
    void schedulesRejectsUnknownCommission() {
        user(1L, Role.STAFF);
        when(commissions.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.schedules(5L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Comisión no encontrada");
    }
}
