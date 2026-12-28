package com.goodcontent.spicesandseasoning.kettle;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.UUID;

/** Receipt operations independent of the fixture's server and chunk lifecycle. */
final class KettleLifecycleEvidence {
    static final String SCHEMA = "native_bottle_kettle_lifecycle_v2";

    private KettleLifecycleEvidence() {}

    static JsonObject read(Path path, int maximum) throws IOException {
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Unsafe receipt: " + path);
        try (var input = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
            byte[] bytes = input.readNBytes(maximum + 1);
            if (bytes.length > maximum) throw new IOException("Oversized receipt: " + path);
            return JsonParser.parseString(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString())
                    .getAsJsonObject();
        }
    }

    static void create(Path output, String json) throws IOException {
        Files.writeString(output, json, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
    }

    static void publish(Path output, String json) throws IOException {
        Path partial = output.resolveSibling(output.getFileName() + ".part");
        create(partial, json);
        // Unlike an atomic rename, createLink cannot replace a destination. If publication
        // fails, leave the completed partial as evidence and refuse reuse of either name.
        Files.createLink(output, partial);
        Files.delete(partial);
    }

    static String verifyPrepare(JsonObject owner, JsonObject previous, String attempt, Path world,
                                long currentPid, String regionDigest) throws IOException {
        String worldUuid = text(owner, "worldUuid");
        try {
            var pid = previous.getAsJsonPrimitive("pid");
            if (!attempt.equals(text(owner, "attempt")) || !world.toString().equals(text(owner, "worldPath"))
                    || !UUID.fromString(worldUuid).toString().equals(worldUuid)
                    || !attempt.equals(text(previous, "attempt")) || !worldUuid.equals(text(previous, "worldUuid"))
                    || !world.toString().equals(text(previous, "worldPath")) || !SCHEMA.equals(text(previous, "schema"))
                    || !"prepare".equals(text(previous, "phase")) || pid == null || !pid.isNumber()
                    || !pid.getAsString().matches("[1-9][0-9]{0,9}") || pid.getAsLong() == currentPid
                    || !flag(previous, "rootMustVerifyProcessExit") || !flag(previous, "nativeSaveCompleted")
                    || !flag(previous, "serverStoppedEventObserved") || previous.has("failure")
                    || !regionDigest.equals(text(previous, "closedRegionSha256"))
                    || !previous.has("shutdownCheckpoint") || !previous.get("shutdownCheckpoint").isJsonObject()) {
                throw new IOException("Resume requires a matching completed native prepare receipt");
            }
            Instant.parse(text(previous, "processStart"));
            checkCheckpoint(previous.getAsJsonObject("shutdownCheckpoint"));
        } catch (RuntimeException invalid) {
            throw new IOException("Malformed prepare identity", invalid);
        }
        return worldUuid;
    }

    private static void checkCheckpoint(JsonObject checkpoint) throws IOException {
        if (checkpoint.size() != 10 || number(checkpoint,"progress") < 1 || number(checkpoint,"progress") >= 1200
                || number(checkpoint,"waterMb") != 0 || number(checkpoint,"inputBottles") != 0
                || number(checkpoint,"outputCount") != 0 || number(checkpoint,"outputDoses") != 0
                || number(checkpoint,"reservedRoots") != 4 || number(checkpoint,"reservedBottles") != 4
                || number(checkpoint,"reservedWaterMb") != 1000 || text(checkpoint,"output").isEmpty())
            throw new IOException("Invalid escrow checkpoint");
        String batch = text(checkpoint,"batch");
        if (batch.isEmpty() || batch.equals("none") || batch.length() >= 32000)
            throw new IOException("Missing or unbounded saved batch");
    }

    private static int number(JsonObject object, String field) {
        var value = object.get(field);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()
                || !value.getAsString().matches("[0-9]{1,4}")) throw new IllegalArgumentException("Invalid " + field);
        return value.getAsInt();
    }

    private static String text(JsonObject object, String field) {
        var value = object.get(field);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? value.getAsString() : "";
    }

    private static boolean flag(JsonObject object, String field) {
        var value = object.get(field);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean() && value.getAsBoolean();
    }
}
