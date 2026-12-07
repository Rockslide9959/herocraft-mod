package com.projecthero.mod.space.moonfolk;

import java.util.Optional;

import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.item.OxygenTankItem;
import com.projecthero.mod.space.village.MoonVillageBlocks;
import com.projecthero.mod.space.village.MoonVillageSounds;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ItemLike;

/**
 * v0.18.2: the Moonfolk's trades, on the vanilla trade screen, paid in Helium-3 Crystals. Every player has their own stock with every
 * trader (it refills {@link #RESTOCK_TICKS} after the first purchase), so several people can trade with the same one at once.
 */
public final class MoonfolkTrades {
	/** 10 minutes. */
	public static final int RESTOCK_TICKS = 12_000;
	/** How much cheaper everything is for someone who beat the Moon Eater. */
	public static final double HERO_DISCOUNT = 0.3;

	private MoonfolkTrades() {
	}

	private static MerchantOffer sell(ItemLike item, int count, int crystals, int stock) {
		return new MerchantOffer(new ItemCost(SpaceItems.HELIUM3_CRYSTAL, crystals), new ItemStack(item, count), stock, 0, 0f);
	}

	private static MerchantOffer buy(ItemLike item, int count, int crystals, int stock) {
		return new MerchantOffer(new ItemCost(item, count), new ItemStack(SpaceItems.HELIUM3_CRYSTAL, crystals), stock, 0, 0f);
	}

	private static ItemStack fullTank() {
		ItemStack s = new ItemStack(SpaceItems.OXYGEN_TANK);
		OxygenTankItem.setCharge(s, OxygenTankItem.CAPACITY);
		return s;
	}

	/** A trader's list, full stock, at the normal price. */
	public static MerchantOffers offers(MoonfolkJob job) {
		MerchantOffers o = new MerchantOffers();
		switch (job) {
			case MINER -> {
				o.add(buy(Items.IRON_PICKAXE, 1, 2, 3));
				o.add(sell(SpaceBlocks.MOON_ROCK, 32, 1, 8));
				o.add(sell(MoonVillageBlocks.MOON_CRYSTAL, 4, 2, 6));
				o.add(sell(Items.RAW_IRON, 6, 2, 8));
				o.add(sell(Items.REDSTONE, 12, 2, 6));
				o.add(sell(Items.RAW_GOLD, 5, 3, 6));
				o.add(sell(Items.LAPIS_LAZULI, 10, 2, 6));
				o.add(sell(Items.DIAMOND, 1, 9, 4));
			}
			case AIR_KEEPER -> {
				o.add(buy(Items.GLASS, 16, 1, 4));
				o.add(new MerchantOffer(new ItemCost(SpaceItems.HELIUM3_CRYSTAL, 1), Optional.of(new ItemCost(SpaceItems.OXYGEN_TANK)),
						fullTank(), 8, 0, 0f)); // a refill
				o.add(new MerchantOffer(new ItemCost(SpaceItems.HELIUM3_CRYSTAL, 5), fullTank(), 4, 0, 0f));
				o.add(sell(SpaceItems.SPACE_HELMET, 1, 8, 2));
				o.add(sell(SpaceItems.HELIUM3_CANISTER, 1, 5, 4));
				o.add(sell(MoonVillageBlocks.AIR_BLOOM, 1, 3, 4));
				o.add(sell(MoonVillageBlocks.CRYSTAL_LANTERN, 2, 2, 6));
			}
			case FARMER -> {
				o.add(buy(Items.BREAD, 6, 1, 4));
				o.add(sell(MoonfolkItems.MOONGLOW_CAP, 8, 1, 8));
				o.add(sell(MoonfolkItems.MOON_BUN, 3, 2, 8));
				o.add(sell(MoonfolkItems.MOONGLOW_STEW, 1, 3, 4));
				o.add(sell(MoonVillageBlocks.MOONGLOW_MUSHROOM, 3, 2, 6));
				o.add(sell(MoonVillageBlocks.MOONMOSS, 8, 1, 6));
			}
			case SMITH -> {
				o.add(buy(Items.COAL, 12, 1, 4));
				o.add(sell(MoonfolkItems.MOONSTEEL_SWORD, 1, 18, 1));
				o.add(sell(MoonfolkItems.MOONSTEEL_SPEAR, 1, 20, 1));
				o.add(sell(MoonfolkItems.CRESCENT_AXE, 1, 20, 1));
				o.add(sell(Items.ARROW, 16, 1, 6));
				o.add(sell(Items.SHIELD, 1, 3, 2));
				o.add(sell(MoonVillageBlocks.EMBER_LANTERN, 2, 2, 6));
			}
			default -> {
			}
		}
		return o;
	}

