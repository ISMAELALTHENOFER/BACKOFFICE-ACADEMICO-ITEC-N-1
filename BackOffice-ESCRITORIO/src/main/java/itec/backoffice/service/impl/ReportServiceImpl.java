package itec.backoffice.service.impl;

import itec.backoffice.model.AssessmentType;
import itec.backoffice.model.Attendance;
import itec.backoffice.model.AttendanceStatus;
import itec.backoffice.model.Commission;
import itec.backoffice.model.Enrollment;
import itec.backoffice.model.Grade;
import itec.backoffice.model.Role;
import itec.backoffice.model.Student;
import itec.backoffice.model.User;
import itec.backoffice.dao.AttendanceJpaController;
import itec.backoffice.dao.CommissionJpaController;
import itec.backoffice.dao.Conexion;
import itec.backoffice.dao.EnrollmentJpaController;
import itec.backoffice.dao.GradeJpaController;
import itec.backoffice.dao.StudentJpaController;
import itec.backoffice.security.Session;
import itec.backoffice.service.NotFoundException;
import itec.backoffice.service.ReportService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

// shortcut: one grade/attendance query per enrollment (N+1); move to a JPQL join in the DAOs if reports get slow
public class ReportServiceImpl implements ReportService {

    private static final BigDecimal REGULARITY_THRESHOLD = new BigDecimal("70");
    private static final BigDecimal PASSING_AVERAGE = new BigDecimal("6");
    private static final Role[] REPORT_ROLES = {Role.ADMIN, Role.STAFF, Role.TEACHER};

    private final CommissionJpaController commissionDao;
    private final StudentJpaController studentDao;
    private final EnrollmentJpaController enrollmentDao;
    private final AttendanceJpaController attendanceDao;
    private final GradeJpaController gradeDao;

    public ReportServiceImpl() {
        this(new CommissionJpaController(Conexion.getEmf()), new StudentJpaController(Conexion.getEmf()),
                new EnrollmentJpaController(Conexion.getEmf()), new AttendanceJpaController(Conexion.getEmf()),
                new GradeJpaController(Conexion.getEmf()));
    }

    ReportServiceImpl(CommissionJpaController commissionDao, StudentJpaController studentDao,
                      EnrollmentJpaController enrollmentDao, AttendanceJpaController attendanceDao,
                      GradeJpaController gradeDao) {
        this.commissionDao = commissionDao;
        this.studentDao = studentDao;
        this.enrollmentDao = enrollmentDao;
        this.attendanceDao = attendanceDao;
        this.gradeDao = gradeDao;
    }

    @Override
    public AttendanceReport attendanceReport(Long commissionId) {
        Session.requireRole(REPORT_ROLES);
        List<Enrollment> enrollments = enrollmentsOfCommission(commissionId);
        List<List<Attendance>> perEnrollment = enrollments.stream()
                .map(e -> attendanceDao.findByEnrollmentId(e.getId())).toList();
        // Classes held = distinct (schedule, date) recorded in the commission
        long held = perEnrollment.stream().flatMap(List::stream)
                .map(a -> a.getSchedule().getId() + "|" + a.getDate()).distinct().count();
        if (held == 0) {
            return new AttendanceReport(NO_RECORDS, List.of());
        }
        List<AttendanceRow> rows = new ArrayList<>();
        for (int i = 0; i < enrollments.size(); i++) {
            // A JUSTIFIED absence counts as present
            long attended = perEnrollment.get(i).stream().filter(a -> a.getStatus() != AttendanceStatus.ABSENT).count();
            BigDecimal percentage = BigDecimal.valueOf(attended * 100).divide(BigDecimal.valueOf(held), 2, RoundingMode.HALF_UP);
            Student student = enrollments.get(i).getStudentCareer().getStudent();
            rows.add(new AttendanceRow(student.getId(), fullName(student.getUser()), percentage,
                    percentage.compareTo(REGULARITY_THRESHOLD) >= 0));
        }
        return new AttendanceReport(null, rows);
    }

    @Override
    public PerformanceReport performanceReport(Long studentId) {
        Session.requireRole(REPORT_ROLES);
        studentDao.findById(studentId).orElseThrow(() -> new NotFoundException("Student not found"));
        User user = Session.get();
        boolean anyGrade = false;
        List<CourseResult> courses = new ArrayList<>();
        for (Enrollment e : enrollmentDao.findByStudentCareerStudentId(studentId)) {
            // Teachers only see the courses of their own commissions
            if (!isStaff(user) && !e.getCommission().getTeacher().getUser().getId().equals(user.getId())) {
                continue;
            }
            List<Grade> grades = gradeDao.findByEnrollmentId(e.getId());
            anyGrade |= !grades.isEmpty();
            courses.add(result(e, grades));
        }
        return anyGrade ? new PerformanceReport(null, courses) : new PerformanceReport(NO_GRADES, List.of());
    }

