package com.projecthero.mod.city.jobs;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.serialization.Codec;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.city.CityConfig;
import com.projecthero.mod.city.big.CityLedger;
import com.projecthero.mod.city.big.CityOffice;
import com.projecthero.mod.city.big.CityStreets;
import com.projecthero.mod.crime.CrimeEvent;
import com.projecthero.mod.crime.Crimes;
import com.projecthero.mod.dampener.Arrests;
import com.projecthero.mod.hero.HeroTiers;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;

/**
 * v0.18.11 City v2 part 5: jobs for players. A shift starts at a Job Board and lasts ten minutes; one task follows the
 * other, every one is paid at once, and three or more earn something on top at the end. How many tasks somebody has done
 * in a job is their rank in it, in every City. See {@code docs/CITY_REFERENCE.md}, "Jobs for players".
 */
public final class CityJobs {
	/** Finished tasks by job; kept through death and in every world a player goes to on this server. */
	public static final AttachmentType<Map<String, Integer>> CAREER = AttachmentRegistry.create(ProjectHeroMod.id("city_career"),
			b -> b.persistent(Codec.unboundedMap(Codec.STRING, Codec.INT)).copyOnDeath());
	/** The shift somebody was on when they left. */
	private static final AttachmentType<CompoundTag> SAVED = AttachmentRegistry.create(ProjectHeroMod.id("city_shift"), b -> b.persistent(CompoundTag.CODEC));
	private static final String MOB_TAG = "projecthero_city_job_mob";
	private static final int FOR_THE_CRATE = 3;
	private static final int REACH = 10;
	private static final int AWAY = 60 * 20;

	private record View(ResourceKey<Level> dimension, BlockPos pos, long city) {
	}

	private static final Map<UUID, View> VIEWS = new HashMap<>();
	private static final Map<UUID, Shift> SHIFTS = new HashMap<>();
	/** Patients: they stay where they lie. */
	private static final Set<UUID> HELD = ConcurrentHashMap.newKeySet();
	private static final Set<UUID> MOBS = new HashSet<>();

	private CityJobs() {
	}

