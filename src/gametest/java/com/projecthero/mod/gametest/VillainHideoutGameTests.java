package com.projecthero.mod.gametest;

import java.util.List;
import java.util.UUID;

import com.projecthero.mod.event.EventInstance;
import com.projecthero.mod.event.EventTypes;
import com.projecthero.mod.hideout.HideoutBoss;
import com.projecthero.mod.hideout.HideoutCalm;
import com.projecthero.mod.hideout.HideoutEntityTypes;
import com.projecthero.mod.hideout.HideoutFaction;
import com.projecthero.mod.hideout.HideoutGuards;
import com.projecthero.mod.hideout.HideoutState;
import com.projecthero.mod.hideout.block.HideoutBlocks;
import com.projecthero.mod.hideout.block.HideoutCoreBlock;
import com.projecthero.mod.hideout.worldgen.HideoutPiece;
import com.projecthero.mod.loot.HeroVault;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.5 Tier 3 villain hideouts. For each faction: the hideout builds with its guards, mini-boss, traps, a sealed core
 * and a sealed vault; the core can't be broken while the boss lives; killing the boss + breaking the core clears it,
 * opens the Tier 3 vault and calms that faction's raids nearby (but not other factions', and not far away). Plus: every
 * mini-boss switches to the player who hurt it most (the shared threat table).
 *
 * <p>Each hideout is built 30 blocks above its test (in its own batch, so nothing else runs beside it) and everything it
 * placed or spawned is cleared before the test ends.
 */
