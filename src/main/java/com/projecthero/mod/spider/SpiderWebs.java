package com.projecthero.mod.spider;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.hero.power.TempBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Every temporary thing Spider-Man's webbing leaves in the world: the Web Net platforms and the
 * cocoons wrapped around individual mobs. Both are strictly temporary and both clean themselves up
 * without needing anybody to still be online, holding the power or standing nearby.
 *
 * <h2>Nets</h2>
 * A net is real cobweb placed through {@link TempBlocks}, which is the mod's existing answer to
 * "put blocks in the world for a while and then put back exactly what was there". That gets the
 * restore-on-expiry, the replaceable-only placement rule, the global cap and the drop-everything-on-
 * server-stop behaviour for free rather than reimplementing all four. The list kept here is only the
 * <em>area</em> of each net, so mobs standing in one can be slowed; the blocks themselves are not
 * this class's problem.
 *
 * <h2>Cocoons</h2>
 * A cocoon is a timer against an entity id plus per-tick upkeep, in the same shape as the mod's other
 * marker maps. Bosses get a much weaker version of it -- a boss that can be completely switched off
 * for five seconds is not a boss.
 *
 * <p>Both collections are {@code static}, so both are registered with {@code ServerStateReset}: a
 * static map that outlives its server pins that entire world in memory, which is the single most
 * expensive mistake this codebase has had to fix.
 */
public final class SpiderWebs {
	/** Spec section 19: a net lasts about half a minute and then dissolves. */
	public static final int NET_LIFETIME_TICKS = 25 * 20;
	/** Spec section 18: a cocooned ordinary mob is out of the fight for five seconds (default). */
	public static final int COCOON_TICKS = 5 * 20;
	/** v0.16.2 (user): three quick Web Shots spin the full cocoon (SpiderWrap) for 25 s (was a 12 s pin). */
	public static final int WEB_SHOT_COCOON_TICKS = 25 * 20;



	/**
	 * v0.6.20: Web Shot stickiness. Each hit adds a stack (max {@link #MAX_STICK_STACKS}); the window is
	 * anchored to the <em>first</em> hit and does not extend, so the follow-ups have to land inside
	 * {@link #STICK_WINDOW_TICKS} of it or the count starts over.
	 */
	public static final int MAX_STICK_STACKS = 3;
	/** Three seconds from the first stickiness hit to land the next one. */
	public static final int STICK_WINDOW_TICKS = 3 * 20;
	/** How long each stickiness application slows / weighs down the target. */
	public static final int STICK_EFFECT_TICKS = 6 * 20;
	/** What a boss gets instead: heavily hampered, briefly, but never switched off. */
	public static final int BOSS_COCOON_TICKS = 40;

	/**
	 * At or above this max health an entity is treated as a boss and resists full restraint. Set to
	 * match the same 200 HP line {@code AbilityHelpers.isValidGrabTarget} already draws, so "what counts
	 * as too big to manhandle" means one thing across the whole mod. The three vanilla bosses are named
	 * explicitly as well, since the Ender Dragon sits exactly on the boundary.
	 */
	public static final float BOSS_HEALTH = 200.0f;

	private record Net(ServerLevel level, Vec3 centre, double radius, long expiresAt, int ownerId) {
	}

	private static final List<Net> NETS = new ArrayList<>();
	private static final int MAX_NETS = 64;

	/** entity id -> absolute game-time the cocoon breaks. */
	private static final Map<Integer, Long> COCOONED = new ConcurrentHashMap<>();

	/** entity id -> {current stack count, absolute game-time the stickiness window closes}. */
	private static final Map<Integer, long[]> WEB_STICK = new ConcurrentHashMap<>();

	/** v0.16.1: entity id -> game time a Web Cocoon (Shift+V) lets go; wrapped enemies take extra damage. */
	private static final Map<Integer, Long> DEEP_COCOON = new ConcurrentHashMap<>();

