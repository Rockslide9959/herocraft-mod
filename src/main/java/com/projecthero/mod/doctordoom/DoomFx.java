package com.projecthero.mod.doctordoom;

import org.joml.Vector3f;

import com.projecthero.mod.frostgiant.FrostFx;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** v0.18.7: Doctor Doom's particles, markers and shakes (forced, long range). */
public final class DoomFx {
	/** Doom's sorcery and tech glow: emerald. */
	public static final DustParticleOptions GREEN = new DustParticleOptions(new Vector3f(0.25f, 1.0f, 0.45f), 1.4f);
	public static final DustParticleOptions GREEN_BIG = new DustParticleOptions(new Vector3f(0.2f, 0.95f, 0.4f), 2.4f);
	/** Telegraph markers (where something will land). */
	public static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1.0f, 0.12f, 0.08f), 1.5f);
	public static final DustParticleOptions RED_BIG = new DustParticleOptions(new Vector3f(1.0f, 0.1f, 0.05f), 2.4f);
	/** Safe zones (the Kneel ultimate). */
	public static final DustParticleOptions SAFE = new DustParticleOptions(new Vector3f(0.4f, 1.0f, 0.6f), 2.0f);
	/** The multiverse: rift static, variants, the null zones. */
	public static final DustParticleOptions RIFT = new DustParticleOptions(new Vector3f(0.7f, 0.25f, 1.0f), 1.6f);
	public static final DustParticleOptions RIFT_BIG = new DustParticleOptions(new Vector3f(0.65f, 0.2f, 1.0f), 2.6f);
	public static final DustParticleOptions STEEL = new DustParticleOptions(new Vector3f(0.6f, 0.62f, 0.68f), 1.4f);
	public static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1.0f, 0.82f, 0.25f), 1.6f);
	public static final DustParticleOptions GOLD_BIG = new DustParticleOptions(new Vector3f(1.0f, 0.86f, 0.35f), 2.8f);
	/** v0.18.8: a Bruiser's dash line. */
	public static final DustParticleOptions ORANGE = new DustParticleOptions(new Vector3f(1.0f, 0.55f, 0.1f), 1.5f);
	/** v0.18.8: null zones in the Throne World. */
	public static final DustParticleOptions GREY = new DustParticleOptions(new Vector3f(0.6f, 0.6f, 0.62f), 2.0f);
	public static final DustParticleOptions CRIMSON = new DustParticleOptions(new Vector3f(0.85f, 0.05f, 0.15f), 1.6f);

	private DoomFx() {
	}

	public static void forced(ServerLevel level, ParticleOptions p, double x, double y, double z, int count, double dx, double dy, double dz,
			double speed) {
		FrostFx.forced(level, p, x, y, z, count, dx, dy, dz, speed);
	}

	public static void forced(ServerLevel level, ParticleOptions p, Vec3 at, int count, double spread, double speed) {
		FrostFx.forced(level, p, at.x, at.y, at.z, count, spread, spread, spread, speed);
	}

	public static void ring(ServerLevel level, ParticleOptions p, Vec3 centre, double radius, int points) {
		FrostFx.ring(level, p, centre, radius, points, true);
	}

	public static void line(ServerLevel level, ParticleOptions p, Vec3 a, Vec3 b, double step) {
		FrostFx.line(level, p, a, b, step, true);
	}

	public static void shake(ServerLevel level, Vec3 at, float intensity, int ticks, double radius) {
		FrostFx.shake(level, at, intensity, ticks, radius);
	}

	public static void sound(ServerLevel level, Vec3 at, SoundEvent s, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, s, SoundSource.HOSTILE, volume, pitch);
	}

	/** A burst of green smoke and sparks: a teleport, a clone popping. */
	public static void poof(ServerLevel level, Vec3 at) {
		forced(level, GREEN_BIG, at.x, at.y + 1, at.z, 30, 0.4, 0.8, 0.4, 0.05);
		forced(level, ParticleTypes.LARGE_SMOKE, at.x, at.y + 1, at.z, 14, 0.3, 0.6, 0.3, 0.02);
		forced(level, ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1, at.z, 12, 0.3, 0.6, 0.3, 0.1);
	}

	/** A rune circle on the ground (sorcery telegraphs). */
	public static void runes(ServerLevel level, Vec3 centre, double radius, long t) {
		ring(level, GREEN, centre.add(0, 0.1, 0), radius, Math.max(12, (int) (radius * 10)));
		for (int i = 0; i < 4; i++) {
			double a = t * 0.08 + i * Math.PI / 2;
			Vec3 p = centre.add(Math.cos(a) * radius * 0.6, 0.15, Math.sin(a) * radius * 0.6);
			forced(level, ParticleTypes.ENCHANT, p.x, p.y, p.z, 3, 0.1, 0.05, 0.1, 0.4);
		}
	}

	/** v0.18.8: a vertical column of particles from {@code base} up {@code height} blocks (a pillar of light, a beacon). */
	public static void column(ServerLevel level, ParticleOptions p, Vec3 base, double height, double step) {
		for (double y = 0; y <= height; y += step) {
			forced(level, p, base.x, base.y + y, base.z, 1, 0.05, 0.05, 0.05, 0.0);
		}
	}

	/** v0.18.8: a filled band between two radii on the ground (a telegraph): rings at both edges plus a scatter between. */
	public static void band(ServerLevel level, ParticleOptions p, Vec3 centre, double inner, double outer, int points) {
		if (inner > 0.3) {
			ring(level, p, centre, inner, Math.max(8, (int) (points * inner / Math.max(1, outer))));
		}
		ring(level, p, centre, outer, points);
		for (int i = 0; i < points / 3; i++) {
			double a = level.random.nextDouble() * Math.PI * 2, r = inner + level.random.nextDouble() * (outer - inner);
			forced(level, p, centre.x + Math.cos(a) * r, centre.y, centre.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
		}
	}

	/** An explosion that never breaks a block. */
	public static void blast(ServerLevel level, Vec3 at, double size) {
		forced(level, ParticleTypes.EXPLOSION, at.x, at.y + 0.3, at.z, (int) Math.max(1, size * 2), size * 0.4, 0.2, size * 0.4, 0);
		forced(level, ParticleTypes.FLAME, at.x, at.y + 0.3, at.z, (int) (size * 8), size * 0.4, 0.2, size * 0.4, 0.06);
		forced(level, ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.3, at.z, (int) (size * 5), size * 0.4, 0.2, size * 0.4, 0.02);
	}
}
