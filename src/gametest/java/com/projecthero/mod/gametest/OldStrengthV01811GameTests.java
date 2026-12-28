package com.projecthero.mod.gametest;

import com.google.gson.JsonParser;
import com.projecthero.mod.firearm.FirearmStack;
import com.projecthero.mod.firearm.item.FirearmItems;
import com.projecthero.mod.hero.power.MutationDamage;
import com.projecthero.mod.maxsteel.MaxSteel;
import com.projecthero.mod.maxsteel.MaxSteelBlast;
import com.projecthero.mod.maxsteel.MaxSteelTransform;
import com.projecthero.mod.powerarmour.ArmourTier;
import com.projecthero.mod.powerarmour.CoreType;
import com.projecthero.mod.powerarmour.ModuleType;
import com.projecthero.mod.powerarmour.PowerArmourConfig;
import com.projecthero.mod.powerarmour.PowerArmourState;
import com.projecthero.mod.powerarmour.SuitData;
import com.projecthero.mod.powerarmour.kit.PowerArmourWeapons;
import com.projecthero.mod.punisher.Punisher;
import com.projecthero.mod.punisher.ability.PunisherWeaponAbilities;
import com.projecthero.mod.quirk.darkshadow.DarkShadowConfig;
import com.projecthero.mod.spider.SpiderManConfig;
import com.projecthero.mod.symbiote.Symbiote;
import com.projecthero.mod.titanshifter.TitanCombat;
import com.projecthero.mod.titanshifter.TitanShifter;
import com.projecthero.mod.titanshifter.TitanShifterConfig;
import com.projecthero.mod.titanshifter.TitanType;
import com.projecthero.mod.titanshifter.entity.TitanFormEntity;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "the powers that were nerfed into power tiers should go back to their old strengths please"): the restored
 * hits land in full, with none of the v0.17.7 limits of 20 / 30 a hit left, and a saved config still at a tier number moves to the
 * old one while a number the server chose itself stays. Targets are AI-less villagers with 250 health (under every boss line).
 */
public class OldStrengthV01811GameTests implements FabricGameTest {
	private static final float EPS = 0.3f;

	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(1.5, 2.0, 1.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.setYHeadRot(0f);
		return p;
	}

	private static Villager dummy(GameTestHelper helper, double z) {
		Villager v = helper.spawn(EntityType.VILLAGER, new Vec3(1.5, 2.0, z));
		v.setNoAi(true);
		v.setNoGravity(true);
		v.getAttribute(Attributes.MAX_HEALTH).setBaseValue(250.0);
		v.setHealth(250f);
		v.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		return v;
	}

