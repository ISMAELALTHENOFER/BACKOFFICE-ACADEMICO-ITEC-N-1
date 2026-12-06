package itec.backoffice.repository;

import itec.backoffice.model.FinalRecord;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FinalRecordRepository extends JpaRepository<FinalRecord, Long> {

    Optional<FinalRecord> findByExamId(Long examId);

    List<FinalRecord> findByExamCommissionId(Long commissionId);
}
