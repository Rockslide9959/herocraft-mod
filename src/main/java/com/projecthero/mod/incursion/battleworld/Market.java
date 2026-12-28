package com.projecthero.mod.incursion.battleworld;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/**
 * v0.18.11: what the camp's market sells, and only for Doom Tokens: food, blocks, tools and single abilities for somebody without a power. Nothing that
 * gives a power, a suit or a boss's reward, no spawn eggs, nothing of an operator's. Rare goods run out and are filled up after every war.
 */
public final class Market {
	public static final int FOOD = 0, BLOCKS = 1, GEAR = 2, RUNES = 3;

	/** {@code stock} 0: as many as you like. */
	public record Good(int page, Supplier<ItemStack> item, int price, int stock) {
	}

	public static final List<Good> GOODS = new ArrayList<>();

	private Market() {
	}

	private static void good(int page, ItemLike item, int n, int price, int stock) {
		GOODS.add(new Good(page, () -> new ItemStack(item, n), price, stock));
	}

	static {
		good(FOOD, Items.BREAD, 8, 2, 0);
		good(FOOD, Items.BAKED_POTATO, 8, 2, 0);
		good(FOOD, Items.COOKED_BEEF, 8, 4, 0);
		good(FOOD, Items.COOKED_CHICKEN, 8, 3, 0);
		good(FOOD, Items.PUMPKIN_PIE, 8, 4, 0);
		good(FOOD, Items.GOLDEN_CARROT, 8, 6, 0);
		good(FOOD, Items.CAKE, 1, 3, 0);
		good(FOOD, Items.MILK_BUCKET, 1, 2, 0);
		good(FOOD, Items.WHEAT_SEEDS, 8, 1, 0);
		good(FOOD, Items.CARROT, 4, 2, 0);
		good(FOOD, Items.GOLDEN_APPLE, 1, 8, 6);
		good(FOOD, Items.ENCHANTED_GOLDEN_APPLE, 1, 60, 1);
		for (Item i : new Item[] { Items.OAK_LOG, Items.SPRUCE_LOG, Items.BIRCH_LOG, Items.DARK_OAK_LOG, Items.CHERRY_LOG, Items.COBBLESTONE, Items.STONE_BRICKS, Items.BRICKS, Items.SMOOTH_STONE, Items.DEEPSLATE_BRICKS,
				Items.QUARTZ_BLOCK, Items.WHITE_CONCRETE, Items.WHITE_WOOL, Items.GLASS, Items.SAND, Items.DIRT, Items.GRASS_BLOCK }) {
			good(BLOCKS, i, 32, 3, 0);
		}
		good(BLOCKS, Items.TORCH, 32, 2, 0);
		good(BLOCKS, Items.LANTERN, 8, 3, 0);
		good(BLOCKS, Items.LADDER, 16, 2, 0);
		good(BLOCKS, Items.CHEST, 2, 2, 0);
		good(BLOCKS, Items.WHITE_BED, 1, 3, 0);
		good(BLOCKS, Items.WATER_BUCKET, 1, 5, 0);
		good(BLOCKS, Items.OBSIDIAN, 8, 6, 0);
		good(BLOCKS, Items.TNT, 4, 8, 4);
		good(GEAR, Items.ARROW, 32, 3, 0);
		good(GEAR, Items.BOW, 1, 5, 0);
		good(GEAR, Items.CROSSBOW, 1, 6, 0);
		good(GEAR, Items.SHIELD, 1, 5, 0);
		good(GEAR, Items.IRON_INGOT, 8, 4, 0);
		good(GEAR, Items.GOLD_INGOT, 8, 5, 0);
		good(GEAR, Items.COAL, 16, 2, 0);
		good(GEAR, Items.REDSTONE, 16, 4, 0);
		good(GEAR, Items.ENDER_PEARL, 2, 6, 6);
		good(GEAR, Items.EXPERIENCE_BOTTLE, 8, 8, 6);
		good(GEAR, Items.DIAMOND, 2, 10, 8);
		good(GEAR, Items.TOTEM_OF_UNDYING, 1, 40, 2);
		good(GEAR, Items.NETHERITE_SCRAP, 1, 30, 2);
		good(GEAR, Items.ELYTRA, 1, 70, 1);
		GOODS.add(new Good(RUNES, () -> new ItemStack(BattleworldItems.DASH), 14, 0));
		GOODS.add(new Good(RUNES, () -> new ItemStack(BattleworldItems.FIRE), 18, 0));
		GOODS.add(new Good(RUNES, () -> new ItemStack(BattleworldItems.SHIELD), 16, 0));
	}

	public static int marks(Player p) {
		return p.getInventory().countItem(BattleworldItems.MARK);
	}

	static boolean take(ServerPlayer p, int price) {
		if (marks(p) < price) {
			return false;
		}
		p.getInventory().clearOrCountMatchingItems(s -> s.is(BattleworldItems.MARK), price, p.inventoryMenu.getCraftSlots());
		p.inventoryMenu.broadcastChanges();
		return true;
	}

	/** Buys number {@code i}. Returns the lang key of why not, or null. */
	static String buy(ServerPlayer p, BattleworldState st, int i) {
		if (i < 0 || i >= GOODS.size()) {
			return "nothing";
		}
		Good g = GOODS.get(i);
		if (g.page == RUNES && !RuneItem.powerless(p)) {
			return "power";
		}
		int sold = st.sold.getOrDefault(i, 0);
		if (g.stock > 0 && sold >= g.stock) {
			return "sold_out";
		}
		ItemStack s = g.item.get();
		if (g.page == RUNES && p.getInventory().countItem(s.getItem()) > 0) {
			return "have_it";
		}
		if (!take(p, g.price)) {
			return "poor";
		}
		if (g.stock > 0) {
			st.sold.put(i, sold + 1);
			st.setDirty();
		}
		if (!p.getInventory().add(s)) {
			p.drop(s, false);
		}
		return null;
	}
}
