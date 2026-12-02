package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManMark8;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.15.9 Sentry Mode (the Mark 8's C), developed on the Mark 7: C in the full suit leaves it standing as a sentry (the
 * real stacks move into it, the armour slots empty); right-click opens / closes it, Sneak + right-click cycles the modes;
 * stepping into the open suit equips it; in Defensive mode it closes around an owner at 4 hearts or less; every shot costs
 * energy and it stops at zero; and it saves / loads everything it carries.
 */
public class IronManSentryV0159GameTests implements FabricGameTest {
	private static final String SUIT = "mark_8"; // v0.15.9 merge: the real Mark 8 (developed on the Mark 7)
	private static final ArmorItem.Type[] ALL = {
			ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };

	private static void floor(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
	}

	private static ServerPlayer suitedTony(GameTestHelper helper, BlockPos rel, float energy, float integrity) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(rel));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		for (ArmorItem.Type t : ALL) {
			p.setItemSlot(IronManSuitUpManager.slotFor(t), new ItemStack(IronManItems.armor(SUIT, t)));
		}
		IronManEnergy.setEnergy(p, SUIT, energy);
		IronManEnergy.setIntegrity(p, SUIT, integrity);
		return p;
	}

	private static IronManSentryEntity deploy(GameTestHelper helper, ServerPlayer p) {
		// v0.17.7 (user-approved moveset): Sentry Mode is the Hulkbuster's Shift + hold C (C is the Mega-Beam / hold Reactor Overload)
		helper.assertTrue(com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.C_ID.equals(com.projecthero.mod.ironman.ability.IronManComicKit.kit(SUIT).key(6).tap().id()),
				"the Hulkbuster's C is the Mega-Beam / hold Overload");
		p.setShiftKeyDown(true);
		com.projecthero.mod.ironman.ability.era1.SentryShiftC.holdForTests(p, com.projecthero.mod.ironman.ability.era1.SentryShiftC.HB_CLIMB_HOLD_TICKS + 1); // v0.17.7 (user): the climb-out hold
		p.setShiftKeyDown(false);
		List<IronManSentryEntity> found = helper.getLevel().getEntities(IronManEntityTypes.SENTRY,
				new AABB(p.position(), p.position()).inflate(3), s -> p.getUUID().equals(s.ownerId()));
		helper.assertTrue(found.size() == 1, "C in the full suit deploys exactly one sentry (" + found.size() + ")");
		return found.get(0);
	}

	private static void moveOwner(GameTestHelper helper, ServerPlayer p, BlockPos rel) {
		Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(rel));
		p.teleportTo(at.x, at.y, at.z);
	}

	private static boolean slotsEmpty(ServerPlayer p) {
		for (ArmorItem.Type t : ALL) {
			if (!p.getItemBySlot(IronManSuitUpManager.slotFor(t)).isEmpty()) {
				return false;
			}
		}
		return true;
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void cDeploysASentryAndEmptiesTheArmourSlots(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = suitedTony(helper, new BlockPos(3, 2, 3), 3000f, 800f);
		IronManSentryEntity s = deploy(helper, p);
		helper.assertTrue(slotsEmpty(p), "every armour slot is empty -- the pieces left the player");
		helper.assertTrue(!IronManArmor.wearingAnyIronMan(p), "the player is out of the suit");
		helper.assertTrue(s.pieceCount() == 4, "the sentry carries all four pieces");
		for (int i = 0; i < 4; i++) {
			helper.assertTrue(s.stack(i).getItem() instanceof IronManArmorItem a && a.suitId().equals(SUIT)
					&& a.getType() == IronManSentryEntity.TYPES[i], "piece " + i + " is the right Mark 7 piece");
		}
		// v0.16.1: no suit energy -- the sentry's energy is the inert full shim; it carries the suit's integrity
		helper.assertTrue(s.energy() == IronManEnergy.FULL && Math.abs(s.integrity() - 800f) < 0.01f,
				"the sentry carries the suit's integrity (" + s.energy() + " / " + s.integrity() + ")");
		helper.assertTrue(s.isOpen() && s.phase() == IronManSentryEntity.PHASE_EJECT, "the back is open while the owner steps out");
		helper.assertTrue(s.mode() == IronManSentryEntity.REGULAR, "a first deploy starts in Regular mode");
		// a second C with nothing on does nothing
		IronManMark8.trigger(p, IronManSuits.byId(SUIT), IronManMark8.SENTRY, true);
		helper.assertTrue(helper.getLevel().getEntities(IronManEntityTypes.SENTRY, new AABB(p.position(), p.position()).inflate(6),
				e -> true).size() == 1, "no second sentry out of thin air");
		helper.succeedWhen(() -> {
			helper.assertTrue(s.phase() == IronManSentryEntity.PHASE_IDLE && !s.isOpen(), "the back closes after the owner steps out");
			s.discard();
		});
	}

	// (v0.17.7 (user): the Hulkbuster sentry is unpowered now -- rightClickOpensAndClosesAndSneakCyclesModes removed; see IronManHulkbusterMovesetGameTests.theEmptySuitStandsUnpoweredAndARightClickClimbsIn)

	// (v0.17.7 (user): the Hulkbuster sentry is unpowered now -- defensiveModeEquipsTheOwnerAtFourHearts removed; see IronManHulkbusterMovesetGameTests.theEmptySuitStandsUnpoweredAndARightClickClimbsIn)

	// (v0.17.7 (user): the Hulkbuster sentry is unpowered now -- sentryShootsAndNeverRunsDry removed; see IronManHulkbusterMovesetGameTests.theEmptySuitStandsUnpoweredAndARightClickClimbsIn)

	// (v0.17.7 (user): the Hulkbuster sentry is unpowered now -- defensivePrioritisesWhoeverHurtTheOwner removed; see IronManHulkbusterMovesetGameTests.theEmptySuitStandsUnpoweredAndARightClickClimbsIn)

	// (v0.17.7 (user): the Hulkbuster sentry is unpowered now -- saveLoadKeepsThePiecesModeAndOwner removed; see IronManHulkbusterMovesetGameTests.theEmptySuitStandsUnpoweredAndARightClickClimbsIn)

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void integrityRulesAndZeroIntegrityPowersDown(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = suitedTony(helper, new BlockPos(3, 2, 3), 3000f, 300f);
		IronManSentryEntity s = deploy(helper, p);
		helper.assertTrue(!s.hurt(helper.getLevel().damageSources().playerAttack(p), 50f), "the owner can't hurt their own suit");
		s.hurt(helper.getLevel().damageSources().generic(), 100f);
		helper.assertTrue(Math.abs(s.integrity() - 200f) < 0.01f, "a hit takes integrity 1:1 (" + s.integrity() + ")");
		helper.runAfterDelay(40, () -> {
			helper.assertTrue(Math.abs(s.integrity() - 200f) < 0.01f, "and it never repairs itself");
			s.hurt(helper.getLevel().damageSources().generic(), 1000f);
			helper.assertTrue(!s.isRemoved() && s.integrity() == 0f && !s.powered(), "at zero it powers down but stays standing");
			helper.assertTrue(s.pieceCount() == 4, "the suit is never destroyed");
			s.kill(); // /kill drops the pieces where it stands -- nothing lost
			List<net.minecraft.world.entity.item.ItemEntity> drops = helper.getLevel().getEntitiesOfClass(
					net.minecraft.world.entity.item.ItemEntity.class, new AABB(s.position(), s.position()).inflate(4),
					e -> e.getItem().getItem() instanceof IronManArmorItem);
			helper.assertTrue(s.isRemoved() && drops.size() == 4, "/kill drops all four pieces (" + drops.size() + ")");
			for (var e : drops) {
				e.discard();
			}
			helper.succeed();
		});
	}
}
