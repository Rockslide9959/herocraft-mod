package com.projecthero.mod.gametest;

import java.util.List;
import java.util.function.Predicate;

import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.kree.KreeShip;
import com.projecthero.mod.kree.KreeGuards;
import com.projecthero.mod.kree.KreeEntityTypes;
import com.projecthero.mod.kree.block.EnergyShieldBlock;
import com.projecthero.mod.kree.block.GravityEmitterBlock;
import com.projecthero.mod.kree.block.KreeBlocks;
import com.projecthero.mod.kree.block.PlasmaTurretBlockEntity;
import com.projecthero.mod.kree.block.PowerConsoleBlock;
import com.projecthero.mod.kree.block.ReactorVentBlock;
import com.projecthero.mod.kree.block.ShieldGeneratorBlock;
import com.projecthero.mod.kree.block.ShieldGroup;
import com.projecthero.mod.kree.entity.KreeCommanderBoss;
import com.projecthero.mod.kree.entity.KreeSoldier;
import com.projecthero.mod.kree.worldgen.KreeWarshipBuilder;
import com.projecthero.mod.kree.worldgen.KreeWarshipPiece;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Tier 4 dungeon, the <b>Kree Warship</b>: it builds whole (every deck, door, generator, trap, the crew and the
 * Commander); the generators and the console drop their doors; the Commander's death drops the strongroom shield and opens
 * the vaults; a turret locks on and fires; a vent burns only while venting; a gravity emitter lifts; a shield trooper blocks
 * a frontal shot; the Commander's beam reports itself to BeamClash and his threat table switches targets; the locator tag.
 *
 * <p>The ship is built 60 blocks above its test (own slot), driven synchronously, and cleared after.
 */
public class KreeWarshipGameTests implements FabricGameTest {

