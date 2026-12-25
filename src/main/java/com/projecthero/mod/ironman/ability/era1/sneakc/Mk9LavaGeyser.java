package com.projecthero.mod.ironman.ability.era1.sneakc;

import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves;
import com.projecthero.mod.network.EraTwoSneakCPayload;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user) Mk IX Inferno, Sneak + tap C: <b>Lava Geyser</b>. A fist into the floor, and the ground under what you aim at cracks,
 * glows and erupts: everything on it is burnt and thrown up. The crack keeps up with a walking target only at first, so it can be
 * stepped out of. It builds Heat, hits x1.5 while White-Hot and cannot be used overheated, like every fire move. Lava and fire are only
 * drawn; no block is placed.
 */
public final class Mk9LavaGeyser {
	public static final String ID = "e2mk9_lava_geyser";
	public static final float DAMAGE = 25f;
	public static final double RANGE = 24.0;
	public static final double RADIUS = 2.8;
	public static final double HEIGHT = 7.0;
	public static final double LAUNCH = 1.1;
	/** The most a boss is lifted. */
	public static final double BOSS_LAUNCH = 0.25;
	public static final int BURN_TICKS = 5 * 20;
	/** The crack follows its target this long ... */
	public static final int FOLLOW_TICKS = 8;
	/** ... and erupts here. */
	public static final int ERUPT_TICK = 18;
	public static final float HEAT = 10f;
	public static final int COOLDOWN_TICKS = 9 * 20;
	public static final float ENERGY = 22f;
	public static final int POSE_TICKS = 28;

	private Mk9LavaGeyser() {
	}

	public static void registerSneakC() {
		IronManSneakC.register(EraTwoMk9Moves.SUIT, IronManSneakC.tap(ID, COOLDOWN_TICKS, DAMAGE, Items.LAVA_BUCKET, ENERGY), (p, pressed) -> {
			if (pressed && crack(p)) {
				IronManSneakC.wentOff(p, EraTwoMk9Moves.SUIT);
			}
		});
	}

	/** The ground (or the top of a liquid) within 12 blocks under {@code at}, or null. */
	private static Vec3 ground(ServerPlayer p, Vec3 at) {
		BlockHitResult hit = p.level().clip(new ClipContext(at.add(0, 0.5, 0), at.subtract(0, 12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
		return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
	}

	/** False (and nothing spent) while overheated or with no ground under the aim. */
	static boolean crack(ServerPlayer p) {
		if (EraTwoMk9Moves.overheated(p)) {
			EraTwoMk9Moves.refuseOverheated(p);
			return false;
		}
		LivingEntity target = EraOneMk34Access.target(p, RANGE);
		Vec3 g = ground(p, target != null ? target.position() : EraOneMk34Access.aimPoint(p, RANGE));
		if (g == null) {
			EraTwoSneakC.say(p, "no_ground_there");
			return false;
		}
		IronManAbilityFx.play(p, EraTwoSneakC.POSE_GEYSER, POSE_TICKS);
		EraTwoSneakC.fx(p, EraTwoSneakCPayload.CRACK, g, Vec3.ZERO, ERUPT_TICK);
		EraOneMk34Access.sound(p, IronManSounds.PUNCH, 0.9f, 0.6f);
		EraOneMk34Access.soundAt(p.serverLevel(), g, SoundEvents.DEEPSLATE_BREAK, 1.3f, 0.5f);
		EraTwoMk9Moves.addHeat(p, HEAT);
		EraTwoSneakC.start(p, new Geyser(p, g, target));
		return true;
	}

	private static final class Geyser extends EraTwoSneakC.Run {
		private Vec3 at;
		private final int target;

		Geyser(ServerPlayer p, Vec3 at, LivingEntity target) {
			super(p, EraTwoMk9Moves.SUIT);
			this.at = at;
			this.target = target == null ? -1 : target.getId();
		}

		@Override
		boolean tick(ServerPlayer p, ServerLevel level) {
			if (age <= FOLLOW_TICKS && target >= 0 && level.getEntity(target) instanceof LivingEntity e && e.isAlive()) {
				Vec3 g = ground(p, e.position());
				if (g != null && g.distanceToSqr(at) > 0.01) {
					at = g;
					EraTwoSneakC.fx(p, EraTwoSneakCPayload.CRACK_MOVE, at, Vec3.ZERO, 0);
				}
			}
			if (age < ERUPT_TICK) {
				if (age % 4 == 0) {
					level.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.1, at.z, 1 + age / 5, RADIUS * 0.35, 0.05, RADIUS * 0.35, 0);
					level.sendParticles(ParticleTypes.SMOKE, at.x, at.y + 0.1, at.z, 5, RADIUS * 0.4, 0.05, RADIUS * 0.4, 0.02);
					EraOneMk34Access.soundAt(level, at, SoundEvents.LAVA_POP, 1.2f, 0.5f + age * 0.03f);
				}
				return true;
			}
			erupt(p, level);
			return false;
		}

		private void erupt(ServerPlayer p, ServerLevel level) {
			float damage = DAMAGE * EraTwoMk9Moves.fireMultiplier(p);
			for (LivingEntity e : EraOneMk34Access.around(p, at.add(0, HEIGHT * 0.5, 0), HEIGHT * 0.5 + RADIUS)) {
				if (e.position().subtract(at).horizontalDistance() > RADIUS + e.getBbWidth() * 0.5 || e.getY() > at.y + HEIGHT || e.getY() + e.getBbHeight() < at.y - 0.5) {
					continue;
				}
				if (EraOneMk34Access.burn(p, e, damage, BURN_TICKS)) {
					EraOneMk34Access.shove(e, at, 0.2, EraOneMk5Moves.boss(e) ? BOSS_LAUNCH : LAUNCH);
				}
			}
			EraTwoMk9Moves.scorch(p, at);
			EraTwoSneakC.fx(p, EraTwoSneakCPayload.ERUPT, at, Vec3.ZERO, 0);
			level.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.5, at.z, 30, RADIUS * 0.3, 0.4, RADIUS * 0.3, 0);
			level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 2.5, at.z, 60, 0.5, 1.8, 0.5, 0.08);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 4, at.z, 20, 0.7, 1.6, 0.7, 0.03);
			EraOneMk34Access.soundAt(level, at, SoundEvents.GENERIC_EXPLODE.value(), 1.1f, 0.6f);
			EraOneMk34Access.soundAt(level, at, SoundEvents.BUCKET_EMPTY_LAVA, 1.5f, 0.6f);
			EraOneMk34Access.soundAt(level, at, SoundEvents.FIRECHARGE_USE, 1.2f, 0.5f);
		}
	}
}
