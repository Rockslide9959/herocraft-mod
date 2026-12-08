package com.projecthero.mod.rogue;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.HeroConfig;
import com.projecthero.mod.hero.PowerSuppression;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.mutant.MutantAwakening;
import com.projecthero.mod.squad.Squads;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Rogue's moves. {@link RogueState#move} says what is playing (the client animates from it); {@link #tick} lands the hits on
 * the strike frames.
 *
 * <pre>
 *   R punch_1 punch_2 punch_3      G reach, drain                  X dash        C stolen        V gloves
 *   Z reach_slam, then rise, turn, dive, land (Awakened) or slam_ground
 * </pre>
 */
public final class RogueMoves {
	/** Move ids of the keys (cooldowns, HUD, lang {@code projecthero.rogue.ability.<id>}). */
	public static final String HAYMAKER = "haymaker", DRAIN = "draining_grab", SLAM = "meteor_slam", DASH = "power_dive", GLOVES = "gloves",
			STOLEN = "stolen_power";

	/** What a move needs to remember on the server. */
	private static final class Live {
		int combo;
		long comboUntil;
		LivingEntity target;
		float share;
		float took;
		Vec3 aim = Vec3.ZERO;
		Vec3 last = Vec3.ZERO;
		boolean moved;
		int still;
		final Set<UUID> hit = new HashSet<>();
	}

	private static final Map<UUID, Live> LIVE = new ConcurrentHashMap<>();

	private RogueMoves() {
	}

	static void clearSessionState() {
		LIVE.clear();
	}

	static void forget(UUID id) {
		LIVE.remove(id);
	}

	private static Live live(ServerPlayer p) {
		return LIVE.computeIfAbsent(p.getUUID(), k -> new Live());
	}

	// ---------------------------------------------------------------- reading (both sides unless noted)

	public static String move(Player p) {
		RogueState s = Rogue.peek(p);
		return s == null || !s.hasPower ? "" : s.move;
	}

	public static int age(Player p) {
		RogueState s = Rogue.peek(p);
		return s == null ? 0 : (int) (Rogue.now(p) - s.moveAt);
	}

	/** Her own moves are steering her: the flight keeps its hands off. */
	public static boolean carriesHerself(Player p) {
		return switch (move(p)) {
			case "rise", "turn", "dive", "dash" -> true;
			default -> false;
		};
	}

	static boolean punching(ServerPlayer p) {
		return move(p).startsWith("punch");
	}

	/** Who she has in her grip (server). */
	static LivingEntity holding(ServerPlayer p) {
		Live l = LIVE.get(p.getUUID());
		return l == null || move(p).isEmpty() ? null : l.target;
	}

	// ---------------------------------------------------------------- starting

	private static void play(ServerPlayer p, String move, LivingEntity target) {
		Rogue.edit(p, s -> {
			s.move = move;
			s.moveAt = Rogue.now(p);
			s.target = target == null ? -1 : target.getId();
		});
	}

	static void end(ServerPlayer p) {
		Live l = live(p);
		if (l.target instanceof Mob m) {
			PowerSuppression.release(m);
		}
		l.target = null;
		l.hit.clear();
		if (!move(p).isEmpty()) {
			play(p, "", null);
		}
	}

