package itec.backoffice.service.impl;

import itec.backoffice.dao.AttendanceJpaController;
import itec.backoffice.dao.ClassScheduleJpaController;
import itec.backoffice.dao.CommissionJpaController;
import itec.backoffice.dao.EnrollmentJpaController;
import itec.backoffice.model.Attendance;
import itec.backoffice.model.AttendanceStatus;
import itec.backoffice.model.ClassSchedule;
import itec.backoffice.model.Commission;
import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Enrollment;
import itec.backoffice.model.Role;
import itec.backoffice.model.Teacher;
import itec.backoffice.model.User;
import itec.backoffice.security.Session;
import itec.backoffice.service.AccessDeniedException;
import itec.backoffice.service.AttendanceService;
import itec.backoffice.service.AttendanceService.Mark;
import itec.backoffice.service.AuditService;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AttendanceServiceImplTest {

    // 2026-03-02 is a Monday
    private static final LocalDate MONDAY = LocalDate.of(2026, 3, 2);
    private static final long TEACHER_USER_ID = 99L;

    private AttendanceJpaController attendances;
    private AuditService audit;
    private AttendanceServiceImpl service;
    private Commission commission;
    private ClassSchedule schedule;
    private Enrollment enrollment;
    private final List<Attendance> stored = new ArrayList<>();

    private static User user(long id, Role role) {
        User u = new User();
        u.setId(id);
        u.setRoles(Set.of(role));
        return u;
    }

    @BeforeEach
    void setUp() {
        Session.start(user(TEACHER_USER_ID, Role.TEACHER));
        attendances = mock(AttendanceJpaController.class);
        EnrollmentJpaController enrollments = mock(EnrollmentJpaController.class);
        ClassScheduleJpaController schedules = mock(ClassScheduleJpaController.class);
        CommissionJpaController commissions = mock(CommissionJpaController.class);
        audit = mock(AuditService.class);
        service = new AttendanceServiceImpl(attendances, enrollments, schedules, commissions, audit);

        Teacher teacher = new Teacher();
        teacher.setUser(user(TEACHER_USER_ID, Role.TEACHER));
        commission = new Commission();
        commission.setId(1L);
        commission.setTeacher(teacher);
        schedule = new ClassSchedule();
        schedule.setId(5L);
        schedule.setCommission(commission);
        schedule.setDayOfWeek(DayOfWeek.MONDAY);
        enrollment = new Enrollment();
        enrollment.setId(7L);
        enrollment.setCommission(commission);
        enrollment.setStatus(CourseStatus.IN_PROGRESS);

        when(schedules.findById(5L)).thenReturn(Optional.of(schedule));
        when(commissions.findById(1L)).thenReturn(Optional.of(commission));
        when(enrollments.findById(7L)).thenReturn(Optional.of(enrollment));
        when(enrollments.findByCommissionId(1L)).thenReturn(List.of(enrollment));
        when(enrollments.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(attendances.findByEnrollmentCommissionId(1L)).thenReturn(stored);
        when(attendances.save(any())).thenAnswer(inv -> keep(inv.getArgument(0)));
        when(attendances.saveAll(anyList())).thenAnswer(inv -> {
            List<Attendance> batch = inv.getArgument(0);
            batch.forEach(this::keep);
            return batch;
        });
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    private Attendance keep(Attendance a) {
        if (!stored.contains(a)) stored.add(a);
        return a;
    }

    private Attendance storedMark(LocalDate date, AttendanceStatus status) {
        Attendance a = new Attendance();
        a.setId((long) stored.size() + 1);
        a.setEnrollment(enrollment);
        a.setSchedule(schedule);
        a.setDate(date);
        a.setStatus(status);
        stored.add(a);
        return a;
    }

    @Test
    void registerStoresMarkAuditsAndUpdatesPercentage() {
        storedMark(MONDAY.minusWeeks(1), AttendanceStatus.ABSENT);

        service.register(5L, MONDAY, List.of(new Mark(7L, AttendanceStatus.PRESENT)));

        assertThat(stored).hasSize(2);
        assertThat(enrollment.getAttendancePercentage()).isEqualByComparingTo("50.00");
        verify(audit).record("ATTENDANCE_ENTRY", "attendance", null, null, "PRESENT", null);
    }

    @Test
    void registerUpdatesExistingMarkAuditingOldValue() {
        Attendance existing = storedMark(MONDAY, AttendanceStatus.ABSENT);
        when(attendances.findByEnrollmentIdAndScheduleIdAndDate(7L, 5L, MONDAY)).thenReturn(Optional.of(existing));

        service.register(5L, MONDAY, List.of(new Mark(7L, AttendanceStatus.PRESENT)));

        assertThat(existing.getStatus()).isEqualTo(AttendanceStatus.PRESENT);
        assertThat(enrollment.getAttendancePercentage()).isEqualByComparingTo("100.00");
        verify(audit).record("ATTENDANCE_ENTRY", "attendance", existing.getId(), "ABSENT", "PRESENT", null);
    }

    @Test
    void otherTeacherIsDenied() {
        Session.start(user(98L, Role.TEACHER));

        assertThatThrownBy(() -> service.register(5L, MONDAY, List.of(new Mark(7L, AttendanceStatus.PRESENT))))
                .isInstanceOf(AccessDeniedException.class);
        verify(attendances, never()).saveAll(anyList());
    }

    @Test
    void staffCannotRegisterOrClose() {
        Session.start(user(TEACHER_USER_ID, Role.STAFF));

        assertThatThrownBy(() -> service.register(5L, MONDAY, List.of(new Mark(7L, AttendanceStatus.PRESENT))))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.close(1L)).isInstanceOf(AccessDeniedException.class);
        verify(attendances, never()).saveAll(anyList());
    }

    @Test
    void teacherCannotReopen() {
        commission.setAttendanceClosed(true);

        assertThatThrownBy(() -> service.reopen(1L, "reason")).isInstanceOf(AccessDeniedException.class);
        assertThat(commission.isAttendanceClosed()).isTrue();
    }

    @Test
    void registerOnClosedCommissionIsRejected() {
        commission.setAttendanceClosed(true);

        assertThatThrownBy(() -> service.register(5L, MONDAY, List.of(new Mark(7L, AttendanceStatus.PRESENT))))
                .isInstanceOf(ConflictException.class);
        verify(attendances, never()).saveAll(anyList());
    }

    @Test
    void registerOnWrongWeekdayIsRejected() {
        assertThatThrownBy(() -> service.register(5L, MONDAY.plusDays(1), List.of(new Mark(7L, AttendanceStatus.PRESENT))))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void justifyRequiresReason() {
        assertThatThrownBy(() -> service.justify(1L, "  ", null)).isInstanceOf(BusinessRuleException.class);
        verify(attendances, never()).save(any());
    }

    @Test
    void justifyMarksJustifiedAuditsAndCountsAsPresent() {
        Attendance absent = storedMark(MONDAY, AttendanceStatus.ABSENT);
        when(attendances.findById(absent.getId())).thenReturn(Optional.of(absent));

        service.justify(absent.getId(), "Medical", "cert.pdf");

        assertThat(absent.getStatus()).isEqualTo(AttendanceStatus.JUSTIFIED);
        assertThat(absent.getReason()).isEqualTo("Medical");
        assertThat(absent.getCertificate()).isEqualTo("cert.pdf");
        assertThat(enrollment.getAttendancePercentage()).isEqualByComparingTo("100.00");
        verify(audit).record("ATTENDANCE_JUSTIFICATION", "attendance", absent.getId(), "ABSENT", "JUSTIFIED", "Medical");
    }

    @Test
    void justifyOnClosedCommissionIsRejected() {
        Attendance absent = storedMark(MONDAY, AttendanceStatus.ABSENT);
        when(attendances.findById(absent.getId())).thenReturn(Optional.of(absent));
        commission.setAttendanceClosed(true);

        assertThatThrownBy(() -> service.justify(absent.getId(), "Medical", null)).isInstanceOf(ConflictException.class);
    }

    @Test
    void closeTurnsIrregularEnrollmentsIntoRetakeAndAudits() {
        storedMark(MONDAY, AttendanceStatus.PRESENT);
        storedMark(MONDAY.plusWeeks(1), AttendanceStatus.ABSENT);

        service.close(1L);

        assertThat(enrollment.getStatus()).isEqualTo(CourseStatus.RETAKE);
        assertThat(commission.isAttendanceClosed()).isTrue();
        assertThat(commission.getAttendanceClosedAt()).isNotNull();
        verify(audit).record("ATTENDANCE_CLOSE", "commission", 1L, "OPEN", "CLOSED", null);
    }

    @Test
    void closePromotesWithFullAttendanceAndAverageEight() {
        storedMark(MONDAY, AttendanceStatus.PRESENT);
        enrollment.setAverage(new BigDecimal("8.50"));

        service.close(1L);

        assertThat(enrollment.getStatus()).isEqualTo(CourseStatus.PROMOTED);
    }

    @Test
    void closeMakesRegularWithFullAttendanceAndAverageSix() {
        storedMark(MONDAY, AttendanceStatus.PRESENT);
        enrollment.setAverage(new BigDecimal("6.50"));

        service.close(1L);

        assertThat(enrollment.getStatus()).isEqualTo(CourseStatus.REGULAR);
    }

    @Test
    void closeAtExactlySeventyPercentIsRegular() {
        for (int week = 0; week < 10; week++) {
            storedMark(MONDAY.plusWeeks(week), week < 7 ? AttendanceStatus.PRESENT : AttendanceStatus.ABSENT);
        }
        enrollment.setAverage(new BigDecimal("6.50"));

        service.close(1L);

        assertThat(enrollment.getAttendancePercentage()).isEqualByComparingTo("70.00");
        assertThat(enrollment.getStatus()).isEqualTo(CourseStatus.REGULAR);
    }

    @Test
    void reopenRestoresStatusesSetByClose() {
        Session.start(user(1L, Role.STAFF));
        commission.setAttendanceClosed(true);
        enrollment.setStatus(CourseStatus.REGULAR);

        service.reopen(1L, "Teacher mistake");

        assertThat(enrollment.getStatus()).isEqualTo(CourseStatus.IN_PROGRESS);
    }

    @Test
    void closeWithoutRecordsIsRejected() {
        assertThatThrownBy(() -> service.close(1L)).isInstanceOf(BusinessRuleException.class).hasMessage("No records");
    }

    @Test
    void reopenRequiresReason() {
        Session.start(user(1L, Role.ADMIN));
        commission.setAttendanceClosed(true);

        assertThatThrownBy(() -> service.reopen(1L, "")).isInstanceOf(BusinessRuleException.class);
        verify(audit, never()).record(anyString(), anyString(), any(), any(), any(), any());
    }

    @Test
    void reopenRestoresRetakeAndAuditsReason() {
        Session.start(user(1L, Role.STAFF));
        commission.setAttendanceClosed(true);
        enrollment.setStatus(CourseStatus.RETAKE);

        service.reopen(1L, "Teacher mistake");

        assertThat(commission.isAttendanceClosed()).isFalse();
        assertThat(commission.getAttendanceClosedAt()).isNull();
        assertThat(enrollment.getStatus()).isEqualTo(CourseStatus.IN_PROGRESS);
        verify(audit).record("ATTENDANCE_REOPEN", "commission", 1L, "CLOSED", "OPEN", "Teacher mistake");
    }

    @Test
    void reopenOfOpenAttendanceIsRejected() {
        Session.start(user(1L, Role.STAFF));

        assertThatThrownBy(() -> service.reopen(1L, "reason")).isInstanceOf(ConflictException.class);
    }

    @Test
    void historyCountsMarksAndCondition() {
        storedMark(MONDAY, AttendanceStatus.PRESENT);
        storedMark(MONDAY.plusWeeks(1), AttendanceStatus.JUSTIFIED);
        storedMark(MONDAY.plusWeeks(2), AttendanceStatus.ABSENT);

        AttendanceService.AttendanceHistory h = service.history(7L);

        assertThat(h.present()).isEqualTo(1);
        assertThat(h.justified()).isEqualTo(1);
        assertThat(h.absent()).isEqualTo(1);
        assertThat(h.percentage()).isEqualByComparingTo("66.67");
        assertThat(h.condition()).isEqualTo("NOT_REGULAR");
    }

    @Test
    void historyWithoutAttendanceReportsNoRecords() {
        AttendanceService.AttendanceHistory h = service.history(7L);

        assertThat(h.classesHeld()).isZero();
        assertThat(h.percentage()).isNull();
        assertThat(h.condition()).isEqualTo("NO_RECORDS");
    }
}
