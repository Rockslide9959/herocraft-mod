package com.projecthero.mod.space.filler;

import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.item.OxygenTankItem;
import com.projecthero.mod.space.oxygen.SpaceOxygen;
import com.projecthero.mod.space.village.MoonVillages;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.2: the Oxygen Filler's insides. Slots 0-3 hold tanks, slot 4 the fuel. The pump puts {@link #PUMP} ticks of air a tick into
 * the store (a tank's worth in 24 s) and the store fills the tanks one after another.
 *
 * <ul>
 *   <li>Redstone dust pumps one tank of air, coal or charcoal four (blocks nine times that). Both need air round the machine.</li>
 *   <li>Cryo Ice, Frozen Methane and Helium-3 Canisters hold a tank of oxygen each and work anywhere.</li>
 *   <li>Fuel is only used while the pump runs, and the pump stops when the store is full.</li>
 * </ul>
 */
public class OxygenFillerBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer {
	public static final int TANKS = 4, FUEL = 4;
	public static final int PUMP = 10, POUR = 80;
	public static final int STORE = OxygenTankItem.CAPACITY * 3;
	/** {@link #status} values. */
	public static final int FULL = 0, PUMPING = 1, NO_FUEL = 2, NO_AIR = 3;

	private static final int[] ALL_SLOTS = { 0, 1, 2, 3, 4 }, TANK_SLOTS = { 0, 1, 2, 3 };

	private NonNullList<ItemStack> items = NonNullList.withSize(5, ItemStack.EMPTY);
	private int store, power, ice, status = NO_FUEL, linger, age;
	private boolean air, dirty;

	/** Client only, for the renderer: the fan's and the needle's eased state. */
	public float spin, spinO, speed, needle, needleO;

	private final ContainerData data = new ContainerData() {
		@Override
		public int get(int i) {
			return switch (i) {
				case 0 -> store;
				case 1 -> (power + ice) / (OxygenTankItem.CAPACITY / 10);
				default -> status;
			};
		}

		@Override
		public void set(int i, int v) {
		}

		@Override
		public int getCount() {
			return 3;
		}
	};

	public OxygenFillerBlockEntity(BlockPos pos, BlockState state) {
		super(OxygenFiller.BLOCK_ENTITY, pos, state);
	}

	/** Ticks of air pumped by a fuel that needs air round the machine. */
	public static int powerOf(ItemStack s) {
		int tanks = s.is(Items.REDSTONE) ? 1 : s.is(Items.REDSTONE_BLOCK) ? 9 : s.is(Items.COAL) || s.is(Items.CHARCOAL) ? 4 : s.is(Items.COAL_BLOCK) ? 36 : 0;
		return tanks * OxygenTankItem.CAPACITY;
	}

	/** Ticks of air held by a fuel that works anywhere. */
	public static int iceOf(ItemStack s) {
		return s.is(SpaceBlocks.CRYO_ICE.asItem()) || s.is(SpaceBlocks.FROZEN_METHANE.asItem()) || s.is(SpaceItems.HELIUM3_CANISTER) ? OxygenTankItem.CAPACITY : 0;
	}

	public static boolean isFuel(ItemStack s) {
		return powerOf(s) > 0 || iceOf(s) > 0;
	}

	public int store() {
		return store;
	}

	public int status() {
		return status;
	}

	/** Takes air out of the store (a suited player filling up). */
	public void take(int amount) {
		store = Math.max(0, store - amount);
		dirty = true;
		setChanged();
	}

	/** 0 with no tanks, 15 when every tank in it is full. */
	public int signal() {
		int n = 0;
		long sum = 0;
		for (int i = 0; i < TANKS; i++) {
			if (!items.get(i).isEmpty()) {
				n++;
				sum += OxygenTankItem.charge(items.get(i));
			}
		}
		return n == 0 ? 0 : 1 + (int) (14 * sum / ((long) n * OxygenTankItem.CAPACITY));
	}

	static boolean airAt(Level level, BlockPos pos) {
		return SpaceDimensions.airThinness(level.dimension(), pos.getY()) < SpaceOxygen.TANK_THRESHOLD
				|| level instanceof ServerLevel s && (MoonVillages.hasAir(s, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)
				|| com.projecthero.mod.space.mars.city.MarsCities.hasAir(s, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, OxygenFillerBlockEntity be) {
		if (be.age++ % 20 == 0) {
			be.air = airAt(level, pos);
		}
		be.step(be.air);
		boolean lit = be.linger > 0;
		if (lit != state.getValue(OxygenFillerBlock.LIT)) {
			level.setBlock(pos, state.setValue(OxygenFillerBlock.LIT, lit), Block.UPDATE_ALL);
			be.dirty = true;
		}
		if (lit && be.age % 40 == 0) {
			level.playSound(null, pos, OxygenFiller.PUMP_SOUND, SoundSource.BLOCKS, 0.45f, 1f);
		}
		if (be.dirty && be.age % 5 == 0) {
			be.dirty = false;
			be.setChanged();
			level.sendBlockUpdated(pos, be.getBlockState(), be.getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	/** One tick of work; {@code air}: there is air round the machine. */
	public void step(boolean air) {
		// the store fills the tanks, one at a time
		for (int i = 0; i < TANKS && store > 0; i++) {
			ItemStack t = items.get(i);
			int need = t.isEmpty() ? 0 : OxygenTankItem.CAPACITY - OxygenTankItem.charge(t);
			if (need > 0) {
				int n = Math.min(Math.min(POUR, need), store);
				OxygenTankItem.setCharge(t, OxygenTankItem.charge(t) + n);
				store -= n;
				dirty = true;
				if (n == need && level != null) {
					level.playSound(null, worldPosition, OxygenFiller.HISS, SoundSource.BLOCKS, 0.4f, 1.3f);
				}
				break;
			}
		}
		// the pump fills the store
		int room = STORE - store;
		if (room <= 0) {
			status = FULL;
			linger = Math.max(0, linger - 1);
			return;
		}
		if (ice <= 0 && (power <= 0 || !air)) {
			ItemStack f = items.get(FUEL);
			int p = air ? powerOf(f) : 0, c = iceOf(f);
			if (p > 0 || c > 0) {
				power += p;
				ice += c;
				f.shrink(1);
				dirty = true;
			}
		}
		int n = Math.min(PUMP, room);
		if (air && power > 0) {
			n = Math.min(n, power);
			power -= n;
		} else if (ice > 0) {
			n = Math.min(n, ice);
			ice -= n;
		} else {
			status = air ? NO_FUEL : NO_AIR;
			linger = Math.max(0, linger - 1);
			return;
		}
		store += n;
		status = PUMPING;
		linger = 10;
		dirty = true;
	}

	public static void clientTick(Level level, BlockPos pos, BlockState state, OxygenFillerBlockEntity be) {
		boolean on = state.getValue(OxygenFillerBlock.LIT);
		be.speed += ((on ? 1f : 0f) - be.speed) * 0.08f;
		be.spinO = be.spin;
		be.spin += be.speed * 0.9f;
		be.needleO = be.needle;
		be.needle += (be.store / (float) STORE - be.needle) * 0.15f;
	}

	// ---------------------------------------------------------------- container

	@Override
	public int getContainerSize() {
		return 5;
	}

	@Override
	protected NonNullList<ItemStack> getItems() {
		return items;
	}

	@Override
	protected void setItems(NonNullList<ItemStack> items) {
		this.items = items;
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		super.setItem(slot, stack);
		dirty = true;
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		dirty = true;
		return super.removeItem(slot, amount);
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return slot == FUEL ? isFuel(stack) : stack.is(SpaceItems.OXYGEN_TANK);
	}

	@Override
	public int[] getSlotsForFace(Direction side) {
		return side == Direction.DOWN ? TANK_SLOTS : ALL_SLOTS;
	}

	@Override
	public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
		return canPlaceItem(slot, stack);
	}

	/** Hoppers take tanks out once they are full. */
	@Override
	public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
		return slot != FUEL && OxygenTankItem.charge(stack) >= OxygenTankItem.CAPACITY;
	}

	@Override
	protected Component getDefaultName() {
		return Component.translatable("block.projecthero.oxygen_filler");
	}

	@Override
	protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
		return new OxygenFillerMenu(id, inventory, this, data);
	}

	// ---------------------------------------------------------------- save + sync

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		items = NonNullList.withSize(5, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(tag, items, registries);
		store = tag.getInt("Store");
		power = tag.getInt("Power");
		ice = tag.getInt("Ice");
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		ContainerHelper.saveAllItems(tag, items, registries);
		tag.putInt("Store", store);
		tag.putInt("Power", power);
		tag.putInt("Ice", ice);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
