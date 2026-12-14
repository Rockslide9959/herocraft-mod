package com.projecthero.mod.gametest;

import com.projecthero.mod.doctorfate.DoctorFate;
import com.projecthero.mod.doctorfate.DoctorFateConfig;
import com.projecthero.mod.doctorfate.DoctorFatePossession;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.3 Doctor Fate rebalance (user compared him with Thor and Kryptonian at 80%): the helmet form takes 60% off every hit and the suit
 * gives a full diamond set's armour (+20 armour, +8 toughness); Kent Nelson, helmet off, takes full damage and has no suit armour. Hits are
 * asserted as ratios (other tests can leave the world on Hard).
 */
public class DoctorFateArmourGameTests implements FabricGameTest {
	private static ServerPlayer fate(GameTestHelper helper, boolean helmet) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(1.5, 2.0, 1.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		try { // a fresh mock player is spawn-protected
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		helper.assertTrue(DoctorFate.grant(p), "the grant works");
		DoctorFate.setHelmet(p, helmet);
		DoctorFate.clearCooldowns(p);
		return p;
	}

	/** Magic ignores armour, so it shows the plain damage cut: helmet 80% off (v0.18.7), Kent 0%. */
	private static float magicTaken(ServerPlayer p) {
		p.setHealth(p.getMaxHealth());
		p.invulnerableTime = 0;
		float before = p.getHealth();
		p.hurt(p.damageSources().magic(), 10f);
		return (before - p.getHealth()) / 10f;
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void helmetCutsSixtyPercentKentNone(GameTestHelper helper) {
		ServerPlayer helmet = fate(helper, true);
		float on = magicTaken(helmet);
		helper.assertTrue(Math.abs(on - (1f - DoctorFateConfig.HELMET_RESIST)) < 0.02f && Math.abs(DoctorFateConfig.HELMET_RESIST - 0.80f) < 0.001f,
				"v0.18.7 helmet on: 80% off, took " + on + " of the hit");
		ServerPlayer kent = fate(helper, false);
		float off = magicTaken(kent);
		helper.assertTrue(Math.abs(off - 1f) < 0.02f, "Kent (helmet off): the whole hit, took " + off);
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void suitArmourComesAndGoesWithTheHelmet(GameTestHelper helper) {
		ServerPlayer p = fate(helper, false);
		double armour0 = p.getAttributeValue(Attributes.ARMOR);
		double tough0 = p.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
		helper.assertTrue(armour0 < 0.01 && tough0 < 0.01, "Kent: no suit armour, armour " + armour0);

		DoctorFate.setHelmet(p, true);
		helper.assertTrue(Math.abs(p.getAttributeValue(Attributes.ARMOR) - 20.0) < 0.01, "helmet on: 20 armour, got " + p.getAttributeValue(Attributes.ARMOR));
		helper.assertTrue(Math.abs(p.getAttributeValue(Attributes.ARMOR_TOUGHNESS) - 8.0) < 0.01,
				"helmet on: 8 toughness, got " + p.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
		// armour + the 80% cut: an ordinary 10-damage melee hit barely lands (10 -> 2 -> ~0.5). A mob_attack source, not generic():
		// vanilla's bypasses_armor tag includes generic (and magic), so a generic hit only ever shows the cut. No attacker entity, so
		// no difficulty scaling either.
		net.minecraft.world.damagesource.DamageSource melee = new net.minecraft.world.damagesource.DamageSource(p.level().registryAccess()
				.registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
				.getHolderOrThrow(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK));
		p.setHealth(p.getMaxHealth());
		p.invulnerableTime = 0;
		float before = p.getHealth();
		p.hurt(melee, 10f);
		float suited = (before - p.getHealth()) / 10f;
		helper.assertTrue(suited > 0f && suited < 0.2f, "armour and the cut stack, took " + suited + " of a melee hit");

		DoctorFate.setHelmet(p, false);
		helper.assertTrue(p.getAttributeValue(Attributes.ARMOR) < 0.01 && p.getAttributeValue(Attributes.ARMOR_TOUGHNESS) < 0.01, "helmet off: armour gone");

		// Possession keeps the suit on; its end (helmet falls off, lockout) takes the armour away
		DoctorFate.setHelmet(p, true);
		DoctorFatePossession.start(p);
		helper.assertTrue(DoctorFate.possessed(p) && Math.abs(p.getAttributeValue(Attributes.ARMOR) - 20.0) < 0.01, "possessed: suit armour");
		DoctorFatePossession.end(p);
		helper.assertTrue(DoctorFate.lockoutTicksLeft(p) > 0 && p.getAttributeValue(Attributes.ARMOR) < 0.01, "after Possession (lockout): armour gone");

		// losing the power removes it
		DoctorFate.setHelmet(p, true);
		DoctorFate.revoke(p);
		helper.assertTrue(p.getAttributeValue(Attributes.ARMOR) < 0.01 && p.getAttributeValue(Attributes.ARMOR_TOUGHNESS) < 0.01, "power lost: armour gone");
		helper.succeed();
	}
}
