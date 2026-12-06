package itec.backoffice.rule;

import itec.backoffice.model.Attendance;
import itec.backoffice.model.AttendanceStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RegularityCalculatorTest {

    private final RegularityCalculator calculator = new RegularityCalculator();

    private static List<Attendance> marks(int present, int justified, int absent) {
        List<Attendance> list = new ArrayList<>();
        for (int i = 0; i < present; i++) list.add(mark(AttendanceStatus.PRESENT));
        for (int i = 0; i < justified; i++) list.add(mark(AttendanceStatus.JUSTIFIED));
        for (int i = 0; i < absent; i++) list.add(mark(AttendanceStatus.ABSENT));
        return list;
    }

    private static Attendance mark(AttendanceStatus status) {
        Attendance a = new Attendance();
        a.setStatus(status);
        return a;
    }

    @Test
    void exactlySeventyPercentIsRegular() {
        BigDecimal pct = calculator.percentage(marks(7, 0, 3), 10);

        assertThat(pct).isEqualByComparingTo("70.00");
        assertThat(calculator.isRegular(pct)).isTrue();
    }

    @Test
    void sixtyNinePointNineIsNotRegular() {
        assertThat(calculator.isRegular(new BigDecimal("69.9"))).isFalse();
        assertThat(calculator.isRegular(new BigDecimal("69.99"))).isFalse();
    }

    @Test
    void justifiedAbsenceCountsAsPresent() {
        assertThat(calculator.percentage(marks(5, 2, 3), 10)).isEqualByComparingTo("70.00");
    }

    @Test
    void percentageIsRoundedHalfUpToTwoDecimals() {
        assertThat(calculator.percentage(marks(2, 0, 1), 3)).isEqualByComparingTo("66.67");
    }

    @Test
    void zeroClassesHeldMeansNoRecordsAndNotRegular() {
        assertThat(calculator.percentage(List.of(), 0)).isNull();
        assertThat(calculator.isRegular(null)).isFalse();
    }
}
