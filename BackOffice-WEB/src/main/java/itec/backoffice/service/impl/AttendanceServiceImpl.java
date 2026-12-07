package itec.backoffice.service.impl;

import itec.backoffice.model.Attendance;
import itec.backoffice.model.AttendanceStatus;
import itec.backoffice.model.ClassSchedule;
import itec.backoffice.model.Commission;
import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Enrollment;
import itec.backoffice.repository.AttendanceRepository;
import itec.backoffice.repository.ClassScheduleRepository;
import itec.backoffice.repository.CommissionRepository;
import itec.backoffice.repository.EnrollmentRepository;
import itec.backoffice.rule.CourseStatusCalculator;
import itec.backoffice.rule.RegularityCalculator;
import itec.backoffice.security.Authorizer;
import itec.backoffice.security.CurrentUser;
import itec.backoffice.service.AttendanceService;
import itec.backoffice.service.AuditService;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AttendanceServiceImpl implements AttendanceService {

    private static final java.util.Set<CourseStatus> CLOSE_STATUSES =
            java.util.Set.of(CourseStatus.RETAKE, CourseStatus.REGULAR, CourseStatus.PROMOTED);

    private final AttendanceRepository attendanceRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final ClassScheduleRepository classScheduleRepository;
    private final CommissionRepository commissionRepository;
    private final Authorizer authorizer;
    private final CurrentUser currentUser;
    private final AuditService auditService;
    private final RegularityCalculator regularityCalculator;
    private final CourseStatusCalculator courseStatusCalculator;

    public AttendanceServiceImpl(AttendanceRepository attendanceRepository, EnrollmentRepository enrollmentRepository,
                                 ClassScheduleRepository classScheduleRepository,
                                 CommissionRepository commissionRepository, Authorizer authorizer,
                                 CurrentUser currentUser, AuditService auditService,
                                 RegularityCalculator regularityCalculator,
                                 CourseStatusCalculator courseStatusCalculator) {
        this.attendanceRepository = attendanceRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.classScheduleRepository = classScheduleRepository;
        this.commissionRepository = commissionRepository;
        this.authorizer = authorizer;
        this.currentUser = currentUser;
        this.auditService = auditService;
        this.regularityCalculator = regularityCalculator;
        this.courseStatusCalculator = courseStatusCalculator;
    }

    @Override
    @Transactional
    public List<Attendance> register(Long scheduleId, LocalDate date, List<Mark> marks) {
        ClassSchedule schedule = classScheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new NotFoundException("Horario de cursada no encontrado"));
        Commission commission = schedule.getCommission();
        authorizer.requireCommissionTeacher(commission);
        requireOpen(commission);
        if (date == null || date.getDayOfWeek() != schedule.getDayOfWeek()) {
            throw new BusinessRuleException("La fecha no coincide con el día de la semana del horario");
        }
        if (marks == null || marks.isEmpty()) {
            throw new BusinessRuleException("Debe registrar al menos una asistencia");
        }

        List<Attendance> saved = new ArrayList<>();
        for (Mark mark : marks) {
            if (mark.status() != AttendanceStatus.PRESENT && mark.status() != AttendanceStatus.ABSENT) {
                throw new BusinessRuleException("El estado de asistencia debe ser PRESENT o ABSENT");
            }
            Enrollment enrollment = enrollmentRepository.findById(mark.enrollmentId())
                    .orElseThrow(() -> new NotFoundException("Inscripción no encontrada"));
            if (!enrollment.getCommission().getId().equals(commission.getId())) {
                throw new BusinessRuleException("El alumno no está inscripto en esta comisión");
            }
            Attendance attendance = attendanceRepository
                    .findByEnrollmentIdAndScheduleIdAndDate(enrollment.getId(), scheduleId, date)
                    .orElseGet(Attendance::new);
            String oldValue = attendance.getStatus() == null ? null : attendance.getStatus().name();
            attendance.setEnrollment(enrollment);
            attendance.setSchedule(schedule);
            attendance.setDate(date);
            attendance.setStatus(mark.status());
            attendance.setReason(null);
            attendance.setCertificate(null);
            attendance.setRegisteredBy(currentUser.get());
            Attendance stored = attendanceRepository.save(attendance);
            auditService.record("ATTENDANCE_ENTRY", "attendance", stored.getId(), oldValue, mark.status().name(), null);
            saved.add(stored);
        }
        updatePercentages(commission);
        return saved;
    }

    @Override
    @Transactional
    public Attendance justify(Long attendanceId, String reason, String certificate) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("Debe indicar un motivo para justificar la inasistencia");
        }
        Attendance attendance = attendanceRepository.findById(attendanceId)
                .orElseThrow(() -> new NotFoundException("Asistencia no encontrada"));
        Commission commission = attendance.getEnrollment().getCommission();
        authorizer.requireCommissionTeacherOrStaff(commission);
        requireOpen(commission);
        if (attendance.getStatus() != AttendanceStatus.ABSENT) {
            throw new BusinessRuleException("Solo se pueden justificar inasistencias");
        }
        attendance.setStatus(AttendanceStatus.JUSTIFIED);
        attendance.setReason(reason);
        attendance.setCertificate(certificate);
        Attendance stored = attendanceRepository.save(attendance);
        auditService.record("ATTENDANCE_JUSTIFICATION", "attendance", attendanceId, "ABSENT", "JUSTIFIED", reason);
        updatePercentages(commission);
        return stored;
    }

    @Override
    @Transactional(readOnly = true)
    public AttendanceHistory history(Long enrollmentId) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new NotFoundException("Inscripción no encontrada"));
        authorizer.requireCommissionTeacherOrStaff(enrollment.getCommission());
        List<Attendance> all = attendanceRepository.findByEnrollmentCommissionId(enrollment.getCommission().getId());
        int classesHeld = classesHeld(all);
        List<Attendance> own = all.stream().filter(a -> a.getEnrollment().getId().equals(enrollmentId)).toList();
        BigDecimal percentage = regularityCalculator.percentage(own, classesHeld);
        String condition = classesHeld == 0 ? "NO_RECORDS"
                : regularityCalculator.isRegular(percentage) ? "REGULAR" : "NOT_REGULAR";
        return new AttendanceHistory(enrollment, classesHeld, count(own, AttendanceStatus.PRESENT),
                count(own, AttendanceStatus.ABSENT), count(own, AttendanceStatus.JUSTIFIED), percentage, condition, own);
    }

    @Override
    @Transactional
    public List<Enrollment> close(Long commissionId) {
        Commission commission = findCommission(commissionId);
        authorizer.requireCommissionTeacher(commission);
        requireOpen(commission);
        if (attendanceRepository.findByEnrollmentCommissionId(commissionId).isEmpty()) {
            throw new BusinessRuleException("Sin registros");
        }
        List<Enrollment> enrollments = updatePercentages(commission);
        for (Enrollment e : enrollments) {
            // RN-18/21: closing attendance fixes the course status from attendance and the grade average
            if (e.getStatus() == CourseStatus.IN_PROGRESS) {
                e.setStatus(courseStatusCalculator.courseStatus(e.getAttendancePercentage(), e.getAverage()));
            }
        }
        commission.setAttendanceClosed(true);
        commission.setAttendanceClosedAt(LocalDateTime.now());
        commissionRepository.save(commission);
        auditService.record("ATTENDANCE_CLOSE", "commission", commissionId, "OPEN", "CLOSED", null);
        return enrollments;
    }

    @Override
    @Transactional
    public List<Enrollment> reopen(Long commissionId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("Debe indicar un motivo para reabrir la asistencia");
        }
        Commission commission = findCommission(commissionId);
        if (!commission.isAttendanceClosed()) {
            throw new ConflictException("La asistencia no está cerrada");
        }
        List<Enrollment> enrollments = enrollmentRepository.findByCommissionId(commissionId);
        // Undo only the statuses closing attendance sets; PASSED/FAILED come from final records
        enrollments.stream().filter(e -> CLOSE_STATUSES.contains(e.getStatus()))
                .forEach(e -> e.setStatus(CourseStatus.IN_PROGRESS));
        enrollmentRepository.saveAll(enrollments);
        commission.setAttendanceClosed(false);
        commission.setAttendanceClosedAt(null);
        commissionRepository.save(commission);
        auditService.record("ATTENDANCE_REOPEN", "commission", commissionId, "CLOSED", "OPEN", reason);
        return enrollments;
    }

    private Commission findCommission(Long id) {
        return commissionRepository.findById(id).orElseThrow(() -> new NotFoundException("Comisión no encontrada"));
    }

    private static void requireOpen(Commission commission) {
        if (commission.isAttendanceClosed()) {
            throw new ConflictException("La asistencia de esta comisión está cerrada");
        }
    }

    /** A new class changes the base of every enrollment, so the whole commission is recalculated. */
    private List<Enrollment> updatePercentages(Commission commission) {
        List<Attendance> all = attendanceRepository.findByEnrollmentCommissionId(commission.getId());
        int classesHeld = classesHeld(all);
        Map<Long, List<Attendance>> byEnrollment = all.stream()
                .collect(Collectors.groupingBy(a -> a.getEnrollment().getId()));
        List<Enrollment> enrollments = enrollmentRepository.findByCommissionId(commission.getId());
        for (Enrollment e : enrollments) {
            e.setAttendancePercentage(
                    regularityCalculator.percentage(byEnrollment.getOrDefault(e.getId(), List.of()), classesHeld));
        }
        enrollmentRepository.saveAll(enrollments);
        return enrollments;
    }

    private static int classesHeld(List<Attendance> attendances) {
        return (int) attendances.stream().map(a -> a.getSchedule().getId() + "|" + a.getDate()).distinct().count();
    }

    private static long count(List<Attendance> attendances, AttendanceStatus status) {
        return attendances.stream().filter(a -> a.getStatus() == status).count();
    }
}
