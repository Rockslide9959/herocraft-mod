package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.gambit.Gambit;
import com.projecthero.mod.gambit.GambitConfig;
import com.projecthero.mod.gambit.GambitDamage;
import com.projecthero.mod.gambit.GambitMoves;
import com.projecthero.mod.gambit.GambitRoyalFlush;
import com.projecthero.mod.gambit.data.GambitAttachments;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.PowerGrants;
import com.projecthero.mod.mutant.Mutants;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** v0.18.2 Gambit: the rules that matter. Damage checks use ratios. */
public class GambitGameTests implements FabricGameTest {
	private static ServerPlayer gambit(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(2.5, 2.0, 2.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		helper.assertTrue(Gambit.grant(p), "the grant works");
		return p;
	}

	private static Zombie zombie(GameTestHelper helper, double x, double z) {
		Zombie zb = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(x, 2.0, z));
		zb.getAttribute(Attributes.MAX_HEALTH).setBaseValue(140);
		zb.getAttribute(Attributes.ARMOR).setBaseValue(0);
		zb.setHealth(140f);
		return zb;
	}

	private static boolean near(float got, float expected) {
		return got / expected > 0.85f && got / expected < 1.15f;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void gambitIsAMutantAndAHero(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		helper.assertTrue(HeroTiers.holdsHero(p, Gambit.KEY) && Mutants.isMutant(p), "Gambit is a Hero-Tier Mutant");
		helper.assertTrue(Mutants.byKey(Gambit.KEY) != null, "and in the X-Gene's pool");
		helper.assertTrue(Mutants.candidates(p).stream().noneMatch(m -> m.key().equals(Gambit.KEY)), "the X-Gene never gives him Gambit again");
		helper.assertTrue(PowerGrants.NOT_FROM_SERUMS.contains(Gambit.KEY), "never from a random serum");
		Gambit.revoke(p);
		helper.assertTrue(!Gambit.hasPower(p), "revoke takes it back");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyTenthCardIsAnAce(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		for (int i = 1; i <= 30; i++) {
			helper.assertTrue(Gambit.drawCard(p) == (i % 10 == 0), "card " + i);
		}
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void movingFillsTheBar(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		Gambit.setCharge(p, 10f);
		GambitMoves.walked(p, 0.0);
		helper.assertTrue(Gambit.state(p).charge == 10f, "standing still gives nothing");
		GambitMoves.walked(p, 0.4);
		float step = Gambit.state(p).charge - 10f;
		helper.assertTrue(near(step, 0.4f * GambitConfig.CHARGE_PER_BLOCK), "0.4 blocks gave " + step);
		GambitMoves.walked(p, 40.0);
		helper.assertTrue(near(Gambit.state(p).charge - 10f, step), "a teleport gives nothing");
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void dodgesOnlyOnTheMoveAndBestAtRange(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		Zombie z = zombie(helper, 2.5, 4.0);
		var blow = p.damageSources().mobAttack(z);
		helper.assertTrue(GambitDamage.dodgeChance(p, blow, false) == 0f, "standing still he dodges nothing");
		helper.assertTrue(GambitDamage.dodgeChance(p, blow, true) == GambitConfig.DODGE_CLOSE, "hard to dodge up close");
		z.moveTo(p.getX() + 5.5, p.getY(), p.getZ());
		helper.assertTrue(GambitDamage.dodgeChance(p, blow, true) == GambitConfig.DODGE_FAR, "easier from a distance");
		helper.assertTrue(GambitDamage.dodgeChance(p, p.damageSources().lava(), true) == 0f, "lava can't be dodged");
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aVolleyStopsAtItsLimit(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		Zombie z = zombie(helper, 2.5, 5.0);
		GambitMoves.Volley v = new GambitMoves.Volley(GambitConfig.PICKUP_MAX_PER_TARGET);
		for (int i = 0; i < 52; i++) {
			GambitMoves.cardHit(p, z, i % 10 == 9 ? 4f : 2f, v);
		}
		helper.assertTrue(near(140f - z.getHealth(), 36f), "52 Pickup did " + (140f - z.getHealth()));
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void staffComboHits(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		Zombie z = zombie(helper, 2.5, 4.5);
		float[] want = { 7f, 7f, 12f };
		for (int i = 0; i < 3; i++) {
			float before = z.getHealth();
			GambitMoves.staffHit(p, i);
			helper.assertTrue(near(before - z.getHealth(), want[i]), "hit " + (i + 1) + " did " + (before - z.getHealth()));
		}
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void chargedItemUsesUpExactlyOne(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE, 3));
		var e = GambitMoves.throwItem(p);
		helper.assertTrue(p.getMainHandItem().getCount() == 2 && e.stack().getCount() == 1, "one apple of three");
		e.discard();
		helper.assertTrue(!GambitMoves.chargeable(new ItemStack(Items.DIAMOND_SWORD)) && !GambitMoves.chargeable(new ItemStack(Items.SHULKER_BOX))
				&& !GambitMoves.chargeable(new ItemStack(Items.NETHER_STAR)), "never a tool, a box or a star");
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void chargedBlockSparesChestsAndBedrock(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		BlockPos at = new BlockPos(5, 2, 5);
		BlockPos abs = helper.absolutePos(at);
		for (var block : List.of(Blocks.CHEST, Blocks.BEDROCK, Blocks.OBSIDIAN)) {
			helper.setBlock(at, block);
			GambitMoves.blockGoesOff(p, abs, helper.getBlockState(at));
			helper.assertBlockPresent(block, at);
		}
		helper.setBlock(at, Blocks.OAK_PLANKS);
		GambitMoves.blockGoesOff(p, abs, Blocks.STONE.defaultBlockState());
		helper.assertBlockPresent(Blocks.OAK_PLANKS, at); // the block changed since it was charged
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void royalFlushIsLockedUntilMasterMoldFalls(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		p.setAttached(GambitAttachments.ROYAL_FLUSH, false);
		Gambit.setCharge(p, 100f);
		helper.assertTrue(!GambitRoyalFlush.unlocked(p), "locked at first");
		GambitRoyalFlush.unlock(p);
		Gambit.revoke(p);
		helper.assertTrue(GambitRoyalFlush.unlocked(p), "kept when Gambit is lost");
		float sum = 0f;
		for (float d : GambitConfig.ROYAL_DAMAGE) {
			sum += d;
		}
		helper.assertTrue(sum == 40f, "40 in all");
		helper.succeed();
	}
}
