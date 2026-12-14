package com.projecthero.mod.arthur;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.arthur.data.ArthurState;
import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.EyeBeamHits;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Arthur Pendragon: every move ({@code docs/ARTHUR_PENDRAGON_DESIGN.md}). The charges and beams live in {@link ArthurState}
 * (synced, so every client draws them); the running dash / smash / journey bookkeeping lives in {@link Run} per player. The static map
 * holds only entity ids and vectors, and is dropped by {@link #clearSessionState} ({@code ServerStateReset}) anyway.
 */
public final class ArthurMoves {
	/** The running moves of one player (server only). */
	static final class Run {
		int thrustLeft;
		Vec3 thrustDir = Vec3.ZERO;
		final Set<Integer> thrustHit = new HashSet<>();
		long smashStart;
		boolean smashAirborne;
		boolean journeyAirborne;
		/** v0.18.5 Shift+R: the crescents in flight. */
		final List<Blade> blades = new ArrayList<>();
	}

	/** v0.18.5 Shift+R: one Wind Blade crescent in flight (server only). */
	static final class Blade {
		Vec3 pos;
		final Vec3 dir;
		final Vec3 side;
		double travelled;
		final boolean wind;
		final Set<Integer> hit = new HashSet<>();

		Blade(Vec3 pos, Vec3 dir, Vec3 side, boolean wind) {
			this.pos = pos;
			this.dir = dir;
			this.side = side;
			this.wind = wind;
		}
	}

	private static final Map<UUID, Run> RUNS = new ConcurrentHashMap<>();

	private ArthurMoves() {
	}

	static void clearSessionState() {
		RUNS.clear();
	}

	static void forget(UUID id) {
		RUNS.remove(id);
	}

	static Run run(ServerPlayer p) {
		return RUNS.computeIfAbsent(p.getUUID(), k -> new Run());
	}

	static void endAll(ServerPlayer p) {
		Run r = RUNS.get(p.getUUID());
		if (r != null) {
			r.thrustLeft = 0;
			r.thrustHit.clear();
			r.blades.clear();
		}
	}

	// ================================================================ routing

	/** Charging or firing one of the big ones: nothing else but Invisible Air. Client-safe. */
	public static boolean busy(Player p) {
		return Arthur.lanceCharging(p) || Arthur.lanceFiring(p) || Arthur.excaliburCharging(p) || Arthur.excaliburFiring(p)
				|| Arthur.dragonCharging(p) || Arthur.giantWindingUp(p);
	}

	/** A press. True if the move went off. */
	public static boolean use(ServerPlayer p, String id) {
		String refusal = Arthur.stageRefusal(p, id); // v0.18.7: Caliburn's limited kit / Caliburn broken
		if (refusal != null) {
			Arthur.say(p, refusal, ChatFormatting.GRAY);
			return false;
		}
		if (Arthur.cooldownRemaining(p, id) > 0) {
			return false;
		}
		if (busy(p) && !ArthurAbilityManager.AIR.equals(id)) {
			return false;
		}
		boolean done = switch (id) {
			case ArthurAbilityManager.SLASH -> slash(p);
			case ArthurAbilityManager.STRIKE_AIR -> strikeAir(p);
			case ArthurAbilityManager.COUNTER -> counter(p);
			case ArthurAbilityManager.SMASH -> smash(p);
			case ArthurAbilityManager.THRUST -> thrust(p);
			case ArthurAbilityManager.JOURNEY -> journey(p);
			case ArthurAbilityManager.LANCE -> lance(p);
			case ArthurAbilityManager.EXCALIBUR -> excalibur(p);
			case ArthurAbilityManager.DRAGON -> dragon(p);
			case ArthurAbilityManager.BURST -> burst(p);
			case ArthurAbilityManager.AIR -> Arthur.toggleAir(p);
			case ArthurAbilityManager.RALLY -> rally(p) >= 0;
			case ArthurAbilityManager.WIND_BLADE -> windBlade(p);
			case ArthurAbilityManager.GIANT_SLAYER -> giantSlayer(p);
			default -> false;
		};
		if (done && ArthurAbilityManager.AIR.equals(id)) {
			Arthur.startCooldown(p, id, ArthurConfig.AIR_TOGGLE_COOLDOWN);
		}
		return done;
	}

	// ================================================================ helpers

	/** Sword moves get Invisible Air's sharpness. */
	static float air(ServerPlayer p, float damage) {
		return Arthur.invisibleAir(p) ? damage + ArthurConfig.AIR_DAMAGE : damage;
	}

	/** Where his sword hand is (the beams start a little in front of it). */
	public static Vec3 handPos(Player p) {
		Vec3 look = p.getLookAngle();
		Vec3 right = look.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : right.normalize();
		return p.getEyePosition().add(0, -0.35, 0).add(right.scale(0.3)).add(look.scale(0.6));
	}

	static Vec3 beamEnd(ServerPlayer p, Vec3 from, Vec3 look, double range) {
		Vec3 to = from.add(look.scale(range));
		BlockHitResult bhr = p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		return bhr.getType() == HitResult.Type.MISS ? to : bhr.getLocation();
	}

	/** Every harmable creature whose box (grown by {@code radius}) the segment passes through. */
	static List<LivingEntity> along(ServerPlayer p, Vec3 from, Vec3 end, double radius) {
		return p.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(radius + 1.0),
				e -> e != p && e.isAlive() && !(e instanceof ArmorStand) && !e.isSpectator() && HeroTargets.canHarm(p, e)
						&& (e.getBoundingBox().inflate(radius).clip(from, end).isPresent() || e.getBoundingBox().inflate(radius).contains(from)));
	}

	static List<LivingEntity> around(ServerPlayer p, Vec3 c, double radius) {
		return p.level().getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(radius),
				e -> e != p && e.isAlive() && !(e instanceof ArmorStand) && !e.isSpectator() && HeroTargets.canHarm(p, e)
						&& e.position().distanceToSqr(c) <= radius * radius);
	}

	static LivingEntity lookTarget(ServerPlayer p, double reach) {
		Vec3 from = p.getEyePosition();
		Vec3 to = beamEnd(p, from, p.getLookAngle(), reach);
		EntityHitResult ehr = ProjectileUtil.getEntityHitResult(p, from, to, new AABB(from, to).inflate(1.0),
				e -> e != p && e.isPickable() && e instanceof LivingEntity && !(e instanceof ArmorStand) && !e.isSpectator(), from.distanceToSqr(to));
		return ehr != null && ehr.getEntity() instanceof LivingEntity le && HeroTargets.canHarm(p, le) ? le : null;
	}

	static void push(LivingEntity e, Vec3 dir, double strength, double lift) {
		Vec3 d = new Vec3(dir.x, 0, dir.z);
		d = d.lengthSqr() < 1.0e-6 ? Vec3.ZERO : d.normalize().scale(strength);
		e.push(d.x, lift, d.z);
		e.hurtMarked = true;
	}

	static void slow(ServerPlayer p, int ticks, int amp) {
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, amp, true, false, false));
	}

	// ================================================================ left click: the Knight's Combo (4 hits; v0.18.5, was R)

	/** A left click with Excalibur in hand in the form ({@code ArthurActionPayload.COMBO}). Refused out of rhythm (the hit gap). */
	public static boolean combo(ServerPlayer p) {
		if (!Arthur.inForm(p) || !ArthurItems.isSword(p.getMainHandItem()) || p.isUsingItem()) {
			return false;
		}
		return use(p, ArthurAbilityManager.SLASH);
	}

	static boolean slash(ServerPlayer p) {
		Arthur.drawExcalibur(p);
		ArthurState s = Arthur.state(p);
		long now = Arthur.now(p);
		int step = s.comboStep > 0 && s.comboStep < 4 && now - s.comboAt <= ArthurConfig.SLASH_COMBO_WINDOW ? s.comboStep + 1 : 1;
		ArthurState n = s.copy();
		n.comboStep = step == 4 ? 0 : step;
		n.comboAt = now;
		Arthur.save(p, n);
		boolean lunge = step == 1 && p.isSprinting() && p.getVehicle() == null;
		if (lunge) {
			Vec3 look = p.getLookAngle();
			Vec3 flat = new Vec3(look.x, 0, look.z);
			if (flat.lengthSqr() > 1.0e-6) {
				flat = flat.normalize().scale(ArthurConfig.SLASH_LUNGE_SPEED);
				p.setDeltaMovement(flat.x, Math.max(p.getDeltaMovement().y, 0.12), flat.z);
				p.hurtMarked = true;
			}
		}
		int hits = slashHit(p, step, lunge);
		p.swing(InteractionHand.MAIN_HAND, true);
		Arthur.startCooldown(p, ArthurAbilityManager.SLASH, step == 4 ? ArthurConfig.SLASH_FINISHER_COOLDOWN : ArthurConfig.SLASH_COOLDOWN);
		return hits >= 0;
	}

	public static int slashHit(ServerPlayer p, int step) {
		return slashHit(p, step, false);
	}

	/**
	 * One hit of the combo (1..4): 1-3 cut everything in the 100-degree arc within reach, 4 is the lunging thrust (a 40-degree arc, 1.5
	 * more reach, a knock-back). From 3 open seals (Blade of Light) +15% and a gold trail. Public for the tests. Returns how many it hit.
	 */
	public static int slashHit(ServerPlayer p, int step, boolean lunge) {
		float dmg = switch (step) {
			case 2 -> ArthurConfig.SLASH_DAMAGE_2;
			case 3 -> ArthurConfig.SLASH_DAMAGE_3;
			case 4 -> ArthurConfig.SLASH_DAMAGE_4;
			default -> ArthurConfig.SLASH_DAMAGE_1;
		};
		dmg = air(p, dmg);
		boolean light = Arthur.seals(p) >= ArthurConfig.SEALS_LIGHT;
		if (light) {
			dmg *= ArthurConfig.LIGHT_MULT;
		}
		boolean thrust = step == 4;
		double reach = ArthurConfig.SLASH_REACH + (Arthur.invisibleAir(p) ? ArthurConfig.AIR_REACH : 0.0)
				+ (thrust ? ArthurConfig.SLASH_THRUST_REACH : 0.0) + (lunge ? ArthurConfig.SLASH_LUNGE_REACH : 0.0);
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		double cos = Math.cos(Math.toRadians((thrust ? ArthurConfig.SLASH_THRUST_ARC_DEG : ArthurConfig.SLASH_ARC_DEG) / 2));
		int n = 0;
		for (LivingEntity e : around(p, eye, reach + 1.0)) {
			Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
			double dist = Math.max(0, to.length() - e.getBbWidth() * 0.5);
			if (dist > reach || to.normalize().dot(look) < cos) {
				continue;
			}
			if (Arthur.hit(p, e, dmg)) {
				push(e, look, thrust ? 1.0 : 0.35, thrust ? 0.25 : 0.08);
				n++;
			}
		}
		ServerLevel level = (ServerLevel) p.level();
		Vec3 right = look.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : right.normalize();
		if (thrust) {
			for (double d = 1.0; d <= reach; d += 0.5) {
				Vec3 at = eye.add(look.scale(d)).add(0, -0.25, 0);
				level.sendParticles(light ? Arthur.dust(Arthur.GOLD, 1.0f) : ParticleTypes.CRIT, at.x, at.y, at.z, 1, 0.03, 0.03, 0.03, 0.0);
			}
			Vec3 c = eye.add(look.scale(reach * 0.7));
			level.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0.0);
			Arthur.sound(level, c, SoundEvents.TRIDENT_THROW.value(), 0.6f, 1.3f);
		} else {
			// the cut's arc: 1 right to left, 2 back again, 3 rising
			Vec3 c = eye.add(look.scale(2.0)).add(0, -0.3, 0);
			level.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0.1, 0.05, 0.1, 0.0);
			if (light) {
				for (int k = -4; k <= 4; k++) {
					double a = k / 4.0;
					double up = step == 3 ? a * 0.9 : (step == 2 ? -0.15 * a : 0.15 * a);
					double across = step == 3 ? a * 0.4 : a * 1.3;
					Vec3 at = eye.add(look.scale(2.0 - Math.abs(a) * 0.4)).add(right.scale(across)).add(0, -0.3 + up, 0);
					level.sendParticles(Arthur.dust(k % 2 == 0 ? Arthur.GOLD : Arthur.WHITE_GOLD, 1.1f), at.x, at.y, at.z, 1, 0, 0, 0, 0.0);
				}
			}
			if (Arthur.invisibleAir(p)) {
				level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 4, 0.8, 0.2, 0.8, 0.02);
			}
			Arthur.sound(level, c, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.0f + 0.1f * step);
		}
		return n;
	}

	// ================================================================ R: Strike Air (v0.18.5: plain R, was Shift+R)

	static boolean strikeAir(ServerPlayer p) {
		if (!Arthur.spend(p, ArthurConfig.STRIKE_AIR_COST)) {
			return false;
		}
		Arthur.drawExcalibur(p);
		strikeAirBlast(p);
		Arthur.startCooldown(p, ArthurAbilityManager.STRIKE_AIR, ArthurConfig.STRIKE_AIR_COOLDOWN);
		p.swing(InteractionHand.MAIN_HAND, true);
		return true;
	}

	/**
	 * The wind released down a 10-block, 40-degree cone: 14 and a huge shove with Invisible Air up (then the wind is spent), a weaker
	 * 8-damage gust without it. Public for the tests. Returns how many it hit.
	 */
	public static int strikeAirBlast(ServerPlayer p) {
		boolean full = Arthur.invisibleAir(p);
		double range = Arthur.seals(p) >= ArthurConfig.SEALS_GALE ? ArthurConfig.STRIKE_AIR_RANGE_GALE : ArthurConfig.STRIKE_AIR_RANGE;
		float dmg = full ? ArthurConfig.STRIKE_AIR_DAMAGE : ArthurConfig.GUST_DAMAGE;
		double shove = full ? ArthurConfig.STRIKE_AIR_PUSH : ArthurConfig.GUST_PUSH;
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		double cos = Math.cos(Math.toRadians(ArthurConfig.STRIKE_AIR_CONE_DEG / 2));
		int n = 0;
		for (LivingEntity e : around(p, eye, range + 1.0)) {
			Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
			if (to.length() > range || to.normalize().dot(look) < cos) {
				continue;
			}
			if (Arthur.hit(p, e, dmg)) {
				push(e, look, shove, full ? 0.45 : 0.2);
				n++;
			}
		}
		if (full) {
			Arthur.releaseAir(p);
		}
		ServerLevel level = (ServerLevel) p.level();
		for (double d = 1.0; d < range; d += 1.0) {
			Vec3 at = eye.add(look.scale(d));
			double spread = d * Math.tan(Math.toRadians(ArthurConfig.STRIKE_AIR_CONE_DEG / 2)) * 0.6;
			level.sendParticles(full ? ParticleTypes.GUST : ParticleTypes.CLOUD, at.x, at.y, at.z, full ? 1 : 3, spread, spread * 0.5, spread, 0.02);
		}
		Arthur.sound(level, eye, SoundEvents.BREEZE_SHOOT, 0.9f, full ? 0.7f : 1.1f);
		Arthur.sound(level, eye, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 0.6f);
		return n;
	}

	// ================================================================ right click: Knight's Guard / Instinct Parry (v0.18.5, was G)

	/**
	 * Raising the guard (right click with Excalibur, {@code ExcaliburItem#use}) opens the parry window: a hit in the next 0.25 s (0.5 s
	 * from 10 open seals) is cancelled and answered. Only with the mana for it, and not again for 1 s after a window that caught nothing.
	 */
	static boolean counter(ServerPlayer p) {
		if (Arthur.mana(p) < ArthurConfig.COUNTER_COST) {
			return false;
		}
		ArthurState n = Arthur.state(p).copy();
		long now = Arthur.now(p);
		int window = Arthur.seals(p) >= ArthurConfig.SEALS_HOLY ? ArthurConfig.COUNTER_WINDOW * 2 : ArthurConfig.COUNTER_WINDOW;
		n.counterUntil = now + window;
		n.abilityReadyAt.put(ArthurAbilityManager.COUNTER, now + window + ArthurConfig.PARRY_RETRY);
		Arthur.save(p, n);
		Arthur.sound(p, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 0.6f, 1.5f);
		return true;
	}

	/** The guard went up: the parry window if it's ready. Server side of {@code ExcaliburItem#use}. */
	public static void guardUp(ServerPlayer p) {
		use(p, ArthurAbilityManager.COUNTER);
	}

	/** A held guard took {@code raw}: it breaks at 30 (3 s before it rises again). Returns true if it broke. Public for the tests. */
	public static boolean guardHit(ServerPlayer p, float raw) {
		ArthurState n = Arthur.state(p).copy();
		n.guardDamage += raw;
		ServerLevel level = (ServerLevel) p.level();
		if (n.guardDamage < ArthurConfig.GUARD_BREAK) {
			Arthur.save(p, n);
			Arthur.sound(level, p.position(), SoundEvents.SHIELD_BLOCK, 0.7f, 1.3f);
			return false;
		}
		n.guardDamage = 0f;
		n.guardBrokenUntil = Arthur.now(p) + ArthurConfig.GUARD_BROKEN_TICKS;
		Arthur.save(p, n);
		p.stopUsingItem();
		Arthur.sound(level, p.position(), SoundEvents.SHIELD_BREAK, 0.9f, 0.9f);
		level.sendParticles(ParticleTypes.CRIT, p.getX(), p.getY() + 1.2, p.getZ(), 16, 0.4, 0.4, 0.4, 0.2);
		return true;
	}

	/** The parry window caught a hit from {@code attacker}: he answers (16, a 1 s stagger) if it's within reach. Public for the tests. */
	public static boolean riposte(ServerPlayer p, LivingEntity attacker) {
		Arthur.spend(p, ArthurConfig.COUNTER_COST);
		ArthurState n = Arthur.state(p).copy();
		n.counterUntil = 0L;
		n.abilityReadyAt.put(ArthurAbilityManager.COUNTER, Arthur.now(p) + ArthurConfig.COUNTER_COOLDOWN);
		Arthur.save(p, n);
		((ServerLevel) p.level()).sendParticles(ParticleTypes.FLASH, p.getX(), p.getY() + 1.2, p.getZ(), 1, 0, 0, 0, 0);
		ServerLevel level = (ServerLevel) p.level();
		Arthur.sound(level, p.position(), SoundEvents.SHIELD_BLOCK, 0.8f, 1.2f);
		boolean hit = false;
		if (attacker.distanceToSqr(p) <= 36.0) {
			Vec3 dir = attacker.position().subtract(p.position());
			hit = Arthur.hit(p, attacker, air(p, ArthurConfig.COUNTER_DAMAGE));
			if (hit) {
				attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ArthurConfig.COUNTER_STAGGER, 3));
				attacker.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ArthurConfig.COUNTER_STAGGER, 1));
				push(attacker, dir, 0.6, 0.15);
			}
			Vec3 c = attacker.position().add(0, attacker.getBbHeight() * 0.6, 0);
			level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 14, 0.3, 0.3, 0.3, 0.3);
			level.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0);
			Arthur.sound(level, c, SoundEvents.PLAYER_ATTACK_CRIT, 0.9f, 0.9f);
			p.swing(InteractionHand.MAIN_HAND, true);
		}
		return hit;
	}

	// ================================================================ Shift+G: Mana Burst Smash

	static boolean smash(ServerPlayer p) {
		if (!Arthur.spend(p, ArthurConfig.SMASH_COST)) {
			return false;
		}
		Arthur.drawExcalibur(p);
		Run r = run(p);
		r.smashStart = Arthur.now(p);
		if (p.onGround()) {
			Vec3 look = p.getLookAngle();
			p.setDeltaMovement(look.x * 0.4, ArthurConfig.SMASH_LEAP, look.z * 0.4);
			r.smashAirborne = false;
		} else {
			p.setDeltaMovement(p.getDeltaMovement().x * 0.3, ArthurConfig.SMASH_DROP, p.getDeltaMovement().z * 0.3);
			r.smashAirborne = true;
		}
		p.hurtMarked = true;
		ArthurState n = Arthur.state(p).copy();
		n.smashing = true;
		Arthur.save(p, n);
		Arthur.startCooldown(p, ArthurAbilityManager.SMASH, ArthurConfig.SMASH_COOLDOWN);
		Arthur.sound(p, SoundEvents.BREEZE_JUMP, 0.7f, 0.8f);
		ServerLevel level = (ServerLevel) p.level();
		level.sendParticles(Arthur.dust(Arthur.GOLD, 1.2f), p.getX(), p.getY() + 0.2, p.getZ(), 16, 0.4, 0.1, 0.4, 0.0);
		return true;
	}

	private static void tickSmash(ServerPlayer p, Run r, long now) {
		if (!Arthur.state(p).smashing) {
			return;
		}
		p.resetFallDistance();
		if (!p.onGround()) {
			r.smashAirborne = true;
			Vec3 v = p.getDeltaMovement();
			if (v.y < 0 && v.y > ArthurConfig.SMASH_DROP) {
				p.setDeltaMovement(v.x, Math.max(ArthurConfig.SMASH_DROP, v.y - 0.25), v.z); // past the top: drive down
				p.hurtMarked = true;
			}
		}
		boolean landed = p.onGround() && (r.smashAirborne || now - r.smashStart > 3);
		if (landed || now - r.smashStart > ArthurConfig.SMASH_MAX_TICKS) {
			ArthurState n = Arthur.state(p).copy();
			n.smashing = false;
			Arthur.save(p, n);
			if (landed) {
				smashImpact(p);
			}
		}
	}

	/** The smash lands: 14 to everything within 4 blocks and a knock-up. Public for the tests. Returns how many it hit. */
	public static int smashImpact(ServerPlayer p) {
		Vec3 c = p.position();
		int n = 0;
		for (LivingEntity e : around(p, c, ArthurConfig.SMASH_RADIUS)) {
			if (Arthur.hit(p, e, air(p, ArthurConfig.SMASH_DAMAGE))) {
				push(e, e.position().subtract(c), 0.5, 0.6);
				n++;
			}
		}
		ServerLevel level = (ServerLevel) p.level();
		level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.3, c.z, 2, 0.5, 0.1, 0.5, 0.0);
		for (int i = 0; i < 24; i++) {
			double a = i * Math.PI * 2 / 24;
			level.sendParticles(Arthur.dust(Arthur.GOLD, 1.3f), c.x + Math.cos(a) * 3, c.y + 0.2, c.z + Math.sin(a) * 3, 1, 0, 0.05, 0, 0);
		}
		Arthur.sound(level, c, SoundEvents.GENERIC_EXPLODE.value(), 0.5f, 1.3f);
		Arthur.sound(level, c, SoundEvents.ANVIL_LAND, 0.3f, 0.6f);
		return n;
	}

	// ================================================================ X: Mana Burst Thrust

	static boolean thrust(ServerPlayer p) {
		if (!Arthur.spend(p, ArthurConfig.THRUST_COST)) {
			return false;
		}
		Arthur.drawExcalibur(p);
		Run r = run(p);
		Vec3 look = p.getLookAngle();
		r.thrustDir = new Vec3(look.x, Math.max(-0.3, Math.min(0.3, look.y)), look.z).normalize();
		r.thrustLeft = ArthurConfig.THRUST_TICKS;
		r.thrustHit.clear();
		Arthur.startCooldown(p, ArthurAbilityManager.THRUST, ArthurConfig.THRUST_COOLDOWN);
		Arthur.sound(p, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.6f, 1.4f);
		return true;
	}

	/** How far one tick of the thrust carries him. */
	public static double thrustStep() {
		return ArthurConfig.THRUST_DISTANCE / ArthurConfig.THRUST_TICKS;
	}

	private static void tickThrust(ServerPlayer p, Run r) {
		if (r.thrustLeft <= 0) {
			return;
		}
		r.thrustLeft--;
		Entity mover = p.getVehicle() != null ? p.getVehicle() : p;
		Vec3 v = r.thrustDir.scale(thrustStep());
		mover.setDeltaMovement(v);
		mover.hurtMarked = true;
		p.resetFallDistance();
		Vec3 from = p.position().add(0, 0.9, 0);
		for (LivingEntity e : along(p, from, from.add(v.scale(2.0)), 0.8)) {
			if (e != p.getVehicle() && r.thrustHit.add(e.getId()) && Arthur.hit(p, e, air(p, ArthurConfig.THRUST_DAMAGE))) {
				push(e, r.thrustDir, 0.4, 0.15);
			}
		}
		ServerLevel level = (ServerLevel) p.level();
		level.sendParticles(Arthur.dust(Arthur.GOLD, 1.1f), from.x, from.y, from.z, 4, 0.2, 0.3, 0.2, 0.0);
		level.sendParticles(ParticleTypes.END_ROD, from.x, from.y, from.z, 1, 0.1, 0.1, 0.1, 0.0);
		if (r.thrustLeft == 0) {
			mover.setDeltaMovement(v.scale(0.25));
			mover.hurtMarked = true;
		}
	}

	// ================================================================ Shift+X: Dazzling Journey

	static boolean journey(ServerPlayer p) {
		if (!Arthur.spend(p, ArthurConfig.JOURNEY_COST)) {
			return false;
		}
		Vec3 look = p.getLookAngle();
		Vec3 flat = new Vec3(look.x, 0, look.z);
		flat = flat.lengthSqr() < 1.0e-6 ? Vec3.ZERO : flat.normalize();
		Entity mover = p.getVehicle() != null ? p.getVehicle() : p;
		mover.setDeltaMovement(flat.x * ArthurConfig.JOURNEY_FORWARD, ArthurConfig.JOURNEY_UP, flat.z * ArthurConfig.JOURNEY_FORWARD);
		mover.hurtMarked = true;
		p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, ArthurConfig.JOURNEY_GLIDE, 0, true, false, false));
		if (mover instanceof LivingEntity mount && mount != p) {
			mount.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, ArthurConfig.JOURNEY_GLIDE, 0, true, false, false));
		}
		run(p).journeyAirborne = false;
		ArthurState n = Arthur.state(p).copy();
		n.journeyUntil = Arthur.now(p) + ArthurConfig.JOURNEY_CRASH_WINDOW;
		Arthur.save(p, n);
		Arthur.startCooldown(p, ArthurAbilityManager.JOURNEY, ArthurConfig.JOURNEY_COOLDOWN);
		ServerLevel level = (ServerLevel) p.level();
		Arthur.sound(level, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 1.6f);
		Arthur.sound(level, p.position(), SoundEvents.BREEZE_JUMP, 0.6f, 1.2f);
		level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 0.3, p.getZ(), 20, 0.4, 0.1, 0.4, 0.08);
		return true;
	}

	private static void tickJourney(ServerPlayer p, Run r, long now) {
		ArthurState s = Arthur.state(p);
		if (s.journeyUntil <= 0L) {
			return;
		}
		Entity mover = p.getVehicle() != null ? p.getVehicle() : p;
		if (now >= s.journeyUntil) {
			ArthurState n = s.copy();
			n.journeyUntil = 0L;
			Arthur.save(p, n);
			return;
		}
		p.resetFallDistance();
		ServerLevel level = (ServerLevel) p.level();
		if (!mover.onGround()) {
			r.journeyAirborne = true;
			if (p.tickCount % 2 == 0) {
				level.sendParticles(Arthur.dust(Arthur.GOLD, 1.0f), p.getX(), p.getY() + 0.8, p.getZ(), 3, 0.25, 0.4, 0.25, 0.0);
				level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 0.6, p.getZ(), 1, 0.2, 0.2, 0.2, 0.0);
			}
			return;
		}
		if (r.journeyAirborne) {
			ArthurState n = s.copy();
			n.journeyUntil = 0L;
			Arthur.save(p, n);
			p.removeEffect(MobEffects.SLOW_FALLING);
			journeyCrash(p);
		}
	}

	/** The Dazzling Journey lands: 10 to everything within 3 blocks. Public for the tests. Returns how many it hit. */
	public static int journeyCrash(ServerPlayer p) {
		Vec3 c = p.position();
		int n = 0;
		for (LivingEntity e : around(p, c, ArthurConfig.JOURNEY_RADIUS)) {
			if (e != p.getVehicle() && Arthur.hit(p, e, ArthurConfig.JOURNEY_DAMAGE)) {
				push(e, e.position().subtract(c), 0.5, 0.3);
				n++;
			}
		}
		ServerLevel level = (ServerLevel) p.level();
		level.sendParticles(ParticleTypes.FLASH, c.x, c.y + 0.5, c.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 0.3, c.z, 24, 1.2, 0.2, 1.2, 0.05);
		Arthur.sound(level, c, SoundEvents.AMETHYST_BLOCK_BREAK, 1.0f, 0.8f);
		return n;
	}

	// ================================================================ Z: Rhongomyniad

	static boolean lance(ServerPlayer p) {
		if (!Arthur.spend(p, ArthurConfig.LANCE_COST)) {
			return false;
		}
		Arthur.drawExcalibur(p);
		ArthurState n = Arthur.state(p).copy();
		n.lanceStart = Arthur.now(p);
		Arthur.save(p, n);
		Arthur.startCooldown(p, ArthurAbilityManager.LANCE, ArthurConfig.LANCE_COOLDOWN);
		slow(p, ArthurConfig.LANCE_CHARGE + ArthurConfig.LANCE_HOLD, 1);
		Arthur.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.6f, 1.6f);
		return true;
	}

	/** Rhongomyniad's length: 24 outside a big fight, 40 in one. */
	public static double lanceRange(Player p) {
		return Arthur.inBigFight(p) ? ArthurConfig.LANCE_RANGE : ArthurConfig.LANCE_RANGE_SEALED;
	}

	public static float lanceDamage(int seals) {
		return ArthurConfig.LANCE_DAMAGE + ArthurConfig.LANCE_DAMAGE_PER_SEAL * seals;
	}

	private static void tickLance(ServerPlayer p, long now) {
		ArthurState s = Arthur.state(p);
		ServerLevel level = (ServerLevel) p.level();
		if (s.lanceStart > 0L) {
			Vec3 h = handPos(p);
			level.sendParticles(Arthur.dust(Arthur.LANCE_BLUE, 0.9f), h.x, h.y, h.z, 3, 0.2, 0.2, 0.2, 0.0);
			if (now - s.lanceStart >= ArthurConfig.LANCE_CHARGE) {
				ArthurState n = s.copy();
				n.lanceStart = 0L;
				n.lanceFireStart = now;
				Arthur.save(p, n);
				Arthur.sound(level, h, SoundEvents.TRIDENT_RIPTIDE_3.value(), 0.8f, 1.3f);
				Arthur.sound(level, h, SoundEvents.BEACON_ACTIVATE, 0.6f, 1.8f);
			}
			return;
		}
		if (s.lanceFireStart <= 0L) {
			return;
		}
		Vec3 from = handPos(p);
		Vec3 look = p.getLookAngle();
		double range = lanceRange(p);
		BeamClash.report(p, from, look, range, 1.6f, Arthur.LANCE_BLUE);
		if (BeamClash.locked(p)) {
			ArthurState n = s.copy();
			n.lanceFireStart++; // locked in a clash: the timer waits
			Arthur.save(p, n);
			return;
		}
		Vec3 end = beamEnd(p, from, look, range);
		if (!BeamClash.inClash(p)) {
			for (LivingEntity e : along(p, from, end, ArthurConfig.LANCE_WIDTH)) {
				if (EyeBeamHits.due(p, "rhongomyniad", e, ArthurConfig.LANCE_HIT_INTERVAL)) {
					Arthur.hit(p, e, lanceDamage(s.seals));
				}
			}
		}
		if ((now - s.lanceFireStart) % 4 == 0) {
			level.sendParticles(Arthur.dust(Arthur.LANCE_BLUE, 1.4f), end.x, end.y, end.z, 6, 0.3, 0.3, 0.3, 0.0);
		}
		if (now - s.lanceFireStart >= ArthurConfig.LANCE_HOLD) {
			ArthurState n = Arthur.state(p).copy();
			n.lanceFireStart = 0L;
			Arthur.save(p, n);
			if (!BeamClash.inClash(p)) {
				pillar(p, end, s.seals);
			}
		}
	}

	/** The pillar of light where the Holy Lance ends: 10 + 1 per open seal within 3 blocks. Public for the tests. */
	public static int pillar(ServerPlayer p, Vec3 at, int seals) {
		int n = 0;
		for (LivingEntity e : around(p, at, ArthurConfig.PILLAR_RADIUS)) {
			if (Arthur.hit(p, e, ArthurConfig.PILLAR_DAMAGE + ArthurConfig.PILLAR_DAMAGE_PER_SEAL * seals)) {
				push(e, e.position().subtract(at), 0.3, 0.8);
				n++;
			}
		}
		ServerLevel level = (ServerLevel) p.level();
		for (int i = 0; i < 30; i++) {
			level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + i * 0.8, at.z, 2, 0.4, 0.3, 0.4, 0.0);
		}
		level.sendParticles(ParticleTypes.FLASH, at.x, at.y + 0.5, at.z, 1, 0, 0, 0, 0);
		Arthur.sound(level, at, SoundEvents.TRIDENT_THUNDER.value(), 0.5f, 1.6f);
		return n;
	}

	// ================================================================ Shift+Z: Excalibur

	static boolean excalibur(ServerPlayer p) {
		int seals = Arthur.seals(p);
		if (seals < ArthurConfig.EXCALIBUR_SEALS) {
			p.displayClientMessage(Component.translatable("message.projecthero.arthur.seals_hold", seals, ArthurConfig.EXCALIBUR_SEALS)
					.withStyle(ChatFormatting.GRAY), true);
			Arthur.sound(p, SoundEvents.CHAIN_HIT, 0.6f, 0.7f);
			return false;
		}
		if (!Arthur.spend(p, ArthurConfig.EXCALIBUR_COST)) {
			return false;
		}
		Arthur.drawExcalibur(p);
		ArthurState n = Arthur.state(p).copy();
		n.excaliburStart = Arthur.now(p);
		n.excaliburSeals = seals;
		Arthur.save(p, n);
		Arthur.startCooldown(p, ArthurAbilityManager.EXCALIBUR, ArthurConfig.EXCALIBUR_COOLDOWN);
		slow(p, ArthurConfig.EXCALIBUR_CHARGE + ArthurConfig.EXCALIBUR_HOLD, 3);
		Arthur.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.9f, 0.7f);
		return true;
	}

	public static double excaliburRange(int seals) {
		return Arthur.fullRelease(seals) ? ArthurConfig.EXCALIBUR_RANGE_FULL : ArthurConfig.EXCALIBUR_RANGE;
	}

	public static double excaliburWidth(int seals) {
		return Arthur.fullRelease(seals) ? ArthurConfig.EXCALIBUR_WIDTH_FULL : ArthurConfig.EXCALIBUR_WIDTH;
	}

	/** Per hit, before his bonuses. */
	public static float excaliburDamage(int seals) {
		float d = ArthurConfig.EXCALIBUR_DAMAGE + ArthurConfig.EXCALIBUR_DAMAGE_PER_SEAL * seals;
		return Arthur.fullRelease(seals) ? d * ArthurConfig.EXCALIBUR_FULL_MULT : d;
	}

	private static void tickExcalibur(ServerPlayer p, long now) {
		ArthurState s = Arthur.state(p);
		ServerLevel level = (ServerLevel) p.level();
		if (s.excaliburStart > 0L) {
			// the sword raised, light gathering on it
			Vec3 h = p.position().add(0, p.getBbHeight() + 0.8, 0);
			level.sendParticles(Arthur.dust(Arthur.GOLD, 1.4f), h.x, h.y, h.z, 5, 0.6, 0.6, 0.6, 0.0);
			level.sendParticles(ParticleTypes.END_ROD, h.x, h.y, h.z, 2, 0.5, 0.8, 0.5, 0.02);
			if ((now - s.excaliburStart) % 10 == 0) {
				Arthur.sound(level, h, SoundEvents.BEACON_AMBIENT, 1.0f, 1.2f + 0.2f * (now - s.excaliburStart) / 10f);
			}
			if (now - s.excaliburStart >= ArthurConfig.EXCALIBUR_CHARGE) {
				ArthurState n = s.copy();
				n.excaliburStart = 0L;
				n.excaliburFireStart = now;
				Arthur.save(p, n);
				Arthur.sound(level, h, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.6f, 1.6f);
				Arthur.sound(level, h, SoundEvents.BEACON_ACTIVATE, 1.0f, 0.8f);
			}
			return;
		}
		if (s.excaliburFireStart <= 0L) {
			return;
		}
		int seals = s.excaliburSeals;
		Vec3 from = handPos(p);
		Vec3 look = p.getLookAngle();
		double range = excaliburRange(seals);
		BeamClash.report(p, from, look, range, Arthur.fullRelease(seals) ? 4.0f : 3.0f, Arthur.GOLD);
		if (BeamClash.locked(p)) {
			ArthurState n = s.copy();
			n.excaliburFireStart++;
			Arthur.save(p, n);
			return;
		}
		Vec3 end = beamEnd(p, from, look, range);
		if (!BeamClash.inClash(p)) {
			excaliburHits(p, from, end, seals);
		}
		if ((now - s.excaliburFireStart) % 3 == 0) {
			level.sendParticles(ParticleTypes.EXPLOSION, end.x, end.y, end.z, 1, 0.5, 0.5, 0.5, 0.0);
			level.sendParticles(Arthur.dust(Arthur.GOLD, 2.0f), end.x, end.y, end.z, 10, 1.0, 1.0, 1.0, 0.0);
		}
		if ((now - s.excaliburFireStart) % 15 == 0) {
			Arthur.sound(level, from, SoundEvents.BEACON_AMBIENT, 1.0f, 0.6f);
		}
		if (now - s.excaliburFireStart >= ArthurConfig.EXCALIBUR_HOLD) {
			ArthurState n = Arthur.state(p).copy();
			n.excaliburFireStart = 0L;
			Arthur.save(p, n);
			Arthur.sound(level, from, SoundEvents.BEACON_DEACTIVATE, 0.8f, 0.8f);
		}
	}

	/** One tick of the beam's damage (each target on its own 5-tick clock). Public for the tests. Returns how many it hit. */
	public static int excaliburHits(ServerPlayer p, Vec3 from, Vec3 end, int seals) {
		int n = 0;
		for (LivingEntity e : along(p, from, end, excaliburWidth(seals) * 0.5)) {
			if (EyeBeamHits.due(p, "excalibur", e, ArthurConfig.EXCALIBUR_HIT_INTERVAL) && Arthur.hit(p, e, excaliburDamage(seals))) {
				n++;
			}
		}
		return n;
	}

	// ================================================================ C: Sign of the Red Dragon

	static boolean dragon(ServerPlayer p) {
		if (!Arthur.spend(p, ArthurConfig.DRAGON_COST)) {
			return false;
		}
		Arthur.drawExcalibur(p);
		ArthurState n = Arthur.state(p).copy();
		n.dragonStart = Arthur.now(p);
		Arthur.save(p, n);
		Arthur.startCooldown(p, ArthurAbilityManager.DRAGON, ArthurConfig.DRAGON_COOLDOWN);
		slow(p, ArthurConfig.DRAGON_CHARGE, 1);
		Arthur.sound(p, SoundEvents.BLAZE_SHOOT, 0.5f, 0.6f);
		return true;
	}

	public static float dragonDamage(int seals) {
		return ArthurConfig.DRAGON_DAMAGE + ArthurConfig.DRAGON_DAMAGE_PER_SEAL * seals;
	}

	private static void tickDragon(ServerPlayer p, long now) {
		ArthurState s = Arthur.state(p);
		if (s.dragonStart <= 0L) {
			return;
		}
		ServerLevel level = (ServerLevel) p.level();
		long age = now - s.dragonStart;
		double a = age * 0.6;
		for (int i = 0; i < 2; i++) {
			double ang = a + i * Math.PI;
			double y = p.getY() + 0.2 + (age % 20) * 0.1;
			level.sendParticles(Arthur.dust(i == 0 ? Arthur.DRAGON_RED : Arthur.GOLD, 1.2f), p.getX() + Math.cos(ang) * 1.0, y,
					p.getZ() + Math.sin(ang) * 1.0, 1, 0, 0, 0, 0);
		}
		if (age < ArthurConfig.DRAGON_CHARGE) {
			return;
		}
		ArthurState n = s.copy();
		n.dragonStart = 0L;
		Arthur.save(p, n);
		dragonStrike(p);
	}

	/**
	 * The decisive strike: the creature he looks at within 6 blocks, or everything on an 8-block wave ahead; 30 + 3 per open seal. In a
	 * big fight a landed strike opens one more seal. Public for the tests. Returns how many it hit.
	 */
	public static int dragonStrike(ServerPlayer p) {
		int seals = Arthur.seals(p);
		float dmg = air(p, dragonDamage(seals));
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		int n = 0;
		LivingEntity t = lookTarget(p, ArthurConfig.DRAGON_REACH);
		if (t != null) {
			if (Arthur.hit(p, t, dmg)) {
				push(t, look, 1.2, 0.35);
				n = 1;
			}
		} else {
			Vec3 end = beamEnd(p, eye, look, ArthurConfig.DRAGON_WAVE);
			for (LivingEntity e : along(p, eye, end, 1.2)) {
				if (Arthur.hit(p, e, dmg)) {
					push(e, look, 1.0, 0.3);
					n++;
				}
			}
		}
		ServerLevel level = (ServerLevel) p.level();
		Vec3 end = eye.add(look.scale(ArthurConfig.DRAGON_REACH));
		for (double d = 0.8; d < ArthurConfig.DRAGON_WAVE; d += 0.5) {
			Vec3 at = eye.add(look.scale(d));
			level.sendParticles(Arthur.dust(d % 1.0 < 0.5 ? Arthur.DRAGON_RED : Arthur.GOLD, 1.6f), at.x, at.y - 0.2, at.z, 2, 0.15, 0.15, 0.15, 0.0);
		}
		level.sendParticles(ParticleTypes.FLASH, end.x, end.y, end.z, 1, 0, 0, 0, 0);
		Arthur.sound(level, eye, SoundEvents.ENDER_DRAGON_GROWL, 0.35f, 1.5f);
		Arthur.sound(level, eye, SoundEvents.PLAYER_ATTACK_CRIT, 1.0f, 0.6f);
		p.swing(InteractionHand.MAIN_HAND, true);
		if (n > 0 && Arthur.inBigFight(p)) {
			ArthurSeals.openSeal(p);
		}
		return n;
	}

	// ================================================================ Shift+C: Mana Burst

	static boolean burst(ServerPlayer p) {
		if (!Arthur.spend(p, ArthurConfig.BURST_COST)) {
			return false;
		}
		burstBlast(p);
		ArthurState n = Arthur.state(p).copy();
		n.burstUntil = Arthur.now(p) + ArthurConfig.BURST_TICKS;
		Arthur.save(p, n);
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ArthurConfig.BURST_TICKS, 1, true, false, true));
		p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, ArthurConfig.BURST_TICKS, 1, true, false, true));
		Arthur.startCooldown(p, ArthurAbilityManager.BURST, ArthurConfig.BURST_COOLDOWN);
		return true;
	}

	/** The mana explosion: 10 to everything within 5 blocks and a shove. Public for the tests. Returns how many it hit. */
	public static int burstBlast(ServerPlayer p) {
		Vec3 c = p.position().add(0, 0.9, 0);
		int n = 0;
		for (LivingEntity e : around(p, c, ArthurConfig.BURST_RADIUS)) {
			if (Arthur.hit(p, e, ArthurConfig.BURST_DAMAGE)) {
				push(e, e.position().subtract(c), ArthurConfig.BURST_PUSH, 0.35);
				n++;
			}
		}
		ServerLevel level = (ServerLevel) p.level();
		level.sendParticles(Arthur.dust(Arthur.GOLD, 1.8f), c.x, c.y, c.z, 60, 1.6, 0.8, 1.6, 0.0);
		level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 30, 0.2, 0.2, 0.2, 0.25);
		Arthur.sound(level, c, SoundEvents.GENERIC_EXPLODE.value(), 0.4f, 1.6f);
		Arthur.sound(level, c, SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.2f);
		return n;
	}

	private static void tickBurst(ServerPlayer p, long now) {
		if (Arthur.manaBurst(p) && now % 3 == 0) {
			((ServerLevel) p.level()).sendParticles(Arthur.dust(Arthur.GOLD, 0.8f), p.getX(), p.getY() + 1.0, p.getZ(), 2, 0.35, 0.6, 0.35, 0.0);
		}
	}

	// ================================================================ Shift+V: Charisma (Rally)

	/** Squadmates and every player he can't harm within 16 blocks: Strength I, Resistance I, Regeneration I for 15 s. Public for the tests. */
	public static int rally(ServerPlayer p) {
		if (!Arthur.spend(p, ArthurConfig.RALLY_COST)) {
			return -1;
		}
		int n = rallyAllies(p);
		Arthur.startCooldown(p, ArthurAbilityManager.RALLY, ArthurConfig.RALLY_COOLDOWN);
		p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, ArthurConfig.RALLY_TICKS, 0));
		ServerLevel level = (ServerLevel) p.level();
		Arthur.sound(level, p.position(), SoundEvents.RAID_HORN.value(), 0.5f, 1.4f);
		level.sendParticles(Arthur.dust(Arthur.GOLD, 1.4f), p.getX(), p.getY() + 1.2, p.getZ(), 30, 1.0, 0.8, 1.0, 0.0);
		p.displayClientMessage(Component.translatable("message.projecthero.arthur.rally", n).withStyle(ChatFormatting.GOLD), true);
		return n;
	}

	/** The buff itself, without the cost. Public for the tests. */
	public static int rallyAllies(ServerPlayer p) {
		double r = ArthurConfig.RALLY_RADIUS;
		int n = 0;
		for (Player other : p.level().getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(r), o -> o != p && o.isAlive() && !o.isSpectator())) {
			if (other.distanceToSqr(p) > r * r) {
				continue;
			}
			if (!com.projecthero.mod.squad.Squads.areAllies(p, other) && HeroTargets.canHarm(p, other)) {
				continue;
			}
			other.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, ArthurConfig.RALLY_TICKS, 0));
			other.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ArthurConfig.RALLY_TICKS, 0));
			other.addEffect(new MobEffectInstance(MobEffects.REGENERATION, ArthurConfig.RALLY_TICKS, 0));
			((ServerLevel) p.level()).sendParticles(Arthur.dust(Arthur.GOLD, 1.0f), other.getX(), other.getY() + 1.0, other.getZ(), 10, 0.3, 0.5, 0.3, 0.0);
			n++;
		}
		return n;
	}

	// ================================================================ tick

	static void tick(ServerPlayer p) {
		long now = Arthur.now(p);
		Run r = run(p);
		tickThrust(p, r);
		tickSmash(p, r, now);
		tickJourney(p, r, now);
		tickLance(p, now);
		tickExcalibur(p, now);
		tickDragon(p, now);
		tickBurst(p, now);
		tickBlades(p, r);
		tickGiantSlayer(p, now);
		tickRecovery(p, now);
		milestones(p);
		ArthurState s = Arthur.state(p);
		if (s.counterUntil > 0L && s.counterUntil <= now) {
			ArthurState n = s.copy();
			n.counterUntil = 0L;
			Arthur.save(p, n);
		}
	}
	// ================================================================ Shift+R: Wind Blade (v0.18.5)

	/** A crescent of compressed air flies 18 blocks down his look, cutting everything on its line once. Uses a charge. */
	static boolean windBlade(ServerPlayer p) {
		ArthurState s = Arthur.state(p);
		if (s.windCharges <= 0 || !Arthur.spend(p, ArthurConfig.WIND_BLADE_COST)) {
			return false;
		}
		Arthur.drawExcalibur(p);
		ArthurState n = Arthur.state(p).copy();
		n.windCharges--;
		if (n.windChargeAt <= 0L) {
			n.windChargeAt = Arthur.now(p) + ArthurConfig.WIND_BLADE_RECHARGE;
		}
		Arthur.save(p, n);
		launchBlade(p);
		Arthur.startCooldown(p, ArthurAbilityManager.WIND_BLADE, ArthurConfig.WIND_BLADE_COOLDOWN);
		p.swing(InteractionHand.MAIN_HAND, true);
		return true;
	}

	/** Puts a crescent in flight from his sword hand. Public for the tests. */
	public static void launchBlade(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		if (Math.abs(p.getXRot()) < 25f) {
			// a ground-level swing flies level (a slight downward look would put it in the ground a few blocks out)
			Vec3 flat = new Vec3(look.x, 0, look.z);
			if (flat.lengthSqr() > 1.0e-6) {
				look = flat.normalize();
			}
		}
		Vec3 side = look.cross(new Vec3(0, 1, 0));
		side = side.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : side.normalize();
		run(p).blades.add(new Blade(p.getEyePosition().add(0, -0.3, 0).add(look.scale(0.8)), look, side, Arthur.invisibleAir(p)));
		ServerLevel level = (ServerLevel) p.level();
		Arthur.sound(level, p.position(), SoundEvents.BREEZE_SHOOT, 0.7f, 1.5f);
		Arthur.sound(level, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 1.4f);
	}

	private static void tickBlades(ServerPlayer p, Run r) {
		if (r.blades.isEmpty()) {
			return;
		}
		ServerLevel level = (ServerLevel) p.level();
		for (java.util.Iterator<Blade> it = r.blades.iterator(); it.hasNext();) {
			Blade b = it.next();
			Vec3 next = b.pos.add(b.dir.scale(ArthurConfig.WIND_BLADE_SPEED));
			BlockHitResult wall = level.clip(new ClipContext(b.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			boolean stop = wall.getType() != HitResult.Type.MISS;
			Vec3 end = stop ? wall.getLocation() : next;
			for (LivingEntity e : along(p, b.pos, end, ArthurConfig.WIND_BLADE_RADIUS)) {
				if (b.hit.add(e.getId()) && Arthur.hit(p, e, ArthurConfig.WIND_BLADE_DAMAGE)) {
					push(e, b.dir, 0.4, 0.1);
					level.sendParticles(ParticleTypes.CRIT, e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ(), 6, 0.2, 0.2, 0.2, 0.2);
				}
			}
			// the crescent: a bowed line across the flight, its middle leading
			for (int k = -5; k <= 5; k++) {
				double a = k / 5.0;
				Vec3 at = end.add(b.side.scale(a * 1.1)).subtract(b.dir.scale(a * a * 0.45));
				level.sendParticles(Arthur.dust(b.wind ? 0xE8F4FF : (k % 2 == 0 ? Arthur.WHITE_GOLD : 0xDDEBFF), 1.2f), at.x, at.y, at.z, 1, 0, 0, 0, 0.0);
			}
			level.sendParticles(ParticleTypes.SWEEP_ATTACK, end.x, end.y, end.z, 1, 0, 0, 0, 0.0);
			if (b.wind && p.tickCount % 2 == 0) {
				level.sendParticles(ParticleTypes.CLOUD, end.x, end.y, end.z, 2, 0.3, 0.1, 0.3, 0.01);
			}
			b.pos = end;
			b.travelled += ArthurConfig.WIND_BLADE_SPEED;
			if (stop || b.travelled >= ArthurConfig.WIND_BLADE_RANGE) {
				level.sendParticles(ParticleTypes.GUST, end.x, end.y, end.z, 1, 0, 0, 0, 0.0);
				it.remove();
			}
		}
	}

	// ================================================================ Shift+G: Giant-Slayer (v0.18.5)

	/** 0.8 s overhead wind-up as light climbs the blade, then one cleave down a 3.5-block line. */
	static boolean giantSlayer(ServerPlayer p) {
		if (!Arthur.spend(p, ArthurConfig.GIANT_SLAYER_COST)) {
			return false;
		}
		Arthur.drawExcalibur(p);
		ArthurState n = Arthur.state(p).copy();
		n.giantStart = Arthur.now(p);
		Arthur.save(p, n);
		Arthur.startCooldown(p, ArthurAbilityManager.GIANT_SLAYER, ArthurConfig.GIANT_SLAYER_COOLDOWN);
		slow(p, ArthurConfig.GIANT_SLAYER_WINDUP, 2);
		ServerLevel level = (ServerLevel) p.level();
		Arthur.sound(level, p.position(), SoundEvents.BEACON_POWER_SELECT, 0.7f, 1.6f);
		Arthur.sound(level, p.position(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 0.8f, 0.8f);
		return true;
	}

	private static void tickGiantSlayer(ServerPlayer p, long now) {
		ArthurState s = Arthur.state(p);
		if (s.giantStart <= 0L) {
			return;
		}
		long age = now - s.giantStart;
		ServerLevel level = (ServerLevel) p.level();
		if (age < ArthurConfig.GIANT_SLAYER_WINDUP) {
			// the light climbing the raised blade
			double t = age / (double) ArthurConfig.GIANT_SLAYER_WINDUP;
			Vec3 at = p.position().add(0, 2.0 + t * 1.2, 0).add(p.getLookAngle().scale(-0.15));
			level.sendParticles(Arthur.dust(Arthur.WHITE_GOLD, 1.3f), at.x, at.y, at.z, 3, 0.08, 0.15, 0.08, 0.0);
			if (age % 4 == 0) {
				level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0.01);
			}
			return;
		}
		ArthurState n = s.copy();
		n.giantStart = 0L;
		Arthur.save(p, n);
		giantCleave(p);
	}

	/**
	 * The cleave: 24 down a 3.5-block line (x1.5 against bosses and big creatures, before Gigantic Beast Hunt), and it strips their
	 * Resistance and Absorption. From 10 open seals (Holy Swordsman) a wave of light runs on 10 blocks for half. Public for the tests.
	 */
	public static int giantCleave(ServerPlayer p) {
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		Vec3 flat = new Vec3(look.x, 0, look.z);
		flat = flat.lengthSqr() < 1.0e-6 ? new Vec3(0, 0, 1) : flat.normalize();
		Vec3 from = p.position().add(0, 0.9, 0);
		Vec3 end = beamEnd(p, from, flat, ArthurConfig.GIANT_SLAYER_LENGTH);
		ServerLevel level = (ServerLevel) p.level();
		int n = 0;
		Set<Integer> done = new HashSet<>();
		for (LivingEntity e : along(p, from, end, ArthurConfig.GIANT_SLAYER_WIDTH)) {
			done.add(e.getId());
			if (cleave(p, e, ArthurConfig.GIANT_SLAYER_DAMAGE)) {
				n++;
			}
		}
		boolean holy = Arthur.seals(p) >= ArthurConfig.SEALS_HOLY;
		if (holy) {
			Vec3 waveEnd = beamEnd(p, from, flat, ArthurConfig.GIANT_SLAYER_WAVE);
			for (LivingEntity e : along(p, from, waveEnd, ArthurConfig.GIANT_SLAYER_WIDTH)) {
				if (done.add(e.getId()) && cleave(p, e, ArthurConfig.GIANT_SLAYER_DAMAGE * 0.5f)) {
					n++;
				}
			}
			for (double d = 1.0; d < from.distanceTo(waveEnd); d += 0.6) {
				Vec3 at = from.add(flat.scale(d));
				level.sendParticles(ParticleTypes.END_ROD, at.x, at.y - 0.6, at.z, 2, 0.15, 0.4, 0.15, 0.01);
				level.sendParticles(Arthur.dust(Arthur.WHITE_GOLD, 1.6f), at.x, at.y - 0.3, at.z, 2, 0.1, 0.5, 0.1, 0.0);
			}
		}
		// the cut: a gold line on the ground and a column of light where it lands
		for (double d = 0.5; d < from.distanceTo(end); d += 0.3) {
			Vec3 at = from.add(flat.scale(d));
			level.sendParticles(Arthur.dust(Arthur.GOLD, 1.5f), at.x, p.getY() + 0.1, at.z, 2, 0.05, 0.02, 0.05, 0.0);
		}
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, end.x, end.y, end.z, 2, 0.2, 0.3, 0.2, 0.0);
		level.sendParticles(ParticleTypes.FLASH, end.x, end.y, end.z, 1, 0, 0, 0, 0.0);
		Arthur.sound(level, end, SoundEvents.ANVIL_LAND, 0.6f, 0.6f);
		Arthur.sound(level, end, SoundEvents.TRIDENT_THUNDER.value(), 0.4f, 1.4f);
		p.swing(InteractionHand.MAIN_HAND, true);
		return n;
	}

	private static boolean cleave(ServerPlayer p, LivingEntity e, float dmg) {
		boolean giant = Arthur.isGiant(e);
		if (giant) {
			dmg *= ArthurConfig.GIANT_SLAYER_GIANT_MULT;
			e.removeEffect(MobEffects.DAMAGE_RESISTANCE);
			e.removeEffect(MobEffects.ABSORPTION);
			e.setAbsorptionAmount(0f);
		}
		if (!Arthur.hit(p, e, air(p, dmg))) {
			return false;
		}
		push(e, p.getLookAngle(), giant ? 0.3 : 0.7, 0.2);
		return true;
	}

	// ================================================================ v0.18.5: guard drain, Wind Blade charges, seal milestones

	private static void tickRecovery(ServerPlayer p, long now) {
		ArthurState s = Arthur.state(p);
		boolean change = false;
		ArthurState n = s.copy();
		if (s.guardDamage > 0f && !Arthur.guarding(p) && p.tickCount % 5 == 0) {
			n.guardDamage = Math.max(0f, s.guardDamage - ArthurConfig.GUARD_RECOVER / 4f);
			change = true;
		}
		int max = Arthur.windChargesMax(p);
		if (s.windCharges > max) {
			n.windCharges = max; // the seals closed: the Gale charge goes
			change = true;
		}
		if (n.windCharges < max) {
			if (s.windChargeAt <= 0L) {
				n.windChargeAt = now + ArthurConfig.WIND_BLADE_RECHARGE;
				change = true;
			} else if (now >= s.windChargeAt) {
				n.windCharges++;
				n.windChargeAt = n.windCharges < max ? now + ArthurConfig.WIND_BLADE_RECHARGE : 0L;
				change = true;
			}
		} else if (s.windChargeAt > 0L) {
			n.windChargeAt = 0L;
			change = true;
		}
		if (change) {
			Arthur.save(p, n);
		}
	}

	/** The milestone at {@code seals} open: 0, 3, 5, 7, 10 or 13. Public for the tests. */
	public static int milestoneAt(int seals) {
		if (seals >= ArthurConfig.SEALS) {
			return ArthurConfig.SEALS;
		}
		if (seals >= ArthurConfig.SEALS_HOLY) {
			return ArthurConfig.SEALS_HOLY;
		}
		if (seals >= ArthurConfig.EXCALIBUR_SEALS) {
			return ArthurConfig.EXCALIBUR_SEALS;
		}
		if (seals >= ArthurConfig.SEALS_GALE) {
			return ArthurConfig.SEALS_GALE;
		}
		return seals >= ArthurConfig.SEALS_LIGHT ? ArthurConfig.SEALS_LIGHT : 0;
	}

	/** Each milestone the open seals climb past is announced once (a line and a chime); closing seals lower it quietly. */
	private static void milestones(ServerPlayer p) {
		ArthurState s = Arthur.state(p);
		int m = milestoneAt(s.seals);
		if (m == s.milestone) {
			return;
		}
		ArthurState n = s.copy();
		n.milestone = m;
		Arthur.save(p, n);
		if (m > s.milestone) {
			p.displayClientMessage(Component.translatable("message.projecthero.arthur.milestone." + m).withStyle(ChatFormatting.GOLD), true);
			ServerLevel level = (ServerLevel) p.level();
			Arthur.sound(level, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0f, m == ArthurConfig.SEALS ? 0.7f : 1.2f);
			if (m == ArthurConfig.SEALS) {
				Arthur.sound(level, p.position(), SoundEvents.BELL_RESONATE, 1.0f, 1.0f);
				level.sendParticles(Arthur.dust(Arthur.GOLD, 1.2f), p.getX(), p.getY() + 1.0, p.getZ(), 24, 0.5, 0.9, 0.5, 0.0);
			}
		}
	}
}
