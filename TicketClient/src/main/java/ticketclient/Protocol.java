package ticketclient;

public class Protocol {
    public static final int PORT = 8000;

    public static final String FIELD_SEPARATOR = "|";
    public static final String LIST_SEPARATOR = ";";
    public static final String ITEM_SEPARATOR = ",";

    public static final String REGISTER = "REGISTER";
    public static final String LOGIN = "LOGIN";
    public static final String LOGOUT = "LOGOUT";
    public static final String GET_EVENTS = "GET_EVENTS";
    public static final String GET_SEATS = "GET_SEATS";
    public static final String HOLD = "HOLD";
    public static final String RELEASE = "RELEASE";
    public static final String BUY = "BUY";
    public static final String MY_ORDERS = "MY_ORDERS";
    public static final String CANCEL = "CANCEL";
    public static final String QUIT = "QUIT";

    public static final String OK = "OK";
    public static final String ERROR = "ERROR";
    public static final String REGISTERED = "REGISTERED";
    public static final String LOGGED_IN = "LOGGED_IN";
    public static final String LOGGED_OUT = "LOGGED_OUT";
    public static final String EVENTS = "EVENTS";
    public static final String SEATS = "SEATS";
    public static final String SEAT_UPDATE = "SEAT_UPDATE";
    public static final String RELEASED = "RELEASED";
    public static final String ORDERS = "ORDERS";
    public static final String CANCELLED = "CANCELLED";

    public static final String AVAILABLE = "AVAILABLE";
    public static final String HELD = "HELD";
    public static final String SOLD = "SOLD";
    public static final String ACTIVE = "ACTIVE";

    public static String join(String... fields) {
        StringBuilder message = new StringBuilder();
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) {
                message.append(FIELD_SEPARATOR);
            }
            message.append(fields[i]);
        }
        return message.toString();
    }

    public static String[] splitFields(String message) {
        return message.split("\\|", -1);
    }
}
