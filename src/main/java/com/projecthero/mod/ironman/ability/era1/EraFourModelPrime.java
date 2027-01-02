package com.projecthero.mod.ironman.ability.era1;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.nanite.NaniteForm;
import com.projecthero.mod.ironman.nanite.Nanites;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Era IV: the Mk XIX Model Prime, which changes form (docs/IRONMAN_ERA4_PLAN.md). G Energy Blades / Prime Strike, X Phase Dash
 * (two charges) / Skyhook, C tap Shield Throw / hold Reactor Overload, Sneak+C Light Cage, V Energy Shield and the four forms: Water, Space
 * and Fire come by themselves where they are needed, the wheel picks one by hand, and the same one again lets go.
 */
public final class EraFourModelPrime {
	public static final String SUIT = "mark_19";
	public static final String BLADES_ID = "e4mk19_energy_blades";
	public static final String STRIKE_ID = "e4mk19_prime_strike";
	public static final String DASH_ID = "e4mk19_phase_dash";
	public static final String HOOK_ID = "e4mk19_skyhook";
	public static final String C_ID = "e4mk19_shield_throw";
	public static final String OVERLOAD_ID = "e4mk19_reactor_overload";
	public static final String CAGE_ID = "e4mk19_light_cage";

	public static final int PRIME = 0, WATER = 1, SPACE = 2, FIRE = 3, STEALTH = 4, BUSTER = 5;
	/** v0.18.11: the Hulkbuster form is slower and punches much harder. */
	public static final double BUSTER_SPEED = -0.25, BUSTER_PUNCH = 0.8;
	public static final float BUSTER_ENERGY_PER_SECOND = 8f;
	private static final net.minecraft.resources.ResourceLocation BUSTER_MODIFIER = com.projecthero.mod.ProjectHeroMod.id("iron_man_prime_buster");
	/** The synced form: {@link EraThreeCommon#lit} of this cell (no key has it). */
	private static final int FORM_CELL = 9;
	/** Above this height the Space form comes by itself. */
	public static final double SPACE_HEIGHT = 220.0;
	public static final double SPACE_FLIGHT = 1.25;
	public static final float STEALTH_ENERGY_PER_SECOND = 20f;

	private static final float[] BLADES_DAMAGE = { 20f, 20f, 34f };
	public static final float BLADES_LAST = 34f, BLADES_NANITES = 60f, BLADES_ENERGY = 7f;
	public static final int BLADES_COOLDOWN_TICKS = 9, BLADES_TICKS = 12, BLADES_WINDOW = 24, BLADES_REST = 45;
	public static final double BLADES_REACH = 5.0, BLADES_HALF_ANGLE = 60.0;

	public static final float STRIKE_DAMAGE = 60f, STRIKE_ENERGY = 70f;
	public static final int STRIKE_COOLDOWN_TICKS = 700;
	public static final double STRIKE_RANGE = 40.0, STRIKE_RADIUS = 6.0;

	public static final double DASH_BLOCKS = 14.0, DASH_SPEED = 2.0, DASH_WIDTH = 1.3;
	public static final float DASH_DAMAGE = 22f, DASH_ENERGY = 14f;
	public static final int DASH_COOLDOWN_TICKS = 10, DASH_CHARGES = 2, DASH_RECHARGE = 110;

	public static final float HOOK_DAMAGE = 36f, HOOK_ENERGY = 22f;
	public static final double HOOK_RADIUS = 5.0;
	public static final int HOOK_COOLDOWN_TICKS = 160, HOOK_UP = 14, HOOK_MAX = 80;

	public static final float THROW_DAMAGE = 30f, THROW_ENERGY = 20f;
	public static final int THROW_TARGETS = 5, THROW_COOLDOWN_TICKS = 130;
	public static final double THROW_RANGE = 26.0, THROW_BOUNCE = 12.0;

	public static final float CAGE_DAMAGE = 32f, CAGE_ENERGY = 28f;
	public static final int CAGE_TICKS = 60, CAGE_COOLDOWN_TICKS = 260;
	public static final double CAGE_RANGE = 24.0, CAGE_RADIUS = 3.0;

	static final DustParticleOptions LIGHT = new DustParticleOptions(new org.joml.Vector3f(1f, 0.86f, 0.5f), 1.1f);

