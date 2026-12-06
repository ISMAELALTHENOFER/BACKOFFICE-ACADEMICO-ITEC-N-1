package itec.backoffice.repository;

import itec.backoffice.model.ClassSchedule;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClassScheduleRepository extends JpaRepository<ClassSchedule, Long> {

    /** Time slots are fetched eagerly: open-in-view is off and the controller maps them after the query. */
    @EntityGraph(attributePaths = "timeSlots")
    List<ClassSchedule> findByCommissionId(Long commissionId);
}
