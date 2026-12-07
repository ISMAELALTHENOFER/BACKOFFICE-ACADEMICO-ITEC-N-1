package itec.backoffice.service.impl;

import itec.backoffice.model.StudyPlan;
import itec.backoffice.model.Subject;
import itec.backoffice.model.SubjectStatus;
import itec.backoffice.repository.EnrollmentRepository;
import itec.backoffice.repository.StudyPlanRepository;
import itec.backoffice.repository.SubjectRepository;
import itec.backoffice.rule.PrerequisiteValidator;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SubjectServiceImplTest {

    private SubjectRepository subjects;
    private StudyPlanRepository plans;
    private SubjectServiceImpl service;

    @BeforeEach
    void setUp() {
        subjects = mock(SubjectRepository.class);
        plans = mock(StudyPlanRepository.class);
        PrerequisiteValidator validator = new PrerequisiteValidator(mock(EnrollmentRepository.class), subjects);
        service = new SubjectServiceImpl(subjects, plans, validator);
        when(subjects.save(any())).then(returnsFirstArg());
    }

    private Subject subject(long id) {
        Subject s = new Subject();
        s.setId(id);
        s.setStatus(SubjectStatus.ACTIVE);
        when(subjects.findById(id)).thenReturn(Optional.of(s));
        return s;
    }

    @Test
    void createSavesActiveSubject() {
        StudyPlan plan = new StudyPlan();
        when(plans.findById(1L)).thenReturn(Optional.of(plan));

        Subject created = service.create("MAT1", "Math", 1L, 1, 1);

        assertThat(created.getStatus()).isEqualTo(SubjectStatus.ACTIVE);
        assertThat(created.getStudyPlan()).isSameAs(plan);
        assertThat(created.getCode()).isEqualTo("MAT1");
    }

    @Test
    void createRejectsDuplicateCode() {
        when(subjects.existsByCode("MAT1")).thenReturn(true);

        assertThatThrownBy(() -> service.create("MAT1", "Math", 1L, 1, 1))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Ya existe una materia con ese código");
        verify(subjects, never()).save(any());
    }

    @Test
    void createRejectsMissingFields() {
        assertThatThrownBy(() -> service.create(" ", "Math", 1L, 1, 1)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void createRejectsUnknownStudyPlan() {
        when(plans.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create("MAT1", "Math", 9L, 1, 1))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Plan de estudios no encontrado");
    }

    @Test
    void updateRejectsUnknownSubject() {
        when(subjects.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(9L, "MAT1", "Math", 1L, 1, 1))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Materia no encontrada");
    }

    @Test
    void updateRejectsCodeUsedByAnotherSubject() {
        subject(1L);
        when(subjects.existsByCodeAndIdNot("MAT2", 1L)).thenReturn(true);

        assertThatThrownBy(() -> service.update(1L, "MAT2", "Math", 1L, 1, 1)).isInstanceOf(ConflictException.class);
    }

    @Test
    void updateChangesData() {
        Subject s = subject(1L);
        when(plans.findById(1L)).thenReturn(Optional.of(new StudyPlan()));

        service.update(1L, "MAT2", "Algebra", 1L, 2, 1);

        assertThat(s.getName()).isEqualTo("Algebra");
        assertThat(s.getYear()).isEqualTo(2);
        verify(subjects).save(s);
    }

    @Test
    void deactivateSetsInactiveStatus() {
        Subject s = subject(1L);

        service.deactivate(1L);

        assertThat(s.getStatus()).isEqualTo(SubjectStatus.INACTIVE);
        verify(subjects).save(s);
    }

    @Test
    void addPrerequisiteSavesIt() {
        Subject a = subject(1L);
        Subject b = subject(2L);

        service.addPrerequisite(1L, 2L);

        assertThat(a.getPrerequisites()).containsExactly(b);
        verify(subjects).save(a);
    }

    @Test
    void addPrerequisiteRejectsSelfReference() {
        subject(1L);

        assertThatThrownBy(() -> service.addPrerequisite(1L, 1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Una materia no puede ser correlativa de sí misma");
    }

    @Test
    void addPrerequisiteRejectsCycleOfAnyLength() {
        Subject a = subject(1L);
        Subject b = subject(2L);
        Subject c = subject(3L);
        b.getPrerequisites().add(a);
        c.getPrerequisites().add(b);

        // A requiring C would close A -> C -> B -> A
        assertThatThrownBy(() -> service.addPrerequisite(1L, 3L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("La correlativa genera un ciclo");
        assertThat(a.getPrerequisites()).isEmpty();
    }

    @Test
    void addPrerequisiteRejectsUnknownSubject() {
        subject(1L);
        when(subjects.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.addPrerequisite(1L, 9L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void removePrerequisiteDropsIt() {
        Subject a = subject(1L);
        Subject b = subject(2L);
        a.getPrerequisites().add(b);

        service.removePrerequisite(1L, 2L);

        assertThat(a.getPrerequisites()).isEmpty();
        verify(subjects).save(a);
    }
}