	private static final class S {
		int combo;
		long comboUntil, restUntil;
		final long[] dashReady = new long[DASH_CHARGES];
		int hook;
		int caged = -1;
		int cage;
		int byHand; // the form picked on the wheel, 0 = none
		long fireUntil;
	}

	private static final Map<UUID, S> PLAYERS = new HashMap<>();

	private EraFourModelPrime() {
	}

	static void init() {
		EraFourHold.key(SUIT, 2, BLADES_ID, EraFourModelPrime::blades, ModelPrimeArsenal.FISTS_ID, ModelPrimeArsenal::fists);
		ModelPrimeArsenal.init();
		EraOneMk3Moves.tap(STRIKE_ID, (p, suit, m) -> strike(p));
		EraOneMk3Moves.tap(DASH_ID, (p, suit, m) -> dash(p));
		EraOneMk3Moves.tap(HOOK_ID, (p, suit, m) -> hook(p));
		EraThreeCommon.registerC(new EraThreeCommon.CKey(SUIT, C_ID, OVERLOAD_ID, C_ID, THROW_COOLDOWN_TICKS, THROW_ENERGY, EraFourModelPrime::shieldThrow));
	}

	public static void registerSneakC() {
		IronManSneakC.register(SUIT, IronManSneakC.tap(CAGE_ID, CAGE_COOLDOWN_TICKS, CAGE_DAMAGE, Items.END_CRYSTAL, CAGE_ENERGY), (p, pressed) -> {
			if (pressed && cage(p)) {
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

	// ================================================================== the forms

	/** Either side: which form the suit is in. */
	public static int form(TonyStarkState s, String suitId) {
		return SUIT.equals(suitId) ? (int) EraThreeCommon.lit(s, SUIT, FORM_CELL) : PRIME;
	}

	static int form(ServerPlayer p) {
		return EraFourCommon.wearing(p, SUIT) ? form(TonyStark.state(p), SUIT) : PRIME;
	}

	public static boolean fireProof(ServerPlayer p) {
		return form(p) == FIRE;
	}

	/** V with a form on it: into it, or out of it again. */
	static boolean pick(ServerPlayer p, int form) {
		S s = state(p);
		s.byHand = s.byHand == form ? PRIME : form;
		apply(p, wanted(p, s));
		EraOneMk34Access.sound(p, IronManSounds.SERVO, 0.9f, 1.4f);
		return true;
	}

	private static int wanted(ServerPlayer p, S s) {
		if (s.byHand != PRIME) {
			return s.byHand;
		}
		if (p.isInLava() || p.isOnFire() || s.fireUntil > p.level().getGameTime()) {
			return FIRE;
		}
		return p.isUnderWater() ? WATER : p.getY() > SPACE_HEIGHT && !p.onGround() ? SPACE : PRIME;
	}

	/** Heavy: slower on foot, and every punch far harder. */
	private static void heavy(ServerPlayer p, boolean on) {
		var op = net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
		var walk = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		var punch = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
		if (walk == null || punch == null || !on && !walk.hasModifier(BUSTER_MODIFIER)) {
			return;
		}
		walk.removeModifier(BUSTER_MODIFIER);
		punch.removeModifier(BUSTER_MODIFIER);
		if (on) {
			walk.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(BUSTER_MODIFIER, BUSTER_SPEED, op));
			punch.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(BUSTER_MODIFIER, BUSTER_PUNCH, op));
		}
	}

	private static void apply(ServerPlayer p, int form) {
		int was = form(p);
		if (was == form) {
			return;
		}
		heavy(p, form == BUSTER);
		EraThreeCommon.flag(p, SUIT, FORM_CELL, form == PRIME ? null : (long) form);
		Vec3 c = EraOneMk34Access.chest(p);
		p.serverLevel().sendParticles(LIGHT, c.x, c.y, c.z, 24, 0.4, 0.7, 0.4, 0);
		p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.projecthero.ironman.prime_form." + form)
				.withStyle(net.minecraft.ChatFormatting.AQUA), true);
		if (was == STEALTH) {
			p.removeEffect(MobEffects.INVISIBILITY);
		}
	}

	private static void formTick(ServerPlayer p, S s) {
		if (p.isInLava() || p.isOnFire()) {
			s.fireUntil = p.level().getGameTime() + 100;
		}
		if (p.tickCount % 5 == 0) {
			apply(p, wanted(p, s));
		}
		if (p.tickCount % 20 != 0) {
			return;
		}
		switch (form(p)) {
			case WATER -> {
				p.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 60, 0, true, false, false));
				p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false, false));
			}
			case FIRE -> p.clearFire();
			case BUSTER -> {
				if (!IronManEnergy.drainRunning(p, SUIT, BUSTER_ENERGY_PER_SECOND)) {
					s.byHand = PRIME;
				}
			}
			case STEALTH -> {
				if (!IronManEnergy.drainRunning(p, SUIT, STEALTH_ENERGY_PER_SECOND)) {
					s.byHand = PRIME;
					return;
				}
				p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 30, 0, true, false, false));
				for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(32.0),
						m -> m.getTarget() == p && !EraFourCommon.immovable(m) && m.distanceTo(p) > 4)) {
					m.setTarget(null);
				}
			}
			default -> {
			}
		}
	}

	/** Any blow gives a stealthy suit away. */
	static void reveal(ServerPlayer p) {
		S s = state(p);
		if (s.byHand == STEALTH) {
			s.byHand = PRIME;
			apply(p, wanted(p, s));
		}
	}

	// ================================================================== G

	private static boolean blades(ServerPlayer p) {
		S s = state(p);
		long now = p.level().getGameTime();
		if (s.restUntil > now || !EraFourHold.free(p) || !Nanites.can(p, BLADES_NANITES, false)) {
			return false;
		}
		if (now > s.comboUntil) {
			s.combo = 0;
		}
		int step = s.combo;
		s.combo = (step + 1) % 3;
		s.comboUntil = now + BLADES_WINDOW;
		if (step == 2) {
			s.restUntil = now + BLADES_REST;
		}
		EraFourCommon.form(p, NaniteForm.ENERGY_BLADES, BLADES_NANITES, BLADES_TICKS, Vec3.ZERO);
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		for (LivingEntity e : EraOneMk34Access.cone(p, eye, look, BLADES_REACH, BLADES_HALF_ANGLE)) {
			if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, BLADES_DAMAGE[step])) {
				EraOneMk34Access.shove(e, p.position(), step == 2 ? 1.0 : 0.15, step == 2 ? 0.3 : 0.05);
				Vec3 c = EraOneMk34Access.centre(e);
				p.serverLevel().sendParticles(LIGHT, c.x, c.y, c.z, 10, 0.3, 0.4, 0.3, 0);
			}
		}
		Vec3 at = eye.add(look.scale(2.2)).add(0, -0.4, 0);
		p.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, step == 2 ? 3 : 1, 0.4, 0.2, 0.4, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_SERVO_PUNCH, 8);
		EraOneMk34Access.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 1.0f + step * 0.15f);
		EraOneMk34Access.sound(p, IronManSounds.LASER_START, 0.5f, 1.4f + step * 0.2f);
		reveal(p);
		return true;
	}

	/** Shift+G: one 60-damage blow, a different one in every form. */
	private static boolean strike(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		LivingEntity t = EraOneMk34Access.target(p, STRIKE_RANGE);
		int form = form(p);
		switch (form) {
			case WATER -> { // a whirlpool that bursts
				Vec3 at = t != null ? t.position() : p.position();
				EraOneMk34Access.whirlpool(p, at, STRIKE_RADIUS, 30);
				EraOneMk34Access.later(p, 24, q -> burst(q, at, STRIKE_RADIUS, 0));
				EraOneMk34Access.soundAt(level, at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.2f, 0.6f);
			}
			case SPACE -> { // a bolt from above
				Vec3 at = EraOneMk34Access.groundAt(p, t != null ? t.position() : EraOneMk34Access.aimPoint(p, STRIKE_RANGE));
				EraOneMk34Access.ring(level, at.add(0, 0.2, 0), 4.0, LIGHT, 30);
				EraOneMk34Access.later(p, 12, q -> {
					EraOneMk34Access.broadcastBeam(q, at.add(0, 40, 0), at, EraOneMk34Access.BEAM_MK3_UNIBEAM);
					burst(q, at, 4.5, 0);
				});
			}
			case FIRE -> {
				EraOneMk34Access.pose(p, IronManAbilityFx.MK1_FIRE_NOVA, 16);
				level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.8, p.getZ(), 120, 0.6, 0.4, 0.6, 0.35);
				burst(p, p.position(), STRIKE_RADIUS + 1.0, 100);
			}
			case BUSTER -> { // both fists into the ground
				EraOneMk34Access.pose(p, IronManAbilityFx.MK2_POUND_SLAM, IronManAbilityFx.MK2_SLAM_TICKS);
				EraOneMk34Access.groundRing(level, p.position(), STRIKE_RADIUS, 50);
				burst(p, p.position(), STRIKE_RADIUS, 0);
			}
			case STEALTH -> { // from behind
				if (t == null) {
					Nanites.say(p, "no_hold");
					return false;
				}
				Vec3 back = t.position().subtract(Vec3.directionFromRotation(0, t.getYRot()).scale(1.6 + t.getBbWidth() * 0.5));
				Vec3 fit = EraOneMk5Moves.fit(p, back);
				if (fit != null) {
					Vec3 d = t.position().subtract(fit);
					p.teleportTo(p.serverLevel(), fit.x, fit.y, fit.z, (float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0), p.getXRot());
				}
				EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), t, STRIKE_DAMAGE);
				Vec3 c = EraOneMk34Access.centre(t);
				level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 30, 0.3, 0.5, 0.3, 0.5);
				EraOneMk34Access.sound(p, SoundEvents.PLAYER_ATTACK_CRIT, 1.0f, 0.7f);
			}
			default -> { // the big swing
				EraFourCommon.form(p, NaniteForm.GREATSWORD, 0f, 16, Vec3.ZERO);
				for (LivingEntity e : EraOneMk34Access.cone(p, p.getEyePosition(), p.getLookAngle(), 7.0, 70.0)) {
					if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, STRIKE_DAMAGE)) {
						EraOneMk34Access.shove(e, p.position(), 1.4, 0.4);
					}
				}
				Vec3 at = p.getEyePosition().add(p.getLookAngle().scale(3));
				level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y - 0.3, at.z, 6, 1.4, 0.3, 1.4, 0);
				EraOneMk34Access.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.6f);
			}
		}
		EraOneMk34Access.sound(p, IronManSounds.SURGE_PULSE, 1.0f, 1.0f);
		reveal(p);
		return true;
	}

	private static void burst(ServerPlayer p, Vec3 at, double radius, int fire) {
		for (LivingEntity e : EraOneMk34Access.around(p, at.add(0, 0.8, 0), radius)) {
			if (fire > 0 ? EraOneMk34Access.burn(p, e, STRIKE_DAMAGE, fire) : EraOneMk34Access.hit(p, e, STRIKE_DAMAGE)) {
				EraOneMk34Access.shove(e, at, 0.8, 0.4);
			}
		}
		p.serverLevel().sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.6, at.z, 4, radius * 0.3, 0.3, radius * 0.3, 0);
		EraOneMk34Access.soundAt(p.serverLevel(), at, SoundEvents.GENERIC_EXPLODE, 0.8f, 1.1f);
	}

	// ================================================================== X

	private static boolean dash(ServerPlayer p) {
		S s = state(p);
		long now = p.level().getGameTime();
		int use = -1;
		for (int i = 0; i < DASH_CHARGES; i++) {
			if (s.dashReady[i] <= now) {
				use = i;
				break;
			}
		}
		if (use < 0) {
			return false;
		}
		long other = Math.max(now, s.dashReady[1 - use]);
		s.dashReady[use] = other + DASH_RECHARGE; // they come back one after the other
		charges(p, s, now);
		EraThreeDash.start(p, SUIT, DASH_BLOCKS, DASH_SPEED, IronManAbilityFx.DASH, (q, a, b, dir, hit) -> {
			for (LivingEntity e : EraOneMk34Access.along(q, a.add(0, 0.9, 0), b.add(dir.scale(0.8)).add(0, 0.9, 0), DASH_WIDTH)) {
				if (hit.add(e.getId())) {
					EraOneMk34Access.hit(q, e, DASH_DAMAGE);
				}
			}
			EraOneMk34Access.line(q.serverLevel(), a.add(0, 0.9, 0), b.add(0, 0.9, 0), LIGHT, 4);
		}, null);
		EraOneMk34Access.sound(p, IronManSounds.DASH, 1.0f, 1.5f);
		return true;
	}

	private static void charges(ServerPlayer p, S s, long now) {
		long n = 0;
		for (long at : s.dashReady) {
			n += at <= now ? 1 : 0;
		}
		EraThreeCommon.flag(p, SUIT, 3, n > 0 ? n : null);
	}

	private static boolean hook(ServerPlayer p) {
		S s = state(p);
		if (s.hook > 0) {
			return false;
		}
		s.hook = 1;
		EraOneMk34Access.sound(p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.0f, 0.8f);
		return true;
	}

	/** Up, then down on whatever the crosshair is on. */
	private static void hookTick(ServerPlayer p, S s) {
		p.resetFallDistance();
		s.hook++;
		if (s.hook <= HOOK_UP) {
			EraOneMk34Access.launch(p, new Vec3(0, 1.0, 0));
			return;
		}
		Vec3 look = p.getLookAngle();
		if (s.hook > HOOK_UP + 3 && (p.onGround() || p.horizontalCollision || p.isInWater()) || s.hook > HOOK_MAX) {
			s.hook = 0;
			Vec3 at = p.position();
			EraOneMk34Access.launch(p, Vec3.ZERO);
			for (LivingEntity e : EraOneMk34Access.around(p, at, HOOK_RADIUS)) {
				if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, HOOK_DAMAGE)) {
					EraOneMk34Access.shove(e, at, 1.0, 0.45);
				}
			}
			EraOneMk34Access.groundRing(p.serverLevel(), at, HOOK_RADIUS, 40);
			p.serverLevel().sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.4, at.z, 3, 1, 0.2, 1, 0);
			EraOneMk34Access.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.9f, 0.9f);
			reveal(p);
			return;
		}
		Vec3 dir = new Vec3(look.x, Math.min(-0.45, look.y), look.z).normalize();
		EraOneMk34Access.launch(p, dir.scale(1.9));
		EraOneMk34Access.pose(p, IronManAbilityFx.DASH, 4);
		p.serverLevel().sendParticles(LIGHT, p.getX(), p.getY() + 1, p.getZ(), 5, 0.3, 0.4, 0.3, 0);
	}

	// ================================================================== C and Sneak+C

	private static boolean shieldThrow(ServerPlayer p) {
		LivingEntity first = EraOneMk34Access.target(p, THROW_RANGE);
		if (first == null) {
			List<LivingEntity> front = EraOneMk34Access.frontTargets(p, THROW_RANGE, 1);
			first = front.isEmpty() ? null : front.get(0);
		}
		if (first == null) {
			Nanites.say(p, "no_hold");
			return false;
		}
		bounce(p, EraOneMk34Access.palm(p), first, new java.util.HashSet<>());
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_THROW, 10);
		EraOneMk34Access.sound(p, SoundEvents.TRIDENT_THROW.value(), 1.0f, 1.0f);
		reveal(p);
		return true;
	}

	/** How long one flight of the thrown shield shows: a bounce comes every 4 ticks, the last one stays a moment longer. */
	private static final int DISC_TICKS = 8;

	private static void bounce(ServerPlayer p, Vec3 from, LivingEntity e, java.util.Set<Integer> hit) {
		if (!e.isAlive() || !p.isAlive()) {
			return;
		}
		Vec3 c = EraOneMk34Access.centre(e);
		hit.add(e.getId());
		EraFourCommon.form(p, NaniteForm.DISC, 0f, DISC_TICKS, c); // the shield itself, on its way
		EraOneMk34Access.line(p.serverLevel(), from, c, LIGHT, 2);
		EraOneMk34Access.ring(p.serverLevel(), c, 0.7, LIGHT, 14);
		EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, THROW_DAMAGE);
		EraOneMk34Access.soundAt(p.serverLevel(), c, SoundEvents.SHIELD_BLOCK, 0.9f, 1.3f);
		if (hit.size() >= THROW_TARGETS) {
			return;
		}
		EraOneMk34Access.around(p, c, THROW_BOUNCE).stream().filter(n -> !hit.contains(n.getId()) && e.hasLineOfSight(n))
				.min(java.util.Comparator.comparingDouble(n -> n.distanceToSqr(e))).ifPresent(n -> EraOneMk34Access.later(p, 4, q -> bounce(q, c, n, hit)));
	}

	private static boolean cage(ServerPlayer p) {
		S s = state(p);
		LivingEntity t = s.cage > 0 ? null : EraOneMk34Access.target(p, CAGE_RANGE);
		if (t == null) {
			if (s.cage <= 0) {
				Nanites.say(p, "no_hold");
			}
			return false;
		}
		s.cage = CAGE_TICKS;
		s.caged = t.getId();
		EraFourCommon.form(p, NaniteForm.CAGE, 0f, CAGE_TICKS, t.position());
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_SINGULARITY, 14);
		EraOneMk34Access.sound(p, IronManSounds.SHIELD_UP, 1.0f, 1.4f);
		return true;
	}

	private static void cageTick(ServerPlayer p, S s) {
		if (!(p.serverLevel().getEntity(s.caged) instanceof LivingEntity e) || !e.isAlive()) {
			s.cage = 0;
			if (NaniteForm.of(p).kind() == NaniteForm.CAGE) {
				EraFourCommon.unform(p);
			}
			return;
		}
		EraFourCommon.hold(e);
		NaniteForm f = NaniteForm.of(p);
		if (f.kind() == NaniteForm.CAGE && f.at().distanceToSqr(e.position()) > 0.01) { // a boss only gets slower: the cage goes with it
			p.setAttached(com.projecthero.mod.attachment.ModAttachments.NANITE_FORM, new NaniteForm(f.kind(), f.start(), f.ticks(), e.position()));
		}
		if (s.cage % 4 == 0) { // four posts and two hoops of light
			double r = e.getBbWidth() * 0.6 + 0.5;
			for (int i = 0; i < 4; i++) {
				double a = Math.PI / 2 * i + s.cage * 0.05;
				Vec3 foot = e.position().add(Math.cos(a) * r, 0, Math.sin(a) * r);
				EraOneMk34Access.line(p.serverLevel(), foot, foot.add(0, e.getBbHeight() + 0.3, 0), LIGHT, 2);
			}
			EraOneMk34Access.ring(p.serverLevel(), e.position().add(0, 0.1, 0), r, LIGHT, 10);
			EraOneMk34Access.ring(p.serverLevel(), e.position().add(0, e.getBbHeight() + 0.3, 0), r, LIGHT, 10);
		}
		if (--s.cage > 0) {
			return;
		}
		Vec3 at = EraOneMk34Access.centre(e);
		for (LivingEntity n : EraOneMk34Access.around(p, at, CAGE_RADIUS)) {
			EraOneMk34Access.hit(p, n, CAGE_DAMAGE);
		}
		p.serverLevel().sendParticles(LIGHT, at.x, at.y, at.z, 60, 0.8, 0.8, 0.8, 0);
		p.serverLevel().sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.soundAt(p.serverLevel(), at, SoundEvents.GLASS_BREAK, 1.0f, 0.7f);
	}

	// ================================================================== tick

	static void release(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s != null) {
			s.cage = s.hook = 0;
			s.byHand = PRIME;
		}
	}

	static void tick(ServerPlayer p) {
		boolean on = p.isAlive() && EraFourCommon.wearing(p, SUIT);
		if (!on) {
			heavy(p, false);
		}
		S s = PLAYERS.get(p.getUUID());
		if (!on) {
			if (s != null) {
				if (form(TonyStark.state(p), SUIT) == STEALTH) {
					p.removeEffect(MobEffects.INVISIBILITY);
				}
				EraThreeCommon.flag(p, SUIT, FORM_CELL, null);
				EraThreeCommon.flag(p, SUIT, 3, null);
				forget(p);
			}
			return;
		}
		s = state(p);
		formTick(p, s);
		charges(p, s, p.level().getGameTime());
		if (s.hook > 0) {
			hookTick(p, s);
		}
		if (s.cage > 0) {
			cageTick(p, s);
		}
	}
}
