package com.projecthero.mod.city.jobs;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.common.collect.ImmutableSet;
import com.mojang.serialization.Codec;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.city.CityConfig;
import com.projecthero.mod.city.big.CityLedger;
import com.projecthero.mod.city.big.CityStreets;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.object.builder.v1.trade.TradeOfferHelper;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;

/**
 * v0.18.11 City v2 part 5: what the City's people do for a living beyond the game's own trades. Nobody takes these up by
 * themselves: {@code CityPlaces} gives them out by the building a workplace stands in. All of them trade better with
 * somebody the City thinks well of: lower prices, and goods that only come out from under the counter for friends.
 */
public final class CityProfessions {
	private static final Map<VillagerProfession, List<Special>> SPECIALS = new HashMap<>();
	private static final List<VillagerProfession> ALL = new ArrayList<>();
	private static final List<Row> ROWS = new ArrayList<>();
	/** Read once everything is registered: other parts of the mod add their items later. (Has to stand above the trades.) */
	private static final List<Runnable> LATER = new ArrayList<>();
	private static VillagerProfession making;

	private record Row(VillagerProfession who, int level, boolean sells, Item item, int count, int emeralds, int uses) {
	}

	/** Only for those the City thinks this well of ({@code rank} 1 to 4), so many times a day. */
	private record Special(int rank, Item item, int count, int emeralds, int uses) {
		MerchantOffer offer(int used) {
			return new MerchantOffer(new ItemCost(Items.EMERALD, emeralds), java.util.Optional.empty(), new ItemStack(item, count), used, uses, 0, 0.05f);
		}

		boolean is(MerchantOffer o) {
			return o.getResult().is(item) && o.getResult().getCount() == count && o.getMaxUses() == uses && o.getXp() == 0 && o.getBaseCostA().getCount() == emeralds;
		}
	}

