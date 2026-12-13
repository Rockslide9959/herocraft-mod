package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.bluebeetle.BlueBeetle;
import com.projecthero.mod.bluebeetle.BlueBeetleAbilities;
import com.projecthero.mod.bluebeetle.BlueBeetleConfig;
import com.projecthero.mod.bluebeetle.KhajiDaTakeover;
import com.projecthero.mod.bluebeetle.data.BlueBeetleState;
import com.projecthero.mod.hulk.Hulk;
import com.projecthero.mod.hulk.HulkControl;
import com.projecthero.mod.hulk.data.HulkState;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanMoon;
import com.projecthero.mod.saiyan.ape.ApeConfig;
import com.projecthero.mod.saiyan.ape.SaiyanApe;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadKnockdown;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 (user: "for the powers where players lose control of themselves when they get downed they should go back down into
 * their base form, for exmaple when a great ape gets downed he keeps rampaging and just becomes immortal"): a squad knockdown
 * ({@code SquadKnockdown.KNOCKED_DOWN}) ends the Great Ape, a Hulk takeover and Khaji-Da Unleashed -- control back, base form,
 * normal size -- none of them can start again while knocked, a revive leaves the player in base form, and a player who is not in
 * a squad still dies.
 *
 * <p>Mock players are not ticked by the server: the tests drive the powers' own ticks. The ape's and the Hulk's shrinks are
 * waited out with {@code succeedWhen} (no elapsed-total asserts).
 */
public class DownedTakeoverGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper helper, double x, double z) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.getAbilities().invulnerable = false;
		Vec3 at = helper.absoluteVec(new Vec3(x, 2.0, z));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.setOnGround(true);
		try {
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	private static void clearAir(GameTestHelper helper, ServerPlayer p) {
		BlockPos base = p.blockPosition();
		for (BlockPos pos : BlockPos.betweenClosed(base.offset(-8, 0, -8), base.offset(8, 12, 8))) {
			helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
		}
	}

	private static Squad squad(GameTestHelper helper, ServerPlayer leader, ServerPlayer mate) {
		SquadManager squads = SquadManager.get(helper.getLevel().getServer());
		Squad squad = squads.create("dt" + leader.getUUID().toString().substring(0, 8), leader.getUUID());
		squads.addMember(squad, mate.getUUID());
		return squad;
	}

	private static void done(GameTestHelper helper, Squad squad, ServerPlayer... players) {
		for (ServerPlayer p : players) {
			SquadKnockdown.clear(p);
		}
		if (squad != null) {
			SquadManager.get(helper.getLevel().getServer()).disband(squad);
		}
		helper.succeed();
	}

	/** Mock players are not ticked: run vanilla's pose update (the knockdown forces the crawl pose there), then read the box. */
	private static float crawlBox(ServerPlayer p) {
		try {
			java.lang.reflect.Method m = net.minecraft.world.entity.player.Player.class.getDeclaredMethod("updatePlayerPose");
			m.setAccessible(true);
			m.invoke(p);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p.getBbHeight();
	}

	private static double scale(ServerPlayer p) {
		return p.getAttributeValue(Attributes.SCALE);
	}

	// ---------------------------------------------------------------- the Great Ape

	@GameTest(template = EMPTY_STRUCTURE, batch = "downedTakeoverApe", timeoutTicks = 300)
	public void aKnockedDownGreatApeShrinksBackToBase(GameTestHelper helper) {
		ServerPlayer ape = mock(helper, 4.0, 4.0);
		ServerPlayer mate = mock(helper, 1.5, 1.5);
		clearAir(helper, ape);
		Squad squad = squad(helper, ape, mate);
		helper.assertTrue(Saiyan.grant(ape) && SaiyanMoon.transform(ape, SaiyanForm.GREAT_APE), "a Great Ape");
		helper.runAfterDelay(ApeConfig.GROW_TICKS + 4, () -> {
			helper.assertTrue(scale(ape) > 2.0, "grown: " + scale(ape));
			SquadKnockdown.knock(ape);
			helper.assertTrue(SquadKnockdown.isKnocked(ape), "knocked down");
			helper.assertTrue(Saiyan.form(ape) == SaiyanForm.BASE, "the form is Base at once, got " + Saiyan.form(ape));
			helper.assertTrue(SaiyanMoon.ticksLeft(ape) == 0, "no ape clock left");
			helper.assertTrue(Saiyan.cooldownRemaining(ape, SaiyanMoon.APE) > 0, "the ape's usual cooldown runs");
			helper.assertFalse(SaiyanMoon.transform(ape, SaiyanForm.GREAT_APE), "no new ape while knocked (the moon, the Power Ball)");
		});
		helper.runAfterDelay(ApeConfig.GROW_TICKS + 6, () -> helper.succeedWhen(() -> {
			helper.assertTrue(SaiyanApe.state(ape) == null, "the ape's body is gone");
			helper.assertTrue(Math.abs(scale(ape) - 1.0) < 1.0e-3, "normal size: " + scale(ape));
			helper.assertTrue(crawlBox(ape) < 1.0f, "and the 0.6-block crawl box: " + ape.getBbHeight());
			SquadKnockdown.revive(ape, mate);
			helper.assertTrue(!SquadKnockdown.isKnocked(ape) && Saiyan.form(ape) == SaiyanForm.BASE, "revived, still in Base");
			SaiyanApe.INSTANCE.exit(ape, true);
			done(helper, squad, ape, mate);
		}));
	}

	// ---------------------------------------------------------------- the Hulk

	@GameTest(template = EMPTY_STRUCTURE, batch = "downedTakeoverHulk", timeoutTicks = 400)
	public void aKnockedDownHulkTakeoverEndsAsBanner(GameTestHelper helper) {
		ServerPlayer hulk = mock(helper, 4.0, 4.0);
		ServerPlayer mate = mock(helper, 1.5, 1.5);
		clearAir(helper, hulk);
		Squad squad = squad(helper, hulk, mate);
		helper.assertTrue(Hulk.grant(hulk), "the Gamma power");
		Hulk.tryTransform(hulk);
		helper.assertTrue(Hulk.isHulk(hulk), "the Hulk");
		HulkControl.startRampage(hulk, HulkState.RAMPAGE_TAKEOVER);
		helper.assertTrue(HulkControl.rampaging(hulk), "the takeover runs");
		SquadKnockdown.knock(hulk);
		helper.assertTrue(SquadKnockdown.isKnocked(hulk), "knocked down");
		helper.assertFalse(Hulk.isHulk(hulk), "back to Banner");
		helper.assertFalse(HulkControl.rampaging(hulk), "the takeover is over");
		helper.assertTrue(Hulk.state(hulk).combat.control >= 100f, "control is back");
		Hulk.transform(hulk, true);
		helper.assertFalse(Hulk.isHulk(hulk), "no change (forced or not) while knocked");
		helper.onEachTick(() -> Hulk.tick(hulk));
		helper.succeedWhen(() -> {
			helper.assertTrue(Math.abs(scale(hulk) - 1.0) < 1.0e-3, "Banner's size: " + scale(hulk));
			helper.assertTrue(crawlBox(hulk) < 1.0f, "the crawl box: " + hulk.getBbHeight());
			helper.assertFalse(HulkControl.rampaging(hulk) || Hulk.isHulk(hulk), "nothing came back while knocked");
			SquadKnockdown.revive(hulk, mate);
			helper.assertTrue(!SquadKnockdown.isKnocked(hulk) && !Hulk.isHulk(hulk), "revived as Banner");
			done(helper, squad, hulk, mate);
		});
	}

	// ---------------------------------------------------------------- Khaji-Da

	@GameTest(template = EMPTY_STRUCTURE, batch = "downedTakeoverBeetle")
	public void aKnockedDownBlueBeetleLosesKhajiDaUnleashed(GameTestHelper helper) {
		ServerPlayer beetle = mock(helper, 4.0, 4.0);
		ServerPlayer mate = mock(helper, 1.5, 1.5);
		Squad squad = squad(helper, beetle, mate);
		BlueBeetle.grant(beetle);
		BlueBeetleState n = BlueBeetle.state(beetle).copy();
		n.suitChangeAt = helper.getLevel().getGameTime() - 400L;
		n.animId = BlueBeetleState.ANIM_NONE;
		beetle.setAttached(ModAttachments.BLUE_BEETLE_STATE, n);
		BlueBeetle.setEnergy(beetle, BlueBeetleConfig.ENERGY_MAX);
		BlueBeetleAbilities.unleash(beetle);
		helper.assertTrue(KhajiDaTakeover.active(beetle), "Khaji-Da has the body");
		SquadKnockdown.knock(beetle);
		helper.assertTrue(SquadKnockdown.isKnocked(beetle), "knocked down");
		helper.assertFalse(KhajiDaTakeover.active(beetle) || BlueBeetle.unleashed(beetle), "the takeover is over");
		helper.assertTrue(BlueBeetle.state(beetle).unleashedUntil == 0L, "and not waiting to resume");
		helper.assertTrue(Math.abs(scale(beetle) - 1.0) < 1.0e-3, "normal size: " + scale(beetle));
		helper.assertFalse(SquadKnockdown.bodyTaken(beetle), "his body is his own");
		done(helper, squad, beetle, mate);
	}

	// ---------------------------------------------------------------- no squad: death is death

	@GameTest(template = EMPTY_STRUCTURE, batch = "downedTakeoverSolo", timeoutTicks = 200)
	public void aGreatApeWithNoSquadDiesNormally(GameTestHelper helper) {
		ServerPlayer ape = mock(helper, 4.0, 4.0);
		clearAir(helper, ape);
		helper.assertTrue(Saiyan.grant(ape) && SaiyanMoon.transform(ape, SaiyanForm.GREAT_APE), "a Great Ape");
		helper.runAfterDelay(ApeConfig.GROW_TICKS + 4, () -> {
			ape.hurt(ape.damageSources().generic(), 100000.0f);
			helper.assertFalse(SquadKnockdown.isKnocked(ape), "no squad: no knockdown");
			helper.assertTrue(ape.isDeadOrDying() || !ape.isAlive(), "the ape dies like anyone else");
			SaiyanApe.INSTANCE.exit(ape, true);
			helper.succeed();
		});
	}
}
