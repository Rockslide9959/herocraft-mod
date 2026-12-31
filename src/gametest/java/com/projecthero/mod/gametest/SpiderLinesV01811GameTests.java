package com.projecthero.mod.gametest;

import com.projecthero.mod.hero.ExperimentalPowers;
import com.projecthero.mod.hero.Powers;
import com.projecthero.mod.spider.SpiderAbilities;
import com.projecthero.mod.spider.SpiderMan;
import com.projecthero.mod.spider.SpiderManConfig;
import com.projecthero.mod.spider.SpiderMoves;
import com.projecthero.mod.spider.SpiderWebs;
import com.projecthero.mod.spider.SpiderWrap;
import com.projecthero.mod.spider.web.WebLanding;
import com.projecthero.mod.spider.web.WebStructures;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Spider-Man (user: "Seems like its a bit difficult to get onto the web lines sometimes, make it a bit easier please"; "make it
 * so that every 4th web players get webbed"): what the landing catches and what it leaves alone, and webbing players up.
 */
public class SpiderLinesV01811GameTests implements FabricGameTest {
	/** A level line along x at height 10, and the reach it ships with. */
	private static final Vec3 A = new Vec3(0, 10, 0), B = new Vec3(20, 10, 0);
	private static final double REACH = new SpiderManConfig().webs.landingReach;

	private static boolean lands(Vec3 feet, Vec3 v, boolean jump) {
		return WebLanding.catches(A, B, feet, v, REACH, jump) >= 0.0;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aLineCatchesAWiderFall(GameTestHelper helper) {
		helper.assertTrue(REACH >= 1.0, "clearly wider than the old half block");
		helper.assertTrue(lands(new Vec3(10, 10.6, 1.1), new Vec3(0, -0.5, 0), false), "falling a block to the side of it");
		helper.assertTrue(lands(new Vec3(10, 12.0, 0.9), new Vec3(0.3, -3.0, 0), false), "falling fast, past it within one tick");
		helper.assertTrue(lands(new Vec3(8, 11.2, -2.2), new Vec3(0.4, -1.1, 1.8), false), "coming down across it off a swing");
		helper.assertTrue(lands(new Vec3(10, 9.2, 0.6), new Vec3(0, 0.05, 0), true), "at the top of a jump just below it, Jump held");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aLineLeavesHimAloneWhenHeOnlyPasses(GameTestHelper helper) {
		helper.assertFalse(lands(new Vec3(10, 10.6, 1.6), new Vec3(0, -0.5, 0), false), "too far to the side");
		helper.assertFalse(lands(new Vec3(10, 10.2, -1.5), new Vec3(0, -0.1, 2.4), false), "racing across it nearly level");
		helper.assertFalse(lands(new Vec3(10, 9.5, 0.4), new Vec3(0, 0.6, 0), true), "still shooting up past it");
		helper.assertFalse(lands(new Vec3(10, 9.2, 0.6), new Vec3(0, 0.05, 0), false), "from below without Jump");
		helper.assertFalse(lands(new Vec3(10, 10.1, 0.7), new Vec3(0, -0.1, 0.2), false), "stepping off it");
		helper.assertFalse(lands(new Vec3(20.6, 10.0, 0), new Vec3(0.1, -0.1, 0), false), "walking off its end");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theGlideEndsOnTheLine(GameTestHelper helper) {
		WebLanding.Catch line = new WebLanding.Catch(A, B);
		Vec3[][] starts = { { new Vec3(10, 10.6, 1.1), new Vec3(0.3, -0.5, 0) }, { new Vec3(8, 11.2, -2.2), new Vec3(1.6, -1.1, 1.8) },
				{ new Vec3(10, 9.2, 0.9), new Vec3(0, 0.05, 0) } };
		for (Vec3[] s : starts) {
			Vec3 feet = s[0], v = s[1];
			for (int left = WebLanding.GLIDE_TICKS; left > 0; left--) {
				v = WebLanding.glide(line, feet, v, left);
				helper.assertTrue(v.length() < 1.6, "smooth, never a jerk: " + v);
				if (left == 1 && Math.abs(feet.z) > 0.5) {
					helper.assertTrue(feet.y + v.y >= 10.0, "the last step is made at the line's height, not into its side: " + (feet.y + v.y));
				}
				feet = feet.add(v);
			}
			helper.assertTrue(Math.abs(feet.z) < 0.05 && Math.abs(feet.y - 10) < 0.15, "on the line from " + s[0] + ": " + feet);
			Vec3 stays = WebLanding.settle(line, v);
			helper.assertTrue(Math.abs(stays.z) < 1.0e-6 && Math.abs(stays.x - v.x) < 1.0e-6, "nothing carries him off it again: " + stays);
		}
		helper.succeed();
	}

	private static ServerPlayer spider(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		ExperimentalPowers.grant(p, Powers.byKey(SpiderMan.SPIDER_ADHESION_KEY));
		SpiderMan.evolveFromAdhesion(p);
		return p;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void hisOwnRopeIsFoundInTheWorld(GameTestHelper helper) {
		ServerPlayer p = spider(helper);
		Vec3 a = helper.absoluteVec(new Vec3(0.5, 3, 3.5)), b = helper.absoluteVec(new Vec3(7.5, 3, 3.5));
		SpiderMoves.buildTightrope(p, a, b);
		p.moveTo(helper.absoluteVec(new Vec3(4, 3.4, 4.5)));
		p.setDeltaMovement(0, -0.4, 0);
		helper.assertTrue(WebLanding.find(p, false) != null, "his rope takes him");
		ServerPlayer other = spider(helper);
		other.moveTo(p.position());
		other.setDeltaMovement(0, -0.4, 0);
		helper.assertTrue(WebLanding.find(other, false) == null, "a stranger's never does");
		WebStructures.ownedBy(p.getUUID()).forEach(w -> w.discard());
		p.discard();
		other.discard();
		helper.succeed();
	}

	private static ServerPlayer victim(GameTestHelper helper) {
		ServerPlayer v = helper.makeMockServerPlayerInLevel();
		v.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(5.5, 2, 5.5));
		v.moveTo(at.x, at.y, at.z, 0f, 0f);
		v.setNoGravity(true);
		return v;
	}

	private static void shoot(ServerPlayer p, ServerPlayer v) {
		v.setHealth(v.getMaxHealth());
		net.minecraft.server.MinecraftServer server = p.server;
		boolean pvp = server.isPvpAllowed();
		server.setPvpAllowed(true); // (off on the test server)
		SpiderAbilities.webShotHit(p, v);
		server.setPvpAllowed(pvp);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyFourthWebWebsAPlayerUp(GameTestHelper helper) {
		ServerPlayer p = spider(helper), v = victim(helper);
		for (int i = 1; i <= 3; i++) {
			shoot(p, v);
			helper.assertFalse(SpiderWrap.isWrapped(v), "not on web " + i);
		}
		shoot(p, v);
		helper.assertTrue(SpiderWrap.isWrapped(v), "the 4th webs them up");
		SpiderWrap.release(v, false);
		helper.assertFalse(v.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "free is free: no web slowness left");
		helper.assertFalse(SpiderWebs.isCocooned(v), "and nothing goes on holding them");
		for (int i = 0; i < 8; i++) {
			shoot(p, v);
		}
		SpiderWrap.wrapOnWall(v);
		SpiderWebs.cocoonFor(p, v, 360);
		helper.assertFalse(SpiderWrap.isWrapped(v) || SpiderWebs.isCocooned(v), "and for a while nothing webs them up again");
		p.discard();
		v.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theCountIsForgottenAndKeptPerPlayer(GameTestHelper helper) {
		ServerPlayer v = victim(helper), w = victim(helper);
		long now = helper.getLevel().getGameTime(), later = now + SpiderManConfig.moves().playerWebMemoryTicks + 1;
		for (int i = 0; i < 3; i++) {
			helper.assertFalse(SpiderWebs.addPlayerWeb(v, now), "one to three");
		}
		helper.assertFalse(SpiderWebs.addPlayerWeb(w, now), "someone else's count is their own");
		helper.assertFalse(SpiderWebs.addPlayerWeb(v, later), "too late: it starts over");
		v.discard();
		w.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 260)
	public void noCocoonHoldsAPlayerForGood(GameTestHelper helper) {
		ServerPlayer p = spider(helper), v = victim(helper);
		SpiderWrap.wrapOnWall(v); // for good on a mob
		int most = SpiderManConfig.moves().playerCocoonTicks;
		helper.runAfterDelay(most / 2, () -> {
			helper.assertTrue(SpiderWrap.isWrapped(v), "still in it half-way");
			SpiderWebs.cocoonFor(p, v, 600);
			SpiderWrap.wrapFor(v, 600);
		});
		helper.runAfterDelay(most + 10, () -> {
			helper.assertFalse(SpiderWrap.isWrapped(v), "it opened by itself, and more webs never made it longer");
			helper.assertTrue(SpiderWrap.immune(v), "and now nothing webs them up for a moment");
			p.discard();
			v.discard();
			helper.succeed();
		});
	}
}
