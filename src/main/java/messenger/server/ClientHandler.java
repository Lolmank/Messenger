package messenger.server;

import messenger.db.MessageDao;
import messenger.db.RoomDao;
import messenger.db.UserDao;
import messenger.exception.InvalidCommandException;
import messenger.exception.UsernameTakenException;
import messenger.model.Message;
import messenger.model.Room;
import messenger.model.User;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public class ClientHandler implements Runnable, Recipient {
    private static final String DEFAULT_ROOM = "general";
    private static final int HISTORY_LIMIT = 20;
    private static final int MAX_MESSAGE_LENGTH = 500;
    private static final Pattern USERNAME_PATTERN = Pattern.compile("[A-Za-z0-9_]{3,30}");
    private static final Pattern ROOM_PATTERN = Pattern.compile("[a-z0-9-]{2,30}");

    private final Socket socket;
    private final BufferedReader in;
    private final PrintWriter out;
    private final ChatService chat;
    private final UserDao users;
    private final RoomDao rooms;
    private final MessageDao messages;

    // volatile: other client threads read these via getUsername() / getCurrentRoom()
    private volatile User user;
    private volatile Room currentRoom;

    public ClientHandler(Socket socket, ChatService chat, UserDao users,
                         RoomDao rooms, MessageDao messages) throws IOException {
        this.socket = socket;
        this.chat = chat;
        this.users = users;
        this.rooms = rooms;
        this.messages = messages;
        this.in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        this.out = new PrintWriter(
                new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
    }

    @Override
    public void run() {
        try {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.isBlank())
                    continue;

                try {
                    Command c = CommandParser.parse(line);
                    dispatch(c);
                    if (c.getName().equals("QUIT")) {
                        break;
                    }
                } catch (InvalidCommandException e) {
                    send("ERROR " + e.getMessage());
                } catch (SQLException e) {
                    send("ERROR Database error");
                }
            }
        } catch (IOException e) {
            // client disconnected; cleanup happens below
        } finally {
            logout();
            try {
                socket.close();
            } catch (IOException e) {
                // already closed
            }
        }
    }

    @Override
    public void send(String line) {
        out.println(line);
    }

    @Override
    public String getUsername() {
        User u = user;
        return u == null ? null : u.getUsername();
    }

    @Override
    public String getCurrentRoom() {
        Room r = currentRoom;
        return r == null ? null : r.getName();
    }

    private void dispatch(Command c) throws SQLException {
        String name = c.getName();
        boolean allowedLoggedOut = name.equals("REGISTER") || name.equals("LOGIN") || name.equals("QUIT");
        if (user == null && !allowedLoggedOut) {
            send("ERROR Please log in first");
            return;
        }
        switch (name) {
            case "REGISTER" -> handleRegister(c);
            case "LOGIN" -> handleLogin(c);
            case "MSG" -> handleMsg(c);
            case "HISTORY" -> handleHistory(c);
            case "USERS" -> handleUsers(c);
            case "JOIN" -> handleJoin(c);
            case "ROOMS" -> handleRooms(c);
            case "W" -> handleWhisper(c);
            case "QUIT" -> handleQuit(c);
        }
    }

    private void handleRegister(Command c) throws SQLException {
        if (user != null) {
            send("ERROR You are already logged in");
            return;
        }
        String username = c.getArg(0);
        String password = c.getArg(1);
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            send("ERROR Username must be 3-30 letters, digits or _");
            return;
        }
        if (password.length() < 4) {
            send("ERROR Password must be at least 4 characters");
            return;
        }
        try {
            // should we make them log in or should this do so instantly?
            users.register(username, password);
            send("OK Registered. Please log in.");
        } catch (UsernameTakenException e) {
            send("ERROR " + e.getMessage());
        }
    }

    private void handleLogin(Command c) throws SQLException {
        if (user != null) {
            send("ERROR You are already logged in");
            return;
        }
        User found = users.checkLogin(c.getArg(0), c.getArg(1));
        if (found == null) {
            send("ERROR Wrong username or password");
            return;
        }

        Room general = rooms.findOrCreate(DEFAULT_ROOM);

        // ChatService reads the username and room from this handler, so set them first
        user = found;
        currentRoom = general;
        if (!chat.addOnline(this)) {
            user = null;
            currentRoom = null;
            send("ERROR " + found.getUsername() + " is already logged in");
            return;
        }

        send("OK Welcome " + found.getUsername() + "! You are in " + general.getName() + ". "
                + chat.countInRoom(general.getName()) + " online here.");
        sendLastMessages();
        chat.broadcastToRoom(general.getName(),
                "INFO " + found.getUsername() + " joined " + general.getName(),
                found.getUsername());
    }

    private void handleMsg(Command c) throws SQLException {
        if (user == null){
            send("ERROR You are not logged in");
            return;
        }
        String text = c.getArg(0);
        if (text.length() > MAX_MESSAGE_LENGTH) {
            send("ERROR Message is too long (max 500)");
            return;
        }
        Message m = messages.saveRoomMessage(user.getId(), currentRoom.getId(), text);
        // exceptUsername = null: everyone in the room, including the sender
        chat.broadcastToRoom(currentRoom.getName(), "MSG " + m.format(), null);
    }

    private void handleHistory(Command c) throws SQLException {
        if (sendLastMessages() == 0)
            send("INFO No messages yet");
    }

    private void handleUsers(Command c) {
        send("OK Online: " + String.join(", ", chat.onlineUsers()));
    }

    private void handleJoin(Command c) throws SQLException {
        if (user == null){
            send("ERROR You are not logged in");
            return;
        }
        String name = c.getArg(0).toLowerCase(Locale.ROOT);
        if (!ROOM_PATTERN.matcher(name).matches()) {
            send("ERROR Room name must be 2-30 letters, digits or -");
            return;
        }
        Room old = currentRoom;
        if (name.equals(old.getName())) {
            send("ERROR You are already in " + name);
            return;
        }

        Room target = rooms.findOrCreate(name);
        String me = user.getUsername();

        chat.broadcastToRoom(old.getName(), "INFO " + me + " left " + old.getName(), me);
        currentRoom = target;
        send("OK You are now in " + target.getName());
        sendLastMessages();
        chat.broadcastToRoom(target.getName(), "INFO " + me + " joined " + target.getName(), me);
    }

    private void handleRooms(Command c) throws SQLException {
        List<String> names = new ArrayList<>();
        for (Room r : rooms.findAll()) {
            names.add(r.getName());
        }
        send("OK Rooms: " + String.join(", ", names));
    }

    private void handleWhisper(Command c) throws SQLException {
        if (user == null){
            send("ERROR You are not logged in");
            return;
        }

        User receiver = users.findByUsername(c.getArg(0));
        if (receiver == null) {
            send("ERROR User " + c.getArg(0) + " not found");
            return;
        }
        if (receiver.getId() == user.getId()) {
            send("ERROR You cannot message yourself");
            return;
        }
        if (!chat.isOnline(receiver.getUsername())) {
            send("ERROR " + receiver.getUsername() + " is not online");
            return;
        }
        String text = c.getArg(1);
        if (text.length() > MAX_MESSAGE_LENGTH) {
            send("ERROR Message is too long (max 500)");
            return;
        }

        Message m = messages.savePrivateMessage(user.getId(), receiver.getId(), text);
        if (chat.sendPrivate(receiver.getUsername(), "PRIVATE " + m.format())) {
            send("OK Sent to " + receiver.getUsername());
        } else {
            // the receiver logged out between the check above and the send
            send("ERROR " + receiver.getUsername() + " is not online");
        }
    }

    private void handleQuit(Command c) {
        send("OK Bye!");
    }

    private void logout() {
        if (user == null){
            send("ERROR You are not logged in");
            return;
        }

        User u = user;
        Room r = currentRoom;
        if (u != null) {
            chat.removeOnline(u.getUsername());
            chat.broadcastToRoom(r.getName(), "INFO " + u.getUsername() + " left " + r.getName(),
                    u.getUsername());
            user = null;
            currentRoom = null;
        }
    }

    // sends the last messages of the current room, oldest first; returns how many were sent
    private int sendLastMessages() throws SQLException {
        List<Message> last = messages.findLastInRoom(currentRoom.getId(), HISTORY_LIMIT);
        for (Message m : last) {
            send("MSG " + m.format());
        }
        return last.size();
    }
}