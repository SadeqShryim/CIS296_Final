package ticketclient;

import javafx.application.Platform;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public class ServerConnection {
    private static final int CONNECT_TIMEOUT_MILLIS = 5000;
    private static final int REPLY_TIMEOUT_MILLIS = 10000;
    private static final String CONNECTION_LOST = "CONNECTION_LOST";

    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private LinkedBlockingQueue<String> replies = new LinkedBlockingQueue<String>();
    private SeatMapController seatMapController;
    private boolean intentionalClose = false;
    private boolean lostNotified = false;

    public void connect(String host, int port) throws IOException {
        socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MILLIS);
        in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
    }

    public void startListening() {
        Thread listenerThread = new Thread(new ServerListener());
        listenerThread.setDaemon(true);
        listenerThread.start();
    }

    public boolean isConnected() {
        return socket != null && socket.isConnected() && !socket.isClosed();
    }

    public void close() {
        markIntentionalClose();
        if (!isConnected()) {
            return;
        }
        out.println(Protocol.QUIT);
        closeSocket();
    }

    private void closeSocket() {
        try {
            socket.close();
        } catch (IOException e) {
            System.out.println("Error closing connection: " + e.getMessage());
        }
    }

    public void setSeatMapController(SeatMapController controller) {
        seatMapController = controller;
    }

    public synchronized String sendAndReceive(String message) throws IOException {
        if (!isConnected()) {
            throw new IOException("Not connected to the server");
        }
        if (out.checkError()) {
            closeSocket();
            throw new IOException("The connection to the server is no longer usable");
        }
        out.println(message);
        String reply;
        try {
            reply = replies.poll(REPLY_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            closeSocket();
            throw new IOException("Interrupted while waiting for the server");
        }
        if (reply == null) {
            closeSocket();
            throw new IOException("The server did not respond in time");
        }
        if (reply.equals(CONNECTION_LOST)) {
            throw new IOException("The server closed the connection");
        }
        return reply;
    }

    public String register(String username, String password) throws IOException {
        return sendAndReceive(Protocol.join(Protocol.REGISTER, username, password));
    }

    public String login(String username, String password) throws IOException {
        String reply = sendAndReceive(Protocol.join(Protocol.LOGIN, username, password));
        String[] parts = Protocol.splitFields(reply);
        if (parts[0].equals(Protocol.OK) && parts.length == 4) {
            Session.setLoggedInUser(Integer.parseInt(parts[2]), parts[3]);
        }
        return reply;
    }

    public String logout() throws IOException {
        String reply = sendAndReceive(Protocol.LOGOUT);
        Session.clearLoggedInUser();
        return reply;
    }

    public List<Event> getEvents() throws IOException {
        String reply = sendAndReceive(Protocol.GET_EVENTS);
        String[] parts = Protocol.splitFields(reply);
        if (!parts[0].equals(Protocol.EVENTS)) {
            throw new IOException(getErrorMessage(reply));
        }
        List<Event> events = new ArrayList<Event>();
        if (parts.length < 2 || parts[1].isEmpty()) {
            return events;
        }
        for (String item : parts[1].split(Protocol.LIST_SEPARATOR)) {
            String[] fields = item.split(Protocol.ITEM_SEPARATOR);
            int id = Integer.parseInt(fields[0]);
            int priceCents = Integer.parseInt(fields[4]);
            events.add(new Event(id, fields[1], fields[2], fields[3], priceCents));
        }
        return events;
    }

    public List<Seat> getSeats(int eventId) throws IOException {
        String reply = sendAndReceive(Protocol.join(Protocol.GET_SEATS, String.valueOf(eventId)));
        String[] parts = Protocol.splitFields(reply);
        if (!parts[0].equals(Protocol.SEATS)) {
            throw new IOException(getErrorMessage(reply));
        }
        List<Seat> seats = new ArrayList<Seat>();
        if (parts.length < 3 || parts[2].isEmpty()) {
            return seats;
        }
        for (String item : parts[2].split(Protocol.LIST_SEPARATOR)) {
            String[] fields = item.split(Protocol.ITEM_SEPARATOR);
            int seatId = Integer.parseInt(fields[0]);
            int seatNumber = Integer.parseInt(fields[2]);
            seats.add(new Seat(seatId, eventId, fields[1], seatNumber, fields[3]));
        }
        return seats;
    }

    public String holdSeat(int seatId) throws IOException {
        return sendAndReceive(Protocol.join(Protocol.HOLD, String.valueOf(seatId)));
    }

    public String buySeat(int seatId) throws IOException {
        return sendAndReceive(Protocol.join(Protocol.BUY, String.valueOf(seatId)));
    }

    public List<Order> getMyOrders() throws IOException {
        String reply = sendAndReceive(Protocol.MY_ORDERS);
        String[] parts = Protocol.splitFields(reply);
        if (!parts[0].equals(Protocol.ORDERS)) {
            throw new IOException(getErrorMessage(reply));
        }
        List<Order> orders = new ArrayList<Order>();
        if (parts.length < 2 || parts[1].isEmpty()) {
            return orders;
        }
        try {
            for (String item : parts[1].split(Protocol.LIST_SEPARATOR)) {
                String[] fields = item.split(Protocol.ITEM_SEPARATOR);
                int orderId = Integer.parseInt(fields[0]);
                int priceCents = Integer.parseInt(fields[4]);
                orders.add(new Order(orderId, fields[1], fields[2], fields[3], priceCents, fields[5], fields[6]));
            }
        } catch (RuntimeException e) {
            throw new IOException("Malformed order data from server", e);
        }
        return orders;
    }

    public String cancelOrder(int orderId) throws IOException {
        return sendAndReceive(Protocol.join(Protocol.CANCEL, String.valueOf(orderId)));
    }

    public static String getErrorMessage(String reply) {
        String prefix = Protocol.ERROR + Protocol.FIELD_SEPARATOR;
        if (reply.startsWith(prefix)) {
            return reply.substring(prefix.length());
        }
        return reply;
    }

    private synchronized void markIntentionalClose() {
        intentionalClose = true;
    }

    private synchronized boolean shouldNotifyConnectionLost() {
        if (intentionalClose || lostNotified) {
            return false;
        }
        lostNotified = true;
        return true;
    }

    private class ServerListener implements Runnable {
        @Override
        public void run() {
            try {
                String line = in.readLine();
                while (line != null) {
                    if (line.startsWith(Protocol.SEAT_UPDATE + Protocol.FIELD_SEPARATOR)) {
                        Platform.runLater(new SeatUpdateTask(line));
                    } else {
                        replies.add(line);
                    }
                    line = in.readLine();
                }
            } catch (IOException e) {
                System.out.println("Server connection ended: " + e.getMessage());
            }
            closeSocket();
            replies.add(CONNECTION_LOST);
            if (shouldNotifyConnectionLost()) {
                Platform.runLater(new ConnectionLostTask());
            }
        }
    }

    private class ConnectionLostTask implements Runnable {
        @Override
        public void run() {
            showConnectionLost();
        }
    }

    private void showConnectionLost() {
        if (Session.getConnection() != this) {
            return;
        }
        Session.clearLoggedInUser();
        Session.setConnection(null);
        SceneSwitcher.switchTo("start-view.fxml");
        ErrorDialog.show("Connection Lost", "The connection to the server was lost.");
    }

    private class SeatUpdateTask implements Runnable {
        private String message;

        private SeatUpdateTask(String message) {
            this.message = message;
        }

        @Override
        public void run() {
            String[] parts = Protocol.splitFields(message);
            if (seatMapController == null || parts.length != 4) {
                return;
            }
            int eventId = Integer.parseInt(parts[1]);
            int seatId = Integer.parseInt(parts[2]);
            seatMapController.onSeatUpdate(eventId, seatId, parts[3]);
        }
    }
}
