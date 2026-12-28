package com.projecthero.mod.ironman.ability.era1;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.ironman.nanite.NaniteForm;
import com.projecthero.mod.ironman.nanite.Nanites;
import com.projecthero.mod.ironman.suit.EraFour;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Era IV: the moves of the Mk XVI Extremis, the prototype (docs/IRONMAN_ERA4_PLAN.md). G Nano Blade / Battering Ram, X Nano
 * Boosters / Grapple Line, C tap Extremis Surge / hold Reactor Overload, Sneak+C Nanite Spikes, V Nano Shield and Foot Clamps. R, Z and
 * the wheel are the shared kit ({@link ArmourySpec}). Every number is a constant here. "Nanites" in a comment: borrowed = they come back,
 * used = gone.
 */
public final class EraFourExtremis {
	public static final String SUIT = EraFour.EXTREMIS;
	public static final String BLADE_ID = "e4mk16_nano_blade";
	public static final String RAM_ID = "e4mk16_battering_ram";
	public static final String BOOST_ID = "e4mk16_nano_boosters";
	public static final String GRAPPLE_ID = "e4mk16_grapple_line";
	/** The C key's kit move; its tap is the Surge. */
	public static final String C_ID = "e4mk16_extremis_surge";
	public static final String OVERLOAD_ID = "e4mk16_reactor_overload";
	public static final String SPIKES_ID = "e4mk16_nanite_spikes";

	public static final float BLADE_DAMAGE = 30f, BLADE_NANITES = 80f, BLADE_ENERGY = 14f;
	public static final double BLADE_REACH = 5.0, BLADE_HALF_ANGLE = 50.0;
	public static final int BLADE_TICKS = 14, BLADE_COOLDOWN_TICKS = 40;

	public static final float RAM_DAMAGE = 40f, RAM_NANITES = 160f, RAM_USES = 20f, RAM_ENERGY = 26f;
	public static final double RAM_REACH = 5.5, RAM_HALF_ANGLE = 35.0, RAM_SHOVE = 3.0;
	public static final int RAM_TICKS = 18, RAM_HIT_AT = 5, RAM_COOLDOWN_TICKS = 140;

	public static final double BOOST_BLOCKS = 16.0, BOOST_SPEED = 1.6, BOOST_WIDTH = 1.3;
	public static final float BOOST_DAMAGE = 20f, BOOST_ENERGY = 16f;
	public static final int BOOST_COOLDOWN_TICKS = 100;

	public static final double GRAPPLE_RANGE = 32.0, GRAPPLE_SPEED = 1.5;
	public static final float GRAPPLE_DAMAGE = 10f, GRAPPLE_NANITES = 40f, GRAPPLE_ENERGY = 10f;
	public static final int GRAPPLE_COOLDOWN_TICKS = 100, GRAPPLE_MAX_TICKS = 40;

	public static final float SURGE_HEAL = 12f, SURGE_USES = 200f, SURGE_DAMAGE = 1.25f, SURGE_ENERGY = 40f;
	public static final double SURGE_SPEED = 0.4;
	public static final int SURGE_TICKS = 160, SURGE_COOLDOWN_TICKS = 700;

	public static final double SPIKES_RADIUS = 6.0;
	public static final float SPIKES_DAMAGE = 28f, SPIKES_NANITES = 100f, SPIKES_USES = 40f, SPIKES_ENERGY = 26f;
	public static final int SPIKES_TICKS = 24, SPIKES_HIT_AT = 3, SPIKES_COOLDOWN_TICKS = 200;

	public static final float CLAMPS_NANITES = 40f, CLAMPS_ENERGY = 5f;
	public static final int CLAMPS_COOLDOWN_TICKS = 10;

	/** The prototype's glow, a hot orange. */
	static final DustParticleOptions HOT = new DustParticleOptions(new org.joml.Vector3f(1f, 0.55f, 0.16f), 1.1f);

	private static final ResourceLocation SPEED_MOD = ProjectHeroMod.id("iron_man_extremis_surge");
	private static final ResourceLocation CLAMP_MOD = ProjectHeroMod.id("iron_man_foot_clamps");

