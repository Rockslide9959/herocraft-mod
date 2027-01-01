package com.projecthero.mod.ironman.ability.era1;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.p04.SuperSpeedTimeSlow;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.entity.ArsenalEntity;
import com.projecthero.mod.ironman.extremis.Extremis;
import com.projecthero.mod.ironman.suit.SuitDefence;
import com.projecthero.mod.ultron.entity.UltronDroneEntity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Mk XVI Extremis: its weapon wheel (docs/EXTREMIS_PLAN.md, "The wheel"). Cloak, Gravity Grips, Magnetic Pulse, Repulsor Shield,
 * Plate Storm, EMP Burst, Laser Array and, with the virus, Speed of Thought. Every weapon has its own cooldown and price; {@link IronManArmoury} picks them and hands V over
 * ({@link #key}), and this class pays. What has to outlive a tick sits in {@link S}: numbers and ids only.
 */
public final class ExtremisArsenal {
	private static final String SUIT = EraFourExtremis.SUIT;

	public static final float CLOAK_ENERGY_PER_SECOND = 4f, CLOAK_STRIKE = 1.6f;
	public static final int CLOAK_COOLDOWN_TICKS = 200, CLOAK_STRIKE_TICKS = 5;
	/** A boss this near still sees him. */
	public static final double CLOAK_BOSS_NOTICE = 6.0;

	public static final float GRIPS_ENERGY_PER_SECOND = 1f;

	public static final double PULSE_RADIUS = 10.0, PULSE_METAL_RADIUS = 16.0, PULSE_SHOVE = 2.0, PULSE_METAL = 1.7;
	public static final float PULSE_DAMAGE = 12f, PULSE_METAL_DAMAGE = 22f, PULSE_ENERGY = 24f;
	public static final int PULSE_HOLD_TICKS = 8, PULSE_PULL_TICKS = 30, PULSE_COOLDOWN_TICKS = 160;

	/** The share of what the shield stopped that goes back out, at most this much. */
	public static final float SHIELD_BACK = 0.5f, SHIELD_BACK_MAX = 60f;
	public static final double SHIELD_BACK_RANGE = 10.0, SHIELD_BACK_HALF_ANGLE = 45.0;

	public static final int STORM_TICKS = 160, STORM_EVERY = 10, STORM_COOLDOWN_TICKS = 500;
	public static final double STORM_RADIUS = 4.0;
	public static final float STORM_DAMAGE = 8f, STORM_ENERGY = 40f;

	public static final double EMP_RADIUS = 14.0;
	public static final float EMP_DAMAGE = 10f, EMP_MACHINE_DAMAGE = 40f, EMP_ENERGY = 40f;
	public static final int EMP_STUN_TICKS = 120, EMP_COOLDOWN_TICKS = 440;

	public static final int LASER_TICKS = 16, LASER_COOLDOWN_TICKS = 180;
	public static final double LASER_RANGE = 18.0, LASER_ARC = 60.0;
	public static final float LASER_DAMAGE = 26f, LASER_ENERGY = 28f, LASER_CLASH = 20f;

	/** Speed of Thought (needs the virus): everything around him slows down, he doesn't. Ticks on his own clock. */
	public static final int THOUGHT_TICKS = 80, THOUGHT_COOLDOWN_TICKS = 900;
	public static final float THOUGHT_ENERGY = 60f;

	/** What the inner suit alone gives while the plates are elsewhere: Resistance I and half the armour. */
	public static final int INNER_RESISTANCE = 1;
	private static final AttributeModifier BARE_ARMOUR = new AttributeModifier(ProjectHeroMod.id("extremis_plates_out"), -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

	/** Synced notes on the state, past the six key cells the HUD writes on. */
	public static final int CELL_V = 5, CELL_GRIPS = 11, CELL_PLATES = 12;

	private static final class S {
		boolean cloak;
		long strikeTick = -1L, strikeUntil;
		boolean grips;
		long pulseDown = -1L;
		int pulling;
		float stopped;
		int storm;
		int lasers;
		boolean thinking;
		final Set<Integer> cut = new HashSet<>();
	}

	private static final Map<UUID, S> PLAYERS = new HashMap<>();

	private ExtremisArsenal() {
	}

	static void initialize() {
		SuitDefence.change((p, suit, level) -> SUIT.equals(suit) && platesOut(p) ? Math.min(level, INNER_RESISTANCE) : level);
	}

	static void clear() {
		PLAYERS.clear();
	}

	private static S state(ServerPlayer p) {
		return PLAYERS.computeIfAbsent(p.getUUID(), k -> new S());
	}

	private static S peek(LivingEntity p) {
		return PLAYERS.isEmpty() ? null : PLAYERS.get(p.getUUID());
	}

	private static void toggled(ServerPlayer p, S s) {
		EraThreeCommon.flag(p, SUIT, CELL_V, s.cloak || s.grips || s.storm > 0 || s.thinking ? Long.MAX_VALUE : null);
		EraThreeCommon.flag(p, SUIT, CELL_GRIPS, s.grips ? Long.MAX_VALUE : null);
		EraThreeCommon.flag(p, SUIT, CELL_PLATES, s.storm > 0 ? Long.MAX_VALUE : null);
	}

	/** {@code IronManComicMoves}: these ids are this class's, both edges of V. */
	static boolean owns(String weapon) {
		return switch (weapon == null ? "" : weapon) {
			case ArmourySpec.W_X_CLOAK, ArmourySpec.W_X_GRIPS, ArmourySpec.W_X_PULSE, ArmourySpec.W_X_STORM, ArmourySpec.W_X_EMP, ArmourySpec.W_X_LASERS, ArmourySpec.W_X_THOUGHT, ArmourySpec.W_X_MIND, ArmourySpec.W_X_SPLIT -> true;
			default -> false;
		};
	}

	/** V on one of them. Costs and cooldowns are paid here. */
	static void key(ServerPlayer p, String weapon, boolean pressed) {
		S s = state(p);
		switch (weapon) {
			case ArmourySpec.W_X_CLOAK -> {
				if (pressed && s.cloak) {
					cloakOff(p, s, true);
				} else if (pressed && EraThreeCommon.cooledDown(p, SUIT, weapon) && canPay(p, CLOAK_ENERGY_PER_SECOND)) {
					cloakOn(p, s);
				}
			}
			case ArmourySpec.W_X_GRIPS -> {
				if (pressed) {
					s.grips = !s.grips && canPay(p, GRIPS_ENERGY_PER_SECOND);
					toggled(p, s);
					EraFourExtremis.say(p, s.grips ? "grips_on" : "grips_off");
					IronManSounds.play(p, s.grips ? IronManSounds.SHIELD_UP : IronManSounds.LASER_END, 0.6f, 1.6f);
				}
			}
			case ArmourySpec.W_X_PULSE -> pulseKey(p, s, pressed);
			case ArmourySpec.W_X_STORM -> {
				if (pressed && s.storm <= 0) {
					paid(p, weapon, STORM_COOLDOWN_TICKS, STORM_ENERGY, () -> storm(p, s));
				}
			}
			case ArmourySpec.W_X_EMP -> {
				if (pressed) {
					paid(p, weapon, EMP_COOLDOWN_TICKS, EMP_ENERGY, () -> emp(p));
				}
			}
			case ArmourySpec.W_X_LASERS -> {
				if (pressed && s.lasers <= 0) {
					paid(p, weapon, LASER_COOLDOWN_TICKS, LASER_ENERGY, () -> {
						s.lasers = 1;
						s.cut.clear();
						EraOneMk34Access.sound(p, IronManSounds.LASER_START, 1.0f, 1.0f);
						return true;
					});
				}
			}
			case ArmourySpec.W_X_THOUGHT -> {
				if (pressed && !Extremis.active(p)) {
					EraFourExtremis.say(p, "needs_virus");
				} else if (pressed) {
					paid(p, weapon, THOUGHT_COOLDOWN_TICKS, THOUGHT_ENERGY, () -> think(p, s));
				}
			}
			case ArmourySpec.W_X_MIND -> {
				if (pressed && !Extremis.active(p)) {
					EraFourExtremis.say(p, "needs_virus");
				} else if (pressed) {
					payForMind(p, () -> com.projecthero.mod.ironman.extremis.MindLink.start(p));
				}
			}
			case ArmourySpec.W_X_SPLIT -> {
				if (pressed && !Extremis.active(p)) {
					EraFourExtremis.say(p, "needs_virus");
				} else if (pressed) {
					paid(p, weapon, com.projecthero.mod.ironman.extremis.ExtremisCall.SPLIT_COOLDOWN_TICKS, com.projecthero.mod.ironman.extremis.ExtremisCall.SPLIT_ENERGY,
							() -> com.projecthero.mod.ironman.extremis.ExtremisCall.split(p));
				}
			}
			default -> {
			}
		}
	}

	private static boolean canPay(ServerPlayer p, float energy) {
		return IronManEraOne.canPayAmount(p, com.projecthero.mod.ironman.suit.IronManSuits.byId(SUIT), energy);
	}

	/** Mind Link; also when a suit he reached for from far away has turned up. */
	public static void payForMind(ServerPlayer p, java.util.function.BooleanSupplier move) {
		paid(p, ArmourySpec.W_X_MIND, com.projecthero.mod.ironman.extremis.MindLink.COOLDOWN_TICKS, com.projecthero.mod.ironman.extremis.MindLink.ENERGY, move);
	}

	private static void paid(ServerPlayer p, String key, int cooldown, float energy, java.util.function.BooleanSupplier move) {
		if (EraThreeCommon.cooledDown(p, SUIT, key) && canPay(p, energy) && move.getAsBoolean()) {
			TonyStark.triggerCooldown(p, SUIT, key, cooldown);
			IronManEraOne.payAmount(p, com.projecthero.mod.ironman.suit.IronManSuits.byId(SUIT), energy);
			struck(p);
		}
	}

	// ================================================================== 1. Cloak

	private static void cloakOn(ServerPlayer p, S s) {
		s.cloak = true;
		s.strikeUntil = 0L;
		invisible(p);
		EraOneMk5Stealth.shake(p, EraOneMk5Stealth.SHAKE_RANGE, 0.0);
		toggled(p, s);
		IronManEraOne.payAmount(p, com.projecthero.mod.ironman.suit.IronManSuits.byId(SUIT), CLOAK_ENERGY_PER_SECOND);
		shimmer(p);
		EraFourExtremis.say(p, "cloak_on");
	}

	private static void cloakOff(ServerPlayer p, S s, boolean tell) {
		if (!s.cloak) {
			return;
		}
		s.cloak = false;
		MobEffectInstance inv = p.getEffect(MobEffects.INVISIBILITY);
		if (inv != null && inv.isAmbient() && !inv.isVisible() && inv.getDuration() <= 20) {
			p.removeEffect(MobEffects.INVISIBILITY);
		}
		TonyStark.triggerCooldown(p, SUIT, ArmourySpec.W_X_CLOAK, CLOAK_COOLDOWN_TICKS);
		toggled(p, s);
		shimmer(p);
		if (tell) {
			EraFourExtremis.say(p, "cloak_off");
		}
	}

	private static void shimmer(ServerPlayer p) {
		p.serverLevel().sendParticles(EraFourExtremis.HOT, p.getX(), p.getY() + 1, p.getZ(), 10, 0.3, 0.7, 0.3, 0);
		EraOneMk34Access.soundAt(p.serverLevel(), p.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.2f, 1.4f);
	}

	/** A short, hidden Invisibility the tick refreshes; the armour is not drawn on an invisible Iron Man. */
	private static void invisible(ServerPlayer p) {
		MobEffectInstance inv = p.getEffect(MobEffects.INVISIBILITY);
		if (inv == null || inv.isAmbient() && inv.getDuration() < 10) {
			p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 20, 0, true, false, false));
		}
	}

	public static boolean cloakHidden(LivingEntity p) {
		S s = peek(p);
		return s != null && s.cloak;
	}

	/** {@code Mob.setTarget}: nothing senses him; only a boss, and only up close. */
	static boolean hides(Mob self, LivingEntity target) {
		return cloakHidden(target) && !(EraFourCommon.immovable(self) && self.distanceTo(target) <= CLOAK_BOSS_NOTICE);
	}

	/** Spider-Sense: this blow comes from somebody nobody can feel coming. */
	public static boolean unfelt(LivingEntity attacker) {
		S s = peek(attacker);
		return s != null && (s.cloak || s.strikeTick == attacker.level().getGameTime());
	}

	/** {@code IronManComicMoves.fire}: an attack went off, which shows him. Its hits may still be on their way. */
	public static void moved(ServerPlayer p, IronManComicKit.Move m, boolean pressed, boolean ok) {
		if (m.damage() > 0f && (ok || pressed && m.input() == IronManComicKit.Input.HOLD)) {
			struck(p);
		}
	}

	private static void struck(ServerPlayer p) {
		S s = peek(p);
		if (s != null && s.cloak) {
			s.strikeUntil = p.level().getGameTime() + CLOAK_STRIKE_TICKS;
			cloakOff(p, s, true);
		}
	}

	/** {@code IronManDamage}, outgoing: the first attack out of the cloak hits harder. */
	public static float outgoing(ServerPlayer p, DamageSource source) {
		S s = peek(p);
		if (s == null || EraThreeCommon.sentryActing || source.getDirectEntity() instanceof com.projecthero.mod.ironman.entity.IronManSentryEntity) {
			return 1f;
		}
		long now = p.level().getGameTime();
		if (s.strikeTick == now) {
			return CLOAK_STRIKE; // everything the same attack hits
		}
		if (s.cloak) {
			cloakOff(p, s, true);
		} else if (s.strikeUntil < now) {
			return 1f;
		}
		s.strikeUntil = 0L;
		s.strikeTick = now;
		return CLOAK_STRIKE;
	}

	// ================================================================== 2. Gravity Grips

	/** Either side: do walls and ceilings hold him ({@code SpiderClimb.profile})? */
	public static boolean gripping(Player p) {
		com.projecthero.mod.ironman.data.TonyStarkState st = p.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.TONY_STARK_STATE, null);
		return st != null && EraThreeCommon.lit(st, SUIT, CELL_GRIPS) != 0L && SUIT.equals(com.projecthero.mod.ironman.suit.SuitParts.suitId(p));
	}

	// ================================================================== 3. Magnetic Pulse

	private static boolean metal(LivingEntity e) {
		if (MachineHack.machine(e) || e instanceof IronGolem || e instanceof Player q && IronManArmor.wornSuitId(q) != null) {
			return true;
		}
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			if (e.getItemBySlot(slot).getItem() instanceof ArmorItem a && !a.getMaterial().equals(ArmorMaterials.LEATHER) && !a.getMaterial().equals(ArmorMaterials.TURTLE)) {
				return true;
			}
		}
		return false;
	}

	/** V let go early throws everything away; held {@link #PULSE_HOLD_TICKS} it drags everything in for as long as it is held. */
	private static void pulseKey(ServerPlayer p, S s, boolean pressed) {
		if (pressed) {
			s.pulseDown = EraThreeCommon.cooledDown(p, SUIT, ArmourySpec.W_X_PULSE) && canPay(p, PULSE_ENERGY) ? p.level().getGameTime() : -1L;
			return;
		}
		if (s.pulling > 0) {
			s.pulling = 0;
		} else if (s.pulseDown >= 0L) {
			paid(p, ArmourySpec.W_X_PULSE, PULSE_COOLDOWN_TICKS, PULSE_ENERGY, () -> {
				pulse(p);
				return true;
			});
		}
		s.pulseDown = -1L;
	}

	static void pulse(ServerPlayer p) {
		Vec3 c = p.position().add(0, 1, 0);
		for (LivingEntity e : EraOneMk34Access.around(p, c, PULSE_METAL_RADIUS)) {
			boolean m = metal(e);
			if ((m || e.distanceToSqr(p) <= PULSE_RADIUS * PULSE_RADIUS) && EraOneMk34Access.hit(p, e, m ? PULSE_METAL_DAMAGE : PULSE_DAMAGE) && !EraFourCommon.immovable(e)) {
				EraOneMk34Access.shove(e, c, PULSE_SHOVE * (m ? PULSE_METAL : 1), 0.45);
			}
		}
		ArsenalEntity.show(p, ArsenalEntity.WAVE, c, Vec3.ZERO, 14, (float) PULSE_RADIUS);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_MAGNET, 10);
		EraOneMk34Access.sound(p, IronManSounds.SURGE_CRACKLE, 1.2f, 0.6f);
		EraOneMk34Access.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.4f, 1.7f);
	}

	private static void pullTick(ServerPlayer p, S s) {
		Vec3 c = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(2.0)).add(0, 0.6, 0);
		for (LivingEntity e : EraOneMk34Access.around(p, c, PULSE_METAL_RADIUS)) {
			boolean m = metal(e);
			Vec3 gap = c.subtract(e.position());
			if (EraFourCommon.immovable(e) || !m && e.distanceToSqr(p) > PULSE_RADIUS * PULSE_RADIUS || gap.lengthSqr() < 1.5) {
				continue;
			}
			e.setDeltaMovement(gap.normalize().scale(Math.min(gap.length() * 0.25, m ? 0.95 : 0.6)).add(0, 0.06, 0));
			e.hurtMarked = true;
			e.resetFallDistance();
			if (s.pulling % 8 == 1 && p.level() instanceof ServerLevel) {
				ArsenalEntity.magnet(p, e, true, 8);
			}
		}
		if (s.pulling % 8 == 1) {
			EraOneMk34Access.sound(p, IronManSounds.SURGE_CRACKLE, 0.7f, 0.8f);
			EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_MAGNET, 10);
		}
	}

	// ================================================================== 4. Repulsor Shield (IronManArmoury's shield; this is what comes back out)

	static void shieldStopped(ServerPlayer p, float damage) {
		state(p).stopped += damage;
	}

	/** It is let go, or it broke: part of what it stopped goes back out of his front. Returns that damage. */
	static float shieldDown(ServerPlayer p) {
		S s = state(p);
		float back = Math.min(SHIELD_BACK_MAX, s.stopped * SHIELD_BACK);
		s.stopped = 0f;
		if (back < 1f || !p.isAlive()) {
			return 0f;
		}
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		for (LivingEntity e : EraOneMk34Access.cone(p, eye, look, SHIELD_BACK_RANGE, SHIELD_BACK_HALF_ANGLE)) {
			if (EraOneMk34Access.hit(p, e, back)) {
				EraOneMk34Access.shove(e, p.position(), 0.8 + back / 40.0, 0.25);
			}
		}
		ArsenalEntity.show(p, ArsenalEntity.SONIC, eye.add(look.scale(0.6)).add(0, -0.25, 0), look, 14, 0.5f + back / SHIELD_BACK_MAX * 0.4f);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_BLAST, 1.0f, 0.7f);
		return back;
	}

	// ================================================================== 5. Plate Storm

	/** The plates are off him: only the inner suit protects. */
	public static boolean platesOut(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.storm > 0;
	}

	private static boolean storm(ServerPlayer p, S s) {
		s.storm = 1;
		toggled(p, s);
		ArsenalEntity.show(p, ArsenalEntity.PLATES, p.position(), Vec3.ZERO, STORM_TICKS, (float) STORM_RADIUS);
		EraOneMk34Access.sound(p, IronManSounds.CASE_UNFOLD, 1.0f, 1.2f);
		return true;
	}

	private static void stormTick(ServerPlayer p, S s) {
		if (s.storm % STORM_EVERY == 0) {
			Vec3 c = p.position().add(0, 1, 0);
			for (LivingEntity e : EraOneMk34Access.around(p, c, STORM_RADIUS)) {
				if (EraOneMk34Access.hit(p, e, STORM_DAMAGE)) {
					EraOneMk34Access.shove(e, c, 0.35, 0.05);
					p.serverLevel().sendParticles(ParticleTypes.CRIT, e.getX(), e.getY(0.6), e.getZ(), 6, 0.2, 0.3, 0.2, 0.2);
				}
			}
			EraOneMk34Access.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5f, 1.5f);
		}
		if (++s.storm > STORM_TICKS) {
			s.storm = 0;
			toggled(p, s);
			EraOneMk34Access.sound(p, IronManSounds.CLAP_CLANG, 0.7f, 1.4f);
		}
	}

	private static void bare(ServerPlayer p, boolean on) {
		for (var a : List.of(Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS)) {
			AttributeInstance at = p.getAttribute(a);
			if (at != null && at.hasModifier(BARE_ARMOUR.id()) != on) {
				if (on) {
					at.addTransientModifier(BARE_ARMOUR);
				} else {
					at.removeModifier(BARE_ARMOUR.id());
				}
			}
		}
	}

	// ================================================================== 7. EMP Burst

	static boolean emp(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		Vec3 c = p.position().add(0, 1, 0);
		for (LivingEntity e : EraOneMk34Access.around(p, c, EMP_RADIUS)) {
			boolean machine = MachineHack.machine(e);
			if (e instanceof ServerPlayer victim) {
				IronManArmoury.breakShield(victim);
				EraThreeWraith.jam(victim);
			}
			EraOneMk34Access.hit(p, e, machine ? EMP_MACHINE_DAMAGE : EMP_DAMAGE);
			if (e instanceof UltronDroneEntity d && d.isShieldCarrier() && d.isAlive()) {
				d.kill(); // the shield it feeds goes out
			} else if (machine && e.isAlive()) {
				EraFourExtremis.stun(p, e, EMP_STUN_TICKS, EMP_STUN_TICKS / 3);
			}
			if (machine || e instanceof Player) {
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getY(0.6), e.getZ(), 14, 0.3, 0.5, 0.3, 0.15);
			}
		}
		ArsenalEntity.show(p, ArsenalEntity.WAVE, c, Vec3.ZERO, 14, (float) EMP_RADIUS);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK5_JAMMER, IronManAbilityFx.MK5_JAMMER_TICKS);
		EraOneMk34Access.soundAt(level, c, SoundEvents.BEACON_DEACTIVATE, 1.4f, 1.3f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.WARDEN_SONIC_BOOM, 0.5f, 1.8f);
		return true;
	}

	// ================================================================== 8. Laser Array

	private static void laserTick(ServerPlayer p, S s) {
		double k = (s.lasers - 1.0) / (LASER_TICKS - 1.0), turn = -LASER_ARC + 2 * LASER_ARC * k;
		Vec3[] w = EraTwoMk6Moves.wrists(p);
		Vec3 look = p.getLookAngle();
		for (int i = 0; i < 2; i++) {
			Vec3 dir = look.yRot((float) Math.toRadians(i == 0 ? turn : -turn));
			if (i == 0) {
				BeamClash.report(p, w[i], dir, LASER_RANGE, LASER_CLASH, EraTwoMk6Moves.LASER_COLOUR);
				if (BeamClash.locked(p)) {
					break;
				}
			}
			Vec3 end = w[i].add(dir.scale(EraOneMk34Access.wallDistance(p, w[i], dir, LASER_RANGE)));
			for (LivingEntity e : EraOneMk34Access.along(p, w[i], end, 0.9)) {
				if (s.cut.add(e.getId())) {
					EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, LASER_DAMAGE);
				}
			}
			EraOneMk34Access.broadcastBeam(p, w[i], end, EraTwoMk6Moves.BEAM_LASER);
		}
		IronManAbilityFx.hold(p, IronManAbilityFx.MK6_WRIST_LASERS);
		if (s.lasers % 6 == 1) {
			IronManSounds.play(p, IronManSounds.LASER, 0.8f, 1.2f);
		}
		if (++s.lasers > LASER_TICKS) {
			s.lasers = 0;
		}
	}

	// ================================================================== 9. Speed of Thought

	/** The speedsters' slow, for four of his own seconds. */
	private static boolean think(ServerPlayer p, S s) {
		s.thinking = true;
		SuperSpeedTimeSlow.start(p, THOUGHT_TICKS);
		s.thinking = SuperSpeedTimeSlow.isCasting(p);
		if (s.thinking) {
			toggled(p, s);
			EraOneMk34Access.sound(p, SoundEvents.BEACON_ACTIVATE, 0.8f, 1.8f);
		}
		return s.thinking;
	}

	/** {@code SuperSpeedTimeSlow}: may he hold the slow? */
	public static boolean thinking(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.thinking && Extremis.active(p);
	}

	private static void stopThinking(ServerPlayer p, S s) {
		if (s.thinking) {
			s.thinking = false;
			if (SuperSpeedTimeSlow.isCasting(p)) {
				SuperSpeedTimeSlow.end(p, false);
			}
			toggled(p, s);
		}
	}

	// ================================================================== every tick

	static void tick(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		boolean on = p.isAlive() && SUIT.equals(com.projecthero.mod.ironman.suit.SuitParts.suitId(p));
		if (s == null) {
			if (on && p.tickCount % 20 == 0 && (EraThreeCommon.lit(TonyStark.state(p), SUIT, CELL_V) != 0L || gripping(p))) {
				toggled(p, state(p)); // a note left over from before a log-out
			}
			return;
		}
		if (!on || EraThreeWraith.jammed(p)) {
			off(p, s);
			if (!on) {
				PLAYERS.remove(p.getUUID());
			}
			return;
		}
		if (s.cloak) {
			invisible(p);
			if (!IronManEnergy.drainRunning(p, SUIT, CLOAK_ENERGY_PER_SECOND / 20f)) {
				cloakOff(p, s, true);
			}
		}
		if (s.grips && !IronManEnergy.drainRunning(p, SUIT, GRIPS_ENERGY_PER_SECOND / 20f)) {
			s.grips = false;
			toggled(p, s);
			EraFourExtremis.say(p, "grips_off");
		}
		if (s.pulseDown >= 0L && s.pulling == 0 && p.level().getGameTime() - s.pulseDown >= PULSE_HOLD_TICKS) {
			s.pulseDown = -1L;
			paid(p, ArmourySpec.W_X_PULSE, PULSE_COOLDOWN_TICKS, PULSE_ENERGY, () -> {
				s.pulling = 1;
				return true;
			});
		}
		if (s.pulling > 0) {
			pullTick(p, s);
			if (s.pulling > 0 && ++s.pulling > PULSE_PULL_TICKS) {
				s.pulling = 0;
			}
		}
		if (s.storm > 0) {
			stormTick(p, s);
		}
		bare(p, s.storm > 0);
		if (s.lasers > 0) {
			laserTick(p, s);
		}
		if (s.thinking && (!SuperSpeedTimeSlow.isCasting(p) || !Extremis.active(p))) {
			stopThinking(p, s);
		}
	}

	private static void off(ServerPlayer p, S s) {
		stopThinking(p, s);
		cloakOff(p, s, false);
		s.grips = false;
		s.pulling = s.lasers = s.storm = 0;
		s.pulseDown = -1L;
		s.stopped = 0f;
		bare(p, false);
		toggled(p, s);
	}

	/** Another weapon is picked: what V holds down stops. The cloak and the grips stay on until they are switched off. */
	static void unequip(ServerPlayer p) {
		S s = peek(p);
		if (s != null) {
			s.pulling = 0;
			s.pulseDown = -1L;
		}
	}

	static void forget(ServerPlayer p) {
		S s = PLAYERS.remove(p.getUUID());
		if (s != null) {
			bare(p, false);
			if (s.thinking && SuperSpeedTimeSlow.isCasting(p)) {
				SuperSpeedTimeSlow.end(p, false);
			}
		}
	}
}
