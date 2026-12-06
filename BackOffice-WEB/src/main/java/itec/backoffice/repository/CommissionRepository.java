package itec.backoffice.repository;

import itec.backoffice.model.Commission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface CommissionRepository extends JpaRepository<Commission, Long> {

    /** Every filter is optional: a null value does not restrict the result. */
    @Query("""
            select c from Commission c
            where (:subjectId is null or c.subject.id = :subjectId)
              and (:semesterId is null or c.semester.id = :semesterId)
              and (:teacherUserId is null or c.teacher.user.id = :teacherUserId)
            """)
    List<Commission> search(Long subjectId, Long semesterId, Long teacherUserId);
}
