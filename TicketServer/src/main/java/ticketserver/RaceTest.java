package ticketserver;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class RaceTest {
    private static final String HOST = "localhost";
    private static final int CLIENT_COUNT = 3;
    private static final String PASSWORD = "racetest";

    private List<Integer> seatIds = new ArrayList<Integer>();
    private int[] holdsPerSeat;
    private int[] buysPerSeat;

    public static void main(String[] args) throws IOException, InterruptedException {
        int eventId = 1;
        if (args.length > 0) {
            eventId = Integer.parseInt(args[0]);
        }
        RaceTest test = new RaceTest();
        test.run(eventId);
    }

    private void run(int eventId) throws IOException, InterruptedException {
        RaceClient checker = new RaceClient("checker");
        seatIds = checker.getSeatIdsWithStatus(eventId, Protocol.AVAILABLE);
        if (seatIds.isEmpty()) {
            System.out.println("Event " + eventId + " has no available seats.");
            System.out.println("Start the server on a fresh copy of tickets.db and run the test again.");
            checker.close();
            return;
        }
        holdsPerSeat = new int[seatIds.size()];
        buysPerSeat = new int[seatIds.size()];

        RaceClient[] clients = new RaceClient[CLIENT_COUNT];
        Thread[] threads = new Thread[CLIENT_COUNT];
        for (int i = 0; i < CLIENT_COUNT; i++) {
            clients[i] = new RaceClient("race" + (i + 1));
            clients[i].registerAndLogin();
            threads[i] = new Thread(clients[i]);
        }
        System.out.println(CLIENT_COUNT + " clients are racing for the same " + seatIds.size()
                + " seats of event " + eventId + "...");
        for (int i = 0; i < CLIENT_COUNT; i++) {
            threads[i].start();
        }
        for (int i = 0; i < CLIENT_COUNT; i++) {
            threads[i].join();
        }

        printClientResults(clients);
        int soldCount = checker.getSeatIdsWithStatus(eventId, Protocol.SOLD).size();
        checker.close();
        printVerdict(soldCount);
    }

    private synchronized void recordHold(int index) {
        holdsPerSeat[index]++;
    }

    private synchronized void recordBuy(int index) {
        buysPerSeat[index]++;
    }

    private void printClientResults(RaceClient[] clients) {
        for (int i = 0; i < clients.length; i++) {
            System.out.println(clients[i].getSummary());
        }
    }

    private void printVerdict(int soldCount) {
        int problemCount = 0;
        for (int i = 0; i < seatIds.size(); i++) {
            if (holdsPerSeat[i] != 1 || buysPerSeat[i] != 1) {
                problemCount++;
                System.out.println("Seat " + seatIds.get(i) + " was held " + holdsPerSeat[i]
                        + " time(s) and bought " + buysPerSeat[i] + " time(s)");
            }
        }
        System.out.println("Seats raced for: " + seatIds.size());
        System.out.println("Seats held and bought exactly once: " + (seatIds.size() - problemCount));
        System.out.println("Seats the server now shows as SOLD: " + soldCount);
        if (problemCount == 0 && soldCount >= seatIds.size()) {
            System.out.println("PASS: no seat was double-booked");
        } else {
            System.out.println("FAIL: " + problemCount + " seat(s) were not sold exactly once");
        }
    }

    private class RaceClient implements Runnable {
        private String username;
        private Socket socket;
        private BufferedReader in;
        private PrintWriter out;
        private int wonCount = 0;
        private int rejectedHoldCount = 0;
        private int rejectedBuyCount = 0;

        private RaceClient(String username) throws IOException {
            this.username = username;
            socket = new Socket(HOST, Protocol.PORT);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
        }

        private String send(String message) throws IOException {
            out.println(message);
            String reply = in.readLine();
            while (reply != null && reply.startsWith(Protocol.SEAT_UPDATE + Protocol.FIELD_SEPARATOR)) {
                reply = in.readLine();
            }
            if (reply == null) {
                throw new IOException("The server closed the connection");
            }
            return reply;
        }

        private void registerAndLogin() throws IOException {
            send(Protocol.join(Protocol.REGISTER, username, PASSWORD));
            String reply = send(Protocol.join(Protocol.LOGIN, username, PASSWORD));
            if (!reply.startsWith(Protocol.OK)) {
                throw new IOException("Could not log in as " + username + ": " + reply);
            }
        }

        private List<Integer> getSeatIdsWithStatus(int eventId, String status) throws IOException {
            List<Integer> matching = new ArrayList<Integer>();
            String reply = send(Protocol.join(Protocol.GET_SEATS, String.valueOf(eventId)));
            String[] parts = Protocol.splitFields(reply);
            if (!parts[0].equals(Protocol.SEATS) || parts.length < 3 || parts[2].isEmpty()) {
                return matching;
            }
            String[] items = parts[2].split(Protocol.LIST_SEPARATOR);
            for (int i = 0; i < items.length; i++) {
                String[] fields = items[i].split(Protocol.ITEM_SEPARATOR);
                if (fields[3].equals(status)) {
                    matching.add(Integer.parseInt(fields[0]));
                }
            }
            return matching;
        }

        @Override
        public void run() {
            try {
                for (int i = 0; i < seatIds.size(); i++) {
                    raceForSeat(i);
                }
            } catch (IOException e) {
                System.out.println(username + " stopped early: " + e.getMessage());
            }
            close();
        }

        private void raceForSeat(int index) throws IOException {
            String seatId = String.valueOf(seatIds.get(index));
            String holdReply = send(Protocol.join(Protocol.HOLD, seatId));
            boolean heldIt = holdReply.startsWith(Protocol.OK);
            if (heldIt) {
                recordHold(index);
            } else {
                rejectedHoldCount++;
            }
            String buyReply = send(Protocol.join(Protocol.BUY, seatId));
            if (buyReply.startsWith(Protocol.OK)) {
                recordBuy(index);
                wonCount++;
            } else {
                rejectedBuyCount++;
            }
        }

        private String getSummary() {
            return username + ": bought " + wonCount + " seat(s), server rejected "
                    + rejectedHoldCount + " hold(s) and " + rejectedBuyCount + " buy(s)";
        }

        private void close() {
            out.println(Protocol.QUIT);
            try {
                socket.close();
            } catch (IOException e) {
                System.out.println("Error closing connection: " + e.getMessage());
            }
        }
    }
}
