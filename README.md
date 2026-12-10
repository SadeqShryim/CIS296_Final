# Concert Ticket Booking

A concert ticket booking system for CIS 296 (Java Programming, UM-Dearborn), similar to Ticketmaster. A multithreaded Java server keeps events, seats, users and orders in a shared SQLite database, and any number of JavaFX clients connect to it over TCP. Users can register, log in, browse upcoming concerts, hold and buy seats, and cancel tickets. The seat map updates live, so when one person holds or buys a seat everyone else looking at that event sees it change color right away.

## Team

- Sadeq
- Mahdi
- Brianna

## How to Run

You need a JDK (11 or newer) and Maven.

1. Start the server:

   ```
   cd TicketServer
   mvn compile exec:java
   ```

   The server listens on port 8000. If `tickets.db` does not exist yet, the server creates it with the sample events and seats.

2. Start the client (in a second terminal):

   ```
   cd TicketClient
   mvn clean javafx:run
   ```

   Leave the server address as `localhost` and click **Connect**.

3. To connect from another laptop: both laptops must be on the same network. On the server laptop, find its IP address (`ipconfig` on Windows, look for the IPv4 Address), then type that address into the client's Server address box. The port is always 8000. Windows Firewall may ask to allow Java the first time the server runs; allow it on private networks.

To run the server against a different database file (for testing), pass the path as an argument:

```
mvn compile exec:java -Dexec.args="C:/temp/test-copy.db"
```

## Project Layout

| Folder | What it is |
|---|---|
| `TicketServer/` | Plain Java server (no JavaFX). Accepts clients on port 8000 and starts one thread per client. Owns `tickets.db`. |
| `TicketClient/` | JavaFX + FXML client. Screens use `Session.getConnection()` to talk to the server and `SceneSwitcher.switchTo("some-view.fxml")` to change screens. |
| `docs/screenshots/` | Screenshots for the progress log. |

## Protocol

Plain text over TCP on port **8000**, one message per line. Fields are separated by `|`. In a list, items are separated by `;` and the fields inside an item by `,`. Usernames and passwords may not contain `|`, `;` or `,`. The constants are in `Protocol.java`, which is identical in both projects.

| Client sends | Success reply | Failure reply |
|---|---|---|
| `REGISTER\|username\|password` | `OK\|REGISTERED` | `ERROR\|<message>` |
| `LOGIN\|username\|password` | `OK\|LOGGED_IN\|<userId>\|<username>` | `ERROR\|<message>` |
| `GET_EVENTS` | `EVENTS\|<id>,<name>,<venue>,<dateTime>,<priceCents>;...` | `ERROR\|<message>` |
| `GET_SEATS\|eventId` | `SEATS\|<eventId>\|<seatId>,<row>,<number>,<status>;...` | `ERROR\|<message>` |
| `HOLD\|seatId` | `OK\|HELD\|<seatId>` | `ERROR\|<message>` |
| `RELEASE\|seatId` | `OK\|RELEASED\|<seatId>` | `ERROR\|<message>` |
| `BUY\|seatId` | `OK\|SOLD\|<seatId>` | `ERROR\|<message>` |
| `MY_ORDERS` | `ORDERS\|<orderId>,<eventName>,<venue>,<seatLabel>,<priceCents>,<purchasedAt>,<status>;...` | `ERROR\|<message>` |
| `CANCEL\|orderId` | `OK\|CANCELLED\|<orderId>` | `ERROR\|<message>` |
| `LOGOUT` | `OK\|LOGGED_OUT` | |
| `QUIT` | the server closes the connection | |

- Anything unknown gets `ERROR|Unknown command`.
- Browsing (`GET_EVENTS`, `GET_SEATS`) works without logging in. `HOLD`, `RELEASE`, `BUY`, `MY_ORDERS` and `CANCEL` require a login.
- Seat status values are `AVAILABLE`, `HELD` and `SOLD`.
- `HOLD` fails if the seat doesn't exist or isn't `AVAILABLE`. A successful hold sets the seat to `HELD`, records the holding user, and expires automatically after 2 minutes.
- `RELEASE` fails if the seat doesn't exist, isn't currently `HELD`, or is held by a different user.
- `BUY` fails if the seat doesn't exist, isn't currently `HELD`, is held by a different user, or the hold has expired. A successful purchase updates the seat to `SOLD`, clears `held_by_user_id`/`hold_expires_at`, and inserts an `orders` row, all inside one database transaction.
- `MY_ORDERS` returns the logged-in user's orders, newest first, joined with the event and seat they belong to. If the user has no orders, the reply is `ORDERS|` with nothing after the second `|`.
- `CANCEL` only succeeds on an order that is currently `ACTIVE`; it fails if the order doesn't exist, belongs to a different user, is already `CANCELLED`, or is in any other non-`ACTIVE` status. A successful cancellation sets the order to `CANCELLED` and the seat back to `AVAILABLE`, in one transaction.
- The server also sends `SEAT_UPDATE|<eventId>|<seatId>|<status>` on its own, without the client asking. It goes out whenever a seat is held, released, bought, or its hold expires, to every client whose last `GET_SEATS` was for that event. The client reads it on a separate listener thread and recolors the seat with `Platform.runLater`.
- When a client's connection ends (`QUIT`, the window closing, a crash, or the network dropping), the server releases any seats that connection still holds, restores them to `AVAILABLE`, and sends `SEAT_UPDATE` for each one, so other clients watching that event see the seat reopen without refreshing. `LOGOUT` does the same release before clearing the session, so switching or dropping accounts never leaves an abandoned hold behind. Each `ClientHandler` only tracks and releases the seats *it* placed a hold on, so two connections logged into the same account never step on each other's holds.
- Still planned: `CANCEL` does not send a `SEAT_UPDATE` yet, so a cancelled seat only reopens on other clients the next time they load the seat map.

