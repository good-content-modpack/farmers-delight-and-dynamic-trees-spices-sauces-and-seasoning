package com.goodcontent.spicesandseasoning.natural;

import com.goodcontent.spicesandseasoning.cultivation.PlantKind;
import com.goodcontent.spicesandseasoning.cultivation.SpicePlantBlock;
import com.goodcontent.spicesandseasoning.cultivation.WildSpiceFeature;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.SimpleBlockConfiguration;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.level.ChunkEvent;

/** Passive nonshipping observers and explicit ROOT lifecycle hooks. No automatic registration. */
public final class NaturalWildObserver {
    private NaturalWildObserver() {}
    private static volatile Session session; // Default OFF; never armed by a mixin or static initializer.
    private static final ThreadLocal<Deque<Call>> CALLS = ThreadLocal.withInitial(ArrayDeque::new);
    private static final String MUSTARD = "spices_and_seasoning:wild_mustard";
    private static final Set<String> STATUSES = Set.of("minecraft:empty", "minecraft:structure_starts",
            "minecraft:structure_references", "minecraft:biomes", "minecraft:noise", "minecraft:surface",
            "minecraft:carvers", "minecraft:features", "minecraft:initialize_light", "minecraft:light",
            "minecraft:spawn", "minecraft:full");
    private static final AtomicLong NEXT_CALL = new AtomicLong();

    /** ROOT must call before ANY world initialization and start its independent bounded writer. */
    public static synchronized ObserverLedger arm(Path manifest, String hash, UUID attempt) throws IOException {
        if (session != null) throw new IllegalStateException("Observer may only arm once per JVM");
        NaturalPermit permit = NaturalPermit.read(manifest, hash, attempt);
        try { WildSpiceFeature.class.getDeclaredMethod("m_142674_", FeaturePlaceContext.class); }
        catch (ReflectiveOperationException e) { throw new IOException("Requires actual shipping-SRG class, not mapped dev output", e); }
        Session s = new Session(permit);
        JsonObject arm = new JsonObject();
        arm.addProperty("shipping_sha256", NaturalPermit.SHIPPING);
        String source = String.valueOf(WildSpiceFeature.class.getProtectionDomain().getCodeSource().getLocation());
        if (!NaturalPermit.matchesCodeSource(source, permit.shippingJar()))
            throw new IOException("Runtime code source not the permit's actual shipping-SRG JAR: " + source);
        arm.addProperty("code_source", source);
        if (s.emit("arm", arm) < 0) throw new IOException("Cannot record initial arm event");
        session = s;
        return s.ledger;
    }

    public static boolean armed() { return session != null; }
    public static void invalidIfArmed(String why) { Session s = session; if (s != null) s.ledger.invalidate(why); }
    public static ObserverLedger ledger() { Session s = session; if (s == null) throw new IllegalStateException("OFF"); return s.ledger; }

    /** ROOT ServerStarted hook, AFTER all startup observations, before issuing measurement tickets. */
    public static void beginMeasurement(ServerLevel level) {
        Session s = session; if (s == null) throw new IllegalStateException("OFF");
        synchronized (s) {
            if (!level.getServer().isSameThread() || s.started) { s.ledger.invalidate("MEASUREMENT_THREAD_OR_REPEAT"); return; }
            s.checkWorld(level);
            ChunkPos spawn = new ChunkPos(level.getSharedSpawnPos()); s.spawn = spawn;
            // The two reservations must be disjoint; never relocate a colliding fixed cohort.
            if (spawn.x + 31 >= 104 && spawn.x - 32 <= 167 && spawn.z + 31 >= 104 && spawn.z - 32 <= 167)
                s.ledger.invalidate("STARTUP_REMOTE_RESERVATIONS_OVERLAP");
            for (Key key : s.observed) if (!s.startup(key)) s.ledger.invalidate("STARTUP_OBSERVATION_OUTSIDE_SPAWN_RESERVATION");
            for (Key key : s.fulls) if (!s.startup(key) || destination(key)) s.ledger.invalidate("STARTUP_FULL_OUTSIDE_OR_COHORT_NOT_FRESH");
            s.started = true;
            JsonObject e = chunk(spawn); e.addProperty("startup_full", s.fulls.size());
            e.addProperty("startup_status", s.statuses.size()); s.emit("measurement_begin", e);
        }
    }

