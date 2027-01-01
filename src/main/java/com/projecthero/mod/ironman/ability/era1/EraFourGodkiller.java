package com.projecthero.mod.ironman.ability.era1;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.ironman.IronManTargeting;
import com.projecthero.mod.ironman.nanite.NaniteForm;
import com.projecthero.mod.ironman.nanite.Nanites;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Era IV: the Mk XX Godkiller, the last suit (docs/IRONMAN_ERA4_PLAN.md). Its Godshield stores half of what it stops for the
 * Godkiller Beam; lightning charges the suit instead of hurting it. G Titan Fist / Godkiller Beam, X Warp Step / Meteor Dive, C tap Energy
 * Greatsword / hold Reactor Overload, Sneak+C Judgement, V Godshield and Gravity Anchor.
 */
public final class EraFourGodkiller {
	public static final String SUIT = "mark_20";
	public static final String FIST_ID = "e4mk20_titan_fist";
	public static final String BEAM_ID = "e4mk20_godkiller_beam";
	public static final String WARP_ID = "e4mk20_warp_step";
	public static final String DIVE_ID = "e4mk20_meteor_dive";
	public static final String C_ID = "e4mk20_energy_greatsword";
	public static final String OVERLOAD_ID = "e4mk20_reactor_overload";
	public static final String JUDGEMENT_ID = "e4mk20_judgement";

	/** The share of what the Godshield stops that it keeps, and the most it holds. */
	public static final float STORE_SHARE = 0.5f, STORE_MAX = 200f;
	/** What a lightning bolt gives: energy, stored power, and a stronger Judgement for this long. */
	public static final float LIGHTNING_ENERGY = 400f, LIGHTNING_STORE = 40f, LIGHTNING_JUDGEMENT = 1.5f;
	public static final int LIGHTNING_TICKS = 600;

	public static final float FIST_DAMAGE = 48f, FIST_NANITES = 150f, FIST_ENERGY = 26f;
	public static final double FIST_REACH = 7.0, FIST_HALF_ANGLE = 40.0;
	public static final int FIST_TICKS = 18, FIST_HIT_AT = 5, FIST_COOLDOWN_TICKS = 80;

	public static final float BEAM_LEAST = 60f, BEAM_MOST = 200f, BEAM_NANITES = 300f, BEAM_ENERGY = 160f, BEAM_CLASH = 3.0f;
	public static final double BEAM_RANGE = 64.0, BEAM_WIDTH = 1.5;
	public static final int BEAM_CHARGE = 16, BEAM_PULSES = 4, BEAM_EVERY = 5, BEAM_COOLDOWN_TICKS = 800;

	public static final double WARP_RANGE = 24.0;
	public static final float WARP_ENERGY = 30f;
	public static final int WARP_COOLDOWN_TICKS = 80;

	public static final float DIVE_DAMAGE = 50f, DIVE_ENERGY = 40f;
	public static final double DIVE_RADIUS = 9.0;
	public static final int DIVE_UP = 10, DIVE_MAX = 100, DIVE_COOLDOWN_TICKS = 240;

	public static final float SWORD_DAMAGE = 44f, SWORD_ENERGY = 36f, SWORD_NANITES = 100f;
	public static final double SWORD_REACH = 6.0, SWORD_HALF_ANGLE = 75.0, WAVE_RANGE = 16.0, WAVE_STEP = 2.0, WAVE_WIDTH = 2.2;
	public static final int SWORD_TICKS = 18, SWORD_HIT_AT = 5, SWORD_COOLDOWN_TICKS = 150;

	public static final float JUDGEMENT_DAMAGE = 36f, JUDGEMENT_ENERGY = 80f;
	public static final int JUDGEMENT_BOLTS = 5, JUDGEMENT_EVERY = 5, JUDGEMENT_COOLDOWN_TICKS = 400;
	public static final double JUDGEMENT_RANGE = 28.0, JUDGEMENT_SPLASH = 2.5;

	public static final float ANCHOR_ENERGY = 40f;
	public static final double ANCHOR_RANGE = 24.0, ANCHOR_RADIUS = 6.0;
	public static final int ANCHOR_TICKS = 100, ANCHOR_COOLDOWN_TICKS = 360;

	static final DustParticleOptions GOLD = new DustParticleOptions(new org.joml.Vector3f(1f, 0.8f, 0.25f), 1.3f);
	private static final int BEAM_COLOUR = 0xFFD860;

