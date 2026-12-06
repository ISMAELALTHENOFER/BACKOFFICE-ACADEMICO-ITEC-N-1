package itec.backoffice.controller;

import itec.backoffice.model.AssessmentType;
import itec.backoffice.model.Commission;
import itec.backoffice.model.Enrollment;
import itec.backoffice.model.Exam;
import itec.backoffice.model.Grade;
import itec.backoffice.model.Role;
import itec.backoffice.model.User;
import itec.backoffice.security.Session;
import itec.backoffice.service.GradeService;
import itec.backoffice.service.impl.GradeServiceImpl;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/** Exams of a commission and their grades. */
public class GradesController {

    private final GradeService gradeService = new GradeServiceImpl();

    @FXML private ComboBox<Commission> commissionBox;
    @FXML private TableView<Exam> examTable;
    @FXML private ComboBox<AssessmentType> typeBox;
    @FXML private DatePicker examDate;
    @FXML private TextField descriptionField;
    @FXML private ComboBox<Exam> makeupOfBox;
    @FXML private Button createExamButton;
    @FXML private TableView<Grade> gradeTable;
    @FXML private ComboBox<Enrollment> enrollmentBox;
    @FXML private TextField gradeField;
    @FXML private Button registerButton;
    @FXML private Button modifyButton;

    @FXML
    private void initialize() {
        display(commissionBox, GradesController::commissionLabel);
        display(makeupOfBox, GradesController::examLabel);
        display(enrollmentBox, GradesController::studentName);
        typeBox.getItems().setAll(AssessmentType.PRACTICAL_ASSIGNMENT, AssessmentType.MIDTERM, AssessmentType.MAKEUP);
        makeupOfBox.setDisable(true);

        column(examTable, "ID", Exam::getId);
        column(examTable, "Type", Exam::getType);
        column(examTable, "Date", Exam::getDate);
        column(examTable, "Description", Exam::getDescription);
        column(examTable, "Makeup of", e -> e.getMakeupOf() == null ? "" : examLabel(e.getMakeupOf()));
        column(gradeTable, "Student", g -> studentName(g.getEnrollment()));
        column(gradeTable, "Grade", Grade::getValue);
        column(gradeTable, "Date", Grade::getDate);
        examTable.getSelectionModel().selectedItemProperty().addListener((obs, old, exam) -> loadGrades());

        boolean teacher = Session.hasRole(Role.TEACHER);
        createExamButton.setDisable(!teacher);
        registerButton.setDisable(!teacher);
        modifyButton.setDisable(!teacher);

        Ui.run(gradeService::commissions, commissionBox.getItems()::setAll);
    }

    @FXML
    private void onCommission() {
        Commission commission = commissionBox.getValue();
        if (commission == null) {
            return;
        }
        loadExams();
        Ui.run(() -> gradeService.enrollments(commission.getId()), enrollmentBox.getItems()::setAll);
    }

    @FXML
    private void onTypeChanged() {
        makeupOfBox.setDisable(typeBox.getValue() != AssessmentType.MAKEUP);
    }

    @FXML
    private void onCreateExam() {
        Commission commission = commissionBox.getValue();
        if (commission == null) {
            Ui.error("Select a commission");
            return;
        }
        Exam makeupOf = typeBox.getValue() == AssessmentType.MAKEUP ? makeupOfBox.getValue() : null;
        Ui.run(() -> gradeService.createExam(commission.getId(), typeBox.getValue(), examDate.getValue(),
                descriptionField.getText(), makeupOf == null ? null : makeupOf.getId()), exam -> {
            descriptionField.clear();
            loadExams();
        });
    }

    @FXML
    private void onRegisterGrade() {
        Exam exam = examTable.getSelectionModel().getSelectedItem();
        Enrollment enrollment = enrollmentBox.getValue();
        if (exam == null || enrollment == null) {
            Ui.error("Select an exam and a student");
            return;
        }
        parseGrade(gradeField.getText()).ifPresent(value -> Ui.run(
                () -> gradeService.registerGrade(exam.getId(), enrollment.getId(), value), grade -> {
                    gradeField.clear();
                    loadGrades();
                }));
    }

    @FXML
    private void onModifyGrade() {
        Grade selected = gradeTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Ui.error("Select a grade to modify");
            return;
        }
        parseGrade(gradeField.getText()).ifPresent(value -> {
            if (Ui.confirm("Change the grade of " + studentName(selected.getEnrollment()) + " from "
                    + selected.getValue() + " to " + value + "?")) {
                Ui.run(() -> gradeService.modifyGrade(selected.getId(), value), grade -> {
                    gradeField.clear();
                    loadGrades();
                });
            }
        });
    }

    private void loadExams() {
        Commission commission = commissionBox.getValue();
        Ui.run(() -> gradeService.listExams(commission.getId()), exams -> {
            examTable.getItems().setAll(exams);
            makeupOfBox.getItems().setAll(exams.stream().filter(e -> e.getType() == AssessmentType.MIDTERM).toList());
            gradeTable.getItems().clear();
        });
    }

    private void loadGrades() {
        Exam exam = examTable.getSelectionModel().getSelectedItem();
        if (exam == null) {
            gradeTable.getItems().clear();
            return;
        }
        Ui.run(() -> gradeService.listGrades(exam.getId()), gradeTable.getItems()::setAll);
    }

    // Shared with FinalRecordsController

    /** Parses "7,5" or "7.5"; shows an error and returns empty on bad input (range is checked by the service). */
    static Optional<BigDecimal> parseGrade(String text) {
        try {
            return Optional.of(new BigDecimal(text.trim().replace(',', '.')));
        } catch (RuntimeException e) {
            Ui.error("Enter a numeric grade between 0 and 10, e.g. 7.5");
            return Optional.empty();
        }
    }

    static String commissionLabel(Commission c) {
        return c.getSubject().getName() + " - " + c.getSemester().getYear() + "/" + c.getSemester().getNumber()
                + " (#" + c.getId() + ")";
    }

    static String studentName(Enrollment e) {
        User u = e.getStudentCareer().getStudent().getUser();
        return u.getLastName() + " " + u.getName();
    }

    private static String examLabel(Exam e) {
        return "#" + e.getId() + " " + e.getType() + " " + e.getDate();
    }

    static <T> void column(TableView<T> table, String title, Function<T, Object> value) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(c -> new SimpleStringProperty(Objects.toString(value.apply(c.getValue()), "")));
        table.getColumns().add(column);
    }

    static <T> void display(ComboBox<T> box, Function<T, String> label) {
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(T item) {
                return item == null ? "" : label.apply(item);
            }

            @Override
            public T fromString(String text) {
                return null;
            }
        });
    }
}
