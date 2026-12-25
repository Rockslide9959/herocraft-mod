package com.projecthero.mod.gametest;

import java.util.Map;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.greenlantern.GreenLantern;
import com.projecthero.mod.greenlantern.GreenLanternAbilityManager;
import com.projecthero.mod.greenlantern.GreenLanternArsenal;
import com.projecthero.mod.greenlantern.GreenLanternConfig;
import com.projecthero.mod.greenlantern.GreenLanternConstructAttacks;
import com.projecthero.mod.greenlantern.GreenLanternEnergy;
import com.projecthero.mod.greenlantern.GreenLanternRanks;
import com.projecthero.mod.greenlantern.construct.Construct;
import com.projecthero.mod.greenlantern.construct.ConstructType;
import com.projecthero.mod.greenlantern.construct.GreenLanternConstructLimit;
import com.projecthero.mod.greenlantern.construct.GreenLanternConstructs;
import com.projecthero.mod.greenlantern.data.GreenLanternPoints;
import com.projecthero.mod.greenlantern.data.GreenLanternState;
import com.projecthero.mod.greenlantern.entity.HardLightConstructEntity;
import com.projecthero.mod.greenlantern.entity.HardLightConstructEntity.Shape;
import com.projecthero.mod.greenlantern.mech.GreenLanternMech;
import com.projecthero.mod.greenlantern.mech.GreenLanternMechConfig;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Green Lantern balance (user: "Green lantern needs to be balanced"): every attack construct's own cooldown, the six
 * construct points (counted live, so they come back however a construct ends), the mech needing all six, and the tripled costs.
 */
