package com.projecthero.mod.antman;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.antman.data.AntManState;
import com.projecthero.mod.antman.entity.AntEntity;
import com.projecthero.mod.antman.entity.AntKind;
import com.projecthero.mod.hero.power.AbilityHelpers;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Ant-Man's moves (see {@code docs/ANT_MAN_DESIGN.md}). Each key's move depends on his size: normal, tiny (H) or Giant-Man
 * (Shift+H). The dashes and blinks run as a short {@link Session} ticked from {@link AntMan#tick}; while one runs (and while he is
 * resizing) the clients draw afterimages ({@code AntManState.trailUntil}).
 */
public final class AntManAbilities {
	// normal size
	public static final String SHRINK_STRIKE = "shrink_strike";
	public static final String PYM_DISC = "pym_disc";
	public static final String SWARM = "ant_swarm";
	public static final String STING = "bullet_ant_sting";
	public static final String DISTRACT = "crazy_ant_distraction";
	public static final String BARRAGE = "pym_barrage";
	public static final String LEAP = "pym_leap";
	public static final String ANTONY = "call_antony";
	public static final String UPPERCUT = "grow_uppercut";
	public static final String COMMAND = "ant_command";
	public static final String RECALL = "ant_recall";
	// tiny
	public static final String BULLET_PUNCH = "bullet_punch";
	public static final String ZIP = "zip";
	public static final String POP_UP = "pop_up";
	// giant
	public static final String SWAT = "giant_swat";
	public static final String STOMP = "stomp";
	public static final String STRIDE = "giant_stride";
	public static final String CLAP = "thunder_clap";
	// giant, v0.18.11 round 3 (the full key set)
	public static final String HAMMER = "hammer_fist";
	public static final String FAULT = "fault_line";
	public static final String DROP = "titan_drop";
	public static final String PUNT = "punt";
	public static final String SURGE_ID = "size_surge";
	public static final String DODGE = "shrink_dodge";
	public static final String GRAB = "grab_throw";
	public static final String RIP = "rip_hurl";
	// v0.18.11 round 10: the new layout's moves, the size keys (V) and the ant commands (C)
	public static final String RICOCHET = "ricochet";
	public static final String TANK = "tank_toss";
	public static final String FIST = "giant_fist";
	public static final String TRIP = "trip";
	public static final String CALL = "call_ants";
	public static final String GUARD = "ant_guard";
	public static final String GATHER = "ant_gather";
	public static final String SHRINK = "shrink";
	public static final String GIANT = "giant_man";
	public static final String FULL_SIZE = "full_size";
	/** The ant command wheel (hold C), clockwise from the top. */
	public static final String[] WHEEL = { COMMAND, SWARM, STING, DISTRACT, GUARD, GATHER, RECALL };

	private static final int S_STRIKE = 1, S_LEAP = 2, S_ZIP = 3, S_POPUP = 4, S_BARRAGE = 5, S_STRIDE = 6, S_UPPERCUT = 7, S_FAULT = 8, S_DROP = 9, S_DODGE = 10,
			S_GRAB = 11, S_RIP = 12, S_RICOCHET = 13, S_TANK = 14, S_FIST = 15, S_TRIP = 16;

	/** A running dash / blink. */
	private static final class Session {
		final int kind;
		final long start;
		int targetId = -1;
		final List<Integer> queue = new ArrayList<>();
		int hits;
		boolean done;
		Vec3 at, dir, vel;
		BlockState block;
		long start2;
		final java.util.Set<Integer> struck = new java.util.HashSet<>();
		/** The move shrank him for a moment (he was full size): the tiny suit lock stays off. */
		boolean momentary;

		Session(int kind, long start) {
			this.kind = kind;
			this.start = start;
		}
	}

	private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();
	/** Mobs a Red Pym Disc shrank: entity UUID -> game time it wears off (the modifier lives on the mob, this only times it). */
	private static final Map<UUID, Long> DISCED = new ConcurrentHashMap<>();
	/** Giant-Man's Size Surge: player UUID -> the game time it started. */
	private static final Map<UUID, Long> SURGE = new ConcurrentHashMap<>();
	/** v0.18.11 round 10: V while giant (the old Shrink Dodge's i-frames): player UUID -> game time hits stop missing. */
	private static final Map<UUID, Long> IFRAMES = new ConcurrentHashMap<>();
	private static final net.minecraft.resources.ResourceLocation DISC_SCALE = com.projecthero.mod.hero.power.PowerToggles.id("antman_disc_scale");
	private static final net.minecraft.resources.ResourceLocation DISC_DAMAGE_ID = com.projecthero.mod.hero.power.PowerToggles.id("antman_disc_damage");

	private AntManAbilities() {
	}

	static void clearSessionState() {
		HELMET_QUEUE.clear();
		SESSIONS.clear();
		DISCED.clear();
		SURGE.clear();
		IFRAMES.clear();
	}

	static void forget(UUID id) {
		HELMET_QUEUE.remove(id);
		SESSIONS.remove(id);
		SURGE.remove(id);
		IFRAMES.remove(id);
	}

	// ---------------------------------------------------------------- the helmet before a size change

	/** A size change waiting for the helmet to shut (UUID -> what to do then); cleared with the session. */
	private static final Map<UUID, java.util.function.Consumer<ServerPlayer>> HELMET_QUEUE = new ConcurrentHashMap<>();

	/**
	 * User: "player shouldnt be able to shrink or grow if the helmet isnt turned on, helmet should auto equip first if the player tries
	 * to shrink or grow". True when the caller must stop: the helmet is closing (with its full animation) and {@code then} runs the
	 * moment it is shut, or the press was a repeat while it closes, or {@code check} said no (it tells him why; the helmet is left alone).
	 */
	static boolean helmetFirst(ServerPlayer p, java.util.function.BooleanSupplier check, java.util.function.Consumer<ServerPlayer> then) {
		AntManState s = AntMan.state(p);
		long now = p.level().getGameTime();
		if (AntMan.helmetShut(s, now)) {
			return false;
		}
		if (HELMET_QUEUE.containsKey(p.getUUID())) {
			return true; // already closing for one
		}
		boolean moving = now - s.helmetStart < AntMan.helmetTicks(s);
		if (moving && !s.helmetOn) {
			return true; // still opening: press again once it is open
		}
		if (!check.getAsBoolean()) {
			return true;
		}
		if (!moving && !AntMan.setHelmet(p, true, false)) {
			return true;
		}
		HELMET_QUEUE.put(p.getUUID(), then);
		return true;
	}

	/** From {@link AntMan#tick}: the helmet shut, so the size change it was waiting for starts now. */
	public static void tickHelmetQueue(ServerPlayer p) {
		var then = HELMET_QUEUE.get(p.getUUID());
		if (then == null) {
			return;
		}
		AntManState s = AntMan.state(p);
		if (!s.hasPower || !s.helmetOn) {
			HELMET_QUEUE.remove(p.getUUID()); // the suit came off, or N opened it again
			return;
		}
		if (AntMan.helmetShut(s, p.level().getGameTime())) {
			HELMET_QUEUE.remove(p.getUUID());
			then.accept(p);
		}
	}

	/** He is tiny only for a move that shrank him from full size (Shrink Strike, Pym Leap, Pym Barrage): the suit lock stays off. */
	public static boolean momentaryShrink(net.minecraft.world.entity.player.Player p) {
		Session s = SESSIONS.get(p.getUUID());
		return s != null && s.momentary && !s.done;
	}

	/** He has {@code cost} in the tank, without spending it (and says so if not). */
	static boolean affords(ServerPlayer p, boolean red, float cost) {
		if (cost <= 0f || p.getAbilities().instabuild) {
			return true;
		}
		AntManState s = AntMan.state(p);
		if ((red ? s.red : s.blue) + 1.0e-3f < cost) {
			AntMan.say(p, red ? "message.projecthero.antman.no_red" : "message.projecthero.antman.no_blue", ChatFormatting.GRAY);
			return false;
		}
		return true;
	}

	/** The suit came off / he died: stop whatever runs. */
	static void clear(ServerPlayer p) {
		Session was = SESSIONS.remove(p.getUUID());
		if (was != null && (was.kind == S_RIP || was.kind == S_TANK)) {
			dropBoulder(p, was);
		}
		SURGE.remove(p.getUUID());
	}

	/** A short scale pop on top of his size (the Grow Uppercut), or 1. */
	static float scaleBoost(ServerPlayer p, long now) {
		float k = surgeFactor(p, now);
		Session s = SESSIONS.get(p.getUUID());
		if (s == null) {
			return k;
		}
		long t = now - s.start;
		if (s.kind == S_UPPERCUT && t >= 0 && t <= 10) {
			return k * (float) (1.0 + 0.6 * Math.sin(Math.PI * t / 10.0));
		}
		if (s.kind == S_DODGE && t >= 0 && t <= AntManConfig.DODGE_TICKS) {
			// the Shrink Dodge: down to full size in 2 ticks, held, back up over the last 3
			float base = AntMan.scaleAt(AntMan.state(p), now) * k;
			double e = t < 2 ? t / 2.0 : t > AntManConfig.DODGE_TICKS - 3 ? (AntManConfig.DODGE_TICKS - t) / 3.0 : 1.0;
			return (float) (k * Math.pow(1.0 / Math.max(1.0, base), e));
		}
		return k;
	}

	// ---------------------------------------------------------------- shared

	static boolean ready(ServerPlayer p, String id) {
		int cd = AntMan.cooldownRemaining(p, id);
		if (cd > 0) {
			AntMan.say(p, "message.projecthero.antman.cooldown", ChatFormatting.GRAY,
					net.minecraft.network.chat.Component.translatable("projecthero.antman.ability." + id), String.format(java.util.Locale.ROOT, "%.1f", cd / 20f));
			return false;
		}
		return true;
	}

	static void cooldown(ServerPlayer p, String id, int ticks) {
		AntManState n = AntMan.state(p).copy();
		n.abilityReadyAt.put(id, p.level().getGameTime() + ticks);
		AntMan.save(p, n);
	}

	/** Afterimages for the next {@code ticks}. */
	static void trail(ServerPlayer p, int ticks) {
		AntManState s = AntMan.state(p);
		long until = p.level().getGameTime() + ticks;
		if (s.trailUntil >= until) {
			return;
		}
		AntManState n = s.copy();
		n.trailUntil = until;
		AntMan.save(p, n);
	}

	private static float dmg(ServerPlayer p, float base) {
		return base + (AntMan.scott(p) ? AntManConfig.SCOTT_BONUS : 0f) + (surging(p) ? AntManConfig.SURGE_DAMAGE : 0f);
	}

	private static ServerLevel level(ServerPlayer p) {
		return p.serverLevel();
	}

