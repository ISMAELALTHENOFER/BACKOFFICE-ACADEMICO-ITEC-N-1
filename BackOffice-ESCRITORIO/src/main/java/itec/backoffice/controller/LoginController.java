package itec.backoffice.controller;

import itec.backoffice.model.User;
import itec.backoffice.service.AuthException;
import itec.backoffice.service.AuthService;
import itec.backoffice.service.impl.AuthServiceImpl;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public class LoginController {

    private final AuthService authService = new AuthServiceImpl();

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Button loginButton;
    @FXML private Label errorLabel;

    @FXML
    private void onLogin() {
        String username = usernameField.getText();
        String password = passwordField.getText();
        // DB access runs off the UI thread so the window does not freeze
        Task<User> task = new Task<>() {
            @Override
            protected User call() {
                return authService.login(username, password);
            }
        };
        task.setOnSucceeded(e -> showHome(task.getValue()));
        task.setOnFailed(e -> {
            Throwable error = task.getException();
            errorLabel.setText(error instanceof AuthException ? error.getMessage() : "Could not connect to the database");
            loginButton.setDisable(false);
        });
        errorLabel.setText("");
        loginButton.setDisable(true);
        new Thread(task, "login").start();
    }

    // shortcut: placeholder home screen, replace when the main window exists
    private void showHome(User user) {
        Label welcome = new Label("Welcome, " + user.getName() + " " + user.getLastName());
        Stage stage = (Stage) usernameField.getScene().getWindow();
        stage.setScene(new Scene(new StackPane(welcome), 600, 400));
    }
}
