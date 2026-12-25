package com.projecthero.mod.ironman.ability.era1.sneakc;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves;
import com.projecthero.mod.network.EraTwoSneakCPayload;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user) Mk VII Silver Centurion, Sneak + tap C: <b>Magnetic Crush</b>. The hand goes up, everything in front is dragged off
 * its feet into one clump, the fist closes and they are smashed together and dropped. A boss is only slowed and takes the crush where
 * it stands.
 */
public final class Mk7MagneticCrush {
	public static final String SUIT = "mark_6";
	public static final String ID = "e2mk7_magnetic_crush";
	public static final float DAMAGE = 28f;
	public static final double RANGE = 12.0;
	public static final double HALF_ANGLE = 42.0;
	public static final int MAX_TARGETS = 8;
	/** The clump hangs this far in front (nearer when a wall is in the way). */
	public static final double CLUMP_DISTANCE = 5.0;
	public static final double PULL_SPEED = 0.9;
	/** The pull; then the fist closes. */
	public static final int PULL_TICKS = 18;
	/** Someone who got this far from the clump by then is not crushed (a boss always is, inside the reach). */
	public static final double CRUSH_RADIUS = 4.0;
	/** Slowness on a boss: III. */
	public static final int BOSS_SLOW = 2;
	public static final int BOSS_SLOW_TICKS = 3 * 20;
	public static final int COOLDOWN_TICKS = 10 * 20;
	public static final float ENERGY = 26f;
	public static final int POSE_TICKS = 30;

	private Mk7MagneticCrush() {
	}

	public static void registerSneakC() {
		IronManSneakC.register(SUIT, IronManSneakC.tap(ID, COOLDOWN_TICKS, DAMAGE, Items.LODESTONE, ENERGY), (p, pressed) -> {
			if (pressed && grab(p)) {
				IronManSneakC.wentOff(p, SUIT);
			}
		});
	}

	/** False (and nothing spent) with nobody in front. */
	static boolean grab(ServerPlayer p) {
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		List<LivingEntity> caught = new ArrayList<>();
		for (LivingEntity e : EraOneMk34Access.cone(p, eye, look, RANGE, HALF_ANGLE)) {
			if (caught.size() < MAX_TARGETS && p.hasLineOfSight(e)) {
				caught.add(e);
			}
		}
		if (caught.isEmpty()) {
			EraTwoSneakC.say(p, "nothing_to_pull");
			EraOneMk34Access.sound(p, SoundEvents.LODESTONE_COMPASS_LOCK, 0.7f, 0.6f);
			return false;
		}
		double d = Math.max(1.5, Math.min(CLUMP_DISTANCE, EraOneMk34Access.wallDistance(p, eye, look, CLUMP_DISTANCE + 1) - 1));
		Vec3 clump = eye.add(look.scale(d));
		Vec3 floor = EraOneMk34Access.groundAt(p, clump);
		if (clump.y < floor.y + 1.4) {
			clump = new Vec3(clump.x, floor.y + 1.4, clump.z);
		}
		IronManAbilityFx.play(p, EraTwoSneakC.POSE_MAGNET, POSE_TICKS);
		EraTwoSneakC.fx(p, EraTwoSneakCPayload.MAGNET, clump, Vec3.ZERO, PULL_TICKS);
		IronManSounds.move(p, IronManSounds.SURGE, 0.9f, 0.7f);
		EraOneMk34Access.sound(p, SoundEvents.LODESTONE_COMPASS_LOCK, 1.0f, 0.5f);
		EraTwoSneakC.start(p, new Crush(p, clump, caught.stream().map(LivingEntity::getId).toList()));
		return true;
	}

	private static final class Crush extends EraTwoSneakC.Run {
		private final Vec3 clump;
		private final List<Integer> caught;

		Crush(ServerPlayer p, Vec3 clump, List<Integer> caught) {
			super(p, SUIT);
			this.clump = clump;
			this.caught = caught;
		}

		@Override
		boolean tick(ServerPlayer p, ServerLevel level) {
			boolean crush = age >= PULL_TICKS;
			for (int id : caught) {
				if (!(level.getEntity(id) instanceof LivingEntity e) || !com.projecthero.mod.combat.HeroTargets.canHarm(p, e)) {
					continue;
				}
				boolean boss = EraOneMk5Moves.boss(e);
				if (!crush) {
					if (boss) {
						if (age % 5 == 1) {
							e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, BOSS_SLOW_TICKS, BOSS_SLOW, false, false, true), p);
						}
					} else {
						EraOneMk34Access.pull(e, clump.subtract(0, e.getBbHeight() * 0.5, 0), PULL_SPEED);
						e.resetFallDistance();
					}
					continue;
				}
				Vec3 at = EraOneMk34Access.centre(e);
				if (at.distanceTo(clump) > (boss ? RANGE + 4 : CRUSH_RADIUS + e.getBbWidth() * 0.5)) {
					continue;
				}
				EraOneMk34Access.hit(p, e, DAMAGE);
				level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 12, 0.3, 0.4, 0.3, 0.3);
				if (!boss) {
					e.setDeltaMovement(0, -0.9, 0);
					e.hurtMarked = true;
				}
			}
			if (!crush) {
				if (age % 6 == 3) {
					EraOneMk34Access.soundAt(level, clump, SoundEvents.CHAIN_STEP, 0.9f, 0.5f + age * 0.03f);
				}
				return true;
			}
			EraTwoSneakC.fx(p, EraTwoSneakCPayload.CRUSH, clump, Vec3.ZERO, 0);
			EraOneMk34Access.soundAt(level, clump, SoundEvents.ANVIL_LAND, 1.0f, 0.55f);
			EraOneMk34Access.soundAt(level, clump, IronManSounds.CLAP_CLANG, 1.1f, 0.7f);
			EraOneMk34Access.soundAt(level, clump, SoundEvents.IRON_GOLEM_DAMAGE, 1.0f, 0.6f);
			return false;
		}
	}
}
