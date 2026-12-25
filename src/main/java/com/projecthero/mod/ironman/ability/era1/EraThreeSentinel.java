package com.projecthero.mod.ironman.ability.era1;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.entity.AegisDomeEntity;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.quirk.QuirkThreat;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Era III: the Mk XI SENTINEL's own moves (docs/IRONMAN_ERA3_PLAN.md). The protector: G Bulwark Bash / Guardian's Challenge,
 * X Shield Charge / Guardian Leap, C tap Aegis Dome. Passive Guard Plating: hits from the front do less, hits from behind more. R, Z
 * and V are the shared kit ({@link ArmourySpec}). Every number is a constant here.
 */
public final class EraThreeSentinel {
	public static final String SUIT = EraThree.SENTINEL;
	public static final String BASH_ID = "e3mk11_bulwark_bash";
	public static final String CHALLENGE_ID = "e3mk11_guardians_challenge";
	public static final String CHARGE_ID = "e3mk11_shield_charge";
	public static final String LEAP_ID = "e3mk11_guardian_leap";
	/** The C key's kit move; its tap is the dome. */
	public static final String C_ID = "e3mk11_aegis_dome";
	public static final String OVERLOAD_ID = "e3mk11_reactor_overload";

	public static final double BASH_REACH = 6.0;
	public static final double BASH_HALF_ANGLE = 40.0;
	public static final float BASH_DAMAGE = 26f;
	public static final double BASH_SHOVE = 1.5;
	public static final int BASH_SLOW_TICKS = 40;
	public static final float BASH_ENERGY = 30f; // v0.18.11 (user): barrier moves take more power (was 14)
	public static final int BASH_COOLDOWN_TICKS = 60;

	public static final double CHALLENGE_RADIUS = 10.0;
	public static final float CHALLENGE_DAMAGE = 16f;
	public static final int CHALLENGE_TICKS = 160;
	/** Damage you take while the challenge runs. */
	public static final float CHALLENGE_FACTOR = 0.7f;
	/** Threat put on a boss's table (bosses pick their own targets by it). */
	public static final float CHALLENGE_THREAT = 150f;
	public static final float CHALLENGE_ENERGY = 25f;
	public static final int CHALLENGE_COOLDOWN_TICKS = 320;

	public static final double CHARGE_BLOCKS = 12.0;
	public static final double CHARGE_SPEED = 1.2;
	public static final double CHARGE_WIDTH = 1.4;
	public static final float CHARGE_DAMAGE = 22f;
	public static final float CHARGE_WALL_DAMAGE = 12f;
	public static final float CHARGE_ENERGY = 45f; // was 18
	public static final int CHARGE_COOLDOWN_TICKS = 120;

	public static final double LEAP_RANGE = 30.0;
	public static final double LEAP_SPEED = 1.5;
	public static final float LEAP_DAMAGE = 18f;
	public static final double LEAP_RADIUS = 4.0;
	/** Absorption II = 4 bonus hearts. */
	public static final int LEAP_HEARTS_AMPLIFIER = 1;
	public static final int LEAP_HEARTS_TICKS = 160;
	public static final float LEAP_ENERGY = 22f;
	public static final int LEAP_COOLDOWN_TICKS = 200;

	public static final float DOME_RADIUS = 7f;
	public static final int DOME_TICKS = 240;
	public static final float DOME_HP = 400f;
	public static final float DOME_ENERGY = 220f; // was 60
	public static final int DOME_COOLDOWN_TICKS = 900;

	/** Guard Plating. */
	public static final float FRONT_FACTOR = 0.8f;
	public static final float BACK_FACTOR = 1.2f;

	// Sentry Mode: its own small dome
	public static final float SENTRY_DOME_RADIUS = 6f;
	public static final int SENTRY_DOME_TICKS = 160;
	public static final float SENTRY_DOME_HP = 250f;
	public static final int SENTRY_DOME_COOLDOWN_TICKS = 800;
	/** Share of its charge a dome costs. */
	public static final float SENTRY_DOME_COST = 0.08f;
	public static final double SENTRY_DOME_TRIGGER_RANGE = 10.0;
	public static final int SENTRY_DOME_ENEMIES = 3;

