package com.projecthero.mod.ironman.storage;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.fabricator.StarkFabricatorBlockEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.LockCode;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;

/** v0.18.11 (user): a container in the world that Iron Man pieces can lie in: any mod's, through Fabric's item storage. Its land has to be loaded. */
public final class SuitBox {
	private SuitBox() {
	}

	/** What lies in it: suit to pieces of each type ({@link #index}). */
	record Pieces(Map<String, int[]> counts, Map<String, float[]> state) {
		int mask(String suitId) {
			int[] n = counts.get(suitId);
			int m = 0;
			for (int i = 0; n != null && i < 4; i++) {
				m |= n[i] > 0 ? 1 << i : 0;
			}
			return m;
		}

		int count(String suitId, int i) {
			int[] n = counts.get(suitId);
			return n == null ? 0 : n[i];
		}

		/** The chestplate's share of its charge (any piece's, without one). */
		float charge(String suitId) {
			return state.containsKey(suitId) ? state.get(suitId)[0] : 0f;
		}

		float integrity(String suitId) {
			return state.containsKey(suitId) ? state.get(suitId)[1] : 0f;
		}
	}

	static final Pieces NOTHING = new Pieces(Map.of(), Map.of());

	/** 0 helmet, 1 chest, 2 legs, 3 boots; -1 = none of them. */
	public static int index(ArmorItem.Type t) {
		return switch (t) {
			case HELMET -> 0;
			case CHESTPLATE -> 1;
			case LEGGINGS -> 2;
			case BOOTS -> 3;
			default -> -1;
		};
	}

	/** One place for both halves of a double chest. */
	static BlockPos main(ServerLevel level, BlockPos pos) {
		BlockPos other = half(level.getBlockState(pos), pos);
		return other != null && other.compareTo(pos) < 0 ? other : pos.immutable();
	}

	private static BlockPos half(BlockState st, BlockPos pos) {
		return st.getBlock() instanceof ChestBlock && st.hasProperty(ChestBlock.TYPE) && st.getValue(ChestBlock.TYPE) != ChestType.SINGLE
				? pos.relative(ChestBlock.getConnectedDirection(st)) : null;
	}

	/** Its contents, or null: no container, a loot chest nobody has opened yet, or a machine that has its own way with suits. */
	private static Storage<ItemVariant> storage(ServerLevel level, BlockPos pos) {
		BlockEntity be = level.getBlockEntity(pos);
		if (be instanceof IronManSuitPlatformBlockEntity || be instanceof StarkFabricatorBlockEntity || be instanceof RandomizableContainer r && r.getLootTable() != null) {
			return null;
		}
		Storage<ItemVariant> s = ItemStorage.SIDED.find(level, pos, null);
		for (Direction d : Direction.values()) {
			s = s == null ? ItemStorage.SIDED.find(level, pos, d) : s;
		}
		return s;
	}

	static boolean is(ServerLevel level, BlockPos pos) {
		return storage(level, pos) != null;
	}

	static Pieces look(ServerLevel level, BlockPos pos) {
		Storage<ItemVariant> s = storage(level, pos);
		if (s == null) {
			return NOTHING;
		}
		Map<String, int[]> counts = new HashMap<>();
		Map<String, float[]> state = new HashMap<>();
		for (StorageView<ItemVariant> v : s) {
			if (v.isResourceBlank() || v.getAmount() <= 0 || !(v.getResource().getItem() instanceof IronManArmorItem a) || index(a.getType()) < 0) {
				continue;
			}
			counts.computeIfAbsent(a.suitId(), k -> new int[4])[index(a.getType())] += (int) v.getAmount();
			if (a.getType() == ArmorItem.Type.CHESTPLATE || !state.containsKey(a.suitId())) {
				ItemStack st = v.getResource().toStack();
				state.put(a.suitId(), new float[] { IronManEnergy.stackEnergy(st, a.suitId()) / Math.max(1f, IronManEnergy.capacity(a.suitId())),
						IronManEnergy.stackIntegrity(st, a.suitId()) / Math.max(1f, IronManEnergy.maxIntegrity(a.suitId())) });
			}
		}
		return new Pieces(counts, state);
	}

