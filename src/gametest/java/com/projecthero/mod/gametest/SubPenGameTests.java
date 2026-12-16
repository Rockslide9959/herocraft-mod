package com.projecthero.mod.gametest;

import java.util.Comparator;
import java.util.List;

import com.projecthero.mod.loot.HeroVault;
import com.projecthero.mod.subpen.SubPenEntityTypes;
import com.projecthero.mod.subpen.SubPenGuards;
import com.projecthero.mod.subpen.SubPenMod;
import com.projecthero.mod.subpen.SubPenState;
import com.projecthero.mod.subpen.block.DepthChargeBlockEntity;
import com.projecthero.mod.subpen.block.PumpBlock;
import com.projecthero.mod.subpen.block.PumpLine;
import com.projecthero.mod.subpen.block.SubPenBlocks;
import com.projecthero.mod.subpen.block.SubPenPumps;
import com.projecthero.mod.subpen.block.TorpedoTubeBlockEntity;
import com.projecthero.mod.subpen.block.ValveBlock;
import com.projecthero.mod.subpen.entity.DrownedSailor;
import com.projecthero.mod.subpen.entity.SubCommanderBoss;
import com.projecthero.mod.subpen.item.SonarCompassItem;
import com.projecthero.mod.subpen.worldgen.SubPenBuilder;
import com.projecthero.mod.subpen.worldgen.SubPenPiece;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Sunken Submarine Pen (underwater Tier 3): it builds (rooms, water and air where they belong, pumps, valves,
 * intakes, bulkhead, traps, strongbox, crew, Commander Varga bound to his bunker); the pumps refuse until their valves
 * are open, drain their section one layer per stroke, and the pen pump opens the bulkhead; Varga's death clears it and
 * opens a Tier 3 Hero Vault; Varga uses the shared threat table and his moves land; the torpedo tube and the
 * depth-charge rack fire; the Sonar Compass pings; the sailors hunt by day; the tags list the pen.
 *
 * <p>The dungeon is built 60 blocks above its test (its own batch) and everything it placed or spawned is cleared after.
 */
