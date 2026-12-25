package com.projecthero.mod.ghostrider;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ghostrider.data.GhostRiderState;
import com.projecthero.mod.ghostrider.network.GhostRiderFxPayload;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.squad.Squads;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: everything Ghost Rider does with the chain.
 * <ul>
 *   <li><b>Chain Combo</b> (R): three lashes and an overhead slam that splits the ground.</li>
 *   <li><b>Chain Hook</b> (G): catches what he looks at. G again hauls it overhead: let go = slam, keep holding = swing it round him
 *       into others, let go = throw. What is too big to drag (bosses, planted things) he pulls himself to instead.</li>
 *   <li><b>Chain Cyclone</b> (Shift+G): drags everything in, then bursts.</li>
 *   <li><b>Chain Guard</b> (hold C): stops shots from the front; one caught in the first moments flies back.</li>
 * </ul>
 * A hooked creature is only ever moved (position or velocity), nothing on it is changed, so whatever ends the hook -- death, logout, a
 * dimension change, distance, a restart -- leaves it exactly as it was. Another player is only ever pushed by velocity, briefly.
 */
public final class GhostRiderChain {
	private static final class Combo {
		/** Swung from the saddle: step 0 = to the right, 1 = to the left. */
		boolean ride;
		final Set<Integer> hit = new HashSet<>();
		int step;
		long at;
		boolean landed;
		boolean buffered;
	}

	private static final class Hook {
		final LivingEntity target;
		final boolean planted;
		final long caughtAt;
		int mode = GhostRiderState.HOOK_HELD;
		long modeAt;
		boolean down;
		Vec3 lastFree;
		int lostSight;
		double angle;
		/** Entity id -> when the swung body may hit it again. */
		final Map<Integer, Long> struck = new HashMap<>();

		Hook(LivingEntity target, boolean planted, long now) {
			this.target = target;
			this.planted = planted;
			this.caughtAt = now;
			this.modeAt = now;
			this.lastFree = target.position();
		}
	}

	private static final class Thrown {
		final LivingEntity body;
		final long at;
		final Set<Integer> hit = new HashSet<>();

		Thrown(LivingEntity body, long at) {
			this.body = body;
			this.at = at;
		}
	}

	private static final class Guard {
		final long at;
		boolean released;
		boolean perfect;

		Guard(long at) {
			this.at = at;
		}
	}

	private static final Map<UUID, Combo> COMBOS = new ConcurrentHashMap<>();
	private static final Map<UUID, Hook> HOOKS = new ConcurrentHashMap<>();
	private static final Map<UUID, Thrown> THROWN = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> CYCLONES = new ConcurrentHashMap<>();
	private static final Map<UUID, Guard> GUARDS = new ConcurrentHashMap<>();

	private GhostRiderChain() {
	}

	static void clearSessionState() {
		COMBOS.clear();
		HOOKS.clear();
		THROWN.clear();
		CYCLONES.clear();
		GUARDS.clear();
	}

	/** Ends every chain move at once and lets go of whatever is on the hook. */
	static void clear(ServerPlayer p) {
		UUID id = p.getUUID();
		COMBOS.remove(id);
		CYCLONES.remove(id);
		GUARDS.remove(id);
		THROWN.remove(id);
		Hook h = HOOKS.remove(id);
		if (h != null) {
			setDown(h);
		}
	}

	public static boolean hooked(ServerPlayer p) {
		return HOOKS.containsKey(p.getUUID());
	}

	/** Who is on his chain (tests), or null. */
	public static LivingEntity hookTarget(ServerPlayer p) {
		Hook h = HOOKS.get(p.getUUID());
		return h == null ? null : h.target;
	}

	/** User: "Only transformed". Without the whole chain ({@link GhostRiderChainWear#ready}) none of its moves start: no cost, no cooldown, no swing. */
	private static boolean noChain(ServerPlayer p) {
		if (GhostRiderChainWear.ready(GhostRider.state(p), p.level().getGameTime())) {
			return false;
		}
		needsSpirit(p);
		return true;
	}

	/** Tells a human why (not somebody who is changing already). */
	static void needsSpirit(ServerPlayer p) {
		if (!GhostRider.transformed(p) && GhostRider.canAct(p)) {
			GhostRider.say(p, "message.projecthero.ghost_rider.not_transformed", ChatFormatting.GRAY);
		}
	}

	/** The chain is doing something else. */
	static boolean busy(ServerPlayer p) {
		UUID id = p.getUUID();
		return HOOKS.containsKey(id) || CYCLONES.containsKey(id) || GUARDS.containsKey(id) || GhostRider.state(p).stareTarget != -1;
	}

	// ================================================================ R: Chain Combo

	/** Which lash comes next (0..3); tests. */
	public static int comboStep(ServerPlayer p) {
		Combo c = COMBOS.get(p.getUUID());
		return c == null ? 0 : c.step;
	}

	static void dropCombo(ServerPlayer p) {
		COMBOS.remove(p.getUUID());
	}

