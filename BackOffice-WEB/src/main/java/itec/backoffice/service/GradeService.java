package itec.backoffice.service;

import itec.backoffice.model.AssessmentType;
import itec.backoffice.model.Exam;
import itec.backoffice.model.Grade;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface GradeService {

    Exam createExam(Long commissionId, AssessmentType type, LocalDate date, String description, Long makeupOfId);

    List<Exam> listExams(Long commissionId);

    Grade registerGrade(Long examId, Long enrollmentId, BigDecimal value);

    List<Grade> listGrades(Long examId);

    Grade modifyGrade(Long gradeId, BigDecimal value);
}
