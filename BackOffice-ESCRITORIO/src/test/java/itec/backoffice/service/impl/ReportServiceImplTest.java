package itec.backoffice.service.impl;

import itec.backoffice.model.AssessmentType;
import itec.backoffice.model.Attendance;
import itec.backoffice.model.AttendanceStatus;
import itec.backoffice.model.Career;
import itec.backoffice.model.ClassSchedule;
import itec.backoffice.model.Commission;
import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Enrollment;
import itec.backoffice.model.Exam;
import itec.backoffice.model.Grade;
import itec.backoffice.model.Role;
import itec.backoffice.model.Student;
import itec.backoffice.model.StudentCareer;
import itec.backoffice.model.Subject;
import itec.backoffice.model.Teacher;
import itec.backoffice.model.User;
import itec.backoffice.dao.AttendanceJpaController;
import itec.backoffice.dao.CommissionJpaController;
import itec.backoffice.dao.EnrollmentJpaController;
import itec.backoffice.dao.GradeJpaController;
import itec.backoffice.dao.StudentJpaController;
import itec.backoffice.security.Session;
import itec.backoffice.service.AccessDeniedException;
import itec.backoffice.service.NotFoundException;
import itec.backoffice.service.ReportService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReportServiceImplTest {

    private CommissionJpaController commissions;
    private StudentJpaController students;
    private EnrollmentJpaController enrollments;
    private AttendanceJpaController attendances;
    private GradeJpaController grades;
    private ReportServiceImpl service;

    private User teacherUser;
    private Commission commission;

    @BeforeEach
    void setUp() {
        commissions = mock(CommissionJpaController.class);
        students = mock(StudentJpaController.class);
        enrollments = mock(EnrollmentJpaController.class);
        attendances = mock(AttendanceJpaController.class);
        grades = mock(GradeJpaController.class);
        service = new ReportServiceImpl(commissions, students, enrollments, attendances, grades);

        teacherUser = user(1L, "teacher", "Ana", "Prof", Role.TEACHER);
        Teacher teacher = new Teacher();
        teacher.setUser(teacherUser);
        Subject subject = new Subject();
        subject.setName("Programming I");
        commission = new Commission();
        commission.setId(10L);
        commission.setSubject(subject);
        commission.setTeacher(teacher);
        when(commissions.findById(10L)).thenReturn(Optional.of(commission));
        Session.start(teacherUser);
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    private static User user(Long id, String username, String name, String lastName, Role role) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setName(name);
        u.setLastName(lastName);
        u.setRoles(Set.of(role));
        return u;
    }

    private Enrollment enrollment(Long id, Long studentId, String lastName, String attendance, String average) {
        Student student = new Student();
        student.setId(studentId);
        student.setUser(user(100 + studentId, "s" + studentId, "John", lastName, Role.STUDENT));
        Career career = new Career();
        career.setName("Software");
        StudentCareer sc = new StudentCareer();
        sc.setStudent(student);
        sc.setCareer(career);
        Enrollment e = new Enrollment();
        e.setId(id);
        e.setStudentCareer(sc);
        e.setCommission(commission);
        e.setStatus(CourseStatus.IN_PROGRESS);
        e.setAttendancePercentage(attendance == null ? null : new BigDecimal(attendance));
        e.setAverage(average == null ? null : new BigDecimal(average));
        return e;
    }

    private static Attendance attendance(Long scheduleId, int day, AttendanceStatus status) {
        ClassSchedule schedule = new ClassSchedule();
        schedule.setId(scheduleId);
        Attendance a = new Attendance();
        a.setSchedule(schedule);
        a.setDate(LocalDate.of(2026, 3, day));
        a.setStatus(status);
        return a;
    }

    private static Grade grade(AssessmentType type, int day, String value) {
        Exam exam = new Exam();
        exam.setType(type);
        exam.setDate(LocalDate.of(2026, 4, day));
        Grade g = new Grade();
        g.setExam(exam);
        g.setValue(new BigDecimal(value));
        return g;
    }

    @Test
    void attendanceReportWithoutClassesReturnsSinRegistros() {
        when(enrollments.findByCommissionId(10L)).thenReturn(List.of(enrollment(1L, 1L, "Doe", null, null)));

        ReportService.AttendanceReport report = service.attendanceReport(10L);

        assertThat(report.message()).isEqualTo("Sin registros");
        assertThat(report.rows()).isEmpty();
    }

    @Test
    void attendanceReportComputesPercentageOverClassesHeldWithJustifiedAsPresent() {
        when(enrollments.findByCommissionId(10L)).thenReturn(List.of(
                enrollment(1L, 1L, "Doe", null, null), enrollment(2L, 2L, "Roe", null, null)));
        // 10 classes held; Doe attends 7 (one justified) -> 70% regular; Roe attends 6 -> 60% not regular
        when(attendances.findByEnrollmentId(1L)).thenReturn(java.util.stream.IntStream.rangeClosed(1, 10)
                .mapToObj(d -> attendance(5L, d, d <= 6 ? AttendanceStatus.PRESENT
                        : d == 7 ? AttendanceStatus.JUSTIFIED : AttendanceStatus.ABSENT)).toList());
        when(attendances.findByEnrollmentId(2L)).thenReturn(java.util.stream.IntStream.rangeClosed(1, 6)
                .mapToObj(d -> attendance(5L, d, AttendanceStatus.PRESENT)).toList());

        ReportService.AttendanceReport report = service.attendanceReport(10L);

        assertThat(report.message()).isNull();
        assertThat(report.rows()).extracting(ReportService.AttendanceRow::percentage)
                .containsExactly(new BigDecimal("70.00"), new BigDecimal("60.00"));
        assertThat(report.rows()).extracting(ReportService.AttendanceRow::regular).containsExactly(true, false);
    }

    @Test
    void teacherOfAnotherCommissionIsDenied() {
        Session.start(user(2L, "other", "Other", "Teacher", Role.TEACHER));

        assertThatThrownBy(() -> service.attendanceReport(10L)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.recordBook(10L)).isInstanceOf(AccessDeniedException.class);
        verify(enrollments, never()).findByCommissionId(anyLong());
    }

    @Test
    void unknownCommissionIsNotFound() {
        assertThatThrownBy(() -> service.atRiskStudents(99L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void performanceWithoutGradesReturnsSinCalificacionesRegistradas() {
        when(students.findById(1L)).thenReturn(Optional.of(new Student()));
        when(enrollments.findByStudentCareerStudentId(1L)).thenReturn(List.of(enrollment(1L, 1L, "Doe", null, null)));

        ReportService.PerformanceReport report = service.performanceReport(1L);

        assertThat(report.message()).isEqualTo("Sin calificaciones registradas");
    }

    @Test
    void performanceListsMidtermsMakeupsFinalStatusAndAverage() {
        Enrollment e = enrollment(1L, 1L, "Doe", "80", "7.50");
        e.setStatus(CourseStatus.PASSED);
        e.setFinalGrade(new BigDecimal("8.0"));
        when(students.findById(1L)).thenReturn(Optional.of(new Student()));
        when(enrollments.findByStudentCareerStudentId(1L)).thenReturn(List.of(e));
        when(grades.findByEnrollmentId(1L)).thenReturn(List.of(grade(AssessmentType.MIDTERM, 20, "9.0"),
                grade(AssessmentType.MAKEUP, 25, "6.0"), grade(AssessmentType.MIDTERM, 10, "4.0")));

        ReportService.CourseResult course = service.performanceReport(1L).courses().get(0);

        assertThat(course.midterms()).containsExactly(new BigDecimal("4.0"), new BigDecimal("9.0"));
        assertThat(course.makeups()).containsExactly(new BigDecimal("6.0"));
        assertThat(course.finalGrade()).isEqualByComparingTo("8");
        assertThat(course.status()).isEqualTo(CourseStatus.PASSED);
        assertThat(course.average()).isEqualByComparingTo("7.5");
    }

    @Test
    void performanceForTeacherKeepsOnlyOwnCommissions() {
        Commission foreign = new Commission();
        Teacher otherTeacher = new Teacher();
        otherTeacher.setUser(user(2L, "other", "O", "T", Role.TEACHER));
        foreign.setTeacher(otherTeacher);
        foreign.setSubject(commission.getSubject());
        Enrollment own = enrollment(1L, 1L, "Doe", null, null);
        Enrollment other = enrollment(2L, 1L, "Doe", null, null);
        other.setCommission(foreign);
        when(students.findById(1L)).thenReturn(Optional.of(new Student()));
        when(enrollments.findByStudentCareerStudentId(1L)).thenReturn(List.of(own, other));
        when(grades.findByEnrollmentId(anyLong())).thenReturn(List.of(grade(AssessmentType.MIDTERM, 1, "7.0")));

        assertThat(service.performanceReport(1L).courses()).extracting(ReportService.CourseResult::enrollmentId)
                .containsExactly(1L);
    }

    @Test
    void unknownStudentPerformanceIsNotFound() {
        assertThatThrownBy(() -> service.performanceReport(99L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void atRiskDistinguishesLosingRegularityAndAcademicRisk() {
        when(enrollments.findByCommissionId(10L)).thenReturn(List.of(
                enrollment(1L, 1L, "Absent", "69.99", "8.00"),
                enrollment(2L, 2L, "Low", "70.00", "5.99"),
                enrollment(3L, 3L, "Both", "50.00", "4.00"),
                enrollment(4L, 4L, "Fine", "70.00", "6.00")));

        List<ReportService.AtRiskStudent> atRisk = service.atRiskStudents(10L);

        assertThat(atRisk).extracting(ReportService.AtRiskStudent::studentId).containsExactly(1L, 2L, 3L);
        assertThat(atRisk.get(0).risks()).containsExactly(ReportService.LOSING_REGULARITY);
        assertThat(atRisk.get(1).risks()).containsExactly(ReportService.ACADEMIC_RISK);
        assertThat(atRisk.get(2).risks()).containsExactly(ReportService.LOSING_REGULARITY, ReportService.ACADEMIC_RISK);
    }

    @Test
    void recordBookCsvHasHeaderAndEscapesSpecialCharacters() {
        Enrollment e = enrollment(1L, 1L, "Doe \"JJ\"", null, null);
        e.setStatus(CourseStatus.REGULAR);
        when(enrollments.findByCommissionId(10L)).thenReturn(List.of(e));
        when(grades.findByEnrollmentId(1L)).thenReturn(List.of(grade(AssessmentType.MIDTERM, 1, "7.0"),
                grade(AssessmentType.MIDTERM, 2, "6.5")));

        String csv = service.exportRecordBookCsv(10L);

        assertThat(csv).isEqualTo("Student,Midterms,Makeups,Final,Condition\n"
                + "\"Doe \"\"JJ\"\", John\",7.0 / 6.5,,,REGULAR\n");
    }

    @Test
    void studentSeesOnlyOwnAcademicStatus() {
        User me = user(50L, "me", "John", "Doe", Role.STUDENT);
        Student student = new Student();
        student.setId(7L);
        Session.start(me);
        when(students.findByUserUsername("me")).thenReturn(Optional.of(student));
        Enrollment e = enrollment(1L, 7L, "Doe", "75.00", null);
        when(enrollments.findByStudentCareerStudentId(7L)).thenReturn(List.of(e));
        when(attendances.findByEnrollmentId(1L)).thenReturn(List.of(attendance(5L, 1, AttendanceStatus.PRESENT),
                attendance(5L, 2, AttendanceStatus.ABSENT), attendance(5L, 3, AttendanceStatus.JUSTIFIED)));

        ReportService.AcademicStatus status = service.myAcademicStatus();

        verify(enrollments).findByStudentCareerStudentId(7L);
        verify(students, never()).findById(anyLong());
        ReportService.AcademicCourse course = status.courses().get(0);
        assertThat(course.career()).isEqualTo("Software");
        assertThat(course.result().subject()).isEqualTo("Programming I");
        assertThat(List.of(course.present(), course.absent(), course.justified())).containsExactly(1L, 1L, 1L);
    }

    @Test
    void academicStatusWithoutEnrollmentsReturnsMessage() {
        User me = user(50L, "me", "John", "Doe", Role.STUDENT);
        Student student = new Student();
        student.setId(7L);
        Session.start(me);
        when(students.findByUserUsername("me")).thenReturn(Optional.of(student));

        assertThat(service.myAcademicStatus().message()).isEqualTo(ReportService.NO_COURSES);
    }

    @Test
    void studentCannotRunCommissionReports() {
        Session.start(user(50L, "me", "John", "Doe", Role.STUDENT));

        assertThatThrownBy(() -> service.attendanceReport(10L)).isInstanceOf(AccessDeniedException.class);
        verify(commissions, never()).findById(anyLong());
    }

    @Test
    void teacherCannotQueryStudentAcademicStatus() {
        assertThatThrownBy(() -> service.myAcademicStatus()).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void commissionsPickerFiltersTeacherOwnCommissionsOnly() {
        when(commissions.search(null, null, 1L)).thenReturn(List.of(commission));

        assertThat(service.commissions()).containsExactly(commission);

        Session.start(user(3L, "staff", "S", "S", Role.STAFF));
        service.commissions();
        verify(commissions).search(null, null, null);
    }
}