## Database

`TicketServer/tickets.db` is committed so the whole team shares the same data. Foreign keys are turned on, and passwords are stored as SHA-256 hashes, never as plain text.

| Table | What it holds |
|---|---|
| `users` | `id`, `username` (unique), `password_hash`, `created_at` |
| `events` | `id`, `name`, `venue`, `event_date` (`yyyy-MM-dd HH:mm`), `price_cents` |
| `seats` | `id`, `event_id`, `row_label` (A-J), `seat_number` (1-10), `status`, `held_by_user_id`, `hold_expires_at`. Each event has 100 seats. |
| `orders` | `id`, `user_id`, `seat_id`, `price_cents`, `purchased_at`, `status` (`ACTIVE` by default, or `CANCELLED`) |

Seed data: two concerts by fictional artists, *Nova Lights: Midnight Echo Tour* at the Fox Theatre and *The Velvet Satellites Live* at The Fillmore Detroit.

## How It Fits Together

```
JavaFX client 1 --+
JavaFX client 2 --+-- TCP, port 8000 --> TicketServer --> tickets.db (SQLite)
JavaFX client 3 --+                      one ClientHandler thread per client
```

Every client talks only to the server, never to the database or to another client. Each connection gets its own `ClientHandler` thread, and all of those threads share one `Database` object. Every method on `Database` that reads or changes a seat is `synchronized`, so only one thread can be inside it at a time. That is what stops two people from getting the same seat.

## Race Test

`RaceTest.java` (in `TicketServer`) proves a seat cannot be double-booked. It opens 3 connections as 3 different users, and all 3 send `HOLD` and then `BUY` for the same seats, in the same order, at the same time. It counts the replies, and it passes only if every seat was held once and bought once.

The test buys every open seat of the event, so run it on a copy of the database, not on the real `tickets.db`:

1. Copy `TicketServer/tickets.db` to somewhere else, for example `C:/temp/test-copy.db`.
2. Start the server on the copy:

   ```
   cd TicketServer
   mvn compile exec:java -Dexec.args="C:/temp/test-copy.db"
   ```

3. In a second terminal, run the test:

   ```
   cd TicketServer
   java -cp target/classes ticketserver.RaceTest
   ```

   It uses event 1. To use another event, put its id at the end, for example `ticketserver.RaceTest 2`.

Output from a run on Mon Dec 7:

```
3 clients are racing for the same 100 seats of event 1...
race1: bought 35 seat(s), server rejected 65 hold(s) and 65 buy(s)
race2: bought 33 seat(s), server rejected 67 hold(s) and 67 buy(s)
race3: bought 32 seat(s), server rejected 68 hold(s) and 68 buy(s)
Seats raced for: 100
Seats held and bought exactly once: 100
Seats the server now shows as SOLD: 100
PASS: no seat was double-booked
```

All 3 clients asked for all 100 seats (300 holds and 300 buys), and the server let exactly 100 of each through. Afterwards the copy of the database had 100 orders for that event and no seat with more than one order.

## Progress Log

