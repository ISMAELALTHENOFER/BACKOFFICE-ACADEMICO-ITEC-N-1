package itec.backoffice.controller;

import itec.backoffice.model.Commission;
import itec.backoffice.model.Enrollment;
import itec.backoffice.model.StudentCareer;
import itec.backoffice.model.User;
import itec.backoffice.service.EnrollmentService;
import itec.backoffice.service.impl.EnrollmentServiceImpl;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.util.StringConverter;

import java.util.function.Function;

public class EnrollmentsController {

    @FXML
    private ComboBox<StudentCareer> studentCareerBox;
    @FXML
    private ComboBox<Commission> commissionBox;
    @FXML
    private TableView<Enrollment> enrollmentTable;
    @FXML
    private TableColumn<Enrollment, String> idColumn;
    @FXML
    private TableColumn<Enrollment, String> studentColumn;
    @FXML
    private TableColumn<Enrollment, String> commissionColumn;
    @FXML
    private TableColumn<Enrollment, String> statusColumn;
    @FXML
    private TableColumn<Enrollment, String> attendanceColumn;
    @FXML
    private TableColumn<Enrollment, String> enrolledAtColumn;

    private final EnrollmentService enrollmentService = new EnrollmentServiceImpl();

    @FXML
    private void initialize() {
        studentCareerBox.setConverter(converter(EnrollmentsController::studentCareerLabel));
        commissionBox.setConverter(converter(EnrollmentsController::commissionLabel));
        column(idColumn, e -> String.valueOf(e.getId()));
        column(studentColumn, e -> studentCareerLabel(e.getStudentCareer()));
        column(commissionColumn, e -> commissionLabel(e.getCommission()));
        column(statusColumn, e -> e.getStatus().name());
        column(attendanceColumn, e -> e.getAttendancePercentage() == null ? "" : e.getAttendancePercentage() + " %");
        column(enrolledAtColumn, e -> e.getEnrolledAt() == null ? "" : e.getEnrolledAt().toLocalDate().toString());
        Ui.run(enrollmentService::studentCareers, list -> studentCareerBox.getItems().setAll(list));
        Ui.run(enrollmentService::commissions, list -> commissionBox.getItems().setAll(list));
    }

    @FXML
    private void onEnroll() {
        StudentCareer studentCareer = studentCareerBox.getValue();
        Commission commission = commissionBox.getValue();
        if (studentCareer == null || commission == null) {
            Ui.error("Select a student career and a commission");
            return;
        }
        Ui.run(() -> enrollmentService.enroll(studentCareer.getId(), commission.getId()), e -> {
            Ui.info("Student enrolled");
            onListByCommission();
        });
    }

    @FXML
    private void onListByCommission() {
        Commission commission = commissionBox.getValue();
        if (commission == null) {
            Ui.error("Select a commission");
            return;
        }
        Ui.run(() -> enrollmentService.list(commission.getId(), null), list -> enrollmentTable.getItems().setAll(list));
    }

    @FXML
    private void onListByStudent() {
        StudentCareer studentCareer = studentCareerBox.getValue();
        if (studentCareer == null) {
            Ui.error("Select a student career");
            return;
        }
        Ui.run(() -> enrollmentService.list(null, studentCareer.getStudent().getId()),
                list -> enrollmentTable.getItems().setAll(list));
    }

    static String studentCareerLabel(StudentCareer sc) {
        User u = sc.getStudent().getUser();
        return u.getLastName() + ", " + u.getName() + " (" + u.getDni() + ") - " + sc.getCareer().getName();
    }

    static String commissionLabel(Commission c) {
        return "#" + c.getId() + " " + c.getSubject().getCode() + " " + c.getSubject().getName()
                + " - " + c.getSemester().getYear() + "/" + c.getSemester().getNumber();
    }

    static <T> StringConverter<T> converter(Function<T, String> label) {
        return new StringConverter<>() {
            @Override
            public String toString(T value) {
                return value == null ? "" : label.apply(value);
            }

            @Override
            public T fromString(String text) {
                return null;
            }
        };
    }

    static <S> void column(TableColumn<S, String> column, Function<S, String> value) {
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
    }
}
