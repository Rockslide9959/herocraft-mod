package com.projecthero.mod.saiyan.kit;

import static com.projecthero.mod.saiyan.kit.SaiyanKit.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanUltraInstinct;
import com.projecthero.mod.saiyan.kit.SaiyanKit.Run;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 the forms' signature moves, each on Shift+Z in its form (Base keeps the Solar Flare). User-approved table:
 * {@code docs/SAIYAN_MOVESET_PROPOSAL.md}. Kaioken Attack, Meteor Smash, Lightning Strike, Dragon Fist, 10x Kamehameha, God Ki
 * Pulse, Final Flash, Blue Kaioken Rush and Auto-Counter (Mastered: longer, more counters). The two beams run through the
 * Kamehameha's code ({@link SaiyanKitKi#tickBeam}) with their own size, damage and colour, so they clash like it.
 */
public final class SaiyanKitSignature {
	private SaiyanKitSignature() {
	}

	public static final String KAIOKEN_ATTACK = "kaioken_attack", METEOR_SMASH = "meteor_smash", LIGHTNING = "lightning_strike",
			DRAGON_FIST = "dragon_fist", TEN_X = "ten_x_kamehameha", GOD_PULSE = "god_pulse", FINAL_FLASH = "final_flash",
			BLUE_RUSH = "blue_kaioken_rush", COUNTER = "auto_counter", COUNTER_MASTERED = "auto_counter_mastered";
	public static final String[] IDS = { KAIOKEN_ATTACK, METEOR_SMASH, LIGHTNING, DRAGON_FIST, TEN_X, GOD_PULSE, FINAL_FLASH, BLUE_RUSH, COUNTER,
			COUNTER_MASTERED };

	// the numbers (damage at 0% and 100% Power, cooldowns in ticks)
	public static final float[] KAIOKEN_ATTACK_DMG = { 22f, 44f }, METEOR_SMASH_DMG = { 26f, 52f }, LIGHTNING_DMG = { 28f, 56f },
			DRAGON_FIST_DMG = { 40f, 80f }, TEN_X_DMG = { 45f, 90f }, GOD_PULSE_DMG = { 20f, 40f }, FINAL_FLASH_DMG = { 45f, 90f },
			BLUE_RUSH_DMG = { 14f, 28f }, COUNTER_DMG = { 16f, 32f };
	public static final int KAIOKEN_ATTACK_CD = 200, METEOR_SMASH_CD = 240, LIGHTNING_CD = 240, DRAGON_FIST_CD = 400, TEN_X_CD = 500,
			GOD_PULSE_CD = 300, FINAL_FLASH_CD = 500, BLUE_RUSH_CD = 240, COUNTER_CD = 300;
	public static final double KAIOKEN_ATTACK_REACH = 10.0, KAIOKEN_ATTACK_WIDTH = 1.0, METEOR_SMASH_REACH = 12.0, METEOR_SMASH_SPLASH = 3.0,
			LIGHTNING_REACH = 24.0, LIGHTNING_JUMP = 5.0, DRAGON_FIST_REACH = 16.0, GOD_PULSE_RADIUS = 8.0, BLUE_RUSH_REACH = 12.0;
	public static final int LIGHTNING_JUMPS = 3, BLUE_RUSH_STRIKES = 3, BLUE_RUSH_GAP = 4;
	public static final float GOD_PULSE_HEAL = 4f;
	public static final int COUNTER_TICKS = 60, COUNTER_MASTERED_TICKS = 80, COUNTER_HITS = 5, COUNTER_MASTERED_HITS = 8;
	public static final double COUNTER_REACH = 8.0;
	/** The 10x: fires at once, 40 blocks, red. Final Flash: up to 2 s charging, 50 blocks at full, gold. */
	public static final double TEN_X_RANGE = 40.0, TEN_X_WIDTH = 1.6, FINAL_FLASH_RANGE = 30.0, FINAL_FLASH_RANGE_CHARGE = 20.0, FINAL_FLASH_WIDTH = 1.8;
	public static final int FINAL_FLASH_CHARGE = 40;
	public static final int TEN_X_COLOR = 0xFF4A32, FINAL_FLASH_COLOR = 0xFFE066, KAIOKEN_COLOR = 0xFF3030, GOD_COLOR = 0xFF3C50;

