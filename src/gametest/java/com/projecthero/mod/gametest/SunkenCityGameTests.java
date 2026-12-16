package com.projecthero.mod.gametest;

import java.util.List;
import java.util.function.Predicate;

import com.projecthero.mod.atlantis.AtlantisState;
import com.projecthero.mod.atlantis.block.AtlanteanGateBlock;
import com.projecthero.mod.atlantis.block.AtlantisBlocks;
import com.projecthero.mod.atlantis.block.ConchSwitchBlock;
import com.projecthero.mod.atlantis.block.FloodSluiceBlockEntity;
import com.projecthero.mod.atlantis.block.SentryEyeBlockEntity;
import com.projecthero.mod.atlantis.block.TideValveBlock;
import com.projecthero.mod.atlantis.entity.AtlanteanSoldier;
import com.projecthero.mod.atlantis.entity.CharybdisBoss;
import com.projecthero.mod.atlantis.worldgen.AtlantisBuilder;
import com.projecthero.mod.atlantis.worldgen.AtlantisPiece;
import com.projecthero.mod.loot.HeroVault;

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
 * guardians, one Charybdis bound to the throne pit); the Tide Valves set to the carvings open the palace floodgate; the
 * conch opens the secret treasury; a flood chamber floods a layer per {@link FloodSluiceBlockEntity#LAYER_TICKS}, holds,
 * drains and rests; a sentry eye locks on and fires after {@link SentryEyeBlockEntity#CHARGE_TICKS}; Charybdis's threat
 * table switches to the bigger attacker, the slam and the vortex reach players, phase 2 at half health, its hits are
 * capped, and its death clears the city and opens three Tier 4 vaults.
 *
 * <p>The city is built 60 blocks above each test, each in its own 100-block slot (fresh chunks), and cleared after.
 */
public class SunkenCityGameTests implements FabricGameTest {
	private static final java.util.Map<java.util.UUID, Float> HITS = new java.util.concurrent.ConcurrentHashMap<>();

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
			List<AtlanteanSoldier> soldiers = level.getEntitiesOfClass(AtlanteanSoldier.class, box, Entity::isAlive);
			helper.assertTrue(soldiers.size() >= AtlantisBuilder.SOLDIERS.length - 2, "the city's soldiers (" + soldiers.size() + ")");
			helper.assertTrue(soldiers.stream().allMatch(m -> m.isPersistenceRequired() && m.getMainHandItem().is(net.minecraft.world.item.Items.TRIDENT)), "persistent, trident-armed");
			helper.assertTrue(soldiers.stream().filter(m -> m.skin() == AtlanteanSoldier.Skin.CAPTAIN).count() == 1, "one Tide Captain");
			helper.assertTrue(level.getEntitiesOfClass(Guardian.class, box, Entity::isAlive).size() >= 4, "guardians over the city");
			List<CharybdisBoss> beasts = level.getEntitiesOfClass(CharybdisBoss.class, box, Entity::isAlive);
			helper.assertTrue(beasts.size() == 1 && piece.bossHome().equals(beasts.get(0).home()), "one Charybdis bound to the throne pit");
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

	// ================================================================ Charybdis

	@GameTest(template = EMPTY_STRUCTURE, batch = "sunken_city_boss", timeoutTicks = 600)
	public void charybdisThreatPhasesAndClearing(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		AtlantisState.get(level).resetForTest();
		AtlantisPiece piece = build(helper, 3);
		BlockPos home = piece.bossHome();
		ServerPlayer a = survivor(helper, home.north(5));
		ServerPlayer b = survivor(helper, home.south(5));
		try {
			CharybdisBoss beast = level.getEntitiesOfClass(CharybdisBoss.class, area(piece), Entity::isAlive).get(0);
			helper.assertTrue(beast.isPersistenceRequired() && !beast.awake(), "a persistent beast, asleep");
			// threat: the first attacker takes its attention, the bigger one takes over
			beast.hurt(level.damageSources().playerAttack(a), 10f);
			helper.assertTrue(beast.awake() && beast.threat().threatOf(a) > 0, "a hit wakes it and the shared threat table records the attacker");
			beast.threat().applyNow();
			helper.assertTrue(beast.getTarget() == a, "it turns on the first attacker");
			beast.threat().add(b, 200f);
			beast.threat().ageForTest(40); // past the switch lockout
			beast.threat().applyNow();
			helper.assertTrue(beast.getTarget() == b, "whoever hurts it most takes over (" + beast.threat().threatOf(a) + " vs " + beast.threat().threatOf(b) + ")");
			// a single hit is capped at 15% of its health
			float hp = beast.getHealth();
			beast.invulnerableTime = 0;
			beast.hurt(level.damageSources().playerAttack(a), 5000f);
			helper.assertTrue(hp - beast.getHealth() <= beast.getMaxHealth() * CharybdisBoss.HIT_CAP + 0.01f, "no hit takes more than 15% (" + (hp - beast.getHealth()) + ")");
			// the Tidal Slam reaches those within its radius
			beast.moveTo(Vec3.atBottomCenterOf(home));
			a.moveTo(Vec3.atBottomCenterOf(home.north(4)));
			b.moveTo(Vec3.atBottomCenterOf(home.south((int) CharybdisBoss.SLAM_RADIUS + 6)));
			helper.assertTrue(beast.slamImpact(level) == 1, "the slam strikes the near player, not the far one");
			// the vortex drags swimmers in: put a's feet and head in water, start it, step one pull
			BlockPos feet = BlockPos.containing(a.position());
			level.setBlock(feet, Blocks.WATER.defaultBlockState(), 2);
			level.setBlock(feet.above(), Blocks.WATER.defaultBlockState(), 2);
			a.setOnGround(false);
			a.updateFluidHeightAndDoFluidPushing(net.minecraft.tags.FluidTags.WATER, 0.014);
			beast.startMove(CharybdisBoss.MOVE_VORTEX);
			beast.stepForTest(CharybdisBoss.VORTEX_WINDUP);
			if (a.isInWater()) {
				a.setDeltaMovement(Vec3.ZERO);
				int pulled = beast.pullTick(level, 1);
				Vec3 toward = beast.position().subtract(a.position()).multiply(1, 0, 1).normalize();
				helper.assertTrue(pulled >= 1 && a.getDeltaMovement().multiply(1, 0, 1).dot(toward) > 0, "the maelstrom drags a swimmer toward its mouth");
			}
			beast.stepForTest(CharybdisBoss.VORTEX_RUN + 2);
			helper.assertTrue(beast.move() == CharybdisBoss.MOVE_NONE, "the vortex ends");
			// half health: the roar and phase 2
			beast.setHealth(beast.getMaxHealth() * 0.5f + 5f);
			beast.invulnerableTime = 0;
			beast.hurt(level.damageSources().playerAttack(a), 20f);
			helper.assertTrue(beast.move() == CharybdisBoss.MOVE_ROAR, "half health: it roars");
			beast.stepForTest(CharybdisBoss.ROAR_TICKS + 1);
			helper.assertTrue(beast.phase() == 2 && beast.enraged(), "phase 2: enraged");
			int raised = beast.summon(level, 10);
			helper.assertTrue(raised >= 1 && beast.liveMinions() <= CharybdisBoss.MAX_MINIONS, "it calls the deep, never past the cap");
			// death clears the city
			beast.kill();
			helper.assertTrue(AtlantisState.get(level).cleared(home), "its death marks the city cleared");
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
}
