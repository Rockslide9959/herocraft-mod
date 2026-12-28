package com.projecthero.mod.space;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.oxygen.SpaceOxygen;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 space travel (SPACE_DESIGN sections 1-3): the server side of moving between Earth, space and the planets.
 *
 * <pre>
 *   overworld Y >= 6,000          -> space, ({@link SpaceMath#wrap}(x), 8, wrap(z)), same velocity, flight and look
 *   space Y < 0                   -> overworld Y 9,992, X/Z = your Earth exit point + how far you moved in space (1:1)
 *   space, inside a planet's air  -> its surface dimension at Y 420 over the matching spot (offset x 8)
 *   planet Y > 1000               -> space just outside that planet, heading away
 *   space, inside the giant's storm boundary -> pushed back out, with a message
 * </pre>
 * Every move goes through {@link #seamless}: the target chunk is generated first, the client is told to skip its loading screen
 * ({@link SpaceSeamlessPayload}), and the velocity is re-sent after the change.
 */
public final class SpaceTravel {
	/** Where the player last left Earth (overworld X/Z), for the 1:1 way back down. */
	public record Entry(double x, double z) {
		public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.DOUBLE.fieldOf("x").forGetter(Entry::x), Codec.DOUBLE.fieldOf("z").forGetter(Entry::z)).apply(i, Entry::new));
	}

	public static final AttachmentType<Entry> ENTRY = AttachmentRegistry.create(ProjectHeroMod.id("space_entry"),
			b -> b.persistent(Entry.CODEC).copyOnDeath());

	/** Ticks between two transitions of one player (no ping-pong on a boundary). */
	public static final int COOLDOWN = 20;
	/** The storm boundary's push, blocks/tick. */
	public static final double STORM_PUSH = 1.4;

	/** Per-player position last tick (the velocity carried over), the last transition tick and the last storm warning. UUIDs only. */
	private static final Map<UUID, Vec3> LAST_POS = new HashMap<>();
	private static final Map<UUID, Long> LAST_MOVE = new HashMap<>();
	private static final Map<UUID, Long> LAST_STORM_MSG = new HashMap<>();

	private SpaceTravel() {
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(SpaceTravel::tick);
	}

	public static void clearSessionState() {
		LAST_POS.clear();
		LAST_MOVE.clear();
		LAST_STORM_MSG.clear();
	}

	private static void tick(MinecraftServer server) {
		if (!SpaceMod.TRAVEL_OPEN) {
			return;
		}
		long now = server.overworld().getGameTime();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			try {
				tickPlayer(server, p, now);
			} catch (RuntimeException e) {
				ProjectHeroMod.LOGGER.error("[space] tick failed for {}", p.getName().getString(), e);
			}
		}
		if (now % 1200 == 0) {
			LAST_POS.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
			LAST_MOVE.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
			LAST_STORM_MSG.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
		}
	}

	private static void tickPlayer(MinecraftServer server, ServerPlayer p, long now) {
		var dim = p.level().dimension();
		Vec3 pos = p.position();
		Vec3 last = LAST_POS.put(p.getUUID(), pos);
		Vec3 vel = last == null ? Vec3.ZERO : pos.subtract(last);
		if (vel.lengthSqr() > 100) {
			vel = Vec3.ZERO; // a teleport, not a speed
		}
		SpaceOxygen.tick(p);
		if (com.projecthero.mod.incursion.ClosedSpace.watch(p)) {
			return; // v0.18.11: an Incursion, and they had no business out there
		}
		if (com.projecthero.mod.space.rocket.Rockets.inFlight(p)) {
			return; // v0.18.2: the rocket takes its crew across itself
		}
		if (p.isAlive() && com.projecthero.mod.incursion.other.OtherEarth.over(p, pos, vel, now, now - LAST_MOVE.getOrDefault(p.getUUID(), Long.MIN_VALUE / 2) < COOLDOWN)) {
			return; // v0.18.11: during an Incursion the way up leads to the other Earth, and from there back home
		}
		if (com.projecthero.mod.server.DimensionLocks.capHeight(p)) {
			return; // v0.18.2 (user): space is locked -- nobody climbs past the cap
		}
		if (p.isAlive() && com.projecthero.mod.incursion.other.OtherEarth.travel(p, pos, vel, now, now - LAST_MOVE.getOrDefault(p.getUUID(), Long.MIN_VALUE / 2) < COOLDOWN)) {
			return; // v0.18.11: into the air of the Earth that is coming, or out of it
		}
		if (!p.isAlive() || dim != Level.OVERWORLD && !SpaceDimensions.isSpaceRelated(dim)) {
			return;
		}
		boolean cooling = now - LAST_MOVE.getOrDefault(p.getUUID(), Long.MIN_VALUE / 2) < COOLDOWN;

		if (dim == Level.OVERWORLD) {
			if (!cooling && SpaceMath.earthToSpace(p.getY())) {
				p.setAttached(ENTRY, new Entry(p.getX(), p.getZ()));
				seamless(p, server.getLevel(SpaceDimensions.SPACE), SpaceMath.earthToSpacePos(pos), vel, now);
			}
			return;
		}
		if (dim == SpaceDimensions.SPACE) {
			// weightless drift is never a fall; the ring band's weak pull hurts like its landing speed
			p.fallDistance = SpaceBodies.inRingZone(pos.x, pos.y, pos.z)
					? SpaceMath.cappedFallDistance(p.fallDistance, -vel.y, SpaceDimensions.RING_GRAVITY)
					: 0f;
			if (cooling) {
				return;
			}
			if (SpaceMath.spaceToEarth(p.getY())) {
				Entry e = p.getAttached(ENTRY);
				Vec3 to = SpaceMath.spaceToEarthPos(pos, e == null ? pos.x : e.x(), e == null ? pos.z : e.z());
				ServerLevel ow = server.overworld();
				WorldBorder wb = ow.getWorldBorder();
				to = new Vec3(net.minecraft.util.Mth.clamp(to.x, wb.getMinX() + 2, wb.getMaxX() - 2), to.y,
						net.minecraft.util.Mth.clamp(to.z, wb.getMinZ() + 2, wb.getMaxZ() - 2));
				seamless(p, ow, to, vel, now);
				return;
			}
			SpaceBodies.Body land = SpaceBodies.landingAt(pos, now);
			if (land == SpaceBodies.VILTRUM && !com.projecthero.mod.space.viltrum.ViltrumUnlock.isUnlocked(p)) {
				refuse(p, pos, land, now); // v0.18.7: Viltrum's sky turns back anyone without the Star Chart
				return;
			}
			if (land != null) {
				Vec3 c = land.centre(now);
				double[] spot = SpaceMath.arrivalSpot(pos.x - c.x, pos.z - c.z);
				seamless(p, server.getLevel(land.surface()), new Vec3(spot[0], SpaceDimensions.PLANET_ARRIVAL_Y, spot[1]),
						SpaceMath.arrivalVelocity(vel), now);
				return;
			}
			if (SpaceBodies.inStorm(pos, now)) {
				storm(p, pos, now);
			}
			return;
		}
		if (SpaceDimensions.isPlanet(dim)) {
			if (!cooling && p.getY() > SpaceDimensions.PLANET_CEILING) {
				SpaceBodies.Body b = SpaceBodies.forSurface(dim);
				if (b != null) {
					Vec3 c = b.centre(now);
					Vec3 dir = SpaceMath.departureDir(b.atmosphere(), pos.x, pos.z);
					seamless(p, server.getLevel(SpaceDimensions.SPACE), SpaceMath.departurePos(c, b.atmosphere(), pos.x, pos.z),
							dir.scale(Math.max(0.6, vel.length())), now);
					return;
				}
			}
			// a landing hurts like its speed, not its height (the server keeps the fall distance for players)
			double g = SpaceDimensions.gravityFactor(dim);
			p.fallDistance = SpaceMath.cappedFallDistance(p.fallDistance, -vel.y, g);
		}
	}

	/** v0.18.7: pushed back out of a body's air, with a message (Viltrum without the Star Chart). */
	private static void refuse(ServerPlayer p, Vec3 pos, SpaceBodies.Body b, long now) {
		Vec3 out = pos.subtract(b.centre(now)).normalize();
		p.setDeltaMovement(out.scale(STORM_PUSH));
		p.hurtMarked = true;
		p.connection.send(new ClientboundSetEntityMotionPacket(p));
		if (p.level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.CRIMSON_SPORE, pos.x, pos.y, pos.z, 16, 1.5, 1.5, 1.5, 0.05);
		}
		if (now - LAST_STORM_MSG.getOrDefault(p.getUUID(), Long.MIN_VALUE / 2) > 60) {
			LAST_STORM_MSG.put(p.getUUID(), now);
			p.displayClientMessage(Component.translatable("message.projecthero.viltrum.sky_refuses").withStyle(ChatFormatting.RED), true);
		}
	}

	private static void storm(ServerPlayer p, Vec3 pos, long now) {
		Vec3 out = pos.subtract(SpaceBodies.GIANT_CENTRE).normalize();
		p.setDeltaMovement(out.scale(STORM_PUSH));
		p.hurtMarked = true;
		p.connection.send(new ClientboundSetEntityMotionPacket(p));
		if (p.level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.CLOUD, pos.x, pos.y, pos.z, 12, 1.5, 1.5, 1.5, 0.2);
		}
		if (now - LAST_STORM_MSG.getOrDefault(p.getUUID(), Long.MIN_VALUE / 2) > 60) {
			LAST_STORM_MSG.put(p.getUUID(), now);
			p.displayClientMessage(Component.translatable("projecthero.space.storm").withStyle(ChatFormatting.GOLD), true);
		}
	}

	/**
	 * Moves {@code p} to {@code to} at {@code pos} keeping velocity {@code vel}, look and flight, without the loading screen. The
	 * target chunk is generated first (on this thread) so the client can draw it straight away.
	 */
	public static void seamless(ServerPlayer p, ServerLevel to, Vec3 pos, Vec3 vel, long now) {
		if (to == null) {
			return;
		}
		if (com.projecthero.mod.server.DimensionLocks.refuse(p, to.dimension())) {
			// v0.18.2 (user): a locked dimension -- turned back the way you came, with the message
			LAST_MOVE.put(p.getUUID(), now);
			Vec3 back = vel.lengthSqr() > 1e-4 ? vel.normalize().scale(-1.2) : new Vec3(0, -0.6, 0);
			p.setDeltaMovement(back);
			p.hurtMarked = true;
			p.connection.send(new ClientboundSetEntityMotionPacket(p));
			return;
		}
		LAST_MOVE.put(p.getUUID(), now);
		LAST_POS.put(p.getUUID(), pos);
		if (p.isPassenger()) {
			p.stopRiding(); // a vehicle does not follow a dimension change
		}
		to.getChunkSource().getChunk(((int) Math.floor(pos.x)) >> 4, ((int) Math.floor(pos.z)) >> 4, ChunkStatus.FULL, true);
		boolean flying = p.getAbilities().flying;
		ServerPlayNetworking.send(p, new SpaceSeamlessPayload(to.dimension().location()));
		p.changeDimension(new DimensionTransition(to, pos, vel, p.getYRot(), p.getXRot(), e -> {
			e.setDeltaMovement(vel);
			if (e instanceof ServerPlayer sp) {
				if (flying && sp.getAbilities().mayfly && !sp.getAbilities().flying) {
					sp.getAbilities().flying = true;
					sp.onUpdateAbilities();
				}
				sp.connection.send(new ClientboundSetEntityMotionPacket(sp));
			}
		}));
	}
}
