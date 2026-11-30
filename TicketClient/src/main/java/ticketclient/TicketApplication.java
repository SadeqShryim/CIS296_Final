package ticketclient;

import javafx.application.Application;
import javafx.stage.Stage;

public class TicketApplication extends Application {
    @Override
    public void start(Stage stage) {
        SceneSwitcher.setStage(stage);
        SceneSwitcher.switchTo("start-view.fxml");
        stage.setTitle("Ticket Booking");
        stage.show();
    }

    @Override
    public void stop() {
        if (Session.getConnection() != null) {
            Session.getConnection().close();
        }
    }

    public static void main(String[] args) {
        launch();
    }
}
