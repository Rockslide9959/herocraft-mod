package com.projecthero.mod.incursion.other;

import java.util.UUID;

import com.projecthero.mod.doctordoom.DoomFx;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: what the Superior Spider-Man shoots and leaves lying about: a web shot, a web bomb, a net, and a trip mine (one blow tears it). Never saved. */
public class SuperiorWebEntity extends Entity {
	public static final int SHOT = 0, BOMB = 1, NET = 2, MINE = 3;
	public static final int MINE_LIFE = 400, MINE_READY = 20;
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(SuperiorWebEntity.class, EntityDataSerializers.INT);
	private UUID owner;
	private float damage;

	public SuperiorWebEntity(EntityType<? extends SuperiorWebEntity> type, Level level) {
		super(type, level);
	}

	static SuperiorWebEntity shoot(ServerLevel level, SuperiorEntity by, int kind, Vec3 from, Vec3 velocity, float damage) {
		SuperiorWebEntity w = OtherItems.WEB.create(level);
		if (w == null) {
			return null;
		}
		w.entityData.set(KIND, kind);
		w.owner = by.getUUID();
		w.damage = damage;
		w.moveTo(from.x, from.y, from.z, 0, 0);
		w.setDeltaMovement(velocity);
		level.addFreshEntity(w);
		return w;
	}

	public int kind() {
		return entityData.get(KIND);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(KIND, SHOT);
	}

	@Override
	public void tick() {
		super.tick();
		Vec3 v = getDeltaMovement();
		if (kind() == MINE) {
			if (level() instanceof ServerLevel level) {
				mine(level);
			}
			return;
		}
		if (!(level() instanceof ServerLevel level)) {
			setPos(position().add(v));
			return;
		}
		SuperiorEntity by = owner == null ? null : level.getEntity(owner) instanceof SuperiorEntity s ? s : null;
		if (by == null || tickCount > 60) {
			discard();
			return;
		}
		Vec3 to = position().add(v);
		BlockHitResult wall = level.clip(new ClipContext(position(), to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (wall.getType() != HitResult.Type.MISS) {
			to = wall.getLocation();
		}
		LivingEntity hit = null;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(position(), to).inflate(0.6), by::harms)) {
			if (e.getBoundingBox().inflate(0.35).clip(position(), to).isPresent() || e.getBoundingBox().inflate(0.35).contains(position())) {
				hit = hit == null || e.distanceToSqr(this) < hit.distanceToSqr(this) ? e : hit;
			}
		}
		setPos(to);
		if (hit != null) {
			lands(level, by, hit);
		} else if (wall.getType() != HitResult.Type.MISS) {
			lands(level, by, null);
		} else if (kind() == BOMB) {
			setDeltaMovement(v.add(0, -0.045, 0));
		}
	}

	private void lands(ServerLevel level, SuperiorEntity by, LivingEntity hit) {
		if (kind() == BOMB) {
			DoomFx.sound(level, position(), SoundEvents.COBWEB_PLACE, 2, 0.5f);
			DoomFx.forced(level, ParticleTypes.CLOUD, position(), 40, 1.6, 0.08);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3.4), by::harms)) {
				by.strike(e, damage);
				e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 3));
			}
		} else if (hit != null) {
			if (kind() == NET && hit instanceof ServerPlayer p && !p.isBlocking() && WebTrap.wrap(p, () -> by.reels(p))) {
				discard();
				return;
			}
			by.strike(hit, damage);
			hit.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, kind() == NET ? 80 : 30, kind() == NET ? 4 : 1));
			DoomFx.sound(level, position(), SoundEvents.COBWEB_BREAK, 1, 1.3f);
		}
		discard();
	}

	private void mine(ServerLevel level) {
		SuperiorEntity by = owner == null ? null : level.getEntity(owner) instanceof SuperiorEntity s ? s : null;
		if (by == null || tickCount > MINE_LIFE) {
			discard();
			return;
		}
		if (tickCount < MINE_READY || tickCount % 2 != 0) {
			return;
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1.1, 0.5, 1.1), by::harms)) {
			by.strike(e, damage);
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 4));
			DoomFx.sound(level, position(), SoundEvents.TRIPWIRE_CLICK_ON, 2, 0.8f);
			DoomFx.sound(level, position(), SoundEvents.COBWEB_PLACE, 1.5f, 0.8f);
			discard();
			return;
		}
	}

	@Override
	public boolean isPickable() {
		return kind() == MINE;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (kind() == MINE && !level().isClientSide && source.getEntity() != null && !(source.getEntity() instanceof SuperiorEntity)) {
			DoomFx.sound((ServerLevel) level(), position(), SoundEvents.COBWEB_BREAK, 1.4f, 1);
			discard();
			return true;
		}
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
