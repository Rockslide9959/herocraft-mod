package com.projecthero.mod.gametest;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.viltrumite.ViltrumiteBloodItem;
import com.projecthero.mod.viltrumite.ViltrumiteEntity;
import com.projecthero.mod.viltrumite.ViltrumiteMod;
import com.projecthero.mod.viltrumitepower.ViltrumitePower;
import com.projecthero.mod.viltrumitepower.VpFlight;
import com.projecthero.mod.viltrumitepower.VpKeys;
import com.projecthero.mod.viltrumitepower.VpMoves;
import com.projecthero.mod.viltrumitepower.VpTable;
import com.projecthero.mod.viltrumitepower.data.VpState;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 the Viltrumite power (docs/VILTRUMITE_POWER_REFERENCE.md). */
public class ViltrumitePowerGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper helper) {
		var level = helper.getLevel();
		var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "blood-tester"), false);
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
		var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
		new io.netty.channel.embedded.EmbeddedChannel(connection);
		level.getServer().getPlayerList().placeNewPlayer(connection, p, cookie);
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(4.5, 2, 2.5));
		p.moveTo(at.x, at.y, at.z, 0, 0);
		p.setOnGround(true);
		p.getAbilities().invulnerable = false;
		try { // a fresh mock player is spawn-protected
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	private static Zombie zombie(GameTestHelper helper, ServerPlayer p, double ahead) {
		Zombie z = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(4.5, 2, 4));
		z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(140);
		z.setHealth(140);
		Vec3 at = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(ahead));
		z.moveTo(at.x, at.y, at.z);
		return z;
	}

	private static void done(GameTestHelper helper, ServerPlayer p) {
		ViltrumitePower.revoke(p);
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theBloodGivesThePowerOnce(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		ItemStack blood = new ItemStack(ViltrumiteMod.VILTRUMITE_BLOOD, 2);
		helper.assertTrue(ViltrumiteBloodItem.mayUse(p), "somebody without a power may use it at once");
		blood = blood.getItem().finishUsingItem(blood, helper.getLevel(), p);
		helper.assertTrue(ViltrumitePower.hasPower(p) && HeroTiers.holdsHero(p, "viltrumite"), "he has the power");
		helper.assertTrue(ViltrumitePower.awakening(p), "and it awakens");
		helper.assertTrue(blood.getCount() == 1, "one used up");
		helper.assertFalse(ViltrumiteBloodItem.mayUse(p), "not a second time");
		blood = blood.getItem().finishUsingItem(blood, helper.getLevel(), p);
		helper.assertTrue(blood.getCount() == 1, "nothing given, nothing used up");
		helper.assertTrue(p.getMaxHealth() == 36, "36 health, not " + p.getMaxHealth());
		done(helper, p);
		helper.assertTrue(p.getMaxHealth() == 20, "all gone when it is taken away");
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void anotherPowerIsOnlyReplacedAfterAClearYes(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		helper.assertTrue(ShangChi.grant(p), "another power first");
		p.setShiftKeyDown(true);
		helper.assertFalse(ViltrumiteBloodItem.mayUse(p), "sneaking the first time only warns");
		p.setShiftKeyDown(false);
		helper.assertFalse(ViltrumiteBloodItem.mayUse(p), "using it again without sneaking warns again");
		helper.assertTrue(ShangChi.hasPower(p), "nothing lost yet");
		p.setShiftKeyDown(true);
		helper.assertTrue(ViltrumiteBloodItem.mayUse(p), "sneaking after the warning goes through");
		helper.assertTrue(ViltrumitePower.grant(p) && !ShangChi.hasPower(p), "one Primary power");
		done(helper, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void momentumBuildsInFastFlightAndTheNextBlowTakesIt(GameTestHelper helper) {
		float bar = 0;
		for (int i = 0; i < 100; i++) {
			bar = VpFlight.nextMomentum(bar, 2.75, true);
		}
		helper.assertTrue(bar == VpTable.MOMENTUM_MAX, "full after 5 seconds, not " + bar);
		helper.assertTrue(VpFlight.nextMomentum(bar, 1, true) < bar && VpFlight.nextMomentum(bar, 2.75, false) < bar, "drains when slow or on foot");
		helper.assertTrue(Math.abs(VpTable.momentumFactor(bar) - 1.6f) < 1.0e-4 && VpTable.momentumFactor(0) == 1, "60% at most");
		helper.succeed();
	}

	/** User-approved numbers, but every bonus at once never takes him past Superman. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void noBlowBeatsSupermans(GameTestHelper helper) {
		float all = VpTable.momentumFactor(VpTable.MOMENTUM_MAX) * VpTable.RELENTLESS_DAMAGE * VpTable.LAST_STAND_DAMAGE;
		helper.assertTrue(VpTable.blow(VpTable.SKYFALL, 1) == 70 && VpTable.blow(VpTable.SKYFALL, all) == 100, "Skyfall 70, 100 at most");
		helper.assertTrue(VpTable.blow(VpTable.SKYFALL, all) <= com.projecthero.mod.kryptonian.KryptonianConfig.FLARE_DAMAGE, "under the Solar Flare");
		float best = com.projecthero.mod.kryptonian.KryptonianConfig.CHARGED_MAX_DAMAGE * com.projecthero.mod.kryptonian.KryptonianConfig.SUN_POWER;
		for (float hit : new float[] { VpTable.COMBO[3], VpTable.HAMMER, VpTable.SLAM, VpTable.THROW, VpTable.SKYFALL_WAVE }) {
			helper.assertTrue(VpTable.blow(hit, 1) == hit && VpTable.blow(hit, all) <= best, hit + " stays under his charged punch");
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void theFirstBlowLands(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		ViltrumitePower.grant(p);
		Zombie z = zombie(helper, p, 1.8);
		VpKeys.handle(p, AbilitySlot.SLOT_1, true);
		for (int i = 1; i <= 8; i++) {
			helper.runAfterDelay(i, () -> ViltrumitePower.tick(p));
		}
		helper.runAfterDelay(10, () -> {
			helper.assertTrue(z.getHealth() < 140 && z.getHealth() > 120, "one hook, not " + (140 - z.getHealth()));
			done(helper, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void ordinaryViltrumitesCanBeCarriedBossesNever(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		ViltrumitePower.grant(p);
		ViltrumiteEntity v = helper.spawn(ViltrumiteMod.VILTRUMITE, new Vec3(4.5, 2, 5));
		helper.assertTrue(VpMoves.canHold(p, v), "a soldier can be carried");
		var boss = helper.spawn(ViltrumiteMod.boss(com.projecthero.mod.viltrumite.ViltrumKind.ANISSA), new Vec3(3, 2, 5));
		helper.assertTrue(VpMoves.isBoss(boss) && !VpMoves.canHold(p, boss), "a boss can't");
		v.discard();
		boss.discard();
		done(helper, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void toughnessFollowsHisState(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		helper.assertTrue(ViltrumitePower.takenFactor(p) == 1, "no power, no cut");
		ViltrumitePower.grant(p);
		double plain = ViltrumitePower.takenFactor(p);
		helper.assertTrue(Math.abs(plain - 0.25) < 1.0e-6, "a quarter lands");
		VpKeys.handle(p, AbilitySlot.SLOT_5, true);
		helper.assertTrue(ViltrumitePower.relentless(p) && ViltrumitePower.takenFactor(p) > plain && ViltrumitePower.damageFactor(p) > 1, "Relentless: more both ways");
		p.setHealth(6);
		ViltrumitePower.tick(p);
		helper.assertTrue(ViltrumitePower.lastStand(p), "the Last Stand starts by itself");
		helper.assertTrue(ViltrumitePower.cooldown(p, VpKeys.LAST_STAND) > VpTable.LAST_STAND, "once, then a long wait");
		done(helper, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void clashAnswersAnEarlyHit(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		ViltrumitePower.grant(p);
		p.setHealth(p.getMaxHealth());
		Zombie z = zombie(helper, p, 1.5);
		z.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(10);
		VpKeys.handle(p, AbilitySlot.SLOT_6, true);
		z.doHurtTarget(p);
		helper.assertTrue(p.getHealth() == p.getMaxHealth(), "an early hit does nothing, not " + (p.getMaxHealth() - p.getHealth()));
		helper.assertTrue(z.getHealth() < 140, "and is answered");
		done(helper, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theStateSurvivesASave(GameTestHelper helper) {
		VpState s = new VpState();
		s.hasPower = true;
		s.relentless = true;
		s.momentum = 42;
		s.readyAt.put("dash", 77L);
		VpState b = VpState.fromTag(s.toTag());
		helper.assertTrue(b.hasPower && b.relentless && b.momentum == 42 && b.heldId == -1 && b.readyAt.get("dash") == 77L, "the same after a save");
		helper.succeed();
	}
}
