package itec.backoffice.service;

import itec.backoffice.model.ClassSchedule;
import itec.backoffice.model.Commission;
import itec.backoffice.model.Teacher;

import java.time.DayOfWeek;
import java.util.List;

public interface CommissionService {

    /** Optional filters; teachers only see their own commissions. */
    List<Commission> list(Long subjectId, Long semesterId);

    Commission get(Long id);

    Commission create(Long subjectId, Long semesterId, Long teacherId);

    ClassSchedule addSchedule(Long commissionId, DayOfWeek dayOfWeek, List<Long> timeSlotIds);

    /** Assigns or replaces the commission's teacher. */
    Commission assignTeacher(Long commissionId, Long teacherId);

    /** Teachers offered by the commission pickers. */
    List<Teacher> teachers();
}
