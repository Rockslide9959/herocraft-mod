package com.projecthero.mod.space.mars.rover;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HasCustomInventoryScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** v0.18.2: the Mars Rover's body, wreck or running ({@link RoverData} is what is remembered, its storage included). */
public class MarsRoverEntity extends RoverVehicle implements HasCustomInventoryScreen {
	private static final EntityDataAccessor<Integer> FIXED = SynchedEntityData.defineId(MarsRoverEntity.class, EntityDataSerializers.INT);

	private int epoch;
	private boolean ready;
	/** Client: its motor's loop. */
	public Object motorSound;

	public MarsRoverEntity(EntityType<? extends MarsRoverEntity> type, Level level) {
		super(type, level);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(FIXED, Rovers.ALL_FIXED);
	}

	public boolean has(Rovers.Fix f) {
		return (entityData.get(FIXED) & f.bit()) != 0;
	}

	@Override
	public boolean drivable() {
		return entityData.get(FIXED) == Rovers.ALL_FIXED;
	}

	@Override
	protected boolean canBoard(Entity e) {
		return e instanceof Player && super.canBoard(e);
	}

	/** This rover's record (server). */
	public RoverData.Record rec() {
		return RoverData.get(getServer()).get(getUUID());
	}

	/** Takes the record's state. */
	void load(RoverData.Record r) {
		ready = true;
		epoch = r.epoch;
		entityData.set(FIXED, r.fixed);
	}

	@Override
	public void tick() {
		if (level() instanceof ServerLevel server && !check(server)) {
			return;
		}
		super.tick();
	}

	/** False when this body is gone. */
	private boolean check(ServerLevel server) {
		RoverData data = RoverData.get(server.getServer());
		RoverData.Record r = data.get(getUUID());
		if (r == null) {
			if (epoch > 0) {
				discard();
				return false;
			}
			r = data.create(getUUID()); // summoned by a command: adopt it
			r.fixed = Rovers.ALL_FIXED;
			r.dim = server.dimension();
			r.pos = position();
			r.safe = blockPosition();
			epoch = r.epoch;
		}
		if (epoch < r.epoch || r.dim != server.dimension()) {
			discard();
			return false;
		}
		if (!ready) {
			load(r);
		}
		if (tickCount % 10 == 0) {
			if (!r.pos.equals(position()) || r.yaw != getYRot()) {
				remember(r);
			}
			if (isVehicle()) {
				r.used = server.getGameTime();
			}
		}
		return true;
	}

	private void remember(RoverData.Record r) {
		r.pos = position();
		r.yaw = getYRot();
		BlockPos under = BlockPos.containing(getX(), getY() - 0.5, getZ());
		if (!level().getBlockState(under).getCollisionShape(level(), under).isEmpty()) {
			r.safe = under.above();
		}
		RoverData.get(getServer()).setDirty();
	}

	/** Unloading with its chunk: the record keeps where it stood. */
	@Override
	public void remove(RemovalReason reason) {
		if (!level().isClientSide && !isRemoved() && !reason.shouldDestroy()) {
			RoverData.Record r = rec();
			if (r != null && epoch == r.epoch && r.dim == level().dimension()) {
				r.pos = position();
				r.yaw = getYRot();
				RoverData.get(getServer()).setDirty();
			}
		}
		super.remove(reason);
	}

	/** Out of the bottom of the world: back on the last firm ground, crew and all. */
	@Override
	protected void onBelowWorld() {
		if (level() instanceof ServerLevel server) {
			RoverData.Record r = rec();
			if (r == null) {
				discard();
			} else {
				Rovers.rescue(server, this, r);
			}
		}
	}

	/** {@code /kill} really removes it, but never what is inside. */
	@Override
	public void kill() {
		if (!level().isClientSide) {
			RoverData.Record r = rec();
			if (r != null) {
				Containers.dropContents(level(), this, r.items);
				RoverData.get(getServer()).remove(getUUID());
			}
		}
		super.kill();
	}

