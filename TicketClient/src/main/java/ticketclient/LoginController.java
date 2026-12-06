package ticketclient;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

import java.io.IOException;

public class LoginController {
    @FXML
    private TextField usernameField;

    @FXML
    private PasswordField passwordField;

    @FXML
    private Label statusLabel;

    @FXML
    protected void onLoginClick() {
        String username = usernameField.getText().trim();
        String password = passwordField.getText();
        if (username.isEmpty() || password.isEmpty()) {
            statusLabel.setText("Enter a username and password.");
            return;
        }
        try {
            String reply = Session.getConnection().login(username, password);
            String[] parts = Protocol.splitFields(reply);
            if (parts[0].equals(Protocol.OK)) {
                SceneSwitcher.switchTo("events-view.fxml");
            } else {
                statusLabel.setText(ServerConnection.getErrorMessage(reply));
            }
        } catch (IOException e) {
            if (Session.getConnection() != null && Session.getConnection().isConnected()) {
                statusLabel.setText("Could not log in: " + e.getMessage());
            }
        }
    }

    @FXML
    protected void onRegisterClick() {
        String username = usernameField.getText().trim();
        String password = passwordField.getText();
        if (username.isEmpty() || password.isEmpty()) {
            statusLabel.setText("Enter a username and password.");
            return;
        }
        try {
            String reply = Session.getConnection().register(username, password);
            String[] parts = Protocol.splitFields(reply);
            if (parts[0].equals(Protocol.OK)) {
                statusLabel.setText("Registered. You can log in now.");
            } else {
                statusLabel.setText(ServerConnection.getErrorMessage(reply));
            }
        } catch (IOException e) {
            if (Session.getConnection() != null && Session.getConnection().isConnected()) {
                statusLabel.setText("Could not register: " + e.getMessage());
            }
        }
    }
}
