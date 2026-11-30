package ticketclient;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

import java.io.IOException;
import java.util.List;

public class StartController {
    @FXML
    private TextField serverAddressField;

    @FXML
    private Label statusLabel;

    @FXML
    protected void onConnectClick() {
        String host = serverAddressField.getText().trim();
        if (host.isEmpty()) {
            statusLabel.setText("Please enter the server address.");
            return;
        }

        if (Session.getConnection() != null) {
            Session.getConnection().close();
        }

        ServerConnection connection = new ServerConnection();
        try {
            connection.connect(host, Protocol.PORT);
            Session.setConnection(connection);
            List<Event> events = connection.getEvents();
            statusLabel.setText("Connected: " + events.size() + " events available");
        } catch (IOException e) {
            connection.close();
            Session.setConnection(null);
            statusLabel.setText("Could not connect to " + host + ": " + e.getMessage());
        }
    }
}
