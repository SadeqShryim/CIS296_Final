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
        loadOrders();
    }

    private void loadOrders() {
        try {
            List<Order> orders = Session.getConnection().getMyOrders();
            ObservableList<Order> items = FXCollections.observableArrayList(orders);
            ordersListView.setItems(items);
            if (orders.isEmpty()) {
                statusLabel.setText("You have no tickets yet.");
            } else {
                statusLabel.setText("");
            }
        } catch (IOException e) {
            statusLabel.setText("Could not load your tickets: " + e.getMessage());
        }
    }

    @FXML
    protected void onRefreshClick() {
        loadOrders();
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
                statusLabel.setText("Ticket cancelled. The seat is available again.");
                loadOrders();
            } else {
                statusLabel.setText(ServerConnection.getErrorMessage(reply));
            }
        } catch (IOException e) {
            statusLabel.setText("Could not cancel: " + e.getMessage());
        }
    }

    @FXML
    protected void onBackClick() {
        SceneSwitcher.switchTo("events-view.fxml");
    }
}