	private static void sound(ServerPlayer p, SoundEvent s, float vol, float pitch) {
		level(p).playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, vol, pitch);
	}

	/** What he is looking at, out to {@code range} blocks (his eyes are wherever his size puts them). */
	/** How much bigger Giant-Man's moves are than at the old 3x: the square root of his size past it (1 below it). */
	static double grow(ServerPlayer p) {
		return Math.sqrt(Math.max(1.0, p.getScale() / AntManConfig.MOVE_BASE_SCALE));
	}

	private static LivingEntity target(ServerPlayer p, double range) {
		// a giant looks down at his targets from his eyes: the aim reaches past his own height as well
		if (p.getScale() > 1.5f) {
			range += p.getEyeHeight() * 0.9;
		}
		LivingEntity t = AbilityHelpers.raycastEntity(p, range);
		if (t instanceof AntEntity a && p.getUUID().equals(a.getOwnerUUID())) {
			return null;
		}
		return t;
	}

	private static List<LivingEntity> enemies(ServerPlayer p, Vec3 c, double r) {
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, c, r)) {
			if (!(e instanceof AntEntity a && p.getUUID().equals(a.getOwnerUUID()))) {
				out.add(e);
			}
		}
		return out;
	}

	private static void hit(ServerPlayer p, LivingEntity t, float amount, Vec3 push) {
		if (AbilityHelpers.hurtBurst(p, t, amount)) {
			if (push != null) {
				AbilityHelpers.push(t, push);
			}
		}
	}

	private static void dustRing(ServerPlayer p, Vec3 c, double r, int n) {
		ServerLevel l = level(p);
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n;
			l.sendParticles(ParticleTypes.CLOUD, c.x + Math.cos(a) * r, c.y + 0.1, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0.02);
		}
	}

	private static void groundBurst(ServerPlayer p, Vec3 c, double r) {
		ServerLevel l = level(p);
		BlockState under = l.getBlockState(net.minecraft.core.BlockPos.containing(c.x, c.y - 0.5, c.z));
		if (!under.isAir()) {
			l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), c.x, c.y + 0.1, c.z, (int) (30 * r), r * 0.5, 0.1, r * 0.5, 0.15);
		}
		dustRing(p, c, r, 24);
	}

	// ---------------------------------------------------------------- R

	public static void r(ServerPlayer p, boolean shift) {
		if (AntMan.giant(p)) {
			if (shift) {
				hammerFist(p);
			} else {
				swat(p);
			}
		} else if (AntMan.tiny(p)) {
			if (shift) {
				ricochet(p);
			} else {
				bulletPunch(p);
			}
		} else if (shift) {
			pymDisc(p);
		} else {
			shrinkStrike(p);
		}
	}

	/** Shrink, zip at the target leaving afterimages, hit at full force, pop back to full size. */
	private static void shrinkStrike(ServerPlayer p) {
		if (!ready(p, SHRINK_STRIKE) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		LivingEntity t = target(p, AntManConfig.SHRINK_STRIKE_RANGE);
		if (!AntMan.spend(p, true, AntManConfig.DASH_COST)) {
			return;
		}
		cooldown(p, SHRINK_STRIKE, AntManConfig.SHRINK_STRIKE_COOLDOWN);
		Session s = new Session(S_STRIKE, p.level().getGameTime());
		s.targetId = t == null ? -1 : t.getId();
		s.momentary = !AntMan.tiny(p);
		SESSIONS.put(p.getUUID(), s);
		AntMan.setSize(p, AntManState.SIZE_TINY);
		trail(p, 24);
	}

	/** Tiny R: full force and a huge shove, with an afterimage. */
	private static void bulletPunch(ServerPlayer p) {
		if (!ready(p, BULLET_PUNCH)) {
			return;
		}
		LivingEntity t = target(p, 3.0);
		cooldown(p, BULLET_PUNCH, AntManConfig.BULLET_PUNCH_COOLDOWN);
		trail(p, 8);
		Vec3 look = p.getLookAngle();
		if (t == null) {
			AbilityHelpers.addImpulse(p, new Vec3(look.x, 0.05, look.z).scale(0.6));
			sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5f, 2.0f);
			return;
		}
		AbilityHelpers.addImpulse(p, t.position().subtract(p.position()).normalize().scale(0.5));
		hit(p, t, dmg(p, AntManConfig.BULLET_PUNCH_DAMAGE), new Vec3(look.x * 1.6, 0.45, look.z * 1.6));
		Vec3 at = t.position().add(0, t.getBbHeight() * 0.4, 0);
		level(p).sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 16, 0.2, 0.2, 0.2, 0.4);
		level(p).sendParticles(AntMan.RED, at.x, at.y, at.z, 10, 0.15, 0.15, 0.15, 0);
		level(p).playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.2f, 0.7f);
		p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
	}

	/** Shift+R: a red disc that shrinks the mob it hits for 8 s (half size, half damage). */
	private static void pymDisc(ServerPlayer p) {
		if (!ready(p, PYM_DISC)) {
			return;
		}
		LivingEntity t = target(p, 18.0);
		if (t == null) {
			AntMan.say(p, "message.projecthero.antman.no_target", ChatFormatting.GRAY);
			return;
		}
		if (!AntMan.spend(p, true, AntManConfig.DISC_COST)) {
			return;
		}
		cooldown(p, PYM_DISC, AntManConfig.DISC_COOLDOWN);
		Vec3 from = AbilityHelpers.handPosition(p);
		Vec3 to = t.position().add(0, t.getBbHeight() * 0.5, 0);
		AbilityHelpers.line(level(p), from, to, AntMan.RED, 4);
		sound(p, SoundEvents.TRIDENT_THROW.value(), 0.7f, 1.8f);
		hit(p, t, dmg(p, AntManConfig.DISC_DAMAGE), null);
		if (!(t instanceof net.minecraft.world.entity.player.Player)) {
			var scale = t.getAttribute(Attributes.SCALE);
			if (scale != null) {
				scale.addOrUpdateTransientModifier(new AttributeModifier(DISC_SCALE, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			}
			var atk = t.getAttribute(Attributes.ATTACK_DAMAGE);
			if (atk != null) {
				atk.addOrUpdateTransientModifier(new AttributeModifier(DISC_DAMAGE_ID, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			}
			DISCED.put(t.getUUID(), p.level().getGameTime() + AntManConfig.DISC_SHRINK_TICKS);
		}
		level(p).sendParticles(AntMan.RED, to.x, to.y, to.z, 30, 0.3, 0.4, 0.3, 0);
		level(p).playSound(null, to.x, to.y, to.z, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.9f, 1.8f);
	}

	/** Disc-shrunk mobs grow back when it wears off (checked once a second, near any Ant-Man). */
	static void tickDiscs(ServerLevel level) {
		if (DISCED.isEmpty()) {
			return;
		}
		long now = level.getGameTime();
		DISCED.entrySet().removeIf(e -> {
			if (e.getValue() > now) {
				return false;
			}
			if (level.getEntity(e.getKey()) instanceof LivingEntity le) {
				var scale = le.getAttribute(Attributes.SCALE);
				if (scale != null) {
					scale.removeModifier(DISC_SCALE);
				}
				var atk = le.getAttribute(Attributes.ATTACK_DAMAGE);
				if (atk != null) {
					atk.removeModifier(DISC_DAMAGE_ID);
				}
				level.sendParticles(AntMan.BLUE, le.getX(), le.getY() + le.getBbHeight() * 0.5, le.getZ(), 16, 0.3, 0.4, 0.3, 0);
				return true;
			}
			return now - e.getValue() > 6000; // unloaded for five minutes: give up (the modifier is transient, a reload clears it)
		});
	}

	/** Giant R: a backhand that clears an arc in front of him. */
	private static void swat(ServerPlayer p) {
		if (p.getXRot() > AntManConfig.SWAT_LOW_PITCH) {
			punt(p); // v0.18.11 round 10: Punt lost its key; Giant Swat aimed low is the kick
			return;
		}
		if (!ready(p, SWAT)) {
			return;
		}
		cooldown(p, SWAT, AntManConfig.SWAT_COOLDOWN);
		// round 10: the swat lands where he looks -- up is an uppercut slap, level the backhand (low is the Punt, above)
		double r = AntManConfig.SWAT_RANGE * grow(p) * 0.6;
		GiantAim.Aim a = aim(p, reach(p, 6.0), r * 0.5);
		Vec3 flat = flat(p);
		Vec3 c = a.point();
		boolean up = p.getXRot() < AntManConfig.SWAT_HIGH_PITCH;
		Vec3 push = up ? a.dir().scale(1.0).add(0, 1.5, 0) : flat.scale(1.8).add(0, 0.5, 0);
		for (LivingEntity e : enemies(p, c, r)) {
			hit(p, e, dmg(p, AntManConfig.SWAT_DAMAGE), push);
		}
		if (a.target() != null && a.target().distanceToSqr(c) > r * r) {
			hit(p, a.target(), dmg(p, AntManConfig.SWAT_DAMAGE), push);
		}
		p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
		level(p).sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 3, r * 0.3, 0.2, r * 0.3, 0);
		sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.5f);
		sound(p, SoundEvents.RAVAGER_ATTACK, 0.8f, 0.6f);
	}

	// ---------------------------------------------------------------- G

	public static void g(ServerPlayer p, boolean shift) {
		if (AntMan.giant(p)) {
			if (shift) {
				faultLine(p);
			} else {
				stomp(p);
			}
		} else if (shift) {
			tankToss(p);
		} else if (AntMan.tiny(p)) {
			popUp(p);
		} else {
			uppercut(p);
		}
	}

	/** Fire ants pour out of the suit and swarm the target, biting and setting it alight. (The ant wheel.) */
	static void swarm(ServerPlayer p) {
		if (!ready(p, SWARM)) {
			return;
		}
		LivingEntity t = target(p, 20.0);
		if (t == null) {
			t = nearestEnemy(p, 12.0);
		}
		if (t == null) {
			AntMan.say(p, "message.projecthero.antman.no_target", ChatFormatting.GRAY);
			return;
		}
		cooldown(p, SWARM, AntManConfig.SWARM_COOLDOWN);
		int n = AntMan.scott(p) ? AntManConfig.SCOTT_ANTS : AntManConfig.HANK_ANTS;
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n;
			Vec3 at = p.position().add(Math.cos(a) * 0.6, 0.1, Math.sin(a) * 0.6);
			AntEntity ant = AntEntity.summon(p, AntKind.FIRE, at, AntEntity.MODE_SWARM, AntManConfig.SWARM_TICKS);
			if (ant != null) {
				// Scott's eight bite a little softer, so the whole swarm hits about what his six did (City tier)
				ant.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(AntManConfig.SWARM_BITE * Math.min(1f, 6f / n));
				ant.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.42);
				ant.setTarget(t);
			}
		}
		sound(p, SoundEvents.SILVERFISH_AMBIENT, 1.0f, 1.6f);
		level(p).sendParticles(AntMan.RED, p.getX(), p.getY() + 0.3, p.getZ(), 12, 0.4, 0.1, 0.4, 0);
	}

	/** One bullet ant flies to the target and stings: agony (Slowness II, Weakness). (The ant wheel.) */
	static void sting(ServerPlayer p) {
		if (!ready(p, STING)) {
			return;
		}
		LivingEntity t = target(p, 24.0);
		if (t == null) {
			AntMan.say(p, "message.projecthero.antman.no_target", ChatFormatting.GRAY);
			return;
		}
		cooldown(p, STING, AntManConfig.STING_COOLDOWN);
		Vec3 at = p.getEyePosition().add(p.getLookAngle().scale(0.5));
		AntEntity ant = AntEntity.summon(p, AntKind.BULLET, at, AntEntity.MODE_STING, 120);
		if (ant != null) {
			ant.sting(t, dmg(p, AntManConfig.STING_DAMAGE));
		}
		sound(p, SoundEvents.BEE_LOOP_AGGRESSIVE, 0.8f, 1.4f);
	}

	/** Giant G: a stomp whose shockwave knocks everything nearby off its feet. */
	private static void stomp(ServerPlayer p) {
		if (!ready(p, STOMP)) {
			return;
		}
		cooldown(p, STOMP, AntManConfig.STOMP_COOLDOWN);
		double r = AntManConfig.STOMP_RADIUS * grow(p);
		// round 10: the foot comes down where he looks, as far out as his leg reaches
		GiantAim.Aim a = aim(p, reach(p, 3.0), reach(p, 1.0));
		Vec3 off = a.point().subtract(p.position()).multiply(1, 0, 1);
		double step = Math.min(off.length(), p.getBbWidth() * 0.9);
		Vec3 c = ground(p, p.position().add(off.lengthSqr() < 1.0e-4 ? Vec3.ZERO : off.normalize().scale(step)));
		AntManTerrain.crater(p, c, reach(p, AntManConfig.STOMP_CRATER), 0.6 + grow(p) * 0.4, AntManConfig.BREAK_MAX);
		for (LivingEntity e : enemies(p, c, r)) {
			Vec3 out = e.position().subtract(c);
			Vec3 flat = new Vec3(out.x, 0, out.z);
			flat = flat.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : flat.normalize();
			hit(p, e, dmg(p, AntManConfig.STOMP_DAMAGE), flat.scale(0.9).add(0, 0.75, 0));
		}
		groundBurst(p, c, r * 0.6);
		dustRing(p, c, r * 0.9, 32);
		sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.9f, 0.6f);
		sound(p, SoundEvents.RAVAGER_STEP, 1.5f, 0.4f);
		shake(p, 18);
	}

	// ---------------------------------------------------------------- Z

	public static void z(ServerPlayer p, boolean shift) {
		if (shift) {
			if (AntMan.giant(p)) {
				thunderClap(p);
			} else {
				barrage(p);
			}
		} else if (AntMan.giant(p)) {
			grab(p);
		} else if (AntMan.tiny(p)) {
			trip(p);
		} else {
			giantFist(p);
		}
	}

	/** Crazy ants scatter round him; mobs nearby go after them instead. (The ant wheel.) */
	static void distract(ServerPlayer p) {
		if (!ready(p, DISTRACT)) {
			return;
		}
		cooldown(p, DISTRACT, AntManConfig.DISTRACT_COOLDOWN);
		List<AntEntity> ants = new ArrayList<>();
		int n = AntMan.scott(p) ? 6 : 4;
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n + p.getRandom().nextDouble();
			Vec3 at = p.position().add(Math.cos(a) * 1.5, 0.1, Math.sin(a) * 1.5);
			AntEntity ant = AntEntity.summon(p, AntKind.CRAZY, at, AntEntity.MODE_DISTRACT, AntManConfig.DISTRACT_TICKS);
			if (ant != null) {
				ants.add(ant);
			}
		}
		if (ants.isEmpty()) {
			return;
		}
		int i = 0;
		for (Mob m : level(p).getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(AntManConfig.DISTRACT_RANGE),
				m -> m.isAlive() && !(m instanceof AntEntity) && m.getTarget() != null && m.getTarget() == p)) {
			m.setTarget(ants.get(i++ % ants.size()));
		}
		// and any hostile with nothing to do
		for (Mob m : level(p).getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(AntManConfig.DISTRACT_RANGE),
				m -> m.isAlive() && m instanceof net.minecraft.world.entity.monster.Enemy && m.getTarget() == null)) {
			m.setTarget(ants.get(i++ % ants.size()));
		}
		sound(p, SoundEvents.SILVERFISH_AMBIENT, 1.0f, 2.0f);
	}

	/** Shift+Z (ultimate): shrink and blink between up to five enemies, one full-force hit each, then pop up. */
	private static void barrage(ServerPlayer p) {
		if (!ready(p, BARRAGE) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		List<LivingEntity> foes = enemies(p, p.position(), AntManConfig.BARRAGE_RANGE);
		foes.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
		if (foes.isEmpty()) {
			AntMan.say(p, "message.projecthero.antman.no_target", ChatFormatting.GRAY);
			return;
		}
		if (!AntMan.spend(p, true, AntManConfig.ULT_COST)) {
			return;
		}
		cooldown(p, BARRAGE, AntManConfig.BARRAGE_COOLDOWN);
		Session s = new Session(S_BARRAGE, p.level().getGameTime());
		for (int i = 0; i < Math.min(AntManConfig.BARRAGE_TARGETS, foes.size()); i++) {
			s.queue.add(foes.get(i).getId());
		}
		s.hits = AntMan.tiny(p) ? 1 : 0; // 1: he was already tiny, stays tiny afterwards
		s.momentary = s.hits == 0;
		SESSIONS.put(p.getUUID(), s);
		AntMan.setSize(p, AntManState.SIZE_TINY);
		trail(p, 8 + s.queue.size() * AntManConfig.BARRAGE_STEP + 10);
		sound(p, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.0f, 1.4f);
	}

	/** Giant Shift+Z (ultimate): a clap whose shockwave flattens a cone in front of him. */
	private static void thunderClap(ServerPlayer p) {
		if (!ready(p, CLAP)) {
			return;
		}
		if (!AntMan.spend(p, false, AntManConfig.ULT_COST)) {
			return;
		}
		cooldown(p, CLAP, AntManConfig.CLAP_COOLDOWN);
		float scale = p.getScale();
		Vec3 look = p.getLookAngle();
		Vec3 eye = p.getEyePosition(); // round 10: the cone runs down his look from his eyes, up, level or down
		double range = AntManConfig.CLAP_RANGE * grow(p) + p.getEyeHeight() * 0.6;
		for (LivingEntity e : enemies(p, eye, range)) {
			Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
			if (to.normalize().dot(look) < 0.55) {
				continue;
			}
			hit(p, e, dmg(p, AntManConfig.CLAP_DAMAGE), look.scale(2.2).add(0, 0.6, 0));
		}
		for (int i = 1; i <= 8; i++) {
			Vec3 at = eye.add(look.scale(range * i / 8.0));
			double w = 0.4 + i * 0.35;
			level(p).sendParticles(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 1, 0, 0, 0, 0);
			level(p).sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 6, w, w * 0.5, w, 0.05);
		}
		sound(p, SoundEvents.WARDEN_SONIC_BOOM, 1.4f, 0.7f);
		sound(p, SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 0.5f);
		shake(p, 28);
	}

	// ---------------------------------------------------------------- X

	public static void x(ServerPlayer p, boolean shift) {
		if (AntMan.giant(p)) {
			if (shift) {
				titanDrop(p);
			} else {
				stride(p);
			}
			return;
		}
		if (shift) {
			if (!(p.getVehicle() instanceof AntEntity) && !AntMan.tiny(p)
					&& helmetFirst(p, () -> true, q -> x(q, true))) {
				return; // the ride is a shrink: the helmet closes first
			}
			antony(p);
		} else if (AntMan.tiny(p)) {
			zip(p);
		} else {
			leap(p);
		}
	}

	/** Shrink mid-jump and fly forward with an afterimage trail; full size again on landing. */
	private static void leap(ServerPlayer p) {
		if (!ready(p, LEAP) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		if (!AntMan.spend(p, true, AntManConfig.DASH_COST)) {
			return;
		}
		cooldown(p, LEAP, AntManConfig.LEAP_COOLDOWN);
		Vec3 look = p.getLookAngle();
		AbilityHelpers.launchSelf(p, new Vec3(look.x, 0, look.z).normalize().scale(1.25).add(0, 0.62, 0));
		Session leap = new Session(S_LEAP, p.level().getGameTime());
		leap.momentary = !AntMan.tiny(p);
		SESSIONS.put(p.getUUID(), leap);
		AntMan.setSize(p, AntManState.SIZE_TINY);
		trail(p, 40);
		sound(p, SoundEvents.PHANTOM_FLAP, 0.6f, 1.8f);
	}

	/** Tiny X: a dash with afterimages. */
	private static void zip(ServerPlayer p) {
		if (!ready(p, ZIP)) {
			return;
		}
		if (!AntMan.spend(p, true, AntManConfig.ZIP_COST)) {
			return;
		}
		cooldown(p, ZIP, AntManConfig.ZIP_COOLDOWN);
		Vec3 look = p.getLookAngle();
		AbilityHelpers.launchSelf(p, new Vec3(look.x, 0, look.z).normalize().scale(1.1).add(0, 0.18, 0));
		trail(p, 12);
		sound(p, SoundEvents.ELYTRA_FLYING, 0.25f, 2.0f);
	}

	/** Giant X: a long leap; the landing shakes the ground. */
	private static void stride(ServerPlayer p) {
		if (!ready(p, STRIDE) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		cooldown(p, STRIDE, AntManConfig.STRIDE_COOLDOWN);
		Vec3 look = p.getLookAngle();
		double k = grow(p);
		AbilityHelpers.launchSelf(p, new Vec3(look.x, 0, look.z).normalize().scale(1.3 * k).add(0, 0.9 * Math.sqrt(k), 0));
		SESSIONS.put(p.getUUID(), new Session(S_STRIDE, p.level().getGameTime()));
		sound(p, SoundEvents.RAVAGER_STEP, 1.2f, 0.4f);
	}

	/**
	 * Shift+X: on Antony's back straight away (v0.18.11 round 10, user: "should make the player automatically ride anthony instead of
	 * just calling him"): he shrinks if he isn't tiny and is riding at once; Shift+X again gets off (plain Shift doesn't: it is the
	 * Shift+key modifier, {@code PlayerMixin#wantsToStopRiding}). Antony stays near for ten seconds, and getting back on him then is free.
	 */
	private static void antony(ServerPlayer p) {
		if (p.getVehicle() instanceof AntEntity) {
			p.stopRiding();
			sound(p, SoundEvents.BEE_LOOP, 0.5f, 0.8f);
			return;
		}
		if (AntMan.giant(p)) {
			AntMan.say(p, "message.projecthero.antman.too_big", ChatFormatting.GRAY);
			return;
		}
		AntEntity ant = null;
		for (AntEntity a : AntEntity.summonsOf(p, 24)) {
			if (a.mode() == AntEntity.MODE_MOUNT && !a.isVehicle()) {
				ant = a;
				break;
			}
		}
		if (ant == null) {
			if (!ready(p, ANTONY)) {
				return;
			}
			for (AntEntity a : AntEntity.summonsOf(p, 64)) {
				if (a.mode() == AntEntity.MODE_MOUNT) {
					a.vanish();
				}
			}
			cooldown(p, ANTONY, AntManConfig.MOUNT_COOLDOWN);
			ant = AntEntity.summon(p, AntKind.CARPENTER, p.position(), AntEntity.MODE_MOUNT, -1);
			if (ant == null) {
				return;
			}
		} else {
			ant.teleportTo(p.getX(), p.getY(), p.getZ());
		}
		if (!AntMan.tiny(p)) {
			AntMan.setSize(p, AntManState.SIZE_TINY); // the ride is the shrink
		}
		p.startRiding(ant, true);
		sound(p, SoundEvents.BEE_LOOP, 0.8f, 0.6f);
		AntMan.say(p, "message.projecthero.antman.antony", ChatFormatting.GOLD);
	}

	/** Shift+X while riding: off. (The mount mixin keeps plain Shift from dropping him.) */
	public static boolean ridingAntony(net.minecraft.world.entity.player.Player p) {
		return p.getVehicle() instanceof AntEntity a && a.mode() == AntEntity.MODE_MOUNT;
	}

	// ---------------------------------------------------------------- C

	/** C (v0.18.11 round 10): a tap is Ant Command, Shift+C calls ants, holding it opens the wheel (client, {@link #wheel}). */
	public static void c(ServerPlayer p, boolean shift) {
		if (shift) {
			callAnts(p);
		} else {
			command(p);
		}
	}

	/** One of the ant wheel's commands ({@link #WHEEL} index). */
	public static void wheel(ServerPlayer p, int index) {
		if (index < 0 || index >= WHEEL.length) {
			return;
		}
		switch (WHEEL[index]) {
			case COMMAND -> command(p);
			case SWARM -> swarm(p);
			case STING -> sting(p);
			case DISTRACT -> distract(p);
			case GUARD -> guard(p);
			case GATHER -> gather(p);
			case RECALL -> recall(p);
			default -> {
			}
		}
	}

	/** Grow for one swing and launch the target into the air. */
	private static void uppercut(ServerPlayer p) {
		if (!ready(p, UPPERCUT) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		LivingEntity t = target(p, 4.5);
		if (!AntMan.spend(p, false, AntManConfig.UPPERCUT_COST)) {
			return;
		}
		cooldown(p, UPPERCUT, AntManConfig.UPPERCUT_COOLDOWN);
		Session s = new Session(S_UPPERCUT, p.level().getGameTime());
		s.targetId = t == null ? -1 : t.getId();
		SESSIONS.put(p.getUUID(), s);
		trail(p, 12);
		AntManSounds.play(p, true, false);
	}

	/** Tiny C: grow to full size under the target's chin, launching it, then shrink again. */
	private static void popUp(ServerPlayer p) {
		if (!ready(p, POP_UP) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		LivingEntity t = target(p, 3.5);
		if (t == null) {
			t = nearestEnemy(p, 2.5);
		}
		if (!AntMan.spend(p, false, AntManConfig.UPPERCUT_COST)) {
			return;
		}
		cooldown(p, POP_UP, AntManConfig.UPPERCUT_COOLDOWN);
		Session s = new Session(S_POPUP, p.level().getGameTime());
		s.targetId = t == null ? -1 : t.getId();
		SESSIONS.put(p.getUUID(), s);
		if (t != null) {
			Vec3 under = t.position().subtract(t.getLookAngle().multiply(1, 0, 1).normalize().scale(-0.1));
			p.teleportTo(under.x, t.getY(), under.z);
		}
		AntMan.setSize(p, AntManState.SIZE_NORMAL);
		trail(p, 16);
	}

	// ---------------------------------------------------------------- V

	/**
	 * V (v0.18.11 round 10, user: "put the shrinking and growing on V"): shrink / back to full size; Shift+V Giant-Man, and while giant
	 * the Size Surge. V while giant brings him back to full size with the old Shrink Dodge's moment of hits missing him.
	 */
	public static void v(ServerPlayer p, boolean shift) {
		int suit = AntMan.state(p).suit;
		java.util.function.BooleanSupplier check;
		if (AntMan.giant(p)) {
			check = shift ? () -> ready(p, SURGE_ID) : () -> true;
		} else if (AntMan.tiny(p)) {
			check = () -> true;
		} else if (shift) {
			check = () -> {
				if (!AntMan.fits(p, AntMan.scaleOf(AntManState.SIZE_GIANT, suit))) {
					AntMan.say(p, "message.projecthero.antman.no_room", ChatFormatting.GRAY);
					return false;
				}
				return affords(p, false, AntManConfig.growCost(suit));
			};
		} else {
			check = () -> affords(p, true, AntManConfig.shrinkCost(suit));
		}
		if (helmetFirst(p, check, q -> v(q, shift))) {
			return;
		}
		if (AntMan.giant(p)) {
			if (shift) {
				sizeSurge(p);
			} else {
				IFRAMES.put(p.getUUID(), p.level().getGameTime() + AntManConfig.DODGE_TICKS);
				SESSIONS.remove(p.getUUID());
				AntMan.setSize(p, AntManState.SIZE_NORMAL);
			}
			return;
		}
		if (shift) {
			AntMan.toggleGiant(p);
		} else {
			AntMan.toggleTiny(p);
		}
	}

	/** Every ant he called goes home (Antony too, unless he is on him). */
	static void recall(ServerPlayer p) {
		for (AntEntity a : AntEntity.summonsOf(p, 64)) {
			if (a.mode() != AntEntity.MODE_MOUNT || !a.isVehicle()) {
				a.vanish();
			}
		}
		sound(p, SoundEvents.SILVERFISH_AMBIENT, 0.6f, 1.2f);
		AntMan.say(p, "message.projecthero.antman.recalled", ChatFormatting.GRAY);
	}

	/** C: his ants, and wild ants near him, go for what he is looking at. */
	static void command(ServerPlayer p) {
		if (!ready(p, COMMAND)) {
			return;
		}
		LivingEntity t = target(p, 32.0);
		if (t == null) {
			AntMan.say(p, "message.projecthero.antman.no_target", ChatFormatting.GRAY);
			return;
		}
		cooldown(p, COMMAND, AntManConfig.COMMAND_COOLDOWN);
		int n = 0;
		for (AntEntity a : level(p).getEntitiesOfClass(AntEntity.class, p.getBoundingBox().inflate(16), a -> a.isAlive() && a != t
				&& (p.getUUID().equals(a.getOwnerUUID()) || (!a.summoned() && a.carried().isEmpty())))) {
			if (a.mode() == AntEntity.MODE_MOUNT || a.mode() == AntEntity.MODE_STING) {
				continue;
			}
			a.command(t, 200);
			n++;
		}
		Vec3 at = t.position().add(0, t.getBbHeight() + 0.3, 0);
		level(p).sendParticles(AntMan.RED, at.x, at.y, at.z, 12, 0.2, 0.1, 0.2, 0);
		sound(p, SoundEvents.NOTE_BLOCK_BIT.value(), 0.6f, 1.8f);
		AntMan.say(p, "message.projecthero.antman.commanded", ChatFormatting.GOLD, n);
	}

	// ---------------------------------------------------------------- Giant-Man's full key set (v0.18.11 round 3)

	/** {@code atHank} blocks at Hank's 3x, growing with his size. */
	private static double reach(ServerPlayer p, double atHank) {
		return atHank * grow(p);
	}

	/** Round 10: where his crosshair points ({@link GiantAim}), against the enemies round his eye. */
	private static GiantAim.Aim aim(ServerPlayer p, double range, double radius) {
		return GiantAim.aim(p, range, radius, enemies(p, p.getEyePosition(), GiantAim.reach(p, range) + 2.0));
	}

	/** The ground under a point, if there is ground within a few blocks of it (null for a point in the air). */
	private static Vec3 groundNear(ServerPlayer p, Vec3 c) {
		Vec3 g = ground(p, c);
		return g == c ? null : g;
	}

	private static Vec3 flat(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		Vec3 f = new Vec3(look.x, 0, look.z);
		return f.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0f, p.getYRot()) : f.normalize();
	}

	/** The nearest enemy in front of him within {@code r}. */
	private static LivingEntity frontEnemy(ServerPlayer p, double r) {
		Vec3 f = flat(p);
		LivingEntity best = null;
		double bd = Double.MAX_VALUE;
		for (LivingEntity e : enemies(p, p.position(), r)) {
			Vec3 to = e.position().subtract(p.position());
			Vec3 tf = new Vec3(to.x, 0, to.z);
			if (tf.lengthSqr() > 1.0e-4 && tf.normalize().dot(f) < 0.3) {
				continue;
			}
			double d = to.lengthSqr();
			if (d < bd) {
				bd = d;
				best = e;
			}
		}
		return best;
	}

	/** The top of the ground near {@code c} (within a few blocks up or down). */
	private static Vec3 ground(ServerPlayer p, Vec3 c) {
		ServerLevel l = level(p);
		net.minecraft.core.BlockPos.MutableBlockPos m = new net.minecraft.core.BlockPos.MutableBlockPos();
		int x = net.minecraft.util.Mth.floor(c.x), z = net.minecraft.util.Mth.floor(c.z), y0 = net.minecraft.util.Mth.floor(c.y);
		for (int y = y0 + 3; y >= y0 - 6; y--) {
			m.set(x, y, z);
			if (!l.getBlockState(m).getCollisionShape(l, m).isEmpty() && l.getBlockState(m.above()).getCollisionShape(l, m.above()).isEmpty()) {
				return new Vec3(c.x, y + 1, c.z);
			}
		}
		return c;
	}

	private static BlockState groundState(ServerPlayer p, Vec3 c) {
		BlockState s = level(p).getBlockState(net.minecraft.core.BlockPos.containing(c.x, c.y - 0.5, c.z));
		return s.isAir() || !s.getFluidState().isEmpty() ? net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState() : s;
	}

	/** Bits of the ground thrown straight up (particles only: the terrain is never changed). */
	private static void popBlocks(ServerPlayer p, Vec3 c, double r, int n) {
		ServerLevel l = level(p);
		BlockParticleOption opt = new BlockParticleOption(ParticleTypes.BLOCK, groundState(p, c));
		for (int i = 0; i < n; i++) {
			double dx = (p.getRandom().nextDouble() - 0.5) * 2 * r, dz = (p.getRandom().nextDouble() - 0.5) * 2 * r;
			l.sendParticles(opt, c.x + dx, c.y + 0.1, c.z + dz, 0, dx * 0.08, 0.45 + p.getRandom().nextDouble() * 0.45, dz * 0.08, 1.0);
		}
	}

	/** Giant Shift+R: both fists overhead and down on one target. */
	private static void hammerFist(ServerPlayer p) {
		if (!ready(p, HAMMER)) {
			return;
		}
		GiantAim.Aim a = aim(p, reach(p, 6.0), reach(p, 1.0));
		LivingEntity t = a.target();
		cooldown(p, HAMMER, AntManConfig.HAMMER_COOLDOWN);
		p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
		p.swing(net.minecraft.world.InteractionHand.OFF_HAND, true);
		Vec3 at = t != null ? t.position() : a.point();
		if (t != null) {
			hit(p, t, dmg(p, AntManConfig.HAMMER_DAMAGE), flat(p).scale(0.3).add(0, -0.4, 0));
		}
		for (LivingEntity e : enemies(p, at, reach(p, 1.6))) {
			if (e != t) {
				hit(p, e, dmg(p, AntManConfig.HAMMER_DAMAGE) * 0.5f, e.position().subtract(at).multiply(1, 0, 1).normalize().scale(0.5).add(0, 0.3, 0));
			}
		}
		// round 10: the fists come down into the ground there
		Vec3 g = groundNear(p, at);
		if (g != null) {
			at = g;
			AntManTerrain.crater(p, g, reach(p, AntManConfig.HAMMER_CRATER), 1.0 + grow(p) * 0.6, AntManConfig.BREAK_MAX);
		}
		groundBurst(p, at, reach(p, 1.6));
		popBlocks(p, at, reach(p, 1.0), 24);
		level(p).sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.3, at.z, 2, 0.4, 0.1, 0.4, 0);
		sound(p, SoundEvents.ANVIL_LAND, 0.9f, 0.5f);
		sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 0.7f);
		shake(p, 10);
	}

	/** Giant Shift+G: a stomp that splits the ground in a line in front of him. */
	private static void faultLine(ServerPlayer p) {
		if (!ready(p, FAULT) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		cooldown(p, FAULT, AntManConfig.FAULT_COOLDOWN);
		Session s = new Session(S_FAULT, p.level().getGameTime());
		s.at = p.position();
		// round 10: the split runs at what he looks at
		Vec3 to = aim(p, reach(p, AntManConfig.FAULT_LENGTH), reach(p, 1.0)).point().subtract(p.position()).multiply(1, 0, 1);
		s.dir = to.lengthSqr() < 1.0 ? flat(p) : to.normalize();
		SESSIONS.put(p.getUUID(), s);
		groundBurst(p, p.position(), reach(p, 1.4));
		sound(p, SoundEvents.RAVAGER_STEP, 1.6f, 0.4f);
		sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.7f, 0.5f);
		shake(p, 12);
	}

	private static void tickFault(ServerPlayer p, Session s, long t) {
		double len = reach(p, AntManConfig.FAULT_LENGTH);
		if (t >= 1 && t <= 10) {
			Vec3 c = ground(p, s.at.add(s.dir.scale(len * t / 10.0)));
			AntManTerrain.crater(p, c, reach(p, AntManConfig.FAULT_TRENCH), 1.0 + grow(p) * 0.4, AntManConfig.BREAK_MAX / 8);
			popBlocks(p, c, 0.6 + reach(p, 0.3), 14);
			level(p).sendParticles(ParticleTypes.CLOUD, c.x, c.y + 0.1, c.z, 4, 0.4, 0.05, 0.4, 0.03);
			if (t % 2 == 0) {
				level(p).sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.2, c.z, 1, 0, 0, 0, 0);
				level(p).playSound(null, c.x, c.y, c.z, SoundEvents.GRAVEL_BREAK, SoundSource.PLAYERS, 1.2f, 0.6f);
			}
			for (LivingEntity e : enemies(p, c, 1.2 + reach(p, 0.6))) {
				if (s.struck.add(e.getId())) {
					hit(p, e, dmg(p, AntManConfig.FAULT_DAMAGE), s.dir.scale(0.3).add(0, 1.1, 0));
				}
			}
		}
		if (t > 10) {
			s.done = true;
		}
	}

	/** Giant Shift+X: up high, then down hard; the crater's shockwave hits everything round him. */
	private static void titanDrop(ServerPlayer p) {
		if (!ready(p, DROP) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		cooldown(p, DROP, AntManConfig.DROP_COOLDOWN);
		AbilityHelpers.launchSelf(p, flat(p).scale(0.4 * grow(p)).add(0, 1.5 * Math.sqrt(grow(p)), 0));
		SESSIONS.put(p.getUUID(), new Session(S_DROP, p.level().getGameTime()));
		groundBurst(p, p.position(), reach(p, 1.0));
		sound(p, SoundEvents.RAVAGER_ROAR, 0.6f, 0.5f);
		sound(p, SoundEvents.RAVAGER_STEP, 1.4f, 0.4f);
	}

	private static void tickDrop(ServerPlayer p, Session s, long t) {
		Vec3 v = p.getDeltaMovement();
		if (s.hits == 0 && t >= 8 && v.y < 0.1) {
			s.hits = 1; // the slam down
			AbilityHelpers.launchSelf(p, new Vec3(v.x * 0.5, -2.2, v.z * 0.5));
			trail(p, 14);
			sound(p, SoundEvents.PHANTOM_SWOOP, 1.2f, 0.5f);
		}
		if (t > 4 && (p.onGround() || p.isInWater() || t > 80)) {
			double r = reach(p, AntManConfig.DROP_RADIUS);
			Vec3 c = p.position();
			for (LivingEntity e : enemies(p, c, r)) {
				Vec3 out = e.position().subtract(c);
				Vec3 f = new Vec3(out.x, 0, out.z);
				f = f.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : f.normalize();
				double k = 0.5 + 0.5 * (1.0 - Math.min(1.0, out.length() / r));
				hit(p, e, dmg(p, AntManConfig.DROP_DAMAGE), f.scale(1.3 * k).add(0, 0.9 * k, 0));
			}
			AntManTerrain.crater(p, c, reach(p, AntManConfig.DROP_CRATER), 1.0 + grow(p) * 0.8, AntManConfig.BREAK_MAX);
			groundBurst(p, c, r * 0.5);
			dustRing(p, c, r * 0.5, 28);
			dustRing(p, c, r * 0.9, 40);
			for (int i = 0; i < 3; i++) {
				popBlocks(p, c, r * (0.3 + 0.25 * i), 24);
			}
			level(p).sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.3, c.z, 1, 0, 0, 0, 0);
			sound(p, SoundEvents.GENERIC_EXPLODE.value(), 1.5f, 0.5f);
			sound(p, SoundEvents.ANVIL_LAND, 1.0f, 0.4f);
			shake(p, 30);
			s.done = true;
		}
	}

	/** Giant Shift+C: a kick that sends one target flying. */
	private static void punt(ServerPlayer p) {
		if (!ready(p, PUNT)) {
			return;
		}
		LivingEntity t = aim(p, reach(p, 4.0), reach(p, 1.2)).target();
		if (t == null) {
			t = frontEnemy(p, reach(p, 4.5));
		}
		if (t == null) {
			AntMan.say(p, "message.projecthero.antman.no_target", ChatFormatting.GRAY);
			return;
		}
		cooldown(p, PUNT, AntManConfig.PUNT_COOLDOWN);
		hit(p, t, dmg(p, AntManConfig.PUNT_DAMAGE), flat(p).scale(3.2 * Math.sqrt(grow(p))).add(0, 1.4, 0));
		Vec3 at = t.position().add(0, t.getBbHeight() * 0.5, 0);
		level(p).sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		level(p).sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 20, 0.4, 0.4, 0.4, 0.4);
		dustRing(p, ground(p, at), reach(p, 1.0), 16);
		sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.5f, 0.5f);
		sound(p, SoundEvents.RAVAGER_ATTACK, 0.9f, 0.6f);
		shake(p, 6);
	}

	/** Giant Z: pick a mob up overhead and hurl it; it hits when it lands. */
	private static void grab(ServerPlayer p) {
		if (!ready(p, GRAB) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		LivingEntity t = aim(p, reach(p, 5.0), reach(p, 1.0)).target(); // round 10: fliers too, wherever he looks
		if (t == null) {
			// v0.18.11 round 10: Rip & Hurl lost its key; with no mob in reach Grab & Throw tears up the ground instead
			ripHurl(p);
			return;
		}
		if (t.getBbHeight() > p.getBbHeight() * 0.6f || t instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) {
			AntMan.say(p, "message.projecthero.antman.too_heavy", ChatFormatting.GRAY);
			return;
		}
		cooldown(p, GRAB, AntManConfig.GRAB_COOLDOWN);
		Session s = new Session(S_GRAB, p.level().getGameTime());
		s.targetId = t.getId();
		SESSIONS.put(p.getUUID(), s);
		p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
		sound(p, SoundEvents.RAVAGER_ATTACK, 0.8f, 0.7f);
	}

	private static Vec3 overhead(ServerPlayer p) {
		return p.position().add(0, p.getBbHeight() * 1.02, 0).add(flat(p).scale(reach(p, 0.35)));
	}

	private static void tickGrab(ServerPlayer p, Session s, long t) {
		Entity e = p.level().getEntity(s.targetId);
		if (!(e instanceof LivingEntity le) || !le.isAlive()) {
			s.done = true;
			return;
		}
		if (t < AntManConfig.GRAB_HOLD) {
			// lifted up over his head, held still
			Vec3 from = le.position(), to = overhead(p);
			Vec3 at = t < 4 ? from.add(to.subtract(from).scale(0.5)) : to;
			le.teleportTo(at.x, at.y, at.z);
			le.setDeltaMovement(Vec3.ZERO);
			le.resetFallDistance();
			le.hurtMarked = true;
			return;
		}
		if (t == AntManConfig.GRAB_HOLD) {
			// round 10: thrown at the crosshair (an arc onto what he looks at; straight along his look into the sky)
			GiantAim.Aim a = aim(p, 48.0, 1.5);
			Vec3 to = a.point().subtract(le.position());
			double speed = 2.4 * Math.sqrt(grow(p));
			if (a.target() == null && a.block() == null) {
				le.setDeltaMovement(a.dir().scale(speed));
			} else {
				double d = Math.sqrt(to.x * to.x + to.z * to.z), ticks = Math.max(3.0, d / speed);
				double g = le.isNoGravity() ? 0.0 : 0.08;
				le.setDeltaMovement(to.x / ticks, (to.y + 0.5 * g * ticks * ticks) / ticks, to.z / ticks);
			}
			le.hurtMarked = true;
			p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
			sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.5f);
			return;
		}
		level(p).sendParticles(ParticleTypes.CLOUD, le.getX(), le.getY() + le.getBbHeight() * 0.5, le.getZ(), 1, 0.1, 0.1, 0.1, 0);
		if (t > AntManConfig.GRAB_HOLD + 2 && (le.onGround() || le.horizontalCollision || le.isInWater() || t > AntManConfig.GRAB_HOLD + 40)) {
			AbilityHelpers.hurtBurst(p, le, dmg(p, AntManConfig.GRAB_DAMAGE));
			for (LivingEntity o : enemies(p, le.position(), 2.5)) {
				if (o != le) {
					hit(p, o, dmg(p, AntManConfig.GRAB_DAMAGE) * 0.5f, o.position().subtract(le.position()).multiply(1, 0, 1).normalize().scale(0.6).add(0, 0.4, 0));
				}
			}
			groundBurst(p, le.position(), 1.5);
			level(p).sendParticles(ParticleTypes.EXPLOSION, le.getX(), le.getY() + 0.3, le.getZ(), 1, 0, 0, 0, 0);
			level(p).playSound(null, le.getX(), le.getY(), le.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6f, 0.8f);
			shake(p, 8);
			s.done = true;
		}
	}

	/** Giant C: tear a slab of ground up and throw it. */
	private static void ripHurl(ServerPlayer p) {
		if (!ready(p, RIP) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		cooldown(p, RIP, AntManConfig.RIP_COOLDOWN);
		Session s = new Session(S_RIP, p.level().getGameTime());
		s.at = ground(p, p.position().add(flat(p).scale(reach(p, 1.4))));
		s.block = groundState(p, s.at);
		s.dir = s.at;
		SESSIONS.put(p.getUUID(), s);
		// round 10: the slab is really torn out of the ground
		AntManTerrain.box(p, s.at, Math.max(1, (int) Math.round(grow(p) * 0.6)), 2, AntManConfig.BREAK_MAX);
		groundBurst(p, s.at, reach(p, 1.0));
		popBlocks(p, s.at, reach(p, 0.8), 30);
		p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
		sound(p, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1.0f, 0.5f);
		sound(p, SoundEvents.GRAVEL_BREAK, 1.4f, 0.5f);
		shake(p, 8);
	}

	/** The slab: a 2x2 of its own block (falling-block entities moved by hand, never placed), with a little rubble trailing. */
	private static void boulder(ServerPlayer p, Session s, Vec3 c) {
		ServerLevel l = level(p);
		if (s.queue.isEmpty()) {
			for (int i = 0; i < 4; i++) {
				var fb = net.minecraft.world.entity.EntityType.FALLING_BLOCK.create(l);
				if (fb == null) {
					continue;
				}
				net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
				tag.put("BlockState", net.minecraft.nbt.NbtUtils.writeBlockState(s.block));
				tag.putInt("Time", 1);
				tag.putBoolean("DropItem", false);
				tag.putBoolean("HurtEntities", false);
				tag.putBoolean("NoGravity", true);
				fb.load(tag);
				fb.setNoGravity(true);
				fb.noPhysics = true; // never lands, so never places its block: the session moves it and discards it
				fb.moveTo(c.x, c.y, c.z);
				l.addFreshEntity(fb);
				s.queue.add(fb.getId());
			}
		}
		double h = 0.5;
		for (int i = 0; i < s.queue.size(); i++) {
			Entity fb = l.getEntity(s.queue.get(i));
			if (fb != null) {
				Vec3 at = c.add(i % 2 == 0 ? -h : h, -0.5, i < 2 ? -h : h);
				fb.noPhysics = true;
				fb.setDeltaMovement(Vec3.ZERO);
				fb.setPos(at.x, at.y, at.z);
				// falling blocks only send their position every 20 ticks: send it every tick so the slab flies smoothly
				l.getChunkSource().broadcast(fb, new net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket(fb));
			}
		}
		if (p.getRandom().nextInt(2) == 0) {
			l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s.block), c.x, c.y - 0.5, c.z, 4, 0.5, 0.3, 0.5, 0.0);
		}
	}

	private static void dropBoulder(ServerPlayer p, Session s) {
		for (int id : s.queue) {
			Entity fb = level(p).getEntity(id);
			if (fb != null) {
				fb.discard();
			}
		}
		s.queue.clear();
	}

	private static void tickRip(ServerPlayer p, Session s, long t) {
		if (t < 8) {
			Vec3 to = overhead(p);
			Vec3 at = s.dir.add(to.subtract(s.dir).scale(t / 7.0));
			boulder(p, s, at);
			s.at = at;
			return;
		}
		if (t == 8) {
			s.at = overhead(p);
			// round 10: onto what he looks at, in an arc; at the sky, along his look
			GiantAim.Aim ga = aim(p, 48.0, 2.0);
			if (ga.target() != null || ga.block() != null) {
				Vec3 to = ga.point().subtract(s.at);
				double d = Math.sqrt(to.x * to.x + to.z * to.z), speed = 1.5 * Math.sqrt(grow(p)), ticks = Math.max(4.0, d / speed);
				s.vel = new Vec3(to.x / ticks, (to.y + 0.5 * 0.06 * ticks * ticks) / ticks, to.z / ticks);
			} else {
				s.vel = p.getLookAngle().scale(1.8 * Math.sqrt(grow(p))).add(0, 0.25, 0);
			}
			p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
			sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.4f);
		}
		s.vel = s.vel.add(0, -0.06, 0);
		Vec3 next = s.at.add(s.vel);
		var hitBlock = p.level().clip(new net.minecraft.world.level.ClipContext(s.at, next, net.minecraft.world.level.ClipContext.Block.COLLIDER,
				net.minecraft.world.level.ClipContext.Fluid.NONE, p));
		boolean struck = hitBlock.getType() != net.minecraft.world.phys.HitResult.Type.MISS;
		Vec3 end = struck ? hitBlock.getLocation() : next;
		if (!struck) {
			for (LivingEntity e : enemies(p, end, 0.8 + reach(p, 0.45))) {
				struck = true;
				break;
			}
		}
		if (struck || t > 8 + 60) {
			double r = reach(p, 3.0);
			for (LivingEntity e : enemies(p, end, r)) {
				Vec3 out = e.position().subtract(end).multiply(1, 0, 1);
				out = out.lengthSqr() < 1.0e-4 ? s.vel.multiply(1, 0, 1).normalize() : out.normalize();
				hit(p, e, dmg(p, AntManConfig.RIP_DAMAGE), out.scale(0.9).add(0, 0.6, 0));
			}
			Vec3 g = groundNear(p, end);
			if (g != null) {
				AntManTerrain.crater(p, g, reach(p, 1.1), 1.0 + grow(p) * 0.4, AntManConfig.BREAK_MAX / 2);
			}
			level(p).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s.block), end.x, end.y, end.z, 80, r * 0.4, 0.4, r * 0.4, 0.3);
			level(p).sendParticles(ParticleTypes.EXPLOSION, end.x, end.y + 0.3, end.z, 3, r * 0.3, 0.2, r * 0.3, 0);
			dustRing(p, end, r * 0.7, 24);
			level(p).playSound(null, end.x, end.y, end.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.1f, 0.6f);
			level(p).playSound(null, end.x, end.y, end.z, SoundEvents.GRAVEL_BREAK, SoundSource.PLAYERS, 1.6f, 0.5f);
			shake(p, 12);
			dropBoulder(p, s);
			s.done = true;
			return;
		}
		s.at = next;
		boulder(p, s, next);
	}

	/** Giant V: one step bigger for ten seconds; harder hits, and the Blue burns three times as fast. */
	private static void sizeSurge(ServerPlayer p) {
		if (!ready(p, SURGE_ID)) {
			return;
		}
		float k = surgeStep(p);
		if (!AntMan.fits(p, p.getScale() * k)) {
			AntMan.say(p, "message.projecthero.antman.no_room", ChatFormatting.GRAY);
			return;
		}
		cooldown(p, SURGE_ID, AntManConfig.SURGE_COOLDOWN);
		SURGE.put(p.getUUID(), p.level().getGameTime());
		trail(p, 10);
		AntManSounds.play(p, true, true);
		shake(p, 10);
		AntMan.say(p, "message.projecthero.antman.surge", ChatFormatting.AQUA);
	}

	/** Giant Shift+V: snap down to full size for half a second (hits miss him), then back up. */
	private static void shrinkDodge(ServerPlayer p) {
		if (!ready(p, DODGE) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		if (!AntMan.spend(p, true, AntManConfig.DODGE_COST)) {
			return;
		}
		cooldown(p, DODGE, AntManConfig.DODGE_COOLDOWN);
		SESSIONS.put(p.getUUID(), new Session(S_DODGE, p.level().getGameTime()));
		trail(p, AntManConfig.DODGE_TICKS + 6);
		AntManSounds.play(p, false, true);
	}

	/** The Size Surge's step (x1.3), held under vanilla's 16x ceiling: Hank 9.4x to 12.3x (22 blocks), Scott 13.9x to 16x (28.8). */
	static float surgeStep(ServerPlayer p) {
		float k = AntMan.scott(p) ? AntManConfig.SURGE_SCOTT : AntManConfig.SURGE_HANK;
		float base = AntMan.scaleOf(AntManState.SIZE_GIANT, AntMan.scott(p) ? AntManState.SUIT_SCOTT : AntManState.SUIT_HANK);
		return (float) Math.min(k, AntManConfig.SCALE_CEILING / base);
	}

	/** The Shrink Dodge is running: hits miss him. */
	public static boolean dodging(ServerPlayer p) {
		Long until = IFRAMES.get(p.getUUID());
		if (until != null) {
			if (p.level().getGameTime() <= until) {
				return true;
			}
			IFRAMES.remove(p.getUUID());
		}
		Session s = SESSIONS.get(p.getUUID());
		return s != null && s.kind == S_DODGE && p.level().getGameTime() - s.start <= AntManConfig.DODGE_TICKS;
	}

	/** The Size Surge is on (server). */
	public static boolean surging(ServerPlayer p) {
		Long start = SURGE.get(p.getUUID());
		return start != null && AntMan.giant(p) && p.level().getGameTime() - start <= AntManConfig.SURGE_TICKS;
	}

	private static float surgeFactor(ServerPlayer p, long now) {
		Long start = SURGE.get(p.getUUID());
		if (start == null || !AntMan.giant(p)) {
			return 1f;
		}
		long t = now - start;
		if (t < 0 || t > AntManConfig.SURGE_TICKS) {
			return 1f;
		}
		float k = surgeStep(p);
		double e = Math.min(1.0, Math.min(t / 6.0, (AntManConfig.SURGE_TICKS - t) / 6.0));
		return (float) Math.pow(k, e);
	}

	// ---------------------------------------------------------------- the running moves

	static void tick(ServerPlayer p) {
		long now = p.level().getGameTime();
		if (now % 20 == 0) {
			tickDiscs(p.serverLevel());
		}
		Long surge = SURGE.get(p.getUUID());
		if (surge != null && (now - surge > AntManConfig.SURGE_TICKS || !AntMan.giant(p))) {
			SURGE.remove(p.getUUID());
		}
		Session s = SESSIONS.get(p.getUUID());
		if (s == null) {
			return;
		}
		long t = now - s.start;
		switch (s.kind) {
			case S_FAULT -> tickFault(p, s, t);
			case S_DROP -> tickDrop(p, s, t);
			case S_GRAB -> tickGrab(p, s, t);
			case S_RIP -> tickRip(p, s, t);
			case S_DODGE -> {
				if (t == AntManConfig.DODGE_TICKS - 3) {
					AntManSounds.play(p, true, true); // regrowing
				}
				if (t >= AntManConfig.DODGE_TICKS) {
					s.done = true;
				}
			}
			case S_STRIKE -> tickStrike(p, s, t);
			case S_LEAP -> {
				if (t > 4 && (p.onGround() || p.isInWater() || t > 60)) {
					AntMan.setSize(p, AntManState.SIZE_NORMAL);
					s.done = true;
				}
			}
			case S_STRIDE -> {
				if (t > 4 && (p.onGround() || t > 60)) {
					double r = AntManConfig.STRIDE_RADIUS * grow(p);
					for (LivingEntity e : enemies(p, p.position(), r)) {
						hit(p, e, dmg(p, AntManConfig.STRIDE_DAMAGE), e.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(0.7).add(0, 0.5, 0));
					}
					groundBurst(p, p.position(), r * 0.6);
					sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.7f, 0.6f);
					shake(p, 14);
					s.done = true;
				}
			}
			case S_UPPERCUT -> {
				if (t == 4) {
					Entity e = p.level().getEntity(s.targetId);
					if (e instanceof LivingEntity le && le.isAlive()) {
						hit(p, le, dmg(p, AntManConfig.UPPERCUT_DAMAGE), new Vec3(0, 1.1, 0).add(p.getLookAngle().multiply(0.3, 0, 0.3)));
						Vec3 at = le.position().add(0, le.getBbHeight() * 0.5, 0);
						level(p).sendParticles(AntMan.BLUE, at.x, at.y, at.z, 20, 0.3, 0.3, 0.3, 0);
						level(p).sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 14, 0.3, 0.3, 0.3, 0.3);
					}
					p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
					sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.5f);
				}
				if (t >= 10) {
					s.done = true;
				}
			}
			case S_POPUP -> {
				if (t == 3) {
					Entity e = p.level().getEntity(s.targetId);
					if (e instanceof LivingEntity le && le.isAlive()) {
						hit(p, le, dmg(p, AntManConfig.UPPERCUT_DAMAGE), new Vec3(0, 1.2, 0));
						level(p).sendParticles(AntMan.BLUE, le.getX(), le.getY() + 0.5, le.getZ(), 20, 0.3, 0.3, 0.3, 0);
					}
					p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
					sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.7f);
				}
				if (t == 9) {
					AntMan.setSize(p, AntManState.SIZE_TINY);
				}
				if (t >= 10) {
					s.done = true;
				}
			}
			case S_BARRAGE -> tickBarrage(p, s, t);
			case S_RICOCHET -> tickRicochet(p, s, t);
			case S_TANK -> tickTank(p, s, t);
			case S_FIST -> tickFist(p, s, t);
			case S_TRIP -> tickTrip(p, s, t);
			default -> s.done = true;
		}
		if (s.done) {
			SESSIONS.remove(p.getUUID(), s);
			if (s.kind == S_RIP || s.kind == S_TANK) {
				dropBoulder(p, s);
			}
		}
	}

	/** The Shrink Strike: 0-5 the squeeze, 3+ the zip, contact (or 14) the hit and the pop back to full size. */
	private static void tickStrike(ServerPlayer p, Session s, long t) {
		Entity e = s.targetId < 0 ? null : p.level().getEntity(s.targetId);
		LivingEntity target = e instanceof LivingEntity le && le.isAlive() ? le : null;
		if (t >= 3 && t < 14 && s.hits == 0) {
			Vec3 to = target == null ? p.getLookAngle().multiply(1, 0, 1).normalize().scale(1.0)
					: target.position().add(0, target.getBbHeight() * 0.3, 0).subtract(p.position());
			if (target != null && to.length() < 0.9 + target.getBbWidth() * 0.5) {
				Vec3 look = p.getLookAngle();
				hit(p, target, dmg(p, AntManConfig.SHRINK_STRIKE_DAMAGE), new Vec3(look.x * 1.4, 0.55, look.z * 1.4));
				Vec3 at = target.position().add(0, target.getBbHeight() * 0.5, 0);
				level(p).sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 18, 0.25, 0.25, 0.25, 0.4);
				level(p).sendParticles(AntMan.RED, at.x, at.y, at.z, 12, 0.2, 0.2, 0.2, 0);
				level(p).playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.3f, 0.6f);
				p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
				p.setDeltaMovement(p.getDeltaMovement().scale(0.2));
				p.hurtMarked = true;
				s.hits = 1;
				popBack(p, s, t);
				return;
			}
			Vec3 v = to.normalize().scale(1.15);
			p.setDeltaMovement(v.x, Math.max(v.y, 0.08), v.z);
			p.hurtMarked = true;
			p.resetFallDistance();
		}
		if (t >= 14 && s.hits == 0) {
			popBack(p, s, t);
		}
	}

	private static void popBack(ServerPlayer p, Session s, long t) {
		AntMan.setSize(p, AntManState.SIZE_NORMAL);
		trail(p, 10);
		s.done = true;
	}

	/** Pym Barrage: every BARRAGE_STEP ticks he blinks to the next foe and hits it; then he pops back up (unless he started tiny). */
	private static void tickBarrage(ServerPlayer p, Session s, long t) {
		int step = AntManConfig.BARRAGE_STEP;
		if (t < 6) {
			return;
		}
		long k = t - 6;
		if (k % step == 0) {
			int idx = (int) (k / step);
			if (idx < s.queue.size()) {
				Entity e = p.level().getEntity(s.queue.get(idx));
				if (e instanceof LivingEntity le && le.isAlive()) {
					Vec3 off = p.position().subtract(le.position()).multiply(1, 0, 1);
					off = off.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : off.normalize();
					Vec3 at = le.position().add(off.scale(le.getBbWidth() * 0.5 + 0.3));
					level(p).sendParticles(AntMan.SILVER, p.getX(), p.getY() + 0.1, p.getZ(), 6, 0.1, 0.1, 0.1, 0);
					p.teleportTo(at.x, le.getY(), at.z);
					Vec3 face = le.position().subtract(at);
					p.setYRot((float) Math.toDegrees(Math.atan2(-face.x, face.z)));
					hit(p, le, dmg(p, AntManConfig.BARRAGE_DAMAGE), off.scale(-1.3).add(0, 0.5, 0));
					Vec3 c = le.position().add(0, le.getBbHeight() * 0.5, 0);
					level(p).sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 16, 0.25, 0.25, 0.25, 0.4);
					level(p).sendParticles(AntMan.RED, c.x, c.y, c.z, 10, 0.2, 0.2, 0.2, 0);
					level(p).playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.2f, 0.6f + idx * 0.1f);
					p.swing(idx % 2 == 0 ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND, true);
				}
				trail(p, step + 6);
			} else {
				if (s.hits == 0) {
					AntMan.setSize(p, AntManState.SIZE_NORMAL);
					dustRing(p, p.position(), 1.0, 24);
				}
				s.done = true;
			}
		}
		p.resetFallDistance();
	}

	// ---------------------------------------------------------------- v0.18.11 round 10: the new moves

	/** Tiny Shift+R: bounce between up to three enemies, a hit on each, staying tiny. */
	private static void ricochet(ServerPlayer p) {
		if (!ready(p, RICOCHET) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		LivingEntity first = target(p, 12.0);
		if (first == null) {
			first = nearestEnemy(p, 8.0);
		}
		if (first == null) {
			AntMan.say(p, "message.projecthero.antman.no_target", ChatFormatting.GRAY);
			return;
		}
		if (!AntMan.spend(p, true, AntManConfig.RICOCHET_COST)) {
			return;
		}
		cooldown(p, RICOCHET, AntManConfig.RICOCHET_COOLDOWN);
		Session s = new Session(S_RICOCHET, p.level().getGameTime());
		s.queue.add(first.getId());
		LivingEntity last = first;
		while (s.queue.size() < AntManConfig.RICOCHET_TARGETS) {
			LivingEntity next = null;
			double bd = AntManConfig.RICOCHET_HOP * AntManConfig.RICOCHET_HOP;
			for (LivingEntity e : enemies(p, last.position(), AntManConfig.RICOCHET_HOP)) {
				double d = e.distanceToSqr(last);
				if (!s.queue.contains(e.getId()) && d < bd) {
					bd = d;
					next = e;
				}
			}
			if (next == null) {
				break;
			}
			s.queue.add(next.getId());
			last = next;
		}
		SESSIONS.put(p.getUUID(), s);
		trail(p, s.queue.size() * AntManConfig.RICOCHET_STEP + 8);
		sound(p, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.8f, 1.8f);
	}

	private static void tickRicochet(ServerPlayer p, Session s, long t) {
		int step = AntManConfig.RICOCHET_STEP;
		if (t % step != 0) {
			p.resetFallDistance();
			return;
		}
		int idx = (int) (t / step);
		if (idx >= s.queue.size()) {
			s.done = true;
			return;
		}
		Entity e = p.level().getEntity(s.queue.get(idx));
		if (e instanceof LivingEntity le && le.isAlive()) {
			Vec3 off = p.position().subtract(le.position()).multiply(1, 0, 1);
			off = off.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : off.normalize();
			Vec3 at = le.position().add(off.scale(le.getBbWidth() * 0.5 + 0.15));
			p.teleportTo(at.x, le.getY() + le.getBbHeight() * 0.5, at.z);
			Vec3 face = le.position().subtract(at);
			p.setYRot((float) Math.toDegrees(Math.atan2(-face.x, face.z)));
			hit(p, le, dmg(p, AntManConfig.RICOCHET_DAMAGE), off.scale(-0.9).add(0, 0.35, 0));
			Vec3 c = le.position().add(0, le.getBbHeight() * 0.5, 0);
			level(p).sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 12, 0.2, 0.2, 0.2, 0.4);
			level(p).playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.1f, 1.2f + idx * 0.15f);
			p.swing(idx % 2 == 0 ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND, true);
		}
		p.resetFallDistance();
	}

	/**
	 * Shift+G (normal or tiny): the films' tank keychain. He throws a shrunken tank; where it lands it grows back to full size, crushing
	 * what is under it and throwing everything near it about, then shrinks away. Block displays, never placed.
	 */
	private static void tankToss(ServerPlayer p) {
		if (!ready(p, TANK) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		if (!AntMan.spend(p, false, AntManConfig.TANK_COST)) {
			return;
		}
		cooldown(p, TANK, AntManConfig.TANK_COOLDOWN);
		Session s = new Session(S_TANK, p.level().getGameTime());
		s.at = p.getEyePosition().add(p.getLookAngle().scale(0.4));
		s.vel = p.getLookAngle().scale(1.25).add(0, 0.18, 0);
		s.hits = 0; // 0 flying, 1 grown
		SESSIONS.put(p.getUUID(), s);
		tank(p, s, s.at, 0.1f, 0);
		p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
		sound(p, SoundEvents.TRIDENT_THROW.value(), 0.6f, 1.5f);
	}

	/** The tank's parts: {block, x0, y0, z0, sx, sy, sz} in blocks, barrel along +z. */
	private static final Object[][] TANK_PARTS = {
			{ net.minecraft.world.level.block.Blocks.GREEN_TERRACOTTA, -1.2f, 0.35f, -1.8f, 2.4f, 0.75f, 3.6f },
			{ net.minecraft.world.level.block.Blocks.BLACK_CONCRETE, -1.45f, 0f, -1.9f, 0.55f, 0.7f, 3.8f },
			{ net.minecraft.world.level.block.Blocks.BLACK_CONCRETE, 0.9f, 0f, -1.9f, 0.55f, 0.7f, 3.8f },
			{ net.minecraft.world.level.block.Blocks.GREEN_TERRACOTTA, -0.8f, 1.1f, -0.9f, 1.6f, 0.65f, 1.7f },
			{ net.minecraft.world.level.block.Blocks.GRAY_CONCRETE, -0.15f, 1.25f, 0.6f, 0.3f, 0.3f, 2.3f } };

	/** Places (first call) or moves the tank's displays to {@code at}, at {@code k} of full size, easing there over {@code ease} ticks. */
	private static void tank(ServerPlayer p, Session s, Vec3 at, float k, int ease) {
		ServerLevel l = level(p);
		if (s.queue.isEmpty()) {
			float yaw = p.getYRot();
			for (Object[] part : TANK_PARTS) {
				var d = net.minecraft.world.entity.EntityType.BLOCK_DISPLAY.create(l);
				if (d == null) {
					continue;
				}
				d.setBlockState(((net.minecraft.world.level.block.Block) part[0]).defaultBlockState());
				d.moveTo(at.x, at.y, at.z, yaw, 0f);
				d.setYRot(yaw);
				l.addFreshEntity(d);
				s.queue.add(d.getId());
			}
		}
		for (int i = 0; i < s.queue.size(); i++) {
			if (!(l.getEntity(s.queue.get(i)) instanceof net.minecraft.world.entity.Display.BlockDisplay d)) {
				continue;
			}
			Object[] part = TANK_PARTS[i];
			d.setTransformationInterpolationDelay(0);
			d.setTransformationInterpolationDuration(ease);
			d.setTransformation(new com.mojang.math.Transformation(new org.joml.Vector3f((float) part[1] * k, (float) part[2] * k, (float) part[3] * k), null,
					new org.joml.Vector3f((float) part[4] * k, (float) part[5] * k, (float) part[6] * k), null));
			d.setPos(at.x, at.y, at.z);
			l.getChunkSource().broadcast(d, new net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket(d));
		}
	}

	private static void tickTank(ServerPlayer p, Session s, long t) {
		if (s.hits == 0) {
			s.vel = s.vel.add(0, -0.05, 0);
			Vec3 next = s.at.add(s.vel);
			var hitBlock = p.level().clip(new net.minecraft.world.level.ClipContext(s.at, next, net.minecraft.world.level.ClipContext.Block.COLLIDER,
					net.minecraft.world.level.ClipContext.Fluid.NONE, p));
			boolean struck = hitBlock.getType() != net.minecraft.world.phys.HitResult.Type.MISS;
			Vec3 end = struck ? hitBlock.getLocation() : next;
			if (!struck && !enemies(p, end, 0.9).isEmpty()) {
				struck = true;
			}
			if (struck || t > 60) {
				Vec3 c = ground(p, end);
				s.at = c;
				s.hits = 1;
				s.start2 = t;
				tank(p, s, c, 1f, 4);
				double r = AntManConfig.TANK_RADIUS;
				for (LivingEntity e : enemies(p, c, r)) {
					Vec3 out = e.position().subtract(c).multiply(1, 0, 1);
					out = out.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : out.normalize();
					hit(p, e, dmg(p, AntManConfig.TANK_DAMAGE), out.scale(1.1).add(0, 0.7, 0));
				}
				level(p).sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.6, c.z, 3, 1.0, 0.3, 1.0, 0);
				groundBurst(p, c, r * 0.7);
				level(p).playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.2f, 0.5f);
				level(p).playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8f, 0.8f);
				level(p).playSound(null, c.x, c.y, c.z, AntManSounds.GROW, SoundSource.PLAYERS, 1.0f, 0.8f);
				return;
			}
			s.at = next;
			tank(p, s, next, 0.1f, 0);
			return;
		}
		long since = t - s.start2;
		if (since == AntManConfig.TANK_LINGER) {
			tank(p, s, s.at, 0.02f, 5); // shrinks away
			level(p).playSound(null, s.at.x, s.at.y, s.at.z, AntManSounds.SHRINK, SoundSource.PLAYERS, 0.8f, 1.1f);
		}
		if (since >= AntManConfig.TANK_LINGER + 6) {
			s.done = true;
		}
	}

	/** Z (normal size): one arm grows huge for a long punch down his look. */
	private static void giantFist(ServerPlayer p) {
		if (!ready(p, FIST) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		if (!AntMan.spend(p, false, AntManConfig.FIST_COST)) {
			return;
		}
		cooldown(p, FIST, AntManConfig.FIST_COOLDOWN);
		SESSIONS.put(p.getUUID(), new Session(S_FIST, p.level().getGameTime()));
		AntManSuitUp.start(p, AntManState.ANIM_FIST);
		AntManSounds.play(p, true, false);
	}

	private static void tickFist(ServerPlayer p, Session s, long t) {
		if (t == 5) {
			// the fist is out: everything along the first FIST_RANGE blocks of his look, the first in line hardest
			Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
			double range = AntManConfig.FIST_RANGE;
			var hitBlock = p.level().clip(new net.minecraft.world.level.ClipContext(eye, eye.add(look.scale(range)),
					net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
			if (hitBlock.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
				range = hitBlock.getLocation().distanceTo(eye) + 0.5;
			}
			List<LivingEntity> line = new ArrayList<>();
			for (LivingEntity e : enemies(p, eye.add(look.scale(range * 0.5)), range * 0.5 + 1.5)) {
				Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
				double along = to.dot(look);
				if (along < 0 || along > range) {
					continue;
				}
				if (to.subtract(look.scale(along)).length() < 1.2 + e.getBbWidth() * 0.5) {
					line.add(e);
				}
			}
			line.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
			for (int i = 0; i < line.size(); i++) {
				LivingEntity e = line.get(i);
				hit(p, e, dmg(p, AntManConfig.FIST_DAMAGE) * (i == 0 ? 1f : 0.6f), look.scale(2.0).add(0, 0.45, 0));
				Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
				level(p).sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0, 0, 0, 0);
			}
			Vec3 tip = eye.add(look.scale(range));
			level(p).sendParticles(ParticleTypes.CLOUD, tip.x, tip.y, tip.z, 8, 0.4, 0.4, 0.4, 0.05);
			p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
			sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.4f, 0.5f);
			sound(p, SoundEvents.RAVAGER_ATTACK, 0.7f, 0.9f);
		}
		if (t == 9) {
			AntManSounds.play(p, false, false);
		}
		if (t >= AntManConfig.FIST_TICKS) {
			s.done = true;
		}
	}

	/** Tiny Z: a dash through their legs; everyone on the line is knocked down. */
	private static void trip(ServerPlayer p) {
		if (!ready(p, TRIP) || SESSIONS.containsKey(p.getUUID())) {
			return;
		}
		if (!AntMan.spend(p, true, AntManConfig.TRIP_COST)) {
			return;
		}
		cooldown(p, TRIP, AntManConfig.TRIP_COOLDOWN);
		Session s = new Session(S_TRIP, p.level().getGameTime());
		s.at = p.position();
		s.dir = flat(p);
		SESSIONS.put(p.getUUID(), s);
		trail(p, 14);
		sound(p, SoundEvents.ELYTRA_FLYING, 0.3f, 2.0f);
	}

	private static void tickTrip(ServerPlayer p, Session s, long t) {
		Vec3 v = s.dir.scale(AntManConfig.TRIP_LENGTH / 9.0);
		p.setDeltaMovement(v.x, Math.min(0, p.getDeltaMovement().y), v.z);
		p.hurtMarked = true;
		for (LivingEntity e : enemies(p, p.position(), 1.4)) {
			if (s.struck.add(e.getId())) {
				hit(p, e, dmg(p, AntManConfig.TRIP_DAMAGE), new Vec3(-s.dir.x * 0.2, 0.35, -s.dir.z * 0.2));
				e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, AntManConfig.TRIP_DOWN_TICKS, 4, false, true));
				e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, AntManConfig.TRIP_DOWN_TICKS, 1, false, true));
				if (e instanceof Mob m) {
					m.getNavigation().stop();
				}
				level(p).sendParticles(ParticleTypes.CLOUD, e.getX(), e.getY() + 0.2, e.getZ(), 6, 0.3, 0.1, 0.3, 0.02);
				level(p).playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 0.8f, 1.4f);
			}
		}
		if (t >= 9 || p.horizontalCollision) {
			p.setDeltaMovement(p.getDeltaMovement().multiply(0.2, 1, 0.2));
			p.hurtMarked = true;
			s.done = true;
		}
	}

	/** Shift+C: a mixed group of ants comes out of the suit and follows him; they obey C and the wheel. */
	private static void callAnts(ServerPlayer p) {
		if (!ready(p, CALL)) {
			return;
		}
		cooldown(p, CALL, AntManConfig.CALL_COOLDOWN);
		int n = AntMan.scott(p) ? AntManConfig.CALL_SCOTT : AntManConfig.CALL_HANK;
		// the oldest followers go first if this would be too many
		List<AntEntity> mine = new ArrayList<>();
		for (AntEntity a : AntEntity.summonsOf(p, 64)) {
			if (a.mode() == AntEntity.MODE_FOLLOW) {
				mine.add(a);
			}
		}
		for (int i = 0; i < mine.size() + n - AntManConfig.CALL_SCOTT * 2 && i < mine.size(); i++) {
			mine.get(i).vanish();
		}
		AntKind[] mix = { AntKind.FIRE, AntKind.FIRE, AntKind.CRAZY, AntKind.BULLET, AntKind.FIRE, AntKind.CRAZY, AntKind.BULLET };
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n;
			Vec3 at = p.position().add(Math.cos(a) * 0.8, 0.1, Math.sin(a) * 0.8);
			AntEntity.summon(p, mix[i % mix.length], at, AntEntity.MODE_FOLLOW, AntManConfig.CALL_LIFE);
		}
		sound(p, SoundEvents.SILVERFISH_AMBIENT, 1.0f, 1.4f);
		AntMan.say(p, "message.projecthero.antman.called", ChatFormatting.GOLD, n);
	}

	/** The wheel's Guard me: his ants stay close and go for anything that comes at him. */
	static void guard(ServerPlayer p) {
		if (!ready(p, GUARD)) {
			return;
		}
		int n = 0;
		for (AntEntity a : AntEntity.summonsOf(p, 32)) {
			if (a.mode() == AntEntity.MODE_FOLLOW || a.mode() == AntEntity.MODE_SWARM) {
				a.guard(true);
				n++;
			}
		}
		if (n == 0) {
			AntMan.say(p, "message.projecthero.antman.no_ants", ChatFormatting.GRAY);
			return;
		}
		cooldown(p, GUARD, AntManConfig.GUARD_COOLDOWN);
		sound(p, SoundEvents.NOTE_BLOCK_BIT.value(), 0.6f, 1.2f);
		AntMan.say(p, "message.projecthero.antman.guarding", ChatFormatting.GOLD, n);
	}

	/** The wheel's Gather food: his ants fetch food lying near him and bring it to him. */
	static void gather(ServerPlayer p) {
		if (!ready(p, GATHER)) {
			return;
		}
		List<AntEntity> ants = new ArrayList<>();
		for (AntEntity a : AntEntity.summonsOf(p, 32)) {
			if (a.mode() == AntEntity.MODE_FOLLOW && a.carried().isEmpty()) {
				ants.add(a);
			}
		}
		if (ants.isEmpty()) {
			AntMan.say(p, "message.projecthero.antman.no_ants", ChatFormatting.GRAY);
			return;
		}
		List<net.minecraft.world.entity.item.ItemEntity> food = level(p).getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
				p.getBoundingBox().inflate(AntManConfig.GATHER_RANGE), it -> it.isAlive() && AntEntity.feedable(it.getItem()));
		if (food.isEmpty()) {
			AntMan.say(p, "message.projecthero.antman.no_food", ChatFormatting.GRAY);
			return;
		}
		cooldown(p, GATHER, AntManConfig.GATHER_COOLDOWN);
		food.sort(Comparator.comparingDouble(it -> it.distanceToSqr(p)));
		for (int i = 0; i < ants.size(); i++) {
			ants.get(i).fetch(food.get(i % food.size()));
		}
		sound(p, SoundEvents.NOTE_BLOCK_BIT.value(), 0.6f, 1.5f);
		AntMan.say(p, "message.projecthero.antman.gathering", ChatFormatting.GOLD);
	}

	// ---------------------------------------------------------------- helpers

	private static LivingEntity nearestEnemy(ServerPlayer p, double r) {
		LivingEntity best = null;
		double bd = Double.MAX_VALUE;
		for (LivingEntity e : enemies(p, p.position(), r)) {
			double d = e.distanceToSqr(p);
			if (d < bd) {
				bd = d;
				best = e;
			}
		}
		return best;
	}

	/** A short camera tremor for players near Giant-Man (the shake payload). */
	static void shake(ServerPlayer p, int ticks) {
		double range = 24.0 * Math.max(1.0, grow(p) * 1.2); // ~50 blocks for Hank at 17, like the Titan Shifter's 40
		for (ServerPlayer other : level(p).getEntitiesOfClass(ServerPlayer.class, new AABB(p.blockPosition()).inflate(range))) {
			float strength = (float) Math.max(0.15, 1.0 - other.distanceTo(p) / range);
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(other,
					new com.projecthero.mod.antman.network.AntManShakePayload(ticks, strength));
		}
	}
}
