package itec.backoffice.rule;

import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Subject;
import itec.backoffice.dao.EnrollmentJpaController;
import itec.backoffice.dao.SubjectJpaController;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PrerequisiteValidatorTest {

    private final EnrollmentJpaController enrollments = mock(EnrollmentJpaController.class);
    private final SubjectJpaController subjects = mock(SubjectJpaController.class);
    private final PrerequisiteValidator validator = new PrerequisiteValidator(enrollments, subjects);

    private static Subject subject(long id, Subject... prerequisites) {
        Subject s = new Subject();
        s.setId(id);
        s.setPrerequisites(Set.of(prerequisites));
        return s;
    }

    @Test
    void selfReferenceIsACycle() {
        Subject a = subject(1);
        assertThat(validator.createsCycle(a, a)).isTrue();
    }

    @Test
    void indirectCycleIsDetected() {
        Subject a = subject(1);
        Subject b = subject(2, a);
        Subject c = subject(3, b);
        // a -> c would close a -> c -> b -> a
        assertThat(validator.createsCycle(a, c)).isTrue();
        assertThat(validator.createsCycle(c, a)).isFalse();
    }

    @Test
    void missingListsOnlyPrerequisitesNotApproved() {
        Subject passed = subject(1);
        Subject pending = subject(2);
        when(subjects.findById(3L)).thenReturn(Optional.of(subject(3, passed, pending)));
        when(enrollments.existsByStudentCareerStudentIdAndCommissionSubjectIdAndStatusIn(eq(9L), eq(1L), any()))
                .thenReturn(true);

        assertThat(validator.missing(9L, 3L)).containsExactly(pending);
    }

    @Test
    void approvedMeansPassedOrPromoted() {
        when(subjects.findById(3L)).thenReturn(Optional.of(subject(3, subject(1))));
        validator.missing(9L, 3L);
        org.mockito.Mockito.verify(enrollments).existsByStudentCareerStudentIdAndCommissionSubjectIdAndStatusIn(
                9L, 1L, Set.of(CourseStatus.PASSED, CourseStatus.PROMOTED));
    }
}
