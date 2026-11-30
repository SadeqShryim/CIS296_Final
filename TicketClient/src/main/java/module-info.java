module ticketclient {
    requires javafx.controls;
    requires javafx.fxml;

    opens ticketclient to javafx.fxml;
    exports ticketclient;
}
