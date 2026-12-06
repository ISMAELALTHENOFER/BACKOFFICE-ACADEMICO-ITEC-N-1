package itec.backoffice.controller;

import itec.backoffice.service.AccessDeniedException;
import itec.backoffice.service.AuthException;
import itec.backoffice.service.BusinessRuleException;
import itec.backoffice.service.ConflictException;
import itec.backoffice.service.NotFoundException;
import javafx.concurrent.Task;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextInputDialog;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Shared helpers for screen controllers: background DB work and standard dialogs. */
public final class Ui {

    private static final Logger LOG = Logger.getLogger(Ui.class.getName());

    private Ui() {
    }

    /** Runs work off the UI thread so the window does not freeze; failures are shown in a dialog. */
    public static <T> void run(Supplier<T> work, Consumer<T> onSuccess) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() {
                return work.get();
            }
        };
        task.setOnSucceeded(e -> onSuccess.accept(task.getValue()));
        task.setOnFailed(e -> error(message(task.getException())));
        Thread thread = new Thread(task, "db-task");
        thread.setDaemon(true);
        thread.start();
    }

    /** Business errors carry a user-facing message; anything else is logged and reported generically. */
    public static String message(Throwable error) {
        if (error instanceof BusinessRuleException || error instanceof ConflictException
                || error instanceof NotFoundException || error instanceof AccessDeniedException
                || error instanceof AuthException) {
            return error.getMessage();
        }
        LOG.log(Level.SEVERE, "Unexpected error", error);
        return "The operation could not be completed. Check the database connection.";
    }

    public static void error(String message) {
        new Alert(Alert.AlertType.ERROR, message, ButtonType.OK).showAndWait();
    }

    public static void info(String message) {
        new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK).showAndWait();
    }

    public static boolean confirm(String message) {
        return new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.YES, ButtonType.NO)
                .showAndWait().filter(ButtonType.YES::equals).isPresent();
    }

    /** Asks for a mandatory text, e.g. the reason of a reopening; empty when cancelled or blank. */
    public static Optional<String> ask(String question) {
        TextInputDialog dialog = new TextInputDialog();
        dialog.setHeaderText(question);
        return dialog.showAndWait().map(String::trim).filter(s -> !s.isEmpty());
    }
}
