package com.projecthero.mod.ironman.ability.era1;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.entity.EraFourWorld;
import com.projecthero.mod.ironman.nanite.NaniteForm;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "they need more attacking moves and also more weapons in the weapon wheel"): what the Mk XVI got on top of its kit. Hold G
 * Vibro Rush; in the wheel the Satellite Strike and the Deflector Dish. Plates and light, no nanites, paid with energy.
 */
public final class ExtremisPlateArsenal {
	static final String SUIT = EraFourExtremis.SUIT;
	public static final String RUSH_ID = "e4mk16_vibro_rush";
	static final int LIGHT = 0xFFB050;

	public static final int RUSH_CUTS = 8, RUSH_EVERY = 3, RUSH_COOLDOWN_TICKS = 160;
	public static final float RUSH_DAMAGE = 6f, RUSH_LAST = 18f, RUSH_ENERGY = 26f;
	public static final double RUSH_REACH = 4.8, RUSH_HALF_ANGLE = 50.0;

	public static final double SAT_RANGE = 64.0, SAT_RADIUS = 4.0;
	public static final float SAT_DAMAGE = 55f, SAT_ENERGY = 60f;
	public static final int SAT_WAIT = 30, SAT_COOLDOWN_TICKS = 560;

	/** Held, {@link #DISH_MOST_TICKS} at most. A single blow of more than {@link #DISH_BREAKS} is stopped, but knocks it away. */
	public static final int DISH_MOST_TICKS = 80, DISH_COOLDOWN_TICKS = 180, DISH_EVERY = 4;
	public static final float DISH_ENERGY_PER_SECOND = 10f, DISH_BREAKS = 60f, DISH_BACK_MOST = 30f;
	public static final double DISH_RADIUS = 4.0, DISH_COS = 0.4, DISH_BACK_RANGE = 48.0;

	/** Who holds the dish up, and what it stopped since it last fired back. */
	private static final Map<UUID, float[]> DISH = new HashMap<>();

	private ExtremisPlateArsenal() {
	}

	static void init() {
		EraFourHold.weapon(ArmourySpec.W_X_DISH, new EraFourHold.Held(SUIT, ExtremisPlateArsenal::dishUp, ExtremisPlateArsenal::dishTick, ExtremisPlateArsenal::dishDown));
	}

