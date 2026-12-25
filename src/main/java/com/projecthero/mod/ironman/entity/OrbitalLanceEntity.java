package com.projecthero.mod.ironman.entity;

import java.util.UUID;

import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.era1.EraThreeStarbound;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the Mk XIII Starbound's Orbital Lance. A beam from the sky that burns where it stands and creeps after its owner's aim, never
 * under a roof. It breaks no blocks and is never saved.
 */
public class OrbitalLanceEntity extends Entity {
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(OrbitalLanceEntity.class, EntityDataSerializers.INT);
	public static final double HEIGHT = 90.0;

	private UUID owner;

	public OrbitalLanceEntity(EntityType<? extends OrbitalLanceEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	public static OrbitalLanceEntity call(ServerPlayer owner, Vec3 at) {
		OrbitalLanceEntity l = new OrbitalLanceEntity(IronManEntityTypes.ORBITAL_LANCE, owner.serverLevel());
		l.owner = owner.getUUID();
		l.getEntityData().set(OWNER, owner.getId());
		l.setPos(at.x, at.y, at.z);
		owner.serverLevel().addFreshEntity(l);
		return l;
	}

	/** The entity id of whoever called it (the renderer hides the beam while it is locked in a clash). */
	public int ownerEntityId() {
		return getEntityData().get(OWNER);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			return;
		}
		ServerLevel level = (ServerLevel) level();
		if (tickCount > EraThreeStarbound.LANCE_TICKS || !(level.getPlayerByUUID(owner) instanceof ServerPlayer p) || !p.isAlive() || !EraThreeStarbound.suited(p)) {
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.4f, 1.4f);
			discard();
			return;
		}
		Vec3 aim = EraThreeStarbound.lanceSpot(p);
		Vec3 to = aim == null ? Vec3.ZERO : aim.subtract(position());
		if (to.lengthSqr() > 0.01) {
			Vec3 next = position().add(to.length() <= EraThreeStarbound.LANCE_SPEED ? to : to.normalize().scale(EraThreeStarbound.LANCE_SPEED));
			// over the ground on its way, and never in under a roof
			next = EraOneMk34Access.groundAt(p, next.add(0, 1.5, 0));
			if (EraThreeStarbound.skyOver(level, next)) {
				setPos(next.x, next.y, next.z);
			}
		}
		Vec3 c = position();
		BeamClash.report(p, c.add(0, HEIGHT, 0), new Vec3(0, -1, 0), HEIGHT, 2.0f, 0xBFD8FF);
		double r = EraThreeStarbound.LANCE_RADIUS;
		if (tickCount % EraThreeStarbound.LANCE_HIT_EVERY == 0) {
			AABB column = new AABB(c.x - r - 1, c.y - 3, c.z - r - 1, c.x + r + 1, c.y + 24, c.z + r + 1); // fliers in the beam too
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, column, e -> e.isAlive() && com.projecthero.mod.combat.HeroTargets.canHarm(p, e))) {
				if (e.position().subtract(c).multiply(1, 0, 1).length() <= r + e.getBbWidth() / 2) {
					EraOneMk34Access.hit(p, e, EraThreeStarbound.LANCE_DAMAGE);
				}
			}
			level.playSound(null, c.x, c.y, c.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.6f, 0.6f);
		}
		if (tickCount % 2 == 0) {
			level.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 0.3, c.z, 6, r * 0.5, 0.2, r * 0.5, 0.08);
			level.sendParticles(ParticleTypes.LAVA, c.x, c.y + 0.2, c.z, 1, r * 0.4, 0.1, r * 0.4, 0);
			EraOneMk34Access.ring(level, c.add(0, 0.15, 0), r, ParticleTypes.ELECTRIC_SPARK, 18);
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(OWNER, -1);
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return AABB.ofSize(position().add(0, HEIGHT / 2, 0), 8, HEIGHT, 8);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 192 * 192;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