    // Bridge methods keep mixin sources compilable/AP-checkable against the actual SRG target JAR.
    public static void scheduled(ServerLevel level, net.minecraft.server.level.ChunkHolder holder, ChunkStatus status) {
        if (session != null) status(level, holder.getPos(), status, "schedule");
    }
    public static void generating(ServerLevel level, ChunkStatus status, List<net.minecraft.world.level.chunk.ChunkAccess> chunks) {
        if (session == null) return;
        if (chunks.isEmpty()) { invalidIfArmed("EMPTY_GENERATION_ARGUMENT_LIST"); return; }
        status(level, chunks.get(chunks.size() / 2).getPos(), status, "generate");
    }

    public static void status(ServerLevel level, ChunkPos pos, ChunkStatus status, String path) {
        Session s = session; if (s == null) return;
        synchronized (s) {
            if (!s.ledger.valid()) return;
            s.checkWorld(level); Key key = key(level, pos);
            if (!STATUSES.contains(status.toString())) s.ledger.invalidate("UNEXPECTED_NATIVE_STATUS");
            s.statuses.add(key); s.checkPosition(key);
            JsonObject e = chunk(pos); e.addProperty("dimension", key.dimension);
            e.addProperty("status", status.toString()); e.addProperty("path", path); s.emit("status", e);
        }
    }

    public static void enter(WildSpiceFeature feature, FeaturePlaceContext<SimpleBlockConfiguration> context) {
        Session s = session; if (s == null || !(context.level() instanceof WorldGenRegion region)) return;
        synchronized (s) {
            if (!s.ledger.valid()) return;
            s.checkWorld(region.getLevel());
            Object registry = region.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
            if (s.registry != null && s.registry != registry) { s.ledger.invalidate("CONFIGURED_REGISTRY_CHANGED"); return; }
            if (s.registry == null) {
                s.registry = registry;
                var actual = region.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
                int indexed = 0, wild = 0;
                for (ResourceLocation id : actual.keySet()) {
                    if (++indexed > 65536) { s.ledger.invalidate("CONFIGURED_REGISTRY_SCAN_LIMIT"); return; }
                    var configured = actual.get(id);
                    if (configured != null && configured.feature() instanceof WildSpiceFeature) {
                        if (++wild > 1024) { s.ledger.invalidate("CONFIGURED_WILD_INDEX_LIMIT"); return; }
                        var byFeature = s.identities.computeIfAbsent(configured.config(), ignored -> new IdentityHashMap<>());
                        byFeature.computeIfAbsent(configured.feature(), ignored -> new ArrayList<>()).add(id.toString());
                    }
                }
            }
            var byFeature = s.identities.get(context.config());
            List<String> ids = byFeature == null ? null : byFeature.get(feature);
            if (ids == null || ids.size() != 1) { s.ledger.invalidate("CONFIGURED_IDENTITY_ZERO_OR_MULTIPLE"); return; }
            if (++s.openCalls > 1024) { s.ledger.invalidate("OPEN_CALL_LIMIT"); s.openCalls--; return; }
            ChunkPos center = region.getCenter();
            Call call = new Call(NEXT_CALL.incrementAndGet(), context, region, ids.get(0),
                    s.started && core(key(region.getLevel(), center)) && ids.get(0).equals(MUSTARD));
            CALLS.get().push(call);
            JsonObject e = chunk(center); e.addProperty("call", call.id); e.addProperty("configured", call.configured);
            e.addProperty("identity_matches", ids.size());
            e.addProperty("qualifying", call.qualifying); e.add("origin", point(context.origin()));
            s.emit("wild_head", e);
        }
    }

    public static void physical(SpicePlantBlock plant, LevelReader level, BlockPos pos, boolean result) {
        Session s = session; if (s == null) return; Call c = CALLS.get().peek();
        if (c == null || c.region != level) return;
        synchronized (s) {
            JsonObject e = point(pos); e.addProperty("call", c.id); e.addProperty("plant", plant.kind.id);
            e.addProperty("result", result);
            long seq = s.emit("physical_return", e);
            c.physical = seq > 0 ? new Physical(pos.immutable(), plant.kind, result, seq) : null;
        }
    }

    public static void writeReturned(WorldGenRegion region, BlockPos pos, BlockState state, int flags, int depth, boolean result) {
        Session s = session; if (s == null) return; Call c = CALLS.get().peek();
        if (c == null || c.region != region) return;
        synchronized (s) {
            // Read only this already-written cached cell, and only after native accepted the write.
            boolean matches = result && region.getBlockState(pos).equals(state);
            JsonObject e = point(pos); e.addProperty("call", c.id); e.add("state", state(state));
            e.addProperty("flags", flags); e.addProperty("depth", depth); e.addProperty("result", result);
            e.addProperty("post_matches", matches);
            long seq = s.emit("write_return", e);
            c.write = new Write(pos.immutable(), state, flags, depth, result, matches, seq);
        }
    }

