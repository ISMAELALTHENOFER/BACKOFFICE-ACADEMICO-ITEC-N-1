package itec.backoffice.controller;

import itec.backoffice.service.AuditQueryService;
import itec.backoffice.service.AuditQueryService.AuditEntry;
import itec.backoffice.service.impl.AuditQueryServiceImpl;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.function.Function;

public class AuditController {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AuditQueryService auditQueryService = new AuditQueryServiceImpl();

    @FXML private DatePicker fromDate;
    @FXML private DatePicker toDate;
    @FXML private TextField usernameField;
    @FXML private TextField entityField;
    @FXML private Label resultLabel;
    @FXML private TableView<AuditEntry> auditTable;

    @FXML
    private void initialize() {
        column("Date", e -> e.date() == null ? "" : DATE_TIME.format(e.date()));
        column("User", AuditEntry::username);
        column("Action", AuditEntry::action);
        column("Entity", AuditEntry::entity);
        column("Entity id", e -> e.entityId() == null ? "" : e.entityId().toString());
        column("Old value", AuditEntry::oldValue);
        column("New value", AuditEntry::newValue);
        column("Reason", AuditEntry::reason);
        onSearch();
    }

    @FXML
    private void onSearch() {
        LocalDate from = fromDate.getValue();
        LocalDate to = toDate.getValue();
        if (from != null && to != null && from.isAfter(to)) {
            Ui.error("The 'from' date must not be after the 'to' date");
            return;
        }
        String username = blankToNull(usernameField.getText());
        String entity = blankToNull(entityField.getText());
        Ui.run(() -> auditQueryService.search(from, to, username, entity), entries -> {
            resultLabel.setText(entries.size() + " entries");
            auditTable.getItems().setAll(entries);
        });
    }

    private void column(String title, Function<AuditEntry, String> value) {
        TableColumn<AuditEntry, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new SimpleStringProperty(
                Objects.requireNonNullElse(value.apply(cell.getValue()), "")));
        auditTable.getColumns().add(column);
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
