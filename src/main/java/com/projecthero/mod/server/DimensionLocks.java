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
 * <li>Nobody gets in by any route (v0.18.2 fix: operators too, unless they turn on {@code /herolock bypass}): every player dimension change goes through
 * {@code ServerPlayer.changeDimension} ({@code ServerRulesChangeDimensionMixin}: portals' last step, {@code /tp} and
 * {@code /execute in}, power teleports, seamless space travel), the Nether and End portals refuse before they build anything
 * on the far side ({@code ServerRulesPortalMixin}), and rockets refuse to launch ({@code RocketEntity.launch}, no fuel used).</li>
 * <li>A locked Nether can't be lit ({@code ServerRulesPortalLightMixin}); a locked End's frames take no eyes
 * ({@code ServerRulesEnderEyeMixin}); a locked space caps the height at the way up ({@link #capHeight}).</li>
 * <li>v0.18.11: an Incursion shuts space in the same way for whoever isn't there yet ({@code incursion.ClosedSpace}); nobody is sent home for it.</li>
 * <li>Operators with {@code /herolock bypass} on walk straight through.</li>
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
	/** Operators who turned on {@code /herolock bypass} (off by default, cleared on restart). UUIDs only. */
	public static final java.util.Set<UUID> BYPASS = new java.util.HashSet<>();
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
		BYPASS.clear();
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

	/**
	 * v0.18.2 fix (tester got into a locked Nether): locks apply to everyone, operators and singleplayer-with-cheats included, so a
	 * test on an op account behaves like the real thing. An operator who needs in turns on {@code /herolock bypass}.
	 */
	public static boolean bypasses(ServerPlayer p) {
		return BYPASS.contains(p.getUUID()) && isOp(p);
	}

	/** Toggles {@code /herolock bypass} for {@code p}. True when it's now on. */
	public static boolean toggleBypass(ServerPlayer p) {
		if (BYPASS.remove(p.getUUID())) {
			return false;
		}
		BYPASS.add(p.getUUID());
		return true;
	}

	/** Whether {@code dim} is shut for {@code p} (null = no player, e.g. a dispenser or spreading fire). */
	public static boolean blocks(MinecraftServer server, ServerPlayer p, ResourceKey<Level> dim) {
		return bypass == 0 && (p == null || !bypasses(p)) && (locked(server, dim) || com.projecthero.mod.incursion.ClosedSpace.shut(server, p, dim));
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
		return to == p.level().dimension() || !blocks(p.server, p, to) ? null : message(p.server, to);
	}

	/** The "is locked" line for {@code dim}, or null when it's open. */
	public static Component message(MinecraftServer server, ResourceKey<Level> dim) {
		Long until = lockedUntil(server, dim);
		if (until == null) {
			return com.projecthero.mod.incursion.ClosedSpace.shut(server, null, dim) ? com.projecthero.mod.incursion.ClosedSpace.message() : null;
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
			if (!p.isAlive() || bypasses(p) || !locked(server, dim) || com.projecthero.mod.space.rocket.Rockets.inFlight(p)) {
				continue;
			}
			sendHome(p);
			p.sendSystemMessage(Component.translatable("projecthero.server.lock.sent_home", ServerRulesText.dim(dim)).withStyle(ChatFormatting.GOLD));
		}
	}

	// ---------------------------------------------------------------- space lock = height cap

	/** How far under the way up the cap sits (blocks). */
	public static final double CAP_MARGIN = 8;

	/**
	 * The highest a player may go in {@code dim} while space is locked: just under the way up (Overworld Y 3000, planets
	 * {@code PLANET_CEILING}), NaN where there's no way up.
	 */
	public static double spaceCap(ResourceKey<Level> dim) {
		if (dim == Level.OVERWORLD) {
			return com.projecthero.mod.space.SpaceMath.EARTH_SPACE_Y - CAP_MARGIN;
		}
		if (com.projecthero.mod.space.SpaceDimensions.isPlanet(dim)) {
			return com.projecthero.mod.space.SpaceDimensions.PLANET_CEILING - CAP_MARGIN;
		}
		return Double.NaN;
	}

	/**
	 * v0.18.2 (user): "For locking space make it so that players cant go above Y level 3000". Every tick, for a player near the cap
	 * while space is locked: upward speed is cut to zero (flight powers, elytra, jumps), anyone above is put back on the cap (once,
	 * not every tick, since the upward speed is gone), and fall distance is cleared so nobody dies from it. True when it acted.
	 */
	public static boolean capHeight(ServerPlayer p) {
		double cap = spaceCap(p.level().dimension());
		if (Double.isNaN(cap) || p.getY() < cap - 2 || !p.isAlive() || p.isSpectator()
				|| !blocks(p.server, p, com.projecthero.mod.space.SpaceDimensions.SPACE)) {
			return false;
		}
		Vec3 v = p.getDeltaMovement();
		if (p.getY() > cap) {
			p.connection.teleport(p.getX(), cap, p.getZ(), p.getYRot(), p.getXRot());
		}
		if (v.y > 0) {
			p.setDeltaMovement(v.x, Math.min(0, v.y), v.z);
			p.hurtMarked = true;
		}
		p.fallDistance = 0;
		Component no = message(p.server, com.projecthero.mod.space.SpaceDimensions.SPACE);
		if (no != null) {
			tell(p, no);
		}
		return true;
	}

	/** Their bed or anchor if it's in the Overworld, else the world spawn. */
	public static void sendHome(ServerPlayer p) {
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