	public static void lash(ServerPlayer p) {
		if (!GhostRiderChainWear.ready(GhostRider.state(p), p.level().getGameTime())) {
			return; // (R is also the breath, which a human has: a short tap tells him, GhostRiderFire#releaseR)
		}
		if (busy(p) || GhostRiderFire.breathing(p) || GhostRiderFire.shooting(p)) {
			return;
		}
		long now = p.level().getGameTime();
		Combo c = COMBOS.get(p.getUUID());
		if (c != null && now - c.at < GhostRiderConfig.LASH_NEXT[c.step]) {
			c.buffered = true; // pressed a little early: it follows as soon as it can
			return;
		}
		if (GhostRiderRide.mounted(p)) {
			startRideLash(p, rideSide(p, c), now);
			return;
		}
		int step = c == null || c.ride || now - c.at > GhostRiderConfig.LASH_NEXT[c.step] + GhostRiderConfig.LASH_WINDOW ? 0 : (c.step + 1) % 4;
		startLash(p, step, now);
	}

	private static void startLash(ServerPlayer p, int step, long now) {
		if (!GhostRiderAbilities.begin(p, GhostRiderAbilities.COMBO, GhostRiderConfig.LASH_COST[step])) {
			COMBOS.remove(p.getUUID());
			return;
		}
		Combo c = new Combo();
		c.step = step;
		c.at = now;
		COMBOS.put(p.getUUID(), c);
		GhostRider.setAnim(p, GhostRiderState.ANIM_LASH_1 + step);
		GhostRiderAbilities.sound(p, SoundEvents.CHAIN_PLACE, 1.2f, step == 3 ? 0.45f : 0.65f + step * 0.1f);
		GhostRiderAbilities.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, step == 3 ? 0.45f : 0.6f + step * 0.1f);
	}

	/** Which side has somebody to hit (the nearest); nobody: the other side than last time. */
	private static int rideSide(ServerPlayer p, Combo last) {
		Vec3 f = Vec3.directionFromRotation(0f, p.getVehicle().getYRot());
		LivingEntity near = null;
		for (LivingEntity e : around(p, GhostRiderConfig.LASH_ARC_RANGE)) {
			if (GhostRiderCombat.isHostile(p, e) && (near == null || e.distanceToSqr(p) < near.distanceToSqr(p))) {
				near = e;
			}
		}
		if (near != null) {
			Vec3 to = near.position().subtract(p.position());
			return to.x * -f.z + to.z * f.x >= 0 ? 0 : 1;
		}
		return last != null && last.ride && last.step == 0 ? 1 : 0;
	}

	private static void startRideLash(ServerPlayer p, int step, long now) {
		if (!GhostRiderAbilities.begin(p, GhostRiderAbilities.COMBO, GhostRiderConfig.LASH_COST[0])) {
			COMBOS.remove(p.getUUID());
			return;
		}
		Combo c = new Combo();
		c.ride = true;
		c.step = step;
		c.at = now;
		COMBOS.put(p.getUUID(), c);
		GhostRider.setAnim(p, step == 0 ? GhostRiderState.ANIM_RIDE_LASH_RIGHT : GhostRiderState.ANIM_RIDE_LASH_LEFT);
		GhostRiderAbilities.sound(p, SoundEvents.CHAIN_PLACE, 1.2f, 0.7f);
		GhostRiderAbilities.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.6f);
	}

	/** The chain sweeps past one side of the bike for three ticks (at full speed a single one would miss). */
	private static void tickRideLash(ServerPlayer p, Combo c, long now) {
		long age = now - c.at;
		if (!GhostRiderRide.mounted(p) || !GhostRider.canAct(p)) {
			COMBOS.remove(p.getUUID());
			return;
		}
		if (age >= 2 && age <= 4) {
			Vec3 f = Vec3.directionFromRotation(0f, p.getVehicle().getYRot());
			Vec3 way = new Vec3(-f.z, 0, f.x).scale(c.step == 0 ? 1 : -1);
			double cos = Math.cos(Math.toRadians(GhostRiderConfig.RIDE_LASH_HALF_DEGREES));
			for (LivingEntity e : around(p, GhostRiderConfig.LASH_ARC_RANGE)) {
				Vec3 to = e.position().subtract(p.position()).multiply(1, 0, 1);
				if (e != p.getVehicle() && to.lengthSqr() > 1.0e-4 && to.normalize().dot(way) >= cos && c.hit.add(e.getId())
						&& GhostRiderCombat.strike(p, e, p.position(), GhostRiderConfig.RIDE_LASH_DAMAGE, 0.7, 0.2, 3)) {
					hitSound(p, e.position());
				}
			}
		}
		if (c.buffered && age >= GhostRiderConfig.LASH_NEXT[0]) {
			startRideLash(p, rideSide(p, c), now);
		} else if (age > GhostRiderConfig.LASH_NEXT[0] + GhostRiderConfig.LASH_WINDOW) {
			COMBOS.remove(p.getUUID());
		}
	}

	private static void tickCombo(ServerPlayer p, Combo c, long now) {
		if (c.ride) {
			tickRideLash(p, c, now);
			return;
		}
		long age = now - c.at;
		if (!c.landed && age >= GhostRiderConfig.LASH_HIT_TICK[c.step]) {
			c.landed = true;
			if (!GhostRider.canAct(p)) {
				COMBOS.remove(p.getUUID());
				return;
			}
			switch (c.step) {
				case 0, 1 -> arcLash(p, c.step);
				case 2 -> lineLash(p);
				default -> slamLash(p);
			}
		}
		if (c.buffered && age >= GhostRiderConfig.LASH_NEXT[c.step]) {
			COMBOS.put(p.getUUID(), c);
			startLash(p, (c.step + 1) % 4, now);
		} else if (age > GhostRiderConfig.LASH_NEXT[c.step] + GhostRiderConfig.LASH_WINDOW) {
			COMBOS.remove(p.getUUID());
		}
	}

	private static void arcLash(ServerPlayer p, int step) {
		Vec3 flat = GhostRiderAbilities.flatLook(p);
		double cos = Math.cos(Math.toRadians(GhostRiderConfig.LASH_ARC_HALF_DEGREES));
		double lookY = p.getLookAngle().y;
		boolean any = false;
		for (LivingEntity e : around(p, GhostRiderConfig.LASH_ARC_RANGE)) {
			Vec3 to = e.getBoundingBox().getCenter().subtract(p.getEyePosition());
			Vec3 toFlat = new Vec3(to.x, 0, to.z);
			double level = to.y - lookY * toFlat.length(); // how far off the height he swings at
			if (Math.abs(level) > 1.8 + e.getBbHeight() * 0.5 || toFlat.lengthSqr() > 0.6 && toFlat.normalize().dot(flat) < cos) {
				continue;
			}
			any |= GhostRiderCombat.strike(p, e, p.position(), GhostRiderConfig.LASH_DAMAGE[step], 0.25, 0.05, 3);
		}
		if (any) {
			hitSound(p, p.position().add(flat.scale(3)));
		}
	}

	private static void lineLash(ServerPlayer p) {
		Vec3 eye = p.getEyePosition();
		Vec3 end = eye.add(p.getLookAngle().scale(GhostRiderConfig.LASH_LINE_RANGE));
		boolean any = false;
		for (LivingEntity e : around(p, GhostRiderConfig.LASH_LINE_RANGE)) {
			AABB box = e.getBoundingBox().inflate(0.6);
			if (box.contains(eye) || box.clip(eye, end).isPresent()) {
				any |= GhostRiderCombat.strike(p, e, p.position(), GhostRiderConfig.LASH_DAMAGE[2], 0.5, 0.1, 4);
			}
		}
		if (any) {
			hitSound(p, eye.add(p.getLookAngle().scale(4)));
		}
	}

	private static void slamLash(ServerPlayer p) {
		ServerLevel level = GhostRiderAbilities.level(p);
		Vec3 at = groundAhead(p, GhostRiderConfig.LASH_SLAM_AHEAD);
		GhostRiderCombat.radial(p, at.add(0, 0.5, 0), GhostRiderConfig.LASH_SLAM_RADIUS, GhostRiderConfig.LASH_DAMAGE[3], 0.5, 0.45, 5, null);
		crack(p, level, at, GhostRiderConfig.LASH_SLAM_RADIUS);
		// fire runs back along the split toward him
		Vec3 back = p.position().subtract(at);
		for (int i = 0; i <= 2; i++) {
			HellfireGround.lightFloor(p, at.add(back.scale(i * 0.25)));
		}
	}

	/** Everything he may hit within {@code range} and in sight. */
	private static List<LivingEntity> around(ServerPlayer p, double range) {
		Vec3 eye = p.getEyePosition();
		return GhostRiderAbilities.level(p).getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range),
				e -> GhostRiderCombat.isTarget(p, e) && AbilityHelpers.distanceSqToBox(e, eye) <= range * range && p.hasLineOfSight(e));
	}

	/** The floor up to {@code ahead} blocks in front of him, never through a wall. */
	private static Vec3 groundAhead(ServerPlayer p, double ahead) {
		Vec3 flat = GhostRiderAbilities.flatLook(p);
		Vec3 from = p.position().add(0, 1.0, 0);
		BlockHitResult wall = p.level().clip(new net.minecraft.world.level.ClipContext(from, from.add(flat.scale(ahead)),
				net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
		double d = wall.getType() == HitResult.Type.MISS ? ahead : Math.max(0.5, wall.getLocation().distanceTo(from) - 0.4);
		Vec3 at = p.position().add(flat.scale(d));
		return new Vec3(at.x, GhostRiderAbilities.groundY(GhostRiderAbilities.level(p), at), at.z);
	}

	private static void crack(ServerPlayer p, ServerLevel level, Vec3 at, double radius) {
		GhostRiderFxPayload.send(level, GhostRiderFxPayload.crack(p), at, p.getYRot(), radius);
		level.sendParticles(GhostRider.flame(p), at.x, at.y + 0.2, at.z, 26, radius * 0.35, 0.15, radius * 0.35, 0.06);
		level.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.2, at.z, 6, 0.5, 0.1, 0.5, 0.0);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8f, 0.9f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4f, 0.5f);
		GhostRiderCombat.shake(level, at, 0.7f, 8, 14.0);
	}

	private static void hitSound(ServerPlayer p, Vec3 at) {
		p.level().playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 1.4f, 0.7f);
	}

	// ================================================================ G: Chain Hook

	public static void pressG(ServerPlayer p) {
		Hook h = HOOKS.get(p.getUUID());
		if (h == null) {
			cast(p);
			return;
		}
		if (h.mode != GhostRiderState.HOOK_HELD) {
			return;
		}
		if (h.planted) {
			zip(p, h);
			return;
		}
		h.down = true;
		h.angle = angleTo(p, h.target);
		setMode(p, h, GhostRiderState.HOOK_HAUL);
		GhostRiderAbilities.sound(p, SoundEvents.CHAIN_BREAK, 1.2f, 0.5f);
	}

	public static void releaseG(ServerPlayer p) {
		Hook h = HOOKS.get(p.getUUID());
		if (h == null || !h.down) {
			return;
		}
		h.down = false;
		if (h.mode == GhostRiderState.HOOK_SWING) {
			toss(p, h);
		}
	}

	private static void cast(ServerPlayer p) {
		if (noChain(p) || busy(p) || GhostRiderFire.breathing(p) || GhostRiderFire.shooting(p)
				|| !GhostRiderAbilities.begin(p, GhostRiderAbilities.HOOK, GhostRiderConfig.HOOK_COST)) {
			return;
		}
		dropCombo(p);
		long now = p.level().getGameTime();
		LivingEntity target = AbilityHelpers.raycastEntity(p, GhostRiderConfig.HOOK_RANGE);
		if (target != null && (!GhostRiderCombat.isTarget(p, target) || onAnyHook(target))) {
			target = null;
		}
		GhostRiderAbilities.sound(p, SoundEvents.CHAIN_PLACE, 1.4f, 0.8f);
		GhostRiderAbilities.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.8f);
		GhostRiderState n = GhostRider.state(p).copy();
		n.animId = GhostRiderState.ANIM_HOOK;
		n.animStart = now;
		if (target == null) {
			Vec3 tip = AbilityHelpers.aimPoint(p, GhostRiderConfig.HOOK_RANGE);
			n.chainUntil = now + 8;
			n.chainTarget = List.of(tip.x, tip.y, tip.z);
			GhostRider.save(p, n);
			GhostRiderAbilities.cooldown(p, GhostRiderAbilities.HOOK, GhostRiderConfig.HOOK_MISS_COOLDOWN);
			return;
		}
		Hook h = new Hook(target, !draggable(p, target), now);
		HOOKS.put(p.getUUID(), h);
		n.hookTarget = target.getId();
		n.hookMode = GhostRiderState.HOOK_HELD;
		n.hookAt = now;
		GhostRider.save(p, n);
		GhostRiderCombat.strike(p, target, p.position(), GhostRiderConfig.HOOK_DAMAGE, 0.0, 0.0, 3);
		hitSound(p, target.position());
		if (target instanceof ServerPlayer tp) {
			GhostRider.say(tp, "message.projecthero.ghost_rider.hooked", ChatFormatting.DARK_RED);
		}
	}

	private static boolean onAnyHook(LivingEntity e) {
		for (Hook h : HOOKS.values()) {
			if (h.target == e) {
				return true;
			}
		}
		return false;
	}

	/** Small and loose enough to be dragged about? (Bosses, planted things and riders are not.) */
	public static boolean draggable(ServerPlayer p, LivingEntity e) {
		return GhostRiderCombat.isMovable(p, e) && AbilityHelpers.isValidGrabTarget(e, p) && e.getBbWidth() <= GhostRiderConfig.HOOK_MAX_WIDTH
				&& !e.isPassenger() && !e.isVehicle() && !(e instanceof Mob m && m.isNoAi());
	}

	private static void setMode(ServerPlayer p, Hook h, int mode) {
		h.mode = mode;
		h.modeAt = p.level().getGameTime();
		GhostRiderState n = GhostRider.state(p).copy();
		n.hookMode = mode;
		n.hookAt = h.modeAt;
		GhostRider.save(p, n);
	}

	private static double angleTo(ServerPlayer p, Entity e) {
		return Math.atan2(e.getZ() - p.getZ(), e.getX() - p.getX());
	}

	private static void tickHook(ServerPlayer p, Hook h, long now) {
		LivingEntity t = h.target;
		if (!t.isAlive() || t.isRemoved() || t.level() != p.level() || !GhostRider.canAct(p)
				|| t.distanceToSqr(p) > GhostRiderConfig.HOOK_BREAK_DISTANCE * GhostRiderConfig.HOOK_BREAK_DISTANCE
				|| !GhostRiderCombat.isTarget(p, t)) {
			endHook(p, h, GhostRiderState.ANIM_NONE);
			return;
		}
		h.lostSight = p.hasLineOfSight(t) ? 0 : h.lostSight + 1;
		boolean drag = GhostRiderRide.mounted(p);
		int hold = t instanceof Player ? GhostRiderConfig.HOOK_HOLD_TICKS_PLAYER : drag ? GhostRiderConfig.DRAG_TICKS : GhostRiderConfig.HOOK_HOLD_TICKS;
		if (h.lostSight > GhostRiderConfig.HOOK_LOST_SIGHT_TICKS || h.mode == GhostRiderState.HOOK_HELD && now - h.caughtAt > hold) {
			endHook(p, h, GhostRiderState.ANIM_NONE);
			return;
		}
		if (h.planted) {
			return; // it stays where it is; the chain is only his way to it
		}
		t.resetFallDistance();
		if (t instanceof Mob mob) {
			mob.getNavigation().stop();
		}
		long age = now - h.modeAt;
		switch (h.mode) {
			case GhostRiderState.HOOK_HELD -> {
				if (drag) {
					drag(p, t, now);
					h.lastFree = t.position();
					return;
				}
				Vec3 want = p.position().add(GhostRiderAbilities.flatLook(p).scale(3.0));
				Vec3 d = want.subtract(t.position());
				double most = t instanceof Player ? 1.2 * GhostRiderConfig.HOOK_PLAYER_FACTOR : 1.2;
				Vec3 v = d.scale(0.35);
				t.setDeltaMovement(v.length() > most ? v.normalize().scale(most) : v);
				t.hurtMarked = true;
				h.lastFree = t.position();
			}
			case GhostRiderState.HOOK_HAUL -> {
				double k = Math.min(1.0, (age + 1) / (double) GhostRiderConfig.HOOK_HAUL_TICKS);
				if (!move(h, overhead(p, k)) || k >= 1.0) {
					h.angle = angleTo(p, t);
					setMode(p, h, h.down ? GhostRiderState.HOOK_SWING : GhostRiderState.HOOK_SLAM);
				}
			}
			case GhostRiderState.HOOK_SLAM -> {
				double k = (age + 1) / (double) GhostRiderConfig.HOOK_SLAM_TICKS;
				Vec3 at = groundAhead(p, 3.5);
				boolean free = move(h, overhead(p, 1.0).lerp(at, Math.min(1.0, k)));
				if (!free || k >= 1.0) {
					slam(p, h, at);
				}
			}
			case GhostRiderState.HOOK_SWING -> swing(p, h, age, now);
			default -> {
			}
		}
	}

	/** Towed behind the Hell Cycle along the ground, scraped raw while it moves. */
	private static void drag(ServerPlayer p, LivingEntity t, long now) {
		Vec3 back = Vec3.directionFromRotation(0f, p.getVehicle().getYRot()).scale(-GhostRiderConfig.DRAG_BEHIND);
		Vec3 d = p.position().add(back).subtract(t.position());
		double most = GhostRiderConfig.DRAG_SPEED_MAX * (t instanceof Player ? GhostRiderConfig.HOOK_PLAYER_FACTOR : 1.0);
		Vec3 v = new Vec3(d.x, 0, d.z).scale(0.4);
		v = v.length() > most ? v.normalize().scale(most) : v;
		// over what it is dragged against, up to his height, otherwise along the ground
		double y = t.horizontalCollision && d.lengthSqr() > 4.0 ? 0.42 : d.y > 2.0 ? Math.min(0.6, d.y * 0.2) : Math.min(0.0, t.getDeltaMovement().y);
		t.setDeltaMovement(v.x, y, v.z);
		t.hurtMarked = true;
		if (v.length() > 0.25) {
			ServerLevel level = GhostRiderAbilities.level(p);
			level.sendParticles(GhostRider.flame(p), t.getX(), t.getY() + 0.1, t.getZ(), 2, 0.25, 0.05, 0.25, 0.02);
			level.sendParticles(ParticleTypes.CRIT, t.getX(), t.getY() + 0.1, t.getZ(), 2, 0.2, 0.05, 0.2, 0.2);
			if (now % 10 == 0) {
				GhostRiderCombat.strike(p, t, p.position(), GhostRiderConfig.DRAG_DAMAGE, 0.0, 0.0, 2);
				hitSound(p, t.position());
			}
		}
	}

	/** Where a hauled body is {@code k} (0..1) of the way from in front of him to over his head. */
	private static Vec3 overhead(ServerPlayer p, double k) {
		double a = k * Math.PI * 0.5;
		return p.position().add(GhostRiderAbilities.flatLook(p).scale(3.0 * Math.cos(a) + 0.2)).add(0, 0.4 + 3.2 * Math.sin(a), 0);
	}

	/**
	 * Carries the hooked body to {@code to}. A player only gets a shove that way (his own client moves him); a creature is put there if
	 * it fits. False if something solid is in the way.
	 */
	private static boolean move(Hook h, Vec3 to) {
		LivingEntity t = h.target;
		Vec3 d = to.subtract(t.position());
		if (t instanceof Player) {
			double most = 1.4 * GhostRiderConfig.HOOK_PLAYER_FACTOR;
			t.setDeltaMovement(d.length() > most ? d.normalize().scale(most) : d);
			t.hurtMarked = true;
			return !t.horizontalCollision;
		}
		if (!t.level().noCollision(t, t.getBoundingBox().move(d))) {
			return false;
		}
		t.setPos(to.x, to.y, to.z);
		t.setDeltaMovement(Vec3.ZERO);
		t.hurtMarked = true;
		h.lastFree = to;
		return true;
	}

	private static void slam(ServerPlayer p, Hook h, Vec3 at) {
		ServerLevel level = GhostRiderAbilities.level(p);
		LivingEntity t = h.target;
		Vec3 c = new Vec3(at.x, at.y, at.z);
		endHook(p, h, GhostRiderState.ANIM_HOOK_SLAM);
		GhostRiderCombat.strike(p, t, p.position(), GhostRiderConfig.HOOK_SLAM_DAMAGE, 0.0, 0.0, 4);
		Set<Integer> skip = new HashSet<>();
		skip.add(t.getId());
		GhostRiderCombat.radial(p, c.add(0, 0.5, 0), GhostRiderConfig.HOOK_SLAM_RADIUS, GhostRiderConfig.HOOK_SLAM_SPLASH, 0.8, 0.35, 4, skip);
		crack(p, level, c, GhostRiderConfig.HOOK_SLAM_RADIUS * 0.8);
		HellfireGround.lightFloor(p, c.add(GhostRiderAbilities.flatLook(p).scale(1.2)));
	}

	private static void swing(ServerPlayer p, Hook h, long age, long now) {
		LivingEntity t = h.target;
		h.angle += GhostRiderConfig.HOOK_SWING_SPEED;
		// the body drops from overhead out to arm's length in the first moments
		double open = Math.min(1.0, (age + 1) / 5.0);
		Vec3 to = p.position().add(Math.cos(h.angle) * GhostRiderConfig.HOOK_SWING_RADIUS * open, 0.9 + (1.0 - open) * 2.4,
				Math.sin(h.angle) * GhostRiderConfig.HOOK_SWING_RADIUS * open);
		if (!move(h, to) && age > 3) {
			// into a wall
			endHook(p, h, GhostRiderState.ANIM_HOOK_THROW);
			GhostRiderCombat.strike(p, t, p.position(), GhostRiderConfig.HOOK_THROW_DAMAGE, 0.0, 0.0, 3);
			GhostRiderCombat.shake(GhostRiderAbilities.level(p), t.position(), 0.4f, 6, 10.0);
			hitSound(p, t.position());
			return;
		}
		if (age % 10 == 0) {
			GhostRiderCombat.strike(p, t, p.position(), GhostRiderConfig.HOOK_SWING_SELF_DAMAGE, 0.0, 0.0, 2);
			GhostRiderAbilities.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.5f);
		}
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, t.getBoundingBox().inflate(0.7),
				e -> e != t && GhostRiderCombat.isTarget(p, e))) {
			if (h.struck.getOrDefault(e.getId(), 0L) <= now
					&& GhostRiderCombat.strike(p, e, p.position(), GhostRiderConfig.HOOK_SWING_DAMAGE, 1.0, 0.3, 3)) {
				h.struck.put(e.getId(), now + 10);
				hitSound(p, e.position());
			}
		}
		if (age >= GhostRiderConfig.HOOK_SWING_TICKS || t instanceof Player && age >= GhostRiderConfig.HOOK_HOLD_TICKS_PLAYER) {
			toss(p, h);
		}
	}

	/** Lets go of the swing: it flies where he looks. */
	private static void toss(ServerPlayer p, Hook h) {
		LivingEntity t = h.target;
		endHook(p, h, GhostRiderState.ANIM_HOOK_THROW);
		double speed = GhostRiderConfig.HOOK_THROW_SPEED * (t instanceof Player ? GhostRiderConfig.HOOK_PLAYER_FACTOR : 1.0);
		t.setDeltaMovement(p.getLookAngle().scale(speed).add(0, 0.25, 0));
		t.hurtMarked = true;
		THROWN.put(p.getUUID(), new Thrown(t, p.level().getGameTime()));
		GhostRiderAbilities.sound(p, SoundEvents.CHAIN_BREAK, 1.2f, 0.7f);
	}

	private static void tickThrown(ServerPlayer p, Thrown th, long now) {
		LivingEntity b = th.body;
		if (!b.isAlive() || b.level() != p.level() || now - th.at > 24 || now - th.at > 3 && b.onGround()) {
			THROWN.remove(p.getUUID());
			return;
		}
		if (now - th.at > 1 && b.horizontalCollision) {
			THROWN.remove(p.getUUID());
			GhostRiderCombat.strike(p, b, p.position(), GhostRiderConfig.HOOK_THROW_DAMAGE, 0.0, 0.0, 3);
			hitSound(p, b.position());
			return;
		}
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, b.getBoundingBox().inflate(0.5),
				e -> e != b && GhostRiderCombat.isTarget(p, e))) {
			if (th.hit.add(e.getId())) {
				GhostRiderCombat.strike(p, e, p.position(), GhostRiderConfig.HOOK_THROW_DAMAGE, 0.8, 0.25, 3);
				if (th.hit.size() == 1) {
					GhostRiderCombat.strike(p, b, p.position(), GhostRiderConfig.HOOK_THROW_DAMAGE, 0.0, 0.0, 3);
				}
				hitSound(p, e.position());
			}
		}
	}

	/** Too big to drag: he reels himself in and hits it on arrival. */
	private static void zip(ServerPlayer p, Hook h) {
		LivingEntity t = h.target;
		Vec3 to = t.position().add(0, t.getBbHeight() * 0.4, 0).subtract(p.position());
		double gap = Math.max(0.0, Math.sqrt(AbilityHelpers.distanceSqToBox(t, p.getEyePosition())) - 1.0);
		endHook(p, h, GhostRiderState.ANIM_HOOK_ZIP);
		if (!p.isPassenger()) {
			AbilityHelpers.launchSelf(p, to.normalize().scale(Math.min(2.2, 0.3 + gap * 0.2)).add(0, 0.2, 0));
		}
		GhostRiderCombat.strike(p, t, p.position(), GhostRiderConfig.HOOK_ZIP_DAMAGE, 0.0, 0.0, 4);
		hitSound(p, t.position());
	}

	/** The chain lets go. {@code anim} = what his arm does with it (ANIM_NONE = nothing). */
	private static void endHook(ServerPlayer p, Hook h, int anim) {
		HOOKS.remove(p.getUUID(), h);
		setDown(h);
		long now = p.level().getGameTime();
		GhostRiderState n = GhostRider.state(p).copy();
		n.hookTarget = -1;
		n.hookMode = GhostRiderState.HOOK_NONE;
		n.hookAt = 0L;
		n.abilityReadyAt.put(GhostRiderAbilities.HOOK, now + GhostRiderConfig.HOOK_COOLDOWN);
		if (anim != GhostRiderState.ANIM_NONE) {
			n.animId = anim;
			n.animStart = now;
		}
		GhostRider.save(p, n);
	}

	/** A creature let go of inside something solid goes back to the last place it fitted. */
	private static void setDown(Hook h) {
		LivingEntity t = h.target;
		t.resetFallDistance();
		if (!h.planted && !(t instanceof Player) && t.isAlive() && !t.level().noCollision(t)) {
			t.setPos(h.lastFree.x, h.lastFree.y, h.lastFree.z);
			t.setDeltaMovement(Vec3.ZERO);
		}
	}

	// ================================================================ Shift+G: Chain Cyclone

	public static void cyclone(ServerPlayer p) {
		if (noChain(p) || busy(p) || GhostRiderFire.breathing(p) || GhostRiderFire.shooting(p)
				|| !GhostRiderAbilities.begin(p, GhostRiderAbilities.CYCLONE, GhostRiderConfig.CYCLONE_COST)) {
			return;
		}
		dropCombo(p);
		GhostRiderAbilities.cooldown(p, GhostRiderAbilities.CYCLONE, GhostRiderConfig.CYCLONE_COOLDOWN);
		long now = p.level().getGameTime();
		CYCLONES.put(p.getUUID(), now);
		GhostRiderState n = GhostRider.state(p).copy();
		n.spinUntil = now + GhostRiderConfig.CYCLONE_TICKS;
		n.animId = GhostRiderState.ANIM_SPIN;
		n.animStart = now;
		GhostRider.save(p, n);
		GhostRiderAbilities.sound(p, SoundEvents.CHAIN_PLACE, 1.4f, 0.5f);
	}

	private static void tickCyclone(ServerPlayer p, long start, long now) {
		long age = now - start;
		ServerLevel level = GhostRiderAbilities.level(p);
		Vec3 c = p.position().add(0, 1.0, 0);
		if (!GhostRider.canAct(p)) {
			endCyclone(p, GhostRiderState.ANIM_NONE);
			return;
		}
		if (age >= GhostRiderConfig.CYCLONE_TICKS) {
			endCyclone(p, GhostRiderState.ANIM_CYCLONE_BURST);
			GhostRiderCombat.radial(p, c, GhostRiderConfig.CYCLONE_BURST_RADIUS, GhostRiderConfig.CYCLONE_BURST_DAMAGE,
					GhostRiderConfig.CYCLONE_BURST_KNOCKBACK, 0.45, 5, null);
			GhostRiderFxPayload.send(level, GhostRiderFxPayload.ring(p), p.position(), p.getYRot(), GhostRiderConfig.CYCLONE_BURST_RADIUS);
			GhostRiderAbilities.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 0.8f);
			GhostRiderAbilities.sound(p, SoundEvents.BLAZE_SHOOT, 1.4f, 0.4f);
			GhostRiderCombat.shake(level, p.position(), 0.8f, 10, 16.0);
			return;
		}
		for (LivingEntity e : around(p, GhostRiderConfig.CYCLONE_RADIUS)) {
			Vec3 in = new Vec3(p.getX() - e.getX(), 0, p.getZ() - e.getZ());
			double d = in.length();
			if (d > 2.2 && draggable(p, e)) {
				double pull = Math.min(0.45, 0.12 + d * 0.05) * (e instanceof Player ? GhostRiderConfig.HOOK_PLAYER_FACTOR : 1.0);
				Vec3 v = in.scale(pull / d);
				e.setDeltaMovement(v.x, e.getDeltaMovement().y, v.z);
				e.hurtMarked = true;
			}
			if (age % GhostRiderConfig.CYCLONE_HIT_INTERVAL == 0 && age > 0) {
				GhostRiderCombat.strike(p, e, p.position(), GhostRiderConfig.CYCLONE_DAMAGE, 0.0, 0.0, 3);
			}
		}
		if (age % 6 == 0) {
			GhostRiderAbilities.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 0.5f + age * 0.012f);
			GhostRiderAbilities.sound(p, SoundEvents.CHAIN_HIT, 0.6f, 0.8f);
		}
	}

	private static void endCyclone(ServerPlayer p, int anim) {
		CYCLONES.remove(p.getUUID());
		GhostRiderState n = GhostRider.state(p).copy();
		n.spinUntil = 0L;
		n.animId = anim;
		n.animStart = p.level().getGameTime();
		GhostRider.save(p, n);
	}

	// ================================================================ C: Chain Guard

	public static void guard(ServerPlayer p) {
		if (noChain(p) || busy(p) || GhostRiderFire.shooting(p) || !GhostRiderAbilities.begin(p, GhostRiderAbilities.GUARD, GhostRiderConfig.GUARD_COST)) {
			return;
		}
		dropCombo(p);
		GhostRiderFire.endBreath(p);
		long now = p.level().getGameTime();
		GUARDS.put(p.getUUID(), new Guard(now));
		GhostRiderState n = GhostRider.state(p).copy();
		n.guardAt = now;
		n.guardUntil = now + GhostRiderConfig.GUARD_MAX_TICKS;
		n.animId = GhostRiderState.ANIM_NONE;
		GhostRider.save(p, n);
		GhostRiderAbilities.sound(p, SoundEvents.CHAIN_PLACE, 1.2f, 1.0f);
	}

	public static void releaseGuard(ServerPlayer p) {
		Guard g = GUARDS.get(p.getUUID());
		if (g != null) {
			g.released = true;
		}
	}

	private static void tickGuard(ServerPlayer p, Guard g, long now) {
		long age = now - g.at;
		if (!GhostRider.canAct(p) || age >= GhostRiderConfig.GUARD_MAX_TICKS || g.released && age >= GhostRiderConfig.GUARD_MIN_TICKS
				|| !GhostRider.spendHellfire(p, GhostRiderConfig.GUARD_COST_PER_SECOND / 20f)) {
			GUARDS.remove(p.getUUID());
			GhostRiderState n = GhostRider.state(p).copy();
			n.guardUntil = 0L;
			n.guardAt = 0L;
			if (!g.perfect) { // a perfect guard is ready again at once
				n.abilityReadyAt.put(GhostRiderAbilities.GUARD, now + GhostRiderConfig.GUARD_COOLDOWN);
			}
			GhostRider.save(p, n);
			return;
		}
		if (age % 7 == 0) {
			GhostRiderAbilities.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5f, 1.3f);
		}
		for (Projectile shot : p.level().getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(8.0), s -> stoppable(p, s))) {
			Vec3 v = shot.getDeltaMovement();
			Vec3 to = p.getBoundingBox().getCenter().subtract(shot.position());
			double speed = v.length();
			if (speed < 0.05 || !inFront(p, shot.position())) {
				continue;
			}
			// will it be on him within the next two ticks?
			Vec3 dir = v.scale(1.0 / speed);
			double along = to.dot(dir);
			if (along < 0 || along > speed * 2.0 + 1.6 || to.subtract(dir.scale(along)).length() > 1.5) {
				continue;
			}
			stop(p, g, shot, age < GhostRiderConfig.GUARD_PERFECT_TICKS);
		}
	}

	private static boolean stoppable(ServerPlayer p, Projectile s) {
		if (s.isRemoved() || s instanceof ThrownEnderpearl || s instanceof FishingHook) {
			return false;
		}
		Entity owner = s.getOwner();
		return owner != p && !(owner instanceof Player op && Squads.areAllies(p, op));
	}

	private static boolean inFront(ServerPlayer p, Vec3 from) {
		Vec3 to = from.subtract(p.getEyePosition());
		return to.lengthSqr() < 1.0e-4 || to.normalize().dot(p.getLookAngle()) > GhostRiderConfig.GUARD_FRONT_DOT;
	}

	private static void stop(ServerPlayer p, Guard g, Projectile shot, boolean perfect) {
		ServerLevel level = GhostRiderAbilities.level(p);
		Vec3 at = shot.position();
		double speed = shot.getDeltaMovement().length();
		if (perfect) {
			Entity from = shot.getOwner();
			Vec3 dir = from != null && from.isAlive() && from.level() == p.level()
					? from.getBoundingBox().getCenter().subtract(at) : shot.getDeltaMovement().reverse();
			dir = dir.lengthSqr() < 1.0e-6 ? p.getLookAngle() : dir.normalize();
			shot.setOwner(p);
			shot.setDeltaMovement(dir.scale(Math.max(1.2, speed)));
			shot.setYRot((float) (Mth.atan2(dir.x, dir.z) * Mth.RAD_TO_DEG));
			shot.setXRot((float) (Mth.atan2(dir.y, dir.horizontalDistance()) * Mth.RAD_TO_DEG));
			shot.hurtMarked = true;
			shot.hasImpulse = true;
			g.perfect = true;
			GhostRider.setAnim(p, GhostRiderState.ANIM_DEFLECT);
			level.sendParticles(GhostRider.flame(p), at.x, at.y, at.z, 16, 0.1, 0.1, 0.1, 0.12);
			GhostRiderAbilities.sound(p, SoundEvents.ANVIL_LAND, 0.5f, 1.7f);
			GhostRiderAbilities.sound(p, SoundEvents.FIRECHARGE_USE, 0.9f, 1.3f);
			return;
		}
		if (shot instanceof AbstractArrow) {
			shot.setDeltaMovement(shot.getDeltaMovement().scale(-0.12)); // (arrows and tridents can be picked up again)
			shot.hurtMarked = true;
		} else {
			shot.discard();
		}
		level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 6, 0.1, 0.1, 0.1, 0.1);
		GhostRiderAbilities.sound(p, SoundEvents.CHAIN_HIT, 1.0f, 1.3f);
	}

	/** A shot that reached him anyway (too fast to be seen coming): does the chain stop it? (Damage veto.) */
	static boolean guardStops(ServerPlayer p, DamageSource source) {
		if (!GhostRider.guardUp(p) || !GUARDS.containsKey(p.getUUID())) {
			return false;
		}
		Entity direct = source.getDirectEntity();
		if (!source.is(DamageTypeTags.IS_PROJECTILE) && !(direct instanceof Projectile)) {
			return false;
		}
		Vec3 from = direct != null ? direct.position().subtract(direct.getDeltaMovement()) : source.getSourcePosition();
		if (from == null || !inFront(p, from)) {
			return false;
		}
		GhostRiderAbilities.sound(p, SoundEvents.CHAIN_HIT, 1.0f, 1.3f);
		return true;
	}

	// ================================================================ tick

	static void tick(ServerPlayer p, long now) {
		UUID u = p.getUUID();
		Combo c = COMBOS.get(u);
		if (c != null) {
			tickCombo(p, c, now);
		}
		Hook h = HOOKS.get(u);
		if (h != null) {
			tickHook(p, h, now);
		}
		Thrown th = THROWN.get(u);
		if (th != null) {
			tickThrown(p, th, now);
		}
		Long cyclone = CYCLONES.get(u);
		if (cyclone != null) {
			tickCyclone(p, cyclone, now);
		}
		Guard g = GUARDS.get(u);
		if (g != null) {
			tickGuard(p, g, now);
		}
	}
}