	public static final VillagerProfession MAYOR = make("mayor", SoundEvents.VILLAGER_WORK_LIBRARIAN);
	static {
		buys(1, "paper", 24, 1);
		sells(1, "map", 1, 3);
		sells(2, "white_banner", 1, 2);
		sells(2, "bell", 1, 30);
		buys(3, "gold_ingot", 3, 1);
		sells(3, "firework_rocket", 6, 2);
		sells(4, "name_tag", 1, 16);
		sells(5, "projecthero:job_board", 1, 12);
		sells(5, "projecthero:city_table", 1, 20);
		special(2, "experience_bottle", 6, 10, 2);
		special(4, "enchanted_golden_apple", 1, 64, 1);
	}
	public static final VillagerProfession DETECTIVE = make("detective", SoundEvents.VILLAGER_WORK_CARTOGRAPHER);
	static {
		buys(1, "ink_sac", 5, 1);
		sells(1, "projecthero:magnifying_glass", 1, 4);
		sells(2, "writable_book", 1, 2);
		sells(2, "spyglass", 1, 4);
		buys(3, "gunpowder", 10, 1);
		sells(3, "projecthero:power_cuffs", 1, 6);
		sells(4, "ender_eye", 1, 6);
		sells(5, "projecthero:police_scanner", 1, 14);
		special(1, "projecthero:power_cuffs", 2, 8, 2);
		special(3, "projecthero:villain_dossier", 1, 20, 1);
		special(3, "projecthero:base_map", 1, 16, 1);
	}
	public static final VillagerProfession BANKER = make("banker", SoundEvents.VILLAGER_WORK_LIBRARIAN);
	static {
		buys(1, "gold_ingot", 3, 1);
		sells(1, "gold_nugget", 18, 1);
		buys(2, "iron_ingot", 5, 1);
		sells(2, "gold_ingot", 3, 2);
		buys(3, "diamond", 1, 1);
		sells(3, "clock", 1, 4);
		sells(4, "ender_chest", 1, 14);
		sells(5, "projecthero:safe_deposit", 1, 12);
		special(2, "diamond", 1, 7, 3);
		special(4, "netherite_scrap", 1, 22, 1);
	}
	public static final VillagerProfession CHEF = make("chef", SoundEvents.VILLAGER_WORK_BUTCHER);
	static {
		buys(1, "beef", 12, 1);
		buys(1, "potato", 24, 1);
		sells(1, "baked_potato", 8, 1);
		sells(2, "pumpkin_pie", 5, 1);
		sells(2, "mushroom_stew", 1, 1);
		buys(3, "salmon", 12, 1);
		sells(3, "cooked_beef", 8, 2);
		sells(4, "cake", 1, 2);
		sells(5, "golden_carrot", 5, 3);
		special(1, "cooked_porkchop", 12, 2, 4);
		special(3, "golden_apple", 1, 6, 3);
	}
	public static final VillagerProfession MECHANIC = make("mechanic", SoundEvents.VILLAGER_WORK_TOOLSMITH);
	static {
		buys(1, "coal", 16, 1);
		sells(1, "projecthero:mechanical_parts", 2, 2);
		sells(2, "minecart", 1, 3);
		sells(2, "projecthero:copper_wiring", 4, 2);
		buys(3, "iron_ingot", 5, 1);
		sells(3, "projecthero:metal_plating", 2, 4);
		sells(4, "projecthero:servo_motor", 1, 9);
		sells(5, "projecthero:suit_repair_kit", 1, 12);
		special(2, "projecthero:servo_motor", 2, 14, 2);
		special(3, "projecthero:micro_thruster", 1, 22, 1);
	}
	public static final VillagerProfession ENGINEER = make("engineer", SoundEvents.VILLAGER_WORK_TOOLSMITH);
	static {
		buys(1, "redstone", 24, 1);
		sells(1, "projecthero:copper_wiring", 3, 2);
		sells(2, "piston", 3, 2);
		sells(2, "projecthero:basic_circuit", 1, 4);
		buys(3, "copper_ingot", 16, 1);
		sells(3, "observer", 3, 2);
		sells(4, "projecthero:energy_cell", 1, 10);
		sells(5, "projecthero:titanium_gold_alloy", 1, 18);
		special(2, "projecthero:titanium_gold_alloy", 1, 13, 2);
		special(3, "projecthero:targeting_module", 1, 24, 1);
		special(4, "projecthero:stark_circuit", 1, 32, 1);
	}
	public static final VillagerProfession SCIENTIST = make("scientist", SoundEvents.VILLAGER_WORK_CLERIC);
	static {
		buys(1, "glass_bottle", 9, 1);
		sells(1, "glowstone_dust", 6, 1);
		sells(2, "brewing_stand", 1, 4);
		buys(2, "nether_wart", 22, 1);
		sells(3, "blaze_powder", 2, 3);
		sells(3, "dragon_breath", 1, 7);
		sells(4, "projecthero:energy_cell", 1, 10);
		sells(5, "projecthero:research_note", 1, 20);
		special(2, "projecthero:research_note", 1, 14, 1);
		special(3, "projecthero:cooldown_stim", 1, 10, 2);
	}
	public static final VillagerProfession JEWELLER = make("jeweller", SoundEvents.VILLAGER_WORK_ARMORER);
	static {
		buys(1, "amethyst_shard", 12, 1);
		sells(1, "lapis_lazuli", 6, 1);
		buys(2, "quartz", 14, 1);
		sells(2, "gold_ingot", 3, 2);
		sells(3, "amethyst_shard", 8, 2);
		buys(4, "diamond", 1, 1);
		sells(4, "ender_pearl", 1, 4);
		sells(5, "diamond", 1, 9);
		special(1, "diamond", 1, 7, 2);
		special(3, "projecthero:deep_pearl", 1, 24, 1);
		special(4, "projecthero:vibranium_shard", 1, 36, 1);
	}
	public static final VillagerProfession TAILOR = make("tailor", SoundEvents.VILLAGER_WORK_SHEPHERD);
	static {
		buys(1, "white_wool", 16, 1);
		buys(1, "string", 16, 1);
		sells(1, "leather_chestplate", 1, 3);
		sells(2, "leather_boots", 1, 2);
		sells(2, "leather", 4, 2);
		buys(3, "phantom_membrane", 2, 1);
		sells(3, "red_banner", 1, 2);
		sells(4, "projecthero:parachute", 1, 8);
		sells(5, "saddle", 1, 6);
		special(1, "leather", 8, 2, 4);
		special(3, "projecthero:utility_belt", 1, 28, 1);
	}
	public static final VillagerProfession COURIER = make("courier", SoundEvents.VILLAGER_WORK_CARTOGRAPHER);
	static {
		buys(1, "paper", 24, 1);
		buys(1, "sugar", 20, 1);
		sells(1, "compass", 1, 3);
		sells(2, "chest", 4, 1);
		sells(2, "rail", 16, 2);
		sells(3, "ender_pearl", 1, 5);
		sells(4, "projecthero:grapple_line", 1, 12);
		sells(5, "shulker_shell", 1, 14);
		special(1, "ender_pearl", 3, 9, 2);
		special(3, "shulker_shell", 2, 18, 1);
		special(2, "projecthero:base_map", 1, 24, 1);
	}
	public static final VillagerProfession PARAMEDIC = make("paramedic", SoundEvents.VILLAGER_WORK_CLERIC);
	static {
		buys(1, "honeycomb", 6, 1);
		sells(1, "honey_bottle", 3, 1);
		sells(2, "glistering_melon_slice", 2, 2);
		buys(2, "melon_slice", 24, 1);
		sells(3, "projecthero:first_aid_kit", 1, 4);
		sells(3, "milk_bucket", 1, 2);
		sells(4, "projecthero:med_kit", 1, 5);
		sells(5, "golden_apple", 1, 8);
		special(1, "projecthero:med_kit", 2, 6, 2);
		special(4, "totem_of_undying", 1, 40, 1);
	}
	public static final VillagerProfession DOCK_WORKER = make("dock_worker", SoundEvents.VILLAGER_WORK_FISHERMAN);
	static {
		buys(1, "kelp", 32, 1);
		sells(1, "cod", 10, 1);
		sells(2, "barrel", 4, 1);
		sells(2, "oak_boat", 1, 1);
		buys(3, "prismarine_shard", 10, 1);
		sells(3, "sponge", 1, 5);
		sells(4, "nautilus_shell", 1, 6);
		sells(5, "projecthero:salvaged_tech", 1, 12);
		special(2, "projecthero:hero_alloy_scrap", 1, 14, 2);
		special(3, "heart_of_the_sea", 1, 32, 1);
	}
	public static final VillagerProfession REPORTER = make("reporter", SoundEvents.VILLAGER_WORK_LIBRARIAN);
	static {
		buys(1, "ink_sac", 5, 1);
		sells(1, "projecthero:daily_bulletin", 1, 1);
		sells(2, "writable_book", 1, 2);
		buys(2, "feather", 24, 1);
		sells(3, "name_tag", 1, 16);
		sells(3, "glow_ink_sac", 3, 1);
		sells(4, "recovery_compass", 1, 20);
		sells(5, "projecthero:research_note", 1, 20);
		special(1, "projecthero:research_note", 1, 16, 1);
		special(3, "projecthero:villain_dossier", 1, 20, 1);
		special(1, "projecthero:torn_base_map", 1, 8, 2);
	}
	public static final VillagerProfession SHOPKEEPER = make("shopkeeper", SoundEvents.VILLAGER_WORK_FARMER);
	static {
		buys(1, "wheat", 22, 1);
		sells(1, "bread", 7, 1);
		sells(1, "apple", 5, 1);
		sells(2, "torch", 24, 1);
		sells(2, "cookie", 16, 2);
		buys(3, "pumpkin", 7, 1);
		sells(3, "lantern", 4, 1);
		sells(4, "slime_ball", 4, 2);
		sells(5, "experience_bottle", 2, 4);
		special(1, "torch", 64, 1, 4);
		special(2, "shulker_box", 1, 24, 1);
	}

