package itec.backoffice.controller;

import itec.backoffice.model.Attendance;
import itec.backoffice.model.AttendanceStatus;
import itec.backoffice.model.ClassSchedule;
import itec.backoffice.model.Commission;
import itec.backoffice.model.Enrollment;
import itec.backoffice.model.Role;
import itec.backoffice.security.Session;
import itec.backoffice.service.AttendanceService;
import itec.backoffice.service.AttendanceService.AttendanceHistory;
import itec.backoffice.service.AttendanceService.Mark;
import itec.backoffice.service.impl.AttendanceServiceImpl;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.ChoiceBoxTableCell;

import java.util.List;

import static itec.backoffice.controller.EnrollmentsController.column;
import static itec.backoffice.controller.EnrollmentsController.commissionLabel;
import static itec.backoffice.controller.EnrollmentsController.converter;
import static itec.backoffice.controller.EnrollmentsController.studentCareerLabel;

public class AttendanceController {

    /** One student of the class being marked; the status column edits it in place. */
    public static class MarkRow {
        private final Enrollment enrollment;
        private final ObjectProperty<AttendanceStatus> status = new SimpleObjectProperty<>(AttendanceStatus.PRESENT);

        MarkRow(Enrollment enrollment) {
            this.enrollment = enrollment;
        }
    }

    @FXML
    private ComboBox<Commission> commissionBox;
    @FXML
    private ComboBox<ClassSchedule> scheduleBox;
    @FXML
    private DatePicker datePicker;
    @FXML
    private Label commissionStatusLabel;
    @FXML
    private TableView<MarkRow> markTable;
    @FXML
    private TableColumn<MarkRow, String> studentColumn;
    @FXML
    private TableColumn<MarkRow, String> percentageColumn;
    @FXML
    private TableColumn<MarkRow, String> courseStatusColumn;
    @FXML
    private TableColumn<MarkRow, AttendanceStatus> markColumn;
    @FXML
    private Button registerButton;
    @FXML
    private Button closeButton;
    @FXML
    private Button reopenButton;
    @FXML
    private Label historyLabel;
    @FXML
    private TableView<Attendance> historyTable;
    @FXML
    private TableColumn<Attendance, String> dateColumn;
    @FXML
    private TableColumn<Attendance, String> historyStatusColumn;
    @FXML
    private TableColumn<Attendance, String> reasonColumn;
    @FXML
    private TableColumn<Attendance, String> certificateColumn;

    private final AttendanceService attendanceService = new AttendanceServiceImpl();
    private Enrollment historyEnrollment;

    @FXML
    private void initialize() {
        boolean teacher = Session.hasRole(Role.TEACHER);
        boolean staff = Session.hasRole(Role.ADMIN) || Session.hasRole(Role.STAFF);
        registerButton.setVisible(teacher);
        registerButton.setManaged(teacher);
        closeButton.setVisible(teacher);
        closeButton.setManaged(teacher);
        reopenButton.setVisible(staff);
        reopenButton.setManaged(staff);

        commissionBox.setConverter(converter(EnrollmentsController::commissionLabel));
        scheduleBox.setConverter(converter(s -> s.getDayOfWeek() + " (schedule #" + s.getId() + ")"));
        column(studentColumn, r -> studentCareerLabel(r.enrollment.getStudentCareer()));
        column(percentageColumn, r -> r.enrollment.getAttendancePercentage() == null ? ""
                : r.enrollment.getAttendancePercentage() + " %");
        column(courseStatusColumn, r -> r.enrollment.getStatus().name());
        markColumn.setCellValueFactory(cell -> cell.getValue().status);
        markColumn.setCellFactory(ChoiceBoxTableCell.forTableColumn(AttendanceStatus.PRESENT, AttendanceStatus.ABSENT));
        column(dateColumn, a -> a.getDate().toString());
        column(historyStatusColumn, a -> a.getStatus().name());
        column(reasonColumn, a -> a.getReason() == null ? "" : a.getReason());
        column(certificateColumn, a -> a.getCertificate() == null ? "" : a.getCertificate());
        Ui.run(attendanceService::commissions, list -> commissionBox.getItems().setAll(list));
    }

