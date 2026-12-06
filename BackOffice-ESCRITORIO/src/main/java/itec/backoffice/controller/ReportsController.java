package itec.backoffice.controller;

import itec.backoffice.model.Commission;
import itec.backoffice.model.Student;
import itec.backoffice.service.ReportService;
import itec.backoffice.service.ReportService.AtRiskStudent;
import itec.backoffice.service.ReportService.AttendanceRow;
import itec.backoffice.service.ReportService.CourseResult;
import itec.backoffice.service.impl.ReportServiceImpl;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

public class ReportsController {

    private final ReportService reportService = new ReportServiceImpl();

    @FXML private ComboBox<Commission> attendanceCommission;
    @FXML private Label attendanceMessage;
    @FXML private TableView<AttendanceRow> attendanceTable;
    @FXML private ComboBox<Student> performanceStudent;
    @FXML private Label performanceMessage;
    @FXML private TableView<CourseResult> performanceTable;
    @FXML private ComboBox<Commission> atRiskCommission;
    @FXML private Label atRiskMessage;
    @FXML private TableView<AtRiskStudent> atRiskTable;
    @FXML private ComboBox<Commission> recordBookCommission;
    @FXML private TableView<CourseResult> recordBookTable;

    @FXML
    private void initialize() {
        StringConverter<Commission> commissionText = converter(c -> c.getId() + " - " + c.getSubject().getName()
                + " (" + c.getSemester().getYear() + "/" + c.getSemester().getNumber() + ")");
        for (ComboBox<Commission> combo : List.of(attendanceCommission, atRiskCommission, recordBookCommission)) {
            combo.setConverter(commissionText);
        }
        performanceStudent.setConverter(converter(s -> s.getUser().getLastName() + ", " + s.getUser().getName()
                + " (" + s.getUser().getDni() + ")"));

        column(attendanceTable, "Student", AttendanceRow::student);
        column(attendanceTable, "Attendance %", r -> number(r.percentage()));
        column(attendanceTable, "Regular", r -> r.regular() ? "Yes" : "No");

        column(performanceTable, "Subject", CourseResult::subject);
        courseColumns(performanceTable);

        column(atRiskTable, "Student", AtRiskStudent::student);
        column(atRiskTable, "Attendance %", r -> number(r.attendancePercentage()));
        column(atRiskTable, "Average", r -> number(r.average()));
        column(atRiskTable, "Risks", r -> String.join(", ", r.risks()));

        column(recordBookTable, "Student", CourseResult::student);
        courseColumns(recordBookTable);

        Ui.run(reportService::commissions, commissions -> {
            attendanceCommission.getItems().setAll(commissions);
            atRiskCommission.getItems().setAll(commissions);
            recordBookCommission.getItems().setAll(commissions);
        });
        Ui.run(reportService::students, students -> performanceStudent.getItems().setAll(students));
    }

    @FXML
    private void onAttendance() {
        Commission commission = selected(attendanceCommission);
        if (commission != null) {
            Ui.run(() -> reportService.attendanceReport(commission.getId()), report -> {
                attendanceMessage.setText(Objects.requireNonNullElse(report.message(), ""));
                attendanceTable.getItems().setAll(report.rows());
            });
        }
    }

    @FXML
    private void onPerformance() {
        Student student = performanceStudent.getValue();
        if (student == null) {
            Ui.error("Select a student");
            return;
        }
        Ui.run(() -> reportService.performanceReport(student.getId()), report -> {
            performanceMessage.setText(Objects.requireNonNullElse(report.message(), ""));
            performanceTable.getItems().setAll(report.courses());
        });
    }

    @FXML
    private void onAtRisk() {
        Commission commission = selected(atRiskCommission);
        if (commission != null) {
            Ui.run(() -> reportService.atRiskStudents(commission.getId()), rows -> {
                atRiskMessage.setText(rows.isEmpty() ? "No students at risk" : "");
                atRiskTable.getItems().setAll(rows);
            });
        }
    }

    @FXML
    private void onRecordBook() {
        Commission commission = selected(recordBookCommission);
        if (commission != null) {
            Ui.run(() -> reportService.recordBook(commission.getId()), rows -> recordBookTable.getItems().setAll(rows));
        }
    }

    @FXML
    private void onExportCsv() {
        Commission commission = selected(recordBookCommission);
        if (commission == null) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export record book");
        chooser.setInitialFileName("record-book-" + commission.getId() + ".csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV files", "*.csv"));
        File file = chooser.showSaveDialog(recordBookTable.getScene().getWindow());
        if (file == null) {
            return;
        }
        Ui.run(() -> {
            try {
                Files.writeString(file.toPath(), reportService.exportRecordBookCsv(commission.getId()),
                        StandardCharsets.UTF_8);
                return file;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }, saved -> Ui.info("Record book exported to " + saved.getAbsolutePath()));
    }

    private static Commission selected(ComboBox<Commission> combo) {
        if (combo.getValue() == null) {
            Ui.error("Select a commission");
        }
        return combo.getValue();
    }

    private static void courseColumns(TableView<CourseResult> table) {
        column(table, "Midterms", r -> join(r.midterms()));
        column(table, "Makeups", r -> join(r.makeups()));
        column(table, "Final", r -> number(r.finalGrade()));
        column(table, "Status", r -> String.valueOf(r.status()));
        column(table, "Average", r -> number(r.average()));
    }

    private static <T> void column(TableView<T> table, String title, Function<T, String> value) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new SimpleStringProperty(value.apply(cell.getValue())));
        table.getColumns().add(column);
    }

    private static <T> StringConverter<T> converter(Function<T, String> text) {
        return new StringConverter<>() {
            @Override
            public String toString(T item) {
                return item == null ? "" : text.apply(item);
            }

            @Override
            public T fromString(String string) {
                return null;
            }
        };
    }

    private static String number(BigDecimal value) {
        return value == null ? "" : value.toPlainString();
    }

    private static String join(List<BigDecimal> values) {
        return values.stream().map(BigDecimal::toPlainString).collect(Collectors.joining(" / "));
    }
}
