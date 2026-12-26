package com.projecthero.mod.vision;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.vision.data.VisionState;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.3 Vision: every move ({@code docs/VISION_DESIGN.md}). The running moves (the beam, the lance's charge, Unleashed, the dash,
 * the dive, the grip and the throw, a punched creature flying at a wall) live in {@link Run} per player and step in {@link #tick}. The
 * static map holds creatures (the gripped / thrown / punched ones), so it is dropped by {@link #clearSessionState}
 * ({@code ServerStateReset}).
 */
public final class VisionMoves {
	/** The running moves of one player. */
	public static final class Run {
		// R: the beam
		long beamStart;
		// Shift+Z: Unleashed
		Vec3 anchor;
		// G: a punched creature (hurt again if it hits a wall)
		LivingEntity punched;
		long punchedUntil;
		// X: Phase Dash
		int dashLeft;
		Vec3 dashDir = Vec3.ZERO;
		// Shift+X: Density Dive: 0 none, 1 at a target, 2 meteor drop, 3 forward rush
		int diveMode;
		int diveTicks;
		LivingEntity diveTarget;
		Vec3 diveDir = Vec3.ZERO;
		double meteorStartY;
		// Shift+G: the creature on his arm
		LivingEntity gripped;
		long gripStart;
		// R held, not yet a beam (0 = no); G: the combo
		long shotAt;
		int combo;
		long comboUntil;
		// Z, C
		Mob mind;
		long mindUntil;
		LivingEntity entombed;
		Vec3 entombAt = Vec3.ZERO;
		long entombStart;
		// Shift+R let go; Shift+C: the highest point of a fall
		boolean lanceReleased;
		double fallTop = Double.NaN;
		LivingEntity thrown;
		long thrownUntil;

		/** The Density Dive mode running (0 none, 1 target, 2 meteor, 3 rush). */
		public int diveMode() {
			return diveMode;
		}
	}

	public static final int DIVE_NONE = 0;
	public static final int DIVE_TARGET = 1;
	public static final int DIVE_METEOR = 2;
	public static final int DIVE_RUSH = 3;

	private static final Map<UUID, Run> RUNS = new ConcurrentHashMap<>();

	private VisionMoves() {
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

	public static Run runOf(ServerPlayer p) {
		return run(p);
	}

	/** Ends every running move (death, a world change, leaving, revoke). A gripped creature is let go. */
	static void endAll(ServerPlayer p) {
		Run r = RUNS.get(p.getUUID());
		if (r != null) {
			dropGripped(p, r);
			freeMind(r);
			releaseEntombed(r);
			r.shotAt = 0L;
			r.combo = 0;
			r.fallTop = Double.NaN;
			r.thrown = null;
			r.punched = null;
			r.dashLeft = 0;
			r.diveMode = DIVE_NONE;
			r.diveTarget = null;
			r.anchor = null;
		}
	}

	/** Going intangible: whatever touches the world stops (the beam, Unleashed, the lance, the grip). */
	static void endForPhase(ServerPlayer p) {
		stopBeam(p);
		Run r = run(p);
		if (Vision.unleashing(p)) {
			endUnleash(p, r);
		}
		if (Vision.chargingLance(p)) {
			VisionState n = Vision.state(p).copy();
			n.lanceStart = 0L;
			Vision.save(p, n);
		}
		dropGripped(p, r);
		r.shotAt = 0L;
		r.diveMode = DIVE_NONE;
		r.diveTarget = null;
	}

	// ================================================================ routing

	/** A press. True if the move went off. */
	public static boolean use(ServerPlayer p, String id) {
		if (!canAct(p, id)) {
			return false;
		}
		return switch (id) {
			case VisionAbilityManager.PUNCH -> gripped(p) != null ? hurl(p, run(p)) : punch(p);
			case VisionAbilityManager.STRIKE -> phaseStrike(p);
			case VisionAbilityManager.MIND -> mindControl(p);
			case VisionAbilityManager.UNLEASH -> unleash(p);
			case VisionAbilityManager.DASH -> dash(p);
			case VisionAbilityManager.DIVE -> dive(p);
			case VisionAbilityManager.ENTOMB -> entomb(p);
			case VisionAbilityManager.VEIL -> veil(p);
			case VisionAbilityManager.DENSITY -> toggle(p, id, Vision.toggleDensity(p), VisionConfig.DENSITY_TOGGLE_COOLDOWN);
			case VisionAbilityManager.HOLOGRAM -> toggle(p, id, Vision.toggleHologram(p), VisionConfig.HOLOGRAM_TOGGLE_COOLDOWN);
			case VisionAbilityManager.PHASE -> toggle(p, id, Vision.toggleIntangible(p), VisionConfig.PHASE_TOGGLE_COOLDOWN);
			default -> false;
		};
	}

	/** A hold begins (R, the beam). False if refused (its release is then ignored). */
	public static boolean startHold(ServerPlayer p, String id) {
		if (!canAct(p, id)) {
			return false;
		}
		if (VisionAbilityManager.LANCE.equals(id)) {
			return lance(p);
		}
		if (gripped(p) != null) {
			pointBlank(p, run(p));
			return false;
		}
		if (!Vision.hasEnergy(p, VisionConfig.SHOT_COST)) {
			return Vision.spend(p, VisionConfig.SHOT_COST); // says why
		}
		run(p).shotAt = Vision.now(p);
		return true;
	}

	public static void release(ServerPlayer p, String id) {
		Run r = run(p);
		if (VisionAbilityManager.LANCE.equals(id)) {
			r.lanceReleased = true;
		} else if (VisionAbilityManager.BEAM.equals(id)) {
			if (r.shotAt > 0L) {
				r.shotAt = 0L;
				quickShot(p);
			}
			stopBeam(p);
		}
	}

	/** Plays a move's clip on every client ({@code VisionPose}). */
	static void anim(ServerPlayer p, int id) {
		VisionState n = Vision.state(p).copy();
		n.marks.put(VisionState.ANIM, (long) id);
		n.marks.put(VisionState.ANIM_START, Vision.now(p));
		Vision.save(p, n);
	}

	private static void shake(ServerPlayer p, float intensity, int ticks, double radius) {
		for (ServerPlayer o : p.serverLevel().players()) {
			double d = o.distanceTo(p);
			if (d < radius) {
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(o,
						new com.projecthero.mod.network.TitanShakePayload((float) (intensity * (1.0 - d / radius)), ticks));
			}
		}
	}

	/** R tapped: one bolt of light, 9 to the first creature on the line. Public for the tests. */
	public static boolean quickShot(ServerPlayer p) {
		if (!canAct(p, VisionAbilityManager.BEAM) || !Vision.spend(p, VisionConfig.SHOT_COST)) {
			return false;
		}
		Vec3 from = Vision.stonePos(p);
		Vec3 end = beamEnd(p, from, p.getLookAngle(), VisionConfig.BEAM_RANGE);
		LivingEntity target = beamTarget(p, from, end, 1.0);
		if (target != null) {
			end = target.position().add(0, target.getBbHeight() * 0.6, 0);
			Vision.hit(p, target, VisionConfig.SHOT_DAMAGE);
		}
		anim(p, VisionState.ANIM_SHOT);
		ServerLevel level = p.serverLevel();
		int n = (int) Math.max(4, from.distanceTo(end) * 4);
		for (int i = 3; i <= n; i++) {
			Vec3 at = from.lerp(end, i / (double) n);
			level.sendParticles(Vision.dust(Vision.GOLD, 1.1f), at.x, at.y, at.z, 1, 0.01, 0.01, 0.01, 0.0);
		}
		level.sendParticles(ParticleTypes.END_ROD, end.x, end.y, end.z, 4, 0.05, 0.05, 0.05, 0.05);
		Vision.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.35f, 2.0f);
		Vision.startCooldown(p, VisionAbilityManager.BEAM, VisionConfig.SHOT_COOLDOWN);
		return true;
	}

	private static boolean ready(ServerPlayer p, String id) {
		return Vision.cooldownRemaining(p, id) <= 0;
	}

	/** Off cooldown, and not something he can't do right now (an attack while intangible, anything but the hologram while Unleashed). */
	private static boolean canAct(ServerPlayer p, String id) {
		if (!ready(p, id)) {
			return false;
		}
		if (Vision.intangible(p) && !VisionAbilityManager.worksWhilePhased(id)) {
			Vision.say(p, "message.projecthero.vision.phased", ChatFormatting.GRAY);
			return false;
		}
		if (Vision.unleashing(p) && !VisionAbilityManager.HOLOGRAM.equals(id)) {
			return false;
		}
		return true;
	}

	private static boolean toggle(ServerPlayer p, String id, boolean done, int cooldown) {
		if (done) {
			Vision.startCooldown(p, id, cooldown);
		}
		return done;
	}

	// ================================================================ R (hold): Mind Stone Beam

	private static boolean startBeam(ServerPlayer p) {
		if (Vision.beaming(p) || !Vision.spend(p, VisionConfig.BEAM_START_COST)) {
			return false;
		}
		VisionState n = Vision.state(p).copy();
		n.beam = true;
		Vision.save(p, n);
		run(p).beamStart = Vision.now(p);
		Vision.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.35f, 1.5f);
		return true;
	}

	static void stopBeam(ServerPlayer p) {
		if (!Vision.beaming(p)) {
			return;
		}
		VisionState n = Vision.state(p).copy();
		n.beam = false;
		Vision.save(p, n);
		Vision.startCooldown(p, VisionAbilityManager.BEAM, VisionConfig.BEAM_COOLDOWN);
	}

	private static void tickBeam(ServerPlayer p, Run r, long now) {
		if (r.shotAt > 0L && now - r.shotAt >= VisionConfig.SHOT_TAP_TICKS) {
			r.shotAt = 0L; // still held: the beam
			startBeam(p);
		}
		if (!Vision.beaming(p)) {
			return;
		}
		if (BeamClash.locked(p)) {
			// v0.17.5: locked in a clash -- no drain, damage or timer (the start slides forward a tick)
			r.beamStart++;
			BeamClash.report(p, Vision.stonePos(p), p.getLookAngle(), VisionConfig.BEAM_RANGE, 1.1f, Vision.GOLD);
			return;
		}
		if (!Vision.drain(p, VisionConfig.BEAM_COST_PER_SECOND) || now - r.beamStart > VisionConfig.BEAM_MAX_TICKS) {
			stopBeam(p);
			return;
		}
		Vec3 from = Vision.stonePos(p);
		Vec3 look = p.getLookAngle();
		BeamClash.report(p, from, look, VisionConfig.BEAM_RANGE, 1.1f, Vision.GOLD);
		// v0.17.7: the ray every tick, each target on its own clock -- hit the first tick the beam touches it (EyeBeamHits)
		Vec3 end = beamEnd(p, from, look, VisionConfig.BEAM_RANGE);
		LivingEntity target = beamTarget(p, from, end, 1.0);
		if (target != null && !BeamClash.inClash(p)
				&& com.projecthero.mod.hero.power.EyeBeamHits.due(p, "mind_stone_beam", target, VisionConfig.BEAM_HIT_INTERVAL)) {
			beamHit(p, target);
		}
		if ((now - r.beamStart) % VisionConfig.BEAM_HIT_INTERVAL != 0) {
			return;
		}
		ServerLevel level = (ServerLevel) p.level();
		Vec3 at = target != null ? target.position().add(0, target.getBbHeight() * 0.6, 0) : end;
		level.sendParticles(Vision.dust(Vision.GOLD, 1.3f), at.x, at.y, at.z, 6, 0.15, 0.15, 0.15, 0.0);
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 1, 0.1, 0.1, 0.1, 0.01);
		if ((now - r.beamStart) % 10 == 0) {
			Vision.sound(level, from, SoundEvents.BEACON_AMBIENT, 0.5f, 2.0f);
		}
	}

	/** One beam hit: 7 and a small push along the beam. Public for the tests. */
	public static boolean beamHit(ServerPlayer p, LivingEntity target) {
		boolean hit = Vision.hit(p, target, VisionConfig.BEAM_DAMAGE);
		if (hit) {
			Vec3 push = p.getLookAngle().scale(VisionConfig.BEAM_PUSH);
			target.push(push.x, 0.02, push.z);
			target.hurtMarked = true;
		}
		return hit;
	}

	static Vec3 beamEnd(ServerPlayer p, Vec3 from, Vec3 look, double range) {
		Vec3 to = from.add(look.scale(range));
		BlockHitResult bhr = p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		return bhr.getType() == HitResult.Type.MISS ? to : bhr.getLocation();
	}

	static LivingEntity beamTarget(ServerPlayer p, Vec3 from, Vec3 end, double inflate) {
		EntityHitResult ehr = ProjectileUtil.getEntityHitResult(p, from, end, new AABB(from, end).inflate(inflate),
				e -> e != p && e.isPickable() && e instanceof LivingEntity && !(e instanceof ArmorStand) && !e.isSpectator(), from.distanceToSqr(end));
		return ehr != null && ehr.getEntity() instanceof LivingEntity le ? le : null;
	}

	/** Every harmable creature whose box (grown by {@code radius}) the segment passes through. */
	static List<LivingEntity> along(ServerPlayer p, Vec3 from, Vec3 end, double radius) {
		return p.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(radius + 1.0),
				e -> e != p && e.isAlive() && !(e instanceof ArmorStand) && !e.isSpectator() && HeroTargets.canHarm(p, e)
						&& (e.getBoundingBox().inflate(radius).clip(from, end).isPresent() || e.getBoundingBox().inflate(radius).contains(from)));
	}

	// ================================================================ Shift+R: Solar Lance

	static boolean lance(ServerPlayer p) {
		if (Vision.chargingLance(p) || !Vision.spend(p, VisionConfig.LANCE_COST)) {
			return false;
		}
		VisionState n = Vision.state(p).copy();
		n.lanceStart = Vision.now(p);
		Vision.save(p, n);
		run(p).lanceReleased = false;
		Vision.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.4f, 0.8f);
		return true;
	}

	private static void tickLance(ServerPlayer p, long now) {
		VisionState s = Vision.state(p);
		if (s.lanceStart <= 0L) {
			return;
		}
		ServerLevel level = (ServerLevel) p.level();
		Vec3 stone = Vision.stonePos(p);
		long charged = now - s.lanceStart;
		if (charged < VisionConfig.LANCE_CHARGE_TICKS || !run(p).lanceReleased && charged < VisionConfig.LANCE_FULL_TICKS) {
			Vision.toOthers(p, Vision.dust(Vision.GOLD, 0.8f), stone, 3, 0.25, 0.25);
			return;
		}
		VisionState n = s.copy();
		n.lanceStart = 0L;
		Vision.save(p, n);
		Vision.startCooldown(p, VisionAbilityManager.LANCE, VisionConfig.LANCE_COOLDOWN);
		anim(p, VisionState.ANIM_LANCE);
		fireLance(p, lanceDamage(charged));
	}

	/** 20 after the shortest charge, 40 after two seconds. */
	public static float lanceDamage(long charged) {
		float t = Mth.clamp((charged - VisionConfig.LANCE_CHARGE_TICKS) / (float) (VisionConfig.LANCE_FULL_TICKS - VisionConfig.LANCE_CHARGE_TICKS), 0f, 1f);
		return Mth.lerp(t, VisionConfig.LANCE_DAMAGE, VisionConfig.LANCE_FULL_DAMAGE);
	}

	/** The lance: {@code damage} to every creature on the 48-block line (blocks stop it). Public for the tests. Returns how many it hit. */
	public static int fireLance(ServerPlayer p, float damage) {
		Vec3 from = Vision.stonePos(p);
		Vec3 look = p.getLookAngle();
		Vec3 end = beamEnd(p, from, look, VisionConfig.LANCE_RANGE);
		int n = 0;
		if (!BeamClash.inClash(p)) {
			for (LivingEntity e : along(p, from, end, VisionConfig.LANCE_WIDTH)) {
				if (Vision.hit(p, e, damage)) {
					n++;
				}
			}
		}
		ServerLevel level = (ServerLevel) p.level();
		double len = from.distanceTo(end);
		for (double d = 1.2; d < len; d += 0.3) {
			Vec3 at = from.add(look.scale(d));
			level.sendParticles(Vision.dust(Vision.GOLD, 2.0f), at.x, at.y, at.z, 1, 0.03, 0.03, 0.03, 0.0);
			if (((int) (d * 3)) % 4 == 0) {
				level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.0);
			}
		}
		level.sendParticles(ParticleTypes.FLASH, end.x, end.y, end.z, 1, 0, 0, 0, 0);
		Vision.sound(level, from, SoundEvents.TRIDENT_THUNDER.value(), 0.25f, 1.9f);
		Vision.sound(level, from, SoundEvents.BEACON_DEACTIVATE, 0.4f, 2.0f);
		return n;
	}

	// ================================================================ G: Density Punch

	/** Which hit of the combo comes next: 0 light, 1 phased, 2 the diamond slam. */
	public static int comboStep(ServerPlayer p) {
		Run r = run(p);
		return Vision.now(p) <= r.comboUntil ? r.combo : 0;
	}

	static boolean punch(ServerPlayer p) {
		LivingEntity target = lookTarget(p, VisionConfig.PUNCH_REACH, 0.6);
		if (target == null || !HeroTargets.canHarm(p, target)) {
			Vision.say(p, "message.projecthero.vision.no_target", ChatFormatting.GRAY);
			return false;
		}
		int step = comboStep(p);
		if (!Vision.spend(p, step == 0 ? VisionConfig.COMBO_LIGHT_COST : step == 1 ? VisionConfig.COMBO_PHASED_COST : VisionConfig.PUNCH_COST)) {
			return false;
		}
		target.invulnerableTime = 0; // each blow of the combo lands
		ServerLevel level = p.serverLevel();
		Vec3 at = target.position().add(0, target.getBbHeight() * 0.6, 0);
		Vec3 moving = target.getDeltaMovement();
		if (step == 0) {
			Vision.hit(p, target, VisionConfig.COMBO_LIGHT_DAMAGE);
			level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 8, 0.2, 0.2, 0.2, 0.2);
			Vision.sound(level, at, SoundEvents.PLAYER_ATTACK_STRONG, 0.9f, 1.1f);
		} else if (step == 1) {
			Vision.hit(p, target, VisionConfig.COMBO_PHASED_DAMAGE, p.damageSources().indirectMagic(p, p));
			level.sendParticles(Vision.dust(Vision.GOLD, 1.0f), at.x, at.y, at.z, 14, 0.2, 0.3, 0.2, 0.0);
			Vision.sound(level, at, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.6f, 1.5f);
		} else {
			punchHit(p, target);
			slamSplash(p, target);
		}
		if (step < 2) {
			// the first two hits don't push: two knockbacks carried the target out of the slam's reach
			target.setDeltaMovement(moving);
			target.hurtMarked = true;
		}
		anim(p, step == 0 ? VisionState.ANIM_LIGHT : step == 1 ? VisionState.ANIM_PHASED : VisionState.ANIM_SLAM);
		Run r = run(p);
		r.combo = step == 2 ? 0 : step + 1;
		r.comboUntil = Vision.now(p) + VisionConfig.COMBO_WINDOW;
		Vision.startCooldown(p, VisionAbilityManager.PUNCH, step == 2 ? VisionConfig.PUNCH_COOLDOWN : VisionConfig.COMBO_GAP);
		return true;
	}

	/** The slam's shock: 8 to everything else within 3 blocks of its target. */
	private static void slamSplash(ServerPlayer p, LivingEntity target) {
		ServerLevel level = p.serverLevel();
		for (LivingEntity e : HeroTargets.harmable(level, p, target.getBoundingBox().inflate(VisionConfig.COMBO_SLAM_RADIUS))) {
			if (e != target && Vision.hit(p, e, VisionConfig.COMBO_SLAM_SPLASH)) {
				e.push(0, 0.35, 0);
				e.hurtMarked = true;
			}
		}
		shake(p, 0.5f, 6, 8);
	}

	/** The punch lands: 18 and a launch; a wall it hits in the next 1.5 s does 6 more. Public for the tests. */
	public static boolean punchHit(ServerPlayer p, LivingEntity target) {
		boolean hit = Vision.hit(p, target, VisionConfig.PUNCH_DAMAGE);
		Vec3 look = p.getLookAngle();
		Vec3 flat = new Vec3(look.x, 0, look.z);
		flat = flat.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0, p.getYRot()) : flat.normalize();
		if (hit) {
			double resist = Mth.clamp(1.0 - target.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE), 0.2, 1.0);
			target.push(flat.x * VisionConfig.PUNCH_LAUNCH * resist, VisionConfig.PUNCH_LIFT, flat.z * VisionConfig.PUNCH_LAUNCH * resist);
			target.hurtMarked = true;
			Run r = run(p);
			r.punched = target;
			r.punchedUntil = Vision.now(p) + VisionConfig.PUNCH_WALL_TICKS;
		}
		ServerLevel level = (ServerLevel) p.level();
		Vec3 at = target.position().add(0, target.getBbHeight() * 0.6, 0);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(Vision.dust(Vision.GOLD, 1.2f), at.x, at.y, at.z, 10, 0.3, 0.3, 0.3, 0.0);
		Vision.sound(level, at, SoundEvents.ANVIL_LAND, 0.35f, 0.6f);
		Vision.sound(level, at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.8f, 0.7f);
		return hit;
	}

	private static void tickPunched(ServerPlayer p, Run r, long now) {
		LivingEntity t = r.punched;
		if (t == null) {
			return;
		}
		if (!t.isAlive() || t.isRemoved() || now > r.punchedUntil || t.level() != p.level()) {
			r.punched = null;
			return;
		}
		if (t.horizontalCollision) {
			r.punched = null;
			Vision.hit(p, t, VisionConfig.PUNCH_WALL_DAMAGE);
			ServerLevel level = (ServerLevel) p.level();
			level.sendParticles(ParticleTypes.CRIT, t.getX(), t.getY() + t.getBbHeight() * 0.5, t.getZ(), 12, 0.3, 0.4, 0.3, 0.1);
			Vision.sound(level, t.position(), SoundEvents.STONE_BREAK, 0.8f, 0.7f);
		}
	}

	// ================================================================ Shift+G: Phase Strike

	static boolean phaseStrike(ServerPlayer p) {
		if (gripped(p) != null) {
			return false;
		}
		LivingEntity target = lookTarget(p, VisionConfig.STRIKE_REACH, 0.6);
		if (target == null || !HeroTargets.canHarm(p, target)) {
			Vision.say(p, "message.projecthero.vision.no_target", ChatFormatting.GRAY);
			return false;
		}
		if (!Vision.spend(p, VisionConfig.STRIKE_COST)) {
			return false;
		}
		anim(p, VisionState.ANIM_REACH);
		strikeHit(p, target);
		if (target.isAlive() && grippable(p, target)) {
			setHeld(p, run(p), target);
		}
		Vision.startCooldown(p, VisionAbilityManager.STRIKE, VisionConfig.STRIKE_COOLDOWN);
		return true;
	}

	/** His hand phases in and re-solidifies: 14 that ignores armour (indirect magic, his), and a 2 s stun. Public for the tests. */
	public static boolean strikeHit(ServerPlayer p, LivingEntity target) {
		boolean hit = Vision.hit(p, target, VisionConfig.STRIKE_DAMAGE, p.damageSources().indirectMagic(p, p));
		if (hit) {
			stun(target, VisionConfig.STRIKE_STUN_TICKS);
		}
		ServerLevel level = (ServerLevel) p.level();
		Vec3 at = target.position().add(0, target.getBbHeight() * 0.6, 0);
		level.sendParticles(Vision.dust(Vision.GOLD, 1.0f), at.x, at.y, at.z, 16, 0.2, 0.3, 0.2, 0.0);
		level.sendParticles(ParticleTypes.ENCHANTED_HIT, at.x, at.y, at.z, 10, 0.2, 0.3, 0.2, 0.2);
		Vision.sound(level, at, SoundEvents.ILLUSIONER_CAST_SPELL, 0.5f, 1.6f);
		Vision.sound(level, at, SoundEvents.PLAYER_ATTACK_CRIT, 0.8f, 0.6f);
		return hit;
	}

	/** Dazed: Slowness VII and Weakness III, and a mob forgets where it was walking. */
	static void stun(LivingEntity target, int ticks) {
		target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 6, false, true));
		target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 2, false, true));
		if (target instanceof Mob mob) {
			mob.getNavigation().stop();
		}
	}

	// ================================================================ Z: Mind Control

	static boolean mindControl(ServerPlayer p) {
		LivingEntity target = lookTarget(p, VisionConfig.MIND_RANGE, 0.8);
		if (target == null) {
			Vision.say(p, "message.projecthero.vision.no_target", ChatFormatting.GRAY);
			return false;
		}
		if (!VisionMind.controllable(p, target)) {
			Vision.say(p, "message.projecthero.vision.mind_resisted", ChatFormatting.GRAY);
			return false;
		}
		if (!Vision.spend(p, VisionConfig.MIND_COST)) {
			return false;
		}
		Run r = run(p);
		freeMind(r);
		r.mind = (Mob) target;
		r.mindUntil = Vision.now(p) + VisionConfig.MIND_TICKS;
		VisionMind.take(p, r.mind);
		anim(p, VisionState.ANIM_MIND);
		ServerLevel level = p.serverLevel();
		Vec3 from = Vision.stonePos(p);
		Vec3 to = target.getEyePosition();
		for (int i = 0; i <= 20; i++) {
			Vec3 at = from.lerp(to, i / 20.0).add(0, Math.sin(i / 20.0 * Math.PI) * 0.4, 0);
			level.sendParticles(Vision.dust(Vision.GOLD, 0.8f), at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.0);
		}
		Vision.sound(p, SoundEvents.ILLUSIONER_CAST_SPELL, 0.6f, 1.3f);
		Vision.sound(level, to, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 0.7f);
		Vision.startCooldown(p, VisionAbilityManager.MIND, VisionConfig.MIND_COOLDOWN);
		return true;
	}

	/** Who fights for him, or null. */
	public static Mob controlled(ServerPlayer p) {
		Run r = RUNS.get(p.getUUID());
		return r == null ? null : r.mind;
	}

	private static void freeMind(Run r) {
		if (r.mind != null) {
			VisionMind.free(r.mind);
			r.mind = null;
		}
	}

	private static void tickMind(ServerPlayer p, Run r, long now) {
		if (r.mind == null) {
			return;
		}
		if (!r.mind.isAlive() || r.mind.isRemoved() || r.mind.level() != p.level() || now >= r.mindUntil) {
			freeMind(r);
			return;
		}
		VisionMind.tick(p, r.mind);
	}

	// ================================================================ C: Entomb

	static boolean entomb(ServerPlayer p) {
		LivingEntity target = lookTarget(p, VisionConfig.ENTOMB_RANGE, 0.8);
		if (target == null) {
			Vision.say(p, "message.projecthero.vision.no_target", ChatFormatting.GRAY);
			return false;
		}
		if (!VisionEntomb.entombable(p, target)) {
			Vision.say(p, "message.projecthero.vision.entomb_refused", ChatFormatting.GRAY);
			return false;
		}
		if (!Vision.spend(p, VisionConfig.ENTOMB_COST)) {
			return false;
		}
		Run r = run(p);
		releaseEntombed(r);
		anim(p, VisionState.ANIM_ENTOMB);
		Vision.hit(p, target, VisionConfig.ENTOMB_DAMAGE);
		if (target.isAlive()) {
			r.entombed = target;
			r.entombAt = target.position();
			r.entombStart = Vision.now(p);
			VisionEntomb.sink(target);
			stun(target, VisionEntomb.ticksFor(target));
		}
		Vision.sound(p.serverLevel(), target.position(), SoundEvents.ROOTED_DIRT_BREAK, 1.2f, 0.6f);
		Vision.sound(p.serverLevel(), target.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.6f, 0.7f);
		Vision.startCooldown(p, VisionAbilityManager.ENTOMB, VisionConfig.ENTOMB_COOLDOWN);
		return true;
	}

	private static void releaseEntombed(Run r) {
		if (r.entombed != null) {
			VisionEntomb.raise(r.entombed);
			r.entombed = null;
		}
	}

	private static void tickEntombed(Run r, long now) {
		LivingEntity t = r.entombed;
		if (t == null) {
			return;
		}
		if (t.isRemoved()) {
			r.entombed = null; // unloaded: its saved height puts it back on top when it loads
		} else if (!t.isAlive() || now - r.entombStart >= VisionEntomb.ticksFor(t)) {
			releaseEntombed(r);
		} else {
			VisionEntomb.hold(t, r.entombAt, (int) (now - r.entombStart));
		}
	}

	// ================================================================ V: Phase Veil

	static boolean veil(ServerPlayer p) {
		if (!Vision.spend(p, VisionConfig.VEIL_COST)) {
			return false;
		}
		anim(p, VisionState.ANIM_VEIL);
		VisionVeil.cast(p);
		Vision.startCooldown(p, VisionAbilityManager.VEIL, VisionConfig.VEIL_COOLDOWN);
		return true;
	}

	// ================================================================ Shift+Z: Mind Stone Unleashed

	static boolean unleash(ServerPlayer p) {
		if (!Vision.spend(p, VisionConfig.UNLEASH_COST)) {
			return false;
		}
		stopBeam(p);
		Run r = run(p);
		Vec3 up = p.position().add(0, p.onGround() ? 0.8 : 0.0, 0);
		r.anchor = p.level().noCollision(p, p.getBoundingBox().move(up.subtract(p.position()))) ? up : p.position();
		VisionState n = Vision.state(p).copy();
		n.unleash = true;
		n.unleashStart = Vision.now(p);
		Vision.save(p, n);
		ServerLevel level = (ServerLevel) p.level();
		Vision.sound(level, p.position(), SoundEvents.BEACON_ACTIVATE, 0.7f, 0.6f);
		Vision.sound(level, p.position(), SoundEvents.WARDEN_SONIC_CHARGE, 0.35f, 1.6f);
		return true;
	}

	private static void tickUnleash(ServerPlayer p, Run r, long now) {
		VisionState s = Vision.state(p);
		if (!s.unleash) {
			return;
		}
		long age = now - s.unleashStart;
		boolean locked = BeamClash.locked(p);
		if (locked) {
			// v0.17.5: locked in a clash -- no drain, damage or timer (the start slides forward a tick; he stays rooted)
			VisionState n = s.copy();
			n.unleashStart = s.unleashStart + 1;
			Vision.save(p, n);
		} else if (age >= VisionConfig.UNLEASH_TICKS) {
			endUnleash(p, r);
			return;
		}
		// rooted in the air: he can look around to sweep it
		if (r.anchor != null) {
			if (p.position().distanceToSqr(r.anchor) > 0.25) {
				p.teleportTo(r.anchor.x, r.anchor.y, r.anchor.z);
			}
			p.setDeltaMovement(Vec3.ZERO);
			p.hurtMarked = true;
			p.resetFallDistance();
		}
		Vec3 from = Vision.stonePos(p);
		Vec3 look = p.getLookAngle();
		BeamClash.report(p, from, look, VisionConfig.UNLEASH_RANGE, 2.5f, Vision.GOLD);
		if (locked) {
			return;
		}
		ServerLevel level = (ServerLevel) p.level();
		Vec3 end = beamEnd(p, from, look, VisionConfig.UNLEASH_RANGE);
		if (!BeamClash.inClash(p)) {
			unleashTick(p, from, end); // v0.17.7: each creature on its own clock (EyeBeamHits)
		}
		if (age == VisionConfig.UNLEASH_TICKS - VisionConfig.UNLEASH_FINISH_TICKS) {
			anim(p, VisionState.ANIM_FINISH);
			Vision.sound(level, from, SoundEvents.WARDEN_SONIC_CHARGE, 0.5f, 2.0f);
		}
		if (age == VisionConfig.UNLEASH_TICKS - 1) {
			unleashBlast(p, end);
		}
		if (age % 2 == 0) {
			level.sendParticles(Vision.dust(Vision.GOLD, 2.2f), end.x, end.y, end.z, 8, 0.5, 0.5, 0.5, 0.0);
			level.sendParticles(ParticleTypes.END_ROD, end.x, end.y, end.z, 3, 0.3, 0.3, 0.3, 0.05);
		}
		if (age % 10 == 0) {
			Vision.sound(level, from, SoundEvents.BEACON_AMBIENT, 0.8f, 1.2f);
		}
	}

	/** One sweep of the wide beam: 7 to everything within 1.6 blocks of its line. Public for the tests. Returns how many it hit. */
	/** v0.17.7: a creature the Unleashed beam touches is hit at once, then every UNLEASH_HIT_INTERVAL ticks while it stays in it. */
	static int unleashTick(ServerPlayer p, Vec3 from, Vec3 end) {
		int n = 0;
		for (LivingEntity e : along(p, from, end, VisionConfig.UNLEASH_RADIUS)) {
			if (com.projecthero.mod.hero.power.EyeBeamHits.due(p, "mind_stone_unleashed", e, VisionConfig.UNLEASH_HIT_INTERVAL)
					&& Vision.hit(p, e, VisionConfig.UNLEASH_DAMAGE)) {
				n++;
			}
		}
		return n;
	}

	public static int unleashHit(ServerPlayer p, Vec3 from, Vec3 end) {
		int n = 0;
		for (LivingEntity e : along(p, from, end, VisionConfig.UNLEASH_RADIUS)) {
			if (Vision.hit(p, e, VisionConfig.UNLEASH_DAMAGE)) {
				n++;
			}
		}
		return n;
	}

	/** The finish: 30 to everything within 5 blocks of where the beam points, less toward the edge. No blocks are harmed. */
	public static int unleashBlast(ServerPlayer p, Vec3 at) {
		ServerLevel level = p.serverLevel();
		double rad = VisionConfig.UNLEASH_BLAST_RADIUS;
		int n = 0;
		for (LivingEntity e : HeroTargets.harmable(level, p, new AABB(at, at).inflate(rad))) {
			double d = e.getBoundingBox().getCenter().distanceTo(at);
			if (d > rad + 0.5) {
				continue;
			}
			e.invulnerableTime = 0;
			if (Vision.hit(p, e, VisionConfig.UNLEASH_BLAST_DAMAGE * (float) (1.0 - 0.5 * Math.min(1.0, d / rad)))) {
				n++;
			}
			Vec3 out = e.position().subtract(at);
			Vec3 h = out.horizontalDistanceSqr() < 1.0e-4 ? Vec3.ZERO : new Vec3(out.x, 0, out.z).normalize();
			e.push(h.x * 1.2, 0.6, h.z * 1.2);
			e.hurtMarked = true;
		}
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 2, 0.5, 0.5, 0.5, 0);
		level.sendParticles(Vision.dust(Vision.GOLD, 3.0f), at.x, at.y, at.z, 90, rad * 0.4, rad * 0.3, rad * 0.4, 0.0);
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 60, 0.4, 0.4, 0.4, 0.45);
		Vision.sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 0.8f);
		shake(p, 0.8f, 12, 24);
		return n;
	}

	static void endUnleash(ServerPlayer p, Run r) {
		r.anchor = null;
		VisionState n = Vision.state(p).copy();
		n.unleash = false;
		n.unleashStart = 0L;
		Vision.save(p, n);
		Vision.startCooldown(p, VisionAbilityManager.UNLEASH, VisionConfig.UNLEASH_COOLDOWN);
		Vision.sound(p, SoundEvents.BEACON_DEACTIVATE, 0.6f, 0.8f);
	}

	// ================================================================ X: Phase Dash

	static boolean dash(ServerPlayer p) {
		if (!Vision.spend(p, VisionConfig.DASH_COST)) {
			return false;
		}
		Run r = run(p);
		anim(p, VisionState.ANIM_DASH);
		r.dashDir = p.getLookAngle().normalize();
		r.dashLeft = VisionConfig.DASH_TICKS;
		VisionState n = Vision.state(p).copy();
		n.dashUntil = Vision.now(p) + VisionConfig.DASH_IFRAMES;
		Vision.save(p, n);
		Vision.startCooldown(p, VisionAbilityManager.DASH, VisionConfig.DASH_COOLDOWN);
		Vision.sound(p, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.5f, 1.6f);
		return true;
	}

	/** Blocks a tick: 10 blocks over the dash. */
	public static double dashStep() {
		return VisionConfig.DASH_DISTANCE / VisionConfig.DASH_TICKS;
	}

	private static void tickDash(ServerPlayer p, Run r) {
		if (r.dashLeft <= 0) {
			return;
		}
		r.dashLeft--;
		p.setDeltaMovement(r.dashDir.scale(r.dashLeft > 0 ? dashStep() : 0.35));
		p.hurtMarked = true;
		p.resetFallDistance();
		ServerLevel level = (ServerLevel) p.level();
		Vec3 c = p.position().add(0, 1.0, 0);
		level.sendParticles(Vision.dust(Vision.GOLD, 1.3f), c.x, c.y, c.z, 6, 0.3, 0.5, 0.3, 0.0);
		level.sendParticles(Vision.dust(Vision.GREEN, 1.0f), c.x, c.y, c.z, 3, 0.3, 0.5, 0.3, 0.0);
	}

	// ================================================================ Shift+X: Density Dive

	static boolean dive(ServerPlayer p) {
		LivingEntity target = lookTarget(p, VisionConfig.DIVE_RANGE, 1.5);
		if (target != null && !HeroTargets.canHarm(p, target)) {
			target = null;
		}
		if (!Vision.spend(p, VisionConfig.DIVE_COST)) {
			return false;
		}
		Run r = run(p);
		anim(p, VisionState.ANIM_DIVE);
		r.diveTicks = 0;
		r.diveTarget = null;
		long now = Vision.now(p);
		int maxTicks;
		if (target != null) {
			r.diveMode = DIVE_TARGET;
			r.diveTarget = target;
			r.diveDir = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(p.position().add(0, 0.9, 0)).normalize();
			maxTicks = VisionConfig.DIVE_MAX_TICKS;
		} else if (airBelow(p) >= VisionConfig.METEOR_MIN_HEIGHT) {
			r.diveMode = DIVE_METEOR;
			r.diveDir = new Vec3(0, -1, 0);
			r.meteorStartY = p.getY();
			maxTicks = VisionConfig.METEOR_MAX_TICKS;
		} else {
			r.diveMode = DIVE_RUSH;
			Vec3 look = p.getLookAngle();
			Vec3 flat = new Vec3(look.x, 0, look.z);
			r.diveDir = flat.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0, p.getYRot()) : flat.normalize();
			maxTicks = VisionConfig.RUSH_TICKS;
		}
		VisionState n = Vision.state(p).copy();
		n.diveUntil = now + maxTicks + 2;
		if (r.diveMode == DIVE_TARGET) {
			n.dashUntil = now + maxTicks + 4; // phased the whole way: straight through it
		}
		Vision.save(p, n);
		Vision.startCooldown(p, VisionAbilityManager.DIVE, VisionConfig.DIVE_COOLDOWN);
		Vision.sound(p, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.6f, 0.8f);
		Vision.sound(p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.3f, 0.7f);
		return true;
	}

	/** Blocks of air under his feet (up to 64). */
	static double airBelow(ServerPlayer p) {
		Vec3 from = p.position();
		Vec3 to = from.add(0, -64, 0);
		BlockHitResult bhr = p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
		return bhr.getType() == HitResult.Type.MISS ? 64.0 : from.y - bhr.getLocation().y;
	}

	private static void tickDive(ServerPlayer p, Run r) {
		if (r.diveMode == DIVE_NONE) {
			return;
		}
		r.diveTicks++;
		ServerLevel level = (ServerLevel) p.level();
		Vec3 c = p.position().add(0, 1.0, 0);
		level.sendParticles(Vision.dust(Vision.GOLD, 1.6f), c.x, c.y, c.z, 8, 0.3, 0.5, 0.3, 0.0);
		p.resetFallDistance();
		switch (r.diveMode) {
			case DIVE_TARGET -> {
				LivingEntity t = r.diveTarget;
				if (t == null || !t.isAlive() || t.level() != p.level()) {
					r.diveMode = DIVE_NONE;
					p.setDeltaMovement(Vec3.ZERO);
					p.hurtMarked = true;
					return;
				}
				Vec3 aim = t.position().add(0, t.getBbHeight() * 0.5, 0);
				Vec3 me = p.position().add(0, 0.9, 0);
				Vec3 to = aim.subtract(me);
				double dist = to.length();
				if (dist < 1.4 || r.diveTicks > VisionConfig.DIVE_MAX_TICKS) {
					diveThrough(p, t);
					return;
				}
				r.diveDir = to.normalize();
				p.setDeltaMovement(r.diveDir.scale(Math.min(VisionConfig.DIVE_SPEED, dist)));
				p.hurtMarked = true;
			}
			case DIVE_METEOR -> {
				p.setDeltaMovement(0, -VisionConfig.METEOR_SPEED, 0);
				p.hurtMarked = true;
				level.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 2, 0.2, 0.3, 0.2, 0.01);
				if ((r.diveTicks > 1 && (p.onGround() || p.verticalCollision)) || r.diveTicks > VisionConfig.METEOR_MAX_TICKS) {
					meteorImpact(p, r.meteorStartY - p.getY());
				}
			}
			case DIVE_RUSH -> {
				p.setDeltaMovement(r.diveDir.scale(VisionConfig.RUSH_SPEED).add(0, p.getDeltaMovement().y * 0.5, 0));
				p.hurtMarked = true;
				for (LivingEntity e : HeroTargets.harmable(level, p, p.getBoundingBox().inflate(0.8))) {
					if (e != p && !(e instanceof ArmorStand)) {
						diveThrough(p, e);
						return;
					}
				}
				if (r.diveTicks > VisionConfig.RUSH_TICKS || p.horizontalCollision) {
					r.diveMode = DIVE_NONE;
					p.setDeltaMovement(r.diveDir.scale(0.3));
					p.hurtMarked = true;
				}
			}
			default -> r.diveMode = DIVE_NONE;
		}
	}

	/**
	 * He re-solidifies inside the creature: 22, a launch along his path and a 1 s stun; he ends 2.5 blocks past it (if there's room)
	 * facing it. Public for the tests.
	 */
	public static boolean diveThrough(ServerPlayer p, LivingEntity t) {
		Run r = run(p);
		r.diveMode = DIVE_NONE;
		r.diveTarget = null;
		Vec3 dir = r.diveDir.lengthSqr() < 1.0e-4 ? p.getLookAngle() : r.diveDir;
		Vec3 flat = new Vec3(dir.x, 0, dir.z);
		flat = flat.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0, p.getYRot()) : flat.normalize();
		boolean hit = Vision.hit(p, t, VisionConfig.DIVE_DAMAGE);
		if (hit) {
			double resist = Mth.clamp(1.0 - t.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE), 0.2, 1.0);
			t.push(flat.x * VisionConfig.DIVE_KNOCKBACK * resist, 0.45, flat.z * VisionConfig.DIVE_KNOCKBACK * resist);
			t.hurtMarked = true;
			stun(t, VisionConfig.DIVE_STUN_TICKS);
		}
		// out the other side, facing it
		Vec3 behind = t.position().add(flat.scale(VisionConfig.DIVE_BEHIND + t.getBbWidth() * 0.5));
		AABB box = p.getBoundingBox().move(behind.subtract(p.position()));
		ServerLevel level = (ServerLevel) p.level();
		if (level.noCollision(p, box)) {
			float yaw = (float) (Mth.atan2(-flat.x, flat.z) * Mth.RAD_TO_DEG) + 180f;
			p.teleportTo(level, behind.x, behind.y, behind.z, yaw, p.getXRot());
		}
		p.setDeltaMovement(Vec3.ZERO);
		p.hurtMarked = true;
		VisionState n = Vision.state(p).copy();
		n.diveUntil = Vision.now(p) + 3;
		n.dashUntil = Math.min(n.dashUntil, Vision.now(p) + 3);
		Vision.save(p, n);
		Vec3 at = t.position().add(0, t.getBbHeight() * 0.5, 0);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(Vision.dust(Vision.GOLD, 2.0f), at.x, at.y, at.z, 30, 0.4, 0.5, 0.4, 0.0);
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 12, 0.3, 0.3, 0.3, 0.15);
		Vision.sound(level, at, SoundEvents.ANVIL_LAND, 0.4f, 0.5f);
		Vision.sound(level, at, SoundEvents.PLAYER_ATTACK_CRIT, 1.0f, 0.6f);
		return hit;
	}

	/** The meteor drop lands: 14 + 0.6 a block fallen (up to +16) in 4.5 blocks, everything knocked up. Public for the tests. */
	public static int meteorImpact(ServerPlayer p, double fallen) {
		Run r = run(p);
		r.diveMode = DIVE_NONE;
		ServerLevel level = (ServerLevel) p.level();
		Vec3 c = p.position();
		float damage = meteorDamage(fallen);
		double rad = VisionConfig.METEOR_RADIUS;
		int n = 0;
		for (LivingEntity e : HeroTargets.harmable(level, p, new AABB(c, c).inflate(rad))) {
			if (e == p || e instanceof ArmorStand || e.distanceToSqr(c) > (rad + 0.5) * (rad + 0.5)) {
				continue;
			}
			if (Vision.hit(p, e, damage)) {
				n++;
			}
			Vec3 out = e.position().subtract(c);
			Vec3 h = out.horizontalDistanceSqr() < 1.0e-4 ? Vec3.ZERO : new Vec3(out.x, 0, out.z).normalize();
			e.push(h.x * 0.8, 0.85, h.z * 0.8);
			e.hurtMarked = true;
		}
		p.setDeltaMovement(Vec3.ZERO);
		p.hurtMarked = true;
		VisionState s = Vision.state(p).copy();
		s.diveUntil = Vision.now(p) + 3;
		Vision.save(p, s);
		anim(p, VisionState.ANIM_LAND);
		shake(p, 0.9f, 10, 16);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.3, c.z, 1, 0, 0, 0, 0);
		level.sendParticles(Vision.dust(Vision.GOLD, 2.4f), c.x, c.y + 0.4, c.z, 60, 2.0, 0.4, 2.0, 0.0);
		level.sendParticles(ParticleTypes.CRIT, c.x, c.y + 0.2, c.z, 40, 2.0, 0.2, 2.0, 0.3);
		Vision.sound(level, c, SoundEvents.GENERIC_EXPLODE.value(), 0.5f, 0.7f);
		Vision.sound(level, c, SoundEvents.ANVIL_LAND, 0.5f, 0.4f);
		return n;
	}

	public static float meteorDamage(double fallen) {
		return VisionConfig.METEOR_DAMAGE + Math.min(VisionConfig.METEOR_BONUS_MAX, (float) Math.max(0.0, fallen) * VisionConfig.METEOR_PER_BLOCK);
	}

	// ================================================================ the creature on his arm (Phase Strike)

	/** What he is holding up, or null. */
	public static LivingEntity gripped(ServerPlayer p) {
		Run r = RUNS.get(p.getUUID());
		return r == null ? null : r.gripped;
	}

	/** Not a boss, not a player, up to 120 health. */
	public static boolean grippable(ServerPlayer p, LivingEntity t) {
		return !(t instanceof net.minecraft.world.entity.player.Player) && !VisionMind.isBoss(t) && t.getMaxHealth() <= VisionConfig.HOLD_MAX_HEALTH
				&& !t.isPassenger() && !VisionEntomb.entombed(t) && HeroTargets.canHarm(p, t) && t.getBbHeight() <= 3.5f;
	}

	private static void setHeld(ServerPlayer p, Run r, LivingEntity t) {
		r.gripped = t;
		VisionState n = Vision.state(p).copy();
		if (t == null) {
			n.marks.remove(VisionState.HELD);
		} else {
			r.gripStart = Vision.now(p);
			n.marks.put(VisionState.HELD, (long) t.getId() + 1);
		}
		Vision.save(p, n);
	}

	private static void holdGripped(ServerPlayer p, Run r, long now) {
		LivingEntity t = r.gripped;
		if (t == null) {
			return;
		}
		if (!t.isAlive() || t.isRemoved() || t.level() != p.level() || t.distanceToSqr(p) > 100 || now - r.gripStart > VisionConfig.HOLD_MAX_TICKS) {
			dropGripped(p, r);
			return;
		}
		Vec3 look = p.getLookAngle();
		Vec3 flat = new Vec3(look.x, 0, look.z);
		flat = flat.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : flat.normalize();
		double up = Math.min(1.0, (now - r.gripStart) / 8.0) * 0.7;
		Vec3 at = p.position().add(flat.scale(1.0 + t.getBbWidth() * 0.5)).add(0, up, 0);
		t.setPos(at.x, at.y, at.z);
		t.setDeltaMovement(Vec3.ZERO);
		t.resetFallDistance();
		t.hurtMarked = true;
		if (now % 4 == 0) {
			((ServerLevel) p.level()).sendParticles(Vision.dust(Vision.GOLD, 0.8f), t.getX(), t.getY() + t.getBbHeight() * 0.6, t.getZ(), 3, 0.15,
					0.2, 0.15, 0.0);
		}
	}

	/** G while holding: thrown along his look; it takes 10 when it hits something in the next 2 s, and so does what it hits. */
	static boolean hurl(ServerPlayer p, Run r) {
		LivingEntity t = r.gripped;
		setHeld(p, r, null);
		anim(p, VisionState.ANIM_THROW);
		t.setDeltaMovement(p.getLookAngle().scale(VisionConfig.HOLD_THROW_SPEED).add(0, 0.25, 0));
		t.hurtMarked = true;
		t.resetFallDistance();
		r.thrown = t;
		r.thrownUntil = Vision.now(p) + VisionConfig.HOLD_IMPACT_TICKS;
		Vision.startCooldown(p, VisionAbilityManager.PUNCH, VisionConfig.PUNCH_COOLDOWN);
		Vision.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 0.7f);
		return true;
	}

	/** R while holding: the Mind Stone goes off in its face, 22 and a launch. */
	static boolean pointBlank(ServerPlayer p, Run r) {
		if (!Vision.spend(p, VisionConfig.HOLD_BLAST_COST)) {
			return false;
		}
		LivingEntity t = r.gripped;
		setHeld(p, r, null);
		anim(p, VisionState.ANIM_BLAST);
		t.invulnerableTime = 0;
		Vision.hit(p, t, VisionConfig.HOLD_BLAST_DAMAGE);
		Vec3 look = p.getLookAngle();
		t.setDeltaMovement(look.x * 1.5, 0.35, look.z * 1.5);
		t.hurtMarked = true;
		ServerLevel level = p.serverLevel();
		Vec3 at = t.position().add(0, t.getBbHeight() * 0.7, 0);
		level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(Vision.dust(Vision.GOLD, 1.8f), at.x, at.y, at.z, 30, 0.3, 0.3, 0.3, 0.0);
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 16, 0.2, 0.2, 0.2, 0.2);
		Vision.sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 0.4f, 1.6f);
		Vision.sound(level, at, SoundEvents.BEACON_DEACTIVATE, 0.5f, 2.0f);
		Vision.startCooldown(p, VisionAbilityManager.BEAM, VisionConfig.BEAM_COOLDOWN);
		return true;
	}

	private static void dropGripped(ServerPlayer p, Run r) {
		LivingEntity t = r.gripped;
		if (t == null) {
			return;
		}
		setHeld(p, r, null);
		if (t.isAlive()) {
			t.setDeltaMovement(Vec3.ZERO);
			t.hurtMarked = true;
		}
	}

	private static void tickThrown(ServerPlayer p, Run r, long now) {
		LivingEntity t = r.thrown;
		if (t == null) {
			return;
		}
		if (!t.isAlive() || t.isRemoved() || t.level() != p.level() || now > r.thrownUntil) {
			r.thrown = null;
			return;
		}
		boolean struck = t.horizontalCollision || (now - (r.thrownUntil - VisionConfig.HOLD_IMPACT_TICKS) > 3 && (t.verticalCollision || t.onGround()));
		LivingEntity other = null;
		for (LivingEntity e : HeroTargets.harmable(p.level(), p, t.getBoundingBox().inflate(0.3))) {
			if (e != p && e != t && !(e instanceof ArmorStand)) {
				other = e;
				break;
			}
		}
		if (!struck && other == null) {
			return;
		}
		r.thrown = null;
		Vision.hit(p, t, VisionConfig.HOLD_IMPACT_DAMAGE);
		if (other != null) {
			Vision.hit(p, other, VisionConfig.HOLD_IMPACT_DAMAGE);
		}
		ServerLevel level = (ServerLevel) p.level();
		level.sendParticles(ParticleTypes.CRIT, t.getX(), t.getY() + t.getBbHeight() * 0.5, t.getZ(), 14, 0.3, 0.4, 0.3, 0.1);
		Vision.sound(level, t.position(), SoundEvents.GENERIC_SMALL_FALL, 1.0f, 0.6f);
	}

	// ================================================================ shared

	/** The creature under his crosshair within {@code reach} (picked with {@code inflate} of slack). */
	static LivingEntity lookTarget(ServerPlayer p, double reach, double inflate) {
		Vec3 eye = p.getEyePosition();
		Vec3 to = eye.add(p.getLookAngle().scale(reach));
		BlockHitResult bhr = p.level().clip(new ClipContext(eye, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 end = bhr.getType() == HitResult.Type.MISS ? to : bhr.getLocation();
		EntityHitResult ehr = ProjectileUtil.getEntityHitResult(p, eye, end, new AABB(eye, end).inflate(inflate + 1.0),
				e -> e != p && e.isPickable() && e instanceof LivingEntity && !(e instanceof ArmorStand) && !e.isSpectator()
						&& e.getBoundingBox().inflate(inflate).clip(eye, end).isPresent(),
				eye.distanceToSqr(end));
		if (ehr != null && ehr.getEntity() instanceof LivingEntity le) {
			return le;
		}
		// the pick grows boxes by the entity's own pick radius only: try again with the slack
		LivingEntity best = null;
		double bestD = Double.MAX_VALUE;
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(inflate + 1.0),
				e -> e != p && e.isAlive() && !(e instanceof ArmorStand) && !e.isSpectator())) {
			var hit = e.getBoundingBox().inflate(inflate).clip(eye, end);
			if (hit.isPresent() && eye.distanceToSqr(hit.get()) < bestD) {
				bestD = eye.distanceToSqr(hit.get());
				best = e;
			}
		}
		return best;
	}

	/** Per tick for every Vision. */
	static void tick(ServerPlayer p) {
		Run r = run(p);
		long now = Vision.now(p);
		tickDash(p, r);
		tickDive(p, r);
		tickPunched(p, r, now);
		holdGripped(p, r, now);
		tickThrown(p, r, now);
		tickBeam(p, r, now);
		tickLance(p, now);
		tickUnleash(p, r, now);
		tickMind(p, r, now);
		tickEntombed(r, now);
		tickQuake(p, r);
		VisionVeil.tick(p);
	}

	/** Diamond Density: a landing from 2.5 blocks or more shakes the ground (the meteor drop has its own impact). */
	private static void tickQuake(ServerPlayer p, Run r) {
		if (!Vision.dense(p) || r.diveMode != DIVE_NONE || p.isInWater() || p.getAbilities().flying) {
			r.fallTop = Double.NaN;
			return;
		}
		if (!p.onGround()) {
			r.fallTop = Double.isNaN(r.fallTop) ? p.getY() : Math.max(r.fallTop, p.getY());
			return;
		}
		double fell = Double.isNaN(r.fallTop) ? 0.0 : r.fallTop - p.getY();
		r.fallTop = Double.NaN;
		if (fell >= VisionConfig.QUAKE_MIN_FALL) {
			quake(p, fell);
		}
	}

	public static float quakeDamage(double fell) {
		return (float) Math.min(VisionConfig.QUAKE_MAX_DAMAGE, VisionConfig.QUAKE_DAMAGE + VisionConfig.QUAKE_PER_BLOCK * Math.max(0.0, fell));
	}

	/** Public for the tests. Returns how many it hit. */
	public static int quake(ServerPlayer p, double fell) {
		ServerLevel level = p.serverLevel();
		Vec3 c = p.position();
		double rad = VisionConfig.QUAKE_RADIUS;
		int n = 0;
		for (LivingEntity e : HeroTargets.harmable(level, p, new AABB(c, c).inflate(rad, 1.5, rad))) {
			if (e.onGround() && e.distanceToSqr(c) <= rad * rad && Vision.hit(p, e, quakeDamage(fell))) {
				e.push(0, 0.5, 0);
				e.hurtMarked = true;
				n++;
			}
		}
		anim(p, VisionState.ANIM_LAND);
		var ground = level.getBlockState(p.getOnPos());
		if (!ground.isAir()) {
			level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, ground), c.x, c.y + 0.1, c.z, 80, rad * 0.45, 0.1,
					rad * 0.45, 0.2);
		}
		Vision.sound(level, c, SoundEvents.ANVIL_LAND, 0.4f, 0.4f);
		Vision.sound(level, c, SoundEvents.GENERIC_EXPLODE.value(), 0.4f, 0.6f);
		shake(p, 0.7f, 8, 14);
		return n;
	}
}