	/** The same list as {@code player} sees it: their stock, their price. */
	public static MerchantOffers offers(MoonfolkJob job, int[] used, boolean hero) {
		MerchantOffers o = offers(job);
		for (int i = 0; i < o.size(); i++) {
			MerchantOffer x = o.get(i);
			for (int k = 0; used != null && i < used.length && k < used[i] && !x.isOutOfStock(); k++) {
				x.increaseUses();
			}
			if (hero && x.getBaseCostA().is(SpaceItems.HELIUM3_CRYSTAL)) {
				x.setSpecialPriceDiff(-discount(x.getBaseCostA().getCount()));
			}
		}
		return o;
	}

	/** Crystals off a price (1 stays 1). */
	public static int discount(int price) {
		return price <= 1 ? 0 : Math.max(1, (int) Math.round(price * HERO_DISCOUNT));
	}

	/** One player at one trader. */
	static final class Session implements Merchant {
		private final MoonfolkEntity folk;
		private final ServerPlayer player;
		private MerchantOffers offers;
		/** Set while the menu moves stacks about: it would play its sound on us as if we were an entity. */
		private boolean quiet;

		Session(MoonfolkEntity folk, ServerPlayer player) {
			this.folk = folk;
			this.player = player;
			this.offers = offers(folk.job(), folk.used(player), MoonfolkQuest.state(player).beaten());
		}

		void open() {
			var id = player.openMenu(new SimpleMenuProvider((i, inv, p) -> new Menu(i, inv, this), folk.getDisplayName()));
			if (id.isPresent()) {
				player.sendMerchantOffers(id.getAsInt(), offers, 1, 0, false, false);
				folk.trading(player);
			}
		}

		@Override
		public void setTradingPlayer(Player p) {
		}

		@Override
		public Player getTradingPlayer() {
			return folk.isAlive() && folk.distanceToSqr(player) < 100 ? player : null;
		}

		@Override
		public MerchantOffers getOffers() {
			return offers;
		}

		@Override
		public void overrideOffers(MerchantOffers o) {
			offers = o;
		}

		@Override
		public void notifyTrade(MerchantOffer offer) {
			offer.increaseUses();
			folk.sold(player, offers.indexOf(offer), offers.size());
			MoonfolkQuest.traded(player);
		}

		@Override
		public void notifyTradeUpdated(ItemStack stack) {
		}

		@Override
		public int getVillagerXp() {
			return 0;
		}

		@Override
		public void overrideXp(int xp) {
		}

		@Override
		public boolean showProgressBar() {
			return false;
		}

		@Override
		public SoundEvent getNotifyTradeSound() {
			return MoonVillageSounds.FOLK_YES;
		}

		@Override
		public boolean isClientSide() {
			return quiet;
		}
	}

	private static final class Menu extends MerchantMenu {
		private final Session session;

		Menu(int id, Inventory inv, Session session) {
			super(id, inv, session);
			this.session = session;
		}

		@Override
		public ItemStack quickMoveStack(Player p, int slot) {
			session.quiet = true;
			try {
				return super.quickMoveStack(p, slot);
			} finally {
				session.quiet = false;
			}
		}

		@Override
		public void removed(Player p) {
			super.removed(p);
			session.folk.doneTrading(session.player);
		}
	}
}
