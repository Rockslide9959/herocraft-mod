package com.projecthero.mod.gametest;

import java.util.function.Consumer;

import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanApeBridge;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanForms;
import com.projecthero.mod.saiyan.SaiyanMoon;
import com.projecthero.mod.saiyan.ape.ApeConfig;
import com.projecthero.mod.saiyan.ape.SaiyanApe;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the Great Ape's body and moves ({@link SaiyanApe}), driven straight through the bridge (the form rules have their own tests).
 * The ape ticks itself off the server tick; mock players don't move, so tests put them on the ground by hand.
 */
public class SaiyanApeGameTests implements FabricGameTest {
	private static final SaiyanApe APE = SaiyanApe.INSTANCE;
	/** Past the change. */
	private static final int GROWN = ApeConfig.GROW_TICKS + 4;

	private static ServerPlayer mock(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(4.0, 2.0, 2.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.setOnGround(true);
		try { // a fresh mock player is spawn-protected
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	/** A husk: a zombie would burn in the sun while the ape grows. */
	private static Zombie zombie(GameTestHelper helper) {
		Husk z = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(4.0, 2.0, 5.5));
		z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
		z.getAttribute(Attributes.ARMOR).setBaseValue(0);
		z.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
		z.setHealth(400f);
		return z;
	}

	/** A grown ape, {@code then} run on him, {@code check} after {@code wait} more ticks; he is put back to normal at the end. */
	private static void grown(GameTestHelper helper, boolean golden, Consumer<ServerPlayer> then, int wait, Consumer<ServerPlayer> check) {
		ServerPlayer p = mock(helper);
		APE.enter(p, golden);
		helper.runAfterDelay(GROWN, () -> {
			p.setOnGround(true);
			p.level().getEntitiesOfClass(Zombie.class, p.getBoundingBox().inflate(8)).forEach(z -> z.setHealth(400f));
			then.accept(p);
		});
		helper.runAfterDelay(GROWN + wait, () -> {
			check.accept(p);
			APE.exit(p, true);
			p.discard();
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApe", timeoutTicks = 200)
	public void growsToThreeTimesAndShrinksBack(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		helper.assertTrue(SaiyanApeBridge.get() == APE, "registered on the bridge");
		helper.assertTrue(APE.canEnter(p), "there is room in the open");
		APE.enter(p, false);
		float health = p.getHealth();
		p.hurt(p.damageSources().generic(), 5f);
		helper.assertTrue(APE.isApe(p) && APE.busy(p) && p.getHealth() == health, "an ape at once, busy and unhurt while it grows");
		helper.assertFalse(APE.stomp(p), "no moves while it grows");
		helper.runAfterDelay(GROWN, () -> {
			helper.assertTrue(Math.abs(p.getScale() - 3f) < 0.01f, "3x: " + p.getScale());
			helper.assertTrue(p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 1.0, "knockback immune");
			helper.assertFalse(APE.busy(p), "free to move");
			APE.exit(p, false);
			APE.exit(p, false);
			helper.assertFalse(APE.isApe(p), "no longer an ape once it starts to shrink");
		});
		helper.runAfterDelay(GROWN + ApeConfig.SHRINK_TICKS + 4, () -> {
			helper.assertTrue(SaiyanApe.state(p) == null && p.getScale() == 1f, "back to normal: " + p.getScale());
			helper.assertTrue(p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) < 1.0, "nothing left over");
			p.discard();
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApe")
	public void aLowRoofRefusesTheChange(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 5, 0), new BlockPos(7, 5, 7))) {
			helper.setBlock(pos, Blocks.STONE);
		}
		helper.assertFalse(APE.canEnter(p), "3 blocks of headroom is not enough");
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApe", timeoutTicks = 200)
	public void aRoofBuiltOverHimStopsTheGrowth(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		APE.enter(p, false);
		for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 5, 0), new BlockPos(7, 5, 7))) {
			helper.setBlock(pos, Blocks.STONE);
		}
		helper.runAfterDelay(GROWN, () -> {
			helper.assertTrue(p.getScale() < 1.7f, "he waits under the roof: " + p.getScale());
			helper.assertTrue(p.level().noCollision(p), "and is not inside it");
			APE.exit(p, true);
			p.discard();
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApe")
	public void enteringGetsHimOffHisHorseAndDeathEndsIt(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		Horse horse = helper.spawnWithNoFreeWill(EntityType.HORSE, new Vec3(4.0, 2.0, 2.5));
		helper.assertTrue(p.startRiding(horse, true), "mounted");
		APE.enter(p, true);
		helper.assertFalse(p.isPassenger(), "off the horse");
		p.kill();
		helper.assertTrue(SaiyanApe.state(p) == null && p.getScale() == 1f, "death ends it at once");
		horse.discard();
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApe_theStompHitsFor15AtHalfPower", timeoutTicks = 200)
	public void theStompHitsFor15AtHalfPower(GameTestHelper helper) {
		Zombie z = zombie(helper);
		grown(helper, false, p -> {
			helper.assertTrue(APE.stomp(p), "R");
			helper.assertFalse(APE.groundPound(p), "one move at a time");
		}, 11, p -> near(helper, z, 15f));
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApe_theGoldenPoundHitsFor26", timeoutTicks = 200)
	public void theGoldenPoundHitsFor26(GameTestHelper helper) {
		Zombie z = zombie(helper);
		grown(helper, true, p -> helper.assertTrue(APE.groundPound(p), "C"), 24, p -> near(helper, z, 16f + 16f * 0.65f));
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApe_theFullMouthBlastHitsFor45AndReportsToBeamClash", timeoutTicks = 260)
	public void theFullMouthBlastHitsFor45AndReportsToBeamClash(GameTestHelper helper) {
		Zombie z = zombie(helper);
		boolean[] reported = { false };
		ServerPlayer[] ape = new ServerPlayer[1];
		// queued up front: adding to the test's tick map from inside a callback crashes the gametest server
		helper.runAfterDelay(GROWN + ApeConfig.BLAST_FULL_CHARGE + 2, () -> helper.assertTrue(APE.mouthBlastRelease(ape[0]), "let go"));
		helper.runAfterDelay(GROWN + ApeConfig.BLAST_FULL_CHARGE + 12, () -> reported[0] = BeamClash.reportedWithin(ape[0], 1));
		grown(helper, false, p -> {
			ape[0] = p;
			p.setXRot(55f);
			helper.assertTrue(APE.mouthBlastStart(p), "held");
		}, ApeConfig.BLAST_FULL_CHARGE + ApeConfig.BLAST_TICKS + 8, p -> {
			helper.assertTrue(reported[0], "a live beam can clash");
			helper.assertFalse(APE.busy(p), "and it ends");
			near(helper, z, 45f);
		});
	}

	/** v0.18.5: Z is the Mouth Blast and Shift+Z the Ape Stomp (the blast left Shift+G). */
	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApe")
	public void zIsTheMouthBlastAndShiftZTheApeStomp(GameTestHelper helper) {
		helper.assertTrue(com.projecthero.mod.saiyan.SaiyanAbilityManager.APE_BLAST.equals(com.projecthero.mod.saiyan.SaiyanAbilityManager.apeMove(com.projecthero.mod.hero.AbilitySlot.SLOT_4, false)), "Z");
		helper.assertTrue(com.projecthero.mod.saiyan.SaiyanAbilityManager.APE_QUAKE.equals(com.projecthero.mod.saiyan.SaiyanAbilityManager.apeMove(com.projecthero.mod.hero.AbilitySlot.SLOT_4, true)), "Shift+Z");
		helper.assertTrue(com.projecthero.mod.saiyan.SaiyanAbilityManager.apeMove(com.projecthero.mod.hero.AbilitySlot.SLOT_2, true) == null, "Shift+G is free");
		helper.succeed();
	}

	/** v0.18.5: the Ape Stomp hits 27 at his feet, then its ring reaches a husk 5 blocks out for 20.25, once. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApe_theApeStompsRingRollsOut", timeoutTicks = 220)
	public void theApeStompsRingRollsOut(GameTestHelper helper) {
		Zombie z = zombie(helper);
		Husk far = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(4.0, 2.0, 7.5));
		far.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
		far.getAttribute(Attributes.ARMOR).setBaseValue(0);
		far.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
		far.setHealth(400f);
		grown(helper, false, p -> {
			far.setHealth(400f);
			helper.assertTrue(APE.apeStomp(p), "Shift+Z");
			helper.assertFalse(APE.groundPound(p), "one move at a time");
		}, 32, p -> {
			near(helper, z, 18f + 18f * 0.5f);
			float dealt = 400f - far.getHealth();
			helper.assertTrue(Math.abs(dealt - 0.75f * 27f) < 0.6f, "the ring dealt " + dealt + ", not 20.25");
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApe", timeoutTicks = 200)
	public void onlyAHeavySlashTakesTheTail(GameTestHelper helper) {
		Zombie z = zombie(helper);
		int[] cuts = { 0 };
		Consumer<ServerPlayer> before = SaiyanApe.onTailCut;
		grown(helper, false, p -> {
			SaiyanApe.onTailCut = q -> cuts[0]++;
			try {
				p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
				p.setHealth(200f);
				slash(p, z, Items.STICK, 30f);
				slash(p, z, Items.IRON_SWORD, 4f);
				helper.assertTrue(cuts[0] == 0 && APE.isApe(p), "a stick or a light cut does nothing");
				slash(p, z, Items.IRON_AXE, 30f);
				helper.assertTrue(cuts[0] == 1 && !APE.isApe(p), "a heavy axe blow takes it and ends the form");
			} finally {
				SaiyanApe.onTailCut = before;
			}
		}, 2, p -> {
		});
	}

	/** With the form rules on top: the axe takes the tail for real, and only the Golden ape can power down. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApe", timeoutTicks = 200)
	public void theFormRulesFollowTheApe(GameTestHelper helper) {
		Zombie z = zombie(helper);
		ServerPlayer p = mock(helper);
		helper.assertTrue(Saiyan.grant(p) && SaiyanMoon.transform(p, SaiyanForm.GREAT_APE), "the moon's change");
		helper.assertTrue(APE.isApe(p) && Saiyan.form(p) == SaiyanForm.GREAT_APE && !SaiyanForms.powerDown(p), "a Great Ape can't power down");
		helper.runAfterDelay(GROWN, () -> {
			p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
			p.setHealth(200f);
			slash(p, z, Items.IRON_AXE, 30f);
			helper.assertTrue(!APE.isApe(p) && Saiyan.form(p) == SaiyanForm.BASE && !Saiyan.hasTail(p), "no tail, no ape");
			helper.assertTrue(Saiyan.cooldownRemaining(p, SaiyanMoon.APE) > 0, "and the moon waits");
		});
		helper.runAfterDelay(GROWN + ApeConfig.SHRINK_TICKS + 4, () -> {
			SaiyanMoon.setTail(p, true);
			Saiyan.setKi(p, 200f);
			helper.assertTrue(SaiyanMoon.transform(p, SaiyanForm.GOLDEN_GREAT_APE) && SaiyanForms.powerDown(p) && Saiyan.form(p) == SaiyanForm.BASE
					&& !APE.isApe(p), "a Golden one can");
			APE.exit(p, true);
			p.discard();
			helper.succeed();
		});
	}

	/** v0.18.5 (user: "great ape and golden great ape shouldnt use ki for their transformations"): no Ki to change, none drained after. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApe", timeoutTicks = 200)
	public void theGreatApeNeedsAndDrainsNoKi(GameTestHelper helper) {
		apeWithoutKi(helper, SaiyanForm.GREAT_APE);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApe", timeoutTicks = 200)
	public void theGoldenGreatApeNeedsAndDrainsNoKi(GameTestHelper helper) {
		apeWithoutKi(helper, SaiyanForm.GOLDEN_GREAT_APE);
	}

	private static void apeWithoutKi(GameTestHelper helper, SaiyanForm form) {
		helper.assertTrue(form.entryKi == 0f && form.drain == 0f, form.key + " costs " + form.entryKi + " Ki and drains " + form.drain);
		ServerPlayer p = mock(helper);
		helper.assertTrue(Saiyan.grant(p), "a Saiyan");
		Saiyan.setKi(p, 0f);
		helper.assertTrue(SaiyanMoon.transform(p, form) && Saiyan.form(p) == form && APE.isApe(p), "changes with 0 Ki");
		helper.assertTrue(Saiyan.ki(p) == 0f && Saiyan.kiDrain(p) == 0f, "paid nothing, drains nothing");
		helper.runAfterDelay(GROWN, () -> Saiyan.setKi(p, 50f));
		helper.runAfterDelay(GROWN + 40, () -> {
			helper.assertTrue(Saiyan.form(p) == form && APE.isApe(p), "still an ape: " + Saiyan.form(p).key);
			helper.assertTrue(Math.abs(Saiyan.ki(p) - 50f) < 0.01f, "Ki didn't drop in 2 s: " + Saiyan.ki(p));
			APE.exit(p, true);
			p.discard();
			helper.succeed();
		});
	}

	private static void slash(ServerPlayer p, Zombie z, net.minecraft.world.item.Item with, float damage) {
		z.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(with));
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().mobAttack(z), damage);
	}

	private static void near(GameTestHelper helper, Zombie z, float damage) {
		float dealt = 400f - z.getHealth();
		helper.assertTrue(Math.abs(dealt - damage) < 0.6f, "dealt " + dealt + ", not " + damage);
	}
}
