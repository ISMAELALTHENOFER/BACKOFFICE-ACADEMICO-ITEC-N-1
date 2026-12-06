package itec.backoffice.controller;

import itec.backoffice.model.Role;
import itec.backoffice.model.User;
import itec.backoffice.service.UserService;
import itec.backoffice.service.UserService.UserData;
import itec.backoffice.service.impl.UserServiceImpl;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Users screen: list by role, create, modify, activate/deactivate and reset password. */
public class UsersController {

    private static final String ALL = "ALL";

    private final UserService userService = new UserServiceImpl();

    @FXML private ComboBox<String> roleFilter;
    @FXML private TableView<User> table;
    @FXML private TableColumn<User, String> usernameColumn;
    @FXML private TableColumn<User, String> nameColumn;
    @FXML private TableColumn<User, String> dniColumn;
    @FXML private TableColumn<User, String> emailColumn;
    @FXML private TableColumn<User, String> rolesColumn;
    @FXML private TableColumn<User, String> activeColumn;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private TextField nameField;
    @FXML private TextField lastNameField;
    @FXML private TextField dniField;
    @FXML private TextField emailField;
    @FXML private TextField phoneField;
    @FXML private CheckBox adminCheck;
    @FXML private CheckBox staffCheck;
    @FXML private CheckBox teacherCheck;
    @FXML private CheckBox studentCheck;
    @FXML private Button statusButton;
    @FXML private Button resetPasswordButton;

    private Map<Role, CheckBox> roleChecks;

    @FXML
    private void initialize() {
        roleChecks = Map.of(Role.ADMIN, adminCheck, Role.STAFF, staffCheck,
                Role.TEACHER, teacherCheck, Role.STUDENT, studentCheck);
        roleFilter.getItems().add(ALL);
        for (Role role : Role.values()) {
            roleFilter.getItems().add(role.name());
        }
        roleFilter.setValue(ALL);
        column(usernameColumn, User::getUsername);
        column(nameColumn, u -> u.getLastName() + ", " + u.getName());
        column(dniColumn, User::getDni);
        column(emailColumn, User::getEmail);
        column(rolesColumn, u -> u.getRoles().stream().map(Role::name).sorted().collect(Collectors.joining(", ")));
        column(activeColumn, u -> u.isActive() ? "Active" : "Inactive");
        table.getSelectionModel().selectedItemProperty().addListener((obs, old, user) -> show(user));
        show(null);
        onRefresh();
    }

    private static void column(TableColumn<User, String> column, Function<User, String> value) {
        column.setCellValueFactory(c -> new SimpleStringProperty(value.apply(c.getValue())));
    }

    @FXML
    private void onRefresh() {
        Role role = roleFilter.getValue() == null || ALL.equals(roleFilter.getValue())
                ? null : Role.valueOf(roleFilter.getValue());
        Ui.run(() -> userService.list(role), users -> table.setItems(FXCollections.observableArrayList(users)));
    }

    @FXML
    private void onNew() {
        table.getSelectionModel().clearSelection();
        show(null);
    }

    @FXML
    private void onSave() {
        User selected = table.getSelectionModel().getSelectedItem();
        UserData data = new UserData(nameField.getText().trim(), lastNameField.getText().trim(),
                dniField.getText().trim(), emailField.getText().trim(), phoneField.getText().trim(), selectedRoles());
        if (selected == null) {
            String username = usernameField.getText().trim();
            String password = passwordField.getText();
            Ui.run(() -> userService.create(username, password, data), u -> done("User created"));
        } else {
            Long id = selected.getId();
            Ui.run(() -> userService.modify(id, data), u -> done("User modified"));
        }
    }

    @FXML
    private void onToggleStatus() {
        User selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        boolean active = !selected.isActive();
        if (Ui.confirm((active ? "Activate" : "Deactivate") + " user " + selected.getUsername() + "?")) {
            Ui.run(() -> userService.changeStatus(selected.getId(), active),
                    u -> done(active ? "User activated" : "User deactivated"));
        }
    }

    @FXML
    private void onResetPassword() {
        User selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        String password = passwordField.getText();
        Ui.run(() -> userService.resetPassword(selected.getId(), password), u -> done("Password reset"));
    }

    private void done(String message) {
        Ui.info(message);
        show(null);
        onRefresh();
    }

    private Set<Role> selectedRoles() {
        Set<Role> roles = EnumSet.noneOf(Role.class);
        roleChecks.forEach((role, check) -> {
            if (check.isSelected()) {
                roles.add(role);
            }
        });
        return roles;
    }

    /** Fills the form with the selected user, or clears it for a new one. */
    private void show(User user) {
        boolean editing = user != null;
        usernameField.setText(editing ? user.getUsername() : "");
        usernameField.setDisable(editing);
        passwordField.clear();
        nameField.setText(editing ? user.getName() : "");
        lastNameField.setText(editing ? user.getLastName() : "");
        dniField.setText(editing ? user.getDni() : "");
        emailField.setText(editing ? user.getEmail() : "");
        phoneField.setText(editing && user.getPhone() != null ? user.getPhone() : "");
        roleChecks.forEach((role, check) -> check.setSelected(editing && user.getRoles().contains(role)));
        statusButton.setDisable(!editing);
        statusButton.setText(editing && !user.isActive() ? "Activate" : "Deactivate");
        resetPasswordButton.setDisable(!editing);
    }
}
