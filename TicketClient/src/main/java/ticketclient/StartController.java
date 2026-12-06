package ticketclient;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

import java.io.IOException;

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
            connection.setConnectionLostListener(new ConnectionLostHandler(connection));
            Session.setConnection(connection);
            connection.startListening();
            statusLabel.setText("Connected.");
            SceneSwitcher.switchTo("login-view.fxml");
        } catch (IOException e) {
            connection.close();
            Session.setConnection(null);
            statusLabel.setText("Could not connect to " + host + ".");
            ErrorDialog.show("Connection Error",
                    "Could not connect to the server. Please check that the server is running and try again.");
        }
    }

    private static class ConnectionLostHandler implements ConnectionLostListener {
        private ServerConnection owner;

        private ConnectionLostHandler(ServerConnection owner) {
            this.owner = owner;
        }

        @Override
        public void onConnectionLost() {
            if (Session.getConnection() != owner) {
                return;
            }
            Session.clearLoggedInUser();
            Session.setConnection(null);
            SceneSwitcher.switchTo("start-view.fxml");
            ErrorDialog.show("Connection Lost", "The connection to the server was lost.");
        }
    }
}
