package com.projecthero.mod.server;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceDimensions;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundInitializeBorderPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.BorderChangeListener;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 (user): a world border per dimension, so the planets can have one while space stays open for rockets.
 *
 * <h2>How it works</h2>
 * Every {@link ServerLevel} already has its own {@link WorldBorder}; vanilla just ties them all to the Overworld's (a delegate
 * listener copies every Overworld change into the others, and {@code PlayerList.sendLevelInfo} always sends the Overworld's
 * border to clients). This class drives each level's own border instead:
 * <ul>
 * <li>A dimension with a {@code /heroborder} entry gets that border on its own {@code WorldBorder}, so vanilla's collision,
 * damage, warnings and the striped wall all work there unchanged.</li>
 * <li>The Overworld's border <em>is</em> vanilla's {@code /worldborder} (saved in level.dat): {@code /heroborder set overworld}
 * just sets it, and dimensions without an entry keep following it as before.</li>
 * <li>{@code projecthero:space} never has a border: it is reset to the vanilla maximum on start and after every Overworld
 * change, so space travel and rocket flight always work. Since v0.18.7 the same goes for the mod's instance/arena
 * dimensions ({@link #borderless}), whose arenas sit far from 0,0.</li>
 * <li>Clients get the right border for the dimension they're in ({@code ServerRulesLevelInfoMixin}), and are re-sent it after
 * an Overworld change (vanilla broadcasts that one to everyone).</li>
 * <li>Players can't stay past the edge: walking and flying are stopped by vanilla's collision, and anything that gets them
 * outside anyway (a teleport, an ender pearl, a power) is undone the next tick with a short message. Arrivals from other
 * dimensions are clamped inside before they happen.</li>
 * </ul>
 * A dimension with no entry behaves exactly as before. Default: no entries.
 */
public final class HeroBorders {
	/** Vanilla's default (and largest) border. */
	public static final double MAX_SIZE = 5.9999968E7;
	/** How far inside the edge a pushed-back player lands. */
	static final double INSIDE = 1.5;

	/** Last edge message per player (game ticks). UUIDs only. */
	private static final Map<UUID, Long> LAST_MSG = new HashMap<>();
	/** Re-send the overridden borders to clients next tick (after an Overworld change vanilla broadcast to everyone). */
	private static boolean resync;
	/** Inside our own Overworld change: don't react to it. */
	private static boolean applying;

	private HeroBorders() {
	}

	public static void initialize() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			server.overworld().getWorldBorder().addListener(new Follow(server));
			applyAll(server);
		});
		ServerTickEvents.END_SERVER_TICK.register(HeroBorders::tick);
	}

	public static void clearSessionState() {
		LAST_MSG.clear();
		resync = false;
		applying = false;
	}

	/**
	 * v0.18.7 fix: the mod's own instance/arena dimensions. Each puts its arenas in slots far from 0,0 (the Galactus orbit at
	 * x = 20,000 and up, the Trials 4,096 apart, the Hulk mind 2,000 apart, ...), so they must never copy the Overworld's
	 * vanilla {@code /worldborder}: on a server with a smaller border every player teleported there landed outside it and was
	 * killed by border damage within a second (the Galactus raid's orbit stage). Players only reach these through the mod's
	 * own events, and each keeps them inside its arena itself.
	 */
	private static final Set<ResourceLocation> INSTANCE_DIMENSIONS = Set.of(ProjectHeroMod.id("galactus_orbit"),
			ProjectHeroMod.id("ancestral_plane"), ProjectHeroMod.id("hulk_mind"), ProjectHeroMod.id("celestial_council"),
			ProjectHeroMod.id("rock_of_eternity"), ProjectHeroMod.id("trials"), ProjectHeroMod.id("speed_force"),
			ProjectHeroMod.id("doom_throne"), // v0.18.7: Doctor Doom's Throne World
			ProjectHeroMod.id("latveria"), // v0.18.11: only used when the Overworld has no room for Latveria
			ProjectHeroMod.id("battleworld"), // v0.18.11: has an edge of its own
			ProjectHeroMod.id("other_earth"), // v0.18.11: an island with an edge of its own
			ProjectHeroMod.id("symbiote_mind"), // v0.18.11: the Symbiote's mind trial
			ProjectHeroMod.id("ring_realm"), // v0.18.11: the Temple Master's arenas
			ProjectHeroMod.id("asta_heart")); // v0.18.7: Asta's Inner Devil arena

	/** Never has a border: space (rockets) and the mod's instance/arena dimensions. */
	public static boolean borderless(ResourceKey<Level> dim) {
		return dim == SpaceDimensions.SPACE || INSTANCE_DIMENSIONS.contains(dim.location());
	}

	/** Every dimension may have one, except space and the instance dimensions. */
	public static boolean allowed(ResourceKey<Level> dim) {
		return !borderless(dim);
	}

	/** This level's border comes from us, not the Overworld (its own entry, or a borderless one). Never the Overworld. */
	public static boolean overrides(ServerLevel level) {
		if (level.dimension() == Level.OVERWORLD) {
			return false;
		}
		return borderless(level.dimension()) || ServerRulesData.get(level.getServer()).border(level.dimension().location()) != null;
	}

	/** A border players are kept inside: an entry here, or the Overworld's when it's smaller than the default. */
	public static boolean active(ServerLevel level) {
		if (level.dimension() == Level.OVERWORLD) {
			return level.getWorldBorder().getSize() < MAX_SIZE - 1;
		}
		return !borderless(level.dimension()) && ServerRulesData.get(level.getServer()).border(level.dimension().location()) != null;
	}

	/** The border {@code level} has, in its own coordinates (a vanilla one for the Overworld), or null. */
	public static ServerRulesData.Border current(ServerLevel level) {
		if (level.dimension() == Level.OVERWORLD) {
			WorldBorder wb = level.getWorldBorder();
			return wb.getSize() < MAX_SIZE - 1 ? new ServerRulesData.Border(wb.getCenterX(), wb.getCenterZ(), wb.getSize()) : null;
		}
		return ServerRulesData.get(level.getServer()).border(level.dimension().location());
	}

	/** Sets (or with null removes) {@code level}'s border and tells everyone in it. False for space. */
	public static boolean set(ServerLevel level, ServerRulesData.Border b) {
		if (!allowed(level.dimension())) {
			return false;
		}
		MinecraftServer server = level.getServer();
		if (level.dimension() == Level.OVERWORLD) {
			WorldBorder wb = level.getWorldBorder();
			wb.setCenter(b == null ? 0 : b.centerX(), b == null ? 0 : b.centerZ());
			wb.setSize(b == null ? MAX_SIZE : b.size()); // vanilla broadcasts it and copies it on; Follow re-applies ours
			return true;
		}
		ServerRulesData.get(server).setBorder(level.dimension().location(), b);
		apply(server, level);
		ClientboundInitializeBorderPacket pk = packetFor(level);
		for (ServerPlayer p : level.players()) {
			p.connection.send(pk);
		}
		return true;
	}

	/** Puts every level's border where it belongs. */
	public static void applyAll(MinecraftServer server) {
		for (ServerLevel level : server.getAllLevels()) {
			if (level.dimension() != Level.OVERWORLD) {
				apply(server, level);
			}
		}
		resync = true;
	}

	/** One non-Overworld level: its entry, the maximum (borderless), or the Overworld's border as vanilla would have it. */
	static void apply(MinecraftServer server, ServerLevel level) {
		applyTo(level.dimension(), level.dimensionType().coordinateScale(), ServerRulesData.get(server).border(level.dimension().location()),
				level.getWorldBorder(), server.overworld().getWorldBorder());
	}

	/** {@link #apply} on plain values (gametests: GameTestServer has no datapack dimensions). */
	public static void applyTo(ResourceKey<Level> dim, double scale, ServerRulesData.Border b, WorldBorder wb, WorldBorder ow) {
		if (borderless(dim)) {
			wb.setCenter(0, 0);
			wb.setSize(MAX_SIZE);
		} else if (b != null) {
			// a scaled level (the Nether) divides the stored centre by its scale when read
			wb.setCenter(b.centerX() * scale, b.centerZ() * scale);
			wb.setSize(b.size());
		} else {
			wb.setCenter(ow.getCenterX(), ow.getCenterZ());
			if (ow.getLerpRemainingTime() > 0) {
				wb.lerpSizeBetween(ow.getSize(), ow.getLerpTarget(), ow.getLerpRemainingTime());
			} else {
				wb.setSize(ow.getSize());
			}
		}
	}

	/** The border packet for {@code level}, built so the client's (scaled) border ends up exactly like the server's. */
	public static ClientboundInitializeBorderPacket packetFor(ServerLevel level) {
		WorldBorder src = level.getWorldBorder();
		double scale = level.dimensionType().coordinateScale();
		WorldBorder out = new WorldBorder();
		out.setAbsoluteMaxSize(src.getAbsoluteMaxSize());
		out.setCenter(src.getCenterX() * scale, src.getCenterZ() * scale);
		out.setSize(src.getSize());
		out.setWarningBlocks(src.getWarningBlocks());
		out.setWarningTime(src.getWarningTime());
		return new ClientboundInitializeBorderPacket(out);
	}

	// ---------------------------------------------------------------- keeping players inside

	private static void tick(MinecraftServer server) {
		if (resync) {
			resync = false;
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				if (p.level() instanceof ServerLevel l && overrides(l)) {
					p.connection.send(packetFor(l));
				}
			}
		}
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (p.level() instanceof ServerLevel l && active(l)) {
				enforce(p, l, server.getTickCount());
			}
		}
		if (server.getTickCount() % 1200 == 0) {
			LAST_MSG.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
		}
	}

	/** Pulls {@code p} (and whatever they ride) back inside when they're past the edge. True when it moved them. */
	public static boolean enforce(ServerPlayer p, ServerLevel level, long now) {
		if (p.isSpectator() || !p.isAlive()) {
			return false;
		}
		WorldBorder wb = level.getWorldBorder();
		Entity root = p.getRootVehicle();
		Vec3 pos = root.position();
		if (wb.isWithinBounds(pos.x, pos.z)) {
			return false;
		}
		Vec3 to = pullInside(level, wb, pos, root.getBoundingBox());
		if (root == p) {
			p.connection.teleport(to.x, to.y, to.z, p.getYRot(), p.getXRot());
		} else {
			root.teleportTo(to.x, to.y, to.z);
		}
		root.setDeltaMovement(Vec3.ZERO);
		p.setDeltaMovement(Vec3.ZERO);
		p.connection.send(new ClientboundSetEntityMotionPacket(p));
		p.fallDistance = 0;
		if (now - LAST_MSG.getOrDefault(p.getUUID(), Long.MIN_VALUE / 2) > 40) {
			LAST_MSG.put(p.getUUID(), now);
			p.displayClientMessage(Component.translatable("projecthero.server.border.edge").withStyle(ChatFormatting.RED), true);
		}
		return true;
	}

	/** The nearest spot {@link #INSIDE} blocks within the edge: same height if there's room, else safe ground. */
	public static Vec3 pullInside(ServerLevel level, WorldBorder wb, Vec3 pos, AABB box) {
		double x = clampAxis(pos.x, wb.getMinX(), wb.getMaxX()), z = clampAxis(pos.z, wb.getMinZ(), wb.getMaxZ());
		double moved = Math.max(Math.abs(x - pos.x), Math.abs(z - pos.z));
		double y = pos.y;
		level.getChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4);
		AABB there = box.move(x - pos.x, 0, z - pos.z);
		if (moved > 4 || !level.noCollision(there)) {
			y = safeY(level, x, z, pos.y, box);
		}
		return new Vec3(x, y, z);
	}

	private static double clampAxis(double v, double min, double max) {
		if (max - min <= INSIDE * 2) {
			return (min + max) / 2;
		}
		return Mth.clamp(v, min + INSIDE, max - INSIDE);
	}

	/** Free room on solid ground near {@code fromY} (up first, then down), else the top of the column. */
	private static double safeY(ServerLevel level, double x, double z, double fromY, AABB box) {
		AABB at0 = box.move(x - box.getCenter().x, -box.minY, z - box.getCenter().z);
		int start = Mth.clamp(Mth.floor(fromY), level.getMinBuildHeight() + 1, level.getMaxBuildHeight() - 2);
		for (int d = 0; d < 48; d++) {
			for (int y : new int[] { start + d, start - d }) {
				if (y <= level.getMinBuildHeight() || y >= level.getMaxBuildHeight() - 1) {
					continue;
				}
				BlockPos under = BlockPos.containing(x, y - 1, z);
				if (level.noCollision(at0.move(0, y, 0)) && !level.getBlockState(under).getCollisionShape(level, under).isEmpty()) {
					return y;
				}
			}
		}
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
	}

	/** An arrival from another dimension lands inside the target's border (the position only; everything else kept). */
	public static DimensionTransition clampArrival(DimensionTransition t) {
		ServerLevel to = t.newLevel();
		if (to == null || !active(to) || to.getWorldBorder().isWithinBounds(t.pos().x, t.pos().z)) {
			return t;
		}
		Vec3 p = pullInside(to, to.getWorldBorder(), t.pos(), new AABB(-0.3, 0, -0.3, 0.3, 1.8, 0.3).move(t.pos()));
		return new DimensionTransition(to, p, t.speed(), t.yRot(), t.xRot(), t.missingRespawnBlock(), t.postDimensionTransition());
	}

	/** True when {@code pos} is at least {@code margin} blocks inside {@code level}'s border (rocket landing spots). */
	public static boolean inside(Level level, BlockPos pos, double margin) {
		WorldBorder wb = level.getWorldBorder();
		return pos.getX() - margin >= wb.getMinX() && pos.getX() + 1 + margin <= wb.getMaxX() && pos.getZ() - margin >= wb.getMinZ()
				&& pos.getZ() + 1 + margin <= wb.getMaxZ();
	}

	/** {@code pos} moved {@code margin} blocks inside {@code level}'s border if it's outside (same Y). */
	public static BlockPos clampInside(Level level, BlockPos pos, int margin) {
		WorldBorder wb = level.getWorldBorder();
		if (inside(level, pos, margin)) {
			return pos;
		}
		int minX = Mth.ceil(wb.getMinX()) + margin, maxX = Mth.floor(wb.getMaxX()) - 1 - margin;
		int minZ = Mth.ceil(wb.getMinZ()) + margin, maxZ = Mth.floor(wb.getMaxZ()) - 1 - margin;
		int x = minX > maxX ? Mth.floor(wb.getCenterX()) : Mth.clamp(pos.getX(), minX, maxX);
		int z = minZ > maxZ ? Mth.floor(wb.getCenterZ()) : Mth.clamp(pos.getZ(), minZ, maxZ);
		return new BlockPos(x, pos.getY(), z);
	}

	/** Re-applies our borders after any Overworld border change (vanilla has just copied it into every level). */
	private record Follow(MinecraftServer server) implements BorderChangeListener {
		private void changed() {
			if (applying) {
				return;
			}
			applying = true;
			try {
				applyAll(server);
			} finally {
				applying = false;
			}
		}

		@Override
		public void onBorderSizeSet(WorldBorder border, double size) {
			changed();
		}

		@Override
		public void onBorderSizeLerping(WorldBorder border, double from, double to, long time) {
			changed();
		}

		@Override
		public void onBorderCenterSet(WorldBorder border, double x, double z) {
			changed();
		}

		@Override
		public void onBorderSetWarningTime(WorldBorder border, int time) {
		}

		@Override
		public void onBorderSetWarningBlocks(WorldBorder border, int blocks) {
		}

		@Override
		public void onBorderSetDamagePerBlock(WorldBorder border, double damage) {
		}

		@Override
		public void onBorderSetDamageSafeZOne(WorldBorder border, double zone) {
		}
	}
}