	/** What is sold out today, by the specials' place in the list; the last number is the day. */
	private static final AttachmentType<List<Integer>> SOLD = AttachmentRegistry.create(ProjectHeroMod.id("city_trade_specials"), b -> b.persistent(Codec.INT.listOf()));
	private static final Set<String> TOLD = new HashSet<>();

	private CityProfessions() {
	}

	private static VillagerProfession make(String id, SoundEvent sound) {
		VillagerProfession p = new VillagerProfession(id, h -> h.unwrapKey().map(k -> k.location().getNamespace().equals("minecraft") && h.is(net.minecraft.tags.PoiTypeTags.ACQUIRABLE_JOB_SITE)).orElse(false),
				h -> false, ImmutableSet.of(), ImmutableSet.of(), sound);
		ALL.add(p);
		SPECIALS.put(p, new ArrayList<>());
		making = p;
		return Registry.register(BuiltInRegistries.VILLAGER_PROFESSION, ProjectHeroMod.id(id), p);
	}

	private static Item item(String id) {
		ResourceLocation at = ResourceLocation.parse(id);
		return BuiltInRegistries.ITEM.getOptional(at).orElseThrow(() -> new IllegalStateException("City trades: no item " + id));
	}


	private static void later(Runnable r) {
		LATER.add(r);
	}

