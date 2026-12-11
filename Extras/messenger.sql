-- schema.sql
-- Creates two identical databases: `messenger` (used by the server) and
-- `messenger_test` (used by the tests). Each gets the tables users, rooms and
-- messages, the stored procedure insert_message, and the room `general`.
--
-- Needs MySQL 8.0.16 or newer: older versions accept CHECK but silently ignore it.
-- Safe to run more than once: tables and data are kept, the procedure is replaced.

-- ===========================================================================
-- database: messenger
-- ===========================================================================
CREATE DATABASE IF NOT EXISTS messenger CHARACTER SET utf8mb4;
USE messenger;

-- ---------------------------------------------------------------------------
-- users: one row per account
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
                                     id         INT          NOT NULL AUTO_INCREMENT,
                                     username   VARCHAR(30)  NOT NULL,
    password   VARCHAR(256) NOT NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (id),
    CONSTRAINT uq_users_username UNIQUE (username),

    -- EXTRA CONSTRAINT: username must be 3-30 letters, digits or _.
    -- The server already validates this, but the database is the last line of
    -- defence: a bug or a second client must not be able to store a bad name.
    CONSTRAINT chk_users_username CHECK (username REGEXP '^[A-Za-z0-9_]{3,30}$')
    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------------------------------------------------------------------------
