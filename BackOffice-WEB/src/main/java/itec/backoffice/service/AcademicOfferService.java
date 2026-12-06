package itec.backoffice.service;

import itec.backoffice.model.Career;
import itec.backoffice.model.Semester;
import itec.backoffice.model.StudyPlan;
import itec.backoffice.model.TimeSlot;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Careers, study plans, semesters and time slots that make up the academic offer. */
public interface AcademicOfferService {

    List<Career> listCareers();

    Career createCareer(String name);

    /** All plans, or only the career's plans when careerId is not null. */
    List<StudyPlan> listStudyPlans(Long careerId);

    StudyPlan createStudyPlan(Long careerId, String name, LocalDate startDate, LocalDate endDate);

    List<Semester> listSemesters();

    Semester createSemester(Integer year, Integer number, LocalDate startDate, LocalDate endDate);

    List<TimeSlot> listTimeSlots();

    TimeSlot createTimeSlot(Integer number, LocalTime startTime, LocalTime endTime);
}
