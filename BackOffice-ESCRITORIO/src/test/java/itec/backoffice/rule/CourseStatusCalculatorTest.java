package itec.backoffice.rule;

import itec.backoffice.model.AssessmentType;
import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Exam;
import itec.backoffice.model.Grade;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CourseStatusCalculatorTest {

    private final CourseStatusCalculator calculator = new CourseStatusCalculator();

    private static Exam exam(long id, AssessmentType type, Exam makeupOf) {
        Exam e = new Exam();
        e.setId(id);
        e.setType(type);
        e.setMakeupOf(makeupOf);
        return e;
    }

    private static Grade grade(Exam exam, String value) {
        Grade g = new Grade();
        g.setExam(exam);
        g.setValue(new BigDecimal(value));
        return g;
    }

    private static BigDecimal d(String v) {
        return new BigDecimal(v);
    }

    @Test
    void averageEightIsPromotedAndSevenNineIsRegular() {
        assertThat(calculator.courseStatus(d("70"), d("8.0"))).isEqualTo(CourseStatus.PROMOTED);
        assertThat(calculator.courseStatus(d("70"), d("7.9"))).isEqualTo(CourseStatus.REGULAR);
    }

    @Test
    void averageSixIsRegularAndFiveNineIsRetake() {
        assertThat(calculator.courseStatus(d("100"), d("6.0"))).isEqualTo(CourseStatus.REGULAR);
        assertThat(calculator.courseStatus(d("100"), d("5.9"))).isEqualTo(CourseStatus.RETAKE);
    }

    @Test
    void attendanceSeventyIsEnoughAndSixtyNineNineIsRetake() {
        assertThat(calculator.courseStatus(d("70.00"), d("9"))).isEqualTo(CourseStatus.PROMOTED);
        assertThat(calculator.courseStatus(d("69.90"), d("9"))).isEqualTo(CourseStatus.RETAKE);
    }

    @Test
    void missingAverageIsRetake() {
        assertThat(calculator.courseStatus(d("100"), null)).isEqualTo(CourseStatus.RETAKE);
    }

    @Test
    void finalSixPassesAndFiveNineFails() {
        assertThat(calculator.finalResult(d("6.0"))).isEqualTo(CourseStatus.PASSED);
        assertThat(calculator.finalResult(d("5.9"))).isEqualTo(CourseStatus.FAILED);
    }

    @Test
    void makeupGradeReplacesMidtermAndFinalIsIgnored() {
        Exam midterm1 = exam(1, AssessmentType.MIDTERM, null);
        Exam midterm2 = exam(2, AssessmentType.MIDTERM, null);
        Exam makeup1 = exam(3, AssessmentType.MAKEUP, midterm1);
        Exam practical = exam(4, AssessmentType.PRACTICAL_ASSIGNMENT, null);
        Exam fin = exam(5, AssessmentType.FINAL, null);

        BigDecimal average = calculator.average(List.of(
                grade(midterm1, "2.0"), grade(midterm2, "8.0"), grade(makeup1, "7.0"),
                grade(practical, "9.0"), grade(fin, "1.0")));

        assertThat(average).isEqualByComparingTo("8.00");
        assertThat(average.scale()).isEqualTo(2);
    }

    @Test
    void averageOfNoGradesIsNull() {
        assertThat(calculator.average(List.of())).isNull();
    }
}
