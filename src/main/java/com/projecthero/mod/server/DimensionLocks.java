package com.projecthero.mod.server;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 (user): lock the End, space, the Moon, Mars, the icy moon or the Nether (any dimension but the Overworld), forever or
 * until a set real-world time.
 *
 * <ul>
 * <li>Nobody below permission level 2 gets in by any route: every player dimension change goes through
 * {@code ServerPlayer.changeDimension} ({@code ServerRulesChangeDimensionMixin}: portals' last step, {@code /tp} and
 * {@code /execute in}, power teleports, seamless space travel), the Nether and End portals refuse before they build anything
 * on the far side ({@code ServerRulesPortalMixin}), and rockets refuse to launch ({@code RocketEntity.launch}, no fuel used).</li>
 * <li>Operators (level 2+) walk straight through.</li>
 * <li>Players already inside a dimension when it's locked (or who log in there) are sent to their Overworld spawn.</li>
 * <li>A timed lock opens by itself and tells everyone "<i>Dimension</i> is now open!".</li>
 * </ul>
 * The locks live in {@link ServerRulesData}; the statics here are scratch (cleared in {@code ServerStateReset}).
 */
public final class DimensionLocks {
	/** Real-world clock (epoch millis). Gametests swap it. */
	public static LongSupplier clock = System::currentTimeMillis;
	/** Gametests: players treated as op (true) or not (false) whatever their permission level. */
	public static final Map<UUID, Boolean> OP_OVERRIDE = new HashMap<>();
	/** Last refusal message per player (game ticks). UUIDs only. */
	private static final Map<UUID, Long> LAST_MSG = new HashMap<>();
	/** Inside an already-approved move (a rocket carrying its crew across). */
	private static int bypass;

