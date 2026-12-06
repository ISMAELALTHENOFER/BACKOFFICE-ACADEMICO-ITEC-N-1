package itec.backoffice.service;

import itec.backoffice.model.Student;
import itec.backoffice.model.StudentCareer;
import itec.backoffice.model.StudyPlan;

import java.util.List;

public interface StudentService {

    /** Personal data of a new student or teacher (RN-04); stored in its User. */
    record PersonData(String username, String password, String name, String lastName,
                      String dni, String email, String phone) {
    }

    /** Editable personal data: DNI and username are not editable (US-ALU-03, US-PROF-02). */
    record PersonUpdate(String name, String lastName, String email, String phone) {
    }

    List<Student> list();

    Student get(Long id);

    Student getByDni(String dni);

    Student create(PersonData data);

    Student modify(Long id, PersonUpdate data);

    Student drop(Long id);

    StudentCareer enrollInCareer(Long studentId, Long studyPlanId, Integer enrollmentYear);

    List<StudentCareer> careers(Long studentId);

    /** Study plans offered in the career-enrollment picker. */
    List<StudyPlan> studyPlans();
}
