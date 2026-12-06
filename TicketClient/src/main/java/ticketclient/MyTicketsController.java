package ticketclient;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;

import java.io.IOException;
import java.util.List;

public class MyTicketsController {
    @FXML
    private ListView<Order> ordersListView;

    @FXML
    private Label statusLabel;

    @FXML
    protected void initialize() {
        loadOrders(true);
    }

    private boolean loadOrders(boolean updateStatusOnSuccess) {
        try {
            List<Order> orders = Session.getConnection().getMyOrders();
            ObservableList<Order> items = FXCollections.observableArrayList(orders);
            ordersListView.setItems(items);
            if (updateStatusOnSuccess) {
                if (orders.isEmpty()) {
                    statusLabel.setText("You have no tickets yet.");
                } else {
                    statusLabel.setText("");
                }
            }
            return true;
        } catch (IOException e) {
            if (Session.getConnection() != null && Session.getConnection().isConnected()) {
                statusLabel.setText("Could not load your tickets: " + e.getMessage());
            }
            return false;
        }
    }

    @FXML
    protected void onRefreshClick() {
        loadOrders(true);
    }

    @FXML
    protected void onCancelClick() {
        Order selected = ordersListView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            statusLabel.setText("Select a ticket first.");
            return;
        }
        if (!selected.isActive()) {
            statusLabel.setText("This ticket is already cancelled.");
            return;
        }
        try {
            String reply = Session.getConnection().cancelOrder(selected.getId());
            String[] parts = Protocol.splitFields(reply);
            if (parts[0].equals(Protocol.OK)) {
                if (loadOrders(false)) {
                    statusLabel.setText("Ticket cancelled. The seat is available again.");
                }
            } else {
                statusLabel.setText(ServerConnection.getErrorMessage(reply));
            }
        } catch (IOException e) {
            if (Session.getConnection() != null && Session.getConnection().isConnected()) {
                statusLabel.setText("Could not cancel: " + e.getMessage());
            }
        }
    }

    @FXML
    protected void onBackClick() {
        SceneSwitcher.switchTo("events-view.fxml");
    }
}