	/** The move on Shift+Z in this form (Base and the apes: the Solar Flare / none). */
	public static String idFor(SaiyanForm f) {
		return switch (f) {
			case KAIOKEN_1, KAIOKEN_2, KAIOKEN_3 -> KAIOKEN_ATTACK;
			case SSJ, SSJ_FULL -> METEOR_SMASH;
			case SSJ2 -> LIGHTNING;
			case SSJ3 -> DRAGON_FIST;
			case SSJ4 -> TEN_X;
			case SSG -> GOD_PULSE;
			case SSB -> FINAL_FLASH;
			case SSB_KAIOKEN -> BLUE_RUSH;
			case UI_SIGN -> COUNTER;
			case MASTERED_UI -> COUNTER_MASTERED;
			default -> FLARE;
		};
	}

	public static boolean is(String id) {
		for (String s : IDS) {
			if (s.equals(id)) {
				return true;
			}
		}
		return false;
	}

	public static boolean beam(String id) {
		return TEN_X.equals(id) || FINAL_FLASH.equals(id);
	}

	public static int maxCooldown(String id) {
		return switch (id) {
			case KAIOKEN_ATTACK -> KAIOKEN_ATTACK_CD;
			case METEOR_SMASH -> METEOR_SMASH_CD;
			case LIGHTNING -> LIGHTNING_CD;
			case DRAGON_FIST -> DRAGON_FIST_CD;
			case TEN_X -> TEN_X_CD;
			case GOD_PULSE -> GOD_PULSE_CD;
			case FINAL_FLASH -> FINAL_FLASH_CD;
			case BLUE_RUSH -> BLUE_RUSH_CD;
			default -> COUNTER_CD;
		};
	}

	/** A key went down for one of these moves (cooldown and busy already checked). */
	static void press(ServerPlayer p, String id) {
		switch (id) {
			case KAIOKEN_ATTACK -> kaiokenAttack(p);
			case METEOR_SMASH -> meteorSmash(p);
			case LIGHTNING -> lightning(p);
			case DRAGON_FIST -> dragonFist(p);
			case TEN_X, FINAL_FLASH -> SaiyanKitKi.beamStart(p, id);
			case GOD_PULSE -> godPulse(p);
			case BLUE_RUSH -> blueRush(p);
			case COUNTER, COUNTER_MASTERED -> counterStance(p, id);
			default -> {
			}
		}
	}

	/** Every tick of a running signature move; false if it isn't one. */
	static boolean tick(ServerPlayer p, Run r, long age) {
		switch (r.id) {
			case METEOR_SMASH -> tickMeteorSmash(p, r, age);
			case DRAGON_FIST -> tickDragonFist(p, r, age);
			case BLUE_RUSH -> tickBlueRush(p, r, age);
			case COUNTER, COUNTER_MASTERED -> {
				if (age >= (COUNTER.equals(r.id) ? COUNTER_TICKS : COUNTER_MASTERED_TICKS) || r.hits >= counterHits(r.id)) {
					end(p, r);
				}
			}
			case TEN_X, FINAL_FLASH -> SaiyanKitKi.tickBeam(p, r, p.level().getGameTime());
			default -> {
				return false;
			}
		}
		return true;
	}

	// ---------------------------------------------------------------- Kaioken Attack

	/** A red streak 10 blocks straight ahead, through everyone in the line, each hit once. */
	private static void kaiokenAttack(ServerPlayer p) {
		cooldown(p, KAIOKEN_ATTACK);
		Vec3 from = p.position();
		Vec3 look = p.getLookAngle();
		Vec3 dir = new Vec3(look.x, Math.max(-0.4, Math.min(0.4, look.y)), look.z).normalize();
		Vec3 to = from;
		for (double d = 0.5; d <= KAIOKEN_ATTACK_REACH; d += 0.5) {
			Vec3 at = from.add(dir.scale(d));
			if (!SaiyanKitMelee.clear(p, at)) {
				break;
			}
			to = at;
		}
		Vec3 mid = new Vec3(0, p.getBbHeight() * 0.5, 0);
		float dmg = damage(p, KAIOKEN_ATTACK_DMG);
		for (LivingEntity e : along(p, from.add(mid), to.add(mid), KAIOKEN_ATTACK_WIDTH)) {
			if (strike(p, e, from, dmg, 0.8, 0.25, true, true)) {
				impact(p, e, 1.2f);
			}
		}
		begin(p, KAIOKEN_ATTACK, true);
		anim(p, ANIM_DASH);
		ghost(p, from, to, KAIOKEN_COLOR);
		p.teleportTo(to.x, to.y, to.z);
		AbilityHelpers.launchSelf(p, Vec3.ZERO);
		fallSafe(p);
		sound(p, SaiyanKitSounds.VANISH, 0.6f, 0.8f);
		sound(p, SaiyanKitSounds.FINISHER, 0.7f, 1.1f);
	}

