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
			helper.assertTrue(LuffyKit.damage(p, m, m.damage()) <= LuffyMoves.cap(m.gear()), m.id() + " stays under its cap");
		}
		helper.assertTrue(LuffyMoves.cap(LuffyGear.GEAR5) == 60f && LuffyMoves.cap(LuffyGear.GEAR3) == 60f, "the cap is 60 in every Gear");
		// Armament Haki: a 20% step on a small hit, still capped on a big one
		LuffyMoves.Move pistol = LuffyMoves.of(LuffyGear.BASE, "r");
		float plain = LuffyKit.damage(p, pistol, pistol.damage());
		Luffy.edit(p, n -> n.armament = true);
		float haki = LuffyKit.damage(p, pistol, pistol.damage());
		helper.assertTrue(Math.abs(haki / plain - LuffyConfig.ARMAMENT_MULT) < 1e-3, "Armament is a 20% step");
		LuffyMoves.Move bajrang = LuffyMoves.of(LuffyGear.GEAR5, "hz");
		helper.assertTrue(LuffyKit.damage(p, bajrang, bajrang.damage()) <= 60f, "Bajrang Gun with Haki still caps at 60");
		p.discard();
		helper.succeed();
	}

	/**
	 * v0.18.7 rework (user: "his arms dont stretch to where hes actually aiming"): a Luffy stretch goes out on the Elasticity channels,
	 * and the arm (shoulder + aim vector) ends exactly on the point it was sent to; a leg starts at the hip.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void limbEndsOnItsTarget(GameTestHelper helper) {
		ServerPlayer p = luffy(helper, 2, 2);
		Vec3 target = p.position().add(3.0, 1.2, 4.0);
		com.projecthero.mod.luffy.LuffyLook.stretch(p, target, com.projecthero.mod.hero.power.p17.ElasticityHandlers.ARM_RIGHT, 20, 1f, 0f);
		var s = com.projecthero.mod.hero.visual.MutationVisuals.state(p);
		helper.assertTrue(s.has("p17.arm") && s.has("p17.arm_aim"), "the Elasticity arm channels are on");
		Vec3 aim = new Vec3(s.value("p17.aim_dx", 0f), s.value("p17.aim_dy", 0f), s.value("p17.aim_dz", 0f));
		Vec3 hand = com.projecthero.mod.luffy.LuffyLook.shoulder(p, true).add(aim);
		helper.assertTrue(hand.distanceTo(target) < 0.03, "the hand ends on the target (off by " + hand.distanceTo(target) + ")");
		helper.assertTrue(Math.abs(s.value("p17.arm_len", 0f) - aim.length() / p.getScale()) < 0.03, "the arm is as long as the reach");
		com.projecthero.mod.luffy.LuffyLook.stretch(p, target, com.projecthero.mod.luffy.LuffyLook.LEG, 20, 1f, 0f);
		Vec3 foot = com.projecthero.mod.luffy.LuffyLook.hip(p).add(com.projecthero.mod.luffy.LuffyLook.limb(p).aim());
		helper.assertTrue(foot.distanceTo(target) < 0.03, "the kick ends on the target");
		com.projecthero.mod.luffy.LuffyLook.retract(p);
		helper.assertFalse(com.projecthero.mod.hero.visual.MutationVisuals.state(p).has("p17.arm"), "pulled back in");
		p.discard();
		helper.succeed();
	}

	/**
	 * v0.18.7 rework (user: "he also does way too much damage"): every move inside its A-tier band (regular 15-24, area 11-18, strong
	 * 22-28, ultimate up to 60), Gear 5 at most a little over the top (never past 60); multi-blow moves on their total.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void everyMoveInItsBand(GameTestHelper helper) {
		int banded = 0;
		for (LuffyMoves.Move m : LuffyMoves.all()) {
			LuffyMoves.Band b = m.band();
			if (b == LuffyMoves.Band.NONE) {
				helper.assertTrue(m.damage() == 0f, m.id() + " does no damage");
				continue;
			}
			if (m.kind() == LuffyMoves.Kind.RELEASE) {
				helper.assertTrue(LuffyConfig.RELEASE_MIN >= b.min && LuffyConfig.RELEASE_MAX <= b.top(m.gear()), m.id() + " (stored damage) in its band");
				banded++;
				continue;
			}
			float total = m.total();
			helper.assertTrue(total >= b.min - 1e-3f, m.id() + " " + total + " is at least " + b.min + " (" + b + ")");
			helper.assertTrue(total <= b.top(m.gear()) + 1e-3f, m.id() + " " + total + " is at most " + b.top(m.gear()) + " (" + b + ")");
			helper.assertTrue(m.damage() <= 60f, m.id() + " never past 60 a blow");
			banded++;
		}
		helper.assertTrue(banded >= 60, "most moves hit (" + banded + ")");
		helper.assertTrue(LuffyMoves.Band.REGULAR.min == 15f && LuffyMoves.Band.REGULAR.max == 24f, "regular 15-24");
		helper.assertTrue(LuffyMoves.Band.AOE.min == 11f && LuffyMoves.Band.AOE.max == 18f, "areas 11-18");
		helper.assertTrue(LuffyMoves.Band.STRONG.min == 22f && LuffyMoves.Band.STRONG.max == 28f, "strong 22-28");
		helper.assertTrue(LuffyMoves.Band.ULTIMATE.top(LuffyGear.GEAR5) <= 60f, "Gear 5 ultimates never past 60");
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
		helper.assertFalse(LuffyDamage.allowDamage(p, p.damageSources().lightningBolt(), 10f), "lightning does nothing");
		// a punch and a sword: the same A-tier 40% (no extra rubber cut for blunt, none taken off for sharp)
		ServerPlayer control = mock(helper, 5, 2);
		float plain = lost(control, p.damageSources().mobAttack(z));
		float punch = lost(p, p.damageSources().mobAttack(z));
		helper.assertTrue(plain > 0f, "the ordinary body is hurt");
		helper.assertTrue(Math.abs(punch / plain - com.projecthero.mod.combat.HeroToughness.A_TIER_FACTOR) < 0.02f,
				"a punch does 40% (" + punch + " of " + plain + ")");
		z.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
		float swordPlain = lost(control, p.damageSources().mobAttack(z));
		float sword = lost(p, p.damageSources().mobAttack(z));
		helper.assertTrue(Math.abs(sword / swordPlain - com.projecthero.mod.combat.HeroToughness.A_TIER_FACTOR) < 0.02f,
				"a sword does the same 40% (" + sword + " of " + swordPlain + ")");
		z.discard();
		control.discard();
		p.discard();
		helper.succeed();
	}

	/** Full health, no hurt time, one 6-point hit: what it took. */
	private static float lost(ServerPlayer p, net.minecraft.world.damagesource.DamageSource source) {
		p.setHealth(p.getMaxHealth());
		p.invulnerableTime = 0;
		p.hurt(source, 6f);
		float lost = p.getMaxHealth() - p.getHealth();
		p.setHealth(p.getMaxHealth());
		p.invulnerableTime = 0;
		return lost;
	}

	/** v0.18.7 (user: Luffy A tier, Gear 5 a lower S tier): 0.4 in Base, 0.3 in Gear 5, the full hit underwater. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void toughnessTiers(GameTestHelper helper) {
		ServerPlayer p = luffy(helper, 2, 2);
		ServerPlayer control = mock(helper, 5, 2);
		helper.assertTrue(Math.abs(LuffyDamage.takenFactor(p) - 0.4f) < 1e-6, "Base takes 40%");
		helper.assertTrue(Math.abs(com.projecthero.mod.combat.HeroToughness.takenFactor(p) - 0.4f) < 1e-6, "registered with HeroToughness");
		helper.assertTrue(com.projecthero.mod.combat.HeroToughness.takenFactor(control) == 1f, "nobody else is cut");
		float plain = lost(control, p.damageSources().generic());
		float base = lost(p, p.damageSources().generic());
		helper.assertTrue(Math.abs(base / plain - 0.4f) < 0.02f, "Base: 40% of the hit (" + base + " of " + plain + ")");
		float kill = lost(p, p.damageSources().fellOutOfWorld());
		helper.assertTrue(kill >= 6f - 1e-3, "the void is never cut");
		Luffy.unlock(p, LuffyGear.GEAR5);
		Luffy.setStamina(p, LuffyConfig.STAMINA_MAX);
		Luffy.setGear(p, LuffyGear.GEAR5);
		helper.assertTrue(Luffy.gear(p) == LuffyGear.GEAR5, "into Gear 5");
		helper.assertTrue(Math.abs(LuffyDamage.takenFactor(p) - 0.3f) < 1e-6, "Gear 5 takes 30%");
		float g5 = lost(p, p.damageSources().generic());
		helper.assertTrue(Math.abs(g5 / plain - 0.3f) < 0.02f, "Gear 5: 30% of the hit (" + g5 + " of " + plain + ")");
		// the sea: the cut is gone with the powers
		for (int x = 1; x <= 3; x++) {
			for (int z = 1; z <= 3; z++) {
				for (int y = 1; y <= 4; y++) {
					helper.setBlock(new BlockPos(x, y, z), Blocks.WATER);
				}
			}
		}
		Vec3 at = helper.absoluteVec(new Vec3(2.5, 2.0, 2.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.baseTick();
		helper.assertTrue(Luffy.submerged(p), "fully underwater");
		helper.assertTrue(LuffyDamage.takenFactor(p) == 1f, "no cut underwater");
		float wet = lost(p, p.damageSources().generic());
		helper.assertTrue(Math.abs(wet / plain - 1f) < 0.02f, "underwater: the full hit (" + wet + " of " + plain + ")");
		control.discard();
		p.discard();
		helper.succeed();
	}
}
