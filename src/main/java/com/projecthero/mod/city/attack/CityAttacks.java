package com.projecthero.mod.city.attack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.city.CityArea;
import com.projecthero.mod.city.CityLocator;
import com.projecthero.mod.city.CityRepair;
import com.projecthero.mod.city.big.AttackPlaces;
import com.projecthero.mod.city.big.Citizens;
import com.projecthero.mod.city.big.CityLedger;
import com.projecthero.mod.city.big.CityOffice;
import com.projecthero.mod.city.big.CityStreets;
import com.projecthero.mod.crime.CrimeAI;
import com.projecthero.mod.crime.CrimeConfig;
import com.projecthero.mod.crime.CrimeVillages;
import com.projecthero.mod.crime.Crimes;
import com.projecthero.mod.event.EventInstance;
import com.projecthero.mod.event.EventManager;
import com.projecthero.mod.event.EventTypes;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;

/**
 * City v2 part 7: when a supervillain comes for a City, and what it leaves behind. Every seven to ten days, only while somebody is there
 * to do something about it, and never without a warning: who it is and which district they want is known five minutes before. A City that
 * loses is less safe for three days and gets over it; one that wins celebrates, and once more when everything stands again.
 */
public final class CityAttacks extends SavedData {
	public static final String TAG = "projecthero_city_attack";
	public static final SoundEvent SIREN = Registry.register(BuiltInRegistries.SOUND_EVENT, ProjectHeroMod.id("city.siren"), SoundEvent.createVariableRangeEvent(ProjectHeroMod.id("city.siren")));

	private static final String FILE = "projecthero_city_attacks";
	private static final SavedData.Factory<CityAttacks> FACTORY = new SavedData.Factory<>(CityAttacks::new, CityAttacks::load, null);
	private static final long DAY = 24000;

	/** Everybody who came with a villain since the server started, and the hostages: whoever else carries {@link #TAG} is left over from before. */
	static final Set<UUID> HELD = ConcurrentHashMap.newKeySet();
	/** Hostages that were let go, and when they are home. */
	private static final Map<UUID, Long> HOME = new HashMap<>();
	private static final List<Party> PARTIES = new ArrayList<>();

	private static final class Party {
		final ServerLevel level;
		final long city;
		final BlockPos at;
		final long until;

		Party(ServerLevel level, long city, BlockPos at, long until) {
			this.level = level;
			this.city = city;
			this.at = at;
			this.until = until;
		}
	}

	/** One City's troubles. */
	private static final class Record {
		/** Day time of the next warning, or -1. */
		long next = -1;
		/** Who is on the way, or null. */
		VillainKind who;
		VillainKind last;
		BlockPos at;
		String district = "";
		/** Ticks until they are here. They only pass while somebody is in the City. */
		int left;
		int waited;
		/** Game time until which the City has not got over the last one. */
		long shaken;
		/** Game time from which on it may celebrate that everything stands again, or 0. */
		long rebuilt;
		BlockPos square;
		/** Game time somebody was last in the City. */
		long seen;
	}

	private final Map<Long, Record> all = new HashMap<>();
	/** Day time of the last attack on any City of this world, or -1. */
	private long lastAny = -1;

	private CityAttacks() {
	}