public class GreenLanternBalanceV01811GameTests implements FabricGameTest {
	@SuppressWarnings("removal")
	private static ServerPlayer lantern(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		for (BlockPos pos : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, 1, 0)), helper.absolutePos(new BlockPos(7, 1, 7)))) {
			helper.getLevel().setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
		}
		Vec3 at = helper.absoluteVec(new Vec3(4.0, 2.0, 2.0));
		player.moveTo(at.x, at.y, at.z, 0f, 0f);
		player.setYHeadRot(0f);
		GreenLantern.bond(player);
		setCharge(player, GreenLanternConfig.MAX_RING_CHARGE * 0.5f); // no Willpower Surge either way
		return player;
	}

	private static void setCharge(ServerPlayer player, float charge) {
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = charge;
		GreenLantern.save(player, s);
	}

	private static float charge(ServerPlayer player) {
		return GreenLantern.state(player).ringCharge;
	}

	private static Husk husk(GameTestHelper helper, double x, double z) {
		Husk h = EntityType.HUSK.create(helper.getLevel());
		Vec3 at = helper.absoluteVec(new Vec3(x, 2.0, z));
		h.moveTo(at.x, at.y, at.z, 180f, 0f);
		h.setNoAi(true);
		h.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
		h.setHealth(200);
		helper.getLevel().addFreshEntity(h);
		return h;
	}

	private static int used(ServerPlayer p) {
		return GreenLanternConstructLimit.used(p);
	}

	private static int cooldown(ServerPlayer p, ConstructType t) {
		return GreenLanternConstructs.cooldownRemainingFor(p, t);
	}

	private static void deploy(ServerPlayer p, ConstructType t) {
		GreenLanternConstructs.deploy(p, t);
	}

	// ---------------------------------------------------------------- cooldowns

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyAttackConstructHasACooldownInItsRange(GameTestHelper helper) {
		Map<ConstructType, int[]> ranges = Map.ofEntries(
				Map.entry(ConstructType.BOXING_GLOVE, new int[] { 4, 6 }), Map.entry(ConstructType.EMERALD_BOW, new int[] { 4, 6 }),
				Map.entry(ConstructType.BEAR_TRAP, new int[] { 4, 6 }), Map.entry(ConstructType.WRECKING_BALL, new int[] { 4, 6 }),
				Map.entry(ConstructType.FLY_SWATTER, new int[] { 8, 10 }), Map.entry(ConstructType.CATAPULT, new int[] { 8, 10 }),
				Map.entry(ConstructType.BULLDOZER, new int[] { 8, 10 }), Map.entry(ConstructType.EMERALD_CANNON, new int[] { 8, 10 }),
				Map.entry(ConstructType.EMERALD_TENTACLES, new int[] { 15, 20 }), Map.entry(ConstructType.MED_BAY, new int[] { 15, 20 }),
				Map.entry(ConstructType.FIGHTER_JET, new int[] { 30, 40 }), Map.entry(ConstructType.EMERALD_DRAGON, new int[] { 30, 40 }),
				Map.entry(ConstructType.ENERGY_BLADE, new int[] { 6, 6 }), Map.entry(ConstructType.EMERALD_MACE, new int[] { 8, 8 }),
				Map.entry(ConstructType.SENTRY_TURRET, new int[] { 20, 20 }));
		ranges.forEach((t, r) -> {
			int cd = GreenLanternConstructs.fullCooldown(t);
			helper.assertTrue(cd >= r[0] * 20 && cd <= r[1] * 20, t + " cools down in " + cd / 20f + " s");
		});
		for (ConstructType t : new ConstructType[] { ConstructType.MIRROR_SHIELD, ConstructType.GRAPPLING_CLAW, ConstructType.PLATFORM,
				ConstructType.BRIDGE, ConstructType.LANTERN_LIGHT, ConstructType.CARRY_PLATFORM }) {
			helper.assertTrue(GreenLanternConstructs.fullCooldown(t) == 0, t + " is utility: no cooldown");
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aCooldownBlocksItsOwnConstructOnly(GameTestHelper helper) {
		ServerPlayer p = lantern(helper);
		float before = charge(p);
		deploy(p, ConstructType.BOXING_GLOVE);
		helper.assertTrue(charge(p) == before - GreenLanternConfig.GLOVE_COST, "the glove went off");
		helper.assertTrue(cooldown(p, ConstructType.BOXING_GLOVE) > 0, "and started its cooldown");
		helper.assertTrue(cooldown(p, ConstructType.BULLDOZER) == 0, "nobody else's");
		deploy(p, ConstructType.BOXING_GLOVE);
		helper.assertTrue(charge(p) == before - GreenLanternConfig.GLOVE_COST, "a second glove is refused and costs nothing");
		deploy(p, ConstructType.BULLDOZER);
		helper.assertTrue(charge(p) == before - GreenLanternConfig.GLOVE_COST - GreenLanternConfig.DOZER_COST, "the dozer still works");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aFailedUseStartsNoCooldown(GameTestHelper helper) {
		ServerPlayer p = lantern(helper);
		float before = charge(p);
		deploy(p, ConstructType.EMERALD_TENTACLES); // nobody to grab
		helper.assertTrue(cooldown(p, ConstructType.EMERALD_TENTACLES) == 0 && charge(p) == before, "no target: no cooldown, no cost");
		setCharge(p, GreenLanternConfig.EMERGENCY_RESERVE + 10f);
		deploy(p, ConstructType.BOXING_GLOVE);
		deploy(p, ConstructType.MED_BAY);
		helper.assertTrue(cooldown(p, ConstructType.BOXING_GLOVE) == 0 && cooldown(p, ConstructType.MED_BAY) == 0, "no charge: no cooldown");
		GreenLanternArsenal.holdStart(p, ConstructType.EMERALD_CANNON);
		helper.assertFalse(GreenLanternArsenal.holding(p, ConstructType.EMERALD_CANNON), "no charge: the cannon does not even form");
		helper.assertTrue(charge(p) == GreenLanternConfig.EMERGENCY_RESERVE + 10f, "and the reserve is untouched");
		setCharge(p, before);
		deploy(p, ConstructType.EMERALD_WARRIOR);
		deploy(p, ConstructType.EMERALD_DRAGON);
		float full = charge(p);
		deploy(p, ConstructType.MED_BAY);
		helper.assertTrue(cooldown(p, ConstructType.MED_BAY) == 0 && charge(p) == full, "no room: no cooldown, no cost");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theBowCoolsDownOnceItIsFired(GameTestHelper helper) {
		ServerPlayer p = lantern(helper);
		GreenLanternArsenal.holdStart(p, ConstructType.EMERALD_BOW);
		helper.assertTrue(GreenLanternArsenal.holding(p, ConstructType.EMERALD_BOW) && cooldown(p, ConstructType.EMERALD_BOW) == 0,
				"drawing it starts nothing");
		GreenLanternArsenal.holdRelease(p, ConstructType.EMERALD_BOW);
		helper.assertTrue(cooldown(p, ConstructType.EMERALD_BOW) > 0, "letting go does");
		GreenLanternArsenal.holdStart(p, ConstructType.EMERALD_BOW);
		helper.assertFalse(GreenLanternArsenal.holding(p, ConstructType.EMERALD_BOW), "and it can't be drawn again yet");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void theJetAndDragonCoolDownOnceTheyAreGone(GameTestHelper helper) {
		ServerPlayer p = lantern(helper);
		deploy(p, ConstructType.FIGHTER_JET);
		deploy(p, ConstructType.EMERALD_DRAGON);
		helper.assertTrue(used(p) == 6, "both are out, used " + used(p));
		helper.assertTrue(cooldown(p, ConstructType.FIGHTER_JET) == 0 && cooldown(p, ConstructType.EMERALD_DRAGON) == 0, "no cooldown while they fly");
		// the jet runs out its time; the dragon is dismissed
		HardLightConstructEntity jet = GreenLanternArsenal.live(p.getUUID()).stream().filter(e -> e.shape() == Shape.JET).findFirst().orElseThrow();
		jet.tickCount = GreenLanternConfig.JET_TICKS;
		helper.runAfterDelay(5, () -> {
			helper.assertTrue(jet.isRemoved() && used(p) == 3, "the jet left and gave its points back, used " + used(p));
			helper.assertTrue(cooldown(p, ConstructType.FIGHTER_JET) > 0, "its cooldown runs from its end");
			helper.assertTrue(cooldown(p, ConstructType.EMERALD_DRAGON) == 0, "the dragon is still out");
			GreenLanternAbilityManager.clearConstructs(p);
			helper.assertTrue(cooldown(p, ConstructType.EMERALD_DRAGON) > 0 && used(p) == 0, "dismissing the dragon starts its cooldown");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theBladeAndTheMaceCoolDownOncePutAway(GameTestHelper helper) {
		ServerPlayer p = lantern(helper);
		deploy(p, ConstructType.ENERGY_BLADE); // form it
		deploy(p, ConstructType.ENERGY_BLADE); // on
		helper.assertTrue(cooldown(p, ConstructType.ENERGY_BLADE) == 0, "nothing while it is out");
		deploy(p, ConstructType.ENERGY_BLADE); // off
		helper.assertTrue(cooldown(p, ConstructType.ENERGY_BLADE) > 0, "switched off: it cools down");
		deploy(p, ConstructType.ENERGY_BLADE);
		helper.assertFalse(GreenLanternConstructs.of(p.getUUID()).stream().anyMatch(c -> c.type == ConstructType.ENERGY_BLADE && c.toggledOn),
				"and can't be switched straight back on");
		deploy(p, ConstructType.EMERALD_MACE);
		helper.assertTrue(GreenLanternArsenal.maceOn(p) && cooldown(p, ConstructType.EMERALD_MACE) == 0, "the mace is out");
		deploy(p, ConstructType.EMERALD_MACE);
		helper.assertTrue(!GreenLanternArsenal.maceOn(p) && cooldown(p, ConstructType.EMERALD_MACE) > 0, "put away: it cools down");
		deploy(p, ConstructType.EMERALD_MACE);
		helper.assertFalse(GreenLanternArsenal.maceOn(p), "and doesn't come back yet");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void dismissingIsNoWayRoundTheTurretOrTheBlade(GameTestHelper helper) {
		ServerPlayer p = lantern(helper);
		deploy(p, ConstructType.SENTRY_TURRET);
		deploy(p, ConstructType.ENERGY_BLADE);
		deploy(p, ConstructType.ENERGY_BLADE);
		GreenLanternAbilityManager.clearConstructs(p);
		helper.assertTrue(cooldown(p, ConstructType.SENTRY_TURRET) > 0 && cooldown(p, ConstructType.ENERGY_BLADE) > 0, "N starts both cooldowns");
		helper.succeed();
	}

	// ---------------------------------------------------------------- the limit

	@GameTest(template = EMPTY_STRUCTURE)
	public void theLimitRefusesAtSixButTogglesAndFreeOnesStillWork(GameTestHelper helper) {
		ServerPlayer p = lantern(helper);
		deploy(p, ConstructType.ENERGY_BLADE);
		deploy(p, ConstructType.EMERALD_MACE);
		deploy(p, ConstructType.HARD_LIGHT_DRONE);
		deploy(p, ConstructType.EMERALD_WARRIOR);
		helper.assertTrue(used(p) == 6, "1 + 1 + 1 + 3, used " + used(p));
		float before = charge(p);
		deploy(p, ConstructType.ATMOSPHERE_BUBBLE);
		deploy(p, ConstructType.EMERALD_DRAGON);
		helper.assertTrue(used(p) == 6 && charge(p) == before, "nothing more fits, nothing is spent");
		helper.assertTrue(GreenLanternConstructAttacks.liveCount(p.getUUID(), Shape.WARRIOR) == 1, "and nothing older was removed");
		deploy(p, ConstructType.LANTERN_LIGHT);
		helper.assertTrue(GreenLanternConstructs.hasActive(p.getUUID(), ConstructType.LANTERN_LIGHT), "the light is free");
		deploy(p, ConstructType.ENERGY_BLADE);
		helper.assertTrue(GreenLanternConstructs.of(p.getUUID()).stream().anyMatch(c -> c.type == ConstructType.ENERGY_BLADE && c.toggledOn),
				"the blade still switches on");
		deploy(p, ConstructType.EMERALD_MACE);
		helper.assertFalse(GreenLanternArsenal.maceOn(p), "the mace still puts away");
		deploy(p, ConstructType.HARD_LIGHT_DRONE);
		helper.assertTrue(used(p) == 4, "and so does the drone, used " + used(p));
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aSnareIsTwoPointsHoweverManyItHolds(GameTestHelper helper) {
		ServerPlayer p = lantern(helper);
		husk(helper, 2.5, 5.5);
		husk(helper, 4.0, 5.5);
		husk(helper, 5.5, 5.5);
		deploy(p, ConstructType.CHAIN_SNARE);
		helper.assertTrue(GreenLanternConstructAttacks.liveCount(p.getUUID(), Shape.CHAINS) >= 3, "three foes snared");
		helper.assertTrue(used(p) == 2, "one cast is 2 points, used " + used(p));
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void pointsComeBackWhenAConstructBreaksRunsOutOrRunsDry(GameTestHelper helper) {
		ServerPlayer p = lantern(helper);
		Husk h = husk(helper, 4.0, 5.5);
		p.lookAt(EntityAnchorArgument.Anchor.EYES, h.getEyePosition());
		deploy(p, ConstructType.CONTAINMENT_CAGE);
		helper.assertTrue(used(p) == 2, "the cage is up, used " + used(p));
		Construct cage = GreenLanternConstructs.of(p.getUUID()).get(0);
		GreenLanternConstructs.damageConstruct(cage, 100000f, p);
		helper.assertTrue(used(p) == 0, "broken, used " + used(p));
		deploy(p, ConstructType.MED_BAY);
		GreenLanternArsenal.live(p.getUUID()).get(0).tickCount = GreenLanternConfig.MEDBAY_TICKS;
		deploy(p, ConstructType.EMERALD_WARRIOR);
		helper.assertTrue(used(p) == 5, "a Med Bay and a Warrior, used " + used(p));
		helper.runAfterDelay(5, () -> {
			helper.assertTrue(used(p) == 3, "the Med Bay timed out, used " + used(p));
			setCharge(p, GreenLanternConfig.EMERGENCY_RESERVE);
			helper.runAfterDelay(5, () -> {
				helper.assertTrue(used(p) == 0, "the Warrior went with the last of the charge, used " + used(p));
				helper.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void pointsComeBackOnDismissLogoutAndDeath(GameTestHelper helper) {
		ServerPlayer p = lantern(helper);
		deploy(p, ConstructType.ENERGY_BLADE);
		deploy(p, ConstructType.HARD_LIGHT_DRONE);
		deploy(p, ConstructType.EMERALD_WARRIOR);
		helper.runAfterDelay(3, () -> {
			helper.assertTrue(p.getAttachedOrElse(ModAttachments.GREEN_LANTERN_POINTS, GreenLanternPoints.EMPTY).used() == 5, "the HUD hears 5");
			GreenLanternAbilityManager.clearConstructs(p);
			helper.assertTrue(used(p) == 0, "N frees them, used " + used(p));
			deploy(p, ConstructType.EMERALD_DRAGON);
			deploy(p, ConstructType.EMERALD_MACE);
			GreenLantern.clearTransient(p); // logout, a dimension change, respawn
			helper.assertTrue(used(p) == 0, "leaving frees them, used " + used(p));
			helper.assertTrue(p.getAttachedOrElse(ModAttachments.GREEN_LANTERN_POINTS, GreenLanternPoints.EMPTY).used() == 0, "the HUD hears 0");
			helper.assertTrue(cooldown(p, ConstructType.EMERALD_DRAGON) > 0, "relogging is no way round the dragon's cooldown");
			deploy(p, ConstructType.FIGHTER_JET);
			helper.assertTrue(used(p) == 3, "a jet is out");
			p.kill(); // a real death, through the damage path
			helper.assertTrue(used(p) == 0 && cooldown(p, ConstructType.FIGHTER_JET) > 0, "death frees it and starts its cooldown");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void theMechNeedsEveryPoint(GameTestHelper helper) {
		ServerPlayer p = lantern(helper);
		deploy(p, ConstructType.ENERGY_BLADE);
		float before = charge(p);
		deploy(p, ConstructType.HARD_LIGHT_MECH);
		helper.assertTrue(GreenLanternMech.mechOf(p) == null && charge(p) == before, "refused with a blade out, nothing spent");
		helper.assertTrue(GreenLanternConstructs.hasActive(p.getUUID(), ConstructType.ENERGY_BLADE), "the blade is left alone");
		GreenLanternAbilityManager.clearConstructs(p);
		deploy(p, ConstructType.LANTERN_LIGHT); // free: not in the way
		deploy(p, ConstructType.HARD_LIGHT_MECH);
		helper.assertTrue(GreenLanternMech.mechOf(p) != null && used(p) == 6, "it forms and takes all six, used " + used(p));
		GreenLanternMech.mechOf(p).finishAssembly();
		float inside = charge(p);
		deploy(p, ConstructType.ATMOSPHERE_BUBBLE);
		helper.assertTrue(charge(p) == inside && !GreenLanternConstructs.hasActive(p.getUUID(), ConstructType.ATMOSPHERE_BUBBLE),
				"nothing that costs points forms while piloting");
		deploy(p, ConstructType.HARD_LIGHT_MECH); // the key again climbs out, limit or no limit
		helper.succeedWhen(() -> helper.assertTrue(GreenLanternMech.mechOf(p) == null && used(p) == 0, "climbing out frees them, used " + used(p)));
	}

	// ---------------------------------------------------------------- costs

	@GameTest(template = EMPTY_STRUCTURE)
	public void attackConstructsCostThreeTimesAndTheRestDoesNot(GameTestHelper helper) {
		Object[][] costs = {
				{ ConstructType.ENERGY_BLADE, 0f, 6f }, { ConstructType.SENTRY_TURRET, 60f, 3f }, { ConstructType.BATTERING_RAM, 60f, 0f },
				{ ConstructType.BUZZSAW, 105f, 0f }, { ConstructType.ANVIL_DROP, 180f, 0f }, { ConstructType.CHAIN_SNARE, 210f, 0f },
				{ ConstructType.EMERALD_WARRIOR, 360f, 9f }, { ConstructType.SNIPER_RIFLE, 60f, 3f }, { ConstructType.BOXING_GLOVE, 135f, 0f },
				{ ConstructType.FLY_SWATTER, 180f, 0f }, { ConstructType.CATAPULT, 195f, 0f }, { ConstructType.EMERALD_TENTACLES, 240f, 0f },
				{ ConstructType.WRECKING_BALL, 165f, 0f }, { ConstructType.EMERALD_CANNON, 150f, 0f }, { ConstructType.EMERALD_BOW, 105f, 0f },
				{ ConstructType.BULLDOZER, 180f, 0f }, { ConstructType.BEAR_TRAP, 90f, 0f }, { ConstructType.FIGHTER_JET, 300f, 12f },
				{ ConstructType.EMERALD_DRAGON, 360f, 15f }, { ConstructType.EMERALD_MACE, 0f, 6f },
				// unchanged
				{ ConstructType.HARD_LIGHT_WALL, 20f, 1f }, { ConstructType.PLATFORM, 20f, 1f }, { ConstructType.BRIDGE, 20f, 1f },
				{ ConstructType.CONTAINMENT_CAGE, 20f, 1f }, { ConstructType.MED_BAY, 90f, 5f }, { ConstructType.MIRROR_SHIELD, 30f, 6f },
				{ ConstructType.GRAPPLING_CLAW, 20f, 0f }, { ConstructType.LAUNCH_PAD, 20f, 0f },
				{ ConstructType.HARD_LIGHT_MECH, GreenLanternMechConfig.FORM_COST, GreenLanternMechConfig.UPKEEP_PER_SEC } };
		for (Object[] c : costs) {
			ConstructType t = (ConstructType) c[0];
			helper.assertTrue(t.initialCost() == (float) c[1] && t.upkeepPerSec() == (float) c[2],
					t + " costs " + t.initialCost() + " + " + t.upkeepPerSec() + " a second");
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void ranksDiscountTheNewCostsAndARefundGivesBackWhatWasTaken(GameTestHelper helper) {
		ServerPlayer p = lantern(helper);
		GreenLanternRanks.setRank(p, 5);
		float before = charge(p);
		deploy(p, ConstructType.BOXING_GLOVE);
		helper.assertTrue(Math.abs(before - charge(p) - GreenLanternConfig.GLOVE_COST * 0.8f) < 0.01f, "x0.8 at Corps Legend");
		float mid = charge(p);
		GreenLanternEnergy.spend(p, 100f);
		GreenLanternEnergy.refund(p, 100f);
		helper.assertTrue(Math.abs(charge(p) - mid) < 0.01f, "a refund is exactly the discounted cost, off by " + (charge(p) - mid));
		// the check before drawing counts the discount too
		setCharge(p, GreenLanternConfig.EMERGENCY_RESERVE + GreenLanternConfig.BOW_COST * 0.8f + 0.5f);
		GreenLanternArsenal.holdStart(p, ConstructType.EMERALD_BOW);
		helper.assertTrue(GreenLanternArsenal.holding(p, ConstructType.EMERALD_BOW), "the discounted price is enough to draw the bow");
		GreenLanternArsenal.holdRelease(p, ConstructType.EMERALD_BOW);
		helper.assertTrue(charge(p) >= GreenLanternConfig.EMERGENCY_RESERVE, "and the reserve is never touched");
		helper.succeed();
	}
}
