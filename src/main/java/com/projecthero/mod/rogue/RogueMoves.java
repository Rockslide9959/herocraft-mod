package com.projecthero.mod.rogue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.HeroConfig;
import com.projecthero.mod.hero.PowerSuppression;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.hero.power.p05.GeoBoulderEntity;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Rogue's moves, v0.18.5 moveset rework (docs/ROGUE_MOVESET_PROPOSAL.md). {@link RogueState#move} says what is playing (the client
 * animates from it); {@link #tick} lands the hits on the strike frames.
 *
 * <pre>
 *   R       punch_1 punch_2 punch_3 (Southern Haymaker)
 *   G       reach, then drain (held, gloves off; Total Drain at the end) or grapple (gloves on: Grapple Throw)
 *   Z       reach_slam, then rise, turn, dive, land (Awakened Meteor Slam) or slam_ground
 *   Shift+Z nova (Life-Force Nova) / surge_rise, surge, dive, land (Awakened: Everyone at Once)
 *   X       dash (Power Dive / Flying Punch)
 *   Shift+X roll (Brawler Roll) / liftoff (Awakened)
 *   C       stolen (Psyche Strike)          Shift+C wreck (Wrecking Throw), or throws whoever she holds
 *   V       gloves                          Shift+V the psyche wheel (client screen)
 * </pre>
 */
public final class RogueMoves {
	/** Move ids of the keys (cooldowns, HUD, lang {@code projecthero.rogue.ability.<id>}). */
	public static final String HAYMAKER = "haymaker", DRAIN = "draining_grab", SLAM = "meteor_slam", ULTIMATE = "ultimate", DASH = "power_dive",
			EVADE = "evade", STOLEN = "stolen_power", WRECK = "wrecking_throw", GLOVES = "gloves", WHEEL = "psyche_wheel";

	/** What a move needs to remember on the server. */
	private static final class Live {
		int combo;
		long comboUntil;
		LivingEntity target;
		float share;
		boolean total;
		Vec3 aim = Vec3.ZERO;
		Vec3 last = Vec3.ZERO;
		boolean moved;
		int still;
		boolean surge;
		List<String> casts = new ArrayList<>();
		GeoBoulderEntity boulder;
		long untouchableUntil;
		long counterUntil;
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

	/**
	 * v0.18.7 (the known issue: a held target took 20% extra from the Grapple Throw, 9.6 instead of 8): her hold keeps a mob quiet with
	 * {@link PowerSuppression}, and Erasure's Exposed passive gave every suppressed creature x1.2 from every hit -- her own throw and slams
	 * included. A creature in her grip is not Exposed ({@code ErasureExposed#scale} asks this), so her moves land their own numbers.
	 */
	public static boolean inGrip(net.minecraft.world.entity.Entity e) {
		for (Live l : LIVE.values()) {
			if (l.target == e) {
				return true;
			}
		}
		return false;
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
			case "rise", "turn", "dive", "dash", "roll", "liftoff", "surge_rise", "surge" -> true;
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

	/** She is draining {@code e} toward a Total Drain: nothing of hers may kill it (server). */
	static boolean totalDraining(ServerPlayer p, LivingEntity e) {
		Live l = LIVE.get(p.getUUID());
		return l != null && l.total && l.target == e && move(p).equals("drain");
	}

	/** Shift+X Brawler Roll: untouchable a moment (server). */
	static boolean untouchable(ServerPlayer p) {
		Live l = LIVE.get(p.getUUID());
		return l != null && l.untouchableUntil > Rogue.now(p);
	}

	/** The Brawler Roll's counter: extra damage on her next hit, once (server). */
	static float counter(ServerPlayer p) {
		Live l = LIVE.get(p.getUUID());
		if (l == null || l.counterUntil <= Rogue.now(p)) {
			return 0f;
		}
		l.counterUntil = 0L;
		return RogueConfig.COUNTER_BONUS;
	}

	/** The key and Shift: which move. Null for H and N. */
	public static String moveFor(com.projecthero.mod.hero.AbilitySlot slot, boolean shift) {
		return switch (slot) {
			case SLOT_1 -> HAYMAKER;
			case SLOT_2 -> DRAIN;
			case SLOT_3 -> shift ? EVADE : DASH;
			case SLOT_4 -> shift ? ULTIMATE : SLAM;
			case SLOT_5 -> shift ? WHEEL : GLOVES;
			case SLOT_6 -> shift ? WRECK : STOLEN;
			default -> null;
		};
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
		if (l.boulder != null && l.boulder.isAlive() && l.boulder.held()) {
			l.boulder.toss();
		}
		l.boulder = null;
		l.target = null;
		l.surge = false;
		l.casts.clear();
		l.hit.clear();
		Rogue.hitScale = 1f;
		if (!move(p).isEmpty()) {
			play(p, "", null);
		}
	}

	/** A key went down. True if a move started. */
	public static boolean use(ServerPlayer p, String id) {
		if (!Rogue.hasPower(p) || !p.isAlive() || p.isSpectator()) {
			return false;
		}
		if (WHEEL.equals(id)) {
			RogueState s = Rogue.peek(p);
			if (s.borrowed.isEmpty() && s.psyches.isEmpty() && s.offer.isEmpty() && s.memories.isEmpty()) {
				Rogue.say(p, "message.projecthero.rogue.empty_head", ChatFormatting.GRAY);
				return false;
			}
			RogueNet.openWheel(p);
			return true;
		}
		if (Rogue.cooldown(p, STOLEN.equals(id) ? RogueSteal.cooldownKey(Rogue.held(p)) : id) > 0) {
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
		if (WRECK.equals(id) && (now.equals("drain") || now.equals("grapple")) && l.target != null) {
			throwHeld(p, l, RogueConfig.WRECK_PERSON_THROW[Rogue.step(p)], RogueConfig.WRECK_DAMAGE[Rogue.step(p)]);
			Rogue.startCooldown(p, WRECK, RogueConfig.WRECK_COOLDOWN);
			end(p);
			return true;
		}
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
		boolean awake = Rogue.awakened(p);
		switch (id) {
			case DRAIN -> {
				play(p, "reach", null);
				Rogue.startCooldown(p, DRAIN, RogueConfig.WHIFF_COOLDOWN);
			}
			case SLAM -> {
				play(p, "reach_slam", null);
				Rogue.startCooldown(p, SLAM, RogueConfig.WHIFF_COOLDOWN);
			}
			case ULTIMATE -> {
				if (awake) {
					l.casts = everyMove(p);
					LivingEntity aimed = AbilityHelpers.raycastEntity(p, 40);
					l.target = aimed != null && HeroTargets.canHarm(p, aimed) ? aimed : null;
					l.last = p.position();
					play(p, "surge_rise", l.target);
					Rogue.startCooldown(p, ULTIMATE, RogueConfig.SURGE_COOLDOWN);
					Rogue.sound(p, SoundEvents.BEACON_POWER_SELECT, 1.2f, 0.7f);
				} else {
					if (!Rogue.bare(p)) {
						Rogue.edit(p, s -> s.bare = true);
						Rogue.say(p, "message.projecthero.rogue.gloves_off", ChatFormatting.YELLOW);
					}
					play(p, "nova", null);
					Rogue.startCooldown(p, ULTIMATE, RogueConfig.NOVA_COOLDOWN);
					Rogue.sound(p, SoundEvents.WARDEN_HEARTBEAT, 2f, 0.6f);
				}
			}
			case DASH -> {
				l.aim = p.getLookAngle();
				if (p.onGround() && l.aim.y < 0.15) {
					l.aim = new Vec3(l.aim.x, 0.08, l.aim.z);
				}
				l.aim = l.aim.normalize();
				l.last = p.position();
				play(p, "dash", null);
				Rogue.startCooldown(p, DASH, RogueConfig.DASH_COOLDOWN[Rogue.step(p)]);
				Rogue.sound(p, SoundEvents.BREEZE_SHOOT, 0.9f, awake ? 0.5f : 0.7f);
			}
			case EVADE -> {
				if (awake) {
					l.last = p.position();
					play(p, "liftoff", null);
					Rogue.startCooldown(p, EVADE, RogueConfig.LIFTOFF_COOLDOWN);
					liftoffBlast(p);
				} else {
					Vec3 v = p.getDeltaMovement().multiply(1, 0, 1);
					l.aim = v.lengthSqr() > 0.0025 ? v.normalize() : flat(p).scale(-1);
					l.untouchableUntil = Rogue.now(p) + RogueConfig.ROLL_UNTOUCHABLE;
					l.counterUntil = Rogue.now(p) + RogueConfig.ROLL_TICKS + RogueConfig.COUNTER_WINDOW;
					play(p, "roll", null);
					Rogue.startCooldown(p, EVADE, RogueConfig.ROLL_COOLDOWN);
					Rogue.sound(p, SoundEvents.PLAYER_ATTACK_NODAMAGE, 1f, 0.7f);
				}
			}
			case WRECK -> {
				BlockState block = chunkBlock(p);
				Vec3 from = p.position().add(flat(p).scale(1.2));
				l.boulder = GeoBoulderEntity.lift(p.serverLevel(), p, RogueConfig.WRECK_DAMAGE[Rogue.step(p)], block, from);
				p.serverLevel().addFreshEntity(l.boulder);
				play(p, "wreck", null);
				Rogue.startCooldown(p, WRECK, RogueConfig.WRECK_COOLDOWN);
				Rogue.sound(p, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 0.6f, 0.6f);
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

	/** A key came up: letting go of G ends the drain and throws them aside. */
	public static void release(ServerPlayer p, String id) {
		if (DRAIN.equals(id) && move(p).equals("drain")) {
			Live l = live(p);
			if (age(p) < RogueConfig.DRAIN_MAX) {
				throwHeld(p, l, 0.9, 0f);
				end(p);
			}
		}
	}

	/** A hard hit knocks her hands off a drain. */
	static void struck(ServerPlayer p, float amount) {
		if (amount > RogueConfig.DRAIN_KNOCK_LOOSE && move(p).equals("drain")) {
			Rogue.say(p, "message.projecthero.rogue.knocked_loose", ChatFormatting.RED);
			end(p);
		}
	}

	/** Every move she holds: borrowed ones that still have uses, then her psyches, at most {@link RogueConfig#SURGE_MAX_MOVES}. */
	private static List<String> everyMove(ServerPlayer p) {
		List<String> out = new ArrayList<>();
		RogueState s = Rogue.peek(p);
		for (RogueState.Borrowed b : s.borrowed) {
			if (b.until() > Rogue.now(p) && b.uses() != 0 && !out.contains(b.id())) {
				out.add(b.id());
			}
		}
		for (RogueState.Psyche x : s.psyches) {
			if (!out.contains(x.id())) {
				out.add(x.id());
			}
		}
		return out.size() > RogueConfig.SURGE_MAX_MOVES ? new ArrayList<>(out.subList(0, RogueConfig.SURGE_MAX_MOVES)) : out;
	}

	/** What Shift+C tears up: the block she aims at (no block entity, not unbreakable), else the one under her feet. Nothing is broken. */
	private static BlockState chunkBlock(ServerPlayer p) {
		BlockHitResult hit = AbilityHelpers.raycastBlock(p, 5);
		ServerLevel level = p.serverLevel();
		if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
			BlockState s = level.getBlockState(hit.getBlockPos());
			if (solidChunk(level, hit.getBlockPos(), s)) {
				return s;
			}
		}
		BlockPos below = p.blockPosition().below();
		BlockState s = level.getBlockState(below);
		return solidChunk(level, below, s) ? s : Blocks.COBBLESTONE.defaultBlockState();
	}

	private static boolean solidChunk(ServerLevel level, BlockPos pos, BlockState s) {
		return !s.isAir() && !s.hasBlockEntity() && s.getDestroySpeed(level, pos) >= 0 && s.getFluidState().isEmpty() && s.isCollisionShapeFullBlock(level, pos);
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
			case "grapple" -> tickGrapple(p, l, age);
			case "slam_ground" -> tickGroundSlam(p, l, age);
			case "rise", "turn", "dive" -> tickMeteor(p, l, move, age);
			case "nova" -> tickNova(p, age);
			case "surge_rise", "surge" -> tickSurge(p, l, move, age);
			case "dash" -> tickDash(p, l, age);
			case "roll" -> tickRoll(p, l, age);
			case "liftoff" -> tickLiftoff(p, age);
			case "wreck" -> {
				if (age == RogueConfig.WRECK_TOSS_AT && l.boulder != null && l.boulder.isAlive()) {
					l.boulder.toss();
					l.boulder = null;
				} else if (age >= RogueConfig.WRECK_TOSS_AT + 8) {
					end(p);
				}
			}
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

	private static void tickPunch(ServerPlayer p, int i, int age) {
		if (age == RogueConfig.PUNCH_HIT[i]) {
			Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
			boolean any = false, awake = Rogue.awakened(p);
			for (LivingEntity e : AbilityHelpers.enemiesAround(p, eye, RogueConfig.PUNCH_RANGE)) {
				Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
				boolean close = e.getBoundingBox().inflate(0.4).contains(eye);
				if (!close && to.normalize().dot(look) < 0.6 || !p.hasLineOfSight(e) || !Rogue.hit(p, e, RogueConfig.PUNCH_DAMAGE[Rogue.step(p)][i])) {
					continue;
				}
				any = true;
				RogueAbsorb.touch(p, e, i == 2 ? RogueConfig.FILL_R_LAST : RogueConfig.FILL_R);
				if (!Rogue.isBoss(e)) {
					AbilityHelpers.knockbackFrom(e, p.position(), i == 2 && awake ? RogueConfig.HAYMAKER_LAUNCH : RogueConfig.PUNCH_KNOCK[i]);
				}
				if (i == 2 && awake && e instanceof Player v && v.isBlocking()) { // the guard goes down
					v.getCooldowns().addCooldown(Items.SHIELD, RogueConfig.GUARD_BREAK);
					v.stopUsingItem();
					v.level().broadcastEntityEvent(v, (byte) 30);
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
			startGrip(p, l, e, drain);
			return;
		}
		if (age >= RogueConfig.GRAB_AT + 7) {
			end(p);
		}
	}

	/** Her hand closes on {@code e}: a drain (gloves off) or a Grapple Throw (gloves on) for G, a slam for Z. Public for the tests. */
	public static void grip(ServerPlayer p, LivingEntity e, boolean drain) {
		Live l = live(p);
		l.hit.clear();
		startGrip(p, l, e, drain);
	}

	private static void startGrip(ServerPlayer p, Live l, LivingEntity e, boolean drain) {
		l.target = e;
		l.share = e.getHealth() / e.getMaxHealth();
		Rogue.sound(p, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1f, 0.6f);
		Rogue.sound(p, SoundEvents.PLAYER_ATTACK_STRONG, 0.7f, 0.7f);
		if (drain) {
			Rogue.startCooldown(p, DRAIN, RogueConfig.DRAIN_COOLDOWN);
			if (Rogue.bare(p)) {
				l.total = RogueAbsorb.canTotalDrain(p, e, l.share);
				play(p, "drain", e);
				if (l.total) {
					Rogue.say(p, "message.projecthero.rogue.hold_on", ChatFormatting.GOLD);
				}
			} else {
				play(p, "grapple", e);
			}
		} else {
			Rogue.startCooldown(p, SLAM, RogueConfig.SLAM_COOLDOWN);
			l.last = p.position();
			play(p, Rogue.awakened(p) ? "rise" : "slam_ground", e);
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

	/** Whoever she holds goes flying where she looks. */
	private static void throwHeld(ServerPlayer p, Live l, double speed, float damage) {
		LivingEntity e = l.target;
		if (e == null || !e.isAlive()) {
			return;
		}
		if (damage > 0f) {
			Rogue.hit(p, e, damage);
		}
		if (movable(p, e)) {
			Vec3 look = p.getLookAngle();
			e.setDeltaMovement(look.x * speed, Math.max(0.35, look.y * speed + 0.35), look.z * speed);
			e.hurtMarked = true;
			e.hasImpulse = true;
		}
		Rogue.sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1f, 0.7f);
		l.target = null;
	}

	// ---------------------------------------------------------------- G

	private static void holdInFront(ServerPlayer p, LivingEntity e, double lift) {
		if (movable(p, e)) {
			Vec3 at = p.position().add(flat(p).scale(0.75 + e.getBbWidth() * 0.5)).add(0, lift, 0);
			if (p.serverLevel().noCollision(e, e.getDimensions(e.getPose()).makeBoundingBox(at).deflate(0.05))) {
				hold(e, at);
			} else {
				hold(e, e.position());
			}
		}
		Vec3 m = p.getDeltaMovement();
		p.setDeltaMovement(0, Rogue.isFlying(p) ? 0 : Math.min(0, m.y), 0);
		p.hurtMarked = true;
	}

	private static void tickDrain(ServerPlayer p, Live l, int age) {
		LivingEntity e = l.target;
		if (lost(p, e)) {
			end(p);
			return;
		}
		holdInFront(p, e, 0);
		if (age % 2 == 0) {
			drainStream(p, e, l.total && age > RogueConfig.DRAIN_MAX / 2 ? 6 : 3);
		}
		int every = RogueConfig.DRAIN_EVERY[Rogue.step(p)];
		if (age > 0 && age % every == 0) {
			float pulse = l.total ? Math.min(RogueConfig.DRAIN_PULSE, Math.max(0f, e.getHealth() - 1f) / Rogue.boost(p)) : RogueConfig.DRAIN_PULSE;
			float took = pulse > 0f ? Rogue.hit(p, e, pulse, p.damageSources().indirectMagic(p, p)) : 0f;
			if (took > 0f || l.total) {
				p.heal(RogueConfig.DRAIN_PULSE_HEAL);
			}
			RogueAbsorb.touch(p, e, RogueConfig.FILL_DRAIN_PER_SECOND * RogueConfig.DRAIN_EVERY[0] / 20f);
			Rogue.sound(p, SoundEvents.WARDEN_HEARTBEAT, 1f, 1f + age * 0.008f);
			Rogue.sound(p, SoundEvents.SOUL_ESCAPE.value(), 1f, 0.7f + age * 0.006f);
		}
		if (!e.isAlive()) {
			end(p);
			return;
		}
		if (age >= RogueConfig.DRAIN_MAX) {
			if (l.total && Rogue.bare(p)) {
				RogueAbsorb.totalDrain(p, e);
				l.target = null; // knocked out: its own suppression stays
			}
			end(p);
		}
	}

	/** Gloves on: lift them, then throw them where she looks. */
	private static void tickGrapple(ServerPlayer p, Live l, int age) {
		LivingEntity e = l.target;
		if (age < RogueConfig.GRAPPLE_THROW_AT) {
			if (lost(p, e) || !e.isAlive()) {
				end(p);
				return;
			}
			holdInFront(p, e, Math.min(1.2, age * 0.15));
			return;
		}
		if (age == RogueConfig.GRAPPLE_THROW_AT) {
			throwHeld(p, l, RogueConfig.GRAPPLE_THROW[Rogue.step(p)], RogueConfig.GRAPPLE_DAMAGE[Rogue.step(p)]);
		}
		if (age >= RogueConfig.GRAPPLE_TICKS) {
			end(p);
		}
	}

	/** The end of a drain in v0.18.2; now one filled meter. Kept for the tests and the steal command. Public for the tests. */
	public static void steal(ServerPlayer p, LivingEntity e, float healthShare) {
		RogueSteal.take(p, e);
		if (e instanceof ServerPlayer v) {
			Rogue.weaken(v, 0);
			Rogue.say(v, "message.projecthero.rogue.robbed", ChatFormatting.RED, p.getDisplayName());
		}
		Rogue.drained(p, e, healthShare);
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
		boolean carry = !l.surge && e != null && e.isAlive() && HeroTargets.canHarm(p, e) && movable(p, e) && e.distanceTo(p) < 12;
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
				Vec3 v = l.surge ? p.getLookAngle().scale(RogueConfig.DIVE_SPEED) : new Vec3(0, -RogueConfig.DIVE_SPEED, 0);
				if (!carry && e != null && e.isAlive() && e.distanceTo(p) < 40) { // a boss stays down there: dive at it
					Vec3 to = e.getBoundingBox().getCenter().subtract(pos);
					v = to.length() < 1 ? v : to.normalize().scale(RogueConfig.DIVE_SPEED);
				}
				drive(p, v);
				p.serverLevel().sendParticles(MutantAwakening.dust(Rogue.YELLOW, 1.6f), pos.x, pos.y + 1, pos.z, 6, 0.3, 0.5, 0.3, 0);
				p.serverLevel().sendParticles(ParticleTypes.FLAME, pos.x, pos.y + 1.5, pos.z, 3, 0.3, 0.4, 0.3, 0.02);
				boolean reached = !carry && e != null && e.getBoundingBox().inflate(1.2).intersects(p.getBoundingBox());
				if (p.onGround() || p.isInWater() || reached || stuck || age >= RogueConfig.DIVE_MAX) {
					meteorHit(p, e, l.surge);
					if (reached) { // spring back off a boss instead of ending up inside it
						Vec3 away = pos.subtract(e.position()).multiply(1, 0, 1);
						away = (away.lengthSqr() < 0.04 ? flat(p).scale(-1) : away.normalize()).scale(0.4 + e.getBbWidth() * 0.15);
						drive(p, away.add(0, 0.3, 0));
					}
					l.target = null;
					l.surge = false;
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

	private static void meteorHit(ServerPlayer p, LivingEntity e, boolean surge) {
		drive(p, Vec3.ZERO);
		Vec3 c = p.position();
		double radius = surge ? RogueConfig.SURGE_RADIUS : RogueConfig.SLAM_RADIUS;
		if (e != null && e.distanceTo(p) < 12 && HeroTargets.canHarm(p, e)) {
			if (movable(p, e) && !surge) {
				hold(e, c.add(flat(p).scale(0.6)));
			}
			Rogue.hit(p, e, surge ? RogueConfig.SURGE_PUNCH : RogueConfig.SLAM_DAMAGE);
		}
		for (LivingEntity o : AbilityHelpers.enemiesAround(p, c, radius)) {
			if (o != e && Rogue.hit(p, o, surge ? RogueConfig.SURGE_SPLASH : RogueConfig.SLAM_SPLASH) && !Rogue.isBoss(o)) {
				AbilityHelpers.knockbackFrom(o, c, surge ? 1.6 : 1.0);
			}
		}
		impact(p, c, radius * 0.8);
		Rogue.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 1f, surge ? 0.5f : 0.7f);
		if (surge) {
			p.serverLevel().sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.5, c.z, 1, 0, 0, 0, 0);
		}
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

	// ---------------------------------------------------------------- Shift+Z

	/** Draining Touch: everything around her bare skin bleeds into her for three seconds. */
	private static void tickNova(ServerPlayer p, int age) {
		ServerLevel level = p.serverLevel();
		Vec3 c = p.position().add(0, 1, 0);
		if (age % 2 == 0) {
			for (int i = 0; i < 16; i++) {
				double a = (i / 16.0 + age * 0.02) * Math.PI * 2, r = RogueConfig.NOVA_RADIUS * (1 - (age % 10) / 10.0);
				level.sendParticles(MutantAwakening.dust(i % 2 == 0 ? Rogue.DRAIN : 0x6FD050, 1.2f), c.x + Math.cos(a) * r, p.getY() + 0.2, c.z + Math.sin(a) * r, 1, 0, 0.1, 0, 0);
			}
		}
		if (age > 0 && age % RogueConfig.NOVA_EVERY == 0) {
			for (LivingEntity e : AbilityHelpers.enemiesAround(p, c, RogueConfig.NOVA_RADIUS)) {
				float took = Rogue.hit(p, e, RogueConfig.NOVA_PULSE, p.damageSources().indirectMagic(p, p));
				if (took > 0f) {
					p.heal(took * 0.5f);
				}
				RogueAbsorb.touch(p, e, RogueConfig.FILL_NOVA * RogueConfig.NOVA_EVERY / RogueConfig.NOVA_TICKS);
				drainStream(p, e, 4);
			}
			Rogue.sound(p, SoundEvents.WARDEN_HEARTBEAT, 1.5f, 0.8f + age * 0.006f);
		}
		if (age >= RogueConfig.NOVA_TICKS) {
			Rogue.sound(p, SoundEvents.SOUL_ESCAPE.value(), 1.5f, 0.6f);
			end(p);
		}
	}

	/** Awakened: up she goes, glowing every psyche's colour, plays all of them at the target, then the flying-punch dive. */
	private static void tickSurge(ServerPlayer p, Live l, String move, int age) {
		p.resetFallDistance();
		Vec3 pos = p.position();
		if (move.equals("surge_rise")) {
			drive(p, new Vec3(0, 0.6 * (1 - age / (double) RogueConfig.SURGE_RISE) + 0.05, 0));
			p.serverLevel().sendParticles(ParticleTypes.CLOUD, pos.x, pos.y, pos.z, 2, 0.2, 0, 0.2, 0.02);
			if (age >= RogueConfig.SURGE_RISE) {
				play(p, "surge", l.target);
			}
			return;
		}
		drive(p, new Vec3(0, 0.0, 0));
		int n = l.casts.size();
		int at = age / RogueConfig.SURGE_EVERY;
		if (age % 2 == 0) {
			for (int i = 0; i < Math.max(1, n); i++) {
				double a = (i / (double) Math.max(1, n) + age * 0.03) * Math.PI * 2;
				int colour = n == 0 ? Rogue.YELLOW : RogueSteal.colour(l.casts.get(i));
				p.serverLevel().sendParticles(MutantAwakening.dust(colour, 1.4f), pos.x + Math.cos(a) * 1.1, pos.y + 1.1, pos.z + Math.sin(a) * 1.1, 1, 0, 0, 0, 0);
			}
		}
		if (age % RogueConfig.SURGE_EVERY == 0 && at < n) {
			if (l.target != null && l.target.isAlive()) { // face the target for each one
				Vec3 to = l.target.getBoundingBox().getCenter().subtract(p.getEyePosition());
				p.setYRot((float) (Math.atan2(-to.x, to.z) * 180 / Math.PI));
				p.setXRot((float) (-Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)) * 180 / Math.PI));
			}
			Rogue.hitScale = RogueConfig.SURGE_MOVE_FACTOR;
			try {
				RogueSteal.play(p, l.casts.get(at));
			} finally {
				Rogue.hitScale = 1f;
			}
		}
		if (age >= Math.max(RogueConfig.SURGE_EVERY, n * RogueConfig.SURGE_EVERY)) {
			l.surge = true;
			l.moved = false;
			l.still = 0;
			l.last = pos;
			play(p, "dive", l.target);
			Rogue.sound(p, SoundEvents.BREEZE_SHOOT, 1f, 0.4f);
		}
	}

	// ---------------------------------------------------------------- X

	private static void tickDash(ServerPlayer p, Live l, int age) {
		p.resetFallDistance();
		Vec3 pos = p.position();
		boolean awake = Rogue.awakened(p);
		if (age <= RogueConfig.DASH_WINDUP) {
			drive(p, Vec3.ZERO);
		} else if (age <= RogueConfig.DASH_TICKS) {
			drive(p, l.aim.scale(RogueConfig.DASH_SPEED[Rogue.step(p)]));
			Vec3 step = pos.subtract(l.last);
			for (int i = 0; i <= 2; i++) {
				Vec3 c = l.last.add(step.scale(i / 2.0)).add(0, 0.9, 0).add(l.aim.scale(0.5));
				for (LivingEntity e : AbilityHelpers.enemiesAround(p, c, RogueConfig.DASH_REACH)) {
					if (l.hit.size() >= RogueConfig.DASH_PIERCE || l.hit.contains(e.getUUID())) {
						continue;
					}
					l.hit.add(e.getUUID());
					if (Rogue.hit(p, e, RogueConfig.DIVE_DAMAGE[Rogue.step(p)])) {
						RogueAbsorb.touch(p, e, RogueConfig.FILL_DIVE);
						if (!Rogue.isBoss(e)) {
							if (awake) { // straight through them: they fly on ahead of her fist
								AbilityHelpers.push(e, l.aim.scale(RogueConfig.FLYING_PUNCH_KNOCK).add(0, 0.4, 0));
							} else {
								Vec3 side = e.position().subtract(pos).cross(l.aim).y > 0 ? l.aim.cross(new Vec3(0, 1, 0)) : new Vec3(0, 1, 0).cross(l.aim);
								AbilityHelpers.push(e, side.scale(0.7).add(0, 0.35, 0));
							}
						}
						p.serverLevel().sendParticles(ParticleTypes.EXPLOSION, e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ(), 1, 0, 0, 0, 0);
						Rogue.sound(p, SoundEvents.MACE_SMASH_AIR, 0.8f, 1.1f);
					}
				}
			}
			p.serverLevel().sendParticles(ParticleTypes.CLOUD, pos.x, pos.y + 0.8, pos.z, 2, 0.2, 0.3, 0.2, 0.01);
			p.serverLevel().sendParticles(MutantAwakening.dust(Rogue.YELLOW, 1.2f), pos.x, pos.y + 0.9, pos.z, awake ? 4 : 2, 0.2, 0.3, 0.2, 0);
			if (awake && age % 3 == 0) {
				p.serverLevel().sendParticles(ParticleTypes.SONIC_BOOM, pos.x, pos.y + 0.9, pos.z, 1, 0, 0, 0, 0);
			}
		} else {
			drive(p, l.aim.scale(0.25));
			end(p);
		}
		l.last = pos;
	}

	// ---------------------------------------------------------------- Shift+X

	private static void tickRoll(ServerPlayer p, Live l, int age) {
		if (age < RogueConfig.ROLL_TICKS) {
			Vec3 m = p.getDeltaMovement();
			drive(p, new Vec3(l.aim.x * RogueConfig.ROLL_SPEED, Math.min(m.y, 0.1), l.aim.z * RogueConfig.ROLL_SPEED));
			p.serverLevel().sendParticles(ParticleTypes.POOF, p.getX(), p.getY() + 0.2, p.getZ(), 2, 0.2, 0.05, 0.2, 0.01);
		} else {
			drive(p, l.aim.scale(0.1));
			end(p);
		}
	}

	private static void liftoffBlast(ServerPlayer p) {
		Vec3 c = p.position();
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, c.add(0, 0.5, 0), RogueConfig.LIFTOFF_RADIUS)) {
			if (Rogue.hit(p, e, RogueConfig.LIFTOFF_DAMAGE) && !Rogue.isBoss(e)) {
				AbilityHelpers.push(e, new Vec3(0, 0.9, 0));
			}
		}
		impact(p, c, RogueConfig.LIFTOFF_RADIUS * 0.7);
		p.serverLevel().sendParticles(ParticleTypes.GUST_EMITTER_LARGE, c.x, c.y + 0.2, c.z, 1, 0, 0, 0, 0);
		Rogue.sound(p, SoundEvents.WIND_CHARGE_BURST.value(), 1.2f, 0.5f);
	}

	private static void tickLiftoff(ServerPlayer p, int age) {
		p.resetFallDistance();
		drive(p, new Vec3(0, RogueConfig.LIFTOFF_SPEED * (1 - age / (double) (RogueConfig.LIFTOFF_TICKS + 4)), 0));
		p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), 3, 0.2, 0, 0.2, 0.03);
		if (age >= RogueConfig.LIFTOFF_TICKS) {
			if (!Rogue.isFlying(p)) {
				RogueFlight.start(p);
			}
			drive(p, Vec3.ZERO);
			end(p);
		}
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
			if (com.projecthero.mod.ironman.entity.PetGuard.inSuit(e)) {
				continue; // v0.18.11: no skin to touch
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
