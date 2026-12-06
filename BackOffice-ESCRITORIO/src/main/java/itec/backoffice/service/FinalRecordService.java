package itec.backoffice.service;

import itec.backoffice.model.FinalRecord;
import itec.backoffice.model.Grade;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface FinalRecordService {

    /** Creates the FINAL exam of the commission together with its OPEN record. */
    FinalRecord create(Long commissionId, LocalDate date, String description);

    List<FinalRecord> list(Long commissionId);

    Grade registerFinalGrade(Long finalRecordId, Long enrollmentId, BigDecimal value);

    FinalRecord close(Long finalRecordId);

    FinalRecord reopen(Long finalRecordId, String reason);
}
