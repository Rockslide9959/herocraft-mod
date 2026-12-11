package com.projecthero.mod.space.mars.worm;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.allmight.AllMightShockwave;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.mars.api.MarsTrials;
import com.projecthero.mod.space.mars.rover.RoverVehicle;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: who is being loud on the dunes, and when the Sandworm comes for them. Sneaking and standing still are quiet. */
public final class WormHunt {
	private static final class Ear {
		double noise;
		int warned, loudUntil;
		Vec3 last;
	}

	/** Cleared when the server stops. */
	private static final Map<UUID, Ear> EARS = new HashMap<>();
	/**
	 * v0.18.5: per player, the game time until which the Sandworm leaves them alone after a hunt they were part of ended (it was one
	 * server-wide clock before, so one team's worm silenced the dunes for everyone). Cleared when the server stops.
	 */
	private static final Map<UUID, Long> QUIET = new HashMap<>();

	private WormHunt() {
	}

	static void clear() {
		EARS.clear();
		QUIET.clear();
	}

	/** On (or close above) the deep sand, and somebody it may hunt. */
	private static boolean huntable(ServerLevel level, ServerPlayer p) {
		double up = p.getY() - WormGround.top(level, p.getX(), p.getZ());
		return p.isAlive() && !p.isSpectator() && !p.getAbilities().invulnerable && up > -4 && up < 8 && !MarsTrials.captive(p) && WormGround.deep(level, p.getX(), p.getZ());
	}

	static void tick(MinecraftServer server) {
		ServerLevel mars = server.getTickCount() % 5 == 0 ? server.getLevel(SpaceDimensions.MARS) : null;
		if (mars == null) {
			return;
		}
		EARS.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
		SandwormConfig.Noise c = SandwormConfig.noise();
		for (ServerPlayer p : mars.players()) {
			if (!huntable(mars, p)) {
				EARS.remove(p.getUUID());
				continue;
			}
			Ear e = EARS.computeIfAbsent(p.getUUID(), id -> new Ear());
			double moved = e.last == null ? 0 : p.position().subtract(e.last).horizontalDistance() / 5;
			e.last = p.position();
			double add = moved < 0.02 || p.isShiftKeyDown() && !p.isPassenger() ? -c.quiet : p.getVehicle() instanceof RoverVehicle ? moved > 0.15 ? c.rover : c.walk : p.isSprinting() || moved > 0.24 ? c.sprint : c.walk;
			hear(mars, p, e, add / 4);
		}
	}

	private static void hear(ServerLevel mars, ServerPlayer p, Ear e, double add) {
		if (add > 0.2) {
			e.loudUntil = mars.getServer().getTickCount() + 20;
		}
		if (mars.getGameTime() < quietUntil(p.getUUID()) || mars.getDifficulty() == Difficulty.PEACEFUL || near(mars, p.blockPosition(), 200)) {
			e.noise = 0;
			e.warned = 0;
			return;
		}
		e.noise = Math.max(0, e.noise + add);
		if (e.noise < 25) {
			e.warned = 0;
		}
		int step = e.noise >= 70 ? 2 : e.noise >= 35 ? 1 : 0;
		if (step > e.warned) {
			e.warned = step;
			p.displayClientMessage(Component.translatable("entity.projecthero.sandworm.warn" + step).withStyle(step == 2 ? ChatFormatting.RED : ChatFormatting.GOLD), true);
			p.playNotifySound(SoundEvents.WARDEN_DIG, SoundSource.HOSTILE, 0.5f * step, 0.5f);
			AllMightShockwave.shake(mars, p.position(), 0.3f * step, 30);
		}
		if (e.noise >= 100) {
			e.noise = 0;
			summon(mars, p.blockPosition(), false, false);
		}
	}

	/** A fight, a blast: everybody on the sand within 24 blocks gets louder. */
	public static void noise(ServerLevel level, Vec3 at, double amount) {
		if (level.dimension() == SpaceDimensions.MARS && !EARS.isEmpty()) {
			for (ServerPlayer p : level.players()) {
				Ear e = EARS.get(p.getUUID());
				if (e != null && p.position().distanceToSqr(at) < 24 * 24) {
					hear(level, p, e, amount);
				}
			}
		}
	}

	/** Was anyone within {@code range} of here loud in the last second? */
	static boolean loud(ServerLevel level, Vec3 at, double range) {
		return level.players().stream().anyMatch(p -> p.position().distanceToSqr(at) < range * range && EARS.get(p.getUUID()) instanceof Ear e && e.loudUntil > level.getServer().getTickCount());
	}

	static boolean near(ServerLevel level, BlockPos at, double range) {
		return !worms(level, at, range).isEmpty();
	}

	public static List<SandwormEntity> worms(ServerLevel level, BlockPos at, double range) {
		return level.getEntitiesOfClass(SandwormEntity.class, new AABB(at).inflate(range), e -> !e.isRemoved());
	}

	/** It comes from 55 blocks off, under the sand. */
	public static SandwormEntity summon(ServerLevel level, BlockPos home, boolean called, boolean anywhere) {
		SandwormEntity w = MarsWorm.SANDWORM.create(level);
		if (w == null) {
			return null;
		}
		double a = level.random.nextDouble() * Math.PI * 2, x = home.getX() + Math.cos(a) * 55, z = home.getZ() + Math.sin(a) * 55;
		int top = Math.max(WormGround.top(level, x, z), home.getY() - 20);
		w.begin(new BlockPos(home.getX(), WormGround.top(level, home.getX(), home.getZ()), home.getZ()), new Vec3(x, top - 10, z), called, anywhere);
		level.addFreshEntity(w);
		return w;
	}

	/** v0.18.5: a hunt ended: everyone in it (its fighters and whoever was within 200 blocks) gets their own quiet spell. */
	public static void ended(ServerLevel level, java.util.Collection<UUID> who) {
		long until = level.getGameTime() + SandwormConfig.noise().cooldownTicks;
		QUIET.values().removeIf(t -> t <= level.getGameTime());
		who.forEach(id -> QUIET.merge(id, until, Math::max));
	}

	/** v0.18.5: the game time until which the Sandworm won't come for this player (0 = it may). */
	public static long quietUntil(UUID player) {
		return QUIET.getOrDefault(player, 0L);
	}

	/** Coming up, it swallows the Thumper that called it. */
	static void eat(ServerLevel level, Vec3 at) {
		for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(at).offset(-4, -3, -4), BlockPos.containing(at).offset(4, 3, 4))) {
			if (level.getBlockState(p).is(MarsWorm.THUMPER)) {
				level.destroyBlock(p, false);
			}
		}
	}
}
