package com.projecthero.mod.ironman.suit;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ironman.data.SuitOrders;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;

/**
 * v0.18.11 (user: "Build all of it please"): the small cargo hold of a suit that takes orders. What is in it is written on its chestplate, so it
 * goes wherever the suit goes (standing, racked, worn, crated) and is there exactly once; it is dropped with the suit's pieces.
 */
public final class SuitHold {
	public static final int SLOTS = 9;
	/** How near its owner has to be to look into it. */
	public static final double REACH = 8.0;

	private SuitHold() {
	}

	/** Copies of what is in it, {@link #SLOTS} long. */
	public static List<ItemStack> read(ItemStack chest) {
		List<ItemStack> out = new ArrayList<>();
		ItemContainerContents c = chest.get(DataComponents.CONTAINER);
		net.minecraft.core.NonNullList<ItemStack> all = net.minecraft.core.NonNullList.withSize(SLOTS, ItemStack.EMPTY);
		if (c != null) {
			c.copyInto(all);
		}
		out.addAll(all);
		return out;
	}

	public static void write(ItemStack chest, List<ItemStack> all) {
		if (chest.isEmpty()) {
			return;
		}
		if (all.stream().allMatch(ItemStack::isEmpty)) {
			chest.remove(DataComponents.CONTAINER);
		} else {
			chest.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(all));
		}
	}

	public static int used(ItemStack chest) {
		ItemContainerContents c = chest.get(DataComponents.CONTAINER);
		return c == null ? 0 : (int) c.nonEmptyStream().count();
	}

	/** Nothing that holds things itself. */
	public static boolean fits(ItemStack s) {
		return s.getItem().canFitInsideContainerItems() && !s.has(DataComponents.CONTAINER);
	}

	// ------------------------------------------------------------------ by hand

	/** Its owner looks into it. */
	public static void open(ServerPlayer p, String suitId) {
		IronManSentryEntity s = SuitErrands.standing(p, suitId);
		if (s == null || s.distanceTo(p) > REACH) {
			SuitErrands.no(p, "hold_far", suitId);
			return;
		}
		SimpleContainer box = new SimpleContainer(SLOTS) {
			@Override
			public boolean canPlaceItem(int slot, ItemStack stack) {
				return fits(stack);
			}

			@Override
			public boolean stillValid(Player who) {
				return !s.isRemoved() && s.isOwner(who) && s.phase() == IronManSentryEntity.PHASE_IDLE && s.stack(1).getItem() != net.minecraft.world.item.Items.AIR
						&& (s.duty() == null || !s.duty().under()) && s.distanceTo(who) <= REACH + 2;
			}

			@Override
			public void setChanged() {
				super.setChanged();
				if (!loading && !s.isRemoved()) {
					List<ItemStack> now = new ArrayList<>();
					for (int i = 0; i < SLOTS; i++) {
						now.add(getItem(i));
					}
					s.hold(now);
				}
			}

			private boolean loading;

			@Override
			public void startOpen(Player who) {
				loading = true;
				List<ItemStack> now = read(s.stack(1));
				for (int i = 0; i < SLOTS; i++) {
					setItem(i, now.get(i));
				}
				loading = false;
			}
		};
		p.openMenu(new SimpleMenuProvider((id, inv, who) -> new HoldMenu(id, inv, box), Component.translatable("screen.projecthero.suit_hold", EraThreeCall.name(suitId))));
	}

	/** The vanilla nine slots, with only what fits going in (its own slots ask nobody). */
	private static final class HoldMenu extends DispenserMenu {
		HoldMenu(int id, net.minecraft.world.entity.player.Inventory inv, Container box) {
			super(id, inv, box);
			for (int i = 0; i < SLOTS; i++) {
				Slot was = slots.get(i);
				Slot now = new Slot(box, i, was.x, was.y) {
					@Override
					public boolean mayPlace(ItemStack stack) {
						return fits(stack);
					}
				};
				now.index = was.index;
				slots.set(i, now);
			}
		}
	}

	// ------------------------------------------------------------------ at the platform

	/** The chests beside a platform (any container block), its owner may open; {@code p} null = nobody to ask, so none. */
	private static List<Container> chests(ServerLevel level, BlockPos pad, ServerPlayer p) {
		List<Container> out = new ArrayList<>();
		if (p == null) {
			return out;
		}
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos at = pad.relative(d);
			if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof BaseContainerBlockEntity be)
					|| !be.canOpen(p) || !level.mayInteract(p, at)) {
				continue;
			}
			Container c = HopperBlockEntity.getContainerAt(level, at);
			if (c != null && out.stream().noneMatch(o -> o == c)) {
				out.add(c);
			}
		}
		return out;
	}

	/** Everything out of {@code chest}'s hold that goes into the chests at {@code pad}. True when any of it did. */
	public static boolean unload(ServerLevel level, BlockPos pad, ItemStack chest, ServerPlayer owner) {
		if (used(chest) == 0) {
			return false;
		}
		List<Container> to = chests(level, pad, owner);
		if (to.isEmpty()) {
			return false;
		}
		List<ItemStack> all = read(chest);
		boolean changed = false;
		for (int i = 0; i < all.size(); i++) {
			ItemStack s = all.get(i);
			int had = s.getCount();
			for (Container c : to) {
				if (!s.isEmpty()) {
					s = HopperBlockEntity.addItem(null, c, s, null);
				}
			}
			changed |= s.getCount() != had;
			all.set(i, s);
		}
		if (changed) {
			write(chest, all);
		}
		return changed;
	}

	/** Fills {@code chest}'s hold with the kinds its owner wants out of the chests at {@code pad}, {@code share} slots each. Returns how many stacks. */
	public static int load(ServerLevel level, BlockPos pad, ItemStack chest, ServerPlayer owner, List<ResourceLocation> wanted, int share) {
		if (wanted.isEmpty()) {
			return 0;
		}
		List<Container> from = chests(level, pad, owner);
		List<ItemStack> all = read(chest);
		int got = 0;
		for (ResourceLocation id : wanted) {
			Item item = BuiltInRegistries.ITEM.get(id);
			int mine = 0;
			for (int i = 0; i < SLOTS && mine < share; i++) {
				if (!all.get(i).isEmpty()) {
					continue;
				}
				ItemStack s = take(from, item);
				if (s.isEmpty()) {
					break;
				}
				all.set(i, s);
				mine++;
				got++;
			}
		}
		if (got > 0) {
			write(chest, all);
		}
		return got;
	}

	/** Is there any {@code item} in the chests at {@code pad}? */
	public static boolean beside(ServerLevel level, BlockPos pad, ServerPlayer owner, Item item) {
		for (Container c : chests(level, pad, owner)) {
			for (int i = 0; i < c.getContainerSize(); i++) {
				if (c.getItem(i).is(item) && fits(c.getItem(i))) {
					return true;
				}
			}
		}
		return false;
	}

	/** Up to a stack of {@code item}, all of one sort. */
	private static ItemStack take(List<Container> from, Item item) {
		ItemStack out = ItemStack.EMPTY;
		for (Container c : from) {
			for (int i = 0; i < c.getContainerSize(); i++) {
				ItemStack s = c.getItem(i);
				if (s.getItem() != item || s.isEmpty() || !fits(s) || !out.isEmpty() && !ItemStack.isSameItemSameComponents(out, s)) {
					continue;
				}
				int n = Math.min(s.getCount(), item.getDefaultMaxStackSize() - out.getCount());
				if (n <= 0) {
					return out;
				}
				ItemStack part = c.removeItem(i, n);
				c.setChanged();
				if (out.isEmpty()) {
					out = part;
				} else {
					out.grow(part.getCount());
				}
			}
		}
		return out;
	}

	/** Into {@code p}'s pockets, as much as goes. True when the hold is empty now. */
	public static boolean handOver(ServerPlayer p, IronManSentryEntity s) {
		List<ItemStack> all = read(s.stack(1));
		for (ItemStack i : all) {
			p.getInventory().add(i); // (takes what it takes off the stack)
		}
		s.hold(all);
		p.inventoryMenu.broadcastChanges();
		return all.stream().allMatch(ItemStack::isEmpty);
	}

	// ------------------------------------------------------------------ what it is to bring

	/** The menu's "bring me what I hold". */
	public static void want(ServerPlayer p, String suitId) {
		ItemStack held = p.getMainHandItem();
		if (held.isEmpty() || !fits(held)) {
			SuitErrands.no(p, "want_nothing", suitId);
			return;
		}
		ResourceLocation id = BuiltInRegistries.ITEM.getKey(held.getItem());
		List<ResourceLocation> now = new ArrayList<>(SuitOrders.of(p).wanted().getOrDefault(suitId, List.of()));
		if (now.contains(id)) {
			return;
		}
		if (now.size() >= SuitOrders.MAX_WANTED) {
			SuitErrands.no(p, "want_full", suitId);
			return;
		}
		now.add(id);
		SuitOrders.change(p, o -> o.wanted(suitId, now));
	}

	public static void unwant(ServerPlayer p, String suitId, String item) {
		SuitOrders.change(p, o -> o.wanted(suitId, o.wanted().getOrDefault(suitId, List.of()).stream().filter(x -> !x.toString().equals(item)).toList()));
	}
}
