package com.projecthero.mod.kryptonian;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.kryptonian.data.KryptonianState;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Shift+X (v0.18.11, user: "replace sky launch with an mobility attacking move please"): he shoots off along his look, fist first, and
 * scoops up everyone on the way. They ride along in front of his fist, and at the end one blow and a shockwave send them all flying.
 * On foot it runs along the ground (or up, if he looks up), in flight it goes wherever he looks; it always ends in flight.
 *
 * <p>Bosses, and anything too big, take the blow as he passes and are never carried. What he carries is moved with collision
 * ({@link #slide}), so nothing is pushed into a wall: whoever is caught behind one takes the blow there and stays behind. The ids and
 * the direction are synced, so every client moves them with him ({@code KryptonianPose}).
 */
public final class SonicUppercut {
	private static final class Run {
		final long start;
		final Vec3 dir;
		final List<Integer> scooped = new ArrayList<>();
		/** Everyone who had the blow already (bosses, big ones, those who were knocked loose). */
		final Set<Integer> hit = new HashSet<>();
		Vec3 last;
		double travelled;
		int stalled;
		/** When he started to brake for the blow, 0 = still going. His own client runs a little ahead: this lets both meet. */
		long braking;

		Run(long start, Vec3 dir, Vec3 last) {
			this.start = start;
			this.dir = dir;
			this.last = last;
		}
	}

	private static final Map<UUID, Run> RUNS = new ConcurrentHashMap<>();

	private SonicUppercut() {
	}

	static void clearSessionState() {
		RUNS.clear();
	}

	static boolean running(ServerPlayer p) {
		return RUNS.containsKey(p.getUUID());
	}

	/** Is this entity being carried along by anyone's uppercut? */
	static boolean carries(int entityId) {
		for (Run r : RUNS.values()) {
			if (r.scooped.contains(entityId)) {
				return true;
			}
		}
		return false;
	}

	/** It is leaving (logout, another dimension): it is not dragged back. */
	static void forget(int entityId) {
		for (Run r : RUNS.values()) {
			r.scooped.remove((Integer) entityId);
		}
	}

	/** Death, logout, world change, kryptonite, burn-out: everyone is let go unhurt. */
	static void clear(ServerPlayer p) {
		Run r = RUNS.remove(p.getUUID());
		if (r == null) {
			return;
		}
		sync(p, null);
		for (int id : r.scooped) {
			if (p.level().getEntity(id) instanceof LivingEntity e) {
				e.setDeltaMovement(Vec3.ZERO);
				e.hurtMarked = true;
				KryptonianAbilities.safeLanding(e, p.level().getGameTime());
			}
		}
	}

	private static ServerLevel level(ServerPlayer p) {
		return (ServerLevel) p.level();
	}

	private static Vec3 middle(Entity e) {
		return e.position().add(0, e.getBbHeight() * 0.5, 0);
	}

	private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
	}

	// ---------------------------------------------------------------- off he goes

	public static void start(ServerPlayer p) {
		if (running(p) || !KryptonianAbilities.begin(p, KryptonianAbilities.SONIC_UPPERCUT, KryptonianConfig.SONIC_COST)) {
			return;
		}
		KryptonianAbilities.cooldown(p, KryptonianAbilities.SONIC_UPPERCUT, KryptonianConfig.SONIC_COOLDOWN);
		// both hands free first: someone he holds is let go right in front of his fist, and so is the first one scooped up
		KryptonianAbilities.dropHeld(p, KryptonianConfig.SET_DOWN_COOLDOWN);
		KryptonianFeats.dropChunk(p);
		KryptonianAbilities.stopHeatVision(p);
		KryptonianAbilities.stopFreezeBreath(p);
		Vec3 dir = p.getLookAngle();
		if (!Kryptonian.isFlying(p) && p.onGround()) {
			dir = new Vec3(dir.x, Math.max(0.06, dir.y), dir.z); // on foot: along the ground, never into it
			dir = dir.normalize();
		}
		Run r = new Run(p.level().getGameTime(), dir, p.position());
		RUNS.put(p.getUUID(), r);
		Kryptonian.setAnim(p, KryptonianState.ANIM_SONIC_UPPERCUT);
		sync(p, r);
		ServerLevel level = level(p);
		Vec3 at = middle(p);
		disc(level, ParticleTypes.CLOUD, at, dir, 1.1, 14, 0.10);
		disc(level, ParticleTypes.CLOUD, at.subtract(dir.scale(0.6)), dir, 1.8, 20, 0.16);
		level.sendParticles(ParticleTypes.GUST, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		sound(level, at, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.8f, 0.6f);
		sound(level, at, SoundEvents.BREEZE_SHOOT, 1.2f, 0.6f);
		KryptonianCombat.shake(level, at, 0.3f, 6, 14.0);
		AbilityHelpers.launchSelf(p, dir.scale(KryptonianConfig.SONIC_SPEED));
	}

	/** Tells every client who rides along and which way, or that it is over ({@code null}). */
	private static void sync(ServerPlayer p, Run r) {
		KryptonianState n = Kryptonian.state(p).copy();
		n.scoop = r == null ? KryptonianState.Scoop.NONE : new KryptonianState.Scoop(List.copyOf(r.scooped), r.dir);
		Kryptonian.save(p, n);
	}

	// ---------------------------------------------------------------- on the way

	static void tick(ServerPlayer p, long now) {
		Run r = RUNS.get(p.getUUID());
		if (r == null) {
			if (!Kryptonian.state(p).scoop.ids().isEmpty()) {
				sync(p, null); // nothing stands behind it any more (a reload)
			}
			return;
		}
		if (!Kryptonian.empowered(p) || !p.isAlive()) {
			clear(p);
			return;
		}
		long age = now - r.start;
		Vec3 pos = p.position();
		double step = pos.distanceTo(r.last);
		if (step > KryptonianConfig.GRAB_TELEPORT_DISTANCE) {
			clear(p); // he was teleported: everyone stays where they were
			return;
		}
		r.travelled += step;
		r.last = pos;
		// (a real client only starts moving a few ticks after it is told to: standing still counts once he has moved)
		r.stalled = step < 0.3 && r.travelled > 0.5 ? r.stalled + 1 : 0;
		scoop(p, r);
		carry(p, r);
		if (r.braking > 0L) {
			if (step < 0.5 || now - r.braking >= 6) {
				finish(p, r);
			} else {
				AbilityHelpers.launchSelf(p, r.dir.scale(0.15));
			}
			return;
		}
		if (r.stalled >= 2 || age > 9 && r.travelled < 0.5) {
			finish(p, r);
			return;
		}
		if (r.travelled >= KryptonianConfig.SONIC_DISTANCE - KryptonianConfig.SONIC_SPEED * 2 || age > KryptonianConfig.SONIC_MAX_TICKS) {
			r.braking = now;
			AbilityHelpers.launchSelf(p, r.dir.scale(0.15));
			return;
		}
		AbilityHelpers.launchSelf(p, r.dir.scale(KryptonianConfig.SONIC_SPEED));
		ServerLevel level = level(p);
		Vec3 mid = middle(p), tail = mid.subtract(r.dir.scale(0.9));
		level.sendParticles(ParticleTypes.CLOUD, tail.x, tail.y, tail.z, 4, 0.2, 0.2, 0.2, 0.02);
		level.sendParticles(ParticleTypes.END_ROD, tail.x, tail.y, tail.z, 1, 0.1, 0.1, 0.1, 0.0);
		if (age % 3 == 1) {
			disc(level, ParticleTypes.CLOUD, mid, r.dir, 0.9 + 0.05 * age, 12, 0.12); // the air breaking round him, ring after ring
			sound(level, mid, SoundEvents.PHANTOM_FLAP, 0.9f, 1.2f + 0.05f * age);
		}
	}

	private static boolean tooBig(ServerPlayer p, LivingEntity e) {
		return KryptonianCombat.isBoss(e) || e.getBbWidth() > KryptonianConfig.GRAB_MAX_WIDTH || e.isPassenger() || e.isVehicle();
	}

	private static void scoop(ServerPlayer p, Run r) {
		boolean more = false;
		for (LivingEntity e : KryptonianCombat.targets(p, p.getBoundingBox().expandTowards(r.dir.scale(1.8)).inflate(KryptonianConfig.SONIC_REACH))) {
			if (r.hit.contains(e.getId()) || r.scooped.contains(e.getId()) || KryptonianAbilities.isCarried(e) || !p.hasLineOfSight(e)) {
				continue;
			}
			if (tooBig(p, e) || r.scooped.size() >= KryptonianConfig.SONIC_MAX_CARRIED) {
				blow(p, r, e, false);
				continue;
			}
			r.scooped.add(e.getId());
			more = true;
			if (e instanceof Mob m) {
				m.getNavigation().stop();
			}
			Vec3 c = middle(e);
			ServerLevel level = level(p);
			level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 6, 0.3, 0.3, 0.3, 0.08);
			sound(level, c, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0f, 0.9f + 0.1f * r.scooped.size());
		}
		if (more) {
			sync(p, r);
		}
	}

	private static void carry(ServerPlayer p, Run r) {
		List<LivingEntity> loose = new ArrayList<>();
		boolean gone = false;
		for (int i = 0; i < r.scooped.size(); i++) {
			int id = r.scooped.get(i);
			if (!(p.level().getEntity(id) instanceof LivingEntity e) || !e.isAlive() || e.distanceTo(p) > KryptonianConfig.SONIC_LOST_DISTANCE) {
				r.scooped.remove(i--); // died, or teleported away: not dragged back
				gone = true;
				continue;
			}
			Vec3 spot = spot(p, e, i, r.dir);
			Vec3 next = slide(e, spot);
			if (e instanceof ServerPlayer sp) {
				sp.teleportTo(next.x, next.y, next.z);
			} else {
				e.moveTo(next.x, next.y, next.z, e.getYRot(), e.getXRot());
			}
			e.setDeltaMovement(Vec3.ZERO);
			e.resetFallDistance();
			e.hurtMarked = true;
			if (e instanceof Creeper c) {
				c.setSwellDir(-1);
			}
			if (next.distanceTo(spot) > KryptonianConfig.SONIC_LOOSE_DISTANCE) {
				loose.add(e);
			}
		}
		if (!loose.isEmpty()) {
			loose.forEach(e -> r.scooped.remove((Integer) e.getId()));
			loose.forEach(e -> blow(p, r, e, false)); // caught behind a wall: the blow lands there
		}
		if (gone || !loose.isEmpty()) {
			sync(p, r);
		}
	}

	/** Where number {@code i} rides (its feet): out in front of his fist, the first in the middle and the rest round it. Client-safe. */
	public static Vec3 spot(Player p, Entity e, int i, Vec3 dir) {
		Vec3 side = dir.cross(new Vec3(0, 1, 0));
		side = side.lengthSqr() < 1.0e-3 ? Vec3.directionFromRotation(0, p.getYRot()).cross(new Vec3(0, 1, 0)) : side;
		side = side.normalize();
		Vec3 up = side.cross(dir).normalize();
		double flat = Math.sqrt(Math.max(0, 1 - dir.y * dir.y));
		double deep = 0.5 * (Math.abs(dir.y) * (p.getBbHeight() + e.getBbHeight()) + flat * (p.getBbWidth() + e.getBbWidth()));
		Vec3 c = middle(p).add(dir.scale(deep + 0.15 + 0.8 * flat)).add(0, -0.35 * flat, 0);
		if (i > 0) {
			double a = Math.PI * 2 * (i - 1) / 6.0 + (i > 6 ? Math.PI / 6 : 0);
			double wide = (i > 6 ? 1.7 : 1.0) + e.getBbWidth() * 0.25;
			c = c.add(side.scale(Math.cos(a) * wide)).add(up.scale(Math.sin(a) * wide * 0.7)).add(dir.scale(0.25 * (i % 3)));
		}
		double feet = c.y - e.getBbHeight() * 0.5;
		if (dir.y > -0.3 && dir.y < 0.7) {
			feet = Math.max(feet, p.getY() - 0.2); // along the ground: pushed along it, never dragged through it
		}
		return new Vec3(c.x, feet, c.z);
	}

	/** As far toward {@code want} (its feet) as the blocks let it go. Client-safe. */
	public static Vec3 slide(Entity e, Vec3 want) {
		return e.position().add(Entity.collideBoundingBox(e, want.subtract(e.position()), e.getBoundingBox(), e.level(), List.of()));
	}

	// ---------------------------------------------------------------- the blow

	/** One creature's share: the damage once, and (never a boss) off it goes along the uppercut. */
	private static void blow(ServerPlayer p, Run r, LivingEntity e, boolean last) {
		r.hit.add(e.getId());
		if (KryptonianCombat.strike(p, e, p.position(), KryptonianConfig.SONIC_DAMAGE, 0.0, 0.0, true)) {
			KryptonianFeats.shatter(p, e);
		}
		ServerLevel level = level(p);
		Vec3 c = middle(e);
		level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 10, 0.3, 0.4, 0.3, 0.5);
		if (!last) {
			sound(level, c, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.3f, 0.6f);
		}
		if (e.isAlive() && !KryptonianCombat.isBoss(e)) {
			double lift = KryptonianConfig.SONIC_LIFT * (1 - Math.max(0, r.dir.y));
			e.setDeltaMovement(r.dir.scale(KryptonianConfig.SONIC_LAUNCH).add(0, lift, 0));
			e.hurtMarked = true;
			KryptonianAbilities.safeLanding(e, p.level().getGameTime()); // the blow is the damage, not the fall
		}
	}

	private static void finish(ServerPlayer p, Run r) {
		RUNS.remove(p.getUUID());
		sync(p, null);
		Kryptonian.setAnim(p, KryptonianState.ANIM_UPPERCUT); // the follow-through
		ServerLevel level = level(p);
		Vec3 at = middle(p).add(r.dir.scale(1.6));
		int n = 0;
		for (int id : r.scooped) {
			if (level.getEntity(id) instanceof LivingEntity e && e.isAlive()) {
				blow(p, r, e, true);
				n++;
			}
		}
		KryptonianCombat.radial(p, at, KryptonianConfig.SONIC_WAVE_RADIUS, KryptonianConfig.SONIC_WAVE_DAMAGE, 1.4, 0.4, r.hit);
		Vec3 burst = middle(p).add(r.dir.scale(4.5)); // past the group, clear of his own eyes
		level.sendParticles(ParticleTypes.SONIC_BOOM, burst.x, burst.y, burst.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.EXPLOSION, burst.x, burst.y, burst.z, 1, 0, 0, 0, 0);
		disc(level, ParticleTypes.CLOUD, at, r.dir, 1.6, 18, 0.25);
		disc(level, ParticleTypes.CLOUD, burst, r.dir, 2.4, 28, 0.35);
		sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), n > 0 ? 1.6f : 1.0f, 1.2f);
		sound(level, at, SoundEvents.PLAYER_ATTACK_STRONG, 1.5f, 0.5f);
		sound(level, at, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.8f, 1.4f);
		KryptonianCombat.shake(level, at, n > 0 ? 0.6f : 0.35f, 11, 22.0);
		// out of it: nearly stopped, off the ground, and flying
		AbilityHelpers.launchSelf(p, r.dir.scale(0.35).add(0, p.onGround() ? 0.45 : 0, 0));
		if (!Kryptonian.isFlying(p) && Kryptonian.solar(p) > 0f) {
			KryptonianFlight.start(p);
		}
	}

	/** A ring of puffs round the line of flight, rolling outward. */
	private static void disc(ServerLevel level, ParticleOptions what, Vec3 c, Vec3 dir, double radius, int points, double speed) {
		Vec3 a = dir.cross(new Vec3(0, 1, 0));
		a = a.lengthSqr() < 1.0e-3 ? new Vec3(1, 0, 0) : a.normalize();
		Vec3 b = a.cross(dir).normalize();
		for (int i = 0; i < points; i++) {
			double t = Math.PI * 2 * i / points;
			Vec3 out = a.scale(Math.cos(t)).add(b.scale(Math.sin(t)));
			Vec3 at = c.add(out.scale(radius));
			level.sendParticles(what, at.x, at.y, at.z, 0, out.x, out.y, out.z, speed); // (count 0: this direction, this speed)
		}
	}
}