	private static ServerPlayer survivor(GameTestHelper helper, BlockPos at) {
		ServerLevel level = helper.getLevel();
		net.minecraft.server.network.CommonListenerCookie cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
				new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "kree-tester"), false);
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
		p.getAbilities().invulnerable = true;
		return p;
	}

	private static void leave(GameTestHelper helper, ServerPlayer p) {
		helper.getLevel().getServer().getPlayerList().remove(p);
	}

	private static KreeWarshipPiece build(GameTestHelper helper, int slot) {
		ServerLevel level = helper.getLevel();
		level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
		BlockPos origin = helper.absolutePos(new BlockPos(24 + slot * 64, 60, 26));
		KreeWarshipPiece piece = new KreeWarshipPiece(origin, Rotation.NONE);
		clear(level, piece);
		piece.buildAll(level);
		return piece;
	}

	private static AABB area(KreeWarshipPiece piece) {
		BoundingBox b = piece.getBoundingBox();
		return new AABB(b.minX(), b.minY(), b.minZ(), b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1);
	}

	private static void clear(ServerLevel level, KreeWarshipPiece piece) {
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

	private static int count(ServerLevel level, KreeWarshipPiece piece, Predicate<BlockState> what) {
		AABB box = area(piece);
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX - 1, box.maxY - 1, box.maxZ - 1))) {
			if (what.test(level.getBlockState(p))) {
				n++;
			}
		}
		return n;
	}

	private static int shields(ServerLevel level, KreeWarshipPiece piece, ShieldGroup g) {
		return count(level, piece, s -> s.is(KreeBlocks.ENERGY_SHIELD) && s.getValue(EnergyShieldBlock.GROUP) == g);
	}

	// ================================================================ the whole ship

	@GameTest(template = EMPTY_STRUCTURE, batch = "kree_build", timeoutTicks = 400)
	public void warshipBuildsWhole(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		KreeWarshipPiece piece = build(helper, 0);
		try {
			AABB box = area(piece);
			for (ShieldGroup g : ShieldGroup.values()) {
				helper.assertTrue(shields(level, piece, g) >= 9, "a shield door for " + g + " (" + shields(level, piece, g) + ")");
			}
			helper.assertTrue(count(level, piece, s -> s.is(KreeBlocks.GENERATOR) && s.getValue(ShieldGeneratorBlock.GROUP) == ShieldGroup.ARMOURY) == 2, "two armoury generators");
			helper.assertTrue(count(level, piece, s -> s.is(KreeBlocks.GENERATOR) && s.getValue(ShieldGeneratorBlock.GROUP) == ShieldGroup.BRIDGE) == 3, "three bridge generators");
			for (BlockPos g : piece.worldAll(KreeWarshipBuilder.ARMOURY_GENERATORS)) {
				helper.assertTrue(level.getBlockState(g).is(KreeBlocks.GENERATOR), "armoury generator at " + g);
			}
			for (BlockPos g : piece.worldAll(KreeWarshipBuilder.BRIDGE_GENERATORS)) {
				helper.assertTrue(level.getBlockState(g).is(KreeBlocks.GENERATOR), "bridge generator at " + g);
			}
			BlockState console = level.getBlockState(piece.world(KreeWarshipBuilder.ENGINE_CONSOLE));
			helper.assertTrue(console.is(KreeBlocks.CONSOLE) && !console.getValue(PowerConsoleBlock.POWERED)
					&& console.getValue(PowerConsoleBlock.GROUP) == ShieldGroup.ENGINE, "a dead engine console");
			helper.assertTrue(count(level, piece, s -> s.is(KreeBlocks.TURRET)) == KreeWarshipBuilder.TURRETS.length, "every turret");
			helper.assertTrue(count(level, piece, s -> s.is(KreeBlocks.VENT)) >= 12, "a vented engine room");
			helper.assertTrue(level.getBlockState(piece.world(KreeWarshipBuilder.ENGINE_VENT)).is(KreeBlocks.VENT), "the engine vent");
			helper.assertTrue(level.getBlockState(piece.world(KreeWarshipBuilder.SHAFT_PLATE)).is(KreeBlocks.GRAVITY), "the gravity shaft");
			helper.assertTrue(GravityEmitterBlock.fieldHeight(level, piece.world(KreeWarshipBuilder.SHAFT_PLATE)) >= 8, "the shaft's field reaches up");
			helper.assertTrue(level.getBlockState(piece.world(KreeWarshipBuilder.CELL_BARREL)).is(Blocks.BARREL), "the cell locker");
			helper.assertTrue(count(level, piece, s -> s.is(KreeBlocks.VAULT_SEAL)) == 3, "three strongroom seals");
			helper.assertTrue(count(level, piece, s -> s.is(KreeBlocks.LOOSE_PANEL)) == 4, "the brig's loose panel");
			helper.assertTrue(level.getBlockState(piece.world(KreeWarshipBuilder.SECRET_CHEST)).is(Blocks.CHEST), "the secret chest");
			helper.assertTrue(count(level, piece, s -> s.is(Blocks.LECTERN)) >= 3, "the lecterns");
			List<KreeSoldier> crew = level.getEntitiesOfClass(KreeSoldier.class, box, Entity::isAlive);
			helper.assertTrue(crew.size() >= 15, "at least 15 soldiers (" + crew.size() + ")");
			helper.assertTrue(crew.stream().allMatch(m -> KreeShip.isCrew(m) && m.isPersistenceRequired()), "all persistent crew");
			helper.assertTrue(crew.stream().anyMatch(m -> m.role() == KreeSoldier.Role.RIFLE) && crew.stream().anyMatch(m -> m.role() == KreeSoldier.Role.SHIELD),
					"riflemen and shield troopers");
			List<KreeCommanderBoss> cmd = level.getEntitiesOfClass(KreeCommanderBoss.class, box, Entity::isAlive);
			helper.assertTrue(cmd.size() == 1 && piece.commanderHome().equals(cmd.get(0).home()), "one Commander bound to the bridge");
			helper.assertTrue(cmd.get(0).getMaxHealth() == (float) KreeCommanderBoss.MAX_HEALTH, "1100 health");
		} finally {
			clear(level, piece);
		}
		helper.succeed();
	}

	// ================================================================ the doors

	@GameTest(template = EMPTY_STRUCTURE, batch = "kree_doors", timeoutTicks = 400)
	public void generatorsConsoleAndCommanderDropTheDoors(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		KreeWarshipPiece piece = build(helper, 1);
		try {
			// armoury: one generator isn't enough, two are
			List<BlockPos> gens = piece.worldAll(KreeWarshipBuilder.ARMOURY_GENERATORS);
			ShieldGeneratorBlock.destroy(level, gens.get(0), level.getBlockState(gens.get(0)));
			helper.assertTrue(shields(level, piece, ShieldGroup.ARMOURY) > 0, "one generator down, the armoury door holds");
			ShieldGeneratorBlock.destroy(level, gens.get(1), level.getBlockState(gens.get(1)));
			helper.assertTrue(shields(level, piece, ShieldGroup.ARMOURY) == 0, "both down, the armoury door drops");
			helper.assertTrue(shields(level, piece, ShieldGroup.BRIDGE) > 0, "the bridge door is untouched");
			// engine: the console
			BlockPos console = piece.world(KreeWarshipBuilder.ENGINE_CONSOLE);
			PowerConsoleBlock.power(level, console, level.getBlockState(console));
			helper.assertTrue(level.getBlockState(console).getValue(PowerConsoleBlock.POWERED), "the console is online");
			helper.assertTrue(shields(level, piece, ShieldGroup.ENGINE) == 0, "the engine door drops");
			// bridge: three generators
			for (BlockPos g : piece.worldAll(KreeWarshipBuilder.BRIDGE_GENERATORS)) {
				ShieldGeneratorBlock.destroy(level, g, level.getBlockState(g));
			}
			helper.assertTrue(shields(level, piece, ShieldGroup.BRIDGE) == 0, "the bridge door drops");
			// the strongroom: only the Commander's death
			helper.assertTrue(shields(level, piece, ShieldGroup.VAULT) > 0, "the strongroom stays shut while he lives");
			KreeCommanderBoss boss = level.getEntitiesOfClass(KreeCommanderBoss.class, area(piece), Entity::isAlive).get(0);
			boss.kill();
			helper.assertTrue(shields(level, piece, ShieldGroup.VAULT) == 0, "his death drops the strongroom shield");
			helper.assertTrue(count(level, piece, s -> s.is(KreeBlocks.VAULT_SEAL)) == 0, "the seals are gone");
			for (BlockPos v : piece.worldAll(KreeWarshipBuilder.VAULTS)) {
				helper.assertFalse(level.getBlockState(v).isAir(), "a vault stands at " + v);
			}
		} finally {
			clear(level, piece);
		}
		helper.succeed();
	}

	// ================================================================ the traps

	@GameTest(template = EMPTY_STRUCTURE, batch = "kree_traps", timeoutTicks = 200)
	public void turretLocksOnAndFires(GameTestHelper helper) {
		BlockPos turret = new BlockPos(1, 2, 1);
		helper.setBlock(turret, KreeBlocks.TURRET.defaultBlockState());
		ServerPlayer p = survivor(helper, helper.absolutePos(new BlockPos(5, 1, 5)));
		int wait = PlasmaTurretBlockEntity.SCAN_TICKS + PlasmaTurretBlockEntity.CHARGE_TICKS + 20;
		helper.runAfterDelay(wait, () -> {
			try {
				PlasmaTurretBlockEntity be = (PlasmaTurretBlockEntity) helper.getBlockEntity(turret);
				helper.assertTrue(be.shotsFired >= 1, "the turret fired (" + be.shotsFired + ")");
			} finally {
				leave(helper, p);
			}
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "kree_traps")
	public void ventBurnsOnlyWhenVentingAndSparesCrew(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos vent = helper.absolutePos(new BlockPos(3, 1, 3));
		level.setBlock(vent, KreeBlocks.VENT.defaultBlockState(), 3);
		helper.assertTrue(ReactorVentBlock.stageAt(0) == ReactorVentBlock.Stage.IDLE, "phase 0 idles");
		helper.assertTrue(ReactorVentBlock.stageAt(ReactorVentBlock.CYCLE - ReactorVentBlock.VENT_TICKS - 1) == ReactorVentBlock.Stage.WARN, "warning before venting");
		helper.assertTrue(ReactorVentBlock.stageAt(ReactorVentBlock.CYCLE - 1) == ReactorVentBlock.Stage.VENT, "venting at the end of the cycle");
		BlockPos even = new BlockPos(0, 0, 0), odd = new BlockPos(1, 0, 0);
		helper.assertTrue(ReactorVentBlock.phase(even, 0) != ReactorVentBlock.phase(odd, 0), "neighbours take turns");
		Zombie z = helper.spawn(EntityType.ZOMBIE, new BlockPos(3, 2, 3));
		z.setNoAi(true);
		KreeSoldier crew = KreeGuards.spawn(level, KreeSoldier.Role.RIFLE, vent.above(), 0f, 4);
		crew.setNoAi(true);
		int hit = ReactorVentBlock.burn(level, vent);
		helper.assertTrue(hit == 1, "the plume burns the zombie, not the crew (" + hit + ")");
		helper.assertTrue(z.isOnFire(), "and sets it alight");
		crew.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "kree_traps")
	public void gravityEmitterLifts(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos plate = helper.absolutePos(new BlockPos(3, 1, 3));
		level.setBlock(plate, KreeBlocks.GRAVITY.defaultBlockState(), 3);
		Zombie z = helper.spawn(EntityType.ZOMBIE, new BlockPos(3, 2, 3));
		z.setNoAi(true);
		helper.assertTrue(GravityEmitterBlock.pulse(level, plate) == 1, "one in the field");
		helper.assertTrue(z.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION), "it floats");
		helper.succeed();
	}

	// ================================================================ the crew and the Commander

	@GameTest(template = EMPTY_STRUCTURE, batch = "kree_crew")
	public void shieldTrooperBlocksFrontalShots(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos at = helper.absolutePos(new BlockPos(3, 1, 3));
		KreeSoldier s = KreeGuards.spawn(level, KreeSoldier.Role.SHIELD, at, 0f, 4); // yaw 0 faces +z
		s.setNoAi(true);
		s.setYRot(0f);
		s.yBodyRot = 0f;
		float hp = s.getHealth();
		Arrow front = new Arrow(EntityType.ARROW, level);
		front.setPos(s.getX(), s.getY() + 1, s.getZ() + 3);
		DamageSource fromFront = level.damageSources().arrow(front, null);
		helper.assertFalse(s.hurt(fromFront, 6f), "a frontal arrow is blocked");
		helper.assertTrue(s.getHealth() == hp, "no damage taken");
		Arrow back = new Arrow(EntityType.ARROW, level);
		back.setPos(s.getX(), s.getY() + 1, s.getZ() - 3);
		helper.assertTrue(s.hurt(level.damageSources().arrow(back, null), 6f) && s.getHealth() < hp, "a shot from behind lands");
		s.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "kree_boss", timeoutTicks = 200)
	public void commanderBeamReportsAndThreatSwitches(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos home = helper.absolutePos(new BlockPos(2, 1, 2));
		KreeCommanderBoss boss = KreeEntityTypes.COMMANDER.create(level);
		boss.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0f, 0f);
		boss.setHome(home);
		level.addFreshEntity(boss);
		ServerPlayer a = survivor(helper, helper.absolutePos(new BlockPos(2, 1, 7)));
		ServerPlayer b = survivor(helper, helper.absolutePos(new BlockPos(5, 1, 6)));
		try {
			boss.awaken(level);
			boss.setTarget(a);
			boss.startMove(KreeCommanderBoss.MOVE_BEAM);
			boss.stepForTest(KreeCommanderBoss.BEAM_CHARGE + 3);
			helper.assertTrue(boss.beamLive(), "the beam is live after its charge");
			helper.assertTrue(BeamClash.reportedWithin(boss, 1), "the live beam reports itself to BeamClash");
			boss.stepForTest(KreeCommanderBoss.BEAM_TICKS);
			helper.assertFalse(boss.beamLive(), "the beam ends");
			// threat: whoever hurts him most takes his attention (invulnerable players are never victims)
			a.getAbilities().invulnerable = false;
			b.getAbilities().invulnerable = false;
			a.setHealth(a.getMaxHealth());
			boss.threat().add(a, 10f);
			helper.assertTrue(boss.threat().strongest() == a, "a leads");
			boss.threat().add(b, 40f);
			helper.assertTrue(boss.threat().strongest() == b, "b out-threats a");
		} finally {
			boss.discard();
			leave(helper, a);
			leave(helper, b);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "kree_boss")
	public void locatorAndStructureAreRegistered(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		var reg = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
		ResourceLocation id = ResourceLocation.fromNamespaceAndPath("projecthero", "kree_warship");
		helper.assertTrue(reg.containsKey(id), "the structure is registered");
		TagKey<Structure> tier4 = TagKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath("projecthero", "locator/tier4"));
		helper.assertTrue(reg.getHolderOrThrow(net.minecraft.resources.ResourceKey.create(Registries.STRUCTURE, id)).is(tier4), "it is in the Tier 4 locator tag");
		helper.succeed();
	}
}
