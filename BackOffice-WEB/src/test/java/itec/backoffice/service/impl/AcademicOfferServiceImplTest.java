package itec.backoffice.service.impl;

import itec.backoffice.model.Career;
import itec.backoffice.model.Semester;
import itec.backoffice.model.StudyPlan;
import itec.backoffice.repository.CareerRepository;
import itec.backoffice.repository.SemesterRepository;
import itec.backoffice.repository.StudyPlanRepository;
import itec.backoffice.repository.TimeSlotRepository;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AcademicOfferServiceImplTest {

    private static final LocalDate MARCH = LocalDate.of(2026, 3, 1);
    private static final LocalDate JULY = LocalDate.of(2026, 7, 1);

    private CareerRepository careers;
    private SemesterRepository semesters;
    private AcademicOfferServiceImpl service;

    @BeforeEach
    void setUp() {
        careers = mock(CareerRepository.class);
        StudyPlanRepository plans = mock(StudyPlanRepository.class);
        semesters = mock(SemesterRepository.class);
        TimeSlotRepository slots = mock(TimeSlotRepository.class);
        service = new AcademicOfferServiceImpl(careers, plans, semesters, slots);
        when(careers.save(any())).then(returnsFirstArg());
        when(plans.save(any())).then(returnsFirstArg());
        when(semesters.save(any())).then(returnsFirstArg());
        when(slots.save(any())).then(returnsFirstArg());
    }

    @Test
    void createCareerRejectsBlankName() {
        assertThatThrownBy(() -> service.createCareer(" "))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("El nombre es obligatorio");
    }

    @Test
    void createCareerSavesName() {
        assertThat(service.createCareer("Software").getName()).isEqualTo("Software");
    }

    @Test
    void createStudyPlanRejectsUnknownCareer() {
        when(careers.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createStudyPlan(9L, "Plan 2026", MARCH, null))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Carrera no encontrada");
    }

    @Test
    void createStudyPlanRejectsEndBeforeStart() {
        assertThatThrownBy(() -> service.createStudyPlan(1L, "Plan 2026", JULY, MARCH))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void createStudyPlanLinksCareer() {
        Career career = new Career();
        when(careers.findById(1L)).thenReturn(Optional.of(career));

        StudyPlan plan = service.createStudyPlan(1L, "Plan 2026", MARCH, null);

        assertThat(plan.getCareer()).isSameAs(career);
    }

    @Test
    void createSemesterRejectsEndBeforeStart() {
        assertThatThrownBy(() -> service.createSemester(2026, 1, JULY, MARCH))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("La fecha de fin debe ser posterior a la fecha de inicio");
    }

    @Test
    void createSemesterRejectsNumberOtherThanOneOrTwo() {
        assertThatThrownBy(() -> service.createSemester(2026, 3, MARCH, JULY)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void createSemesterRejectsDuplicateYearAndNumber() {
        when(semesters.existsByYearAndNumber(2026, 1)).thenReturn(true);

        assertThatThrownBy(() -> service.createSemester(2026, 1, MARCH, JULY))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Ya existe un cuatrimestre para ese año y número");
    }

    @Test
    void createSemesterSavesValidRange() {
        Semester semester = service.createSemester(2026, 1, MARCH, JULY);

        assertThat(semester.getStartDate()).isEqualTo(MARCH);
        assertThat(semester.getEndDate()).isEqualTo(JULY);
    }

    @Test
    void createTimeSlotRejectsEndNotAfterStart() {
        assertThatThrownBy(() -> service.createTimeSlot(1, LocalTime.of(10, 0), LocalTime.of(10, 0)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("La hora de fin debe ser posterior a la hora de inicio");
    }
}
