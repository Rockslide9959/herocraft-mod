package com.projecthero.mod.shangchi;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.shangchi.data.ShangState;
import com.projecthero.mod.shangchi.rings.RingHook;
import com.projecthero.mod.shangchi.rings.RingPaths;
import com.projecthero.mod.shangchi.rings.RingShape;
import com.projecthero.mod.shangchi.rings.Rings;
import com.projecthero.mod.supersoldier.SuperSoldierConfig;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi's moves on his keys (docs/SHANG_CHI_DESIGN.md). Every ring they use comes from {@link Rings}; the body clips are
 * {@link ShangAnim}, and a blow lands on the clip's hit tick. Swinging, the pull, the air run and the stilts move him on his own client
 * ({@code ShangMoveClient}); the server decides when they start and end.
 */
public final class ShangMoves {
	/** What one player is in the middle of (server only; entity ids, times and vectors). */
	static final class Run {
		final List<Later> later = new ArrayList<>();
		long rDown, xDown, vDown;
		boolean xHook, shooting, kick, comboNext;
		int shots;
		long nextShot, safeUntil, dashUntil, nextStep, dodgeAt;
		/** Without rings: a move that mustn't be cut short, the forearms up; and when he last fought (he heals when that is a while ago). */
		long busyUntil, guardUntil, foughtAt;
		/** A move carried him up: he lands on his feet. */
		boolean noFall;
		final Set<Integer> dashHit = new HashSet<>();
	}

	private record Later(long at, Runnable run) {
	}

	private static final Map<UUID, Run> RUNS = new ConcurrentHashMap<>();

	private ShangMoves() {
	}

	static void clearSessionState() {
		RUNS.clear();
	}

	static void forget(UUID id) {
		RUNS.remove(id);
	}

	private static Run run(ServerPlayer p) {
		return RUNS.computeIfAbsent(p.getUUID(), k -> new Run());
	}

	static void later(ServerPlayer p, int ticks, Runnable r) {
		run(p).later.add(new Later(ShangChi.now(p) + ticks, r));
	}

	// ================================================================ keys

	static void key(ServerPlayer p, AbilitySlot slot, boolean down, boolean shift) {
		Run r = run(p);
		if (!ShangChi.ringed(p)) {
			KungFu.key(p, r, slot, down, shift);
			return;
		}
		long now = ShangChi.now(p);
		if (!down) {
			switch (slot) {
				case SLOT_1 -> stopShooting(p, r);
				case SLOT_3 -> releaseX(p, r, now);
				case SLOT_4 -> releasePalm(p);
				case SLOT_5 -> {
					if (r.vDown > 0 && now - r.vDown < 12) {
						tapV(p);
					}
					r.vDown = 0;
				}
				case SLOT_6 -> {
					Rings.end(p, RingShape.SHIELD);
					ShangChi.stopAnim(p, ShangAnim.SHIELD);
				}
				default -> {
				}
			}
			return;
		}
		if (slot == AbilitySlot.SLOT_5) {
			r.vDown = shift ? 0 : now;
			return;
		}
		if (ShangChi.charging(p)) {
			return;
		}
		boolean stilts = Rings.peek(p).shape(RingShape.STILTS) != null;
		switch (slot) {
			case SLOT_1 -> {
				if (stilts) {
					RingConstructs.stomp(p);
				} else if (shift) {
					whip(p);
				} else {
					r.rDown = now;
					combo(p);
				}
			}
			case SLOT_2 -> {
				if (shift) {
					grab(p);
				} else {
					throwRings(p);
				}
			}
			case SLOT_3 -> {
				if (shift) {
					steps(p);
				} else {
					pressX(p, r, now);
				}
			}
			case SLOT_4 -> {
				if (shift) {
					dragon(p);
				} else {
					palm(p);
				}
			}
			case SLOT_6 -> {
				if (shift) {
					shield(p);
				} else {
					counter(p);
				}
			}
			default -> {
			}
		}
	}

	/** The Ring Wheel opened during this V: it was no tap. */
	static void wheelOpened(ServerPlayer p) {
		run(p).vDown = 0;
	}

	/** V tapped: a construct that is out is put away, else the other style. */
	static void tapV(ServerPlayer p) {
		RingShape c = Rings.peek(p).construct();
		if (c != null) {
			RingConstructs.putAway(p);
		} else {
			ShangChi.switchStyle(p);
		}
	}

	/** Off cooldown and enough rings on his arms (a construct that holds them is put away first, for the next press). */
	static boolean ready(ServerPlayer p, String id) {
		if (ShangChi.cooldown(p, id) > 0) {
			return false;
		}
		int need = ShangAbilityManager.needs(id);
		if (Rings.free(p) < need) {
			ShangChi.say(p, "no_rings", need);
			return false;
		}
		return true;
	}

	// ================================================================ the tick