	private static final class S {
		int fist, sword, beam, dive, judgement, anchor;
		float stored, beamDamage;
		long chargedUntil;
		boolean diving;
		Vec3 at = Vec3.ZERO, dir = Vec3.ZERO, anchorAt = Vec3.ZERO;
		final Set<Integer> cut = new HashSet<>();
	}

	private static final Map<UUID, S> PLAYERS = new HashMap<>();

	private EraFourGodkiller() {
	}

	static void init() {
		EraFourHold.key(SUIT, 2, FIST_ID, EraFourGodkiller::fist, GodkillerArsenal.STOMP_ID, GodkillerArsenal::stomp);
		EraOneMk3Moves.tap(BEAM_ID, (p, suit, m) -> beam(p));
		EraOneMk3Moves.tap(WARP_ID, (p, suit, m) -> warp(p));
		EraOneMk3Moves.tap(DIVE_ID, (p, suit, m) -> dive(p));
		EraThreeCommon.registerC(new EraThreeCommon.CKey(SUIT, C_ID, OVERLOAD_ID, C_ID, SWORD_COOLDOWN_TICKS, SWORD_ENERGY, EraFourGodkiller::sword));
	}

	public static void registerSneakC() {
		IronManSneakC.register(SUIT, IronManSneakC.tap(JUDGEMENT_ID, JUDGEMENT_COOLDOWN_TICKS, JUDGEMENT_DAMAGE, Items.LIGHTNING_ROD, JUDGEMENT_ENERGY), (p, pressed) -> {
			if (pressed && judgement(p)) {
				IronManSneakC.wentOff(p, SUIT);
			}
		});
	}

	static void clear() {
		PLAYERS.clear();
	}

	static void forget(ServerPlayer p) {
		PLAYERS.remove(p.getUUID());
	}

	private static S state(ServerPlayer p) {
		return PLAYERS.computeIfAbsent(p.getUUID(), k -> new S());
	}

	private static boolean busy(S s) {
		return s.fist > 0 || s.sword > 0 || s.beam > 0 || s.dive > 0;
	}

	/** Nothing slow is going on, here or in {@link GodkillerArsenal}. */
	static boolean free(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		return (s == null || !busy(s)) && EraFourHold.free(p);
	}

	// ================================================================== what it stores

	/** From the shield: it stopped {@code damage}. */
	static void stopped(ServerPlayer p, float damage) {
		store(p, state(p), damage * STORE_SHARE);
	}

	private static void store(ServerPlayer p, S s, float amount) {
		s.stored = Math.max(0f, Math.min(STORE_MAX, s.stored + amount));
		long pct = Math.round(s.stored / STORE_MAX * 100f);
		EraThreeCommon.flag(p, SUIT, 2, pct <= 0L ? null : pct);
	}

	public static float stored(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		return s == null ? 0f : s.stored;
	}