	/** A key went down. True if a move started. */
	public static boolean use(ServerPlayer p, String id) {
		if (!Rogue.hasPower(p) || !p.isAlive() || p.isSpectator() || Rogue.cooldown(p, id) > 0) {
			return false;
		}
		if (GLOVES.equals(id)) {
			Rogue.edit(p, s -> s.bare = !s.bare);
			Rogue.startCooldown(p, GLOVES, RogueConfig.GLOVES_COOLDOWN);
			Rogue.say(p, Rogue.bare(p) ? "message.projecthero.rogue.gloves_off" : "message.projecthero.rogue.gloves_on", ChatFormatting.YELLOW);
			Rogue.sound(p, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.9f, Rogue.bare(p) ? 1.3f : 0.9f);
			if (move(p).isEmpty()) {
				play(p, "gloves", null);
			}
			return true;
		}
		String now = move(p);
		Live l = live(p);
		if (HAYMAKER.equals(id)) {
			boolean chain = now.startsWith("punch") && age(p) >= RogueConfig.PUNCH_NEXT[Math.max(0, l.combo - 1)];
			if (!now.isEmpty() && !chain) {
				return false;
			}
			if (l.combo > 2 || Rogue.now(p) > l.comboUntil) {
				l.combo = 0;
			}
			l.comboUntil = Rogue.now(p) + RogueConfig.COMBO_WINDOW;
			play(p, "punch_" + ++l.combo, null);
			Rogue.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, l.combo == 3 ? 0.6f : 1.1f);
			if (l.combo == 3) {
				Rogue.startCooldown(p, HAYMAKER, RogueConfig.PUNCH_COOLDOWN);
			}
			return true;
		}
		if (!now.isEmpty()) {
			return false;
		}
		l.hit.clear();
		l.target = null;
		switch (id) {
			case DRAIN -> {
				play(p, "reach", null);
				Rogue.startCooldown(p, DRAIN, RogueConfig.WHIFF_COOLDOWN);
			}
			case SLAM -> {
				play(p, "reach_slam", null);
				Rogue.startCooldown(p, SLAM, RogueConfig.WHIFF_COOLDOWN);
			}
			case DASH -> {
				l.aim = p.getLookAngle();
				if (p.onGround() && l.aim.y < 0.15) {
					l.aim = new Vec3(l.aim.x, 0.08, l.aim.z);
				}
				l.aim = l.aim.normalize();
				l.last = p.position();
				play(p, "dash", null);
				Rogue.startCooldown(p, DASH, RogueConfig.DASH_COOLDOWN);
				Rogue.sound(p, SoundEvents.BREEZE_SHOOT, 0.9f, 0.7f);
			}
			case STOLEN -> {
				if (!RogueSteal.usable(p)) {
					Rogue.say(p, "message.projecthero.rogue.nothing", ChatFormatting.GRAY);
					return false;
				}
				play(p, "stolen", null);
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	// ---------------------------------------------------------------- every tick

	static void tick(ServerPlayer p) {
		String move = move(p);
		if (move.isEmpty()) {
			return;
		}
		if (!p.isAlive() || PowerSuppression.isSuppressed(p) || p.isPassenger()) {
			end(p);
			return;
		}
		Live l = live(p);
		int age = age(p);
		switch (move) {
			case "punch_1", "punch_2", "punch_3" -> tickPunch(p, move.charAt(6) - '1', age);
			case "reach", "reach_slam" -> tickReach(p, l, move.equals("reach"), age);
			case "drain" -> tickDrain(p, l, age);
			case "slam_ground" -> tickGroundSlam(p, l, age);
			case "rise", "turn", "dive" -> tickMeteor(p, l, move, age);
			case "dash" -> tickDash(p, l, age);
			case "stolen" -> {
				if (age == RogueSteal.CAST_AT) {
					RogueSteal.cast(p);
				} else if (age >= RogueSteal.CAST_TICKS) {
					end(p);
				}
			}
			default -> {
				if (age >= (move.equals("gloves") ? RogueConfig.GLOVES_COOLDOWN : RogueConfig.LAND_TICKS)) {
					end(p);
				}
			}
		}
	}

	private static float scale(ServerPlayer p) {
		return Rogue.awakened(p) ? 1f : RogueConfig.TOUCH_FACTOR;
	}

	private static void tickPunch(ServerPlayer p, int i, int age) {
		if (age == RogueConfig.PUNCH_HIT[i]) {
			Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
			boolean any = false;
			for (LivingEntity e : AbilityHelpers.enemiesAround(p, eye, RogueConfig.PUNCH_RANGE)) {
				Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
				boolean close = e.getBoundingBox().inflate(0.4).contains(eye);
				if (!close && to.normalize().dot(look) < 0.6 || !p.hasLineOfSight(e) || !Rogue.hit(p, e, RogueConfig.PUNCH_DAMAGE[i] * scale(p))) {
					continue;
				}
				any = true;
				if (!Rogue.isBoss(e)) {
					AbilityHelpers.knockbackFrom(e, p.position(), RogueConfig.PUNCH_KNOCK[i]);
				}
				Vec3 c = e.getBoundingBox().getCenter().subtract(look.scale(e.getBbWidth() * 0.5));
				p.serverLevel().sendParticles(i == 2 ? ParticleTypes.EXPLOSION : ParticleTypes.CRIT, c.x, c.y, c.z, i == 2 ? 1 : 10, 0.15, 0.15, 0.15, 0.25);
			}
			if (any) {
				Rogue.sound(p, SoundEvents.PLAYER_ATTACK_STRONG, 1f, 0.8f);
				Rogue.sound(p, i == 2 ? SoundEvents.MACE_SMASH_AIR : SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, i == 2 ? 1f : 0.35f, i == 2 ? 0.8f : 1.5f);
			}
		}
		if (age >= RogueConfig.PUNCH_NEXT[i] + 6) {
			end(p);
		}
	}

	/** The hand closes on whoever she aims at; the aim forgives a little. */
	private static LivingEntity grabTarget(ServerPlayer p) {
		LivingEntity aimed = AbilityHelpers.raycastEntity(p, RogueConfig.GRAB_RANGE);
		if (aimed != null && HeroTargets.canHarm(p, aimed)) {
			return aimed;
		}
		LivingEntity best = null;
		double score = 0.75;
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, p.getEyePosition(), RogueConfig.GRAB_RANGE)) {
			double dot = e.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize().dot(p.getLookAngle());
			if (dot > score && p.hasLineOfSight(e)) {
				score = dot;
				best = e;
			}
		}
		return best;
	}