	static void tick(ServerPlayer p) {
		Run r = run(p);
		long now = ShangChi.now(p);
		if (!r.later.isEmpty()) {
			List<Later> due = new ArrayList<>();
			r.later.removeIf(l -> l.at <= now && due.add(l));
			due.forEach(l -> l.run.run());
		}
		boolean ringed = ShangChi.ringed(p);
		if (!ringed) {
			KungFu.tick(p, r, now);
		} else if (r.rDown > 0 && now - r.rDown >= ShangTable.HOLD_TICKS && now >= r.nextShot) {
			shootOne(p, r, now);
		}
		if (r.foughtAt == 0) {
			r.foughtAt = now;
		}
		if (now % SuperSoldierConfig.REGEN_INTERVAL == 0L && now - r.foughtAt >= SuperSoldierConfig.REGEN_DELAY && p.getHealth() < p.getMaxHealth()
				&& p.getFoodData().getFoodLevel() > 6) {
			p.heal(1f);
		}
		if (r.dashUntil > now) {
			AABB box = p.getBoundingBox().inflate(1.1);
			for (LivingEntity e : HeroTargets.harmable(p.level(), p, box)) {
				if (r.dashHit.add(e.getId())) {
					ShangChi.hit(p, e, ringed ? ShangTable.DASH : ShangTable.BASE_DASH);
				}
			}
		}
		if (airborne(p)) {
			r.noFall = true;
			p.resetFallDistance();
			((com.projecthero.mod.mixin.FloatingTicksAccessor) p.connection).projecthero$setFloatingTicks(0);
		} else if (r.noFall && p.onGround() && r.dashUntil <= now && r.safeUntil <= now) {
			r.noFall = false;
		}
		if (!ringed) {
			return;
		}
		chain(p, r, now);
		RingShape reel = Rings.peek(p).shape(RingShape.REEL);
		if (reel != null) {
			RingConstructs.reelTick(p, reel);
		}
		if (ShangChi.state(p).stepsUntil > 0) {
			stepsTick(p, r, now);
		}
		if (Rings.peek(p).shape(RingShape.SHIELD) != null) {
			deflect(p);
		}
		if (ShangChi.charging(p)) {
			long held = now - ShangChi.state(p).palmStart;
			if (held % 8 == 0) {
				ShangChi.sound(p, SoundEvents.BREEZE_CHARGE, 0.35f, 0.7f + Math.min(1f, held / 40f) * 0.8f);
			}
			if (held > ShangTable.PALM_FULL + 60) {
				releasePalm(p);
			}
		}
	}

	/** He hit someone or was hit: no healing for a while. */
	static void fought(ServerPlayer p) {
		run(p).foughtAt = ShangChi.now(p);
	}

	/** The rings hold him up right now (no fall, no "flying" kick). */
	static boolean airborne(ServerPlayer p) {
		var s = Rings.peek(p);
		return s.shape(RingShape.SWING) != null || s.shape(RingShape.PULL) != null || s.shape(RingShape.STILTS) != null || s.shape(RingShape.PLATFORM) != null
				|| ShangChi.stepping(p) || RingConstructs.onRings(p);
	}

	// ================================================================ R: the combo and the ring shots

	static boolean combo(ServerPlayer p) {
		ShangState s = ShangChi.state(p);
		long now = ShangChi.now(p);
		int wait = ShangChi.cooldown(p, ShangAbilityManager.COMBO);
		if (wait > 0) {
			// pressed a little early: the next blow follows by itself
			if (wait <= 7 && !run(p).comboNext) {
				run(p).comboNext = true;
				later(p, wait, () -> {
					run(p).comboNext = false;
					if (!run(p).shooting) {
						combo(p);
					}
				});
			}
			return false;
		}
		boolean wind = ShangChi.wind(p);
		int step = now - s.comboAt <= ShangTable.COMBO_WINDOW && s.comboStep < 4 ? s.comboStep + 1 : 1;
		int anim = (wind ? ShangAnim.WIND_1 : ShangAnim.FIST_1) + step - 1;
		int gap = step == 4 ? ShangTable.COMBO_END : (wind ? ShangTable.COMBO_GAP_WIND : ShangTable.COMBO_GAP_FIST) + (step == 3 ? 3 : 0);
		ShangChi.edit(p, n -> {
			n.comboStep = step;
			n.comboAt = now;
			n.anim = anim;
			n.animAt = now;
			n.foughtAt = now;
			n.readyAt.put(ShangAbilityManager.COMBO, now + gap);
		});
		later(p, ShangAnim.hit(anim), () -> comboHit(p, step));
		// a step into the blow
		if (p.onGround() && step != 4) {
			LivingEntity ahead = target(p, 7);
			if (ahead != null && ahead.distanceTo(p) > 2.4) {
				Vec3 f = RingPaths.flat(p).scale(Math.min(0.55, (ahead.distanceTo(p) - 2) * 0.25));
				AbilityHelpers.launchSelf(p, new Vec3(f.x, p.getDeltaMovement().y, f.z));
			}
		}
		return true;
	}

	private static void comboHit(ServerPlayer p, int step) {
		boolean ringed = ShangChi.ringed(p);
		float dmg = ringed ? ShangTable.COMBO[step - 1] * ShangChi.armWeight(Rings.onArms(p)) * RingConstructs.fistBonus(p) : ShangTable.BASE_COMBO[step - 1];
		Vec3 look = p.getLookAngle();
		boolean any = false;
		for (LivingEntity e : inFront(p, ShangTable.COMBO_REACH, step == 3 ? 0.2 : 0.55)) {
			if (ShangChi.hit(p, e, dmg)) {
				any = true;
				push(e, look, step == 3 ? 0.42 : step == 4 && !ringed ? 0.9 : 0.16, step >= 3 ? 0.2 : 0.06);
				Vec3 at = e.position().add(0, e.getBbHeight() * 0.6, 0);
				p.serverLevel().sendParticles(step == 3 ? ParticleTypes.SWEEP_ATTACK : ParticleTypes.CRIT, at.x, at.y, at.z, step == 3 ? 1 : 7, 0.2, 0.2, 0.2, 0.25);
			}
		}
		ShangChi.sound(p, any ? SoundEvents.PLAYER_ATTACK_STRONG : SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, ShangChi.wind(p) ? 1.35f : 0.95f);
		if (any && RingConstructs.fistBonus(p) > 1f) {
			ShangChi.sound(p, SoundEvents.ANVIL_LAND, 0.35f, 1.5f);
		}
		if (step == 4 && ringed) {
			// the last hit: the rings burst off both arms
			List<Integer> rings = Rings.take(p, 6, 0);
			Rings.Cast cast = new Rings.Cast(ShangTable.BLAST, 0f, 0.5, e -> push(e, look, 1.3, 0.35));
			for (int k = 0; k < rings.size(); k++) {
				double off = (k - (rings.size() - 1) / 2.0) * 0.16;
				Rings.shoot(p, rings.get(k), k / 2, 6, (float) off, () -> aim(p, 9).add(RingPaths.side(p.getLookAngle()).scale(off * 5)), cast);
			}
			ShangChi.sound(p, SoundEvents.BREEZE_SHOOT, 0.9f, 0.8f);
			ShangChi.sound(p, SoundEvents.CHAIN_BREAK, 0.9f, 1.4f);
		}
	}

