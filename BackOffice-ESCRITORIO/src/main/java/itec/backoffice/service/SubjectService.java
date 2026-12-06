package itec.backoffice.service;

import itec.backoffice.model.Subject;

import java.util.List;

public interface SubjectService {

    List<Subject> list();

    Subject get(Long id);

    Subject create(String code, String name, Long studyPlanId, Integer year, Integer semester);

    Subject update(Long id, String code, String name, Long studyPlanId, Integer year, Integer semester);

    /** Logical drop: the subject stays with its history but becomes INACTIVE. */
    Subject deactivate(Long id);

    List<Subject> prerequisites(Long id);

    List<Subject> addPrerequisite(Long id, Long prerequisiteId);

    List<Subject> removePrerequisite(Long id, Long prerequisiteId);
}