public class SubPenGameTests implements FabricGameTest {
	/**
	 * A survival player (vanilla's mock player always answers {@code isCreative()} true, and the traps and Varga ignore
	 * creative players). Takes damage. Removed again with {@link #leave}.
	 */
	private static ServerPlayer mock(GameTestHelper helper, Vec3 at) {
		ServerLevel level = helper.getLevel();
		net.minecraft.server.network.CommonListenerCookie cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
				new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "sub-pen-tester"), false);
		ServerPlayer p = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation()) {
			@Override
			public boolean isSpectator() {
				return false;
			}

			@Override
			public boolean isCreative() {
				return false;
			}
		};
		net.minecraft.network.Connection connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
		new io.netty.channel.embedded.EmbeddedChannel(connection);
		level.getServer().getPlayerList().placeNewPlayer(connection, p, cookie);
		p.setGameMode(GameType.SURVIVAL);
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		try { // a fresh player is spawn-protected
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	private static void leave(GameTestHelper helper, ServerPlayer... players) {
		for (ServerPlayer p : players) {
			helper.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	private static AABB area(SubPenPiece piece) {
		BoundingBox b = piece.getBoundingBox();
		return new AABB(b.minX(), b.minY() - 10, b.minZ(), b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1);
	}

	private static void clear(ServerLevel level, SubPenPiece piece) {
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

	private static int count(ServerLevel level, AABB box, java.util.function.Predicate<BlockState> what) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
			if (what.test(level.getBlockState(p))) {
				n++;
			}
		}
		return n;
	}

	/** Keeps the chunks under a test pen loaded and entity-ticking; only {@link #forceChunks} uses it. */
	private static final TicketType<ChunkPos> PEN_TICKET = TicketType.create("projecthero_test_sub_pen", Comparator.comparingLong(ChunkPos::toLong));

	/**
	 * Keeps every chunk under the pen loaded and entity-ticking for the test: the bunker end lies ~70 blocks from the
	 * test, and a mob in an unloaded chunk is invisible to entity lookups (Varga would "not exist"). A ticket of our own
	 * type (never setChunkForced: letting forced chunks go can unload the neighbouring tests' areas and hang shutdown).
	 */
	private static void forceChunks(ServerLevel level, SubPenPiece piece, boolean on) {
		BoundingBox b = piece.getBoundingBox();
		for (int cx = b.minX() >> 4; cx <= b.maxX() >> 4; cx++) {
			for (int cz = b.minZ() >> 4; cz <= b.maxZ() >> 4; cz++) {
				ChunkPos c = new ChunkPos(cx, cz);
				if (on) {
					level.getChunkSource().addRegionTicket(PEN_TICKET, c, 2, c);
				} else {
					level.getChunkSource().removeRegionTicket(PEN_TICKET, c, 2, c);
				}
			}
		}
		if (on) {
			for (int cx = b.minX() >> 4; cx <= b.maxX() >> 4; cx++) {
				for (int cz = b.minZ() >> 4; cz <= b.maxZ() >> 4; cz++) {
					level.getChunk(cx, cz);
				}
			}
		}
	}

	/** A local box of the piece as a world AABB (inclusive corners). */
	private static AABB local(SubPenPiece piece, int x0, int y0, int z0, int x1, int y1, int z1) {
		BlockPos a = piece.world(new BlockPos(x0, y0, z0));
		BlockPos b = piece.world(new BlockPos(x1, y1, z1));
		return new AABB(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
				Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
	}

	/** Up to six local positions in a local box that still hold water (failure messages). */
	private static String wetLocals(ServerLevel level, SubPenPiece piece, int x0, int y0, int z0, int x1, int y1, int z1) {
		StringBuilder sb = new StringBuilder();
		int n = 0;
		for (int x = x0; x <= x1; x++) {
			for (int y = y0; y <= y1; y++) {
				for (int z = z0; z <= z1; z++) {
					if (SubPenPumps.isWater(level.getBlockState(piece.world(new BlockPos(x, y, z))))) {
						if (n++ < 6) {
							sb.append("(").append(x).append(",").append(y).append(",").append(z).append(") ");
						}
					}
				}
			}
		}
		return sb.append("total ").append(n).toString();
	}

	/** Runs pump strokes by hand until it stops; returns the water removed per stroke (asserting every stroke removed some). */
	private static int runPump(GameTestHelper helper, ServerLevel level, BlockPos pump, int maxStrokes) {
		int strokes = 0;
		while (level.getBlockState(pump).getValue(PumpBlock.PHASE) == 1 && strokes < maxStrokes) {
			int n = SubPenPumps.step(level, pump, level.getBlockState(pump));
			if (level.getBlockState(pump).getValue(PumpBlock.PHASE) == 1) {
				helper.assertTrue(n > 0, "every stroke of a running pump drains a layer (stroke " + strokes + ")");
			}
			strokes++;
		}
		return strokes;
	}

	/** The whole dungeon: layout, water / air, puzzle, boss, clearing. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "sub_pen_build", timeoutTicks = 600)
	public void subPenBuildsDrainsAndClears(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
		SubPenState.get(level).resetForTest();
		BlockPos origin = helper.absolutePos(new BlockPos(4, 60, 4));
		SubPenPiece piece = new SubPenPiece(origin, Rotation.COUNTERCLOCKWISE_90);
		forceChunks(level, piece, true);
		// the tickets take hold over a few ticks (chunk entity data loads off-thread): build once every chunk under the pen
		// is entity-ticking, so the crew and Varga are live the moment they spawn
		awaitTicking(helper, level, piece, 0);
	}

	private static boolean allTicking(ServerLevel level, SubPenPiece piece) {
		BoundingBox b = piece.getBoundingBox();
		for (int cx = b.minX() >> 4; cx <= b.maxX() >> 4; cx++) {
			for (int cz = b.minZ() >> 4; cz <= b.maxZ() >> 4; cz++) {
				if (!level.isPositionEntityTicking(new BlockPos((cx << 4) + 8, b.minY(), (cz << 4) + 8))) {
					return false;
				}
			}
		}
		return true;
	}

	private static void awaitTicking(GameTestHelper helper, ServerLevel level, SubPenPiece piece, int waited) {
		if (!allTicking(level, piece) && waited < 200) {
			helper.runAfterDelay(1, () -> awaitTicking(helper, level, piece, waited + 1));
			return;
		}
		clear(level, piece);
		piece.buildAll(level);
		helper.runAfterDelay(2, () -> checkPen(helper, level, piece));
	}

	private static void checkPen(GameTestHelper helper, ServerLevel level, SubPenPiece piece) {
		try {
			AABB box = area(piece);
			// puzzle pieces
			BlockPos penPump = piece.world(SubPenBuilder.PUMP_PEN);
			BlockPos barracksPump = piece.world(SubPenBuilder.PUMP_BARRACKS);
			helper.assertTrue(level.getBlockState(penPump).is(SubPenBlocks.PUMP) && level.getBlockState(penPump).getValue(PumpLine.PROPERTY) == PumpLine.PEN,
					"the pen pump at " + penPump);
			helper.assertTrue(level.getBlockState(barracksPump).is(SubPenBlocks.PUMP)
					&& level.getBlockState(barracksPump).getValue(PumpLine.PROPERTY) == PumpLine.BARRACKS, "the barracks pump at " + barracksPump);
			for (BlockPos v : List.of(SubPenBuilder.VALVE_BAY, SubPenBuilder.VALVE_BARRACKS, SubPenBuilder.VALVE_SUB)) {
				BlockState s = level.getBlockState(piece.world(v));
				helper.assertTrue(s.is(SubPenBlocks.VALVE) && !s.getValue(ValveBlock.OPEN), "a shut valve at local " + v);
			}
			helper.assertTrue(count(level, box, s -> s.is(SubPenBlocks.INTAKE)) == 2, "two intakes");
			helper.assertTrue(count(level, box, s -> s.is(SubPenBlocks.BULKHEAD)) == 9, "a 3x3 bulkhead");
			helper.assertTrue(level.getBlockState(piece.world(SubPenBuilder.SEAL)).is(SubPenBlocks.SEAL), "the Commander's Strongbox");
			helper.assertTrue(count(level, box, s -> s.is(SubPenBlocks.TUBE)) == SubPenBuilder.TUBES.size(), "three torpedo tubes");
			helper.assertTrue(count(level, box, s -> s.is(SubPenBlocks.CHARGE)) == SubPenBuilder.CHARGES.size(), "three depth-charge racks");
			// water where it belongs, air where you breathe
			helper.assertTrue(level.getBlockState(piece.world(new BlockPos(16, 0, 7))).is(Blocks.WATER), "the moon pool is open water");
			helper.assertTrue(level.getBlockState(piece.world(new BlockPos(16, 1, 7))).isAir(), "the dive room above it is air");
			helper.assertTrue(level.getBlockState(piece.world(new BlockPos(16, -2, 0))).is(Blocks.WATER), "the tunnel is flooded");
			helper.assertTrue(level.getBlockState(piece.world(new BlockPos(10, 1, 21))).isAir(), "the torpedo bay is dry");
			helper.assertTrue(level.getBlockState(piece.world(new BlockPos(10, -4, 20))).is(Blocks.WATER), "the barracks are flooded");
			helper.assertTrue(level.getBlockState(piece.world(new BlockPos(9, -5, 32))).isAir(), "the secret armoury is dry");
			helper.assertTrue(level.getBlockState(piece.world(new BlockPos(-20, -3, 25))).is(Blocks.WATER), "the pen is flooded");
			helper.assertTrue(level.getBlockState(piece.world(new BlockPos(-20, 5, 25))).isAir(), "with air over the waterline");
			helper.assertTrue(level.getBlockState(piece.world(new BlockPos(-13, -4, 52))).isAir(), "the command bunker is full of air");
			// crew and boss
			List<Mob> guards = level.getEntitiesOfClass(Mob.class, box, m -> SubPenGuards.isGuard(m) && !(m instanceof SubCommanderBoss));
			helper.assertTrue(guards.size() >= 20, "at least 20 crew (got " + guards.size() + ")");
			helper.assertTrue(guards.stream().allMatch(Mob::isPersistenceRequired), "the crew never despawn");
			helper.assertTrue(guards.stream().anyMatch(m -> m.getType() == SubPenEntityTypes.DROWNED_SAILOR)
					&& guards.stream().anyMatch(m -> m.getType() == SubPenEntityTypes.SALVAGE_MERC)
					&& guards.stream().anyMatch(m -> m.getType() == SubPenEntityTypes.SALVAGE_GUNNER), "sailors, mercenaries and gunners");
			List<SubCommanderBoss> bosses = level.getEntitiesOfClass(SubCommanderBoss.class, box, SubCommanderBoss::isAlive);
			helper.assertTrue(bosses.size() == 1, "exactly one Commander Varga (got " + bosses.size() + ")");
			SubCommanderBoss boss = bosses.get(0);
			helper.assertTrue(piece.home().equals(boss.home()), "Varga is bound to his bunker");

			// the barracks pump: refuses until the bay valve is open, then drains the barracks
			int[] bn = SubPenPumps.valveCount(level, barracksPump, PumpLine.BARRACKS);
			helper.assertTrue(bn[0] == 0 && bn[1] == 1, "the barracks pump counts one shut valve (got " + bn[0] + "/" + bn[1] + ")");
			SubPenPumps.tryStart(level, barracksPump, level.getBlockState(barracksPump));
			helper.assertTrue(level.getBlockState(barracksPump).getValue(PumpBlock.PHASE) == 0, "no pressure, no pumping");
			BlockPos bayValve = piece.world(SubPenBuilder.VALVE_BAY);
			ValveBlock.open(level, bayValve, level.getBlockState(bayValve));
			SubPenPumps.tryStart(level, barracksPump, level.getBlockState(barracksPump));
			helper.assertTrue(level.getBlockState(barracksPump).getValue(PumpBlock.PHASE) == 1, "the barracks pump starts");
			AABB barracks = local(piece, 3, -7, 15, 17, -2, 28);
			int before = count(level, barracks, SubPenPumps::isWater);
			runPump(helper, level, barracksPump, 30);
			helper.assertTrue(level.getBlockState(barracksPump).getValue(PumpBlock.PHASE) == 2, "the barracks pump finishes");
			helper.assertTrue(before > 200 && count(level, barracks, SubPenPumps::isWater) == 0, "the barracks are drained (" + before + " water before)");
			helper.assertTrue(count(level, local(piece, -22, -5, 3, -6, 0, 40), SubPenPumps::isWater) > 1000, "the pen is untouched by the barracks pump");
			helper.assertTrue(count(level, box, s -> s.is(SubPenBlocks.BULKHEAD)) == 9, "the barracks pump opens no bulkhead");

			// the pen pump needs every valve
			int[] pn = SubPenPumps.valveCount(level, penPump, PumpLine.PEN);
			helper.assertTrue(pn[0] == 1 && pn[1] == 3, "the pen pump counts 1 of 3 valves (got " + pn[0] + "/" + pn[1] + ")");
			SubPenPumps.tryStart(level, penPump, level.getBlockState(penPump));
			helper.assertTrue(level.getBlockState(penPump).getValue(PumpBlock.PHASE) == 0, "the pen pump refuses with two valves shut");
			for (BlockPos v : List.of(SubPenBuilder.VALVE_BARRACKS, SubPenBuilder.VALVE_SUB)) {
				BlockPos w = piece.world(v);
				ValveBlock.open(level, w, level.getBlockState(w));
			}
			SubPenPumps.tryStart(level, penPump, level.getBlockState(penPump));
			helper.assertTrue(level.getBlockState(penPump).getValue(PumpBlock.PHASE) == 1, "the pen pump starts with all three open");
			AABB pen = local(piece, -22, -5, 3, -1, 9, 40);
			runPump(helper, level, penPump, 40);
			helper.assertTrue(level.getBlockState(penPump).getValue(PumpBlock.PHASE) == 2, "the pen pump finishes");
			helper.assertTrue(count(level, pen, SubPenPumps::isWater) == 0, "the pen (and the wreck) are drained; still wet (local): " + wetLocals(level, piece, -22, -5, 3, -1, 9, 40));
			helper.assertTrue(count(level, box, s -> s.is(SubPenBlocks.BULKHEAD)) == 0, "the bulkhead has opened");
			helper.assertTrue(level.getBlockState(piece.world(new BlockPos(16, -2, 0))).is(Blocks.WATER), "the entry tunnel is still flooded");

			// Varga's death clears the pen and opens the strongbox into a Tier 3 Hero Vault
			boss.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
			helper.assertTrue(!boss.isAlive(), "Varga dies");
			helper.assertTrue(SubPenState.get(level).cleared(boss.home()), "the pen is cleared for good");
			helper.assertTrue(HeroVault.tierAt(level, piece.world(SubPenBuilder.SEAL)) == 3, "the strongbox is now a Tier 3 Hero Vault");
			helper.succeed();
		} finally {
			clear(level, piece);
			forceChunks(level, piece, false);
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void vargaUsesTheThreatTableAndHisMovesLand(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
		SubCommanderBoss boss = helper.spawn(SubPenEntityTypes.SUB_COMMANDER, new BlockPos(2, 1, 2));
		boss.setHome(boss.blockPosition());
		helper.assertTrue(!boss.usesHurtByTarget(),
				"no hurt-by targeting: the threat table picks");
		Vec3 near = helper.absoluteVec(new Vec3(5.5, 1, 2.5));
		ServerPlayer a = mock(helper, near);
		ServerPlayer b = mock(helper, helper.absoluteVec(new Vec3(2.5, 1, 6.5)));
		boss.threat().add(a, 5f);
		boss.threat().add(b, 30f);
		helper.assertTrue(boss.threat().strongest() == b, "the bigger hitter tops the threat table");
		// the sonar pulse stuns whoever is near with a clear line
		int stunned = boss.pulse(level);
		helper.assertTrue(stunned >= 2 && a.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && a.hasEffect(MobEffects.CONFUSION), "the Sonar Pulse stuns both");
		// a depth charge on the floor bursts after its fuse
		float hpA = a.getHealth();
		boss.armCharge(level, a.position());
		helper.assertTrue(boss.armedCharges() == 1, "a charge is armed");
		helper.runAfterDelay(SubCommanderBoss.CHARGE_FUSE + 3, () -> {
			helper.assertTrue(boss.armedCharges() == 0, "the charge burst");
			helper.assertTrue(a.getHealth() < hpA, "and hurt the player on it");
			// the harpoon flies, hits and reels
			int hits = boss.harpoonHits();
			boss.fireHarpoon(level, boss.getEyePosition(), b.position().add(0, 0.9, 0));
			helper.succeedWhen(() -> {
				helper.assertTrue(boss.harpoonHits() > hits, "the harpoon hit");
				leave(helper, a, b);
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void vargaCallsHisCrewAndGoesToBattleStations(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
		SubCommanderBoss boss = helper.spawn(SubPenEntityTypes.SUB_COMMANDER, new BlockPos(3, 1, 3));
		boss.setHome(boss.blockPosition());
		boss.setHealth(boss.getMaxHealth() * 0.6f);
		boss.invulnerableTime = 0;
		boss.hurt(level.damageSources().generic(), 1f);
		helper.assertTrue(boss.crewCalls() == 1, "All Hands at two thirds");
		boss.setHealth(boss.getMaxHealth() * 0.45f);
		boss.invulnerableTime = 0;
		boss.hurt(level.damageSources().generic(), 1f);
		helper.assertTrue(boss.phase2(), "Battle Stations at half");
		boss.setHealth(boss.getMaxHealth() * 0.3f);
		boss.invulnerableTime = 0;
		boss.hurt(level.damageSources().generic(), 1f);
		helper.assertTrue(boss.crewCalls() == 2, "All Hands again at one third");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void torpedoTubeFiresDownItsLane(GameTestHelper helper) {
		helper.getLevel().getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
		BlockPos tube = new BlockPos(1, 1, 3);
		helper.setBlock(tube, SubPenBlocks.TUBE.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
		ServerPlayer p = mock(helper, helper.absoluteVec(new Vec3(5.5, 1, 3.5)));
		TorpedoTubeBlockEntity be = (TorpedoTubeBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(tube));
		helper.assertTrue(be != null, "the tube has its brain");
		float hp = p.getHealth();
		helper.succeedWhen(() -> {
			helper.assertTrue(be.fired() >= 1, "it fired");
			helper.assertTrue(p.getHealth() < hp, "and the torpedo hit");
			leave(helper, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void depthChargeRackDropsOnWhoeverPassesUnder(GameTestHelper helper) {
		helper.getLevel().getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
		BlockPos rack = new BlockPos(3, 5, 3);
		helper.setBlock(rack, SubPenBlocks.CHARGE);
		ServerPlayer p = mock(helper, helper.absoluteVec(new Vec3(3.5, 1, 3.5)));
		DepthChargeBlockEntity be = (DepthChargeBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(rack));
		float hp = p.getHealth();
		helper.succeedWhen(() -> {
			helper.assertTrue(be.bursts() >= 1, "a charge burst");
			helper.assertTrue(p.getHealth() < hp, "on the player under it");
			leave(helper, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sonarCompassLightsUpHostiles(GameTestHelper helper) {
		Zombie z = helper.spawn(EntityType.ZOMBIE, new BlockPos(5, 1, 5));
		ServerPlayer p = mock(helper, helper.absoluteVec(new Vec3(1.5, 1, 1.5)));
		int n = SonarCompassItem.ping(helper.getLevel(), p);
		helper.assertTrue(n >= 1 && z.hasEffect(MobEffects.GLOWING), "the zombie glows");
		helper.assertTrue(SubPenMod.SONAR_COMPASS instanceof SonarCompassItem, "the item is registered");
		leave(helper, p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void crewHuntsByDayAndBreathesUnderwater(GameTestHelper helper) {
		DrownedSailor s = helper.spawn(SubPenEntityTypes.DROWNED_SAILOR, new BlockPos(2, 1, 2));
		ServerPlayer p = mock(helper, helper.absoluteVec(new Vec3(5.5, 1, 5.5)));
		helper.assertTrue(s.okTarget(p), "a drowned sailor hunts a dry player in daylight");
		helper.assertTrue(!s.isBaby(), "never a baby");
		helper.assertTrue(SubPenEntityTypes.SALVAGE_MERC.is(EntityTypeTags.CAN_BREATHE_UNDER_WATER)
				&& SubPenEntityTypes.SALVAGE_GUNNER.is(EntityTypeTags.CAN_BREATHE_UNDER_WATER)
				&& SubPenEntityTypes.SUB_COMMANDER.is(EntityTypeTags.CAN_BREATHE_UNDER_WATER), "the mercenaries and Varga wear rebreathers");
		leave(helper, p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void subPenIsARareUnderwaterDungeon(GameTestHelper helper) {
		var registry = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
		var holder = registry.getHolderOrThrow(net.minecraft.resources.ResourceKey.create(Registries.STRUCTURE,
				ResourceLocation.fromNamespaceAndPath("projecthero", "sunken_sub_pen")));
		TagKey<Structure> tier3 = TagKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath("projecthero", "locator/tier3"));
		TagKey<Structure> under = TagKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath("projecthero", "underwater_dungeons"));
		helper.assertTrue(holder.is(tier3), "the Rare Locator finds it");
		helper.assertTrue(holder.is(under), "it is an underwater dungeon (better loot)");
		helper.succeed();
	}
}