	/** Per-player runtime: numbers and entity ids only. */
	private static final class S {
		int chargeTick; // 0 = not charging
		Vec3 chargeFrom = Vec3.ZERO;
		Vec3 chargeDir = Vec3.ZERO;
		double chargeLen;
		final Set<Integer> carried = new HashSet<>();
		int leapTick; // 0 = not leaping
		int leapTicks;
		Vec3 leapFrom = Vec3.ZERO;
		Vec3 leapTo = Vec3.ZERO;
		double leapHeight;
		long challengeUntil;
		final Set<Integer> challenged = new HashSet<>();
	}

	private static final Map<UUID, S> PLAYERS = new HashMap<>();

	private EraThreeSentinel() {
	}

	static void init() {
		EraOneMk3Moves.tap(BASH_ID, (p, suit, m) -> bash(p));
		EraOneMk3Moves.tap(CHALLENGE_ID, (p, suit, m) -> challenge(p));
		EraOneMk3Moves.tap(CHARGE_ID, (p, suit, m) -> charge(p));
		EraOneMk3Moves.tap(LEAP_ID, (p, suit, m) -> leap(p));
		EraThreeCommon.registerC(new EraThreeCommon.CKey(SUIT, C_ID, OVERLOAD_ID, C_ID, DOME_COOLDOWN_TICKS, DOME_ENERGY,
				EraThreeSentinel::dome));
	}