    @Override
    public List<AtRiskStudent> atRiskStudents(Long commissionId) {
        Session.requireRole(REPORT_ROLES);
        List<AtRiskStudent> atRisk = new ArrayList<>();
        for (Enrollment e : enrollmentsOfCommission(commissionId)) {
            List<String> risks = new ArrayList<>();
            if (e.getAttendancePercentage() != null && e.getAttendancePercentage().compareTo(REGULARITY_THRESHOLD) < 0) {
                risks.add(LOSING_REGULARITY);
            }
            if (e.getAverage() != null && e.getAverage().compareTo(PASSING_AVERAGE) < 0) {
                risks.add(ACADEMIC_RISK);
            }
            if (!risks.isEmpty()) {
                Student student = e.getStudentCareer().getStudent();
                atRisk.add(new AtRiskStudent(student.getId(), fullName(student.getUser()), e.getAttendancePercentage(),
                        e.getAverage(), risks));
            }
        }
        return atRisk;
    }

    @Override
    public List<CourseResult> recordBook(Long commissionId) {
        Session.requireRole(REPORT_ROLES);
        return enrollmentsOfCommission(commissionId).stream()
                .map(e -> result(e, gradeDao.findByEnrollmentId(e.getId()))).toList();
    }

    @Override
    public String exportRecordBookCsv(Long commissionId) {
        Session.requireRole(REPORT_ROLES);
        StringBuilder csv = new StringBuilder("Student,Midterms,Makeups,Final,Condition\n");
        for (CourseResult r : recordBook(commissionId)) {
            csv.append(String.join(",", csvField(r.student()), csvField(join(r.midterms())), csvField(join(r.makeups())),
                    r.finalGrade() == null ? "" : r.finalGrade().toPlainString(), String.valueOf(r.status()))).append('\n');
        }
        return csv.toString();
    }

    @Override
    public AcademicStatus myAcademicStatus() {
        Session.requireRole(Role.STUDENT);
        Student student = studentDao.findByUserUsername(Session.get().getUsername())
                .orElseThrow(() -> new NotFoundException("Student not found"));
        List<Enrollment> enrollments = enrollmentDao.findByStudentCareerStudentId(student.getId());
        if (enrollments.isEmpty()) {
            return new AcademicStatus(NO_COURSES, List.of());
        }
        List<AcademicCourse> courses = new ArrayList<>();
        for (Enrollment e : enrollments) {
            List<Attendance> attendances = attendanceDao.findByEnrollmentId(e.getId());
            courses.add(new AcademicCourse(e.getStudentCareer().getCareer().getName(),
                    result(e, gradeDao.findByEnrollmentId(e.getId())), e.getAttendancePercentage(),
                    count(attendances, AttendanceStatus.PRESENT), count(attendances, AttendanceStatus.ABSENT),
                    count(attendances, AttendanceStatus.JUSTIFIED)));
        }
        return new AcademicStatus(null, courses);
    }

    @Override
    public List<Commission> commissions() {
        Session.requireRole(REPORT_ROLES);
        User user = Session.get();
        return commissionDao.search(null, null, isStaff(user) ? null : user.getId());
    }

    @Override
    public List<Student> students() {
        Session.requireRole(REPORT_ROLES);
        return studentDao.findAll();
    }

    private List<Enrollment> enrollmentsOfCommission(Long commissionId) {
        Commission commission = commissionDao.findById(commissionId)
                .orElseThrow(() -> new NotFoundException("Commission not found"));
        Session.requireCommissionTeacherOrStaff(commission);
        return enrollmentDao.findByCommissionId(commissionId);
    }

    private static CourseResult result(Enrollment e, List<Grade> grades) {
        Student student = e.getStudentCareer().getStudent();
        return new CourseResult(e.getId(), student.getId(), fullName(student.getUser()),
                e.getCommission().getSubject().getName(), e.getCommission().getId(),
                values(grades, AssessmentType.MIDTERM), values(grades, AssessmentType.MAKEUP),
                e.getFinalGrade(), e.getStatus(), e.getAverage());
    }

    private static List<BigDecimal> values(List<Grade> grades, AssessmentType type) {
        return grades.stream().filter(g -> g.getExam().getType() == type)
                .sorted(Comparator.comparing(g -> g.getExam().getDate())).map(Grade::getValue).toList();
    }

    private static long count(List<Attendance> attendances, AttendanceStatus status) {
        return attendances.stream().filter(a -> a.getStatus() == status).count();
    }

    private static boolean isStaff(User user) {
        return user.getRoles().contains(Role.ADMIN) || user.getRoles().contains(Role.STAFF);
    }

    private static String fullName(User user) {
        return user.getLastName() + ", " + user.getName();
    }

    private static String join(List<BigDecimal> values) {
        return values.stream().map(BigDecimal::toPlainString).collect(Collectors.joining(" / "));
    }

    private static String csvField(String value) {
        return value.matches("(?s).*[\",\r\n].*") ? "\"" + value.replace("\"", "\"\"") + "\"" : value;
    }
}
