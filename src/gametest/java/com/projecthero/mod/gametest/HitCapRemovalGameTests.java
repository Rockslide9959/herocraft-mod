package com.projecthero.mod.gametest;

import com.projecthero.mod.maxsteel.MaxSteel;
import com.projecthero.mod.maxsteel.MaxSteelTransform;
import com.projecthero.mod.space.mars.fighters.CrystalCrawlerEntity;
import com.projecthero.mod.space.mars.fighters.MarsFighters;
import com.projecthero.mod.titanshifter.TitanCombat;
import com.projecthero.mod.titanshifter.TitanShifter;
import com.projecthero.mod.titanshifter.TitanType;
import com.projecthero.mod.titanshifter.entity.TitanFormEntity;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 (user: "I want those gone aswell"): Max Steel's and the Titan Shifter's 30-damage MAX_HIT caps are gone, like Undead's.
 * Max Steel's cap re-hit was unguarded, so a target whose own hurt() raised the amount (a flipped Crystal Crawler, x2) could have
 * looped it into a crash, as Undead's did.
 */
public class HitCapRemovalGameTests implements FabricGameTest {
	private static ServerPlayer suitedMaxSteel(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(1.5, 2.0, 1.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		MaxSteel.bond(p);
		MaxSteelTransform.beginSuitUp(p, false);
		return p;
	}

	private static Zombie zombie(GameTestHelper helper) {
		Zombie zo = helper.spawn(EntityType.ZOMBIE, new BlockPos(4, 2, 4));
		zo.setNoAi(true);
		zo.getAttribute(Attributes.ARMOR).setBaseValue(0);
		zo.getAttribute(Attributes.MAX_HEALTH).setBaseValue(250); // under the 300 HP boss line
		zo.setHealth(250);
		return zo;
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void maxSteelBigHitLandsUncapped(GameTestHelper helper) {
		ServerPlayer p = suitedMaxSteel(helper);
		helper.assertTrue(MaxSteel.isTransformed(p), "suited");
		Zombie zo = zombie(helper);
		float before = zo.getHealth();
		zo.hurt(p.damageSources().playerAttack(p), 80f);
		float lost = before - zo.getHealth();
		helper.assertTrue(Math.abs(lost - 80f) < 0.5f, "no cap: the 80 hit lands in full, lost " + lost);
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void maxSteelHitOnDoublingFighterLandsOnce(GameTestHelper helper) {
		ServerPlayer p = suitedMaxSteel(helper);
		CrystalCrawlerEntity crawler = helper.spawn(MarsFighters.CRAWLER, new BlockPos(4, 2, 4));
		crawler.setNoAi(true);
		crawler.getAttribute(Attributes.ARMOR).setBaseValue(0);
		crawler.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		crawler.setHealth(1000);
		crawler.flip();
		float before = crawler.getHealth();
		crawler.hurt(p.damageSources().playerAttack(p), 50f);
		float lost = before - crawler.getHealth();
		helper.assertTrue(Math.abs(lost - 100f) < 1f, "the 50 hit lands once, doubled to 100: lost " + lost);
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
	public void titanHitScalesWithoutACap(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(2.5, 2.0, 2.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		BlockPos base = BlockPos.containing(at);
		for (BlockPos pos : BlockPos.betweenClosed(base.offset(-9, 0, -9), base.offset(9, 18, 22))) {
			helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
		}
		TitanShifter.grant(p, TitanType.GENERIC_TITAN);
		helper.onEachTick(() -> TitanShifter.tick(p));
		TitanShifter.transform(p);
		Zombie zo = zombie(helper);
		helper.runAfterDelay(80, () -> {
			TitanFormEntity form = TitanShifter.formOf(p);
			helper.assertTrue(form != null, "in the Titan");
			float one = TitanCombat.scaled(form, zo, 100f);
			float two = TitanCombat.scaled(form, zo, 200f);
			// steps, not totals: doubling the base doubles the hit (a cap would flatten it)
			helper.assertTrue(Math.abs(two - one * 2f) < 0.5f, "200 base hits twice as hard as 100: " + one + " -> " + two);
			helper.succeed();
		});
	}
}