	/** Can she hold it still or lift it (a boss or a dummy no; a player only where the server allows crowd control)? */
	static boolean movable(ServerPlayer p, LivingEntity e) {
		return !Rogue.isBoss(e) && AbilityHelpers.isValidGrabTarget(e, p) && e.getBbWidth() < 2.5f && !e.isPassenger();
	}

	private static void tickReach(ServerPlayer p, Live l, boolean drain, int age) {
		if (age < RogueConfig.GRAB_AT) {
			return;
		}
		if (l.target == null && age == RogueConfig.GRAB_AT) {
			LivingEntity e = grabTarget(p);
			if (e == null) {
				Rogue.sound(p, SoundEvents.PLAYER_ATTACK_WEAK, 0.7f, 1f);
				return;
			}
			l.target = e;
			l.share = e.getHealth() / e.getMaxHealth();
			l.took = 0f;
			Rogue.sound(p, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1f, 0.6f);
			Rogue.sound(p, SoundEvents.PLAYER_ATTACK_STRONG, 0.7f, 0.7f);
			if (drain) {
				Rogue.startCooldown(p, DRAIN, RogueConfig.DRAIN_COOLDOWN);
				play(p, "drain", e);
			} else {
				Rogue.startCooldown(p, SLAM, RogueConfig.SLAM_COOLDOWN);
				l.last = p.position();
				play(p, Rogue.awakened(p) ? "rise" : "slam_ground", e);
			}
			return;
		}
		if (age >= RogueConfig.GRAB_AT + 7) {
			end(p);
		}
	}

	/** Keeps {@code e} at {@code at}, quiet. Players are only pulled back when they drift. */
	private static void hold(LivingEntity e, Vec3 at) {
		e.resetFallDistance();
		if (e instanceof ServerPlayer v) {
			if (v.position().distanceToSqr(at) > 0.5) {
				v.teleportTo(at.x, at.y, at.z);
			}
			v.setDeltaMovement(Vec3.ZERO);
			v.hurtMarked = true;
			return;
		}
		if (e instanceof Mob m) {
			PowerSuppression.suppress(m, 3);
			m.getNavigation().stop();
		}
		e.setPos(at.x, at.y, at.z);
		e.setDeltaMovement(Vec3.ZERO);
		e.hasImpulse = true;
	}

	private static Vec3 flat(ServerPlayer p) {
		return Vec3.directionFromRotation(0, p.getYRot());
	}

	private static boolean lost(ServerPlayer p, LivingEntity e) {
		return e == null || e.isRemoved() || e.level() != p.level() || !HeroTargets.canHarm(p, e) && e.isAlive()
				|| e.distanceTo(p) - e.getBbWidth() * 0.5 > RogueConfig.DRAIN_BREAK;
	}

	// ---------------------------------------------------------------- G

