package com.projecthero.mod.stand;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.stand.data.StandState;
import com.projecthero.mod.stand.data.TuskLook;
import com.projecthero.mod.stand.entity.SpinHoleEntity;
import com.projecthero.mod.stand.entity.StandEntities;
import com.projecthero.mod.stand.entity.TuskNailEntity;
import com.projecthero.mod.stand.network.StandFxPayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Tusk round 3: the attacks, one moveset per Act (user: "i want to almost give each different act of tusk a different
 * moveset ... when they evolve to a new act then they stick with that act all the time and get the upgraded moveset"). Every number
 * below is indexed by Act (index 0 unused); a move keeps its damage as the Acts go up (user: "dont increase
 * damage as the stand acts evolve"), except the nails, which the user raised once, at Act 2: the rest is effects, cooldowns and range. The body, XP, evolution, tea and horse are
 * {@link Tusk}'s.
 *
 * <p>A shot first raises the hand ({@link TuskLook}), then the nail leaves ({@link #RAISE} ticks later); a volley leaves finger by
 * finger. Cooldown, nails and Stamina are paid on the press.
 */
public final class TuskMoves {
	public static final float[] NAIL_DAMAGE = { 0, 7, 12, 12, 12 };
	public static final int[] NAIL_COOLDOWN = { 0, 6, 6, 5, 5 };
	public static final double NAIL_SPEED = 2.0;
	/** The hand comes up for this long before the first nail leaves; a volley's fingers follow each other this far apart. */
	public static final int RAISE = 2;
	public static final int FINGER_GAP = 3;

	public static final float[] VOLLEY_DAMAGE = { 0, 5, 10, 10, 10 };
	public static final int[] VOLLEY_COOLDOWN = { 0, 80, 70, 60, 60 };
	public static final int VOLLEY_MAX = 5;
	public static final float VOLLEY_COST = 8f;
	public static final double VOLLEY_RANGE = 32.0;

	/** G: Nail Slash in Acts 1-3, the Heavy Punch in Act 4. */
	public static final float[] SLASH_DAMAGE = { 0, 12, 12, 12, 22 };
	public static final int[] SLASH_COOLDOWN = { 0, 80, 75, 70, 70 };
	public static final float SLASH_COST = 6f;
	public static final double SLASH_REACH = 2.8;
	public static final double HEAVY_REACH = 4.0;
	public static final int[] SLASH_STUN = { 0, 20, 24, 30, 20 };
	public static final int SHIELD_BREAK = 100;

	/** Shift+G: the Ground Slash (Act 1), the Golden Rectangle Nail after that. */
	public static final float[] FOCUS_DAMAGE = { 0, 15, 18, 18, 18 };
	public static final int[] FOCUS_COOLDOWN = { 0, 120, 110, 100, 90 };
	public static final int[] FOCUS_HOLES = { 0, 0, 1, 1, 1 };
	public static final float FOCUS_COST = 10f;
	public static final int FOCUS_CHARGE = 8;
	/** The slash leaves the ground under his nails this long after the press, and runs this many blocks a tick. */
	public static final int GROUND_CHARGE = 7;
	public static final double GROUND_RANGE = 20.0;
	public static final int GROUND_PACE = 2;

	public static final float[] RETURN_DAMAGE = { 0, 0, 9, 9, 9 };
	/** Nails that come back even with none lying about (never more than {@link #MISSED_MAX} in all). */
	public static final int[] RETURN_FREE = { 0, 0, 0, 2, 2 };
	public static final int[] RETURN_COOLDOWN = { 0, 0, 100, 90, 80 };
	public static final float RETURN_COST = 12f;
	public static final double RETURN_RANGE = 32.0;
	/** A nail that missed can be called back for this long after it stopped; one still flying counts once it has been out for {@link #FLYING_MISS} ticks. */
	public static final int MISSED_TICKS = 300;
	public static final int FLYING_MISS = 6;
	public static final int MISSED_MAX = 5;

	public static final float UPPERCUT_DAMAGE = 16f;
	/** Act 4 splits the same 16: three punches of 2, then 10. */
	public static final float UPPERCUT_PUNCH = 2f;
	public static final int UPPERCUT_PUNCHES = 3;
	public static final int[] UPPERCUT_COOLDOWN = { 0, 0, 0, 160, 140 };
	public static final float UPPERCUT_COST = 14f;
	public static final double UPPERCUT_RANGE = 16.0;
	public static final int SINK = 12;

	public static final double[] TRAVEL_RANGE = { 0, 0, 0, 100, 100 };
	public static final int[] TRAVEL_COOLDOWN = { 0, 0, 0, 160, 120 };
	public static final float TRAVEL_COST = 15f;

	public static final int SPIN_COOLDOWN = 40 * 20;
	public static final float SPIN_COST = 30f;
	public static final float SPIN_NAIL = 10f;
	public static final float SPIN_HIT = 3f;
	public static final int SPIN_EVERY = 5;
	public static final int SPIN_TICKS = 120;
	public static final float SPIN_FINISH = 28f;
	public static final double SPIN_LEASH = 96.0;

	/** Act 4's bare-handed punches (left click). */
	public static final float FIST_DAMAGE = 8f;

	public static final int HOLE_LIFE = 120;
	public static final double HOLE_RANGE = 16.0;
	public static final float HOLE_DAMAGE = 3f;
	public static final int HOLE_CUT_EVERY = 10;
	public static final double HOLE_SPEED = 0.16;
	public static final int MAX_HOLES = 4;
	public static final int HUNT_TICKS = 60;

	/** A nail that goes round a shield ({@code data/projecthero/damage_type/tusk_nail.json}, in {@code bypasses_shield}). */
	public static final ResourceKey<DamageType> PIERCING = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectHeroMod.id("tusk_nail"));

	/** A nail about to leave: when, its style, damage, which finger, who it goes for (-1: nobody), and (a returning nail) from where. */
	private record Shot(long at, int style, float damage, int finger, int of, int target, Vec3 from) {
	}

	/** A nail that hit nothing: where it ended up. */
	private record Missed(ResourceKey<Level> dim, Vec3 at, long when) {
	}

	/** The Wormhole Uppercut: whom, when he sank, punches thrown so far. */
	private record Upper(int target, long start, int punches) {
	}

	/** Golden Spin's beatdown: who sent Tusk, whom it holds and where, since when. */
	private record Beat(UUID target, ResourceKey<Level> dim, long start, Vec3 at) {
	}

	/** A Ground Slash on its way: where it is, which way, how far it has come, whom it has cut. */
	private static final class Slash {
		long start;
		Vec3 at, dir;
		double gone;
		final java.util.Set<UUID> cut = new java.util.HashSet<>();
	}

	private static final Map<UUID, Slash> SLASHES = new ConcurrentHashMap<>();
	private static final Map<UUID, List<Shot>> SHOTS = new ConcurrentHashMap<>();
	private static final Map<UUID, List<Missed>> MISSED = new ConcurrentHashMap<>();
	/** Nails from his hand still in the air. */
	private static final Map<UUID, List<TuskNailEntity>> FLYING = new ConcurrentHashMap<>();
	/** Dropping off a wall or a ceiling after Wormhole Travel: no fall damage until he is down. */
	private static final java.util.Set<UUID> DROPPING = ConcurrentHashMap.newKeySet();
	private static final Map<UUID, Upper> UPPERS = new ConcurrentHashMap<>();
	private static final Map<UUID, Beat> BEATS = new ConcurrentHashMap<>();

	private TuskMoves() {
	}

	static void clearSessionState() {
		SLASHES.clear();
		SHOTS.clear();
		MISSED.clear();
		FLYING.clear();
		DROPPING.clear();
		UPPERS.clear();
		BEATS.clear();
	}

	static void forget(UUID id) {
		SLASHES.remove(id);
		SHOTS.remove(id);
		MISSED.remove(id);
		FLYING.remove(id);
		DROPPING.remove(id);
		UPPERS.remove(id);
		BEATS.remove(id);
	}

	/** Every move in progress stops (a command changed the Act). */
	static void cancel(ServerPlayer p) {
		boolean dropping = DROPPING.contains(p.getUUID());
		forget(p.getUUID());
		if (dropping && p.isAlive()) {
			DROPPING.add(p.getUUID()); // putting Tusk away half-way down doesn't make the fall hurt
		}
		Tusk.look(p, Tusk.look(p).sunk(0L).noTravel().beat(-1).hand(0, 0L, 0));
	}

	// ---------------------------------------------------------------- shared

	static ServerLevel level(ServerPlayer p) {
		return (ServerLevel) p.level();
	}

	private static void sound(ServerPlayer p, SoundEvent e, float volume, float pitch) {
		level(p).playSound(null, p.getX(), p.getY() + 0.5, p.getZ(), e, SoundSource.PLAYERS, volume, pitch);
	}

	/** An effect of the real nails: everyone in range sees it (a Stand's own effects go through {@link Stands#vfx}). */
	static void fx(ServerLevel level, int kind, Vec3 at, Vec3 dir, float size) {
		StandFxPayload payload = new StandFxPayload(kind, at.x, at.y, at.z, dir.x, dir.y, dir.z, size);
		for (ServerPlayer v : level.players()) {
			if (v.distanceToSqr(at) < StandConfig.FX_RANGE * StandConfig.FX_RANGE && ServerPlayNetworking.canSend(v, StandFxPayload.TYPE)) {
				ServerPlayNetworking.send(v, payload);
			}
		}
	}

	private static int act(ServerPlayer p) {
		return Mth.clamp(Stands.state(p).tuskAct, 1, 4);
	}

	/** The move belongs to this Act (a key with no move yet says so). */
	private static boolean needs(ServerPlayer p, int act) {
		if (act(p) >= act) {
			return true;
		}
		Stands.say(p, "message.projecthero.tusk.locked", ChatFormatting.GRAY, act, Math.max(0, Tusk.xpFor(act) - Stands.state(p).tuskXp));
		return false;
	}

	/** Act 4 is off beating someone down (Golden Spin): its fists are busy. */
	private static boolean away(ServerPlayer p) {
		if (BEATS.containsKey(p.getUUID())) {
			Stands.say(p, "message.projecthero.tusk.away", ChatFormatting.GRAY);
			return true;
		}
		return false;
	}

	/** Enough nails, then the Stand engine's cooldown / Stamina check; the nails are spent. False (with a message) if it can't start. */
	static boolean start(ServerPlayer p, String moveId, float cost, int nails) {
		long now = p.level().getGameTime();
		if (Tusk.freeNails(Stands.state(p), now)) {
			nails = 0; // fresh from the tea
		}
		if (Stands.state(p).nails < nails) {
			Stands.say(p, "message.projecthero.tusk.no_nails", ChatFormatting.GRAY);
			return false;
		}
		if (!StarPlatinum.begin(p, moveId, cost)) {
			return false;
		}
		if (nails > 0) {
			StandState n = Stands.state(p).copy();
			if (n.nails >= Tusk.NAILS) {
				n.nailAt = now + Tusk.NAIL_REGROW; // the regrow clock starts with the first nail gone
			}
			n.nails -= nails;
			Stands.save(p, n);
		}
		return true;
	}

	private static void finish(ServerPlayer p, String moveId, int cooldown, int anim) {
		long now = p.level().getGameTime();
		StandState n = Stands.state(p).copy();
		n.abilityReadyAt.put(moveId, now + cooldown);
		n.animId = anim;
		n.animStart = now;
		Stands.save(p, n);
	}

	private static void hand(ServerPlayer p, int shot, int shots) {
		Tusk.look(p, Tusk.look(p).hand(shot, p.level().getGameTime(), shots));
	}

	private static void queue(ServerPlayer p, Shot s) {
		SHOTS.computeIfAbsent(p.getUUID(), k -> new ArrayList<>()).add(s);
	}

	// ---------------------------------------------------------------- R, Shift+R, Shift+G: nails from the hand

	/** R: one nail. */
	public static void nailShot(ServerPlayer p) {
		int a = act(p);
		if (!start(p, StandMove.NAIL_SHOT, 0f, 1)) {
			return;
		}
		long now = p.level().getGameTime();
		finish(p, StandMove.NAIL_SHOT, NAIL_COOLDOWN[a], StandState.ANIM_FLICK);
		hand(p, TuskLook.SHOT_NAIL, 1);
		queue(p, new Shot(now + RAISE, TuskNailEntity.PLAIN, NAIL_DAMAGE[a], 0, 1, -1, null));
	}

	/**
	 * Shift+R: up to five nails (as many as you have), finger by finger. one after another, each where he is aiming as it
	 * leaves (user: "dont shoot the nails in a horizontal line"). Act 2: they bend after what he aims at. Acts 3 and 4: they fly into a
	 * wormhole and come out of holes all round it.
	 */
	public static void volley(ServerPlayer p) {
		StandState st = Stands.state(p);
		int a = act(p);
		int n = Tusk.freeNails(st, p.level().getGameTime()) ? VOLLEY_MAX : Math.min(VOLLEY_MAX, st.nails);
		if (!start(p, StandMove.NAIL_VOLLEY, VOLLEY_COST, Math.max(1, n))) {
			return;
		}
		long now = p.level().getGameTime();
		finish(p, StandMove.NAIL_VOLLEY, VOLLEY_COOLDOWN[a], StandState.ANIM_FLICK);
		hand(p, TuskLook.SHOT_VOLLEY, n);
		for (int i = 0; i < n; i++) {
			queue(p, new Shot(now + RAISE + (long) i * FINGER_GAP, TuskNailEntity.VOLLEY, VOLLEY_DAMAGE[a], i, n, -1, null));
		}
	}

	/** Shift+G from Act 2: the nail spins up on the finger, then goes through any shield and leaves a hole that chases. */
	public static void focusedNail(ServerPlayer p) {
		int a = act(p);
		if (!start(p, StandMove.FOCUSED_NAIL, FOCUS_COST, 1)) {
			return;
		}
		finish(p, StandMove.FOCUSED_NAIL, FOCUS_COOLDOWN[a], StandState.ANIM_FLICK);
		hand(p, TuskLook.SHOT_FOCUS, 1);
		queue(p, new Shot(p.level().getGameTime() + FOCUS_CHARGE, TuskNailEntity.FOCUS, FOCUS_DAMAGE[a], 0, 1, -1, null));
		sound(p, StandSounds.TUSK_GOLDEN, 0.5f, 1.5f);
	}

	/**
	 * Shift+G in Act 1 (user: "he placed his spinning nails on the ground and then it created an energy slash that can slice people, make
	 * it deal 15 damage and make the range 20 blocks"): his spin runs through the ground and comes up as a slash, over steps and slopes,
	 * until 20 blocks or a wall. Cuts each thing once, from below: a shield doesn't help.
	 */
	public static void groundSlash(ServerPlayer p) {
		Vec3 look = p.getLookAngle(), dir = new Vec3(look.x, 0, look.z);
		dir = dir.lengthSqr() < 1.0e-4 ? StarPlatinum.forward(p) : dir.normalize();
		Vec3 at = floor(p, p.position().add(dir.scale(p.isPassenger() ? 0.9 : 0.5)).add(0, 0.6, 0), 3.2);
		if (at == null) {
			at = floor(p, p.position().add(0, 0.3, 0), 3.0);
		}
		if (at == null) {
			Stands.say(p, "message.projecthero.tusk.no_ground", ChatFormatting.GRAY);
			return;
		}
		if (!start(p, StandMove.FOCUSED_NAIL, FOCUS_COST, 0)) {
			return;
		}
		finish(p, StandMove.FOCUSED_NAIL, FOCUS_COOLDOWN[1], StandState.ANIM_FLICK);
		hand(p, TuskLook.SHOT_GROUND, 5);
		Slash s = new Slash();
		s.start = p.level().getGameTime() + GROUND_CHARGE;
		s.at = at;
		s.dir = dir;
		SLASHES.put(p.getUUID(), s);
		sound(p, net.minecraft.sounds.SoundEvents.GRINDSTONE_USE, 0.35f, 1.7f);
	}

	/** The top of the ground below {@code from}; null if that is inside a block or there is none. */
	private static Vec3 floor(ServerPlayer p, Vec3 from, double down) {
		BlockHitResult hit = p.level().clip(new ClipContext(from, from.subtract(0, down, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		return hit.getType() == HitResult.Type.MISS || hit.isInside() ? null : hit.getLocation();
	}

	private static void tickSlash(ServerPlayer p, long now) {
		Slash s = SLASHES.get(p.getUUID());
		if (s == null || now < s.start) {
			return;
		}
		ServerLevel level = level(p);
		if (s.gone == 0) {
			sound(p, net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 0.7f);
			sound(p, StandSounds.TUSK_NAIL, 0.7f, 0.7f);
		}
		for (int i = 0; i < GROUND_PACE; i++) {
			Vec3 was = s.at, next = s.at;
			for (int k = 0; k < 4 && next != null; k++) { // quarter blocks: up a step, down a drop
				next = floor(p, next.add(s.dir.scale(0.25)).add(0, 1.2, 0), 4.2);
			}
			if (next == null || s.gone >= GROUND_RANGE) {
				SLASHES.remove(p.getUUID()); // a wall, a pit, or the end of it
				return;
			}
			s.at = next;
			s.gone += 1.0;
			fx(level, StandFxPayload.GROUND_SLASH, was, next.subtract(was), 1f + i * 0.5f);
			var block = level.getBlockState(net.minecraft.core.BlockPos.containing(next.x, next.y - 0.05, next.z));
			if (!block.isAir()) {
				level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, block), next.x, next.y + 0.1, next.z, 4, 0.15, 0.1, 0.15, 0.1);
			}
			for (Entity e : level.getEntities(p, new AABB(was, next).inflate(0.55, 0, 0.55).expandTowards(0, 1.7, 0))) {
				if (e == p.getVehicle() || !StandCombat.isTarget(p, e) || !s.cut.add(e.getUUID())) {
					continue;
				}
				LivingEntity t = (LivingEntity) e;
				t.invulnerableTime = 0;
				if (StandCombat.hit(p, t, FOCUS_DAMAGE[1], s.dir.scale(0.15), p.damageSources().source(PIERCING, p, p))) {
					fx(level, StandFxPayload.NAIL_HIT, t.getBoundingBox().getCenter(), s.dir.scale(-1), 1.5f);
					Tusk.hitXp(p, t, FOCUS_DAMAGE[1]);
				}
			}
		}
	}

	/** Shift+Z (Act 4, on a horse): the Golden Spin nail. What it hits, Tusk Act 4 beats down. */
	public static void goldenSpin(ServerPlayer p) {
		if (!needs(p, 4) || away(p)) {
			return;
		}
		if (!(p.getVehicle() instanceof AbstractHorse)) {
			Stands.say(p, "message.projecthero.tusk.need_horse", ChatFormatting.GOLD);
			return;
		}
		if (!start(p, StandMove.TUSK_GOLDEN_SPIN, SPIN_COST, 1)) {
			return;
		}
		finish(p, StandMove.TUSK_GOLDEN_SPIN, SPIN_COOLDOWN, StandState.ANIM_FLICK);
		hand(p, TuskLook.SHOT_SPIN, 1);
		queue(p, new Shot(p.level().getGameTime() + FOCUS_CHARGE, TuskNailEntity.SPIN, SPIN_NAIL, 0, 1, -1, null));
		Stands.sound(level(p), p.position().add(0, 1, 0), StandSounds.TUSK_INFINITE, 1.0f, 1.0f);
		sound(p, StandSounds.TUSK_GOLDEN, 1.0f, 0.7f);
	}

	private static void tickShots(ServerPlayer p, long now) {
		List<Shot> list = SHOTS.get(p.getUUID());
		if (list == null) {
			return;
		}
		for (Shot s : List.copyOf(list)) {
			if (now >= s.at) {
				list.remove(s);
				if (now - s.at < 40) {
					release(p, s);
				}
			}
		}
		if (list.isEmpty()) {
			SHOTS.remove(p.getUUID());
		}
	}

	private static void release(ServerPlayer p, Shot s) {
		int a = act(p);
		ServerLevel level = level(p);
		Vec3 look = p.getLookAngle();
		// it leaves the eye's line, so it lands on the crosshair; every client draws it leaving the fingertip
		Vec3 from = p.getEyePosition().add(look.scale(0.3));
		LivingEntity t = s.target >= 0 && level.getEntity(s.target) instanceof LivingEntity le && le.isAlive() && StandCombat.isTarget(p, le) ? le : null;
		if (s.style == TuskNailEntity.RETURN) {
			returnNail(p, s, t, a);
			return;
		}
		if (s.style == TuskNailEntity.VOLLEY && a >= 2) {
			t = StarPlatinum.aimed(p, VOLLEY_RANGE); // whoever he is aiming at as this one leaves
		}
		if (s.style == TuskNailEntity.VOLLEY && t != null && a >= 3) {
			// into a small wormhole in front of the hand, out of one by the target
			TuskNailEntity in = fire(p, from, look.scale(1.2), a, TuskNailEntity.DECOY, s.finger, 0f);
			in.life = 1;
			Stands.vfx(level, StandFxPayload.WORMHOLE, from.add(look.scale(1.3)), look, 0.35f);
			out(p, t, a, s.finger, s.of, s.damage, TuskNailEntity.HOLE);
		} else {
			Vec3 dir = look;
			double speed = s.style == TuskNailEntity.VOLLEY || s.style == TuskNailEntity.PLAIN ? NAIL_SPEED : NAIL_SPEED * 1.2;
			TuskNailEntity nail = fire(p, from, dir.scale(speed), a, s.style, s.finger, s.damage);
			if (t != null) {
				nail.home(t, 0.28);
			}
		}
		float heavy = s.style == TuskNailEntity.FOCUS || s.style == TuskNailEntity.SPIN ? 1f : 0f;
		sound(p, heavy > 0 && a >= 2 ? StandSounds.TUSK_GOLDEN : StandSounds.TUSK_NAIL, 0.7f + heavy * 0.2f, 1.2f - heavy * 0.35f + s.finger * 0.05f);
	}

	static TuskNailEntity fire(ServerPlayer p, Vec3 from, Vec3 velocity, int act, int style, int finger, float damage) {
		TuskNailEntity nail = new TuskNailEntity(StandEntities.TUSK_NAIL, level(p));
		nail.setOwner(p);
		nail.set(act, style, finger);
		nail.damage = damage;
		if (style == TuskNailEntity.HOLE || style == TuskNailEntity.RETURN) {
			nail.life = TuskNailEntity.HOLE_LIFE;
		} else if (style == TuskNailEntity.PLAIN || style == TuskNailEntity.VOLLEY) {
			List<TuskNailEntity> out = FLYING.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
			out.removeIf(Entity::isRemoved);
			out.add(nail);
		}
		nail.moveTo(from.x, from.y, from.z, p.getYRot(), p.getXRot());
		nail.setDeltaMovement(velocity);
		level(p).addFreshEntity(nail);
		return nail;
	}

	/** A wormhole opens beside {@code t} (the {@code i}-th of {@code n} round it) and a nail comes out of it. */
	private static void out(ServerPlayer p, LivingEntity t, int act, int i, int n, float damage, int style) {
		ServerLevel level = level(p);
		Vec3 c = t.getBoundingBox().getCenter();
		Vec3 back = p.getEyePosition().subtract(c);
		float base = (float) Math.atan2(back.x, back.z);
		double r = t.getBbWidth() * 0.5 + 1.5;
		Vec3 exit = null;
		for (int k = 0; k < 6 && exit == null; k++) {
			double ang = base + (i + 0.5) * Math.PI * 2 / Math.max(1, n) + k * 0.5;
			Vec3 e = c.add(Math.sin(ang) * r, 0.35 + (i % 2) * 0.5, Math.cos(ang) * r);
			if (level.noCollision(new AABB(e, e).inflate(0.1)) && clear(p, e, c)) {
				exit = e;
			}
		}
		if (exit == null) {
			exit = c.add(0, t.getBbHeight() * 0.5 + 0.4, 0);
		}
		Vec3 to = c.subtract(exit).normalize();
		Stands.vfx(level, StandFxPayload.WORMHOLE, exit, to, 0.45f);
		TuskNailEntity nail = fire(p, exit, to.scale(1.2), act, style, i, damage);
		nail.home(t, 0.6);
		Stands.sound(level, exit, StandSounds.TUSK_WORMHOLE, 0.15f, 1.5f);
	}

	private static boolean clear(ServerPlayer p, Vec3 a, Vec3 b) {
		return p.level().clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
	}

	// ---------------------------------------------------------------- G: Nail Slash / Heavy Punch

	public static void slash(ServerPlayer p) {
		int a = act(p);
		if (a >= 4 && away(p) || !start(p, StandMove.NAIL_SLASH, SLASH_COST, 0)) {
			return;
		}
		ServerLevel level = level(p);
		Vec3 look = p.getLookAngle();
		Vec3 dir = new Vec3(look.x, 0, look.z).lengthSqr() < 1.0e-4 ? StarPlatinum.forward(p) : new Vec3(look.x, 0, look.z).normalize();
		if (a >= 4) {
			// the Heavy Punch: one target, its guard broken first
			LivingEntity t = StarPlatinum.aimed(p, HEAVY_REACH);
			if (t != null) {
				breakGuard(t);
				if (StandCombat.hit(p, t, SLASH_DAMAGE[a], dir.scale(1.1).add(0, 0.3, 0))) {
					StandCombat.stun(t, SLASH_STUN[a]);
					Tusk.hitXp(p, t, SLASH_DAMAGE[a]);
				}
			}
			finish(p, StandMove.NAIL_SLASH, SLASH_COOLDOWN[a], StandState.ANIM_PUNCH_HEAVY);
			Stands.vfx(level, StandFxPayload.BURST, t != null ? t.getBoundingBox().getCenter() : p.position().add(dir.scale(1.8)).add(0, 1.1, 0), dir, 1.1f);
			StarPlatinum.fx(p, StandSounds.ORA_FINISHER, 0.6f, 0.9f);
			return;
		}
		for (LivingEntity e : StarPlatinum.inFront(p, dir, SLASH_REACH, 0.35)) {
			if (!StandCombat.hit(p, e, SLASH_DAMAGE[a], a == 1 ? Vec3.ZERO : dir.scale(0.25))) {
				continue;
			}
			StandCombat.stun(e, SLASH_STUN[a]);
			if (a >= 2 && !StandCombat.isBoss(e) && !TimeStop.frozen(e)) {
				// knocked down: slammed flat where it stands
				e.setDeltaMovement(dir.x * 0.2, -0.7, dir.z * 0.2);
				e.hurtMarked = true;
				level.sendParticles(ParticleTypes.CLOUD, e.getX(), e.getY() + 0.1, e.getZ(), 8, 0.3, 0.05, 0.3, 0.03);
			}
			fx(level, StandFxPayload.NAIL_HIT, e.getBoundingBox().getCenter(), dir, a);
			Tusk.hitXp(p, e, SLASH_DAMAGE[a]);
		}
		finish(p, StandMove.NAIL_SLASH, SLASH_COOLDOWN[a], StandState.ANIM_FLICK);
		hand(p, TuskLook.SHOT_SLASH, 0);
		fx(level, StandFxPayload.NAIL_SLASH, p.getEyePosition().add(dir.scale(0.4)), dir, a);
		sound(p, net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 1.4f);
		sound(p, StandSounds.TUSK_NAIL, 0.6f, 0.8f);
	}

	/** A raised shield is knocked aside for 5 s (like an axe), and another Stand's Guard drops. */
	static void breakGuard(LivingEntity t) {
		if (t instanceof Player pl && pl.isBlocking()) {
			pl.getCooldowns().addCooldown(pl.getUseItem().getItem(), SHIELD_BREAK);
			pl.stopUsingItem();
			pl.level().broadcastEntityEvent(pl, (byte) 30);
		} else if (t.isBlocking()) {
			t.stopUsingItem();
		}
		if (t instanceof ServerPlayer sp && Stands.hasPower(sp)) {
			StarPlatinum.stopGuard(sp);
		}
	}

	// ---------------------------------------------------------------- Z: Wormhole Nails

	private static List<Missed> missed(ServerPlayer p) {
		long now = p.level().getGameTime();
		List<Missed> list = MISSED.getOrDefault(p.getUUID(), List.of());
		List<Missed> out = new ArrayList<>();
		for (Missed m : list) {
			if (m.dim == p.level().dimension() && now - m.when <= MISSED_TICKS && now >= m.when) {
				out.add(m);
			}
		}
		for (TuskNailEntity n : flying(p)) {
			out.add(new Missed(p.level().dimension(), n.position(), now));
		}
		return out.size() > MISSED_MAX ? new ArrayList<>(out.subList(out.size() - MISSED_MAX, out.size())) : out;
	}

	/** Nails that are past whatever he shot at and still flying: Z calls them back as well, he needn't wait for them to stop. */
	private static List<TuskNailEntity> flying(ServerPlayer p) {
		List<TuskNailEntity> out = new ArrayList<>();
		for (TuskNailEntity n : FLYING.getOrDefault(p.getUUID(), List.of())) {
			if (!n.isRemoved() && n.level() == p.level() && n.tickCount >= FLYING_MISS && !n.homes()) {
				out.add(n);
			}
		}
		return out;
	}

	/** Missed nails that Z would call back (tests). */
	public static int missedNails(ServerPlayer p) {
		return missed(p).size();
	}

	/** A nail hit nothing: it lies there for 15 s, and Wormhole Nails can call it back. */
	static void miss(ServerPlayer p, TuskNailEntity nail, Vec3 at) {
		if (nail.style() == TuskNailEntity.RETURN || nail.style() == TuskNailEntity.DECOY) {
			return;
		}
		List<Missed> list = MISSED.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
		list.add(new Missed(p.level().dimension(), at, p.level().getGameTime()));
		while (list.size() > MISSED_MAX) {
			list.remove(0);
		}
	}

	/** A nail flew its whole range and hit nothing. */
	public static void lost(ServerPlayer p, TuskNailEntity nail) {
		miss(p, nail, nail.position());
	}

	/** Z (Act 2+): the nails that missed fly back at what you look at (walls don't hide it), and your holes hunt it. */
	public static void wormholeNails(ServerPlayer p) {
		if (!needs(p, 2)) {
			return;
		}
		int a = act(p);
		LivingEntity t = throughWalls(p, RETURN_RANGE);
		if (t == null) {
			Stands.say(p, "message.projecthero.stand.no_target", ChatFormatting.GRAY);
			return;
		}
		List<Missed> back = missed(p);
		List<SpinHoleEntity> holes = holes(p);
		if (back.isEmpty() && holes.isEmpty() && RETURN_FREE[a] == 0) {
			Stands.say(p, "message.projecthero.tusk.no_missed", ChatFormatting.GRAY);
			return;
		}
		if (!start(p, StandMove.WORMHOLE_NAILS, RETURN_COST, 0)) {
			return;
		}
		MISSED.remove(p.getUUID());
		flying(p).forEach(Entity::discard);
		long now = p.level().getGameTime();
		int n = Math.max(back.size(), Math.min(MISSED_MAX, back.size() + RETURN_FREE[a]));
		for (int i = 0; i < n; i++) {
			queue(p, new Shot(now + 1 + i * 2L, TuskNailEntity.RETURN, RETURN_DAMAGE[a], i, n, t.getId(), i < back.size() ? back.get(i).at : null));
		}
		for (SpinHoleEntity h : holes) {
			h.huntTarget = t.getId();
			h.huntUntil = now + HUNT_TICKS;
		}
		finish(p, StandMove.WORMHOLE_NAILS, RETURN_COOLDOWN[a], StandState.ANIM_FLICK);
		Stands.sound(level(p), p.position().add(0, 1, 0), StandSounds.TUSK_HOLE, 0.3f, 1.3f);
	}

	private static void returnNail(ServerPlayer p, Shot s, LivingEntity t, int a) {
		if (t == null) {
			return;
		}
		Vec3 c = t.getBoundingBox().getCenter();
		if (s.from != null && s.from.distanceToSqr(c) < RETURN_RANGE * RETURN_RANGE && clear(p, s.from, c)) {
			Vec3 to = c.subtract(s.from).normalize();
			Stands.vfx(level(p), StandFxPayload.WORMHOLE, s.from, to, 0.45f);
			fire(p, s.from, to.add(0, 0.12, 0).normalize().scale(1.7), a, TuskNailEntity.RETURN, s.finger, s.damage).home(t, 0.5);
			Stands.sound(level(p), s.from, StandSounds.TUSK_WORMHOLE, 0.15f, 1.6f);
		} else {
			out(p, t, a, s.finger, s.of, s.damage, TuskNailEntity.RETURN);
		}
	}

	/** The nearest target in a narrow cone along the look, walls ignored. */
	static LivingEntity throughWalls(ServerPlayer p, double range) {
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		LivingEntity best = null;
		double bestScore = Double.MAX_VALUE;
		for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(range))) {
			if (!StandCombat.isTarget(p, e)) {
				continue;
			}
			Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
			double d = to.length();
			if (d > range || d < 0.3) {
				continue;
			}
			double dot = to.scale(1 / d).dot(look);
			if (dot < (d < 4 ? 0.85 : 0.95)) {
				continue;
			}
			double score = d * (2.0 - dot);
			if (score < bestScore) {
				bestScore = score;
				best = (LivingEntity) e;
			}
		}
		return best;
	}

	// ---------------------------------------------------------------- the chasing holes

	public static List<SpinHoleEntity> holes(ServerPlayer p) {
		return level(p).getEntitiesOfClass(SpinHoleEntity.class, new AABB(p.position(), p.position()).inflate(64),
				h -> p.getUUID().equals(h.owner) && h.isAlive());
	}

	public static void openHole(ServerPlayer p, Vec3 at) {
		List<SpinHoleEntity> mine = new ArrayList<>(holes(p));
		mine.sort(Comparator.comparingInt(h -> -h.tickCount));
		while (mine.size() >= MAX_HOLES) {
			mine.remove(0).discard();
		}
		SpinHoleEntity h = new SpinHoleEntity(StandEntities.SPIN_HOLE, level(p));
		h.owner = p.getUUID();
		h.moveTo(at.x, at.y, at.z, 0f, 0f);
		h.nextCut = p.level().getGameTime() + 4;
		level(p).addFreshEntity(h);
		Stands.vfx(level(p), StandFxPayload.WORMHOLE, at.add(0, 0.05, 0), new Vec3(0, 1, 0), 0.7f);
		Stands.sound(level(p), at, StandSounds.TUSK_HOLE, 0.3f, 1.0f);
	}

	private static void openHoles(ServerPlayer p, Vec3 at, int count) {
		for (int i = 0; i < count; i++) {
			openHole(p, i == 0 ? at : at.add(StarPlatinum.rightOf(StarPlatinum.forward(p)).scale(0.9)));
		}
	}

	/** One server tick of a hole: crawl after its prey and cut what it reaches. */
	public static void tickHole(ServerPlayer p, SpinHoleEntity h) {
		ServerLevel level = level(p);
		long now = level.getGameTime();
		LivingEntity prey = null;
		boolean hunting = now < h.huntUntil;
		if (hunting && h.huntTarget >= 0 && level.getEntity(h.huntTarget) instanceof LivingEntity le && le.isAlive()) {
			prey = le;
		}
		if (prey == null) {
			double reach = hunting ? HOLE_RANGE * 2 : HOLE_RANGE;
			double best = reach * reach;
			for (Entity e : level.getEntities(h, h.getBoundingBox().inflate(reach))) {
				if (e != p && StandCombat.isTarget(p, e) && HeroTargets.isHostile(p, e)) {
					double d = e.distanceToSqr(h);
					if (d < best) {
						best = d;
						prey = (LivingEntity) e;
					}
				}
			}
		}
		if (prey != null) {
			Vec3 to = prey.position().subtract(h.position());
			double speed = HOLE_SPEED * (hunting ? 2.0 : 1.0);
			Vec3 step = to.lengthSqr() > speed * speed ? to.normalize().scale(speed) : to;
			h.setPos(h.getX() + step.x, h.getY() + step.y, h.getZ() + step.z);
			if (to.horizontalDistanceSqr() < 0.8 * 0.8 && Math.abs(to.y) < 1.2 && now >= h.nextCut) {
				h.nextCut = now + HOLE_CUT_EVERY;
				if (StandCombat.hit(p, prey, HOLE_DAMAGE, Vec3.ZERO)) {
					Tusk.hitXp(p, prey, HOLE_DAMAGE);
				}
			}
		}
		if (h.tickCount % 3 == 0) {
			Stands.particles(level, ParticleTypes.WAX_ON, h.getX(), h.getY() + 0.1, h.getZ(), 2, 0.2, 0.02, 0.2, 0.0);
		}
	}

	// ---------------------------------------------------------------- C: Wormhole Uppercut

	/** C (Act 3+): sink into the ground and come up under the target with an uppercut. Act 4 lands three punches first. */
	public static void uppercut(ServerPlayer p) {
		if (!needs(p, 3) || act(p) >= 4 && away(p) || UPPERS.containsKey(p.getUUID())) {
			return;
		}
		LivingEntity t = StarPlatinum.aimed(p, UPPERCUT_RANGE);
		if (t == null) {
			Stands.say(p, "message.projecthero.stand.no_target", ChatFormatting.GRAY);
			return;
		}
		int a = act(p);
		if (!start(p, StandMove.WORMHOLE_UPPERCUT, UPPERCUT_COST, 0)) {
			return;
		}
		if (p.isPassenger()) {
			p.stopRiding();
		}
		long now = p.level().getGameTime();
		StarPlatinum.stopBarrage(p);
		finish(p, StandMove.WORMHOLE_UPPERCUT, UPPERCUT_COOLDOWN[a], StandState.ANIM_NONE);
		UPPERS.put(p.getUUID(), new Upper(t.getId(), now, 0));
		Tusk.look(p, Tusk.look(p).sunk(now));
		Stands.vfx(level(p), StandFxPayload.WORMHOLE, p.position().add(0, 0.06, 0), new Vec3(0, 1, 0), 1.5f);
		Stands.sound(level(p), p.position(), StandSounds.TUSK_WORMHOLE, 0.35f, 0.9f);
	}

	private static void tickUpper(ServerPlayer p, long now) {
		Upper u = UPPERS.get(p.getUUID());
		if (u == null) {
			return;
		}
		long age = now - u.start;
		LivingEntity t = level(p).getEntity(u.target) instanceof LivingEntity le && le.isAlive() && le.distanceToSqr(p) < 40 * 40 ? le : null;
		boolean four = act(p) >= 4;
		if (age < SINK) {
			p.setDeltaMovement(Vec3.ZERO);
			p.fallDistance = 0f;
			return;
		}
		if (Tusk.look(p).sunkAt() != 0L) {
			// up he comes, right beside it
			Tusk.look(p, Tusk.look(p).sunk(0L));
			if (t != null) {
				Vec3 from = p.position().subtract(t.position());
				from = new Vec3(from.x, 0, from.z);
				from = from.lengthSqr() < 1.0e-4 ? StarPlatinum.forward(p).scale(-1) : from.normalize();
				for (int k = 0; k < 8; k++) {
					Vec3 spot = t.position().add(from.yRot(k * Mth.PI / 4f).scale(t.getBbWidth() * 0.5 + 0.8));
					if (p.level().noCollision(p, p.getBoundingBox().move(spot.subtract(p.position())))) {
						Vec3 to = t.position().subtract(spot);
						float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90f;
						p.teleportTo(level(p), spot.x, spot.y, spot.z, yaw, p.getXRot());
						break;
					}
				}
			}
			Stands.vfx(level(p), StandFxPayload.WORMHOLE, p.position().add(0, 0.06, 0), new Vec3(0, 1, 0), 1.5f);
			Stands.sound(level(p), p.position(), StandSounds.TUSK_WORMHOLE, 0.35f, 1.2f);
		}
		if (t == null) {
			UPPERS.remove(p.getUUID());
			return;
		}
		int punches = four ? UPPERCUT_PUNCHES : 0;
		if (u.punches < punches) {
			if ((age - SINK) % 3 == 0) {
				UPPERS.put(p.getUUID(), new Upper(u.target, u.start, u.punches + 1));
				if (StandCombat.hit(p, t, UPPERCUT_PUNCH, Vec3.ZERO)) {
					StandCombat.stun(t, 10);
					Tusk.hitXp(p, t, UPPERCUT_PUNCH);
				}
				Stands.setAnim(p, u.punches % 2 == 0 ? StandState.ANIM_PUNCH_R : StandState.ANIM_PUNCH_L);
				StarPlatinum.fx(p, StandSounds.PUNCH, 0.45f, 1.1f);
			}
			return;
		}
		if (four && age < SINK + punches * 3L + 2) {
			return;
		}
		UPPERS.remove(p.getUUID());
		float finisher = UPPERCUT_DAMAGE - punches * UPPERCUT_PUNCH;
		if (StandCombat.hit(p, t, finisher, Vec3.ZERO)) {
			Vec3 up = new Vec3(0, 1.0, 0);
			if (!StandCombat.isBoss(t)) {
				if (TimeStop.shouldQueue(p, t)) {
					TimeStop.queue(p, t, 0f, up);
				} else {
					t.setDeltaMovement(up);
					t.hurtMarked = true;
				}
			}
			Tusk.hitXp(p, t, finisher);
		}
		Stands.setAnim(p, StandState.ANIM_UPPERCUT);
		Stands.vfx(level(p), StandFxPayload.RISE, t.position(), new Vec3(0, 1, 0), 1.2f);
		fx(level(p), StandFxPayload.NAIL_HIT, t.getBoundingBox().getCenter(), new Vec3(0, 1, 0), act(p) + 0.5f);
		StarPlatinum.fx(p, StandSounds.UPPERCUT, 0.7f, 1.0f);
	}

	/** Under the ground on his way to someone: nothing can hit him. */
	public static boolean sunk(Player p) {
		return Tusk.look(p).sunkAt() != 0L;
	}

	// ---------------------------------------------------------------- Shift+X: Wormhole Travel

	/**
	 * Shift+X (Act 3+): where he looks is where he comes out, fixed on the press. He fires a nail into himself, the hole it opens moves
	 * down his body as he spins into it, slides over floors, walls and ceilings ({@link TuskTravel}) and lets him out. He himself stays where he was,
	 * hidden and untouchable, until the hole arrives: whatever cuts it short (death, logout, another dimension) leaves him there.
	 */
	public static void wormholeTravel(ServerPlayer p) {
		if (!needs(p, 3) || UPPERS.containsKey(p.getUUID())) {
			return;
		}
		int a = act(p);
		TuskTravel.Spot to = TuskTravel.spot(p, TRAVEL_RANGE[a]);
		if (to == null) {
			Stands.say(p, "message.projecthero.tusk.no_room", ChatFormatting.GRAY);
			return;
		}
		if (!start(p, StandMove.WORMHOLE_TRAVEL, TRAVEL_COST, 1)) {
			return;
		}
		if (p.isPassenger()) {
			p.stopRiding();
		}
		StarPlatinum.stopBarrage(p);
		Tusk.stopGlide(p);
		finish(p, StandMove.WORMHOLE_TRAVEL, TRAVEL_COOLDOWN[a], StandState.ANIM_NONE);
		Vec3 feet = p.position();
		if (TuskBody.lies(p)) {
			Vec3 back = TuskBody.world(p, new Vec3(0, 0.05, -0.75));
			if (clear(p, feet.add(0, 0.05, 0), back)) {
				feet = back;
			}
		}
		long now = p.level().getGameTime();
		hand(p, TuskLook.SHOT_SELF, 1);
		Tusk.look(p, Tusk.look(p).travel(now, TuskTravel.path(p.level(), feet, to.hole(), to.side()).ticks(), feet, to.hole(), to.side(), to.out()));
	}

	private static void tickTravel(ServerPlayer p, long now) {
		TuskLook l = Tusk.look(p);
		if (l.travelAt() == 0L) {
			return;
		}
		long age = now - l.travelAt();
		int there = TuskTravel.IN + l.travel();
		p.fallDistance = 0f;
		if (age < 0 || age > there + 200) {
			Tusk.look(p, l.noTravel()); // a clock from another world
			return;
		}
		if (age == TuskTravel.SHOT) {
			sound(p, StandSounds.TUSK_NAIL, 0.5f, 1.1f);
			Stands.sound(level(p), p.position(), StandSounds.TUSK_WORMHOLE, 0.35f, 1.0f);
		}
		if (age < there) {
			p.setDeltaMovement(Vec3.ZERO);
			return;
		}
		if (age < there + TuskTravel.OUT) {
			p.setDeltaMovement(Vec3.ZERO);
		}
		if (p.position().distanceToSqr(l.exit()) > 1.0) {
			// (something may have been built there meanwhile: then beside it, or back where he went in)
			Vec3 to = TuskTravel.exit(p, l.to(), l.side());
			if (to == null) {
				Tusk.look(p, l.noTravel());
				Stands.say(p, "message.projecthero.tusk.no_room", ChatFormatting.GRAY);
				return;
			}
			if (!to.equals(l.exit())) {
				Tusk.look(p, l.travel(l.travelAt(), l.travel(), l.from(), l.to(), l.side(), to));
			}
			p.teleportTo(level(p), to.x, to.y, to.z, p.getYRot(), p.getXRot());
			if (l.side() != net.minecraft.core.Direction.UP) {
				DROPPING.add(p.getUUID());
			}
			Stands.sound(level(p), to, StandSounds.TUSK_WORMHOLE, 0.3f, 1.3f);
		}
		if (age >= there + TuskTravel.OUT) {
			Tusk.look(p, Tusk.look(p).noTravel());
		}
	}

	/** Off the wall or the ceiling he came out of: he just lands. */
	private static void tickDrop(ServerPlayer p) {
		if (DROPPING.contains(p.getUUID())) {
			p.fallDistance = 0f;
			// (the client's word on "on the ground" may still be from where he went in)
			boolean down = p.onGround() && !p.level().noCollision(p, p.getBoundingBox().move(0, -0.2, 0));
			if (down || p.isInWater() || p.isPassenger() || p.onClimbable() || p.isFallFlying() || p.getAbilities().flying) {
				DROPPING.remove(p.getUUID());
			}
		}
	}

	// ---------------------------------------------------------------- Golden Spin: the beatdown

	/** The Golden Spin nail landed: Tusk Act 4 flies to {@code t} and beats it down for 6 s. */
	public static void startBeatdown(ServerPlayer p, LivingEntity t) {
		BEATS.put(p.getUUID(), new Beat(t.getUUID(), p.level().dimension(), p.level().getGameTime(), t.position()));
		Tusk.look(p, Tusk.look(p).beat(t.getId()));
		StarPlatinum.stopBarrage(p);
		StarPlatinum.fx(p, StandSounds.ORA_BARRAGE, 0.6f, 1.0f);
	}

	/** Is this creature caught in the Golden Spin's beatdown? (tests) */
	public static boolean beaten(LivingEntity e) {
		return BEATS.values().stream().anyMatch(b -> b.target.equals(e.getUUID()));
	}

	/** One blow of the spin: through armour (it is not a blow), the boss cap kept. */
	private static void spinHit(ServerPlayer p, LivingEntity t, float damage) {
		float dmg = StandCombat.isBoss(t) ? Math.min(damage, t.getMaxHealth() * StandConfig.BOSS_MAX_FRACTION_PER_HIT) : damage;
		t.invulnerableTime = 0;
		Stands.markCombat(p);
		Vec3 moving = t.getDeltaMovement();
		if (t.hurt(level(p).damageSources().indirectMagic(p, p), dmg)) {
			t.setDeltaMovement(moving); // the blows hold their target, they don't walk it away (a boss is not pinned)
			Tusk.hitXp(p, t, dmg);
		}
	}

	private static void tickBeat(ServerPlayer p, long now) {
		Beat b = BEATS.get(p.getUUID());
		if (b == null) {
			return;
		}
		ServerLevel level = level(p);
		Entity e = b.dim == level.dimension() ? level.getEntity(b.target) : null;
		long age = now - b.start;
		if (!(e instanceof LivingEntity t) || !t.isAlive() || !StandCombat.isTarget(p, t) || t.distanceToSqr(p) > SPIN_LEASH * SPIN_LEASH || age < 0) {
			endBeat(p);
			return;
		}
		boolean boss = StandCombat.isBoss(t);
		if (!boss && !TimeStop.frozen(t)) {
			t.setPos(b.at.x, b.at.y, b.at.z);
			t.setDeltaMovement(Vec3.ZERO);
			t.fallDistance = 0f;
			t.hurtMarked = true;
			StandCombat.stun(t, 8);
		}
		Vec3 c = t.getBoundingBox().getCenter();
		if (age >= SPIN_TICKS) {
			spinHit(p, t, SPIN_FINISH);
			if (!boss) {
				Vec3 v = StandCombat.away(p.position(), t, 1.5, 0.6);
				t.setDeltaMovement(v);
				t.hurtMarked = true;
			}
			Stands.vfx(level, StandFxPayload.BURST, c, c.subtract(p.position()), 1.8f);
			fx(level, StandFxPayload.SPIRAL, c, c.subtract(p.getEyePosition()), 4f);
			StarPlatinum.fx(p, StandSounds.ORA_FINISHER, 0.8f, 0.9f);
			endBeat(p);
			return;
		}
		if (age > 4 && age % SPIN_EVERY == 0) {
			spinHit(p, t, SPIN_HIT);
			var rnd = p.getRandom();
			Stands.vfx(level, StandFxPayload.IMPACT, c.add((rnd.nextDouble() - 0.5) * 0.7, (rnd.nextDouble() - 0.5) * 0.8, (rnd.nextDouble() - 0.5) * 0.7),
					c.subtract(p.position()), 0.6f);
			Stands.sound(level, c, StandSounds.PUNCH, 0.3f, 0.9f + rnd.nextFloat() * 0.4f);
		}
		if (age % 20 == 10) {
			fx(level, StandFxPayload.SPIRAL, c, c.subtract(p.getEyePosition()), 2f);
		}
	}

	private static void endBeat(ServerPlayer p) {
		BEATS.remove(p.getUUID());
		Tusk.look(p, Tusk.look(p).beat(-1));
		StarPlatinum.stopBarrageSound(p);
	}

	// ---------------------------------------------------------------- nails landing

	/** A nail hit a creature (from {@link TuskNailEntity}). */
	public static void nailHit(ServerPlayer p, TuskNailEntity nail, LivingEntity target) {
		if (nail.style() == TuskNailEntity.DECOY) {
			return;
		}
		Vec3 v = nail.getDeltaMovement();
		Vec3 dir = v.lengthSqr() < 1.0e-4 ? Vec3.ZERO : v.normalize();
		boolean focus = nail.style() == TuskNailEntity.FOCUS;
		if (nail.style() != TuskNailEntity.PLAIN && StandCombat.isTarget(p, target)) {
			target.invulnerableTime = 0; // the nails of one volley come closer together than a player's hurt time: every one counts
		}
		fx(level(p), StandFxPayload.NAIL_HIT, nail.position().lerp(target.getBoundingBox().getCenter(), 0.4), dir.scale(-1),
				nail.act() + (focus || nail.style() == TuskNailEntity.SPIN ? 0.5f : 0f));
		if (!(focus ? StandCombat.hit(p, target, nail.damage, dir.scale(0.3), p.damageSources().source(PIERCING, nail, p))
				: StandCombat.hit(p, target, nail.damage, dir.scale(0.12)))) {
			return;
		}
		if (focus) {
			openHoles(p, target.position(), FOCUS_HOLES[nail.act()]);
		} else if (nail.style() == TuskNailEntity.SPIN && target.isAlive()) {
			startBeatdown(p, target);
		}
		Tusk.hitXp(p, target, nail.damage);
	}

	/** A nail hit a block: it lies there for Wormhole Nails; a Golden Rectangle nail opens its holes. */
	public static void nailHitBlock(ServerPlayer p, TuskNailEntity nail, BlockHitResult hit) {
		if (nail.style() == TuskNailEntity.DECOY) {
			return;
		}
		Vec3 n = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
		Vec3 at = hit.getLocation().add(n.scale(0.05));
		fx(level(p), StandFxPayload.NAIL_HIT, at, n, nail.act());
		miss(p, nail, hit.getLocation().add(n.scale(0.25)));
		if (nail.style() == TuskNailEntity.FOCUS) {
			openHoles(p, at, FOCUS_HOLES[nail.act()]);
		}
	}

	// ---------------------------------------------------------------- tick

	static void tick(ServerPlayer p, long now) {
		tickShots(p, now);
		tickSlash(p, now);
		tickTravel(p, now);
		tickDrop(p);
		tickUpper(p, now);
		tickBeat(p, now);
		List<Missed> m = MISSED.get(p.getUUID());
		if (m != null) {
			for (Iterator<Missed> it = m.iterator(); it.hasNext();) {
				if (now - it.next().when > MISSED_TICKS) {
					it.remove();
				}
			}
			if (m.isEmpty()) {
				MISSED.remove(p.getUUID());
			}
		}
	}
}
