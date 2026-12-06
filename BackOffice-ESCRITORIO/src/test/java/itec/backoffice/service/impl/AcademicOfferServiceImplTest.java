package itec.backoffice.service.impl;

import itec.backoffice.dao.CareerJpaController;
import itec.backoffice.dao.SemesterJpaController;
import itec.backoffice.dao.StudyPlanJpaController;
import itec.backoffice.dao.TimeSlotJpaController;
import itec.backoffice.model.Career;
import itec.backoffice.model.Role;
import itec.backoffice.model.Semester;
import itec.backoffice.model.StudyPlan;
import itec.backoffice.model.User;
import itec.backoffice.security.Session;
import itec.backoffice.service.AccessDeniedException;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.NotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AcademicOfferServiceImplTest {

    private static final LocalDate MARCH = LocalDate.of(2026, 3, 1);
    private static final LocalDate JULY = LocalDate.of(2026, 7, 1);

    private CareerJpaController careers;
    private SemesterJpaController semesters;
    private AcademicOfferServiceImpl service;

    @BeforeEach
    void setUp() {
        careers = mock(CareerJpaController.class);
        StudyPlanJpaController plans = mock(StudyPlanJpaController.class);
        semesters = mock(SemesterJpaController.class);
        TimeSlotJpaController slots = mock(TimeSlotJpaController.class);
        service = new AcademicOfferServiceImpl(careers, plans, semesters, slots);
        when(careers.save(any())).then(returnsFirstArg());
        when(plans.save(any())).then(returnsFirstArg());
        when(semesters.save(any())).then(returnsFirstArg());
        when(slots.save(any())).then(returnsFirstArg());
        login(Role.STAFF);
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    private static void login(Role role) {
        User u = new User();
        u.setId(1L);
        u.setRoles(Set.of(role));
        Session.start(u);
    }

    @Test
    void createCareerRejectsTeacher() {
        login(Role.TEACHER);

        assertThatThrownBy(() -> service.createCareer("Software")).isInstanceOf(AccessDeniedException.class);
        verify(careers, never()).save(any());
    }

    @Test
    void createCareerRejectsBlankName() {
        assertThatThrownBy(() -> service.createCareer(" "))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Name is required");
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
                .hasMessage("Career not found");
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
                .hasMessage("End date must be after start date");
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
                .hasMessage("A semester already exists for that year and number");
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
                .hasMessage("End time must be after start time");
    }
}
