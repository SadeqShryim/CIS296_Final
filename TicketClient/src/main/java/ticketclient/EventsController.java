package ticketclient;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;

import java.io.IOException;
import java.util.List;

public class EventsController {
    @FXML
    private ListView<Event> eventListView;

    @FXML
    private Label statusLabel;

    @FXML
    protected void initialize() {
        loadEvents();
    }

    private void loadEvents() {
        try {
            List<Event> events = Session.getConnection().getEvents();
            ObservableList<Event> items = FXCollections.observableArrayList(events);
            eventListView.setItems(items);
            if (events.isEmpty()) {
                statusLabel.setText("No events available.");
            } else {
                statusLabel.setText("");
            }
        } catch (IOException e) {
            if (Session.getConnection() != null && Session.getConnection().isConnected()) {
                statusLabel.setText("Could not load events: " + e.getMessage());
            }
        }
    }

    @FXML
    protected void onRefreshClick() {
        loadEvents();
    }

    @FXML
    protected void onViewSeatsClick() {
        Event selected = eventListView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            statusLabel.setText("Select an event first.");
            return;
        }
        Session.setCurrentEvent(selected);
        SceneSwitcher.switchTo("seatmap-view.fxml");
    }

    @FXML
    protected void onMyTicketsClick() {
        SceneSwitcher.switchTo("mytickets-view.fxml");
    }
}
