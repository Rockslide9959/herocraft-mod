package com.projecthero.mod.gametest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.alarm.AlarmGuards;
import com.projecthero.mod.alarm.AlarmKeycards;
import com.projecthero.mod.alarm.AlarmMod;
import com.projecthero.mod.alarm.AlarmRoles;
import com.projecthero.mod.alarm.GuardRole;
import com.projecthero.mod.alarm.block.AlarmBlocks;
import com.projecthero.mod.alarm.block.AlarmLampBlock;
import com.projecthero.mod.alarm.block.BlastDoorBlock;
import com.projecthero.mod.alarm.block.LaserTripwireBlock;
import com.projecthero.mod.alarm.block.SecurityCameraBlock;
import com.projecthero.mod.hideout.HideoutEntityTypes;
import com.projecthero.mod.hideout.boss.ForgeOverseerBoss;
import com.projecthero.mod.hideout.boss.FrostGiantJarlBoss;
import com.projecthero.mod.hideout.boss.HideoutPhase;
import com.projecthero.mod.hideout.boss.HiveMotherBoss;
import com.projecthero.mod.hideout.boss.KingpinEnforcerBoss;
import com.projecthero.mod.hideout.boss.ParademonCommanderBoss;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

/**
 * Guards, keycards and the old alarm blocks after v0.18.7 removed the alarm: keycard doors (box-bound cards, old zone-id
 * cards, blank master cards), the guard roles (Shield-bearer, Captain aura, Medic), the old alarm blocks loading as inert
 * decoration, the old zone file being deleted, and every mini-boss's second phase. (Replaces the v0.17.7
 * {@code AlarmGameTests}.)
 */