	public static void initialize() {
		JobItems.initialize();
		CityProfessions.initialize();
		PayloadTypeRegistry.playS2C().register(JobPayloads.Board.TYPE, JobPayloads.Board.CODEC);
		PayloadTypeRegistry.playS2C().register(JobPayloads.OnShift.TYPE, JobPayloads.OnShift.CODEC);
		PayloadTypeRegistry.playC2S().register(JobPayloads.Action.TYPE, JobPayloads.Action.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(JobPayloads.Action.TYPE, (p, ctx) -> act(ctx.player(), p));
		ServerTickEvents.END_SERVER_TICK.register(CityJobs::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> {
			ServerPlayer p = h.player;
			VIEWS.remove(p.getUUID());
			Shift s = SHIFTS.remove(p.getUUID());
			if (s != null) {
				drop(server, s);
			}
		});
		ServerPlayConnectionEvents.JOIN.register((h, sender, server) -> {
			CompoundTag t = h.player.getAttached(SAVED);
			Shift s = t == null ? null : Shift.load(h.player.getUUID(), t);
			if (s != null && jobs().enabled) {
				SHIFTS.put(s.player, s);
				h.player.sendSystemMessage(Component.translatable("job.projecthero.back", s.job.title(), s.left / 1200 + 1).withStyle(ChatFormatting.GRAY));
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (Shift s : SHIFTS.values()) {
				drop(server, s); // fires out, stones back, patients up: before the world is saved
			}
		});
		Crimes.addListener(new Crimes.CrimeListener() {
			@Override
			public void onBegin(ServerLevel level, CrimeEvent crime) {
			}

			@Override
			public void onEnd(ServerLevel level, CrimeEvent crime, boolean stopped) {
				for (Shift s : SHIFTS.values()) {
					if (s.task instanceof Tasks.Call c) {
						c.ended(crime, stopped);
					}
				}
			}
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> !(e instanceof Villager) || !HELD.contains(e.getUUID()));
		ServerLivingEntityEvents.AFTER_DEATH.register((e, source) -> {
			if (e instanceof ServerPlayer p && SHIFTS.containsKey(p.getUUID())) {
				end(p, "died");
			}
		});
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (e instanceof Mob m && m.getTags().contains(MOB_TAG) && !MOBS.contains(m.getUUID()) && !Arrests.arrested(m)) {
				m.discard(); // whoever was after them has gone home
			}
		});
	}

	private static CityConfig.Jobs jobs() {
		return CityConfig.get().jobs;
	}

	// ---------------------------------------------------------------- careers

	public static int tasks(ServerPlayer p, CityJob job) {
		Map<String, Integer> m = p.getAttached(CAREER);
		return m == null ? 0 : m.getOrDefault(job.id(), 0);
	}

	public static int rank(ServerPlayer p, CityJob job) {
		return CityJob.rank(tasks(p, job));
	}

	static int rank(Shift s) {
		return s.rank;
	}

	static void setTasks(ServerPlayer p, CityJob job, int n) {
		Map<String, Integer> m = new HashMap<>(p.getAttachedOrElse(CAREER, Map.of()));
		m.put(job.id(), n);
		p.setAttached(CAREER, Map.copyOf(m));
	}

	public static Shift shift(ServerPlayer p) {
		return SHIFTS.get(p.getUUID());
	}

	static Collection<Shift> shifts() {
		return SHIFTS.values();
	}

	/** Why this player can't have a job, as part of a lang key, or null. */
	static String refusal(ServerPlayer p, CityJob job, long city) {
		if (job == CityJob.BOUNTY_HUNTER && !HeroTiers.hasAnyPower(p)) {
			return "no_power";
		}
		if (job == CityJob.DETECTIVE && CityLedger.get(p.serverLevel()).book(city).reputation(p.getUUID()) < CityJob.DETECTIVE_REPUTATION) {
			return "no_name";
		}
		return null;
	}

	// ---------------------------------------------------------------- the board

	public static void open(ServerPlayer p, BlockPos pos) {
		long city = CityStreets.cityOf(p.serverLevel(), pos);
		if (city == 0 || !jobs().enabled) {
			p.displayClientMessage(Component.translatable(city == 0 ? "block.projecthero.city_furniture.no_city" : "job.projecthero.off"), true);
			return;
		}
		View v = new View(p.level().dimension(), pos.immutable(), city);
		VIEWS.put(p.getUUID(), v);
		ServerPlayNetworking.send(p, new JobPayloads.Board(true, board(p, v)));
	}

	static CompoundTag board(ServerPlayer p, long city, BlockPos pos) {
		return board(p, new View(p.level().dimension(), pos, city));
	}

	private static CompoundTag board(ServerPlayer p, View v) {
		CompoundTag t = new CompoundTag();
		String name = CityOffice.nameAt(p.serverLevel(), v.pos);
		t.putString("Name", name == null ? "" : name);
		t.putInt("Reputation", CityLedger.get(p.serverLevel()).book(v.city).reputation(p.getUUID()));
		t.putInt("Minutes", jobs().shiftMinutes);
		int[] tasks = new int[CityJob.values().length];
		ListTag refused = new ListTag();
		ListTag gear = new ListTag();
		for (CityJob j : CityJob.values()) {
			tasks[j.ordinal()] = tasks(p, j);
			String no = refusal(p, j, v.city);
			refused.add(net.minecraft.nbt.StringTag.valueOf(no == null ? "" : no));
			for (JobItems.Gear g : JobItems.gear(p.registryAccess(), j)) {
				CompoundTag x = new CompoundTag();
				x.putInt("Job", j.ordinal());
				x.putInt("Rank", g.rank());
				x.putInt("Cost", g.cost());
				x.put("Item", g.stack().save(p.registryAccess()));
				gear.add(x);
			}
		}
		t.putIntArray("Tasks", tasks);
		t.put("Refused", refused);
		t.put("Gear", gear);
		Shift s = shift(p);
		t.putInt("Job", s == null ? -1 : s.job.ordinal());
		if (s != null) {
			t.putInt("Left", s.secondsLeft());
			t.putInt("Done", s.done);
			t.putInt("Earned", s.earned);
		}
		return t;
	}

	private static void act(ServerPlayer p, JobPayloads.Action a) {
		View v = VIEWS.get(p.getUUID());
		if (a.what() == JobPayloads.Action.CLOSE) {
			VIEWS.remove(p.getUUID());
			return;
		}
		if (v == null || p.isSpectator() || p.level().dimension() != v.dimension || p.distanceToSqr(v.pos.getCenter()) > REACH * REACH) {
			return;
		}
		CityJob job = CityJob.of(a.job());
		switch (a.what()) {
			case JobPayloads.Action.START -> {
				if (job != null) {
					begin(p, job, v.city);
				}
			}
			case JobPayloads.Action.STOP -> end(p, "stopped");
			case JobPayloads.Action.BUY -> {
				if (job != null) {
					buy(p, job, a.rank());
				}
			}
			default -> {
			}
		}
		ServerPlayNetworking.send(p, new JobPayloads.Board(false, board(p, v)));
	}

	static boolean buy(ServerPlayer p, CityJob job, int rank) {
		if (rank(p, job) < rank) {
			return false;
		}
		for (JobItems.Gear g : JobItems.gear(p.registryAccess(), job)) {
			if (g.rank() != rank) {
				continue;
			}
			if (!p.getAbilities().instabuild) {
				if (p.getInventory().countItem(Items.EMERALD) < g.cost()) {
					p.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.8f, 1f);
					return false;
				}
				p.getInventory().clearOrCountMatchingItems(s -> s.is(Items.EMERALD), g.cost(), p.inventoryMenu.getCraftSlots());
			}
			give(p, g.stack().copy());
			p.playNotifySound(SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.PLAYERS, 0.8f, 1f);
			return true;
		}
		return false;
	}

