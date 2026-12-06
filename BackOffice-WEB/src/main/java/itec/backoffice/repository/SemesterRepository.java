package itec.backoffice.repository;

import itec.backoffice.model.Semester;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SemesterRepository extends JpaRepository<Semester, Long> {

    boolean existsByYearAndNumber(Integer year, Integer number);
}
