package com.projecthero.mod.ironman.hulkbuster2;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryCatch;
import com.projecthero.mod.ironman.suit.EraThree;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "make this hulkbuster callable remotely please"): the Hulkbuster V2's own way of answering a call. Veronica picks the
 * parked suit up, and it is built round the caller where they are: on the ground, or hovering while they fall or fly. Where it doesn't
 * fit it comes down whole at the nearest open spot and a light shows its owner where.
 *
 * <p>The parked suit stays an ordinary standing sentry until {@link #arrive}: there its four pieces go from it onto the caller within one
 * tick, so whatever happens on the way (a log-out, a death, a portal) they are always in exactly one place.
 */
public final class HulkbusterCall {
	private static final int NEAR_TICKS = 30, FALLING_TICKS = 8, GROUND_TICKS = 30;
	private static final double CATCH_RANGE = 200.0;
	/** How far round the caller it looks for somewhere to stand. */
	private static final int SEARCH = 24;
	private static final int LIGHT_TICKS = 600;

	/** Where a suit that didn't fit is waiting. */
	private record Light(UUID sentry, Vec3 at, long until) {
	}

	private static final Map<UUID, Light> LIGHTS = new HashMap<>();

	private HulkbusterCall() {
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(HulkbusterCall::tick);
	}

	public static void clearSessionState() {
		LIGHTS.clear();
	}

	/** How long until the pods are here, for a parked suit that far off. */
	public static int ticks(ServerPlayer p, double distance) {
		int calm = distance > EraThree.CALL_NEAR ? EraThree.callTicks(distance) : NEAR_TICKS;
		return SentryCatch.falling(p) && catches(distance) && SentryCatch.ticksToGround(p, 60) <= GROUND_TICKS ? FALLING_TICKS : calm;
	}

	/** Is the parked suit near enough for Veronica to be round its falling owner before the ground is? (Asked every tick of the call.) */
	public static boolean catches(double distance) {
		return distance <= CATCH_RANGE;
	}

	/** The call has run its time: {@code s} (loaded, whole, theirs) is built round {@code p}, or set down where it fits. */
	public static void arrive(ServerPlayer p, IronManSentryEntity s, float cost) {
		if (HulkbusterAssembly.room(p) == null) {
			setDown(p, s, cost);
			return;
		}
		float charge = Math.max(0f, s.reactorCharge() - IronManEnergy.capacity(s.suitId()) * cost);
		leave(s);
		s.equipOnto(p);
		s.discard(); // it holds nothing any more
		IronManEnergy.setEnergy(p, EraThree.HULKBUSTER, charge);
		LIGHTS.remove(p.getUUID());
		HulkbusterAssembly.startUp(p);
	}

	/** The parked suit is taken up: a burst where it stood. */
	private static void leave(IronManSentryEntity s) {
		ServerLevel level = (ServerLevel) s.level();
		level.sendParticles(ParticleTypes.CLOUD, s.getX(), s.getY() + 0.3, s.getZ(), 40, 0.9, 0.2, 0.9, 0.12);
		for (int i = 0; i < 10; i++) {
			level.sendParticles(ParticleTypes.FLAME, s.getX(), s.getY() + 1 + i * 1.6, s.getZ(), 8, 0.4, 0.5, 0.4, 0.02);
		}
		level.sendParticles(ParticleTypes.FLASH, s.getX(), s.getY() + 1.8, s.getZ(), 1, 0, 0, 0, 0);
		level.playSound(null, s.getX(), s.getY(), s.getZ(), IronManSuitUpSounds.HB_FLY, net.minecraft.sounds.SoundSource.PLAYERS, 1.2f, 0.9f);
	}

	/** No room round the caller: the whole suit stands at the nearest place it fits, lit up for them. Nowhere at all: it stays where it was. */
	private static void setDown(ServerPlayer p, IronManSentryEntity s, float cost) {
		ServerLevel level = p.serverLevel();
		Vec3 spot = openSpot(p, level);
		if (spot == null) {
			HulkbusterAssembly.noRoom(p);
			return;
		}
		leave(s);
		s.setEnergy(Math.max(0f, s.reactorCharge() - IronManEnergy.capacity(s.suitId()) * cost));
		s.teleportTo(spot.x, spot.y, spot.z);
		s.setYRot((float) Math.toDegrees(Math.atan2(-(p.getX() - spot.x), p.getZ() - spot.z)));
		s.setYHeadRot(s.getYRot());
		s.recordPosition(level);
		level.sendParticles(ParticleTypes.CLOUD, spot.x, spot.y + 0.2, spot.z, 50, 1.4, 0.1, 1.4, 0.1);
		IronManSounds.playAt(level, spot.x, spot.y, spot.z, IronManSuitUpSounds.HB_SLAM, 1.4f, 0.9f);
		LIGHTS.put(p.getUUID(), new Light(s.getUUID(), spot, level.getGameTime() + LIGHT_TICKS));
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.hulkbuster_2.waiting", Math.max(1, Math.round(p.position().distanceTo(spot))),
				Component.translatable("message.projecthero.ironman.hulkbuster_2.way." + way(p, spot))).withStyle(ChatFormatting.GOLD), true);
	}

	private static String way(ServerPlayer p, Vec3 to) {
		double dx = to.x - p.getX(), dz = to.z - p.getZ();
		if (to.y - p.getY() > Math.max(Math.abs(dx), Math.abs(dz))) {
			return "above";
		}
		return Math.abs(dx) > Math.abs(dz) ? dx > 0 ? "east" : "west" : dz > 0 ? "south" : "north";
	}

	/** The nearest firm, dry, open place it can stand: on the caller's level first (the same cave), else up on the surface. */
	public static Vec3 openSpot(ServerPlayer p, ServerLevel level) {
		Vec3 best = null;
		double bd = Double.MAX_VALUE;
		BlockPos c = p.blockPosition();
		for (int dx = -SEARCH; dx <= SEARCH; dx++) {
			for (int dz = -SEARCH; dz <= SEARCH; dz++) {
				double flat = dx * dx + dz * dz;
				if (flat > SEARCH * SEARCH || flat >= bd || !level.hasChunkAt(c.offset(dx, 0, dz))) {
					continue;
				}
				int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX() + dx, c.getZ() + dz);
				for (int i = 0; i <= 13; i++) {
					// i 0..12: their own height, then a step down, a step up, ...; 13: the open surface
					int y = i == 13 ? top : c.getY() + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2);
					double d = flat + (y - c.getY()) * (double) (y - c.getY()) * 4.0;
					if (d < bd && stands(p, level, c.getX() + dx, y, c.getZ() + dz)) {
						bd = d;
						best = new Vec3(c.getX() + dx + 0.5, y, c.getZ() + dz + 0.5);
					}
				}
			}
		}
		return best;
	}

	private static boolean stands(ServerPlayer p, ServerLevel level, int x, int y, int z) {
		BlockPos b = new BlockPos(x, y, z);
		if (y <= level.getMinBuildHeight() || !level.getBlockState(b.below()).isFaceSturdy(level, b.below(), net.minecraft.core.Direction.UP)
				|| level.getBlockState(b.below()).is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)) {
			return false;
		}
		for (int i = 0; i < 4; i++) {
			if (!level.getFluidState(b.above(i)).isEmpty()) {
				return false;
			}
		}
		return HulkbusterAssembly.fits(p, level, new Vec3(x + 0.5, y, z + 0.5)) && level.getWorldBorder().isWithinBounds(b);
	}

	private static void tick(MinecraftServer server) {
		if (LIGHTS.isEmpty() || server.getTickCount() % 8 != 0) {
			return;
		}
		for (Iterator<Map.Entry<UUID, Light>> it = LIGHTS.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<UUID, Light> e = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			Light l = e.getValue();
			if (p == null || p.level().getGameTime() > l.until || !(p.serverLevel().getEntity(l.sentry) instanceof IronManSentryEntity s) || s.isRemoved()
					|| s.position().distanceToSqr(l.at) > 9.0 || p.position().distanceToSqr(l.at) < 16.0) {
				it.remove();
				continue;
			}
			for (int i = 0; i < 12; i++) { // only its owner sees it
				p.serverLevel().sendParticles(p, ParticleTypes.END_ROD, true, l.at.x, l.at.y + 4 + i * 1.5, l.at.z, 1, 0.05, 0.4, 0.05, 0.0);
			}
		}
	}
}
