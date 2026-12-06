package itec.backoffice.service;

import itec.backoffice.model.ClassSchedule;
import itec.backoffice.model.Commission;

import java.time.DayOfWeek;
import java.util.List;

public interface CommissionService {

    /** Optional filters; teachers only see their own commissions. */
    List<Commission> list(Long subjectId, Long semesterId);

    Commission get(Long id);

    Commission create(Long subjectId, Long semesterId, Long teacherId);

    ClassSchedule addSchedule(Long commissionId, DayOfWeek dayOfWeek, List<Long> timeSlotIds);

    /** Schedules of a commission ordered by weekday; teachers only for their own commissions. */
    List<ClassSchedule> schedules(Long commissionId);

    /** Assigns or replaces the commission's teacher. */
    Commission assignTeacher(Long commissionId, Long teacherId);
}
