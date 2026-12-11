package messenger.tests;

import messenger.db.Database;
import messenger.db.MessageDao;
import messenger.db.UserDao;
import messenger.server.ChatServer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ManyClientsTest {
    private static final int PORT = 5555;
    private static final int CLIENTS = 10;
    private static final int MESSAGES_PER_CLIENT = 100;
    private static final int TOTAL = CLIENTS * MESSAGES_PER_CLIENT; // 1000

    private static Database db;

    // one connected test client: its socket, its streams, and a counter of the MSG lines it received
    private static class Client {
        final String username;
        final Socket socket;
        final BufferedReader in;
        final PrintWriter out;
        final AtomicInteger msgLines = new AtomicInteger();

        Client(String username) throws IOException {
            this.username = username;
            this.socket = new Socket("localhost", PORT);
            this.socket.setSoTimeout(10_000); // a stuck read fails the test instead of hanging
            this.in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            this.out = new PrintWriter(
                    new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
        }
    }

    @BeforeAll
    static void startServer() throws Exception {
        db = TestDb.database();
        ChatServer server = new ChatServer(PORT, db);

        // start() never returns, so it runs in a background thread; a daemon thread
        // does not keep the JVM alive after the tests are done
        Thread serverThread = new Thread(() -> {
            try {
                server.start();
            } catch (IOException e) {
                e.printStackTrace();
            }
        });
        serverThread.setDaemon(true);
        serverThread.start();

        // wait until the server accepts connections (at most 5 seconds)
        long deadline = System.currentTimeMillis() + 5_000;
        while (true) {
            try (Socket probe = new Socket("localhost", PORT)) {
                break;
            } catch (IOException e) {
                if (System.currentTimeMillis() > deadline) {
                    throw new IllegalStateException("Server did not start on port " + PORT, e);
                }
                Thread.sleep(100);
            }
        }
    }

    @BeforeEach
    void cleanDatabase() throws Exception {
        TestDb.clean(db);
    }

    @Test
    @Timeout(60)
    void tenClientsSendAHundredMessagesEach() throws Exception {
        UserDao users = new UserDao(db);
        MessageDao messageDao = new MessageDao(db);
        List<Client> clients = new ArrayList<>();
        List<Thread> readers = new ArrayList<>();
        List<Thread> senders = new ArrayList<>();

        try {
            // register 10 users
            for (int i = 0; i < CLIENTS; i++) {
                users.register("user" + i, "pass1234");
            }

            // open 10 sockets and log in one after another. The database is empty,
            // so after "OK Welcome" there is no history to read.
            for (int i = 0; i < CLIENTS; i++) {
                Client c = new Client("user" + i);
                clients.add(c);
                c.out.println("LOGIN " + c.username + " pass1234");
                String answer = c.in.readLine();
                assertNotNull(answer, c.username + ": the server closed the connection");
                assertTrue(answer.startsWith("OK Welcome"),
                        c.username + " got this answer to LOGIN: " + answer);
            }

            // every client reads in its own thread and counts its MSG lines
            // (INFO lines about other users joining are not counted)
            CountDownLatch allReceived = new CountDownLatch(CLIENTS);
            for (Client c : clients) {
                Thread reader = new Thread(() -> {
                    try {
                        String line;
                        while ((line = c.in.readLine()) != null) {
                            if (line.startsWith("MSG ") && c.msgLines.incrementAndGet() == TOTAL) {
                                allReceived.countDown();
                            }
                        }
                    } catch (IOException e) {
                        // socket closed or timed out; the assertions below report the count
                    }
                });
                reader.setDaemon(true);
                reader.start();
                readers.add(reader);
            }

            // only now start the 10 sender threads; the gate lets them all begin together
            CountDownLatch startGate = new CountDownLatch(1);
            for (Client c : clients) {
                Thread sender = new Thread(() -> {
                    try {
                        startGate.await();
                    } catch (InterruptedException e) {
                        return;
                    }
                    for (int k = 1; k <= MESSAGES_PER_CLIENT; k++) {
                        c.out.println("MSG message " + k + " from " + c.username);
                    }
                });
                sender.setDaemon(true);
                sender.start();
                senders.add(sender);
            }
            startGate.countDown();

            // wait at most 10 seconds until every client has received all 1000 lines
            boolean received = allReceived.await(10, TimeUnit.SECONDS);
            Thread.sleep(300); // a moment to catch lines that arrive too many times

            StringBuilder counts = new StringBuilder();
            for (Client c : clients) {
                counts.append(c.username).append('=').append(c.msgLines.get()).append(' ');
            }
            assertTrue(received, "not every client received " + TOTAL + " MSG lines within 10 seconds: "
                    + counts);
            for (Client c : clients) {
                assertEquals(TOTAL, c.msgLines.get(), c.username + " received the wrong number of MSG lines");
            }
            assertEquals(TOTAL, messageDao.count());
        } finally {
            for (Client c : clients) {
                try {
                    c.socket.close();
                } catch (IOException ignored) {
                    // already closed
                }
            }
            for (Thread t : senders) {
                t.join(2_000);
            }
            for (Thread t : readers) {
                t.join(2_000);
            }
        }
    }
}