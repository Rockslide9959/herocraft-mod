package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.ironman.ability.IronManComicAccess;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 round 2 (user) the Mk I's Smoke Screen cloud: "add more smoke to the smoke screen ability please, also make it so that
 * you cant get targeted by mobs when inside the smoke please".
 *
 * <ul>
 * <li><b>More smoke:</b> a thick cloud that fills the whole {@link EraOneMk1Moves#SMOKE_RADIUS} disc up to {@link #HEIGHT} for its
 * {@link EraOneMk1Moves#SMOKE_TICKS}: a big burst when it goes off, then every tick large smoke and long-lived campfire smoke at
 * random points across the disc, white cloud puffs, tall signal-smoke plumes, and wisps drifting off downwind (each cloud gets
 * its own wind); it thins out over its last second.</li>
 * <li><b>Hidden:</b> while a player stands inside a live cloud that is theirs or a squadmate's ({@link #hidden}), mobs cannot
 * take them as a target -- {@code mixin.IronManSmokeMobMixin} turns {@code Mob.setTarget} away (a mob keeps another target it
 * already has), which covers the target goals, revenge targeting and the boss threat table ({@code BossThreat} switches through
 * {@code setTarget}, so a boss loses you too and goes for someone else) -- and every tick any mob within {@link #DROP_RANGE}
 * already on them drops them (target, path and a brain {@code ATTACK_TARGET}). Projectiles already fired keep flying. Step out
 * and the mobs can find you again straight away.</li>
 * <li>Mobs inside are blinded (as the old cloud did).</li>
 * </ul>
 *
 * <p>Static server state (dimension keys + positions only, no worlds or entities), cleared by {@link #clearSessionState}
 * ({@code ServerStateReset}); each cloud ends on its own clock and is never saved.
 */
public final class EraOneMk1Smoke {
	/** How high above where it was set off the cloud reaches (and hides you). */
	public static final double HEIGHT = 4.0;
	/** Mobs out to this far that are on a hidden player drop them every tick. */
	public static final double DROP_RANGE = 32.0;
	/** Mobs inside are blinded this long (refreshed every {@link #BLIND_EVERY} ticks). */
	public static final int BLIND_TICKS = 40;
	public static final int BLIND_EVERY = 10;
	/** Smoke density: random spots across the disc each tick (large smoke + campfire smoke), the opening burst's puffs. */
	public static final int PUFFS_PER_TICK = 5;
	public static final int BURST_PUFFS = 40;
	/** The cloud thins out over its last this-many ticks. */
	public static final int FADE_TICKS = 20;
	/**
	 * v0.17.7 (user) Mk IV round 3 Ink Screen: "spawn noticeably more ink" -- the opening squirt (doubled underwater) and the puffs a
	 * tick on land / underwater (were 40 / 5 / 8), each puff a bigger blot of ink.
	 */
	public static final int INK_BURST_PUFFS = 100;
	public static final int INK_PUFFS_PER_TICK = 12;
	public static final int INK_WET_PUFFS_PER_TICK = 18;
	/** v0.17.7 (user) Mk IV round 3: the Smoke Bomb's effect inside the ink ({@code gear.SmokeCloudEntity}): every this-many ticks... */
	public static final int SMOKE_BOMB_EVERY = 3;
	/** ...every mob inside is blinded this long and loses whatever it was after (bosses keep their target, as with the Smoke Bomb). */
	public static final int SMOKE_BOMB_BLIND_TICKS = 60;

	private EraOneMk1Smoke() {
	}

	/** One live cloud. */
	static final class Cloud {
		final UUID owner;
		final ResourceKey<Level> dim;
		final Vec3 centre;
		final double radius;
		final long born;
		final long until;
		final Vec3 wind;
		/** v0.17.7 (user) Mk IV Ink Screen: an ink cloud (black / dark-blue ink instead of smoke; {@code wet} = underwater). */
		final boolean ink;
		final boolean wet;

		Cloud(UUID owner, ResourceKey<Level> dim, Vec3 centre, double radius, long born, long until, Vec3 wind) {
			this(owner, dim, centre, radius, born, until, wind, false, false);
		}

		Cloud(UUID owner, ResourceKey<Level> dim, Vec3 centre, double radius, long born, long until, Vec3 wind, boolean ink, boolean wet) {
			this.owner = owner;
			this.dim = dim;
			this.centre = centre;
			this.radius = radius;
			this.born = born;
			this.until = until;
			this.wind = wind;
			this.ink = ink;
			this.wet = wet;
		}

		boolean contains(Vec3 at) {
			double dx = at.x - centre.x, dz = at.z - centre.z;
			// an underwater ink cloud billows up and down round its centre (a ball, not a ground disc)
			double below = ink && wet ? radius * 0.7 : 1.0;
			double above = ink && wet ? radius : HEIGHT;
			return dx * dx + dz * dz <= radius * radius && at.y >= centre.y - below && at.y <= centre.y + above;
		}
	}

	private static final List<Cloud> CLOUDS = new ArrayList<>();
	private static boolean initialized;

	static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		ServerTickEvents.END_SERVER_TICK.register(EraOneMk1Smoke::serverTick);
	}

	public static void clearSessionState() {
		CLOUDS.clear();
	}

	/** Set a cloud off at {@code centre} for {@code ticks} (the Smoke Screen). */
	static void spawn(ServerPlayer p, Vec3 centre, double radius, int ticks) {
		ServerLevel level = p.serverLevel();
		long now = level.getGameTime();
		double a = level.getRandom().nextDouble() * Math.PI * 2.0;
		Cloud c = new Cloud(p.getUUID(), level.dimension(), centre, radius, now, now + ticks, new Vec3(Math.cos(a), 0, Math.sin(a)).scale(0.035));
		CLOUDS.add(c);
		burst(level, c);
		dropTargets(level, c);
		blind(level, c);
	}

	/**
	 * v0.17.7 (user) Mk IV Ink Screen: an ink cloud with the Smoke Screen's rules ({@link #hidden}: mobs cannot target you or your
	 * squadmates inside it, mobs in it are blinded), drawn as black / dark-blue ink -- underwater a big billowing ball of it.
	 */
	static void spawnInk(ServerPlayer p, Vec3 centre, double radius, int ticks, boolean wet) {
		ServerLevel level = p.serverLevel();
		long now = level.getGameTime();
		double a = level.getRandom().nextDouble() * Math.PI * 2.0;
		Cloud c = new Cloud(p.getUUID(), level.dimension(), centre, radius, now, now + ticks,
				new Vec3(Math.cos(a), 0, Math.sin(a)).scale(wet ? 0.015 : 0.03), true, wet);
		CLOUDS.add(c);
		inkBurst(level, c);
		dropTargets(level, c);
		blind(level, c);
		smokeBomb(level, c);
	}

	/** Gametests: is an ink cloud of {@code p}'s up? */
	public static boolean inkActive(ServerPlayer p) {
		long now = p.level().getGameTime();
		for (Cloud c : CLOUDS) {
			if (c.ink && c.owner.equals(p.getUUID()) && c.until > now) {
				return true;
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ queries

	/**
	 * Is {@code target} hidden in smoke right now -- a player inside a live cloud that is theirs or a squadmate's? Cheap when no
	 * cloud is up (the mixin asks on every {@code setTarget}).
	 */
	public static boolean hidden(LivingEntity target) {
		if (CLOUDS.isEmpty() || !(target instanceof Player player) || !target.isAlive() || target.level().isClientSide()) {
			return false;
		}
		for (Cloud c : CLOUDS) {
			if (hides(c, player)) {
				return true;
			}
		}
		return false;
	}

	private static boolean hides(Cloud c, Player player) {
		Level level = player.level();
		if (c.until <= level.getGameTime() || !c.dim.equals(level.dimension()) || !c.contains(player.position())) {
			return false;
		}
		if (c.owner.equals(player.getUUID())) {
			return true;
		}
		MinecraftServer server = player.getServer();
		return server != null && SquadManager.get(server).sameSquad(c.owner, player.getUUID());
	}

	/** Gametests: is a cloud of {@code p}'s up? */
	public static boolean active(ServerPlayer p) {
		long now = p.level().getGameTime();
		for (Cloud c : CLOUDS) {
			if (c.owner.equals(p.getUUID()) && c.until > now) {
				return true;
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ the tick

	private static void serverTick(MinecraftServer server) {
		if (CLOUDS.isEmpty()) {
			return;
		}
		for (Iterator<Cloud> it = CLOUDS.iterator(); it.hasNext();) {
			Cloud c = it.next();
			ServerLevel level = server.getLevel(c.dim);
			if (level == null || c.until <= level.getGameTime()) {
				it.remove();
				continue;
			}
			tickCloud(level, c);
		}
	}

	/** Gametests: one tick of every cloud right now. */
	public static void tickForTests(MinecraftServer server) {
		serverTick(server);
	}

	private static void tickCloud(ServerLevel level, Cloud c) {
		long now = level.getGameTime();
		long left = c.until - now;
		float fade = left < FADE_TICKS ? left / (float) FADE_TICKS : 1f;
		RandomSource rnd = level.getRandom();
		if (c.ink) {
			tickInk(level, c, now, fade, rnd);
			dropTargets(level, c);
			if (now % BLIND_EVERY == 0) {
				blind(level, c);
			}
			if (now % SMOKE_BOMB_EVERY == 0) {
				smokeBomb(level, c);
			}
			return;
		}
		int puffs = Math.max(1, Math.round(PUFFS_PER_TICK * fade));
		for (int i = 0; i < puffs; i++) {
			Vec3 at = spot(rnd, c, 0.2, 2.6);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 2, 0.45, 0.35, 0.45, 0.008);
			if (i % 2 == 0) {
				level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.4, at.z, 1, 0.4, 0.3, 0.4, 0.004);
			}
		}
		if (now % 2 == 0) {
			for (int i = 0; i < 2; i++) {
				Vec3 at = spot(rnd, c, 0.3, 2.2);
				level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, Math.max(1, Math.round(2 * fade)), 0.5, 0.3, 0.5, 0.004);
			}
		}
		if (now % 5 == 0 && fade >= 1f) {
			Vec3 at = spot(rnd, c, 0.5, 1.5);
			level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, at.x, at.y, at.z, 2, 0.3, 0.2, 0.3, 0.004);
		}
		// wisps drifting off downwind from the edge (count 0 = the offset is the particle's velocity)
		if (now % 2 == 1) {
			Vec3 at = spot(rnd, c, 0.4, 2.8);
			drift(level, ParticleTypes.LARGE_SMOKE, at, c.wind.add(0, 0.012, 0));
			drift(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, spot(rnd, c, 1.0, 3.2), c.wind.scale(0.8).add(0, 0.01, 0));
		}
		// hidden players: every mob on them drops them
		dropTargets(level, c);
		// mobs in the smoke are blinded
		if (now % BLIND_EVERY == 0) {
			blind(level, c);
		}
	}

	/** Mobs inside the cloud are blinded (never the owner, squadmates or pets: {@code IronManComicAccess.around}). */
	private static void blind(ServerLevel level, Cloud c) {
		ServerPlayer owner = level.getServer().getPlayerList().getPlayer(c.owner);
		if (owner == null || owner.level() != level) {
			return;
		}
		for (LivingEntity e : IronManComicAccess.around(owner, c.centre.add(0, 1.0, 0), c.radius + 0.5)) {
			if (e instanceof Mob && c.contains(e.position())) {
				e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLIND_TICKS, 0, false, false, true));
			}
		}
	}

	/**
	 * v0.17.7 (user) Mk IV round 3 ("give it the same effect as the smoke bomb"): inside an ink cloud every mob gets the Smoke Bomb's
	 * treatment ({@code gear.SmokeCloudEntity#blind}) -- blinded and made to lose whatever it was after (goal target, brain attack
	 * memory, anger, the last attacker), not just you and your squad; bosses stay locked on, as with the Smoke Bomb. Never the
	 * owner's squadmates or pets ({@code IronManComicAccess.around}).
	 */
	private static void smokeBomb(ServerLevel level, Cloud c) {
		ServerPlayer owner = level.getServer().getPlayerList().getPlayer(c.owner);
		if (owner == null || owner.level() != level) {
			return;
		}
		for (LivingEntity e : IronManComicAccess.around(owner, c.centre.add(0, 1.0, 0), c.radius + 0.5)) {
			if (e instanceof Mob mob && c.contains(e.position())) {
				com.projecthero.mod.gear.SmokeCloudEntity.blind(mob, SMOKE_BOMB_BLIND_TICKS);
			}
		}
	}

	/** Every mob within {@link #DROP_RANGE} that is on a player this cloud hides drops them. */
	private static void dropTargets(ServerLevel level, Cloud c) {
		for (ServerPlayer pl : level.players()) {
			if (!hides(c, pl)) {
				continue;
			}
			for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(pl.blockPosition()).inflate(DROP_RANGE), Mob::isAlive)) {
				if (mob.getTarget() == pl) {
					mob.setTarget(null);
					mob.getNavigation().stop();
				}
				var brain = mob.getBrain();
				if (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET) && brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == pl) {
					brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
				}
			}
		}
	}

	/** The opening burst: the disc filled in one go. */
	private static void burst(ServerLevel level, Cloud c) {
		RandomSource rnd = level.getRandom();
		for (int i = 0; i < BURST_PUFFS; i++) {
			Vec3 at = spot(rnd, c, 0.1, 2.4);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 2, 0.4, 0.3, 0.4, 0.03);
			if (i % 2 == 0) {
				level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 2, 0.4, 0.3, 0.4, 0.02);
			}
			if (i % 3 == 0) {
				level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.3, at.z, 1, 0.3, 0.2, 0.3, 0.01);
			}
		}
		for (int i = 0; i < 6; i++) {
			Vec3 at = spot(rnd, c, 0.3, 1.0);
			level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, at.x, at.y, at.z, 2, 0.3, 0.2, 0.3, 0.01);
		}
		IronManComicAccess.ring(level, c.centre.add(0, 0.3, 0), c.radius * 0.6, ParticleTypes.LARGE_SMOKE, 24);
		IronManComicAccess.ring(level, c.centre.add(0, 0.3, 0), c.radius, ParticleTypes.CLOUD, 32);
	}

	private static final net.minecraft.core.particles.DustParticleOptions INK_BLACK = new net.minecraft.core.particles.DustParticleOptions(
			new org.joml.Vector3f(0.02f, 0.02f, 0.04f), 2.2f);
	private static final net.minecraft.core.particles.DustParticleOptions INK_BLUE = new net.minecraft.core.particles.DustParticleOptions(
			new org.joml.Vector3f(0.04f, 0.06f, 0.2f), 1.9f);

	/** The ink cloud's opening squirt: the whole cloud at once. */
	private static void inkBurst(ServerLevel level, Cloud c) {
		RandomSource rnd = level.getRandom();
		for (int i = 0; i < INK_BURST_PUFFS * (c.wet ? 2 : 1); i++) { // v0.17.7 round 3: was BURST_PUFFS (40)
			Vec3 at = inkSpot(rnd, c);
			level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 3, 0.4, 0.4, 0.4, 0.08);
			level.sendParticles(i % 2 == 0 ? INK_BLACK : INK_BLUE, at.x, at.y, at.z, 5, 0.45, 0.35, 0.45, 0.0);
		}
		IronManComicAccess.ring(level, c.centre.add(0, 0.6, 0), c.radius, ParticleTypes.SQUID_INK, 60);
		IronManComicAccess.ring(level, c.centre.add(0, 1.4, 0), c.radius * 0.6, ParticleTypes.SQUID_INK, 36);
	}

	/** One tick of an ink cloud: dense black / dark-blue ink puffs filling it (a billowing ball underwater). */
	private static void tickInk(ServerLevel level, Cloud c, long now, float fade, RandomSource rnd) {
		int puffs = Math.max(1, Math.round((c.wet ? INK_WET_PUFFS_PER_TICK : INK_PUFFS_PER_TICK) * fade)); // v0.17.7 round 3: was 8 / 5
		for (int i = 0; i < puffs; i++) {
			Vec3 at = inkSpot(rnd, c);
			level.sendParticles(i % 2 == 0 ? INK_BLACK : INK_BLUE, at.x, at.y, at.z, 5, 0.5, 0.4, 0.5, 0.0);
			level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 1, 0.3, 0.3, 0.3, 0.02); // round 3: every puff (was every other)
		}
		if (!c.wet && now % 3 == 0) {
			Vec3 at = inkSpot(rnd, c);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 1, 0.4, 0.3, 0.4, 0.004);
		}
		if (c.wet && now % 4 == 0) {
			drift(level, ParticleTypes.SQUID_INK, inkSpot(rnd, c), c.wind.add(0, 0.01, 0));
		}
	}

	/** A random point inside the ink cloud (the disc on land, a ball underwater). */
	private static Vec3 inkSpot(RandomSource rnd, Cloud c) {
		if (!c.wet) {
			return spot(rnd, c, 0.2, 2.6);
		}
		double yaw = rnd.nextDouble() * Math.PI * 2;
		double pitch = Math.acos(2 * rnd.nextDouble() - 1);
		double r = Math.cbrt(rnd.nextDouble()) * c.radius;
		return c.centre.add(Math.sin(pitch) * Math.cos(yaw) * r, 1.0 + Math.cos(pitch) * r * 0.8, Math.sin(pitch) * Math.sin(yaw) * r);
	}

	/** A random point in the cloud's disc (uniform over the area), {@code y0..y1} above its centre. */
	private static Vec3 spot(RandomSource rnd, Cloud c, double y0, double y1) {
		double a = rnd.nextDouble() * Math.PI * 2.0;
		double r = Math.sqrt(rnd.nextDouble()) * c.radius;
		return c.centre.add(Math.cos(a) * r, y0 + rnd.nextDouble() * (y1 - y0), Math.sin(a) * r);
	}

	private static void drift(ServerLevel level, ParticleOptions particle, Vec3 at, Vec3 velocity) {
		double speed = velocity.length();
		if (speed < 1.0e-6) {
			return;
		}
		Vec3 dir = velocity.scale(1.0 / speed);
		level.sendParticles(particle, at.x, at.y, at.z, 0, dir.x, dir.y, dir.z, speed);
	}
}
