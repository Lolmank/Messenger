package messenger.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class ChatClient {
    private static final String HOST = "localhost";
    private static final int PORT = 5000;

    public static void main(String[] args) {
        Socket socket;
        BufferedReader in;
        PrintWriter out;
        try {
            socket = new Socket(HOST, PORT);
            in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new PrintWriter(
                    new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
        } catch (IOException e) {
            System.out.println("Cannot connect to " + HOST + ":" + PORT + ". Is the server running?");
            return;
        }

        // second thread: prints everything the server sends
        new Thread(new ServerListener(in)).start();

        // this thread: sends every line typed on the keyboard
        try (BufferedReader keyboard = new BufferedReader(new InputStreamReader(System.in))) {
            String line;
            while ((line = keyboard.readLine()) != null) {
                out.println(line);
                if (line.strip().equalsIgnoreCase("QUIT")) {
                    return; // the server answers "OK Bye!" and closes the connection
                }
            }
            // keyboard input ended (Ctrl+D / Ctrl+Z) without QUIT: tell the server we're done
            socket.shutdownOutput();
        } catch (IOException e) {
            // keyboard or socket failed; the listener reports the disconnect
        }
    }
}