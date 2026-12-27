package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.city.CityArea;
import com.projecthero.mod.city.CityLocator;
import com.projecthero.mod.city.CityOfficePayload;
import com.projecthero.mod.city.CityRepair;
import com.projecthero.mod.city.CitySavedData;
import com.projecthero.mod.crime.CrimeEvent;
import com.projecthero.mod.crime.CrimeVillages;
import com.projecthero.mod.crime.Crimes;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * City v2 part 4: what happens behind the City Table and the Crime Board. Everybody who has one open gets it afresh every
 * second (and at once when somebody pays), so all of them see the same. Crimes are written into the {@link CityLedger} as
 * they end; a crook who got away gets a name and a poster, and turns up again in a later crime.
 */
public final class CityOffice {
	/** The projects at the City Table, by number. */
	public static final int OFFICERS = 0;
	public static final int LIGHTS = 1;
	public static final int HOSPITAL = 2;
	private static final int[] COST = {64, 40, 128};
	static final int OFFICERS_EACH = 2;
	static final int MOST_OFFICERS = 8;
	/** How safe a quiet City is without any help, and what each officer adds. */
	static final double SAFE = 0.75;
	static final double SAFE_OFFICER = 0.03;
	private static final int POSTERS = 3;
	private static final int REACH = 10;
	private static final String[] CROOKS = {"Slick Marv", "Nails Denton", "Lefty Crane", "Rosco Vane", "Two-Tone Tully", "Crowbar Kit", "Mags Moran", "Shivers", "Dutch Pike", "Ace Harlan",
			"Mumbles", "Red Coyle", "Sly Benson", "Knuckles Roe", "Whisper Dane", "Bricks Malone", "Fingers Fenn", "Snake Tarrow", "Jinx Corley", "Gravel Gus"};

	private record View(ResourceKey<Level> dimension, BlockPos pos, long city, boolean board) {
	}

	private static final Map<UUID, View> VIEWS = new HashMap<>();
	/** Who has been sent which City's map. */
	private static final Map<UUID, Set<Long>> MAPS = new HashMap<>();
	/** Wanted crooks taking part in a crime right now: the crook's id to the number of their name. */
	private static final Map<UUID, Integer> SEEN_AGAIN = new HashMap<>();

	private CityOffice() {
	}

