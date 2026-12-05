package messenger.model;

import java.time.LocalDateTime;
import java.util.regex.Pattern;

import messenger.exception.InvalidPasswordException;
import messenger.exception.InvalidUsernameException;

public class User {
    private int id;
    private String username;
    private String password;
    private LocalDateTime createdAt;

    public static final int MIN_USERNAME_LENGTH = 3;
    private static final Pattern USERNAME_PATTERN = Pattern.compile("[A-Za-z0-9_]{3,30}");
    public static final int MIN_PASSWORD_LENGTH = 4;

    // these functions will probably grow with more checks
    // don't convert the return into a boolean expression using checks
    // it'll (probably) grow and we'll need to convert it back to
    // if checks anyways
    public static boolean UsernameIsValid(String username) {
        if (username == null || !USERNAME_PATTERN.matcher(username).matches())
            return false;

        return true;
    }

    public static boolean PasswordIsValid(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH)
            return false;

        return true;
    }

    public User(int id, String username, String password, LocalDateTime createdAt)
            throws InvalidUsernameException, InvalidPasswordException {
        if (!UsernameIsValid(username))
            throw new InvalidUsernameException("Username too short!");
        if (!PasswordIsValid(password))
            throw new InvalidPasswordException("Password too short!");

        this.id = id;
        this.username = username;
        this.password = password;
        this.createdAt = createdAt;
    }

    public int getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}