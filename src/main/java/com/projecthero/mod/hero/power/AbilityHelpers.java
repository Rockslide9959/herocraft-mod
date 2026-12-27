package com.projecthero.mod.hero.power;

import java.util.List;
import java.util.function.Predicate;

import com.projecthero.mod.hero.HeroConfig;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Shared, server-side helpers for experimental ability handlers: raycasting, config-gated damage,
 * knockback, self-launch, particle drawing. Deliberately does not touch any Thor class or state.
 *
 * <p>Everything that can affect other players is gated: {@link #hurt} respects
 * {@link HeroConfig#abilityPvpDamage}, and {@link #applyControl} halves crowd-control durations
 * against players (and skips them entirely if
 * {@link HeroConfig#abilityHardCrowdControlOnPlayers} is off).
 */
public final class AbilityHelpers {
	public static final double DEFAULT_RANGE = 24.0;

	private AbilityHelpers() {
	}

	// ---------------- targeting ----------------

	public static LivingEntity raycastEntity(ServerPlayer player, double range) {
		// v0.16.5 (user: the ice moves missed the Ender Dragon): the dragon is only pickable through its body parts, which
		// are not LivingEntities -- aim at a part and you hit the dragon
		HitResult hit = ProjectileUtil.getHitResultOnViewVector(player,
				e -> e != player && e != player.getVehicle() && e.isPickable() && asLiving(e) != null && !(e instanceof ArmorStand), range);
		return hit instanceof EntityHitResult ehr ? asLiving(ehr.getEntity()) : null;
	}

	/**
	 * The creature an entity hit belongs to: itself if it is alive, the Ender Dragon for one of its body parts (a
	 * projectile or a raycast meets the parts, never the dragon), otherwise null.
	 */
	public static LivingEntity asLiving(Entity e) {
		if (e instanceof LivingEntity le) {
			return le;
		}
		if (e instanceof net.minecraft.world.entity.boss.EnderDragonPart part) {
			return part.parentMob;
		}
		return null;
	}

	public static BlockHitResult raycastBlock(ServerPlayer player, double range) {
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getLookAngle().scale(range));
		return player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
	}

	/** Where the player is aiming: an entity, a block face, or the max-range point. */
	public static Vec3 aimPoint(ServerPlayer player, double range) {
		LivingEntity e = raycastEntity(player, range);
		if (e != null) {
			return e.position().add(0, e.getBbHeight() * 0.5, 0);
		}
		BlockHitResult bhr = raycastBlock(player, range);
		if (bhr.getType() != HitResult.Type.MISS) {
			return bhr.getLocation();
		}
		return player.getEyePosition().add(player.getLookAngle().scale(range));
	}

	public static List<LivingEntity> living(ServerLevel level, Vec3 center, double radius, Predicate<LivingEntity> filter) {
		net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(
				center.x - radius, center.y - radius, center.z - radius,
				center.x + radius, center.y + radius, center.z + radius);
		double r2 = radius * radius;
		return level.getEntitiesOfClass(LivingEntity.class, box,
				e -> e.isAlive() && distanceSqToBox(e, center) <= r2 && filter.test(e));
	}

	/**
	 * Squared distance from {@code center} to the nearest point of the entity's bounding box. Using this
	 * instead of {@code entity.distanceToSqr(center)} (which measures to the feet) is what lets an AoE
	 * ability actually land on a huge boss like the Titan when the blast is centred on its body or on an
	 * aim point rather than exactly on the block it is standing on.
	 */
	public static double distanceSqToBox(Entity e, Vec3 center) {
		// v0.18.7: the box's own distanceToSqr (same number for a plain box), so a hit body -- the Titan's posed body, Way Big's -- counts
		return e.getBoundingBox().distanceToSqr(center);
	}

	/**
	 * Rule 1 ({@link com.projecthero.mod.combat.HeroTargets#canHarm}): everything {@code player}'s deliberate attack
	 * centred on {@code center} may hit -- mobs, animals, villagers, golems and (PvP on) players, but never the
	 * player, their pets/summons or a shielded squadmate.
	 */
	public static List<LivingEntity> enemiesAround(ServerPlayer player, Vec3 center, double radius) {
		return living(level(player), center, radius, e -> com.projecthero.mod.combat.HeroTargets.canHarm(player, e));
	}

	/**
	 * Rule 2 ({@link com.projecthero.mod.combat.HeroTargets#isHostile}): only the threats around {@code center} -- for
	 * auras, automatic picks and huge sweeps that must not wreck farms or villages.
	 */
	public static List<LivingEntity> hostilesAround(ServerPlayer player, Vec3 center, double radius) {
		return living(level(player), center, radius, e -> com.projecthero.mod.combat.HeroTargets.isHostile(player, e));
	}

	// ---------------- damage / control ----------------

	/**
	 * Like {@link #hurt}, but also true for a legitimate player target whose hit was merely swallowed -- a damage
	 * cooldown, a dodge, or another power's cancel-and-reapply damage rules make {@code hurt} return false even
	 * though the ability landed. Callers use it to decide whether to show the ability's particles and knockback,
	 * so hitting a player who has a power looks the same as hitting anything else (v0.12.23).
	 */
	public static boolean hurtLands(ServerPlayer source, LivingEntity target, float amount) {
		if (hurt(source, target, amount)) {
			return true;
		}
		if (!(target instanceof ServerPlayer tp) || !tp.isAlive() || tp == source
				|| tp.isCreative() || tp.isSpectator()) {
			return false;
		}
		net.minecraft.server.MinecraftServer server = source.getServer();
		if (server == null || !server.isPvpAllowed() || !HeroConfig.get().abilityPvpDamage) {
			return false;
		}
		return !com.projecthero.mod.squad.Squads.shields(source, tp);
	}

	public static boolean hurt(ServerPlayer source, LivingEntity target, float amount) {
		return hurt(source, target, source.level().damageSources().playerAttack(source), amount);
	}

	public static boolean hurt(ServerPlayer source, LivingEntity target, DamageSource damageSource, float amount) {
		if (target == source || !target.isAlive()) {
			return false;
		}
		// v0.14.20: the shared floor -- never your own pet/summon, a squadmate's pet, an armour stand or a creative player
		if (!(target instanceof Player) && !com.projecthero.mod.combat.HeroTargets.canHarm(source, target)) {
			return false;
		}
		if (target instanceof Player) {
			if (!HeroConfig.get().abilityPvpDamage
					|| source.getServer() == null || !source.getServer().isPvpAllowed()) {
				return false;
			}
		}
		return target.hurt(damageSource, amount);
	}

	/**
	 * A one-shot burst / ultimate hit that must land its full amount even if the target is still inside
	 * its hit-invulnerability window from a melee swing or another ability a few ticks ago. Only ever
	 * bypasses the window for non-player targets -- against players it behaves exactly like
	 * {@link #hurt}. Never use this from a per-tick channel (flamethrower, freeze beam, crush): those
	 * rely on the window, or their own tick counter, to throttle their DPS.
	 */
	public static boolean hurtBurst(ServerPlayer source, LivingEntity target, float amount) {
		return hurtBurst(source, target, source.level().damageSources().playerAttack(source), amount);
	}

	public static boolean hurtBurst(ServerPlayer source, LivingEntity target, DamageSource damageSource, float amount) {
		if (target == source || !target.isAlive() || target instanceof Player) {
			return hurt(source, target, damageSource, amount);
		}
		if (!com.projecthero.mod.combat.HeroTargets.canHarm(source, target)) {
			return false;
		}
		int savedInv = target.invulnerableTime;
		target.invulnerableTime = 0;
		boolean dealt = target.hurt(damageSource, amount);
		if (!dealt) {
			target.invulnerableTime = savedInv;
		}
		return dealt;
	}

	public static DamageSource fire(ServerPlayer source) {
		return source.level().damageSources().source(DamageTypes.IN_FIRE, source);
	}

	public static DamageSource freeze(ServerPlayer source) {
		return source.level().damageSources().source(DamageTypes.FREEZE, source);
	}

	public static DamageSource kinetic(ServerPlayer source) {
		return source.level().damageSources().source(DamageTypes.PLAYER_ATTACK, source);
	}

	public static void knockbackFrom(LivingEntity target, Vec3 origin, double strength) {
		double dx = target.getX() - origin.x;
		double dz = target.getZ() - origin.z;
		double dist = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
		target.knockback(strength, -dx / dist, -dz / dist);
		target.hurtMarked = true;
	}

	public static void push(LivingEntity target, Vec3 velocity) {
		target.setDeltaMovement(target.getDeltaMovement().add(velocity));
		target.hurtMarked = true;
	}

	/** Slow a target: Slowness III for 7 seconds (softened against players by {@link #applyControl}). */
	public static void slow7s(LivingEntity target) {
		applyControl(target, net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 140, 2);
	}

	/**
	 * A visible aura around the player's whole body, ~4 times a second, to signal an active stance
	 * (fire body, rock armor, aquatic mode, ...). Cheap: call it unconditionally from a toggle tick.
	 */
	public static void modeAura(ServerPlayer player, ParticleOptions particle, int count) {
		if (player.tickCount % 6 != 0) {
			return;
		}
		ServerLevel level = level(player);
		double h = player.getBbHeight();
		level.sendParticles(particle, player.getX(), player.getY() + h * 0.5, player.getZ(),
				count, 0.45, h * 0.5, 0.45, 0.02);
	}

	/** Apply a crowd-control effect, softened against players per config. Returns false if skipped. */
	public static boolean applyControl(LivingEntity target, net.minecraft.core.Holder<MobEffect> effect, int ticks, int amp) {
		if (target instanceof Player) {
			if (!HeroConfig.get().abilityHardCrowdControlOnPlayers) {
				return false;
			}
			ticks = Math.max(10, ticks / 2);
		}
		target.addEffect(new MobEffectInstance(effect, ticks, amp, false, true, true));
		return true;
	}

	// ---------------- self movement ----------------

	public static void launchSelf(ServerPlayer player, Vec3 velocity) {
		player.setDeltaMovement(velocity);
		player.hurtMarked = true;
		player.hasImpulse = true;
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
		player.resetFallDistance();
	}

/**
	 * The launch velocity that carries a player roughly {@code blocks} blocks along the line they are
	 * looking, as a single impulse rather than a held push (v0.12.1); {@code grounded} accounts for floor friction on the first tick. Simulates vanilla airborne
	 * movement (position += v, then gravity 0.08 and 0.98 vertical drag, 0.91 horizontal drag) and
	 * binary-searches the launch speed so the arc lands the requested distance away. A near-level aim
	 * is tilted slightly upward so the player actually leaves the floor instead of scraping along it.
	 */
	public static Vec3 ballisticLaunch(Vec3 look, double blocks, boolean grounded) {
		Vec3 dir = look.normalize();
		double hFrac = Math.max(0.3, Math.sqrt(Math.max(0.0, 1.0 - dir.y * dir.y)));
		double targetH = blocks * hFrac;
		double groundY = Math.min(0.0, blocks * dir.y);
		Vec3 launch = dir;
		if (dir.y > -0.1) {
			launch = new Vec3(dir.x, Math.max(dir.y, 0.22), dir.z).normalize();
		}
		double lo = 0.3;
		double hi = 5.0;
		for (int i = 0; i < 24; i++) {
			double mid = (lo + hi) * 0.5;
			if (ballisticRange(launch, mid, groundY, grounded) < targetH) {
				lo = mid;
			} else {
				hi = mid;
			}
		}
		return launch.scale((lo + hi) * 0.5);
	}

	private static double ballisticRange(Vec3 launch, double speed, double groundY, boolean grounded) {
		double h = Math.sqrt(launch.x * launch.x + launch.z * launch.z) * speed;
		double vy = launch.y * speed;
		double x = 0.0;
		double y = 0.0;
		for (int t = 0; t < 100; t++) {
			x += h;
			y += vy;
			if (y <= groundY && vy < 0.0) {
				break;
			}
			vy = (vy - 0.08) * 0.98;
			// the first tick after a launch from the floor still gets ground friction (0.6 * 0.91)
			h *= (t == 0 && grounded) ? 0.546 : 0.91;
		}
		return x;
	}

	public static void addImpulse(ServerPlayer player, Vec3 velocity) {
		launchSelf(player, player.getDeltaMovement().add(velocity));
	}

	// ---------------- particles / sound ----------------

	public static void line(ServerLevel level, Vec3 a, Vec3 b, ParticleOptions particle, double perBlock) {
		double length = a.distanceTo(b);
		int steps = Math.max(1, (int) (length * perBlock));
		for (int i = 0; i <= steps; i++) {
			Vec3 p = a.lerp(b, (double) i / steps);
			level.sendParticles(particle, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.0);
		}
	}

	public static void burst(ServerLevel level, Vec3 c, ParticleOptions particle, int count, double spread) {
		level.sendParticles(particle, c.x, c.y, c.z, count, spread, spread, spread, 0.05);
	}

	public static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
	}

	public static void sound(ServerPlayer player, net.minecraft.core.Holder<SoundEvent> sound, float volume, float pitch) {
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
	}

	// ---------------- misc ----------------

	public static ServerLevel level(ServerPlayer player) {
		return (ServerLevel) player.level();
	}

	public static boolean canGrief() {
		return HeroConfig.get().abilityTerrainDamage;
	}

	public static Vec3 lookDir(Player player) {
		return player.getLookAngle();
	}

	/**
	 * A point off to the side and slightly below the eyes, roughly where a held item sits in first
	 * person -- offset sideways from the look vector rather than straight down it, so a particle effect
	 * spawned here doesn't land directly in the camera's line of sight. Several Green Lantern effects
	 * used to spawn "at the hand" by placing particles a short distance IN FRONT of the eyes along the
	 * look vector, which in first person put them dead-centre of the screen and blinded the player -- see
	 * v0.11.8, explicit user request ("don't spawn it in front of the players head... make it spawn by
	 * the players hand").
	 */
	public static Vec3 handPosition(Player player) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		Vec3 right = look.cross(new Vec3(0, 1, 0));
		if (right.lengthSqr() < 1.0e-4) {
			right = new Vec3(1, 0, 0);
		} else {
			right = right.normalize();
		}
		return eye.add(look.scale(0.35)).add(right.scale(0.5)).add(0, -0.45, 0);
	}

	public static boolean isValidGrabTarget(Entity target, ServerPlayer grabber) {
		if (!(target instanceof LivingEntity living) || !living.isAlive() || target == grabber) {
			return false;
		}
		if (target instanceof com.projecthero.mod.targetdummy.TargetDummyEntity) {
			return false; // v0.17.5: the Target Dummy stays planted (hit it, don't carry it off)
		}
		if (target instanceof ArmorStand || living.getMaxHealth() > 200.0f) {
			return false; // no armor stands, no bosses (Warden/Ender Dragon/Wither-scale health)
		}
		if (target instanceof com.projecthero.mod.viltrumite.ViltrumiteEntity) {
			return false; // v0.18.11: 150 health now, still too strong to carry off (the Viltrumite power has its own rule)
		}
		if (target instanceof Player) {
			return HeroConfig.get().abilityHardCrowdControlOnPlayers;
		}
		return true;
	}
}
