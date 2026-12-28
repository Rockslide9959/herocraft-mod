package com.projecthero.mod.ironman.extremis;

import com.projecthero.mod.cinematic.CameraKey;
import com.projecthero.mod.cinematic.CinematicScript;
import com.projecthero.mod.cinematic.Cinematics;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 the injection: he drops to his knees, a brown crust grows over him from the ground up until it is a closed cocoon, it glows
 * through its cracks like a heartbeat, and he breaks out of it with orange veins. Ten seconds, untouchable, skippable. The look is the
 * client's ({@code ExtremisSceneFx}); the virus is his from the first moment, so nothing that ends the scene early can cost him the serum.
 */
public final class ExtremisScene {
	public static final int LENGTH = 200, KNEEL = 24, CRUST = 34, SHUT = 88, CRACK = 138, BURST = 156;

	public static final CinematicScript SCENE = CinematicScript.register(new CinematicScript("extremis_injection", LENGTH) {
		{
			keys(CameraKey.close(0, 20f), CameraKey.at(22, 3.4, 1.5, 28f, 1.1).shake(0.1f), CameraKey.at(60, 4.2, 1.7, 65f, 0.8),
					CameraKey.at(SHUT, 5.0, 1.4, 105f, 0.9), CameraKey.at(CRACK, 3.4, 1.0, 165f, 0.9).shake(0.12f),
					CameraKey.at(BURST - 1, 3.0, 0.9, 176f, 0.9).shake(0.5f), CameraKey.at(BURST, 5.2, 0.7, 12f, 1.2).cut().shake(0.7f),
					CameraKey.at(BURST + 12, 5.0, 0.7, 8f, 1.2).shake(0.1f), CameraKey.at(LENGTH, 3.0, 1.4, 0f, 1.4));
		}

		@Override
		public Vec3 body(float t, float extra) {
			return Vec3.ZERO;
		}

		@Override
		public boolean skippable() {
			return true;
		}
	});

	private ExtremisScene() {
	}

	static void initialize() {
		// the static field registers the scene
	}

	/** Injects him. False: he is in another scene. */
	public static boolean inject(ServerPlayer p) {
		if (!Cinematics.play(p, SCENE, p.position(), p.getYRot(), p.position(), 0f, null, new Cinematics.Director() {
			@Override
			public void tick(ServerPlayer q, int t) {
				ExtremisScene.tick(q, t);
			}

			@Override
			public void finish(ServerPlayer q) {
				q.setHealth(q.getMaxHealth());
				Extremis.say(q, "awake");
			}
		})) {
			return false;
		}
		Extremis.give(p);
		return true;
	}

	private static void sound(ServerPlayer p, SoundEvent s, float volume, float pitch) {
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, volume, pitch);
	}

	private static void tick(ServerPlayer p, int t) {
		ServerLevel level = p.serverLevel();
		if (t == 1) {
			sound(p, SoundEvents.BREWING_STAND_BREW, 0.9f, 1.5f);
			sound(p, SoundEvents.PLAYER_HURT, 0.8f, 0.8f);
		} else if (t == KNEEL) {
			sound(p, SoundEvents.PLAYER_BIG_FALL, 0.8f, 0.8f);
		} else if (t > CRUST && t < SHUT && t % 7 == 0) {
			sound(p, SoundEvents.DRIPSTONE_BLOCK_PLACE, 0.8f, 0.7f + (t - CRUST) * 0.006f);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BROWN_TERRACOTTA.defaultBlockState()), p.getX(), p.getY() + (t - CRUST) * 0.035, p.getZ(), 4, 0.5, 0.1, 0.5, 0);
		} else if (t >= SHUT && t < BURST && t % (t < CRACK ? 16 : 6) == 0) {
			sound(p, SoundEvents.WARDEN_HEARTBEAT, 1.2f, t < CRACK ? 0.8f : 1.2f);
		}
		if (t == CRACK || t == CRACK + 9) {
			sound(p, SoundEvents.TURTLE_EGG_CRACK, 1.2f, 0.6f);
		} else if (t == BURST) {
			sound(p, SoundEvents.DECORATED_POT_SHATTER, 1.5f, 0.6f);
			sound(p, SoundEvents.FIRECHARGE_USE, 1.0f, 0.7f);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BROWN_TERRACOTTA.defaultBlockState()), p.getX(), p.getY() + 0.9, p.getZ(), 40, 0.5, 0.6, 0.5, 0.2);
		}
	}
}