    public static void after(FeaturePlaceContext<SimpleBlockConfiguration> context, WorldGenLevel level,
                             int attempt, BlockPos pos, BlockState state) {
        Session s = session; if (s == null || !(context.level() instanceof WorldGenRegion)) return;
        Call c = CALLS.get().peek();
        synchronized (s) {
            if (!s.ledger.valid()) return;
            if (c == null || c.context != context || c.region != level) { s.ledger.invalidate("AFTER_WITHOUT_EXACT_SCOPE"); return; }
            Write w = c.write; c.write = null;
            Physical physical = c.physical; c.physical = null;
            if (w == null || !w.pos.equals(pos) || !w.state.equals(state) || w.flags != 2 || w.depth != 512
                    || physical == null || !physical.result || !physical.pos.equals(pos) || physical.seq >= w.seq
                    || c.qualifying && mustard(state) && physical.plant != PlantKind.MUSTARD
                    || attempt < 0 || attempt >= 12) {
                s.ledger.invalidate("AFTER_WRITE_OR_PHYSICAL_PAIR_MISMATCH"); return;
            }
            JsonObject e = point(pos); e.addProperty("call", c.id); e.addProperty("attempt_index", attempt);
            e.addProperty("write_seq", w.seq); e.add("state", state(state));
            boolean committed = w.result && w.matches;
            e.addProperty("committed", committed); long seq = s.emit("wild_after", e);
            if (seq > 0 && committed && c.qualifying && mustard(state)) {
                Key target = key(c.region.getLevel(), new ChunkPos(pos));
                if (destination(target)) {
                    Placement p = new Placement(c.id, seq, state(state));
                    if (c.commits.putIfAbsent(pos.immutable(), p) != null) s.ledger.invalidate("AMBIGUOUS_DUPLICATE_COMMITTED_POSITION");
                }
            }
        }
    }

    public static void exit(FeaturePlaceContext<SimpleBlockConfiguration> context, boolean result) {
        Session s = session; if (s == null || !(context.level() instanceof WorldGenRegion)) return;
        Deque<Call> calls = CALLS.get(); Call c = calls.peek();
        synchronized (s) {
            if (c == null) { if (s.ledger.valid()) s.ledger.invalidate("WILD_RETURN_WITHOUT_HEAD"); return; }
            if (c.context != context) { s.ledger.invalidate("WILD_SCOPE_STACK_MISMATCH"); return; }
            calls.pop(); s.openCalls--;
            JsonObject e = new JsonObject(); e.addProperty("call", c.id); e.addProperty("result", result);
            if (s.emit("wild_return", e) > 0 && result) c.commits.forEach((pos, placement) -> {
                if (s.placements.putIfAbsent(pos, placement) != null) s.ledger.invalidate("AMBIGUOUS_DUPLICATE_COMMITTED_POSITION");
            });
            if (calls.isEmpty()) CALLS.remove();
        }
    }

