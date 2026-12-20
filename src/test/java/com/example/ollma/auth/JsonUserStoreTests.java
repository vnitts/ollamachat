package com.example.ollma.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonUserStoreTests {
    @TempDir
    Path temporaryDirectory;

    @Test
    void persistsUsersAndLooksThemUpCaseInsensitively() throws Exception {
        Path usersFile = temporaryDirectory.resolve("users.json");
        JsonUserStore store = new JsonUserStore(new ObjectMapper(), usersFile.toString());
        store.load();

        assertTrue(store.create("Alice", "$2a$hashed-password"));
        assertFalse(store.create("alice", "$2a$another-hash"));

        JsonUserStore reloaded = new JsonUserStore(new ObjectMapper(), usersFile.toString());
        reloaded.load();
        UserRecord user = reloaded.findByUsername("ALICE").orElseThrow();

        assertEquals("Alice", user.username());
        assertEquals("$2a$hashed-password", user.passwordHash());
        String persistedJson = Files.readString(usersFile);
        assertFalse(persistedJson.contains("another-hash"));
    }

    @Test
    void invalidUserDatabaseFailsInsteadOfStartingEmpty() throws Exception {
        Path usersFile = temporaryDirectory.resolve("users.json");
        Files.writeString(usersFile, "{invalid json");
        JsonUserStore store = new JsonUserStore(new ObjectMapper(), usersFile.toString());

        assertThrows(IllegalStateException.class, store::load);
    }
}
