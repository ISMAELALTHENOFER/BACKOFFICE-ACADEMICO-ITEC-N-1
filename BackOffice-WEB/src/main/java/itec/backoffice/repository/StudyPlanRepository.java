package itec.backoffice.repository;

import itec.backoffice.model.StudyPlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudyPlanRepository extends JpaRepository<StudyPlan, Long> {

    List<StudyPlan> findByCareerId(Long careerId);
}
