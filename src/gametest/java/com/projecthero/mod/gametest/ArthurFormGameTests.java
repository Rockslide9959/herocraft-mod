package com.projecthero.mod.gametest;

import com.projecthero.mod.armor.TransformArmourLock;
import com.projecthero.mod.arthur.Arthur;
import com.projecthero.mod.arthur.ArthurConfig;
import com.projecthero.mod.arthur.data.ArthurAttachments;
import com.projecthero.mod.arthur.data.ArthurState;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 (user: "Make it so that the player transforms into their Arthur Pendragon mode by pressing H. In this mode they should have
 * diamond level Armour naturally and 80% damage shrug. Equipping the armour shouldnt add any armour value or damage resistance. When in
 * the Arthur form players shouldnt be able to equip armour if the Arthur uniform is turned on"): H in and out of the form, the form's
 * 20 armour / 8 toughness coming and going with it, the 80% shrug (step sizes, a hit that skips armour so the difficulty and armour
 * maths don't blur it), the N uniform adding nothing, and the armour rule only with the uniform on. Mock players aren't ticked, so the
 * tests call the pieces directly.
 */
public class ArthurFormGameTests implements FabricGameTest {
	private static ServerPlayer arthur(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(2, 2.0, 2));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		try { // a fresh mock player is spawn-protected
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		p.getInventory().clearContent();
		helper.assertTrue(Arthur.grant(p), "the grant works");
		settle(p);
		return p;
	}

	/** Lets the transform that is playing finish (H is refused mid-change). */
	private static void settle(ServerPlayer p) {
		ArthurState n = Arthur.state(p).copy();
		n.formChangeAt = 0L;
		p.setAttached(ArthurAttachments.STATE, n);
	}

	private static boolean close(double a, double b) {
		return Math.abs(a - b) < 0.01;
	}

	private static double armour(ServerPlayer p) {
		return p.getAttributeValue(Attributes.ARMOR);
	}

	private static double toughness(ServerPlayer p) {
		return p.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
	}

	private static Slot armourSlot(ServerPlayer p, EquipmentSlot slot) {
		return p.inventoryMenu.getSlot(8 - slot.getIndex());
	}

	private static int count(ServerPlayer p, net.minecraft.world.item.Item item) {
		int n = 0;
		for (ItemStack s : p.getInventory().items) {
			if (s.is(item)) {
				n += s.getCount();
			}
		}
		return n;
	}

	/** H: in the form from the grant, out with H, back in with H; the diamond armour comes and goes with it. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void hTogglesTheFormAndItsDiamondArmour(GameTestHelper helper) {
		ServerPlayer p = arthur(helper);
		helper.assertTrue(Arthur.inForm(p), "the grant puts him in the form");
		helper.assertTrue(close(armour(p), ArthurConfig.FORM_ARMOUR) && close(armour(p), 20), "20 armour in the form, got " + armour(p));
		helper.assertTrue(close(toughness(p), ArthurConfig.FORM_TOUGHNESS) && close(toughness(p), 8), "8 toughness in the form, got " + toughness(p));
		helper.assertTrue(Arthur.toggleForm(p), "H changes him back");
		helper.assertFalse(Arthur.inForm(p), "out of the form");
		helper.assertTrue(close(armour(p), 0) && close(toughness(p), 0), "no armour of his own out of it, got " + armour(p) + " / " + toughness(p));
		helper.assertFalse(Arthur.toggleForm(p), "H is refused while the change plays");
		settle(p);
		helper.assertTrue(Arthur.toggleForm(p) && Arthur.inForm(p), "H again: back in the form");
		helper.assertTrue(close(armour(p), 20) && close(toughness(p), 8), "the armour is back");
		// revoking takes it away
		Arthur.revoke(p);
		helper.assertTrue(close(armour(p), 0) && close(toughness(p), 0), "revoked: nothing left");
		p.discard();
		helper.succeed();
	}

	/** The 80% shrug: a 20 hit lands as 4 in the form (once, not twice), 17 out of it (the old 15%). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theFormShrugsOffEightyPercent(GameTestHelper helper) {
		ServerPlayer p = arthur(helper);
		// starve skips armour and doesn't scale with difficulty, so only the shrug shows
		p.setHealth(p.getMaxHealth());
		float before = p.getHealth();
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().starve(), 20f);
		float inForm = before - p.getHealth();
		helper.assertTrue(Math.abs(inForm - 4f) < 0.05f, "in the form a 20 hit lands as 4, took " + inForm);
		Arthur.toggleForm(p);
		settle(p);
		p.setHealth(p.getMaxHealth());
		before = p.getHealth();
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().starve(), 20f);
		float outOfForm = before - p.getHealth();
		helper.assertTrue(Math.abs(outOfForm - 17f) < 0.05f, "out of it 15% off: 17, took " + outOfForm);
		helper.assertTrue(Math.abs(inForm / outOfForm - (0.2f / 0.85f)) < 0.01f, "the ratio is the shrug's");
		p.discard();
		helper.succeed();
	}

	/** N: the uniform on or off never changes his armour; real armour worn with it off adds as usual. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theUniformAddsNoArmour(GameTestHelper helper) {
		ServerPlayer p = arthur(helper);
		helper.assertTrue(Arthur.uniformOn(p) && Arthur.uniformShows(p), "the uniform is on by default");
		double on = armour(p), onT = toughness(p);
		helper.assertTrue(Arthur.setUniform(p, false), "N: off");
		helper.assertTrue(close(armour(p), on) && close(toughness(p), onT), "off: the same armour (" + armour(p) + ")");
		helper.assertTrue(Arthur.setUniform(p, true), "N: on");
		helper.assertTrue(close(armour(p), 20) && close(toughness(p), 8), "on: still just the form's 20 / 8");
		Arthur.toggleForm(p);
		settle(p);
		helper.assertTrue(close(armour(p), 0), "out of the form with the uniform on: 0");
		helper.assertFalse(Arthur.uniformShows(p), "and it isn't shown out of the form");
		// in the form with the uniform off, a diamond chestplate adds its own 8 on top
		Arthur.toggleForm(p);
		settle(p);
		Arthur.setUniform(p, false);
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
		helper.assertTrue(TransformArmourLock.tick(p) == 0, "with the uniform off nothing comes off");
		helper.assertTrue(p.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE), "the chestplate stays on");
		// (a worn piece's own 8 is added on the entity's tick, which mock players don't get; the form's share stays exactly 20)
		var mod = p.getAttribute(Attributes.ARMOR).getModifier(Arthur.ARMOUR_ID);
		helper.assertTrue(mod != null && close(mod.amount(), 20), "the form's own modifier is still 20");
		p.discard();
		helper.succeed();
	}

	/** In the form with the uniform on no armour goes on (slot, right-click); with it off, or out of the form, it does. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void noArmourWithTheUniformOn(GameTestHelper helper) {
		ServerPlayer p = arthur(helper);
		helper.assertTrue(TransformArmourLock.sources().stream().anyMatch(s -> s.id().equals("arthur")), "Arthur feeds the rule");
		TransformArmourLock.tick(p);
		helper.assertTrue(TransformArmourLock.refuses(p, new ItemStack(Items.DIAMOND_HELMET)), "the rule refuses a helmet");
		helper.assertFalse(armourSlot(p, EquipmentSlot.CHEST).mayPlace(new ItemStack(Items.IRON_CHESTPLATE)), "the chest slot refuses it");
		helper.assertFalse(armourSlot(p, EquipmentSlot.FEET).mayPlace(new ItemStack(Items.DIAMOND_BOOTS)), "the boots slot refuses boots");
		helper.assertTrue(armourSlot(p, EquipmentSlot.CHEST).mayPlace(new ItemStack(Items.ELYTRA)), "an elytra is fine");
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_HELMET));
		p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
		helper.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "right-clicking a helmet doesn't put it on");
		// N: the uniform off -- armour goes on as usual
		Arthur.setUniform(p, false);
		TransformArmourLock.tick(p);
		helper.assertFalse(TransformArmourLock.refuses(p, new ItemStack(Items.DIAMOND_HELMET)), "uniform off: allowed");
		helper.assertTrue(armourSlot(p, EquipmentSlot.CHEST).mayPlace(new ItemStack(Items.IRON_CHESTPLATE)), "the chest slot takes it");
		p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
		helper.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET), "right-click puts it on");
		// out of the form with the uniform on: allowed too
		p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		Arthur.setUniform(p, true);
		Arthur.toggleForm(p);
		settle(p);
		TransformArmourLock.tick(p);
		helper.assertFalse(TransformArmourLock.refuses(p, new ItemStack(Items.DIAMOND_HELMET)), "out of the form: allowed");
		p.discard();
		helper.succeed();
	}

	/** Armour worn when the uniform goes on moves to the inventory, and back on when it goes off. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void wornArmourComesOffWhenTheUniformGoesOn(GameTestHelper helper) {
		ServerPlayer p = arthur(helper);
		Arthur.setUniform(p, false);
		TransformArmourLock.tick(p);
		p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
		helper.assertTrue(TransformArmourLock.tick(p) == 0, "worn with the uniform off");
		Arthur.setUniform(p, true);
		helper.assertTrue(TransformArmourLock.tick(p) == 2, "the uniform on: both pieces come off");
		helper.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && p.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "nothing worn");
		helper.assertTrue(count(p, Items.DIAMOND_HELMET) == 1 && count(p, Items.IRON_CHESTPLATE) == 1, "both in the inventory");
		helper.assertTrue(close(armour(p), 20), "just the form's armour left");
		Arthur.setUniform(p, false);
		TransformArmourLock.tick(p);
		helper.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET) && p.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE),
				"the uniform off: they go back on");
		helper.assertTrue(count(p, Items.DIAMOND_HELMET) == 0 && count(p, Items.IRON_CHESTPLATE) == 0, "no copies left behind");
		p.discard();
		helper.succeed();
	}
}
