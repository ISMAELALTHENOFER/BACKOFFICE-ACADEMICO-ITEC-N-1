package itec.backoffice.service.impl;

import itec.backoffice.model.Career;
import itec.backoffice.model.Semester;
import itec.backoffice.model.StudyPlan;
import itec.backoffice.model.TimeSlot;
import itec.backoffice.repository.CareerRepository;
import itec.backoffice.repository.SemesterRepository;
import itec.backoffice.repository.StudyPlanRepository;
import itec.backoffice.repository.TimeSlotRepository;
import itec.backoffice.service.AcademicOfferService;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.NotFoundException;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Service
public class AcademicOfferServiceImpl implements AcademicOfferService {

    private final CareerRepository careerRepository;
    private final StudyPlanRepository studyPlanRepository;
    private final SemesterRepository semesterRepository;
    private final TimeSlotRepository timeSlotRepository;

    public AcademicOfferServiceImpl(CareerRepository careerRepository, StudyPlanRepository studyPlanRepository,
                                    SemesterRepository semesterRepository, TimeSlotRepository timeSlotRepository) {
        this.careerRepository = careerRepository;
        this.studyPlanRepository = studyPlanRepository;
        this.semesterRepository = semesterRepository;
        this.timeSlotRepository = timeSlotRepository;
    }

    @Override
    public List<Career> listCareers() {
        return careerRepository.findAll();
    }

    @Override
    public Career createCareer(String name) {
        requireName(name);
        Career career = new Career();
        career.setName(name.trim());
        return careerRepository.save(career);
    }

    @Override
    public List<StudyPlan> listStudyPlans(Long careerId) {
        return careerId == null ? studyPlanRepository.findAll() : studyPlanRepository.findByCareerId(careerId);
    }

    @Override
    public StudyPlan createStudyPlan(Long careerId, String name, LocalDate startDate, LocalDate endDate) {
        requireName(name);
        if (careerId == null || startDate == null) {
            throw new BusinessRuleException("La carrera y la fecha de inicio son obligatorias");
        }
        if (endDate != null) {
            requireOrderedDates(startDate, endDate);
        }
        Career career = careerRepository.findById(careerId)
                .orElseThrow(() -> new NotFoundException("Carrera no encontrada"));
        StudyPlan plan = new StudyPlan();
        plan.setCareer(career);
        plan.setName(name.trim());
        plan.setStartDate(startDate);
        plan.setEndDate(endDate);
        return studyPlanRepository.save(plan);
    }

    @Override
    public List<Semester> listSemesters() {
        return semesterRepository.findAll();
    }

    @Override
    public Semester createSemester(Integer year, Integer number, LocalDate startDate, LocalDate endDate) {
        if (year == null || number == null || startDate == null || endDate == null) {
            throw new BusinessRuleException("El año, el número, la fecha de inicio y la fecha de fin son obligatorios");
        }
        if (number != 1 && number != 2) {
            throw new BusinessRuleException("El número de cuatrimestre debe ser 1 o 2");
        }
        requireOrderedDates(startDate, endDate);
        if (semesterRepository.existsByYearAndNumber(year, number)) {
            throw new ConflictException("Ya existe un cuatrimestre para ese año y número");
        }
        Semester semester = new Semester();
        semester.setYear(year);
        semester.setNumber(number);
        semester.setStartDate(startDate);
        semester.setEndDate(endDate);
        return semesterRepository.save(semester);
    }

    @Override
    public List<TimeSlot> listTimeSlots() {
        return timeSlotRepository.findAll();
    }

    @Override
    public TimeSlot createTimeSlot(Integer number, LocalTime startTime, LocalTime endTime) {
        if (number == null || startTime == null || endTime == null) {
            throw new BusinessRuleException("El número, la hora de inicio y la hora de fin son obligatorios");
        }
        if (!endTime.isAfter(startTime)) {
            throw new BusinessRuleException("La hora de fin debe ser posterior a la hora de inicio");
        }
        TimeSlot slot = new TimeSlot();
        slot.setNumber(number);
        slot.setStartTime(startTime);
        slot.setEndTime(endTime);
        return timeSlotRepository.save(slot);
    }

    private static void requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new BusinessRuleException("El nombre es obligatorio");
        }
    }

    private static void requireOrderedDates(LocalDate startDate, LocalDate endDate) {
        if (!endDate.isAfter(startDate)) {
            throw new BusinessRuleException("La fecha de fin debe ser posterior a la fecha de inicio");
        }
    }
}
