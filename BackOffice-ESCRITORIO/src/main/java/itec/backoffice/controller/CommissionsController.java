package itec.backoffice.controller;

import itec.backoffice.model.Commission;
import itec.backoffice.model.Role;
import itec.backoffice.model.Semester;
import itec.backoffice.model.Subject;
import itec.backoffice.model.Teacher;
import itec.backoffice.model.TimeSlot;
import itec.backoffice.security.Session;
import itec.backoffice.service.AcademicOfferService;
import itec.backoffice.service.CommissionService;
import itec.backoffice.service.SubjectService;
import itec.backoffice.service.impl.AcademicOfferServiceImpl;
import itec.backoffice.service.impl.CommissionServiceImpl;
import itec.backoffice.service.impl.SubjectServiceImpl;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.DayOfWeek;
import java.util.List;
import java.util.function.Function;

public class CommissionsController {

    private final CommissionService commissionService = new CommissionServiceImpl();
    private final SubjectService subjectService = new SubjectServiceImpl();
    private final AcademicOfferService academicOfferService = new AcademicOfferServiceImpl();

    @FXML private ComboBox<Subject> subjectFilter;
    @FXML private ComboBox<Semester> semesterFilter;
    @FXML private TableView<Commission> commissionTable;
    @FXML private TableColumn<Commission, Object> idColumn;
    @FXML private TableColumn<Commission, Object> subjectColumn;
    @FXML private TableColumn<Commission, Object> semesterColumn;
    @FXML private TableColumn<Commission, Object> teacherColumn;
    @FXML private TableColumn<Commission, Object> attendanceColumn;
    @FXML private VBox managePane;
    @FXML private ComboBox<Subject> subjectCombo;
    @FXML private ComboBox<Semester> semesterCombo;
    @FXML private ComboBox<Teacher> teacherCombo;
    @FXML private ComboBox<Teacher> assignTeacherCombo;
    @FXML private ComboBox<DayOfWeek> dayCombo;
    @FXML private ListView<TimeSlot> slotList;

    @FXML
    private void initialize() {
        column(idColumn, Commission::getId);
        column(subjectColumn, c -> subjectText(c.getSubject()));
        column(semesterColumn, c -> semesterText(c.getSemester()));
        column(teacherColumn, c -> teacherText(c.getTeacher()));
        column(attendanceColumn, c -> c.isAttendanceClosed() ? "Yes" : "No");
        subjectFilter.setConverter(converter(CommissionsController::subjectText));
        subjectCombo.setConverter(converter(CommissionsController::subjectText));
        semesterFilter.setConverter(converter(CommissionsController::semesterText));
        semesterCombo.setConverter(converter(CommissionsController::semesterText));
        teacherCombo.setConverter(converter(CommissionsController::teacherText));
        assignTeacherCombo.setConverter(converter(CommissionsController::teacherText));
        dayCombo.setItems(FXCollections.observableArrayList(DayOfWeek.MONDAY, DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY));
        slotList.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        slotList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(TimeSlot item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null
                        : item.getNumber() + ": " + item.getStartTime() + " - " + item.getEndTime());
            }
        });

        Ui.run(subjectService::list, subjects -> {
            subjectFilter.setItems(FXCollections.observableArrayList(subjects));
            subjectCombo.setItems(FXCollections.observableArrayList(subjects));
        });
        Ui.run(academicOfferService::listSemesters, semesters -> {
            semesterFilter.setItems(FXCollections.observableArrayList(semesters));
            semesterCombo.setItems(FXCollections.observableArrayList(semesters));
        });

        // Teachers only consult their own commissions; management controls are for ADMIN and STAFF
        boolean staff = Session.hasRole(Role.ADMIN) || Session.hasRole(Role.STAFF);
        managePane.setVisible(staff);
        managePane.setManaged(staff);
        if (staff) {
            Ui.run(commissionService::teachers, teachers -> {
                teacherCombo.setItems(FXCollections.observableArrayList(teachers));
                assignTeacherCombo.setItems(FXCollections.observableArrayList(teachers));
            });
            Ui.run(academicOfferService::listTimeSlots, slots -> slotList.setItems(FXCollections.observableArrayList(slots)));
        }
        onSearch();
    }

    @FXML
    private void onSearch() {
        Subject subject = subjectFilter.getValue();
        Semester semester = semesterFilter.getValue();
        Long subjectId = subject == null ? null : subject.getId();
        Long semesterId = semester == null ? null : semester.getId();
        Ui.run(() -> commissionService.list(subjectId, semesterId),
                commissions -> commissionTable.setItems(FXCollections.observableArrayList(commissions)));
    }

    @FXML
    private void onClearFilters() {
        subjectFilter.setValue(null);
        semesterFilter.setValue(null);
        onSearch();
    }

    @FXML
    private void onCreate() {
        Long subjectId = subjectCombo.getValue() == null ? null : subjectCombo.getValue().getId();
        Long semesterId = semesterCombo.getValue() == null ? null : semesterCombo.getValue().getId();
        Long teacherId = teacherCombo.getValue() == null ? null : teacherCombo.getValue().getId();
        Ui.run(() -> commissionService.create(subjectId, semesterId, teacherId), created -> {
            subjectCombo.setValue(null);
            semesterCombo.setValue(null);
            teacherCombo.setValue(null);
            onSearch();
        });
    }

    @FXML
    private void onAssignTeacher() {
        Commission selected = commissionTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Ui.error("Select a commission");
            return;
        }
        Long teacherId = assignTeacherCombo.getValue() == null ? null : assignTeacherCombo.getValue().getId();
        Ui.run(() -> commissionService.assignTeacher(selected.getId(), teacherId), saved -> onSearch());
    }

    @FXML
    private void onAddSchedule() {
        Commission selected = commissionTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Ui.error("Select a commission");
            return;
        }
        DayOfWeek day = dayCombo.getValue();
        List<Long> slotIds = slotList.getSelectionModel().getSelectedItems().stream().map(TimeSlot::getId).toList();
        Ui.run(() -> commissionService.addSchedule(selected.getId(), day, slotIds), schedule -> {
            slotList.getSelectionModel().clearSelection();
            Ui.info("Schedule added");
        });
    }

    private static String subjectText(Subject subject) {
        return subject.getCode() + " - " + subject.getName();
    }

    private static String semesterText(Semester semester) {
        return semester.getYear() + " / " + semester.getNumber();
    }

    private static String teacherText(Teacher teacher) {
        return teacher.getUser().getLastName() + ", " + teacher.getUser().getName();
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
