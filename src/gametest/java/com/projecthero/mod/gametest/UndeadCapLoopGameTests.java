package com.projecthero.mod.gametest;

import com.projecthero.mod.space.mars.fighters.CrystalCrawlerEntity;
import com.projecthero.mod.space.mars.fighters.MarsFighters;
import com.projecthero.mod.undead.Undead;
import com.projecthero.mod.undead.UndeadConfig;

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
 * v0.18.2 crash fix: Undead's MAX_HIT cap cancels a big hit and re-hits at MAX_HIT. A target whose own hurt() raises the amount
 * (a flipped Crystal Crawler takes x2) used to push that re-hit over the cap again, forever, until the server's stack overflowed.
 * The re-hit is now never capped twice: it lands once, at MAX_HIT times the target's own rule.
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
	public void bigHitOnDoublingFighterIsCappedOnce(GameTestHelper helper) {
		ServerPlayer p = undead(helper);
		CrystalCrawlerEntity crawler = helper.spawn(MarsFighters.CRAWLER, new BlockPos(4, 2, 4));
		crawler.setNoAi(true);
		crawler.getAttribute(Attributes.ARMOR).setBaseValue(0);
		crawler.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		crawler.setHealth(1000);
		crawler.flip(); // on its back: every hit counts double
		helper.assertTrue(crawler.flipped(), "the crawler is on its back");
		float before = crawler.getHealth();
		crawler.hurt(p.damageSources().playerAttack(p), 200f); // was a StackOverflowError
		float lost = before - crawler.getHealth();
		float expected = UndeadConfig.MAX_HIT * 2f; // capped first, then the crawler's own x2
		helper.assertTrue(Math.abs(lost - expected) < 1f, "the hit lands once at MAX_HIT x2 (" + expected + "), lost " + lost);
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void bigHitOnPlainMobStillCapped(GameTestHelper helper) {
		ServerPlayer p = undead(helper);
		Zombie zo = helper.spawn(EntityType.ZOMBIE, new BlockPos(4, 2, 4));
		zo.setNoAi(true);
		zo.getAttribute(Attributes.ARMOR).setBaseValue(0);
		zo.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
		zo.setHealth(500);
		float before = zo.getHealth();
		zo.hurt(p.damageSources().playerAttack(p), 200f);
		float lost = before - zo.getHealth();
		helper.assertTrue(Math.abs(lost - UndeadConfig.MAX_HIT) < 0.5f, "capped at MAX_HIT (" + UndeadConfig.MAX_HIT + "), lost " + lost);
		helper.succeed();
	}
}
