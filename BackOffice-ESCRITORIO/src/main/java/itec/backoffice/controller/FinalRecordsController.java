package itec.backoffice.controller;

import itec.backoffice.model.Commission;
import itec.backoffice.model.Enrollment;
import itec.backoffice.model.FinalRecord;
import itec.backoffice.model.Grade;
import itec.backoffice.model.Role;
import itec.backoffice.security.Session;
import itec.backoffice.service.FinalRecordService;
import itec.backoffice.service.GradeService;
import itec.backoffice.service.impl.FinalRecordServiceImpl;
import itec.backoffice.service.impl.GradeServiceImpl;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

import static itec.backoffice.controller.GradesController.column;
import static itec.backoffice.controller.GradesController.display;
import static itec.backoffice.controller.GradesController.parseGrade;
import static itec.backoffice.controller.GradesController.studentName;

/** Final records of a commission: create, grade, close and reopen. */
public class FinalRecordsController {

    private final FinalRecordService finalRecordService = new FinalRecordServiceImpl();
    private final GradeService gradeService = new GradeServiceImpl();

    @FXML private ComboBox<Commission> commissionBox;
    @FXML private TableView<FinalRecord> recordTable;
    @FXML private DatePicker recordDate;
    @FXML private TextField descriptionField;
    @FXML private Button createButton;
    @FXML private Button closeButton;
    @FXML private Button reopenButton;
    @FXML private TableView<Grade> gradeTable;
    @FXML private ComboBox<Enrollment> enrollmentBox;
    @FXML private TextField gradeField;
    @FXML private Button registerButton;

    @FXML
    private void initialize() {
        display(commissionBox, GradesController::commissionLabel);
        display(enrollmentBox, e -> studentName(e) + " (" + e.getStatus() + ")");

        column(recordTable, "ID", FinalRecord::getId);
        column(recordTable, "Date", r -> r.getExam().getDate());
        column(recordTable, "Description", r -> r.getExam().getDescription());
        column(recordTable, "Status", FinalRecord::getStatus);
        column(recordTable, "Closed at", FinalRecord::getClosedAt);
        column(gradeTable, "Student", g -> studentName(g.getEnrollment()));
        column(gradeTable, "Final grade", Grade::getValue);
        column(gradeTable, "Date", Grade::getDate);
        recordTable.getSelectionModel().selectedItemProperty().addListener((obs, old, record) -> loadGrades());

        boolean teacher = Session.hasRole(Role.TEACHER);
        createButton.setDisable(!teacher);
        closeButton.setDisable(!teacher);
        registerButton.setDisable(!teacher);
        reopenButton.setDisable(!(Session.hasRole(Role.ADMIN) || Session.hasRole(Role.STAFF)));

        Ui.run(gradeService::commissions, commissionBox.getItems()::setAll);
    }

    @FXML
    private void onCommission() {
        Commission commission = commissionBox.getValue();
        if (commission == null) {
            return;
        }
        loadRecords();
        Ui.run(() -> gradeService.enrollments(commission.getId()), enrollmentBox.getItems()::setAll);
    }

    @FXML
    private void onCreate() {
        Commission commission = commissionBox.getValue();
        if (commission == null) {
            Ui.error("Select a commission");
            return;
        }
        Ui.run(() -> finalRecordService.create(commission.getId(), recordDate.getValue(), descriptionField.getText()),
                record -> {
                    descriptionField.clear();
                    loadRecords();
                });
    }

    @FXML
    private void onRegisterGrade() {
        FinalRecord record = recordTable.getSelectionModel().getSelectedItem();
        Enrollment enrollment = enrollmentBox.getValue();
        if (record == null || enrollment == null) {
            Ui.error("Select a final record and a student");
            return;
        }
        parseGrade(gradeField.getText()).ifPresent(value -> Ui.run(
                () -> finalRecordService.registerFinalGrade(record.getId(), enrollment.getId(), value), grade -> {
                    gradeField.clear();
                    loadGrades();
                }));
    }

    @FXML
    private void onClose() {
        FinalRecord record = recordTable.getSelectionModel().getSelectedItem();
        if (record == null) {
            Ui.error("Select a final record");
            return;
        }
        if (Ui.confirm("Close the final record? Final results will be stored for every graded student.")) {
            Ui.run(() -> finalRecordService.close(record.getId()), closed -> {
                Ui.info("Final record closed");
                loadRecords();
            });
        }
    }

    @FXML
    private void onReopen() {
        FinalRecord record = recordTable.getSelectionModel().getSelectedItem();
        if (record == null) {
            Ui.error("Select a final record");
            return;
        }
        Ui.ask("Reason for reopening the final record").ifPresentOrElse(
                reason -> Ui.run(() -> finalRecordService.reopen(record.getId(), reason), reopened -> {
                    Ui.info("Final record reopened");
                    loadRecords();
                }),
                () -> Ui.error("A reason is required to reopen a final record"));
    }

    private void loadRecords() {
        Commission commission = commissionBox.getValue();
        Ui.run(() -> finalRecordService.list(commission.getId()), records -> {
            recordTable.getItems().setAll(records);
            gradeTable.getItems().clear();
        });
    }

    private void loadGrades() {
        FinalRecord record = recordTable.getSelectionModel().getSelectedItem();
        if (record == null) {
            gradeTable.getItems().clear();
            return;
        }
        Ui.run(() -> gradeService.listGrades(record.getExam().getId()), gradeTable.getItems()::setAll);
    }
}