public class VillainHideoutGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper helper, Vec3 at) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		return p;
	}

	private static HideoutPiece build(GameTestHelper helper, HideoutFaction faction, Rotation rot) {
		BlockPos origin = helper.absolutePos(new BlockPos(4, 60, 4)); // v0.17.7: the crawl wings reach 40 blocks down
		HideoutState.get(helper.getLevel()).resetForTest();
		HideoutPiece piece = new HideoutPiece(faction, origin, rot);
		clear(helper.getLevel(), piece);
		piece.buildAll(helper.getLevel());
		return piece;
	}

	private static AABB area(HideoutPiece piece) {
		BoundingBox b = piece.getBoundingBox();
		return new AABB(b.minX(), b.minY() - 14, b.minZ(), b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1);
	}

	/** Removes every block and non-player entity the hideout may have placed. */
	private static void clear(ServerLevel level, HideoutPiece piece) {
		AABB box = area(piece).inflate(2);
		for (Entity e : level.getEntitiesOfClass(Entity.class, box.inflate(8), e -> !(e instanceof Player))) {
			e.discard();
		}
		BlockPos.betweenClosedStream(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))
				.forEach(p -> {
					if (!level.getBlockState(p).isAir()) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
					}
				});
	}

	private static EventInstance raidOf(HideoutFaction faction) {
		String type = switch (faction) {
			case KINGPIN -> com.projecthero.mod.syndicate.SyndicateBust.TYPE_ID;
			case ULTRON -> com.projecthero.mod.ultron.UltronUprising.TYPE_ID;
			case APOKOLIPS -> com.projecthero.mod.darkseid.raid.DarkseidRaid.TYPE_ID;
			case FROST -> com.projecthero.mod.frostgiant.FrostGiantAssault.TYPE_ID;
			case GRAVE -> com.projecthero.mod.event.EventTypes.ZOMBIE_RAID; // v0.17.7
			default -> null;
		};
		return type == null ? null : EventTypes.create(type, UUID.randomUUID());
	}

	/** The whole clearing flow for one faction. */
	private static void hideoutFlow(GameTestHelper helper, HideoutFaction faction, int minGuards) {
		ServerLevel level = helper.getLevel();
		// v0.17.7: the crawl wings reach ~90 blocks from the test -- force those chunks so their mobs are loaded and found
		BoundingBox fb = piece0(helper, faction).getBoundingBox();
		force(level, fb, true);
		helper.runAfterDelay(40, () -> hideoutChecks(helper, faction, minGuards, fb));
	}

	private static HideoutPiece piece0(GameTestHelper helper, HideoutFaction faction) {
		return new HideoutPiece(faction, helper.absolutePos(new BlockPos(4, 60, 4)), Rotation.CLOCKWISE_90);
	}

	private static void force(ServerLevel level, BoundingBox b, boolean on) {
		for (int cx = b.minX() >> 4; cx <= b.maxX() >> 4; cx++) {
			for (int cz = b.minZ() >> 4; cz <= b.maxZ() >> 4; cz++) {
				level.setChunkForced(cx, cz, on);
			}
		}
	}

	private static void hideoutChecks(GameTestHelper helper, HideoutFaction faction, int minGuards, BoundingBox forced) {
		ServerLevel level = helper.getLevel();
		HideoutPiece piece = build(helper, faction, Rotation.CLOCKWISE_90);
		try {
			BlockPos core = piece.corePos();
			BlockPos vault = piece.vaultPos();
			AABB box = area(piece);
			BlockState coreState = level.getBlockState(core);
			helper.assertTrue(coreState.is(HideoutBlocks.CORE) && coreState.getValue(HideoutCoreBlock.SEALED)
					&& coreState.getValue(HideoutCoreBlock.FACTION) == faction, faction + ": a sealed core of the right faction at " + core);
			helper.assertTrue(level.getBlockState(vault).is(HideoutBlocks.SEAL), faction + ": a sealed vault at " + vault);
			List<Mob> guards = level.getEntitiesOfClass(Mob.class, box, HideoutGuards::isGuard);
			helper.assertTrue(guards.size() >= minGuards, faction + ": at least " + minGuards + " guards (got " + guards.size() + ")");
			helper.assertTrue(guards.stream().allMatch(Mob::isPersistenceRequired), faction + ": guards never despawn");
			List<Mob> bosses = level.getEntitiesOfClass(Mob.class, box, m -> m instanceof HideoutBoss b && core.equals(b.hideoutLink().core()));
			helper.assertTrue(bosses.size() == 1, faction + ": exactly one mini-boss bound to the core (got " + bosses.size() + ")");
			int traps = 0;
			for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
				BlockState s = level.getBlockState(p);
				if (s.is(HideoutBlocks.ALARM) || s.is(HideoutBlocks.VENT) || s.is(Blocks.DISPENSER)) {
					traps++;
				}
			}
			helper.assertTrue(traps >= 2, faction + ": traps placed (got " + traps + ")");
			// v0.18.7: the puzzle wing (one lock, the secret room's bonus chest) and the faction's gauntlet traps
			int locks = 0, secret = 0, crumbling = 0, crushers = 0;
			for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
				BlockState s = level.getBlockState(p);
				if (s.is(com.projecthero.mod.hideout.puzzle.PuzzleBlocks.PUZZLE_LOCK)) {
					locks++;
					helper.assertTrue(level.getBlockEntity(p) instanceof com.projecthero.mod.hideout.puzzle.PuzzleLockBlock.Entity e
							&& e.kind == com.projecthero.mod.hideout.worldgen.CrawlWing.puzzleOf(faction).kind, faction + ": the lock knows its puzzle");
				} else if (s.is(com.projecthero.mod.temple.block.TempleBlocks.CRUMBLING_FLOOR)) {
					crumbling++;
				} else if (s.is(com.projecthero.mod.hideout.puzzle.PuzzleBlocks.CRUSHER)) {
					crushers++;
				} else if (s.is(Blocks.CHEST) && "projecthero:chests/hideout_secret".equals(String.valueOf(com.projecthero.mod.space.loot.SquadLoot.tableOf(level.getBlockEntity(p)) == null ? null
						: com.projecthero.mod.space.loot.SquadLoot.tableOf(level.getBlockEntity(p)).location()))) {
					secret++;
				}
			}
			helper.assertTrue(locks == 1, faction + ": one puzzle lock (got " + locks + ")");
			helper.assertTrue(secret == 1, faction + ": the secret room's bonus chest (got " + secret + ")");
			java.util.EnumSet<com.projecthero.mod.hideout.worldgen.CrawlWing.Trap> want = com.projecthero.mod.hideout.worldgen.CrawlWing.trapsOf(faction);
			helper.assertTrue(!want.contains(com.projecthero.mod.hideout.worldgen.CrawlWing.Trap.PIT) || crumbling >= 6, faction + ": the pit's crumbling floor (" + crumbling + ")");
			helper.assertTrue(!want.contains(com.projecthero.mod.hideout.worldgen.CrawlWing.Trap.CRUSHER) || crushers >= 6, faction + ": the crushers (" + crushers + ")");
			// a keycard door and the guard roles (v0.18.7: no alarm zone, panels, cameras or wave points)
			int locked = 0, alarmKit = 0;
			for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
				BlockState s = level.getBlockState(p);
				if (s.is(com.projecthero.mod.alarm.block.AlarmBlocks.BLAST_DOOR) && s.getValue(com.projecthero.mod.alarm.block.BlastDoorBlock.LOCKED)) {
					locked++;
				} else if (s.is(com.projecthero.mod.alarm.block.AlarmBlocks.PANEL) || s.is(com.projecthero.mod.alarm.block.AlarmBlocks.CAMERA)
						|| s.is(com.projecthero.mod.alarm.block.AlarmBlocks.LASER) || s.is(com.projecthero.mod.alarm.block.AlarmBlocks.SPAWN_POINT)) {
					alarmKit++;
				}
			}
			helper.assertTrue(locked >= 3, faction + ": the keycard Blast Door (" + locked + " panels)");
			helper.assertTrue(alarmKit == 0, faction + ": no alarm kit left (" + alarmKit + ")");
			java.util.function.Function<com.projecthero.mod.alarm.GuardRole, Long> role = r -> guards.stream().filter(m -> com.projecthero.mod.alarm.AlarmGuards.hasRole(m, r)).count();
			helper.assertTrue(role.apply(com.projecthero.mod.alarm.GuardRole.CAPTAIN) == 1, faction + ": exactly one Captain");
			helper.assertTrue(role.apply(com.projecthero.mod.alarm.GuardRole.SNIPER) >= 1 && role.apply(com.projecthero.mod.alarm.GuardRole.MEDIC) >= 1
					&& role.apply(com.projecthero.mod.alarm.GuardRole.SHIELD) >= 1, faction + ": a sniper, a medic and a shield-bearer");

			ServerPlayer player = mock(helper, Vec3.atCenterOf(core).add(1.5, 0, 0));
			helper.assertTrue(coreState.getDestroyProgress(player, level, core) == 0f, faction + ": the sealed core can't be broken");
			helper.assertFalse(HideoutState.get(level).cleared(core), faction + ": not cleared yet");

			Mob boss = bosses.get(0);
			boss.kill();
			BlockState open = level.getBlockState(core);
			helper.assertTrue(open.is(HideoutBlocks.CORE) && !open.getValue(HideoutCoreBlock.SEALED), faction + ": the boss's death drops the seal");
			helper.assertTrue(open.getDestroyProgress(player, level, core) > 0f, faction + ": the open core can be broken");
			helper.assertTrue(HideoutState.get(level).bossDead(core), faction + ": the boss's death is recorded");

			helper.assertTrue(player.gameMode.destroyBlock(core), faction + ": the player breaks the core");
			helper.assertTrue(HideoutState.get(level).cleared(core), faction + ": cleared after the core breaks");
			helper.assertTrue(HeroVault.tierAt(level, vault) == 3, faction + ": the sealed vault is now an open Tier 3 Hero Vault");
			HeroVault.Opened opened = HeroVault.open(level, vault, player);
			helper.assertTrue(opened.result() == HeroVault.OpenResult.OPENED, faction + ": the vault opens for the player");

			helper.assertTrue(HideoutCalm.calmed(level, faction, core.offset(300, 0, 0)), faction + ": raids calmed 300 blocks away");
			helper.assertFalse(HideoutCalm.calmed(level, faction, core.offset(700, 0, 0)), faction + ": not calmed 700 blocks away");
			HideoutFaction other = faction == HideoutFaction.KINGPIN ? HideoutFaction.ULTRON : HideoutFaction.KINGPIN;
			helper.assertFalse(HideoutCalm.calmed(level, other, core), faction + ": another faction is not calmed");
			EventInstance raid = raidOf(faction);
			if (raid != null) {
				helper.assertTrue(HideoutCalm.refuses(level, raid, core.offset(100, 0, 0)), faction + ": its raid start is refused nearby");
				helper.assertFalse(com.projecthero.mod.event.EventManager.start(level, raid, core.offset(100, 0, 0)),
						faction + ": EventManager.start refuses it");
			}
			// the calm runs out after five days
			HideoutState.Entry e = HideoutState.get(level).at(core);
			helper.assertTrue(e.calmLeft(e.clearedAt + HideoutState.CALM_TICKS - 1) > 0 && e.calmLeft(e.clearedAt + HideoutState.CALM_TICKS) == 0,
					faction + ": the calm lasts exactly five days");
			player.discard();
		} finally {
			clear(level, piece);
			HideoutState.get(level).resetForTest();
			force(level, forced, false);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "hideout_kingpin", timeoutTicks = 200)
	public void kingpinsFrontClears(GameTestHelper helper) {
		hideoutFlow(helper, HideoutFaction.KINGPIN, 10);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "hideout_ultron", timeoutTicks = 200)
	public void ultronForgeClears(GameTestHelper helper) {
		hideoutFlow(helper, HideoutFaction.ULTRON, 10);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "hideout_apokolips", timeoutTicks = 200)
	public void apokolipsOutpostClears(GameTestHelper helper) {
		hideoutFlow(helper, HideoutFaction.APOKOLIPS, 10);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "hideout_symbiote", timeoutTicks = 200)
	public void symbioteHiveClears(GameTestHelper helper) {
		hideoutFlow(helper, HideoutFaction.SYMBIOTE, 10);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "hideout_frost", timeoutTicks = 200)
	public void frostGiantHallClears(GameTestHelper helper) {
		hideoutFlow(helper, HideoutFaction.FROST, 5);
	}

	// v0.17.7: the three new Tier 3 hideouts get the same full check (zone, panels, keycard door, roles, boss, clearing, calm)

	@GameTest(template = EMPTY_STRUCTURE, batch = "hideout_gravebound", timeoutTicks = 200)
	public void graveboundCryptClears(GameTestHelper helper) {
		hideoutFlow(helper, HideoutFaction.GRAVE, 10);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "hideout_carnage", timeoutTicks = 200)
	public void carnageNestClears(GameTestHelper helper) {
		hideoutFlow(helper, HideoutFaction.CARNAGE, 10);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "hideout_oathbreaker", timeoutTicks = 200)
	public void oathbreakerKeepClears(GameTestHelper helper) {
		hideoutFlow(helper, HideoutFaction.OATH, 10);
	}

	/** Each hideout's vault rolls only its own faction's artifact (the near_hideout condition on the artifact pools). */
	@GameTest(template = EMPTY_STRUCTURE, batch = "hideout_artifacts", timeoutTicks = 100)
	public void vaultArtifactsBelongToTheirHideout(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		HideoutState state = HideoutState.get(level);
		state.resetForTest();
		BlockPos core = helper.absolutePos(new BlockPos(4, 2, 4));
		state.markCleared(core, HideoutFaction.FROST, level.getGameTime());
		var table = level.getServer().reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(
				net.minecraft.core.registries.Registries.LOOT_TABLE, com.projecthero.mod.ProjectHeroMod.id("chests/vault_tier3_artifacts")));
		int frost = 0;
		int other = 0;
		for (int i = 0; i < 300; i++) {
			var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
					.withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.atCenterOf(core).add(0, 0, 6))
					.create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
			for (net.minecraft.world.item.ItemStack s : table.getRandomItems(params, i * 7919L)) {
				if (s.is(com.projecthero.mod.hideout.item.HideoutItems.FROSTBRAND)) {
					frost++;
				} else {
					other++;
				}
			}
		}
		helper.assertTrue(other == 0, "only the Frost Giant Hall's artifact rolls there (got " + other + " others)");
		helper.assertTrue(frost > 30 && frost < 100, "Frostbrand rolls about 20% of the time (got " + frost + " in 300)");
		// far from any cleared hideout: nothing
		var far = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
				.withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.atCenterOf(core).add(200, 0, 0))
				.create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
		for (int i = 0; i < 50; i++) {
			helper.assertTrue(table.getRandomItems(far, i).isEmpty(), "no artifacts away from a cleared hideout");
		}
		state.resetForTest();
		helper.succeed();
	}

	/** Every mini-boss turns on the player who has hurt it most. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "hideout_threat", timeoutTicks = 100)
	public void miniBossesSwitchToTopThreat(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos at = helper.absolutePos(new BlockPos(4, 2, 4));
		for (EntityType<? extends Mob> type : HideoutEntityTypes.bosses()) {
			Mob boss = type.create(level);
			boss.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
			boss.setNoAi(false);
			level.addFreshEntity(boss);
			ServerPlayer a = mock(helper, Vec3.atCenterOf(at).add(3, 0, 0));
			ServerPlayer b = mock(helper, Vec3.atCenterOf(at).add(-3, 0, 0));
			boss.hurt(level.damageSources().playerAttack(a), 4f);
			((HideoutBoss) boss).hideoutLink().threat().applyNow();
			LivingEntity first = boss.getTarget();
			helper.assertTrue(first == a, type.getDescriptionId() + ": the first attacker takes its attention");
			boss.hurt(level.damageSources().playerAttack(b), 30f);
			((HideoutBoss) boss).hideoutLink().threat().noteSwitched();
			((HideoutBoss) boss).hideoutLink().threat().ageForTest(40);
			((HideoutBoss) boss).hideoutLink().threat().applyNow();
			helper.assertTrue(boss.getTarget() == b, type.getDescriptionId() + ": switches to the player who hurt it most");
			boss.discard();
			a.discard();
			b.discard();
		}
		helper.succeed();
	}
}
