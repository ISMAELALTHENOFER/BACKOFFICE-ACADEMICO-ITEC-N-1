package itec.backoffice.controller;

import itec.backoffice.model.Teacher;
import itec.backoffice.service.TeacherService;
import itec.backoffice.service.impl.TeacherServiceImpl;
import javafx.fxml.FXML;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

import java.util.List;

import static itec.backoffice.controller.StudentsController.bind;
import static itec.backoffice.controller.StudentsController.fullName;
import static itec.backoffice.controller.StudentsController.personDialog;
import static itec.backoffice.controller.StudentsController.update;

public class TeachersController {

    @FXML
    private TableView<Teacher> table;
    @FXML
    private TableColumn<Teacher, String> dniColumn;
    @FXML
    private TableColumn<Teacher, String> lastNameColumn;
    @FXML
    private TableColumn<Teacher, String> nameColumn;
    @FXML
    private TableColumn<Teacher, String> emailColumn;
    @FXML
    private TableColumn<Teacher, String> statusColumn;

    private TeacherService service;

    @FXML
    private void initialize() {
        bind(dniColumn, t -> t.getUser().getDni());
        bind(lastNameColumn, t -> t.getUser().getLastName());
        bind(nameColumn, t -> t.getUser().getName());
        bind(emailColumn, t -> t.getUser().getEmail());
        bind(statusColumn, t -> t.getStatus().name());
        onRefresh();
    }

    @FXML
    private void onRefresh() {
        Ui.run(() -> service().list(), table.getItems()::setAll);
    }

    @FXML
    private void onNew() {
        personDialog("New teacher", null).ifPresent(data ->
                Ui.run(() -> service().create(data), t -> {
                    table.getItems().add(t);
                    Ui.info("Teacher created");
                }));
    }

    @FXML
    private void onModify() {
        Teacher selected = selected();
        if (selected != null) {
            personDialog("Modify teacher", selected.getUser()).ifPresent(data ->
                    Ui.run(() -> service().modify(selected.getId(), update(data)), this::replace));
        }
    }

    @FXML
    private void onDrop() {
        Teacher selected = selected();
        if (selected != null && Ui.confirm("Drop teacher " + fullName(selected.getUser()) + "?")) {
            Ui.run(() -> service().drop(selected.getId()), this::replace);
        }
    }

    // Built off the UI thread on first use: opening the DB connection may block or fail
    private synchronized TeacherService service() {
        if (service == null) {
            service = new TeacherServiceImpl();
        }
        return service;
    }

    private Teacher selected() {
        Teacher teacher = table.getSelectionModel().getSelectedItem();
        if (teacher == null) {
            Ui.error("Select a teacher first");
        }
        return teacher;
    }

    private void replace(Teacher teacher) {
        List<Teacher> items = table.getItems();
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId().equals(teacher.getId())) {
                items.set(i, teacher);
            }
        }
    }
}
