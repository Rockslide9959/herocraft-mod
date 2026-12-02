package com.projecthero.mod.gametest;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.cyborg.Cyborg;
import com.projecthero.mod.cyborg.CyborgConfig;
import com.projecthero.mod.cyborg.CyborgOrigin;
import com.projecthero.mod.cyborg.data.CyborgOriginState;
import com.projecthero.mod.cyborg.entity.CrudeMotherBoxEntity;
import com.projecthero.mod.cyborg.item.CyborgItems;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.kryptonian.Kryptonian;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 Cyborg revamp: the crude Mother Box origin -- the recipe, the blast (no harm to anyone), the maimed state, the box entity,
 * the tendril pull, the build and the grant, plus the safety cases (logout / dimension change, death, the time limit, the one-Primary
 * rule, already Cyborg). Mock players are not ticked by the server, so {@link Cyborg#tick} (which runs the sequence) is driven here;
 * the box entity ticks with the level.
 */
public class CrudeMotherBoxGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper helper, double x, double y, double z) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
		p.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
		try {
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	private static void floor(GameTestHelper helper) {
		for (int x = 0; x <= 7; x++) {
			for (int z = 0; z <= 7; z++) {
				helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState(), 3);
			}
		}
	}

	private static void pump(GameTestHelper helper, ServerPlayer p) {
		helper.onEachTick(() -> {
			p.tickCount++;
			Cyborg.tick(p);
		});
	}

	/** Pretends the 10 s wait is over (the tendrils shoot out next tick). */
	private static void skipWait(GameTestHelper helper, ServerPlayer p) {
		CyborgOriginState s = CyborgOrigin.state(p);
		long now = helper.getLevel().getGameTime();
		p.setAttached(ModAttachments.CYBORG_ORIGIN, new CyborgOriginState(s.phase(), s.phaseStart(), now - CyborgConfig.CRUDE_PULL_DELAY, s.box()));
	}

	private static ServerPlayer blownUp(GameTestHelper helper, double x, double z) {
		ServerPlayer p = mock(helper, x, 2.0, z);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CyborgItems.CRUDE_MOTHER_BOX));
		p.getMainHandItem().use(helper.getLevel(), p, InteractionHand.MAIN_HAND);
		return p;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void crudeMotherBoxRecipe(GameTestHelper helper) {
		var recipe = helper.getLevel().getRecipeManager().byKey(ProjectHeroMod.id("crude_mother_box"));
		helper.assertTrue(recipe.isPresent(), "the Crude Mother Box is craftable");
		helper.assertTrue(recipe.get().value().getResultItem(helper.getLevel().registryAccess()).is(CyborgItems.CRUDE_MOTHER_BOX), "it makes the box");
		long blocks = recipe.get().value().getIngredients().stream().filter(i -> !i.isEmpty()).count();
		helper.assertTrue(blocks == 9, "4 iron blocks, 4 redstone blocks, a diamond block: " + blocks);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void crudeMotherBoxSequence(GameTestHelper helper) {
		floor(helper);
		Zombie z = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(5, 2, 3));
		float zhp = z.getHealth();
		ServerPlayer p = blownUp(helper, 2.5, 3.5);
		float hp = p.getHealth();
		// the blast: nobody hurt, the box used up
		helper.assertTrue(p.getMainHandItem().isEmpty(), "the box is used up");
		helper.assertTrue(z.getHealth() >= zhp - 0.01f, "the blast hurts no one else");
		helper.assertTrue(p.getHealth() >= hp - 0.01f, "nor him");
		// maimed: crawling, helpless, not Cyborg yet
		helper.assertTrue(CyborgOrigin.state(p).phase() == CyborgOriginState.MAIMED, "blown apart");
		helper.assertTrue(CyborgOrigin.maimed(p) && CyborgOrigin.helpless(p) && !Cyborg.hasPower(p), "maimed and helpless, no power yet");
		helper.assertTrue(p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH) < 0.01, "he can't jump");
		CrudeMotherBoxEntity box = CyborgOrigin.box(p);
		helper.assertTrue(box != null && box.mode() == CrudeMotherBoxEntity.LYING, "the box lies on the ground as an entity");
		pump(helper, p);
		helper.runAfterDelay(10, () -> {
			helper.assertTrue(CyborgOrigin.state(p).phase() == CyborgOriginState.MAIMED, "it waits about 10 s");
			skipWait(helper, p);
			helper.runAfterDelay(2, () -> {
				helper.assertTrue(CyborgOrigin.state(p).phase() >= CyborgOriginState.PULL, "the tendrils shoot out");
				// it drags itself over and starts building
				helper.succeedWhen(() -> {
					helper.assertTrue(CyborgOrigin.state(p).phase() == CyborgOriginState.BUILD, "building, phase " + CyborgOrigin.state(p).phase());
					helper.assertTrue(Cyborg.hasPower(p) && Cyborg.changing(p), "the power is his, the kit waits for the build");
					// skip to the end of the build
					CyborgOriginState s = CyborgOrigin.state(p);
					p.setAttached(ModAttachments.CYBORG_ORIGIN, new CyborgOriginState(s.phase(), helper.getLevel().getGameTime() - CyborgConfig.CRUDE_BUILD_TICKS,
							s.blastAt(), s.box()));
					p.tickCount++;
					Cyborg.tick(p);
					helper.assertTrue(!CyborgOrigin.active(p) && Cyborg.hasPower(p) && !Cyborg.changing(p), "rebuilt: he is Cyborg");
					helper.assertTrue(p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH) > 0.1, "whole again");
				});
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void crudeMotherBoxSurvivesLogoutAndDimensionChange(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = blownUp(helper, 3.5, 3.5);
		CrudeMotherBoxEntity first = CyborgOrigin.box(p);
		helper.assertTrue(first != null, "a box");
		// logging out / changing dimension drops the box; he stays maimed and a new box turns up beside him
		CyborgOrigin.dropBox(p);
		helper.assertTrue(CyborgOrigin.state(p).box().isEmpty() && CyborgOrigin.maimed(p), "the box went, he is still mid-sequence");
		p.tickCount++;
		Cyborg.tick(p);
		CrudeMotherBoxEntity second = CyborgOrigin.box(p);
		helper.assertTrue(second != null && second != first, "a new box turned up beside him");
		// back from a logout mid-build: it is finished at once (never stuck maimed)
		CyborgOrigin.onJoin(p);
		helper.assertTrue(CyborgOrigin.maimed(p), "still waiting before the build");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void crudeMotherBoxDeathAndTimeLimit(GameTestHelper helper) {
		floor(helper);
		// dying mid-sequence: the respawn has the box build him at once
		ServerPlayer p = blownUp(helper, 2.5, 2.5);
		CyborgOrigin.onDeath(p);
		CyborgOrigin.onRespawn(p);
		helper.assertTrue(CyborgOrigin.state(p).phase() == CyborgOriginState.BUILD && Cyborg.hasPower(p), "respawned: the box builds him");
		CyborgOrigin.onJoin(p); // a logout mid-build finishes it
		helper.assertTrue(!CyborgOrigin.active(p) && Cyborg.hasPower(p), "a logout mid-build: done");
		// the safety net: however it went, the power is his after CRUDE_MAX_TICKS
		ServerPlayer q = blownUp(helper, 5.5, 5.5);
		CyborgOriginState s = CyborgOrigin.state(q);
		q.setAttached(ModAttachments.CYBORG_ORIGIN, new CyborgOriginState(s.phase(), s.phaseStart(),
				helper.getLevel().getGameTime() - CyborgConfig.CRUDE_MAX_TICKS - 1, s.box()));
		q.tickCount++;
		Cyborg.tick(q);
		helper.assertTrue(!CyborgOrigin.active(q) && Cyborg.hasPower(q), "the time limit grants it");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void crudeMotherBoxOnePrimaryAndAlreadyCyborg(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = mock(helper, 3.5, 2.0, 3.5);
		Kryptonian.grant(p);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CyborgItems.CRUDE_MOTHER_BOX));
		p.getMainHandItem().use(helper.getLevel(), p, InteractionHand.MAIN_HAND);
		helper.assertTrue(CyborgOrigin.active(p), "it went off");
		CyborgOrigin.finish(p);
		helper.assertTrue(Cyborg.hasPower(p) && !Kryptonian.hasPower(p) && HeroTiers.heroCount(p) == 1, "Cyborg replaced the Kryptonian (one Primary)");
		// already Cyborg: the box refuses and is kept
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CyborgItems.CRUDE_MOTHER_BOX));
		p.getMainHandItem().use(helper.getLevel(), p, InteractionHand.MAIN_HAND);
		helper.assertTrue(!CyborgOrigin.active(p) && !p.getMainHandItem().isEmpty(), "already Cyborg: nothing happens, the box is kept");
		helper.succeed();
	}
}