	private static void tickDrain(ServerPlayer p, Live l, int age) {
		LivingEntity e = l.target;
		if (lost(p, e)) {
			end(p);
			return;
		}
		if (movable(p, e)) {
			Vec3 at = p.position().add(flat(p).scale(0.75 + e.getBbWidth() * 0.5));
			if (p.serverLevel().noCollision(e, e.getDimensions(e.getPose()).makeBoundingBox(at).deflate(0.05))) {
				hold(e, at);
			} else {
				hold(e, e.position());
			}
		}
		Vec3 m = p.getDeltaMovement();
		p.setDeltaMovement(0, Rogue.isFlying(p) ? 0 : Math.min(0, m.y), 0);
		p.hurtMarked = true;
		if (age % 2 == 0) {
			drainStream(p, e, 3);
		}
		int every = RogueConfig.DRAIN_TICKS / RogueConfig.DRAIN_PULSES;
		if (age > 0 && age % every == 0) {
			float took = Rogue.hit(p, e, RogueConfig.DRAIN_DAMAGE / RogueConfig.DRAIN_PULSES, p.damageSources().indirectMagic(p, p));
			if (took > 0f) {
				l.took += took;
				p.heal(RogueConfig.DRAIN_HEAL / RogueConfig.DRAIN_PULSES);
			}
			Rogue.sound(p, SoundEvents.WARDEN_HEARTBEAT, 1f, 1f + age * 0.012f);
			Rogue.sound(p, SoundEvents.SOUL_ESCAPE.value(), 1f, 0.7f + age * 0.01f);
		}
		if (age >= RogueConfig.DRAIN_TICKS || !e.isAlive()) {
			if (l.took > 0f) {
				steal(p, e, l.share);
			}
			end(p);
		}
	}

	/** The end of a drain: what she takes, and a step toward the second awakening. Public for the tests. */
	public static void steal(ServerPlayer p, LivingEntity e, float healthShare) {
		RogueSteal.take(p, e);
		if (e instanceof ServerPlayer v) {
			Rogue.weaken(v);
			Rogue.say(v, "message.projecthero.rogue.robbed", ChatFormatting.RED, p.getDisplayName());
		}
		Rogue.drained(p, e, healthShare);
		Vec3 c = p.position().add(0, 1.2, 0);
		p.serverLevel().sendParticles(MutantAwakening.dust(Rogue.DRAIN, 1.5f), c.x, c.y, c.z, 30, 0.4, 0.6, 0.4, 0);
		Rogue.sound(p, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 0.8f, 1.3f);
	}

	/** Life running from {@code e} into her hands. */
	static void drainStream(ServerPlayer p, LivingEntity e, int n) {
		ServerLevel level = p.serverLevel();
		Vec3 to = p.getEyePosition().add(0, -0.35, 0).add(flat(p).scale(0.45));
		for (int i = 0; i < n; i++) {
			Vec3 a = e.getBoundingBox().getCenter().add((p.getRandom().nextDouble() - 0.5) * e.getBbWidth(), (p.getRandom().nextDouble() - 0.5) * e.getBbHeight() * 0.8,
					(p.getRandom().nextDouble() - 0.5) * e.getBbWidth());
			Vec3 at = a.lerp(to, p.getRandom().nextDouble());
			level.sendParticles(MutantAwakening.dust(i % 2 == 0 ? Rogue.DRAIN : 0xF4FFE0, 0.8f), at.x, at.y, at.z, 1, 0.03, 0.03, 0.03, 0);
			Vec3 v = to.subtract(a);
			level.sendParticles(ParticleTypes.SOUL, a.x, a.y, a.z, 0, v.x, v.y, v.z, 0.05);
		}
	}

	// ---------------------------------------------------------------- Z

	private static void tickGroundSlam(ServerPlayer p, Live l, int age) {
		LivingEntity e = l.target;
		if (age < RogueConfig.GROUND_HIT) {
			if (lost(p, e) || !e.isAlive()) {
				end(p);
				return;
			}
			if (movable(p, e)) { // up over her head, then down in front of her
				double t = age <= 9 ? age / 9.0 : 1.0, down = age <= 13 ? 0 : (age - 13) / (double) (RogueConfig.GROUND_HIT - 13);
				hold(e, p.position().add(flat(p).scale((1 - t) * 0.9 + down * 1.4 + 0.1)).add(0, 1.9 * t * (1 - down * down), 0));
			}
			return;
		}
		if (age == RogueConfig.GROUND_HIT) {
			if (e != null && Rogue.hit(p, e, RogueConfig.SLAM_GROUND_DAMAGE) && movable(p, e)) {
				e.setDeltaMovement(0, 0.35, 0);
				e.hurtMarked = true;
			}
			impact(p, p.position().add(flat(p).scale(1.4)), 1.2);
			l.target = null;
		}
		if (age >= RogueConfig.GROUND_TICKS) {
			end(p);
		}
	}