	// ---------------------------------------------------------------- hands

	@Override
	public InteractionResult interact(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || player.getVehicle() == this) {
			return InteractionResult.PASS;
		}
		if (!(player instanceof ServerPlayer p)) {
			return InteractionResult.SUCCESS;
		}
		RoverData.Record r = rec();
		if (r == null) {
			return InteractionResult.PASS;
		}
		if (!r.running()) {
			Rovers.repair(p, this, r, p.getItemInHand(hand));
			return InteractionResult.SUCCESS;
		}
		if (p.isSecondaryUseActive()) {
			open(p, r);
			return InteractionResult.SUCCESS;
		}
		String no = getPassengers().size() >= seats() ? "full" : !canBoard(p) ? "too_big"
				: Rovers.mayUse(p, r) || getPassengers().stream().anyMatch(c -> c instanceof ServerPlayer s && Rovers.mayUse(s, r)) ? null : "not_yours";
		if (no != null) {
			Rovers.say(p, ChatFormatting.RED, no);
			return InteractionResult.SUCCESS;
		}
		p.stopRiding();
		if (p.startRiding(this)) {
			level().playSound(null, this, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.NEUTRAL, 1, 0.9f);
		}
		return InteractionResult.SUCCESS;
	}

	private void open(ServerPlayer p, RoverData.Record r) {
		if (!Rovers.mayUse(p, r)) {
			Rovers.say(p, ChatFormatting.RED, "not_yours");
			return;
		}
		p.openMenu(new SimpleMenuProvider((id, inv, who) -> ChestMenu.threeRows(id, inv, new Storage(r)), Component.translatable("projecthero.rover.storage")));
	}

	/** The inventory key, in a seat. */
	@Override
	public void openCustomInventoryScreen(Player player) {
		RoverData.Record r = player instanceof ServerPlayer ? rec() : null;
		if (r != null) {
			open((ServerPlayer) player, r);
		}
	}

	/** The record's items, open only while this body is the rover and you are at it. */
	private final class Storage implements Container {
		private final RoverData.Record r;

		Storage(RoverData.Record r) {
			this.r = r;
		}

		@Override
		public boolean stillValid(Player p) {
			return !isRemoved() && rec() == r && (p.getVehicle() == MarsRoverEntity.this || p.level() == level() && p.distanceToSqr(MarsRoverEntity.this) < 64);
		}

		@Override
		public void startOpen(Player p) {
			level().playSound(null, MarsRoverEntity.this, SoundEvents.BARREL_OPEN, SoundSource.NEUTRAL, 0.6f, 1.1f);
		}

		@Override
		public void stopOpen(Player p) {
			level().playSound(null, MarsRoverEntity.this, SoundEvents.BARREL_CLOSE, SoundSource.NEUTRAL, 0.6f, 1.1f);
		}

		@Override
		public int getContainerSize() {
			return r.items.getContainerSize();
		}

		@Override
		public boolean isEmpty() {
			return r.items.isEmpty();
		}

		@Override
		public ItemStack getItem(int i) {
			return r.items.getItem(i);
		}

		@Override
		public ItemStack removeItem(int i, int n) {
			return r.items.removeItem(i, n);
		}

		@Override
		public ItemStack removeItemNoUpdate(int i) {
			return r.items.removeItemNoUpdate(i);
		}

		@Override
		public void setItem(int i, ItemStack s) {
			r.items.setItem(i, s);
		}

		@Override
		public void setChanged() {
			r.items.setChanged();
		}

		@Override
		public void clearContent() {
			r.items.clearContent();
		}
	}

	@Override
	public ItemStack getPickResult() {
		return new ItemStack(Rovers.BEACON);
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag c) {
		c.putInt("Epoch", epoch);
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag c) {
		epoch = c.getInt("Epoch");
	}
}
