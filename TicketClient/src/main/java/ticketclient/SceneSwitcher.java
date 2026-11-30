package ticketclient;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

public class SceneSwitcher {
    private static final int WIDTH = 900;
    private static final int HEIGHT = 650;

    private static Stage stage;

    public static void setStage(Stage mainStage) {
        stage = mainStage;
    }

    public static void switchTo(String fxmlFileName) {
        URL location = SceneSwitcher.class.getResource(fxmlFileName);
        if (location == null) {
            throw new IllegalArgumentException("Cannot find " + fxmlFileName + " in src/main/resources/ticketclient");
        }
        try {
            Parent root = FXMLLoader.load(location);
            if (stage.getScene() == null) {
                stage.setScene(new Scene(root, WIDTH, HEIGHT));
            } else {
                stage.getScene().setRoot(root);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not load " + fxmlFileName + ": " + e.getMessage(), e);
        }
    }
}
