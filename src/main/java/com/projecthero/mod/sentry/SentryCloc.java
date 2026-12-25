package com.projecthero.mod.sentry;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.event.EventInstance;
import com.projecthero.mod.event.EventManager;
import com.projecthero.mod.sentry.network.SentryClocPayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.11 CLOC, the Sentry's computer from the comics: when a raid or world event is running in his dimension it tells him what and where
 * (one quiet HUD line, the nearest event he isn't at already), and again every couple of minutes while it lasts. Session data: event ids and
 * times per player id only.
 */
public final class SentryCloc {
	/** Player -> event -> when he was last told. */
	private static final Map<UUID, Map<UUID, Long>> TOLD = new ConcurrentHashMap<>();

	private SentryCloc() {
	}

	static void clearSessionState() {
		TOLD.clear();
	}

	static void forget(UUID id) {
		TOLD.remove(id);
	}

	static void tick(ServerPlayer p) {
		if (p.tickCount % SentryConfig.CLOC_INTERVAL != 0 || p.getServer() == null) {
			return;
		}
		EventInstance e = nearest(p);
		if (e == null) {
			return;
		}
		long now = Sentry.now(p);
		Map<UUID, Long> told = TOLD.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
		Long last = told.get(e.id());
		if (last != null && now - last < SentryConfig.CLOC_REPEAT_TICKS && now >= last) {
			return;
		}
		told.values().removeIf(t -> now - t > SentryConfig.CLOC_REPEAT_TICKS * 4L);
		told.put(e.id(), now);
		ServerPlayNetworking.send(p, new SentryClocPayload(e.displayName(), e.center(), SentryConfig.CLOC_SHOW_TICKS));
	}

	/** The nearest running event in his dimension that he isn't at already (null: none). */
	public static EventInstance nearest(ServerPlayer p) {
		EventInstance best = null;
		double bestD = Double.MAX_VALUE;
		for (EventInstance e : EventManager.active(p.getServer())) {
			if (!e.state().active() || !e.dimension().equals(p.level().dimension())) {
				continue;
			}
			double dx = e.center().getX() + 0.5 - p.getX(), dz = e.center().getZ() + 0.5 - p.getZ(), d = Math.sqrt(dx * dx + dz * dz);
			if (d > e.radius() && d < bestD) {
				best = e;
				bestD = d;
			}
		}
		return best;
	}
}
