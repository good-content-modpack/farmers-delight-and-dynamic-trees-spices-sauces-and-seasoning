package com.goodcontent.spicesandseasoning.api;

import net.minecraft.server.MinecraftServer;
import net.minecraftforge.eventbus.api.Event;
import org.jetbrains.annotations.Nullable;

/** Publication notice on the owning thread, not a resource preparation event. */
public final class SpiceProfilesReloadedEvent extends Event {
    public enum Source { SERVER_ACTIVATION, CLIENT_SYNC }
    private final @Nullable MinecraftServer server;

    public SpiceProfilesReloadedEvent(@Nullable MinecraftServer server) { this.server = server; }
    public Source source() { return server == null ? Source.CLIENT_SYNC : Source.SERVER_ACTIVATION; }
    public @Nullable MinecraftServer server() { return server; }
}
