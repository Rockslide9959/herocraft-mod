package com.projecthero.mod.gametest;

import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.luffy.Luffy;
import com.projecthero.mod.luffy.LuffyConfig;
import com.projecthero.mod.luffy.LuffyDamage;
import com.projecthero.mod.luffy.LuffyGear;
import com.projecthero.mod.luffy.LuffyItems;
import com.projecthero.mod.luffy.LuffyKit;
import com.projecthero.mod.luffy.LuffyMoves;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Luffy: the fruit grants the power and a second one kills, water switches the powers off, the Gear unlock ladder (step by
 * step), the damage caps for every move, the Gear 4 lockout, and the rubber body (ratios, so a Hard world doesn't matter). Mock players
 * are not ticked by the server, so the tests call the power's pieces directly.
 */
public class LuffyGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper helper, double x, double z) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(x, 2.0, z));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		try {
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	private static ServerPlayer luffy(GameTestHelper helper, double x, double z) {
		ServerPlayer p = mock(helper, x, z);
		helper.assertTrue(Luffy.grant(p), "the grant works");
		return p;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void fruitGrantsThePowerAndASecondKills(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 2, 2);
		helper.assertFalse(Luffy.hasPower(p), "nobody starts as Luffy");
		LuffyItems.eat(p);
		if (Cinematics.playing(p)) {
			Cinematics.stop(p); // cut short: the power comes at once
		}
		helper.assertTrue(Luffy.hasPower(p), "eating the fruit makes you Luffy");
		helper.assertTrue(Luffy.gear(p) == LuffyGear.BASE, "you start in Base");
		helper.assertTrue(Luffy.unlocked(p, LuffyGear.GEAR2) && !Luffy.unlocked(p, LuffyGear.GEAR3), "Gear 2 is ready at once, Gear 3 isn't");
		LuffyItems.eat(p);
		helper.assertFalse(p.isAlive(), "a second Devil Fruit kills");
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void secondFruitKillsEvenAfterRevoke(GameTestHelper helper) {
		ServerPlayer p = luffy(helper, 2, 2);
		Luffy.revoke(p);
		helper.assertFalse(Luffy.hasPower(p), "revoked");
		LuffyItems.eat(p);
		helper.assertFalse(p.isAlive(), "the body remembers the first fruit");
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void waterSwitchesThePowersOff(GameTestHelper helper) {
		for (int x = 1; x <= 4; x++) {
			for (int z = 1; z <= 4; z++) {
				for (int y = 1; y <= 4; y++) {
					helper.setBlock(new BlockPos(x, y, z), Blocks.WATER);
				}
			}
		}
		ServerPlayer p = luffy(helper, 2.5, 2.5);
		Vec3 at = helper.absoluteVec(new Vec3(2.5, 2.0, 2.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		Luffy.setGear(p, LuffyGear.GEAR2);
		helper.assertTrue(Luffy.gear(p) == LuffyGear.GEAR2, "Gear 2 on dry ground first");
		p.baseTick(); // the fluid checks
		helper.assertTrue(Luffy.submerged(p), "fully underwater");
		int air = p.getAirSupply();
		Luffy.tick(p); // once a game tick: a second call in the same tick is skipped
		helper.assertTrue(Luffy.gear(p) == LuffyGear.BASE, "the sea drops him to Base");
		helper.assertTrue(LuffyKit.refusal(p, LuffyMoves.of(LuffyGear.BASE, "r")) != null, "no moves underwater");
		helper.assertTrue(Luffy.refusal(p, LuffyGear.GEAR2) != null, "no Gears underwater");
		helper.assertTrue(air - p.getAirSupply() >= 1, "the curse takes extra air each tick");
		helper.assertTrue(p.getDeltaMovement().y <= -LuffyConfig.SINK + 1e-6, "he sinks");
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void gearUnlockLadder(GameTestHelper helper) {
		ServerPlayer p = luffy(helper, 2, 2);
		for (int i = 0; i < LuffyConfig.GEAR3_USES - 1; i++) {
			Luffy.countUse(p, LuffyGear.GEAR2);
		}
		helper.assertFalse(Luffy.unlocked(p, LuffyGear.GEAR3), "one Gear 2 move short of Gear 3");
		Luffy.countUse(p, LuffyGear.GEAR2);
		helper.assertTrue(Luffy.unlocked(p, LuffyGear.GEAR3), "Gear 3 at " + LuffyConfig.GEAR3_USES + " Gear 2 moves");
		for (int i = 0; i < LuffyConfig.GEAR4_USES - 1; i++) {
			Luffy.countUse(p, LuffyGear.GEAR3);
		}
		helper.assertFalse(Luffy.unlocked(p, LuffyGear.BOUNDMAN), "one Gear 3 move short of Gear 4");
		Luffy.countUse(p, LuffyGear.GEAR3);
		helper.assertTrue(Luffy.unlocked(p, LuffyGear.BOUNDMAN) && Luffy.unlocked(p, LuffyGear.SNAKEMAN) && Luffy.unlocked(p, LuffyGear.TANKMAN),
				"all three Gear 4 forms together");
		helper.assertFalse(Luffy.unlocked(p, LuffyGear.GEAR5), "Gear 5 needs the awakening");
		// Base moves never count toward anything
		Luffy.lockAll(p);
		for (int i = 0; i < LuffyConfig.GEAR3_USES * 2; i++) {
			Luffy.countUse(p, LuffyGear.BASE);
		}
		helper.assertFalse(Luffy.unlocked(p, LuffyGear.GEAR3), "Base moves don't unlock Gear 3");
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void damageCapsForEveryMove(GameTestHelper helper) {
		ServerPlayer p = luffy(helper, 2, 2);
		for (LuffyMoves.Move m : LuffyMoves.all()) {
			float cap = LuffyMoves.cap(m.gear());
			helper.assertTrue(LuffyKit.damage(p, m, m.damage()) <= cap, m.id() + " stays under its cap");
			helper.assertTrue(m.damage() <= (m.gear() == LuffyGear.GEAR5 ? 100f : 60f), m.id() + " is in the Thor bands");
		}
		helper.assertTrue(LuffyMoves.cap(LuffyGear.GEAR5) == 100f && LuffyMoves.cap(LuffyGear.GEAR3) == 60f, "caps: 60, Gear 5 100");
		// Armament Haki: a 20% step on a small hit, still capped on a big one
		LuffyMoves.Move pistol = LuffyMoves.of(LuffyGear.BASE, "r");
		float plain = LuffyKit.damage(p, pistol, pistol.damage());
		Luffy.edit(p, n -> n.armament = true);
		float haki = LuffyKit.damage(p, pistol, pistol.damage());
		helper.assertTrue(Math.abs(haki / plain - LuffyConfig.ARMAMENT_MULT) < 1e-3, "Armament is a 20% step");
		LuffyMoves.Move bajrang = LuffyMoves.of(LuffyGear.GEAR5, "hz");
		helper.assertTrue(LuffyKit.damage(p, bajrang, bajrang.damage()) <= 100f, "Bajrang Gun with Haki still caps at 100");
		LuffyMoves.Move magnum = LuffyMoves.of(LuffyGear.GEAR3, "hz");
		helper.assertTrue(LuffyKit.damage(p, magnum, magnum.damage()) <= 60f, "Grizzly Magnum with Haki still caps at 60");
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void gear4EndsInTheLockout(GameTestHelper helper) {
		ServerPlayer p = luffy(helper, 2, 2);
		Luffy.unlock(p, LuffyGear.BOUNDMAN);
		Luffy.setStamina(p, LuffyConfig.STAMINA_MAX);
		Luffy.setGear(p, LuffyGear.BOUNDMAN);
		helper.assertTrue(Luffy.gear(p) == LuffyGear.BOUNDMAN, "into Boundman");
		Luffy.setGear(p, LuffyGear.BASE);
		helper.assertTrue(Luffy.gear(p) == LuffyGear.BASE, "back to Base");
		int lock = Luffy.lockout(p);
		helper.assertTrue(Math.abs(lock - LuffyConfig.GEAR4_LOCKOUT) <= 1, "30 s lockout (was " + lock + ")");
		helper.assertTrue(Luffy.shrunk(p), "shrunk");
		helper.assertTrue(p.getScale() < 0.9f, "the body is smaller");
		helper.assertTrue(Luffy.refusal(p, LuffyGear.GEAR2) != null, "no Gears while locked out");
		helper.assertTrue(LuffyKit.refusal(p, LuffyMoves.of(LuffyGear.BASE, "r")) != null, "powerless: no moves");
		// too little stamina keeps him out of Gear 4 in the first place
		Luffy.edit(p, n -> n.lockoutUntil = 0L);
		Luffy.reconcile(p);
		Luffy.setStamina(p, LuffyConfig.GEAR4_ENTRY - 1f);
		helper.assertTrue(Luffy.refusal(p, LuffyGear.TANKMAN) != null, "Gear 4 needs " + LuffyConfig.GEAR4_ENTRY + " stamina");
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void rubberBody(GameTestHelper helper) {
		ServerPlayer p = luffy(helper, 2, 2);
		helper.assertFalse(LuffyDamage.allowDamage(p, p.damageSources().fall(), 10f), "no fall damage");
		Zombie z = EntityType.ZOMBIE.create(helper.getLevel());
		helper.assertTrue(z != null, "a zombie");
		Vec3 at = helper.absoluteVec(new Vec3(4, 2, 4));
		z.moveTo(at.x, at.y, at.z);
		helper.getLevel().addFreshEntity(z);
		float blunt = LuffyDamage.toughen(p, p.damageSources().mobAttack(z), 10f);
		helper.assertTrue(Math.abs(blunt / 10f - (1f - LuffyConfig.RUBBER_CUT)) < 1e-3, "a punch does half");
		z.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
		float cut = LuffyDamage.toughen(p, p.damageSources().mobAttack(z), 10f);
		helper.assertTrue(Math.abs(cut - 10f) < 1e-3, "a sword cuts normally");
		helper.assertFalse(LuffyDamage.allowDamage(p, p.damageSources().lightningBolt(), 10f), "lightning does nothing");
		z.discard();
		p.discard();
		helper.succeed();
	}
}
