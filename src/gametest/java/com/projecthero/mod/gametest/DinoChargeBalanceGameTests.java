package com.projecthero.mod.gametest;

import com.projecthero.mod.armor.TransformArmourLock;
import com.projecthero.mod.dinocharge.Energem;
import com.projecthero.mod.dinocharge.RangerStats;
import com.projecthero.mod.dinocharge.Rangers;

import com.projecthero.mod.dinocharge.DinoCharge;
import com.projecthero.mod.dinocharge.RangerKits;
import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity;
import com.projecthero.mod.dinocharge.zord.MegazordEntity;
import com.projecthero.mod.dinocharge.zord.ZordCombat;
import com.projecthero.mod.dinocharge.zord.ZordEntity;
import com.projecthero.mod.dinocharge.zord.ZordMoves;
import com.projecthero.mod.hero.AbilitySlot;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * v0.18.7 Power Rangers balance (user: "The power rangers damage should be on par with miraculous and super soldier. [Zords] and
 * Megazord should probably be on par with the titan shifter ability. Power Rangers should have resistance 1 and diamond level Armour
 * when transformed and be unable to equip other armour"): the morph's 20 armour / 8 toughness and Resistance I coming and going, the
 * armour rule (slots, right-click, worn armour moved to the inventory), and the new damage numbers. Mock players aren't ticked, so the
 * armour rule is ticked by hand.
 */
public class DinoChargeBalanceGameTests implements FabricGameTest {
	private static boolean close(double a, double b) {
		return Math.abs(a - b) < 0.01;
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

	/**
	 * One instant move per Ranger lands its new number on an armourless golem (player damage doesn't scale with difficulty): Red's
	 * T-Rex Roar 12, Black's Chopper Cleave 15, Blue's Shield Bash 14, Green's Afterimage Slash 13, Pink's Drill Thrust 15.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void footMovesHitTheirNewNumbers(GameTestHelper helper) {
		Object[][] cases = { { Energem.RED_ENERGEM, AbilitySlot.SLOT_4, 12f }, { Energem.BLACK_ENERGEM, AbilitySlot.SLOT_2, 15f },
				{ Energem.BLUE_ENERGEM, AbilitySlot.SLOT_2, 14f }, { Energem.GREEN_ENERGEM, AbilitySlot.SLOT_4, 13f },
				{ Energem.PINK_ENERGEM, AbilitySlot.SLOT_2, 15f } };
		for (Object[] c : cases) {
			Energem k = (Energem) c[0];
			ServerPlayer p = DinoChargeGameTests.ranger(helper, k);
			IronGolem g = helper.spawn(EntityType.IRON_GOLEM, new BlockPos(2, 2, 4));
			g.setNoAi(true);
			float hp = g.getHealth();
			RangerKits.of(k).handle(p, (AbilitySlot) c[1], true, false);
			float dealt = hp - g.getHealth();
			helper.assertTrue(Math.abs(dealt - (Float) c[2]) < 0.05f, k + " " + c[1] + ": " + c[2] + ", got " + dealt);
			g.discard();
			Rangers.revoke(p);
			p.discard();
		}
		helper.succeed();
	}

	/** The new caps and the Zord Strike: 40 (Super Charge 50), a hit capped at 45 (56), bosses still 15% from the Zord Strike. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theZordStrikeAndCapsAreUp(GameTestHelper helper) {
		helper.assertTrue(ZordStrikeEntity.DAMAGE == 40f, "Zord Strike 40");
		helper.assertTrue(DinoCharge.MAX_HIT == 45f && DinoCharge.MAX_HIT_SUPER == 56f, "caps 45 / 56");
		helper.assertTrue(Math.abs(ZordStrikeEntity.DAMAGE * DinoCharge.SUPER_DAMAGE - 50f) < 0.01f && 50f <= DinoCharge.MAX_HIT_SUPER,
				"the Super Zord Strike's 50 fits under the Super cap");
		helper.succeed();
	}

	/** Zord bodies at Titan Shifter level; a Zord finisher and the Final Strike land their full numbers on a non-boss. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void zordsAreTitanSized(GameTestHelper helper) {
		helper.assertTrue(ZordEntity.maxHealthOf(ZordStrikeEntity.Kind.TREX) == 400 && ZordEntity.maxHealthOf(ZordStrikeEntity.Kind.STEGO) == 640
				&& ZordEntity.maxHealthOf(ZordStrikeEntity.Kind.TRICERA) == 480 && ZordEntity.maxHealthOf(ZordStrikeEntity.Kind.PARA) == 360
				&& ZordEntity.maxHealthOf(ZordStrikeEntity.Kind.RAPTOR) == 360, "the Titan bodies' health");
		helper.assertTrue(MegazordEntity.MAX_HEALTH == 1200.0, "the Megazord 1200");
		ServerPlayer p = DinoChargeGameTests.ranger(helper, Energem.RED_ENERGEM);
		Zombie z = helper.spawn(EntityType.ZOMBIE, new BlockPos(2, 2, 4));
		// v0.18.7 A tier (user: "put zords up to A tier like shazam and cyborg instead"): Super Stomp 40, Final Strike 48, and in
		// Super Charge they meet the caps exactly (50, 60)
		float finisher = ZordMoves.damage(ZordStrikeEntity.Kind.TREX, ZordMoves.FINISHER);
		helper.assertTrue(ZordCombat.scaled(p, z, finisher, ZordCombat.TIER_FINISHER) == 40f, "Super Stomp 40");
		helper.assertTrue(ZordCombat.scaled(p, z, ZordMoves.MZ_DAMAGE[ZordMoves.MZ_FINAL], ZordCombat.TIER_FINAL) == 48f, "Final Strike 48");
		helper.assertTrue(Math.abs(finisher * DinoCharge.SUPER_DAMAGE - ZordMoves.MAX_HIT) < 0.01f
				&& Math.abs(ZordMoves.MZ_DAMAGE[ZordMoves.MZ_FINAL] * DinoCharge.SUPER_DAMAGE - ZordMoves.MAX_HIT_FINAL) < 0.01f,
				"Super Charge lifts them to the caps, 50 and 60");
		helper.assertTrue(ZordMoves.damage(ZordStrikeEntity.Kind.RAPTOR, ZordMoves.R) == 19f && ZordMoves.MZ_DAMAGE[ZordMoves.MZ_SWORD] == 22f
				&& ZordMoves.BOSS_FRACTION == 0.08f, "A-tier moves and boss share");
		helper.succeed();
	}

	/** Morph: 20 armour, 8 toughness, Resistance I (no particles); power down: all of it gone. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theMorphIsDiamondArmourAndResistance(GameTestHelper helper) {
		ServerPlayer p = DinoChargeGameTests.ranger(helper, Energem.BLUE_ENERGEM);
		helper.assertTrue(close(p.getAttributeValue(Attributes.ARMOR), 20) && close(RangerStats.ARMOR, 20),
				"20 armour morphed, got " + p.getAttributeValue(Attributes.ARMOR));
		helper.assertTrue(close(p.getAttributeValue(Attributes.ARMOR_TOUGHNESS), 8), "8 toughness, got " + p.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
		MobEffectInstance res = p.getEffect(MobEffects.DAMAGE_RESISTANCE);
		helper.assertTrue(res != null && res.getAmplifier() == 0 && !res.isVisible(), "Resistance I, no particles");
		// the top-up keeps it going
		p.removeEffect(MobEffects.DAMAGE_RESISTANCE);
		p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 5, 0, true, false, true));
		RangerStats.reconcile(p);
		helper.assertTrue(p.getEffect(MobEffects.DAMAGE_RESISTANCE).getDuration() >= RangerStats.RESIST_TICKS - 1, "topped up when low");
		Rangers.detransform(p);
		helper.assertTrue(close(p.getAttributeValue(Attributes.ARMOR), 0) && close(p.getAttributeValue(Attributes.ARMOR_TOUGHNESS), 0),
				"powered down: no armour, got " + p.getAttributeValue(Attributes.ARMOR));
		helper.assertTrue(p.getEffect(MobEffects.DAMAGE_RESISTANCE) == null, "and no Resistance");
		// a Resistance from somewhere else (a potion, stronger or longer) is never taken away
		p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 2400, 0));
		RangerStats.reconcile(p);
		helper.assertTrue(p.getEffect(MobEffects.DAMAGE_RESISTANCE) != null, "a potion's Resistance stays");
		p.discard();
		helper.succeed();
	}

	/** Morphed, no armour goes on (slots, right-click); powered down it does. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void noArmourWhileMorphed(GameTestHelper helper) {
		ServerPlayer p = DinoChargeGameTests.ranger(helper, Energem.RED_ENERGEM);
		helper.assertTrue(TransformArmourLock.sources().stream().anyMatch(s -> s.id().equals("dino_charge")), "the Rangers feed the rule");
		TransformArmourLock.tick(p);
		helper.assertTrue(TransformArmourLock.refuses(p, new ItemStack(Items.DIAMOND_HELMET)), "the rule refuses a helmet");
		helper.assertFalse(armourSlot(p, EquipmentSlot.CHEST).mayPlace(new ItemStack(Items.NETHERITE_CHESTPLATE)), "the chest slot refuses it");
		helper.assertFalse(armourSlot(p, EquipmentSlot.LEGS).mayPlace(new ItemStack(Items.IRON_LEGGINGS)), "the legs slot refuses leggings");
		helper.assertTrue(armourSlot(p, EquipmentSlot.CHEST).mayPlace(new ItemStack(Items.ELYTRA)), "an elytra is fine");
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_HELMET));
		p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
		helper.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "right-clicking a helmet doesn't put it on");
		Rangers.detransform(p);
		TransformArmourLock.tick(p);
		helper.assertFalse(TransformArmourLock.refuses(p, new ItemStack(Items.DIAMOND_HELMET)), "powered down: allowed");
		p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
		helper.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET), "right-click puts it on");
		p.discard();
		helper.succeed();
	}

	/** Armour worn when morphing moves to the inventory, and goes back on after "Power down!". */
	@GameTest(template = EMPTY_STRUCTURE)
	public void wornArmourMovesOnMorph(GameTestHelper helper) {
		ServerPlayer p = DinoChargeGameTests.player(helper);
		helper.assertTrue(Rangers.grant(p, Energem.GREEN_ENERGEM), "granted");
		p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
		p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
		helper.assertTrue(TransformArmourLock.tick(p) == 0, "not morphed: it stays on");
		Rangers.transform(p);
		helper.assertTrue(TransformArmourLock.tick(p) == 2, "morphed: both pieces come off");
		helper.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && p.getItemBySlot(EquipmentSlot.FEET).isEmpty(), "nothing worn");
		helper.assertTrue(count(p, Items.DIAMOND_HELMET) == 1 && count(p, Items.IRON_BOOTS) == 1, "both in the inventory");
		long now = helper.getLevel().getGameTime();
		Rangers.edit(p, n -> n.formChangeAt = now - 200L);
		Rangers.detransform(p);
		for (int i = 0; i < 3; i++) {
			TransformArmourLock.tick(p);
		}
		helper.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET) && p.getItemBySlot(EquipmentSlot.FEET).is(Items.IRON_BOOTS),
				"powered down: they go back on");
		p.discard();
		helper.succeed();
	}
}