	static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(EraThreeSentinel::serverTick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			PLAYERS.remove(handler.getPlayer().getUUID());
			EraThreeMarks.forget(handler.getPlayer().getUUID());
			EraThreeWraith.forget(handler.getPlayer().getUUID());
			EraThreeStarbound.forget(handler.getPlayer().getUUID());
		});
		AegisDomeEntity.initialize();
	}

	public static void clearSessionState() {
		PLAYERS.clear();
		EraThreeCommon.clearSessionState();
	}

	private static S state(ServerPlayer p) {
		return PLAYERS.computeIfAbsent(p.getUUID(), k -> new S());
	}

	// ================================================================== G

	private static boolean bash(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		Vec3 from = p.getEyePosition();
		ServerLevel level = p.serverLevel();
		for (LivingEntity e : EraOneMk34Access.cone(p, from, look, BASH_REACH, BASH_HALF_ANGLE)) {
			if (EraOneMk34Access.hit(p, e, BASH_DAMAGE)) {
				EraOneMk34Access.shove(e, p.position(), BASH_SHOVE, 0.3);
				e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, BASH_SLOW_TICKS, 1), p);
				Vec3 c = EraOneMk34Access.centre(e);
				level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 14, 0.3, 0.3, 0.3, 0.3);
			}
		}
		Vec3 wave = from.add(look.scale(1.8)).add(0, -0.4, 0);
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, wave.x, wave.y, wave.z, 3, 0.4, 0.3, 0.4, 0);
		level.sendParticles(IronManArmoury.SHIELD_STYLE.dustBig(), wave.x, wave.y, wave.z, 20, 0.6, 0.6, 0.6, 0.02);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK7_SHIELD_BASH, IronManAbilityFx.MK7_BASH_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.SHIELD_DEFLECT, 1.0f, 0.8f);
		EraOneMk34Access.sound(p, IronManSounds.PUNCH, 0.9f, 0.8f);
		return true;
	}

	private static boolean challenge(ServerPlayer p) {
		S s = state(p);
		ServerLevel level = p.serverLevel();
		s.challengeUntil = level.getGameTime() + CHALLENGE_TICKS;
		s.challenged.clear();
		for (LivingEntity e : EraOneMk34Access.around(p, p.position().add(0, 1, 0), CHALLENGE_RADIUS)) {
			EraOneMk34Access.hit(p, e, CHALLENGE_DAMAGE);
			if (e instanceof Mob && e.isAlive()) {
				s.challenged.add(e.getId());
				if (!QuirkThreat.add(e, p, CHALLENGE_THREAT)) {
					((Mob) e).setTarget(p);
				}
				Vec3 c = e.getEyePosition();
				level.sendParticles(ParticleTypes.ANGRY_VILLAGER, c.x, c.y + 0.6, c.z, 1, 0, 0, 0, 0);
			}
		}
		Vec3 feet = p.position().add(0, 0.2, 0);
		for (int i = 1; i <= 4; i++) {
			EraOneMk34Access.ring(level, feet, CHALLENGE_RADIUS * i / 4.0, IronManArmoury.SHIELD_STYLE.dustBig(), 14 * i);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK2_POUND_SLAM, IronManAbilityFx.MK2_SLAM_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.CLAP_CLANG, 1.2f, 0.7f);
		EraOneMk34Access.sound(p, IronManSounds.SURGE_PULSE, 1.0f, 0.8f);
		return true;
	}

	/** Is Guardian's Challenge running on this player? */
	public static boolean challenging(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		return s != null && s.challengeUntil > p.level().getGameTime();
	}

	// ================================================================== X

	private static boolean charge(ServerPlayer p) {
		S s = state(p);
		Vec3 dir = p.onGround() ? EraOneMk1Moves.flatLook(p) : p.getLookAngle().normalize();
		Vec3 from = p.position();
		double wall = Math.min(EraOneMk34Access.wallDistance(p, from.add(0, 0.6, 0), dir, CHARGE_BLOCKS + 0.6),
				EraOneMk34Access.wallDistance(p, from.add(0, 1.4, 0), dir, CHARGE_BLOCKS + 0.6));
		s.chargeFrom = from;
		s.chargeDir = dir;
		s.chargeLen = Math.max(0.0, Math.min(CHARGE_BLOCKS, wall - 0.6));
		s.carried.clear();
		s.leapTick = 0;
		p.resetFallDistance();
		EraOneMk34Access.sound(p, IronManSounds.DASH, 1.0f, 0.85f);
		IronManSounds.play(p, IronManSounds.FLIGHT_BURST, 0.9f, 0.9f);
		s.chargeTick = 1;
		chargeTick(p, s);
		return true;
	}

	private static void chargeTick(ServerPlayer p, S s) {
		double a = Math.min(s.chargeLen, (s.chargeTick - 1) * CHARGE_SPEED);
		double b = Math.min(s.chargeLen, s.chargeTick * CHARGE_SPEED);
		Vec3 pb = s.chargeFrom.add(s.chargeDir.scale(b));
		ServerLevel level = p.serverLevel();
		EraOneMk34Access.launch(p, s.chargeDir.scale(CHARGE_SPEED));
		p.resetFallDistance();
		EraOneMk34Access.pose(p, IronManAbilityFx.MK7_SHIELD_BASH, 4);
		for (LivingEntity e : EraOneMk34Access.along(p, s.chargeFrom.add(s.chargeDir.scale(a)).add(0, 0.9, 0),
				s.chargeFrom.add(s.chargeDir.scale(b + 1.2)).add(0, 0.9, 0), CHARGE_WIDTH)) {
			if (s.carried.add(e.getId())) {
				EraOneMk34Access.hit(p, e, CHARGE_DAMAGE);
			}
		}
		Vec3 front = pb.add(s.chargeDir.scale(1.5));
		for (int id : s.carried) {
			if (level.getEntity(id) instanceof LivingEntity e && e.isAlive() && !EraOneMk5Moves.boss(e)) {
				// dragged along in front of the shield
				Vec3 v = front.subtract(e.position()).multiply(1, 0, 1);
				double max = CHARGE_SPEED * 1.4;
				e.setDeltaMovement((v.length() > max ? v.normalize().scale(max) : v).add(0, s.chargeDir.y * CHARGE_SPEED, 0));
				e.hurtMarked = true;
				e.resetFallDistance();
			}
		}
		level.sendParticles(IronManArmoury.SHIELD_STYLE.dustBig(), pb.x, pb.y + 1, pb.z, 10, 0.5, 0.6, 0.5, 0.02);
		level.sendParticles(ParticleTypes.FLAME, pb.x, pb.y + 0.3, pb.z, 5, 0.2, 0.1, 0.2, 0.03);
		if (b >= s.chargeLen || !p.isAlive()) {
			endCharge(p, s);
		} else {
			s.chargeTick++;
		}
	}

	private static void endCharge(ServerPlayer p, S s) {
		s.chargeTick = 0;
		EraOneMk34Access.launch(p, s.chargeDir.scale(0.15));
		ServerLevel level = p.serverLevel();
		boolean wall = s.chargeLen < CHARGE_BLOCKS - 0.01;
		for (int id : s.carried) {
			if (level.getEntity(id) instanceof LivingEntity e && e.isAlive()) {
				if (wall) {
					e.invulnerableTime = 0;
					EraOneMk34Access.hit(p, e, CHARGE_WALL_DAMAGE);
				} else {
					EraOneMk34Access.shove(e, p.position(), 0.8, 0.25);
				}
			}
		}
		if (wall && !s.carried.isEmpty()) {
			Vec3 at = s.chargeFrom.add(s.chargeDir.scale(s.chargeLen + 1.0)).add(0, 1, 0);
			level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 0.3, 0.3, 0.3, 0);
			EraOneMk34Access.sound(p, IronManSounds.CLAP_CLANG, 1.0f, 0.9f);
		}
		s.carried.clear();
	}

	/** The friend the player is looking at within {@code range} (a player or pet you can't harm, or a villager...), or null. */
	static LivingEntity friendInSight(ServerPlayer p, double range) {
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		LivingEntity best = null;
		double bestDot = Math.cos(Math.toRadians(7.0));
		for (LivingEntity e : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range),
				e -> e != p && e.isAlive() && !e.isSpectator() && friend(p, e))) {
			Vec3 to = EraOneMk34Access.centre(e).subtract(eye);
			double dot = to.normalize().dot(look);
			if (to.length() <= range && dot > bestDot && p.hasLineOfSight(e)) {
				bestDot = dot;
				best = e;
			}
		}
		return best;
	}

	/** Squad mates and pets (yours and theirs): whoever the owner cannot harm. */
	static boolean friend(ServerPlayer p, LivingEntity e) {
		return !(e instanceof net.minecraft.world.entity.decoration.ArmorStand) && !HeroTargets.canHarm(p, e)
				&& (e instanceof net.minecraft.world.entity.player.Player || HeroTargets.ownerOf(e) != null);
	}

	private static boolean leap(ServerPlayer p) {
		S s = state(p);
		LivingEntity friend = friendInSight(p, LEAP_RANGE);
		Vec3 to;
		if (friend != null) {
			Vec3 back = p.position().subtract(friend.position()).multiply(1, 0, 1);
			to = friend.position().add(back.lengthSqr() < 0.01 ? Vec3.ZERO : back.normalize().scale(1.2));
		} else {
			to = EraOneMk34Access.groundAt(p, EraOneMk34Access.aimPoint(p, LEAP_RANGE));
		}
		double dist = to.distanceTo(p.position());
		s.chargeTick = 0;
		s.leapFrom = p.position();
		s.leapTo = to;
		s.leapHeight = Math.min(5.0, 1.0 + dist * 0.2);
		s.leapTicks = Math.max(6, (int) Math.ceil(dist / LEAP_SPEED));
		s.leapTick = 1;
		EraOneMk34Access.pose(p, IronManAbilityFx.MK2_POUND_DIVE, s.leapTicks + 2);
		EraOneMk34Access.sound(p, IronManSounds.FLIGHT_BURST, 1.0f, 1.0f);
		p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.2, p.getZ(), 20, 0.4, 0.1, 0.4, 0.08);
		leapTick(p, s);
		return true;
	}

	private static Vec3 leapPoint(S s, double t) {
		return s.leapFrom.lerp(s.leapTo, t).add(0, 4.0 * s.leapHeight * t * (1.0 - t), 0);
	}

	private static void leapTick(ServerPlayer p, S s) {
		p.resetFallDistance();
		if (s.leapTick > s.leapTicks || (s.leapTick > 5 && p.onGround())) {
			s.leapTick = 0;
			EraOneMk34Access.launch(p, new Vec3(0, -0.3, 0));
			land(p);
			return;
		}
		Vec3 v = leapPoint(s, (double) s.leapTick / s.leapTicks).subtract(p.position());
		double max = LEAP_SPEED * 2.0;
		EraOneMk34Access.launch(p, v.length() > max ? v.normalize().scale(max) : v);
		p.serverLevel().sendParticles(ParticleTypes.FLAME, p.getX(), p.getY(), p.getZ(), 4, 0.15, 0.1, 0.15, 0.03);
		s.leapTick++;
	}

	private static void land(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		Vec3 at = p.position();
		for (LivingEntity e : EraOneMk34Access.around(p, at.add(0, 0.8, 0), LEAP_RADIUS)) {
			if (EraOneMk34Access.hit(p, e, LEAP_DAMAGE)) {
				EraOneMk34Access.shove(e, at, 1.0, 0.35);
			}
		}
		hearts(p, p);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(LEAP_RADIUS),
				e -> e != p && e.isAlive() && friend(p, e) && e.distanceTo(p) <= LEAP_RADIUS + 0.5)) {
			hearts(p, e);
		}
		EraOneMk34Access.groundRing(level, at, LEAP_RADIUS, 40);
		EraOneMk34Access.ring(level, at.add(0, 0.3, 0), LEAP_RADIUS, IronManArmoury.SHIELD_STYLE.dustBig(), 30);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK2_POUND_SLAM, IronManAbilityFx.MK2_SLAM_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.POD_LAND, 1.0f, 0.9f);
	}

	private static void hearts(ServerPlayer from, LivingEntity e) {
		e.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, LEAP_HEARTS_TICKS, LEAP_HEARTS_AMPLIFIER, false, true), from);
		((ServerLevel) e.level()).sendParticles(ParticleTypes.HEART, e.getX(), e.getY() + e.getBbHeight() + 0.3, e.getZ(), 3, 0.3, 0.1, 0.3, 0);
	}

	// ================================================================== C: the Aegis Dome

	private static boolean dome(ServerPlayer p) {
		AegisDomeEntity.raise(p, p.position(), DOME_RADIUS, DOME_HP, DOME_TICKS);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK2_POUND_SLAM, IronManAbilityFx.MK2_SLAM_TICKS);
		return true;
	}

	/**
	 * The parked Sentinel's job, every idle tick: with its owner (under half health) or three enemies within
	 * {@link #SENTRY_DOME_TRIGGER_RANGE} it raises a small dome over itself. True when one went up.
	 */
	public static boolean sentryDome(IronManSentryEntity sentry, ServerPlayer owner) {
		boolean hurtOwner = owner.distanceTo(sentry) <= SENTRY_DOME_TRIGGER_RANGE && owner.getHealth() < owner.getMaxHealth() * 0.5f;
		if (!hurtOwner) {
			List<LivingEntity> near = HeroTargets.hostiles(sentry.level(), owner, HeroTargets.around(sentry.position(), SENTRY_DOME_TRIGGER_RANGE));
			near.removeIf(e -> e.distanceTo(sentry) > SENTRY_DOME_TRIGGER_RANGE);
			if (near.size() < SENTRY_DOME_ENEMIES) {
				return false;
			}
		}
		AegisDomeEntity.raise(owner, sentry.position(), SENTRY_DOME_RADIUS, SENTRY_DOME_HP, SENTRY_DOME_TICKS);
		return true;
	}

	// ================================================================== taking hits

	/** Guard Plating (front x0.8, behind x1.2) and the Challenge's x0.7. */
	public static float incomingFactor(ServerPlayer p, IronManSuit suit, DamageSource source) {
		if (suit == null || !SUIT.equals(suit.id())) {
			return 1f;
		}
		float f = challenging(p) ? CHALLENGE_FACTOR : 1f;
		Vec3 at = source.getSourcePosition();
		if (at != null) {
			Vec3 to = at.subtract(p.position()).multiply(1, 0, 1);
			if (to.lengthSqr() > 1.0e-4) {
				double dot = to.normalize().dot(EraOneMk1Moves.flatLook(p));
				f *= dot > 0.25 ? FRONT_FACTOR : dot < -0.25 ? BACK_FACTOR : 1f;
			}
		}
		return f;
	}

	// ================================================================== tick

	private static void serverTick(MinecraftServer server) {
		EraThreeCommon.serverTick(server);
		for (Iterator<Map.Entry<UUID, S>> it = PLAYERS.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<UUID, S> e = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			if (p == null || !tickPlayer(p, e.getValue())) {
				it.remove();
			}
		}
	}

	/** Gametests: mock players are not on the server's list, so the test ticks its own. */
	public static void tickForTests(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s != null && !tickPlayer(p, s)) {
			PLAYERS.remove(p.getUUID());
		}
	}

	/** False once nothing is running for the player any more. */
	private static boolean tickPlayer(ServerPlayer p, S s) {
		if (!p.isAlive() || !EraThreeCommon.wearing(p, SUIT)) {
			return false;
		}
		long now = p.level().getGameTime();
		if (s.chargeTick > 0) {
			chargeTick(p, s);
		}
		if (s.leapTick > 0) {
			leapTick(p, s);
		}
		boolean challenge = s.challengeUntil > now;
		if (challenge && now % 10 == 0) {
			ServerLevel level = p.serverLevel();
			s.challenged.removeIf(id -> !(level.getEntity(id) instanceof Mob mob) || !mob.isAlive());
			for (int id : s.challenged) {
				if (level.getEntity(id) instanceof Mob mob && !EraOneMk5Moves.boss(mob) && mob.getTarget() != p) {
					mob.setTarget(p);
				}
			}
			level.sendParticles(IronManArmoury.SHIELD_STYLE.dust(), p.getX(), p.getY() + 1, p.getZ(), 6, 0.5, 0.7, 0.5, 0.01);
		}
		return s.chargeTick > 0 || s.leapTick > 0 || challenge;
	}
}
