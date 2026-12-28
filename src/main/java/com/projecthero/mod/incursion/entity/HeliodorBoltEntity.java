package com.projecthero.mod.incursion.entity;

import java.util.UUID;

import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.event.boss.BossTargets;
import com.projecthero.mod.incursion.IncursionItems;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: Heliodor's scarlet bolt: slow enough to walk out of, turns a little after its target. Never saved, touches no block. */
public class HeliodorBoltEntity extends Entity {
	private static final double SPEED = 0.8;
	public static final int SCARLET_BOLT = 0, GREEN_BOLT = 1, BLUE_BOLT = 2;
	private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> COLOUR = SynchedEntityData.defineId(HeliodorBoltEntity.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
	private UUID owner, target;
	private float damage = 6;

	public HeliodorBoltEntity(EntityType<? extends HeliodorBoltEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	static void shoot(ServerLevel level, LivingEntity by, Vec3 from, LivingEntity at) {
		shoot(level, by, from, at, SCARLET_BOLT, 6);
	}

	static void shoot(ServerLevel level, LivingEntity by, Vec3 from, LivingEntity at, int colour, float damage) {
		HeliodorBoltEntity b = IncursionItems.BOLT.create(level);
		if (b == null) {
			return;
		}
		b.owner = by.getUUID();
		b.damage = damage;
		b.entityData.set(COLOUR, colour);
		b.target = at.getUUID();
		b.moveTo(from.x, from.y, from.z);
		b.setDeltaMovement(at.position().add(0, at.getBbHeight() * 0.55, 0).subtract(from).normalize().scale(SPEED));
		level.addFreshEntity(b);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(COLOUR, SCARLET_BOLT);
	}

	public int colour() {
		return entityData.get(COLOUR);
	}

	@Override
	public void tick() {
		super.tick();
		Vec3 from = position(), v = getDeltaMovement();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (tickCount > 90) {
			discard();
			return;
		}
		if (tickCount < 30 && target != null && level.getEntity(target) instanceof LivingEntity t && t.isAlive()) {
			Vec3 want = t.position().add(0, t.getBbHeight() * 0.55, 0).subtract(from).normalize().scale(SPEED);
			v = v.lerp(want, 0.05).normalize().scale(SPEED);
			setDeltaMovement(v);
		}
		Vec3 to = from.add(v);
		HitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (block.getType() != HitResult.Type.MISS) {
			to = block.getLocation();
		}
		Entity by = owner == null ? null : level.getEntity(owner);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(0.6), e -> BossTargets.isVictim(by, e))) {
			AABB box = e.getBoundingBox().inflate(0.3);
			if (box.contains(from) || box.clip(from, to).isPresent()) {
				HeliodorEntity.strike(e, damageSources().indirectMagic(this, by), damage);
				burst(level, e.position().add(0, e.getBbHeight() * 0.5, 0));
				return;
			}
		}
		setPos(to);
		if (block.getType() != HitResult.Type.MISS) {
			burst(level, to);
		}
	}

	private void burst(ServerLevel level, Vec3 at) {
		DoomFx.forced(level, colour() == GREEN_BOLT ? DoomFx.GREEN : colour() == BLUE_BOLT ? AmethystEntity.BLUE : HeliodorEntity.SCARLET, at, 14, 0.2, 0.05);
		DoomFx.sound(level, at, SoundEvents.FIRECHARGE_USE, 0.5f, 1.6f);
		discard();
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
