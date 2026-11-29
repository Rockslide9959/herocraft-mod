package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.item.ModDataComponents;
import com.projecthero.mod.ironman.IronManDamage;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.IronManPassives;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.ui.IronManComicText;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/**
 * v0.17.7 (user, Era I armour): the Mk I ({@code mark_1}), Mk II ({@code mark_1_v2}) and Mk III ({@code mark_iii}) are
 * diamond armour (20 armour / 8 toughness) + Resistance I while the whole suit is on; they absorb nothing -- the wearer
 * takes every hit normally and the suit's integrity (4000 / 4500 / 5000) drops by exactly the final damage taken. Every
 * other suit keeps its absorb share.
 */
public class IronManEraOneArmourGameTests implements FabricGameTest {
	private static final String[] MIRROR = { "mark_1", "mark_1_v2", "mark_iii" };
	private static final float[] POOLS = { 4000f, 4500f, 5000f };
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };

	private static ServerPlayer tony(GameTestHelper h, String suit) {
		h.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		p.removeAllEffects();
		BlockPos at = h.absolutePos(new BlockPos(1, 1, 3));
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(suit, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, suit);
		IronManEnergy.setIntegrity(p, suit, IronManEnergy.maxIntegrity(suit));
		return p;
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	private static DamageSource zombieHit(GameTestHelper h) {
		Zombie z = h.spawn(EntityType.ZOMBIE, new BlockPos(5, 1, 5));
		z.setNoAi(true);
		return h.getLevel().damageSources().mobAttack(z);
	}

	// ------------------------------------------------------------------ stats

	@GameTest(template = EMPTY_STRUCTURE)
	public void eraOneArmourIsDiamondWithTheNewPools(GameTestHelper h) {
		for (int i = 0; i < MIRROR.length; i++) {
			IronManSuit s = IronManSuits.byId(MIRROR[i]);
			h.assertTrue(s.mirrorsDamage() && s.absorbShare() == 0f, MIRROR[i] + " absorbs nothing");
			h.assertTrue(s.maxIntegrity() == POOLS[i] && IronManEnergy.maxIntegrity(MIRROR[i]) == POOLS[i],
					MIRROR[i] + " max integrity " + POOLS[i] + ", got " + s.maxIntegrity());
			int[] total = IronManComicText.armourTotals(s);
			h.assertTrue(total[0] == 20 && total[1] == 8, MIRROR[i] + " = diamond (20 armour / 8 toughness), got " + total[0] + " / " + total[1]);
			int[] diamond = { 3, 8, 6, 3 };
			for (int k = 0; k < 4; k++) {
				IronManArmorItem a = s.armor(TYPES[k]);
				h.assertTrue(a.getDefense() == diamond[k] && a.getToughness() == 2f, MIRROR[i] + " " + TYPES[k].getName() + " is a diamond piece");
			}
			h.assertTrue(s.resistanceAmplifier() == 0, MIRROR[i] + " gives Resistance I");
			h.assertTrue(IronManEnergy.platformIntegrityPerSecond(s) == IronManEnergy.MIRROR_SUIT_REPAIR_PER_SECOND,
					MIRROR[i] + " repairs 25/s at the Gantry");
		}
		// the other suits keep the absorb model
		h.assertTrue(!IronManSuits.MARK_4.mirrorsDamage() && IronManSuits.MARK_4.absorbShare() == 0.40f
				&& IronManSuits.MARK_4.maxIntegrity() == 1600f, "the Mk IV is unchanged");
		h.assertTrue(!IronManSuits.MARK_2.mirrorsDamage() && IronManSuits.MARK_2.absorbShare() == 0.30f
				&& IronManSuits.MARK_2.maxIntegrity() == 1000f, "the Mk VI (mark_2) is unchanged");
		h.assertTrue(IronManEnergy.platformIntegrityPerSecond(IronManSuits.MARK_4) == 5f, "other suits still repair 5/s");
		h.succeed();
	}

	// ------------------------------------------------------------------ Resistance I

	@GameTest(template = EMPTY_STRUCTURE)
	public void resistanceOneWhileTheWholeSuitIsWornAndGoneAfter(GameTestHelper h) {
		for (String id : MIRROR) {
			ServerPlayer p = tony(h, id);
			IronManPassives.tick(p);
			MobEffectInstance res = p.getEffect(MobEffects.DAMAGE_RESISTANCE);
			h.assertTrue(res != null && res.getAmplifier() == 0 && res.isInfiniteDuration(), id + ": Resistance I (infinite) while worn");
			IronManPassives.tick(p);
			h.assertTrue(p.getEffect(MobEffects.DAMAGE_RESISTANCE) != null, id + ": still there next tick");
			p.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
			IronManPassives.tick(p);
			h.assertTrue(p.getEffect(MobEffects.DAMAGE_RESISTANCE) == null, id + ": gone once a piece comes off");
			leave(h, p);
		}
		// a stronger Resistance potion is left alone, on and after
		ServerPlayer p = tony(h, "mark_1");
		p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 600, 1));
		IronManPassives.tick(p);
		h.assertTrue(p.getEffect(MobEffects.DAMAGE_RESISTANCE).getAmplifier() == 1, "Resistance II potion kept while worn");
		for (EquipmentSlot slot : SLOTS) {
			p.setItemSlot(slot, ItemStack.EMPTY);
		}
		IronManPassives.tick(p);
		MobEffectInstance potion = p.getEffect(MobEffects.DAMAGE_RESISTANCE);
		h.assertTrue(potion != null && potion.getAmplifier() == 1 && !potion.isInfiniteDuration(), "and kept after the suit comes off");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ damage -> integrity

	@GameTest(template = EMPTY_STRUCTURE)
	public void integrityDropsByExactlyTheDamageTaken(GameTestHelper h) {
		DamageSource hit = zombieHit(h);
		for (int i = 0; i < MIRROR.length; i++) {
			String id = MIRROR[i];
			ServerPlayer p = tony(h, id);
			// a 5-damage hit after armour: integrity -5
			h.assertTrue(IronManDamage.wearHull(p, hit, 5f) == 5f, id + ": 5 taken = 5 lost");
			h.assertTrue(IronManEnergy.integrity(p, id) == POOLS[i] - 5f, id + ": integrity " + (POOLS[i] - 5f) + ", got " + IronManEnergy.integrity(p, id));
			// ALLOW_DAMAGE lets the hit through untouched (nothing absorbed)
			h.assertTrue(IronManDamage.onAllowDamage(p, hit, 10f), id + ": the hit is not cancelled / reduced");
			h.assertTrue(IronManEnergy.integrity(p, id) == POOLS[i] - 5f, id + ": and nothing comes off before the hit lands");
			// falls and the like never wear it
			h.assertTrue(IronManDamage.wearHull(p, p.damageSources().fall(), 5f) == 0f, id + ": falls do not wear it");
			// never below 0: a 5 hit on 3 left takes 3 and disables it
			IronManEnergy.setIntegrity(p, id, 3f);
			h.assertTrue(IronManDamage.wearHull(p, hit, 5f) == 3f && IronManEnergy.integrity(p, id) == 0f, id + ": bottoms out at 0");
			h.assertTrue(IronManIntegrity.disabled(p, id), id + ": a 0-integrity suit is disabled");
			h.assertTrue(IronManDamage.wearHull(p, hit, 5f) == 0f && IronManEnergy.integrity(p, id) == 0f, id + ": stays at 0");
			leave(h, p);
		}
		// another suit: wearHull does nothing (it absorbs its share in ALLOW_DAMAGE instead)
		ServerPlayer p4 = tony(h, "mark_4");
		h.assertTrue(IronManDamage.wearHull(p4, hit, 5f) == 0f && IronManEnergy.integrity(p4, "mark_4") == 1600f, "the Mk IV is not worn by wearHull");
		h.assertTrue(Math.abs(IronManDamage.absorb(p4, IronManSuits.MARK_4, hit, 10f) - 6f) < 1e-3f, "the Mk IV still absorbs 40%");
		leave(h, p4);
		h.succeed();
	}

	/** A real hit through {@code hurt}: the health the wearer loses is exactly what the suit loses. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aRealHitWearsTheSuitByTheHealthLost(GameTestHelper h) {
		DamageSource hit = zombieHit(h);
		for (int i = 0; i < MIRROR.length; i++) {
			String id = MIRROR[i];
			ServerPlayer p = tony(h, id);
			BlackPantherGameTests.noSpawnProtection(p);
			p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
			p.setHealth(200f);
			p.setAbsorptionAmount(0f);
			p.invulnerableTime = 0;
			IronManPassives.tick(p); // Resistance I on
			float before = IronManEnergy.integrity(p, id);
			h.assertTrue(p.hurt(hit, 20f), id + ": the hit lands");
			float healthLost = 200f - p.getHealth();
			float hullLost = before - IronManEnergy.integrity(p, id);
			h.assertTrue(healthLost > 0f && healthLost < 20f, id + ": armour / Resistance cut the 20 down, took " + healthLost);
			h.assertTrue(Math.abs(hullLost - healthLost) < 1e-3f, id + ": the suit lost " + hullLost + ", the wearer " + healthLost);
			leave(h, p);
		}
		h.succeed();
	}

	// ------------------------------------------------------------------ old saves

	@GameTest(template = EMPTY_STRUCTURE)
	public void oldIntegrityIsScaledToTheNewPools(GameTestHelper h) {
		// a stack stamped before v0.17.7 (no max marker): 350 of the old 700 = half of 4000
		ItemStack chest = new ItemStack(IronManItems.armor("mark_1", ArmorItem.Type.CHESTPLATE));
		chest.set(ModDataComponents.SUIT_INTEGRITY, 350f);
		h.assertTrue(Math.abs(IronManEnergy.stackIntegrity(chest, "mark_1") - 2000f) < 1e-2f,
				"350 / 700 -> 2000 / 4000, got " + IronManEnergy.stackIntegrity(chest, "mark_1"));
		// stamped now: kept as is
		IronManEnergy.stampStack(chest, 100f, 350f);
		h.assertTrue(IronManEnergy.stackIntegrity(chest, "mark_1") == 350f, "a new stamp is on the new scale");
		// an old stack of a suit that did not change is untouched
		ItemStack m4 = new ItemStack(IronManItems.armor("mark_4", ArmorItem.Type.CHESTPLATE));
		m4.set(ModDataComponents.SUIT_INTEGRITY, 800f);
		h.assertTrue(IronManEnergy.stackIntegrity(m4, "mark_4") == 800f, "the Mk IV keeps 800");

		// the worn pool saved before v0.17.7: Mk III 700 of 1400 -> 2500 of 5000, once
		ServerPlayer p = tony(h, "mark_iii");
		TonyStarkState s = TonyStark.state(p).copy();
		s.suitIntegrity.put("mark_iii", 700f);
		s.hullScaled.remove("mark_iii");
		p.setAttached(ModAttachments.TONY_STARK_STATE, s);
		IronManEnergy.migrateHull(p);
		h.assertTrue(Math.abs(IronManEnergy.integrity(p, "mark_iii") - 2500f) < 1e-2f, "700 / 1400 -> 2500 / 5000, got " + IronManEnergy.integrity(p, "mark_iii"));
		IronManEnergy.migrateHull(p);
		h.assertTrue(Math.abs(IronManEnergy.integrity(p, "mark_iii") - 2500f) < 1e-2f, "only once");
		IronManEnergy.setIntegrity(p, "mark_iii", 300f);
		IronManEnergy.migrateHull(p);
		h.assertTrue(IronManEnergy.integrity(p, "mark_iii") == 300f, "a value written now is never scaled");
		leave(h, p);
		h.succeed();
	}
}
