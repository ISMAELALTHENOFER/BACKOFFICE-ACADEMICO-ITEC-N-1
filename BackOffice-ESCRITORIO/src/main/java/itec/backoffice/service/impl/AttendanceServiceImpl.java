package itec.backoffice.service.impl;

import itec.backoffice.dao.AttendanceJpaController;
import itec.backoffice.dao.ClassScheduleJpaController;
import itec.backoffice.dao.CommissionJpaController;
import itec.backoffice.dao.Conexion;
import itec.backoffice.dao.EnrollmentJpaController;
import itec.backoffice.model.Attendance;
import itec.backoffice.model.AttendanceStatus;
import itec.backoffice.model.ClassSchedule;
import itec.backoffice.model.Commission;
import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Enrollment;
import itec.backoffice.model.Role;
import itec.backoffice.rule.CourseStatusCalculator;
import itec.backoffice.rule.RegularityCalculator;
import itec.backoffice.security.Session;
import itec.backoffice.service.AttendanceService;
import itec.backoffice.service.AuditService;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.NotFoundException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class AttendanceServiceImpl implements AttendanceService {

    private static final Set<CourseStatus> CLOSE_STATUSES =
            Set.of(CourseStatus.RETAKE, CourseStatus.REGULAR, CourseStatus.PROMOTED);

    private final AttendanceJpaController attendanceDao;
    private final EnrollmentJpaController enrollmentDao;
    private final ClassScheduleJpaController classScheduleDao;
    private final CommissionJpaController commissionDao;
    private final AuditService auditService;
    private final RegularityCalculator regularityCalculator = new RegularityCalculator();
    private final CourseStatusCalculator courseStatusCalculator = new CourseStatusCalculator();

    public AttendanceServiceImpl() {
        this(new AttendanceJpaController(Conexion.getEmf()), new EnrollmentJpaController(Conexion.getEmf()),
                new ClassScheduleJpaController(Conexion.getEmf()), new CommissionJpaController(Conexion.getEmf()),
                new AuditServiceImpl());
    }

    AttendanceServiceImpl(AttendanceJpaController attendanceDao, EnrollmentJpaController enrollmentDao,
                          ClassScheduleJpaController classScheduleDao, CommissionJpaController commissionDao,
                          AuditService auditService) {
        this.attendanceDao = attendanceDao;
        this.enrollmentDao = enrollmentDao;
        this.classScheduleDao = classScheduleDao;
        this.commissionDao = commissionDao;
        this.auditService = auditService;
    }

    @Override
    public List<Attendance> register(Long scheduleId, LocalDate date, List<Mark> marks) {
        Session.requireRole(Role.TEACHER);
        ClassSchedule schedule = classScheduleDao.findById(scheduleId)
                .orElseThrow(() -> new NotFoundException("Class schedule not found"));
        Commission commission = schedule.getCommission();
        Session.requireCommissionTeacher(commission);
        requireOpen(commission);
        if (date == null || date.getDayOfWeek() != schedule.getDayOfWeek()) {
            throw new BusinessRuleException("The date does not match the schedule's day of week");
        }
        if (marks == null || marks.isEmpty()) {
            throw new BusinessRuleException("At least one attendance mark is required");
        }

        List<Attendance> pending = new ArrayList<>();
        List<String> oldValues = new ArrayList<>();
        for (Mark mark : marks) {
            if (mark.status() != AttendanceStatus.PRESENT && mark.status() != AttendanceStatus.ABSENT) {
                throw new BusinessRuleException("Attendance status must be PRESENT or ABSENT");
            }
            Enrollment enrollment = enrollmentDao.findById(mark.enrollmentId())
                    .orElseThrow(() -> new NotFoundException("Enrollment not found"));
            if (!enrollment.getCommission().getId().equals(commission.getId())) {
                throw new BusinessRuleException("The student is not enrolled in this commission");
            }
            Attendance attendance = attendanceDao
                    .findByEnrollmentIdAndScheduleIdAndDate(enrollment.getId(), scheduleId, date)
                    .orElseGet(Attendance::new);
            oldValues.add(attendance.getStatus() == null ? null : attendance.getStatus().name());
            attendance.setEnrollment(enrollment);
            attendance.setSchedule(schedule);
            attendance.setDate(date);
            attendance.setStatus(mark.status());
            attendance.setReason(null);
            attendance.setCertificate(null);
            attendance.setRegisteredBy(Session.get());
            pending.add(attendance);
        }
        // The whole class is stored in one transaction: every mark or none
        List<Attendance> saved = attendanceDao.saveAll(pending);
        for (int i = 0; i < saved.size(); i++) {
            Attendance stored = saved.get(i);
            auditService.record("ATTENDANCE_ENTRY", "attendance", stored.getId(), oldValues.get(i),
                    stored.getStatus().name(), null);
        }
        enrollmentDao.saveAll(updatePercentages(commission));
        return saved;
    }

    @Override
    public Attendance justify(Long attendanceId, String reason, String certificate) {
        Session.requireRole(Role.TEACHER, Role.STAFF, Role.ADMIN);
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("A reason is required to justify an absence");
        }
        Attendance attendance = attendanceDao.findById(attendanceId)
                .orElseThrow(() -> new NotFoundException("Attendance not found"));
        Commission commission = attendance.getEnrollment().getCommission();
        Session.requireCommissionTeacherOrStaff(commission);
        requireOpen(commission);
        if (attendance.getStatus() != AttendanceStatus.ABSENT) {
            throw new BusinessRuleException("Only absences can be justified");
        }
        attendance.setStatus(AttendanceStatus.JUSTIFIED);
        attendance.setReason(reason);
        attendance.setCertificate(certificate);
        Attendance stored = attendanceDao.save(attendance);
        auditService.record("ATTENDANCE_JUSTIFICATION", "attendance", attendanceId, "ABSENT", "JUSTIFIED", reason);
        enrollmentDao.saveAll(updatePercentages(commission));
        return stored;
    }

    @Override
    public AttendanceHistory history(Long enrollmentId) {
        Session.requireRole(Role.TEACHER, Role.STAFF, Role.ADMIN);
        Enrollment enrollment = enrollmentDao.findById(enrollmentId)
                .orElseThrow(() -> new NotFoundException("Enrollment not found"));
        Session.requireCommissionTeacherOrStaff(enrollment.getCommission());
        List<Attendance> all = attendanceDao.findByEnrollmentCommissionId(enrollment.getCommission().getId());
        int classesHeld = classesHeld(all);
        List<Attendance> own = all.stream().filter(a -> a.getEnrollment().getId().equals(enrollmentId)).toList();
        BigDecimal percentage = regularityCalculator.percentage(own, classesHeld);
        String condition = classesHeld == 0 ? "NO_RECORDS"
                : regularityCalculator.isRegular(percentage) ? "REGULAR" : "NOT_REGULAR";
        return new AttendanceHistory(enrollment, classesHeld, count(own, AttendanceStatus.PRESENT),
                count(own, AttendanceStatus.ABSENT), count(own, AttendanceStatus.JUSTIFIED), percentage, condition, own);
    }

    @Override
    public List<Enrollment> close(Long commissionId) {
        Session.requireRole(Role.TEACHER);
        Commission commission = findCommission(commissionId);
        Session.requireCommissionTeacher(commission);
        requireOpen(commission);
        if (attendanceDao.findByEnrollmentCommissionId(commissionId).isEmpty()) {
            throw new BusinessRuleException("No records");
        }
        List<Enrollment> enrollments = updatePercentages(commission);
        for (Enrollment e : enrollments) {
            // RN-18/21: closing attendance fixes the course status from attendance and the grade average
            if (e.getStatus() == CourseStatus.IN_PROGRESS) {
                e.setStatus(courseStatusCalculator.courseStatus(e.getAttendancePercentage(), e.getAverage()));
            }
        }
        List<Enrollment> saved = enrollmentDao.saveAll(enrollments);
        commission.setAttendanceClosed(true);
        commission.setAttendanceClosedAt(LocalDateTime.now());
        commissionDao.save(commission);
        auditService.record("ATTENDANCE_CLOSE", "commission", commissionId, "OPEN", "CLOSED", null);
        return saved;
    }

    @Override
    public List<Enrollment> reopen(Long commissionId, String reason) {
        Session.requireRole(Role.ADMIN, Role.STAFF);
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("A reason is required to reopen attendance");
        }
        Commission commission = findCommission(commissionId);
        if (!commission.isAttendanceClosed()) {
            throw new ConflictException("Attendance is not closed");
        }
        List<Enrollment> enrollments = enrollmentDao.findByCommissionId(commissionId);
        // Undo only the statuses closing attendance sets; PASSED/FAILED come from final records
        enrollments.stream().filter(e -> CLOSE_STATUSES.contains(e.getStatus()))
                .forEach(e -> e.setStatus(CourseStatus.IN_PROGRESS));
        List<Enrollment> saved = enrollmentDao.saveAll(enrollments);
        commission.setAttendanceClosed(false);
        commission.setAttendanceClosedAt(null);
        commissionDao.save(commission);
        auditService.record("ATTENDANCE_REOPEN", "commission", commissionId, "CLOSED", "OPEN", reason);
        return saved;
    }

    @Override
    public List<Commission> commissions() {
        Session.requireRole(Role.TEACHER, Role.STAFF, Role.ADMIN);
        if (Session.hasRole(Role.ADMIN) || Session.hasRole(Role.STAFF)) {
            return commissionDao.findAll();
        }
        return commissionDao.search(null, null, Session.get().getId());
    }

    @Override
    public List<ClassSchedule> schedules(Long commissionId) {
        Session.requireRole(Role.TEACHER, Role.STAFF, Role.ADMIN);
        Session.requireCommissionTeacherOrStaff(findCommission(commissionId));
        // shortcut: filters every schedule in memory, add a DAO finder if schedules grow large
        return classScheduleDao.findAll().stream()
                .filter(s -> s.getCommission().getId().equals(commissionId)).toList();
    }

    @Override
    public List<Enrollment> enrollments(Long commissionId) {
        Session.requireRole(Role.TEACHER, Role.STAFF, Role.ADMIN);
        Session.requireCommissionTeacherOrStaff(findCommission(commissionId));
        return enrollmentDao.findByCommissionId(commissionId);
    }

    private Commission findCommission(Long id) {
        return commissionDao.findById(id).orElseThrow(() -> new NotFoundException("Commission not found"));
    }

    private static void requireOpen(Commission commission) {
        if (commission.isAttendanceClosed()) {
            throw new ConflictException("Attendance is closed for this commission");
        }
    }

    /** A new class changes the base of every enrollment, so the whole commission is recalculated; callers save. */
    private List<Enrollment> updatePercentages(Commission commission) {
        List<Attendance> all = attendanceDao.findByEnrollmentCommissionId(commission.getId());
        int classesHeld = classesHeld(all);
        Map<Long, List<Attendance>> byEnrollment = all.stream()
                .collect(Collectors.groupingBy(a -> a.getEnrollment().getId()));
        List<Enrollment> enrollments = enrollmentDao.findByCommissionId(commission.getId());
        for (Enrollment e : enrollments) {
            e.setAttendancePercentage(
                    regularityCalculator.percentage(byEnrollment.getOrDefault(e.getId(), List.of()), classesHeld));
        }
        return enrollments;
    }

    private static int classesHeld(List<Attendance> attendances) {
        return (int) attendances.stream().map(a -> a.getSchedule().getId() + "|" + a.getDate()).distinct().count();
    }

    private static long count(List<Attendance> attendances, AttendanceStatus status) {
        return attendances.stream().filter(a -> a.getStatus() == status).count();
    }
}
