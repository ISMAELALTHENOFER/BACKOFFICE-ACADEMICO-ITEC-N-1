package itec.backoffice.service.impl;

import itec.backoffice.dao.CareerJpaController;
import itec.backoffice.dao.Conexion;
import itec.backoffice.dao.SemesterJpaController;
import itec.backoffice.dao.StudyPlanJpaController;
import itec.backoffice.dao.TimeSlotJpaController;
import itec.backoffice.model.Career;
import itec.backoffice.model.Role;
import itec.backoffice.model.Semester;
import itec.backoffice.model.StudyPlan;
import itec.backoffice.model.TimeSlot;
import itec.backoffice.security.Session;
import itec.backoffice.service.AcademicOfferService;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.NotFoundException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public class AcademicOfferServiceImpl implements AcademicOfferService {

    private final CareerJpaController careerDao;
    private final StudyPlanJpaController studyPlanDao;
    private final SemesterJpaController semesterDao;
    private final TimeSlotJpaController timeSlotDao;

    public AcademicOfferServiceImpl() {
        this(new CareerJpaController(Conexion.getEmf()), new StudyPlanJpaController(Conexion.getEmf()),
                new SemesterJpaController(Conexion.getEmf()), new TimeSlotJpaController(Conexion.getEmf()));
    }

    AcademicOfferServiceImpl(CareerJpaController careerDao, StudyPlanJpaController studyPlanDao,
                             SemesterJpaController semesterDao, TimeSlotJpaController timeSlotDao) {
        this.careerDao = careerDao;
        this.studyPlanDao = studyPlanDao;
        this.semesterDao = semesterDao;
        this.timeSlotDao = timeSlotDao;
    }

    @Override
    public List<Career> listCareers() {
        Session.get();
        return careerDao.findAll();
    }

    @Override
    public Career createCareer(String name) {
        requireMutate();
        requireName(name);
        Career career = new Career();
        career.setName(name.trim());
        return careerDao.save(career);
    }

    @Override
    public List<StudyPlan> listStudyPlans(Long careerId) {
        Session.get();
        return careerId == null ? studyPlanDao.findAll() : studyPlanDao.findByCareerId(careerId);
    }

    @Override
    public StudyPlan createStudyPlan(Long careerId, String name, LocalDate startDate, LocalDate endDate) {
        requireMutate();
        requireName(name);
        if (careerId == null || startDate == null) {
            throw new BusinessRuleException("Career and start date are required");
        }
        if (endDate != null) {
            requireOrderedDates(startDate, endDate);
        }
        Career career = careerDao.findById(careerId)
                .orElseThrow(() -> new NotFoundException("Career not found"));
        StudyPlan plan = new StudyPlan();
        plan.setCareer(career);
        plan.setName(name.trim());
        plan.setStartDate(startDate);
        plan.setEndDate(endDate);
        return studyPlanDao.save(plan);
    }

    @Override
    public List<Semester> listSemesters() {
        Session.get();
        return semesterDao.findAll();
    }

    @Override
    public Semester createSemester(Integer year, Integer number, LocalDate startDate, LocalDate endDate) {
        requireMutate();
        if (year == null || number == null || startDate == null || endDate == null) {
            throw new BusinessRuleException("Year, number, start date and end date are required");
        }
        if (number != 1 && number != 2) {
            throw new BusinessRuleException("Semester number must be 1 or 2");
        }
        requireOrderedDates(startDate, endDate);
        if (semesterDao.existsByYearAndNumber(year, number)) {
            throw new ConflictException("A semester already exists for that year and number");
        }
        Semester semester = new Semester();
        semester.setYear(year);
        semester.setNumber(number);
        semester.setStartDate(startDate);
        semester.setEndDate(endDate);
        return semesterDao.save(semester);
    }

    @Override
    public List<TimeSlot> listTimeSlots() {
        Session.get();
        return timeSlotDao.findAll();
    }

    @Override
    public TimeSlot createTimeSlot(Integer number, LocalTime startTime, LocalTime endTime) {
        requireMutate();
        if (number == null || startTime == null || endTime == null) {
            throw new BusinessRuleException("Number, start time and end time are required");
        }
        if (!endTime.isAfter(startTime)) {
            throw new BusinessRuleException("End time must be after start time");
        }
        TimeSlot slot = new TimeSlot();
        slot.setNumber(number);
        slot.setStartTime(startTime);
        slot.setEndTime(endTime);
        return timeSlotDao.save(slot);
    }

    private static void requireMutate() {
        Session.requireRole(Role.ADMIN, Role.STAFF);
    }

    private static void requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new BusinessRuleException("Name is required");
        }
    }

    private static void requireOrderedDates(LocalDate startDate, LocalDate endDate) {
        if (!endDate.isAfter(startDate)) {
            throw new BusinessRuleException("End date must be after start date");
        }
    }
}
