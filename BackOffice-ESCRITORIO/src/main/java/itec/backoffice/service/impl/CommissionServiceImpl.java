package itec.backoffice.service.impl;

import itec.backoffice.dao.ClassScheduleJpaController;
import itec.backoffice.dao.CommissionJpaController;
import itec.backoffice.dao.Conexion;
import itec.backoffice.dao.SemesterJpaController;
import itec.backoffice.dao.SubjectJpaController;
import itec.backoffice.dao.TeacherJpaController;
import itec.backoffice.dao.TimeSlotJpaController;
import itec.backoffice.model.ClassSchedule;
import itec.backoffice.model.Commission;
import itec.backoffice.model.PersonStatus;
import itec.backoffice.model.Role;
import itec.backoffice.model.Semester;
import itec.backoffice.model.Subject;
import itec.backoffice.model.SubjectStatus;
import itec.backoffice.model.Teacher;
import itec.backoffice.model.TimeSlot;
import itec.backoffice.model.User;
import itec.backoffice.security.Session;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.CommissionService;
import itec.backoffice.service.NotFoundException;

import java.time.DayOfWeek;
import java.util.HashSet;
import java.util.List;

public class CommissionServiceImpl implements CommissionService {

    private final CommissionJpaController commissionDao;
    private final ClassScheduleJpaController classScheduleDao;
    private final SubjectJpaController subjectDao;
    private final SemesterJpaController semesterDao;
    private final TeacherJpaController teacherDao;
    private final TimeSlotJpaController timeSlotDao;

    public CommissionServiceImpl() {
        this(new CommissionJpaController(Conexion.getEmf()), new ClassScheduleJpaController(Conexion.getEmf()),
                new SubjectJpaController(Conexion.getEmf()), new SemesterJpaController(Conexion.getEmf()),
                new TeacherJpaController(Conexion.getEmf()), new TimeSlotJpaController(Conexion.getEmf()));
    }

    CommissionServiceImpl(CommissionJpaController commissionDao, ClassScheduleJpaController classScheduleDao,
                          SubjectJpaController subjectDao, SemesterJpaController semesterDao,
                          TeacherJpaController teacherDao, TimeSlotJpaController timeSlotDao) {
        this.commissionDao = commissionDao;
        this.classScheduleDao = classScheduleDao;
        this.subjectDao = subjectDao;
        this.semesterDao = semesterDao;
        this.teacherDao = teacherDao;
        this.timeSlotDao = timeSlotDao;
    }

    @Override
    public List<Commission> list(Long subjectId, Long semesterId) {
        requireRead();
        User user = Session.get();
        boolean staff = user.getRoles().contains(Role.ADMIN) || user.getRoles().contains(Role.STAFF);
        return commissionDao.search(subjectId, semesterId, staff ? null : user.getId());
    }

    @Override
    public Commission get(Long id) {
        requireRead();
        Commission commission = find(id);
        Session.requireCommissionTeacherOrStaff(commission);
        return commission;
    }

    @Override
    public Commission create(Long subjectId, Long semesterId, Long teacherId) {
        requireMutate();
        if (subjectId == null || semesterId == null || teacherId == null) {
            throw new BusinessRuleException("Subject, semester and teacher are required");
        }
        Subject subject = subjectDao.findById(subjectId)
                .orElseThrow(() -> new NotFoundException("Subject not found"));
        Semester semester = semesterDao.findById(semesterId)
                .orElseThrow(() -> new NotFoundException("Semester not found"));
        Teacher teacher = findTeacher(teacherId);
        requireActive(subject, teacher);
        Commission commission = new Commission();
        commission.setSubject(subject);
        commission.setSemester(semester);
        commission.setTeacher(teacher);
        commission.setAttendanceClosed(false);
        return commissionDao.save(commission);
    }

    @Override
    public ClassSchedule addSchedule(Long commissionId, DayOfWeek dayOfWeek, List<Long> timeSlotIds) {
        requireMutate();
        if (dayOfWeek == null || dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY) {
            throw new BusinessRuleException("Day must be from Monday to Friday");
        }
        if (timeSlotIds == null || timeSlotIds.isEmpty()) {
            throw new BusinessRuleException("At least one time slot is required");
        }
        Commission commission = find(commissionId);
        List<TimeSlot> slots = timeSlotDao.findAllById(timeSlotIds);
        if (slots.size() != new HashSet<>(timeSlotIds).size()) {
            throw new NotFoundException("Time slot not found");
        }
        ClassSchedule schedule = new ClassSchedule();
        schedule.setCommission(commission);
        schedule.setDayOfWeek(dayOfWeek);
        schedule.setTimeSlots(new HashSet<>(slots));
        return classScheduleDao.save(schedule);
    }

    @Override
    public Commission assignTeacher(Long commissionId, Long teacherId) {
        requireMutate();
        if (teacherId == null) {
            throw new BusinessRuleException("Teacher is required");
        }
        Commission commission = find(commissionId);
        Teacher teacher = findTeacher(teacherId);
        requireActive(commission.getSubject(), teacher);
        commission.setTeacher(teacher);
        return commissionDao.save(commission);
    }

    @Override
    public List<Teacher> teachers() {
        requireMutate();
        return teacherDao.findAll();
    }

    private Commission find(Long id) {
        return commissionDao.findById(id).orElseThrow(() -> new NotFoundException("Commission not found"));
    }

    private Teacher findTeacher(Long id) {
        return teacherDao.findById(id).orElseThrow(() -> new NotFoundException("Teacher not found"));
    }

    private static void requireRead() {
        Session.requireRole(Role.ADMIN, Role.STAFF, Role.TEACHER);
    }

    private static void requireMutate() {
        Session.requireRole(Role.ADMIN, Role.STAFF);
    }

    private static void requireActive(Subject subject, Teacher teacher) {
        if (subject.getStatus() != SubjectStatus.ACTIVE) {
            throw new BusinessRuleException("The subject is inactive");
        }
        if (teacher.getStatus() != PersonStatus.ACTIVE) {
            throw new BusinessRuleException("The teacher is inactive");
        }
    }
}
