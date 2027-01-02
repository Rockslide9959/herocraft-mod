package com.projecthero.mod.gametest;

import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import com.projecthero.mod.abyssalrig.RigClearing;
import com.projecthero.mod.abyssalrig.RigMobs;
import com.projecthero.mod.abyssalrig.RigPressure;
import com.projecthero.mod.abyssalrig.block.BallastValveBlock;
import com.projecthero.mod.abyssalrig.block.ImplosionCoreBlockEntity;
import com.projecthero.mod.abyssalrig.block.PressureDoorBlock;
import com.projecthero.mod.abyssalrig.block.PressureGaugeBlock;
import com.projecthero.mod.abyssalrig.block.RigBlocks;
import com.projecthero.mod.abyssalrig.block.ShockEmitterBlock;
import com.projecthero.mod.abyssalrig.entity.DoctorBenthosBoss;
import com.projecthero.mod.abyssalrig.entity.RigDiver;
import com.projecthero.mod.abyssalrig.entity.RigMutant;
import com.projecthero.mod.abyssalrig.worldgen.RigBuilder;
import com.projecthero.mod.abyssalrig.worldgen.RigPiece;
import com.projecthero.mod.loot.HeroVault;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.7 Tier 4 underwater dungeon, the <b>Abyssal Research Rig</b>: it builds whole (pressure lines, traps, sealed
 * vaults, the secret lab's Tier 3 vault, the crew, Doctor Benthos, a dry interior and a flooded lower lab); both pressure
 * doors stay shut until every valve on the line matches its gauge; the glass tube implodes (bulkheads shut, the tube
 * floods) and drains; a live Shock Emitter jolts a swimmer but not the rig's own; Benthos records attackers on the
 * shared threat table and turns to the biggest one; his death unseals two Tier 4 Hero Vaults.
 *
 * <p>The rig is built 60 blocks above each test in its own slot and batch, driven synchronously, and cleared after.
 */
public class AbyssalRigGameTests implements FabricGameTest {
	private static final int DEPTH = 22;

	/** A survival player (vanilla's mock always answers isCreative() true; the threat table skips creative and invulnerable players). */
	private static ServerPlayer survivor(GameTestHelper helper, BlockPos at) {
		ServerLevel level = helper.getLevel();
		net.minecraft.server.network.CommonListenerCookie cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
				new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "rig-tester"), false);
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
		p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
		p.setOnGround(true);
		p.getAbilities().invulnerable = false; // the threat table ignores invulnerable players
		return p;
	}

	private static void leave(GameTestHelper helper, ServerPlayer p) {
		helper.getLevel().getServer().getPlayerList().remove(p);
	}

	/** Keeps the chunks under a test rig loaded and entity-ticking; only {@link #tickets} uses it. */
	private static final TicketType<ChunkPos> RIG_TICKET = TicketType.create("projecthero_test_abyssal_rig", Comparator.comparingLong(ChunkPos::toLong));

	/**
	 * Holds every chunk under the rig loaded and entity-ticking for the test: the rig stands 40-100 blocks from the test,
	 * and a mob spawned into a chunk whose entity data has not loaded yet is invisible to entity lookups (on a busy CI
	 * shard Benthos "was not there"). A ticket of our own type (never setChunkForced: letting forced chunks go can unload
	 * the neighbouring tests' areas and hang shutdown).
	 */
	private static void tickets(ServerLevel level, RigPiece piece, boolean on) {
		BoundingBox b = piece.getBoundingBox();
		for (int cx = b.minX() >> 4; cx <= b.maxX() >> 4; cx++) {
			for (int cz = b.minZ() >> 4; cz <= b.maxZ() >> 4; cz++) {
				ChunkPos c = new ChunkPos(cx, cz);
				if (on) {
					level.getChunkSource().addRegionTicket(RIG_TICKET, c, 2, c);
				} else {
					level.getChunkSource().removeRegionTicket(RIG_TICKET, c, 2, c);
				}
			}
		}
	}

	private static boolean allTicking(ServerLevel level, RigPiece piece) {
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

	/** The land gets this many ticks to come up. */
	private static final int LAND_TICKS = 11000;

	/**
	 * Each test builds in its own slot (160 blocks apart) so its chunks and entity sections are fresh. The rig is built
	 * once every chunk under it is entity-ticking, then {@code body} runs; the rig is cleared and the tickets let go after.
	 */
	private static void withRig(GameTestHelper helper, int slot, Consumer<RigPiece> body) {
		ServerLevel level = helper.getLevel();
		BlockPos origin = helper.absolutePos(new BlockPos(40 + slot * 160, 60, 60));
		RigPiece piece = new RigPiece(origin, Rotation.NONE, DEPTH);
		tickets(level, piece, true);
		awaitTicking(helper, level, piece, 0, body);
	}

	private static void awaitTicking(GameTestHelper helper, ServerLevel level, RigPiece piece, int waited, Consumer<RigPiece> body) {
		// (the test server never sleeps between ticks: 300 of them could be over before the land was made, and the rig was built on nothing)
		if (!allTicking(level, piece) && waited < LAND_TICKS) {
			helper.runAfterDelay(1, () -> awaitTicking(helper, level, piece, waited + 1, body));
			return;
		}
		try {
			helper.assertTrue(allTicking(level, piece), "the land under the rig never came up");
			level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
			clear(level, piece);
			piece.buildAll(level);
			body.accept(piece);
		} finally {
			clear(level, piece);
			tickets(level, piece, false);
		}
		helper.succeed();
	}

	private static AABB area(RigPiece piece) {
		BoundingBox b = piece.getBoundingBox();
		return new AABB(b.minX(), b.minY(), b.minZ(), b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1);
	}

	private static void clear(ServerLevel level, RigPiece piece) {
		AABB box = area(piece);
		for (Entity e : level.getEntitiesOfClass(Entity.class, box.inflate(8), e -> !(e instanceof Player))) {
			e.discard();
		}
		BlockPos.betweenClosedStream(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX - 1, box.maxY - 1, box.maxZ - 1))
				.forEach(p -> {
					if (!level.getBlockState(p).isAir()) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
					}
				});
	}

	private static int count(ServerLevel level, RigPiece piece, Predicate<BlockState> what) {
		AABB box = area(piece);
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX - 1, box.maxY - 1, box.maxZ - 1))) {
			if (what.test(level.getBlockState(p))) {
				n++;
			}
		}
		return n;
	}

	private static DoctorBenthosBoss boss(ServerLevel level, RigPiece piece) {
		List<DoctorBenthosBoss> list = level.getEntitiesOfClass(DoctorBenthosBoss.class, area(piece));
		return list.isEmpty() ? null : list.get(0);
	}

	// ================================================================ the whole rig

	@GameTest(template = EMPTY_STRUCTURE, batch = "abyssal_rig_build", timeoutTicks = 12000)
	public void rigBuildsWhole(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		withRig(helper, 0, piece -> {
			AABB box = area(piece);
			helper.assertTrue(count(level, piece, s -> s.is(RigBlocks.VALVE) && s.getValue(BallastValveBlock.CHANNEL) == 0) == RigBuilder.VALVES_A.length, "line A's valves");
			helper.assertTrue(count(level, piece, s -> s.is(RigBlocks.VALVE) && s.getValue(BallastValveBlock.CHANNEL) == 1) == RigBuilder.VALVES_B.length, "line B's valves");
			helper.assertTrue(count(level, piece, s -> s.is(RigBlocks.GAUGE)) == 2, "one gauge per line");
			for (int ch = 0; ch < RigPressure.CHANNELS; ch++) {
				final int c = ch;
				helper.assertTrue(count(level, piece, s -> s.is(RigBlocks.DOOR) && s.getValue(PressureDoorBlock.CHANNEL) == c) >= 6, "pressure door " + ch);
				int g = piece.gaugeLevel(ch);
				helper.assertTrue(g >= 1 && g <= RigPressure.MAX_LEVEL, "gauge " + ch + " asks for 1..3");
			}
			helper.assertTrue(level.getBlockState(piece.world(RigBuilder.GAUGE_A)).getValue(PressureGaugeBlock.LEVEL) == piece.gaugeLevel(0), "gauge A shows the line's level");
			helper.assertTrue(count(level, piece, s -> s.is(RigBlocks.SHOCK_EMITTER)) == RigBuilder.SHOCK_EMITTERS.length, "every shock emitter");
			helper.assertTrue(count(level, piece, s -> s.is(RigBlocks.IMPLOSION_CORE)) == 1, "the glass tube's strain sensor");
			helper.assertTrue(count(level, piece, s -> s.is(RigBlocks.VAULT_SEAL)) == 2, "two sealed Specimen Vaults");
			helper.assertTrue(count(level, piece, s -> s.is(RigBlocks.SECRET_HATCH)) >= 1, "the loose panel to the secret lab");
			helper.assertTrue(HeroVault.tierAt(level, piece.world(RigBuilder.SECRET_VAULT)) == 3, "a Tier 3 vault in the secret lab");
			helper.assertTrue(count(level, piece, s -> s.is(Blocks.WATER)) >= 1500, "the sea round it and the flooded lab");
			BlockPos home = piece.bossHome();
			helper.assertTrue(level.getBlockState(home).isAir() && level.getBlockState(home.above(2)).isAir(), "the reactor room is dry");
			helper.assertTrue(level.getBlockState(piece.world(RigBuilder.MOON_POOL.above(2))).isAir(), "the airlock deck is dry over the moon pool");
			int divers = level.getEntitiesOfClass(RigDiver.class, box, RigMobs::isRigMob).size();
			int mutants = level.getEntitiesOfClass(RigMutant.class, box, RigMobs::isRigMob).size();
			helper.assertTrue(divers >= 10, "a mercenary dive crew (" + divers + ")");
			helper.assertTrue(mutants >= 9, "the specimens (" + mutants + ")");
			DoctorBenthosBoss boss = boss(level, piece);
			helper.assertTrue(boss != null, "Doctor Benthos waits in the reactor");
			helper.assertTrue(boss.home().equals(home) && boss.pods().size() == RigBuilder.PODS.length, "Benthos knows his home and pods");
			helper.assertTrue(level.getEntitiesOfClass(DoctorBenthosBoss.class, box).size() == 1, "only one Benthos");
		});
	}

	// ================================================================ the pressure doors

	@GameTest(template = EMPTY_STRUCTURE, batch = "abyssal_rig_doors", timeoutTicks = 12000)
	public void rigPressureDoorsNeedEveryValve(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		withRig(helper, 1, piece -> {
			BlockPos[][] valves = { RigBuilder.VALVES_A, RigBuilder.VALVES_B };
			BlockPos[] gauges = { RigBuilder.GAUGE_A, RigBuilder.GAUGE_B };
			BlockPos[] doors = { RigBuilder.DOOR_A, RigBuilder.DOOR_B };
			for (int ch = 0; ch < RigPressure.CHANNELS; ch++) {
				int g = piece.gaugeLevel(ch);
				BlockPos gauge = piece.world(gauges[ch]);
				BlockPos door = piece.world(doors[ch]);
				// all but the last valve right: still shut
				for (int i = 0; i < valves[ch].length; i++) {
					BlockPos v = piece.world(valves[ch][i]);
					int lvl = i == valves[ch].length - 1 ? (g % RigPressure.MAX_LEVEL) + 1 : g;
					level.setBlock(v, level.getBlockState(v).setValue(BallastValveBlock.LEVEL, lvl), 2);
				}
				helper.assertTrue(RigPressure.status(level, gauge, ch).matching() == valves[ch].length - 1, "line " + ch + ": one valve off");
				helper.assertTrue(RigPressure.check(level, gauge, ch) == 0 && level.getBlockState(door).is(RigBlocks.DOOR), "door " + ch + " stays sealed");
				BlockPos last = piece.world(valves[ch][valves[ch].length - 1]);
				level.setBlock(last, level.getBlockState(last).setValue(BallastValveBlock.LEVEL, g), 2);
				helper.assertTrue(RigPressure.check(level, gauge, ch) >= 6, "door " + ch + " opens when the line is equalised");
				helper.assertTrue(level.getBlockState(door).isAir(), "door " + ch + " is open");
			}
		});
	}

	// ================================================================ the traps

	@GameTest(template = EMPTY_STRUCTURE, batch = "abyssal_rig_traps", timeoutTicks = 12000)
	public void rigTubeImplodesAndEmittersShock(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		withRig(helper, 2, piece -> {
			ImplosionCoreBlockEntity core = (ImplosionCoreBlockEntity) level.getBlockEntity(piece.world(RigBuilder.STRAIN_SENSOR));
			helper.assertTrue(core != null && core.phase() == ImplosionCoreBlockEntity.Phase.values()[0], "the tube starts idle");
			List<BlockPos> inside = core.interior();
			helper.assertTrue(inside.size() >= 30, "the tube's interior is known");
			core.start(level);
			helper.assertTrue(core.phase() != ImplosionCoreBlockEntity.Phase.values()[0], "a player inside starts the strain");
			core.implode(level);
			for (BlockPos b : core.bulkheads()) {
				helper.assertTrue(level.getBlockState(b).is(RigBlocks.BULKHEAD), "a bulkhead slams shut at " + b);
			}
			long wet = inside.stream().filter(p -> level.getBlockState(p).is(Blocks.WATER)).count();
			helper.assertTrue(wet == inside.size(), "the tube floods (" + wet + "/" + inside.size() + ")");
			core.drain(level);
			long dry = inside.stream().filter(p -> level.getBlockState(p).isAir()).count();
			helper.assertTrue(dry == inside.size(), "the pumps drain the tube");
			for (BlockPos b : core.bulkheads()) {
				helper.assertTrue(!level.getBlockState(b).is(RigBlocks.BULKHEAD), "the bulkhead opens again at " + b);
			}

			// a swimmer by a live emitter is jolted; the rig's own specimens are insulated
			BlockPos emitter = piece.world(RigBuilder.SHOCK_EMITTERS[0]);
			helper.assertTrue(level.getBlockState(emitter.above()).is(Blocks.WATER), "the emitter sits in the flooded lab's water");
			for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(emitter).inflate(ShockEmitterBlock.RADIUS + 1))) {
				if (!RigMobs.isRigMob(e)) {
					e.discard();
				}
			}
			Pig pig = EntityType.PIG.create(level);
			pig.moveTo(emitter.getX() + 0.5, emitter.getY() + 1, emitter.getZ() + 0.5, 0f, 0f);
			level.addFreshEntity(pig);
			pig.baseTick(); // refresh its in-water flag
			int hit = ShockEmitterBlock.electrify(level, emitter);
			helper.assertTrue(hit == 1, "the pig, and only the pig, is shocked (" + hit + ")");
			helper.assertTrue(pig.getHealth() < pig.getMaxHealth(), "the shock hurts");
			pig.discard();
		});
	}

	// ================================================================ Doctor Benthos and the vaults

	@GameTest(template = EMPTY_STRUCTURE, batch = "abyssal_rig_boss", timeoutTicks = 12000)
	public void rigBossThreatAndVaults(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		withRig(helper, 3, piece -> {
			ServerPlayer a = null, b = null;
			try {
				DoctorBenthosBoss boss = boss(level, piece);
				helper.assertTrue(boss != null, "Benthos is there");
				helper.assertTrue(boss.getMaxHealth() >= 1000 && boss.threat() != null, "a Tier 4 boss on the shared threat table");
				BlockPos home = piece.bossHome();
				a = survivor(helper, home.offset(-4, 0, -4));
				b = survivor(helper, home.offset(4, 0, -4));
				boss.hurt(level.damageSources().playerAttack(a), 8f);
				boss.invulnerableTime = 0;
				helper.assertTrue(boss.threat().threatOf(a) > 0, "the threat table records the first attacker");
				boss.hurt(level.damageSources().playerAttack(b), 40f);
				boss.invulnerableTime = 0;
				helper.assertTrue(boss.threat().threatOf(b) > boss.threat().threatOf(a), "the bigger hitter has more threat");
				helper.assertTrue(boss.threat().strongest() == b, "Benthos turns to the bigger threat");

				// sealed while he lives
				for (BlockPos v : piece.vaults()) {
					helper.assertTrue(level.getBlockState(v).is(RigBlocks.VAULT_SEAL), "sealed while Benthos lives at " + v);
				}
				boss.discard();
				RigClearing.bossDefeated(level, home);
				for (BlockPos v : piece.vaults()) {
					helper.assertTrue(HeroVault.tierAt(level, v) == 4, "a Tier 4 Hero Vault at " + v);
				}
				helper.assertTrue(count(level, piece, s -> s.is(RigBlocks.VAULT_SEAL)) == 0, "no seals left");
			} finally {
				if (a != null) {
					leave(helper, a);
				}
				if (b != null) {
					leave(helper, b);
				}
			}
		});
	}
}
