package itec.backoffice.controller;

import itec.backoffice.service.ReportService;
import itec.backoffice.service.ReportService.AcademicCourse;
import itec.backoffice.service.impl.ReportServiceImpl;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

public class MyStatusController {

    private final ReportService reportService = new ReportServiceImpl();

    @FXML private Label messageLabel;
    @FXML private TableView<AcademicCourse> coursesTable;

    @FXML
    private void initialize() {
        column("Career", AcademicCourse::career);
        column("Subject", c -> c.result().subject());
        column("Midterms", c -> join(c.result().midterms()));
        column("Makeups", c -> join(c.result().makeups()));
        column("Final", c -> number(c.result().finalGrade()));
        column("Average", c -> number(c.result().average()));
        column("Status", c -> String.valueOf(c.result().status()));
        column("Attendance %", c -> number(c.attendancePercentage()));
        column("Present", c -> String.valueOf(c.present()));
        column("Absent", c -> String.valueOf(c.absent()));
        column("Justified", c -> String.valueOf(c.justified()));
        Ui.run(reportService::myAcademicStatus, status -> {
            messageLabel.setText(Objects.requireNonNullElse(status.message(), ""));
            coursesTable.getItems().setAll(status.courses());
        });
    }

    private void column(String title, Function<AcademicCourse, String> value) {
        TableColumn<AcademicCourse, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new SimpleStringProperty(value.apply(cell.getValue())));
        coursesTable.getColumns().add(column);
    }

    private static String number(BigDecimal value) {
        return value == null ? "" : value.toPlainString();
    }

    private static String join(List<BigDecimal> values) {
        return values.stream().map(BigDecimal::toPlainString).collect(Collectors.joining(" / "));
    }
}
