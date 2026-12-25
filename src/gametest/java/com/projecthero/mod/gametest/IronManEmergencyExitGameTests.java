package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;

import java.util.List;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManDamage;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManSuitTicker;
import com.projecthero.mod.ironman.ability.era1.EraOneEject;
import com.projecthero.mod.ironman.crate.StandingSuitEntity;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EmergencyExit;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** v0.18.11, the emergency exit: a worn suit at 0 integrity throws its wearer clear, once, and all four pieces are always somewhere. */
public class IronManEmergencyExitGameTests implements FabricGameTest {
	/** The hit that breaks it, then the suit's next tick. */
	private static void breakSuit(GameTestHelper h, ServerPlayer p, String suit) {
		IronManEnergy.setIntegrity(p, suit, 3f);
		h.assertTrue(IronManDamage.wearHull(p, h.getLevel().damageSources().generic(), 10f) == 3f, "the hit takes the last of it");
		h.assertTrue(IronManArmor.wearingAnyIronMan(p), "nothing leaves the body inside the hit itself");
		IronManSuitTicker.tick(p);
	}

	private static int carried(ServerPlayer p) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			n += p.getInventory().getItem(i).getItem() instanceof IronManArmorItem ? 1 : 0;
		}
		return n;
	}

	private static List<IronManSentryEntity> wrecks(GameTestHelper h, ServerPlayer p) {
		return h.getLevel().getEntitiesOfClass(IronManSentryEntity.class, p.getBoundingBox().inflate(16), s -> s.isOwner(p));
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void aSentrySuitIsLeftAsAWreckAndIronGetsItGoing(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		breakSuit(h, p, EraThree.SENTINEL);
		h.assertFalse(IronManArmor.wearingAnyIronMan(p), "out of it");
		h.assertTrue(EraOneEject.launched(p) && p.getDeltaMovement().y > 0.3 && p.getDeltaMovement().horizontalDistance() > 0.5, "thrown clear, safe from the fall");
		h.assertFalse(p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) || p.hasEffect(MobEffects.WEAKNESS), "no dead weight");
		h.assertTrue(wrecks(h, p).size() == 1 && carried(p) == 0, "one wreck, nothing doubled");
		IronManSentryEntity s = wrecks(h, p).get(0);
		h.assertTrue(s.wrecked() && s.isOpen() && s.pieceCount() == 4 && s.integrity() == 0f, "on its knees, open, whole");
		IronManSuitTicker.tick(p);
		h.assertTrue(wrecks(h, p).size() == 1, "once");
		h.assertFalse(s.recall(p) || s.use(p, false), "it can't be put on");
		h.runAfterDelay(20, () -> {
			h.assertTrue(s.ironRepair(p, new ItemStack(Items.IRON_INGOT)) && s.integrity() == StandingSuitEntity.INGOT_REPAIR, "an ingot is 100");
			h.assertFalse(s.ironRepair(p, new ItemStack(Items.IRON_INGOT)), "after that it is a platform's job");
			h.succeedWhen(() -> {
				h.assertFalse(s.wrecked() || s.isOpen() || s.broken(), "shut and standing");
				s.discard();
				leave(h, p);
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sneakingPacksTheWreckAndCRefusesIt(GameTestHelper h) {
		ServerPlayer p = suited(h, "mark_vii");
		breakSuit(h, p, "mark_vii");
		IronManSentryEntity s = wrecks(h, p).get(0);
		h.assertTrue(s.use(p, true) && s.isRemoved() && carried(p) == 4, "packed up, all four");
		h.assertFalse(IronManSuitUpManager.quickEquip(p, "mark_vii") || IronManSuitUpManager.beginSuitUp(p, "mark_vii", true), "a broken suit won't go on");
		h.assertTrue(carried(p) == 4 && !IronManArmor.wearingAnyIronMan(p), "and stays in the pack");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void overLavaItGoesInThePack(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.STARBOUND);
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.LAVA);
			}
		}
		p.setPos(p.getX(), h.absolutePos(new BlockPos(0, 4, 0)).getY(), p.getZ());
		breakSuit(h, p, EraThree.STARBOUND);
		h.assertTrue(wrecks(h, p).isEmpty() && carried(p) == 4 && !IronManArmor.wearingAnyIronMan(p), "all four in the pack, not " + carried(p) + " and " + wrecks(h, p).size() + " wrecks at " + p.position() + " over " + h.getLevel().getBlockState(h.absolutePos(new BlockPos(3, 1, 3))));
		h.assertTrue(EraOneEject.launched(p), "and thrown clear all the same");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void anOlderSuitUsesItsOwnEject(GameTestHelper h) {
		ServerPlayer p = suited(h, "mark_1");
		breakSuit(h, p, "mark_1");
		var stands = h.getLevel().getEntitiesOfClass(StandingSuitEntity.class, p.getBoundingBox().inflate(8));
		h.assertTrue(stands.size() == 1 && !IronManArmor.wearingAnyIronMan(p) && carried(p) == 0, "the Mk I is left standing");
		h.assertFalse(stands.get(0).beginEntry(p), "and can't be climbed into at 0");
		stands.get(0).discard();
		p.getInventory().clearContent();
		EraThreeTestKit.wear(p, "mark_iii");
		breakSuit(h, p, "mark_iii");
		boolean cased = false;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			cased |= p.getInventory().getItem(i).getItem() instanceof com.projecthero.mod.ironman.item.StarkAttacheItem;
		}
		h.assertTrue(cased && !IronManArmor.wearingAnyIronMan(p) && EraOneEject.launched(p), "the Mk III folds into its case");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aBrokenSuitPutOnAnotherWayComesOffAndADeadWearerStaysPut(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.WRAITH);
		p.getInventory().clearContent();
		for (var t : net.minecraft.world.item.ArmorItem.Type.values()) {
			if (t.getSlot().isArmor() && t != net.minecraft.world.item.ArmorItem.Type.BODY) {
				p.setItemSlot(t.getSlot(), new ItemStack(IronManItems.armor(EraThree.WRAITH, t)));
			}
		}
		IronManEnergy.setIntegrity(p, EraThree.WRAITH, 0f);
		IronManSuitTicker.tick(p);
		h.assertTrue(IronManArmor.wearingFullSuit(p, EraThree.WRAITH), "a moment's grace (a Gantry floor repairs it)");
		h.runAfterDelay(EmergencyExit.SHED_TICKS + 5, () -> {
			IronManSuitTicker.tick(p);
			h.assertTrue(carried(p) == 4 && !IronManArmor.wearingAnyIronMan(p) && wrecks(h, p).isEmpty(), "into the pack, no throw, no wreck");
			ServerPlayer q = suited(h, EraThree.WRAITH);
			IronManEnergy.setIntegrity(q, EraThree.WRAITH, 3f);
			IronManDamage.wearHull(q, h.getLevel().damageSources().generic(), 10f);
			q.setHealth(0f);
			IronManSuitTicker.tick(q);
			h.assertTrue(IronManArmor.wearingFullSuit(q, EraThree.WRAITH), "no extra life: the dead drop it like any armour");
			leave(h, q);
			leave(h, p);
			h.succeed();
		});
	}
}
