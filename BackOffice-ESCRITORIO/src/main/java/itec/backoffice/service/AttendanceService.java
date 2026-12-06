package itec.backoffice.service;

import itec.backoffice.model.Attendance;
import itec.backoffice.model.AttendanceStatus;
import itec.backoffice.model.ClassSchedule;
import itec.backoffice.model.Commission;
import itec.backoffice.model.Enrollment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface AttendanceService {

    record Mark(Long enrollmentId, AttendanceStatus status) {
    }

    /** Condition is REGULAR, NOT_REGULAR or NO_RECORDS (no class held yet); percentage is null without records. */
    record AttendanceHistory(Enrollment enrollment, int classesHeld, long present, long absent, long justified,
                             BigDecimal percentage, String condition, List<Attendance> attendances) {
    }

    /** Creates or updates PRESENT/ABSENT marks for one class (schedule + date). */
    List<Attendance> register(Long scheduleId, LocalDate date, List<Mark> marks);

    Attendance justify(Long attendanceId, String reason, String certificate);

    AttendanceHistory history(Long enrollmentId);

    List<Enrollment> close(Long commissionId);

    List<Enrollment> reopen(Long commissionId, String reason);

    /** Teachers see only their own commissions; ADMIN and STAFF see all. */
    List<Commission> commissions();

    List<ClassSchedule> schedules(Long commissionId);

    List<Enrollment> enrollments(Long commissionId);
}
