package com.projecthero.mod.shangchi;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.shangchi.rings.RingPaths;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi without the Ten Rings (user: "you do a quest and then you get the base kit"): the martial artist's kung fu, one move on
 * every key the rings later take over. As strong as the Super Soldier ({@link ShangTable}'s {@code BASE_*}). Also what his keys do in the
 * temple master's court, where the rings hold still.
 */
final class KungFu {
	private KungFu() {
	}

	static void key(ServerPlayer p, ShangMoves.Run r, AbilitySlot slot, boolean down, boolean shift) {
		long now = ShangChi.now(p);
		if (!down) {
			switch (slot) {
				case SLOT_1 -> {
					r.down[0] = 0;
					ShangChi.stopAnim(p, ShangAnim.FLURRY);
				}
				case SLOT_4 -> ironRelease(p);
				case SLOT_5 -> dropGuard(p, r);
				default -> {
				}
			}
			return;
		}
		if (ShangChi.charging(p) || r.busyUntil > now) {
			return;
		}
		switch (slot) {
			case SLOT_1 -> {
				if (shift) {
					sweep(p);
				} else {
					r.down[0] = now;
					ShangMoves.combo(p);
				}
			}
			case SLOT_2 -> {
				if (shift) {
					toss(p);
				} else {
					crescent(p);
				}
			}
			case SLOT_3 -> {
				if (shift) {
					flyingKick(p, r);
				} else {
					ShangMoves.dash(p);
				}
			}
			case SLOT_4 -> {
				if (shift) {
					hundred(p, r);
				} else {
					iron(p);
				}
			}
			case SLOT_5 -> guard(p, r);
			case SLOT_6 -> {
				if (shift) {
					pushPalm(p);
				} else {
					ShangMoves.counter(p);
				}
			}
			default -> {
			}
		}
	}

	static void tick(ServerPlayer p, ShangMoves.Run r, long now) {
		// R held: chain punches, till the breath is out
		long held = r.down[0] > 0 ? now - r.down[0] : 0;
		if (held >= ShangTable.HOLD_TICKS + 4 && held < ShangTable.HOLD_TICKS + 4 + ShangTable.FLURRY_TICKS) {
			if (ShangChi.state(p).anim != ShangAnim.FLURRY) {
				ShangChi.anim(p, ShangAnim.FLURRY);
			}
			if (held % ShangTable.FLURRY_GAP == 0) {
				punch(p, ShangTable.FLURRY, ShangTable.COMBO_REACH, 0.06);
			}
		} else if (held >= ShangTable.HOLD_TICKS + 4 + ShangTable.FLURRY_TICKS) {
			r.down[0] = 0;
			ShangChi.stopAnim(p, ShangAnim.FLURRY);
			ShangMoves.combo(p);
		}
		if (ShangChi.charging(p) && now - ShangChi.state(p).palmStart > ShangTable.IRON_FULL + 60) {
			ironRelease(p);
		}
		if (r.guardUntil > 0 && r.guardUntil <= now) {
			dropGuard(p, r);
		}
	}

	/** One of a row of quick blows at whoever stands in front of him. */
	private static boolean punch(ServerPlayer p, float damage, double reach, double push) {
		boolean any = false;
		for (LivingEntity e : ShangMoves.inFront(p, reach, 0.5)) {
			if (ShangChi.hit(p, e, damage)) {
				any = true;
				ShangMoves.push(e, p.getLookAngle(), push, 0.04);
				crit(p, e, 3);
			}
		}
		ShangChi.sound(p, any ? SoundEvents.PLAYER_ATTACK_STRONG : SoundEvents.PLAYER_ATTACK_WEAK, 0.55f, 1.3f + p.getRandom().nextFloat() * 0.3f);
		return any;
	}

	private static void crit(ServerPlayer p, LivingEntity e, int n) {
		p.serverLevel().sendParticles(ParticleTypes.CRIT, e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ(), n, 0.2, 0.2, 0.2, 0.25);
	}

	/** Dust from under his feet, in a ring {@code r} wide. */
	private static void dust(ServerPlayer p, double r, int n) {
		var under = p.serverLevel().getBlockState(p.getOnPos());
		if (under.isAir()) {
			return;
		}
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n;
			p.serverLevel().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), p.getX() + Math.cos(a) * r, p.getY() + 0.1, p.getZ() + Math.sin(a) * r, 2, 0.1, 0.02, 0.1,
					0.08);
		}
	}

	// ================================================================ Shift+R, G, Shift+G

	/** Low, all the way round: whoever stands near him loses his feet. */
	static boolean sweep(ServerPlayer p) {
		if (!start(p, ShangAbilityManager.SWEEP, ShangTable.SWEEP_CD, ShangAnim.SWEEP)) {
			return false;
		}
		ShangMoves.later(p, ShangAnim.hit(ShangAnim.SWEEP), () -> {
			boolean any = false;
			for (LivingEntity e : HeroTargets.harmable(p.level(), p, p.getBoundingBox().inflate(ShangTable.SWEEP_REACH, 0.6, ShangTable.SWEEP_REACH))) {
				Vec3 d = e.position().subtract(p.position());
				if (d.horizontalDistance() <= ShangTable.SWEEP_REACH + e.getBbWidth() * 0.5 && p.hasLineOfSight(e) && ShangChi.hit(p, e, ShangTable.SWEEP)) {
					any = true;
					ShangMoves.push(e, d, 0.25, 0.42);
					if (ShangChi.canHold(p, e)) {
						e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 3, true, false, false));
					}
				}
			}
			dust(p, 1.6, 12);
			ShangChi.sound(p, any ? SoundEvents.PLAYER_ATTACK_KNOCKBACK : SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.8f);
		});
		return true;
	}

	static boolean crescent(ServerPlayer p) {
		if (!start(p, ShangAbilityManager.CRESCENT, ShangTable.CRESCENT_CD, ShangAnim.CRESCENT)) {
			return false;
		}
		ShangMoves.later(p, ShangAnim.hit(ShangAnim.CRESCENT), () -> {
			boolean any = false;
			for (LivingEntity e : ShangMoves.inFront(p, ShangTable.CRESCENT_REACH, 0.1)) {
				if (ShangChi.hit(p, e, ShangTable.CRESCENT)) {
					any = true;
					ShangMoves.push(e, p.getLookAngle(), 1.25, 0.34);
					crit(p, e, 10);
				}
			}
			Vec3 f = p.position().add(0, 1.2, 0).add(RingPaths.flat(p).scale(1.3));
			p.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK, f.x, f.y, f.z, 1, 0, 0, 0, 0);
			ShangChi.sound(p, any ? SoundEvents.PLAYER_ATTACK_KNOCKBACK : SoundEvents.PLAYER_ATTACK_SWEEP, 1.1f, 0.9f);
		});
		return true;
	}

	/** Takes hold of whoever is in front of him and throws them over his shoulder; one too big for that takes the blow alone. */
	static boolean toss(ServerPlayer p) {
		if (ShangChi.cooldown(p, ShangAbilityManager.TOSS) > 0) {
			return false;
		}
		LivingEntity e = ShangMoves.target(p, ShangTable.TOSS_REACH);
		if (e == null) {
			ShangChi.say(p, "no_target_near");
			return false;
		}
		start(p, ShangAbilityManager.TOSS, ShangTable.TOSS_CD, ShangAnim.THROW_OVER);
		ShangChi.sound(p, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1f, 0.8f);
		ShangMoves.later(p, ShangAnim.hit(ShangAnim.THROW_OVER), () -> ShangMoves.throwDown(p, e, ShangTable.TOSS));
		return true;
	}

	// ================================================================ Z, Shift+Z

	static boolean iron(ServerPlayer p) {
		if (ShangChi.cooldown(p, ShangAbilityManager.IRON) > 0) {
			return false;
		}
		long now = ShangChi.now(p);
		ShangChi.edit(p, s -> {
			s.palmStart = now;
			s.anim = ShangAnim.PALM_HOLD;
			s.animAt = now;
			s.foughtAt = now;
		});
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ShangTable.IRON_FULL + 60, 1, true, false, false));
		ShangChi.sound(p, SoundEvents.BREEZE_INHALE, 0.5f, 0.8f);
		return true;
	}

	static void ironRelease(ServerPlayer p) {
		if (!ShangChi.charging(p)) {
			return;
		}
		float k = Math.min(1f, Math.max(0, ShangChi.now(p) - ShangChi.state(p).palmStart) / (float) ShangTable.IRON_FULL);
		ShangChi.edit(p, s -> s.palmStart = 0L);
		p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
		start(p, ShangAbilityManager.IRON, ShangTable.IRON_CD, ShangAnim.PALM);
		if (p.onGround()) {
			Vec3 f = RingPaths.flat(p).scale(0.35 + 0.25 * k);
			AbilityHelpers.launchSelf(p, new Vec3(f.x, p.getDeltaMovement().y, f.z));
		}
		ShangMoves.later(p, ShangAnim.hit(ShangAnim.PALM), () -> {
			boolean any = false;
			Vec3 look = p.getLookAngle();
			for (LivingEntity e : ShangMoves.inFront(p, ShangTable.IRON_REACH, 0.6)) {
				if (ShangChi.hit(p, e, ShangTable.IRON_MIN + (ShangTable.IRON_MAX - ShangTable.IRON_MIN) * k)) {
					any = true;
					ShangMoves.push(e, look, ShangChi.isBoss(e) ? 0.3 : 0.7 + 1.1 * k, 0.2 + 0.2 * k);
					crit(p, e, 14);
				}
			}
			Vec3 at = p.getEyePosition().add(0, -0.35, 0).add(look.scale(1.5));
			p.serverLevel().sendParticles(k > 0.6f ? ParticleTypes.GUST : ParticleTypes.SMALL_GUST, at.x, at.y, at.z, 1, 0, 0, 0, 0);
			dust(p, 0.9 + k, 8);
			ShangChi.sound(p, any ? SoundEvents.PLAYER_ATTACK_CRIT : SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.75f);
			ShangChi.sound(p, SoundEvents.WIND_CHARGE_BURST.value(), 0.5f + 0.5f * k, 1.1f - 0.3f * k);
		});
	}

	/** Blow after blow, too fast to follow, and a double palm to end it. */
	static boolean hundred(ServerPlayer p, ShangMoves.Run r) {
		if (!start(p, ShangAbilityManager.HUNDRED, ShangTable.HUNDRED_CD, ShangAnim.FLURRY)) {
			return false;
		}
		int end = 4 + ShangTable.HUNDRED_HITS * ShangTable.HUNDRED_GAP;
		r.busyUntil = ShangChi.now(p) + end + 14;
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, end + 10, 2, true, false, false));
		ShangChi.sound(p, SoundEvents.PLAYER_ATTACK_CRIT, 1f, 0.6f);
		for (int i = 0; i < ShangTable.HUNDRED_HITS; i++) {
			ShangMoves.later(p, 4 + i * ShangTable.HUNDRED_GAP, () -> punch(p, ShangTable.HUNDRED, ShangTable.HUNDRED_REACH, 0));
		}
		ShangMoves.later(p, end, () -> ShangChi.anim(p, ShangAnim.FIST_4));
		ShangMoves.later(p, end + ShangAnim.hit(ShangAnim.FIST_4), () -> {
			for (LivingEntity e : ShangMoves.inFront(p, ShangTable.HUNDRED_REACH, 0.4)) {
				if (ShangChi.hit(p, e, ShangTable.HUNDRED_LAST)) {
					ShangMoves.push(e, p.getLookAngle(), ShangChi.isBoss(e) ? 0.4 : 1.9, 0.45);
					crit(p, e, 20);
				}
			}
			Vec3 at = p.getEyePosition().add(0, -0.35, 0).add(p.getLookAngle().scale(1.6));
			p.serverLevel().sendParticles(ParticleTypes.GUST, at.x, at.y, at.z, 1, 0, 0, 0, 0);
			dust(p, 1.4, 12);
			ShangChi.sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.3f, 0.6f);
			ShangChi.sound(p, SoundEvents.WIND_CHARGE_BURST.value(), 1f, 0.8f);
		});
		return true;
	}

	// ================================================================ Shift+X, Shift+C

	/** A leap and a heel, at whoever is under the crosshair. */
	static boolean flyingKick(ServerPlayer p, ShangMoves.Run r) {
		if (!start(p, ShangAbilityManager.FLYING, ShangTable.FLYING_CD, ShangAnim.KICK)) {
			return false;
		}
		LivingEntity to = ShangMoves.target(p, 9);
		Vec3 d = to != null ? to.position().add(0, to.getBbHeight() * 0.6, 0).subtract(p.position().add(0, 0.6, 0)).normalize() : p.getLookAngle();
		d = new Vec3(d.x, Math.max(-0.3, Math.min(0.55, d.y)), d.z);
		AbilityHelpers.launchSelf(p, d.scale(1.25).add(0, 0.26, 0));
		ShangMoves.kickThrough(p, d, ShangTable.FLYING, 12);
		r.noFall = true;
		ShangChi.sound(p, SoundEvents.BREEZE_JUMP, 0.7f, 1.1f);
		return true;
	}

	/** Both palms flat against whoever stands before him: little harm, and far away with them. */
	static boolean pushPalm(ServerPlayer p) {
		if (!start(p, ShangAbilityManager.PUSH, ShangTable.PUSH_CD, ShangAnim.PUSH)) {
			return false;
		}
		ShangMoves.later(p, ShangAnim.hit(ShangAnim.PUSH), () -> {
			boolean any = false;
			for (LivingEntity e : ShangMoves.inFront(p, ShangTable.PUSH_REACH, 0.4)) {
				if (ShangChi.hit(p, e, ShangTable.PUSH)) {
					any = true;
					ShangMoves.push(e, p.getLookAngle(), ShangChi.isBoss(e) ? 0.25 : 2.3, 0.42);
				}
			}
			Vec3 at = p.getEyePosition().add(0, -0.35, 0).add(p.getLookAngle().scale(1.4));
			p.serverLevel().sendParticles(ParticleTypes.GUST, at.x, at.y, at.z, 1, 0, 0, 0, 0);
			dust(p, 1.1, 8);
			ShangChi.sound(p, any ? SoundEvents.PLAYER_ATTACK_KNOCKBACK : SoundEvents.PLAYER_ATTACK_SWEEP, 1.1f, 0.8f);
			ShangChi.sound(p, SoundEvents.WIND_CHARGE_BURST.value(), 0.7f, 1.1f);
		});
		return true;
	}

	/** Forearms up: most of what comes from the front stops there. */
	static boolean guard(ServerPlayer p, ShangMoves.Run r) {
		if (!start(p, ShangAbilityManager.GUARD, ShangTable.GUARD_CD, ShangAnim.GUARD)) {
			return false;
		}
		r.guardUntil = ShangChi.now(p) + ShangTable.GUARD_TICKS;
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ShangTable.GUARD_TICKS, 0, true, false, false));
		ShangChi.sound(p, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1f, 0.7f);
		return true;
	}

	static void dropGuard(ServerPlayer p, ShangMoves.Run r) {
		if (r.guardUntil > 0) {
			r.guardUntil = 0;
			p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
			ShangChi.stopAnim(p, ShangAnim.GUARD);
		}
	}

	private static boolean start(ServerPlayer p, String id, int cooldown, int anim) {
		if (ShangChi.cooldown(p, id) > 0) {
			return false;
		}
		ShangChi.cool(p, id, cooldown);
		ShangChi.anim(p, anim);
		return true;
	}
}
