package com.goodcontent.spicesandseasoning.natural;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/** ROOT forwards normal END server ticks. This class never registers itself or stops a server. */
public final class NaturalTicketController {
    private static final TicketType<ChunkPos> TICKET = TicketType.create("bsf_natural_fixture",
            Comparator.comparingInt((ChunkPos p) -> p.x).thenComparingInt(p -> p.z));
    private final ServerLevel level;
    private final ArrayDeque<ChunkPos> core = new ArrayDeque<>();
    private final Set<ChunkPos> held = new LinkedHashSet<>(), requested = new LinkedHashSet<>();
    private final long begun = System.nanoTime();
    private boolean stop;

    public NaturalTicketController(ServerLevel level) {
        this.level = level;
        if (!level.getServer().isSameThread() || !NaturalWildObserver.armed()) throw new IllegalStateException("ROOT main-thread armed bootstrap required");
        NaturalWildObserver.beginMeasurement(level);
        for (int x = 128; x <= 142; x++) for (int z = 128; z <= 142; z++) core.add(new ChunkPos(x, z));
    }

    /** True requests ROOT's ordinary clean save/stop; not a success/qualification result. */
    public boolean endTick() {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Not actual server thread");
        if (!level.getServer().getPlayerList().getPlayers().isEmpty()) NaturalWildObserver.invalidIfArmed("PLAYER_DURING_MEASUREMENT");
        // External ROOT 600s watchdog starts at process launch; this is only an additional bound.
        if (level.getServer().getTickCount() >= 12000 || System.nanoTime() - begun >= TimeUnit.SECONDS.toNanos(570)) {
            if (held.stream().anyMatch(p -> !NaturalWildObserver.completed(level, p)))
                NaturalWildObserver.invalidIfArmed("REQUEST_NO_FIRST_NEW_FULL_BY_DEADLINE");
            stop = true; // Complete trace/no crop remains INCONCLUSIVE, not a fabricated success.
        }
        if (!NaturalWildObserver.ledger().valid()) stop = true;
        // Completion is consumed on a later normal tick, never inside ChunkEvent.Load promotion.
        for (Iterator<ChunkPos> it = held.iterator(); it.hasNext();) {
            ChunkPos p = it.next();
            if (stop || NaturalWildObserver.completed(level, p)) {
                level.getChunkSource().removeRegionTicket(TICKET, p, 0, p);
                NaturalWildObserver.released(level, p); it.remove();
            }
        }
        if (stop) return true;
        while (held.size() < 4) {
            ChunkPos next = core.pollFirst();
            if (next == null) {
                next = NaturalWildObserver.neededDestinations(level).stream().filter(p -> !requested.contains(p)).findFirst().orElse(null);
            }
            if (next == null) break;
            if (!NaturalWildObserver.request(level, next)) { stop = true; break; }
            requested.add(next); held.add(next);
            // The only fixture load request: native radius0 FULL ticket. No future/getChunk/join.
            level.getChunkSource().addRegionTicket(TICKET, next, 0, next);
            if (held.size() > 64 || requested.size() > 256) { NaturalWildObserver.invalidIfArmed("CONTROLLER_OWNERSHIP_LIMIT"); stop = true; break; }
        }
        if (stop) {
            releaseOwnedTickets(); // Refill can fail after one or more native admissions this tick.
            return true;
        }
        if (core.isEmpty() && held.isEmpty() && NaturalWildObserver.neededDestinations(level).isEmpty()) stop = true;
        return stop;
    }

    /** ROOT abnormal-stop cleanup hook on main thread, before its ordinary shutdown. */
    public void releaseOwnedTickets() {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Not actual server thread");
        stop = true;
        for (ChunkPos p : held) {
            level.getChunkSource().removeRegionTicket(TICKET, p, 0, p);
            NaturalWildObserver.released(level, p);
        }
        held.clear();
    }
}
