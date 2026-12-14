package com.projecthero.mod.gametest;

import java.util.Comparator;
import java.util.List;

import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.SpaceBodies;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.belt.BeltWorm;
import com.projecthero.mod.space.belt.VoidmawEntity;
import com.projecthero.mod.space.worldgen.SpaceRocks;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the richer asteroid belt (pure {@link SpaceRocks} functions -- GameTestServer has no datapack dimensions) and the Voidmaw, the belt's
 * worm (in the default level: it grabs and lets go, follows the threat table, drops its loot).
 */
public class AsteroidBeltGameTests implements FabricGameTest {
	private static final SpaceRocks ROCKS = new SpaceRocks(42L);

	/** Ore shares in the blocks well inside many asteroids of one kind. */
	private static double[] shares(SpaceRocks.Kind kind, Block... ores) {
		int total = 0;
		int[] n = new int[ores.length];
		for (int i = 0; i < 80; i++) {
			SpaceRocks.Asteroid a = new SpaceRocks.Asteroid(3700 + i * 40, 600, i * 13, 10, i * 7919L + 17, kind, false, false);
			for (int dx = -4; dx <= 4; dx++) {
				for (int dy = -4; dy <= 4; dy++) {
					for (int dz = -4; dz <= 4; dz++) {
						if (dx * dx + dy * dy + dz * dz > 15) {
							continue;
						}
						BlockState s = ROCKS.asteroidBlock(a, (int) a.x() + dx, (int) a.y() + dy, (int) a.z() + dz);
						if (s == null) {
							continue;
						}
						total++;
						for (int k = 0; k < ores.length; k++) {
							if (s.is(ores[k])) {
								n[k]++;
							}
						}
					}
				}
			}
		}
		double[] out = new double[ores.length];
		for (int k = 0; k < ores.length; k++) {
			out[k] = n[k] / (double) Math.max(1, total);
		}
		return out;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void asteroidOreRatesAreInRange(GameTestHelper h) {
		for (SpaceRocks.Kind kind : SpaceRocks.Kind.values()) {
			double[] s = shares(kind, SpaceBlocks.METEORIC_IRON_ORE, SpaceBlocks.STARDUST_ORE, Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.DEEPSLATE_EMERALD_ORE);
			h.assertTrue(s[0] > kind.meteoric * 0.6 && s[0] < kind.meteoric * 1.4, kind + " Meteoric Iron near " + kind.meteoric + ": " + s[0]);
			h.assertTrue(s[1] > kind.stardust * 0.6 && s[1] < kind.stardust * 1.4, kind + " Stardust near " + kind.stardust + ": " + s[1]);
			h.assertTrue(s[2] < 0.01 && s[3] < 0.01, kind + " diamonds and emeralds stay rare: " + s[2] + " / " + s[3]);
			if (kind == SpaceRocks.Kind.ROCKY || kind == SpaceRocks.Kind.METALLIC) {
				h.assertTrue(s[2] == 0 && s[3] == 0, kind + " asteroids have no diamonds or emeralds outside a core");
			}
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void asteroidCoresAndCaves(GameTestHelper h) {
		SpaceRocks.Asteroid core = new SpaceRocks.Asteroid(3700, 600, 0, 14, 99, SpaceRocks.Kind.CRYSTAL, true, false);
		int ore = 0, all = 0;
		double cr = core.coreRadius();
		h.assertTrue(cr > 3 && cr <= SpaceRocks.CORE_MAX_R, "a core of a few blocks: " + cr);
		for (int dx = -3; dx <= 3; dx++) {
			for (int dy = -3; dy <= 3; dy++) {
				for (int dz = -3; dz <= 3; dz++) {
					if (dx * dx + dy * dy + dz * dz >= (cr - 0.9) * (cr - 0.9)) {
						continue;
					}
					BlockState s = ROCKS.asteroidBlock(core, (int) core.x() + dx, (int) core.y() + dy, (int) core.z() + dz);
					all++;
					if (s != null && !s.is(Blocks.CALCITE) && !s.is(SpaceBlocks.ASTEROID_ROCK)) {
						ore++;
					}
				}
			}
		}
		h.assertTrue(ore > all * 0.5, "the core is mostly ore: " + ore + " / " + all);
		SpaceRocks.Asteroid hollow = new SpaceRocks.Asteroid(3700, 600, 0, 18, 1234, SpaceRocks.Kind.ROCKY, false, true);
		int air = 0, inside = 0;
		for (int dx = -4; dx <= 4; dx++) {
			for (int dy = -4; dy <= 4; dy++) {
				inside++;
				if (ROCKS.asteroidBlock(hollow, (int) hollow.x() + dx, (int) hollow.y() + dy, (int) hollow.z()) == null) {
					air++;
				}
			}
		}
		h.assertTrue(air > inside * 0.8, "a hollow asteroid has a cave in the middle: " + air + " / " + inside);
		SpaceRocks.Asteroid solid = new SpaceRocks.Asteroid(3700, 600, 0, 18, 1234, SpaceRocks.Kind.ROCKY, false, false);
		h.assertTrue(ROCKS.asteroidBlock(solid, (int) solid.x(), (int) solid.y(), (int) solid.z()) != null, "a solid one is solid");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void nothingGeneratesOutsideTheBelt(GameTestHelper h) {
		int[] none = { 0 };
		ROCKS.asteroidsNear(-40, 40, -40, 40, a -> none[0]++);
		ROCKS.asteroidsNear(4300, 4400, -50, 50, a -> none[0]++);
		ROCKS.asteroidsNear(3000, 3100, -50, 50, a -> none[0]++);
		h.assertTrue(none[0] == 0, "no asteroids far from the belt: " + none[0]);
		int[] seen = { 0, 0 };
		for (int x : new int[] { 3380, 3700, 3980 }) {
			ROCKS.asteroidsNear(x, x + 60, -60, 60, a -> {
				seen[0]++;
				double reach = a.r() * (1 + SpaceRocks.ROUGH);
				double hr = Math.sqrt(a.x() * a.x() + a.z() * a.z());
				if (SpaceRocks.edge(hr, a.y()) < reach) {
					seen[1]++;
				}
				if (a.r() >= 8 && seen[0] % 7 == 0) { // spot-check real blocks too
					for (int dx = -(int) reach; dx <= reach; dx += 2) {
						for (int dy = -(int) reach; dy <= reach; dy += 2) {
							int bx = (int) a.x() + dx, by = (int) a.y() + dy, bz = (int) a.z();
							if (ROCKS.asteroidBlock(a, bx, by, bz) != null && !SpaceBodies.inBelt(bx + 0.5, by + 0.5, bz + 0.5)) {
								seen[1]++;
							}
						}
					}
				}
			});
		}
		h.assertTrue(seen[0] > 10, "the belt has plenty of asteroids: " + seen[0]);
		h.assertTrue(seen[1] == 0, "no asteroid reaches past the belt's edge: " + seen[1]);
		h.succeed();
	}

	// ---------------------------------------------------------------- the Voidmaw

	private static VoidmawEntity worm(GameTestHelper h) {
		Vec3 at = h.absoluteVec(new Vec3(4, 4, 4));
		VoidmawEntity w = BeltWorm.summon(h.getLevel(), at, at.add(0, 0, 10));
		h.assertTrue(w != null, "the worm spawns");
		// v0.18.2: a world with no players stops ticking entities 300 ticks after the last one left, so run alone (a CI re-run, a filter)
		// the worm froze mid-hunt and never re-thought its target. Keep the level awake for the worm tests.
		h.onEachTick(() -> h.getLevel().resetEmptyTime());
		// v0.18.7: only the test's own chunks are force-loaded. With another test's mock player within DETECT the worm hunts toward
		// it, slides out of those chunks a few ticks in and stops ticking (CI: 25 worm ticks in 400), so it never re-reads its
		// threat table. Keep the chunks around it entity-ticking, as a player's own would be in play, with a ticket of our own type
		// (never setChunkForced: forced chunks are not counted, so letting ours go would unload the neighbouring tests' areas).
		h.getLevel().getChunkSource().addRegionTicket(WORM_TICKET, home(h), WORM_TICKET_DISTANCE, home(h));
		return w;
	}

	/** Keeps the chunks round a test worm loaded and entity-ticking; only {@link #worm} / {@link #release} use it. */
	private static final TicketType<ChunkPos> WORM_TICKET = TicketType.create("projecthero_test_voidmaw", Comparator.comparingLong(ChunkPos::toLong));
	/** Region-ticket distance: chunks within {@code WORM_TICKET_DISTANCE - 2} (4 chunks, 64 blocks) of the worm's spawn tick entities. */
	private static final int WORM_TICKET_DISTANCE = 6;

	private static ChunkPos home(GameTestHelper h) {
		return new ChunkPos(BlockPos.containing(h.absoluteVec(new Vec3(4, 4, 4))));
	}

	/** Lets go of the chunk ticket {@link #worm} took. */
	private static void release(GameTestHelper h) {
		h.getLevel().getChunkSource().removeRegionTicket(WORM_TICKET, home(h), WORM_TICKET_DISTANCE, home(h));
	}

	private static IronGolem golem(GameTestHelper h, int x, int z) {
		IronGolem g = h.spawn(EntityType.IRON_GOLEM, x, 2, z);
		g.setNoAi(true);
		return g;
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void voidmawGrabsAndLetsGoWhenHitHard(GameTestHelper h) {
		VoidmawEntity w = worm(h);
		IronGolem g = golem(h, 2, 2);
		h.assertTrue(w.grab(g), "it grabs");
		h.assertTrue(w.captive() == g && w.captiveId() == g.getId() && w.act() == VoidmawEntity.Act.COIL, "it holds the golem");
		h.runAfterDelay(4, () -> {
			h.assertTrue(w.captive() == g, "still held after a moment");
			w.hurt(h.getLevel().damageSources().mobAttack(g), VoidmawEntity.BREAK_FREE_DAMAGE + 5);
		});
		h.runAfterDelay(8, () -> {
			h.assertTrue(w.captive() == null && w.captiveId() == -1, "hit hard, it lets go");
			h.assertTrue(w.act() == VoidmawEntity.Act.STUNNED, "and is stunned");
			w.discard();
			release(h);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160)
	public void voidmawSqueezesThenReleases(GameTestHelper h) {
		VoidmawEntity w = worm(h);
		IronGolem g = golem(h, 2, 2);
		w.grab(g);
		h.runAfterDelay(VoidmawEntity.COIL_TICKS + 10, () -> {
			h.assertTrue(w.captive() == null, "it lets go after the squeeze");
			h.assertTrue(g.getHealth() < g.getMaxHealth() - VoidmawEntity.GRAB_DAMAGE, "the squeeze hurt: " + g.getHealth());
			w.discard();
			release(h);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void voidmawSwitchesToWhoeverHurtsItMost(GameTestHelper h) {
		VoidmawEntity w = worm(h);
		IronGolem a = golem(h, 1, 1), b = golem(h, 6, 6);
		w.hurt(h.getLevel().damageSources().mobAttack(a), 6);
		h.runAfterDelay(12, () -> w.hurt(h.getLevel().damageSources().mobAttack(b), 40));
		h.runAfterDelay(14, () -> h.assertTrue(w.threat().strongest() == b,
				"the threat table ranks the bigger hitter first: a=" + w.threat().threatOf(a) + " b=" + w.threat().threatOf(b)));
		h.succeedWhen(() -> {
			h.assertTrue(w.getTarget() == b, "it turns on whoever hurt it most: target " + w.getTarget() + " (threat " + w.threat().threatOf(w.getTarget())
					+ "), b " + w.threat().threatOf(b) + ", act " + w.act() + ", worm ticks " + w.tickCount);
			w.discard();
			release(h);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160)
	public void voidmawDropsItsLootAndDies(GameTestHelper h) {
		VoidmawEntity w = worm(h);
		List<ItemStack> loot = BeltWorm.loot(h.getLevel(), w.position(), w);
		h.assertTrue(count(loot, BeltWorm.PLATE) >= 2, "Rulk Plates: " + loot);
		h.assertTrue(count(loot, SpaceItems.RAW_METEORIC_IRON) >= 8 && count(loot, SpaceItems.STARDUST) >= 6, "a pile of belt ores: " + loot);
		BeltWorm.clearSessionState();
		h.assertTrue(BeltWorm.canSpawnNear(w.position(), 0, h.getLevel().getGameTime()), "nothing stops a worm before");
		h.assertTrue(!BeltWorm.canSpawnNear(w.position(), 1, h.getLevel().getGameTime()), "never two worms in one area");
		w.hurt(h.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
		h.assertTrue(w.act() == VoidmawEntity.Act.DEATH, "killed, it starts to break up");
		h.assertTrue(!BeltWorm.canSpawnNear(w.position(), 0, h.getLevel().getGameTime()), "no new worm here for a while after a kill");
		h.succeedWhen(() -> {
			h.assertTrue(w.isRemoved(), "it shatters and is gone");
			h.assertTrue(w.parts().isEmpty(), "with all its hit-boxes");
			BeltWorm.clearSessionState();
			release(h);
		});
	}

	private static int count(List<ItemStack> loot, Item item) {
		return loot.stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
	}
}
