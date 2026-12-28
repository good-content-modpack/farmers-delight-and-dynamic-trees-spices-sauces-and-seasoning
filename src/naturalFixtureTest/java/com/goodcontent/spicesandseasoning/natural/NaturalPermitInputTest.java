package com.goodcontent.spicesandseasoning.natural;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class NaturalPermitInputTest {
    @TempDir Path root;

    @Test void authenticatedInputMustBeBoundedAndStrictUtf8() throws IOException {
        Path manifest = root.resolve("manifest.json");
        Files.writeString(manifest,"{\"world\":\"original\"}");
        String approved = NaturalPermit.hash(manifest);
        assertEquals("original",NaturalPermit.verifiedManifest(manifest,approved).get("world"));
        Files.writeString(manifest,"{\"world\":\"substituted\"}");
        assertThrows(IOException.class, () -> NaturalPermit.verifiedManifest(manifest,approved));
        Files.write(manifest,new byte[65537]);
        String largeHash=NaturalPermit.hash(manifest);
        assertThrows(IOException.class, () -> NaturalPermit.verifiedManifest(manifest,largeHash));
        Files.write(manifest,new byte[]{'{','"','a','"',':','"',(byte)0xC3,'"','}'});
        String invalidHash = NaturalPermit.hash(manifest);
        assertThrows(java.nio.charset.CharacterCodingException.class, () -> NaturalPermit.verifiedManifest(manifest,invalidHash));
    }

    @Test void nativeUnionRootAndEncodedFileMustNameTheActualApprovedJar() {
        Path jar = root.resolve("approved provider+.jar");
        String file = jar.toUri().toString();
        assertTrue(NaturalPermit.matchesCodeSource(file, jar));
        assertTrue(NaturalPermit.matchesCodeSource("jar:" + file + "!/", jar));
        assertTrue(NaturalPermit.matchesCodeSource("union:" + jar.toUri().getRawPath() + "%2311!/", jar));
        assertFalse(NaturalPermit.matchesCodeSource("file:/unapproved.jar#" + file + "!", jar));
        assertFalse(NaturalPermit.matchesCodeSource("jar:" + file + "!/different.jar", jar));
        assertFalse(NaturalPermit.matchesCodeSource("https://somewhere" + jar.toUri().getRawPath(), jar));
    }

    @Test void anOccupiedOutputNameIsNotAValidAttemptEvenIfItIsDangling() throws IOException {
        NaturalPermit.requireUnusedOutputs(root);
        for (String basename : new String[]{"events.jsonl","observer-raw.json","root-final.json"}) {
            Path output = root.resolve(basename);
            Files.createSymbolicLink(output,root.resolve("missing"));
            assertThrows(IOException.class, () -> NaturalPermit.requireUnusedOutputs(root));
            assertTrue(Files.isSymbolicLink(output));
            Files.delete(output);
        }
    }
}
