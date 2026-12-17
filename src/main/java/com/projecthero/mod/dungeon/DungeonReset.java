package com.projecthero.mod.dungeon;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.hideout.puzzle.PuzzleLockBlock;
import com.projecthero.mod.loot.HeroVaultBlockEntity;
import com.projecthero.mod.space.loot.SquadLoot;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.7: <b>dungeon resets</b>. A dungeon that has been looted or fought in comes back after a while: its boss and
 * guards respawn, its Hero Vaults and loot chests refill for everyone, its puzzles relock and its boss-opened seals and
 * gates close again. Blocks are never regenerated -- walls, floors and player builds stay exactly as they are.
 *
 * <h2>When</h2>
 * The clock starts the first time anything happens in a dungeon (a vault or loot chest opened, a guard killed) and
 * restarts when its boss falls. After {@code projectheroDungeonResetDays} in-game days (gamerule, default 3, 0 = never)
 * the dungeon is due; it then resets the next time a player is on the way (within {@link #APPROACH} blocks of it) while
 * <b>nobody</b> is inside it or within {@link #MARGIN} blocks of it -- so never mid-run. The first player to walk in
 * afterwards sees "The ... stirs again".
 *
 * <h2>How</h2>
 * One shared mechanism for every dungeon: the structure's own pieces are run again over a {@link ResetLevel}, chunk by
 * chunk exactly as worldgen ran them, which lets through only the mobs and the puzzle / trap / gate / seal blocks (see
 * that class). The surviving dungeon mobs are removed first, so nothing doubles up. Then every Hero Vault and squad loot
 * chest inside forgets who has looted it, plain-block puzzle gates (hideout puzzle wings) are put back, and each
 * dungeon's own "cleared" record is forgotten ({@link #onReset} hooks). The chunks are held loaded by a ticket only for
 * the few seconds this takes.
 *
 * <p>Statics: {@link #job} holds a level while a reset runs, so {@code ServerStateReset} clears it; the hook list holds
 * only lambdas.
 */
public final class DungeonReset {
	public static final String MOB_TAG = "projecthero.dungeon_mob";
	public static final String RULE_NAME = "projectheroDungeonResetDays";
	public static final int DEFAULT_DAYS = 3;
	/** Nobody may be inside the dungeon or this close to it. */
	public static final int MARGIN = 24;
	/** ...but someone within this much further out triggers the reset (so its chunks are worth loading). */
	public static final int APPROACH = 96;
	static final int CHUNKS_PER_TICK = 4;
	static final int LOAD_TIMEOUT_TICKS = 600;
	/** The "stirs again" hint is shown for this long after a reset. */
	public static final long HINT_TICKS = 7L * 24000L;

	public static final TagKey<Structure> STRUCTURES = TagKey.create(Registries.STRUCTURE, ProjectHeroMod.id("resettable_dungeons"));
	public static final TagKey<EntityType<?>> BOSSES = TagKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id("dungeon_bosses"));
	public static final TagKey<EntityType<?>> MOBS = TagKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id("dungeon_mobs"));
	/** The scoreboard tags each dungeon's guard spawner gives its mobs. */
	public static final Set<String> GUARD_TAGS = Set.of(MOB_TAG, "projecthero.kree_crew", "projecthero.vault_pod", "projecthero_drowned_sailor",
			"projecthero.abyssal_rig", "projecthero.alarm_guard", "projecthero.atlantis_guard", "projecthero.hellgate_guard",
			"projecthero.hideout_guard", "projecthero.leviathan_guard", "projecthero.site_guard", "projecthero.sky_guard",
			"projecthero.sub_pen_guard", "projecthero.temple_guard", "projecthero.vault_guard", "projecthero.kestrel_drone");

	public static GameRules.Key<GameRules.IntegerValue> RULE;

	/** What happened in a dungeon. */
	public enum Touch {
		/** A Hero Vault or loot chest was opened: starts the clock if it isn't running. */
		LOOT,
		/** A guard died: starts the clock if it isn't running. */
		MOB,
		/** The boss died: (re)starts the clock now. */
		BOSS
	}

	private static final TicketType<ChunkPos> TICKET = TicketType.create("projecthero_dungeon_reset", Comparator.comparingLong(ChunkPos::toLong));
	private static final List<BiConsumer<ServerLevel, BoundingBox>> HOOKS = new ArrayList<>();

	private static Job job;
	private static boolean rebuilding;

	private DungeonReset() {
	}

	public static void initialize() {
		RULE = GameRuleRegistry.register(RULE_NAME, GameRules.Category.SPAWNING, GameRuleFactory.createIntRule(DEFAULT_DAYS, 0, 365));
		ServerTickEvents.END_SERVER_TICK.register(DungeonReset::tick);
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity.level() instanceof ServerLevel level && isDungeonMob(entity)) {
				touch(level, entity.blockPosition(), entity.getType().is(BOSSES) ? Touch.BOSS : Touch.MOB);
			}
		});
		// each dungeon's own "cleared" record goes with a reset
		onReset((level, box) -> com.projecthero.mod.atlantis.AtlantisState.get(level).forgetIn(box));
		onReset((level, box) -> com.projecthero.mod.leviathan.LeviathanState.get(level).forgetIn(box));
		onReset((level, box) -> com.projecthero.mod.subpen.SubPenState.get(level).forgetIn(box));
		onReset((level, box) -> com.projecthero.mod.temple.TempleState.get(level).forgetIn(box));
		onReset((level, box) -> com.projecthero.mod.vaultdungeon.VaultDungeonState.get(level).forgetIn(box));
		onReset((level, box) -> com.projecthero.mod.hideout.HideoutState.get(level).forgetIn(box));
	}

	/** Runs after every reset of a dungeon inside {@code box} (registration at init only). */
	public static void onReset(BiConsumer<ServerLevel, BoundingBox> hook) {
		HOOKS.add(hook);
	}

	public static int days(ServerLevel level) {
		return RULE == null ? DEFAULT_DAYS : level.getGameRules().getInt(RULE);
	}

	/** True while a reset is running a dungeon's pieces (the squad chest mixin reads it). */
	public static boolean rebuilding() {
		return rebuilding;
	}

	/** Server stopped: drop the running job (it holds a level). */
	public static void clearStatics() {
		job = null;
		rebuilding = false;
	}

	// ---------------------------------------------------------------- finding dungeons

	/** The resettable dungeon whose box holds {@code pos}, or null. */
	@Nullable
	public static StructureStart startAt(ServerLevel level, BlockPos pos) {
		Registry<Structure> reg = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
		for (Holder<Structure> h : reg.getTagOrEmpty(STRUCTURES)) {
			StructureStart s = level.structureManager().getStructureAt(pos, h.value());
			if (s != null && s.isValid()) {
				return s;
			}
		}
		return null;
	}

	@Nullable
	public static ResourceLocation idOf(ServerLevel level, Structure s) {
		return level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(s);
	}

	/** The entry for the dungeon at {@code pos}, made if missing; null when {@code pos} is in no resettable dungeon. */
	@Nullable
	public static DungeonResetData.Entry entryAt(ServerLevel level, BlockPos pos) {
		StructureStart s = startAt(level, pos);
		if (s == null) {
			return null;
		}
		ResourceLocation id = idOf(level, s.getStructure());
		return id == null ? null : DungeonResetData.get(level).getOrCreate(id, s.getChunkPos().toLong(), s.getBoundingBox());
	}

	/** Something happened at {@code pos}; if it is inside a resettable dungeon, its clock starts (or restarts). */
	public static void touch(ServerLevel level, BlockPos pos, Touch what) {
		if (rebuilding) {
			return;
		}
		DungeonResetData.Entry e = entryAt(level, pos);
		if (e == null) {
			return;
		}
		long now = level.getGameTime();
		if (what == Touch.BOSS) {
			e.start(now, level.getDayTime());
			e.bossDown = true;
		} else if (e.clockStart < 0) {
			e.start(now, level.getDayTime());
		}
		DungeonResetData.get(level).changed();
	}

	/** A mob a reset would remove and bring back: a boss or guard of a dungeon, never a pet or a summon. */
	public static boolean isDungeonMob(Entity e) {
		if (!(e instanceof Mob m)) {
			return false;
		}
		if (m instanceof OwnableEntity o && o.getOwnerUUID() != null) {
			return false;
		}
		if (m.getType().is(MOBS) || m.getType().is(BOSSES)) {
			return true;
		}
		for (String t : m.getTags()) {
			if (GUARD_TAGS.contains(t)) {
				return true;
			}
		}
		return false;
	}

	// ---------------------------------------------------------------- the tick

	private static void tick(MinecraftServer server) {
		if (job != null) {
			job.step();
			return;
		}
		if (server.getTickCount() % 20 != 7) {
			return;
		}
		for (ServerLevel level : server.getAllLevels()) {
			DungeonResetData data = DungeonResetData.get(level);
			if (!data.migrated) {
				data.migrated = true;
				data.changed();
				migrate(level, data);
			}
			if (data.isEmpty() || level.players().isEmpty()) {
				continue;
			}
			long now = level.getGameTime();
			int days = days(level);
			for (DungeonResetData.Entry e : data.all()) {
				hint(level, data, e, now);
				if (job == null && e.due(now, level.getDayTime(), days) && approached(level, e.box)) {
					job = new Job(level, e);
				}
			}
		}
	}

	/** Due dungeons reset when someone is on the way but nobody is in or right next to it. */
	public static boolean approached(ServerLevel level, BoundingBox box) {
		AABB inner = AABB.of(box).inflate(MARGIN);
		AABB outer = inner.inflate(APPROACH);
		boolean someone = false;
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator()) {
				continue;
			}
			if (inner.contains(p.position())) {
				return false;
			}
			someone |= outer.contains(p.position());
		}
		return someone;
	}

	static boolean anyoneNear(ServerLevel level, BoundingBox box) {
		AABB inner = AABB.of(box).inflate(MARGIN);
		for (ServerPlayer p : level.players()) {
			if (!p.isSpectator() && inner.contains(p.position())) {
				return true;
			}
		}
		return false;
	}

	private static void hint(ServerLevel level, DungeonResetData data, DungeonResetData.Entry e, long now) {
		if (e.lastReset < 0 || now - e.lastReset > HINT_TICKS) {
			return;
		}
		AABB box = AABB.of(e.box).inflate(4);
		for (ServerPlayer p : level.players()) {
			if (!p.isSpectator() && box.contains(p.position()) && e.hinted.add(p.getUUID())) {
				while (e.hinted.size() > DungeonResetData.MAX_HINTED) {
					e.hinted.remove(e.hinted.iterator().next());
				}
				data.changed();
				p.displayClientMessage(Component.translatable("projecthero.dungeon_reset.stirs", name(e.structure))
						.withStyle(s -> s.withColor(0xC9A0FF).withItalic(true)), true);
				p.sendSystemMessage(Component.translatable("projecthero.dungeon_reset.stirs.chat", name(e.structure)).withStyle(ChatFormatting.GRAY));
				level.playSound(null, p.blockPosition(), SoundEvents.AMBIENT_CAVE.value(), SoundSource.AMBIENT, 0.8f, 0.7f);
			}
		}
	}

	/** {@code structure.projecthero.<id>}, the name the Locator uses. */
	public static Component name(ResourceLocation structure) {
		return Component.translatableWithFallback("structure." + structure.getNamespace() + "." + structure.getPath(), structure.getPath().replace('_', ' '));
	}

	/**
	 * Old saves: dungeons cleared before resets existed (the cleared records the dungeons keep themselves) start their
	 * clock now, the first time this dimension is loaded after the update. Others join the first time someone opens a
	 * vault or chest or fights there.
	 */
	private static void migrate(ServerLevel level, DungeonResetData data) {
		List<BlockPos> cleared = new ArrayList<>();
		com.projecthero.mod.atlantis.AtlantisState.get(level).all().forEach(e -> cleared.add(e.anchor));
		com.projecthero.mod.leviathan.LeviathanState.get(level).all().forEach(e -> cleared.add(e.anchor));
		com.projecthero.mod.subpen.SubPenState.get(level).all().forEach(e -> cleared.add(e.anchor));
		com.projecthero.mod.temple.TempleState.get(level).all().forEach(e -> cleared.add(e.anchor));
		com.projecthero.mod.vaultdungeon.VaultDungeonState.get(level).all().forEach(e -> cleared.add(e.anchor));
		com.projecthero.mod.hideout.HideoutState.get(level).all().forEach(e -> {
			if (e.bossDead || e.cleared) {
				cleared.add(e.core);
			}
		});
		for (BlockPos p : cleared) {
			try {
				DungeonResetData.Entry e = entryAt(level, p);
				if (e != null && e.clockStart < 0) {
					e.start(level.getGameTime(), level.getDayTime());
					e.bossDown = true;
				}
			} catch (RuntimeException ex) {
				ProjectHeroMod.LOGGER.warn("Dungeon reset: couldn't look up the cleared dungeon at {}", p, ex);
			}
		}
		if (!cleared.isEmpty()) {
			ProjectHeroMod.LOGGER.info("Dungeon resets: {} dungeon(s) cleared before 0.18.7 start their clock now in {}", cleared.size(), level.dimension().location());
		}
		data.changed();
	}

	// ---------------------------------------------------------------- the reset itself

	/** What one reset did (tests and the log read it). */
	public record Result(int mobsRemoved, int mobsSpawned, int blocksPlaced, int vaultsRefilled, int chestsRefilled, int gatesRestored) {
	}

	/** Runs a reset of {@code pieces} over {@code box} right now (all its chunks must be loaded). Tests call it directly. */
	public static Result resetNow(ServerLevel level, List<StructurePiece> pieces, BoundingBox box) {
		Run run = new Run(level, pieces, box);
		run.begin();
		while (!run.chunks.isEmpty()) {
			run.chunk(run.chunks.remove(0));
		}
		return run.finish();
	}

	/** One reset in progress: the pieces, the chunks still to run, the proxy and its tallies. */
	static final class Run {
		final ServerLevel level;
		final List<StructurePiece> pieces;
		final BoundingBox box;
		final List<ChunkPos> chunks = new ArrayList<>();
		final List<ChunkPos> all = new ArrayList<>();
		final ResetLevel.Wrapped proxy;
		final BlockPos pivot;
		int removed;

		Run(ServerLevel level, List<StructurePiece> pieces, BoundingBox box) {
			this.level = level;
			this.pieces = pieces;
			this.box = box;
			for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
				for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
					chunks.add(new ChunkPos(cx, cz));
				}
			}
			all.addAll(chunks);
			this.proxy = ResetLevel.wrap(level);
			BoundingBox first = pieces.isEmpty() ? box : pieces.get(0).getBoundingBox();
			BlockPos c = first.getCenter();
			this.pivot = new BlockPos(c.getX(), first.minY(), c.getZ());
		}

		/** Removes the surviving dungeon mobs (so the respawn doesn't double them up). */
		void begin() {
			AABB area = AABB.of(box).inflate(16);
			for (Entity e : level.getEntities((Entity) null, area, DungeonReset::isDungeonMob)) {
				e.discard();
				removed++;
			}
		}

		void chunk(ChunkPos c) {
			BoundingBox chunkBox = new BoundingBox(c.getMinBlockX(), level.getMinBuildHeight(), c.getMinBlockZ(),
					c.getMaxBlockX(), level.getMaxBuildHeight() - 1, c.getMaxBlockZ());
			WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(RandomSupport.generateUniqueSeed()));
			random.setDecorationSeed(level.getSeed(), c.getMinBlockX(), c.getMinBlockZ());
			rebuilding = true;
			try {
				for (StructurePiece piece : pieces) {
					if (piece.getBoundingBox().intersects(chunkBox)) {
						try {
							piece.postProcess(proxy.level(), level.structureManager(), level.getChunkSource().getGenerator(), random, chunkBox, c, pivot);
						} catch (RuntimeException ex) {
							ProjectHeroMod.LOGGER.warn("Dungeon reset: a {} piece failed in chunk {}", piece.getClass().getSimpleName(), c, ex);
						}
					}
				}
			} finally {
				rebuilding = false;
			}
		}

		Result finish() {
			int vaults = proxy.handler().vaultsReset;
			int chests = 0;
			int gates = 0;
			List<PuzzleLockBlock.Entity> locks = new ArrayList<>();
			for (ChunkPos c : all) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(c.x, c.z);
				if (chunk == null) {
					continue;
				}
				for (BlockEntity be : new ArrayList<>(chunk.getBlockEntities().values())) {
					if (!box.isInside(be.getBlockPos())) {
						continue;
					}
					if (be instanceof HeroVaultBlockEntity v && !v.looted().isEmpty()) {
						v.reset();
						vaults++;
					} else if (SquadLoot.resetCopies(be)) {
						chests++;
					} else if (be instanceof PuzzleLockBlock.Entity lock) {
						locks.add(lock);
					}
				}
			}
			for (PuzzleLockBlock.Entity lock : locks) {
				gates += proxy.handler().restore(lock.gateMin, lock.gateMax);
			}
			for (BiConsumer<ServerLevel, BoundingBox> hook : HOOKS) {
				try {
					hook.accept(level, box);
				} catch (RuntimeException ex) {
					ProjectHeroMod.LOGGER.warn("Dungeon reset hook failed", ex);
				}
			}
			proxy.handler().held.clear();
			return new Result(removed, proxy.handler().spawned, proxy.handler().placed, vaults, chests, gates);
		}
	}

	/** A live reset: hold the chunks, wait for them (and their entities) to load, run a few chunks a tick, let go. */
	static final class Job {
		final ServerLevel level;
		final String key;
		final List<ChunkPos> held = new ArrayList<>();
		Run run;
		int waited;

		Job(ServerLevel level, DungeonResetData.Entry e) {
			this.level = level;
			this.key = e.key();
			BoundingBox b = e.box;
			for (int cx = (b.minX() - 16) >> 4; cx <= (b.maxX() + 16) >> 4; cx++) {
				for (int cz = (b.minZ() - 16) >> 4; cz <= (b.maxZ() + 16) >> 4; cz++) {
					ChunkPos c = new ChunkPos(cx, cz);
					level.getChunkSource().addRegionTicket(TICKET, c, 2, c);
					held.add(c);
				}
			}
		}

		void step() {
			DungeonResetData data = DungeonResetData.get(level);
			DungeonResetData.Entry e = data.get(key);
			if (e == null || level.getServer().overworld() == null) {
				end();
				return;
			}
			if (run == null) {
				if (anyoneNear(level, e.box)) {
					end(); // someone walked in while it loaded: try again another time
					return;
				}
				if (++waited > LOAD_TIMEOUT_TICKS) {
					ProjectHeroMod.LOGGER.warn("Dungeon reset: {} didn't load in time, will retry", key);
					end();
					return;
				}
				for (ChunkPos c : held) {
					if (!level.isPositionEntityTicking(new BlockPos(c.getMiddleBlockX(), e.box.minY(), c.getMiddleBlockZ()))) {
						return;
					}
				}
				LevelChunk startChunk = level.getChunk(e.start().x, e.start().z);
				Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(e.structure);
				StructureStart start = structure == null ? null : startChunk.getStartForStructure(structure);
				if (start == null || !start.isValid()) {
					ProjectHeroMod.LOGGER.warn("Dungeon reset: {} has no structure start any more; forgetting it", key);
					e.clockStart = -1;
					data.changed();
					end();
					return;
				}
				run = new Run(level, start.getPieces(), start.getBoundingBox());
				run.begin();
				return;
			}
			for (int i = 0; i < CHUNKS_PER_TICK && !run.chunks.isEmpty(); i++) {
				run.chunk(run.chunks.remove(0));
			}
			if (run.chunks.isEmpty()) {
				Result r = run.finish();
				e.clockStart = -1;
				e.bossDown = false;
				e.resets++;
				e.lastReset = level.getGameTime();
				e.hinted.clear();
				data.changed();
				ProjectHeroMod.LOGGER.info("Dungeon reset: {} in {} -- {}", key, level.dimension().location(), r);
				end();
			}
		}

		void end() {
			for (ChunkPos c : held) {
				level.getChunkSource().removeRegionTicket(TICKET, c, 2, c);
			}
			held.clear();
			job = null;
		}
	}

	/** Test seam: is a live reset running? */
	public static boolean busy() {
		return job != null;
	}
}
