package com.projecthero.mod.dampener;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.11: where powers are off. Nothing is searched for: a running machine says so itself every tick ({@link #beat}), and one that stops
 * saying it (switched off, broken, out of fuel, its chunk unloaded, the server stopped) is gone. A place counts as covered when any one field
 * reaches it, so overlapping machines need no rule of their own.
 */
public final class DampenerFields {
	/** Server ticks a field outlives its machine's last word (block entities sit ticks out in slowed time). */
	private static final int LINGER = 30;

	private static final class Field {
		final double x, y, z;
		int radius, seen;

		Field(BlockPos p) {
			x = p.getX() + 0.5;
			y = p.getY() + 0.5;
			z = p.getZ() + 0.5;
		}

		boolean covers(double px, double py, double pz) {
			return Math.abs(px - x) <= radius && Math.abs(py - y) <= radius && Math.abs(pz - z) <= radius;
		}

		AABB box() {
			return new AABB(x - radius, y - radius, z - radius, x + radius, y + radius, z + radius);
		}
	}

	private static final Map<ResourceKey<Level>, Map<BlockPos, Field>> FIELDS = new HashMap<>();

	private DampenerFields() {
	}

	/** The machine at {@code pos} is running. Server, every tick. */
	public static void beat(ServerLevel level, BlockPos pos, int radius) {
		Field f = FIELDS.computeIfAbsent(level.dimension(), k -> new HashMap<>()).computeIfAbsent(pos.immutable(), Field::new);
		f.radius = radius;
		f.seen = level.getServer().getTickCount();
	}

	/** The machine at {@code pos} stopped. */
	public static void gone(Level level, BlockPos pos) {
		Map<BlockPos, Field> here = FIELDS.get(level.dimension());
		if (here != null && !level.isClientSide()) {
			here.remove(pos);
		}
	}

	/** Server: is this spot inside a running dampener's reach? */
	public static boolean covers(Level level, double x, double y, double z) {
		if (FIELDS.isEmpty() || level.isClientSide()) {
			return false;
		}
		Map<BlockPos, Field> here = FIELDS.get(level.dimension());
		if (here == null) {
			return false;
		}
		for (Field f : here.values()) {
			if (f.covers(x, y, z)) {
				return true;
			}
		}
		return false;
	}

	public static boolean covers(Entity e) {
		return e != null && covers(e.level(), e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ());
	}

	static void tick(MinecraftServer server) {
		if (FIELDS.isEmpty()) {
			return;
		}
		int now = server.getTickCount();
		FIELDS.values().forEach(m -> m.values().removeIf(f -> now - f.seen > LINGER || f.seen > now));
		FIELDS.values().removeIf(Map::isEmpty);
		if (now % 2 != 0) {
			return;
		}
		for (Map.Entry<ResourceKey<Level>, Map<BlockPos, Field>> e : FIELDS.entrySet()) {
			ServerLevel level = server.getLevel(e.getKey());
			if (level == null) {
				continue;
			}
			for (Field f : List.copyOf(e.getValue().values())) {
				for (Projectile shot : level.getEntitiesOfClass(Projectile.class, f.box(), DampenerFields::fizzles)) {
					fizzle(level, shot);
				}
				if (now % 20 == 0) {
					for (Mob m : level.getEntitiesOfClass(Mob.class, f.box(), DampenedTech::smallVillain)) {
						com.projecthero.mod.hero.PowerSuppression.suppress(m, 30); // holds its special moves (ErasureMobs)
					}
				}
			}
		}
	}

	/** A hero's shot made of nothing but power. Arrows, thrown weapons and machines' shots fly on. */
	private static boolean fizzles(Projectile p) {
		return p.isAlive() && p.getOwner() instanceof Player && DampenedTech.powerThing(p);
	}

	private static void fizzle(ServerLevel level, Projectile p) {
		level.sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY(0.5), p.getZ(), 6, 0.1, 0.1, 0.1, 0.02);
		level.sendParticles(ParticleTypes.WITCH, p.getX(), p.getY(0.5), p.getZ(), 5, 0.15, 0.15, 0.15, 0);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.3f, 1.7f);
		p.discard();
	}

	public static void clearSessionState() {
		FIELDS.clear();
	}
}
