package com.goodcontent.spicesandseasoning.natural;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Explicit pre-world ROOT bootstrap permit. Reading a permit does not launch anything. */
public record NaturalPermit(UUID attempt, Path receipt, Path world, Path shippingJar, String manifestHash) {
    public static final String SHIPPING = "71e2a8d4199a51e332f4093dfc6c6142b6ba994421de4f88bca6e60385587084";
    public static final String DESIGN = "fff6fee4403f625571a5494543a7386622b850f77abd79174b01dc7c3bc50000";
    public static final Map<String, String> FIXED = Map.ofEntries(
            Map.entry("schema", "bsf-natural-manifest-v1"), Map.entry("seed", "20261027"),
            Map.entry("design_sha256", DESIGN), Map.entry("shipping_sha256", SHIPPING),
            Map.entry("controller", "ticket-only"), Map.entry("core_min", "128"),
            Map.entry("core_max", "142"), Map.entry("dest_max", "143"),
            Map.entry("max_startup_full", "1024"), Map.entry("max_measured_full", "256"),
            Map.entry("max_total_full", "1280"), Map.entry("max_startup_status", "4096"),
            Map.entry("max_remote_status", "4096"), Map.entry("max_status_positions", "8192"),
            Map.entry("max_pending", "4"), Map.entry("max_tickets", "64"),
            Map.entry("max_ticks", "12000"), Map.entry("max_wall_seconds", "600"),
            Map.entry("queue_events", "4096"), Map.entry("max_events", "131072"),
            Map.entry("max_event_bytes", "2048"), Map.entry("max_log_bytes", "134217728"));

    static boolean matchesCodeSource(String source, Path approvedJar) {
        try {
            if (source.startsWith("jar:")) {
                if (!source.endsWith("!/")) return false;
                source = source.substring(4, source.length() - 2);
            }
            URI uri = URI.create(source);
            if (uri.getRawAuthority() != null || uri.getRawQuery() != null || uri.getRawFragment() != null) return false;
            String path = uri.getPath();
            if (path == null) return false;
            if ("union".equals(uri.getScheme())) {
                var wrapper = java.util.regex.Pattern.compile("(/.+\\.jar)#[0-9]+!/?").matcher(path);
                return wrapper.matches() && wrapper.group(1).equals(approvedJar.toString());
            }
            return "file".equals(uri.getScheme()) && path.equals(approvedJar.toString());
        } catch (IllegalArgumentException malformed) { return false; }
    }

    public static NaturalPermit read(Path manifest, String expectedHash, UUID expectedAttempt) throws IOException {
        if (expectedHash == null || !expectedHash.matches("[0-9a-f]{64}")) throw new IOException("Invalid manifest hash");
        Path file = canonical(manifest);
        Path receipt = file.getParent();
        if (!file.getFileName().toString().equals("manifest.json") || !receipt.startsWith(Path.of("/home/dev/.tmp")))
            throw new IOException("Manifest must be manifest.json in owned /home/dev/.tmp receipt");
        if (!expectedAttempt.toString().equals(System.getProperty("bsf.natural.attempt"))
                || !expectedHash.equals(System.getProperty("bsf.natural.manifest_sha256"))
                || !receipt.toString().equals(System.getProperty("bsf.natural.receipt")))
            throw new IOException("Explicit ROOT properties do not match arm arguments");
        Map<String, String> fields = verifiedManifest(file, expectedHash);
        Map<String, String> expected = new LinkedHashMap<>(FIXED);
        for (String key : new String[]{"attempt", "world", "shipping_jar"}) {
            if (!fields.containsKey(key)) throw new IOException("Missing " + key);
            expected.put(key, fields.get(key));
        }
        if (!fields.equals(expected) || !fields.get("attempt").equals(expectedAttempt.toString()))
            throw new IOException("Manifest keys, exact fixed bounds, or UUID mismatch");
        Path world = canonical(Path.of(fields.get("world")));
        if (!world.startsWith(Path.of("/home/dev")) || world.equals(receipt) || !Files.isDirectory(world))
            throw new IOException("Invalid owned world path");
        for (Path marker : new Path[]{receipt.resolve(".natural-owner"), world.resolve(".natural-owner")}) {
            if (!Files.isRegularFile(marker, LinkOption.NOFOLLOW_LINKS) || Files.size(marker) > 64
                    || !Files.readString(marker).equals(expectedAttempt + "\n"))
                throw new IOException("Ownership marker mismatch");
        }
        requireFreshWorld(world);
        requireUnusedOutputs(receipt);
        Path jar = canonical(Path.of(fields.get("shipping_jar")));
        if (!hash(jar).equals(SHIPPING)) throw new IOException("Shipping JAR does not match pinned source-qualified bytes");
        return new NaturalPermit(expectedAttempt, receipt, world, jar, expectedHash);
    }