	// ---------------------------------------------------------------- Meteor Smash

	private static void meteorSmash(ServerPlayer p) {
		LivingEntity t = target(p, METEOR_SMASH_REACH);
		if (t == null) {
			say(p, "message.projecthero.saiyan.kit.no_target");
			return;
		}
		cooldown(p, METEOR_SMASH);
		Run r = begin(p, METEOR_SMASH, true);
		r.target = t;
		Vec3 from = p.position();
		Vec3 above = t.position().add(0, t.getBbHeight() + 1.6, 0);
		anim(p, ANIM_LEAP);
		ghost(p, from, above, hitColor(Saiyan.form(p)));
		p.teleportTo(above.x, above.y, above.z);
		AbilityHelpers.launchSelf(p, Vec3.ZERO);
		fallSafe(p);
		sound(p, SaiyanKitSounds.WHOOSH, 0.7f, 0.9f);
	}

	private static void tickMeteorSmash(ServerPlayer p, Run r, long age) {
		p.resetFallDistance();
		AbilityHelpers.launchSelf(p, Vec3.ZERO);
		if (age == 2) {
			anim(p, ANIM_SMASH);
		}
		if (age == 5) {
			LivingEntity t = r.target;
			Vec3 at = t != null && t.isAlive() ? t.position() : p.position();
			float dmg = damage(p, METEOR_SMASH_DMG);
			if (t != null && strike(p, t, p.position(), dmg, 0.6, -0.6, true, true)) {
				impact(p, t, 1.6f);
			}
			for (LivingEntity e : around(p, at, METEOR_SMASH_SPLASH)) {
				if (e != t && HeroTargets.isHostile(p, e) && strike(p, e, at, dmg * 0.5f, 0.9, 0.3, false)) {
					impact(p, e, 0.8f);
				}
			}
			fxAt(level(p), at, SaiyanKitFxPayload.SHOCKWAVE, p.getId(), at, Vec3.ZERO, (float) METEOR_SMASH_SPLASH, hitColor(Saiyan.form(p)), 0);
			p.teleportTo(at.x, at.y, at.z);
			sound(p, SaiyanKitSounds.PUNCH_HEAVY, 0.9f, 0.8f);
		}
		if (age >= 9) {
			end(p, r);
			fallSafe(p);
		}
	}

	// ---------------------------------------------------------------- Lightning Strike

	private static void lightning(ServerPlayer p) {
		LivingEntity t = target(p, LIGHTNING_REACH);
		if (t == null) {
			say(p, "message.projecthero.saiyan.kit.no_target");
			return;
		}
		cooldown(p, LIGHTNING);
		begin(p, LIGHTNING, true);
		anim(p, ANIM_FLARE);
		float dmg = damage(p, LIGHTNING_DMG);
		Vec3 c = centre(t);
		fx(p, SaiyanKitFxPayload.LIGHTNING, t.getId(), c.add(0, 14, 0), c, 1.6f, 0xBFE6FF, 0);
		strike(p, t, c, dmg, 0.3, 0.0, false);
		impact(p, t, 1.4f);
		List<LivingEntity> near = around(p, c, LIGHTNING_JUMP);
		near.removeIf(e -> e == t || !HeroTargets.isHostile(p, e));
		near.sort(Comparator.comparingDouble(e -> e.distanceToSqr(t)));
		for (LivingEntity e : near.subList(0, Math.min(LIGHTNING_JUMPS, near.size()))) {
			fx(p, SaiyanKitFxPayload.LIGHTNING, e.getId(), c, centre(e), 1f, 0x9FD8FF, 0);
			strike(p, e, c, dmg * 0.5f, 0.2, 0.0, false);
		}
		soundAt(level(p), c, net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER, 0.7f, 1.3f);
	}

	// ---------------------------------------------------------------- Dragon Fist