	/** Damage hook: lightning feeds the whole suit. True = the hit is gone. Public for the gametests. */
	public static boolean drinksLightning(ServerPlayer p, DamageSource source) {
		if (!source.is(DamageTypeTags.IS_LIGHTNING) || !EraFourCommon.wearing(p, SUIT) || Nanites.empty(p, SUIT)) {
			return false;
		}
		S s = state(p);
		if (s.chargedUntil - LIGHTNING_TICKS + 10 > p.level().getGameTime()) {
			return true; // the same bolt strikes for several ticks
		}
		s.chargedUntil = p.level().getGameTime() + LIGHTNING_TICKS;
		IronManEnergy.addEnergy(p, SUIT, LIGHTNING_ENERGY);
		store(p, s, LIGHTNING_STORE);
		p.clearFire();
		Vec3 c = EraOneMk34Access.chest(p);
		p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 40, 0.5, 0.8, 0.5, 0.3);
		EraOneMk34Access.sound(p, IronManSounds.POWER_UP, 1.0f, 1.2f);
		return true;
	}

	// ================================================================== G

	private static boolean fist(ServerPlayer p) {
		S s = state(p);
		if (!free(p) || !Nanites.can(p, FIST_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.FIST, FIST_NANITES, FIST_TICKS, Vec3.ZERO);
		s.fist = 1;
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_CHARGED_BLAST, FIST_TICKS);
		EraOneMk34Access.sound(p, SoundEvents.PISTON_EXTEND, 1.0f, 0.5f);
		return true;
	}

	private static void fistHit(ServerPlayer p) {
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		for (LivingEntity e : EraOneMk34Access.cone(p, eye, look, FIST_REACH, FIST_HALF_ANGLE)) {
			if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, FIST_DAMAGE)) {
				EraOneMk34Access.shove(e, p.position(), 2.4, 0.5);
			}
		}
		Vec3 at = eye.add(look.scale(4)).add(0, -0.4, 0);
		p.serverLevel().sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 0.5, 0.3, 0.5, 0);
		EraOneMk34Access.ring(p.serverLevel(), at, 2.2, GOLD, 26);
		EraOneMk34Access.sound(p, IronManSounds.CLAP_CLANG, 1.2f, 0.5f);
		EraOneMk34Access.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 0.8f);
	}

	/** 60 with nothing stored, 200 with a full store; all of it goes into the one beam. */
	public static float beamDamage(float stored) {
		return BEAM_LEAST + (BEAM_MOST - BEAM_LEAST) * Math.max(0f, Math.min(1f, stored / STORE_MAX));
	}

	private static boolean beam(ServerPlayer p) {
		S s = state(p);
		if (!free(p) || !Nanites.can(p, BEAM_NANITES, true)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.GOD_BEAM, BEAM_NANITES, BEAM_CHARGE + BEAM_PULSES * BEAM_EVERY + NaniteForm.GROW_TICKS, Vec3.ZERO);
		s.beam = 1;
		s.beamDamage = beamDamage(s.stored);
		store(p, s, -STORE_MAX);
		EraOneMk34Access.sound(p, IronManSounds.UNIBEAM_CHARGE, 1.2f, 0.7f);
		return true;
	}

	private static void beamTick(ServerPlayer p, S s) {
		int age = s.beam++ - BEAM_CHARGE;
		Vec3 chest = EraOneMk34Access.chest(p);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_FLARE, 6);
		if (age < 0) {
			p.serverLevel().sendParticles(GOLD, chest.x, chest.y, chest.z, 6, 0.8, 0.8, 0.8, 0);
			return;
		}
		if (age >= BEAM_PULSES * BEAM_EVERY) {
			s.beam = 0;
			return;
		}
		Vec3 dir = IronManTargeting.aim(p, chest, p.getLookAngle(), BEAM_RANGE).normalize();
		com.projecthero.mod.beamclash.BeamClash.report(p, chest, dir, BEAM_RANGE, BEAM_CLASH, BEAM_COLOUR);
		if (com.projecthero.mod.beamclash.BeamClash.locked(p)) {
			return;
		}
		if (age % BEAM_EVERY == 0) {
			EraOneMk34Access.beam(com.projecthero.mod.ironman.PartDamage.chest(p), chest, dir, BEAM_RANGE, BEAM_WIDTH, true, EraOneMk34Access.BEAM_MEGA, s.beamDamage / BEAM_PULSES, 0.4);
			EraOneMk34Access.sound(p, IronManSounds.BEAM_CRACKLE, 1.2f, 0.7f);
		} else if (age % 2 == 0) {
			EraOneMk34Access.broadcastBeam(p, chest, chest.add(dir.scale(EraOneMk34Access.wallDistance(p, chest, dir, BEAM_RANGE))), EraOneMk34Access.BEAM_MEGA);
		}
	}

	// ================================================================== X

	/** Where the crosshair is, up to 24 blocks, or the nearest place before it with room. */
	private static boolean warp(ServerPlayer p) {
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		double far = EraOneMk34Access.wallDistance(p, eye, look, WARP_RANGE);
		for (double d = far; d > 1.5; d -= 0.75) {
			Vec3 feet = eye.add(look.scale(d)).add(0, look.y > 0.3 ? -1.7 : -1.4, 0);
			Vec3 fit = EraOneMk5Moves.fit(p, feet);
			if (fit == null) {
				continue;
			}
			Vec3 from = p.position();
			puff(p, from);
			EraOneMk5Moves.slip(p, fit, p.getYRot(), p.getXRot());
			puff(p, fit);
			EraOneMk34Access.soundAt(p.serverLevel(), from, SoundEvents.ENDERMAN_TELEPORT, 0.8f, 0.7f);
			EraOneMk34Access.sound(p, SoundEvents.ENDERMAN_TELEPORT, 1.0f, 0.8f);
			return true;
		}
		return false;
	}

	private static void puff(ServerPlayer p, Vec3 at) {
		p.serverLevel().sendParticles(GOLD, at.x, at.y + 1, at.z, 30, 0.35, 0.7, 0.35, 0);
		p.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1, at.z, 30, 0.3, 0.6, 0.3, 0.05);
	}

	private static boolean dive(ServerPlayer p) {
		S s = state(p);
		if (!free(p)) {
			return false;
		}
		s.dive = 1;
		s.diving = !p.onGround();
		EraOneMk34Access.sound(p, IronManSounds.FLIGHT_BURST, 1.0f, 0.7f);
		return true;
	}

	private static void diveTick(ServerPlayer p, S s) {
		p.resetFallDistance();
		s.dive++;
		if (!s.diving) {
			EraOneMk34Access.launch(p, new Vec3(0, 1.3, 0));
			s.diving = s.dive > DIVE_UP;
			return;
		}
		if (s.dive > 3 && (p.onGround() || p.isInWater()) || s.dive > DIVE_MAX) {
			s.dive = 0;
			Vec3 at = p.position();
			EraOneMk34Access.launch(p, Vec3.ZERO);
			for (LivingEntity e : EraOneMk34Access.around(p, at, DIVE_RADIUS)) {
				if (EraOneMk34Access.hit(p, e, DIVE_DAMAGE)) {
					EraOneMk34Access.shove(e, at, 1.6, 0.6);
				}
			}
			ServerLevel level = p.serverLevel();
			level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 0.5, at.z, 1, 0, 0, 0, 0);
			EraOneMk34Access.groundRing(level, at, DIVE_RADIUS, 60);
			EraOneMk34Access.groundRing(level, at, DIVE_RADIUS * 0.5, 30);
			level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.3, at.z, 80, 2.5, 0.2, 2.5, 0.12);
			EraOneMk34Access.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 1.4f, 0.6f);
			return;
		}
		Vec3 look = p.getLookAngle();
		EraOneMk34Access.launch(p, new Vec3(look.x, Math.min(-0.8, look.y), look.z).normalize().scale(2.6));
		EraOneMk34Access.pose(p, IronManAbilityFx.DASH, 4);
		p.serverLevel().sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 1, p.getZ(), 10, 0.5, 0.5, 0.5, 0.02);
	}

	// ================================================================== C and Sneak+C

	private static boolean sword(ServerPlayer p) {
		S s = state(p);
		if (!free(p) || !Nanites.can(p, SWORD_NANITES, false)) {
			return false;
		}
		EraFourCommon.form(p, NaniteForm.GREATSWORD, SWORD_NANITES, SWORD_TICKS, Vec3.ZERO);
		s.sword = 1;
		s.cut.clear();
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_SERVO_PUNCH, SWORD_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.LASER_START, 0.8f, 0.8f);
		return true;
	}

	/** The sweep, then the wave it throws; nobody is hit by both. */
	private static void swordTick(ServerPlayer p, S s) {
		int age = s.sword++ - SWORD_HIT_AT;
		if (age < 0) {
			return;
		}
		if (age == 0) {
			s.at = p.getEyePosition().add(0, -0.5, 0);
			s.dir = p.getLookAngle();
			for (LivingEntity e : EraOneMk34Access.cone(p, p.getEyePosition(), s.dir, SWORD_REACH, SWORD_HALF_ANGLE)) {
				cut(p, s, e);
			}
			Vec3 at = s.at.add(s.dir.scale(3));
			p.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 6, 1.6, 0.2, 1.6, 0);
			EraOneMk34Access.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.6f);
			return;
		}
		double a = 2.0 + (age - 1) * WAVE_STEP;
		if (a >= WAVE_RANGE || a > EraOneMk34Access.wallDistance(p, s.at, s.dir, WAVE_RANGE)) {
			s.sword = 0;
			return;
		}
		Vec3 from = s.at.add(s.dir.scale(a)), to = from.add(s.dir.scale(WAVE_STEP));
		for (LivingEntity e : EraOneMk34Access.along(p, from, to, WAVE_WIDTH)) {
			cut(p, s, e);
		}
		Vec3 side = EraOneMk34Access.rightOf(p, s.dir);
		EraOneMk34Access.line(p.serverLevel(), to.add(side.scale(-WAVE_WIDTH)), to.add(side.scale(WAVE_WIDTH)), GOLD, 3);
	}

	private static void cut(ServerPlayer p, S s, LivingEntity e) {
		if (s.cut.add(e.getId()) && EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, SWORD_DAMAGE)) {
			EraOneMk34Access.shove(e, p.position(), 0.9, 0.25);
		}
	}

	private static boolean judgement(ServerPlayer p) {
		S s = state(p);
		if (s.judgement > 0) {
			return false;
		}
		if (EraOneMk34Access.around(p, p.position(), JUDGEMENT_RANGE).isEmpty()) {
			Nanites.say(p, "no_target");
			return false;
		}
		s.judgement = 1;
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_SINGULARITY, JUDGEMENT_BOLTS * JUDGEMENT_EVERY);
		EraOneMk34Access.sound(p, SoundEvents.TRIDENT_THUNDER.value(), 1.0f, 0.8f);
		return true;
	}

	private static void judgementTick(ServerPlayer p, S s) {
		if (s.judgement++ % JUDGEMENT_EVERY != 0) {
			return;
		}
		int n = (s.judgement - 1) / JUDGEMENT_EVERY - 1;
		if (n >= JUDGEMENT_BOLTS - 1) {
			s.judgement = 0;
		}
		List<LivingEntity> on = EraOneMk34Access.around(p, p.position(), JUDGEMENT_RANGE).stream()
				.sorted(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(p))).limit(JUDGEMENT_BOLTS).toList();
		if (on.isEmpty()) {
			return;
		}
		LivingEntity t = on.get(n % on.size());
		boolean charged = s.chargedUntil > p.level().getGameTime();
		LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(p.serverLevel());
		if (bolt != null) { // only the look: the damage is the suit's own, and it lights no fire
			bolt.setVisualOnly(true);
			bolt.moveTo(t.position());
			p.serverLevel().addFreshEntity(bolt);
		}
		float damage = JUDGEMENT_DAMAGE * (charged ? LIGHTNING_JUDGEMENT : 1f);
		for (LivingEntity e : EraOneMk34Access.around(p, t.position(), JUDGEMENT_SPLASH)) {
			if (e != t) {
				EraOneMk34Access.hit(p, e, damage * 0.5f);
			}
		}
		EraOneMk34Access.hit(p, t, damage);
	}

	// ================================================================== V

	/** Gravity Anchor: nobody in the circle gets away; a boss only gets slower. */
	static boolean anchor(ServerPlayer p) {
		S s = state(p);
		LivingEntity t = EraOneMk34Access.target(p, ANCHOR_RANGE);
		s.anchorAt = EraOneMk34Access.groundAt(p, t != null ? t.position() : EraOneMk34Access.aimPoint(p, ANCHOR_RANGE));
		s.anchor = ANCHOR_TICKS;
		EraFourCommon.form(p, NaniteForm.ANCHOR, 0f, ANCHOR_TICKS, s.anchorAt);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_SINGULARITY, 14);
		EraOneMk34Access.soundAt(p.serverLevel(), s.anchorAt, SoundEvents.ANVIL_LAND, 0.8f, 0.5f);
		EraOneMk34Access.soundAt(p.serverLevel(), s.anchorAt, SoundEvents.BEACON_ACTIVATE, 1.0f, 0.6f);
		return true;
	}

	private static void anchorTick(ServerPlayer p, S s, Vec3 at) {
		for (LivingEntity e : EraOneMk34Access.around(p, at, ANCHOR_RADIUS)) {
			EraFourCommon.hold(e);
		}
		if (--s.anchor % 10 == 0) {
			EraOneMk34Access.ring(p.serverLevel(), at.add(0, 0.15, 0), ANCHOR_RADIUS, GOLD, 40);
			EraOneMk34Access.ring(p.serverLevel(), at.add(0, 0.15, 0), ANCHOR_RADIUS * (s.anchor % 40) / 40.0, GOLD, 24);
		}
	}

	// ================================================================== tick

	static void release(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s != null) {
			s.fist = s.sword = s.beam = s.dive = s.judgement = s.anchor = 0;
		}
	}

	static void tick(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s == null) {
			if (p.tickCount % 20 == 0 && EraFourCommon.wearing(p, SUIT)) {
				EraThreeCommon.flag(p, SUIT, 2, null); // (left over from a log-out)
			}
			return;
		}
		if (!p.isAlive() || !EraFourCommon.wearing(p, SUIT)) {
			EraThreeCommon.flag(p, SUIT, 2, null);
			forget(p);
			return;
		}
		if (s.fist > 0 && s.fist++ == FIST_HIT_AT) {
			fistHit(p);
			s.fist = 0;
		}
		if (s.sword > 0) {
			swordTick(p, s);
		}
		if (s.beam > 0) {
			beamTick(p, s);
		}
		if (s.dive > 0) {
			diveTick(p, s);
		}
		if (s.judgement > 0) {
			judgementTick(p, s);
		}
		if (s.anchor > 0) {
			anchorTick(p, s, s.anchorAt);
		}
	}
}