    static Map<String, String> verifiedManifest(Path file, String expectedHash) throws IOException {
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Unsafe manifest file");
        try (InputStream input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            byte[] bytes = input.readNBytes(65537);
            if (bytes.length > 65536 || !java.util.HexFormat.of().formatHex(sha256().digest(bytes)).equals(expectedHash))
                throw new IOException("Manifest hash/size mismatch");
            return flatJson(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString());
        }
    }

    static void requireUnusedOutputs(Path receipt) throws IOException {
        for (String output : new String[]{"events.jsonl", "observer-raw.json", "root-final.json"}) {
            if (!Files.notExists(receipt.resolve(output), LinkOption.NOFOLLOW_LINKS))
                throw new IOException("Output name occupied or unverified: " + output);
        }
    }

    static void requireFreshWorld(Path world) throws IOException {
        try (var entries = Files.list(world)) {
            if (entries.anyMatch(entry -> {
                String name = entry.getFileName().toString();
                return !(name.equals(".natural-owner") || name.equals("session.lock"))
                        || !Files.isRegularFile(entry, LinkOption.NOFOLLOW_LINKS);
            })) throw new IOException("World must be fresh: only regular owner marker/native session.lock allowed before arm");
        }
    }

    private static Path canonical(Path path) throws IOException {
        if (!path.isAbsolute() || !path.normalize().equals(path) || !path.toRealPath().equals(path))
            throw new IOException("Path is not absolute, normalized, real and nonsymlinked: " + path);
        return path;
    }

    /** Flat schema, duplicate keys and noninteger numbers rejected before Gson can overwrite them. */
    private static Map<String, String> flatJson(String text) throws IOException {
        Map<String, String> result = new LinkedHashMap<>();
        try (JsonReader r = new JsonReader(new StringReader(text))) {
            r.setLenient(false); r.beginObject();
            while (r.hasNext()) {
                String key = r.nextName();
                JsonToken token = r.peek();
                boolean numeric = FIXED.containsKey(key) && FIXED.get(key).matches("[0-9]+");
                if (token != (numeric ? JsonToken.NUMBER : JsonToken.STRING)) throw new IOException("Wrong manifest value type");
                String value = r.nextString();
                if (token == JsonToken.NUMBER && !value.matches("-?(0|[1-9][0-9]*)")) throw new IOException("Noninteger number");
                if (result.putIfAbsent(key, value) != null) throw new IOException("Duplicate manifest key " + key);
            }
            r.endObject();
            if (r.peek() != JsonToken.END_DOCUMENT) throw new IOException("Trailing manifest data");
        }
        return result;
    }

    private static MessageDigest sha256() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    public static String hash(Path file) throws IOException {
        MessageDigest digest = sha256();
        try (InputStream in = Files.newInputStream(file)) {
            byte[] buffer = new byte[65536]; int size;
            while ((size = in.read(buffer)) >= 0) if (size > 0) digest.update(buffer, 0, size);
        }
        return java.util.HexFormat.of().formatHex(digest.digest());
    }
}
