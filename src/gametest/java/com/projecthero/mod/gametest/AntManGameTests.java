package com.projecthero.mod.gametest;

import com.projecthero.mod.antman.AntMan;
import com.projecthero.mod.antman.AntManConfig;
import com.projecthero.mod.antman.AntManItems;
import com.projecthero.mod.antman.data.AntManState;
import com.projecthero.mod.hero.ReleaseGate;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "i want to add ant man to the mod as a secondary power, his suit would be created and you'd get the powers
 * while the suit is active"): the suit is a Secondary power. Wearing it grants the kit, H shrinks (Red), Shift+H grows into
 * Giant-Man (Blue, Scott bigger than Hank), and taking it off puts him back to full size with no kit. Ant-Man is held back,
 * so the tests open the gate. Mock players are not ticked by the server, so the tests drive {@link AntMan#tick} themselves.
 */
public class AntManGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(4.5, 2.0, 4.5));
		p.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
		return p;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void wearingTheSuitGrantsTheKitAndTakingItOffEndsIt(GameTestHelper helper) {
		ReleaseGate.forceForTests(true);
		try {
			ServerPlayer p = mock(helper);
			helper.assertFalse(AntMan.hasPower(p), "no suit: no kit");
			p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(AntManItems.HANK_SUIT));
			AntMan.tick(p);
			helper.assertTrue(AntMan.hasPower(p) && AntMan.ownsKeys(p), "Hank's suit on: the kit owns the keys");
			AntMan.setTanks(p, AntManConfig.TANK_MAX, AntManConfig.TANK_MAX);
			float red = AntMan.state(p).red;
			AntMan.toggleTiny(p);
			helper.assertTrue(AntMan.tiny(p), "H shrinks");
			helper.assertTrue(AntMan.state(p).red < red, "shrinking spends Red");
			AntManState s = AntMan.state(p);
			helper.assertTrue(Math.abs(AntMan.scaleAt(s, s.sizeStart + AntManConfig.RESIZE_TICKS) - (float) AntManConfig.TINY_SCALE) < 1.0e-4f,
					"the ease ends at the tiny scale");
			AntMan.toggleTiny(p);
			helper.assertTrue(AntMan.size(p) == AntManState.SIZE_NORMAL, "H again: back to full size");
			p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
			AntMan.tick(p);
			helper.assertFalse(AntMan.hasPower(p) || AntMan.ownsKeys(p), "suit off: no kit");
		} finally {
			ReleaseGate.forceForTests(null);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void scottsGiantManIsBiggerThanHanks(GameTestHelper helper) {
		float hank = AntMan.scaleOf(AntManState.SIZE_GIANT, AntManState.SUIT_HANK);
		float scott = AntMan.scaleOf(AntManState.SIZE_GIANT, AntManState.SUIT_SCOTT);
		helper.assertTrue(scott > hank && hank > 1f, "Giant-Man: Scott " + scott + " > Hank " + hank + " > 1");
		helper.assertTrue(AntMan.scaleOf(AntManState.SIZE_TINY, AntManState.SUIT_HANK) < 0.2f, "tiny is ant-sized");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theSuitIsGoneWhenTheGateIsClosed(GameTestHelper helper) {
		ReleaseGate.forceForTests(false);
		try {
			ServerPlayer p = mock(helper);
			p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(AntManItems.HANK_SUIT));
			AntMan.tick(p);
			helper.assertFalse(AntMan.hasPower(p), "a public install: the held-back suit grants nothing");
		} finally {
			ReleaseGate.forceForTests(null);
		}
		helper.succeed();
	}
	/** v0.18.11 round 6 (user: "make ant mans tiny form 1 pixel tall"): the scale attribute's floor no longer clamps the tiny form. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void tinyFormIsOnePixelTall(GameTestHelper helper) {
		var scale = (net.minecraft.world.entity.ai.attributes.RangedAttribute) net.minecraft.world.entity.ai.attributes.Attributes.SCALE.value();
		helper.assertTrue(scale.sanitizeValue(AntManConfig.TINY_SCALE) == AntManConfig.TINY_SCALE, "generic.scale keeps the 1 px tiny scale");
		double px = 1.8 * AntManConfig.TINY_SCALE * 16.0;
		helper.assertTrue(px > 0.9 && px < 1.1, "tiny is about one pixel tall, got " + px + " px");
		helper.succeed();
	}

	/** v0.18.11 round 3 (user: "it doesnt have shifted move variants for all keys"): every Giant-Man key and Shift key has its own move. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void giantManHasAMoveOnEveryKey(GameTestHelper helper) {
		java.util.Set<String> seen = new java.util.HashSet<>();
		for (com.projecthero.mod.hero.AbilitySlot slot : new com.projecthero.mod.hero.AbilitySlot[] { com.projecthero.mod.hero.AbilitySlot.SLOT_1,
				com.projecthero.mod.hero.AbilitySlot.SLOT_2, com.projecthero.mod.hero.AbilitySlot.SLOT_3, com.projecthero.mod.hero.AbilitySlot.SLOT_4,
				com.projecthero.mod.hero.AbilitySlot.SLOT_5, com.projecthero.mod.hero.AbilitySlot.SLOT_6 }) {
			String[] ids = com.projecthero.mod.antman.AntManAbilityManager.idsOf(slot, AntManState.SIZE_GIANT);
			helper.assertTrue(ids.length == 2 && ids[0] != null && ids[1] != null, slot + " has a plain and a Shift giant move");
			helper.assertTrue(seen.add(ids[0]) && seen.add(ids[1]), slot + ": no move on two keys (" + ids[0] + ", " + ids[1] + ")");
			helper.assertTrue(com.projecthero.mod.antman.AntManAbilityManager.maxCooldown(ids[0]) > 1
					&& com.projecthero.mod.antman.AntManAbilityManager.maxCooldown(ids[1]) > 1, slot + ": both have a cooldown");
		}
		helper.succeed();
	}
}
