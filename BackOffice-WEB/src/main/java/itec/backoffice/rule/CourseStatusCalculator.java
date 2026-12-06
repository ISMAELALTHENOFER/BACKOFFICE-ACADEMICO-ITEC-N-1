package itec.backoffice.rule;

import itec.backoffice.model.AssessmentType;
import itec.backoffice.model.CourseStatus;
import itec.backoffice.model.Grade;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Course average and status rules (RN-19..22). */
@Component
public class CourseStatusCalculator {

    private static final BigDecimal PASS = new BigDecimal("6");
    private static final BigDecimal PROMOTION = new BigDecimal("8");
    private static final BigDecimal MIN_ATTENDANCE = new BigDecimal("70");

    /** Mean of effective course grades: a makeup replaces its midterm; finals are excluded. Null when no grades. */
    public BigDecimal average(List<Grade> grades) {
        Set<Long> replaced = grades.stream()
                .filter(g -> g.getExam().getType() == AssessmentType.MAKEUP)
                .map(g -> g.getExam().getMakeupOf().getId())
                .collect(Collectors.toSet());
        List<BigDecimal> effective = grades.stream()
                .filter(g -> g.getExam().getType() != AssessmentType.FINAL && !replaced.contains(g.getExam().getId()))
                .map(Grade::getValue)
                .toList();
        if (effective.isEmpty()) {
            return null;
        }
        return effective.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(effective.size()), 2, RoundingMode.HALF_UP);
    }

    public CourseStatus courseStatus(BigDecimal percentage, BigDecimal average) {
        if (average == null || percentage.compareTo(MIN_ATTENDANCE) < 0 || average.compareTo(PASS) < 0) {
            return CourseStatus.RETAKE;
        }
        return average.compareTo(PROMOTION) >= 0 ? CourseStatus.PROMOTED : CourseStatus.REGULAR;
    }

    public CourseStatus finalResult(BigDecimal value) {
        return value.compareTo(PASS) >= 0 ? CourseStatus.PASSED : CourseStatus.FAILED;
    }
}