public class GuardRoleGameTests implements FabricGameTest {
	/**
	 * A survival player (not {@code makeMockServerPlayerInLevel}: vanilla's mock player always answers {@code isCreative()}
	 * true, and guards, cameras and lasers ignore creative players). Invulnerable. Remove it with {@link #leave}.
	 */
	private static ServerPlayer mock(GameTestHelper helper, BlockPos rel) {
		ServerLevel level = helper.getLevel();
		net.minecraft.server.network.CommonListenerCookie cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
				new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "alarm-tester"), false);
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

	private static void leave(GameTestHelper helper, ServerPlayer p) {
		helper.getLevel().getServer().getPlayerList().remove(p);
	}

	private static Mob guard(GameTestHelper helper, BlockPos rel, float yaw, GuardRole role, boolean ai) {
		ServerLevel level = helper.getLevel();
		Mob m = EntityType.HUSK.create(level);
		BlockPos p = helper.absolutePos(rel);
		m.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0f);
		m.setYHeadRot(yaw);
		m.setYBodyRot(yaw);
		m.finalizeSpawn(level, level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null);
		m.setNoAi(!ai);
		AlarmGuards.makeGuard(m);
		if (role != null) {
			AlarmGuards.setRole(m, role);
		}
		level.addFreshEntity(m);
		return m;
	}

	// ---------------------------------------------------------------- keycards

	@GameTest(template = EMPTY_STRUCTURE, batch = "guard_keycard", timeoutTicks = 40)
	public void keycardOpensOnlyItsOwnPlacesDoor(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		helper.setBlock(new BlockPos(4, 2, 4), AlarmBlocks.BLAST_DOOR.defaultBlockState().setValue(BlastDoorBlock.LOCKED, true));
		helper.setBlock(new BlockPos(4, 3, 4), AlarmBlocks.BLAST_DOOR.defaultBlockState().setValue(BlastDoorBlock.LOCKED, true));
		BlockPos door = helper.absolutePos(new BlockPos(4, 2, 4));
		BoundingBox here = new BoundingBox(door.getX() - 6, door.getY() - 2, door.getZ() - 6, door.getX() + 6, door.getY() + 6, door.getZ() + 6);
		BoundingBox elsewhere = here.moved(200, 0, 0);
		ServerPlayer p = mock(helper, new BlockPos(4, 2, 2));
		try {
			AlarmKeycards.useOnDoor(level, door, AlarmKeycards.create("test", elsewhere), p);
			helper.assertTrue(level.getBlockState(door).getValue(BlastDoorBlock.LOCKED), "another place's keycard is refused");
			helper.assertTrue(AlarmKeycards.opens(new ItemStack(AlarmKeycards.KEYCARD), door), "a blank card opens any door");
			ItemStack legacy = new ItemStack(AlarmKeycards.KEYCARD);
			net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
			t.putLong("ZoneId", 42L);
			t.putInt("X", door.getX() + 30);
			t.putInt("Z", door.getZ());
			net.minecraft.world.item.component.CustomData.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, legacy, t);
			helper.assertTrue(AlarmKeycards.opens(legacy, door), "a v0.17.7 card opens doors near its place");
			helper.assertFalse(AlarmKeycards.opens(legacy, door.offset(200, 0, 0)), "... and not far away");
			AlarmKeycards.useOnDoor(level, door, AlarmKeycards.create("test", here), p);
			BlockState low = level.getBlockState(door);
			BlockState high = level.getBlockState(door.above());
			helper.assertTrue(!low.getValue(BlastDoorBlock.LOCKED) && low.getValue(BlastDoorBlock.OPEN), "the right keycard unlocks and opens it");
			helper.assertTrue(high.getValue(BlastDoorBlock.OPEN), "the whole connected door opens");
		} finally {
			leave(helper, p);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "guard_keycard_drop", timeoutTicks = 40)
	public void captainDropsACardForWhereHeStood(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Mob captain = guard(helper, new BlockPos(3, 2, 3), 0f, GuardRole.CAPTAIN, false);
		BlockPos at = captain.blockPosition();
		int before = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, captain.getBoundingBox().inflate(4),
				e -> e.getItem().is(AlarmKeycards.KEYCARD)).size();
		AlarmKeycards.captainDied(level, captain);
		AlarmKeycards.captainDied(level, captain); // once only
		List<net.minecraft.world.entity.item.ItemEntity> cards = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
				captain.getBoundingBox().inflate(4), e -> e.getItem().is(AlarmKeycards.KEYCARD));
		try {
			helper.assertTrue(cards.size() == before + 1, "exactly one keycard drops (" + (cards.size() - before) + ")");
			ItemStack card = cards.get(cards.size() - 1).getItem();
			helper.assertTrue(AlarmKeycards.opens(card, at.offset(10, 0, 10)), "it opens doors round his post");
			helper.assertFalse(AlarmKeycards.opens(card, at.offset(300, 0, 0)), "and nowhere else");
		} finally {
			cards.forEach(net.minecraft.world.entity.Entity::discard);
			captain.discard();
		}
		helper.succeed();
	}

	// ---------------------------------------------------------------- old worlds

	@GameTest(template = EMPTY_STRUCTURE, batch = "guard_old_blocks", timeoutTicks = 40)
	public void oldAlarmBlocksAreInertDecoration(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		helper.setBlock(new BlockPos(1, 2, 1), AlarmBlocks.PANEL.defaultBlockState());
		helper.setBlock(new BlockPos(2, 2, 1), AlarmBlocks.CAMERA.defaultBlockState().setValue(SecurityCameraBlock.FACING, Direction.SOUTH).setValue(SecurityCameraBlock.LIVE, true));
		helper.setBlock(new BlockPos(3, 2, 1), AlarmBlocks.LASER.defaultBlockState().setValue(LaserTripwireBlock.LIVE, true));
		helper.setBlock(new BlockPos(4, 2, 1), AlarmBlocks.LAMP.defaultBlockState().setValue(AlarmLampBlock.LIT, true));
		helper.setBlock(new BlockPos(5, 2, 1), AlarmBlocks.SPAWN_POINT.defaultBlockState());
		helper.setBlock(new BlockPos(1, 2, 5), AlarmBlocks.BLAST_DOOR.defaultBlockState().setValue(BlastDoorBlock.OPEN, false));
		helper.setBlock(new BlockPos(1, 3, 5), AlarmBlocks.BLAST_DOOR.defaultBlockState().setValue(BlastDoorBlock.OPEN, false));
		helper.runAfterDelay(4, () -> {
			helper.assertTrue(AlarmBlocks.PANEL.defaultBlockState().getDestroySpeed(level, BlockPos.ZERO) >= 0f, "the dead console can be broken");
			helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(1, 2, 1))).getLightEmission() == 0, "the dead console is dark");
			helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(3, 2, 1))).getLightEmission() == 0, "the laser is off");
			helper.assertFalse(AlarmBlocks.CAMERA.getTicker(level, AlarmBlocks.CAMERA.defaultBlockState(), AlarmBlocks.CAMERA_BE) != null,
					"the camera ticks nothing");
			BlockPos lamp = helper.absolutePos(new BlockPos(4, 2, 1));
			level.getBlockState(lamp).handleNeighborChanged(level, lamp, net.minecraft.world.level.block.Blocks.AIR, lamp.below(), false);
			helper.assertFalse(level.getBlockState(lamp).getValue(AlarmLampBlock.LIT), "an unpowered lamp goes dark");
			BlockPos sp = helper.absolutePos(new BlockPos(5, 2, 1));
			level.getBlockState(sp).randomTick(level, sp, level.random);
			helper.assertTrue(level.getBlockState(sp).isAir(), "an old wave spawn point turns to air");
			BlockPos door = helper.absolutePos(new BlockPos(1, 2, 5));
			helper.assertTrue(BlastDoorBlock.openAll(level, door), "an old world's shut unlocked door opens");
			helper.assertTrue(level.getBlockState(door.above()).getValue(BlastDoorBlock.OPEN), "... all of it");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "guard_old_zones", timeoutTicks = 20)
	public void oldZoneFileIsDeleted(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		try {
			Path root = level.getServer().getWorldPath(LevelResource.ROOT);
			Path file = DimensionType.getStorageFolder(level.dimension(), root).resolve("data").resolve(AlarmMod.OLD_ZONE_FILE);
			Files.createDirectories(file.getParent());
			Files.write(file, new byte[] { 0 });
			helper.assertTrue(AlarmMod.deleteOldZones(level), "the old zone file is removed");
			helper.assertFalse(Files.exists(file), "... and gone");
			helper.assertFalse(AlarmMod.deleteOldZones(level), "nothing to remove twice");
		} catch (java.io.IOException e) {
			helper.fail("io: " + e);
		}
		helper.succeed();
	}

	// ---------------------------------------------------------------- roles

	@GameTest(template = EMPTY_STRUCTURE, batch = "guard_roles", timeoutTicks = 40)
	public void shieldCaptainAndMedicRoles(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Mob shield = guard(helper, new BlockPos(4, 2, 4), 0f, GuardRole.SHIELD, false); // faces +z
		ServerPlayer front = mock(helper, new BlockPos(4, 2, 7));
		ServerPlayer back = mock(helper, new BlockPos(4, 2, 1));
		Mob captain = guard(helper, new BlockPos(1, 2, 1), 0f, GuardRole.CAPTAIN, false);
		Mob near = guard(helper, new BlockPos(2, 2, 1), 0f, null, false);
		Mob medic = guard(helper, new BlockPos(7, 2, 1), 0f, GuardRole.MEDIC, false);
		try {
			helper.assertTrue(AlarmGuards.shieldUp(shield), "the Shield-bearer holds a shield");
			float f = AlarmRoles.modifyIncoming(shield, level.damageSources().playerAttack(front), 6f);
			float b = AlarmRoles.modifyIncoming(shield, level.damageSources().playerAttack(back), 6f);
			helper.assertTrue(Math.abs(f - 6f * AlarmRoles.SHIELD_FACTOR) < 1.0e-4f, "70% blocked from the front (" + f + ")");
			helper.assertTrue(Math.abs(b - 6f) < 1.0e-4f, "nothing blocked from behind (" + b + ")");
			front.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
			AlarmRoles.modifyIncoming(shield, level.damageSources().playerAttack(front), 6f);
			helper.assertFalse(AlarmGuards.shieldUp(shield), "an axe knocks the shield away");
			helper.assertTrue(Math.abs(AlarmRoles.modifyIncoming(shield, level.damageSources().playerAttack(front), 6f) - 6f) < 1.0e-4f,
					"no shield, no block");
			float boosted = AlarmRoles.modifyIncoming(back, level.damageSources().mobAttack(near), 5f);
			helper.assertTrue(Math.abs(boosted - 5f * AlarmRoles.CAPTAIN_BONUS) < 1.0e-4f, "a guard by the Captain hits 20% harder (" + boosted + ")");
			helper.assertTrue(captain.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET), "the Captain wears gold");
			captain.discard();
			float plain = AlarmRoles.modifyIncoming(back, level.damageSources().mobAttack(near), 5f);
			helper.assertTrue(Math.abs(plain - 5f) < 1.0e-4f, "no living Captain, no aura (" + plain + ")");
			near.setHealth(4f);
			Mob healed = AlarmRoles.heal(level, medic);
			helper.assertTrue(healed == near && Math.abs(near.getHealth() - (4f + AlarmRoles.MEDIC_HEAL)) < 1.0e-3f, "the Medic heals the most-hurt guard by "
					+ AlarmRoles.MEDIC_HEAL);
		} finally {
			for (Mob m : new Mob[] { shield, captain, near, medic }) {
				m.discard();
			}
			leave(helper, front);
			leave(helper, back);
		}
		helper.succeed();
	}

	// ---------------------------------------------------------------- mini-boss second phases

	@GameTest(template = EMPTY_STRUCTURE, batch = "guard_boss_phases", timeoutTicks = 60)
	public void everyMiniBossHasASecondPhase(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer p = mock(helper, new BlockPos(4, 2, 1));
		List<Mob> bosses = new ArrayList<>();
		try {
			int i = 0;
			for (EntityType<? extends Mob> type : HideoutEntityTypes.bosses()) {
				Mob boss = type.create(level);
				BlockPos at = helper.absolutePos(new BlockPos(4 + i * 12, 2, 6));
				boss.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180f, 0f);
				level.addFreshEntity(boss);
				bosses.add(boss);
				boss.setTarget(p);
				HideoutPhase phase = phaseOf(boss);
				helper.assertTrue(phase != null, type + ": has a phase");
				helper.assertFalse(phase.active(), type + ": not at full health");
				phase.enter(level);
				helper.assertTrue(phase.active(), type + ": enters phase 2");
				helper.assertTrue(((com.projecthero.mod.hideout.HideoutBoss) boss).hideoutLink().bar().getColor() == BossEvent.BossBarColor.RED,
						type + ": the bar turns red");
				if (boss instanceof KingpinEnforcerBoss k) {
					k.startRush();
					helper.assertTrue(k.rushesLeftForTest() == 3, "the Enforcer starts a three-charge Bull Rush");
				} else {
					helper.assertTrue(phase.startAttack(level) > 0, type + ": the phase attack places telegraphed strikes");
				}
				i++;
			}
		} finally {
			for (Mob b : bosses) {
				b.discard();
			}
			for (Mob m : level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(helper.absolutePos(BlockPos.ZERO)).inflate(80), AlarmGuards::isGuard)) {
				m.discard();
			}
			leave(helper, p);
		}
		helper.succeed();
	}

	private static HideoutPhase phaseOf(Mob boss) {
		if (boss instanceof KingpinEnforcerBoss b) {
			return b.phase();
		}
		if (boss instanceof ForgeOverseerBoss b) {
			return b.phase();
		}
		if (boss instanceof ParademonCommanderBoss b) {
			return b.phase();
		}
		if (boss instanceof HiveMotherBoss b) {
			return b.phase();
		}
		if (boss instanceof FrostGiantJarlBoss b) {
			return b.phase();
		}
		if (boss instanceof com.projecthero.mod.hideout.HideoutBoss b) {
			return b.phase(); // v0.17.7: the three new mini-bosses
		}
		return null;
	}
}
