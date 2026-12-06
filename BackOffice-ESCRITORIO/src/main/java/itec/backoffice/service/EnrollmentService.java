package itec.backoffice.service;

import itec.backoffice.model.Commission;
import itec.backoffice.model.Enrollment;
import itec.backoffice.model.StudentCareer;

import java.util.List;

public interface EnrollmentService {

    Enrollment enroll(Long studentCareerId, Long commissionId);

    /** Exactly one filter is required. */
    List<Enrollment> list(Long commissionId, Long studentId);

    Enrollment get(Long id);

    /** Picker data for the enrollment screen. */
    List<StudentCareer> studentCareers();

    List<Commission> commissions();
}