	/** One such piece out of it, just as it lay there; empty = there is none, or it won't give it. */
	static ItemStack take(ServerLevel level, BlockPos pos, String suitId, ArmorItem.Type type) {
		Storage<ItemVariant> s = storage(level, pos);
		if (s != null) {
			for (StorageView<ItemVariant> v : s) {
				if (!v.isResourceBlank() && v.getResource().getItem() instanceof IronManArmorItem a && a.getType() == type && a.suitId().equals(suitId)) {
					ItemVariant what = v.getResource();
					try (Transaction t = Transaction.openOuter()) {
						if (v.extract(what, 1, t) == 1) {
							t.commit();
							return what.toStack();
						}
					}
				}
			}
		}
		return ItemStack.EMPTY;
	}

	/** Back into it. False = no room, or it is gone: whoever asks still has the piece. */
	static boolean put(ServerLevel level, BlockPos pos, ItemStack piece) {
		Storage<ItemVariant> s = piece.isEmpty() ? null : storage(level, pos);
		if (s == null) {
			return false;
		}
		try (Transaction t = Transaction.openOuter()) {
			if (s.insert(ItemVariant.of(piece), piece.getCount(), t) == piece.getCount()) {
				t.commit();
				return true;
			}
		}
		return false;
	}

	/** May {@code p} open it: no lock they hold no key to, no protected land? (Asked without the "it is locked" line and sound.) */
	public static boolean opens(ServerLevel level, BlockPos pos, ServerPlayer p) {
		BlockPos other = half(level.getBlockState(pos), pos);
		for (BlockPos at : other == null ? List.of(pos) : List.of(pos, other)) {
			BlockEntity be = level.getBlockEntity(at);
			LockCode lock = be == null ? null : be.collectComponents().get(net.minecraft.core.component.DataComponents.LOCK);
			if (lock != null && (p == null || !p.isSpectator() && !lock.unlocksWith(p.getMainHandItem())) || p != null && !level.mayInteract(p, at)) {
				return false;
			}
		}
		return true;
	}

	/** The way its front looks. */
	static Direction front(BlockState st) {
		Direction d = st.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? st.getValue(BlockStateProperties.HORIZONTAL_FACING)
				: st.hasProperty(BlockStateProperties.FACING) ? st.getValue(BlockStateProperties.FACING) : Direction.NORTH;
		return d.getAxis() == Direction.Axis.Y ? Direction.NORTH : d;
	}

	/** Has anybody got it open right now? */
	private static boolean watched(ServerLevel level, BlockPos pos) {
		BlockEntity be = level.getBlockEntity(pos);
		return be != null && level.players().stream().anyMatch(p -> p.containerMenu != p.inventoryMenu && p.containerMenu.slots.stream().anyMatch(s -> s.container == be));
	}

	/** Its lid, for everybody to see. A container without one stays as it is. */
	static void lid(ServerLevel level, BlockPos pos, boolean open) {
		BlockState st = level.getBlockState(pos);
		SoundEvent sound = null;
		if (st.getBlock() instanceof ChestBlock) {
			int openers = ChestBlockEntity.getOpenCount(level, pos);
			level.blockEvent(pos, st.getBlock(), 1, openers + (open ? 1 : 0));
			BlockPos other = half(st, pos);
			if (other != null) {
				level.blockEvent(other, st.getBlock(), 1, openers + (open ? 1 : 0));
			}
			sound = openers > 0 ? null : open ? SoundEvents.CHEST_OPEN : SoundEvents.CHEST_CLOSE;
		} else if (st.getBlock() instanceof BarrelBlock && st.getValue(BarrelBlock.OPEN) != open && (open || !watched(level, pos))) {
			level.setBlock(pos, st.setValue(BarrelBlock.OPEN, open), 3);
			sound = open ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE;
		} else if (st.getBlock() instanceof ShulkerBoxBlock && !watched(level, pos)) {
			level.blockEvent(pos, st.getBlock(), 1, open ? 1 : 0);
			sound = open ? SoundEvents.SHULKER_BOX_OPEN : SoundEvents.SHULKER_BOX_CLOSE;
		}
		if (sound != null) {
			level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.6f, 1.0f);
		}
	}
}
