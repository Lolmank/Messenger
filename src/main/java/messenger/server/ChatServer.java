package messenger.server;

import messenger.db.Database;
import messenger.db.MessageDao;
import messenger.db.RoomDao;
import messenger.db.UserDao;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class ChatServer {
    private final int port;
    private final Database db;

    public ChatServer(int port, Database db) {
        this.port = port;
        this.db = db;
    }

    public void start() throws IOException {
        UserDao users = new UserDao(db);
        RoomDao rooms = new RoomDao(db);
        MessageDao messages = new MessageDao(db);
        ChatService chat = new ChatService(); // one service shared by all clients

        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("Server started on port " + port);

            while (true) {
                Socket socket = serverSocket.accept();
                try {
                    new Thread(new ClientHandler(socket, chat, users, rooms, messages)).start();
                } catch (IOException e) {
                    // this one client's streams failed; drop it, keep the server running
                    try {
                        socket.close();
                    } catch (IOException ignored) {
                        // already closed
                    }
                }
            }
        }
    }

    public static void main(String[] args) throws IOException {
        // is the socket fine?
        // TODO: also wtf System.getenv() replace that
        Database db = new Database(
                "jdbc:mysql://localhost:3306/messenger",
                System.getenv().getOrDefault("DB_USER", "root"),
                System.getenv().getOrDefault("DB_PASSWORD", ""));
        new ChatServer(5000, db).start();
    }
}