	/** Look at the target's chest, well under the head. */
	private static void aim(ServerPlayer p, Villager v) {
		Vec3 to = v.position().add(0.0, 0.8, 0.0).subtract(p.getEyePosition());
		p.setXRot((float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z))));
	}

	private static float lost(Villager v) {
		return 250f - v.getHealth();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void punisherPistolSpecialHitsForEighteen(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		Punisher.grant(p);
		ItemStack gun = new ItemStack(FirearmItems.PUNISHER_PISTOL);
		p.getInventory().selected = 0;
		p.setItemInHand(InteractionHand.MAIN_HAND, gun);
		FirearmStack.setLastFired(gun, p.level().getGameTime() - 1000);
		Villager v = dummy(helper, 5.0);
		aim(p, v);
		p.setShiftKeyDown(true);
		PunisherWeaponAbilities.handle(p, true);
		helper.assertTrue(Math.abs(lost(v) - 18f) < EPS, "Shift+V deals 18, lost " + lost(v));
		helper.succeed();
	}

	/** The Rail Cannon on the best suit: 28 x1.8 = 50.4, where the tiers stopped it at 20. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void railCannonOnACelestialSuitHitsForFifty(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		Villager v = dummy(helper, 5.0);
		aim(p, v);
		SuitData suit = SuitData.fresh(ArmourTier.CELESTIAL);
		suit.core = CoreType.values()[CoreType.values().length - 1];
		suit.coreCharge = suit.capacity();
		suit.modules[1] = ModuleType.RAIL_CANNON;
		PowerArmourState s = new PowerArmourState();
		s.suit = suit;
		long now = p.level().getGameTime();
		PowerArmourWeapons.weaponPress(p, s, now);
		PowerArmourWeapons.weaponRelease(p, s, now + PowerArmourConfig.RAIL_CHARGE_TICKS);
		float want = 28f * 1.8f;
		helper.assertTrue(Math.abs(lost(v) - want) < EPS, "28 x1.8 lands in full, lost " + lost(v));
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void maxSteelFullChargeHitsForThirtyFour(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		MaxSteel.bond(p);
		MaxSteelTransform.beginSuitUp(p, false);
		helper.assertTrue(MaxSteel.isTransformed(p), "suited");
		Villager v = dummy(helper, 5.0);
		aim(p, v);
		MaxSteelBlast.charged(p, 1f);
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(lost(v) >= 34f - EPS, "the charged bolt hits for 34, lost " + lost(v));
			helper.succeed();
		});
	}

	/** Every mutation hit goes through {@link MutationDamage}: 60 (a doubled Bull Rush, a frozen Shatter) used to stop at 30. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aBigMutationHitLandsInFull(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		Villager v = dummy(helper, 4.0);
		helper.assertTrue(MutationDamage.hurtBurst(p, v, 60f), "it lands");
		helper.assertTrue(Math.abs(lost(v) - 60f) < EPS, "60 in full, lost " + lost(v));
		helper.succeed();
	}

	/** A suited host's swing over 30 (his Primary's own strength under it) is no longer trimmed. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aSymbioteHostsBigSwingLandsInFull(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		Symbiote.grant(p);
		Symbiote.state(p).toggleReadyAt = 0L;
		Symbiote.toggle(p);
		Symbiote.state(p).transformStartTick -= 10_000L;
		Symbiote.tick(p);
		helper.assertTrue(Symbiote.isActive(p), "suited");
		com.projecthero.mod.symbiote.SymbiotePassives.reconcile(p); // in play this runs every 2 s
		p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(35.0);
		float swing = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE);
		helper.assertTrue(swing > 40f, "35 and the suit's bonus: " + swing);
		Villager v = dummy(helper, 3.0);
		aim(p, v);
		fullStrength(p);
		p.attack(v);
		helper.assertTrue(lost(v) >= swing - EPS, "the whole swing lands: " + swing + ", lost " + lost(v));
		helper.succeed();
	}

	/** The attack meter full, as if he had waited. */
	private static void fullStrength(ServerPlayer p) {
		p.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(1024.0);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void aTitanPunchHitsForTwenty(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		BlockPos base = p.blockPosition();
		for (BlockPos pos : BlockPos.betweenClosed(base.offset(-9, 0, -9), base.offset(9, 18, 22))) {
			helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
		}
		TitanShifter.grant(p, TitanType.GENERIC_TITAN);
		helper.onEachTick(() -> TitanShifter.tick(p));
		TitanShifter.transform(p);
		helper.runAfterDelay(80, () -> {
			TitanFormEntity form = TitanShifter.formOf(p);
			helper.assertTrue(form != null, "in the Titan");
			Villager v = dummy(helper, 5.0);
			var d = TitanShifterConfig.damage();
			helper.assertTrue(d.punch == 20.0, "the punch is 20 again, got " + d.punch);
			helper.assertTrue(TitanCombat.hit(form, p, v, (float) d.punch, 0.0, 0.0, form.position()), "it lands");
			helper.assertTrue(Math.abs(lost(v) - 20f) < EPS, "20 in full, lost " + lost(v));
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- saved config files

	private static Path write(String name, String json) {
		Path p = FabricLoader.getInstance().getConfigDir().resolve("projecthero_gametest_oldstrength_" + name + ".json");
		try {
			Files.createDirectories(p.getParent());
			Files.writeString(p, json);
		} catch (IOException e) {
			throw new GameTestAssertException("config io: " + e);
		}
		return p;
	}

	private static int version(Path p) {
		try {
			return JsonParser.parseString(Files.readString(p)).getAsJsonObject().get("configVersion").getAsInt();
		} catch (IOException e) {
			throw new GameTestAssertException("config io: " + e);
		} finally {
			p.toFile().delete();
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void savedTierNumbersGoBackAndOwnNumbersStay(GameTestHelper helper) {
		Path t = write("titan", "{\"configVersion\":8,\"stats\":{\"maxHealth\":400.0,\"armor\":17.0},\"damage\":{\"punch\":16.0,\"kick\":21.0}}");
		TitanShifterConfig tc = TitanShifterConfig.SPEC.load(t);
		helper.assertTrue(tc.stats.maxHealth == 500.0 && tc.damage.punch == 20.0, "Titan: 400 -> 500 health, punch 16 -> 20, got "
				+ tc.stats.maxHealth + " / " + tc.damage.punch);
		helper.assertTrue(tc.stats.armor == 17.0, "a server's own armour stays, got " + tc.stats.armor);
		helper.assertTrue(version(t) == TitanShifterConfig.SPEC.currentVersion(), "stamped");

		Path s = write("spider", "{\"configVersion\":13,\"moves\":{\"webBlossom\":{\"damage\":28.0}}}");
		helper.assertTrue(SpiderManConfig.SPEC.load(s).moves.webBlossom.damage == 40f, "Web Blossom 28 -> 40");
		version(s);
		s = write("spider", "{\"configVersion\":13,\"moves\":{\"webBlossom\":{\"damage\":33.0}}}");
		helper.assertTrue(SpiderManConfig.SPEC.load(s).moves.webBlossom.damage == 33f, "a server's own 33 stays");
		version(s);

		Path q = write("shadow", "{\"configVersion\":3,\"moves\":{\"novaDamage\":8.5,\"tossDamage\":9.0}}");
		DarkShadowConfig dc = DarkShadowConfig.SPEC.load(q);
		helper.assertTrue(Math.abs(dc.moves.novaDamage - 10.0) < 1e-4 && Math.abs(dc.moves.tossDamage - 9.0) < 1e-4,
				"Dark Shadow: nova 8.5 -> 10, an own toss of 9 stays, got " + dc.moves.novaDamage + " / " + dc.moves.tossDamage);
		version(q);
		helper.succeed();
	}
}
