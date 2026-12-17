package com.projecthero.mod.gametest;

import static net.fabricmc.fabric.api.gametest.v1.FabricGameTest.EMPTY_STRUCTURE;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.coraltemple.block.CoralTempleBlocks;
import com.projecthero.mod.coraltemple.block.TideWheelBlock;
import com.projecthero.mod.coraltemple.entity.TidePriestess;
import com.projecthero.mod.coraltemple.worldgen.CoralTempleBuilder;
import com.projecthero.mod.coraltemple.worldgen.CoralTemplePiece;
import com.projecthero.mod.dungeon.DungeonReset;
import com.projecthero.mod.dungeon.DungeonResetData;
import com.projecthero.mod.hideout.HideoutFaction;
import com.projecthero.mod.hideout.block.HideoutBlocks;
import com.projecthero.mod.hideout.puzzle.PuzzleLockBlock;
import com.projecthero.mod.hideout.worldgen.HideoutPiece;
import com.projecthero.mod.loot.HeroVault;
import com.projecthero.mod.loot.HeroVaultBlockEntity;
import com.projecthero.mod.loot.LootItems;
import com.projecthero.mod.space.loot.SquadLoot;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.7 dungeon resets: the clock steps a whole day at a time and a 0-day rule never resets; a due dungeon resets
 * only when someone is on the way and nobody is inside or next to it; a Coral Temple that was beaten comes back (the
 * Priestess once, her guardians without doubling, the wheels unturned, the vault sealed again) while a player's block and
 * a mined wall stay as they are; a solved hideout puzzle wing relocks and its plain-block gate comes back; loot chests
 * give each player their own fill and a reset forgets every fill.
 *
 * <p>The two full-structure tests run alone in their own batches, 60 blocks above the test, with chunk tickets of their
 * own, waiting for the chunks to be entity-ticking before building (the Sub Pen / Coral Temple lesson).
 */
public class DungeonResetGameTests implements FabricGameTest {
	private static final TicketType<ChunkPos> TICKET = TicketType.create("projecthero_test_dungeon_reset", Comparator.comparingLong(ChunkPos::toLong));

	// ---------------------------------------------------------------- helpers

	private static void tickets(ServerLevel level, BoundingBox b, boolean on) {
		for (int cx = (b.minX() >> 4) - 1; cx <= (b.maxX() >> 4) + 1; cx++) {
			for (int cz = (b.minZ() >> 4) - 1; cz <= (b.maxZ() >> 4) + 1; cz++) {
				ChunkPos c = new ChunkPos(cx, cz);
				if (on) {
					level.getChunkSource().addRegionTicket(TICKET, c, 2, c);
				} else {
					level.getChunkSource().removeRegionTicket(TICKET, c, 2, c);
				}
			}
		}
	}

	private static boolean ticking(ServerLevel level, BoundingBox b) {
		for (int cx = b.minX() >> 4; cx <= b.maxX() >> 4; cx++) {
			for (int cz = b.minZ() >> 4; cz <= b.maxZ() >> 4; cz++) {
				if (!level.isPositionEntityTicking(new BlockPos((cx << 4) + 8, b.minY(), (cz << 4) + 8))) {
					return false;
				}
			}
		}
		return true;
	}

	private static AABB area(BoundingBox b) {
		return new AABB(b.minX(), b.minY() - 16, b.minZ(), b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1);
	}

