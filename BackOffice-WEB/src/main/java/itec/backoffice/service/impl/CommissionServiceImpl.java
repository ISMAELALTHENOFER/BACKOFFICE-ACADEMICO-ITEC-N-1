package itec.backoffice.service.impl;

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
import itec.backoffice.repository.ClassScheduleRepository;
import itec.backoffice.repository.CommissionRepository;
import itec.backoffice.repository.SemesterRepository;
import itec.backoffice.repository.SubjectRepository;
import itec.backoffice.repository.TeacherRepository;
import itec.backoffice.repository.TimeSlotRepository;
import itec.backoffice.security.Authorizer;
import itec.backoffice.security.CurrentUser;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.CommissionService;
import itec.backoffice.service.NotFoundException;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

@Service
public class CommissionServiceImpl implements CommissionService {

    private final CommissionRepository commissionRepository;
    private final ClassScheduleRepository classScheduleRepository;
    private final SubjectRepository subjectRepository;
    private final SemesterRepository semesterRepository;
    private final TeacherRepository teacherRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final CurrentUser currentUser;
    private final Authorizer authorizer;

    public CommissionServiceImpl(CommissionRepository commissionRepository,
                                 ClassScheduleRepository classScheduleRepository,
                                 SubjectRepository subjectRepository, SemesterRepository semesterRepository,
                                 TeacherRepository teacherRepository, TimeSlotRepository timeSlotRepository,
                                 CurrentUser currentUser, Authorizer authorizer) {
        this.commissionRepository = commissionRepository;
        this.classScheduleRepository = classScheduleRepository;
        this.subjectRepository = subjectRepository;
        this.semesterRepository = semesterRepository;
        this.teacherRepository = teacherRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.currentUser = currentUser;
        this.authorizer = authorizer;
    }

    @Override
    public List<Commission> list(Long subjectId, Long semesterId) {
        User user = currentUser.get();
        boolean staff = user.getRoles().contains(Role.ADMIN) || user.getRoles().contains(Role.STAFF);
        return commissionRepository.search(subjectId, semesterId, staff ? null : user.getId());
    }

    @Override
    public Commission get(Long id) {
        Commission commission = find(id);
        authorizer.requireCommissionTeacherOrStaff(commission);
        return commission;
    }

    @Override
    public Commission create(Long subjectId, Long semesterId, Long teacherId) {
        if (subjectId == null || semesterId == null || teacherId == null) {
            throw new BusinessRuleException("La materia, el cuatrimestre y el profesor son obligatorios");
        }
        Subject subject = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new NotFoundException("Materia no encontrada"));
        Semester semester = semesterRepository.findById(semesterId)
                .orElseThrow(() -> new NotFoundException("Cuatrimestre no encontrado"));
        Teacher teacher = findTeacher(teacherId);
        requireActive(subject, teacher);
        Commission commission = new Commission();
        commission.setSubject(subject);
        commission.setSemester(semester);
        commission.setTeacher(teacher);
        commission.setAttendanceClosed(false);
        return commissionRepository.save(commission);
    }

    @Override
    public ClassSchedule addSchedule(Long commissionId, DayOfWeek dayOfWeek, List<Long> timeSlotIds) {
        if (dayOfWeek == null || dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY) {
            throw new BusinessRuleException("El día debe ser de lunes a viernes");
        }
        if (timeSlotIds == null || timeSlotIds.isEmpty()) {
            throw new BusinessRuleException("Debe indicar al menos un módulo horario");
        }
        Commission commission = find(commissionId);
        List<TimeSlot> slots = timeSlotRepository.findAllById(timeSlotIds);
        if (slots.size() != new HashSet<>(timeSlotIds).size()) {
            throw new NotFoundException("Módulo horario no encontrado");
        }
        ClassSchedule schedule = new ClassSchedule();
        schedule.setCommission(commission);
        schedule.setDayOfWeek(dayOfWeek);
        schedule.setTimeSlots(new HashSet<>(slots));
        return classScheduleRepository.save(schedule);
    }

    @Override
    public List<ClassSchedule> schedules(Long commissionId) {
        authorizer.requireCommissionTeacherOrStaff(find(commissionId));
        return classScheduleRepository.findByCommissionId(commissionId).stream()
                .sorted(Comparator.comparing(ClassSchedule::getDayOfWeek))
                .toList();
    }

    @Override
    public Commission assignTeacher(Long commissionId, Long teacherId) {
        if (teacherId == null) {
            throw new BusinessRuleException("El profesor es obligatorio");
        }
        Commission commission = find(commissionId);
        Teacher teacher = findTeacher(teacherId);
        requireActive(commission.getSubject(), teacher);
        commission.setTeacher(teacher);
        return commissionRepository.save(commission);
    }

    private Commission find(Long id) {
        return commissionRepository.findById(id).orElseThrow(() -> new NotFoundException("Comisión no encontrada"));
    }

    private Teacher findTeacher(Long id) {
        return teacherRepository.findById(id).orElseThrow(() -> new NotFoundException("Profesor no encontrado"));
    }

    private static void requireActive(Subject subject, Teacher teacher) {
        if (subject.getStatus() != SubjectStatus.ACTIVE) {
            throw new BusinessRuleException("La materia está inactiva");
        }
        if (teacher.getStatus() != PersonStatus.ACTIVE) {
            throw new BusinessRuleException("El profesor está inactivo");
        }
    }
}
