package itec.backoffice.dao;

import itec.backoffice.model.Attendance;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.EntityManagerFactory;

public class AttendanceJpaController extends AbstractJpaController<Attendance> {

    public AttendanceJpaController(EntityManagerFactory emf) {
        super(emf, Attendance.class);
    }

    public List<Attendance> findByEnrollmentId(Long enrollmentId) {
        return list("SELECT a FROM Attendance a WHERE a.enrollment.id = ?1 ORDER BY a.date, a.id", enrollmentId);
    }

    // Classes held = distinct (schedule, date) pairs among these records
    public List<Attendance> findByEnrollmentCommissionId(Long commissionId) {
        return list("SELECT a FROM Attendance a WHERE a.enrollment.commission.id = ?1 ORDER BY a.date, a.id",
                commissionId);
    }

    public Optional<Attendance> findByEnrollmentIdAndScheduleIdAndDate(Long enrollmentId, Long scheduleId,
                                                                       LocalDate date) {
        return first("SELECT a FROM Attendance a WHERE a.enrollment.id = ?1 AND a.schedule.id = ?2 AND a.date = ?3",
                enrollmentId, scheduleId, date);
    }
}
