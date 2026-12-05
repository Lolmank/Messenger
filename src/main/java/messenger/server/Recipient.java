package messenger.server;

public interface Recipient {
    public String getUsername();
    public String getCurrentRoom();
    public void send(String line);
}
