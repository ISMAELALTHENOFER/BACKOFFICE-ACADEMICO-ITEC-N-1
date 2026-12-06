package itec.backoffice.rule;

import itec.backoffice.model.Attendance;
import itec.backoffice.model.AttendanceStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** Attendance percentage over classes held; JUSTIFIED counts as present; 70 % is regular (inclusive). */
@Component
public class RegularityCalculator {

    public static final BigDecimal THRESHOLD = BigDecimal.valueOf(70);

    /** Null when no class was held yet ("No records"). */
    public BigDecimal percentage(List<Attendance> attendances, int classesHeld) {
        if (classesHeld == 0) {
            return null;
        }
        long attended = attendances.stream().filter(a -> a.getStatus() != AttendanceStatus.ABSENT).count();
        return BigDecimal.valueOf(attended * 100)
                .divide(BigDecimal.valueOf(classesHeld), 2, RoundingMode.HALF_UP);
    }

    public boolean isRegular(BigDecimal percentage) {
        return percentage != null && percentage.compareTo(THRESHOLD) >= 0;
    }
}
