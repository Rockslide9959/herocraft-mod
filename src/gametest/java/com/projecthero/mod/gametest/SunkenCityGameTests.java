package com.projecthero.mod.gametest;

import java.util.List;
import java.util.function.Predicate;

import com.projecthero.mod.atlantis.AtlantisState;
import com.projecthero.mod.atlantis.block.AtlanteanGateBlock;
import com.projecthero.mod.atlantis.block.AtlantisBlocks;
import com.projecthero.mod.atlantis.block.ConchSwitchBlock;
import com.projecthero.mod.atlantis.block.FloodSluiceBlockEntity;
import com.projecthero.mod.atlantis.block.MaelstromHeartBlockEntity;
import com.projecthero.mod.atlantis.block.SentryEyeBlockEntity;
import com.projecthero.mod.atlantis.block.TideAltarBlock;
import com.projecthero.mod.atlantis.block.TideValveBlock;
import com.projecthero.mod.atlantis.entity.AtlanteanSoldier;
import com.projecthero.mod.atlantis.entity.CharybdisBoss;
import com.projecthero.mod.atlantis.entity.CharybdisPart;
import com.projecthero.mod.atlantis.entity.CharybdisSpine;
import com.projecthero.mod.atlantis.worldgen.AtlantisBuilder;
import com.projecthero.mod.atlantis.worldgen.AtlantisPiece;
import com.projecthero.mod.dungeon.DungeonReset;
import com.projecthero.mod.loot.HeroVault;
import com.projecthero.mod.titanshifter.TitanShifterConfig;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Tier 4 dungeon, the <b>Sunken Atlantean City</b>: it builds whole (gates, valves, carvings, sluices and their
 * trigger tiles, sentry eyes, breath coral, the conch, the sealed vaults, air domes, soldiers with their captain,
 * guardians, the Maw with its sleeping heart, four lit Tide Altars and their chanters); the Tide Valves set to the carvings
 * open the palace floodgate; the conch opens the secret treasury; a flood chamber floods a layer per
 * {@link FloodSluiceBlockEntity#LAYER_TICKS}, holds, drains and rests; a sentry eye locks on and fires after
 * {@link SentryEyeBlockEntity#CHARGE_TICKS}. The v0.18.7 rework: the ritual wakes, whirls harder as it goes, sends its
 * defenders, counts silenced altars and raises a weaker Charybdis; she is twice a Titan, hittable along her body, switches
 * to the bigger attacker, bites, slams her tail, gulps (cover shelters), spits, jets, roars into phase 2, and her death
 * clears the city; a dungeon reset brings the whole ritual back.
 *
 * <p>The city is built 60 blocks above each test, each in its own 100-block slot along x (fresh chunks), and cleared after.
 */
public class SunkenCityGameTests implements FabricGameTest {
	private static final java.util.Map<java.util.UUID, Float> HITS = new java.util.concurrent.ConcurrentHashMap<>();
	/** Test players that count as swimming (a mock player's in-water flag only updates on its own tick, which never runs mid-test). */
	private static final java.util.Set<java.util.UUID> WET = java.util.concurrent.ConcurrentHashMap.newKeySet();

	/** A survival player (vanilla's mock always answers isCreative() true, and the city ignores creative players). */
	private static ServerPlayer survivor(GameTestHelper helper, BlockPos at) {
		ServerLevel level = helper.getLevel();
		net.minecraft.server.network.CommonListenerCookie cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
				new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "city-tester"), false);
		ServerPlayer p = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation()) {
			@Override
			public boolean isSpectator() {
				return false;
			}

			@Override
			public boolean isCreative() {
				return false;
			}

			@Override
			public boolean isInWater() {
				return WET.contains(getUUID()) || super.isInWater();
			}

			@Override
			public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
				HITS.merge(getUUID(), amount, Float::sum); // a fresh ServerPlayer ignores hits for 3 s (spawn protection): count the attempts
				return super.hurt(source, amount);
			}
		};
		net.minecraft.network.Connection connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
		new io.netty.channel.embedded.EmbeddedChannel(connection);
		level.getServer().getPlayerList().placeNewPlayer(connection, p, cookie);
		p.setGameMode(GameType.SURVIVAL);
		p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
		p.setOnGround(true);
		return p;
	}

	private static void leave(GameTestHelper helper, ServerPlayer p) {
		HITS.remove(p.getUUID());
		WET.remove(p.getUUID());
		helper.getLevel().getServer().getPlayerList().remove(p);
	}

	private static AtlantisPiece build(GameTestHelper helper, int slot) {
		ServerLevel level = helper.getLevel();
		level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
		BlockPos origin = helper.absolutePos(new BlockPos(50 + slot * 100, 60, 50));
		AtlantisPiece piece = new AtlantisPiece(origin, Rotation.NONE);
		clear(level, piece);
		tub(level, piece);
		piece.buildAll(level);
		return piece;
	}

	/** A barrier tub just outside the box (floor + four walls) so the city's sea can't pour out over the test world. */
	private static void tub(ServerLevel level, AtlantisPiece piece) {
		BoundingBox b = piece.getBoundingBox();
		BlockPos.betweenClosedStream(b.minX() - 1, b.minY() - 1, b.minZ() - 1, b.maxX() + 1, b.maxY(), b.maxZ() + 1).forEach(p -> {
			if (p.getX() < b.minX() || p.getX() > b.maxX() || p.getZ() < b.minZ() || p.getZ() > b.maxZ() || p.getY() < b.minY()) {
				level.setBlock(p, Blocks.BARRIER.defaultBlockState(), 2 | 16);
			}
		});
	}

	private static AABB area(AtlantisPiece piece) {
		BoundingBox b = piece.getBoundingBox();
		return new AABB(b.minX(), b.minY(), b.minZ(), b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1);
	}

	private static void clear(ServerLevel level, AtlantisPiece piece) {
		AABB box = area(piece);
		for (Entity e : level.getEntitiesOfClass(Entity.class, box.inflate(8), e -> !(e instanceof Player))) {
			e.discard();
		}
		BlockPos.betweenClosedStream(BlockPos.containing(box.minX - 1, box.minY - 1, box.minZ - 1), BlockPos.containing(box.maxX, box.maxY - 1, box.maxZ))
				.forEach(p -> {
					if (!level.getBlockState(p).isAir()) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
					}
				});
	}

	private static int count(ServerLevel level, AtlantisPiece piece, Predicate<BlockState> what) {
		AABB box = area(piece);
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX - 1, box.maxY - 1, box.maxZ - 1))) {
			if (what.test(level.getBlockState(p))) {
				n++;
			}
		}
		return n;
	}

	private static MaelstromHeartBlockEntity heart(ServerLevel level, AtlantisPiece piece) {
		return level.getBlockEntity(piece.heart()) instanceof MaelstromHeartBlockEntity h ? h : null;
	}

	/** Water at a player's feet and head, so isInWater() holds where the Maw's own water may not reach. */
	private static void wet(ServerLevel level, ServerPlayer p, Vec3 at) {
		BlockPos feet = BlockPos.containing(at);
		level.setBlock(feet, Blocks.WATER.defaultBlockState(), 2);
		level.setBlock(feet.above(), Blocks.WATER.defaultBlockState(), 2);
		p.moveTo(at.x, at.y, at.z);
		p.setOnGround(false);
		p.setDeltaMovement(Vec3.ZERO);
		WET.add(p.getUUID());
	}

	private static int defenders(ServerLevel level, MaelstromHeartBlockEntity h) {
		return level.getEntitiesOfClass(AtlanteanSoldier.class, new AABB(h.floorCentre()).inflate(30, 12, 30), m -> m.isAlive() && !m.chanter()).size();
	}

	private static int gate(ServerLevel level, AtlantisPiece piece, AtlanteanGateBlock.Group g) {
		return count(level, piece, s -> s.is(AtlantisBlocks.FLOODGATE) && s.getValue(AtlanteanGateBlock.GATE) == g);
	}

	// ================================================================ the whole city

	@GameTest(template = EMPTY_STRUCTURE, batch = "sunken_city_build", timeoutTicks = 600)
	public void sunkenCityBuildsWhole(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		AtlantisPiece piece = build(helper, 0);
		try {
			AABB box = area(piece);
			helper.assertTrue(gate(level, piece, AtlanteanGateBlock.Group.TIDES) == 20, "a 5x4 palace floodgate (" + gate(level, piece, AtlanteanGateBlock.Group.TIDES) + ")");
			helper.assertTrue(gate(level, piece, AtlanteanGateBlock.Group.VAULT) == 9, "a 3x3 vault floodgate");
			helper.assertTrue(gate(level, piece, AtlanteanGateBlock.Group.SECRET) == 4, "a 2x2 secret hatch");
			helper.assertTrue(count(level, piece, s -> s.is(AtlantisBlocks.TIDE_VALVE)) == 3, "three tide valves");
			helper.assertTrue(count(level, piece, s -> s.is(AtlantisBlocks.TIDE_CARVING)) == 3, "three tide carvings");
			helper.assertTrue(count(level, piece, s -> s.is(AtlantisBlocks.VAULT_SEAL)) == 3, "three sealed vaults");
			helper.assertTrue(count(level, piece, s -> s.is(AtlantisBlocks.CONCH_SWITCH)) == 1, "one sounding conch");
			helper.assertTrue(count(level, piece, s -> s.is(AtlantisBlocks.FLOOD_SLUICE)) == 2, "two flood sluices (gatehouse + trap dome)");
			helper.assertTrue(count(level, piece, s -> s.is(AtlantisBlocks.FLOOD_TRIGGER)) >= 20, "their trigger tiles");
			helper.assertTrue(count(level, piece, s -> s.is(AtlantisBlocks.SENTRY_EYE)) == AtlantisBuilder.SENTRY_EYES.length, "every sentry eye");
			helper.assertTrue(count(level, piece, s -> s.is(AtlantisBlocks.BREATH_CORAL)) >= 4, "breath coral");
			helper.assertTrue(count(level, piece, s -> s.is(Blocks.WATER)) >= 50_000, "a drowned city");
			helper.assertTrue(HeroVault.tierAt(level, piece.world(AtlantisBuilder.TREASURY_VAULT)) == 3, "a Tier 3 vault in the secret treasury");
			// the air domes are dry inside, under water outside
			for (int[] d : AtlantisBuilder.DOMES) {
				BlockPos in = piece.world(new BlockPos(d[0], AtlantisBuilder.S0 + 1, d[1]));
				helper.assertTrue(level.getBlockState(in).isAir(), "dome at " + d[0] + "," + d[1] + " holds air");
			}
			// the valves start wrong, their targets match the carvings
			int[] targets = piece.targets();
			boolean allRight = true;
			for (int i = 0; i < 3; i++) {
				BlockState v = level.getBlockState(piece.world(AtlantisBuilder.VALVES[i]));
				helper.assertTrue(v.is(AtlantisBlocks.TIDE_VALVE) && v.getValue(TideValveBlock.TARGET) == targets[i], "valve " + i + " knows its target");
				allRight &= v.getValue(TideValveBlock.SETTING) == targets[i];
				BlockState c = level.getBlockState(piece.world(AtlantisBuilder.CARVINGS[i]));
				helper.assertTrue(c.is(AtlantisBlocks.TIDE_CARVING) && c.getValue(TideValveBlock.SETTING) == targets[i], "carving " + i + " points the way");
			}
			helper.assertFalse(allRight, "the valves don't start solved");
			// people
			List<AtlanteanSoldier> soldiers = level.getEntitiesOfClass(AtlanteanSoldier.class, box, m -> m.isAlive() && m.skin() != AtlanteanSoldier.Skin.CHANTER); // the Maw's chanters are checked below
			helper.assertTrue(soldiers.size() >= AtlantisBuilder.SOLDIERS.length - 2, "the city's soldiers (" + soldiers.size() + ")");
			helper.assertTrue(soldiers.stream().allMatch(m -> m.isPersistenceRequired() && m.getMainHandItem().is(net.minecraft.world.item.Items.TRIDENT)), "persistent, trident-armed");
			helper.assertTrue(soldiers.stream().filter(m -> m.skin() == AtlanteanSoldier.Skin.CAPTAIN).count() == 1, "one Tide Captain");
			helper.assertTrue(level.getEntitiesOfClass(Guardian.class, box, Entity::isAlive).size() >= 4, "guardians over the city");
			// the Maw: no Charybdis yet, a sleeping heart, four lit altars with a chanter each
			helper.assertTrue(level.getEntitiesOfClass(CharybdisBoss.class, box.inflate(16), Entity::isAlive).isEmpty(), "Charybdis isn't there until the ritual calls her");
			MaelstromHeartBlockEntity heart = heart(level, piece);
			helper.assertTrue(heart != null && heart.phase() == MaelstromHeartBlockEntity.Phase.DORMANT, "the Maelstrom Heart sleeps in the pit");
			helper.assertTrue(heart.floorCentre().equals(piece.mawCentre()) && heart.anchor().equals(piece.bossHome()), "the heart knows the Maw and the palace anchor");
			helper.assertTrue(heart.altars().size() == MaelstromHeartBlockEntity.ALTARS, "it knows its four altars");
			for (BlockPos a : piece.altars()) {
				BlockState st = level.getBlockState(a);
				helper.assertTrue(st.is(AtlantisBlocks.TIDE_ALTAR) && st.getValue(TideAltarBlock.LIT), "a lit tide altar at " + a);
				helper.assertTrue(MaelstromHeartBlockEntity.chantersAt(level, a).size() == 1, "one chanter at " + a);
			}
		} finally {
			clear(level, piece);
		}
		helper.succeed();
	}

	// ================================================================ the puzzle and the secret

	@GameTest(template = EMPTY_STRUCTURE, batch = "sunken_city_puzzle", timeoutTicks = 600)
	public void tideValvesOpenThePalaceAndTheConchTheTreasury(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		AtlantisPiece piece = build(helper, 1);
		ServerPlayer p = survivor(helper, piece.world(AtlantisBuilder.LECTERN).south(2));
		try {
			int[] targets = piece.targets();
			boolean opened = false;
			for (int i = 0; i < 3; i++) {
				BlockPos v = piece.world(AtlantisBuilder.VALVES[i]);
				for (int k = 0; k < 4 && level.getBlockState(v).getValue(TideValveBlock.SETTING) != targets[i]; k++) {
					helper.assertFalse(opened, "the gate waits for the last valve");
					opened = TideValveBlock.turn(level, v, p);
				}
			}
			helper.assertTrue(opened, "the last turn opens the gate");
			helper.assertTrue(gate(level, piece, AtlanteanGateBlock.Group.TIDES) == 0, "the palace floodgate is gone");
			helper.assertTrue(gate(level, piece, AtlanteanGateBlock.Group.VAULT) == 9, "the vault gate still waits for Charybdis");
			// a wrong turn after solving doesn't shut it again (the gate is gone), and turning is always a quarter
			BlockPos v0 = piece.world(AtlantisBuilder.VALVES[0]);
			int before = level.getBlockState(v0).getValue(TideValveBlock.SETTING);
			TideValveBlock.turn(level, v0, p);
			helper.assertTrue(level.getBlockState(v0).getValue(TideValveBlock.SETTING) == (before + 1) % 4, "a quarter turn per use");
			// the conch
			helper.assertTrue(gate(level, piece, AtlanteanGateBlock.Group.SECRET) == 4, "the hatch is shut");
			int n = ConchSwitchBlock.sound(level, piece.world(AtlantisBuilder.CONCH), p);
			helper.assertTrue(n > 0 && gate(level, piece, AtlanteanGateBlock.Group.SECRET) == 0, "the conch opens the secret treasury");
			helper.assertTrue(level.getBlockState(piece.world(AtlantisBuilder.CONCH)).getValue(ConchSwitchBlock.SOUNDED), "the conch stays sounded");
		} finally {
			leave(helper, p);
			clear(level, piece);
		}
		helper.succeed();
	}

	// ================================================================ the traps

	@GameTest(template = EMPTY_STRUCTURE, batch = "sunken_city_traps", timeoutTicks = 600)
	public void floodChamberAndSentryEye(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		AtlantisPiece piece = build(helper, 2);
		ServerPlayer p = null;
		try {
			FloodSluiceBlockEntity sluice = (FloodSluiceBlockEntity) level.getBlockEntity(piece.world(AtlantisBuilder.GATE_SLUICE));
			helper.assertTrue(sluice != null && sluice.stage() == FloodSluiceBlockEntity.Stage.IDLE && !sluice.wet(level), "the gatehouse lock waits, dry");
			helper.assertTrue(sluice.trigger(level), "a trigger tile springs it");
			helper.assertFalse(sluice.trigger(level), "it can't be sprung twice at once");
			// one layer per LAYER_TICKS: each step floods the room's footprint (a lamp or a door half here and there aside)
			int prev = 0;
			int[] steps = new int[3];
			for (int k = 0; k < 3; k++) {
				for (int t = 0; t < FloodSluiceBlockEntity.LAYER_TICKS; t++) {
					sluice.tick(level);
				}
				steps[k] = sluice.floodedCount() - prev;
				prev = sluice.floodedCount();
			}
			helper.assertTrue(steps[0] > 0 && steps[1] > 0 && steps[2] > 0 && Math.max(steps[0], Math.max(steps[1], steps[2])) - Math.min(steps[0], Math.min(steps[1], steps[2])) <= 4, "about a layer of the same size per step (" + steps[0] + "," + steps[1] + "," + steps[2] + ")");
			for (int t = 0; t < 200 && sluice.stage() == FloodSluiceBlockEntity.Stage.RISING; t++) {
				sluice.tick(level);
			}
			helper.assertTrue(sluice.stage() == FloodSluiceBlockEntity.Stage.HOLDING && sluice.wet(level), "the room fills and holds");
			for (int t = 0; t < FloodSluiceBlockEntity.HOLD_TICKS; t++) {
				sluice.tick(level);
			}
			helper.assertTrue(sluice.stage() == FloodSluiceBlockEntity.Stage.RESTING && !sluice.wet(level) && sluice.floodedCount() == 0, "it drains after the hold");
			for (int t = 0; t < FloodSluiceBlockEntity.REST_TICKS; t++) {
				sluice.tick(level);
			}
			helper.assertTrue(sluice.stage() == FloodSluiceBlockEntity.Stage.IDLE, "and re-arms after resting");

			// a sentry eye in open water: scans, locks on, charges, fires
			BlockPos eye = helper.absolutePos(new BlockPos(250, 120, 50));
			level.setBlock(eye, AtlantisBlocks.SENTRY_EYE.defaultBlockState(), 3);
			SentryEyeBlockEntity be = (SentryEyeBlockEntity) level.getBlockEntity(eye);
			p = survivor(helper, eye.east(6).below());
			HITS.remove(p.getUUID());
			for (int t = 0; t < SentryEyeBlockEntity.SCAN_TICKS; t++) {
				be.tick(level);
			}
			helper.assertTrue(be.locked(), "it locks on within " + SentryEyeBlockEntity.SCAN_TICKS + " ticks");
			for (int t = 0; t < SentryEyeBlockEntity.CHARGE_TICKS - 1; t++) {
				be.tick(level);
			}
			helper.assertTrue(be.shotsFired == 0 && HITS.getOrDefault(p.getUUID(), 0f) == 0f, "no shot before the charge is full");
			be.tick(level);
			helper.assertTrue(be.shotsFired == 1 && HITS.getOrDefault(p.getUUID(), 0f) >= SentryEyeBlockEntity.DAMAGE, "the beam fires when charged");
			level.setBlock(eye, Blocks.AIR.defaultBlockState(), 3);
		} finally {
			if (p != null) {
				leave(helper, p);
			}
			clear(level, piece);
		}
		helper.succeed();
	}

	// ================================================================ the ritual

	@GameTest(template = EMPTY_STRUCTURE, batch = "sunken_city_ritual", timeoutTicks = 600)
	public void ritualWhirlsSilencesAndRaisesHer(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		AtlantisPiece piece = build(helper, 3);
		MaelstromHeartBlockEntity h = heart(level, piece);
		Vec3 centre = Vec3.atBottomCenterOf(h.floorCentre());
		ServerPlayer p = survivor(helper, BlockPos.containing(centre.add(20, 6, 0)));
		try {
			helper.assertTrue(h.phase() == MaelstromHeartBlockEntity.Phase.DORMANT, "asleep before anyone comes");
			h.stepForTest(level, 10);
			helper.assertTrue(h.phase() == MaelstromHeartBlockEntity.Phase.RITUAL, "a player in the Maw starts the ritual");
			// the whirlpool pulls inward, and harder as the ritual goes on (step sizes, not totals)
			Vec3 at = centre.add(20, 6, 0);
			wet(level, p, at);
			int moved = h.whirl(level);
			Vec3 in = centre.subtract(p.position()).multiply(1, 0, 1).normalize();
			double early = p.getDeltaMovement().dot(in);
			helper.assertTrue(moved == 1 && early > 0, "the whirl pulls a swimmer toward the centre (" + early + ")");
			int before = defenders(level, h);
			h.stepForTest(level, MaelstromHeartBlockEntity.RITUAL_TICKS * 2 / 3 + 10 - h.progress());
			helper.assertTrue(h.phase() == MaelstromHeartBlockEntity.Phase.RITUAL, "still going at two thirds");
			helper.assertTrue(defenders(level, h) - before == 4, "two defender waves of two (" + (defenders(level, h) - before) + ")");
			wet(level, p, at);
			h.whirl(level);
			double late = p.getDeltaMovement().dot(in);
			helper.assertTrue(late > early * 2.0, "the whirl grows with the ritual (" + early + " -> " + late + ")");
			// break one altar: silenced, and she will rise 10% weaker
			BlockPos broken = piece.altars().get(0);
			level.setBlock(broken, Blocks.AIR.defaultBlockState(), 3);
			h.stepForTest(level, 20);
			helper.assertTrue(h.silencedCount() == 1 && h.silenced(0), "a broken altar falls silent");
			helper.assertTrue(Math.abs(h.riseShare() - (1f - MaelstromHeartBlockEntity.SILENCED_SHARE)) < 1e-4, "each silenced altar is 10% off (" + h.riseShare() + ")");
			// let it finish
			for (int i = 0; i < MaelstromHeartBlockEntity.RITUAL_TICKS && h.phase() == MaelstromHeartBlockEntity.Phase.RITUAL; i++) {
				h.stepForTest(level, 1);
			}
			helper.assertTrue(h.phase() == MaelstromHeartBlockEntity.Phase.RISEN && h.beast() != null, "the ritual can't be stopped: she rises");
			CharybdisBoss beast = (CharybdisBoss) level.getEntity(h.beast());
			helper.assertTrue(beast != null && beast.act() == CharybdisBoss.ACT_RISE, "Charybdis is rising");
			helper.assertTrue(Math.abs(beast.getMaxHealth() - (float) CharybdisBoss.MAX_HEALTH * 0.9f) < 1f, "one silenced altar: 90% health (" + beast.getMaxHealth() + ")");
			helper.assertFalse(beast.hurt(level.damageSources().playerAttack(p), 10f), "she can't be hurt while she rises");
			for (int i = 1; i < piece.altars().size(); i++) {
				BlockPos a = piece.altars().get(i);
				helper.assertTrue(!level.getBlockState(a).getValue(TideAltarBlock.LIT) && MaelstromHeartBlockEntity.chantersAt(level, a).isEmpty(),
						"the chanters give themselves to the sea and the altars go dark (" + a + ")");
			}
		} finally {
			leave(helper, p);
			clear(level, piece);
		}
		helper.succeed();
	}

	// ================================================================ Charybdis

	@GameTest(template = EMPTY_STRUCTURE, batch = "sunken_city_boss", timeoutTicks = 600)
	public void charybdisSizeMovesThreatAndClearing(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		AtlantisState.get(level).resetForTest();
		AtlantisPiece piece = build(helper, 4);
		MaelstromHeartBlockEntity h = heart(level, piece);
		BlockPos floor = h.floorCentre();
		ServerPlayer a = survivor(helper, floor.above(4).north(30));
		ServerPlayer b = survivor(helper, floor.above(4).south(30));
		try {
			CharybdisBoss beast = h.rise(level);
			helper.assertTrue(beast != null && beast.isPersistenceRequired(), "the ritual's end raises a persistent Charybdis");
			helper.assertTrue(Math.abs(beast.getMaxHealth() - (float) CharybdisBoss.MAX_HEALTH) < 1f, "every altar sang: full health");
			// size: twice a Titan, measured
			double titan = new TitanShifterConfig.Stats().heightBlocks;
			helper.assertTrue(CharybdisBoss.REAR_HEIGHT == 2 * titan, "she rears twice a Titan's height (" + CharybdisBoss.REAR_HEIGHT + " vs " + titan + ")");
			helper.assertTrue(CharybdisSpine.LENGTH >= 4 * titan, "and is far longer than she is tall (" + CharybdisSpine.LENGTH + ")");
			// the rise: a steady climb, then the roar
			double y0 = beast.headCentre().y;
			beast.stepForTest(1);
			double step = beast.headCentre().y - y0;
			helper.assertTrue(Math.abs(step - CharybdisBoss.RISE_SPEED) < 0.05, "she climbs " + CharybdisBoss.RISE_SPEED + " a tick (" + step + ")");
			for (int i = 0; i < 400 && beast.act() == CharybdisBoss.ACT_RISE; i++) {
				beast.stepForTest(1);
			}
			helper.assertTrue(beast.act() != CharybdisBoss.ACT_RISE, "the rise ends");
			helper.assertTrue(beast.headCentre().y - floor.getY() >= CharybdisBoss.REAR_HEIGHT - CharybdisSpine.HEAD_BACK - 1,
					"her head towers over the Maw (" + (beast.headCentre().y - floor.getY()) + ")");
			// her body's path survives a save and reload (a chunk unloading mid-fight)
			net.minecraft.nbt.CompoundTag saved = beast.saveWithoutId(new net.minecraft.nbt.CompoundTag());
			CharybdisBoss copy = com.projecthero.mod.atlantis.AtlantisEntityTypes.CHARYBDIS.create(level);
			copy.load(saved);
			helper.assertTrue(!copy.spine.empty() && copy.spine.at(40).distanceTo(beast.spine.at(40)) < 0.5, "a reloaded Charybdis keeps her body where it was");
			// hit-boxes along her whole body
			List<CharybdisPart> parts = beast.parts();
			helper.assertTrue(parts.size() == CharybdisBoss.PARTS, "a hit part per stretch of body (" + parts.size() + ")");
			double span = 0;
			for (CharybdisPart x : parts) {
				span = Math.max(span, x.position().distanceTo(beast.position()));
			}
			helper.assertTrue(span >= CharybdisSpine.LENGTH * 0.6, "the parts run down her body (" + span + ")");
			float hp0 = beast.getHealth();
			parts.get(parts.size() - 1).hurt(level.damageSources().playerAttack(a), 10f);
			helper.assertTrue(beast.getHealth() < hp0 && beast.threat().threatOf(a) > 0, "a hit on her tail hurts her and counts as threat");
			// threat: the first attacker, then the bigger one (both close by)
			a.moveTo(beast.mawPos().add(0, 0, -8));
			b.moveTo(beast.mawPos().add(0, 0, 8));
			beast.threat().applyNow();
			helper.assertTrue(beast.getTarget() == a, "she turns on the first attacker");
			beast.threat().add(b, 200f);
			beast.threat().ageForTest(40);
			beast.threat().applyNow();
			helper.assertTrue(beast.getTarget() == b, "whoever hurts her most takes over (" + beast.threat().threatOf(a) + " vs " + beast.threat().threatOf(b) + ")");
			// a single hit is capped at 5% of her health
			float hp = beast.getHealth();
			beast.invulnerableTime = 0;
			beast.hurt(level.damageSources().playerAttack(a), 5000f);
			helper.assertTrue(hp - beast.getHealth() <= beast.getMaxHealth() * CharybdisBoss.HIT_CAP + 0.01f, "no hit takes more than 5% (" + (hp - beast.getHealth()) + ")");
			// bite: only at the jaws
			Vec3 maw = beast.mawPos();
			a.moveTo(maw.x, maw.y - 0.9, maw.z);
			b.moveTo(maw.x + CharybdisBoss.BITE_REACH + 8, maw.y - 0.9, maw.z);
			beast.startAct(CharybdisBoss.ACT_LUNGE);
			helper.assertTrue(beast.biteAt(level) == 1, "the bite takes the player at her jaws, not the one beside");
			// tail slam: only near the tail
			Vec3 tip = beast.spine.at(CharybdisSpine.LENGTH - 8);
			a.moveTo(tip.x, tip.y, tip.z);
			b.moveTo(tip.x + CharybdisBoss.TAIL_RADIUS + 6, tip.y, tip.z);
			helper.assertTrue(beast.tailImpact(level) == 1, "the tail slam strikes the near player, not the far one");
			// the gulp: a swimmer is pulled toward her maw, harder the closer they are; stone between shelters
			beast.startAct(CharybdisBoss.ACT_GULP);
			Vec3 dir = new Vec3(1, 0, 0);
			b.moveTo(maw.x - 60, maw.y, maw.z);
			wet(level, a, maw.add(dir.scale(24)));
			int pulled = beast.pullTick(level, 1);
			Vec3 toward = maw.subtract(a.position()).normalize();
			double far = a.getDeltaMovement().dot(toward);
			wet(level, a, maw.add(dir.scale(10)));
			beast.pullTick(level, 1);
			double near = a.getDeltaMovement().dot(maw.subtract(a.position()).normalize());
			helper.assertTrue(pulled == 1 && far > 0 && near > far, "the gulp drags a swimmer in, harder close up (" + far + " -> " + near + ")");
			BlockPos wall = BlockPos.containing(maw.add(dir.scale(5)));
			for (BlockPos w : BlockPos.betweenClosed(wall.offset(0, -2, -2), wall.offset(0, 3, 2))) {
				level.setBlock(w, Blocks.STONE.defaultBlockState(), 2);
			}
			wet(level, a, maw.add(dir.scale(10)));
			helper.assertTrue(beast.pullTick(level, 1) == 0, "stone between her maw and you shelters you");
			for (BlockPos w : BlockPos.betweenClosed(wall.offset(0, -2, -2), wall.offset(0, 3, 2))) {
				level.setBlock(w, Blocks.WATER.defaultBlockState(), 2);
			}
			// the spit and the jet
			maw = beast.mawPos();
			Vec3 look = beast.look();
			a.moveTo(maw.x, maw.y - 0.9, maw.z);
			helper.assertTrue(beast.spit(level) == 1, "the spit hits the swimmer at her mouth");
			a.moveTo(maw.x + look.x * 25, maw.y + look.y * 25 - 0.9, maw.z + look.z * 25);
			beast.startAct(CharybdisBoss.ACT_JET);
			helper.assertTrue(beast.jetHit(level) >= 1, "the water jet reaches down its line");
			// half health: the roar and phase 2
			beast.setHealth(beast.getMaxHealth() * 0.5f + 5f);
			beast.invulnerableTime = 0;
			beast.hurt(level.damageSources().playerAttack(a), 20f);
			helper.assertTrue(beast.act() == CharybdisBoss.ACT_ROAR, "half health: she roars");
			beast.stepForTest(CharybdisBoss.ROAR_TICKS + 1);
			helper.assertTrue(beast.phase() == 2 && beast.enraged(), "phase 2: enraged");
			int raised = beast.summon(level, 10);
			helper.assertTrue(raised >= 1 && beast.liveMinions() <= CharybdisBoss.MAX_MINIONS, "she calls the deep, never past the cap");
			// death clears the city
			beast.kill();
			BlockPos home = piece.bossHome();
			helper.assertTrue(AtlantisState.get(level).cleared(home), "her death marks the city cleared");
			helper.assertTrue(h.phase() == MaelstromHeartBlockEntity.Phase.SLAIN, "the heart knows she is slain");
			helper.assertTrue(gate(level, piece, AtlanteanGateBlock.Group.VAULT) == 0, "the vault gate opens");
			for (BlockPos v : piece.vaults()) {
				helper.assertTrue(HeroVault.tierAt(level, v) == 4, "a Tier 4 Dungeon Vault at " + v);
			}
		} finally {
			leave(helper, a);
			leave(helper, b);
			clear(level, piece);
			AtlantisState.get(level).resetForTest();
		}
		helper.succeed();
	}

	// ================================================================ a reset brings the ritual back

	@GameTest(template = EMPTY_STRUCTURE, batch = "sunken_city_reset", timeoutTicks = 600)
	public void resetRestoresRitual(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		AtlantisState.get(level).resetForTest();
		AtlantisPiece piece = build(helper, 5);
		try {
			MaelstromHeartBlockEntity h = heart(level, piece);
			level.setBlock(piece.altars().get(1), Blocks.AIR.defaultBlockState(), 3);
			h.checkAltars(level);
			CharybdisBoss beast = h.rise(level);
			helper.assertTrue(beast != null && h.silencedCount() == 1, "an altar broken, the ritual done");
			beast.kill();
			helper.assertTrue(h.phase() == MaelstromHeartBlockEntity.Phase.SLAIN && AtlantisState.get(level).cleared(piece.bossHome()), "she falls, the city is cleared");

			DungeonReset.Result r = DungeonReset.resetNow(level, List.of(piece), piece.getBoundingBox());

			MaelstromHeartBlockEntity fresh = heart(level, piece);
			helper.assertTrue(fresh != null && fresh.phase() == MaelstromHeartBlockEntity.Phase.DORMANT && fresh.progress() == 0 && fresh.silencedCount() == 0,
					"the heart sleeps again, nothing silenced -- " + r);
			helper.assertTrue(fresh.floorCentre().equals(piece.mawCentre()) && fresh.altars().size() == MaelstromHeartBlockEntity.ALTARS, "and knows its Maw again");
			for (BlockPos a : piece.altars()) {
				BlockState st = level.getBlockState(a);
				helper.assertTrue(st.is(AtlantisBlocks.TIDE_ALTAR) && st.getValue(TideAltarBlock.LIT), "the altar at " + a + " is back and lit");
				helper.assertTrue(MaelstromHeartBlockEntity.chantersAt(level, a).size() == 1, "one chanter back at " + a);
			}
			helper.assertTrue(level.getEntitiesOfClass(CharybdisBoss.class, area(piece).inflate(16), Entity::isAlive).isEmpty(), "no Charybdis until the ritual runs again");
			helper.assertFalse(AtlantisState.get(level).cleared(piece.bossHome()), "the city forgets it was cleared");
		} finally {
			clear(level, piece);
			AtlantisState.get(level).resetForTest();
		}
		helper.succeed();
	}
}
