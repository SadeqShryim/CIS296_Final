package ticketclient;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.util.Duration;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class SeatMapController implements SeatUpdateListener {
    private static final int HOLD_SECONDS = 120;
    private static final String AVAILABLE_STYLE = "-fx-background-color: #8fd98f;";
    private static final String MY_HOLD_STYLE = "-fx-background-color: #f5e663;";
    private static final String HELD_STYLE = "-fx-background-color: #e0a05a;";
    private static final String SOLD_STYLE = "-fx-background-color: #b5b5b5;";

    @FXML
    private GridPane seatGrid;

    @FXML
    private Label eventNameLabel;

    @FXML
    private Label countdownLabel;

    @FXML
    private Label statusLabel;

    @FXML
    private Button buyButton;

    private Event currentEvent;
    private List<Seat> currentSeats = new ArrayList<Seat>();
    private int heldSeatId = -1;
    private Seat heldSeat;
    private int remainingSeconds;
    private Timeline countdownTimeline;

    @FXML
    protected void initialize() {
        currentEvent = Session.getCurrentEvent();
        buyButton.setDisable(true);
        countdownLabel.setText("Time remaining: 00:00");
        if (currentEvent == null) {
            statusLabel.setText("No event selected.");
            return;
        }
        eventNameLabel.setText(currentEvent.getName() + " - " + currentEvent.getVenue());
        Session.getConnection().setSeatUpdateListener(this);
        loadSeats();
    }

    @Override
    public void onSeatUpdate(int eventId, int seatId, String status) {
        if (eventId != currentEvent.getId()) {
            return;
        }
        Seat seat = findSeat(seatId);
        if (seat == null) {
            return;
        }
        seat.setStatus(status);
        buildGrid();
    }

    private void loadSeats() {
        try {
            currentSeats = Session.getConnection().getSeats(currentEvent.getId());
            buildGrid();
        } catch (IOException e) {
            if (isConnectionLost()) {
                clearHoldState();
            } else {
                statusLabel.setText("Could not load seats: " + e.getMessage());
            }
        }
    }

    private boolean isConnectionLost() {
        return Session.getConnection() == null || !Session.getConnection().isConnected();
    }

    private void clearHoldState() {
        stopCountdown();
        heldSeatId = -1;
        heldSeat = null;
        buyButton.setDisable(true);
    }

    private void buildGrid() {
        seatGrid.getChildren().clear();
        for (int i = 0; i < currentSeats.size(); i++) {
            Seat seat = currentSeats.get(i);
            Button button = new Button(seat.getLabel());
            button.setPrefWidth(55.0);
            styleButtonForSeat(button, seat);
            button.setOnAction(new SeatClickHandler(seat));
            int row = seat.getRowLabel().charAt(0) - 'A';
            int column = seat.getSeatNumber() - 1;
            seatGrid.add(button, column, row);
        }
    }

    private void styleButtonForSeat(Button button, Seat seat) {
        if (seat.getId() == heldSeatId) {
            button.setStyle(MY_HOLD_STYLE);
            button.setDisable(false);
        } else if (seat.isAvailable()) {
            button.setStyle(AVAILABLE_STYLE);
            button.setDisable(heldSeatId != -1);
        } else if (seat.getStatus().equals(Protocol.HELD)) {
            button.setStyle(HELD_STYLE);
            button.setDisable(true);
        } else {
            button.setStyle(SOLD_STYLE);
            button.setDisable(true);
        }
    }

    private class SeatClickHandler implements EventHandler<ActionEvent> {
        private Seat seat;

        private SeatClickHandler(Seat seat) {
            this.seat = seat;
        }

        @Override
        public void handle(ActionEvent event) {
            onSeatClicked(seat);
        }
    }

    private void onSeatClicked(Seat seat) {
        if (heldSeatId != -1) {
            statusLabel.setText("Finish or wait out your current hold before selecting another seat.");
            return;
        }
        try {
            String reply = Session.getConnection().holdSeat(seat.getId());
            String[] parts = Protocol.splitFields(reply);
            if (parts[0].equals(Protocol.OK)) {
                heldSeatId = seat.getId();
                heldSeat = seat;
                statusLabel.setText("Seat " + seat.getLabel() + " held. Buy before the countdown ends.");
                buyButton.setDisable(false);
                startCountdown();
                loadSeats();
            } else {
                String errorMessage = ServerConnection.getErrorMessage(reply);
                statusLabel.setText(errorMessage);
                loadSeats();
                if (errorMessage.equals("Seat is not available")) {
                    ErrorDialog.show("Seat Unavailable",
                            "This seat is no longer available. Please select another seat.");
                }
            }
        } catch (IOException e) {
            if (isConnectionLost()) {
                clearHoldState();
            } else {
                statusLabel.setText("Could not hold seat: " + e.getMessage());
            }
        }
    }

    private void startCountdown() {
        remainingSeconds = HOLD_SECONDS;
        updateCountdownLabel();
        if (countdownTimeline != null) {
            countdownTimeline.stop();
        }
        countdownTimeline = new Timeline(new KeyFrame(Duration.seconds(1), new CountdownTick()));
        countdownTimeline.setCycleCount(Timeline.INDEFINITE);
        countdownTimeline.play();
    }

    private class CountdownTick implements EventHandler<ActionEvent> {
        @Override
        public void handle(ActionEvent event) {
            if (isConnectionLost()) {
                clearHoldState();
                return;
            }
            remainingSeconds--;
            if (remainingSeconds <= 0) {
                remainingSeconds = 0;
                updateCountdownLabel();
                countdownTimeline.stop();
                handleHoldExpired();
            } else {
                updateCountdownLabel();
            }
        }
    }

    private void updateCountdownLabel() {
        int minutes = remainingSeconds / 60;
        int seconds = remainingSeconds % 60;
        countdownLabel.setText(String.format("Time remaining: %02d:%02d", minutes, seconds));
    }

    private void handleHoldExpired() {
        String label = "";
        if (heldSeat != null) {
            label = heldSeat.getLabel();
        }
        statusLabel.setText("Your hold on seat " + label + " expired.");
        heldSeatId = -1;
        heldSeat = null;
        buyButton.setDisable(true);
        loadSeats();
    }

    @FXML
    protected void onBuyClick() {
        if (heldSeatId == -1 || remainingSeconds <= 0) {
            statusLabel.setText("You do not have an active hold to buy.");
            buyButton.setDisable(true);
            return;
        }
        buyButton.setDisable(true);
        Seat purchasedSeat = heldSeat;
        try {
            String reply = Session.getConnection().buySeat(heldSeatId);
            String[] parts = Protocol.splitFields(reply);
            if (parts[0].equals(Protocol.OK)) {
                stopCountdown();
                heldSeatId = -1;
                heldSeat = null;
                loadSeats();
                showPurchaseConfirmation(purchasedSeat);
            } else {
                statusLabel.setText(ServerConnection.getErrorMessage(reply));
                reconcileAfterFailedBuy();
            }
        } catch (IOException e) {
            if (isConnectionLost()) {
                clearHoldState();
            } else {
                statusLabel.setText("Could not complete purchase: " + e.getMessage());
                buyButton.setDisable(heldSeatId == -1);
            }
        }
    }

    private void reconcileAfterFailedBuy() {
        loadSeats();
        Seat refreshed = findSeat(heldSeatId);
        if (refreshed == null || !refreshed.getStatus().equals(Protocol.HELD)) {
            stopCountdown();
            heldSeatId = -1;
            heldSeat = null;
        } else {
            buyButton.setDisable(false);
        }
    }

    private Seat findSeat(int seatId) {
        for (int i = 0; i < currentSeats.size(); i++) {
            if (currentSeats.get(i).getId() == seatId) {
                return currentSeats.get(i);
            }
        }
        return null;
    }

    private void stopCountdown() {
        if (countdownTimeline != null) {
            countdownTimeline.stop();
        }
        remainingSeconds = 0;
        countdownLabel.setText("Time remaining: 00:00");
    }

    private void showPurchaseConfirmation(Seat seat) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Purchase confirmed");
        alert.setHeaderText("Ticket purchased");
        alert.setContentText("Event: " + currentEvent.getName()
                + "\nSeat: " + seat.getLabel()
                + "\nPrice: " + currentEvent.getPriceText());
        alert.showAndWait();
    }

    @FXML
    protected void onBackClick() {
        stopCountdown();
        Session.getConnection().setSeatUpdateListener(null);
        SceneSwitcher.switchTo("events-view.fxml");
    }
}
