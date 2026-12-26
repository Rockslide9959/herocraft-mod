package com.projecthero.mod.doomarmour;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.dinocharge.RangerCombat;
import com.projecthero.mod.doctordoom.DoomCombat;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doctordoom.entity.DoomProjectileEntity;
import com.projecthero.mod.doctordoom.entity.DoomRiftEntity;
import com.projecthero.mod.doctordoom.entity.DoombotEntity;
import com.projecthero.mod.doomarmour.data.DoomArmourState;
import com.projecthero.mod.doomarmour.entity.DoomTimeCloneEntity;
import com.projecthero.mod.doomarmour.entity.LegionBotEntity;
import com.projecthero.mod.doomarmour.entity.MysticImpEntity;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.punisher.PunisherControl;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: Doom's moves in a player's hands. The bodies, shots and particles are the boss's ({@code doctordoom}); the aim is a crosshair
 * instead of a threat table, and every hit goes through {@link DoomCombat}, which uses the players' rules for a player and his summons.
 * A move that takes time queues its beats ({@link Run#later}); they are dropped if he dies, leaves or takes the armour off.
 */
public final class DoomArmourMoves {
	/** One player's running moves. Never saved. */
	private static final class Run {
		private final List<Beat> beats = new ArrayList<>();
		private long beamSince = -1L;
		private UUID grabbed;
		private long grabAt;
		private final List<UUID> summons = new ArrayList<>();
		private long legionEnds;

		private void later(long at, Runnable what) {
			beats.add(new Beat(at, what));
		}
	}

	private record Beat(long at, Runnable what) {
	}

	private static final Map<UUID, Run> RUNS = new ConcurrentHashMap<>();

	private DoomArmourMoves() {
	}

	static void clearSessionState() {
		RUNS.clear();
	}

	private static Run run(ServerPlayer p) {
		return RUNS.computeIfAbsent(p.getUUID(), k -> new Run());
	}

	/** Ends everything running; {@code summons}: his bots, clones and imps go too. */
	static void clear(ServerPlayer p, boolean summons) {
		Run r = RUNS.remove(p.getUUID());
		if (r != null && summons && p.getServer() != null) {
			for (UUID id : r.summons) {
				for (ServerLevel l : p.getServer().getAllLevels()) {
					if (l.getEntity(id) instanceof Entity e) {
						DoomFx.poof(l, e.position());
						e.discard();
					}
				}
			}
		}
		DoomArmourState s = DoomArmour.peek(p);
		if (s != null && s.field > 0f) {
			DoomArmourState n = s.copy();
			n.field = 0f;
			DoomArmour.save(p, n);
		}
	}

	public static boolean beaming(Player p) {
		Run r = RUNS.get(p.getUUID());
		return r != null && r.beamSince >= 0L;
	}

	// ---------------------------------------------------------------- using a move

	/** A key press: checks the armour, the rank, the burnout, the cooldown and the bar, then does it. True if it went off. */
	public static boolean use(ServerPlayer p, String move) {
		if (!DoomArmour.ready(p)) {
			DoomArmour.say(p, DoomArmour.worn(p) ? "changing" : "not_worn", ChatFormatting.GRAY);
			return false;
		}
		if (move.equals(DoomArmourKeys.FLIGHT)) {
			DoomArmourFlight.toggle(p);
			return true;
		}
		if (move.equals(DoomArmourKeys.FIELD) && DoomArmour.fieldUp(p)) {
			dropField(p, false); // press again: down
			return true;
		}
		Run r = run(p);
		if (r.beamSince >= 0L || r.grabbed != null) {
			return false; // his hands are full
		}
		int rank = DoomArmourKeys.rankFor(move);
		if (DoomArmour.state(p).rank < rank) {
			DoomArmour.say(p, "needs_rank", ChatFormatting.GRAY, rank);
			return false;
		}
		boolean legion = move.equals(DoomArmourKeys.LEGION), sorcery = DoomArmour.sorcery(p);
		if (DoomArmour.burnout(p, sorcery) > 0 || legion && DoomArmour.burnout(p, !sorcery) > 0) {
			DoomArmour.say(p, "burnt_out", ChatFormatting.RED);
			return false;
		}
		if (DoomArmour.cooldownRemaining(p, move) > 0) {
			return false;
		}
		float cost = DoomArmourKeys.cost(move);
		DoomArmourState s = DoomArmour.state(p);
		if ((sorcery || legion ? s.sorceryBar : cost) < cost || (!sorcery || legion ? s.reactor : cost) < cost) {
			DoomArmour.say(p, legion ? "low_both" : sorcery ? "low_sorcery" : "low_reactor", ChatFormatting.GRAY);
			return false;
		}
		if (!begin(p, (ServerLevel) p.level(), r, move)) {
			return false;
		}
		if (!move.equals(DoomArmourKeys.BEAM)) { // the beam pays as it burns, and cools down when it stops
			DoomArmour.spend(p, legion || sorcery, cost);
			if (legion) {
				DoomArmour.spend(p, false, cost);
			}
			if (!move.equals(DoomArmourKeys.FIELD)) { // the field cools down when it falls
				DoomArmour.cool(p, move, DoomArmourKeys.cooldown(move));
			}
		}
		return true;
	}

	private static boolean begin(ServerPlayer p, ServerLevel level, Run r, String move) {
		switch (move) {
			case DoomArmourKeys.BEAM -> {
				r.beamSince = level.getGameTime();
				DoomArmour.anim(p, DoomArmourState.ANIM_BEAM);
				DoomArmour.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.8f);
				return true;
			}
			case DoomArmourKeys.FIELD -> raiseField(p, level);
			case DoomArmourKeys.MISSILES -> missiles(p, level, r);
			case DoomArmourKeys.GRAB -> {
				return grab(p, level, r);
			}
			case DoomArmourKeys.ORBITAL -> {
				return orbital(p, level, r);
			}
			case DoomArmourKeys.REPULSE -> repulse(p, level, r);
			case DoomArmourKeys.BOLTS -> bolts(p, level, r);
			case DoomArmourKeys.BIND -> bind(p, level, r);
			case DoomArmourKeys.CLONES -> clones(p, level, r);
			case DoomArmourKeys.DEMONS -> demons(p, level, r);
			case DoomArmourKeys.TELEPORT -> {
				return teleport(p, level);
			}
			case DoomArmourKeys.BANDS -> bands(p, level, r);
			case DoomArmourKeys.HEX -> hex(p, level, r);
			case DoomArmourKeys.LEGION -> legion(p, level, r);
			default -> {
				return false;
			}
		}
		return true;
	}

	static void tick(ServerPlayer p) {
		Run r = RUNS.get(p.getUUID());
		if (r == null || !(p.level() instanceof ServerLevel level)) {
			return;
		}
		long now = level.getGameTime();
		if (!r.beats.isEmpty()) {
			List<Beat> due = new ArrayList<>(r.beats);
			due.removeIf(b -> b.at() > now);
			r.beats.removeAll(due);
			due.sort(Comparator.comparingLong(Beat::at));
			due.forEach(b -> b.what().run());
		}
		if (r.beamSince >= 0L) {
			beam(p, level, r, (int) (now - r.beamSince));
		}
		if (r.grabbed != null) {
			holdGrab(p, level, r, (int) (now - r.grabAt));
		}
		DoomArmourState s = DoomArmour.state(p);
		if (s.field > 0f && now >= s.fieldUntil) {
			dropField(p, false);
		}
		if (r.legionEnds > 0L && now >= r.legionEnds) {
			r.legionEnds = 0L;
			if (DoomArmour.god(p)) {
				judgement(p, level);
			}
		}
		if (now % 100 == 0) {
			r.summons.removeIf(id -> level.getEntity(id) == null);
		}
	}

	// ---------------------------------------------------------------- aiming

	/** The right gauntlet. */
	public static Vec3 hand(Player p, boolean right) {
		Vec3 look = p.getLookAngle();
		float yaw = p.getYRot() * Mth.DEG_TO_RAD;
		Vec3 side = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw)).scale(right ? 0.38 : -0.38);
		return p.getEyePosition().add(side).add(look.scale(0.55)).add(0, -0.35, 0);
	}

	/** The ground where he is aiming, at most {@code range} away. */
	private static Vec3 groundAim(ServerPlayer p, ServerLevel level, double range) {
		Vec3 at = AbilityHelpers.aimPoint(p, range);
		BlockHitResult down = level.clip(new ClipContext(at.add(0, 0.3, 0), at.add(0, -24, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		return down.getType() == HitResult.Type.MISS ? at : down.getLocation();
	}

	/** Enemies he is looking toward, best aimed first. */
	private static List<LivingEntity> inView(ServerPlayer p, double range, double minDot) {
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		List<LivingEntity> out = AbilityHelpers.hostilesAround(p, p.position(), range);
		out = new ArrayList<>(out);
		out.removeIf(e -> !p.hasLineOfSight(e) || e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) < minDot);
		out.sort(Comparator.comparingDouble(e -> -e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look)));
		LivingEntity aimed = AbilityHelpers.raycastEntity(p, range);
		if (aimed != null && HeroTargets.canHarm(p, aimed)) {
			out.remove(aimed);
			out.add(0, aimed);
		}
		return out;
	}

	private static void root(LivingEntity e, int mobs, int players, int bosses) {
		if (RangerCombat.isBoss(e)) {
			AbilityHelpers.applyControl(e, MobEffects.MOVEMENT_SLOWDOWN, bosses, 2);
		} else {
			PunisherControl.stun(e, e instanceof Player ? players : mobs);
		}
	}

	private static float dmg(ServerPlayer p, float base) {
		return DoomArmour.damage(p, base);
	}

	// ---------------------------------------------------------------- Tech

	static void releaseBeam(ServerPlayer p) {
		Run r = RUNS.get(p.getUUID());
		if (r == null || r.beamSince < 0L) {
			return;
		}
		r.beamSince = -1L;
		DoomArmour.anim(p, DoomArmourState.ANIM_NONE);
		DoomArmour.cool(p, DoomArmourKeys.BEAM, DoomArmourConfig.BEAM_COOLDOWN);
		DoomArmour.sound(p, SoundEvents.BEACON_DEACTIVATE, 0.6f, 1.8f);
	}

	private static void beam(ServerPlayer p, ServerLevel level, Run r, int e) {
		if (!DoomArmour.ready(p) || !p.isAlive()) {
			releaseBeam(p);
			return;
		}
		Vec3 from = hand(p, true), look = p.getLookAngle();
		if (e < DoomArmourConfig.BEAM_CHARGE) {
			DoomFx.forced(level, DoomFx.GREEN, from, 3, 0.1, 0.0);
			return;
		}
		if (e % DoomArmourConfig.REFILL_EVERY == 0) {
			boolean paid = DoomArmour.spend(p, false, Math.min(DoomArmourConfig.BEAM_COST, DoomArmour.state(p).reactor));
			if (!paid || DoomArmour.state(p).reactor <= 0f) {
				releaseBeam(p);
				return;
			}
		}
		Vec3 far = p.getEyePosition().add(look.scale(DoomArmourConfig.BEAM_RANGE));
		HitResult eyeHit = level.clip(new ClipContext(p.getEyePosition(), far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 stop = eyeHit.getLocation();
		BeamClash.report(p, from, look, DoomArmourConfig.BEAM_RANGE, 2.0f, 0x3CFF6A);
		if (BeamClash.inClash(p)) {
			return;
		}
		if (e % DoomArmourConfig.BEAM_EVERY == 0) {
			for (LivingEntity v : DoomCombat.alongRay(level, p, from, stop, 0.5)) {
				if (DoomCombat.hit(p, v, dmg(p, DoomArmourConfig.BEAM_DAMAGE), true)) {
					DoomFx.forced(level, ParticleTypes.ELECTRIC_SPARK, v.getX(), v.getY() + v.getBbHeight() * 0.5, v.getZ(), 4, 0.2, 0.3, 0.2, 0.1);
				}
			}
			DoomFx.forced(level, DoomFx.GREEN_BIG, stop, 4, 0.2, 0.05);
		}
		if (e % 10 == 8) {
			DoomArmour.sound(p, SoundEvents.BEACON_AMBIENT, 1.2f, 1.8f);
		}
	}

	private static void raiseField(ServerPlayer p, ServerLevel level) {
		DoomArmourState n = DoomArmour.state(p).copy();
		n.field = DoomArmourConfig.FIELD_SOAK;
		n.fieldUntil = level.getGameTime() + DoomArmourConfig.FIELD_TICKS;
		n.animId = DoomArmourState.ANIM_FIELD;
		n.animStart = level.getGameTime();
		DoomArmour.save(p, n);
		DoomArmour.sound(p, SoundEvents.BEACON_ACTIVATE, 0.9f, 1.6f);
	}

	/** The field comes down; {@code broken}: it bursts and throws attackers back. */
	static void dropField(ServerPlayer p, boolean broken) {
		DoomArmourState n = DoomArmour.state(p).copy();
		if (n.field <= 0f && !broken) {
			return;
		}
		n.field = 0f;
		n.fieldUntil = 0L;
		DoomArmour.save(p, n);
		DoomArmour.cool(p, DoomArmourKeys.FIELD, DoomArmourConfig.FIELD_COOLDOWN);
		DoomArmour.sound(p, broken ? SoundEvents.SHIELD_BREAK : SoundEvents.BEACON_DEACTIVATE, 1.0f, broken ? 0.7f : 1.6f);
		if (broken && p.level() instanceof ServerLevel level) {
			DoomFx.forced(level, DoomFx.GREEN_BIG, p.position().add(0, 1, 0), 40, 1.2, 0.2);
			for (LivingEntity v : DoomCombat.around(level, p, p.position().add(0, 1, 0), 4.0)) {
				AbilityHelpers.knockbackFrom(v, p.position(), 1.2);
			}
		}
	}

	/** How the 8 missiles are shared: one target gets at most {@link DoomArmourConfig#MISSILE_PER_TARGET}, the rest go round it. */
	public static int targetOf(int missile, int targets) {
		int t = targets == 0 ? -1 : missile % targets;
		return targets > 0 && missile / targets >= DoomArmourConfig.MISSILE_PER_TARGET ? -1 : t;
	}

	private static void missiles(ServerPlayer p, ServerLevel level, Run r) {
		List<LivingEntity> marks = inView(p, DoomArmourConfig.MISSILE_RANGE, 0.35);
		List<LivingEntity> targets = List.copyOf(marks.subList(0, Math.min(DoomArmourConfig.MISSILE_MARKS, marks.size())));
		Vec3 aim = targets.isEmpty() ? groundAim(p, level, DoomArmourConfig.MISSILE_RANGE) : targets.get(0).position();
		Map<UUID, Integer> landed = new HashMap<>();
		for (LivingEntity t : targets) {
			DoomFx.ring(level, DoomFx.RED, t.position().add(0, 0.15, 0), 1.4, 16);
		}
		long now = level.getGameTime();
		for (int i = 0; i < DoomArmourConfig.MISSILES; i++) {
			int which = targetOf(i, targets.size());
			double a = i * Math.PI * 2 / DoomArmourConfig.MISSILES;
			Vec3 spread = new Vec3(Math.cos(a), 0, Math.sin(a)).scale(targets.isEmpty() ? 2.4 : 2.8);
			boolean right = i % 2 == 0;
			r.later(now + 4 + (long) i * DoomArmourConfig.MISSILE_GAP, () -> {
				LivingEntity t = which < 0 ? null : targets.get(which);
				Vec3 dest = t != null && t.isAlive() ? t.position().add(t.getDeltaMovement().multiply(4, 0, 4)) : aim.add(spread);
				Vec3 from = p.position().add(hand(p, right).subtract(p.position()).multiply(1.2, 0, 1.2)).add(0, 1.6, 0);
				DoomProjectileEntity.lob(level, p, DoomProjectileEntity.MISSILE, from, dest, DoomArmourConfig.MISSILE_FLIGHT, dmg(p, DoomArmourConfig.MISSILE_DAMAGE))
						.limit(v -> landed.merge(v.getUUID(), 1, Integer::sum) <= DoomArmourConfig.MISSILE_PER_TARGET);
				DoomArmour.sound(p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.9f, 0.8f);
			});
		}
		DoomArmour.anim(p, DoomArmourState.ANIM_MISSILES);
	}

	private static boolean grab(ServerPlayer p, ServerLevel level, Run r) {
		LivingEntity t = null;
		for (LivingEntity e : inView(p, DoomArmourConfig.GRAB_RANGE, 0.8)) {
			t = e;
			break;
		}
		if (t == null) {
			DoomArmour.say(p, "no_target", ChatFormatting.GRAY);
			return false;
		}
		r.grabbed = t.getUUID();
		r.grabAt = level.getGameTime();
		Vec3 to = t.position().subtract(p.position());
		if (to.length() > 2.5) { // the lunge
			AbilityHelpers.launchSelf(p, to.normalize().scale(Math.min(1.2, to.length() * 0.18)).add(0, 0.1, 0));
		}
		DoomArmour.anim(p, DoomArmourState.ANIM_GRAB);
		DoomArmour.sound(p, SoundEvents.CHAIN_PLACE, 1.0f, 0.6f);
		return true;
	}

	private static void holdGrab(ServerPlayer p, ServerLevel level, Run r, int e) {
		LivingEntity v = level.getEntity(r.grabbed) instanceof LivingEntity l && l.isAlive() ? l : null;
		boolean lift = v != null && AbilityHelpers.isValidGrabTarget(v, p) && !RangerCombat.isBoss(v);
		if (v == null || !HeroTargets.canHarm(p, v) || v.distanceToSqr(p) > 14 * 14) {
			r.grabbed = null;
			DoomArmour.anim(p, DoomArmourState.ANIM_NONE);
			return;
		}
		Vec3 fwd = Vec3.directionFromRotation(0f, p.getYRot());
		if (lift) {
			Vec3 want = p.position().add(fwd.scale(1.3 + v.getBbWidth() * 0.5)).add(0, 0.5, 0);
			Vec3 at = e < 6 ? v.position().lerp(want, 0.4) : want;
			if (level.noCollision(v, v.getDimensions(v.getPose()).makeBoundingBox(at))) { // never pushed into a wall
				v.teleportTo(at.x, at.y, at.z);
			}
			v.setDeltaMovement(Vec3.ZERO);
			v.fallDistance = 0;
			v.hurtMarked = true;
		}
		if (e % 2 == 0) {
			DoomFx.forced(level, ParticleTypes.ELECTRIC_SPARK, v.getX(), v.getY() + v.getBbHeight() * 0.5, v.getZ(), 5, 0.3, 0.5, 0.3, 0.2);
			DoomFx.line(level, DoomFx.GREEN, hand(p, true), v.getBoundingBox().getCenter(), 0.4);
		}
		if (e % 10 == 5 && e < DoomArmourConfig.GRAB_HOLD) {
			DoomCombat.hit(p, v, dmg(p, DoomArmourConfig.GRAB_SHOCK), true);
			DoomFx.sound(level, v.position(), SoundEvents.LIGHTNING_BOLT_IMPACT, 0.5f, 1.6f);
		}
		if (e >= DoomArmourConfig.GRAB_HOLD) {
			r.grabbed = null;
			if (lift) {
				DoomCombat.hit(p, v, dmg(p, DoomArmourConfig.GRAB_THROW), true);
				v.setDeltaMovement(fwd.x * 1.8, 0.7, fwd.z * 1.8);
				v.hurtMarked = true;
			}
			DoomArmour.anim(p, DoomArmourState.ANIM_NONE);
			DoomArmour.sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0f, 0.7f);
		}
	}

	/** Is {@code at} in the strike's lane (centre, flat direction)? */
	public static boolean inStrike(Vec3 centre, Vec3 dir, Vec3 at) {
		double x = at.x - centre.x, z = at.z - centre.z;
		return Math.abs(x * dir.x + z * dir.z) <= DoomArmourConfig.ORBITAL_HALF_LENGTH && Math.abs(-x * dir.z + z * dir.x) <= DoomArmourConfig.ORBITAL_HALF_WIDTH
				&& Math.abs(at.y - centre.y) < 6.0;
	}

	private static boolean orbital(ServerPlayer p, ServerLevel level, Run r) {
		Vec3 c = groundAim(p, level, DoomArmourConfig.ORBITAL_RANGE);
		Vec3 dir = Vec3.directionFromRotation(0f, p.getYRot());
		Vec3 perp = new Vec3(-dir.z, 0, dir.x);
		long now = level.getGameTime();
		double len = DoomArmourConfig.ORBITAL_HALF_LENGTH;
		for (int k = 0; k < DoomArmourConfig.ORBITAL_WARN; k += 4) {
			r.later(now + k, () -> {
				for (int s = -1; s <= 1; s += 2) {
					Vec3 mid = c.add(perp.scale(s * DoomArmourConfig.ORBITAL_HALF_WIDTH)).add(0, 0.2, 0);
					DoomFx.line(level, DoomFx.RED, mid.subtract(dir.scale(len)), mid.add(dir.scale(len)), 1.0);
				}
			});
		}
		r.later(now + DoomArmourConfig.ORBITAL_WARN, () -> {
			for (LivingEntity v : DoomCombat.around(level, p, c, len + 6)) {
				if (inStrike(c, dir, v.position())) {
					DoomCombat.hit(p, v, dmg(p, DoomArmourConfig.ORBITAL_DAMAGE), true);
				}
			}
			for (double k = -len; k <= len; k += 3) {
				Vec3 at = c.add(dir.scale(k));
				DoomFx.column(level, ParticleTypes.END_ROD, at, 14, 1.4);
				DoomFx.forced(level, DoomFx.GREEN_BIG, at.x, at.y + 0.4, at.z, 3, 1.0, 0.2, 1.0, 0.02);
			}
			DoomFx.forced(level, ParticleTypes.EXPLOSION, c.x, c.y + 0.5, c.z, 6, 1.5, 0.2, 1.5, 0);
			DoomFx.sound(level, c, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.4f, 1.4f);
			DoomFx.shake(level, c, 0.7f, 10, 30);
		});
		DoomArmour.anim(p, DoomArmourState.ANIM_ORBITAL);
		DoomArmour.sound(p, SoundEvents.BEACON_POWER_SELECT, 1.0f, 0.6f);
		return true;
	}

	private static void repulse(ServerPlayer p, ServerLevel level, Run r) {
		DoomArmour.anim(p, DoomArmourState.ANIM_REPULSE);
		DoomFx.forced(level, ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1.2, p.getZ(), 12, 0.3, 0.3, 0.3, 0.1);
		r.later(level.getGameTime() + DoomArmourConfig.REPULSE_WIND, () -> {
			Vec3 c = p.position().add(0, 1, 0);
			for (LivingEntity v : DoomCombat.around(level, p, c, DoomArmourConfig.REPULSE_RADIUS)) {
				if (DoomCombat.hit(p, v, dmg(p, DoomArmourConfig.REPULSE_DAMAGE), true)) {
					AbilityHelpers.knockbackFrom(v, p.position(), 1.6);
				}
			}
			for (Projectile shot : level.getEntitiesOfClass(Projectile.class, new AABB(c, c).inflate(DoomArmourConfig.REPULSE_RADIUS), s -> s.getOwner() != p)) {
				Vec3 out = shot.position().subtract(c);
				out = out.lengthSqr() < 1.0e-4 ? p.getLookAngle() : out.normalize();
				shot.setDeltaMovement(out.scale(Math.max(0.8, shot.getDeltaMovement().length())));
				shot.hurtMarked = true;
			}
			for (int i = 0; i < 4; i++) {
				DoomFx.ring(level, DoomFx.GREEN_BIG, p.position().add(0, 0.4 + i * 0.4, 0), 2.0 + i * 1.6, 30);
			}
			DoomArmour.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.9f, 1.4f);
		});
	}

	// ---------------------------------------------------------------- Sorcery

	private static void bolts(ServerPlayer p, ServerLevel level, Run r) {
		List<LivingEntity> seen = inView(p, DoomArmourConfig.BOLT_RANGE, 0.9);
		LivingEntity t = seen.isEmpty() ? null : seen.get(0);
		DoomArmour.anim(p, DoomArmourState.ANIM_BOLTS);
		for (int i = 0; i < DoomArmourConfig.BOLTS; i++) {
			boolean right = i % 2 == 0;
			r.later(level.getGameTime() + 1 + (long) i * DoomArmourConfig.BOLT_GAP, () -> {
				DoomProjectileEntity.shoot(level, p, DoomProjectileEntity.BOLT, hand(p, right), t != null && t.isAlive() ? t : null, DoomArmourConfig.BOLT_SPEED,
						dmg(p, DoomArmourConfig.BOLT_DAMAGE)).homing(DoomArmourConfig.BOLT_HOMING);
				DoomArmour.sound(p, SoundEvents.EVOKER_CAST_SPELL, 0.5f, 1.5f);
			});
		}
		// the clones copy it
		for (UUID id : r.summons) {
			if (level.getEntity(id) instanceof DoomTimeCloneEntity c) {
				c.copyShot(t);
			}
		}
	}

	private static void bind(ServerPlayer p, ServerLevel level, Run r) {
		Vec3 c = groundAim(p, level, DoomArmourConfig.BIND_RANGE);
		long now = level.getGameTime();
		for (int k = 0; k < DoomArmourConfig.BIND_WARN; k += 3) {
			r.later(now + k, () -> DoomFx.runes(level, c, DoomArmourConfig.BIND_RADIUS, level.getGameTime()));
		}
		r.later(now + DoomArmourConfig.BIND_WARN, () -> {
			for (LivingEntity v : DoomCombat.around(level, p, c, DoomArmourConfig.BIND_RADIUS + 0.5)) {
				if (DoomCombat.hit(p, v, dmg(p, DoomArmourConfig.BIND_DAMAGE), true)) {
					root(v, DoomArmourConfig.BIND_MOBS, DoomArmourConfig.BIND_PLAYERS, DoomArmourConfig.BIND_BOSSES);
					DoomFx.runes(level, v.position(), 0.9, level.getGameTime());
				}
			}
			DoomFx.ring(level, DoomFx.GREEN_BIG, c.add(0, 0.3, 0), DoomArmourConfig.BIND_RADIUS, 40);
			DoomFx.sound(level, c, SoundEvents.CHAIN_PLACE, 1.5f, 0.6f);
		});
		DoomArmour.anim(p, DoomArmourState.ANIM_BIND);
		DoomArmour.sound(p, SoundEvents.EVOKER_PREPARE_ATTACK, 0.7f, 1.2f);
	}

	private static void clones(ServerPlayer p, ServerLevel level, Run r) {
		DoomArmour.anim(p, DoomArmourState.ANIM_CLONES);
		for (int i = 0; i < DoomArmourConfig.CLONES; i++) {
			DoomTimeCloneEntity c = DoomTimeCloneEntity.spawn(level, p, i);
			if (c != null) {
				r.summons.add(c.getUUID());
			}
		}
		DoomArmour.sound(p, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.0f, 0.7f);
	}

	private static void demons(ServerPlayer p, ServerLevel level, Run r) {
		DoomArmour.anim(p, DoomArmourState.ANIM_DEMONS);
		for (int i = 0; i < DoomArmourConfig.IMPS; i++) {
			double a = i * Math.PI * 2 / DoomArmourConfig.IMPS;
			MysticImpEntity m = MysticImpEntity.spawn(level, p, p.position().add(Math.cos(a) * 2, 1.5, Math.sin(a) * 2));
			if (m != null) {
				r.summons.add(m.getUUID());
			}
		}
		DoomArmour.sound(p, SoundEvents.EVOKER_PREPARE_SUMMON, 0.8f, 0.8f);
	}

	/** Where a teleport along the look lands: the furthest spot he fits in, never past a wall. Null: nowhere. */
	public static Vec3 landing(ServerPlayer p, ServerLevel level) {
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		HitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(DoomArmourConfig.TELEPORT_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		double far = hit.getLocation().distanceTo(eye);
		for (double d = far; d >= 1.5; d -= 0.25) {
			Vec3 at = eye.add(look.scale(d));
			for (double drop : new double[] { p.getEyeHeight(), 0.1, 1.0 }) { // eyes there, or standing on what he aimed at
				Vec3 feet = at.subtract(0, drop, 0);
				if (level.noCollision(p, p.getDimensions(p.getPose()).makeBoundingBox(feet)) && level.getWorldBorder().isWithinBounds(feet.x, feet.z)
						&& feet.y > level.getMinBuildHeight()) {
					return feet;
				}
			}
		}
		return null;
	}

	private static boolean teleport(ServerPlayer p, ServerLevel level) {
		Vec3 to = landing(p, level);
		if (to == null || p.isPassenger()) {
			return false;
		}
		DoomFx.poof(level, p.position());
		DoomArmour.sound(p, SoundEvents.ENDERMAN_TELEPORT, 0.8f, 0.6f);
		p.teleportTo(to.x, to.y, to.z);
		p.resetFallDistance();
		DoomFx.poof(level, to.subtract(Vec3.directionFromRotation(0f, p.getYRot()).scale(1.3))); // behind him: never over his own view
		DoomArmour.anim(p, DoomArmourState.ANIM_TELEPORT);
		return true;
	}

	private static void bands(ServerPlayer p, ServerLevel level, Run r) {
		Vec3 eye = p.getEyePosition();
		Vec3 to = level.clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(DoomArmourConfig.BANDS_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p))
				.getLocation();
		Vec3 from = hand(p, true);
		long now = level.getGameTime();
		for (int k = 0; k < DoomArmourConfig.BANDS_WARN; k += 2) {
			r.later(now + k, () -> DoomFx.line(level, DoomFx.CRIMSON, from, to, 1.0));
		}
		r.later(now + DoomArmourConfig.BANDS_WARN, () -> {
			for (LivingEntity v : DoomCombat.alongRay(level, p, from, to, 1.0)) {
				if (DoomCombat.hit(p, v, dmg(p, DoomArmourConfig.BANDS_DAMAGE), true)) {
					root(v, DoomArmourConfig.BANDS_MOBS, DoomArmourConfig.BANDS_PLAYERS, DoomArmourConfig.BANDS_PLAYERS);
					for (double y = 0.3; y < v.getBbHeight(); y += 0.5) {
						DoomFx.ring(level, DoomFx.CRIMSON, v.position().add(0, y, 0), v.getBbWidth() * 0.5 + 0.35, 12);
					}
				}
			}
			DoomArmour.sound(p, SoundEvents.CHAIN_BREAK, 1.2f, 0.6f);
		});
		DoomArmour.anim(p, DoomArmourState.ANIM_BANDS);
	}

	private static void hex(ServerPlayer p, ServerLevel level, Run r) {
		Vec3 feet = p.position();
		Vec3 c = new Vec3(feet.x, DoombotEntity.groundAt(level, feet.x, feet.z, feet.y), feet.z);
		if (feet.y - c.y > 4) {
			c = feet; // high in the air: the rings go off round him
		}
		Vec3 centre = c;
		Set<UUID> struck = new HashSet<>();
		long now = level.getGameTime();
		for (int k = 0; k < 3; k++) {
			double in = k * 4.0, out = in + 4.0;
			int points = 20 + k * 14;
			long fire = now + DoomArmourConfig.HEX_WARN + (long) k * DoomArmourConfig.HEX_GAP;
			for (long w = Math.max(now, fire - 12); w < fire; w += 4) {
				r.later(w, () -> DoomFx.band(level, DoomFx.RED, centre.add(0, 0.15, 0), in, out, points));
			}
			float pitch = 0.7f + k * 0.2f;
			r.later(fire, () -> {
				for (LivingEntity v : DoomCombat.around(level, p, centre, out + 1.5)) {
					double dx = v.getX() - centre.x, dz = v.getZ() - centre.z, d = Math.sqrt(dx * dx + dz * dz);
					if (d >= in && d < out && Math.abs(v.getY() - centre.y) < 4 && struck.add(v.getUUID())) {
						DoomCombat.hit(p, v, dmg(p, DoomArmourConfig.HEX_DAMAGE), true);
					}
				}
				DoomFx.band(level, DoomFx.GREEN_BIG, centre.add(0, 0.5, 0), in, out, points + 10);
				DoomFx.sound(level, centre, SoundEvents.EVOKER_CAST_SPELL, 1.2f, pitch);
			});
		}
		DoomArmour.anim(p, DoomArmourState.ANIM_HEX);
	}

	// ---------------------------------------------------------------- Doom's Legion

	private static void legion(ServerPlayer p, ServerLevel level, Run r) {
		DoomArmour.anim(p, DoomArmourState.ANIM_LEGION);
		Vec3 back = Vec3.directionFromRotation(0f, p.getYRot()).scale(-1);
		Vec3 side = new Vec3(-back.z, 0, back.x);
		List<Vec3> rifts = new ArrayList<>();
		for (int i = -1; i <= 1; i++) {
			Vec3 at = p.position().add(back.scale(i == 0 ? 3.5 : 2.5)).add(side.scale(i * 3.5));
			rifts.add(at);
			DoomRiftEntity.open(level, at, i == 0 ? 1.4f : 1.1f, null, 0, "").life(DoomArmourConfig.LEGION_OPEN + 30);
		}
		DoomArmour.sound(p, SoundEvents.END_PORTAL_SPAWN, 0.8f, 0.7f);
		long now = level.getGameTime();
		r.later(now + DoomArmourConfig.LEGION_OPEN, () -> {
			for (LivingEntity v : DoomCombat.around(level, p, p.position().add(0, 1, 0), DoomArmourConfig.LEGION_RADIUS)) {
				if (DoomCombat.hit(p, v, dmg(p, DoomArmourConfig.LEGION_BURST), true)) {
					AbilityHelpers.knockbackFrom(v, p.position(), 1.2);
				}
			}
			DoomFx.ring(level, DoomFx.RIFT_BIG, p.position().add(0, 0.3, 0), DoomArmourConfig.LEGION_RADIUS, 50);
			DoomFx.shake(level, p.position(), 0.8f, 14, 32);
			DoomArmour.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 0.7f);
			byte[] roles = { DoombotEntity.SENTINEL, DoombotEntity.BRUISER, DoombotEntity.BLASTER, DoombotEntity.BLASTER, DoombotEntity.BRUISER,
					DoombotEntity.BLASTER };
			int n = DoomArmour.god(p) ? DoomArmourConfig.LEGION_BOTS_GOD : DoomArmourConfig.LEGION_BOTS;
			for (int i = 0; i < n; i++) {
				LegionBotEntity b = LegionBotEntity.spawn(level, p, rifts.get(i % 3).add(0, 0.6, 0), roles[i], DoomArmourConfig.LEGION_LIFE);
				if (b != null) {
					r.summons.add(b.getUUID());
				}
			}
			r.legionEnds = level.getGameTime() + DoomArmourConfig.LEGION_LIFE;
		});
	}

	/** Rank IV: as the Legion leaves, a sun of gold light strikes every enemy round him. */
	private static void judgement(ServerPlayer p, ServerLevel level) {
		Vec3 c = p.position().add(0, 1, 0);
		for (LivingEntity v : AbilityHelpers.hostilesAround(p, c, DoomArmourConfig.JUDGEMENT_RADIUS)) {
			if (DoomCombat.hit(p, v, dmg(p, DoomArmourConfig.JUDGEMENT), true)) {
				DoomFx.column(level, DoomFx.GOLD_BIG, v.position(), 8, 0.5);
			}
		}
		DoomFx.forced(level, ParticleTypes.FLASH, p.getX(), p.getY() + 5, p.getZ(), 1, 0, 0, 0, 0);
		DoomFx.ring(level, DoomFx.GOLD_BIG, p.position().add(0, 0.3, 0), DoomArmourConfig.JUDGEMENT_RADIUS, 60);
		DoomArmour.sound(p, SoundEvents.TOTEM_USE, 1.2f, 0.6f);
	}
}
