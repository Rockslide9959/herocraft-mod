package com.projecthero.mod.space.mars.city;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.item.OxygenTankItem;
import com.projecthero.mod.space.mars.api.MarsFreedom;
import com.projecthero.mod.space.mars.city.CityFolk.Job;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ItemLike;

/**
 * v0.18.2: what the Martians sell to free players, on the vanilla trade screen, paid in Ares Crystals. Every player has their own stock
 * of each trade (all smiths share it, whichever city), refilled {@link #RESTOCK_TICKS} after the first purchase. Each win of the Trials
 * after the first takes {@link #PER_WIN} off, up to {@link #MOST_OFF}.
 */
public final class MartianTrades {
	/** 10 minutes. */
	public static final int RESTOCK_TICKS = 12_000;
	public static final double PER_WIN = 0.1, MOST_OFF = 0.3;

	private record Key(UUID player, Job job) {
	}

	private record Stock(int[] used, long refillAt) {
	}

	private static final Map<Key, Stock> STOCK = new HashMap<>();

	private MartianTrades() {
	}

	static void clear() {
		STOCK.clear();
	}

	private static MerchantOffer sell(ItemStack item, int crystals, int stock) {
		return new MerchantOffer(new ItemCost(SpaceItems.ARES_CRYSTAL, crystals), item, stock, 0, 0f);
	}

	private static MerchantOffer sell(ItemLike item, int count, int crystals, int stock) {
		return sell(new ItemStack(item, count), crystals, stock);
	}

	private static MerchantOffer buy(ItemLike item, int count, int crystals, int stock) {
		return new MerchantOffer(new ItemCost(item, count), new ItemStack(SpaceItems.ARES_CRYSTAL, crystals), stock, 0, 0f);
	}

	private static ItemLike mod(String id) {
		return BuiltInRegistries.ITEM.get(ProjectHeroMod.id(id));
	}

	private static ItemStack fullTank() {
		ItemStack s = new ItemStack(SpaceItems.OXYGEN_TANK);
		OxygenTankItem.setCharge(s, OxygenTankItem.CAPACITY);
		return s;
	}

	private static ItemStack potion(Holder<Potion> p) {
		return PotionContents.createItemStack(Items.POTION, p);
	}

	/** A trader's list, full stock, at the normal price. */
	public static MerchantOffers offers(Job job) {
		MerchantOffers o = new MerchantOffers();
		switch (job) {
			case SMITH -> {
				o.add(buy(Items.COAL, 16, 1, 4));
				o.add(sell(SpaceItems.MARTIAN_IRON_INGOT, 4, 1, 8));
				o.add(sell(SpaceItems.RAW_CRIMSONITE, 1, 4, 4));
				o.add(sell(SpaceItems.CRIMSONITE_INGOT, 1, 6, 4));
				o.add(sell(SpaceBlocks.CRIMSONITE_BLOCK, 1, 50, 1));
				o.add(sell(Items.NETHERITE_SCRAP, 1, 12, 2));
			}
			case FARMER -> {
				o.add(buy(Items.BONE_MEAL, 24, 1, 4));
				o.add(sell(MarsCityBlocks.BLOODROOT_ITEM, 12, 1, 8));
				o.add(sell(MarsCityBlocks.RED_SOIL, 16, 1, 6));
				o.add(sell(MarsCityBlocks.SCARLET_FERN, 8, 1, 6));
			}
			case COOK -> {
				o.add(buy(Items.COOKED_BEEF, 10, 1, 4));
				o.add(sell(MarsCityBlocks.DUST_BREAD, 6, 1, 8));
				o.add(sell(MarsCityBlocks.FIRE_SKEWER, 4, 1, 8));
				o.add(sell(MarsCityBlocks.BLOODROOT_STEW, 2, 1, 8));
				o.add(sell(Items.GOLDEN_CARROT, 8, 2, 4));
			}
			case JEWELLER -> {
				o.add(buy(Items.GOLD_INGOT, 6, 1, 8));
				o.add(buy(Items.EMERALD, 6, 1, 8));
				o.add(buy(Items.DIAMOND, 1, 2, 8));
				o.add(sell(SpaceBlocks.CANYON_CRYSTAL, 4, 1, 8));
				o.add(sell(SpaceBlocks.BRIGHT_CANYON_CRYSTAL, 4, 2, 8));
				o.add(sell(MarsCityBlocks.HEART_CRYSTAL, 1, 3, 6));
				o.add(sell(Items.EXPERIENCE_BOTTLE, 6, 2, 6));
			}
			case OUTFITTER -> {
				o.add(buy(Items.IRON_INGOT, 12, 1, 4));
				o.add(new MerchantOffer(new ItemCost(SpaceItems.ARES_CRYSTAL, 1), Optional.of(new ItemCost(SpaceItems.OXYGEN_TANK)), fullTank(), 8, 0, 0f)); // a refill
				o.add(sell(fullTank(), 4, 4));
				o.add(sell(mod("rover_wheel"), 1, 4, 6));
				o.add(sell(mod("rover_battery"), 1, 6, 2));
				o.add(sell(mod("rover_motor"), 1, 8, 2));
				o.add(sell(mod("rover_canopy"), 1, 6, 2));
				o.add(sell(mod("rover_beacon"), 1, 10, 1));
			}
			case WEAVER -> {
				o.add(buy(Items.STRING, 24, 1, 4));
				o.add(sell(MarsCityBlocks.ARES_CLOTH, 8, 1, 8));
				o.add(sell(MarsCityBlocks.ARES_BANNER, 6, 1, 8));
				o.add(sell(MarsCityBlocks.MARTIAN_LANTERN, 4, 1, 8));
				o.add(sell(MarsCityBlocks.MARTIAN_MAT, 2, 1, 4));
				o.add(sell(MarsCityBlocks.WAR_DRUM, 1, 2, 4));
			}
			case APOTHECARY -> {
				o.add(buy(Items.NETHER_WART, 16, 1, 4));
				o.add(sell(potion(Potions.STRONG_HEALING), 2, 6));
				o.add(sell(potion(Potions.LONG_FIRE_RESISTANCE), 2, 4));
				o.add(sell(potion(Potions.STRONG_STRENGTH), 3, 4));
				o.add(sell(potion(Potions.STRONG_REGENERATION), 3, 4));
				o.add(sell(Items.GOLDEN_APPLE, 1, 4, 3));
			}
			default -> {
			}
		}
		return o;
	}