	private static void shootOne(ServerPlayer p, Run r, long now) {
		boolean right = r.shots % 2 == 0;
		List<Integer> one = Rings.take(p, 1, right ? 1 : -1);
		if (one.isEmpty()) {
			one = Rings.take(p, 1, right ? -1 : 1);
			right = !right;
		}
		if (one.isEmpty()) {
			return; // the next one is on its way back
		}
		r.shots++;
		r.shooting = true;
		r.nextShot = now + (ShangChi.wind(p) ? ShangTable.SHOT_GAP_WIND : ShangTable.SHOT_GAP_FIST);
		ShangChi.anim(p, right ? ShangAnim.SHOOT_R : ShangAnim.SHOOT_L);
		Vec3 look = p.getLookAngle();
		Vec3 to = aim(p, ShangTable.SHOT_RANGE);
		int ticks = Math.max(3, (int) Math.round(ShangTable.SHOT_TICKS * Math.sqrt(to.distanceTo(p.getEyePosition()) / ShangTable.SHOT_RANGE)));
		Rings.shoot(p, one.get(0), 1, ticks, right ? 0.12f : -0.12f, () -> to, new Rings.Cast(ShangTable.SHOT, 0f, 0.45, e -> push(e, look, 0.12, 0.03)));
		ShangChi.sound(p, SoundEvents.TRIDENT_THROW.value(), 0.5f, 1.5f + p.getRandom().nextFloat() * 0.2f);
		ShangChi.sound(p, SoundEvents.CHAIN_PLACE, 0.6f, 1.7f);
	}

	private static void stopShooting(ServerPlayer p, Run r) {
		r.rDown = 0;
		r.shooting = false;
	}

	// ================================================================ Shift+R, G, Shift+G