	/** Per-player runtime: numbers and ids only. */
	private static final class S {
		int ram, spikes; // ticks since the press, 0 = none
		int grapple;
		int grappled = -1; // the entity on the hook, -1 = a wall
		Vec3 hook = Vec3.ZERO;
		long surgeUntil;
		boolean clamped;
		Vec3 clampAt = Vec3.ZERO;
	}

	private static final Map<UUID, S> PLAYERS = new HashMap<>();

	private EraFourExtremis() {
	}

	static void init() {
		EraOneMk3Moves.tap(BLADE_ID, (p, suit, m) -> blade(p));
		EraOneMk3Moves.tap(RAM_ID, (p, suit, m) -> ram(p));
		EraOneMk3Moves.tap(BOOST_ID, (p, suit, m) -> boost(p));
		EraOneMk3Moves.tap(GRAPPLE_ID, (p, suit, m) -> grapple(p));
		EraThreeCommon.registerC(new EraThreeCommon.CKey(SUIT, C_ID, OVERLOAD_ID, C_ID, SURGE_COOLDOWN_TICKS, SURGE_ENERGY, EraFourExtremis::surge));
	}

	public static void registerSneakC() {
		IronManSneakC.register(SUIT, IronManSneakC.tap(SPIKES_ID, SPIKES_COOLDOWN_TICKS, SPIKES_DAMAGE, Items.POINTED_DRIPSTONE, SPIKES_ENERGY), (p, pressed) -> {
			if (pressed && spikes(p)) {
				IronManSneakC.wentOff(p, SUIT);
			}
		});
	}

	static void clear() {
		PLAYERS.clear();
	}

	static void forget(ServerPlayer p) {
		release(p);
		PLAYERS.remove(p.getUUID());
	}

	private static S state(ServerPlayer p) {
		return PLAYERS.computeIfAbsent(p.getUUID(), k -> new S());
	}

	// ================================================================== G