	static void give(ServerPlayer p, ItemStack s) {
		if (!p.getInventory().add(s)) {
			p.drop(s, false);
		}
		p.containerMenu.broadcastChanges();
	}

	// ---------------------------------------------------------------- shifts

	/** Starts a shift. False if it can't be. */
	static boolean begin(ServerPlayer p, CityJob job, long city) {
		if (!jobs().enabled || SHIFTS.containsKey(p.getUUID()) || refusal(p, job, city) != null || !p.isAlive()) {
			return false;
		}
		Shift s = new Shift(p.getUUID(), job, city, p.level().dimension(), Math.max(1, jobs().shiftMinutes) * 1200);
		s.rank = rank(p, job);
		SHIFTS.put(p.getUUID(), s);
		p.setAttached(SAVED, s.save());
		Item tool = JobItems.toolOf(job);
		if (tool != null && p.getInventory().countItem(tool) == 0) {
			give(p, new ItemStack(tool));
		}
		p.sendSystemMessage(Component.translatable("job.projecthero.started", job.title(), job.rankName(s.rank), jobs().shiftMinutes).withStyle(ChatFormatting.GREEN));
		p.playNotifySound(SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 0.8f, 1f);
		return true;
	}

	/** Takes whatever the shift's task has put into the world out of it. */
	private static void drop(MinecraftServer server, Shift s) {
		ServerLevel level = server.getLevel(s.dimension);
		if (s.task != null && level != null) {
			s.task.clear(level);
		}
		s.task = null;
	}