	static boolean whip(ServerPlayer p) {
		if (!ready(p, ShangAbilityManager.WHIP)) {
			return false;
		}
		ShangChi.cool(p, ShangAbilityManager.WHIP, ShangTable.WHIP_CD);
		ShangChi.anim(p, ShangAnim.WHIP);
		List<Integer> rings = Rings.take(p, 10, 0);
		long now = ShangChi.now(p);
		Rings.form(p, new RingShape(RingShape.WHIP, now, now + 18, Vec3.ZERO, RingPaths.flat(p), -1, 0f, rings.size()), rings, 0);
		ShangChi.sound(p, SoundEvents.CHAIN_BREAK, 1f, 0.9f);
		Set<Integer> hit = new HashSet<>();
		// the tip sweeps from his right to his left between these ticks; each enemy is hit as it passes
		for (int t = 5; t <= 12; t++) {
			double from = 105 - (t - 5) * 26.0, to = from - 27;
			later(p, t, () -> {
				Vec3 f = RingPaths.flat(p);
				for (LivingEntity e : HeroTargets.harmable(p.level(), p, p.getBoundingBox().inflate(ShangTable.WHIP_REACH, 2, ShangTable.WHIP_REACH))) {
					Vec3 d = e.position().subtract(p.position());
					double yaw = Math.toDegrees(Math.atan2(f.x * d.z - f.z * d.x, f.x * d.x + f.z * d.z));
					if (d.horizontalDistance() < ShangTable.WHIP_REACH + e.getBbWidth() * 0.5 && yaw <= from + 8 && yaw >= to - 8 && hit.add(e.getId())
							&& ShangChi.hit(p, e, ShangTable.WHIP)) {
						push(e, RingPaths.side(f).scale(-1).add(f.scale(0.6)), 0.9, 0.3);
					}
				}
			});
		}
		later(p, 8, () -> ShangChi.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.6f));
		return true;
	}

	static boolean throwRings(ServerPlayer p) {
		if (!ready(p, ShangAbilityManager.THROW)) {
			return false;
		}
		ShangChi.cool(p, ShangAbilityManager.THROW, ShangTable.THROW_CD);
		ShangChi.anim(p, ShangAnim.THROW);
		List<Integer> rings = Rings.take(p, 10, 0);
		Vec3 look = p.getLookAngle();
		Rings.Cast cast = new Rings.Cast(ShangTable.THROW_OUT, ShangTable.THROW_BACK, 0.6, e -> push(e, look, 0.25, 0.12));
		for (int k = 0; k < rings.size(); k++) {
			int i = rings.get(k);
			double fan = (k % 2 == 0 ? 1 : -1) * (k / 2 + 0.5) / 5.0;
			Rings.shoot(p, i, 4 + k / 2, 12, (float) (fan * 1.6),
					() -> p.getEyePosition().add(0, -0.3, 0).add(rotate(p.getLookAngle(), fan * 24).scale(ShangTable.THROW_RANGE)), cast);
		}
		later(p, 4, () -> {
			ShangChi.sound(p, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.8f, 1.2f);
			ShangChi.sound(p, SoundEvents.CHAIN_BREAK, 1f, 1.3f);
		});
		return true;
	}

	static boolean grab(ServerPlayer p) {
		if (!ready(p, ShangAbilityManager.GRAB)) {
			return false;
		}
		LivingEntity e = target(p, ShangTable.GRAB_RANGE);
		if (e == null) {
			ShangChi.say(p, "no_target");
			return false;
		}
		ShangChi.cool(p, ShangAbilityManager.GRAB, ShangTable.GRAB_CD);
		ShangChi.anim(p, ShangAnim.GRAB);
		int fly = reel(p, e, 24);
		boolean held = ShangChi.canHold(p, e);
		int kick = held ? ShangAnim.hit(ShangAnim.GRAB) : fly + 2;
		later(p, kick, () -> {
			Rings.end(p, RingShape.REEL);
			if (e.isAlive() && e.distanceTo(p) < (held ? 6 : ShangTable.GRAB_RANGE + 4)) {
				ShangChi.hit(p, e, ShangTable.GRAB * (held ? 1f : 0.7f));
				if (held) {
					push(e, p.getLookAngle(), 2.0, 0.45);
				}
				ShangChi.sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.7f);
			}
		});
		return true;
	}

	/** The hook flies out to {@code e}, closes round it and drags it to him (a boss only feels the hook). Ticks until it gets there. */
	static int reel(ServerPlayer p, net.minecraft.world.entity.Entity e, int ticks) {
		long now = ShangChi.now(p);
		int fly = RingHook.flight(e.distanceTo(p));
		List<Integer> rings = Rings.take(p, ShangTable.CHAIN_RINGS, 0);
		Rings.form(p, new RingShape(RingShape.REEL, now, now + ticks, e.position().add(0, e.getBbHeight() * 0.55, 0), Vec3.ZERO, e.getId(), fly, rings.size()), rings, 0);
		ShangChi.sound(p, SoundEvents.CHAIN_BREAK, 1f, 1.1f);
		later(p, fly, () -> ShangChi.sound(p.serverLevel(), e.position(), SoundEvents.CHAIN_HIT, 1.2f, 0.7f));
		return fly;
	}

	// ================================================================ Z, Shift+Z

	static boolean palm(ServerPlayer p) {
		if (!ready(p, ShangAbilityManager.PALM)) {
			return false;
		}
		long now = ShangChi.now(p);
		ShangChi.edit(p, s -> {
			s.palmStart = now;
			s.anim = ShangAnim.PALM_HOLD;
			s.animAt = now;
			s.foughtAt = now;
		});
		List<Integer> rings = Rings.take(p, 10, 0);
		Rings.form(p, new RingShape(RingShape.CHARGE, now, 0, Vec3.ZERO, Vec3.ZERO, -1, 0f, rings.size()), rings, 1);
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ShangTable.PALM_FULL + 60, 1, true, false, false));
		return true;
	}

	/** How full the palm is after {@code held} ticks, 0..1. */
	public static float palmCharge(long held) {
		return Math.min(1f, Math.max(0f, held) / ShangTable.PALM_FULL);
	}

	static void releasePalm(ServerPlayer p) {
		if (!ShangChi.charging(p)) {
			return;
		}
		float k = palmCharge(ShangChi.now(p) - ShangChi.state(p).palmStart);
		ShangChi.edit(p, s -> s.palmStart = 0L);
		p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
		ShangChi.cool(p, ShangAbilityManager.PALM, ShangTable.PALM_CD);
		ShangChi.anim(p, ShangAnim.PALM);
		later(p, ShangAnim.hit(ShangAnim.PALM), () -> palmBlast(p, k));
	}

	private static void palmBlast(ServerPlayer p, float k) {
		Vec3 look = p.getLookAngle(), eye = p.getEyePosition();
		double range = ShangTable.PALM_RANGE * (0.6 + 0.4 * k);
		float dmg = ShangTable.PALM_MIN + (ShangTable.PALM_MAX - ShangTable.PALM_MIN) * k;
		ServerLevel level = p.serverLevel();
		// the rings go with it: straight out in a widening tunnel, and home
		Rings.fire(p, RingShape.CHARGE, (i, n) -> {
			double a = Math.PI * 2 * i / Math.max(1, n);
			Vec3 side = RingPaths.side(look), up = side.cross(look);
			return eye.add(0, -0.4, 0).add(look.scale(range * (0.7 + 0.3 * (i % 3) / 2.0))).add(side.scale(Math.cos(a) * 1.6 * k)).add(up.scale(Math.sin(a) * 1.6 * k));
		}, 9);
		for (LivingEntity e : HeroTargets.harmable(level, p, p.getBoundingBox().inflate(range))) {
			Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
			double dist = to.length();
			if (dist < range + 1 && (dist < 2.2 || to.normalize().dot(look) > 0.72) && p.hasLineOfSight(e) && ShangChi.hit(p, e, dmg)) {
				push(e, look, ShangChi.isBoss(e) ? 0.3 : 0.8 + 1.3 * k, 0.2 + 0.25 * k);
			}
		}
		// the shock itself is drawn by the clients (ShockWaves); here only the dust it tears off the ground
		for (double d = 1.5; d < range; d += 1.2) {
			Vec3 at = p.position().add(RingPaths.flat(p).scale(d));
			net.minecraft.world.level.block.state.BlockState under = level.getBlockState(net.minecraft.core.BlockPos.containing(at.x, at.y - 0.2, at.z));
			if (!under.isAir()) {
				level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, under), at.x, at.y + 0.1, at.z, 5, 0.1 + d * 0.09, 0.05, 0.1 + d * 0.09, 0.1);
			}
		}
		ShangChi.sound(p, SoundEvents.WIND_CHARGE_BURST.value(), 1.4f, 0.8f - 0.25f * k);
		ShangChi.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.5f + 0.4f * k, 1.3f - 0.4f * k);
		if (k > 0.95f) {
			ShangChi.sound(p, SoundEvents.ENDER_DRAGON_GROWL, 0.5f, 1.6f);
		}
	}

	static boolean dragon(ServerPlayer p) {
		if (!ready(p, ShangAbilityManager.DRAGON)) {
			return false;
		}
		ShangChi.cool(p, ShangAbilityManager.DRAGON, ShangTable.DRAGON_CD);
		ShangChi.anim(p, ShangAnim.DRAGON);
		long now = ShangChi.now(p);
		int start = ShangAnim.hit(ShangAnim.DRAGON);
		List<Integer> rings = Rings.take(p, 10, 0);
		Vec3 dir = p.getLookAngle();
		Vec3 aim = new Vec3(dir.x, Math.max(-0.25, Math.min(0.6, dir.y)), dir.z).normalize();
		Vec3 from = p.position().add(0, 1.4, 0);
		Rings.form(p, new RingShape(RingShape.DRAGON, now, now + start + ShangTable.DRAGON_FLY + 6, from, aim, -1, start, rings.size()), rings, 1);
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, start + 14, 4, true, false, false));
		run(p).safeUntil = now + start;
		ShangChi.sound(p, SoundEvents.ENDER_DRAGON_GROWL, 0.9f, 1.3f);
		ShangChi.sound(p, SoundEvents.BREEZE_CHARGE, 1f, 0.6f);
		Set<Integer> hit = new HashSet<>();
		for (int t = 0; t <= ShangTable.DRAGON_FLY; t++) {
			int k = t;
			later(p, start + t, () -> {
				double d = ShangTable.DRAGON_RANGE * k / ShangTable.DRAGON_FLY;
				Vec3 at = from.add(aim.scale(d));
				if (k == 0) {
					ShangChi.sound(p, SoundEvents.ENDER_DRAGON_FLAP, 1.5f, 0.7f);
					ShangChi.sound(p, SoundEvents.TRIDENT_RIPTIDE_3.value(), 1.2f, 0.7f);
				}
				p.serverLevel().sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, 14, 1, 1, 1, 0.2);
				for (LivingEntity e : HeroTargets.harmable(p.level(), p, new AABB(at, at).inflate(ShangTable.DRAGON_WIDTH))) {
					if (hit.add(e.getId()) && ShangChi.hit(p, e, ShangTable.DRAGON)) {
						push(e, aim, ShangChi.isBoss(e) ? 0.5 : 2.2, 0.8);
					}
				}
			});
		}
		return true;
	}

	// ================================================================ X: the dash, the swing and the pull

	private static void pressX(ServerPlayer p, Run r, long now) {
		if (r.xHook) {
			return;
		}
		if (Rings.peek(p).shape(RingShape.PULL) != null) {
			Rings.end(p, RingShape.PULL); // the wheel's hook: X lets go
			return;
		}
		r.xDown = now;
		RingShape c = Rings.peek(p).construct();
		if (c != null && c.kind() != RingShape.BRIDGE && c.kind() != RingShape.LADDER && c.kind() != RingShape.LAUNCHER && Rings.free(p) < ShangTable.CHAIN_NEED) {
			RingConstructs.putAway(p);
			dash(p);
			r.xDown = 0;
			return;
		}
		RingHook.Hook h = Rings.free(p) >= ShangTable.CHAIN_NEED ? RingHook.find(p) : null;
		if (h == null) {
			dash(p);
			r.xDown = 0;
			return;
		}
		hook(p, h);
		r.xHook = true;
	}

	/** Throws the hook: the chain is taut when it lands, {@code val} ticks later. */
	static void hook(ServerPlayer p, RingHook.Hook h) {
		long now = ShangChi.now(p);
		List<Integer> rings = Rings.take(p, ShangTable.CHAIN_RINGS, 0);
		int fly = RingHook.flight(h.pos().distanceTo(p.getEyePosition()));
		Rings.form(p, new RingShape(h.pull() ? RingShape.PULL : RingShape.SWING, now, h.pull() ? now + 70 : 0, h.pos(), Vec3.ZERO, -1, fly, rings.size()), rings, 0);
		ShangChi.anim(p, ShangAnim.HOOK);
		ShangChi.sound(p, SoundEvents.CHAIN_BREAK, 0.8f, 1.5f);
		later(p, fly, () -> {
			if (Rings.peek(p).shape(h.pull() ? RingShape.PULL : RingShape.SWING) != null) {
				ShangChi.sound(p.serverLevel(), h.pos(), SoundEvents.CHAIN_HIT, 1f, 0.8f);
				ShangChi.sound(p, SoundEvents.CHAIN_PLACE, 0.7f, 0.7f);
				ShangChi.flash(p, h.pos(), 0.25f);
			}
		});
	}

	private static void releaseX(ServerPlayer p, Run r, long now) {
		if (r.xDown <= 0) {
			return;
		}
		boolean tap = now - r.xDown < ShangTable.TAP_TICKS;
		r.xDown = 0;
		r.xHook = false;
		if (Rings.peek(p).shape(RingShape.SWING) != null || Rings.peek(p).shape(RingShape.PULL) != null) {
			Rings.end(p, RingShape.SWING);
			Rings.end(p, RingShape.PULL);
			if (!tap) {
				ShangChi.sound(p, SoundEvents.CHAIN_PLACE, 0.6f, 1.5f);
			}
		}
		if (tap) {
			dash(p);
		}
	}

	/** The chain that holds him: gone when its block is, when it is stretched too far, or when the pull has arrived. */
	private static void chain(ServerPlayer p, Run r, long now) {
		RingShape s = Rings.peek(p).shape(RingShape.SWING);
		boolean pull = s == null;
		if (pull) {
			s = Rings.peek(p).shape(RingShape.PULL);
		}
		if (s == null) {
			if (r.xHook) {
				r.xHook = false;
				r.xDown = 0;
			}
			return;
		}
		double dist = s.a().distanceTo(p.getEyePosition());
		boolean hooked = now - s.at() >= s.val();
		if (dist > ShangTable.HOOK_RANGE + 12 || hooked && now % 5 == 0 && !RingHook.holds(p, s.a()) || pull && hooked && dist < 2.0 || p.isPassenger() || p.isSleeping()) {
			Rings.end(p, s.kind());
			r.xHook = false;
			r.xDown = 0;
		}
	}

	static boolean dash(ServerPlayer p) {
		if (ShangChi.cooldown(p, ShangAbilityManager.DASH) > 0) {
			return false;
		}
		boolean wind = ShangChi.wind(p);
		Run r = run(p);
		long now = ShangChi.now(p);
		ShangChi.cool(p, ShangAbilityManager.DASH, wind ? ShangTable.DASH_CD_WIND : ShangTable.DASH_CD_FIST);
		ShangChi.anim(p, ShangAnim.DASH);
		Vec3 look = p.getLookAngle();
		Vec3 v = look.y > 0.75 ? new Vec3(look.x * 0.7, 1.15, look.z * 0.7)
				: RingPaths.flat(p).scale(wind ? 1.75 : 1.45).add(0, Math.max(p.onGround() ? 0.18 : 0.12, look.y * 0.9), 0);
		// two rings open behind him and he bursts out of them
		List<Integer> two = ShangChi.ringed(p) ? Rings.take(p, 2, 0) : List.of();
		r.noFall = true;
		Vec3 at = p.position().add(0, 1.0, 0), dir = v.normalize();
		for (int k = 0; k < two.size(); k++) {
			Rings.place(p, two.get(k), 0, 7 + k * 2, at.add(dir.scale(0.3 + k * 1.3)), dir, 0.95f - k * 0.15f);
		}
		AbilityHelpers.launchSelf(p, v);
		r.dashHit.clear();
		r.dashUntil = now + 8;
		r.safeUntil = Math.max(r.safeUntil, now + (wind ? 10 : 5));
		ShangChi.sound(p, SoundEvents.BREEZE_JUMP, 0.8f, 1.2f);
		p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.4, p.getZ(), 8, 0.3, 0.2, 0.3, 0.03);
		return true;
	}

	// ================================================================ Shift+X: Ring Steps

	static boolean steps(ServerPlayer p) {
		if (ShangChi.stepping(p)) {
			run(p).kick = true; // pressed again: the kick now
			return true;
		}
		if (!ready(p, ShangAbilityManager.STEPS)) {
			return false;
		}
		long now = ShangChi.now(p);
		ShangChi.cool(p, ShangAbilityManager.STEPS, ShangTable.STEPS_CD);
		ShangChi.edit(p, s -> {
			s.stepsUntil = now + ShangTable.STEPS_TICKS;
			s.anim = ShangAnim.STEPS;
			s.animAt = now;
			s.foughtAt = now;
		});
		run(p).nextStep = now;
		run(p).kick = false;
		AbilityHelpers.launchSelf(p, RingPaths.flat(p).scale(0.5).add(0, 0.62, 0));
		return true;
	}

	private static void stepsTick(ServerPlayer p, Run r, long now) {
		long until = ShangChi.state(p).stepsUntil;
		if (now >= r.nextStep && now < until) {
			// a ring under each foot as it comes down, in turn
			r.nextStep = now + 5;
			List<Integer> one = Rings.take(p, 1, 0);
			if (!one.isEmpty()) {
				boolean right = (now - ShangChi.state(p).animAt) / 5 % 2 == 0;
				Vec3 v = p.getDeltaMovement();
				Vec3 at = p.position().add(v.x * 3, -0.12, v.z * 3).add(RingPaths.side(RingPaths.flat(p)).scale(right ? 0.16 : -0.16));
				Rings.place(p, one.get(0), 0, 9, at, new Vec3(0, 1, 0), 0.42f);
			}
			ShangChi.sound(p, SoundEvents.AMETHYST_BLOCK_STEP, 0.8f, 1.2f);
		}
		boolean landed = p.onGround() && now - ShangChi.state(p).animAt > 6;
		LivingEntity e = r.kick || now >= until ? target(p, 9) : null;
		if (r.kick || now >= until || landed) {
			ShangChi.edit(p, s -> s.stepsUntil = 0L);
			r.kick = false;
			if (landed) {
				ShangChi.stopAnim(p, ShangAnim.STEPS);
				return;
			}
			flyingKick(p, e);
		}
	}

	/** Heel first, down the crosshair (or at the enemy under it). */
	private static void flyingKick(ServerPlayer p, LivingEntity e) {
		Run r = run(p);
		ShangChi.anim(p, ShangAnim.KICK);
		Vec3 d = e != null ? e.position().add(0, e.getBbHeight() * 0.6, 0).subtract(p.position().add(0, 0.6, 0)).normalize() : p.getLookAngle();
		AbilityHelpers.launchSelf(p, d.scale(1.5).add(0, e == null ? 0.1 : 0.06, 0));
		r.safeUntil = ShangChi.now(p) + 12;
		r.noFall = true;
		ShangChi.sound(p, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.8f, 1.4f);
		kickThrough(p, d, ShangTable.KICK, 11);
	}

	/** For {@code ticks} his heel hits whatever is in front of it, each once; he springs off the first. */
	static void kickThrough(ServerPlayer p, Vec3 d, float damage, int ticks) {
		Set<Integer> hit = new HashSet<>();
		for (int t = 1; t <= ticks; t++) {
			later(p, t, () -> {
				for (LivingEntity x : HeroTargets.harmable(p.level(), p, p.getBoundingBox().inflate(0.9).move(p.getLookAngle().scale(0.7)))) {
					if (hit.add(x.getId()) && ShangChi.hit(p, x, damage)) {
						push(x, d, 1.5, 0.35);
						ShangChi.sound(p, SoundEvents.PLAYER_ATTACK_CRIT, 1.2f, 0.7f);
						if (hit.size() == 1) {
							AbilityHelpers.launchSelf(p, new Vec3(-d.x * 0.25, 0.42, -d.z * 0.25)); // off its chest
						}
					}
				}
			});
		}
	}

	// ================================================================ C, Shift+C

	static boolean counter(ServerPlayer p) {
		if (!ready(p, ShangAbilityManager.COUNTER)) {
			return false;
		}
		ShangChi.cool(p, ShangAbilityManager.COUNTER, ShangTable.COUNTER_CD);
		ShangChi.anim(p, ShangAnim.COUNTER);
		ShangChi.edit(p, s -> s.counterUntil = ShangChi.now(p) + ShangTable.COUNTER_WINDOW);
		ShangChi.sound(p, ShangChi.ringed(p) ? SoundEvents.CHAIN_PLACE : SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.6f, 1.2f);
		return true;
	}

	private static void throwOver(ServerPlayer p, LivingEntity e) {
		ShangChi.edit(p, s -> s.counterUntil = 0L);
		ShangChi.anim(p, ShangAnim.THROW_OVER);
		run(p).safeUntil = ShangChi.now(p) + 10;
		ShangChi.sound(p, SoundEvents.SHIELD_BLOCK, 1f, 1.3f);
		later(p, ShangAnim.hit(ShangAnim.THROW_OVER), () -> throwDown(p, e, ShangChi.ringed(p) ? ShangTable.COUNTER : ShangTable.BASE_COUNTER));
	}

	static void throwDown(ServerPlayer p, LivingEntity e, float damage) {
		if (e.isAlive() && e.distanceTo(p) < 12) {
			ShangChi.hit(p, e, damage);
			if (ShangChi.canHold(p, e)) {
				push(e, p.getLookAngle().scale(-1), 1.5, 0.7); // over his shoulder
				e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 3, true, false, false));
			}
			ShangChi.sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.8f);
		}
	}

	static boolean shield(ServerPlayer p) {
		if (!ready(p, ShangAbilityManager.SHIELD)) {
			return false;
		}
		long now = ShangChi.now(p);
		ShangChi.cool(p, ShangAbilityManager.SHIELD, ShangTable.SHIELD_CD);
		ShangChi.anim(p, ShangAnim.SHIELD);
		List<Integer> rings = Rings.take(p, 10, 0);
		Rings.form(p, new RingShape(RingShape.SHIELD, now, now + ShangTable.SHIELD_TICKS, Vec3.ZERO, Vec3.ZERO, -1, 0f, rings.size()), rings, 0);
		ShangChi.sound(p, SoundEvents.CHAIN_BREAK, 1f, 0.8f);
		return true;
	}

	/** Whatever flies at the front of the shield goes back where it came from, his now. */
	private static void deflect(ServerPlayer p) {
		Vec3 look = p.getLookAngle(), eye = p.getEyePosition();
		for (Projectile a : p.level().getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(4), a -> a.getOwner() != p && !a.isRemoved())) {
			Vec3 to = a.position().subtract(eye), v = a.getDeltaMovement();
			if (v.lengthSqr() < 0.01 || v.dot(to) > 0 || to.normalize().dot(look) < 0.2 || a.getOwner() instanceof net.minecraft.world.entity.player.Player q && !HeroTargets.canHarm(p, q)) {
				continue;
			}
			Vec3 back = a.getOwner() != null ? a.getOwner().getEyePosition().subtract(a.position()).normalize() : look;
			a.setOwner(p);
			a.setDeltaMovement(back.scale(Math.max(1.2, v.length() * 1.2)));
			a.hurtMarked = true;
			a.hasImpulse = true;
			ShangChi.sound(p, SoundEvents.TRIDENT_HIT_GROUND, 0.9f, 1.6f);
			p.serverLevel().sendParticles(ParticleTypes.CRIT, a.getX(), a.getY(), a.getZ(), 8, 0.1, 0.1, 0.1, 0.3);
		}
	}

	// ================================================================ hits he takes

	/** The counter, the guard and the shield, the moments nothing touches him, his own landings. The rest is {@link ShangChi#damageTaken}. */
	static boolean allowDamage(LivingEntity victim, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.IS_FALL) && RingConstructs.launched(victim)) {
			return false;
		}
		if (!(victim instanceof ServerPlayer p) || !ShangChi.hasPower(p) || com.projecthero.mod.combat.HeroToughness.bypasses(source)) {
			return true;
		}
		long now = ShangChi.now(p);
		Run r = run(p);
		if (source.is(DamageTypeTags.IS_FALL)) {
			return !r.noFall; // a jump off a roof hurts him as it does a Super Soldier; coming out of a swing or a leap doesn't
		}
		if (r.safeUntil > now && source.getEntity() != null) {
			return false;
		}
		LivingEntity attacker = source.getEntity() instanceof LivingEntity le && le != p ? le : null;
		boolean shot = source.getDirectEntity() instanceof Projectile;
		if (attacker != null && ShangChi.state(p).counterUntil > now) {
			if (shot) {
				ShangChi.sound(p, SoundEvents.SHIELD_BLOCK, 1f, 1.5f);
			} else {
				throwOver(p, attacker);
			}
			return false;
		}
		if (Rings.peek(p).shape(RingShape.SHIELD) != null && inFrontOf(p, source)) {
			ShangChi.sound(p, SoundEvents.SHIELD_BLOCK, 0.8f, 1.2f);
			return !shot && com.projecthero.mod.combat.HeroToughness.cut(p, source, amount, 1f - ShangTable.SHIELD_CUT);
		}
		if (r.guardUntil > now && inFrontOf(p, source)) {
			ShangChi.sound(p, SoundEvents.SHIELD_BLOCK, 0.6f, 0.8f);
			return com.projecthero.mod.combat.HeroToughness.cut(p, source, amount, (1f - ShangTable.GUARD_CUT) * ShangChi.damageTaken(p));
		}
		if (shot && ShangChi.wind(p) && r.dodgeAt <= now) {
			// Wind: now and then he is simply not where the arrow goes
			r.dodgeAt = now + 6 * ShangTable.S;
			Vec3 side = RingPaths.side(p.getLookAngle()).scale(p.getRandom().nextBoolean() ? 0.5 : -0.5);
			AbilityHelpers.launchSelf(p, p.getDeltaMovement().add(side.x, 0.08, side.z));
			ShangChi.sound(p, SoundEvents.BREEZE_JUMP, 0.5f, 1.6f);
			return false;
		}
		return true;
	}

	private static boolean inFrontOf(ServerPlayer p, DamageSource source) {
		Vec3 at = source.getSourcePosition();
		if (at == null) {
			return false;
		}
		Vec3 d = at.subtract(p.position());
		return new Vec3(d.x, 0, d.z).normalize().dot(RingPaths.flat(p)) > 0.1;
	}

	// ================================================================ helpers

	static void push(LivingEntity e, Vec3 dir, double strength, double lift) {
		Vec3 d = new Vec3(dir.x, 0, dir.z);
		d = d.lengthSqr() < 1.0e-6 ? Vec3.ZERO : d.normalize().scale(strength);
		double keep = 1.0 - Math.min(1.0, e.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
		// in place of the blow's own knockback, so each move throws exactly as far as it says
		Vec3 v = e.getDeltaMovement();
		e.setDeltaMovement(Mth.lerp(keep, v.x, d.x), Mth.lerp(keep, v.y, lift), Mth.lerp(keep, v.z, d.z));
		e.hasImpulse = true;
		e.hurtMarked = true;
	}

	static Vec3 aim(ServerPlayer p, double range) {
		Vec3 eye = p.getEyePosition();
		LivingEntity e = target(p, range);
		return e != null ? e.getBoundingBox().getCenter().add(p.getLookAngle().scale(1.5)) : eye.add(p.getLookAngle().scale(range));
	}

	/** The harmable creature under the crosshair (a little forgiving), or null. */
	static LivingEntity target(ServerPlayer p, double range) {
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		Vec3 end = Rings.stop(p, eye, eye.add(look.scale(range)));
		double best = Double.MAX_VALUE;
		LivingEntity out = null;
		for (LivingEntity e : HeroTargets.harmable(p.level(), p, new AABB(eye, end).inflate(1.5))) {
			var hit = e.getBoundingBox().inflate(0.45).clip(eye, end);
			double d = e.getBoundingBox().inflate(0.45).contains(eye) ? 0 : hit.map(eye::distanceToSqr).orElse(Double.MAX_VALUE);
			if (d < best) {
				best = d;
				out = e;
			}
		}
		return out;
	}

	static List<LivingEntity> inFront(ServerPlayer p, double reach, double cos) {
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(reach), e -> {
			if (!HeroTargets.canHarm(p, e)) {
				return false;
			}
			Vec3 near = new Vec3(Math.max(e.getBoundingBox().minX, Math.min(eye.x, e.getBoundingBox().maxX)),
					Math.max(e.getBoundingBox().minY, Math.min(eye.y, e.getBoundingBox().maxY)), Math.max(e.getBoundingBox().minZ, Math.min(eye.z, e.getBoundingBox().maxZ)));
			Vec3 d = near.subtract(eye), c = e.getBoundingBox().getCenter().subtract(eye);
			return d.length() <= reach && (d.length() < 0.8 || c.normalize().dot(look) > cos || d.normalize().dot(look) > cos) && p.hasLineOfSight(e);
		});
	}

	private static Vec3 rotate(Vec3 v, double degrees) {
		return v.yRot((float) Math.toRadians(-degrees));
	}
}
