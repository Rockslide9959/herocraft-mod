package com.projecthero.mod.incursion.machines;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: one of Doom's two machines where it stands: in his laboratory, lying about, or set up. Never an item, never saved ({@link MachineState} is). */
public class MachineEntity extends Entity {
	/** What it is doing: nothing, waiting for the other to be started, running. */
	public static final int QUIET = 0, ARMED = 1, RUNS = 2;
	private static final EntityDataAccessor<Integer> INDEX = SynchedEntityData.defineId(MachineEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> WORK = SynchedEntityData.defineId(MachineEntity.class, EntityDataSerializers.INT);
	/** 0 to 100: how near it is to breaking. */
	private static final EntityDataAccessor<Integer> BREAKS = SynchedEntityData.defineId(MachineEntity.class, EntityDataSerializers.INT);
	/** Client: how bright it glows, 0..1. */
	public float on, onO;

	public MachineEntity(EntityType<? extends MachineEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
		noPhysics = true;
	}

	static MachineEntity create(ServerLevel level, Vec3 at, int index) {
		MachineEntity e = MachineItems.MACHINE.create(level);
		if (e != null) {
			e.entityData.set(INDEX, index);
			e.moveTo(at.x, at.y, at.z, index * 40, 0);
			level.addFreshEntity(e);
		}
		return e;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(INDEX, 0).define(WORK, QUIET).define(BREAKS, 0);
	}

	public int index() {
		return entityData.get(INDEX);
	}

	public int work() {
		return entityData.get(WORK);
	}

	void work(int w) {
		entityData.set(WORK, w);
	}

	public int breaks() {
		return entityData.get(BREAKS);
	}

	void breaks(int b) {
		entityData.set(BREAKS, b);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			onO = on;
			on += ((work() == RUNS ? 1 : work() == ARMED ? 0.45f : 0.12f) - on) * 0.08f;
		}
	}

	@Override
	public InteractionResult interact(Player p, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || p.isSpectator()) {
			return InteractionResult.PASS;
		}
		if (p instanceof ServerPlayer sp) {
			Machines.touched(sp, this);
		}
		return InteractionResult.sidedSuccess(level().isClientSide);
	}

	@Override
	public boolean isPickable() {
		return !isRemoved();
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canBeCollidedWith() {
		return true;
	}

	@Override
	public boolean canUsePortal(boolean b) {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