	private static boolean blade(ServerPlayer p) {
		if (!Nanites.can(p, BLADE_NANITES, false)) {
			return false;
		}
		letGo(p);
		EraFourCommon.form(p, NaniteForm.BLADE, BLADE_NANITES, BLADE_TICKS, Vec3.ZERO);
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		ServerLevel level = p.serverLevel();
		for (LivingEntity e : EraOneMk34Access.cone(p, eye, look, BLADE_REACH, BLADE_HALF_ANGLE)) {
			if (EraOneMk34Access.hit(p, e, BLADE_DAMAGE)) {
				EraOneMk34Access.shove(e, p.position(), 0.5, 0.1);
				Vec3 c = EraOneMk34Access.centre(e);
				level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 10, 0.3, 0.3, 0.3, 0.3);
				level.sendParticles(HOT, c.x, c.y, c.z, 6, 0.3, 0.3, 0.3, 0);
			}
		}
		Vec3 at = eye.add(look.scale(2.2)).add(0, -0.4, 0);
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_SERVO_PUNCH, IronManAbilityFx.MK3_PUNCH_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.LASER_START, 0.5f, 1.7f);
		EraOneMk34Access.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.8f);
		return true;
	}

	private static boolean ram(ServerPlayer p) {
		S s = state(p);
		if (s.ram > 0 || !Nanites.can(p, RAM_NANITES, true)) {
			return false;
		}
		letGo(p);
		EraFourCommon.form(p, NaniteForm.RAM, RAM_NANITES, RAM_TICKS, Vec3.ZERO);
		s.ram = 1;
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_CHARGED_BLAST, RAM_TICKS);
		EraOneMk34Access.sound(p, SoundEvents.PISTON_EXTEND, 1.0f, 0.7f);
		return true;
	}

	private static void ramHit(ServerPlayer p) {
		Nanites.loseFrom(p, EraFourCommon.FORM, RAM_USES);
		Vec3 look = p.getLookAngle(), eye = p.getEyePosition();
		ServerLevel level = p.serverLevel();
		EraOneMk34Access.launch(p, look.multiply(1, 0.3, 1).normalize().scale(0.7));
		for (LivingEntity e : EraOneMk34Access.cone(p, eye, look, RAM_REACH, RAM_HALF_ANGLE)) {
			if (EraOneMk34Access.hit(p, e, RAM_DAMAGE)) {
				EraOneMk34Access.shove(e, p.position(), RAM_SHOVE, 0.45);
			}
		}
		Vec3 at = eye.add(look.scale(2.5)).add(0, -0.3, 0);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.ring(level, at, 1.4, HOT, 20);
		EraOneMk34Access.sound(p, IronManSounds.CLAP_CLANG, 1.0f, 0.6f);
		EraOneMk34Access.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.5f, 1.2f);
	}

	// ================================================================== X

	private static boolean boost(ServerPlayer p) {
		release(p);
		EraThreeDash.start(p, SUIT, BOOST_BLOCKS, BOOST_SPEED, IronManAbilityFx.DASH, (q, a, b, dir, hit) -> {
			for (LivingEntity e : EraOneMk34Access.along(q, a.add(0, 0.9, 0), b.add(dir.scale(0.8)).add(0, 0.9, 0), BOOST_WIDTH)) {
				if (hit.add(e.getId()) && EraOneMk34Access.hit(q, e, BOOST_DAMAGE)) {
					EraOneMk34Access.shove(e, q.position(), 0.9, 0.3);
				}
			}
			q.serverLevel().sendParticles(ParticleTypes.FLAME, a.x, a.y + 0.9, a.z, 6, 0.2, 0.3, 0.2, 0.03);
			q.serverLevel().sendParticles(HOT, a.x, a.y + 0.9, a.z, 5, 0.25, 0.4, 0.25, 0);
		}, null);
		EraOneMk34Access.sound(p, IronManSounds.DASH, 1.0f, 1.0f);
		IronManSounds.play(p, IronManSounds.FLIGHT_BURST, 0.8f, 1.2f);
		return true;
	}

	/** Shift+X: whoever is on the crosshair comes to you (a boss doesn't: you go to it), else you go where the hook bites. */
	private static boolean grapple(ServerPlayer p) {
		if (!Nanites.can(p, GRAPPLE_NANITES, false)) {
			return false;
		}
		LivingEntity e = EraOneMk34Access.target(p, GRAPPLE_RANGE);
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		double wall = EraOneMk34Access.wallDistance(p, eye, look, GRAPPLE_RANGE);
		if (e == null && wall >= GRAPPLE_RANGE - 0.01) {
			Nanites.say(p, "no_hold");
			return false;
		}
		release(p);
		S s = state(p);
		s.hook = e != null ? EraOneMk34Access.centre(e) : eye.add(look.scale(wall));
		s.grappled = e == null ? -1 : e.getId();
		s.grapple = 1;
		if (e != null) {
			EraOneMk34Access.hit(p, e, GRAPPLE_DAMAGE);
		}
		EraFourCommon.form(p, NaniteForm.GRAPPLE, GRAPPLE_NANITES, GRAPPLE_MAX_TICKS + NaniteForm.GROW_TICKS, s.hook);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_THROW, 10);
		EraOneMk34Access.sound(p, SoundEvents.TRIDENT_THROW.value(), 1.0f, 1.3f);
		EraOneMk34Access.sound(p, SoundEvents.CHAIN_PLACE, 1.0f, 1.0f);
		return true;
	}

	private static void grappleTick(ServerPlayer p, S s) {
		LivingEntity e = s.grappled >= 0 && p.serverLevel().getEntity(s.grappled) instanceof LivingEntity l && l.isAlive() ? l : null;
		if (s.grappled >= 0 && e == null || s.grapple > GRAPPLE_MAX_TICKS || p.isShiftKeyDown() && s.grapple > 10) {
			letGo(p);
			return;
		}
		s.grapple++;
		if (e != null && !EraFourCommon.immovable(e)) {
			Vec3 to = p.getEyePosition().add(p.getLookAngle().scale(1.8)).add(0, -0.6, 0), v = to.subtract(e.position());
			if (v.length() < 1.5) {
				e.setDeltaMovement(Vec3.ZERO);
				e.hurtMarked = true;
				letGo(p);
				return;
			}
			e.setDeltaMovement(v.normalize().scale(Math.min(GRAPPLE_SPEED, v.length() * 0.5)));
			e.hurtMarked = true;
			e.resetFallDistance();
			return;
		}
		Vec3 to = e != null ? EraOneMk34Access.centre(e) : s.hook, v = to.subtract(p.position().add(0, 1.0, 0));
		double left = v.length();
		if (left < (e != null ? 2.5 + e.getBbWidth() * 0.5 : 1.6)) {
			EraOneMk34Access.launch(p, new Vec3(0, 0.25, 0));
			letGo(p);
			return;
		}
		EraOneMk34Access.launch(p, v.normalize().scale(Math.min(GRAPPLE_SPEED, 0.4 + left * 0.3)));
		p.resetFallDistance();
	}

	private static void letGo(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s != null && s.grapple > 0) {
			s.grapple = 0;
			s.grappled = -1;
			EraFourCommon.unform(p);
		}
	}

	// ================================================================== C and Sneak+C

	private static boolean surge(ServerPlayer p) {
		if (!Nanites.can(p, SURGE_USES, false)) {
			return false;
		}
		Nanites.use(p, SURGE_USES);
		p.heal(SURGE_HEAL);
		state(p).surgeUntil = p.level().getGameTime() + SURGE_TICKS;
		set(p, Attributes.MOVEMENT_SPEED, SPEED_MOD, SURGE_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, true);
		EraThreeCommon.flag(p, SUIT, 6, Long.MAX_VALUE);
		Vec3 c = EraOneMk34Access.chest(p);
		ServerLevel level = p.serverLevel();
		level.sendParticles(HOT, c.x, c.y, c.z, 50, 0.4, 0.7, 0.4, 0);
		level.sendParticles(ParticleTypes.HEART, c.x, c.y + 0.9, c.z, 6, 0.4, 0.2, 0.4, 0);
		EraOneMk34Access.groundRing(level, p.position(), 2.5, 24);
		EraOneMk34Access.pose(p, IronManAbilityFx.COMIC_FLARE, 14);
		EraOneMk34Access.sound(p, IronManSounds.SURGE_PULSE, 1.0f, 1.2f);
		return true;
	}

	/** Is the Extremis Surge running on this player? */
	public static boolean surging(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		return s != null && s.surgeUntil > p.level().getGameTime() && EraFourCommon.wearing(p, SUIT);
	}

	private static boolean spikes(ServerPlayer p) {
		S s = state(p);
		if (s.spikes > 0 || !Nanites.can(p, SPIKES_NANITES, true)) {
			return false;
		}
		letGo(p);
		Vec3 at = EraOneMk34Access.groundAt(p, p.position());
		EraFourCommon.form(p, NaniteForm.SPIKES, SPIKES_NANITES, SPIKES_TICKS, at);
		s.spikes = 1;
		s.hook = at;
		EraOneMk34Access.pose(p, IronManAbilityFx.MK2_POUND_SLAM, IronManAbilityFx.MK2_SLAM_TICKS);
		EraOneMk34Access.sound(p, SoundEvents.PISTON_EXTEND, 1.0f, 0.5f);
		return true;
	}

	private static void spikesHit(ServerPlayer p, Vec3 at) {
		Nanites.loseFrom(p, EraFourCommon.FORM, SPIKES_USES);
		EraFourCommon.spikesHit(p, at, SPIKES_RADIUS, SPIKES_DAMAGE);
	}

	// ================================================================== V

	/** Foot Clamps: on until V again (or X, or taking off). Nothing moves you. */
	static boolean clamps(ServerPlayer p) {
		S s = state(p);
		if (s.clamped) {
			release(p);
			EraOneMk34Access.sound(p, SoundEvents.PISTON_CONTRACT, 0.8f, 1.3f);
			return true;
		}
		if (!p.onGround()) {
			Nanites.say(p, "need_ground");
			return false;
		}
		if (!Nanites.can(p, CLAMPS_NANITES, false)) {
			return false;
		}
		letGo(p);
		s.clamped = true;
		s.clampAt = p.position();
		EraFourCommon.form(p, NaniteForm.CLAMPS, 0f, 0, s.clampAt);
		Nanites.borrow(p, "clamps", CLAMPS_NANITES);
		clampModifiers(p, true);
		EraOneMk34Access.sound(p, SoundEvents.PISTON_EXTEND, 0.9f, 1.3f);
		EraOneMk34Access.sound(p, SoundEvents.ANVIL_LAND, 0.4f, 1.6f);
		return true;
	}

	public static boolean clamped(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		return s != null && s.clamped;
	}

	private static void clampModifiers(ServerPlayer p, boolean on) {
		set(p, Attributes.KNOCKBACK_RESISTANCE, CLAMP_MOD, 1.0, AttributeModifier.Operation.ADD_VALUE, on);
		set(p, Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, CLAMP_MOD, 1.0, AttributeModifier.Operation.ADD_VALUE, on);
		set(p, Attributes.MOVEMENT_SPEED, CLAMP_MOD, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, on);
		set(p, Attributes.JUMP_STRENGTH, CLAMP_MOD, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, on);
	}

	/** The clamps open and the grapple lets go. */
	static void release(ServerPlayer p) {
		letGo(p);
		S s = PLAYERS.get(p.getUUID());
		if (s != null && s.clamped) {
			s.clamped = false;
			clampModifiers(p, false);
			Nanites.giveBack(p, "clamps");
			if (NaniteForm.of(p).kind() == NaniteForm.CLAMPS) {
				EraFourCommon.unform(p);
			}
		}
	}

	private static void clampTick(ServerPlayer p, S s) {
		if (p.getAbilities().flying || p.isPassenger() || p.position().distanceToSqr(s.clampAt) > 25.0) {
			release(p); // took off, or was taken somewhere else on purpose (a teleport)
			return;
		}
		Vec3 off = p.position().subtract(s.clampAt);
		if (off.multiply(1, 0, 1).lengthSqr() > 0.04 || off.y > 0.3) {
			p.teleportTo(s.clampAt.x, s.clampAt.y, s.clampAt.z);
		}
		if (p.getDeltaMovement().multiply(1, 0, 1).lengthSqr() > 1.0e-4) {
			p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0);
			p.hurtMarked = true;
		}
		if (NaniteForm.of(p).kind() == NaniteForm.NONE) { // another weapon was formed in between
			EraFourCommon.form(p, NaniteForm.CLAMPS, 0f, 0, s.clampAt);
		}
	}

	// ================================================================== tick

	static void tick(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s == null) {
			return;
		}
		if (!p.isAlive() || !EraFourCommon.wearing(p, SUIT)) {
			forget(p);
			set(p, Attributes.MOVEMENT_SPEED, SPEED_MOD, 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, false);
			EraThreeCommon.flag(p, SUIT, 6, null);
			return;
		}
		if (s.ram > 0 && s.ram++ == RAM_HIT_AT) {
			ramHit(p);
			s.ram = 0;
		}
		if (s.spikes > 0 && s.spikes++ == SPIKES_HIT_AT) {
			spikesHit(p, s.hook);
			s.spikes = 0;
		}
		if (s.grapple > 0) {
			grappleTick(p, s);
		}
		if (s.clamped) {
			clampTick(p, s);
		}
		if (s.surgeUntil != 0L) {
			if (s.surgeUntil <= p.level().getGameTime()) {
				s.surgeUntil = 0L;
				set(p, Attributes.MOVEMENT_SPEED, SPEED_MOD, 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, false);
				EraThreeCommon.flag(p, SUIT, 6, null);
			} else if (p.tickCount % 3 == 0) {
				p.serverLevel().sendParticles(HOT, p.getX(), p.getY() + 1.0, p.getZ(), 2, 0.3, 0.6, 0.3, 0);
			}
		}
	}

	private static void set(ServerPlayer p, Holder<Attribute> attribute, ResourceLocation id, double amount, AttributeModifier.Operation op, boolean on) {
		AttributeInstance a = p.getAttribute(attribute);
		if (a == null) {
			return;
		}
		if (on) {
			a.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
		} else {
			a.removeModifier(id);
		}
	}
}