	private DimensionLocks() {
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 == 0) {
				tick(server);
			}
		});
	}

	public static void clearSessionState() {
		clock = System::currentTimeMillis;
		OP_OVERRIDE.clear();
		LAST_MSG.clear();
		bypass = 0;
	}

	/** Every dimension but the Overworld (somewhere has to stay open). */
	public static boolean lockable(ResourceKey<Level> dim) {
		return dim != Level.OVERWORLD;
	}

	public static boolean isOp(ServerPlayer p) {
		Boolean o = OP_OVERRIDE.get(p.getUUID());
		return o != null ? o : p.hasPermissions(2);
	}

	/** When {@code dim} opens (epoch millis, {@link ServerRulesData#FOREVER}), or null when it's open now. */
	public static Long lockedUntil(MinecraftServer server, ResourceKey<Level> dim) {
		Long until = ServerRulesData.get(server).lockedUntil(dim.location());
		return until == null || until <= clock.getAsLong() ? null : until;
	}

	public static boolean locked(MinecraftServer server, ResourceKey<Level> dim) {
		return lockedUntil(server, dim) != null;
	}

	/** "The End is locked" / "The End is locked. Opens in 2 days 3 h", or null when {@code p} may go to {@code to}. */
	public static Component refusal(ServerPlayer p, ResourceKey<Level> to) {
		if (bypass > 0 || to == p.level().dimension() || isOp(p)) {
			return null;
		}
		return message(p.server, to);
	}

	/** The "is locked" line for {@code dim}, or null when it's open. */
	public static Component message(MinecraftServer server, ResourceKey<Level> dim) {
		Long until = lockedUntil(server, dim);
		if (until == null) {
			return null;
		}
		return until == ServerRulesData.FOREVER ? Component.translatable("projecthero.server.lock.locked", ServerRulesText.dim(dim))
				: Component.translatable("projecthero.server.lock.opens_in", ServerRulesText.dim(dim), ServerRulesText.duration(until - clock.getAsLong()));
	}

	/** Refuses (with the message, at most once a second) when {@code p} may not enter {@code to}. True when refused. */
	public static boolean refuse(ServerPlayer p, ResourceKey<Level> to) {
		Component no = refusal(p, to);
		if (no == null) {
			return false;
		}
		tell(p, no);
		return true;
	}

	/** Any entity: players by {@link #refuse}, everything else just by the lock (mobs and items don't go through portals). */
	public static boolean refuse(Entity e, ResourceKey<Level> to) {
		if (e instanceof ServerPlayer p) {
			return refuse(p, to);
		}
		return bypass == 0 && e.getServer() != null && to != e.level().dimension() && locked(e.getServer(), to);
	}

	public static void tell(ServerPlayer p, Component c) {
		long now = p.server.getTickCount();
		if (now - LAST_MSG.getOrDefault(p.getUUID(), Long.MIN_VALUE / 2) >= 20) {
			LAST_MSG.put(p.getUUID(), now);
			p.displayClientMessage(c.copy().withStyle(ChatFormatting.RED), true);
		}
	}

	/** Runs an approved move (a launched rocket's crew going through space) without the lock check. */
	public static void bypassing(Runnable r) {
		bypass++;
		try {
			r.run();
		} finally {
			bypass--;
		}
	}

	public static void lock(MinecraftServer server, ResourceKey<Level> dim, long until) {
		ServerRulesData.get(server).setLock(dim.location(), until);
		evict(server);
	}

	public static boolean unlock(MinecraftServer server, ResourceKey<Level> dim) {
		ServerRulesData d = ServerRulesData.get(server);
		if (d.lockedUntil(dim.location()) == null) {
			return false;
		}
		d.setLock(dim.location(), null);
		return true;
	}

	// ---------------------------------------------------------------- opening on time, sending people home

	/** Once a second: timed locks that are due open (and say so), and non-ops in locked dimensions go home. */
	public static void tick(MinecraftServer server) {
		ServerRulesData d = ServerRulesData.get(server);
		long now = clock.getAsLong();
		List<ResourceLocation> due = new ArrayList<>();
		d.locks().forEach((dim, until) -> {
			if (until != ServerRulesData.FOREVER && until <= now) {
				due.add(dim);
			}
		});
		for (ResourceLocation dim : due) {
			d.setLock(dim, null);
			server.getPlayerList().broadcastSystemMessage(Component.translatable("projecthero.server.lock.now_open", ServerRulesText.dim(dim))
					.withStyle(ChatFormatting.GREEN), false);
			ProjectHeroMod.LOGGER.info("[server rules] {} opened on time", dim);
		}
		if (!d.locks().isEmpty()) {
			evict(server);
		}
		if (server.getTickCount() % 1200 == 0) {
			LAST_MSG.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
		}
	}

	/** Every non-op in a locked dimension goes to their Overworld spawn. A crew mid-flight is left to land first. */
	public static void evict(MinecraftServer server) {
		for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
			ResourceKey<Level> dim = p.level().dimension();
			if (!p.isAlive() || isOp(p) || !locked(server, dim) || com.projecthero.mod.space.rocket.Rockets.inFlight(p)) {
				continue;
			}
			sendHome(p);
			p.sendSystemMessage(Component.translatable("projecthero.server.lock.sent_home", ServerRulesText.dim(dim)).withStyle(ChatFormatting.GOLD));
		}
	}

	/** Their bed or anchor if it's in the Overworld, else the world spawn. */
	static void sendHome(ServerPlayer p) {
		ServerLevel ow = p.server.overworld();
		Vec3 at = null;
		float yaw = p.getYRot();
		if (p.getRespawnDimension() == Level.OVERWORLD && p.getRespawnPosition() != null) {
			DimensionTransition t = p.findRespawnPositionAndUseSpawnBlock(false, DimensionTransition.DO_NOTHING);
			if (t.newLevel() == ow && !t.missingRespawnBlock()) {
				at = t.pos();
				yaw = t.yRot();
			}
		}
		if (at == null) {
			BlockPos s = ow.getSharedSpawnPos();
			ow.getChunk(s);
			BlockPos top = ow.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, s);
			at = Vec3.atBottomCenterOf(top);
		}
		if (p.isPassenger()) {
			p.stopRiding();
		}
		final Vec3 to = at;
		final float y = yaw;
		bypassing(() -> p.teleportTo(ow, to.x, to.y, to.z, y, 0));
		p.fallDistance = 0;
	}
}
