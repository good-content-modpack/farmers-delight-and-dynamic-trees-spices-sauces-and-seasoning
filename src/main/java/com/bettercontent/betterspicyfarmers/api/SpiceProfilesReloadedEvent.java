package com.bettercontent.betterspicyfarmers.api;

import net.minecraftforge.eventbus.api.Event;

/** Posted after atomic root-potency publication, including server-to-client synchronization.
 * Serving/inference caches must invalidate; listeners must not change world/chunk state here.
 */
public final class SpiceProfilesReloadedEvent extends Event {}
