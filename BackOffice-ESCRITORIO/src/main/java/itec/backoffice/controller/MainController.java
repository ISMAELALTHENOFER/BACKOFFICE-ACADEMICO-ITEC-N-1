package itec.backoffice.controller;

import itec.backoffice.BackOffice;
import itec.backoffice.model.Role;
import itec.backoffice.model.User;
import itec.backoffice.security.Session;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/** Main window: menu filtered by role (services still check roles on every operation). */
public class MainController {

    private static final Logger LOG = Logger.getLogger(MainController.class.getName());
    private static final Set<Role> MANAGEMENT = Set.of(Role.ADMIN, Role.STAFF);
    private static final Set<Role> ACADEMIC = Set.of(Role.ADMIN, Role.STAFF, Role.TEACHER);

    private record Screen(String title, String fxml, Set<Role> roles) {
    }

    private static final List<Screen> SCREENS = List.of(
            new Screen("Users", "users.fxml", MANAGEMENT),
            new Screen("Students", "students.fxml", MANAGEMENT),
            new Screen("Teachers", "teachers.fxml", MANAGEMENT),
            new Screen("Academic offer", "academic-offer.fxml", MANAGEMENT),
            new Screen("Subjects", "subjects.fxml", MANAGEMENT),
            new Screen("Commissions", "commissions.fxml", ACADEMIC),
            new Screen("Enrollments", "enrollments.fxml", MANAGEMENT),
            new Screen("Attendance", "attendance.fxml", ACADEMIC),
            new Screen("Exams and grades", "grades.fxml", ACADEMIC),
            new Screen("Final records", "final-records.fxml", ACADEMIC),
            new Screen("Reports", "reports.fxml", ACADEMIC),
            new Screen("Audit log", "audit.fxml", MANAGEMENT),
            new Screen("My academic status", "my-status.fxml", Set.of(Role.STUDENT)));

    @FXML private BorderPane root;
    @FXML private VBox menu;
    @FXML private Label userLabel;

    @FXML
    private void initialize() {
        User user = Session.get();
        userLabel.setText(user.getName() + " " + user.getLastName() + " ("
                + user.getRoles().stream().map(Role::name).sorted().collect(Collectors.joining(", ")) + ")");
        for (Screen screen : SCREENS) {
            if (screen.roles().stream().anyMatch(user.getRoles()::contains)) {
                Button button = new Button(screen.title());
                button.setMaxWidth(Double.MAX_VALUE);
                button.setOnAction(e -> open(screen));
                menu.getChildren().add(button);
            }
        }
    }

    private void open(Screen screen) {
        try {
            root.setCenter(FXMLLoader.load(BackOffice.class.getResource("view/" + screen.fxml())));
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "Could not load " + screen.fxml(), e);
            Ui.error("Could not open " + screen.title());
        }
    }

    @FXML
    private void onLogout() {
        Session.clear();
        try {
            Stage stage = (Stage) root.getScene().getWindow();
            stage.setScene(new Scene(FXMLLoader.load(BackOffice.class.getResource("view/login.fxml"))));
            stage.sizeToScene();
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "Could not load login", e);
            Ui.error("Could not open the login screen");
        }
    }
}