	public static void markDeepCocoon(LivingEntity target, int ticks) {
		DEEP_COCOON.merge(target.getId(), target.level().getGameTime() + ticks, Math::max);
	}

	public static boolean isDeepCocooned(Entity entity) {
		Long until = DEEP_COCOON.get(entity.getId());
		return until != null && entity.level().getGameTime() < until;
	}

	/** v0.18.11: player -> {Web Shots that hit them, game time the count is forgotten}. */
	private static final Map<java.util.UUID, long[]> PLAYER_WEBS = new ConcurrentHashMap<>();

	private SpiderWebs() {
	}

	/**
	 * v0.18.11 (user: "every 4th web players get webbed"): counts a Web Shot that hit {@code victim}, whoever fired it; true on every
	 * {@code playerWebHits}th. Webs that hit while they are webbed up or just got free don't count.
	 */
	public static boolean addPlayerWeb(Player victim, long now) {
		if (SpiderWrap.isWrapped(victim) || SpiderWrap.immune(victim)) {
			PLAYER_WEBS.remove(victim.getUUID());
			return false;
		}
		SpiderManConfig.Moves m = SpiderManConfig.moves();
		long[] e = PLAYER_WEBS.get(victim.getUUID());
		long n = e != null && e[1] > now ? e[0] + 1 : 1;
		if (n >= Math.max(1, m.playerWebHits)) {
			PLAYER_WEBS.remove(victim.getUUID());
			return true;
		}
		PLAYER_WEBS.put(victim.getUUID(), new long[] { n, now + m.playerWebMemoryTicks });
		return false;
	}

	/** v0.18.11: its cocoon came off early -- nothing may go on holding it. */
	static void forgetCocoon(Entity e) {
		COCOONED.remove(e.getId());
		DEEP_COCOON.remove(e.getId());
		GUNKED.remove(e.getId());
	}

	// ---------------- nets ----------------

