package com.projecthero.mod.gametest;

import com.projecthero.mod.adamwarlock.AdamWarlock;
import com.projecthero.mod.adamwarlock.AdamWarlockConfig;
import com.projecthero.mod.adamwarlock.AdamWarlockDamage;
import com.projecthero.mod.adamwarlock.AdamWarlockMoves;
import com.projecthero.mod.adamwarlock.AdamWarlockPod;
import com.projecthero.mod.adamwarlock.AdamWarlockTransmute;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.PowerGrants;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** v0.18.2 Adam Warlock. Damage checks use ratios (other tests can leave the world on Hard). */
public class AdamWarlockGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper helper, double x, double z) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(x, 2.0, z));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		try { // a fresh mock player is spawn-protected
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	private static ServerPlayer warlock(GameTestHelper helper, double x, double z) {
		ServerPlayer p = mock(helper, x, z);
		helper.assertTrue(AdamWarlock.grant(p), "the grant works");
		return p;
	}

	private static Zombie zombie(GameTestHelper helper, double x, double z, double maxHealth) {
		Zombie zb = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(x, 2.0, z));
		zb.getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealth);
		zb.setHealth((float) maxHealth);
		return zb;
	}

	private static void look(ServerPlayer p, LivingEntity at) {
		p.lookAt(EntityAnchorArgument.Anchor.EYES, at.position().add(0, at.getBbHeight() * 0.55, 0));
	}

	private static boolean near(float got, float expected) {
		float r = got / expected;
		return r > 0.85f && r < 1.15f;
	}

	private static boolean close(double a, double b) {
		return Math.abs(a - b) < 1.0e-3;
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void podMakesAdamWarlockThePrimary(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 1.5, 1.5);
		com.projecthero.mod.kryptonian.Kryptonian.grant(p);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AdamWarlockPod.POD));
		helper.assertTrue(AdamWarlockPod.use(p, InteractionHand.MAIN_HAND), "the pod works");
		helper.assertTrue(AdamWarlock.hasPower(p) && HeroTiers.holdsHero(p, AdamWarlock.KEY), "Adam Warlock is a Hero-Tier power");
		helper.assertTrue(p.getMainHandItem().isEmpty(), "the pod is used up");
		helper.assertTrue(AdamWarlock.cocooned(p), "he is born in the cocoon");
		helper.assertTrue(!com.projecthero.mod.kryptonian.Kryptonian.hasPower(p), "it replaced the Kryptonian (one Primary)");
		helper.assertTrue(!PowerGrants.missingHeroTiers(p).contains(AdamWarlock.KEY) && PowerGrants.NOT_FROM_SERUMS.contains(AdamWarlock.KEY),
				"random serums never give it");
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AdamWarlockPod.POD));
		helper.assertTrue(!AdamWarlockPod.use(p, InteractionHand.MAIN_HAND) && !p.getMainHandItem().isEmpty(), "a second pod is refused and kept");
		AdamWarlock.revoke(p);
		helper.assertTrue(!AdamWarlock.hasPower(p) && p.getMaxHealth() == 20f, "revoke takes it all back");
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void perfectBodyAndEnergyAbsorption(GameTestHelper helper) {
		ServerPlayer p = warlock(helper, 1.5, 1.5);
		helper.assertTrue(p.getMaxHealth() == 40f, "40 health, got " + p.getMaxHealth());
		var src = p.damageSources();
		helper.assertTrue(close(AdamWarlockDamage.reduced(src.generic(), 10f), 2.5f), "75% off an ordinary hit");
		helper.assertTrue(close(AdamWarlockDamage.reduced(src.magic(), 10f), 1.25f), "energy hits are halved again");
		helper.assertTrue(close(AdamWarlockDamage.absorbed(src.generic(), 10f), 2.5f), "a quarter of a hit becomes energy");
		helper.assertTrue(close(AdamWarlockDamage.absorbed(src.magic(), 10f), 7.5f), "energy hits refill three quarters");
		AdamWarlock.setEnergy(p, 10f);
		helper.assertTrue(close(AdamWarlock.energy(p), 10f), "energy can be set");
		AdamWarlock.revoke(p);
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void soulStrainStepsAndOverloads(GameTestHelper helper) {
		ServerPlayer p = warlock(helper, 1.5, 1.5);
		AdamWarlock.setStrain(p, 0f);
		helper.assertTrue(!AdamWarlock.addStrain(p, AdamWarlockConfig.SIPHON_STRAIN), "one siphon doesn't overload");
		helper.assertTrue(close(AdamWarlock.strain(p), AdamWarlockConfig.SIPHON_STRAIN), "strain steps by the siphon's toll");
		helper.assertTrue(!AdamWarlock.strained(p) && !AdamWarlock.magus(p), "20 strain is safe");
		AdamWarlock.setStrain(p, 90f);
		helper.assertTrue(AdamWarlock.magus(p), "85+ is the Magus");
		p.setHealth(30f);
		helper.assertTrue(AdamWarlock.addStrain(p, AdamWarlockConfig.SIPHON_STRAIN), "100 is a Soul Overload");
		helper.assertTrue(close(AdamWarlock.strain(p), AdamWarlockConfig.OVERLOAD_RESET), "strain drops back to 60");
		helper.assertTrue(AdamWarlock.soulLocked(p), "the Soul Gem moves lock");
		helper.assertTrue(close(30f - p.getHealth(), AdamWarlockConfig.OVERLOAD_DAMAGE), "the overload burns 8 health");
		AdamWarlock.revoke(p);
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void cocoonCheatsDeathThenRests(GameTestHelper helper) {
		ServerPlayer p = warlock(helper, 1.5, 1.5);
		helper.assertTrue(AdamWarlock.rebirthRemaining(p) == 0, "the cocoon starts ready");
		helper.assertTrue(AdamWarlock.cheatDeath(p, p.damageSources().generic()), "a lethal hit is saved");
		helper.assertTrue(AdamWarlock.cocooned(p) && p.isAlive(), "he is sealed in the cocoon");
		helper.assertTrue(AdamWarlock.rebirthRemaining(p) > AdamWarlockConfig.REBIRTH_COOLDOWN - 40, "the long cooldown starts");
		AdamWarlock.openCocoon(p);
		helper.assertTrue(!AdamWarlock.cocooned(p), "the cocoon opens");
		helper.assertTrue(!AdamWarlock.cheatDeath(p, p.damageSources().generic()), "no second save while it rests");
		AdamWarlock.revoke(p);
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void transmutationSparesBedrockAndChests(GameTestHelper helper) {
		helper.assertTrue(AdamWarlockTransmute.result(Blocks.COBBLESTONE.defaultBlockState()).is(Blocks.STONE), "cobblestone to stone");
		helper.assertTrue(AdamWarlockTransmute.result(Blocks.SAND.defaultBlockState()).is(Blocks.GLASS), "sand to glass");
		helper.assertTrue(AdamWarlockTransmute.result(Blocks.LAVA.defaultBlockState()).is(Blocks.OBSIDIAN), "lava to obsidian");
		helper.assertTrue(AdamWarlockTransmute.result(Blocks.BEDROCK.defaultBlockState()) == null, "bedrock has no result");
		helper.assertTrue(AdamWarlockTransmute.result(Blocks.DIAMOND_BLOCK.defaultBlockState()) == null, "no economy: diamond stays");
		ServerPlayer p = warlock(helper, 1.5, 1.5);
		BlockPos c = helper.absolutePos(new BlockPos(4, 2, 4));
		var level = helper.getLevel();
		level.setBlockAndUpdate(c.west(), Blocks.COBBLESTONE.defaultBlockState());
		level.setBlockAndUpdate(c.east(), Blocks.COBBLESTONE.defaultBlockState());
		level.setBlockAndUpdate(c, Blocks.CHEST.defaultBlockState());
		level.setBlockAndUpdate(c.north(), Blocks.BEDROCK.defaultBlockState());
		int changed = AdamWarlockTransmute.transmuteAround(p, c);
		helper.assertTrue(changed >= 2, "the cobblestone changed, got " + changed);
		helper.assertTrue(level.getBlockState(c.west()).is(Blocks.STONE) && level.getBlockState(c.east()).is(Blocks.STONE), "one step each");
		helper.assertTrue(level.getBlockState(c).is(Blocks.CHEST), "the chest is untouched");
		helper.assertTrue(level.getBlockState(c.north()).is(Blocks.BEDROCK), "bedrock is untouched");
		AdamWarlock.revoke(p);
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void smallCreaturesTurnToGold(GameTestHelper helper) {
		ServerPlayer p = warlock(helper, 1.5, 1.5);
		Chicken chicken = helper.spawnWithNoFreeWill(EntityType.CHICKEN, new Vec3(3.5, 2.0, 3.5));
		helper.assertTrue(AdamWarlockMoves.turnsToGold(chicken), "a chicken turns to gold");
		helper.assertTrue(AdamWarlockMoves.transmuteCreature(p, chicken) && !chicken.isAlive(), "and is gone");
		Zombie big = zombie(helper, 5.5, 5.5, 100);
		helper.assertTrue(!AdamWarlockMoves.turnsToGold(big), "a 100-health zombie is too big");
		float before = big.getHealth();
		AdamWarlockMoves.transmuteCreature(p, big);
		helper.assertTrue(near(before - big.getHealth(), AdamWarlockConfig.TRANSMUTE_DAMAGE), "it takes the transmute damage instead");
		AdamWarlock.revoke(p);
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void novaAndStrikeHitLikeThor(GameTestHelper helper) {
		ServerPlayer p = warlock(helper, 4.5, 4.5);
		Zombie a = zombie(helper, 2.5, 4.5, 200);
		Zombie b = zombie(helper, 6.5, 4.5, 200);
		float ba = a.getHealth();
		float bb = b.getHealth();
		int n = AdamWarlockMoves.novaBlast(p);
		helper.assertTrue(n == 2, "the nova hits both, got " + n);
		helper.assertTrue(near(ba - a.getHealth(), AdamWarlockConfig.NOVA_DAMAGE) && near(bb - b.getHealth(), AdamWarlockConfig.NOVA_DAMAGE),
				"28 each");
		a.invulnerableTime = 0;
		float before = a.getHealth();
		helper.assertTrue(AdamWarlockMoves.strikeHit(p, a), "the strike lands");
		helper.assertTrue(near(before - a.getHealth(), AdamWarlockConfig.STRIKE_DAMAGE), "26 from the strike");
		AdamWarlock.revoke(p);
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void soulSiphonHealsHalf(GameTestHelper helper) {
		ServerPlayer p = warlock(helper, 1.5, 1.5);
		Zombie z = zombie(helper, 4.5, 4.5, 200);
		p.setHealth(10f);
		AdamWarlock.setEnergy(p, 0f);
		float dealt = AdamWarlockMoves.siphonHit(p, z);
		helper.assertTrue(near(dealt, AdamWarlockConfig.SIPHON_DAMAGE), "26 armour-ignoring, got " + dealt);
		helper.assertTrue(near(p.getHealth() - 10f, dealt * AdamWarlockConfig.SIPHON_HEAL_SHARE), "he heals half of it");
		helper.assertTrue(close(AdamWarlock.energy(p), AdamWarlockConfig.SIPHON_ENERGY), "and gets 10 energy back");
		AdamWarlock.revoke(p);
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void telepathyConfusesMobs(GameTestHelper helper) {
		ServerPlayer p = warlock(helper, 1.5, 4.5);
		Zombie z = zombie(helper, 5.5, 4.5, 100); // under 150: not a boss
		look(p, z);
		float before = z.getHealth();
		helper.assertTrue(AdamWarlockMoves.telepathicWave(p) >= 1, "the wave hits the zombie");
		helper.assertTrue(near(before - z.getHealth(), AdamWarlockConfig.TELEPATHY_DAMAGE), "16 damage");
		helper.assertTrue(AdamWarlockMoves.isConfused(p, z), "the zombie is confused");
		AdamWarlock.revoke(p);
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void portalCarriesAMob(GameTestHelper helper) {
		ServerPlayer p = warlock(helper, 1.5, 1.5);
		Vec3 a = helper.absoluteVec(new Vec3(5.5, 2.0, 1.5));
		Vec3 b = helper.absoluteVec(new Vec3(5.5, 2.0, 6.5));
		AdamWarlockMoves.openPortals(p, a, b, 0f);
		helper.assertTrue(AdamWarlock.portalOpen(p), "the portals are open");
		Zombie z = zombie(helper, 5.5, 1.5, 20);
		helper.assertTrue(AdamWarlockMoves.portalPass(p) >= 1, "something went through");
		helper.assertTrue(z.position().distanceTo(b) < 3.0, "the zombie came out of the other portal");
		AdamWarlock.revoke(p);
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void awarenessCountsThreats(GameTestHelper helper) {
		ServerPlayer p = warlock(helper, 1.5, 1.5);
		zombie(helper, 4.5, 4.5, 20);
		zombie(helper, 5.5, 5.5, 20);
		int[] counts = AdamWarlockMoves.awarenessPulse(p);
		helper.assertTrue(counts[0] >= 2, "both zombies counted, got " + counts[0]);
		helper.assertTrue(AdamWarlock.aware(p), "the outlines are on");
		AdamWarlock.revoke(p);
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void quantumStepStaysInRange(GameTestHelper helper) {
		ServerPlayer p = warlock(helper, 1.5, 1.5);
		// open air well above the test cage: a look along the horizon misses everything, so the step is the full range
		Vec3 sky = helper.absoluteVec(new Vec3(4.5, 60.0, 4.5));
		p.moveTo(sky.x, sky.y, sky.z, -90f, 0f);
		Vec3 to = AdamWarlockMoves.stepDestination(p, AdamWarlockConfig.STEP_RANGE);
		helper.assertTrue(to != null, "there is room to step");
		double d = to.distanceTo(p.position());
		helper.assertTrue(d > AdamWarlockConfig.STEP_RANGE - 1.0 && d <= AdamWarlockConfig.STEP_RANGE + 1.0, "a full 32-block step in the open: " + d);
		AdamWarlock.revoke(p);
		p.discard();
		helper.succeed();
	}
}
