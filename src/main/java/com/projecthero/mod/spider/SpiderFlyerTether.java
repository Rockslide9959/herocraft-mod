package com.projecthero.mod.spider;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.spider.data.SpiderManState;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 (user): "if spider-man holds right click and is looking at a player or entity that is flying he shoots a web and the
 * web sticks to him and he can swing from the player and get pulled midair; the player the web is stuck on can break the web,
 * make a minigame to break it".
 *
 * <p>The normal swing ({@link SpiderMoves#swingStart}) asks {@link #tryFire} first: when the crosshair ray (out to
 * {@link #RANGE}) meets something that is <em>flying</em> ({@link #isFlying}) the swing anchors to that entity instead of a
 * block. Everything else about the swing is the ordinary one: the same synced {@link SpiderManState} line, the same rope
 * physics on the owning client (with the anchor read from the entity every tick, {@link #anchor}), the same web drain, the same
 * release-with-momentum when right-click is let go. Only {@link ModAttachments#SPIDER_TETHER_TARGET} (the entity's id, synced
 * to everyone, written at start and end only) is new, so every viewer draws the line to the flyer's body.
 *
 * <p>The flyer:
 * <ul>
 *   <li>keeps flying but covers {@link #SLOW} (20%) less ground horizontally -- each tick a fifth of the distance it moved is
 *       taken back ({@link #slowStep}), so its own AI / elytra / flight keeps steering normally -- and is tugged toward
 *       Spider-Man while the line is taut ({@link #tug}). Mobs get both here on the server; a player gets them on their own
 *       client ({@code SpiderTetheredClient}), which owns their movement;</li>
 *   <li>a player mashes A / D to tear the line: the cocoon struggle bar ({@link SpiderStruggle}, this is one of its holds),
 *       tuned to about 3.5 s of steady mashing, a bit over 4 s while Spider-Man is swinging hard;</li>
 *   <li>a mob snaps it on a timer ({@link #MOB_SNAP_MIN}..{@link #MOB_SNAP_MAX} ticks, bosses
 *       {@link #BOSS_SNAP_MIN}..{@link #BOSS_SNAP_MAX}) or by a hard yank (moving {@link #YANK_SNAP}+ blocks in one tick);
 *       a boss also puts Spider-Man on its threat table.</li>
 * </ul>
 * The line also ends when the flyer lands, Spider-Man lets go, either is knocked down / dies / logs out / changes dimension,
 * they end up over {@link #MAX_DISTANCE} apart, or his web reserve runs dry (the ordinary swing drain).
 *
 * <p>{@link #TETHERS} holds players and entities: cleared in {@code ServerStateReset}, and an entry whose Spider-Man logged out
 * is dropped on the next tick.
 */
public final class SpiderFlyerTether {
	/** How far the crosshair ray looks for a flyer (the block swing's own reach is {@link SpiderAnchorSearch#MAX_RANGE}). */
	public static final double RANGE = 40.0;
	/** Past this the line snaps. */
	public static final double MAX_DISTANCE = 60.0;
	/** The flyer's horizontal speed is cut by this much (user: 20%). */
	public static final double SLOW = 0.20;
	/** Aim assist: a flyer's box counts this much bigger for the crosshair ray. */
	public static final double AIM_MARGIN = 0.6;
	public static final int MOB_SNAP_MIN = 80;
	public static final int MOB_SNAP_MAX = 120;
	public static final int BOSS_SNAP_MIN = 40;
	public static final int BOSS_SNAP_MAX = 60;
	/** A mob that covers this much in a single tick (a teleport, a dash) snaps the line. */
	public static final double YANK_SNAP = 2.5;
	/** The struggle's gain for this hold: about 3.5 s of steady (8 a second) alternate mashing. */
	public static final float STRUGGLE_GAIN = 1.3f;
	/** ...and while Spider-Man is swinging hard: a bit over 4 s. */
	public static final float STRUGGLE_GAIN_SWINGING = 1.2f;
	/** Spider-Man moving faster than this (blocks a tick, smoothed) counts as "swinging hard". */
	public static final double SWINGING_SPEED = 0.55;
	/** Tug on a flyer while the line is taut: blocks/tick of velocity per block past the rope length, and its cap. */
	public static final double TUG_PER_BLOCK = 0.03;
	public static final double TUG_MAX = 0.12;
	/** Bosses are heavy: they feel this share of the tug. */
	public static final double BOSS_TUG = 0.35;
	/** Threat a boss records for Spider-Man when webbed. */
	public static final float BOSS_THREAT = 6.0f;

	/** How a tether ended. */
	public enum End {
		/** Spider-Man let go, or something cleared the line quietly. */
		QUIET,
		/** The flyer landed. */
		LANDED,
		/** The line tore: struggle, mob timer, yank, too far. */
		SNAP
	}

	public static final class Tether {
		final ServerPlayer spider;
		final Entity target;
		final long started;
		final long snapAt;
		final double rope;
		Vec3 lastTargetPos;
		Vec3 lastSpiderPos;
		double spiderSpeed;

		Tether(ServerPlayer spider, Entity target, long started, long snapAt, double rope) {
			this.spider = spider;
			this.target = target;
			this.started = started;
			this.snapAt = snapAt;
			this.rope = rope;
			this.lastTargetPos = target.position();
			this.lastSpiderPos = spider.position();
		}
	}

	/** Spider-Man's UUID -> his line to a flyer (server only). */
	private static final Map<UUID, Tether> TETHERS = new ConcurrentHashMap<>();

	private SpiderFlyerTether() {
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(SpiderFlyerTether::tick);
		SpiderStruggle.registerHold(new SpiderStruggle.Hold() {
			@Override
			public boolean holds(ServerPlayer player) {
				return holder(player) != null;
			}

			@Override
			public void breakOut(ServerPlayer player) {
				Tether t = holder(player);
				if (t != null) {
					end(t, End.SNAP);
				}
			}

			@Override
			public float gainScale(ServerPlayer player) {
				Tether t = holder(player);
				return t != null && t.spiderSpeed > SWINGING_SPEED ? STRUGGLE_GAIN_SWINGING : STRUGGLE_GAIN;
			}
		});
	}

	public static void clearSessionState() {
		TETHERS.clear();
	}

	// ---------------------------------------------------------------- queries

	/** Is this Spider-Man swinging from a flyer? */
	public static boolean isTethering(Player spider) {
		return spider.getAttachedOrElse(ModAttachments.SPIDER_TETHER_TARGET, -1) >= 0;
	}

	/** The flyer this Spider-Man's line is stuck to (server: from the map; null when none). */
	public static Entity targetOf(ServerPlayer spider) {
		Tether t = TETHERS.get(spider.getUUID());
		return t == null || t.spider != spider ? null : t.target;
	}

	/** The tether holding {@code target}, or null. */
	public static Tether holder(Entity target) {
		for (Tether t : TETHERS.values()) {
			if (t.target == target) {
				return t;
			}
		}
		return null;
	}

	public static boolean isTethered(Entity target) {
		return holder(target) != null;
	}

	/** Where on a flyer the line is stuck: a little above the middle of its body. */
	public static Vec3 bodyPoint(Entity e, float partial) {
		return e.getPosition(partial).add(0.0, e.getBbHeight() * 0.6, 0.0);
	}

	/**
	 * The swing anchor for this Spider-Man (both sides): the flyer's body when his line is stuck to one this side can see,
	 * otherwise the synced block anchor.
	 */
	public static Vec3 anchor(Player spider, SpiderManState st, float partial) {
		int id = spider.getAttachedOrElse(ModAttachments.SPIDER_TETHER_TARGET, -1);
		if (id >= 0 && st.swinging) {
			Entity e = spider.level().getEntity(id);
			if (e instanceof EnderDragonPart part) {
				e = part.parentMob;
			}
			if (e != null) {
				return bodyPoint(e, partial);
			}
		}
		return new Vec3(st.anchorX, st.anchorY, st.anchorZ);
	}

	/**
	 * Is {@code e} flying (not on the ground, not in water, not riding)?
	 * <ul>
	 *   <li>a player: elytra, creative / vanilla flight, or any power flight -- read generically as hovering at least 2 blocks
	 *       clear of the ground without falling (a jump never gets 2 blocks up). A swinging Spider-Man is not flying;</li>
	 *   <li>a mob that flies by nature ({@link #fliesByNature}: phantoms, ghasts, blazes, vexes, bees, parrots, allays, bats,
	 *       the Wither and the Dragon, and any modded mob with flying navigation or no gravity);</li>
	 *   <li>a boss that is airborne (1.5+ blocks clear of the ground).</li>
	 * </ul>
	 */
	public static boolean isFlying(Entity e) {
		if (e.onGround() || e.isInWater() || e.isInLava() || e.isPassenger() || e.isSpectator()) {
			return false;
		}
		if (e instanceof Player p) {
			if (SpiderSwing.isSwinging(p) || p.onClimbable()) {
				return false;
			}
			if (p.isFallFlying() || p.getAbilities().flying) {
				return true;
			}
			return clearance(p) >= 2.0 && p.fallDistance < 1.0f;
		}
		if (e instanceof LivingEntity le) {
			return fliesByNature(le) || SpiderWebs.isBoss(le) && clearance(le) >= 1.5;
		}
		return false;
	}

	/** Mobs that fly by nature, vanilla and modded (flying navigation / no gravity). */
	public static boolean fliesByNature(LivingEntity e) {
		if (!(e instanceof Mob m)) {
			return false; // armour stands and the like are never flyers
		}
		if (m instanceof FlyingMob || m instanceof FlyingAnimal || m instanceof Vex || m instanceof Blaze || m instanceof Allay
				|| m instanceof Bat || m instanceof EnderDragon || m instanceof WitherBoss || m.isNoGravity()) {
			return true;
		}
		var nav = m.getNavigation();
		return nav instanceof net.minecraft.world.entity.ai.navigation.FlyingPathNavigation
				|| nav.getClass().getSimpleName().toLowerCase(java.util.Locale.ROOT).contains("fly");
	}

	/** How far {@code e}'s feet are above the first solid block under it (scans 16 down; 16 when nothing is found). */
	public static double clearance(Entity e) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(e.getX()), Mth.floor(e.getY() - 0.01),
				Mth.floor(e.getZ()));
		for (int i = 0; i < 16 && pos.getY() >= e.level().getMinBuildHeight(); i++, pos.move(Direction.DOWN)) {
			BlockState state = e.level().getBlockState(pos);
			var shape = state.getCollisionShape(e.level(), pos);
			if (!shape.isEmpty()) {
				return e.getY() - (pos.getY() + shape.max(Direction.Axis.Y));
			}
		}
		return 16.0;
	}

	/** May this Spider-Man web this flyer? Not himself, not a spectator, not a spared squadmate, not something webs ignore. */
	public static boolean mayTether(ServerPlayer spider, Entity target) {
		if (target == spider || !target.isAlive() || target.isSpectator()) {
			return false;
		}
		if (SpiderWebs.ignoresWebs(target) || isTethered(target)) {
			return false;
		}
		if (com.projecthero.mod.squad.SquadKnockdown.isKnocked(target)) {
			return false;
		}
		return !com.projecthero.mod.squad.Squads.sparesFromHarm(spider, target);
	}

	/**
	 * The flyer under Spider-Man's crosshair, or null: the nearest entity the look ray meets (boxes {@link #AIM_MARGIN} bigger),
	 * out to {@link #RANGE} and never through a wall. A grounded mob in the way blocks the ray (the block swing happens instead).
	 */
	public static Entity findTarget(ServerPlayer spider) {
		Vec3 eye = spider.getEyePosition();
		Vec3 look = spider.getLookAngle();
		Vec3 far = eye.add(look.scale(RANGE));
		BlockHitResult block = spider.level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, spider));
		double reach = block.getType() == HitResult.Type.MISS ? RANGE : block.getLocation().distanceTo(eye);
		Vec3 end = eye.add(look.scale(reach));
		AABB sweep = new AABB(eye, end).inflate(AIM_MARGIN + 1.0);
		Entity best = null;
		double bestDist = Double.MAX_VALUE;
		for (Entity e : spider.level().getEntities(spider, sweep, e -> e.isAlive() && !e.isSpectator()
				&& (e.isPickable() || e instanceof EnderDragonPart) && !(e instanceof net.minecraft.world.entity.projectile.Projectile))) {
			AABB box = e.getBoundingBox().inflate(AIM_MARGIN);
			if (box.contains(eye)) {
				continue;
			}
			var hit = box.clip(eye, end);
			if (hit.isPresent()) {
				double d = hit.get().distanceToSqr(eye);
				if (d < bestDist) {
					bestDist = d;
					best = e;
				}
			}
		}
		if (best instanceof EnderDragonPart part) {
			best = part.parentMob;
		}
		if (best == null || !isFlying(best) || !mayTether(spider, best)) {
			return null;
		}
		return best;
	}

	// ---------------------------------------------------------------- lifecycle

	/**
	 * Right-click held: when a flyer is under the crosshair, web it and swing from it. False (the ordinary block swing runs)
	 * when there is none, he is already swinging, or he has no webbing (the block swing then shows the usual message).
	 */
	public static boolean tryFire(ServerPlayer spider) {
		if (SpiderMan.state(spider).swinging || !SpiderWebReserve.has(spider, SpiderWebReserve.COST_SWING_FIRE)) {
			return false;
		}
		Entity target = findTarget(spider);
		if (target == null) {
			return false;
		}
		return start(spider, target);
	}

	/** Web {@code target} and hang Spider-Man's swing off it (public for the gametests; checks the reserve, not the aim). */
	public static boolean start(ServerPlayer spider, Entity target) {
		if (SpiderMan.state(spider).swinging || !mayTether(spider, target)
				|| !SpiderWebReserve.spend(spider, SpiderWebReserve.COST_SWING_FIRE, false)) {
			return false;
		}
		Vec3 point = bodyPoint(target, 1.0f);
		double dist = point.distanceTo(spider.getEyePosition());
		double rope = Math.max(4.0, Math.min(RANGE + 2.0, dist));
		SpiderManState c = SpiderMan.state(spider).copy();
		c.swinging = true;
		c.swingHandRight = !c.swingHandRight;
		c.anchorX = point.x;
		c.anchorY = point.y;
		c.anchorZ = point.z;
		c.artificialAnchor = false;
		c.ropeLength = rope;
		c.airSwingBaselineY = spider.getY();
		spider.setAttached(ModAttachments.SPIDER_TETHER_TARGET, target.getId());
		SpiderMan.save(spider, c);
		SpiderSwing.grantFloatTolerance(spider, true);

		long now = spider.level().getGameTime();
		boolean boss = target instanceof LivingEntity le && SpiderWebs.isBoss(le);
		long snapAt = target instanceof Player ? Long.MAX_VALUE
				: now + (boss ? Mth.nextInt(spider.getRandom(), BOSS_SNAP_MIN, BOSS_SNAP_MAX)
						: Mth.nextInt(spider.getRandom(), MOB_SNAP_MIN, MOB_SNAP_MAX));
		TETHERS.put(spider.getUUID(), new Tether(spider, target, now, snapAt, rope));

		if (boss && target instanceof LivingEntity le) {
			addBossThreat(le, spider);
		}
		if (target instanceof ServerPlayer p) {
			SpiderStruggle.keepAliveTether(p);
		}
		ServerLevel level = (ServerLevel) spider.level();
		SpiderSwing.playAttachSound(spider);
		level.playSound(null, point.x, point.y, point.z, SpiderSounds.SPLAT, SoundSource.PLAYERS, 0.8f, 1.2f);
		level.sendParticles(ParticleTypes.ITEM_COBWEB, point.x, point.y, point.z, 10, 0.25, 0.25, 0.25, 0.02);
		return true;
	}

	/** Every boss's threat table is an instance field reached through a public {@code threat()}: put Spider-Man on it. */
	private static void addBossThreat(LivingEntity boss, ServerPlayer spider) {
		try {
			java.lang.reflect.Method m = boss.getClass().getMethod("threat");
			if (m.invoke(boss) instanceof com.projecthero.mod.event.boss.BossThreat threat) {
				threat.add(spider, BOSS_THREAT);
			}
		} catch (ReflectiveOperationException | RuntimeException ignored) {
			// a boss without a threat table (vanilla Wither / Dragon): its own aggro handles it
		}
	}

	/** {@link SpiderSwing#detach} calls this: the line to a flyer goes with the swing. */
	public static void onDetach(ServerPlayer spider) {
		Tether t = TETHERS.get(spider.getUUID());
		if (t != null) {
			end(t, End.QUIET);
		} else if (isTethering(spider)) {
			spider.setAttached(ModAttachments.SPIDER_TETHER_TARGET, -1);
		}
	}

	/** End a tether: the map entry, the synced id, the swing itself, and the snap effects when it tore. */
	public static void end(Tether t, End how) {
		if (!TETHERS.remove(t.spider.getUUID(), t)) {
			return;
		}
		ServerPlayer sp = t.spider;
		if (!sp.isRemoved()) {
			sp.setAttached(ModAttachments.SPIDER_TETHER_TARGET, -1);
			if (SpiderSwing.isSwinging(sp)) {
				SpiderSwing.detach(sp, how == End.LANDED); // velocity untouched: he drops off with his momentum
			}
		}
		if (t.target instanceof ServerPlayer p && !p.isRemoved()) {
			SpiderStruggle.tetherEnded(p, how == End.SNAP);
		}
		if (how == End.SNAP && sp.level() instanceof ServerLevel level) {
			Vec3 a = sp.getEyePosition();
			Vec3 b = t.target.level() == sp.level() ? bodyPoint(t.target, 1.0f) : a;
			Vec3 mid = a.add(b).scale(0.5);
			level.sendParticles(ParticleTypes.ITEM_COBWEB, b.x, b.y, b.z, 24, 0.4, 0.4, 0.4, 0.15);
			level.sendParticles(ParticleTypes.ITEM_COBWEB, mid.x, mid.y, mid.z, 12, 0.6, 0.6, 0.6, 0.1);
			level.sendParticles(ParticleTypes.POOF, b.x, b.y, b.z, 6, 0.3, 0.3, 0.3, 0.03);
			level.playSound(null, b.x, b.y, b.z, SoundEvents.LEASH_KNOT_BREAK, SoundSource.PLAYERS, 1.1f, 0.8f);
			level.playSound(null, b.x, b.y, b.z, SoundEvents.WOOL_BREAK, SoundSource.PLAYERS, 1.0f, 0.7f);
			level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.LEASH_KNOT_BREAK, SoundSource.PLAYERS, 0.7f, 1.1f);
		}
	}

	// ---------------------------------------------------------------- per tick

	private static void tick(MinecraftServer server) {
		if (TETHERS.isEmpty()) {
			return;
		}
		for (Tether t : TETHERS.values()) {
			tickOne(t);
		}
	}

	/** One tick of one tether (public for the gametests). */
	public static void tickOne(Tether t) {
		ServerPlayer sp = t.spider;
		Entity tg = t.target;
		if (sp.isRemoved() || !sp.isAlive() || !SpiderSwing.isSwinging(sp)
				|| sp.getAttachedOrElse(ModAttachments.SPIDER_TETHER_TARGET, -1) != tg.getId()) {
			end(t, End.QUIET);
			return;
		}
		if (tg.isRemoved() || !tg.isAlive() || tg.level() != sp.level()) {
			end(t, End.QUIET);
			return;
		}
		if (com.projecthero.mod.squad.SquadKnockdown.isKnocked(sp) || com.projecthero.mod.squad.SquadKnockdown.isKnocked(tg)) {
			end(t, End.SNAP);
			return;
		}
		if (tg.onGround() || tg.isInWater() || tg.isPassenger()) {
			end(t, End.LANDED);
			return;
		}
		Vec3 point = bodyPoint(tg, 1.0f);
		Vec3 eye = sp.getEyePosition();
		double dist = point.distanceTo(eye);
		if (dist > MAX_DISTANCE) {
			end(t, End.SNAP);
			return;
		}
		long now = sp.level().getGameTime();
		Vec3 moved = tg.position().subtract(t.lastTargetPos);
		if (!(tg instanceof Player)) {
			if (now >= t.snapAt || moved.lengthSqr() > YANK_SNAP * YANK_SNAP) {
				end(t, End.SNAP);
				return;
			}
			// players slow and tug themselves on their own client (SpiderTetheredClient): they own their movement
			slowStep(tg, moved);
			boolean boss = tg instanceof LivingEntity le && SpiderWebs.isBoss(le);
			Vec3 pull = tug(point, eye, t.rope);
			if (pull.lengthSqr() > 0.0) {
				tg.setDeltaMovement(tg.getDeltaMovement().add(pull.scale(boss ? BOSS_TUG : 1.0)));
			}
		} else if (tg instanceof ServerPlayer p && (now - t.started) % 5L == 0L) {
			SpiderStruggle.keepAliveTether(p);
		}
		double step = sp.position().distanceTo(t.lastSpiderPos);
		t.spiderSpeed = t.spiderSpeed * 0.7 + step * 0.3;
		t.lastSpiderPos = sp.position();
		t.lastTargetPos = tg.position();
		// the server's copy of the anchor follows the flyer (never re-synced: every client reads the entity itself)
		SpiderManState s = SpiderMan.state(sp);
		Vec3 p2 = bodyPoint(tg, 1.0f);
		s.anchorX = p2.x;
		s.anchorY = p2.y;
		s.anchorZ = p2.z;
		sp.resetFallDistance();
	}

	/** Take back {@link #SLOW} of the ground a flyer covered horizontally this tick (it keeps its own velocity and AI). */
	public static void slowStep(Entity e, Vec3 moved) {
		double bx = -moved.x * SLOW;
		double bz = -moved.z * SLOW;
		if (bx * bx + bz * bz < 1.0E-8) {
			return;
		}
		e.move(MoverType.SELF, new Vec3(bx, 0.0, bz));
	}

	/** The tug on a flyer at {@code point} toward Spider-Man's {@code eye} when the line is taut past {@code rope} (zero when slack). */
	public static Vec3 tug(Vec3 point, Vec3 eye, double rope) {
		Vec3 toSpider = eye.subtract(point);
		double dist = toSpider.length();
		if (dist <= rope || dist < 1.0E-3) {
			return Vec3.ZERO;
		}
		return toSpider.scale(Math.min(TUG_MAX, (dist - rope) * TUG_PER_BLOCK) / dist);
	}

	/** Gametests: this Spider-Man's tether, or null. */
	public static Tether tetherOf(ServerPlayer spider) {
		return TETHERS.get(spider.getUUID());
	}

	/** Gametests: the tick a mob's line snaps on its own. */
	public static long snapAt(Tether t) {
		return t.snapAt;
	}
}
