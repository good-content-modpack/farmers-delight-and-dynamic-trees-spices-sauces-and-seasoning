package com.goodcontent.spicesandseasoning.natural;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NaturalPermitFreshWorldTest {
    @Test void permitsOnlyOrdinaryOwnerAndNativeLockFiles(@TempDir Path directory) throws IOException {
        Path world = Files.createDirectory(directory.resolve("world"));
        Files.writeString(world.resolve(".natural-owner"), "owner\n");
        assertDoesNotThrow(() -> NaturalPermit.requireFreshWorld(world));
        Path lock = world.resolve("session.lock");
        Files.writeString(lock, "regular lock");
        assertDoesNotThrow(() -> NaturalPermit.requireFreshWorld(world));
        Files.delete(lock);
        Files.createDirectory(lock);
        assertThrows(IOException.class, () -> NaturalPermit.requireFreshWorld(world));
        Files.delete(lock);
        Path unrelated = Files.writeString(directory.resolve("otherwise unrelated"), "untouched");
        Files.createSymbolicLink(lock, unrelated);
        assertThrows(IOException.class, () -> NaturalPermit.requireFreshWorld(world));
        assertEquals("untouched", Files.readString(unrelated));
    }
}
