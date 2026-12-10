# AI Documentation

CIS 296 final project: Concert Ticket Booking (Sadeq, Mahdi, Brianna)

This document shows how our team used AI on this project. We used AI agents in three ways:

1. To help with the hardest parts of the code. The hardest lines are shown below.
2. To help fix compile errors, and Git and GitHub errors when pulling, pushing and fetching, so we could stay on schedule.
3. To write the README file.

Line numbers are from the code as of Thursday, December 10, 2026.

## Part 1: The hardest parts of the code

These are the lines in the project that are hardest to understand. We used AI agents to help write, debug and explain these parts.

### 1. Live seat updates

When one person holds or buys a seat, everyone else looking at that event sees it change without refreshing. The hard part is that the client now gets two kinds of messages on the same socket: replies to its own requests, and `SEAT_UPDATE` messages it did not ask for. The client reads the socket on its own thread and sorts each line. A `SEAT_UPDATE` goes to the screen (line 214). Anything else is a reply, so it goes into the `replies` queue (line 216), where the screen that asked is waiting for it.

**`TicketClient/src/main/java/ticketclient/ServerConnection.java`, lines 211-219**

```java
                String line = in.readLine();
                while (line != null) {
                    if (line.startsWith(Protocol.SEAT_UPDATE + Protocol.FIELD_SEPARATOR)) {
                        Platform.runLater(new SeatUpdateTask(line));
                    } else {
                        replies.add(line);
                    }
                    line = in.readLine();
                }
```

### 2. Changing the screen from a background thread

JavaFX only lets its own thread change what is on the screen. The update arrives on our listening thread, so `Platform.runLater` (line 214 above) hands the work to the JavaFX thread, which then runs this method. Line 258 skips the update if no seat map is open.

**`TicketClient/src/main/java/ticketclient/ServerConnection.java`, lines 255-264**

```java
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
```

### 3. Disconnects at bad moments

A client can close while it is holding a seat. On the server, `finally` runs no matter how that client's loop ended, so the seats it was holding are always released (line 66).

**`TicketServer/src/main/java/ticketserver/ClientHandler.java`, lines 62-73**

```java
        } finally {
            registry.remove(this);
            int releasedCount = 0;
            try {
                releasedCount = releaseAllHeldSeats();
            } catch (SQLException e) {
                log("could not release held seats on disconnect: " + e.getMessage());
            }
            closeSocket();
            log(reason + ", released " + releasedCount + " held seat(s), "
                    + registry.count() + " client(s) connected");
        }
```

If the server goes down, the client shows a "Connection Lost" popup. This method makes sure it shows only once, and not when the user closed the app on purpose.

**`TicketClient/src/main/java/ticketclient/ServerConnection.java`, lines 199-205**

```java
    private synchronized boolean shouldNotifyConnectionLost() {
        if (intentionalClose || lostNotified) {
            return false;
        }
        lostNotified = true;
        return true;
    }
```

### 4. Buy and cancel as all-or-nothing database changes

Buying a seat changes two tables. The seat becomes `SOLD` and a new row goes into `orders`. Earlier in this method, `connection.setAutoCommit(false)` (line 296) tells the database not to save each change right away. Lines 332-333 make the two changes and line 334 saves them together. If anything fails, line 338 undoes all of it. Cancelling an order works the same way.

**`TicketServer/src/main/java/ticketserver/Database.java`, lines 331-342**

```java
            int priceCents = getSeatPrice(seatId);
            markSeatSold(seatId);
            insertOrder(userId, seatId, priceCents, now);
            connection.commit();
            holdOwners.remove(seatId);
            return BUY_SUCCESS;
        } catch (SQLException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
        }
```

### 5. Proving that no seat gets double-booked

A double-booking bug only shows up when two requests arrive at almost the same time, so clicking through the app cannot prove it is safe. `RaceTest` makes 3 clients try to hold and buy the same 100 seats at once. Lines 52-54 start all three on their own threads. Lines 55-57 use `join()` to wait until all three are finished before checking the results. The test passes only if every seat was held once and bought once.

**`TicketServer/src/main/java/ticketserver/RaceTest.java`, lines 52-57**

```java
        for (int i = 0; i < CLIENT_COUNT; i++) {
            threads[i].start();
        }
        for (int i = 0; i < CLIENT_COUNT; i++) {
            threads[i].join();
        }
```

### 6. The text protocol

The client and server talk in lines of text, for example `HOLD|42`. A `|` separates fields, a `;` separates items in a list, and a `,` separates the parts of one item. On line 51, `"\\|"` is needed because `|` has a special meaning in `split`, and `-1` keeps empty fields at the end instead of dropping them.

**`TicketServer/src/main/java/ticketserver/Protocol.java`, lines 50-52**

```java
    public static String[] splitFields(String message) {
        return message.split("\\|", -1);
    }
```

The client has to turn a long reply back into objects. This loop splits the list into seats, then splits each seat into its parts.

**`TicketClient/src/main/java/ticketclient/ServerConnection.java`, lines 143-148**

```java
        for (String item : parts[2].split(Protocol.LIST_SEPARATOR)) {
            String[] fields = item.split(Protocol.ITEM_SEPARATOR);
            int seatId = Integer.parseInt(fields[0]);
            int seatNumber = Integer.parseInt(fields[2]);
            seats.add(new Seat(seatId, eventId, fields[1], seatNumber, fields[3]));
        }
```

### 7. Server structure

The server has to talk to many clients at once. Line 36 waits until a client connects. Line 41 gives that client its own thread, and the loop goes straight back to waiting for the next one.

**`TicketServer/src/main/java/ticketserver/TicketServer.java`, lines 35-43**

```java
            while (true) {
                Socket socket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(socket, nextClientId, database, registry);
                registry.add(handler);
                ServerLog.log("Client " + nextClientId + " " + socket.getInetAddress()
                        + " connected, " + registry.count() + " client(s) connected");
                new Thread(handler).start();
                nextClientId++;
            }
```

### 8. A JavaFX app with several screens

The client has five screens, each in its own FXML file. Line 27 builds a screen from its FXML file. Lines 28-32 keep the same window and only swap what is inside it. Screens are created new each time, so things they share, like the connection and the selected event, are kept in `Session`.

**`TicketClient/src/main/java/ticketclient/SceneSwitcher.java`, lines 27-32**

```java
            Parent root = FXMLLoader.load(location);
            if (stage.getScene() == null) {
                stage.setScene(new Scene(root, WIDTH, HEIGHT));
            } else {
                stage.getScene().setRoot(root);
            }
```

## Part 2: Compile errors and GitHub errors

We used AI agents to help fix compile errors when they came up. We also used them for Git and GitHub errors when pulling, pushing and fetching. This helped us stay on schedule.

## Part 3: The README

AI also wrote the README file, since it is tedious work.