	private static void sells(int level, String id, int count, int emeralds) {
		VillagerProfession who = making;
		later(() -> ROWS.add(new Row(who, level, true, item(id), count, emeralds, level < 4 ? 12 : 6)));
	}

	private static void buys(int level, String id, int count, int emeralds) {
		VillagerProfession who = making;
		later(() -> ROWS.add(new Row(who, level, false, item(id), count, emeralds, 16)));
	}

	private static void special(int rank, String id, int count, int emeralds, int uses) {
		VillagerProfession who = making;
		later(() -> SPECIALS.get(who).add(new Special(rank, item(id), count, emeralds, uses)));
	}

	static void initialize() {
		for (VillagerProfession p : ALL) {
			for (int level = 1; level <= 5; level++) {
				TradeOfferHelper.registerVillagerOffers(p, level, f -> f.add((trader, random) -> null)); // (the lists have to be there; filled below)
			}
		}
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTING.register(server -> fill());
	}

	private static final int[] SELL_XP = {1, 5, 10, 15, 30}, BUY_XP = {2, 10, 20, 30, 30};

	/** Puts the trades where the game looks for them. */
	static synchronized void fill() {
		if (LATER.isEmpty()) {
			return;
		}
		LATER.forEach(Runnable::run);
		LATER.clear();
		for (VillagerProfession p : ALL) {
			var levels = net.minecraft.world.entity.npc.VillagerTrades.TRADES.get(p);
			for (int level = 1; level <= 5; level++) {
				int l = level;
				levels.put(level, ROWS.stream().filter(r -> r.who == p && r.level == l).map(r -> (net.minecraft.world.entity.npc.VillagerTrades.ItemListing) (trader, random) -> r.sells
						? new MerchantOffer(new ItemCost(Items.EMERALD, r.emeralds), new ItemStack(r.item, r.count), r.uses, SELL_XP[l - 1], 0.05f)
						: new MerchantOffer(new ItemCost(r.item, r.count), new ItemStack(Items.EMERALD, r.emeralds), r.uses, BUY_XP[l - 1], 0.05f))
						.toArray(net.minecraft.world.entity.npc.VillagerTrades.ItemListing[]::new));
			}
		}
	}

	public static List<VillagerProfession> all() {
		return List.copyOf(ALL);
	}

	public static boolean is(VillagerProfession p) {
		return SPECIALS.containsKey(p);
	}

	/**
	 * Who works at a workplace of the vanilla trade {@code p} in a building of this type, as the {@code nth} of that trade there (from
	 * 0). Doctors, firefighters, newspaper sellers, officers and builders stay who they are.
	 */
	public static VillagerProfession at(String building, VillagerProfession p, int nth) {
		if (!BuiltInRegistries.VILLAGER_PROFESSION.getKey(p).getNamespace().equals("minecraft")) {
			return p;
		}
		String t = building.startsWith("old/") ? building.substring(4) : building;
		if (t.contains("hospital")) {
			return p == VillagerProfession.CLERIC && nth < 2 ? p : PARAMEDIC;
		}
		if (t.contains("fire_station") || t.contains("fire_hall")) {
			return p;
		}
		if (t.contains("bulletin") || t.contains("newspaper")) {
			return p == VillagerProfession.LIBRARIAN && nth < 2 ? p : REPORTER;
		}
		if (t.contains("police")) {
			return DETECTIVE;
		}
		if (t.contains("bank")) {
			return BANKER;
		}
		if (t.contains("train") || t.contains("metro")) {
			return COURIER;
		}
		if (t.contains("maintenance")) {
			return MECHANIC;
		}
		return switch (t) {
			case "diner", "grand_hotel", "town_inn" -> p == VillagerProfession.BUTCHER || p == VillagerProfession.FARMER ? CHEF : p;
			case "gas_station", "parking_garage", "depot_west", "depot_east" -> MECHANIC;
			case "power_plant", "factory" -> ENGINEER;
			case "lab", "lab_tower", "observatory" -> SCIENTIST;
			case "university" -> p == VillagerProfession.CLERIC || p == VillagerProfession.CARTOGRAPHER ? SCIENTIST : p;
			case "warehouse", "container_yard" -> DOCK_WORKER;
			case "supermarket", "stalls" -> p == VillagerProfession.BUTCHER ? CHEF : SHOPKEEPER;
			case "shop" -> p == VillagerProfession.ARMORER ? JEWELLER : p == VillagerProfession.SHEPHERD ? TAILOR : p == VillagerProfession.BUTCHER ? CHEF : p == VillagerProfession.FARMER ? SHOPKEEPER : p;
			default -> p;
		};
	}