    @FXML
    private void onCommission() {
        Commission commission = commissionBox.getValue();
        if (commission == null) {
            return;
        }
        commissionStatusLabel.setText(commission.isAttendanceClosed() ? "Attendance closed" : "Attendance open");
        Ui.run(() -> attendanceService.schedules(commission.getId()), list -> scheduleBox.getItems().setAll(list));
        loadEnrollments(commission);
    }

    private void loadEnrollments(Commission commission) {
        Ui.run(() -> attendanceService.enrollments(commission.getId()),
                list -> markTable.getItems().setAll(list.stream().map(MarkRow::new).toList()));
    }

    @FXML
    private void onRegister() {
        ClassSchedule schedule = scheduleBox.getValue();
        if (schedule == null || datePicker.getValue() == null || markTable.getItems().isEmpty()) {
            Ui.error("Select a commission with students, a schedule and a date");
            return;
        }
        List<Mark> marks = markTable.getItems().stream()
                .map(r -> new Mark(r.enrollment.getId(), r.status.get())).toList();
        Ui.run(() -> attendanceService.register(schedule.getId(), datePicker.getValue(), marks), saved -> {
            Ui.info("Attendance registered (" + saved.size() + " students)");
            loadEnrollments(commissionBox.getValue());
        });
    }

    @FXML
    private void onHistory() {
        MarkRow row = markTable.getSelectionModel().getSelectedItem();
        if (row == null) {
            Ui.error("Select a student");
            return;
        }
        showHistory(row.enrollment);
    }

    private void showHistory(Enrollment enrollment) {
        Ui.run(() -> attendanceService.history(enrollment.getId()), this::render);
    }

    private void render(AttendanceHistory h) {
        historyEnrollment = h.enrollment();
        historyLabel.setText(studentCareerLabel(h.enrollment().getStudentCareer())
                + " | Classes held: " + h.classesHeld() + " | Present: " + h.present() + " | Absent: " + h.absent()
                + " | Justified: " + h.justified()
                + " | Percentage: " + (h.percentage() == null ? "-" : h.percentage() + " %")
                + " | Condition: " + h.condition());
        historyTable.getItems().setAll(h.attendances());
    }

    @FXML
    private void onJustify() {
        Attendance attendance = historyTable.getSelectionModel().getSelectedItem();
        if (attendance == null || attendance.getStatus() != AttendanceStatus.ABSENT) {
            Ui.error("Select an absence in the history");
            return;
        }
        Ui.ask("Reason for the justification (mandatory)").ifPresentOrElse(reason -> {
            String certificate = Ui.ask("Certificate reference (optional)").orElse(null);
            Ui.run(() -> attendanceService.justify(attendance.getId(), reason, certificate), saved -> {
                Ui.info("Absence justified");
                showHistory(historyEnrollment);
            });
        }, () -> Ui.error("A reason is required to justify an absence"));
    }

    @FXML
    private void onClose() {
        Commission commission = commissionBox.getValue();
        if (commission == null || !Ui.confirm("Close attendance of " + commissionLabel(commission) + "?")) {
            return;
        }
        Ui.run(() -> attendanceService.close(commission.getId()), list -> {
            Ui.info("Attendance closed");
            refreshCommissions();
        });
    }

    @FXML
    private void onReopen() {
        Commission commission = commissionBox.getValue();
        if (commission == null) {
            Ui.error("Select a commission");
            return;
        }
        Ui.ask("Reason for reopening attendance (mandatory)").ifPresentOrElse(reason ->
                Ui.run(() -> attendanceService.reopen(commission.getId(), reason), list -> {
                    Ui.info("Attendance reopened");
                    refreshCommissions();
                }), () -> Ui.error("A reason is required to reopen attendance"));
    }

    /** Reloads commissions so the closed flag is current, keeping the selection. */
    private void refreshCommissions() {
        Long selectedId = commissionBox.getValue().getId();
        Ui.run(attendanceService::commissions, list -> {
            commissionBox.getItems().setAll(list);
            // setValue fires onAction, which reloads schedules and students
            list.stream().filter(c -> c.getId().equals(selectedId)).findFirst().ifPresent(commissionBox::setValue);
        });
    }
}