	static void initialize() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> !(e instanceof ServerPlayer p && stopped(p, source, amount)));
	}

	static void clear() {
		DISH.clear();
	}

	static void forget(ServerPlayer p) {
		DISH.remove(p.getUUID());
	}

	private static void shape(ServerPlayer p, int kind, int ticks) {
		p.setAttached(ModAttachments.NANITE_FORM, new NaniteForm(kind, p.level().getGameTime(), ticks, Vec3.ZERO));
	}

	// ================================================================== G held

	static boolean rush(ServerPlayer p) {
		if (!EraFourHold.free(p)) {
			return false;
		}
		int all = 4 + RUSH_CUTS * RUSH_EVERY;
		shape(p, NaniteForm.BLADE, all + 4);
		EraFourHold.busy(p, all);
		for (int i = 0; i < RUSH_CUTS; i++) {
			int n = i;
			EraFourHold.after(p, SUIT, 4 + i * RUSH_EVERY, q -> cut(q, n));
		}
		EraOneMk34Access.sound(p, IronManSounds.LASER_START, 0.7f, 1.8f);
		return true;
	}

	private static void cut(ServerPlayer p, int n) {
		boolean last = n == RUSH_CUTS - 1;
		Vec3 look = p.getLookAngle();

		for (LivingEntity e : EraOneMk34Access.cone(p, p.getEyePosition(), look, RUSH_REACH, RUSH_HALF_ANGLE)) {
			if (EraOneMk34Access.hit(p, e, last ? RUSH_LAST : RUSH_DAMAGE)) {
				EraOneMk34Access.shove(e, p.position(), last ? 1.1 : 0.03, last ? 0.4 : 0.02);
				Vec3 c = EraOneMk34Access.centre(e);
				p.serverLevel().sendParticles(EraFourExtremis.HOT, c.x, c.y, c.z, last ? 12 : 4, 0.3, 0.3, 0.3, 0);
			}
		}
		Vec3 at = p.getEyePosition().add(look.scale(2.3)).add(EraOneMk34Access.rightOf(p, look).scale(n % 2 == 0 ? 0.4 : -0.4)).add(0, -0.45 + 0.1 * (n % 3), 0);
		p.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, last ? 0.8f : 1.5f + 0.05f * n);
	}

	// ================================================================== the wheel

	/** A mark, and a beam from one of his satellites on it. */
	static boolean satellite(ServerPlayer p) {
		if (!EraFourHold.free(p)) {
			return false;
		}
		LivingEntity t = EraOneMk34Access.target(p, SAT_RANGE);
		Vec3 at = EraOneMk34Access.groundAt(p, t != null ? t.position() : EraOneMk34Access.aimPoint(p, SAT_RANGE));
		EraFourWorld.column(p, at, SAT_WAIT, SAT_RADIUS, 0xFFC070);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK5_DARTS, 14);
		EraOneMk34Access.soundAt(p.serverLevel(), at, SoundEvents.BEACON_POWER_SELECT, 1.2f, 1.2f);
		EraFourHold.after(p, SUIT, SAT_WAIT, q -> {
			for (LivingEntity e : EraOneMk34Access.around(q, at.add(0, 1.5, 0), SAT_RADIUS)) {
				if (EraOneMk34Access.hit(q, e, SAT_DAMAGE)) {
					EraOneMk34Access.shove(e, at, 0.9, 0.4);
				}
			}
			EraOneMk34Access.groundRing(q.serverLevel(), at, SAT_RADIUS, 50);
			EraOneMk34Access.soundAt(q.serverLevel(), at, SoundEvents.GENERIC_EXPLODE, 1.4f, 0.8f);
		});
		return true;
	}

	private static boolean dishUp(ServerPlayer p) {
		DISH.put(p.getUUID(), new float[1]);
		shape(p, NaniteForm.DISH, DISH_MOST_TICKS + 6);
		EraOneMk34Access.sound(p, IronManSounds.CASE_UNFOLD, 0.9f, 1.5f);
		return true;
	}

	/** Shots that come near him from the front fly where he looks, and are his now; blows from far off go back as bolts of light. */
	private static boolean dishTick(ServerPlayer p, int age) {
		float[] kept = DISH.get(p.getUUID());
		if (kept == null || age > DISH_MOST_TICKS || !EraFourHold.draw(p, SUIT, ArmourySpec.W_X_DISH)) {
			return false;
		}
		IronManAbilityFx.hold(p, IronManAbilityFx.MK6_WRIST_LASERS);
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		for (Projectile shot : p.serverLevel().getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(DISH_RADIUS), o -> o.getOwner() != p && !o.isRemoved())) {
			Vec3 gap = shot.position().subtract(eye), v = shot.getDeltaMovement();
			if (gap.normalize().dot(look) < DISH_COS || v.lengthSqr() < 0.01 || v.dot(gap) > 0) {
				continue; // from the side or the back, lying still, or on its way out
			}
			shot.setDeltaMovement(look.scale(Math.max(1.2, v.length() * 1.2)));
			shot.setOwner(p);
			shot.hurtMarked = true;
			shot.hasImpulse = true;
			ring(p);
		}
		if (kept[0] > 0f && age % DISH_EVERY == 0) {
			Vec3 from = EraOneMk34Access.palm(p);
			LivingEntity t = EraOneMk34Access.target(p, DISH_BACK_RANGE);
			Vec3 to = t != null ? EraOneMk34Access.centre(t) : EraOneMk34Access.aimPoint(p, DISH_BACK_RANGE);
			EraFourWorld.pulse(p, from, to.subtract(from).normalize(), DISH_BACK_RANGE, Math.min(DISH_BACK_MOST, kept[0]), 1f, LIGHT);
			kept[0] = 0f;
			ring(p);
		}
		return true;
	}

	private static void ring(ServerPlayer p) {
		EraOneMk34Access.sound(p, IronManSounds.SHIELD_DEFLECT, 0.9f, 1.3f);
	}

	private static boolean dishDown(ServerPlayer p, int age) {
		DISH.remove(p.getUUID());
		EraFourCommon.unform(p);
		return true;
	}

	/** Is this a shot, a blast or a beam from the front while the dish is up? Then it does nothing to him. */
	private static boolean stopped(ServerPlayer p, DamageSource source, float amount) {
		float[] kept = DISH.isEmpty() ? null : DISH.get(p.getUUID());
		Entity by = source.getEntity(), what = source.getDirectEntity();
		if (kept == null || by == null || by == p || !EraFourCommon.wearing(p, SUIT) || EraFourHold.free(p)) {
			return false;
		}
		if (what == by && by.distanceTo(p) < 6f + by.getBbWidth() / 2 || what != null && what != by && !(what instanceof Projectile) && what.distanceTo(p) < 2f) {
			return false; // a punch, or something that touches him
		}
		if (by.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize().dot(p.getLookAngle()) < DISH_COS) {
			return false;
		}
		kept[0] += amount;
		if (amount > DISH_BREAKS) {
			EraFourHold.weaponKey(p, ArmourySpec.W_X_DISH, false); // too much for it
		}
		return true;
	}

	/** Gametests. */
	public static boolean stops(ServerPlayer p, DamageSource source, float amount) {
		return stopped(p, source, amount);
	}

	/** Gametests. */
	public static boolean dishHeld(ServerPlayer p) {
		return DISH.containsKey(p.getUUID());
	}
}
