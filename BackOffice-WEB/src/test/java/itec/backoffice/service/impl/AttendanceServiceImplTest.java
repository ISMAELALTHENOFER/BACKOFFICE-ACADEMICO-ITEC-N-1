package itec.backoffice.service.impl;

import itec.backoffice.model.Attendance;
import itec.backoffice.model.AttendanceStatus;
import itec.backoffice.model.ClassSchedule;
import itec.backoffice.model.Commission;
import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Enrollment;
import itec.backoffice.model.User;
import itec.backoffice.repository.AttendanceRepository;
import itec.backoffice.repository.ClassScheduleRepository;
import itec.backoffice.repository.CommissionRepository;
import itec.backoffice.repository.EnrollmentRepository;
import itec.backoffice.rule.CourseStatusCalculator;
import itec.backoffice.rule.RegularityCalculator;
import itec.backoffice.security.Authorizer;
import itec.backoffice.security.CurrentUser;
import itec.backoffice.service.AttendanceService;
import itec.backoffice.service.AttendanceService.Mark;
import itec.backoffice.service.AuditService;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AttendanceServiceImplTest {

    // 2026-03-02 is a Monday
    private static final LocalDate MONDAY = LocalDate.of(2026, 3, 2);

    private AttendanceRepository attendances;
    private CommissionRepository commissions;
    private Authorizer authorizer;
    private AuditService audit;
    private AttendanceServiceImpl service;
    private Commission commission;
    private ClassSchedule schedule;
    private Enrollment enrollment;
    private final List<Attendance> stored = new ArrayList<>();

    @BeforeEach
    void setUp() {
        attendances = mock(AttendanceRepository.class);
        EnrollmentRepository enrollments = mock(EnrollmentRepository.class);
        ClassScheduleRepository schedules = mock(ClassScheduleRepository.class);
        commissions = mock(CommissionRepository.class);
        authorizer = mock(Authorizer.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        audit = mock(AuditService.class);
        service = new AttendanceServiceImpl(attendances, enrollments, schedules, commissions, authorizer, currentUser,
                audit, new RegularityCalculator(), new CourseStatusCalculator());

        commission = new Commission();
        commission.setId(1L);
        schedule = new ClassSchedule();
        schedule.setId(5L);
        schedule.setCommission(commission);
        schedule.setDayOfWeek(DayOfWeek.MONDAY);
        enrollment = new Enrollment();
        enrollment.setId(7L);
        enrollment.setCommission(commission);
        enrollment.setStatus(CourseStatus.IN_PROGRESS);

        when(currentUser.get()).thenReturn(new User());
        when(schedules.findById(5L)).thenReturn(Optional.of(schedule));
        when(commissions.findById(1L)).thenReturn(Optional.of(commission));
        when(enrollments.findById(7L)).thenReturn(Optional.of(enrollment));
        when(enrollments.findByCommissionId(1L)).thenReturn(List.of(enrollment));
        when(attendances.findByEnrollmentCommissionId(1L)).thenReturn(stored);
        when(attendances.save(any())).thenAnswer(inv -> {
            Attendance a = inv.getArgument(0);
            if (!stored.contains(a)) stored.add(a);
            return a;
        });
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
        doThrow(new AccessDeniedException("no")).when(authorizer).requireCommissionTeacher(commission);

        assertThatThrownBy(() -> service.register(5L, MONDAY, List.of(new Mark(7L, AttendanceStatus.PRESENT))))
                .isInstanceOf(AccessDeniedException.class);
        verify(attendances, never()).save(any());
    }

    @Test
    void registerOnClosedCommissionIsRejected() {
        commission.setAttendanceClosed(true);

        assertThatThrownBy(() -> service.register(5L, MONDAY, List.of(new Mark(7L, AttendanceStatus.PRESENT))))
                .isInstanceOf(ConflictException.class);
        verify(attendances, never()).save(any());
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
        enrollment.setAverage(new java.math.BigDecimal("8.50"));

        service.close(1L);

        assertThat(enrollment.getStatus()).isEqualTo(CourseStatus.PROMOTED);
    }

    @Test
    void closeMakesRegularWithFullAttendanceAndAverageSix() {
        storedMark(MONDAY, AttendanceStatus.PRESENT);
        enrollment.setAverage(new java.math.BigDecimal("6.50"));

        service.close(1L);

        assertThat(enrollment.getStatus()).isEqualTo(CourseStatus.REGULAR);
    }

    @Test
    void reopenRestoresStatusesSetByClose() {
        commission.setAttendanceClosed(true);
        enrollment.setStatus(CourseStatus.REGULAR);

        service.reopen(1L, "Teacher mistake");

        assertThat(enrollment.getStatus()).isEqualTo(CourseStatus.IN_PROGRESS);
    }

    @Test
    void closeWithoutRecordsIsRejected() {
        assertThatThrownBy(() -> service.close(1L)).isInstanceOf(BusinessRuleException.class).hasMessage("Sin registros");
    }

    @Test
    void reopenRequiresReason() {
        commission.setAttendanceClosed(true);

        assertThatThrownBy(() -> service.reopen(1L, "")).isInstanceOf(BusinessRuleException.class);
        verify(audit, never()).record(anyString(), anyString(), any(), any(), any(), any());
    }

    @Test
    void reopenRestoresRetakeAndAuditsReason() {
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