	private static void tickMeteor(ServerPlayer p, Live l, String move, int age) {
		LivingEntity e = l.target;
		if (e == null || e.isRemoved() || e.level() != p.level()) {
			e = null;
		}
		if (age <= 1) {
			l.moved = false;
			l.still = 0;
		}
		l.moved |= Math.abs(p.getY() - l.last.y) > 0.4;
		l.still = Math.abs(p.getY() - l.last.y) < 0.05 ? l.still + 1 : 0;
		// something is in the way. Her client answers late and skips ticks, so only after a few still ones once she has got going (or never does)
		boolean stuck = l.still >= (l.moved ? 5 : 14);
		boolean carry = e != null && e.isAlive() && HeroTargets.canHarm(p, e) && movable(p, e) && e.distanceTo(p) < 12;
		p.resetFallDistance();
		Vec3 pos = p.position();
		switch (move) {
			case "rise" -> {
				drive(p, new Vec3(0, RogueConfig.RISE_SPEED, 0));
				p.serverLevel().sendParticles(ParticleTypes.CLOUD, pos.x, pos.y, pos.z, 2, 0.2, 0, 0.2, 0.02);
				if (age == 1) {
					Rogue.sound(p, SoundEvents.WIND_CHARGE_BURST.value(), 1f, 0.6f);
				}
				if (age >= RogueConfig.RISE_TICKS || stuck) { // (a ceiling)
					play(p, "turn", e);
				}
			}
			case "turn" -> {
				drive(p, new Vec3(0, 0.02, 0));
				if (age >= RogueConfig.TURN_TICKS) {
					play(p, "dive", e);
					Rogue.sound(p, SoundEvents.ELYTRA_FLYING, 0.5f, 1.6f);
					Rogue.sound(p, SoundEvents.BREEZE_SHOOT, 1f, 0.5f);
				}
			}
			default -> {
				Vec3 v = new Vec3(0, -RogueConfig.DIVE_SPEED, 0);
				if (!carry && e != null && e.isAlive() && e.distanceTo(p) < 40) { // a boss stays down there: dive at it
					Vec3 to = e.getBoundingBox().getCenter().subtract(pos);
					v = to.length() < 1 ? v : to.normalize().scale(RogueConfig.DIVE_SPEED);
				}
				drive(p, v);
				p.serverLevel().sendParticles(MutantAwakening.dust(Rogue.YELLOW, 1.6f), pos.x, pos.y + 1, pos.z, 6, 0.3, 0.5, 0.3, 0);
				p.serverLevel().sendParticles(ParticleTypes.FLAME, pos.x, pos.y + 1.5, pos.z, 3, 0.3, 0.4, 0.3, 0.02);
				boolean reached = !carry && e != null && e.getBoundingBox().inflate(1.2).intersects(p.getBoundingBox());
				if (p.onGround() || p.isInWater() || reached || stuck || age >= RogueConfig.DIVE_MAX) {
					meteorHit(p, e);
					if (reached) { // spring back off a boss instead of ending up inside it
						Vec3 away = pos.subtract(e.position()).multiply(1, 0, 1);
						away = (away.lengthSqr() < 0.04 ? flat(p).scale(-1) : away.normalize()).scale(0.4 + e.getBbWidth() * 0.15);
						drive(p, away.add(0, 0.3, 0));
					}
					l.target = null;
					play(p, "land", null);
					return;
				}
			}
		}
		if (carry) {
			Vec3 f = flat(p);
			hold(e, move.equals("rise") ? pos.add(f.scale(0.8)).add(0, 0.3, 0) : pos.add(f.scale(0.5)).add(0, -Math.min(1.2, e.getBbHeight() * 0.6), 0));
		}
		l.last = pos;
	}

	private static void drive(ServerPlayer p, Vec3 v) {
		p.setDeltaMovement(v);
		p.hurtMarked = true;
	}

