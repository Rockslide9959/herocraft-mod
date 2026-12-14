package com.projecthero.mod.dinocharge.zord;

import org.joml.Vector3f;

import com.projecthero.mod.dinocharge.Energem;
import com.projecthero.mod.network.TitanShakePayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: the Zords' and the Megazord's effects -- Energem-coloured dust, ground dust, shockwave rings and screen shake. Particles
 * only: nothing here (or anywhere in the Zords) changes a block.
 */
public final class ZordFx {
	private ZordFx() {
	}

	public static DustParticleOptions dust(Energem e, float size) {
		int c = e.glow();
		return new DustParticleOptions(new Vector3f(((c >> 16) & 0xFF) / 255f, ((c >> 8) & 0xFF) / 255f, (c & 0xFF) / 255f), size);
	}

	/** Screen shake for every player within {@code radius} (falls off with distance). */
	public static void shake(Entity at, float intensity, int ticks, double radius) {
		if (!(at.level() instanceof ServerLevel sl)) {
			return;
		}
		for (ServerPlayer p : sl.players()) {
			double d = p.distanceTo(at);
			if (d <= radius) {
				float f = (float) (intensity * (1.0 - d / (radius * 1.25)));
				if (f > 0.05f) {
					ServerPlayNetworking.send(p, new TitanShakePayload(f, ticks));
				}
			}
		}
	}

	/** Ground dust (the block under it) thrown out in a ring. */
	public static void groundBurst(Entity e, double radius, int count) {
		groundBurst((ServerLevel) e.level(), e.position(), radius, count);
	}

	public static void groundBurst(ServerLevel sl, Vec3 c, double radius, int count) {
		BlockState below = sl.getBlockState(BlockPos.containing(c.x, c.y - 0.5, c.z));
		if (below.isAir()) {
			below = sl.getBlockState(BlockPos.containing(c.x, c.y - 1.5, c.z));
		}
		for (int i = 0; i < count; i++) {
			double a = sl.random.nextDouble() * Math.PI * 2;
			double r = sl.random.nextDouble() * radius;
			double x = c.x + Math.cos(a) * r, z = c.z + Math.sin(a) * r;
			if (!below.isAir()) {
				sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), x, c.y + 0.2, z, 2, 0.1, 0.1, 0.1, 0.3);
			}
			sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, c.y + 0.3, z, 0, Math.cos(a) * 0.05, 0.03, Math.sin(a) * 0.05, 1.0);
		}
	}

	/** A shockwave ring of the Energem's colour (and ground dust along it). */
	public static void ring(Entity e, Vec3 c, double r, Energem energem) {
		ServerLevel sl = (ServerLevel) e.level();
		int n = (int) Math.max(16, r * 9);
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n;
			double x = c.x + Math.cos(a) * r, z = c.z + Math.sin(a) * r;
			sl.sendParticles(dust(energem, 2.0f), x, c.y + 0.25, z, 1, 0.05, 0.1, 0.05, 0.0);
			if (i % 3 == 0) {
				sl.sendParticles(ParticleTypes.CLOUD, x, c.y + 0.2, z, 0, Math.cos(a) * 0.2, 0.02, Math.sin(a) * 0.2, 1.0);
			}
		}
		groundBurst(sl, c, r * 0.8, (int) (r * 4));
	}

	/** Expanding rings over a few calls: {@code step} of {@code steps}. */
	public static void wave(Entity e, Vec3 c, double maxR, int step, int steps, Energem energem) {
		ring(e, c, Math.max(1.0, maxR * (step + 1) / steps), energem);
	}

	/** A burst of the Energem's colour on its body. */
	public static void burst(ZordEntity z, int count) {
		ServerLevel sl = (ServerLevel) z.level();
		sl.sendParticles(dust(z.energem(), 2.2f), z.getX(), z.getY() + z.getBbHeight() * 0.5, z.getZ(), count, z.getBbWidth() * 0.4,
				z.getBbHeight() * 0.35, z.getBbWidth() * 0.4, 0.0);
		sl.sendParticles(ParticleTypes.END_ROD, z.getX(), z.getY() + z.getBbHeight() * 0.5, z.getZ(), count / 3, z.getBbWidth() * 0.3,
				z.getBbHeight() * 0.3, z.getBbWidth() * 0.3, 0.08);
	}

	public static void burstAt(ServerLevel sl, Vec3 c, Energem e, int count, double spread) {
		sl.sendParticles(dust(e, 2.2f), c.x, c.y, c.z, count, spread, spread, spread, 0.0);
		sl.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, Math.max(1, count / 4), spread * 0.6, spread * 0.6, spread * 0.6, 0.12);
	}

	/** Dissolving into light (dismiss). */
	public static void dissolve(ZordEntity z, int count) {
		ServerLevel sl = (ServerLevel) z.level();
		sl.sendParticles(dust(z.energem(), 1.6f), z.getX(), z.getY() + z.getBbHeight() * 0.5, z.getZ(), count, z.getBbWidth() * 0.45,
				z.getBbHeight() * 0.45, z.getBbWidth() * 0.45, 0.0);
		sl.sendParticles(ParticleTypes.END_ROD, z.getX(), z.getY() + z.getBbHeight() * 0.6, z.getZ(), count / 4, z.getBbWidth() * 0.4,
				z.getBbHeight() * 0.3, z.getBbWidth() * 0.4, 0.05);
	}

	/** A streak behind it (charges, merges). */
	public static void trail(ZordEntity z, int count) {
		ServerLevel sl = (ServerLevel) z.level();
		Vec3 back = z.position().subtract(z.forward().scale(z.getBbWidth() * 0.5)).add(0, z.getBbHeight() * 0.45, 0);
		sl.sendParticles(dust(z.energem(), 2.4f), back.x, back.y, back.z, count, z.getBbWidth() * 0.3, z.getBbHeight() * 0.25,
				z.getBbWidth() * 0.3, 0.0);
	}

	/** A line of the Energem's colour. */
	public static void line(ServerLevel sl, Vec3 a, Vec3 b, Energem e, float size, double perBlock) {
		com.projecthero.mod.hero.power.AbilityHelpers.line(sl, a, b, dust(e, size), perBlock);
	}

	/** Client: the Para's jet glow under the wings. */
	public static void clientThruster(ZordEntity z) {
		Vec3 l = z.local(1.4, 2.6, -0.6), r = z.local(-1.4, 2.6, -0.6);
		DustParticleOptions d = dust(z.energem(), 1.4f);
		z.level().addParticle(d, l.x, l.y, l.z, 0, -0.05, 0);
		z.level().addParticle(d, r.x, r.y, r.z, 0, -0.05, 0);
		z.level().addParticle(ParticleTypes.END_ROD, l.x, l.y, l.z, 0, -0.1, 0);
	}
}