| Day | Date | Who | What was done | Screenshot |
|---|---|---|---|---|
| 1 | Sun Nov 29 2026 | Sadeq | Project foundation: Maven server and client projects, text protocol on port 8000, multithreaded server with one thread per client and a timestamped log, SQLite database with users/events/seats/orders and seed data, client `ServerConnection`/`Session`/`SceneSwitcher` helpers, and a placeholder connect screen. | ![Day 1](docs/screenshots/day01-server.png) |
| 3 | Tue Dec 1 2026 | Mahdi | Server-side seat holds: `HOLD`/`RELEASE` commands on `Database`/`ClientHandler`, synchronized seat availability checks so two clients can't hold the same seat, and a shared `HoldExpirationChecker` background thread that releases holds after 2 minutes and restores the seat to `AVAILABLE`. | ![Day 3](docs/screenshots/day03-seat-holds.png) |
| 4 | Wed Dec 2 2026 | Mahdi | Server-side ticket purchasing: the `BUY` command validates login, hold ownership, and hold expiration (checked directly against `hold_expires_at`, not just the background checker), then updates the seat to `SOLD` and inserts the order in one atomic, rolled-back-on-failure database transaction. | ![Day 4](docs/screenshots/day04-buy-tickets.png) |
| 5 | Thu Dec 3 2026 | Mahdi | Client-side hold-to-buy flow: clicking an available seat sends `HOLD` and turns it yellow on success, a per-second JavaFX `Timeline` countdown shows the two minutes remaining, and clicking **Buy** sends `BUY`, shows a confirmation with the event/seat/price, and marks the seat `SOLD`. Server errors (seat taken, hold expired) are shown and the seat map is refreshed from the server. Added minimal login, event list and seat map screens so the flow has screens to run on, since those hadn't been built yet. | ![Day 5](docs/screenshots/day05-hold-buy.png) ![Day 5 hold](docs/screenshots/day05-hold.png) |
| 6 | Fri Dec 4 2026 | Mahdi | Ticket cancellation: `MY_ORDERS` and `CANCEL` commands on `Database`/`ClientHandler`, with a new `Order` model on both sides. Cancelling an order sets it to `CANCELLED` and reopens the seat to `AVAILABLE` in one transaction, checked for order ownership and double-cancellation. Added a **My Tickets** screen (reachable from the events screen) listing the logged-in user's orders with a **Cancel Ticket** button; the freed seat shows up as available again the next time its seat map is loaded. No live broadcast yet — that stays for the `SEAT_UPDATE` push message on a later day. | ![Day 6 My Tickets](docs/screenshots/day06-my-tickets.png) ![Day 6 cancel](docs/screenshots/day06-cancel.png) |
| 7 | Sat Dec 5 2026 | Sadeq | Live seat updates: the server now sends `SEAT_UPDATE` to every client viewing the same event whenever a seat is held, released, bought, or a hold expires (`ClientRegistry.broadcastSeatUpdate`). On the client, `ServerConnection` reads the socket on its own listener thread, gives normal replies back to the screen that asked, and passes seat updates to the seat map with `Platform.runLater`, so seats change color in every open window without refreshing. | |
| 8 | Sun Dec 6 2026 | Mahdi | Disconnect cleanup and error popups: `ClientHandler` now tracks the seats each connection holds and releases them (`Database.releaseHeldSeatsForUser`) whenever that connection ends, for any reason, or on `LOGOUT`, broadcasting `SEAT_UPDATE` for each one so other clients see the seat reopen live. On the client, `ServerConnection.sendAndReceive` now times out instead of blocking forever, closes the connection on a timeout so a late reply can't be mistaken for a new one, and reports an unexpected disconnect exactly once through a `ConnectionLostListener`. JavaFX `Alert` popups now cover a server that's unreachable, a connection lost mid-session, and a seat taken by someone else (with the seat map refreshed and the seat never falsely marked as held locally); normal app shutdown and an already-reported disconnect don't trigger extra popups. | ![Day 8 disconnect](docs/screenshots/day08-disconnect.png) ![Day 8 server error](docs/screenshots/day08-server-error.png) ![Day 8 seat error](docs/screenshots/day08-seat-error.png) |
| 8 | Sun Dec 6 2026 | Sadeq | Repo cleanup: removed the standalone console prototypes and IntelliJ module files from the repo root (`Events/`, `LoginPage/` and the loose `.java` files), so the repo only holds the two Maven projects the app is built from, `TicketServer/` and `TicketClient/`. | |
| 9 | Mon Dec 7 2026 | Sadeq | Race test: added `RaceTest.java`, where 3 clients log in as different users and all try to hold and buy the same 100 seats at the same time. Every seat was sold exactly once and the other 200 holds and 200 buys were rejected, so no seat was double-booked (see the Race Test section). Also added a client/server diagram to the README. | |
| 11 | Wed Dec 9 2026 | Sadeq | Client cleanup: the code that reads events, seats and orders out of the server's reply is now all in `ServerConnection`, which builds each object with its normal constructor. `Event`, `Seat` and `Order` on the client are now plain data classes with a constructor and getters. No change to how the app behaves. | |
| 12 | Wed Dec 9 2026 | Sadeq | Client cleanup: removed the `SeatUpdateListener` interface. `ServerConnection` now keeps the open `SeatMapController` and calls its `onSeatUpdate` method directly when a `SEAT_UPDATE` message comes in. The seat colors still update live the same way as before. | |
| 13 | Thu Dec 10 2026 | Sadeq | Final cleanup before the demo: `ServerConnection` now handles a lost connection itself (it goes back to the start screen and shows the popup), so the `ConnectionLostListener` interface and the handler class in `StartController` are gone. The "closed on purpose" flag is now set in a `synchronized` method. Also removed three methods that nothing was calling (`toProtocolString` on the client's `Event` and `Seat`, and `ClientRegistry.broadcast`). The app behaves the same as before. | |
| 14 | Thu Dec 10 2026 | Sadeq | Added `AI_DOCUMENTATION.md`. It explains how the team used AI on this project: help with the hardest parts of the code (shown with the exact lines), help with compile errors and Git/GitHub errors, and writing the README. No code changes. | |