	private static void dragonFist(ServerPlayer p) {
		cooldown(p, DRAGON_FIST);
		Run r = begin(p, DRAGON_FIST, true);
		r.dir = p.getLookAngle();
		anim(p, ANIM_DRAGON_FIST);
		fx(p, SaiyanKitFxPayload.TRAIL, p.getId(), Vec3.ZERO, Vec3.ZERO, 1f, 0xFFC832, 10);
		sound(p, SaiyanKitSounds.WHOOSH, 0.7f, 0.85f);
		fallSafe(p);
	}

	private static void tickDragonFist(ServerPlayer p, Run r, long age) {
		p.resetFallDistance();
		if (age < 4) {
			AbilityHelpers.launchSelf(p, r.dir.scale(0.9));
			return;
		}
		AbilityHelpers.launchSelf(p, Vec3.ZERO);
		if (age == 5) {
			SaiyanKitMelee.dragonFist(p, null, damage(p, DRAGON_FIST_DMG), 0f, DRAGON_FIST_REACH);
		}
		if (age >= 10) {
			end(p, r);
			fallSafe(p);
		}
	}

	// ---------------------------------------------------------------- God Ki Pulse

	private static void godPulse(ServerPlayer p) {
		cooldown(p, GOD_PULSE);
		begin(p, GOD_PULSE, true);
		anim(p, ANIM_KIAI);
		Vec3 at = p.position();
		shockwave(p, (float) GOD_PULSE_RADIUS, GOD_COLOR);
		float dmg = damage(p, GOD_PULSE_DMG);
		for (LivingEntity e : around(p, at.add(0, 1, 0), GOD_PULSE_RADIUS)) {
			if (HeroTargets.isHostile(p, e)) {
				if (strike(p, e, at, dmg, 1.0, 0.25, false)) {
					impact(p, e, 1f);
				}
			}
		}
		p.heal(GOD_PULSE_HEAL);
		for (Player ally : p.level().getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(GOD_PULSE_RADIUS))) {
			if (ally != p && ally.isAlive() && !ally.isSpectator() && !HeroTargets.isHostile(p, ally)) {
				ally.heal(GOD_PULSE_HEAL);
			}
		}
		sound(p, SaiyanKitSounds.BLAST, 0.8f, 0.7f);
	}

	// ---------------------------------------------------------------- Blue Kaioken Rush

	private static void blueRush(ServerPlayer p) {
		List<LivingEntity> foes = around(p, p.position(), BLUE_RUSH_REACH);
		foes.removeIf(e -> !HeroTargets.isHostile(p, e));
		if (foes.isEmpty()) {
			LivingEntity t = target(p, BLUE_RUSH_REACH);
			if (t != null) {
				foes.add(t);
			}
		}
		if (foes.isEmpty()) {
			say(p, "message.projecthero.saiyan.kit.no_target");
			return;
		}
		foes.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
		cooldown(p, BLUE_RUSH);
		Run r = begin(p, BLUE_RUSH, true);
		r.targets = new ArrayList<>(foes.subList(0, Math.min(BLUE_RUSH_STRIKES, foes.size())));
		fallSafe(p);
	}

	private static void tickBlueRush(ServerPlayer p, Run r, long age) {
		p.resetFallDistance();
		AbilityHelpers.launchSelf(p, Vec3.ZERO);
		if (age % BLUE_RUSH_GAP == 0 && r.stage < BLUE_RUSH_STRIKES) {
			int n = r.stage++;
			LivingEntity t = null;
			for (int k = 0; k < r.targets.size() && t == null; k++) {
				LivingEntity c = r.targets.get((n + k) % r.targets.size());
				if (c.isAlive() && c.level() == p.level()) {
					t = c;
				}
			}
			if (t != null) {
				Vec3 from = p.position();
				Vec3 away = from.subtract(t.position());
				away = new Vec3(away.x, 0, away.z);
				away = away.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : away.normalize();
				Vec3 spot = t.position().add(away.scale(t.getBbWidth() * 0.5 + 0.9));
				if (!SaiyanKitMelee.clear(p, spot)) {
					spot = from;
				}
				ghost(p, from, spot, 0x5AB0FF);
				p.teleportTo(spot.x, spot.y, spot.z);
				Vec3 d = centre(t).subtract(p.getEyePosition());
				float yaw = (float) (Math.toDegrees(Math.atan2(-d.x, d.z)));
				p.setYRot(yaw);
				p.setYHeadRot(yaw);
				anim(p, n % 2 == 0 ? ANIM_JAB_R : ANIM_HOOK);
				t.invulnerableTime = 0;
				if (strike(p, t, spot, damage(p, BLUE_RUSH_DMG), n == BLUE_RUSH_STRIKES - 1 ? 1.4 : 0.3, 0.1, true, n == BLUE_RUSH_STRIKES - 1)) {
					impact(p, t, 1.2f);
				}
				sound(p, SaiyanKitSounds.PUNCH_HEAVY, 0.6f, 1.0f + n * 0.08f);
			}
		}
		if (age >= BLUE_RUSH_GAP * BLUE_RUSH_STRIKES + 2) {
			end(p, r);
			fallSafe(p);
		}
	}

	// ---------------------------------------------------------------- Auto-Counter

	static int counterHits(String id) {
		return COUNTER.equals(id) ? COUNTER_HITS : COUNTER_MASTERED_HITS;
	}

	private static void counterStance(ServerPlayer p, String id) {
		cooldown(p, id);
		begin(p, id, false);
		anim(p, ANIM_COUNTER);
		shockwave(p, 2.5f, SaiyanUltraInstinct.SILVER);
		sound(p, com.projecthero.mod.saiyan.SaiyanSounds.UI_DODGE, 0.7f, 0.8f);
	}

	/**
	 * From {@code SaiyanDamage.allowDamage}: in the Auto-Counter stance, a hit or projectile aimed at the Saiyan misses and the one who
	 * sent it is struck back (blinking to them within 8 blocks). True if the hit is cancelled.
	 */
	public static boolean autoCounter(ServerPlayer p, DamageSource source) {
		Run r = RUNS.get(p.getUUID());
		if (r == null || !(COUNTER.equals(r.id) || COUNTER_MASTERED.equals(r.id)) || !SaiyanUltraInstinct.aimed(source, p)) {
			return false;
		}
		if (r.hits >= counterHits(r.id)) {
			return false;
		}
		long now = p.level().getGameTime();
		if (r.fired == now) {
			return true; // the same blow arriving twice in a tick: dodged with the first
		}
		r.fired = now;
		r.hits++;
		Vec3 from = p.position();
		SaiyanKit.ghost(p, from, from, SaiyanUltraInstinct.SILVER);
		if (source.getEntity() instanceof LivingEntity foe && foe.isAlive() && foe.distanceTo(p) <= COUNTER_REACH + foe.getBbWidth()) {
			Vec3 spot = from;
			if (foe.distanceTo(p) > 2.5 + foe.getBbWidth() * 0.5) {
				Vec3 back = foe.position().subtract(foe.getLookAngle().multiply(1, 0, 1).normalize().scale(foe.getBbWidth() * 0.5 + 0.9));
				if (SaiyanKitMelee.clear(p, back)) {
					spot = back;
					p.teleportTo(back.x, back.y, back.z);
				}
			}
			anim(p, ANIM_COUNTER);
			foe.invulnerableTime = 0;
			if (strike(p, foe, spot, damage(p, COUNTER_DMG), 0.6, 0.15, true)) {
				impact(p, foe, 1.0f);
			}
			sound(p, SaiyanKitSounds.PUNCH_HEAVY, 0.6f, 1.2f);
		} else {
			SaiyanKit.sway(p, p.getRandom().nextBoolean());
		}
		sound(p, com.projecthero.mod.saiyan.SaiyanSounds.UI_DODGE, 0.5f, 1.1f);
		return true;
	}

	/** Counters left in a running stance, or -1 with none (tests, HUD). */
	public static int countersLeft(Player p) {
		Run r = RUNS.get(p.getUUID());
		return r == null || !(COUNTER.equals(r.id) || COUNTER_MASTERED.equals(r.id)) ? -1 : counterHits(r.id) - r.hits;
	}

	// ---------------------------------------------------------------- helpers

	/** The creature the Saiyan aims at within {@code range}: a narrow cone first, then a wide one. */
	private static LivingEntity target(ServerPlayer p, double range) {
		for (double dot : new double[] { 0.95, 0.75 }) {
			for (LivingEntity e : inFront(p, range, dot)) {
				Vec3 c = centre(e);
				if (p.level().clip(new ClipContext(p.getEyePosition(), c, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) {
					return e;
				}
			}
		}
		return null;
	}
}