	// ---------------------------------------------------------------- friends of the City

	/** 0 to 4: how the City in which this villager stands thinks of somebody. */
	private static int standing(ServerLevel level, long city, Player p) {
		return rank(CityLedger.get(level).book(city).reputation(p.getUUID()));
	}

	private static final int[] FROM = {0, 150, 400, 750, 1000};
	private static final double[] OFF = {0, 0.05, 0.1, 0.15, 0.25};

	static int rank(int reputation) {
		int r = 0;
		while (r < 4 && reputation >= FROM[r + 1]) {
			r++;
		}
		return r;
	}

	/** When somebody starts to trade (vanilla has just worked out its own special prices). */
	public static void opened(Villager v, Player player) {
		if (!(v.level() instanceof ServerLevel level) || !(player instanceof ServerPlayer p) || !CityConfig.get().jobs.reputationTrades) {
			return;
		}
		closed(v); // (goods from a talk that never ended, after a crash)
		long city = CityStreets.cityOf(level, v.blockPosition());
		if (city == 0) {
			return;
		}
		int rank = standing(level, city, p);
		for (MerchantOffer o : v.getOffers()) {
			int base = o.getBaseCostA().getCount();
			o.addToSpecialPriceDiff(-(int) Math.round(base * OFF[rank]));
		}
		int next = stock(level, v, rank);
		if (next > 0 && TOLD.add(p.getUUID() + " " + v.getUUID() + " " + rank)) {
			p.sendSystemMessage(Component.translatable("job.projecthero.trade.more", v.getDisplayName(), Component.translatable("screen.projecthero.city_table.rank." + new String[] {"newcomer", "known", "trusted",
					"respected", "hero"}[next])).withStyle(ChatFormatting.GRAY));
		}
	}

	/** Brings out what somebody of this rank may buy. The next rank with more, or 0. */
	static int stock(ServerLevel level, Villager v, int rank) {
		List<Special> all = SPECIALS.getOrDefault(v.getVillagerData().getProfession(), List.of());
		List<Integer> sold = sold(level, v, all.size());
		int next = 0;
		for (int i = 0; i < all.size(); i++) {
			if (all.get(i).rank <= rank) {
				v.getOffers().add(all.get(i).offer(sold.get(i)));
			} else if (next == 0) {
				next = all.get(i).rank;
			}
		}
		return next;
	}

	private static List<Integer> sold(ServerLevel level, Villager v, int n) {
		int day = (int) (level.getDayTime() / 24000);
		List<Integer> l = v.getAttached(SOLD);
		if (l == null || l.size() != n + 1 || l.get(n) != day) {
			l = new ArrayList<>(java.util.Collections.nCopies(n, 0));
			l.add(day);
		}
		return l;
	}

	/** When the trade is over: what only friends get goes back under the counter. */
	public static void closed(Villager v) {
		List<Special> all = SPECIALS.getOrDefault(v.getVillagerData().getProfession(), List.of());
		if (all.isEmpty() || !(v.level() instanceof ServerLevel level)) {
			return;
		}
		List<Integer> sold = new ArrayList<>(sold(level, v, all.size()));
		boolean any = false;
		for (int i = 0; i < all.size(); i++) {
			Special s = all.get(i);
			for (var it = v.getOffers().iterator(); it.hasNext();) {
				MerchantOffer o = it.next();
				if (s.is(o)) {
					sold.set(i, Math.max(sold.get(i), o.getUses()));
					it.remove();
					any = true;
				}
			}
		}
		if (any) {
			v.setAttached(SOLD, List.copyOf(sold));
		}
	}

	public static void clearSessionState() {
		TOLD.clear();
	}
}
