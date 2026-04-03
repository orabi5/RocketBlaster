package org.example.invaders.rocketblasters;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class MainApp extends Application {
    public static Stage PRIMARY_STAGE;

    @Override
    public void start(Stage stage) {
        PRIMARY_STAGE = stage;
        setRoot("/org/example/invaders/rocketblasters/Menu.fxml"); // start on menu
        stage.setTitle("Rocket Blasters");
        stage.setResizable(false);
        stage.show();
    }

    public static void setRoot(String fxmlPath) {
        try {
            FXMLLoader loader = new FXMLLoader(MainApp.class.getResource(fxmlPath));
            Parent root = loader.load();
            Scene scene = new Scene(root);
            PRIMARY_STAGE.setScene(scene);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static void main(String[] args) { launch(args); }
}