	/** Crystals off a price for someone with this many wins (a price of 1 stays 1). */
	public static int discount(int price, int wins) {
		double off = Math.min(MOST_OFF, Math.max(0, wins - 1) * PER_WIN);
		return Math.min(price - 1, (int) Math.round(price * off));
	}

	/** The same list as {@code player} sees it. */
	static MerchantOffers offers(Job job, ServerPlayer player) {
		MerchantOffers o = offers(job);
		Stock s = STOCK.get(new Key(player.getUUID(), job));
		boolean live = s != null && s.refillAt > player.serverLevel().getGameTime();
		for (int i = 0; i < o.size(); i++) {
			MerchantOffer x = o.get(i);
			for (int k = 0; live && k < s.used[i] && !x.isOutOfStock(); k++) {
				x.increaseUses();
			}
			if (x.getBaseCostA().is(SpaceItems.ARES_CRYSTAL)) {
				x.setSpecialPriceDiff(-discount(x.getBaseCostA().getCount(), MarsFreedom.wins(player)));
			}
		}
		return o;
	}

	private static void sold(Job job, ServerPlayer player, int offer, int offers) {
		long now = player.serverLevel().getGameTime();
		Stock s = STOCK.compute(new Key(player.getUUID(), job), (k, old) -> old == null || old.refillAt <= now ? new Stock(new int[offers], now + RESTOCK_TICKS) : old);
		if (offer >= 0) {
			s.used[offer]++;
		}
	}

	/** One player at one trader. */
	static final class Session implements Merchant {
		private final MartianEntity folk;
		private final ServerPlayer player;
		private MerchantOffers offers;
		/** Set while the menu moves stacks about: it would play its sound on us as if we were an entity. */
		private boolean quiet;

		Session(MartianEntity folk, ServerPlayer player) {
			this.folk = folk;
			this.player = player;
			this.offers = offers(folk.job(), player);
		}

		void open() {
			var id = player.openMenu(new SimpleMenuProvider((i, inv, p) -> new Menu(i, inv, this), folk.getDisplayName()));
			if (id.isPresent()) {
				player.sendMerchantOffers(id.getAsInt(), offers, 1, 0, false, false);
				folk.trading.add(player);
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
			sold(folk.job(), player, offers.indexOf(offer), offers.size());
			CityLife.award(player, "martian_trade");
			folk.playSound(getNotifyTradeSound(), 0.7f, folk.getVoicePitch());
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
			return SoundEvents.VILLAGER_YES;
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
			session.folk.trading.remove(session.player);
		}
	}
}
