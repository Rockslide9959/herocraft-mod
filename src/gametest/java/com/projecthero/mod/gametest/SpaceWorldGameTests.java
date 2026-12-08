package com.projecthero.mod.gametest;

import java.util.concurrent.atomic.AtomicInteger;

import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.block.CryoGeyserBlock;
import com.projecthero.mod.space.block.CryoGeyserBlockEntity;
import com.projecthero.mod.space.block.SpaceMarkerBlock;
import com.projecthero.mod.space.weather.MarsDustStorm;
import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 space travel, phase 2: the planets' terrain features (pure {@link PlanetTerrain}), the Cryo Geyser, the Mars dust storm
 * ramp, and the marker contract phase 3 builds on (the structures are in {@link SpaceStructureGameTests}). GameTestServer has no
 * datapack dimensions, so the terrain is tested as the plain Java it is and the structures through their templates.
 */
public class SpaceWorldGameTests implements FabricGameTest {
	private static final long SEED = 20261130L;

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceMoonHasRillesCratersBouldersAndBothBiomes(GameTestHelper helper) {
		PlanetTerrain moon = new PlanetTerrain(PlanetTerrain.Planet.MOON, SEED), again = new PlanetTerrain(PlanetTerrain.Planet.MOON, SEED);
		int rilles = 0, maria = 0, highlands = 0, walls = 0, min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
		for (int x = -6000; x <= 6000; x += 23) {
			for (int z = -6000; z <= 6000; z += 29) {
				PlanetTerrain.Column c = moon.column(x, z);
				helper.assertTrue(c.top() == again.surfaceHeight(x, z) && c.variant == again.variant(x, z), "Moon: same seed, same ground and biome");
				rilles += c.rille > 0.9 ? 1 : 0;
				walls += c.wall > 0.5 ? 1 : 0;
				if (c.variant == PlanetTerrain.Variant.MOON_MARIA) {
					maria++;
				} else {
					highlands++;
				}
				min = Math.min(min, c.top());
				max = Math.max(max, c.top());
			}
		}
		helper.assertTrue(rilles > 20, "rilles wind through the Moon: " + rilles);
		helper.assertTrue(walls > 50, "craters have rock walls: " + walls);
		helper.assertTrue(maria > 100 && highlands > 100, "both maria and highlands: " + maria + " / " + highlands);
		helper.assertTrue(max - min >= 40 && min > -40 && max < 200, "big craters and peaks, still in the world: " + min + ".." + max);
		int[] boulders = { 0 };
		moon.boulders(0, 511, 0, 511, b -> {
			boulders[0]++;
			helper.assertTrue(b.rx() > 0.5 && b.rx() < 6 && b.block() != null, "boulder size");
		});
		int[] twice = { 0 };
		again.boulders(0, 511, 0, 511, b -> twice[0]++);
		helper.assertTrue(boulders[0] > 20 && boulders[0] == twice[0], "boulder fields, deterministic: " + boulders[0]);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceMarsHasCanyonsPolarCapsAndCrystalCaves(GameTestHelper helper) {
		PlanetTerrain mars = new PlanetTerrain(PlanetTerrain.Planet.MARS, SEED);
		double deepest = 0;
		int canyon = 0;
		for (int x = -4000; x <= 4000; x += 13) {
			for (int z = -800; z <= 800; z += 17) {
				double d = mars.canyonDepth(x, z);
				deepest = Math.max(deepest, d);
				canyon += mars.variant(x, z) == PlanetTerrain.Variant.MARS_CANYON ? 1 : 0;
			}
		}
		helper.assertTrue(deepest >= 40, "a Valles-style rift ~46 deep: " + deepest);
		helper.assertTrue(canyon > 30, "canyon biome where the rifts are: " + canyon);
		// the poles
		for (int z : new int[] { 1400, -1400 }) {
			PlanetTerrain.Column c = mars.column(100, z);
			helper.assertTrue(c.variant == PlanetTerrain.Variant.MARS_POLAR && c.polar > 0.9, "polar cap at |Z| 1400");
			helper.assertTrue(mars.blockAt(100, c.top(), z, c, c.top(), -64).is(Blocks.SNOW_BLOCK), "snow on the cap");
			helper.assertTrue(mars.blockAt(100, c.top() - 3, z, c, c.top(), -64).is(Blocks.PACKED_ICE), "ice under the snow");
		}
		helper.assertTrue(mars.polar(0, 0) == 0, "no ice at the equator");
		// caves: air below Y 52, crystal ore on their walls, clusters on their floors
		int air = 0, crystal = 0, clusters = 0;
		BlockState[] col = new BlockState[384];
		for (int x = 0; x < 400; x += 7) {
			for (int z = 0; z < 400; z += 7) {
				PlanetTerrain.Column c = mars.column(x, z);
				if (c.olympus > 0) {
					continue; // v0.18.2: its lava tubes run higher
				}
				java.util.Arrays.fill(col, null);
				mars.fillColumn(x, z, c, -64, c.top(), col);
				for (int y = -64; y <= c.top(); y++) {
					BlockState s = col[y + 64];
					if (s == null) {
						continue;
					}
					if (s.isAir()) {
						air++;
						helper.assertTrue(y < PlanetTerrain.CAVE_TOP, "caves stay below Y 52: " + y);
					} else if (s.is(SpaceBlocks.ARES_CRYSTAL_ORE)) {
						crystal++;
					} else if (s.is(SpaceBlocks.ARES_CRYSTAL_CLUSTER)) {
						clusters++;
					}
				}
			}
		}
		helper.assertTrue(air > 500 && crystal > 30 && clusters > 3, "crystal caves: air " + air + ", ore " + crystal + ", clusters " + clusters);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceIcyMoonHasSpiresAndGeyserFields(GameTestHelper helper) {
		PlanetTerrain icy = new PlanetTerrain(PlanetTerrain.Planet.ICY_MOON, SEED);
		double tallest = 0;
		int fields = 0;
		for (int x = -3000; x <= 3000; x += 3) {
			for (int z = -300; z <= 300; z += 31) {
				PlanetTerrain.Column c = icy.column(x, z);
				tallest = Math.max(tallest, c.spire);
				fields += c.variant == PlanetTerrain.Variant.ICY_GEYSER_FIELDS ? 1 : 0;
			}
		}
		helper.assertTrue(tallest >= 14 && tallest <= 45, "ice spires 14-44 tall: " + tallest);
		helper.assertTrue(fields > 100, "geyser fields: " + fields);
		int vents = 0;
		for (long i = -100; i <= 100; i++) {
			for (long j = -20; j <= 20; j++) {
				int[] v = icy.ventIn(i, j);
				if (v == null) {
					continue;
				}
				vents++;
				PlanetTerrain.Column c = icy.column(v[0], v[1]);
				helper.assertTrue(c.vent && c.mound > 2.5, "a vent sits on top of its mound");
				helper.assertTrue(icy.geyserField(v[0], v[1]) > 0, "vents only in the geyser fields");
			}
		}
		helper.assertTrue(vents > 20, "geysers: " + vents);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceCryoGeyserCyclesAndLaunches(GameTestHelper helper) {
		BlockPos a = new BlockPos(10, 70, -4), b = new BlockPos(-300, 66, 1200);
		for (BlockPos p : new BlockPos[] { a, b }) {
			int period = CryoGeyserBlock.period(p);
			helper.assertTrue(period >= 160 && period < 320, "an 8-16 s cycle: " + period);
			int erupting = 0;
			for (long t = 0; t < period; t++) {
				erupting += CryoGeyserBlock.erupting(t, p) ? 1 : 0;
				helper.assertTrue(!(CryoGeyserBlock.erupting(t, p) && CryoGeyserBlock.warning(t, p)), "warning and eruption don't overlap");
			}
			helper.assertTrue(erupting == CryoGeyserBlock.ERUPT_TICKS, "erupts for 2.5 s per cycle: " + erupting);
			helper.assertTrue(CryoGeyserBlock.phase(1000, p) == CryoGeyserBlock.phase(1000 + period, p), "the cycle repeats");
		}
		BlockPos vent = new BlockPos(3, 1, 3);
		helper.setBlock(vent, SpaceBlocks.CRYO_GEYSER);
		helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(vent)) instanceof CryoGeyserBlockEntity, "the vent has its ticker");
		Pig pig = helper.spawn(EntityType.PIG, vent.above());
		CryoGeyserBlockEntity.launch(pig);
		helper.assertTrue(Math.abs(pig.getDeltaMovement().y - CryoGeyserBlock.LAUNCH_SPEED) < 1e-6, "launched upward");
		helper.assertTrue(CryoGeyserBlockEntity.plume(helper.absolutePos(vent)).contains(pig.position().add(0, 0.1, 0)), "standing on it is in the plume");
		pig.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceDustStormRampsInSteps(GameTestHelper helper) {
		float step = 1f / MarsDustStorm.RAMP_TICKS;
		float s = 0;
		int ticks = 0;
		while (s < 1f && ticks < 10_000) {
			float n = MarsDustStorm.step(s, 1f);
			helper.assertTrue(Math.abs((n - s) - Math.min(step, 1f - s)) < 1e-6, "builds one step per tick");
			s = n;
			ticks++;
		}
		helper.assertTrue(Math.abs(ticks - MarsDustStorm.RAMP_TICKS) <= 1, "a storm builds over 30 s: " + ticks);
		helper.assertTrue(MarsDustStorm.step(0.5f, 0f) < 0.5f && MarsDustStorm.step(0f, 0f) == 0f, "and clears the same way");
		helper.assertTrue(MarsDustStorm.intensity(helper.getLevel()) == 0f, "no dust off Mars");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void spaceMarkerCallsItsListenerOnceWhenAPlayerComesNear(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos rel = new BlockPos(4, 1, 4);
		helper.setBlock(rel, SpaceBlocks.ARES_COLOSSUS_MARKER);
		BlockPos abs = helper.absolutePos(rel);
		AtomicInteger calls = new AtomicInteger();
		SpaceMarkerBlock.Listener l = (lv, pos, player) -> {
			if (pos.equals(abs)) {
				calls.incrementAndGet();
				SpaceMarkerBlock.wake(lv, pos);
			}
		};
		SpaceMarkerBlock.onPlayerNear(SpaceMarkerBlock.Kind.ARES_COLOSSUS, l);
		ServerPlayer p = survivalPlayer(helper, new BlockPos(2, 1, 2));
		helper.runAfterDelay(60, () -> {
			SpaceMarkerBlock.removeListener(SpaceMarkerBlock.Kind.ARES_COLOSSUS, l);
			level.getServer().getPlayerList().remove(p);
			// phase 3 registers its own Ares listener (it raises the Colossus and wakes the marker), and listeners stop once the marker
			// is woken: so exactly one of them handled it, once
			var raised = level.getEntitiesOfClass(com.projecthero.mod.space.ares.AresColossusEntity.class, new net.minecraft.world.phys.AABB(abs).inflate(4));
			helper.assertTrue(calls.get() + raised.size() == 1, "the marker was handled exactly once: test " + calls.get() + ", Colossus " + raised.size());
			raised.forEach(net.minecraft.world.entity.Entity::discard);
			helper.assertTrue(level.getBlockState(abs).getValue(SpaceMarkerBlock.AWAKE), "and the marker is awake");
			helper.assertTrue(level.getBlockState(abs).getCollisionShape(level, abs).isEmpty(), "the marker has no collision");
			helper.succeed();
		});
	}

	/** A survival player (vanilla's mock player always answers isCreative() true, and the marker ignores creative players). */
	private static ServerPlayer survivalPlayer(GameTestHelper helper, BlockPos rel) {
		ServerLevel level = helper.getLevel();
		net.minecraft.server.network.CommonListenerCookie cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
				new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "space-tester"), false);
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
		Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(rel));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.getAbilities().invulnerable = true;
		return p;
	}
}
