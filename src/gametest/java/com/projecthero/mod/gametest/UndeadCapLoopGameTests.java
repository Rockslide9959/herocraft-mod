package com.projecthero.mod.gametest;

import com.projecthero.mod.space.mars.fighters.CrystalCrawlerEntity;
import com.projecthero.mod.space.mars.fighters.MarsFighters;
import com.projecthero.mod.undead.Undead;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: Undead's 30-damage MAX_HIT cap is gone (user: "please remove the cap"). Its cancel-and-re-hit also crashed the server:
 * a target whose own hurt() raised the amount (a flipped Crystal Crawler takes x2) pushed the re-hit over the cap again, forever,
 * until the stack overflowed. Now a big Undead hit lands once, at full damage, times the target's own rule.
 */
public class UndeadCapLoopGameTests implements FabricGameTest {
	private static ServerPlayer undead(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(1.5, 2.0, 1.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		Undead.grant(p);
		return p;
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void bigHitOnDoublingFighterLandsOnce(GameTestHelper helper) {
		ServerPlayer p = undead(helper);
		CrystalCrawlerEntity crawler = helper.spawn(MarsFighters.CRAWLER, new BlockPos(4, 2, 4));
		crawler.setNoAi(true);
		crawler.getAttribute(Attributes.ARMOR).setBaseValue(0);
		crawler.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		crawler.setHealth(1000);
		crawler.flip(); // on its back: every hit counts double
		helper.assertTrue(crawler.flipped(), "the crawler is on its back");
		float before = crawler.getHealth();
		crawler.hurt(p.damageSources().playerAttack(p), 50f); // was a StackOverflowError
		float lost = before - crawler.getHealth();
		helper.assertTrue(Math.abs(lost - 100f) < 1f, "the 50 hit lands once, doubled to 100: lost " + lost);
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void bigHitOnPlainMobLandsUncapped(GameTestHelper helper) {
		ServerPlayer p = undead(helper);
		Zombie zo = helper.spawn(EntityType.ZOMBIE, new BlockPos(4, 2, 4));
		zo.setNoAi(true);
		zo.getAttribute(Attributes.ARMOR).setBaseValue(0);
		zo.getAttribute(Attributes.MAX_HEALTH).setBaseValue(250);
		zo.setHealth(250);
		float before = zo.getHealth();
		zo.hurt(p.damageSources().playerAttack(p), 80f); // over the old 30 cap, under the boss threshold (300 HP)
		float lost = before - zo.getHealth();
		helper.assertTrue(Math.abs(lost - 80f) < 0.5f, "no cap: the 80 hit lands in full, lost " + lost);
		helper.succeed();
	}
}