	private static CityAttacks get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(FACTORY, FILE);
	}

	private static CrimeConfig.Attacks config() {
		return CrimeConfig.attacks();
	}

	public static void initialize() {
		CityVillain.initialize();
		EventTypes.register(CityAttack.TYPE_ID, CityAttack::new);
		PayloadTypeRegistry.playS2C().register(AttackBannerPayload.TYPE, AttackBannerPayload.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(CityAttacks::tick);
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (e.getTags().contains(TAG) && !HELD.contains(e.getUUID())) {
				level.getServer().execute(e::discard);
			}
		});
		// v0.18.11 (user): hostages can be cut loose, by holding use on them
		net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((p, world, hand, e, hit) -> {
			if (world instanceof ServerLevel level && p instanceof ServerPlayer sp && !sp.isSpectator() && e instanceof Villager v && HELD.contains(v.getUUID())) {
				for (EventInstance i : EventManager.active(level.getServer())) {
					if (i instanceof CityAttack a && a.dimension() == level.dimension() && a.untie(level, sp, v)) {
						return net.minecraft.world.InteractionResult.SUCCESS;
					}
				}
			}
			return net.minecraft.world.InteractionResult.PASS;
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, source, base, taken, blocked) -> {
			if (e instanceof Mob m && !(e instanceof CityVillain) && HELD.contains(e.getUUID()) && source.getEntity() instanceof ServerPlayer p && EventManager.owning(m) instanceof CityAttack a) {
				a.helped(p.getUUID(), taken);
			}
		});
	}

	public static void clearSessionState() {
		HELD.clear();
		HOME.clear();
		PARTIES.clear();
	}

	// ---------------------------------------------------------------- the clock

	private static void tick(MinecraftServer server) {
		parties(server);
		if (server.getTickCount() % 20 != 7) {
			return;
		}
		HOME.entrySet().removeIf(e -> {
			for (ServerLevel level : server.getAllLevels()) {
				if (level.getEntity(e.getKey()) instanceof Villager v) {
					if (level.getGameTime() < e.getValue()) {
						return false;
					}
					level.sendParticles(ParticleTypes.POOF, v.getX(), v.getY() + 1, v.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
					v.discard();
				}
			}
			HELD.remove(e.getKey());
			return true;
		});
		for (ServerLevel level : server.getAllLevels()) {
			if (level.players().isEmpty()) {
				continue;
			}
			Map<Long, List<ServerPlayer>> cities = new HashMap<>();
			for (ServerPlayer p : level.players()) {
				if (!p.isSpectator() && p.isAlive()) {
					long c = CityStreets.cityOf(level, p.blockPosition());
					if (c != 0) {
						cities.computeIfAbsent(c, k -> new ArrayList<>()).add(p);
					}
				}
			}
			if (!cities.isEmpty()) {
				CityAttacks data = get(level);
				cities.forEach((c, players) -> data.second(level, c, players));
			}
		}
	}

	/** Once a second for a City with somebody in it. */
	private void second(ServerLevel level, long city, List<ServerPlayer> players) {
		long day = level.getDayTime();
		Record r = all.get(city);
		if (r == null) {
			all.put(city, r = new Record());
		}
		setDirty();
		if (r.next < 0 || r.next - day > (long) (Math.max(CrimeConfig.trigger().cityAttackDaysMax, CrimeConfig.trigger().cityAttackFirstDaysMax) + 1) * DAY) { // (or somebody turned the clock back)
			r.next = day + days(level, CrimeConfig.trigger().cityAttackFirstDaysMin, CrimeConfig.trigger().cityAttackFirstDaysMax);
		}
		long now = level.getGameTime();
		if (now - r.seen > 1200 || now < r.seen) { // just arrived: a few quiet minutes first
			r.next = Math.max(r.next, day + 4000);
		}
		r.seen = now;
		if (r.rebuilt > 0 && level.getGameTime() > r.rebuilt) {
			r.rebuilt = level.getGameTime() + 200;
			CityArea area = CityLocator.cityAround(level, players.get(0).blockPosition());
			if (area != null && area.id() == city && CityRepair.stats(level, area).blocksLeft() == 0) {
				r.rebuilt = 0;
				tell(players, Component.translatable("event.projecthero.attack.rebuilt", name(level, players)).withStyle(ChatFormatting.GREEN));
				party(level, city, r.square == null ? players.get(0).blockPosition() : r.square, 600);
			}
		}
		CityAttack running = running(level, city);
		if (running != null) {
			return;
		}
		boolean may = CrimeConfig.trigger().cityAttacks && Crimes.enabled(level) && level.getDifficulty() != Difficulty.PEACEFUL;
		if (!may) {
			r.who = null;
			return;
		}
		if (r.who == null) {
			if (day >= r.next && lastAny >= 0 && day >= lastAny && day < lastAny + 2 * DAY) { // not one City after the other
				r.next = lastAny + 2 * DAY;
			}
			if (day >= r.next && !Crimes.otherEventNear(level, players.get(0).blockPosition())) {
				warn(level, r, players, null, config().warningTicks);
			}
			return;
		}
		r.left -= 20;
		if (r.left > 0) {
			if (r.left <= 1200 && r.left > 1180) {
				tell(players, Component.translatable("event.projecthero.attack.minute", r.who.title(), district(r)).withStyle(ChatFormatting.RED));
				siren(level, r.at, List.of());
			}
			return;
		}
		// here they are; but somebody should be there to see it
		BlockPos at = r.at;
		boolean near = players.stream().anyMatch(p -> p.distanceToSqr(at.getX(), p.getY(), at.getZ()) < 120 * 120);
		if (!near || !level.isPositionEntityTicking(at)) {
			r.waited += 20;
			if (r.waited % 600 == 20) {
				for (ServerPlayer p : players) {
					p.sendSystemMessage(Component.translatable("event.projecthero.attack.waiting", r.who.title(), district(r), CrimeVillages.hint(p.getX(), p.getZ(), at.getX(), at.getZ())).withStyle(ChatFormatting.RED));
				}
			}
			if (r.waited >= config().waitTicks) { // then they come to you
				warn(level, r, players, r.who, 400);
			}
			return;
		}
		if (Crimes.otherEventNear(level, at)) {
			r.left = 200;
			return;
		}
		if (start(level, city, r.who, r.at, r.district) == null) {
			r.left = 600;
		}
	}

	private static long days(ServerLevel level, double min, double max) {
		return (long) ((min + level.random.nextDouble() * Math.max(0, max - min)) * DAY);
	}

	private void warn(ServerLevel level, Record r, List<ServerPlayer> players, VillainKind who, int ticks) {
		ServerPlayer p = players.get(level.random.nextInt(players.size()));
		AttackPlaces.Place at = AttackPlaces.choose(level, p.blockPosition());
		if (at == null) {
			return;
		}
		if (who == null) {
			List<VillainKind> k = new ArrayList<>(Arrays.asList(VillainKind.values()));
			k.remove(r.last);
			who = k.get(level.random.nextInt(k.size()));
		}
		r.who = who;
		r.at = at.at();
		r.district = at.district();
		r.left = ticks;
		r.waited = 0;
		setDirty();
		Component where = district(r);
		for (ServerPlayer o : players) {
			o.sendSystemMessage(Component.translatable("event.projecthero.attack.warning", who.title(), where, Math.max(1, Math.round(ticks / 1200f)), CrimeVillages.hint(o.getX(), o.getZ(), r.at.getX(), r.at.getZ())).withStyle(ChatFormatting.RED));
			banner(o, Component.translatable("event.projecthero.attack.alert"), Component.translatable("event.projecthero.attack.alert.coming", who.title(), where), 160);
			o.playNotifySound(SIREN, SoundSource.HOSTILE, 0.5f, 1);
		}
	}

	private static Component district(Record r) {
		return r.district.isEmpty() ? Component.translatable("event.projecthero.attack.the_city") : Component.translatable(r.district);
	}

	private static Component name(ServerLevel level, List<ServerPlayer> players) {
		String n = CityOffice.nameAt(level, players.get(0).blockPosition());
		return n == null ? Component.translatable("event.projecthero.attack.the_city") : Component.literal(n);
	}

	private static void tell(List<ServerPlayer> players, Component c) {
		players.forEach(p -> p.sendSystemMessage(c));
	}

	public static void banner(ServerPlayer p, Component title, Component text, int ticks) {
		ServerPlayNetworking.send(p, new AttackBannerPayload(title, text, ticks, true));
	}

	/** Over the whole district: from its middle and from the shelters. */
	static void siren(ServerLevel level, BlockPos at, List<BlockPos> shelters) {
		level.playSound(null, at.above(12), SIREN, SoundSource.HOSTILE, 5, 1);
		for (int i = 0; i < Math.min(2, shelters.size()); i++) {
			level.playSound(null, shelters.get(i).above(4), SIREN, SoundSource.HOSTILE, 1.5f, 1);
		}
	}

	// ---------------------------------------------------------------- one attack

	/** The attack on this City, or null. */
	public static CityAttack running(ServerLevel level, long city) {
		for (EventInstance e : EventManager.active(level.getServer())) {
			if (e instanceof CityAttack a && a.city() == city && a.dimension() == level.dimension() && a.state().active()) {
				return a;
			}
		}
		return null;
	}

	/** Now, and here (also for commands and tests). Null if something else is going on. */
	public static CityAttack start(ServerLevel level, long city, VillainKind who, BlockPos at, String district) {
		if (running(level, city) != null) {
			return null;
		}
		CityAttack a = new CityAttack(UUID.randomUUID());
		a.who(who, city, district);
		if (!EventManager.start(level, a, at)) {
			return null;
		}
		CityAttacks data = get(level);
		Record r = data.all.computeIfAbsent(city, k -> new Record());
		r.who = null;
		r.last = who;
		data.lastAny = level.getDayTime();
		r.next = level.getDayTime() + days(level, CrimeConfig.trigger().cityAttackDaysMin, CrimeConfig.trigger().cityAttackDaysMax);
		data.setDirty();
		for (ServerPlayer p : a.near(level)) {
			banner(p, Component.translatable("event.projecthero.attack.alert"), Component.translatable("event.projecthero.attack.alert.here", who.title(), a.districtName()), 160);
			p.sendSystemMessage(Component.translatable("event.projecthero.attack.here", who.title(), a.districtName(), CrimeVillages.hint(p.getX(), p.getZ(), at.getX(), at.getZ())).withStyle(ChatFormatting.RED));
		}
		siren(level, at, List.of());
		return a;
	}

	/** It has been decided. */
	static void over(ServerLevel level, CityAttack a, boolean won) {
		CityAttacks data = get(level);
		Record r = data.all.computeIfAbsent(a.city(), k -> new Record());
		data.setDirty();
		CrimeConfig.Attacks c = config();
		Citizens.calm(a.city());
		CityLedger.note(level, a.city(), won ? CityLedger.Entry.STOPPED : CityLedger.Entry.SUCCEEDED);
		Citizens.feel(level, a.city(), won ? c.safetyWon : -c.safetyLost);
		r.square = a.center();
		if (won) {
			r.rebuilt = a.broken() > 60 ? level.getGameTime() + 2400 : 0;
			party(level, a.city(), a.center(), c.partySeconds * 20);
		} else {
			r.shaken = level.getGameTime() + (long) (c.shakenDays * DAY);
			r.rebuilt = 0;
		}
		List<UUID> heroes = a.heroes();
		for (ServerPlayer p : a.near(level)) {
			boolean helped = heroes.contains(p.getUUID());
			ServerPlayNetworking.send(p, new AttackBannerPayload(Component.translatable(won ? "event.projecthero.attack.won.title" : "event.projecthero.attack.lost.title"),
					Component.translatable(won ? "event.projecthero.attack.won.text" : "event.projecthero.attack.lost.text", a.kind().title(), a.districtName()), 160, !won));
			if (won && helped) {
				boolean top = heroes.get(0).equals(p.getUUID());
				int emeralds = c.emeralds + (top && heroes.size() > 1 ? c.topBonus : 0) + c.perGoal * a.stopped();
				ItemStack pay = new ItemStack(Items.EMERALD, emeralds);
				if (!p.getInventory().add(pay)) {
					p.drop(pay, false);
				}
				for (ItemStack s : com.projecthero.mod.loot.HeroVault.roll(level, p.blockPosition(), p, 3, false)) {
					if (!p.getInventory().add(s)) {
						p.drop(s, false);
					}
				}
				p.giveExperiencePoints(c.xp);
				p.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 12000, 1));
				CityLedger.reputation(level, a.city(), p.getUUID(), c.reputation);
				p.sendSystemMessage(Component.translatable("event.projecthero.attack.won.you", emeralds, a.stopped(), a.goals().size()).withStyle(ChatFormatting.GOLD));
			} else if (!won) {
				p.sendSystemMessage(Component.translatable("event.projecthero.attack.lost.after").withStyle(ChatFormatting.GRAY));
			}
		}
	}

	/** Broken off by a command, or because the server had been stopped: soon again. */
	static void calledOff(ServerLevel level, CityAttack a) {
		Citizens.calm(a.city());
		CityAttacks data = get(level);
		Record r = data.all.computeIfAbsent(a.city(), k -> new Record());
		r.next = Math.min(r.next < 0 ? Long.MAX_VALUE : r.next, level.getDayTime() + DAY / 4);
		data.setDirty();
	}

	static void freed(ServerLevel level, List<UUID> hostages) {
		hostages.forEach(id -> HOME.put(id, level.getGameTime() + 240));
	}

	/** Villagers of an older City, who know nothing of shelters, run into the houses. */
	static void hide(ServerLevel level, BlockPos at) {
		for (Villager v : level.getEntitiesOfClass(Villager.class, new AABB(at).inflate(80, 24, 80), v -> !v.getTags().contains(CrimeAI.VICTIM_TAG))) {
			v.getBrain().setMemory(MemoryModuleType.HEARD_BELL_TIME, level.getGameTime());
		}
	}

	// ---------------------------------------------------------------- afterwards

	/** Has this City lost to a villain in the last days? Then there is more crime. */
	public static boolean shaken(ServerLevel level, BlockPos pos) {
		CityAttacks data = level.getDataStorage().get(FACTORY, FILE);
		if (data == null || data.all.isEmpty()) {
			return false;
		}
		Record r = data.all.get(CityStreets.cityOf(level, pos));
		return r != null && level.getGameTime() < r.shaken;
	}

	/** For the Crime Board: who is coming, or here. */
	public static CompoundTag board(ServerLevel level, long city) {
		CompoundTag t = new CompoundTag();
		CityAttack a = running(level, city);
		CityAttacks data = level.getDataStorage().get(FACTORY, FILE);
		Record r = data == null ? null : data.all.get(city);
		if (a != null || r != null && r.who != null) {
			BlockPos at = a != null ? a.center() : r.at;
			t.putString("Villain", (a != null ? a.kind() : r.who).key());
			t.putString("District", CityOffice.district(level, at));
			t.putInt("Seconds", a != null ? 0 : Math.max(0, r.left / 20));
			t.putBoolean("Here", a != null);
			t.putInt("X", at.getX());
			t.putInt("Z", at.getZ());
		} else if (r != null && level.getGameTime() < r.shaken) {
			t.putInt("Shaken", (int) ((r.shaken - level.getGameTime() + DAY - 1) / DAY));
		}
		return t;
	}

	static void party(ServerLevel level, long city, BlockPos at, int ticks) {
		PARTIES.add(new Party(level, city, at, level.getGameTime() + ticks));
		Citizens.celebrate(level, city, at, ticks);
	}

	private static void parties(MinecraftServer server) {
		for (Party p : List.copyOf(PARTIES)) {
			long now = p.level.getGameTime();
			if (now > p.until || running(p.level, p.city) != null) {
				PARTIES.remove(p);
				continue;
			}
			if (now % 14 == 0 && p.level.isPositionEntityTicking(p.at)) {
				var r = p.level.random;
				int x = p.at.getX() + r.nextInt(33) - 16;
				int z = p.at.getZ() + r.nextInt(33) - 16;
				int y = p.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
				if (Math.abs(y - p.at.getY()) > 6) {
					continue; // (not off a roof)
				}
				ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
				int[] colours = {DyeColor.values()[r.nextInt(16)].getFireworkColor(), DyeColor.values()[r.nextInt(16)].getFireworkColor()};
				rocket.set(DataComponents.FIREWORKS, new Fireworks(1 + r.nextInt(2), List.of(new FireworkExplosion(FireworkExplosion.Shape.values()[r.nextInt(5)],
						it.unimi.dsi.fastutil.ints.IntList.of(colours), it.unimi.dsi.fastutil.ints.IntList.of(0xFFFFFF), true, r.nextBoolean()))));
				p.level.addFreshEntity(new FireworkRocketEntity(p.level, x + 0.5, y + 0.2, z + 0.5, rocket) {
					@Override
					public boolean canCollideWith(Entity e) {
						return false;
					}
				});
			}
			if (now % 30 == 0) {
				p.level.playSound(null, p.at, SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.6f, 0.9f + p.level.random.nextFloat() * 0.3f);
			}
		}
	}

	// ---------------------------------------------------------------- saving

	private static CityAttacks load(CompoundTag t, HolderLookup.Provider reg) {
		CityAttacks d = new CityAttacks();
		d.lastAny = t.contains("LastAny") ? t.getLong("LastAny") : -1;
		for (Tag x : t.getList("Cities", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) x;
			Record r = new Record();
			r.next = c.getLong("Next");
			r.who = VillainKind.of(c.getString("Who"));
			r.last = VillainKind.of(c.getString("Last"));
			r.at = BlockPos.of(c.getLong("At"));
			r.district = c.getString("District");
			r.left = c.getInt("Left");
			r.waited = c.getInt("Waited");
			r.shaken = c.getLong("Shaken");
			r.rebuilt = c.getLong("Rebuilt");
			r.seen = c.getLong("Seen");
			r.square = c.contains("Square") ? BlockPos.of(c.getLong("Square")) : null;
			d.all.put(c.getLong("City"), r);
		}
		return d;
	}

	@Override
	public CompoundTag save(CompoundTag t, HolderLookup.Provider reg) {
		ListTag list = new ListTag();
		all.forEach((city, r) -> {
			CompoundTag c = new CompoundTag();
			c.putLong("City", city);
			c.putLong("Next", r.next);
			c.putString("Who", r.who == null ? "" : r.who.key());
			c.putString("Last", r.last == null ? "" : r.last.key());
			c.putLong("At", r.at == null ? 0 : r.at.asLong());
			c.putString("District", r.district);
			c.putInt("Left", r.left);
			c.putInt("Waited", r.waited);
			c.putLong("Shaken", r.shaken);
			c.putLong("Rebuilt", r.rebuilt);
			c.putLong("Seen", r.seen);
			if (r.square != null) {
				c.putLong("Square", r.square.asLong());
			}
			list.add(c);
		});
		t.put("Cities", list);
		t.putLong("LastAny", lastAny);
		return t;
	}

	// ---------------------------------------------------------------- /projecthero city attack ...

	public static LiteralArgumentBuilder<CommandSourceStack> command() {
		return Commands.literal("attack")
				.then(Commands.literal("start").executes(c -> commandStart(c, null))
						.then(Commands.argument("villain", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(VillainKind.values()).map(VillainKind::key), b))
								.executes(c -> commandStart(c, VillainKind.of(StringArgumentType.getString(c, "villain").toLowerCase(Locale.ROOT))))))
				.then(Commands.literal("warn").executes(CityAttacks::commandWarn))
				.then(Commands.literal("stop").executes(CityAttacks::commandStop))
				.then(Commands.literal("status").executes(CityAttacks::commandStatus));
	}

	private static long here(CommandContext<CommandSourceStack> c) {
		long city = CityStreets.cityOf(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()));
		if (city == 0) {
			c.getSource().sendFailure(Component.literal("You are not in a City."));
		}
		return city;
	}

	private static int commandStart(CommandContext<CommandSourceStack> c, VillainKind who) {
		long city = here(c);
		if (city == 0) {
			return 0;
		}
		ServerLevel level = c.getSource().getLevel();
		VillainKind k = who != null ? who : VillainKind.values()[level.random.nextInt(VillainKind.values().length)];
		AttackPlaces.Place at = AttackPlaces.choose(level, BlockPos.containing(c.getSource().getPosition()));
		if (at == null || !level.isPositionEntityTicking(at.at()) || start(level, city, k, at.at(), at.district()) == null) {
			c.getSource().sendFailure(Component.literal("Not now: another event is on, or the district is too far away."));
			return 0;
		}
		c.getSource().sendSuccess(() -> Component.literal(k.key() + " attacks at " + at.at().toShortString()), true);
		return 1;
	}

	private static int commandWarn(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		long city = here(c);
		if (city == 0) {
			return 0;
		}
		ServerLevel level = c.getSource().getLevel();
		CityAttacks data = get(level);
		data.warn(level, data.all.computeIfAbsent(city, k -> new Record()), List.of(c.getSource().getPlayerOrException()), null, config().warningTicks);
		return 1;
	}

	private static int commandStop(CommandContext<CommandSourceStack> c) {
		long city = here(c);
		CityAttack a = city == 0 ? null : running(c.getSource().getLevel(), city);
		if (a == null) {
			c.getSource().sendFailure(Component.literal("No attack on this City."));
			return 0;
		}
		a.abort(c.getSource().getLevel());
		return 1;
	}

	private static int commandStatus(CommandContext<CommandSourceStack> c) {
		long city = here(c);
		if (city == 0) {
			return 0;
		}
		ServerLevel level = c.getSource().getLevel();
		CityAttack a = running(level, city);
		Record r = get(level).all.computeIfAbsent(city, k -> new Record());
		c.getSource().sendSuccess(() -> Component.literal(a != null
				? a.kind().key() + ", " + a.stage() + ", steps " + a.goals().stream().map(g -> g.type + " " + g.state).toList() + ", soldiers " + a.soldiers(level) + ", blocks broken " + a.broken()
				: r.who != null ? r.who.key() + " comes in " + r.left / 20 + " s to " + r.at.toShortString()
				: "Next one in " + String.format(Locale.ROOT, "%.1f", (r.next - level.getDayTime()) / (double) DAY) + " days") , false);
		return 1;
	}

}
