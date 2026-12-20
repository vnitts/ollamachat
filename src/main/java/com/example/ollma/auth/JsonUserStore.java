package com.example.ollma.auth;

import jakarta.annotation.PostConstruct;
import tools.jackson.core.JacksonException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
public class JsonUserStore {
    private final ObjectMapper objectMapper;
    private final Path usersFile;
    private final Map<String, UserRecord> users = new LinkedHashMap<>();

    public JsonUserStore(
            ObjectMapper objectMapper,
            @Value("${app.auth.users-file:data/users.json}") String usersFile) {
        this.objectMapper = objectMapper;
        this.usersFile = Path.of(usersFile).toAbsolutePath().normalize();
    }

    @PostConstruct
    synchronized void load() {
        if (!Files.exists(usersFile)) {
            return;
        }
        try {
            UserRecord[] storedUsers = objectMapper.readValue(usersFile.toFile(), UserRecord[].class);
            if (storedUsers == null) {
                throw new IllegalStateException("User database must contain a JSON array.");
            }
            for (UserRecord user : storedUsers) {
                if (user == null || user.username() == null || user.passwordHash() == null
                        || user.username().isBlank() || user.passwordHash().isBlank()
                        || users.putIfAbsent(key(user.username()), user) != null) {
                    throw new IllegalStateException("User database contains an invalid or duplicate user.");
                }
            }
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to read the user database at " + usersFile + ".", exception);
        }
    }

    public synchronized Optional<UserRecord> findByUsername(String username) {
        return Optional.ofNullable(users.get(key(username)));
    }

    public synchronized boolean create(String username, String passwordHash) {
        String normalizedUsername = key(username);
        if (users.containsKey(normalizedUsername)) {
            return false;
        }

        UserRecord user = new UserRecord(username, passwordHash);
        Map<String, UserRecord> updatedUsers = new LinkedHashMap<>(users);
        updatedUsers.put(normalizedUsername, user);
        persist(updatedUsers);
        users.put(normalizedUsername, user);
        return true;
    }

    private void persist(Map<String, UserRecord> updatedUsers) {
        Path parent = usersFile.getParent();
        Path temporaryFile = null;
        try {
            Files.createDirectories(parent);
            temporaryFile = Files.createTempFile(parent, usersFile.getFileName().toString(), ".tmp");
            objectMapper.writeValue(temporaryFile.toFile(), new ArrayList<>(updatedUsers.values()));
            try {
                Files.move(temporaryFile, usersFile,
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporaryFile, usersFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to persist the user database at " + usersFile + ".", exception);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to serialize the user database at " + usersFile + ".", exception);
        } finally {
            if (temporaryFile != null) {
                try {
                    Files.deleteIfExists(temporaryFile);
                } catch (IOException exception) {
                    throw new IllegalStateException("Unable to clean up the temporary user database file.", exception);
                }
            }
        }
    }

    private static String key(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }
}
