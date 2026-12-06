package itec.backoffice.service;

import itec.backoffice.model.Commission;
import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Student;

import java.math.BigDecimal;
import java.util.List;

/** Read-only academic reports (DS 70-75, 77-78). */
public interface ReportService {

    String NO_RECORDS = "Sin registros";
    String NO_GRADES = "Sin calificaciones registradas";
    String NO_COURSES = "No enrollments registered";
    String LOSING_REGULARITY = "Risk of losing regularity";
    String ACADEMIC_RISK = "Academic risk";

    record AttendanceRow(Long studentId, String student, BigDecimal percentage, boolean regular) {
    }

    /** message is non-null (e.g. NO_RECORDS) when there is nothing to show. */
    record AttendanceReport(String message, List<AttendanceRow> rows) {
    }

    /** One course of one student: used by the performance report, the record book and the academic status. */
    record CourseResult(Long enrollmentId, Long studentId, String student, String subject, Long commissionId,
                        List<BigDecimal> midterms, List<BigDecimal> makeups, BigDecimal finalGrade,
                        CourseStatus status, BigDecimal average) {
    }

    record PerformanceReport(String message, List<CourseResult> courses) {
    }

    record AtRiskStudent(Long studentId, String student, BigDecimal attendancePercentage, BigDecimal average,
                         List<String> risks) {
    }

    record AcademicCourse(String career, CourseResult result, BigDecimal attendancePercentage,
                          long present, long absent, long justified) {
    }

    record AcademicStatus(String message, List<AcademicCourse> courses) {
    }

    AttendanceReport attendanceReport(Long commissionId);

    PerformanceReport performanceReport(Long studentId);

    List<AtRiskStudent> atRiskStudents(Long commissionId);

    List<CourseResult> recordBook(Long commissionId);

    String exportRecordBookCsv(Long commissionId);

    /** Academic situation of the authenticated student only (RN-27). */
    AcademicStatus myAcademicStatus();

    /** Picker: teachers get their own commissions, ADMIN/STAFF every commission. */
    List<Commission> commissions();

    /** Picker for the performance report. */
    List<Student> students();
}