	private static void clear(ServerLevel level, BoundingBox b) {
		AABB box = area(b).inflate(2);
		for (Entity e : level.getEntitiesOfClass(Entity.class, box.inflate(8), e -> !(e instanceof Player))) {
			e.discard();
		}
		BlockPos.betweenClosedStream(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))
				.forEach(p -> {
					if (!level.getBlockState(p).isAir()) {
						level.removeBlockEntity(p);
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
					}
				});
	}

	/** Tickets over the piece, waits until it is entity-ticking, builds it, runs {@code checks}, clears up, succeeds. */
	private static void withPiece(GameTestHelper h, StructurePiece piece, Consumer<ServerLevel> build, Consumer<ServerLevel> checks) {
		ServerLevel level = h.getLevel();
		BoundingBox b = piece.getBoundingBox();
		tickets(level, b, true);
		await(h, level, b, 0, () -> {
			clear(level, b);
			build.accept(level);
			h.runAfterDelay(2, () -> {
				try {
					checks.accept(level);
				} finally {
					clear(level, b);
					tickets(level, b, false);
				}
				h.succeed();
			});
		});
	}

	private static void await(GameTestHelper h, ServerLevel level, BoundingBox b, int waited, Runnable then) {
		if (!ticking(level, b) && waited < 300) {
			h.runAfterDelay(2, () -> await(h, level, b, waited + 2, then));
			return;
		}
		then.run();
	}

	private static int count(ServerLevel level, AABB box, java.util.function.Predicate<Mob> what) {
		return level.getEntitiesOfClass(Mob.class, box, m -> m.isAlive() && what.test(m)).size();
	}

	// ---------------------------------------------------------------- the clock and the "nobody near" rule

	@GameTest(template = EMPTY_STRUCTURE, batch = "dungeon_reset_clock")
	public void clockStepsAWholeDayAtATime(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		DungeonResetData.Entry e = DungeonResetData.get(level).getOrCreate(ProjectHeroMod.id("test_dungeon"), ChunkPos.ZERO.toLong(),
				new BoundingBox(0, 0, 0, 10, 10, 10));
		e.clockStart = 1000L;
		long day = 24000L;
		h.assertFalse(e.due(1000L + 3 * day - 1, 3), "not due one tick short of 3 days");
		h.assertTrue(e.due(1000L + 3 * day, 3), "due at exactly 3 days");
		h.assertTrue(e.due(1000L + 3 * day, 2) && !e.due(1000L + 3 * day - 1, 4), "each day of the rule is one 24000-tick step");
		h.assertTrue(e.due(1000L + day, 1) && !e.due(1000L + day - 1, 1), "1 day: one step");
		h.assertFalse(e.due(Long.MAX_VALUE / 2, 0), "0 days: never");
		// sleeping or /time add move the day time only: that counts too
		e.start(1000L, 6000L);
		h.assertFalse(e.due(1001L, 6000L + 3 * day - 1, 3), "day time: not one tick short");
		h.assertTrue(e.due(1001L, 6000L + 3 * day, 3), "day time: 3 days skipped by sleeping or /time add");
		h.assertFalse(e.due(1001L, 0L, 3), "/time set back never makes it due");
		e.clockStart = -1L;
		h.assertFalse(e.due(Long.MAX_VALUE / 2, 3), "no clock, nothing to reset");
		h.assertTrue(DungeonReset.days(level) == DungeonReset.DEFAULT_DAYS || DungeonReset.days(level) >= 0, "the gamerule reads");
		DungeonResetData.get(level).clearForTest();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "dungeon_reset_near", timeoutTicks = 60)
	public void resetsOnlyWhenNobodyIsNear(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		// a dungeon box well away from the test, so no other test's players stand in it
		BlockPos base = h.absolutePos(new BlockPos(0, 40, 0)).offset(400, 0, 400);
		BoundingBox box = new BoundingBox(base.getX(), base.getY(), base.getZ(), base.getX() + 30, base.getY() + 20, base.getZ() + 30);
		List<ServerPlayer> others = new ArrayList<>();
		for (ServerPlayer p : level.players()) {
			if (AABB.of(box).inflate(DungeonReset.MARGIN + DungeonReset.APPROACH + 50).contains(p.position())) {
				others.add(p);
			}
		}
		h.assertTrue(others.isEmpty(), "nobody else around the test box");
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		try {
			p.moveTo(base.getX() + 15, base.getY() + 5, base.getZ() + 15);
			h.assertFalse(DungeonReset.approached(level, box), "a player inside: never");
			p.moveTo(base.getX() - DungeonReset.MARGIN + 2, base.getY() + 5, base.getZ() + 15);
			h.assertFalse(DungeonReset.approached(level, box), "a player within the margin: never");
			p.moveTo(base.getX() - DungeonReset.MARGIN - 20, base.getY() + 5, base.getZ() + 15);
			h.assertTrue(DungeonReset.approached(level, box), "a player on the way (outside the margin, inside the approach ring): reset");
			p.moveTo(base.getX() - DungeonReset.MARGIN - DungeonReset.APPROACH - 30, base.getY() + 5, base.getZ() + 15);
			h.assertFalse(DungeonReset.approached(level, box), "nobody on the way: wait (its chunks aren't worth loading)");
		} finally {
			level.getServer().getPlayerList().remove(p);
		}
		h.succeed();
	}

	// ---------------------------------------------------------------- per-player loot chests

	@GameTest(template = EMPTY_STRUCTURE)
	public void lootChestsFillPerPlayerAndResetForgetsThem(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos at = new BlockPos(2, 1, 2);
		h.setBlock(at, Blocks.CHEST);
		ChestBlockEntity be = (ChestBlockEntity) level.getBlockEntity(h.absolutePos(at));
		be.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, ProjectHeroMod.id("chests/vault_tier2")), 99L);
		h.assertTrue(be.getLootTable() == null && SquadLoot.isSquadChest(be), "a dungeon chest keeps its table to itself (hoppers find nothing)");
		h.assertTrue(be.isEmpty(), "its own inventory stays empty");
		ServerPlayer a = h.makeMockServerPlayerInLevel();
		ServerPlayer b = h.makeMockServerPlayerInLevel();
		try {
			var ca = SquadLoot.open(be, a);
			var cb = SquadLoot.open(be, b);
			h.assertTrue(ca != cb, "two players, two fills");
			ca.clearContent();
			h.assertTrue(SquadLoot.open(be, b) == cb && SquadLoot.data(be).copies() == 2, "emptying yours leaves your friend's");
			h.assertTrue(SquadLoot.open(be, a) == ca, "and you get no second roll");
			h.assertTrue(SquadLoot.resetCopies(be) && SquadLoot.data(be).copies() == 0, "a reset forgets every fill");
			h.assertTrue(SquadLoot.open(be, a) != ca, "so the next look rolls fresh loot");
		} finally {
			level.getServer().getPlayerList().remove(a);
			level.getServer().getPlayerList().remove(b);
		}
		// a chest someone keeps things in is left alone
		BlockPos at2 = new BlockPos(4, 1, 2);
		h.setBlock(at2, Blocks.CHEST);
		ChestBlockEntity kept = (ChestBlockEntity) level.getBlockEntity(h.absolutePos(at2));
		kept.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND));
		kept.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, ProjectHeroMod.id("chests/vault_tier2")), 5L);
		h.assertTrue(!SquadLoot.isSquadChest(kept) && kept.getLootTable() == null && kept.getItem(0).is(net.minecraft.world.item.Items.DIAMOND),
				"a chest that holds items stays an ordinary chest and gets no loot added");
		h.succeed();
	}

	// ---------------------------------------------------------------- a whole dungeon: the Coral Temple

	@GameTest(template = EMPTY_STRUCTURE, batch = "dungeon_reset_coral", timeoutTicks = 700)
	public void beatenCoralTempleComesBack(GameTestHelper h) {
		CoralTemplePiece piece = new CoralTemplePiece(h.absolutePos(new BlockPos(4, 60, 4)), Rotation.NONE);
		BoundingBox b = piece.getBoundingBox();
		withPiece(h, piece, piece::buildAll, level -> {
			AABB box = area(b);
			int guardsBefore = count(level, box, m -> DungeonReset.isDungeonMob(m) && !(m instanceof TidePriestess));
			h.assertTrue(guardsBefore > 0, "the temple has guards to start with");
			// beat it: both wheels, the Priestess, the vault
			for (BlockPos w : new BlockPos[] {CoralTempleBuilder.WEST_WHEEL, CoralTempleBuilder.EAST_WHEEL}) {
				BlockPos wp = piece.world(w);
				TideWheelBlock.turn(level, wp, level.getBlockState(wp));
				h.assertTrue(level.getBlockState(wp).getValue(TideWheelBlock.TURNED), "turned " + w);
			}
			TidePriestess boss = level.getEntitiesOfClass(TidePriestess.class, box, TidePriestess::isAlive).get(0);
			boss.hurt(level.damageSources().generic(), 10000f);
			boss.discard();
			BlockPos seal = piece.world(CoralTempleBuilder.SEAL);
			h.assertTrue(level.getBlockState(seal).is(LootItems.HERO_VAULT), "her death opened the vault");
			ServerPlayer looter = h.makeMockServerPlayerInLevel();
			((HeroVaultBlockEntity) level.getBlockEntity(seal)).markLooted(looter.getUUID());
			level.getServer().getPlayerList().remove(looter);
			// half the guardians fall
			List<Mob> guards = level.getEntitiesOfClass(Mob.class, box, m -> m.isAlive() && DungeonReset.isDungeonMob(m));
			for (int i = 0; i < guards.size() / 2; i++) {
				guards.get(i).discard();
			}
			// a player's block in the air of the entrance, and a mined wall block
			BlockPos build = null;
			BlockPos wall = null;
			for (BlockPos p : BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ())) {
				BlockState s = level.getBlockState(p);
				if (build == null && s.isAir()) {
					build = p.immutable();
				} else if (wall == null && !s.isAir() && s.getFluidState().isEmpty() && !s.is(com.projecthero.mod.dungeon.ResetLevel.RESETTABLE)
						&& level.getBlockEntity(p) == null) {
					wall = p.immutable();
				}
				if (build != null && wall != null) {
					break;
				}
			}
			h.assertTrue(build != null && wall != null, "found a spot to build and a wall to mine");
			level.setBlock(build, Blocks.GOLD_BLOCK.defaultBlockState(), 3);
			level.setBlock(wall, Blocks.AIR.defaultBlockState(), 3);

			DungeonReset.Result r = DungeonReset.resetNow(level, List.of(piece), b);

			List<TidePriestess> back = level.getEntitiesOfClass(TidePriestess.class, box, TidePriestess::isAlive);
			h.assertTrue(back.size() == 1, "exactly one Priestess is back (got " + back.size() + ") -- " + r);
			int guardsAfter = count(level, box, m -> DungeonReset.isDungeonMob(m) && !(m instanceof TidePriestess));
			h.assertTrue(guardsAfter > guardsBefore / 2 && guardsAfter <= guardsBefore + guardsBefore / 4,
					"the guardians are back without doubling up (" + guardsBefore + " before, " + guardsAfter + " after)");
			h.assertTrue(level.getEntitiesOfClass(Mob.class, box, m -> m.getTags().contains(DungeonReset.MOB_TAG)).size() == r.mobsSpawned(),
					"every respawned mob is tagged");
			for (BlockPos w : new BlockPos[] {CoralTempleBuilder.WEST_WHEEL, CoralTempleBuilder.EAST_WHEEL}) {
				BlockState s = level.getBlockState(piece.world(w));
				h.assertTrue(s.is(CoralTempleBlocks.TIDE_WHEEL) && !s.getValue(TideWheelBlock.TURNED), "the wheels relock: " + w);
			}
			h.assertTrue(level.getBlockState(seal).is(CoralTempleBlocks.TIDE_SEAL), "the vault is sealed again");
			h.assertTrue(HeroVault.tierAt(level, seal) == 0, "(no open vault left behind)");
			h.assertTrue(level.getBlockState(build).is(Blocks.GOLD_BLOCK), "the player's block stays");
			h.assertTrue(level.getBlockState(wall).isAir(), "the mined wall stays mined (blocks never regenerate)");
		});
	}

	// ---------------------------------------------------------------- a hideout's puzzle wing

	@GameTest(template = EMPTY_STRUCTURE, batch = "dungeon_reset_hideout", timeoutTicks = 700)
	public void solvedHideoutPuzzleRelocks(GameTestHelper h) {
		HideoutPiece piece = new HideoutPiece(HideoutFaction.values()[0], h.absolutePos(new BlockPos(4, 60, 4)), Rotation.CLOCKWISE_90);
		BoundingBox b = piece.getBoundingBox();
		withPiece(h, piece, piece::buildAll, level -> {
			PuzzleLockBlock.Entity lock = null;
			for (int cx = b.minX() >> 4; cx <= b.maxX() >> 4 && lock == null; cx++) {
				for (int cz = b.minZ() >> 4; cz <= b.maxZ() >> 4 && lock == null; cz++) {
					for (var be : level.getChunk(cx, cz).getBlockEntities().values()) {
						if (be instanceof PuzzleLockBlock.Entity l && b.isInside(be.getBlockPos())) {
							lock = l;
							break;
						}
					}
				}
			}
			h.assertTrue(lock != null, "the hideout has a puzzle lock");
			BlockPos lockPos = lock.getBlockPos();
			BlockPos gateMin = lock.gateMin, gateMax = lock.gateMax;
			int gateBefore = 0;
			for (BlockPos p : BlockPos.betweenClosed(gateMin, gateMax)) {
				gateBefore += level.getBlockState(p).isAir() ? 0 : 1;
			}
			h.assertTrue(gateBefore > 0, "a closed gate");
			lock.solve(level, lockPos, level.getBlockState(lockPos));
			h.assertTrue(level.getBlockState(lockPos).getValue(PuzzleLockBlock.SOLVED), "solved");
			// the boss falls and the core is broken
			BlockPos core = piece.corePos();
			level.setBlock(core, Blocks.AIR.defaultBlockState(), 3);
			BlockPos vault = piece.vaultPos();
			HeroVault.place(level, vault, 3, net.minecraft.core.Direction.NORTH);

			DungeonReset.Result r = DungeonReset.resetNow(level, List.of(piece), b);

			h.assertFalse(level.getBlockState(lockPos).getValue(PuzzleLockBlock.SOLVED), "the puzzle relocks -- " + r);
			int gateAfter = 0;
			for (BlockPos p : BlockPos.betweenClosed(gateMin, gateMax)) {
				gateAfter += level.getBlockState(p).isAir() ? 0 : 1;
			}
			h.assertTrue(gateAfter >= gateBefore - 1, "its gate is back (" + gateBefore + " before, " + gateAfter + " after)");
			h.assertTrue(level.getBlockState(core).is(HideoutBlocks.CORE), "the core is back");
			h.assertTrue(level.getBlockState(vault).is(HideoutBlocks.SEAL), "the vault is sealed again");
		});
	}
}
