package itec.backoffice.controller;

import itec.backoffice.model.Career;
import itec.backoffice.model.Semester;
import itec.backoffice.model.StudyPlan;
import itec.backoffice.model.TimeSlot;
import itec.backoffice.service.AcademicOfferService;
import itec.backoffice.service.impl.AcademicOfferServiceImpl;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.util.StringConverter;

import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.function.Function;

public class AcademicOfferController {

    private final AcademicOfferService service = new AcademicOfferServiceImpl();

    @FXML private TableView<Career> careerTable;
    @FXML private TableColumn<Career, Object> careerIdColumn;
    @FXML private TableColumn<Career, Object> careerNameColumn;
    @FXML private TextField careerNameField;

    @FXML private ComboBox<Career> planCareerCombo;
    @FXML private TableView<StudyPlan> planTable;
    @FXML private TableColumn<StudyPlan, Object> planIdColumn;
    @FXML private TableColumn<StudyPlan, Object> planCareerColumn;
    @FXML private TableColumn<StudyPlan, Object> planNameColumn;
    @FXML private TableColumn<StudyPlan, Object> planStartColumn;
    @FXML private TableColumn<StudyPlan, Object> planEndColumn;
    @FXML private TextField planNameField;
    @FXML private DatePicker planStartPicker;
    @FXML private DatePicker planEndPicker;

    @FXML private TableView<Semester> semesterTable;
    @FXML private TableColumn<Semester, Object> semesterIdColumn;
    @FXML private TableColumn<Semester, Object> semesterYearColumn;
    @FXML private TableColumn<Semester, Object> semesterNumberColumn;
    @FXML private TableColumn<Semester, Object> semesterStartColumn;
    @FXML private TableColumn<Semester, Object> semesterEndColumn;
    @FXML private TextField semesterYearField;
    @FXML private TextField semesterNumberField;
    @FXML private DatePicker semesterStartPicker;
    @FXML private DatePicker semesterEndPicker;

    @FXML private TableView<TimeSlot> slotTable;
    @FXML private TableColumn<TimeSlot, Object> slotNumberColumn;
    @FXML private TableColumn<TimeSlot, Object> slotStartColumn;
    @FXML private TableColumn<TimeSlot, Object> slotEndColumn;
    @FXML private TextField slotNumberField;
    @FXML private TextField slotStartField;
    @FXML private TextField slotEndField;

    @FXML
    private void initialize() {
        column(careerIdColumn, Career::getId);
        column(careerNameColumn, Career::getName);
        column(planIdColumn, StudyPlan::getId);
        column(planCareerColumn, p -> p.getCareer().getName());
        column(planNameColumn, StudyPlan::getName);
        column(planStartColumn, StudyPlan::getStartDate);
        column(planEndColumn, StudyPlan::getEndDate);
        column(semesterIdColumn, Semester::getId);
        column(semesterYearColumn, Semester::getYear);
        column(semesterNumberColumn, Semester::getNumber);
        column(semesterStartColumn, Semester::getStartDate);
        column(semesterEndColumn, Semester::getEndDate);
        column(slotNumberColumn, TimeSlot::getNumber);
        column(slotStartColumn, TimeSlot::getStartTime);
        column(slotEndColumn, TimeSlot::getEndTime);
        planCareerCombo.setConverter(converter(Career::getName));
        loadCareers();
        loadPlans();
        loadSemesters();
        loadSlots();
    }

    private void loadCareers() {
        Ui.run(service::listCareers, careers -> {
            careerTable.setItems(FXCollections.observableArrayList(careers));
            Career selected = planCareerCombo.getValue();
            planCareerCombo.setItems(FXCollections.observableArrayList(careers));
            careers.stream().filter(c -> selected != null && c.getId().equals(selected.getId()))
                    .findFirst().ifPresent(planCareerCombo::setValue);
        });
    }

    private void loadPlans() {
        Career career = planCareerCombo.getValue();
        Long careerId = career == null ? null : career.getId();
        Ui.run(() -> service.listStudyPlans(careerId), plans -> planTable.setItems(FXCollections.observableArrayList(plans)));
    }

    private void loadSemesters() {
        Ui.run(service::listSemesters, semesters -> semesterTable.setItems(FXCollections.observableArrayList(semesters)));
    }

    private void loadSlots() {
        Ui.run(service::listTimeSlots, slots -> slotTable.setItems(FXCollections.observableArrayList(slots)));
    }

    @FXML
    private void onCreateCareer() {
        String name = careerNameField.getText();
        Ui.run(() -> service.createCareer(name), career -> {
            careerNameField.clear();
            loadCareers();
        });
    }

    @FXML
    private void onPlanCareerChanged() {
        loadPlans();
    }

    @FXML
    private void onClearPlanCareer() {
        planCareerCombo.setValue(null);
    }

    @FXML
    private void onCreatePlan() {
        Career career = planCareerCombo.getValue();
        Long careerId = career == null ? null : career.getId();
        String name = planNameField.getText();
        Ui.run(() -> service.createStudyPlan(careerId, name, planStartPicker.getValue(), planEndPicker.getValue()),
                plan -> {
                    planNameField.clear();
                    planStartPicker.setValue(null);
                    planEndPicker.setValue(null);
                    loadPlans();
                });
    }

    @FXML
    private void onCreateSemester() {
        Integer year;
        Integer number;
        try {
            year = integer(semesterYearField);
            number = integer(semesterNumberField);
        } catch (NumberFormatException e) {
            Ui.error("Year and number must be whole numbers");
            return;
        }
        Ui.run(() -> service.createSemester(year, number, semesterStartPicker.getValue(), semesterEndPicker.getValue()),
                semester -> {
                    semesterYearField.clear();
                    semesterNumberField.clear();
                    semesterStartPicker.setValue(null);
                    semesterEndPicker.setValue(null);
                    loadSemesters();
                });
    }

    @FXML
    private void onCreateSlot() {
        Integer number;
        LocalTime start;
        LocalTime end;
        try {
            number = integer(slotNumberField);
            start = time(slotStartField);
            end = time(slotEndField);
        } catch (NumberFormatException | DateTimeParseException e) {
            Ui.error("Enter a whole number and times as HH:mm");
            return;
        }
        Ui.run(() -> service.createTimeSlot(number, start, end), slot -> {
            slotNumberField.clear();
            slotStartField.clear();
            slotEndField.clear();
            loadSlots();
        });
    }

    private static Integer integer(TextField field) {
        String text = field.getText().trim();
        return text.isEmpty() ? null : Integer.valueOf(text);
    }

    private static LocalTime time(TextField field) {
        String text = field.getText().trim();
        return text.isEmpty() ? null : LocalTime.parse(text);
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
