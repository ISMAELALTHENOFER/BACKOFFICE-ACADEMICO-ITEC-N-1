package itec.backoffice.service;

import itec.backoffice.model.Enrollment;

import java.util.List;

public interface EnrollmentService {

    Enrollment enroll(Long studentCareerId, Long commissionId);

    /** Exactly one filter is required. */
    List<Enrollment> list(Long commissionId, Long studentId);

    Enrollment get(Long id);
}
