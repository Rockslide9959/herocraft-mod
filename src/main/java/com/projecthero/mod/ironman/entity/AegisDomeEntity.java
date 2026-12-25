package com.projecthero.mod.ironman.entity;

import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the Mk XI Sentinel's Aegis Dome. Stands where it was raised: enemy shots stop on it, enemies inside are pushed out, and a
 * hit on anyone friendly inside that comes from an enemy outside lands on the dome instead. Its owner's side walks and shoots through.
 * It has its own hit points and a time limit; it is never saved.
 */
public class AegisDomeEntity extends Entity {
	private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(AegisDomeEntity.class, EntityDataSerializers.FLOAT);
	/** Hit points left, 0..1. */
	private static final EntityDataAccessor<Float> HEALTH = SynchedEntityData.defineId(AegisDomeEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(AegisDomeEntity.class, EntityDataSerializers.INT);
	private static final float MAX_RADIUS = 8f;
	private static final double PUSH = 0.55;
	/** What a shot that isn't an arrow takes off the dome. */
	private static final float SHOT_DAMAGE = 12f;
	private static final ResourceLocation DOME_PHASE = ProjectHeroMod.id("aegis_dome");

	private UUID owner;
	private float hp = 1f;
	private float maxHp = 1f;

	public AegisDomeEntity(EntityType<? extends AegisDomeEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/** Before the suits' own damage rules, so a hit the dome takes costs the wearer no integrity either. */
	public static void initialize() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.addPhaseOrdering(DOME_PHASE, Event.DEFAULT_PHASE);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(DOME_PHASE, (victim, source, amount) -> !absorb(victim, source, amount) && !BarrierEntity.absorb(victim, source, amount));
	}

	public static AegisDomeEntity raise(ServerPlayer owner, Vec3 at, float radius, float hp, int ticks) {
		ServerLevel level = owner.serverLevel();
		AegisDomeEntity d = new AegisDomeEntity(IronManEntityTypes.AEGIS_DOME, level);
		d.owner = owner.getUUID();
		d.hp = hp;
		d.maxHp = hp;
		d.getEntityData().set(RADIUS, radius);
		d.getEntityData().set(HEALTH, 1f);
		d.getEntityData().set(LIFE, ticks);
		d.setPos(at.x, at.y, at.z);
		level.addFreshEntity(d);
		EraOneMk34Access.ring(level, at.add(0, 0.2, 0), radius, IronManArmoury.SHIELD_STYLE.dustBig(), 60);
		IronManSounds.play(d, IronManSounds.SHIELD_UP, 1.3f, 0.7f);
		return d;
	}

	/** Takes a hit meant for someone friendly inside a dome when it comes from an enemy outside it. */
	private static boolean absorb(LivingEntity victim, DamageSource source, float amount) {
		Entity attacker = source.getEntity();
		if (attacker == null || attacker == victim || amount <= 0f || victim.level().isClientSide()) {
			return false;
		}
		for (AegisDomeEntity d : victim.level().getEntitiesOfClass(AegisDomeEntity.class, victim.getBoundingBox().inflate(MAX_RADIUS))) {
			if (d.isAlive() && d.contains(victim.position().add(0, 0.5, 0)) && !d.contains(attacker.position().add(0, 0.5, 0))
					&& d.enemy(attacker) && !d.enemy(victim)) {
				d.damage(amount, attacker.getEyePosition());
				return true;
			}
		}
		return false;
	}

	public boolean contains(Vec3 at) {
		return at.distanceToSqr(position()) < radius() * radius();
	}

	private boolean enemy(Entity e) {
		ServerPlayer p = ownerPlayer();
		return p != null ? HeroTargets.isHostile(p, e) : e instanceof net.minecraft.world.entity.monster.Enemy;
	}

	private ServerPlayer ownerPlayer() {
		return owner != null && level().getPlayerByUUID(owner) instanceof ServerPlayer p ? p : null;
	}

	public float radius() {
		return getEntityData().get(RADIUS);
	}

	/** Hit points left as a share. */
	public float health() {
		return getEntityData().get(HEALTH);
	}

	public float hitPoints() {
		return hp;
	}

	public int life() {
		return getEntityData().get(LIFE);
	}

	/** Takes {@code amount} off the dome, with a flash where the shot met it. */
	public void damage(float amount, Vec3 from) {
		hp = Math.max(0f, hp - amount);
		getEntityData().set(HEALTH, hp / maxHp);
		ServerLevel level = (ServerLevel) level();
		Vec3 dir = from.subtract(position());
		Vec3 at = position().add(dir.lengthSqr() < 1.0e-4 ? new Vec3(0, radius(), 0) : dir.normalize().scale(radius()));
		level.sendParticles(IronManArmoury.SHIELD_STYLE.dustBig(), at.x, at.y, at.z, 10, 0.25, 0.25, 0.25, 0.02);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.1);
		IronManSounds.play(this, IronManSounds.SHIELD_DEFLECT, 0.7f, 1.0f);
		if (hp <= 0f) {
			BarrierEntity.shatter(level, position(), 0f, radius(), 0f, false);
			drop();
		}
	}

	private void drop() {
		EraOneMk34Access.ring((ServerLevel) level(), position().add(0, 0.3, 0), radius(), IronManArmoury.SHIELD_STYLE.dust(), 50);
		IronManSounds.play(this, IronManSounds.SHIELD_DOWN, 1.1f, 0.8f);
		discard();
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			return;
		}
		if (tickCount >= life()) {
			drop();
			return;
		}
		double r = radius();
		AABB box = AABB.ofSize(position(), r * 2, r * 2, r * 2);
		for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && contains(e.position()) && enemy(e))) {
			if (!EraOneMk5Moves.boss(e)) {
				Vec3 out = e.position().subtract(position()).multiply(1, 0, 1);
				out = out.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : out.normalize();
				e.setDeltaMovement(out.x * PUSH, Math.max(e.getDeltaMovement().y, e.onGround() ? 0.12 : -0.2), out.z * PUSH);
				e.hurtMarked = true;
			}
		}
		for (Projectile shot : level().getEntitiesOfClass(Projectile.class, box.inflate(4), s -> !s.isRemoved())) {
			Entity shooter = shot.getOwner();
			if (shooter == null || !enemy(shooter) || contains(shooter.position().add(0, 0.5, 0))) {
				continue;
			}
			Vec3 move = shot.getDeltaMovement();
			if (contains(shot.position()) || contains(shot.position().add(move)) || contains(shot.position().add(move.scale(0.5)))) {
				if (shot instanceof AbstractArrow arrow && move.lengthSqr() < 0.01) {
					continue; // stuck in the ground already
				}
				float dmg = shot instanceof AbstractArrow arrow ? (float) (arrow.getBaseDamage() * move.length()) : SHOT_DAMAGE;
				Vec3 at = shot.position();
				shot.discard();
				damage(Math.max(1f, Math.min(60f, dmg)), at);
				if (isRemoved()) {
					return;
				}
			}
		}
		if (tickCount % 40 == 0) {
			IronManSounds.play(this, IronManSounds.SHIELD_HUM, 0.5f, 0.8f);
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(RADIUS, 7f);
		builder.define(HEALTH, 1f);
		builder.define(LIFE, 240);
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return AABB.ofSize(position(), radius() * 2, radius() * 2, radius() * 2);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 128 * 128;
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
