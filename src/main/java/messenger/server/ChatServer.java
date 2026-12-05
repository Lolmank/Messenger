package messenger.server;

import messenger.db.Database;
import messenger.db.MessageDao;
import messenger.db.RoomDao;
import messenger.db.UserDao;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;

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

    static void main(String[] args) throws IOException {
        String user = readFile("db_user.txt");
        String password = readFile("db_password.txt");

        Database db = new Database("jdbc:mysql://localhost:3306/messenger", user, password);
        new ChatServer(5000, db).start();
    }

    private static String readFile(String fileName) {
        try {
            return Files.readString(Path.of(fileName)).strip();
        } catch (IOException e) {
            System.out.println("Cannot read " + fileName + ". Create it in "
                    + Path.of("").toAbsolutePath() + " with the value on the first line.");
            System.exit(1);
            return null; // never reached, but the compiler needs a return
        }
    }
}