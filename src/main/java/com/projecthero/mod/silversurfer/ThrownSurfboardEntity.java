package com.projecthero.mod.silversurfer;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.1: G Board Strike -- the Surfer's board thrown as a spinning boomerang. Server-driven: it flies to the first
 * target on his aim (or {@link SilverSurferConfig#BOARD_RANGE} out), chains through up to
 * {@link SilverSurferConfig#BOARD_CHAIN} creatures within {@link SilverSurferConfig#BOARD_CHAIN_RANGE} of each other, then
 * comes back to his hand. Passes through blocks; never saved (a reloaded board just vanishes).
 * <p>v0.18.8: hold G is Board Orbit -- the same entity circles him like a spinning saw for
 * {@link SilverSurferConfig#ORBIT_TICKS}, cutting each creature near it at most once every
 * {@link SilverSurferConfig#ORBIT_HIT_INTERVAL} ticks. The hit times live on the board itself (no static map). User follow-up:
 * no knockback -- creatures near the ring are drawn in to it so they stay in the saw's path (bosses are never pulled).
 */
public class ThrownSurfboardEntity extends Entity {
	private UUID owner;
	private LivingEntity current;
	private Vec3 outPoint;
	private boolean returning;
	private int life;
	private final Set<Integer> hit = new HashSet<>();
	/** v0.18.8: Board Orbit mode (ticks left > 0) and when each creature was last cut. */
	private int orbitLeft;
	private double orbitAngle;
	private final java.util.Map<Integer, Integer> orbitHitAt = new java.util.HashMap<>();

	public ThrownSurfboardEntity(EntityType<? extends ThrownSurfboardEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		setNoGravity(true);
	}

	public void launch(ServerPlayer thrower, LivingEntity first, Vec3 farPoint) {
		this.owner = thrower.getUUID();
		this.current = first;
		this.outPoint = farPoint;
		Vec3 start = thrower.getEyePosition().add(thrower.getLookAngle().scale(0.8)).add(0, -0.4, 0);
		moveTo(start.x, start.y, start.z, thrower.getYRot(), 0f);
	}

	/** v0.18.8: hold G -- circle the thrower instead of flying out. */
	public void orbit(ServerPlayer thrower) {
		this.owner = thrower.getUUID();
		this.orbitLeft = SilverSurferConfig.ORBIT_TICKS;
		this.orbitAngle = Math.toRadians(thrower.getYRot() + 90.0);
		Vec3 at = orbitPoint(thrower);
		moveTo(at.x, at.y, at.z, thrower.getYRot(), 0f);
	}

	public boolean isOrbiting() {
		return orbitLeft > 0;
	}

	public UUID ownerId() {
		return owner;
	}

	private static java.util.List<ThrownSurfboardEntity> orbitsOf(ServerPlayer p) {
		return p.level().getEntitiesOfClass(ThrownSurfboardEntity.class, p.getBoundingBox().inflate(SilverSurferConfig.ORBIT_RADIUS + 4.0),
				b -> b.isOrbiting() && p.getUUID().equals(b.owner) && !b.isRemoved());
	}

	/** v0.18.8: is his board circling him now? */
	public static boolean orbiting(ServerPlayer p) {
		return !orbitsOf(p).isEmpty();
	}

	/** v0.18.8: death / logout / dimension change -- the circling board goes. */
	public static void endOrbit(ServerPlayer p) {
		for (ThrownSurfboardEntity b : orbitsOf(p)) {
			b.discard();
		}
	}

	private Vec3 orbitPoint(ServerPlayer thrower) {
		double r = SilverSurferConfig.ORBIT_RADIUS;
		return thrower.position().add(Math.cos(orbitAngle) * r, thrower.getBbHeight() * 0.5, Math.sin(orbitAngle) * r);
	}

	private void tickOrbit(ServerPlayer thrower, ServerLevel level) {
		if (--orbitLeft <= 0) {
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.ARMOR_EQUIP_ELYTRA.value(), SoundSource.PLAYERS, 0.8f, 1.6f);
			level.sendParticles(SilverSurfer.SILVER_BIG, getX(), getY(), getZ(), 10, 0.4, 0.2, 0.4, 0.0);
			discard();
			return;
		}
		orbitAngle += SilverSurferConfig.ORBIT_SPIN;
		Vec3 at = orbitPoint(thrower);
		Vec3 v = at.subtract(position());
		setDeltaMovement(v);
		setPos(at.x, at.y, at.z);
		// the board's nose leads round the circle
		setYRot((float) (Math.toDegrees(orbitAngle) + 180.0));
		double reach = SilverSurferConfig.ORBIT_RADIUS + SilverSurferConfig.ORBIT_REACH;
		Vec3 c = thrower.position().add(0, thrower.getBbHeight() * 0.5, 0);
		for (LivingEntity e : SilverSurferCombat.within(thrower, c, SilverSurferConfig.ORBIT_PULL_RANGE + 1.0)) {
			Vec3 ec = e.position().add(0, e.getBbHeight() * 0.5, 0);
			double flat = Math.hypot(ec.x - c.x, ec.z - c.z);
			if (Math.abs(ec.y - c.y) > 2.5) {
				continue;
			}
			pullIn(e, c, flat);
			if (flat > reach + e.getBbWidth() * 0.5) {
				continue;
			}
			Integer last = orbitHitAt.get(e.getId());
			if (last != null && tickCount - last < SilverSurferConfig.ORBIT_HIT_INTERVAL) {
				continue;
			}
			orbitHitAt.put(e.getId(), tickCount);
			Vec3 before = e.getDeltaMovement();
			if (SilverSurferCombat.strike(thrower, e, c, SilverSurferConfig.ORBIT_DAMAGE, 0.0, 0.0)) { // no shove: the pull holds them
				// the hurt itself knocks a creature away from the Surfer (vanilla 0.4); undo it so the cut never throws them out
				e.setDeltaMovement(before);
				pullIn(e, c, flat);
				e.hurtMarked = true;
				level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.3f, 2.0f);
			}
		}
		level.sendParticles(SilverSurfer.SILVER, getX(), getY(), getZ(), 3, 0.2, 0.05, 0.2, 0.0);
		level.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 1, 0.1, 0.05, 0.1, 0.0);
		if (tickCount % 3 == 0) {
			level.sendParticles(SilverSurfer.COSMIC, getX(), getY(), getZ(), 2, 0.3, 0.05, 0.3, 0.0);
		}
		if (tickCount % 5 == 0) {
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.4f, 2.0f);
		}
	}

	/**
	 * v0.18.8 (user): draw a creature outside the ring in toward it (gentle, horizontal only). Inside the ring nothing pushes it
	 * out; it only loses its outward drift. Bosses are never pulled.
	 */
	private static void pullIn(LivingEntity e, Vec3 c, double flat) {
		if (SilverSurferCombat.isBoss(e) || flat < 1.0e-3) {
			return;
		}
		double ox = (e.getX() - c.x) / flat, oz = (e.getZ() - c.z) / flat; // outward unit
		Vec3 v = e.getDeltaMovement();
		double outward = v.x * ox + v.z * oz;
		double over = flat - SilverSurferConfig.ORBIT_RADIUS;
		double want = over > 0 ? -Math.min(SilverSurferConfig.ORBIT_PULL, over * 0.3) : 0.0;
		if (outward > want) {
			double fix = want - outward;
			e.setDeltaMovement(v.x + ox * fix, v.y, v.z + oz * fix);
			e.hurtMarked = true;
		}
	}

	public int hits() {
		return hit.size();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		ServerPlayer thrower = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
		if (thrower == null || thrower.level() != level || !thrower.isAlive()
				|| (orbitLeft <= 0 && ++life > SilverSurferConfig.BOARD_MAX_LIFE)) {
			discard();
			return;
		}
		if (orbitLeft > 0) {
			tickOrbit(thrower, level);
			return;
		}
		Vec3 to;
		if (returning) {
			to = thrower.position().add(0, 1.1, 0);
		} else if (current != null) {
			if (!current.isAlive()) {
				current = next(thrower, position());
				if (current == null) {
					returning = true;
				}
				return;
			}
			to = current.position().add(0, current.getBbHeight() * 0.55, 0);
		} else {
			to = outPoint;
		}
		Vec3 d = to.subtract(position());
		double dist = d.length();
		double step = SilverSurferConfig.BOARD_SPEED;
		if (dist <= step + 0.6) {
			setPos(to.x, to.y, to.z);
			arrive(thrower, level);
		} else {
			Vec3 v = d.scale(step / dist);
			setDeltaMovement(v);
			setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
			setYRot((float) (Math.atan2(-v.x, v.z) * 180.0 / Math.PI));
		}
		if (tickCount % 2 == 0) {
			level.sendParticles(SilverSurfer.SILVER, getX(), getY(), getZ(), 2, 0.3, 0.05, 0.3, 0.0);
			level.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 1, 0.2, 0.05, 0.2, 0.0);
		}
		if (tickCount % 6 == 0) {
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.35f, 1.8f);
		}
	}

	private void arrive(ServerPlayer thrower, ServerLevel level) {
		if (returning) {
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.ARMOR_EQUIP_ELYTRA.value(), SoundSource.PLAYERS, 0.8f, 1.6f);
			discard();
			return;
		}
		if (current != null) {
			hit.add(current.getId());
			SilverSurferCombat.strike(thrower, current, position().subtract(getDeltaMovement()), SilverSurferConfig.BOARD_DAMAGE, 0.6, 0.2);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4f, 1.9f);
			current = hit.size() >= SilverSurferConfig.BOARD_CHAIN ? null : next(thrower, position());
			if (current == null) {
				returning = true;
			}
		} else {
			returning = true;
		}
	}

	private LivingEntity next(ServerPlayer thrower, Vec3 from) {
		LivingEntity best = null;
		double bestSq = Double.MAX_VALUE;
		for (LivingEntity e : SilverSurferCombat.within(thrower, from, SilverSurferConfig.BOARD_CHAIN_RANGE)) {
			if (hit.contains(e.getId())) {
				continue;
			}
			double sq = e.distanceToSqr(from);
			if (sq < bestSq) {
				best = e;
				bestSq = sq;
			}
		}
		return best;
	}
}