	static void initialize() {
		PayloadTypeRegistry.playS2C().register(CityOfficePayload.TYPE, CityOfficePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(CityOfficePayload.Map.TYPE, CityOfficePayload.Map.CODEC);
		PayloadTypeRegistry.playC2S().register(CityOfficePayload.Action.TYPE, CityOfficePayload.Action.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(CityOfficePayload.Action.TYPE, (payload, ctx) -> {
			if (payload.project() < 0) {
				VIEWS.remove(ctx.player().getUUID());
			} else {
				pay(ctx.player(), payload.project());
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> server.execute(() -> {
			VIEWS.remove(h.player.getUUID());
			MAPS.remove(h.player.getUUID());
		}));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 == 0) {
				refresh(server);
			}
		});
		Crimes.addListener(new Crimes.CrimeListener() {
			@Override
			public void onBegin(ServerLevel level, CrimeEvent crime) {
				begun(level, crime);
			}

			@Override
			public void onCrookDown(ServerLevel level, CrimeEvent crime, Mob crook, ServerPlayer by) {
				caught(level, crime, crook, by);
			}

			@Override
			public void onEnd(ServerLevel level, CrimeEvent crime, boolean stopped) {
				ended(level, crime, stopped);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((e, source) -> {
			if (e instanceof Villager v && source.getEntity() instanceof ServerPlayer p && v.level() instanceof ServerLevel level) {
				long city = cityAt(level, v.blockPosition());
				if (city != 0) {
					CityLedger.reputation(level, city, p.getUUID(), -50);
				}
			}
		});
	}

	// ---------------------------------------------------------------- which City

	/** The City here (old or new), or 0. */
	static long cityAt(ServerLevel level, BlockPos pos) {
		CityPlan p = BigCities.at(level, pos);
		if (p != null) {
			return p.id();
		}
		CityArea a = CityLocator.cityAround(level, pos);
		return a == null ? 0 : a.id();
	}

	/** What a City is called, or null if there is none here. */
	public static String nameAt(ServerLevel level, BlockPos pos) {
		CityPlan p = BigCities.at(level, pos);
		if (p != null) {
			return name(p);
		}
		CityArea a = CityLocator.cityAround(level, pos);
		return a == null ? null : name(a);
	}

	static String name(CityPlan p) {
		return CrimeVillages.nameFor(new BlockPos(p.cx, 0, p.cz));
	}

	private static String name(CityArea a) {
		return CrimeVillages.nameFor(new BlockPos(a.bounds().getCenter().getX(), 0, a.bounds().getCenter().getZ()));
	}

	// ---------------------------------------------------------------- looking

	public static void open(ServerPlayer player, BlockPos pos, boolean board) {
		ServerLevel level = player.serverLevel();
		long city = cityAt(level, pos);
		if (city == 0) {
			player.displayClientMessage(Component.translatable("block.projecthero.city_furniture.no_city"), true);
			return;
		}
		View v = new View(level.dimension(), pos.immutable(), city, board);
		CompoundTag t = data(level, v);
		if (t == null) {
			return;
		}
		VIEWS.put(player.getUUID(), v);
		map(player, level, pos);
		send(player, v, t, true);
	}

	private static void send(ServerPlayer p, View v, CompoundTag t, boolean open) {
		CompoundTag mine = t.copy();
		mine.putInt("Reputation", CityLedger.get(p.serverLevel()).book(v.city).reputation(p.getUUID()));
		ServerPlayNetworking.send(p, new CityOfficePayload(v.board, open, mine));
	}

	private static void map(ServerPlayer p, ServerLevel level, BlockPos pos) {
		CityPlan plan = BigCities.at(level, pos);
		Set<Long> has = MAPS.computeIfAbsent(p.getUUID(), k -> new HashSet<>());
		if (plan == null || has.contains(plan.id())) {
			return;
		}
		CityMap.Image img = CityMap.of(plan);
		if (img != null) {
			has.add(plan.id());
			ServerPlayNetworking.send(p, new CityOfficePayload.Map(plan.id(), img.size(), img.packed()));
		}
	}

	private static void refresh(MinecraftServer server) {
		if (VIEWS.isEmpty()) {
			return;
		}
		Map<Long, CompoundTag[]> fresh = new HashMap<>();
		VIEWS.entrySet().removeIf(e -> {
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			View v = e.getValue();
			if (p == null || !p.isAlive() || p.level().dimension() != v.dimension || p.blockPosition().distManhattan(v.pos) > 3 * REACH) {
				return true;
			}
			CompoundTag[] both = fresh.computeIfAbsent(v.city, k -> new CompoundTag[2]);
			int i = v.board ? 1 : 0;
			if (both[i] == null) {
				both[i] = data(p.serverLevel(), v);
			}
			if (both[i] == null) {
				return true;
			}
			map(p, p.serverLevel(), v.pos);
			send(p, v, both[i], false);
			return false;
		});
	}

	/** Everybody at a table or board of this City gets it again now. */
	static void refreshNow(MinecraftServer server) {
		refresh(server);
	}

	private static CompoundTag address(StreetNames.Address a) {
		CompoundTag t = new CompoundTag();
		t.putString("Building", a.building());
		t.putString("Street", a.street());
		t.putInt("Number", a.number());
		return t;
	}

	/** Address and place of something, as the screens want it. */
	public static CompoundTag placeTag(ServerLevel level, BlockPos at) {
		return place(BigCities.at(level, at), at);
	}

	/** Lang key of the district here, or empty. */
	public static String district(ServerLevel level, BlockPos at) {
		CityPlan p = BigCities.at(level, at);
		return p == null ? "" : "city.projecthero.district." + p.districtAt(at.getX() - p.cx, at.getZ() - p.cz).name().toLowerCase(java.util.Locale.ROOT);
	}

	private static CompoundTag place(CityPlan plan, BlockPos at) {
		CompoundTag t = plan == null ? new CompoundTag() : address(StreetNames.at(plan, at));
		t.putInt("X", at.getX());
		t.putInt("Z", at.getZ());
		return t;
	}

	private static CompoundTag data(ServerLevel level, View v) {
		CityPlan plan = BigCities.at(level, v.pos);
		CityArea area = plan != null ? BigCities.area(plan) : CityLocator.cityAround(level, v.pos);
		if (area == null || area.id() != v.city) {
			return null;
		}
		return v.board ? board(level, plan, area) : table(level, plan, area);
	}

	private static CompoundTag head(ServerLevel level, CityPlan plan, CityArea area) {
		CompoundTag t = new CompoundTag();
		t.putString("Name", plan != null ? name(plan) : name(area));
		t.putLong("City", area.id());
		t.putLong("Today", CityLedger.today(level));
		t.putBoolean("Big", plan != null);
		t.putInt("X0", area.bounds().minX());
		t.putInt("Z0", area.bounds().minZ());
		t.putInt("Size", plan != null ? plan.size : Math.max(area.bounds().getXSpan(), area.bounds().getZSpan()));
		return t;
	}

	static CompoundTag table(ServerLevel level, CityPlan plan, CityArea area) {
		CompoundTag t = head(level, plan, area);
		CityLedger ledger = CityLedger.get(level);
		CityLedger.Book b = ledger.book(area.id());
		Citizens.Town town = plan == null || !Citizens.active() ? null : Citizens.get(level).town(plan.id());
		if (town != null) {
			long today = CityLedger.today(level);
			t.putInt("People", town.people().size());
			t.putInt("Full", Citizens.full(level, plan));
			t.putInt("Safety", (int) Math.round(town.safety() * 100));
			t.putIntArray("Week", new int[] {b.count(CityLedger.Entry.BORN, today, CityLedger.DAYS), b.count(CityLedger.Entry.MOVED_IN, today, CityLedger.DAYS),
					b.count(CityLedger.Entry.DIED, today, CityLedger.DAYS)});
			ListTag projects = new ListTag();
			for (int i = 0; i < COST.length; i++) {
				CompoundTag x = new CompoundTag();
				x.putInt("Id", i);
				x.putInt("Cost", COST[i]);
				x.putBoolean("Done", done(plan, b, i));
				if (i == OFFICERS) {
					x.putInt("Count", b.officers);
				} else if (i == LIGHTS) {
					District d = nextDark(plan, b);
					x.putString("District", d == null ? "" : d.name().toLowerCase(java.util.Locale.ROOT));
				} else {
					x.putInt("Count", b.saved);
				}
				projects.add(x);
			}
			t.put("Projects", projects);
		}
		CityRepair.Stats s = CityRepair.stats(level, area);
		CitySavedData.CityRecord rec = CitySavedData.get(level).city(area.id());
		if (s.blocksLeft() == 0 || rec.blocksRebuilt < b.rebuiltBefore) {
			b.rebuiltBefore = rec.blocksRebuilt;
			ledger.setDirty();
		}
		t.putInt("Left", s.blocksLeft());
		t.putInt("Rebuilt", (int) Math.min(Integer.MAX_VALUE, rec.blocksRebuilt - b.rebuiltBefore));
		t.putInt("Builders", s.buildersWanted());
		t.putInt("AtWork", s.atWork().size());
		ListTag teams = new ListTag();
		for (CityRepair.Team x : s.teams()) {
			CompoundTag c = place(plan, x.pos());
			c.putInt("Step", x.step().ordinal());
			c.putInt("Percent", x.percent());
			c.putInt("Crew", x.builders());
			teams.add(c);
		}
		t.put("Teams", teams);
		return t;
	}

	static CompoundTag board(ServerLevel level, CityPlan plan, CityArea area) {
		CompoundTag t = head(level, plan, area);
		CityLedger.Book b = CityLedger.get(level).book(area.id());
		long today = CityLedger.today(level);
		int[] stopped = new int[CityLedger.DAYS];
		int[] succeeded = new int[CityLedger.DAYS];
		for (int i = 0; i < CityLedger.DAYS; i++) {
			long day = today - CityLedger.DAYS + 1 + i;
			stopped[i] = b.count(CityLedger.Entry.STOPPED, day, 1);
			succeeded[i] = b.count(CityLedger.Entry.SUCCEEDED, day, 1);
		}
		t.putIntArray("Stopped", stopped);
		t.putIntArray("Succeeded", succeeded);
		ListTag active = new ListTag();
		for (CrimeEvent c : Crimes.active(level.getServer())) {
			if (c.dimension() == level.dimension() && c.state().active() && c.runTicks() > 0 && cityAt(level, c.center()) == area.id()) {
				CompoundTag x = place(plan, BlockPos.containing(c.where(level)));
				x.putString("Crime", c.crimeType().nameKey());
				x.putInt("Seconds", (int) (c.runTicks() / 20));
				active.add(x);
			}
		}
		t.put("Active", active);
		ListTag wanted = new ListTag();
		for (CityLedger.Wanted w : b.wanted) {
			CompoundTag x = place(plan, BlockPos.of(w.place));
			x.putString("Name", CROOKS[Math.floorMod(w.name, CROOKS.length)]);
			x.putInt("Face", w.face);
			x.putString("Crime", w.crime);
			x.putInt("Bounty", w.bounty);
			wanted.add(x);
		}
		t.put("Wanted", wanted);
		t.put("Bases", com.projecthero.mod.city.lair.Lairs.board(level, area.id()));
		t.put("Attack", com.projecthero.mod.city.attack.CityAttacks.board(level, area.id()));
		return t;
	}

	// ---------------------------------------------------------------- paying

	private static District nextDark(CityPlan p, CityLedger.Book b) {
		for (District d : CityLights.districts(p)) {
			if (!b.lit(d)) {
				return d;
			}
		}
		return null;
	}

	private static boolean done(CityPlan p, CityLedger.Book b, int project) {
		return switch (project) {
			case OFFICERS -> b.officers >= MOST_OFFICERS;
			case LIGHTS -> nextDark(p, b) == null;
			default -> b.hospital;
		};
	}

	private static int emeralds(ServerPlayer p) {
		return p.getInventory().countItem(Items.EMERALD);
	}

	/** Pays for a project at the table this player has open. True if it was done. */
	static boolean pay(ServerPlayer player, int project) {
		View v = VIEWS.get(player.getUUID());
		ServerLevel level = player.serverLevel();
		if (v == null || v.board || project < 0 || project >= COST.length || level.dimension() != v.dimension || player.isSpectator()
				|| player.distanceToSqr(v.pos.getCenter()) > REACH * REACH) {
			return false;
		}
		CityPlan plan = BigCities.at(level, v.pos);
		CityPlaces places = plan == null ? null : CityPlaces.of(plan);
		Citizens.Town town = places == null || !Citizens.active() ? null : Citizens.get(level).town(plan.id());
		if (town == null) {
			return false;
		}
		CityLedger ledger = CityLedger.get(level);
		CityLedger.Book b = ledger.book(plan.id());
		if (done(plan, b, project)) {
			refresh(level.getServer()); // somebody else was faster
			return false;
		}
		if (!player.getAbilities().instabuild) {
			if (emeralds(player) < COST[project]) {
				player.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.8f, 1f);
				return false;
			}
			player.getInventory().clearOrCountMatchingItems(s -> s.is(Items.EMERALD), COST[project], player.inventoryMenu.getCraftSlots());
			player.containerMenu.broadcastChanges();
		}
		Component what;
		switch (project) {
			case OFFICERS -> {
				b.officers += OFFICERS_EACH;
				Citizens.hire(level, plan, places, town, OFFICERS_EACH);
				what = Component.translatable("screen.projecthero.city_table.project.officers");
			}
			case LIGHTS -> {
				District d = nextDark(plan, b);
				b.lit |= 1 << d.ordinal();
				CityLights.light(level, plan, b);
				what = Component.translatable("screen.projecthero.city_table.project.lights", districtName(d));
			}
			default -> {
				b.hospital = true;
				what = Component.translatable("screen.projecthero.city_table.project.hospital");
			}
		}
		CityLedger.reputation(level, plan.id(), player.getUUID(), COST[project] / 4);
		ledger.setDirty();
		level.playSound(null, v.pos, SoundEvents.VILLAGER_CELEBRATE, SoundSource.BLOCKS, 1f, 1f);
		level.playSound(null, v.pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.6f, 0.8f);
		for (ServerPlayer p : level.players()) {
			if (plan.covers(p.blockPosition().getX() >> 4, p.blockPosition().getZ() >> 4, 0)) {
				p.sendSystemMessage(Component.translatable("screen.projecthero.city_table.paid", player.getDisplayName(), what, name(plan)).withStyle(ChatFormatting.GREEN));
			}
		}
		refresh(level.getServer());
		return true;
	}

	static Component districtName(District d) {
		return Component.translatable("city.projecthero.district." + d.name().toLowerCase(java.util.Locale.ROOT));
	}

	// ---------------------------------------------------------------- crimes

	/** Extra lamps keep crooks away: is a crime at this spot called off tonight? */
	public static boolean tooBright(ServerLevel level, BlockPos pos) {
		CityPlan p = BigCities.at(level, pos);
		return p != null && level.isNight() && CityLedger.get(level).book(p.id()).lit(p.districtAt(pos.getX() - p.cx, pos.getZ() - p.cz)) && level.random.nextInt(5) < 3;
	}

	/** What stands for the big City around a position in the crimes' own notes, or null. */
	public static BlockPos cityKey(ServerLevel level, BlockPos pos) {
		CityPlan p = BigCities.at(level, pos);
		return p == null ? null : new BlockPos(p.cx, 0, p.cz);
	}

	/** A spot on a pavement near a player for a crime to happen, or null. */
	public static BlockPos crimeSpot(ServerLevel level, BlockPos around) {
		CityPlan p = BigCities.at(level, around);
		if (p == null) {
			return null;
		}
		for (int i = 0; i < 40; i++) {
			double angle = level.random.nextDouble() * Math.PI * 2;
			double far = 24 + level.random.nextInt(40);
			int u = around.getX() - p.cx + (int) (Math.cos(angle) * far);
			int v = around.getZ() - p.cz + (int) (Math.sin(angle) * far);
			if (Math.max(Math.abs(u), Math.abs(v)) >= p.half || p.surfaceAt(u, v) != CityPlan.PAVEMENT) {
				continue;
			}
			BlockPos at = CrimeVillages.groundAt(level, u + p.cx, v + p.cz, (int) Math.floor(p.groundAt(u, v)) + 1, 2);
			if (at != null) {
				return at;
			}
		}
		return null;
	}

	private static void begun(ServerLevel level, CrimeEvent crime) {
		long city = cityAt(level, crime.center());
		if (city == 0) {
			return;
		}
		List<CityLedger.Wanted> wanted = CityLedger.get(level).book(city).wanted;
		List<Mob> crooks = crime.crooks(level);
		List<CityLedger.Wanted> free = wanted.stream().filter(w -> !SEEN_AGAIN.containsValue(w.name)).toList();
		if (free.isEmpty() || crooks.isEmpty() || level.random.nextInt(3) == 0) {
			return;
		}
		// one of those on the posters is back
		CityLedger.Wanted w = free.get(level.random.nextInt(free.size()));
		Mob crook = crooks.get(level.random.nextInt(crooks.size()));
		crook.setCustomName(Component.translatable("entity.projecthero.wanted_crook", CROOKS[Math.floorMod(w.name, CROOKS.length)]).withStyle(ChatFormatting.GOLD));
		crook.setCustomNameVisible(true);
		SEEN_AGAIN.put(crook.getUUID(), w.name);
		w.place = crime.center().asLong();
		CityLedger.get(level).setDirty();
	}

	private static void caught(ServerLevel level, CrimeEvent crime, Mob crook, ServerPlayer by) {
		Integer name = SEEN_AGAIN.remove(crook.getUUID());
		long city = name == null ? 0 : cityAt(level, crime.center());
		if (city == 0) {
			return;
		}
		CityLedger ledger = CityLedger.get(level);
		for (CityLedger.Wanted w : List.copyOf(ledger.book(city).wanted)) {
			if (w.name == name) {
				UUID top = crime.topHelper();
				bringIn(level, city, w, by != null ? by : top == null ? null : level.getServer().getPlayerList().getPlayer(top));
			}
		}
	}

	/** What a crook is called. */
	public static Component crook(int name) {
		return Component.literal(CROOKS[Math.floorMod(name, CROOKS.length)]);
	}

	/** Somebody off the posters is caught: the poster comes down and {@code hero} (or nobody) gets the bounty. */
	public static void bringIn(ServerLevel level, long city, CityLedger.Wanted w, ServerPlayer hero) {
		CityLedger ledger = CityLedger.get(level);
		if (!ledger.book(city).wanted.remove(w)) {
			return;
		}
		ledger.setDirty();
		if (hero != null) {
			ItemStack pay = new ItemStack(Items.EMERALD, w.bounty);
			if (!hero.getInventory().add(pay)) {
				hero.drop(pay, false);
			}
			CityLedger.reputation(level, city, hero.getUUID(), 25);
			hero.sendSystemMessage(Component.translatable("screen.projecthero.crime_board.bounty", crook(w.name), w.bounty).withStyle(ChatFormatting.GOLD));
		}
	}

	private static void ended(ServerLevel level, CrimeEvent crime, boolean stopped) {
		long city = cityAt(level, crime.center());
		if (city == 0) {
			return;
		}
		CityLedger.note(level, city, stopped ? CityLedger.Entry.STOPPED : CityLedger.Entry.SUCCEEDED);
		CityLedger ledger = CityLedger.get(level);
		CityLedger.Book b = ledger.book(city);
		CityPlan plan = BigCities.at(level, crime.center());
		Citizens.Town town = plan == null || !Citizens.active() ? null : Citizens.get(level).town(plan.id());
		if (town != null) {
			town.feel(stopped ? 0.02 : -0.04);
		}
		CityLedger.Wanted known = null;
		for (UUID crook : crime.ownedBefore()) {
			Integer name = SEEN_AGAIN.remove(crook);
			if (name != null) {
				known = b.wanted.stream().filter(w -> w.name == name).findFirst().orElse(null);
			}
		}
		if (stopped) {
			UUID top = crime.topHelper();
			for (UUID who : crime.helpers()) {
				CityLedger.reputation(level, city, who, who.equals(top) ? 30 : 20);
			}
			return;
		}
		if (known != null) { // got away with it again
			known.bounty = Math.min(64, known.bounty + 10);
			known.crime = crime.crimeType().nameKey();
			known.place = crime.center().asLong();
		} else if (b.wanted.size() < POSTERS) {
			List<Integer> names = new ArrayList<>();
			for (int i = 0; i < CROOKS.length; i++) {
				int n = i;
				if (b.wanted.stream().noneMatch(w -> w.name == n)) {
					names.add(i);
				}
			}
			b.wanted.add(new CityLedger.Wanted(names.get(level.random.nextInt(names.size())), level.random.nextInt(3), crime.crimeType().nameKey(), 10 + level.random.nextInt(11),
					crime.center().asLong()));
		}
		ledger.setDirty();
	}

	static void clear() {
		VIEWS.clear();
		MAPS.clear();
		SEEN_AGAIN.clear();
		CityMap.clear();
	}
}
