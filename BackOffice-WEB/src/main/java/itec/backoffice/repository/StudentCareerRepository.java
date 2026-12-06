package itec.backoffice.repository;

import itec.backoffice.model.StudentCareer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudentCareerRepository extends JpaRepository<StudentCareer, Long> {

    boolean existsByStudentIdAndCareerId(Long studentId, Long careerId);

    List<StudentCareer> findByStudentId(Long studentId);
}
