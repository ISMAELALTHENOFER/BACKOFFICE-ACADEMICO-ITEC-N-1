package itec.backoffice.controller;

import itec.backoffice.model.StudyPlan;
import itec.backoffice.model.Subject;
import itec.backoffice.service.AcademicOfferService;
import itec.backoffice.service.SubjectService;
import itec.backoffice.service.impl.AcademicOfferServiceImpl;
import itec.backoffice.service.impl.SubjectServiceImpl;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.util.StringConverter;

import java.util.List;
import java.util.function.Function;

public class SubjectsController {

    private final SubjectService subjectService = new SubjectServiceImpl();
    private final AcademicOfferService academicOfferService = new AcademicOfferServiceImpl();

    @FXML private TableView<Subject> subjectTable;
    @FXML private TableColumn<Subject, Object> codeColumn;
    @FXML private TableColumn<Subject, Object> nameColumn;
    @FXML private TableColumn<Subject, Object> planColumn;
    @FXML private TableColumn<Subject, Object> yearColumn;
    @FXML private TableColumn<Subject, Object> semesterColumn;
    @FXML private TableColumn<Subject, Object> statusColumn;
    @FXML private TextField codeField;
    @FXML private TextField nameField;
    @FXML private ComboBox<StudyPlan> planCombo;
    @FXML private TextField yearField;
    @FXML private TextField semesterField;
    @FXML private Button saveButton;
    @FXML private Label prerequisitesLabel;
    @FXML private ListView<Subject> prerequisiteList;
    @FXML private ComboBox<Subject> prerequisiteCombo;

    @FXML
    private void initialize() {
        column(codeColumn, Subject::getCode);
        column(nameColumn, Subject::getName);
        column(planColumn, s -> planText(s.getStudyPlan()));
        column(yearColumn, Subject::getYear);
        column(semesterColumn, Subject::getSemester);
        column(statusColumn, Subject::getStatus);
        planCombo.setConverter(converter(SubjectsController::planText));
        prerequisiteCombo.setConverter(converter(SubjectsController::subjectText));
        prerequisiteList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Subject item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : subjectText(item));
            }
        });
        subjectTable.getSelectionModel().selectedItemProperty().addListener((obs, old, selected) -> show(selected));
        Ui.run(() -> academicOfferService.listStudyPlans(null),
                plans -> planCombo.setItems(FXCollections.observableArrayList(plans)));
        loadSubjects();
    }

    private void loadSubjects() {
        Ui.run(subjectService::list, subjects -> {
            subjectTable.setItems(FXCollections.observableArrayList(subjects));
            prerequisiteCombo.setItems(FXCollections.observableArrayList(subjects));
        });
    }

    private void show(Subject subject) {
        if (subject == null) {
            clearForm();
            return;
        }
        codeField.setText(subject.getCode());
        nameField.setText(subject.getName());
        planCombo.getItems().stream().filter(p -> p.getId().equals(subject.getStudyPlan().getId()))
                .findFirst().ifPresent(planCombo::setValue);
        yearField.setText(String.valueOf(subject.getYear()));
        semesterField.setText(String.valueOf(subject.getSemester()));
        saveButton.setText("Save changes");
        prerequisitesLabel.setText("Prerequisites of " + subjectText(subject));
        Ui.run(() -> subjectService.prerequisites(subject.getId()), this::showPrerequisites);
    }

    private void showPrerequisites(List<Subject> prerequisites) {
        prerequisiteList.setItems(FXCollections.observableArrayList(prerequisites));
    }

    private void clearForm() {
        codeField.clear();
        nameField.clear();
        planCombo.setValue(null);
        yearField.clear();
        semesterField.clear();
        saveButton.setText("Create");
        prerequisitesLabel.setText("Prerequisites (select a subject)");
        prerequisiteList.getItems().clear();
    }

    @FXML
    private void onNew() {
        subjectTable.getSelectionModel().clearSelection();
        clearForm();
    }

    @FXML
    private void onSave() {
        Integer year;
        Integer semester;
        try {
            year = integer(yearField);
            semester = integer(semesterField);
        } catch (NumberFormatException e) {
            Ui.error("Year and semester must be whole numbers");
            return;
        }
        Subject selected = subjectTable.getSelectionModel().getSelectedItem();
        String code = codeField.getText();
        String name = nameField.getText();
        StudyPlan plan = planCombo.getValue();
        Long planId = plan == null ? null : plan.getId();
        Ui.run(() -> selected == null
                        ? subjectService.create(code, name, planId, year, semester)
                        : subjectService.update(selected.getId(), code, name, planId, year, semester),
                saved -> {
                    onNew();
                    loadSubjects();
                });
    }

    @FXML
    private void onDeactivate() {
        Subject selected = subjectTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Ui.error("Select a subject");
            return;
        }
        if (Ui.confirm("Deactivate " + subjectText(selected) + "?")) {
            Ui.run(() -> subjectService.deactivate(selected.getId()), saved -> loadSubjects());
        }
    }

    @FXML
    private void onAddPrerequisite() {
        Subject selected = subjectTable.getSelectionModel().getSelectedItem();
        Subject prerequisite = prerequisiteCombo.getValue();
        if (selected == null || prerequisite == null) {
            Ui.error("Select a subject and the prerequisite to add");
            return;
        }
        Ui.run(() -> subjectService.addPrerequisite(selected.getId(), prerequisite.getId()), this::showPrerequisites);
    }

    @FXML
    private void onRemovePrerequisite() {
        Subject selected = subjectTable.getSelectionModel().getSelectedItem();
        Subject prerequisite = prerequisiteList.getSelectionModel().getSelectedItem();
        if (selected == null || prerequisite == null) {
            Ui.error("Select a subject and the prerequisite to remove");
            return;
        }
        Ui.run(() -> subjectService.removePrerequisite(selected.getId(), prerequisite.getId()), this::showPrerequisites);
    }

    private static String planText(StudyPlan plan) {
        return plan == null ? "" : plan.getCareer().getName() + " - " + plan.getName();
    }

    private static String subjectText(Subject subject) {
        return subject.getCode() + " - " + subject.getName();
    }

    private static Integer integer(TextField field) {
        String text = field.getText().trim();
        return text.isEmpty() ? null : Integer.valueOf(text);
    }

    private static <T> void column(TableColumn<T, Object> column, Function<T, Object> value) {
        column.setCellValueFactory(cell -> new SimpleObjectProperty<>(value.apply(cell.getValue())));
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
}
