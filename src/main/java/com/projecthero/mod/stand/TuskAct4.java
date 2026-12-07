package com.projecthero.mod.stand;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.stand.data.StandState;
import com.projecthero.mod.stand.data.TuskLook;
import com.projecthero.mod.stand.data.TuskSpin;
import com.projecthero.mod.stand.entity.TuskNailEntity;
import com.projecthero.mod.stand.network.StandFxPayload;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 (user: "tusk act 4 needs a better moveset"): Tusk Act 4's own moves, all built round <b>Spin</b> ({@link TuskSpin}). His fists, the
 * ORA Barrage and the plain nail wind it up on whoever they hit, to 10; at 10 the victim spins helplessly for 2 s (a boss is slowed) and the
 * count stays, for the Infinite Punch to use up.
 *
 * <p>A move is paid for on the press, and its blow lands when his fist does ({@link TuskClips}' timings). One move at a time ({@link Doing});
 * Leap, Glide, the horse and the tea stay free.
 */
public final class TuskAct4 {
	public static final float INFINITE_DAMAGE = 22f, INFINITE_PER_SPIN = 2f, INFINITE_COST = 8f;
	public static final int INFINITE_COOLDOWN = 100;
	public static final double INFINITE_REACH = 4.0;

	public static final float RIPPER_DAMAGE = 20f, RIPPER_COST = 14f;
	public static final int RIPPER_COOLDOWN = 160;
	public static final double RIPPER_RANGE = 30.0;
	/** Blocks a tick. */
	public static final int RIPPER_PACE = 2;

	public static final float STORM_DAMAGE = 6f, STORM_COST = 12f;
	public static final int STORM_COOLDOWN = 160;
	public static final double STORM_AIM = 48.0;

	public static final float HOLES_DAMAGE = 5f, HOLES_COST = 16f;
	public static final int HOLES_COOLDOWN = 180;
	public static final double HOLES_RANGE = 40.0, HOLES_LEASH = 60.0;

	public static final float TEAR_DAMAGE = 16f, TEAR_COST = 14f;
	public static final int TEAR_COOLDOWN = 200;
	public static final double TEAR_RANGE = 30.0, TEAR_LEASH = 40.0;

	public static final float COUNTER_COST = 12f;
	public static final int COUNTER_COOLDOWN = 240;

	/** The move his fists are in the middle of: which (its animation id), since when, until when nothing else starts, at whom, how far along. */
	private static final class Doing {
		int anim, target = -1, blows;
		long start, free;
		boolean primed;
	}

	/** The nails circling him. */
	private static final class Storm {
		long start;
		int nails, fired;
	}

	/** A Golden Ripper on its way. */
	private static final class Rip {
		Vec3 at, dir;
		double gone;
		final Set<UUID> cut = new HashSet<>();
	}

	private static final Map<UUID, Doing> DOING = new ConcurrentHashMap<>();
	private static final Map<UUID, Storm> STORMS = new ConcurrentHashMap<>();
	private static final Map<UUID, Rip> RIPS = new ConcurrentHashMap<>();

	private TuskAct4() {
	}

	static void clearSessionState() {
		DOING.clear();
		STORMS.clear();
		RIPS.clear();
	}

	static void forget(UUID id) {
		DOING.remove(id);
		STORMS.remove(id);
		RIPS.remove(id);
	}

	// ---------------------------------------------------------------- Spin

	/** The Spin on {@code e}, never null. Client-safe. */
	public static TuskSpin spin(LivingEntity e) {
		TuskSpin s = e.getAttachedOrElse(ModAttachments.TUSK_SPIN, TuskSpin.NONE);
		return s == null ? TuskSpin.NONE : s;
	}

	/** One more turn of Spin on {@code t}; at ten it spins helplessly (unless it just did), and stays wound up. */
	public static void wind(ServerPlayer p, LivingEntity t) {
		if (!t.isAlive()) {
			return;
		}
		long now = p.level().getGameTime();
		TuskSpin s = spin(t);
		int n = Math.min(TuskSpin.MAX, s.at(now) + 1);
		t.setAttached(ModAttachments.TUSK_SPIN, new TuskSpin(n, now, s.spunAt(), s.whirl()));
		if (n >= TuskSpin.MAX) {
			whirl(p, t);
		}
	}

	/** Sends {@code t} spinning for 2 s (a boss is slowed instead). Not again until some time after the last one, and not in stopped time. */
	private static void whirl(ServerPlayer p, LivingEntity t) {
		long now = p.level().getGameTime();
		TuskSpin s = spin(t);
		if (!t.isAlive() || !s.canSpin(now, t instanceof Player) || TimeStop.frozen(t)) {
			return;
		}
		t.setAttached(ModAttachments.TUSK_SPIN, new TuskSpin(s.count(), s.hitAt(), now, !StandCombat.isBoss(t)));
		StandCombat.stun(t, TuskSpin.SPUN_TICKS);
		Stands.vfx(level(p), StandFxPayload.WHIRL, t.position(), new Vec3(0, 1, 0), Math.max(1f, t.getBbHeight() * 0.55f));
		sound(p, t.position(), StandSounds.TUSK_GOLDEN, 0.9f, 0.65f);
		t.level().playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.BREEZE_WHIRL, SoundSource.PLAYERS, 0.7f, 1.2f);
	}

	// ---------------------------------------------------------------- shared

	private static ServerLevel level(ServerPlayer p) {
		return (ServerLevel) p.level();
	}

	private static void sound(ServerPlayer p, Vec3 at, SoundEvent e, float volume, float pitch) {
		Stands.sound(level(p), at, e, volume, pitch);
	}

	private static Vec3 flat(ServerPlayer p) {
		Vec3 l = p.getLookAngle(), f = new Vec3(l.x, 0, l.z);
		return f.lengthSqr() < 1.0e-4 ? StarPlatinum.forward(p) : f.normalize();
	}

	/** His fists are in the middle of a move. */
	public static boolean busy(ServerPlayer p) {
		Doing d = DOING.get(p.getUUID());
		return d != null && p.level().getGameTime() < d.free;
	}

	private static boolean can(ServerPlayer p) {
		return TuskMoves.needs(p, 4) && !busy(p) && !TuskMoves.away(p);
	}

	/** Pays for a move and starts its clip; null (with a message) if it can't start. */
	private static Doing begin(ServerPlayer p, String move, float cost, int nails, int cooldown, int anim, int lock) {
		if (!TuskMoves.start(p, move, cost, nails)) {
			return null;
		}
		StarPlatinum.forget(p.getUUID()); // out of a barrage: whoever it held stays put for what comes next
		StarPlatinum.stopBarrage(p);
		TuskMoves.finish(p, move, cooldown, anim);
		Doing d = new Doing();
		d.anim = anim;
		d.start = p.level().getGameTime();
		d.free = d.start + lock;
		DOING.put(p.getUUID(), d);
		return d;
	}

	private static LivingEntity target(ServerPlayer p, double range) {
		LivingEntity t = StarPlatinum.aimed(p, range);
		if (t == null) {
			Stands.say(p, "message.projecthero.stand.no_target", ChatFormatting.GRAY);
		}
		return t;
	}

	private static LivingEntity still(ServerPlayer p, int id, double leash) {
		return id >= 0 && level(p).getEntity(id) instanceof LivingEntity t && StandCombat.isTarget(p, t) && t.distanceToSqr(p) < leash * leash ? t : null;
	}

	// ---------------------------------------------------------------- the presses

	/** G: one punch with everything in it, and all the Spin on the target. */
	public static void infinitePunch(ServerPlayer p) {
		if (can(p) && begin(p, StandMove.INFINITE_PUNCH, INFINITE_COST, 0, INFINITE_COOLDOWN, StandState.ANIM_TUSK_INFINITE, 16) != null) {
			sound(p, p.position(), StandSounds.TUSK_GOLDEN, 0.8f, 0.8f);
		}
	}

	/** Shift+G: his fist into the ground, and a golden spiral tears forward out of it. */
	public static void goldenRipper(ServerPlayer p) {
		if (!can(p)) {
			return;
		}
		if (TuskMoves.floor(p, p.position().add(0, 0.6, 0), 3.2) == null) {
			Stands.say(p, "message.projecthero.tusk.no_ground", ChatFormatting.GRAY);
			return;
		}
		if (begin(p, StandMove.GOLDEN_RIPPER, RIPPER_COST, 0, RIPPER_COOLDOWN, StandState.ANIM_TUSK_RIPPER, 20) != null) {
			sound(p, p.position(), StandSounds.TUSK_GOLDEN, 0.7f, 0.6f);
		}
	}

	/** Shift+R: every nail he has circles him, then they go one by one, each where he aims as it leaves. Tusk's fists are free again by then. */
	public static void nailStorm(ServerPlayer p) {
		if (!TuskMoves.needs(p, 4) || busy(p) || STORMS.containsKey(p.getUUID())) {
			return;
		}
		long now = p.level().getGameTime();
		int n = Tusk.freeNails(Stands.state(p), now) ? Tusk.NAILS : Stands.state(p).nails;
		if (begin(p, StandMove.NAIL_STORM, STORM_COST, Math.max(1, n), STORM_COOLDOWN, StandState.ANIM_TUSK_STORM, TuskClips.STORM_UP) == null) {
			return;
		}
		Storm st = new Storm();
		st.start = now;
		st.nails = n;
		STORMS.put(p.getUUID(), st);
		Tusk.look(p, Tusk.look(p).hand(TuskLook.SHOT_STORM, now, n));
		sound(p, p.position(), StandSounds.TUSK_GOLDEN, 0.5f, 1.4f);
	}

	/** Z: his fists come out of holes all round someone far away. */
	public static void wormholeBarrage(ServerPlayer p) {
		LivingEntity t = can(p) ? target(p, HOLES_RANGE) : null;
		Doing d = t == null ? null : begin(p, StandMove.WORMHOLE_BARRAGE, HOLES_COST, 0, HOLES_COOLDOWN, StandState.ANIM_TUSK_HOLES,
				TuskClips.HOLES_FIRST + TuskClips.HOLES * TuskClips.HOLES_GAP + 2);
		if (d != null) {
			d.target = t.getId();
			sound(p, p.position(), StandSounds.TUSK_WORMHOLE, 0.4f, 0.9f);
		}
	}

	/** C: rips a hole in space, reaches through it and drags someone over. */
	public static void dimensionTear(ServerPlayer p) {
		LivingEntity t = can(p) ? target(p, TEAR_RANGE) : null;
		Doing d = t == null ? null : begin(p, StandMove.DIMENSION_TEAR, TEAR_COST, 0, TEAR_COOLDOWN, StandState.ANIM_TUSK_TEAR, TuskClips.TEAR_GRAB + 6);
		if (d != null) {
			d.target = t.getId();
		}
	}

	/** Shift+C: for a second, whoever hits him is sent spinning instead. */
	public static void spinCounter(ServerPlayer p) {
		if (can(p) && begin(p, StandMove.SPIN_COUNTER, COUNTER_COST, 0, COUNTER_COOLDOWN, StandState.ANIM_TUSK_COUNTER, TuskClips.COUNTER_TICKS) != null) {
			sound(p, p.position(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 0.8f, 0.7f);
			sound(p, p.position(), StandSounds.TUSK_GOLDEN, 0.4f, 1.6f);
		}
	}

	/** Damage on its way to him: does the Spin Counter eat it? Only blows with someone behind them, and nothing that goes past a shield. */
	static boolean counters(ServerPlayer p, DamageSource source) {
		Doing d = DOING.get(p.getUUID());
		if (d == null || d.anim != StandState.ANIM_TUSK_COUNTER || !busy(p) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
				|| source.is(DamageTypeTags.BYPASSES_SHIELD) || !(source.getEntity() instanceof LivingEntity who) || who == p) {
			return false;
		}
		if (StandCombat.isTarget(p, who)) {
			whirl(p, who);
		}
		if (!d.primed) {
			d.primed = true;
			Stands.setAnim(p, StandState.ANIM_TUSK_COUNTER_HIT);
			Vec3 to = who.position().subtract(p.position());
			Vec3 dir = to.horizontalDistanceSqr() < 1.0e-4 ? flat(p) : new Vec3(to.x, 0, to.z).normalize();
			Stands.vfx(level(p), StandFxPayload.GOLDEN_HIT, p.position().add(0, 1.1, 0).add(dir.scale(1.2)), dir, 0.9f);
			p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.9f, 0.7f);
			sound(p, p.position(), StandSounds.PUNCH, 0.7f, 0.8f);
		}
		return true;
	}

	// ---------------------------------------------------------------- the blows

	static void tick(ServerPlayer p, long now) {
		Doing d = DOING.get(p.getUUID());
		if (d != null) {
			long age = now - d.start;
			if (age < 0 || age > 100) {
				DOING.remove(p.getUUID()); // a clock from another world
			} else {
				switch (d.anim) {
					case StandState.ANIM_TUSK_INFINITE -> {
						if (age >= TuskClips.INFINITE_HIT && d.blows++ == 0) {
							infiniteHit(p);
						}
					}
					case StandState.ANIM_TUSK_RIPPER -> {
						if (age >= TuskClips.RIPPER_HIT && d.blows++ == 0) {
							ripperHit(p);
						}
					}
					case StandState.ANIM_TUSK_HOLES -> tickHoles(p, d, age);
					case StandState.ANIM_TUSK_TEAR -> tickTear(p, d, age);
					default -> {
					}
				}
				if (now >= d.free) {
					DOING.remove(p.getUUID(), d);
				}
			}
		}
		tickStorm(p, now);
		tickRip(p);
	}

	private static void infiniteHit(ServerPlayer p) {
		Vec3 dir = flat(p), at = p.getEyePosition().add(p.getLookAngle().scale(2.6)).subtract(0, 0.3, 0);
		LivingEntity t = StarPlatinum.aimed(p, INFINITE_REACH);
		float wound = 0f;
		if (t != null) {
			at = t.getBoundingBox().getCenter();
			TuskSpin s = spin(t);
			int n = s.at(p.level().getGameTime());
			float damage = INFINITE_DAMAGE + n * INFINITE_PER_SPIN;
			TuskMoves.breakGuard(t);
			if (StandCombat.hit(p, t, damage, dir.scale(1.1 + 0.09 * n).add(0, 0.3 + 0.025 * n, 0))) {
				wound = n / (float) TuskSpin.MAX;
				t.setAttached(ModAttachments.TUSK_SPIN, new TuskSpin(0, 0L, s.spunAt(), s.whirl()));
				StandCombat.stun(t, 20);
				Tusk.hitXp(p, t, damage);
			}
		}
		Stands.vfx(level(p), StandFxPayload.GOLDEN_HIT, at, dir, 1.1f + 0.9f * wound);
		StarPlatinum.fx(p, StandSounds.ORA_FINISHER, 0.7f, 0.9f);
		sound(p, at, wound >= 0.5f ? SoundEvents.MACE_SMASH_GROUND_HEAVY : SoundEvents.MACE_SMASH_AIR, 0.8f, 0.8f);
	}

	private static void ripperHit(ServerPlayer p) {
		Vec3 dir = flat(p), at = TuskMoves.floor(p, p.position().add(dir.scale(1.3)).add(0, 0.6, 0), 3.2);
		if (at == null) {
			at = TuskMoves.floor(p, p.position().add(0, 0.6, 0), 4.0);
		}
		Rip r = new Rip();
		r.at = at == null ? p.position() : at;
		r.dir = dir;
		RIPS.put(p.getUUID(), r);
		Stands.vfx(level(p), StandFxPayload.GOLDEN_HIT, r.at.add(0, 0.1, 0), new Vec3(0, 1, 0), 1.3f);
		sound(p, r.at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 0.9f, 0.75f);
		sound(p, r.at, StandSounds.TUSK_INFINITE, 0.6f, 1.3f);
	}

	/** The Ripper runs on: over the ground where there is ground, and straight on through whatever stands in its way. */
	private static void tickRip(ServerPlayer p) {
		Rip r = RIPS.get(p.getUUID());
		if (r == null) {
			return;
		}
		ServerLevel level = level(p);
		for (int i = 0; i < RIPPER_PACE; i++) {
			Vec3 was = r.at, next = r.at;
			for (int k = 0; k < 4; k++) {
				Vec3 on = next.add(r.dir.scale(0.25)), down = TuskMoves.floor(p, on.add(0, 1.2, 0), 4.2);
				next = down == null ? on : down;
			}
			if (r.gone >= RIPPER_RANGE || !level.isPositionEntityTicking(BlockPos.containing(next))) {
				RIPS.remove(p.getUUID());
				return;
			}
			r.at = next;
			r.gone += 1.0;
			Stands.vfx(level, StandFxPayload.RIPPER, was, next.subtract(was), (float) r.gone + i * 0.5f);
			var block = level.getBlockState(BlockPos.containing(next.x, next.y - 0.05, next.z));
			if (!block.isAir()) {
				Stands.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, block), next.x, next.y + 0.2, next.z, 6, 0.3, 0.2, 0.3, 0.15);
			}
			for (Entity e : level.getEntities(p, new AABB(was, next).inflate(0.8, 0.2, 0.8).expandTowards(0, 2.3, 0))) {
				if (e == p.getVehicle() || !StandCombat.isTarget(p, e) || !r.cut.add(e.getUUID())) {
					continue;
				}
				LivingEntity t = (LivingEntity) e;
				t.invulnerableTime = 0;
				if (StandCombat.hit(p, t, RIPPER_DAMAGE, r.dir.scale(0.2).add(0, 0.42, 0), p.damageSources().source(TuskMoves.PIERCING, p, p))) {
					Tusk.hitXp(p, t, RIPPER_DAMAGE);
				}
			}
		}
		if ((int) r.gone % 6 == 0) {
			sound(p, r.at, StandSounds.TUSK_GOLDEN, 0.5f, 0.8f + p.getRandom().nextFloat() * 0.3f);
		}
	}

	/** Where nail {@code i} of {@code n} circles him, from his feet, {@code age} ticks into the Storm. The client draws it there. */
	public static Vec3 stormSpot(int i, int n, float age) {
		float in = Mth.clamp((age - i * 0.5f) / 6f, 0f, 1f), a = i * Mth.TWO_PI / Math.max(1, n) + age * 0.26f;
		double r = 0.35 + 0.95 * in * (2f - in);
		return new Vec3(Math.cos(a) * r, 1.12 + 0.22 * Math.sin(a * 2 + age * 0.1), Math.sin(a) * r);
	}

	private static void tickStorm(ServerPlayer p, long now) {
		Storm s = STORMS.get(p.getUUID());
		if (s == null) {
			return;
		}
		long age = now - s.start;
		if (age < 0 || age > 120 || s.fired >= s.nails) {
			STORMS.remove(p.getUUID());
			return;
		}
		if (age < TuskClips.STORM_UP) {
			if (age % 3 == 1) {
				p.level().playSound(null, p.getX(), p.getY() + 1, p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.5f, 1.0f + age * 0.05f);
			}
			return;
		}
		if (age < TuskClips.STORM_UP + (long) s.fired * TuskClips.STORM_GAP) {
			return;
		}
		int i = s.fired++;
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle(), from = p.position().add(stormSpot(i, s.nails, age));
		if (!TuskMoves.clear(p, eye, from)) {
			from = eye; // its place in the ring is in a wall
		}
		LivingEntity t = StarPlatinum.aimed(p, STORM_AIM);
		Vec3 to = t != null ? t.getBoundingBox().getCenter()
				: p.level().clip(new ClipContext(eye, eye.add(look.scale(STORM_AIM)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
		Vec3 dir = to.distanceToSqr(from) < 1.0 ? look : to.subtract(from).normalize();
		TuskMoves.fire(p, from, dir.scale(TuskMoves.NAIL_SPEED), 4, TuskNailEntity.STORM, i, STORM_DAMAGE);
		p.level().playSound(null, p.getX(), p.getY() + 1, p.getZ(), StandSounds.TUSK_NAIL, SoundSource.PLAYERS, 0.6f, 1.1f + i * 0.04f);
	}

	private static void tickHoles(ServerPlayer p, Doing d, long age) {
		long lands = TuskClips.HOLES_FIRST + (long) d.blows * TuskClips.HOLES_GAP;
		if (d.blows >= TuskClips.HOLES || age < lands - 3) {
			return;
		}
		LivingEntity t = still(p, d.target, HOLES_LEASH);
		if (t == null) {
			d.blows = TuskClips.HOLES;
			return;
		}
		Vec3 c = t.getBoundingBox().getCenter();
		boolean last = d.blows == TuskClips.HOLES - 1;
		if (!d.primed) {
			// three ticks ahead of each blow its hole opens, so his fist is out of it as the blow lands; the last one comes up from below
			d.primed = true;
			Vec3 back = p.getEyePosition().subtract(c);
			double base = Math.atan2(back.x, back.z), a = base + 0.5 + d.blows * Math.PI * 2 * 0.4;
			Vec3 out = (last ? new Vec3(Math.sin(base + 0.6) * 0.6, -0.5, Math.cos(base + 0.6) * 0.6) : new Vec3(Math.sin(a), d.blows % 3 * 0.45 - 0.1, Math.cos(a))).normalize();
			Vec3 from = c.add(out.scale(t.getBbWidth() * 0.5 + 1.2));
			Stands.vfx(level(p), StandFxPayload.FIST_HOLE, from, out.scale(-1), d.blows % 2);
			sound(p, from, StandSounds.TUSK_WORMHOLE, 0.2f, 1.5f);
		}
		if (age < lands) {
			return;
		}
		d.primed = false;
		d.blows++;
		t.invulnerableTime = 0;
		Vec3 moving = t.getDeltaMovement();
		if (StandCombat.hit(p, t, HOLES_DAMAGE, last ? StandCombat.away(p.position(), t, 0.5, 0.55) : Vec3.ZERO)) {
			if (!last && !TimeStop.frozen(t)) { // the fists hold it between them
				t.setDeltaMovement(StandCombat.isBoss(t) ? moving : new Vec3(0, Math.min(0, moving.y), 0));
				t.hurtMarked = true;
			}
			StandCombat.stun(t, 8);
			Tusk.hitXp(p, t, HOLES_DAMAGE);
		}
		sound(p, c, last ? StandSounds.ORA_FINISHER : StandSounds.PUNCH, 0.6f, 0.85f + d.blows * 0.04f);
	}

	private static void tickTear(ServerPlayer p, Doing d, long age) {
		Vec3 f = flat(p);
		if (age >= 8 && d.blows == 0) { // space gives way under his fingers, here and over there
			d.blows = 1;
			Vec3 near = p.position().add(f.scale(2.5)).add(StarPlatinum.rightOf(f).scale(0.8)).add(0, 1.2, 0);
			Stands.vfx(level(p), StandFxPayload.TEAR, near, f, 1f);
			sound(p, near, SoundEvents.SHEEP_SHEAR, 1.0f, 0.5f);
			sound(p, near, StandSounds.TUSK_WORMHOLE, 0.5f, 0.7f);
			LivingEntity t = still(p, d.target, TEAR_LEASH);
			if (t != null) {
				Vec3 c = t.getBoundingBox().getCenter(), to = new Vec3(c.x - p.getX(), 0, c.z - p.getZ());
				to = to.lengthSqr() < 1.0e-4 ? f : to.normalize();
				Vec3 far = c.subtract(to.scale(t.getBbWidth() * 0.5 + 1.1));
				Stands.vfx(level(p), StandFxPayload.TEAR, far, to, 1.5f);
				sound(p, far, StandSounds.TUSK_WORMHOLE, 0.5f, 0.8f);
			}
		}
		if (age < TuskClips.TEAR_GRAB || d.blows != 1) {
			return;
		}
		d.blows = 2;
		LivingEntity t = still(p, d.target, TEAR_LEASH);
		if (t == null) {
			return;
		}
		Vec3 was = t.getBoundingBox().getCenter();
		if (!StandCombat.hit(p, t, TEAR_DAMAGE, Vec3.ZERO)) {
			return;
		}
		Tusk.hitXp(p, t, TEAR_DAMAGE);
		sound(p, p.position(), StandSounds.PUNCH, 0.7f, 0.7f);
		Vec3 spot = !t.isAlive() || StandCombat.isBoss(t) || TimeStop.frozen(t) ? null : landing(p, t, f);
		if (spot == null) {
			return; // a boss, or nowhere safe to put it: it only gets hurt
		}
		t.stopRiding();
		if (t instanceof ServerPlayer sp) {
			sp.teleportTo(level(p), spot.x, spot.y, spot.z, sp.getYRot(), sp.getXRot());
		} else {
			t.teleportTo(spot.x, spot.y, spot.z);
		}
		t.setDeltaMovement(Vec3.ZERO);
		t.hurtMarked = true;
		t.fallDistance = 0f;
		StandCombat.stun(t, 15);
		Stands.vfx(level(p), StandFxPayload.SPIRAL, was, f, 2f);
		Stands.vfx(level(p), StandFxPayload.GOLDEN_HIT, t.getBoundingBox().getCenter(), f.scale(-1), 0.8f);
	}

	/** A spot in front of him that {@code t} fits in, with solid, harmless ground close below it and nothing in between; null if there is none. */
	private static Vec3 landing(ServerPlayer p, LivingEntity t, Vec3 f) {
		for (float turn : new float[] { 0f, 0.35f, -0.35f, 0.7f, -0.7f }) {
			for (double up : new double[] { 0.0, 0.5, 1.0, -0.5, -1.0 }) {
				Vec3 spot = p.position().add(f.yRot(turn).scale(1.5 + t.getBbWidth() * 0.5)).add(0, up + 0.02, 0);
				AABB box = t.getDimensions(t.getPose()).makeBoundingBox(spot);
				if (!p.level().noCollision(t, box) || !p.isInWater() && p.level().containsAnyLiquid(box) || !TuskMoves.clear(p, p.getEyePosition(), box.getCenter())) {
					continue;
				}
				Vec3 ground = TuskMoves.floor(p, spot.add(0, 0.1, 0), 3.0);
				if (ground == null) {
					continue;
				}
				BlockPos on = BlockPos.containing(ground.add(0, 0.1, 0));
				var feet = p.level().getBlockState(on);
				if (!p.level().getFluidState(on).is(net.minecraft.tags.FluidTags.LAVA) && !feet.is(net.minecraft.tags.BlockTags.FIRE)
						&& !p.level().getBlockState(BlockPos.containing(ground.subtract(0, 0.1, 0))).is(Blocks.MAGMA_BLOCK)) {
					return spot;
				}
			}
		}
		return null;
	}
}
