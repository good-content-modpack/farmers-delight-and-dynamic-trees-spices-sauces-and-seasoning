package com.goodcontent.spicesandseasoning.kettle;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class KettleLifecycleEvidenceTest {
    @TempDir Path root;

    @Test void exclusiveMarkerAndReceiptPreservePriorEvidence() throws IOException {
        var marker = root.resolve("marker");
        var other = root.resolve("other");
        Files.createSymbolicLink(marker, other);
        assertThrows(IOException.class, () -> KettleLifecycleEvidence.create(marker,"replacement"));
        assertFalse(Files.exists(other));
        var proof = root.resolve("result.json");
        var staging = root.resolve("result.json.part");
        Files.writeString(proof,"previous");
        assertThrows(IOException.class, () -> KettleLifecycleEvidence.publish(proof,"new proof"));
        assertEquals("previous",Files.readString(proof));
        assertEquals("new proof",Files.readString(staging));
        Files.delete(staging);
        Files.createSymbolicLink(staging,proof);
        assertThrows(IOException.class, () -> KettleLifecycleEvidence.publish(proof,"redirect"));
        assertEquals("previous",Files.readString(proof));
        var fresh = root.resolve("fresh.json");
        KettleLifecycleEvidence.publish(fresh,"only success");
        assertEquals("only success",Files.readString(fresh));
        assertFalse(Files.exists(root.resolve("fresh.json.part")));
    }

    @Test void resumeAdmissionBindsIdentityAndCompletedEscrow() throws IOException {
        String attempt = UUID.randomUUID().toString(), world = UUID.randomUUID().toString();
        var owner = new JsonObject();
        owner.addProperty("attempt",attempt); owner.addProperty("worldPath",root.toString()); owner.addProperty("worldUuid",world);
        var previous = owner.deepCopy();
        previous.addProperty("phase","prepare"); previous.addProperty("schema",KettleLifecycleEvidence.SCHEMA);
        previous.addProperty("pid",121); previous.addProperty("processStart","2026-12-01T00:00:00Z");
        previous.addProperty("rootMustVerifyProcessExit",true); previous.addProperty("nativeSaveCompleted",true);
        previous.addProperty("serverStoppedEventObserved",true); previous.addProperty("closedRegionSha256","closed");
        previous.add("shutdownCheckpoint",JsonParser.parseString("""
            {"batch":"{}","progress":1,"waterMb":0,"reservedRoots":4,"reservedBottles":4,"reservedWaterMb":1000,
             "inputBottles":0,"outputCount":0,"outputDoses":0,"output":"{}"}
            """));
        assertEquals(world,KettleLifecycleEvidence.verifyPrepare(owner,previous,attempt,root,122,"closed"));
        for (String field : previous.keySet()) {
            var malformed = previous.deepCopy(); malformed.remove(field);
            assertThrows(IOException.class, () -> KettleLifecycleEvidence.verifyPrepare(owner,malformed,attempt,root,122,"closed"), field);
        }
        assertThrows(IOException.class, () -> KettleLifecycleEvidence.verifyPrepare(owner,previous,attempt,root,121,"closed"));
        assertThrows(IOException.class, () -> KettleLifecycleEvidence.verifyPrepare(owner,previous,attempt,root,122,"changed"));
        previous.getAsJsonObject("shutdownCheckpoint").addProperty("reservedWaterMb",999);
        assertThrows(IOException.class, () -> KettleLifecycleEvidence.verifyPrepare(owner,previous,attempt,root,122,"closed"));
    }
}
