package com.projecthero.mod.shangchi;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.mixin.FloatingTicksAccessor;
import com.projecthero.mod.shangchi.rings.Ring;
import com.projecthero.mod.shangchi.rings.RingHook;
import com.projecthero.mod.shangchi.rings.RingPaths;
import com.projecthero.mod.shangchi.rings.RingShape;
import com.projecthero.mod.shangchi.rings.Rings;
import com.projecthero.mod.shangchi.rings.RingsState;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi's constructs: what the rings make together, one thing at a time. The Ring Wheel (hold V) only chooses ({@link #choose}); V makes
 * the chosen one ({@link #cast}), V again ends it (the cannon: fires it). Making another one sends the rings
 * straight from the old shape into the new; V puts it away. Stilts and the platform move him on his own client; the bridge and the ladder
 * are solid for everyone ({@link #floors}, {@link #onLadder}).
 */
public final class RingConstructs {
	/** The wheel, clockwise from the top. */
	public static final int STILTS = 0, PLATFORM = 1, CAGE = 2, GIANT = 3, SAW = 4, GAUNTLETS = 5, BRIDGE = 6, LAUNCHER = 7, DRILL = 8, CANNON = 9, HAMMER = 10, SENTRIES = 11,
			STORM = 12, COUNT = 13;
	public static final String[] IDS = { "stilts", "platform", "cage", "giant", "saw", "gauntlets", "bridge", "launcher", "drill", "cannon", "hammer", "sentries", "storm" };

	private static final class Out {
		final Map<Integer, Long> hit = new HashMap<>();
		double fall;
		Entity caged;
		/** The stilts: how high he wants to stand, as his client says. */
		double height = ShangTable.STILT_HEIGHT;
		boolean stomping;
		/** The cannon's ball: where it is and which way it goes, once it is fired; how hard. */
		Vec3 ball, way;
		float power;
		double flown;
	}

	private static final Map<UUID, Out> OUT = new ConcurrentHashMap<>();
	/** Shot through a launcher: no fall damage until then. */
	private static final Map<UUID, Long> LAUNCHED = new ConcurrentHashMap<>();

	private RingConstructs() {
	}

	static void clearSessionState() {
		OUT.clear();
		LAUNCHED.clear();
	}

	static void forget(UUID id) {
		OUT.remove(id);
	}

	static boolean launched(LivingEntity e) {
		Long t = LAUNCHED.get(e.getUUID());
		return t != null && t > e.level().getGameTime();
	}

	// ================================================================ the wheel

	/** Which one a saved name is (an unknown one: the stilts). Client-safe. */
	public static int index(String id) {
		for (int i = 0; i < COUNT; i++) {
			if (IDS[i].equals(id)) {
				return i;
			}
		}
		return STILTS;
	}

	/** Chosen on the wheel: from now on V makes this one. Public for the tests. */
	public static void choose(ServerPlayer p, int what) {
		if (what >= 0 && what < COUNT && ShangChi.hasRings(p) && !ShangChi.state(p).chosen.equals(IDS[what])) {
			ShangChi.edit(p, s -> s.chosen = IDS[what]);
			ShangChi.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 1.2f);
		}
	}

	/** V: the chosen construct, or the end of the one that is out. */
	static boolean cast(ServerPlayer p) {
		RingShape c = Rings.peek(p).construct();
		if (c != null) {
			if (c.kind() == RingShape.CANNON) {
				if (out(p).ball == null) {
					fire(p, c);
				}
			} else if (c.kind() != RingShape.HAMMER) {
				putAway(p);
			}
			return true;
		}
		return pick(p, index(ShangChi.state(p).chosen));
	}

	/** Makes it. Public for the tests. */
	public static boolean pick(ServerPlayer p, int what) {
		if (what < 0 || what >= COUNT || ShangChi.charging(p) || busy(Rings.peek(p)) || ShangChi.cooldown(p, IDS[what]) > 0) {
			return false;
		}
		int need = ShangAbilityManager.needs(ShangAbilityManager.CONSTRUCT);
		if (Rings.ready(p) < need) {
			ShangChi.say(p, "no_rings", need);
			return false;
		}
		boolean ok = switch (what) {
			case STILTS -> stilts(p);
			case PLATFORM -> make(p, RingShape.PLATFORM, ShangTable.PLATFORM_TICKS, 10, p.position(), Vec3.ZERO, -1, 0f);
			case CAGE -> cage(p);
			case GIANT -> giant(p);
			case SAW -> saw(p);
			case GAUNTLETS -> make(p, RingShape.GAUNTLETS, ShangTable.GAUNTLET_TICKS, 10, Vec3.ZERO, Vec3.ZERO, -1, 0f);
			case BRIDGE -> bridge(p);
			case LAUNCHER -> launcher(p);
			case DRILL -> make(p, RingShape.DRILL, ShangTable.DRILL_TICKS, 10, p.position(), p.getLookAngle(), -1, 0f);
			case CANNON -> make(p, RingShape.CANNON, ShangTable.CANNON_TICKS, 10, p.position(), Vec3.ZERO, -1, 0f);
			case HAMMER -> make(p, RingShape.HAMMER, ShangTable.HAMMER_HIT + 10, 10, p.position(), RingPaths.flat(p), -1, 0f);
			case SENTRIES -> make(p, RingShape.SENTRIES, ShangTable.SENTRY_TICKS, 6, Vec3.ZERO, Vec3.ZERO, -1, -100f);
			case STORM -> storm(p);
			default -> false;
		};
		if (ok) {
			switch (what) {
				case DRILL -> ShangChi.cool(p, IDS[what], ShangTable.DRILL_CD);
				case CANNON -> ShangChi.cool(p, IDS[what], ShangTable.CANNON_CD);
				case HAMMER -> ShangChi.cool(p, IDS[what], ShangTable.HAMMER_CD);
				case SENTRIES -> ShangChi.cool(p, IDS[what], ShangTable.SENTRY_CD);
				case STORM -> ShangChi.cool(p, IDS[what], ShangTable.STORM_CD);
				default -> {
				}
			}
			ShangChi.anim(p, what == HAMMER ? ShangAnim.HAMMER : what == DRILL ? ShangAnim.DRILL : ShangAnim.CALL);
			ShangChi.sound(p, SoundEvents.CHAIN_BREAK, 1f, 0.8f + what * 0.05f);
			ShangChi.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.6f, 0.7f);
		}
		return ok;
	}

	/** The rings are in the middle of a move that mustn't lose them. */
	private static boolean busy(RingsState s) {
		for (int k : new int[] { RingShape.DRAGON, RingShape.LEG, RingShape.LODGE, RingShape.BEAMS, RingShape.FAN, RingShape.SPIN, RingShape.WHIP, RingShape.SWING, RingShape.PULL, RingShape.REEL,
				RingShape.SHIELD }) {
			if (s.shape(k) != null) {
				return true;
			}
		}
		return false;
	}

	private static boolean make(ServerPlayer p, int kind, int ticks, int rings, Vec3 a, Vec3 b, int ent, float val) {
		OUT.put(p.getUUID(), new Out());
		long now = ShangChi.now(p);
		List<Integer> r = Rings.gather(p, rings);
		Rings.form(p, new RingShape(kind, now, ticks == 0 ? 0 : now + ticks, a, b, ent, val, r.size()), r, 0);
		return true;
	}

	/** V: whatever is out comes home. */
	static void putAway(ServerPlayer p) {
		RingShape c = Rings.peek(p).construct();
		if (c == null) {
			return;
		}
		if (c.kind() == RingShape.STILTS || c.kind() == RingShape.PLATFORM) {
			ShangChi.anim(p, ShangAnim.LAND);
		}
		OUT.remove(p.getUUID());
		ShangChi.stopAnim(p, ShangAnim.DRILL);
		Rings.end(p, c.kind());
		ShangChi.sound(p, SoundEvents.CHAIN_PLACE, 0.7f, 1.2f);
	}

	private static Out out(ServerPlayer p) {
		return OUT.computeIfAbsent(p.getUUID(), k -> new Out());
	}

	// ================================================================ the tick

	static void tick(ServerPlayer p) {
		RingsState s = Rings.peek(p);
		RingShape c = s.construct();
		if (c == null) {
			OUT.remove(p.getUUID());
			return;
		}
		switch (c.kind()) {
			case RingShape.DRILL -> drillTick(p, c);
			case RingShape.CANNON -> cannonTick(p, c);
			case RingShape.HAMMER -> hammerTick(p, c);
			case RingShape.SENTRIES -> sentryTick(p, c);
			case RingShape.STORM -> stormTick(p, c);
			case RingShape.STILTS, RingShape.PLATFORM -> {
				if (p.isPassenger() || p.isSleeping() || p.isFallFlying()) {
					putAway(p);
				} else if (c.kind() == RingShape.STILTS) {
					stiltsTick(p, c);
				}
			}
			case RingShape.CAGE -> cageTick(p, c);
			case RingShape.GIANT -> giantTick(p, c);
			case RingShape.SAW -> sawTick(p, c);
			case RingShape.BRIDGE, RingShape.LADDER -> floats(p, s);
			case RingShape.LAUNCHER -> launcherTick(p, c, s);
			default -> {
			}
		}
	}

	// ================================================================ stilts

	private static boolean stilts(ServerPlayer p) {
		return make(p, RingShape.STILTS, 0, 10, Vec3.ZERO, Vec3.ZERO, -1, 10f);
	}

	/** How many rings stilts of that height are made of; the others are on his arms (user: "so that they can still fight a little bit"). */
	public static int stiltRings(double height) {
		return height >= ShangTable.STILT_HEIGHT ? 10 : height >= ShangTable.STILT_HEIGHT - 1 ? 8 : height >= ShangTable.STILT_HEIGHT - 2 ? 6 : 4;
	}

	/** His client: so high he wants to stand (the ground and a low ceiling have no say in it). Public for the tests. */
	public static void height(ServerPlayer p, double height) {
		if (Double.isFinite(height) && Rings.peek(p).shape(RingShape.STILTS) != null) {
			out(p).height = net.minecraft.util.Mth.clamp(height, ShangTable.STILT_LEAST, ShangTable.STILT_REACH);
		}
	}

	/** All ten hold him up: R stomps. Lower down it is his fists again. Client-safe. */
	public static boolean stomps(net.minecraft.world.entity.player.Player p) {
		RingShape c = Rings.peek(p).shape(RingShape.STILTS);
		return c != null && c.val() >= RingsState.COUNT;
	}

	/** Lower stilts need fewer rings: two and two they go back to his arms, and join again on the way up as soon as they are free. {@code val}: how many it should be. */
	private static void stiltsTick(ServerPlayer p, RingShape c) {
		double h = out(p).height;
		int up = stiltRings(h), want = net.minecraft.util.Mth.clamp((int) c.val(), up, stiltRings(h + ShangTable.STILT_SLACK));
		if (want != (int) c.val()) {
			Rings.update(p, c.val(want));
			ShangChi.sound(p, want > c.val() ? SoundEvents.CHAIN_BREAK : SoundEvents.CHAIN_PLACE, 0.7f, 1.3f);
		}
		if (c.n() != want) {
			Rings.resize(p, RingShape.STILTS, want, p.position().add(0, 0.1, 0));
		}
	}

	/** Off the stilts, before something else carries him. */
	static void offStilts(ServerPlayer p) {
		if (Rings.peek(p).shape(RingShape.STILTS) != null) {
			putAway(p);
		}
	}

	/** The ground (or the water too deep to stand in) under {@code at}, or null when there is none within {@code depth}. Client-safe. */
	public static Vec3 groundUnder(Entity p, Vec3 at, double depth) {
		BlockHitResult h = p.level().clip(new ClipContext(at, at.add(0, -depth, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		BlockHitResult w = p.level().clip(new ClipContext(at, at.add(0, -depth, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
		boolean solid = h.getType() != HitResult.Type.MISS, any = w.getType() != HitResult.Type.MISS;
		if (any && (!solid || w.getLocation().y - h.getLocation().y > 2.2 || p.level().getFluidState(w.getBlockPos()).is(net.minecraft.tags.FluidTags.LAVA))) {
			return w.getLocation();
		}
		return solid ? h.getLocation() : null;
	}

	/** R on the stilts: one stack comes down on whatever is in front. */
	static boolean stomp(ServerPlayer p) {
		if (ShangChi.cooldown(p, ShangAbilityManager.STOMP) > 0) {
			return false;
		}
		ShangChi.cool(p, ShangAbilityManager.STOMP, ShangTable.STOMP_CD);
		ShangChi.anim(p, ShangAnim.STOMP);
		out(p).stomping = true;
		ShangMoves.later(p, ShangAnim.hit(ShangAnim.STOMP), () -> {
			Vec3 at = groundUnder(p, p.position().add(RingPaths.flat(p).scale(1.6)).add(0, 0.5, 0), 16);
			if (at == null) {
				return;
			}
			ServerLevel level = p.serverLevel();
			for (LivingEntity e : HeroTargets.harmable(level, p, new AABB(at, at).inflate(4, 2.5, 4))) {
				double d = e.position().subtract(at).horizontalDistance();
				if (d < 4.2 && ShangChi.hit(p, e, ShangTable.STOMP * (d < 2 ? 1f : 0.7f))) {
					ShangMoves.push(e, e.position().subtract(at), 0.8, 0.5);
				}
			}
			var block = level.getBlockState(BlockPos.containing(at.add(0, -0.2, 0)));
			if (!block.isAir()) {
				level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, block), at.x, at.y + 0.1, at.z, 60, 1.6, 0.1, 1.6, 0.2);
			}
			ShangChi.flash(p, at.add(0, 0.25, 0), 1.1f);
			ShangChi.sound(level, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.2f, 0.9f);
			ShangChi.sound(level, at, SoundEvents.ANVIL_LAND, 0.5f, 0.7f);
		});
		return true;
	}

	// ================================================================ the drill, the cannon, the hammer, the sentries, the storm

	/** He flies behind it where he looks (his own client moves him); what is in front of it is ground down. */
	private static void drillTick(ServerPlayer p, RingShape c) {
		long age = ShangChi.now(p) - c.at();
		if (p.isPassenger() || p.isSleeping() || age >= ShangTable.DRILL_TICKS - 1) {
			putAway(p);
			return;
		}
		if (age < 4) {
			return;
		}
		Vec3 look = p.getLookAngle(), tip = p.getEyePosition().add(0, -0.4, 0).add(look.scale(2.0));
		Out o = out(p);
		for (LivingEntity e : HeroTargets.harmable(p.level(), p, new AABB(tip, tip).inflate(1.5))) {
			if (age - o.hit.getOrDefault(e.getId(), -99L) >= 8) {
				o.hit.put(e.getId(), age);
				if (ShangChi.hit(p, e, ShangTable.DRILL)) {
					ShangMoves.push(e, look, ShangChi.isBoss(e) ? 0.1 : 0.9, Math.max(0.1, look.y * 0.8));
					ShangChi.sound(p, SoundEvents.UI_STONECUTTER_TAKE_RESULT, 1f, 0.8f);
				}
			}
		}
		if (age % 5 == 0) {
			ShangChi.sound(p, SoundEvents.GRINDSTONE_USE, 0.5f, 1.4f);
		}
	}

	/** Where the barrel's mouth is. Client-safe. */
	public static Vec3 mouth(Vec3 eye, Vec3 look) {
		return eye.add(0, -0.35, 0).add(look.scale(3.1));
	}

	private static void fire(ServerPlayer p, RingShape c) {
		Out o = out(p);
		long age = ShangChi.now(p) - c.at();
		if (age < 8) {
			return;
		}
		o.power = Math.min(1f, (age - 8) / (float) ShangTable.CANNON_FULL);
		o.way = p.getLookAngle();
		o.ball = Rings.stop(p, p.getEyePosition(), mouth(p.getEyePosition(), o.way));
		ShangChi.anim(p, ShangAnim.PALM);
		ShangChi.flash(p, o.ball, 1.2f);
		ShangChi.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 1.3f);
		ShangChi.sound(p, SoundEvents.BREEZE_SHOOT, 1.2f, 0.6f);
		AbilityHelpers.launchSelf(p, p.getDeltaMovement().add(o.way.scale(-0.35)));
		Rings.update(p, new RingShape(c.kind(), c.at(), ShangChi.now(p) + 40, o.ball, o.way, -1, 1f + o.power, c.n()));
	}

	private static void cannonTick(ServerPlayer p, RingShape c) {
		Out o = out(p);
		if (o.ball == null) {
			long age = ShangChi.now(p) - c.at();
			if (age >= ShangTable.CANNON_TICKS - 2) {
				fire(p, c);
			} else if (age % 8 == 0) {
				ShangChi.sound(p, SoundEvents.BREEZE_CHARGE, 0.35f, 0.6f + Math.min(1f, age / 38f) * 0.8f);
			}
			return;
		}
		Vec3 to = o.ball.add(o.way.scale(ShangTable.BALL_SPEED)), end = Rings.stop(p, o.ball, to);
		boolean burst = end != to;
		for (LivingEntity e : HeroTargets.harmable(p.level(), p, new AABB(o.ball, end).inflate(0.8))) {
			var at = e.getBoundingBox().inflate(0.6).clip(o.ball, end);
			if (at.isPresent()) {
				end = at.get();
				burst = true;
				break;
			}
		}
		o.ball = end;
		o.flown += ShangTable.BALL_SPEED;
		if (!burst && o.flown < ShangTable.BALL_RANGE) {
			Rings.update(p, c.at(end, o.way));
			return;
		}
		float dmg = ShangTable.CANNON_MIN + (ShangTable.CANNON_MAX - ShangTable.CANNON_MIN) * o.power;
		for (LivingEntity e : HeroTargets.harmable(p.level(), p, new AABB(end, end).inflate(ShangTable.BALL_BLAST))) {
			double d = e.getBoundingBox().getCenter().distanceTo(end);
			if (d < ShangTable.BALL_BLAST + e.getBbWidth() * 0.5 && ShangChi.hit(p, e, dmg * (d < 1.8 ? 1f : 0.6f))) {
				ShangMoves.push(e, e.position().subtract(end), ShangChi.isBoss(e) ? 0.2 : 1.1, 0.4);
			}
		}
		ShangChi.flash(p, end, 1.2f);
		ShangChi.sound(p.serverLevel(), end, SoundEvents.GENERIC_EXPLODE.value(), 1f, 0.9f + 0.3f * (1 - o.power));
		p.serverLevel().sendParticles(ParticleTypes.GUST_EMITTER_SMALL, end.x, end.y, end.z, 1, 0, 0, 0, 0);
		putAway(p);
	}

	private static void hammerTick(ServerPlayer p, RingShape c) {
		if (ShangChi.now(p) - c.at() != ShangTable.HAMMER_HIT) {
			return;
		}
		Vec3 at = groundUnder(p, p.position().add(RingPaths.flat(p).scale(ShangTable.HAMMER_AHEAD)).add(0, 1.2, 0), 6);
		at = at == null ? p.position().add(RingPaths.flat(p).scale(ShangTable.HAMMER_AHEAD)) : at;
		ServerLevel level = p.serverLevel();
		for (LivingEntity e : HeroTargets.harmable(level, p, new AABB(at, at).inflate(ShangTable.HAMMER_REACH, 2.4, ShangTable.HAMMER_REACH))) {
			double d = e.position().subtract(at).horizontalDistance();
			if (d < ShangTable.HAMMER_REACH && ShangChi.hit(p, e, ShangTable.HAMMER * (d < 2 ? 1f : 0.7f))) {
				ShangMoves.push(e, e.position().subtract(at), ShangChi.isBoss(e) ? 0.1 : 0.7, ShangChi.isBoss(e) ? 0.05 : 0.5);
			}
		}
		var block = level.getBlockState(BlockPos.containing(at.add(0, -0.2, 0)));
		if (!block.isAir()) {
			level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, block), at.x, at.y + 0.1, at.z, 90, 1.5, 0.1, 1.5, 0.25);
		}
		ShangChi.flash(p, at.add(0, 0.25, 0), 1.2f);
		ShangChi.sound(level, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.3f, 0.7f);
		ShangChi.sound(level, at, SoundEvents.ANVIL_LAND, 0.7f, 0.6f);
	}

	/** Six hang round him and shoot at what attacks him first, else at the nearest monster; the other four stay his. */
	private static void sentryTick(ServerPlayer p, RingShape c) {
		long age = ShangChi.now(p) - c.at();
		if (age < 12 || age % ShangTable.SENTRY_GAP != 0) {
			return;
		}
		LivingEntity best = null;
		double bd = Double.MAX_VALUE;
		for (LivingEntity e : HeroTargets.harmable(p.level(), p, p.getBoundingBox().inflate(ShangTable.SENTRY_RANGE))) {
			boolean foe = e instanceof net.minecraft.world.entity.monster.Enemy || e instanceof Mob m && m.getTarget() == p || e == p.getLastHurtByMob() || e == p.getLastHurtMob();
			double d = e.distanceToSqr(p) - (e instanceof Mob m && m.getTarget() == p ? 60 : 0);
			if (foe && d < bd && e.distanceToSqr(p) < ShangTable.SENTRY_RANGE * ShangTable.SENTRY_RANGE && p.hasLineOfSight(e)) {
				bd = d;
				best = e;
			}
		}
		if (best == null) {
			return;
		}
		int i = (int) (age / ShangTable.SENTRY_GAP % Math.max(1, c.n()));
		Vec3 from = RingPaths.sentry(p.position(), i, c.n(), age), at = best.getBoundingBox().getCenter();
		// b.x: which one shot; val: when
		Rings.update(p, c.at(at, new Vec3(i, 0, 0)).val(age));
		if (ShangChi.hit(p, best, ShangTable.SENTRY)) {
			ShangMoves.push(best, at.subtract(from), 0.08, 0.02);
		}
		ShangChi.sound(p.serverLevel(), from, SoundEvents.BLAZE_SHOOT, 0.35f, 1.8f);
	}

	private static boolean storm(ServerPlayer p) {
		LivingEntity e = ShangMoves.target(p, 16);
		Vec3 eye = p.getEyePosition(), to = e != null ? e.position() : Rings.stop(p, eye, eye.add(p.getLookAngle().scale(12)));
		Vec3 at = groundUnder(p, to.add(0, 0.6, 0), 10);
		return make(p, RingShape.STORM, ShangTable.STORM_TICKS, 10, at == null ? to : at, RingPaths.flat(p), -1, 0f);
	}

	/** It wanders after whoever is nearest and draws them in; the big ones feel only its blows. */
	private static void stormTick(ServerPlayer p, RingShape c) {
		long age = ShangChi.now(p) - c.at();
		if (age < 8) {
			return;
		}
		if (c.a().distanceTo(p.position()) > 44) {
			putAway(p);
			return;
		}
		LivingEntity near = null;
		List<LivingEntity> all = HeroTargets.harmable(p.level(), p, new AABB(c.a(), c.a()).inflate(12, 5, 12));
		for (LivingEntity e : all) {
			if (near == null || e.distanceToSqr(c.a()) < near.distanceToSqr(c.a())) {
				near = e;
			}
		}
		Vec3 want = near != null && near.position().subtract(c.a()).horizontalDistance() > 0.6 ? near.position().subtract(c.a())
				: new Vec3(Math.cos(age * 0.05 + c.at()), 0, Math.sin(age * 0.07 + c.at()));
		want = new Vec3(want.x, 0, want.z).normalize().scale(0.16);
		Vec3 dir = c.b().scale(0.85).add(want.scale(0.15));
		Vec3 next = Rings.stop(p, c.a().add(0, 1, 0), c.a().add(dir).add(0, 1, 0)).add(0, -1, 0), ground = groundUnder(p, next.add(0, 1.2, 0), 8);
		next = ground == null || ground.y > next.y + 1.1 ? c.a() : ground;
		Rings.update(p, c.at(next, dir));
		for (LivingEntity e : all) {
			Vec3 d = next.subtract(e.position());
			double far = d.horizontalDistance();
			if (far > ShangTable.STORM_REACH) {
				continue;
			}
			if (ShangChi.canHold(p, e) && far > 0.7) {
				Vec3 in = new Vec3(d.x, 0, d.z).normalize().scale(0.11), v = e.getDeltaMovement();
				e.setDeltaMovement(v.x * 0.9 + in.x, v.y, v.z * 0.9 + in.z);
				e.hurtMarked = e instanceof ServerPlayer;
				e.hasImpulse = true;
			}
			if (age % 10 == 0 && far < 2.6) {
				ShangChi.hit(p, e, ShangTable.STORM);
			}
		}
		if (age % 7 == 0) {
			ShangChi.sound(p.serverLevel(), next, SoundEvents.BREEZE_WHIRL, 0.8f, 0.8f);
		}
	}

	// ================================================================ the grab's chain

	/** The hooked thing comes along the chain (called every tick while a reel is out). */
	static void reelTick(ServerPlayer p, RingShape s) {
		Entity e = p.level().getEntity(s.ent());
		long age = ShangChi.now(p) - s.at();
		if (e == null || !e.isAlive() || e.level() != p.level() || e.distanceTo(p) > ShangTable.HOOK_RANGE + 8) {
			Rings.end(p, RingShape.REEL);
			return;
		}
		Vec3 mid = e.position().add(0, e.getBbHeight() * 0.55, 0);
		if (age >= s.val() && (!(e instanceof LivingEntity le) || ShangChi.canHold(p, le))) {
			Vec3 to = p.position().add(RingPaths.flat(p).scale(1.7)).add(0, 0.2, 0).subtract(e.position());
			double d = to.length();
			if (d > 0.6) {
				e.setDeltaMovement(to.normalize().scale(Math.min(1.7, 0.35 + d * 0.22)));
			} else {
				e.setDeltaMovement(Vec3.ZERO);
				if (e instanceof ItemEntity it) {
					it.setNoPickUpDelay();
				}
			}
			e.fallDistance = 0;
			e.hurtMarked = true;
			e.hasImpulse = true;
		}
		Rings.update(p, s.at(mid, Vec3.ZERO));
	}

	// ================================================================ the cage

	private static boolean cage(ServerPlayer p) {
		LivingEntity e = ShangMoves.target(p, 18);
		if (e == null) {
			ShangChi.say(p, "no_target");
			return false;
		}
		if (!ShangChi.canHold(p, e)) {
			ShangChi.say(p, "too_strong");
			return false;
		}
		Vec3 mid = e.position().add(0, e.getBbHeight() * 0.5, 0);
		make(p, RingShape.CAGE, ShangTable.CAGE_TICKS, 10, mid, Vec3.ZERO, e.getId(), Math.max(e.getBbWidth() * 0.75f, e.getBbHeight() * 0.58f) + 0.3f);
		out(p).caged = e;
		return true;
	}

	private static void cageTick(ServerPlayer p, RingShape c) {
		Entity x = out(p).caged;
		long now = ShangChi.now(p);
		if (!(x instanceof LivingEntity e) || !e.isAlive() || e.level() != p.level() || e.distanceTo(p) > 40 || !HeroTargets.canHarm(p, e)) {
			putAway(p);
			return;
		}
		if (now - c.at() < 5) {
			return; // the rings are still closing round it
		}
		Vec3 feet = c.a().add(0, -e.getBbHeight() * 0.5, 0);
		if (e instanceof ServerPlayer q) {
			Vec3 d = feet.subtract(q.position());
			if (d.lengthSqr() > 0.04) {
				q.setDeltaMovement(d.scale(0.5));
				q.hurtMarked = true;
			}
			q.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 5, 9, true, false, false));
		} else {
			e.setDeltaMovement(Vec3.ZERO);
			e.setPos(feet);
			e.fallDistance = 0;
			if (e instanceof Mob m) {
				m.getNavigation().stop();
				m.setTarget(null);
			}
		}
		if (now >= c.until() - 1) {
			ShangChi.hit(p, e, ShangTable.CAGE_CRUSH);
			ShangChi.sound(p.serverLevel(), c.a(), SoundEvents.CHAIN_BREAK, 1.3f, 0.6f);
		}
	}

	/** Is this creature shut in somebody's cage? */
	public static boolean caged(Entity e) {
		for (Out o : OUT.values()) {
			if (o.caged == e) {
				return true;
			}
		}
		return false;
	}

	// ================================================================ the giant ring and the saw

	/** Blocks across, half: the wheel and the saw. */
	public static final double GIANT_RADIUS = 1.7, SAW_RADIUS = 1.1;

	private static boolean giant(ServerPlayer p) {
		Vec3 f = RingPaths.flat(p);
		Vec3 at = groundUnder(p, p.position().add(f.scale(2.4)).add(0, 1.2, 0), 6);
		at = (at == null ? p.position().add(f.scale(2.4)) : at).add(0, GIANT_RADIUS, 0);
		return make(p, RingShape.GIANT, ShangTable.GIANT_TICKS, 10, at, f, -1, 0f);
	}

	private static void giantTick(ServerPlayer p, RingShape c) {
		long age = ShangChi.now(p) - c.at();
		if (age < 8) {
			return; // it gathers itself
		}
		Out o = out(p);
		double speed = Math.min(0.75, 0.25 + (age - 8) * 0.06);
		// it can be steered a little: it leans to where he looks
		Vec3 want = RingPaths.flat(p);
		Vec3 dir = c.b().scale(0.93).add(want.scale(0.07)).normalize();
		Vec3 next = c.a().add(dir.scale(speed));
		Vec3 ground = groundUnder(p, next.add(0, 0.6, 0), 12);
		double y = ground == null ? next.y - (o.fall = Math.min(1.2, o.fall + 0.08)) : ground.y + GIANT_RADIUS;
		if (y < next.y - 0.35) {
			o.fall = Math.min(1.2, o.fall + 0.08);
			y = Math.max(y, next.y - o.fall);
		} else {
			o.fall = 0;
			y = Math.min(y, next.y + 0.45);
		}
		next = new Vec3(next.x, y, next.z);
		ServerLevel level = p.serverLevel();
		Vec3 front = next.add(dir.scale(GIANT_RADIUS * 0.6));
		if (!level.getBlockState(BlockPos.containing(front)).getCollisionShape(level, BlockPos.containing(front)).isEmpty() || next.distanceTo(p.position()) > 44) {
			ShangChi.sound(level, next, SoundEvents.ANVIL_LAND, 0.8f, 0.8f);
			putAway(p);
			return;
		}
		Rings.update(p, c.at(next, dir));
		if (p.distanceToSqr(next) < 7 * 7) { // he rides along behind it (his own client moves him)
			p.resetFallDistance();
			((FloatingTicksAccessor) p.connection).projecthero$setFloatingTicks(0);
		}
		Vec3 low = next.add(0, -GIANT_RADIUS + 0.1, 0);
		if (age % 3 == 0) {
			ShangChi.flash(p, low.add(0, 0.1, 0), 0.1f);
			ShangChi.sound(level, next, SoundEvents.CHAIN_STEP, 1f, 0.6f);
		}
		for (LivingEntity e : HeroTargets.harmable(level, p, new AABB(next, next).inflate(1.0, GIANT_RADIUS, 1.0))) {
			if (o.hit.putIfAbsent(e.getId(), age) == null && ShangChi.hit(p, e, ShangTable.GIANT)) {
				ShangMoves.push(e, dir.add(RingPaths.side(dir).scale(e.position().subtract(next).dot(RingPaths.side(dir)) > 0 ? 0.6 : -0.6)), 1.3, 0.5);
				ShangChi.sound(level, next, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.6f);
			}
		}
	}

	private static boolean saw(ServerPlayer p) {
		Vec3 at = p.getEyePosition().add(p.getLookAngle().scale(2.5));
		return make(p, RingShape.SAW, ShangTable.SAW_TICKS, 10, at, p.getLookAngle(), -1, 0f);
	}

	private static void sawTick(ServerPlayer p, RingShape c) {
		long age = ShangChi.now(p) - c.at();
		if (age < 6) {
			return;
		}
		// it goes where he looks
		Vec3 eye = p.getEyePosition(), far = Rings.stop(p, eye, eye.add(p.getLookAngle().scale(14)));
		LivingEntity aim = ShangMoves.target(p, 15);
		Vec3 to = aim != null ? aim.getBoundingBox().getCenter() : far;
		Vec3 d = to.subtract(c.a());
		Vec3 next = d.length() < 0.9 ? to : c.a().add(d.normalize().scale(Math.min(0.9, 0.25 + d.length() * 0.2)));
		Rings.update(p, c.at(next, p.getLookAngle()));
		ServerLevel level = p.serverLevel();
		Out o = out(p);
		for (LivingEntity e : HeroTargets.harmable(level, p, new AABB(next, next).inflate(SAW_RADIUS + 0.2))) {
			if (age - o.hit.getOrDefault(e.getId(), -99L) >= 5) {
				o.hit.put(e.getId(), age);
				if (ShangChi.hit(p, e, ShangTable.SAW)) {
					Vec3 m = e.getBoundingBox().getCenter();
					level.sendParticles(ParticleTypes.CRIT, m.x, m.y, m.z, 8, 0.2, 0.2, 0.2, 0.4);
					ShangChi.sound(level, m, SoundEvents.UI_STONECUTTER_TAKE_RESULT, 0.8f, 1.4f);
				}
			}
		}
		if (AbilityHelpers.canGrief() && age % 2 == 0) {
			for (BlockPos b : BlockPos.betweenClosed(BlockPos.containing(next.add(-1, -0.5, -1)), BlockPos.containing(next.add(1, 0.5, 1)))) {
				if (level.getBlockState(b).is(BlockTags.LEAVES) && level.mayInteract(p, b)) {
					level.destroyBlock(b, true, p);
				}
			}
		}
		if (age % 6 == 0) {
			ShangChi.sound(level, next, SoundEvents.GRINDSTONE_USE, 0.35f, 1.8f);
		}
	}

	// ================================================================ the gauntlets

	/** On top of the punch's own share for the rings on his arms: with all ten on his fists it hits {@link ShangTable#GAUNTLETS} times as hard. */
	static float fistBonus(ServerPlayer p) {
		return Rings.peek(p).shape(RingShape.GAUNTLETS) == null ? 1f : ShangTable.GAUNTLETS / ShangChi.armWeight(Rings.onArms(p));
	}

	// ================================================================ the bridge and the ladder

	/** Looking up at (or standing by) a wall makes a ladder up it, else a bridge the way he looks. */
	private static boolean bridge(ServerPlayer p) {
		Vec3 f = RingPaths.flat(p);
		Vec3 chest = p.position().add(0, 1.0, 0);
		BlockHitResult wall = p.level().clip(new ClipContext(chest, chest.add(f.scale(p.getXRot() < -10 ? 8 : 3.5)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		boolean ladder = p.getXRot() < -40 || p.getXRot() < 20 && wall.getType() == HitResult.Type.BLOCK && wall.getDirection().getAxis().isHorizontal();
		OUT.put(p.getUUID(), new Out());
		List<Integer> r = Rings.gather(p, 10);
		int links = Math.max(1, r.size() - 1);
		long now = ShangChi.now(p);
		int kind = ladder ? RingShape.LADDER : RingShape.BRIDGE;
		Vec3 step, start, axis;
		float radius;
		if (ladder) {
			Vec3 n = wall.getType() == HitResult.Type.BLOCK ? Vec3.atLowerCornerOf(wall.getDirection().getNormal()) : f.scale(-1);
			start = (wall.getType() == HitResult.Type.BLOCK ? wall.getLocation().add(n.scale(0.16)) : chest.add(f.scale(1.0))).add(0, -0.55, 0);
			double top = wall.getType() == HitResult.Type.BLOCK ? top(p.level(), start.subtract(n.scale(0.5)), 1.12 * links + 0.4) : -1;
			step = new Vec3(0, top < 0 ? 0.95 : Math.max(0.3, Math.min(1.12, (top - 0.1) / links)), 0); // just up to the wall's edge
			axis = n;
			radius = 0.45f;
		} else {
			double slope = Math.max(-0.55, Math.min(0.55, -Math.tan(Math.toRadians(p.getXRot())) * 0.9));
			if (Math.abs(p.getXRot()) < 12 || p.getXRot() > 25 && p.onGround()) {
				slope = 0; // looking about level, or down at the gap in front of him
			}
			double from = 1, each = 1.35;
			if (slope == 0) { // from the edge of the gap to its other side, if the rings can reach it
				double edge = edge(p, f, 0.4, 6, false), far = edge < 0 ? -1 : edge(p, f, edge + 0.8, edge + 1.62 * links + 1, true);
				from = edge < 0 ? 1 : Math.max(0.6, edge + 0.3);
				each = far < 0 ? 1.35 : Math.max(0.5, Math.min(1.62, (far - 0.2 - from) / links));
			}
			step = f.scale(each).add(0, slope, 0);
			start = p.position().add(f.scale(from)).add(0, -0.06 + slope * 0.5, 0);
			axis = new Vec3(0, 1, 0);
			radius = 0.74f;
		}
		Rings.form(p, new RingShape(kind, now, now + ShangTable.BRIDGE_TICKS, start, step, -1, r.size(), r.size()), List.of(), 0);
		for (int k = 0; k < r.size(); k++) {
			Rings.place(p, r.get(k), k, ShangTable.BRIDGE_TICKS + 40, start.add(step.scale(k)), axis, radius);
		}
		return true;
	}

	/** How high above {@code from} (inside a wall) that wall ends, up to {@code max}; -1 = higher. */
	private static double top(Level level, Vec3 from, double max) {
		for (double y = 0; y <= max; y += 0.25) {
			net.minecraft.core.BlockPos b = net.minecraft.core.BlockPos.containing(from.add(0, y, 0));
			if (level.getBlockState(b).getCollisionShape(level, b).isEmpty()) {
				return Math.max(0.3, b.getY() - from.y);
			}
		}
		return -1;
	}

	/** How far along {@code f} the ground at his feet stops ({@code ground} = false) or is there again (true); -1 = not between the two. */
	private static double edge(ServerPlayer p, Vec3 f, double from, double to, boolean ground) {
		for (double d = from; d <= to; d += 0.2) {
			Vec3 at = p.position().add(f.scale(d));
			AABB under = new AABB(at.x - 0.05, at.y - 0.6, at.z - 0.05, at.x + 0.05, at.y + 0.1, at.z + 0.05);
			if (p.level().noBlockCollision(p, under) != ground) {
				return d;
			}
		}
		return -1;
	}

	/** Half the bridge's width, and how far apart the launcher's energy rings are. */
	public static final double BRIDGE_HALF = 0.75, LAUNCHER_STEP = 1.4;

	/**
	 * The bridge's sheet of light near {@code e}, as tiles, if it stands over it (they never push from below): added to what it collides with. Both
	 * sides.
	 */
	public static List<AABB> floors(Entity e, AABB near) {
		Level level = e.level();
		List<AABB> out = null;
		for (Player p : level.players()) {
			RingsState s = p.getAttachedOrElse(com.projecthero.mod.shangchi.data.ShangAttachments.RINGS, null);
			RingShape sh = s == null ? null : s.shape(RingShape.BRIDGE);
			if (sh == null) {
				continue;
			}
			// exactly as wide as the light: small tiles all along it
			double each = sh.b().length(), fx = sh.b().x / each, fz = sh.b().z / each, w = BRIDGE_HALF / (Math.abs(fx) + Math.abs(fz)), end = each * (sh.n() - 1) + 2 * (BRIDGE_HALF - w);
			int tiles = Math.max(1, (int) Math.ceil(end / 0.3));
			for (int i = 0; i <= tiles; i++) {
				Vec3 at = sh.a().add(sh.b().scale((end * i / tiles - (BRIDGE_HALF - w)) / each));
				double top = at.y + 0.06;
				AABB box = new AABB(at.x - w, top - 0.2, at.z - w, at.x + w, top, at.z + w);
				if (e.getY() >= top - 0.62 && box.intersects(near.inflate(0.1, 0.7, 0.1)) && !(e.isShiftKeyDown() && e.getXRot() > 60)) {
					(out == null ? out = new java.util.ArrayList<>() : out).add(box);
				}
			}
		}
		return out == null ? List.of() : out;
	}

	/** Beside a ring of somebody's ladder. Both sides. */
	public static boolean onLadder(LivingEntity e) {
		for (Player p : e.level().players()) {
			RingsState s = p.getAttachedOrElse(com.projecthero.mod.shangchi.data.ShangAttachments.RINGS, null);
			RingShape l = s == null ? null : s.shape(RingShape.LADDER);
			if (l != null) {
				Vec3 d = e.position().subtract(l.a());
				if (d.y > -1.4 && d.y < l.b().y * (l.n() - 1) + 0.45 && d.x * d.x + d.z * d.z < 0.95) {
					return true;
				}
			}
		}
		return false;
	}

	/** Nobody who stands on the rings is "flying". */
	private static void floats(ServerPlayer p, RingsState s) {
		for (ServerPlayer q : p.serverLevel().players()) {
			if (q.distanceToSqr(p) < 64 * 64 && onRings(q)) {
				q.resetFallDistance();
				((FloatingTicksAccessor) q.connection).projecthero$setFloatingTicks(0);
			}
		}
	}

	static boolean onRings(Player p) {
		return !floors(p, p.getBoundingBox()).isEmpty() || onLadder(p);
	}

	// ================================================================ the launcher

	private static boolean launcher(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		Vec3 dir = new Vec3(look.x, Math.max(0.25, look.y), look.z).normalize();
		OUT.put(p.getUUID(), new Out());
		List<Integer> r = Rings.gather(p, 10);
		long now = ShangChi.now(p);
		Vec3 start = p.position().add(0, 1.0, 0).add(RingPaths.flat(p).scale(2.2));
		Rings.form(p, new RingShape(RingShape.LAUNCHER, now, now + ShangTable.LAUNCHER_TICKS, start, dir, -1, 0f, r.size()), List.of(), 0);
		for (int k = 0; k < r.size(); k++) {
			Rings.place(p, r.get(k), k, ShangTable.LAUNCHER_TICKS + 40, start.add(dir.scale(k / 2 * LAUNCHER_STEP)), dir, 0.3f); // two in each circle of light
		}
		return true;
	}

	private static void launcherTick(ServerPlayer p, RingShape c, RingsState s) {
		long now = ShangChi.now(p);
		if (now - c.at() < 12) {
			return;
		}
		Out o = out(p);
		AABB mouth = new AABB(c.a(), c.a()).inflate(1.0, 1.2, 1.0);
		for (Entity e : p.level().getEntities((Entity) null, mouth, x -> x.isAlive() && !x.isSpectator() && !x.isPassenger() && (x instanceof LivingEntity || x instanceof ItemEntity))) {
			if (now - o.hit.getOrDefault(e.getId(), -99L) < 20 || e instanceof LivingEntity le && ShangChi.isBoss(le)) {
				continue;
			}
			o.hit.put(e.getId(), now);
			Vec3 v = c.b().scale(2.7);
			LAUNCHED.values().removeIf(t -> t < now);
			LAUNCHED.put(e.getUUID(), now + 200);
			e.setPos(c.a().add(c.b().scale(0.4)).add(0, -e.getBbHeight() * 0.5, 0));
			if (e instanceof ServerPlayer q) {
				q.connection.teleport(q.getX(), q.getY(), q.getZ(), q.getYRot(), q.getXRot());
				AbilityHelpers.launchSelf(q, v);
			} else {
				e.setDeltaMovement(v);
				e.hurtMarked = true;
			}
			ShangChi.flash(p, c.a(), 1f);
			ShangChi.sound(p.serverLevel(), c.a(), SoundEvents.TRIDENT_RIPTIDE_2.value(), 1f, 1.2f);
			ShangChi.sound(p.serverLevel(), c.a(), SoundEvents.BREEZE_SHOOT, 1f, 0.8f);
			p.serverLevel().sendParticles(ParticleTypes.GUST, c.a().x, c.a().y, c.a().z, 2, 0.3, 0.3, 0.3, 0);
		}
	}
}
