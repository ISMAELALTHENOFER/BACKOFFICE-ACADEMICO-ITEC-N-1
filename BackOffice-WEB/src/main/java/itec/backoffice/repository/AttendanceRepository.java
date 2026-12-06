package itec.backoffice.repository;

import itec.backoffice.model.Attendance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    List<Attendance> findByEnrollmentId(Long enrollmentId);

    // Classes held = distinct (schedule, date) pairs among these records
    List<Attendance> findByEnrollmentCommissionId(Long commissionId);

    Optional<Attendance> findByEnrollmentIdAndScheduleIdAndDate(Long enrollmentId, Long scheduleId, LocalDate date);
}
