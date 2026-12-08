package com.projecthero.mod.gambit.entity;

import com.projecthero.mod.gambit.Gambit;
import com.projecthero.mod.gambit.GambitConfig;
import com.projecthero.mod.gambit.GambitMoves;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: an item Gambit charged and threw. It goes off on whatever it meets; the item is used up. */
public class ChargedItemEntity extends Entity {
	private static final EntityDataAccessor<ItemStack> STACK = SynchedEntityData.defineId(ChargedItemEntity.class, EntityDataSerializers.ITEM_STACK);
	private ServerPlayer owner;

	public ChargedItemEntity(EntityType<?> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public ChargedItemEntity(ServerPlayer owner, Vec3 at, Vec3 velocity, ItemStack stack) {
		this(GambitEntities.ITEM, owner.level());
		this.owner = owner;
		setPos(at);
		setDeltaMovement(velocity);
		entityData.set(STACK, stack);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(STACK, ItemStack.EMPTY);
	}

	public ItemStack stack() {
		return entityData.get(STACK);
	}

	@Override
	public void tick() {
		super.tick();
		Vec3 v = getDeltaMovement();
		if (level().isClientSide()) {
			level().addParticle(Gambit.dust(Gambit.PINK, 1.0f), getX(), getY() + 0.15, getZ(), 0, 0, 0);
		} else {
			if (owner == null || owner.isRemoved() || owner.level() != level()) {
				discard();
				return;
			}
			HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, e -> e != owner && e.isPickable() && !e.isSpectator()
					&& !(e instanceof GambitCardEntity) && !com.projecthero.mod.squad.Squads.sparesFromHarm(owner, e));
			if (hit.getType() != HitResult.Type.MISS || tickCount > GambitConfig.ITEM_LIFE) {
				Vec3 at = hit.getType() == HitResult.Type.MISS ? position() : hit.getLocation().subtract(v.normalize().scale(0.2));
				GambitMoves.blast(owner, at, GambitConfig.ITEM_RADIUS, GambitConfig.ITEM_DAMAGE, null, 0.6);
				discard();
				return;
			}
		}
		setPos(position().add(v));
		setDeltaMovement(v.x * 0.99, v.y * 0.99 - 0.03, v.z * 0.99);
	}

	@Override
	public boolean isAttackable() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
