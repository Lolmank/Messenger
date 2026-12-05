package messenger.server;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class ChatService {
    private final Map<String, Recipient> online = new HashMap<>();

    public synchronized boolean addOnline(Recipient r) {
        return online.putIfAbsent(r.getUsername(), r) == null;
    }

    public synchronized void removeOnline(String username) {
        online.remove(username);
    }

    public synchronized boolean isOnline(String username) {
        return online.containsKey(username);
    }

    public synchronized void broadcastToRoom(String room, String line, String exceptUsername) {
        for (Recipient r : online.values()) {
            if (Objects.equals(room, r.getCurrentRoom())
                    && !r.getUsername().equals(exceptUsername)) {
                r.send(line);
            }
        }
    }

    public synchronized boolean sendPrivate(String toUsername, String line) {
        Recipient r = online.get(toUsername);
        if (r == null)
            return false;

        // StringBuilder is just bloat here
        r.send("Private message: " + line);
        return true;
    }

    public synchronized int countInRoom(String room) {
        int count = 0;
        for (Recipient r : online.values())
            if (Objects.equals(room, r.getCurrentRoom()))
                count++;

        return count;
    }

    public synchronized List<String> onlineUsers() {
        List<Recipient> sorted = new ArrayList<>(online.values());
        sorted.sort(Comparator.comparing(Recipient::getUsername));

        List<String> result = new ArrayList<>();
        for (Recipient r : sorted)
            result.add(r.getUsername() + " (" + r.getCurrentRoom() + ")");

        return result;
    }
}