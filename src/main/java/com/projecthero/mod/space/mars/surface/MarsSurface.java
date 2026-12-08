package com.projecthero.mod.space.mars.surface;

import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.mars.api.MarsFreedom;
import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * v0.18.2 Mars: the surface's regions, ores and clues. Where things are: {@link MarsMap}. The ground: {@link MarsGround}. Small builds:
 * {@link MarsFinds}. This class answers questions about them in a running world and beats the drums under the plateaus at night.
 */
public final class MarsSurface {
	/** How far out from a city's middle its drums are heard, on the surface at night. */
	public static final int DRUM_RANGE = 560;
	/** The drums play this long, then rest, in ticks. */
	private static final int DRUM_CYCLE = 1400, DRUM_PLAY = 480;
	/** One bar: the ticks with a beat (2 = a loud one). */
	private static final int[] BAR = { 2, 0, 0, 1, 0, 1, 0, 0, 2, 0, 1, 0, 1, 0, 0, 0 };
	private static final int BEAT = 5;

	private MarsSurface() {
	}

	public static void initialize() {
		ServerLifecycleEvents.SERVER_STARTING.register(MarsOldGround::load);
		ServerTickEvents.END_WORLD_TICK.register(level -> {
			if (level.dimension() == SpaceDimensions.MARS && level.getGameTime() % BEAT == 0) {
				drums(level);
			}
		});
	}

	/** Called by {@code ServerStateReset} when the server stops. */
	public static void clearSessionState() {
		MarsOldGround.clear();
	}

	/** Open Crimson Dunes with at least 16 blocks of sand underfoot at (x, z). Maths only, no blocks read. */
	public static boolean deepDunes(ServerLevel level, int x, int z) {
		MarsMap map = MarsMap.of(level);
		if (map == null || map.layout(MarsMap.cell(x)).dunes().distance(x, z) > 900) {
			return false;
		}
		PlanetTerrain.Column c = map.column(x, z);
		return c.duneSea > 0.97 && c.top() - MarsGround.DUNE_FLOOR >= 16;
	}

	/** The middle of the nearest dune sea, on the ground, or null off Mars. */
	public static BlockPos duneSpot(ServerLevel level, BlockPos from) {
		MarsMap map = MarsMap.of(level);
		if (map == null) {
			return null;
		}
		MarsMap.Spot best = null;
		for (long k = MarsMap.cell(from.getX()) - 1; k <= MarsMap.cell(from.getX()) + 1; k++) {
			MarsMap.Spot s = map.layout(k).dunes();
			if (best == null || s.distance(from.getX(), from.getZ()) < best.distance(from.getX(), from.getZ())) {
				best = s;
			}
		}
		return new BlockPos(best.x(), map.column(best.x(), best.z()).top() + 1, best.z());
	}

	/** At night, drums come up out of the ground round a plateau. Champions hear them too, only softer. */
	private static void drums(ServerLevel level) {
		long t = Math.floorMod(level.getGameTime(), (long) DRUM_CYCLE);
		if (t >= DRUM_PLAY || level.players().isEmpty() || !night(level)) {
			return;
		}
		int beat = BAR[(int) (t / BEAT) % BAR.length];
		if (beat == 0) {
			return;
		}
		float swell = (float) Math.sin(Math.PI * t / DRUM_PLAY);
		MarsMap map = MarsMap.of(level);
		for (ServerPlayer p : level.players()) {
			MarsMap.Spot c = map == null ? null : map.nearestCity(p.getX(), p.getZ());
			double d = c == null ? 1e9 : c.distance(p.getX(), p.getZ());
			if (d > DRUM_RANGE || p.getY() < 60 || p.getY() > 170) {
				continue;
			}
			float v = swell * (float) (1 - 0.8 * d / DRUM_RANGE) * (MarsFreedom.isFree(p) ? 0.5f : 1f);
			play(p, SoundEvents.NOTE_BLOCK_BASEDRUM, v * (beat == 2 ? 0.8f : 0.5f), beat == 2 ? 0.5f : 0.62f);
			if (beat == 2) {
				play(p, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.WARDEN_HEARTBEAT), v * 0.6f, 0.6f);
			}
		}
	}

	private static void play(ServerPlayer p, Holder<SoundEvent> sound, float volume, float pitch) {
		p.connection.send(new ClientboundSoundPacket(sound, SoundSource.AMBIENT, p.getX(), p.getY() - 8, p.getZ(), volume * 1.6f, pitch, p.getRandom().nextLong()));
	}

	/** Whether the sun is down on Mars. */
	public static boolean night(ServerLevel level) {
		float a = level.getTimeOfDay(1f);
		return a > 0.27f && a < 0.73f;
	}

	/** Sand that the dunes are made of. */
	public static boolean duneSand(net.minecraft.world.level.block.state.BlockState s) {
		return s.is(SpaceBlocks.CRIMSON_SAND);
	}
}
