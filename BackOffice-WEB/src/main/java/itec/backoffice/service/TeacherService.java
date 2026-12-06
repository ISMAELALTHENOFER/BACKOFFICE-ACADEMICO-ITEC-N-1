package itec.backoffice.service;

import itec.backoffice.model.Teacher;
import itec.backoffice.service.StudentService.PersonData;
import itec.backoffice.service.StudentService.PersonUpdate;

import java.util.List;

public interface TeacherService {

    List<Teacher> list();

    Teacher get(Long id);

    Teacher create(PersonData data);

    Teacher modify(Long id, PersonUpdate data);

    Teacher drop(Long id);
}
