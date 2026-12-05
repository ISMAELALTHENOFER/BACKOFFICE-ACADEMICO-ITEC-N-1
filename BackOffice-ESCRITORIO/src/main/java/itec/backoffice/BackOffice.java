package itec.backoffice;

import itec.backoffice.dao.Conexion;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class BackOffice extends Application {

    @Override
    public void start(Stage stage) throws Exception {
        stage.setTitle("BackOffice ITEC");
        stage.setScene(new Scene(FXMLLoader.load(BackOffice.class.getResource("view/login.fxml"))));
        stage.show();
    }

    @Override
    public void stop() {
        Conexion.close();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