-- rooms: one row per chat room
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS rooms (
                                     id         INT         NOT NULL AUTO_INCREMENT,
                                     name       VARCHAR(30) NOT NULL,
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (id),
    CONSTRAINT uq_rooms_name UNIQUE (name),

    -- EXTRA CONSTRAINT: room names are lowercase, 2-30 letters, digits or -.
    -- The 'c' flag makes the match case-sensitive; without it the default
    -- case-insensitive collation would accept 'Games' and the lowercase rule
    -- (which also keeps 'Games' and 'games' from being two rooms) would be lost.
    CONSTRAINT chk_rooms_name CHECK (REGEXP_LIKE(name, '^[a-z0-9-]{2,30}$', 'c'))
    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------------------------------------------------------------------------
-- messages: one row per message, from every room and every private chat
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS messages (
                                        id          INT           NOT NULL AUTO_INCREMENT,
                                        sender_id   INT           NOT NULL,
                                        room_id     INT           NULL,
                                        receiver_id INT           NULL,
                                        text        VARCHAR(500)  NOT NULL,
    sent_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (id),

    -- ON DELETE RESTRICT (sender_id -> users): a message is chat history shared
    -- with other people. Deleting it silently when an account is removed would
    -- leave holes in other users' conversations. SET NULL is impossible because
    -- sender_id is NOT NULL (and the history query needs the sender's name).
    -- RESTRICT makes the application remove or archive the messages on purpose
    -- before it deletes a user.
    CONSTRAINT fk_messages_sender
    FOREIGN KEY (sender_id) REFERENCES users (id) ON DELETE RESTRICT,

    -- ON DELETE RESTRICT (room_id -> rooms): SET NULL would turn a room message
    -- into a row with neither room nor receiver, which chk_messages_one_target
    -- forbids. CASCADE (delete the room's messages with the room) would be the
    -- logical choice, but MySQL refuses CASCADE / SET NULL on a column that is
    -- used in a CHECK constraint (error 3823), and room_id is used in
    -- chk_messages_one_target. So a room that still has messages cannot be
    -- deleted by accident; its messages have to be deleted first.
    CONSTRAINT fk_messages_room
    FOREIGN KEY (room_id) REFERENCES rooms (id) ON DELETE RESTRICT,

    -- ON DELETE RESTRICT (receiver_id -> users): same reasoning as room_id.
    -- SET NULL would leave a private message with no receiver (violating
    -- chk_messages_one_target), and MySQL does not allow CASCADE on a column
    -- used in a CHECK. A user who still has received messages cannot be
    -- deleted until those messages are dealt with.
    CONSTRAINT fk_messages_receiver
    FOREIGN KEY (receiver_id) REFERENCES users (id) ON DELETE RESTRICT,

    -- REQUIRED BY THE SPEC: every message is either a room message or a private
    -- message, never both and never neither (exactly one of the two is NULL).
    CONSTRAINT chk_messages_one_target
    CHECK ((room_id IS NULL) <> (receiver_id IS NULL)),

    -- EXTRA CONSTRAINT: nobody can send a private message to themselves (the
    -- server rejects W to yourself too). For room messages receiver_id is NULL,
    -- the comparison is NULL and the check passes.
    CONSTRAINT chk_messages_not_self CHECK (sender_id <> receiver_id),

    -- EXTRA CONSTRAINT: a message cannot be empty (the command parser needs at
    -- least one character for MSG and W). The upper limit of 500 is the column
    -- type VARCHAR(500).
    CONSTRAINT chk_messages_text_not_empty CHECK (CHAR_LENGTH(text) >= 1),

    -- EXTRA INDEX (not a constraint, for speed): "the last N messages of a room"
    -- filters by room_id and sorts by id. This index serves that query without
    -- sorting the whole room, and it also serves as the index for fk_messages_room.
    INDEX idx_messages_room_id (room_id, id)
    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------------------------------------------------------------------------
-- insert_message: stores one message and returns its new id in p_id.
-- Pass NULL for p_room_id (private message) or for p_receiver_id (room message);
-- the CHECK constraints on `messages` reject anything else. sent_at is filled in
-- by the column default (the current time of the database server).
-- Dropped and recreated each time so that re-running this script updates it.
-- ---------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS insert_message;

DELIMITER //
CREATE PROCEDURE insert_message(
    IN  p_sender_id   INT,
    IN  p_room_id     INT,
    IN  p_receiver_id INT,
    IN  p_text        VARCHAR(500),
    OUT p_id          INT
)
BEGIN
INSERT INTO messages (sender_id, room_id, receiver_id, text)
VALUES (p_sender_id, p_room_id, p_receiver_id, p_text);

SET p_id = LAST_INSERT_ID();
END //
DELIMITER ;

-- The room `general` must always exist: every user is put into it after LOGIN.
-- INSERT IGNORE makes re-running the script harmless (rooms.name is UNIQUE).
INSERT IGNORE INTO rooms (name) VALUES ('general');

-- ===========================================================================
-- database: messenger_test
-- ===========================================================================
CREATE DATABASE IF NOT EXISTS messenger_test CHARACTER SET utf8mb4;
USE messenger_test;

-- ---------------------------------------------------------------------------
-- users: one row per account
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
                                     id         INT          NOT NULL AUTO_INCREMENT,
                                     username   VARCHAR(30)  NOT NULL,
    password   VARCHAR(256) NOT NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (id),
    CONSTRAINT uq_users_username UNIQUE (username),

    -- EXTRA CONSTRAINT: username must be 3-30 letters, digits or _.
    -- The server already validates this, but the database is the last line of
    -- defence: a bug or a second client must not be able to store a bad name.
    CONSTRAINT chk_users_username CHECK (username REGEXP '^[A-Za-z0-9_]{3,30}$')
    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------------------------------------------------------------------------
-- rooms: one row per chat room
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS rooms (
                                     id         INT         NOT NULL AUTO_INCREMENT,
                                     name       VARCHAR(30) NOT NULL,
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (id),
    CONSTRAINT uq_rooms_name UNIQUE (name),

    -- EXTRA CONSTRAINT: room names are lowercase, 2-30 letters, digits or -.
    -- The 'c' flag makes the match case-sensitive; without it the default
    -- case-insensitive collation would accept 'Games' and the lowercase rule
    -- (which also keeps 'Games' and 'games' from being two rooms) would be lost.
    CONSTRAINT chk_rooms_name CHECK (REGEXP_LIKE(name, '^[a-z0-9-]{2,30}$', 'c'))
    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------------------------------------------------------------------------
-- messages: one row per message, from every room and every private chat
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS messages (
                                        id          INT           NOT NULL AUTO_INCREMENT,
                                        sender_id   INT           NOT NULL,
                                        room_id     INT           NULL,
                                        receiver_id INT           NULL,
                                        text        VARCHAR(500)  NOT NULL,
    sent_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (id),

    -- ON DELETE RESTRICT (sender_id -> users): a message is chat history shared
    -- with other people. Deleting it silently when an account is removed would
    -- leave holes in other users' conversations. SET NULL is impossible because
    -- sender_id is NOT NULL (and the history query needs the sender's name).
    -- RESTRICT makes the application remove or archive the messages on purpose
    -- before it deletes a user.
    CONSTRAINT fk_messages_sender
    FOREIGN KEY (sender_id) REFERENCES users (id) ON DELETE RESTRICT,

    -- ON DELETE RESTRICT (room_id -> rooms): SET NULL would turn a room message
    -- into a row with neither room nor receiver, which chk_messages_one_target
    -- forbids. CASCADE (delete the room's messages with the room) would be the
    -- logical choice, but MySQL refuses CASCADE / SET NULL on a column that is
    -- used in a CHECK constraint (error 3823), and room_id is used in
    -- chk_messages_one_target. So a room that still has messages cannot be
    -- deleted by accident; its messages have to be deleted first.
    CONSTRAINT fk_messages_room
    FOREIGN KEY (room_id) REFERENCES rooms (id) ON DELETE RESTRICT,

    -- ON DELETE RESTRICT (receiver_id -> users): same reasoning as room_id.
    -- SET NULL would leave a private message with no receiver (violating
    -- chk_messages_one_target), and MySQL does not allow CASCADE on a column
    -- used in a CHECK. A user who still has received messages cannot be
    -- deleted until those messages are dealt with.
    CONSTRAINT fk_messages_receiver
    FOREIGN KEY (receiver_id) REFERENCES users (id) ON DELETE RESTRICT,

    -- REQUIRED BY THE SPEC: every message is either a room message or a private
    -- message, never both and never neither (exactly one of the two is NULL).
    CONSTRAINT chk_messages_one_target
    CHECK ((room_id IS NULL) <> (receiver_id IS NULL)),

    -- EXTRA CONSTRAINT: nobody can send a private message to themselves (the
    -- server rejects W to yourself too). For room messages receiver_id is NULL,
    -- the comparison is NULL and the check passes.
    CONSTRAINT chk_messages_not_self CHECK (sender_id <> receiver_id),

    -- EXTRA CONSTRAINT: a message cannot be empty (the command parser needs at
    -- least one character for MSG and W). The upper limit of 500 is the column
    -- type VARCHAR(500).
    CONSTRAINT chk_messages_text_not_empty CHECK (CHAR_LENGTH(text) >= 1),

    -- EXTRA INDEX (not a constraint, for speed): "the last N messages of a room"
    -- filters by room_id and sorts by id. This index serves that query without
    -- sorting the whole room, and it also serves as the index for fk_messages_room.
    INDEX idx_messages_room_id (room_id, id)
    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------------------------------------------------------------------------
-- insert_message: stores one message and returns its new id in p_id.
-- Pass NULL for p_room_id (private message) or for p_receiver_id (room message);
-- the CHECK constraints on `messages` reject anything else. sent_at is filled in
-- by the column default (the current time of the database server).
-- Dropped and recreated each time so that re-running this script updates it.
-- ---------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS insert_message;

USE messenger;
DROP PROCEDURE IF EXISTS insert_message;
DELIMITER //
CREATE PROCEDURE insert_message(
    IN p_sender_id   INT,
    IN p_room_id     INT,
    IN p_receiver_id INT,
    IN p_text        VARCHAR(500)
)
BEGIN
INSERT INTO messages (sender_id, room_id, receiver_id, text)
VALUES (p_sender_id, p_room_id, p_receiver_id, p_text);

SELECT m.id, m.sender_id, u.username, m.room_id, m.receiver_id, m.text, m.sent_at
FROM messages m
         JOIN users u ON u.id = m.sender_id
WHERE m.id = LAST_INSERT_ID();
END //
DELIMITER ;

USE messenger_test;
DROP PROCEDURE IF EXISTS insert_message;
DELIMITER //
CREATE PROCEDURE insert_message(
    IN p_sender_id   INT,
    IN p_room_id     INT,
    IN p_receiver_id INT,
    IN p_text        VARCHAR(500)
)
BEGIN
INSERT INTO messages (sender_id, room_id, receiver_id, text)
VALUES (p_sender_id, p_room_id, p_receiver_id, p_text);

SELECT m.id, m.sender_id, u.username, m.room_id, m.receiver_id, m.text, m.sent_at
FROM messages m
         JOIN users u ON u.id = m.sender_id
WHERE m.id = LAST_INSERT_ID();
END //
DELIMITER ;

USE messenger;
DROP PROCEDURE IF EXISTS insert_room;
DELIMITER //
CREATE PROCEDURE insert_room(IN p_name VARCHAR(30))
BEGIN
INSERT INTO rooms (name) VALUES (p_name);
SELECT id, name, created_at FROM rooms WHERE id = LAST_INSERT_ID();
END //
DELIMITER ;

USE messenger_test;
DROP PROCEDURE IF EXISTS insert_room;
DELIMITER //
CREATE PROCEDURE insert_room(IN p_name VARCHAR(30))
BEGIN
INSERT INTO rooms (name) VALUES (p_name);
SELECT id, name, created_at FROM rooms WHERE id = LAST_INSERT_ID();
END //
DELIMITER ;

USE messenger;
DROP PROCEDURE IF EXISTS insert_user;
DELIMITER //
CREATE PROCEDURE insert_user(
    IN p_username VARCHAR(30),
    IN p_password VARCHAR(100)
)
BEGIN
INSERT INTO users (username, password) VALUES (p_username, SHA2(p_password, 256));

SELECT id, username, password, created_at
FROM users
WHERE id = LAST_INSERT_ID();
END //
DELIMITER ;

USE messenger_test;
DROP PROCEDURE IF EXISTS insert_user;
DELIMITER //
CREATE PROCEDURE insert_user(
    IN p_username VARCHAR(30),
    IN p_password VARCHAR(100)
)
BEGIN
INSERT INTO users (username, password) VALUES (p_username, SHA2(p_password, 256));

SELECT id, username, password, created_at
FROM users
WHERE id = LAST_INSERT_ID();
END //
DELIMITER ;

-- The room `general` must always exist: every user is put into it after LOGIN.
-- INSERT IGNORE makes re-running the script harmless (rooms.name is UNIQUE).
INSERT IGNORE INTO rooms (name) VALUES ('general');