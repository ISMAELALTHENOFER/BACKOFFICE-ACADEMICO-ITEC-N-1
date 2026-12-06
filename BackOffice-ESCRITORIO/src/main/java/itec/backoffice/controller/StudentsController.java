package itec.backoffice.controller;

import itec.backoffice.model.Student;
import itec.backoffice.model.StudentCareer;
import itec.backoffice.model.StudyPlan;
import itec.backoffice.model.User;
import itec.backoffice.service.StudentService;
import itec.backoffice.service.StudentService.PersonData;
import itec.backoffice.service.StudentService.PersonUpdate;
import itec.backoffice.service.impl.StudentServiceImpl;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import java.time.Year;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

public class StudentsController {

    @FXML
    private TextField dniField;
    @FXML
    private TableView<Student> table;
    @FXML
    private TableColumn<Student, String> dniColumn;
    @FXML
    private TableColumn<Student, String> lastNameColumn;
    @FXML
    private TableColumn<Student, String> nameColumn;
    @FXML
    private TableColumn<Student, String> emailColumn;
    @FXML
    private TableColumn<Student, String> statusColumn;

    private StudentService service;

    @FXML
    private void initialize() {
        bind(dniColumn, s -> s.getUser().getDni());
        bind(lastNameColumn, s -> s.getUser().getLastName());
        bind(nameColumn, s -> s.getUser().getName());
        bind(emailColumn, s -> s.getUser().getEmail());
        bind(statusColumn, s -> s.getStatus().name());
        Ui.run(() -> service().list(), table.getItems()::setAll);
    }

    @FXML
    private void onSearch() {
        String dni = dniField.getText().trim();
        if (dni.isEmpty()) {
            onShowAll();
            return;
        }
        Ui.run(() -> service().getByDni(dni), s -> table.getItems().setAll(s));
    }

    @FXML
    private void onShowAll() {
        dniField.clear();
        Ui.run(() -> service().list(), table.getItems()::setAll);
    }

    @FXML
    private void onNew() {
        personDialog("New student", null).ifPresent(data ->
                Ui.run(() -> service().create(data), s -> {
                    table.getItems().add(s);
                    Ui.info("Student created");
                }));
    }

    @FXML
    private void onModify() {
        Student selected = selected();
        if (selected == null) {
            return;
        }
        personDialog("Modify student", selected.getUser()).ifPresent(data ->
                Ui.run(() -> service().modify(selected.getId(), update(data)), this::replace));
    }

    @FXML
    private void onDrop() {
        Student selected = selected();
        if (selected != null && Ui.confirm("Drop student " + fullName(selected.getUser()) + "?")) {
            Ui.run(() -> service().drop(selected.getId()), this::replace);
        }
    }

    @FXML
    private void onEnroll() {
        Student selected = selected();
        if (selected == null) {
            return;
        }
        Ui.run(() -> service().studyPlans(), plans -> enrollDialog(plans).ifPresent(choice ->
                Ui.run(() -> service().enrollInCareer(selected.getId(), choice.plan().getId(), choice.year()),
                        sc -> Ui.info("Enrolled in " + sc.getCareer().getName()))));
    }

    @FXML
    private void onCareers() {
        Student selected = selected();
        if (selected == null) {
            return;
        }
        Ui.run(() -> service().careers(selected.getId()), careers -> Ui.info(careers.isEmpty()
                ? "The student is not enrolled in any career"
                : careers.stream().map(StudentsController::describe).collect(Collectors.joining("\n"))));
    }

    // Built off the UI thread on first use: opening the DB connection may block or fail
    private synchronized StudentService service() {
        if (service == null) {
            service = new StudentServiceImpl();
        }
        return service;
    }

    private Student selected() {
        Student student = table.getSelectionModel().getSelectedItem();
        if (student == null) {
            Ui.error("Select a student first");
        }
        return student;
    }

    private void replace(Student student) {
        List<Student> items = table.getItems();
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId().equals(student.getId())) {
                items.set(i, student);
            }
        }
    }

    private static String describe(StudentCareer sc) {
        return sc.getCareer().getName() + " - " + sc.getStudyPlan().getName() + " (" + sc.getEnrollmentYear() + ")";
    }

    private record Enrollment(StudyPlan plan, Integer year) {
    }

    private static Optional<Enrollment> enrollDialog(List<StudyPlan> plans) {
        ComboBox<StudyPlan> plan = new ComboBox<>();
        plan.getItems().setAll(plans);
        plan.setCellFactory(list -> new PlanCell());
        plan.setButtonCell(new PlanCell());
        TextField year = new TextField(String.valueOf(Year.now().getValue()));
        GridPane grid = grid();
        grid.addRow(0, new Label("Study plan"), plan);
        grid.addRow(1, new Label("Enrollment year"), year);
        Dialog<Enrollment> dialog = dialog("Enroll in career", grid);
        dialog.setResultConverter(button -> {
            if (button != ButtonType.OK) {
                return null;
            }
            if (plan.getValue() == null || !year.getText().trim().matches("\\d{4}")) {
                Ui.error("Select a study plan and enter a 4-digit year");
                return null;
            }
            return new Enrollment(plan.getValue(), Integer.valueOf(year.getText().trim()));
        });
        return dialog.showAndWait();
    }

    private static final class PlanCell extends ListCell<StudyPlan> {
        @Override
        protected void updateItem(StudyPlan item, boolean empty) {
            super.updateItem(item, empty);
            setText(empty || item == null ? null : item.getCareer().getName() + " - " + item.getName());
        }
    }

    /** Shared with TeachersController. With an existing user only the editable fields are enabled. */
    static Optional<PersonData> personDialog(String title, User existing) {
        TextField username = new TextField();
        PasswordField password = new PasswordField();
        TextField dni = new TextField();
        TextField name = new TextField();
        TextField lastName = new TextField();
        TextField email = new TextField();
        TextField phone = new TextField();
        if (existing != null) {
            username.setText(existing.getUsername());
            dni.setText(existing.getDni());
            name.setText(existing.getName());
            lastName.setText(existing.getLastName());
            email.setText(existing.getEmail());
            phone.setText(existing.getPhone());
            username.setDisable(true);
            password.setDisable(true);
            dni.setDisable(true);
        }
        GridPane grid = grid();
        grid.addRow(0, new Label("Username"), username);
        grid.addRow(1, new Label("Password"), password);
        grid.addRow(2, new Label("DNI"), dni);
        grid.addRow(3, new Label("Name"), name);
        grid.addRow(4, new Label("Last name"), lastName);
        grid.addRow(5, new Label("Email"), email);
        grid.addRow(6, new Label("Phone"), phone);
        Dialog<PersonData> dialog = dialog(title, grid);
        dialog.setResultConverter(button -> button != ButtonType.OK ? null : new PersonData(
                username.getText().trim(), password.getText(), name.getText().trim(), lastName.getText().trim(),
                dni.getText().trim(), email.getText().trim(), phone.getText().trim()));
        return dialog.showAndWait();
    }

    static PersonUpdate update(PersonData data) {
        return new PersonUpdate(data.name(), data.lastName(), data.email(), data.phone());
    }

    static String fullName(User user) {
        return user.getName() + " " + user.getLastName();
    }

    static <T> void bind(TableColumn<T, String> column, Function<T, String> value) {
        column.setCellValueFactory(cell -> new SimpleStringProperty(value.apply(cell.getValue())));
    }

    private static GridPane grid() {
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        return grid;
    }

    private static <R> Dialog<R> dialog(String title, GridPane content) {
        Dialog<R> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        return dialog;
    }
}
