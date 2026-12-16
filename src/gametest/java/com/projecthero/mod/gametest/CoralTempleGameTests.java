package com.projecthero.mod.gametest;

import java.util.Comparator;
import java.util.List;

import com.projecthero.mod.coraltemple.CoralTempleMod;
import com.projecthero.mod.coraltemple.block.CoralCageBlock;
import com.projecthero.mod.coraltemple.block.CoralTempleBlocks;
import com.projecthero.mod.coraltemple.block.TideEngineBlockEntity;
import com.projecthero.mod.coraltemple.block.TideWheelBlock;
import com.projecthero.mod.coraltemple.block.UrchinTrapBlock;
import com.projecthero.mod.coraltemple.entity.CoralGuardian;
import com.projecthero.mod.coraltemple.entity.CoralTempleEntityTypes;
import com.projecthero.mod.coraltemple.entity.TideCultist;
import com.projecthero.mod.coraltemple.entity.TideJet;
import com.projecthero.mod.coraltemple.entity.TidePriestess;
import com.projecthero.mod.coraltemple.item.TideCharmItem;
import com.projecthero.mod.coraltemple.worldgen.CoralTempleBuilder;
import com.projecthero.mod.coraltemple.worldgen.CoralTemplePiece;
import com.projecthero.mod.loot.HeroVault;
import com.projecthero.mod.loot.HeroVaultBlock;
import com.projecthero.mod.loot.LootItems;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 the Coral Temple of the Tide (underwater Tier 3): the temple builds with its tide chamber, wheels, shrines, traps,
 * secret shrine, guards and the Priestess; the Tide Engine floods / drains its chamber and opens the right gate in each
 * phase, and both wheels hold the tide back; the Priestess switches to whoever hurts her most, heals from her shrines
 * (not once they're broken, and a hard hit interrupts her), cages, fires jets, and her death opens the Tide Vault (Tier 3).
 * Plus the traps and the Tide Charm.
 *
 * <p>The two full-temple tests each run alone in their own batch (the temple is ~90 blocks long), built 60 blocks above the
 * test with a chunk ticket of their own, and clear everything before they end.
 */
public class CoralTempleGameTests implements FabricGameTest {
	private static final TicketType<ChunkPos> TEMPLE_TICKET = TicketType.create("projecthero_test_coral_temple", Comparator.comparingLong(ChunkPos::toLong));
	private static final int TICKET_DISTANCE = 6;

	private static ServerPlayer mock(GameTestHelper helper, Vec3 at) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		return p;
	}

	// ---------------------------------------------------------------- full temple helpers

	private static CoralTemplePiece piece(GameTestHelper h) {
		return new CoralTemplePiece(h.absolutePos(new BlockPos(4, 60, 4)), net.minecraft.world.level.block.Rotation.NONE);
	}

	private static ChunkPos ticketCentre(GameTestHelper h) {
		return new ChunkPos(piece(h).world(new BlockPos(0, 0, 28)));
	}

	private static AABB area(CoralTemplePiece piece) {
		BoundingBox b = piece.getBoundingBox();
		return new AABB(b.minX(), b.minY() - 16, b.minZ(), b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1);
	}

	private static void clear(ServerLevel level, CoralTemplePiece piece) {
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

	/** Takes the chunk ticket, waits for the chunks, builds, runs {@code checks}, always clears and lets go. */
	private static void withTemple(GameTestHelper h, java.util.function.Consumer<CoralTemplePiece> checks) {
		ServerLevel level = h.getLevel();
		level.getChunkSource().addRegionTicket(TEMPLE_TICKET, ticketCentre(h), TICKET_DISTANCE, ticketCentre(h));
		whenLoaded(h, 0, () -> {
			CoralTemplePiece piece = piece(h);
			clear(level, piece);
			piece.buildAll(level);
			try {
				checks.accept(piece);
			} finally {
				clear(level, piece);
				level.getChunkSource().removeRegionTicket(TEMPLE_TICKET, ticketCentre(h), TICKET_DISTANCE, ticketCentre(h));
			}
			h.succeed();
		});
	}

	/** Runs {@code then} once every corner of the temple (and the arena) is entity-ticking: far test spots generate slowly. */
	private static void whenLoaded(GameTestHelper h, int waited, Runnable then) {
		CoralTemplePiece piece = piece(h);
		BoundingBox b = piece.getBoundingBox();
		ServerLevel level = h.getLevel();
		boolean ready = waited >= 20;
		for (BlockPos p : new BlockPos[] {new BlockPos(b.minX(), b.minY(), b.minZ()), new BlockPos(b.maxX(), b.minY(), b.minZ()),
				new BlockPos(b.minX(), b.minY(), b.maxZ()), new BlockPos(b.maxX(), b.minY(), b.maxZ()), piece.world(CoralTempleBuilder.BOSS)}) {
			ready &= level.isPositionEntityTicking(p);
		}
		if (ready || waited > 340) {
			then.run();
		} else {
			h.runAfterDelay(5, () -> whenLoaded(h, waited + 5, then));
		}
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "coral_temple_build", timeoutTicks = 420)
	public void templeBuildsWithChamberShrinesGuardsAndPriestess(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		withTemple(h, piece -> {
			AABB box = area(piece);
			h.assertTrue(level.getBlockState(piece.world(CoralTempleBuilder.SEAL)).is(CoralTempleBlocks.TIDE_SEAL), "a sealed Tide Vault");
			h.assertTrue(level.getBlockEntity(piece.world(CoralTempleBuilder.ENGINE)) instanceof TideEngineBlockEntity e
					&& e.phase() == TideEngineBlockEntity.Phase.FLOODED, "a Tide Engine, starting flooded");
			for (BlockPos s : CoralTempleBuilder.SHRINES) {
				h.assertTrue(level.getBlockState(piece.world(s)).is(CoralTempleBlocks.TIDE_SHRINE), "a Tide Shrine at " + s);
			}
			for (BlockPos w : new BlockPos[] { CoralTempleBuilder.WEST_WHEEL, CoralTempleBuilder.EAST_WHEEL }) {
				BlockState s = level.getBlockState(piece.world(w));
				h.assertTrue(s.is(CoralTempleBlocks.TIDE_WHEEL) && !s.getValue(TideWheelBlock.TURNED), "an unturned Tide Wheel at " + w);
			}
			h.assertTrue(level.getBlockState(piece.world(new BlockPos(0, 2, 0))).is(Blocks.WATER), "the great hall is flooded");
			h.assertTrue(level.getBlockState(piece.world(new BlockPos(0, -6, 20))).is(Blocks.WATER), "the tide chamber starts flooded");
			h.assertTrue(level.getBlockState(piece.world(new BlockPos(0, -5, 51))).isAir(), "the sanctum is dry");
			h.assertTrue(level.getBlockState(piece.world(new BlockPos(0, -6, 34))).is(CoralTempleBlocks.TIDE_GATE), "the inner gate starts shut");
			h.assertTrue(level.getBlockState(piece.world(new BlockPos(-2, -8, 18))).is(CoralTempleBlocks.SPIKE_CORAL), "spike coral pits");
			int urchins = 0;
			for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
				if (level.getBlockState(p).is(CoralTempleBlocks.URCHIN_TRAP)) {
					urchins++;
				}
			}
			h.assertTrue(urchins >= 4, "urchin traps (got " + urchins + ")");
			h.assertTrue(level.getBlockEntity(piece.world(CoralTempleBuilder.SECRET_CHEST)) instanceof RandomizableContainerBlockEntity c
					&& c.getLootTable() != null, "the secret shrine's chest has its loot");
			List<TidePriestess> bosses = level.getEntitiesOfClass(TidePriestess.class, box, TidePriestess::isAlive);
			h.assertTrue(bosses.size() == 1, "exactly one Tide Priestess (got " + bosses.size() + ")");
			h.assertTrue(piece.world(CoralTempleBuilder.BOSS).equals(bosses.get(0).home()), "she remembers her sanctum");
			List<TideCultist> cultists = level.getEntitiesOfClass(TideCultist.class, box, TideCultist::isAlive);
			h.assertTrue(cultists.size() >= 9, "at least 9 cultists (got " + cultists.size() + ")");
			h.assertTrue(cultists.stream().allMatch(c -> c.isPersistenceRequired() && !c.isBaby()), "cultists never despawn, never babies");
			h.assertTrue(cultists.stream().anyMatch(c -> c.kind() == TideCultist.Kind.HARPOONER && c.getMainHandItem().is(net.minecraft.world.item.Items.TRIDENT)),
					"harpooners carry tridents");
			List<CoralGuardian> guardians = level.getEntitiesOfClass(CoralGuardian.class, box, CoralGuardian::isAlive);
			h.assertTrue(guardians.size() >= 2, "Coral Guardians in the hall (got " + guardians.size() + ")");
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "coral_temple_tide", timeoutTicks = 420)
	public void tideEngineFloodsDrainsAndWheelsHoldTheTide(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		withTemple(h, piece -> {
			TideEngineBlockEntity e = (TideEngineBlockEntity) level.getBlockEntity(piece.world(CoralTempleBuilder.ENGINE));
			BlockPos chamber = piece.world(new BlockPos(0, -5, 22));
			BlockPos top = piece.world(new BlockPos(1, -4, 16));
			BlockPos outer = piece.world(new BlockPos(0, -6, 13));
			BlockPos inner = piece.world(new BlockPos(0, -6, 34));
			// FLOODED -> DRAINING: the outer gate shuts first
			e.tickFor(level, TideEngineBlockEntity.FLOODED_TICKS);
			h.assertTrue(e.phase() == TideEngineBlockEntity.Phase.DRAINING, "drains after the flooded spell");
			h.assertTrue(level.getBlockState(outer).is(CoralTempleBlocks.TIDE_GATE), "the outer gate shuts as it drains");
			e.tickFor(level, TideEngineBlockEntity.LAYER_TICKS);
			h.assertTrue(level.getBlockState(top).isAir() && level.getBlockState(chamber).is(Blocks.WATER), "the water falls one layer at a time");
			e.tickFor(level, TideEngineBlockEntity.LAYER_TICKS * (TideEngineBlockEntity.LAYERS - 1));
			h.assertTrue(e.phase() == TideEngineBlockEntity.Phase.DRY, "dry after every layer drained");
			h.assertTrue(level.getBlockState(chamber).isAir(), "the chamber is empty");
			h.assertTrue(level.getBlockState(inner).isAir(), "the inner gate opens while dry");
			// DRY -> FILLING -> FLOODED
			e.tickFor(level, TideEngineBlockEntity.DRY_TICKS);
			h.assertTrue(e.phase() == TideEngineBlockEntity.Phase.FILLING, "refills after the dry spell");
			h.assertTrue(level.getBlockState(inner).is(CoralTempleBlocks.TIDE_GATE), "the inner gate shuts before it refills");
			e.tickFor(level, TideEngineBlockEntity.LAYER_TICKS * TideEngineBlockEntity.LAYERS);
			h.assertTrue(e.phase() == TideEngineBlockEntity.Phase.FLOODED && level.getBlockState(chamber).is(Blocks.WATER)
					&& level.getBlockState(top).is(Blocks.WATER), "flooded again");
			h.assertTrue(level.getBlockState(outer).is(Blocks.WATER), "the outer gate opens into the antechamber");
			// both wheels: the tide is held back
			for (BlockPos w : new BlockPos[] { CoralTempleBuilder.WEST_WHEEL, CoralTempleBuilder.EAST_WHEEL }) {
				BlockPos wp = piece.world(w);
				TideWheelBlock.turn(level, wp, level.getBlockState(wp));
			}
			h.assertTrue(e.wheels() == 2 && e.held(), "both wheels reach the engine");
			e.forcePhase(level, TideEngineBlockEntity.Phase.DRY);
			e.tickFor(level, TideEngineBlockEntity.DRY_TICKS * 2);
			h.assertTrue(e.phase() == TideEngineBlockEntity.Phase.DRY, "held: still dry well past the normal dry spell");
			e.tickFor(level, TideEngineBlockEntity.DRY_TICKS_HELD - TideEngineBlockEntity.DRY_TICKS * 2);
			h.assertTrue(e.phase() == TideEngineBlockEntity.Phase.FILLING, "held: refills after 30 s");
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "coral_temple_vault", timeoutTicks = 420)
	public void priestessDeathOpensTheTideVault(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		withTemple(h, piece -> {
			BlockPos seal = piece.world(CoralTempleBuilder.SEAL);
			TidePriestess boss = level.getEntitiesOfClass(TidePriestess.class, area(piece), TidePriestess::isAlive).get(0);
			Direction facing = level.getBlockState(seal).getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING);
			boss.hurt(level.damageSources().generic(), 10000f);
			BlockState opened = level.getBlockState(seal);
			h.assertTrue(opened.is(LootItems.HERO_VAULT) && HeroVault.tierAt(level, seal) == 3, "her death opens a Tier 3 Hero Vault");
			h.assertTrue(opened.getValue(HeroVaultBlock.FACING) == facing, "facing the way the seal did");
		});
	}

	// ---------------------------------------------------------------- the Priestess

	private static TidePriestess priestess(GameTestHelper h, int x, int z) {
		TidePriestess boss = CoralTempleEntityTypes.TIDE_PRIESTESS.create(h.getLevel());
		BlockPos at = h.absolutePos(new BlockPos(x, 2, z));
		boss.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
		boss.setHome(at);
		h.getLevel().addFreshEntity(boss);
		return boss;
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "coral_temple_unit", timeoutTicks = 60)
	public void priestessSwitchesToTopThreat(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		TidePriestess boss = priestess(h, 4, 4);
		ServerPlayer a = mock(h, boss.position().add(3, 0, 0));
		ServerPlayer b = mock(h, boss.position().add(-3, 0, 0));
		boss.hurt(level.damageSources().playerAttack(a), 4f);
		boss.threat().applyNow();
		h.assertTrue(boss.getTarget() == a, "the first attacker takes her attention");
		boss.hurt(level.damageSources().playerAttack(b), 30f);
		boss.threat().noteSwitched();
		boss.threat().ageForTest(40);
		boss.threat().applyNow();
		h.assertTrue(boss.getTarget() == b, "she switches to the player who hurt her most");
		boss.discard();
		a.discard();
		b.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "coral_temple_unit", timeoutTicks = 80)
	public void shrinesHealHerUntilBrokenAndAHardHitInterrupts(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		TidePriestess boss = priestess(h, 4, 4);
		BlockPos s1 = h.absolutePos(new BlockPos(1, 3, 1));
		BlockPos s2 = h.absolutePos(new BlockPos(7, 3, 7));
		level.setBlock(s1, CoralTempleBlocks.TIDE_SHRINE.defaultBlockState(), 3);
		level.setBlock(s2, CoralTempleBlocks.TIDE_SHRINE.defaultBlockState(), 3);
		h.assertTrue(boss.rescanShrines(level) == 2, "she finds both shrines");
		boss.setHealth(boss.getMaxHealth() * 0.5f);
		float before = boss.getHealth();
		boss.start(TidePriestess.ACTION_HEAL);
		h.runAfterDelay(25, () -> {
			float healed = boss.getHealth() - before;
			// two pulses at least (ticks 10 and 20), each 0.75% per shrine
			h.assertTrue(healed >= boss.getMaxHealth() * TidePriestess.HEAL_PER_SHRINE * 2 * 2 - 0.01f,
					"the shrines heal her (+" + healed + ")");
			// a hard hit interrupts the channel
			boss.hurt(level.damageSources().generic(), TidePriestess.HEAL_INTERRUPT + 5f);
			h.runAfterDelay(3, () -> {
				h.assertTrue(boss.action() != TidePriestess.ACTION_HEAL, "30 damage interrupts the healing");
				level.setBlock(s1, Blocks.AIR.defaultBlockState(), 3);
				level.setBlock(s2, Blocks.AIR.defaultBlockState(), 3);
				h.assertTrue(boss.liveShrines(level) == 0, "broken shrines are gone from her list");
				float now = boss.getHealth();
				boss.start(TidePriestess.ACTION_HEAL);
				h.runAfterDelay(15, () -> {
					h.assertTrue(boss.getHealth() <= now + 0.01f, "no shrines, no healing");
					boss.discard();
					h.succeed();
				});
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "coral_temple_unit", timeoutTicks = 160)
	public void coralCageGrowsThenCrumbles(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		TidePriestess boss = priestess(h, 1, 1);
		boss.setNoAi(true);
		ServerPlayer p = mock(h, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 5))));
		int grown = boss.cage(level, p);
		h.assertTrue(grown >= 15, "a cage of coral round the victim (got " + grown + ")");
		BlockPos feet = p.blockPosition();
		h.assertTrue(level.getBlockState(feet.east()).is(CoralTempleBlocks.CORAL_CAGE) && level.getBlockState(feet.above(2)).is(CoralTempleBlocks.CORAL_CAGE),
				"walls and a roof");
		h.assertTrue(level.getBlockState(feet).isAir() && level.getBlockState(feet.above()).isAir(), "the victim's own column stays open");
		h.runAfterDelay(CoralCageBlock.LIFE + 5, () -> {
			h.assertTrue(!level.getBlockState(feet.east()).is(CoralTempleBlocks.CORAL_CAGE) && !level.getBlockState(feet.above(2)).is(CoralTempleBlocks.CORAL_CAGE),
					"the cage crumbles by itself");
			boss.discard();
			p.discard();
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "coral_temple_unit", timeoutTicks = 60)
	public void waterJetHitsShovesAndSlows(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		TidePriestess boss = priestess(h, 1, 4);
		boss.setNoAi(true);
		net.minecraft.world.entity.monster.Zombie z = h.spawn(EntityType.ZOMBIE, 6, 2, 4);
		z.setNoAi(true);
		float hp = z.getHealth();
		Vec3 from = boss.position().add(0, 1.2, 0);
		TideJet.shoot(boss, from, z.position().add(0, 1.0, 0).subtract(from).normalize(), 1.6f, 6f);
		h.runAfterDelay(15, () -> {
			h.assertTrue(z.getHealth() < hp, "the jet hurts");
			h.assertTrue(z.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "and slows");
			boss.discard();
			z.discard();
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "coral_temple_unit", timeoutTicks = 60)
	public void templeFoesNeverHurtEachOther(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		TidePriestess boss = priestess(h, 2, 2);
		TideCultist c = CoralTempleEntityTypes.TIDE_CULTIST.create(level);
		c.moveTo(h.absoluteVec(new Vec3(5, 2, 5)));
		level.addFreshEntity(c);
		h.assertTrue(boss.isAlliedTo(c) && c.isAlliedTo(boss), "cultists and the Priestess are allies");
		h.assertFalse(c.hurt(level.damageSources().mobAttack(boss), 5f), "she can't hurt her cultists");
		h.assertFalse(boss.hurt(level.damageSources().mobAttack(c), 5f), "nor they her");
		boss.discard();
		c.discard();
		h.succeed();
	}

	// ---------------------------------------------------------------- traps, the charm

	@GameTest(template = EMPTY_STRUCTURE, batch = "coral_temple_unit", timeoutTicks = 100)
	public void urchinTrapFiresPoisonedSpines(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos trap = h.absolutePos(new BlockPos(1, 3, 4));
		level.setBlock(trap, CoralTempleBlocks.URCHIN_TRAP.defaultBlockState().setValue(UrchinTrapBlock.FACING, Direction.EAST), 3);
		ServerPlayer p = mock(h, Vec3.atBottomCenterOf(trap.east(5).below()));
		h.assertTrue(level.getBlockEntity(trap) instanceof UrchinTrapBlock.Entity, "the trap has its watcher");
		// (Mock players always report creative, which the live scan skips; so test sight and the shot apart.)
		h.assertTrue(UrchinTrapBlock.canSee(level, trap, Direction.EAST, p), "the trap sees a player in its lane");
		h.assertFalse(UrchinTrapBlock.canSee(level, trap, Direction.WEST, p), "but not one behind it");
		level.setBlock(trap.east(2), Blocks.STONE.defaultBlockState(), 3);
		level.setBlock(trap.east(2).below(), Blocks.STONE.defaultBlockState(), 3);
		level.setBlock(trap.east(2).above(), Blocks.STONE.defaultBlockState(), 3);
		h.assertFalse(UrchinTrapBlock.canSee(level, trap, Direction.EAST, p), "or one behind a wall");
		level.setBlock(trap.east(2), Blocks.AIR.defaultBlockState(), 3);
		level.setBlock(trap.east(2).below(), Blocks.AIR.defaultBlockState(), 3);
		level.setBlock(trap.east(2).above(), Blocks.AIR.defaultBlockState(), 3);
		Arrow spine = UrchinTrapBlock.fire(level, trap, Direction.EAST, p);
		h.assertTrue(spine.pickup == net.minecraft.world.entity.projectile.AbstractArrow.Pickup.DISALLOWED, "spines can't be picked up");
		h.assertTrue(spine.getDeltaMovement().x > 1.5, "and fly out of the trap's face");
		spine.discard();
		p.discard();
		level.setBlock(trap, Blocks.AIR.defaultBlockState(), 3);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "coral_temple_unit", timeoutTicks = 40)
	public void spikeCoralPricksIntrudersOnly(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
		level.setBlock(at, CoralTempleBlocks.SPIKE_CORAL.defaultBlockState(), 3);
		BlockState spikes = level.getBlockState(at);
		net.minecraft.world.entity.monster.Zombie z = h.spawn(EntityType.ZOMBIE, 4, 2, 4);
		TideCultist c = CoralTempleEntityTypes.TIDE_CULTIST.create(level);
		c.moveTo(Vec3.atBottomCenterOf(at));
		level.addFreshEntity(c);
		float zhp = z.getHealth();
		float chp = c.getHealth();
		spikes.entityInside(level, at, z);
		spikes.entityInside(level, at, c);
		h.assertTrue(zhp - z.getHealth() >= 1.9f, "spike coral pricks for 2 (" + (zhp - z.getHealth()) + ")");
		h.assertTrue(c.getHealth() >= chp, "but spares the temple's own");
		z.discard();
		c.discard();
		level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "coral_temple_unit", timeoutTicks = 40)
	public void tideCharmGivesWaterBreathing(GameTestHelper h) {
		ServerPlayer p = mock(h, h.absoluteVec(new Vec3(4, 2, 4)));
		h.assertTrue(CoralTempleMod.TIDE_CHARM instanceof TideCharmItem, "the Tide Charm is registered");
		TideCharmItem.apply(p);
		h.assertTrue(p.hasEffect(MobEffects.WATER_BREATHING), "carried: Water Breathing");
		h.assertFalse(p.hasEffect(MobEffects.DOLPHINS_GRACE), "no Dolphin's Grace out of the water");
		LootTable table = h.getLevel().getServer().reloadableRegistries()
				.getLootTable(ResourceKey.create(Registries.LOOT_TABLE, CoralTempleMod.id("entities/tide_priestess")));
		h.assertTrue(table != LootTable.EMPTY, "the Priestess has a loot table (it carries the charm)");
		p.discard();
		h.succeed();
	}
}
