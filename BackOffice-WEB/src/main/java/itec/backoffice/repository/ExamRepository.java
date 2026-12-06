package itec.backoffice.repository;

import itec.backoffice.model.AssessmentType;
import itec.backoffice.model.Exam;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExamRepository extends JpaRepository<Exam, Long> {

    List<Exam> findByCommissionId(Long commissionId);

    long countByCommissionIdAndType(Long commissionId, AssessmentType type);

    boolean existsByMakeupOfId(Long midtermId);
}