	/**
	 * Weave a disc of webbing centred on {@code centre}. Returns how many blocks actually took, which
	 * is zero when the spot is solid or when the server has terrain modification switched off.
	 */
	public static int weaveNet(ServerPlayer owner, ServerLevel level, Vec3 centre, int radius) {
		int placed = 0;
		BlockPos base = BlockPos.containing(centre);
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				if (dx * dx + dz * dz > radius * radius) {
					continue;
				}
				BlockPos pos = base.offset(dx, 0, dz);
				if (TempBlocks.place(level, pos, Blocks.COBWEB.defaultBlockState(), NET_LIFETIME_TICKS)) {
					placed++;
				}
			}
		}
		if (placed > 0) {
			if (NETS.size() >= MAX_NETS) {
				NETS.remove(0);
			}
			NETS.add(new Net(level, centre, radius + 0.5, level.getGameTime() + NET_LIFETIME_TICKS,
					owner.getId()));
		}
		return placed;
	}

	// ---------------- cocoons ----------------

	/**
	 * v0.16.1: how long a web debuff lasts on {@code target}: {@code ordinary} (the 18 s webDebuffTicks by default) for an
	 * ordinary enemy, the short bossWebDebuffTicks for a boss.
	 */
	public static int debuffTicks(LivingEntity target, int ordinary) {
		return isBoss(target) ? Math.min(ordinary, SpiderManConfig.moves().bossWebDebuffTicks) : ordinary;
	}

	/** The shared web debuff length for {@code target} (18 s / the boss value). */
	public static int debuffTicks(LivingEntity target) {
		return debuffTicks(target, SpiderManConfig.moves().webDebuffTicks);
	}


	// ---------------- v0.16.2: web-bombed shooters cannot fire ----------------

	/** entity id -> game time its guns / bows / fireballs are webbed up until (Web Bomb). Server only, transient. */
	private static final java.util.Map<Integer, Long> GUNKED = new java.util.concurrent.ConcurrentHashMap<>();


	/** Web Bomb caught {@code e}: no projectile it fires spawns for {@code ticks} ({@code ServerLevelGunkMixin}). */
	public static void gunk(LivingEntity e, int ticks) {
		if (ticks > 0) {
			GUNKED.merge(e.getId(), e.level().getGameTime() + ticks, Math::max);
		}
	}

	/** True while {@code e} is webbed up and may not fire projectiles. */
	public static boolean gunked(Entity e) {
		Long until = GUNKED.get(e.getId());
		if (until == null) {
			return false;
		}
		if (!e.isAlive() || e.level().getGameTime() >= until) {
			GUNKED.remove(e.getId());
			return false;
		}
		return true;
	}

	public static void clearGunk() {
		GUNKED.clear();
	}
	public static boolean isBoss(LivingEntity target) {
		return target.getMaxHealth() >= BOSS_HEALTH
				|| target instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon
				|| target instanceof net.minecraft.world.entity.boss.wither.WitherBoss
				|| target instanceof net.minecraft.world.entity.monster.warden.Warden;
	}

	/** Body volume (width x width x height, blocks) above which something is too big to throw -- a Ravager is ~8.4,
	 *  an iron golem ~5.3, a horse ~3.1, a zombie ~0.7. */
	public static final double THROW_MAX_VOLUME = 6.0;

	/**
	 * v0.16.2: the one rule for what Spider-Man cannot throw (Swing Throw, Grab &amp; Hurl): bosses and anything
	 * physically too big (an iron golem, ~5.3, is fine). Everything else goes -- knockback resistance no longer stops a throw.
	 */
	public static boolean tooHeavyToThrow(LivingEntity target) {
		double w = target.getBbWidth();
		return isBoss(target) || w * w * target.getBbHeight() > THROW_MAX_VOLUME; // v0.16.2 (user): iron golems can be thrown
	}

	/** Wrap a target for the default duration. Returns the number of ticks it will actually be held for. */
	public static int cocoon(ServerPlayer owner, LivingEntity target) {
		return cocoonFor(owner, target, COCOON_TICKS);
	}

	/** Wrap a target for a specific ordinary-mob duration (bosses still get the capped weak version). */
	public static int cocoonFor(ServerPlayer owner, LivingEntity target, int ordinaryTicks) {
		if (ignoresWebs(target)) {
			return 0;
		}
		boolean boss = isBoss(target);
		// v0.16.1: a boss gets the configured short, weak version (bossWebDebuffTicks, default 4.5 s)
		int ticks = boss ? Math.min(ordinaryTicks, SpiderManConfig.moves().bossWebDebuffTicks) : ordinaryTicks;
		if (target instanceof Player) {
			// PvP restraint is halved and never total, exactly as AbilityHelpers.applyControl does for
			// every other hard crowd-control ability in the mod.
			ticks = Math.min(SpiderManConfig.moves().playerCocoonTicks, Math.max(10, ticks / 2));
			if (SpiderWrap.isWrapped(target) || SpiderWrap.immune(target)) {
				return 0; // v0.18.11: never made longer, and a moment's peace after getting free
			}
		}
		long until = target.level().getGameTime() + ticks;
		COCOONED.merge(target.getId(), until, Math::max);

		if (!boss) {
			// v0.16.2 (user): every web cocoon is the full one -- the same wrap a Web Shot spins on a mob stuck on his
			// tightrope / woven web (fully held, cannot attack, shoot or explode), just timed
			com.projecthero.mod.spider.SpiderWrap.wrapFor(target, ticks);
			return ticks;
		}
		com.projecthero.mod.hero.power.AbilityHelpers.applyControl(target, MobEffects.MOVEMENT_SLOWDOWN,
				ticks, boss ? 2 : 6);
		com.projecthero.mod.hero.power.AbilityHelpers.applyControl(target, MobEffects.WEAKNESS,
				ticks, boss ? 0 : 2);
		com.projecthero.mod.hero.power.AbilityHelpers.applyControl(target, MobEffects.DIG_SLOWDOWN, ticks, 3);
		if (!boss && target instanceof net.minecraft.world.entity.Mob mob) {
			mob.setTarget(null);
		}
		return ticks;
	}

	// ---------------- Web Shot stickiness (v0.6.20) ----------------

	/**
	 * Record another Web Shot hit on {@code target} and return the resulting stack count (1..
	 * {@link #MAX_STICK_STACKS}). The window is anchored to the first hit: a follow-up inside
	 * {@link #STICK_WINDOW_TICKS} increments the count without moving the deadline, and one after it
	 * simply starts a fresh stack of 1.
	 */
	public static int addStickStack(LivingEntity target, long now) {
		long[] e = WEB_STICK.get(target.getId());
		if (e != null && e[1] > now) {
			int stacks = (int) Math.min(MAX_STICK_STACKS, e[0] + 1);
			WEB_STICK.put(target.getId(), new long[] { stacks, e[1] });
			return stacks;
		}
		WEB_STICK.put(target.getId(), new long[] { 1L, now + STICK_WINDOW_TICKS });
		return 1;
	}

	/** Forget the stickiness stacks on a target -- called once a full cocoon takes over. */
	public static void clearStickStacks(LivingEntity target) {
		WEB_STICK.remove(target.getId());
	}

	public static boolean isCocooned(Entity entity) {
		Long until = COCOONED.get(entity.getId());
		return until != null && entity.level().getGameTime() < until;
	}

	/** Whether {@code entity} currently has one or more live Web Shot stickiness stacks. */
	public static boolean isWebbed(Entity entity) {
		long[] e = WEB_STICK.get(entity.getId());
		return e != null && e[1] > entity.level().getGameTime();
	}

	/**
	 * v0.6.22: "wrapped up in webbing" in any form -- a live Web Shot stack, a full cocoon, or simply
	 * standing in a cobweb block. Spider-Man players deal +40% damage to anything this is true of.
	 */
	public static boolean isWebImpaired(Entity entity) {
		if (isWebbed(entity) || isCocooned(entity)) {
			return true;
		}
		net.minecraft.core.BlockPos feet = entity.blockPosition();
		return entity.level().getBlockState(feet).is(Blocks.COBWEB)
				|| entity.level().getBlockState(feet.above()).is(Blocks.COBWEB);
	}

	// ---------------- upkeep ----------------

	/**
	 * Once-per-server-tick upkeep for both collections. Cheap by construction: the loops are over a
	 * handful of live nets and cocoons, never over the world, and both do their real work only every
	 * few ticks.
	 */
	public static void tick(MinecraftServer server) {
		long now = server.overworld().getGameTime();

		if (!WEB_STICK.isEmpty() && server.getTickCount() % 20 == 0) {
			WEB_STICK.values().removeIf(e -> e[1] <= now);
		}

		if (!COCOONED.isEmpty()) {
			COCOONED.entrySet().removeIf(e -> {
				if (e.getValue() <= now) {
					return true;
				}
				// Find and pin the entity. Looking it up in each level is only done every other tick.
				if (server.getTickCount() % 2 != 0) {
					return false;
				}
				for (ServerLevel level : server.getAllLevels()) {
					Entity entity = level.getEntity(e.getKey());
					if (entity == null) {
						continue;
					}
					if (!entity.isAlive()) {
						return true;
					}
					if (entity instanceof LivingEntity living && !isBoss(living)) {
						// held in place: horizontal motion zeroed, vertical left alone so it still falls
						Vec3 v = entity.getDeltaMovement();
						entity.setDeltaMovement(0.0, Math.min(0.0, v.y), 0.0);
						entity.hurtMarked = true;
					}
					emitCocoonParticles(level, entity);
					return false;
				}
				return true; // entity is not in any loaded level -- stop tracking it
			});
		}

		if (NETS.isEmpty() || server.getTickCount() % 5 != 0) {
			return;
		}
		NETS.removeIf(net -> {
			if (net.expiresAt() <= net.level().getGameTime()) {
				return true;
			}
			AABB box = AABB.ofSize(net.centre(), net.radius() * 2, 3.0, net.radius() * 2);
			for (LivingEntity entity : net.level().getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
				if (entity.getId() == net.ownerId() || movesFreelyThroughWebbing(entity)) {
					continue;
				}
				entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 3, false, true, true));
			}
			return false;
		});
	}

	/**
	 * The visible "this thing is wrapped up and stuck" cue: a cloud of cobweb bits clinging to the
	 * whole body, plus a few white sticky-strand flecks, so a player can tell at a glance that a
	 * cocooned skeleton or pillager is out of the fight even before it fails to shoot at them.
	 */
	private static void emitCocoonParticles(ServerLevel level, Entity entity) {
		double h = Math.max(0.6, entity.getBbHeight());
		double w = Math.max(0.4, entity.getBbWidth());
		level.sendParticles(ParticleTypes.ITEM_COBWEB,
				entity.getX(), entity.getY() + h * 0.5, entity.getZ(),
				9, w * 0.55, h * 0.45, w * 0.55, 0.0);
		level.sendParticles(ParticleTypes.ITEM_COBWEB,
				entity.getX(), entity.getY() + h * 0.9, entity.getZ(),
				3, w * 0.4, h * 0.12, w * 0.4, 0.0);
	}

	/**
	 * Spider-Man moves through his own webbing as though it were not there. The entity-side half of
	 * this (not being stuck by the cobweb blocks themselves) lives in {@code EntityWebMixin}.
	 */
	public static boolean movesFreelyThroughWebbing(Entity entity) {
		return (entity instanceof Player player && SpiderMan.hasPower(player) && !com.projecthero.mod.dampener.PowersOff.off(player)) || ignoresWebs(entity);
	}

	/**
	 * v0.15.19: Carnage is a symbiote -- webbing does not hold him. Cobweb blocks, Web Nets, Web Shot stickiness and
	 * cocoons never slow, weaken or pin him (the hit damage itself still lands).
	 */
	public static boolean ignoresWebs(Entity entity) {
		return entity instanceof com.projecthero.mod.carnage.entity.CarnageEntity;
	}

	/**
	 * Drop everything, without restoring nets. Called only once the owning server has already stopped,
	 * where restoring would be meaningless and holding the entries would pin the dead level forever.
	 * The blocks themselves are owned by {@link TempBlocks}, which is cleared alongside this.
	 */
	public static void clearSessionState() {
		NETS.clear();
		COCOONED.clear();
		WEB_STICK.clear();
		DEEP_COCOON.clear();
		PLAYER_WEBS.clear();
	}

	/** Expire cocoon / stickiness markers even when nothing else is running -- see {@code ServerStateReset}. */
	public static void pruneExpired(long now) {
		if (!COCOONED.isEmpty()) {
			COCOONED.values().removeIf(expiry -> expiry <= now);
		}
		if (!WEB_STICK.isEmpty()) {
			WEB_STICK.values().removeIf(e -> e[1] <= now);
		}
		if (!PLAYER_WEBS.isEmpty()) {
			PLAYER_WEBS.values().removeIf(e -> e[1] <= now);
		}
		if (!DEEP_COCOON.isEmpty()) {
			DEEP_COCOON.values().removeIf(expiry -> expiry <= now);
		}
	}

	/** Live net count, for tests and diagnostics. */
	public static int activeNetCount() {
		return NETS.size();
	}

	/** Live cocoon count, for tests and diagnostics. */
	public static int activeCocoonCount() {
		return COCOONED.size();
	}

	/** Forget every net and cocoon belonging to {@code player} -- called when they disconnect. */
	public static void clearFor(ServerPlayer player) {
		NETS.removeIf(net -> net.ownerId() == player.getId());
	}
}