	/** The end of a shift. {@code why} is part of a lang key. */
	static void end(ServerPlayer p, String why) {
		Shift s = SHIFTS.remove(p.getUUID());
		if (s == null) {
			return;
		}
		drop(p.server, s);
		p.removeAttached(SAVED);
		com.projecthero.mod.waypoint.SoftMarks.done(p, "job");
		ServerPlayNetworking.send(p, JobPayloads.OnShift.OVER);
		p.sendSystemMessage(Component.translatable("job.projecthero.ended." + why, s.job.title(), s.done, s.earned).withStyle(ChatFormatting.GOLD));
		int crates = why.equals("died") ? 0 : Math.min(4, s.done / FOR_THE_CRATE);
		if (crates > 0) {
			for (ItemStack x : JobItems.crate(s.job)) {
				x.setCount(Math.min(x.getMaxStackSize(), x.getCount() * crates));
				give(p, x);
			}
			CityLedger.reputation(p.serverLevel().getServer().getLevel(s.dimension), s.city, p.getUUID(), 5 * crates);
			p.sendSystemMessage(Component.translatable("job.projecthero.crate").withStyle(ChatFormatting.GOLD));
			p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.2f);
		}
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 20 == 0 && !VIEWS.isEmpty()) {
			VIEWS.entrySet().removeIf(e -> {
				ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
				View v = e.getValue();
				if (p == null || !p.isAlive() || p.level().dimension() != v.dimension || p.blockPosition().distManhattan(v.pos) > 3 * REACH) {
					return true;
				}
				ServerPlayNetworking.send(p, new JobPayloads.Board(false, board(p, v)));
				return false;
			});
		}
		for (Shift s : List.copyOf(SHIFTS.values())) {
			ServerPlayer p = server.getPlayerList().getPlayer(s.player);
			if (p != null) {
				tick(server, s, p);
			}
		}
	}

	private static void tick(MinecraftServer server, Shift s, ServerPlayer p) {
		s.rank = rank(p, s.job);
		if (--s.left <= 0) {
			end(p, "over");
			return;
		}
		ServerLevel level = p.serverLevel();
		boolean here = level.dimension() == s.dimension && (server.getTickCount() + p.getId()) % 20 != 0 ? s.away == 0 : level.dimension() == s.dimension && CityStreets.cityOf(level, p.blockPosition()) == s.city;
		if (!here) {
			if (s.away % 200 == 0) {
				p.displayClientMessage(Component.translatable("job.projecthero.away", (AWAY - s.away) / 20).withStyle(ChatFormatting.RED), true);
			}
			if (++s.away >= AWAY) {
				end(p, "left");
				return;
			}
		} else {
			s.away = 0;
		}
		if (level.dimension() == s.dimension && !p.isSpectator()) {
			if (s.task == null) {
				if (here && --s.pause <= 0) {
					s.task = Tasks.next(s, level, p);
					if (s.task == null) {
						s.pause = 100;
					} else {
						chime(p, 0.8f);
					}
				}
			} else {
				Task t = s.task;
				Task.State now = t.tick(level, p);
				t.age++;
				if (now == Task.State.DONE) {
					done(level, p, s);
				} else if (now == Task.State.LOST) {
					if (t.lost() != null) {
						p.displayClientMessage(t.lost().copy().withStyle(ChatFormatting.RED), true);
					}
					drop(server, s);
					s.pause = 60;
				}
			}
		}
		if (server.getTickCount() % 10 == 0) {
			ServerPlayNetworking.send(p, sheet(level, s));
			com.projecthero.mod.waypoint.Guide g = new com.projecthero.mod.waypoint.Guide();
			if (s.task != null && level.dimension() == s.dimension) {
				s.task.guide(level, g);
			}
			com.projecthero.mod.waypoint.SoftMarks.show(List.of(p), level, "job", g.marks(), Component.empty(), 40); // (the shift has its own lines on the screen)
		}
		if (server.getTickCount() % 20 == 0) { // (a player is written away before anybody hears that they left)
			p.setAttached(SAVED, s.save());
		}
	}

	static JobPayloads.OnShift sheet(ServerLevel level, Shift s) {
		List<JobPayloads.Mark> marks = new java.util.ArrayList<>();
		Component text = Component.translatable("job.projecthero.wait");
		Component where = Component.empty();
		if (s.task != null && level.dimension() == s.dimension) {
			text = s.task.text();
			where = CityStreets.address(level, s.task.place);
			s.task.marks(level, marks);
		}
		return new JobPayloads.OnShift(s.job.ordinal(), s.rank, s.secondsLeft(), s.done, s.earned, text, where, marks);
	}

	private static void done(ServerLevel level, ServerPlayer p, Shift s) {
		Task t = s.task;
		int emeralds = Math.max(1, (int) Math.round(t.pay() * CityJob.pay(s.rank) * Math.max(0, jobs().payMultiplier)));
		int liked = t.reputation();
		drop(p.server, s);
		s.done++;
		s.earned += emeralds;
		s.pause = 60;
		give(p, new ItemStack(Items.EMERALD, emeralds));
		CityLedger.reputation(level, s.city, p.getUUID(), liked);
		int before = tasks(p, s.job);
		setTasks(p, s.job, before + 1);
		p.setAttached(SAVED, s.save());
		p.sendSystemMessage(Component.translatable("job.projecthero.done", emeralds, liked).withStyle(ChatFormatting.GREEN));
		p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8f, 1f);
		p.giveExperiencePoints(5 + emeralds);
		int rank = CityJob.rank(before + 1);
		if (rank > CityJob.rank(before)) {
			s.rank = rank;
			p.sendSystemMessage(Component.translatable("job.projecthero.promoted", s.job.rankName(rank)).withStyle(ChatFormatting.LIGHT_PURPLE));
			for (JobItems.Gear g : JobItems.gear(p.registryAccess(), s.job)) {
				if (g.rank() == rank) {
					p.sendSystemMessage(Component.translatable("job.projecthero.unlocked", g.stack().getHoverName()).withStyle(ChatFormatting.LIGHT_PURPLE));
					give(p, g.stack().copy());
				}
			}
			p.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.6f, 1.1f);
		}
	}

	static void chime(ServerPlayer p, float pitch) {
		p.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.6f, pitch);
	}

	// ---------------------------------------------------------------- parcels

	static void parcel(ServerPlayer p, Task t, String who, Component where) {
		if (carries(p) || p.getInventory().getFreeSlot() < 0) {
			if (!carries(p)) {
				p.displayClientMessage(Component.translatable("job.projecthero.no_room").withStyle(ChatFormatting.RED), true);
			}
			return;
		}
		ItemStack s = new ItemStack(JobItems.PARCEL);
		s.set(DataComponents.ITEM_NAME, Component.translatable("item.projecthero.parcel.for", who));
		s.set(DataComponents.LORE, new ItemLore(List.of(where.copy().withStyle(st -> st.withItalic(false).withColor(ChatFormatting.YELLOW)))));
		p.getInventory().add(s);
		p.containerMenu.broadcastChanges();
	}

	static boolean carries(ServerPlayer p) {
		return p.getInventory().countItem(JobItems.PARCEL) > 0 || p.containerMenu.getCarried().is(JobItems.PARCEL);
	}

	static void takeParcels(ServerPlayer p) {
		if (p != null) {
			p.getInventory().clearOrCountMatchingItems(s -> s.is(JobItems.PARCEL), -1, p.inventoryMenu.getCraftSlots());
			p.containerMenu.broadcastChanges();
		}
	}

	// ---------------------------------------------------------------- patients

	/** Lies here and waits for the paramedic: its brain, its day and everybody's weapons leave it alone. */
	public static boolean held(Villager v) {
		return !HELD.isEmpty() && HELD.contains(v.getUUID());
	}

	static void hold(Villager v) {
		HELD.add(v.getUUID());
		lie(v);
	}

	static void lie(Villager v) {
		v.getNavigation().stop();
		v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
		v.getBrain().eraseMemory(MemoryModuleType.LOOK_TARGET);
		v.setDeltaMovement(0, Math.min(0, v.getDeltaMovement().y), 0);
		if (v.getPose() != Pose.SLEEPING) {
			v.setPose(Pose.SLEEPING);
		}
	}

	static void letGo(Villager v) {
		if (HELD.remove(v.getUUID()) && !v.isSleeping()) {
			v.setPose(Pose.STANDING);
		}
	}

	// ---------------------------------------------------------------- crooks

	static Mob spawn(ServerLevel level, EntityType<? extends Mob> type, BlockPos at, Component name, double health) {
		Mob m = type.create(level);
		if (m == null) {
			return null;
		}
		m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360, 0);
		m.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
		if (name != null) {
			m.setCustomName(Component.translatable("entity.projecthero.wanted_crook", name).withStyle(ChatFormatting.GOLD));
			m.setCustomNameVisible(true);
		}
		if (health != 1 && m.getAttribute(Attributes.MAX_HEALTH) != null) {
			m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(m.getAttributeBaseValue(Attributes.MAX_HEALTH) * health);
			m.setHealth(m.getMaxHealth());
		}
		m.setPersistenceRequired();
		m.addTag(MOB_TAG);
		MOBS.add(m.getUUID());
		level.addFreshEntity(m);
		level.sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + 0.8, m.getZ(), 6, 0.25, 0.4, 0.25, 0.02);
		return m;
	}

	static void vanish(ServerLevel level, UUID id) {
		MOBS.remove(id);
		Entity e = level.getEntity(id);
		if (e instanceof LivingEntity l && l.isAlive() && !Arrests.arrested(l)) {
			level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, e.getX(), e.getY() + 1, e.getZ(), 8, 0.3, 0.5, 0.3, 0.01);
			e.discard();
		}
	}

	public static void clearSessionState() {
		CityProfessions.clearSessionState();
		VIEWS.clear();
		SHIFTS.clear();
		HELD.clear();
		MOBS.clear();
	}
}