	private static void meteorHit(ServerPlayer p, LivingEntity e) {
		drive(p, Vec3.ZERO);
		Vec3 c = p.position();
		if (e != null && e.distanceTo(p) < 12 && HeroTargets.canHarm(p, e)) {
			if (movable(p, e)) {
				hold(e, c.add(flat(p).scale(0.6)));
			}
			Rogue.hit(p, e, RogueConfig.SLAM_DAMAGE);
		}
		for (LivingEntity o : AbilityHelpers.enemiesAround(p, c, RogueConfig.SLAM_RADIUS)) {
			if (o != e && Rogue.hit(p, o, RogueConfig.SLAM_SPLASH) && !Rogue.isBoss(o)) {
				AbilityHelpers.knockbackFrom(o, c, 1.0);
			}
		}
		impact(p, c, RogueConfig.SLAM_RADIUS * 0.8);
		Rogue.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 1f, 0.7f);
	}

	/** A slam on the ground: dust, the block's own chips, sound. No block is broken. */
	static void impact(ServerPlayer p, Vec3 c, double radius) {
		ServerLevel level = p.serverLevel();
		BlockState ground = level.getBlockState(BlockPos.containing(c.x, c.y - 0.5, c.z));
		for (int i = 0; i < 40; i++) {
			double a = i * Math.PI / 20;
			Vec3 at = c.add(Math.cos(a) * radius, 0.15, Math.sin(a) * radius);
			if (!ground.isAir()) {
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y, at.z, 3, 0.2, 0.1, 0.2, 0.2);
			}
			if (i % 2 == 0) {
				level.sendParticles(ParticleTypes.CLOUD, c.x, c.y + 0.1, c.z, 0, Math.cos(a), 0.05, Math.sin(a), 0.12 + radius * 0.07);
			}
		}
		Rogue.sound(p, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1f, radius > 2 ? 0.7f : 1f);
	}

	// ---------------------------------------------------------------- X

	private static void tickDash(ServerPlayer p, Live l, int age) {
		p.resetFallDistance();
		Vec3 pos = p.position();
		if (age <= RogueConfig.DASH_WINDUP) {
			drive(p, Vec3.ZERO);
		} else if (age <= RogueConfig.DASH_TICKS) {
			drive(p, l.aim.scale(RogueConfig.DASH_SPEED[Rogue.step(p)]));
			Vec3 step = pos.subtract(l.last);
			for (int i = 0; i <= 2; i++) {
				Vec3 c = l.last.add(step.scale(i / 2.0)).add(0, 0.9, 0).add(l.aim.scale(0.5));
				for (LivingEntity e : AbilityHelpers.enemiesAround(p, c, RogueConfig.DASH_REACH)) {
					if (l.hit.add(e.getUUID()) && Rogue.hit(p, e, RogueConfig.DIVE_DAMAGE * scale(p))) {
						if (!Rogue.isBoss(e)) {
							Vec3 side = e.position().subtract(pos).cross(l.aim).y > 0 ? l.aim.cross(new Vec3(0, 1, 0)) : new Vec3(0, 1, 0).cross(l.aim);
							AbilityHelpers.push(e, side.scale(0.7).add(0, 0.35, 0));
						}
						p.serverLevel().sendParticles(ParticleTypes.EXPLOSION, e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ(), 1, 0, 0, 0, 0);
						Rogue.sound(p, SoundEvents.MACE_SMASH_AIR, 0.8f, 1.1f);
					}
				}
			}
			p.serverLevel().sendParticles(ParticleTypes.CLOUD, pos.x, pos.y + 0.8, pos.z, 2, 0.2, 0.3, 0.2, 0.01);
			p.serverLevel().sendParticles(MutantAwakening.dust(Rogue.YELLOW, 1.2f), pos.x, pos.y + 0.9, pos.z, 2, 0.2, 0.3, 0.2, 0);
		} else {
			drive(p, l.aim.scale(0.25));
			end(p);
		}
		l.last = pos;
	}

	// ---------------------------------------------------------------- V

	/** Once a second with the gloves off: a friend, pet or villager right against her bare skin gets hurt (never killed). */
	static void bareSkin(ServerPlayer p) {
		if (!Rogue.bare(p) || PowerSuppression.isSuppressed(p) || p.isSpectator()) {
			return;
		}
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(0.15), e -> e != p && e.isAlive())) {
			if (!friend(p, e) || e.getHealth() - RogueConfig.TOUCH_FRIEND < RogueConfig.TOUCH_FRIEND_FLOOR) {
				continue;
			}
			e.setHealth(e.getHealth() - RogueConfig.TOUCH_FRIEND);
			e.animateHurt(0f);
			e.level().broadcastDamageEvent(e, e.damageSources().magic());
			drainStream(p, e, 4);
			if (e instanceof ServerPlayer v) {
				Rogue.say(v, "message.projecthero.rogue.touched", ChatFormatting.RED, p.getDisplayName());
			}
		}
	}

	/** Her skin doesn't care about a squad's friendly fire rule; creative players and a server without PvP are still safe. */
	private static boolean friend(ServerPlayer p, LivingEntity e) {
		if (e instanceof Player v) {
			return !v.getAbilities().invulnerable && !v.isSpectator() && p.server.isPvpAllowed() && HeroConfig.get().abilityPvpDamage
					&& Squads.areAllies(p, v);
		}
		return e instanceof AbstractVillager || e instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID());
	}
}
