package com.projecthero.mod.client.space;

import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.weather.MarsDustStorm;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * v0.17.7 space travel, phase 2, client side of the Mars weather: the dust storm (synced strength from {@link MarsDustStorm}: fog,
 * a dust veil over the sky, wind-blown dust and a howl) and the dust devils (client-only visuals: deterministic from the game time,
 * so every player sees the same ones). Also the cutout render layer of the Ares Crystal Cluster.
 */
public final class MarsWeatherClient {
	public static final int DEVIL_CELL = 96, DEVIL_SLOT = 1200;

	// the storm's dust colour (also the fog colour at full strength, times the daylight) and its fog distance come from MarsRegionClient
	private static float synced, shown;
	private static WindSound sound;

	private MarsWeatherClient() {
	}

	public static void initialize() {
		BlockRenderLayerMap.INSTANCE.putBlock(SpaceBlocks.ARES_CRYSTAL_CLUSTER, RenderType.cutout());
		ClientPlayNetworking.registerGlobalReceiver(MarsDustStorm.Payload.TYPE, (payload, ctx) -> synced = Mth.clamp(payload.intensity(), 0f, 1f));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> tick(mc));
	}

	/** The storm strength the client draws (0 off Mars). */
	public static float storm() {
		Minecraft mc = Minecraft.getInstance();
		return mc.level != null && mc.level.dimension() == SpaceDimensions.MARS ? shown : 0f;
	}

	/** The wind direction (radians, slowly veering) from the game time. */
	public static float windAngle(long gameTime) {
		return (float) (gameTime / 4800.0 * Math.PI * 2 * 0.25 + 0.6 * Math.sin(gameTime / 900.0));
	}

	private static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		LocalPlayer p = mc.player;
		if (level == null || p == null || level.dimension() != SpaceDimensions.MARS) {
			shown = 0;
			synced = level == null ? 0 : synced;
			return;
		}
		shown += Mth.clamp(synced - shown, -0.01f, 0.01f);
		if (mc.isPaused()) {
			return;
		}
		RandomSource r = level.random;
		long t = level.getGameTime();
		if (shown > 0.02f) {
			float a = windAngle(t);
			double wx = Math.cos(a), wz = Math.sin(a);
			int n = (int) (shown * 28);
			BlockParticleOption sand = new BlockParticleOption(ParticleTypes.BLOCK, MarsRegionClient.stormBlock().defaultBlockState());
			DustParticleOptions haze = new DustParticleOptions(new Vector3f(Math.min(1f, MarsRegionClient.dust(0) + 0.15f), MarsRegionClient.dust(1) + 0.12f,
					MarsRegionClient.dust(2) + 0.08f), 2.2f);
			for (int i = 0; i < n; i++) {
				double x = p.getX() + (r.nextDouble() - 0.5) * 24 - wx * 8, y = p.getY() + (r.nextDouble() - 0.3) * 8, z = p.getZ() + (r.nextDouble() - 0.5) * 24 - wz * 8;
				if (i % 3 == 0) {
					level.addParticle(haze, x, y, z, 0, 0, 0);
					if (i % 9 == 0) {
						MarsRegionClient.stormExtra(level, x, y, z, wx, wz);
					}
				} else {
					double s = 0.7 + r.nextDouble() * 0.6;
					level.addParticle(sand, x, y, z, wx * s, 0.08 + r.nextDouble() * 0.06, wz * s);
				}
			}
			if (sound == null || sound.isStopped()) {
				sound = new WindSound();
				mc.getSoundManager().play(sound);
			}
		}
		devils(level, p, t, r);
	}

	/** Dust devils: in each 96-block cell, a quarter of the 60-second slots have one drifting across the plains. */
	private static void devils(ClientLevel level, LocalPlayer p, long t, RandomSource r) {
		if (shown > 0.4f) {
			return;
		}
		long slot = Math.floorDiv(t, DEVIL_SLOT);
		float inSlot = (float) (t - slot * DEVIL_SLOT) / DEVIL_SLOT;
		int cx = Math.floorDiv((int) p.getX(), DEVIL_CELL), cz = Math.floorDiv((int) p.getZ(), DEVIL_CELL);
		for (int i = cx - 1; i <= cx + 1; i++) {
			for (int j = cz - 1; j <= cz + 1; j++) {
				if (h(i, j, slot, 1) > 0.25) {
					continue;
				}
				double ang = h(i, j, slot, 2) * Math.PI * 2;
				double x = (i + 0.2 + 0.6 * h(i, j, slot, 3)) * DEVIL_CELL + Math.cos(ang) * 50 * (inSlot - 0.5);
				double z = (j + 0.2 + 0.6 * h(i, j, slot, 4)) * DEVIL_CELL + Math.sin(ang) * 50 * (inSlot - 0.5);
				if (p.distanceToSqr(x, p.getY(), z) > 90 * 90) {
					continue;
				}
				BlockPos top = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, BlockPos.containing(x, 0, z));
				if (top.getY() <= level.getMinBuildHeight() || !level.getBlockState(top.below()).is(SpaceBlocks.MARTIAN_SAND) && !level.getBlockState(top.below()).is(SpaceBlocks.CRIMSON_SAND)) {
					continue; // only over the sand plains (and only where the chunk is loaded)
				}
				float life = Math.min(1f, Math.min(inSlot, 1 - inSlot) * 8f); // spins up and dies down
				double height = 10 + 8 * h(i, j, slot, 5);
				DustParticleOptions dust = new DustParticleOptions(new Vector3f(0.78f, 0.48f, 0.28f), 1.6f);
				int n = (int) (10 * life);
				for (int k = 0; k < n; k++) {
					double hh = r.nextDouble() * height * life;
					double rad = 0.5 + hh * 0.18;
					double a = t * 0.45 + hh * 0.7 + k * 2.1;
					level.addParticle(dust, x + Math.cos(a) * rad, top.getY() + hh, z + Math.sin(a) * rad, 0, 0.05, 0);
				}
				if (r.nextInt(2) == 0) {
					level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, SpaceBlocks.MARTIAN_SAND.defaultBlockState()),
							x + (r.nextDouble() - 0.5) * 2, top.getY() + 0.2, z + (r.nextDouble() - 0.5) * 2, (r.nextDouble() - 0.5) * 0.4, 0.3, (r.nextDouble() - 0.5) * 0.4);
				}
			}
		}
	}

	private static double h(long a, long b, long c, long salt) {
		long x = a * 0x9E3779B97F4A7C15L ^ b * 0xC2B2AE3D27D4EB4FL ^ c * 0x165667B19E3779F9L ^ salt * 0x27D4EB2F165667C5L;
		x = (x ^ (x >>> 31)) * 0x7FB5D329728EA185L;
		x = (x ^ (x >>> 27)) * 0x81DADEF4BC2DD44DL;
		x ^= x >>> 33;
		return (x >>> 11) * 0x1.0p-53;
	}

	/** The dust veil over the Mars sky (drawn last in its sky renderer). */
	public static void skyOverlay(Matrix4f view, float day) {
		float k = storm();
		if (k <= 0.01f) {
			return;
		}
		float b = 0.15f + 0.85f * day;
		float dr = MarsRegionClient.dust(0) * b, dg = MarsRegionClient.dust(1) * b, db = MarsRegionClient.dust(2) * b;
		SpaceSky.dome(view, dr, dg, db, Math.min(1f, k * 1.1f), dr, dg, db, Math.min(1f, k * 1.3f));
	}

	/** The fog colour during a storm, blended over {@code rgb} (in place). */
	public static void fogColour(float[] rgb, float brightness) {
		float k = storm();
		if (k <= 0) {
			return;
		}
		float b = 0.15f + 0.85f * brightness;
		rgb[0] = Mth.lerp(k, rgb[0], MarsRegionClient.dust(0) * b);
		rgb[1] = Mth.lerp(k, rgb[1], MarsRegionClient.dust(1) * b);
		rgb[2] = Mth.lerp(k, rgb[2], MarsRegionClient.dust(2) * b);
	}

	/** The howl: a looping wind (the elytra rush, slowed down) whose volume follows the storm. */
	static final class WindSound extends AbstractTickableSoundInstance {
		WindSound() {
			super(SoundEvents.ELYTRA_FLYING, SoundSource.WEATHER, SoundInstance.createUnseededRandom());
			this.looping = true;
			this.delay = 0;
			this.volume = 0.01f;
			this.pitch = 0.55f;
			this.relative = true;
		}

		@Override
		public void tick() {
			float k = storm();
			if (k <= 0.01f) {
				stop();
				return;
			}
			volume = 0.65f * k;
			pitch = 0.5f + 0.15f * k;
		}
	}
}