    /** ROOT must forward ALL native ChunkEvent.Load events, including startup and new=false. */
    public static void onChunkLoad(ChunkEvent.Load event) {
        Session s = session; if (s == null) return;
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) {
            s.ledger.invalidate("NON_SERVER_LEVELCHUNK_LOAD"); return;
        }
        synchronized (s) {
            if (!s.ledger.valid()) return;
            s.checkWorld(level);
            if (!level.getServer().isSameThread() || chunk.getStatus() != ChunkStatus.FULL) {
                s.ledger.invalidate("LOAD_NOT_ACTUAL_MAIN_THREAD_FULL"); return;
            }
            Key key = key(level, chunk.getPos());
            JsonObject e = chunk(chunk.getPos()); e.addProperty("dimension", key.dimension);
            e.addProperty("new", event.isNewChunk()); e.addProperty("status", chunk.getStatus().toString());
            e.addProperty("game_time", level.getGameTime());
            s.checkPosition(key);
            if (!event.isNewChunk()) {
                if (s.pending.contains(key) && !s.fulls.contains(key)) s.ledger.invalidate("PENDING_DESTINATION_ALREADY_FULL");
                s.existing.add(key);
                s.emit("load_existing", e);
                return;
            }
            if (s.existing.contains(key) || !s.fulls.add(key)) { s.ledger.invalidate("DUPLICATE_OR_PREEXISTING_FIRST_NEW_FULL"); return; }
            s.statuses.add(key);
            boolean remote = s.started && destination(key);
            if (remote && !s.pending.contains(key)) s.ledger.invalidate("UNREQUESTED_REMOTE_FULL");
            if (s.fulls.size() > 1280 || s.fulls.stream().filter(NaturalWildObserver::destination).count() > 256)
                s.ledger.invalidate("FULL_LIMIT");
            if ((!s.started && s.fulls.size() > 1024)
                    || (s.started && s.fulls.stream().filter(s::startup).count() > 1024))
                s.ledger.invalidate("STARTUP_FULL_LIMIT");
            if (s.started && !remote && !s.startup(key)) s.ledger.invalidate("UNEXPECTED_FULL_OUTSIDE_ENVELOPES");
            e.addProperty("phase", remote ? "remote" : "startup");
            long fullSeq = s.emit("full", e);
            if (!remote || !s.ledger.valid()) return;
            s.completed.add(key);
            // Palette check first. Read only this event's own chunk/sections, never neighbors.
            var sections = chunk.getSections();
            for (int i = 0; i < sections.length; i++) {
                var section = sections[i];
                if (section.hasOnlyAir() || !section.maybeHas(NaturalWildObserver::mustard)) continue;
                for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                    BlockState state = section.getBlockState(x, y, z); if (!mustard(state)) continue;
                    BlockPos p = new BlockPos(chunk.getPos().x * 16 + x, chunk.getMinBuildHeight() + i * 16 + y, chunk.getPos().z * 16 + z);
                    Placement placement = s.placements.get(p);
                    JsonObject crop = point(p); crop.addProperty("full_seq", fullSeq);
                    crop.add("state", state(state)); crop.add("soil", state(chunk.getBlockState(p.below())));
                    crop.addProperty("call", placement == null ? 0 : placement.call);
                    crop.addProperty("after_seq", placement == null ? 0 : placement.afterSeq);
                    boolean paired = placement != null && placement.state.equals(state(state));
                    crop.addProperty("paired", paired); s.emit("full_crop", crop);
                    if (paired) s.pairedCrops++;
                }
            }
        }
    }

    static boolean request(ServerLevel level, ChunkPos pos) {
        Session s = session; if (s == null) return false;
        synchronized (s) {
            Key k = key(level, pos);
            if (!level.getServer().isSameThread() || !s.started || !destination(k)
                    || s.pending.size() >= 4 || s.held.size() >= 64 || s.fulls.contains(k) || s.existing.contains(k)
                    || s.held.contains(k) || !s.ledger.valid()) { s.ledger.invalidate("REQUEST_ADMISSION"); return false; }
            JsonObject e = chunk(pos); e.addProperty("pending", s.pending.size() + 1); e.addProperty("held", s.held.size() + 1);
            if (s.emit("request", e) < 0) return false; // Never take ownership of an unaudited native ticket.
            s.pending.add(k); s.held.add(k);
            return true;
        }
    }
    static boolean completed(ServerLevel level, ChunkPos pos) {
        Session s = session; if (s == null) return false; synchronized (s) { return s.completed.contains(key(level, pos)); }
    }
    static void released(ServerLevel level, ChunkPos pos) {
        Session s = session; if (s == null) return;
        synchronized (s) {
            Key k = key(level, pos); if (!s.held.remove(k)) s.ledger.invalidate("RELEASE_UNOWNED_TICKET");
            s.pending.remove(k); JsonObject e = chunk(pos); e.addProperty("held", s.held.size()); s.emit("release", e);
        }
    }
    static List<ChunkPos> neededDestinations(ServerLevel level) {
        Session s = session; if (s == null) return List.of(); synchronized (s) {
            return s.placements.keySet().stream().map(ChunkPos::new).distinct()
                    .filter(p -> !s.fulls.contains(key(level, p))).sorted(Comparator.comparingInt((ChunkPos p) -> p.x).thenComparingInt(p -> p.z)).toList();
        }
    }
    public static JsonObject rawSnapshot() {
        Session s = session; if (s == null) throw new IllegalStateException("OFF");
        synchronized (s) {
            JsonObject o = s.ledger.snapshot(); o.addProperty("attempt", s.permit.attempt().toString());
            o.addProperty("manifest_sha256", s.permit.manifestHash()); o.addProperty("status_positions", s.statuses.size());
            o.addProperty("full_positions", s.fulls.size()); o.addProperty("open_calls", s.openCalls);
            o.addProperty("pending", s.pending.size()); o.addProperty("held", s.held.size());
            o.addProperty("paired_crops", s.pairedCrops); o.addProperty("measurement_started", s.started);
            return o;
        }
    }

    private static boolean mustard(BlockState state) { return state.getBlock() instanceof SpicePlantBlock p && p.kind == PlantKind.MUSTARD; }
    private static Key key(ServerLevel level, ChunkPos p) { return new Key(level.dimension().location().toString(), p.x, p.z); }
    private static boolean core(Key k) { return k.dimension.equals("minecraft:overworld") && k.x >= 128 && k.x <= 142 && k.z >= 128 && k.z <= 142; }
    private static boolean destination(Key k) { return k.dimension.equals("minecraft:overworld") && k.x >= 128 && k.x <= 143 && k.z >= 128 && k.z <= 143; }
    private static JsonObject chunk(ChunkPos p) { JsonObject e = new JsonObject(); e.addProperty("cx", p.x); e.addProperty("cz", p.z); return e; }
    private static JsonObject point(BlockPos p) { JsonObject e = new JsonObject(); e.addProperty("x", p.getX()); e.addProperty("y", p.getY()); e.addProperty("z", p.getZ()); return e; }
    private static JsonObject state(BlockState s) {
        JsonObject result = new JsonObject(), properties = new JsonObject();
        result.addProperty("name", BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString());
        s.getValues().entrySet().stream().sorted(Comparator.comparing(e -> e.getKey().getName()))
                .forEach(e -> properties.addProperty(e.getKey().getName(), property(e.getKey(), e.getValue())));
        result.add("properties", properties); return result;
    }
    @SuppressWarnings({"rawtypes", "unchecked"}) private static String property(Property p, Comparable v) { return p.getName(v); }

    private record Key(String dimension, int x, int z) {}
    private record Physical(BlockPos pos, PlantKind plant, boolean result, long seq) {}
    private record Write(BlockPos pos, BlockState state, int flags, int depth, boolean result, boolean matches, long seq) {}
    private record Placement(long call, long afterSeq, JsonObject state) {}
    private static final class Call {
        final long id; final Object context; final WorldGenRegion region; final String configured; final boolean qualifying;
        final Map<BlockPos, Placement> commits = new HashMap<>();
        Physical physical; Write write;
        Call(long id, Object context, WorldGenRegion region, String configured, boolean qualifying) {
            this.id = id; this.context = context; this.region = region; this.configured = configured; this.qualifying = qualifying;
        }
    }
    private static final class Session {
        final NaturalPermit permit; final ObserverLedger ledger = new ObserverLedger();
        final Set<Key> statuses = new HashSet<>(), fulls = new HashSet<>(), existing = new HashSet<>(), observed = new HashSet<>();
        final Set<Key> pending = new HashSet<>(), held = new HashSet<>(), completed = new HashSet<>();
        final Map<BlockPos, Placement> placements = new HashMap<>();
        final IdentityHashMap<Object, IdentityHashMap<Object, List<String>>> identities = new IdentityHashMap<>();
        Object registry, server; ChunkPos spawn; boolean started; int openCalls, pairedCrops;
        Session(NaturalPermit permit) { this.permit = permit; }
        long emit(String kind, JsonObject event) {
            event.addProperty("attempt", permit.attempt().toString()); event.addProperty("manifest_sha256", permit.manifestHash());
            return ledger.emit(kind, event);
        }
        void checkWorld(ServerLevel level) {
            var actual = level.getServer();
            if (server != null && server != actual) ledger.invalidate("SERVER_IDENTITY_CHANGED");
            server = actual;
            if (!actual.isDedicatedServer() || !actual.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(permit.world())
                    || !level.dimension().equals(Level.OVERWORLD) || level.getSeed() != 20261027L
                    || !actual.getPlayerList().getPlayers().isEmpty()) ledger.invalidate("WRONG_WORLD_DIMENSION_SEED_SERVER_OR_PLAYERS");
        }
        boolean startup(Key key) { return spawn != null && key.dimension.equals("minecraft:overworld")
                && key.x >= spawn.x - 32 && key.x <= spawn.x + 31 && key.z >= spawn.z - 32 && key.z <= spawn.z + 31; }
        void checkPosition(Key key) {
            observed.add(key);
            if (!key.dimension.equals("minecraft:overworld") || observed.size() > 8192) ledger.invalidate("DIMENSION_OR_STATUS_LIMIT");
            if (!started) { if (observed.size() > 4096) ledger.invalidate("STARTUP_STATUS_LIMIT"); return; }
            boolean remote = key.x >= 104 && key.x <= 167 && key.z >= 104 && key.z <= 167;
            if (!startup(key) && !remote) ledger.invalidate("STATUS_OUTSIDE_FIXED_RESERVATIONS");
            // Each checked reservation is exactly64x64; disjointness was checked at begin.
            // Its unique-coordinate cardinality is therefore <=4096 without an O(n) hot-path scan.
        }
    }
}
