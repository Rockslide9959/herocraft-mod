package com.projecthero.mod.gametest;

import java.util.UUID;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.item.ModItems;
import com.projecthero.mod.power.StormEnergy;
import com.projecthero.mod.power.ThorPowers;
import com.projecthero.mod.power.ThorStormFlight;
import com.projecthero.mod.worthiness.Worthiness;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5: Thor's weapon-less storm flight ({@link ThorStormFlight}): 30 s of flight, then a 10 s wait. Ticks are driven by calling
 * {@link ThorPowers#serverTick} directly, so every assertion is on step sizes (one call = one tick of flight), never on elapsed time.
 * Each test has its own batch, high above the structure (never on the ground, so landing never ends a flight early).
 */
public class ThorStormFlightGameTests implements FabricGameTest {
	private static final int ALT = 60;

	private static ServerPlayer thor(GameTestHelper helper, net.minecraft.world.item.Item main) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 pos = helper.absoluteVec(new Vec3(1.5, 2.0 + ALT, 1.5));
		p.moveTo(pos.x, pos.y, pos.z, 0.0f, 0.0f);
		p.setNoGravity(true);
		Worthiness.setScore(p, Worthiness.TEST_WORTHY_SCORE);
		p.setAttached(ModAttachments.BOUND_HAMMER_ID, UUID.randomUUID());
		p.getInventory().selected = 0;
		p.setItemInHand(InteractionHand.MAIN_HAND, main == null ? ItemStack.EMPTY : new ItemStack(main));
		p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
		StormEnergy.set(p, StormEnergy.MAX);
		return p;
	}

	private static void ticks(ServerPlayer p, int n) {
		for (int i = 0; i < n; i++) {
			ThorPowers.serverTick(p);
		}
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "thor_storm_flight_takeoff")
	public void hammerlessThorCanFly(GameTestHelper helper) {
		ServerPlayer p = thor(helper, null);
		ThorPowers.toggleFlight(p);
		helper.assertTrue(ThorPowers.isFlying(p), "empty-handed Thor takes off");
		helper.assertTrue(ThorStormFlight.active(p), "as a storm flight");
		helper.assertTrue(p.getAbilities().flying && p.getAbilities().mayfly, "really flying");
		int before = ThorStormFlight.flownTicks(p);
		ticks(p, 5);
		helper.assertTrue(ThorStormFlight.flownTicks(p) - before == 5, "each tick counts one tick of the 30 s (got "
				+ (ThorStormFlight.flownTicks(p) - before) + ")");
		helper.assertTrue(Math.abs(StormEnergy.get(p) - StormEnergy.MAX) < 0.01f, "no Storm Energy drain");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "thor_storm_flight_limit")
	public void flightEndsAtThirtySeconds(GameTestHelper helper) {
		helper.assertTrue(ThorStormFlight.LIMIT_TICKS == 600, "30 s limit");
		ServerPlayer p = thor(helper, null);
		ThorPowers.toggleFlight(p);
		ticks(p, ThorStormFlight.LIMIT_TICKS - 1);
		helper.assertTrue(ThorPowers.isFlying(p), "still flying one tick before 30 s");
		ticks(p, 1);
		helper.assertFalse(ThorPowers.isFlying(p), "flight ends at 30 s");
		helper.assertFalse(ThorStormFlight.active(p), "the storm flight is over");
		helper.assertFalse(p.getAbilities().flying || p.getAbilities().mayfly, "vanilla flight off: he drops");
		helper.assertTrue(ThorStormFlight.waitTicks(p) == ThorStormFlight.COOLDOWN_TICKS, "the 10 s wait starts (got "
				+ ThorStormFlight.waitTicks(p) + ")");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "thor_storm_flight_wait")
	public void reflightRefusedDuringWaitAllowedAfter(GameTestHelper helper) {
		helper.assertTrue(ThorStormFlight.COOLDOWN_TICKS == 200, "10 s wait");
		ServerPlayer p = thor(helper, null);
		ThorPowers.toggleFlight(p);
		ticks(p, 20);
		ThorPowers.toggleFlight(p); // landing early also starts the wait
		helper.assertFalse(ThorPowers.isFlying(p), "landed");
		helper.assertTrue(ThorStormFlight.waitTicks(p) == ThorStormFlight.COOLDOWN_TICKS, "landing early starts the 10 s wait");
		ThorPowers.toggleFlight(p);
		helper.assertFalse(ThorPowers.isFlying(p), "re-flight refused during the wait");
		// the wait runs out (moved to now rather than waiting 200 ticks)
		p.setAttached(ModAttachments.THOR_STORM_FLIGHT_READY, helper.getLevel().getGameTime());
		helper.assertTrue(ThorStormFlight.waitTicks(p) == 0, "wait over");
		ThorPowers.toggleFlight(p);
		helper.assertTrue(ThorPowers.isFlying(p) && ThorStormFlight.active(p), "flies again after the wait");
		helper.assertTrue(ThorStormFlight.flownTicks(p) == 0, "with the full 30 s again");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "thor_storm_flight_hammer")
	public void holdingHammerFliesWithNoLimit(GameTestHelper helper) {
		ServerPlayer p = thor(helper, ModItems.MJOLNIR);
		ThorPowers.toggleFlight(p);
		helper.assertTrue(ThorPowers.isFlying(p), "Mjolnir flight");
		helper.assertFalse(ThorStormFlight.active(p), "not a storm flight");
		ticks(p, ThorStormFlight.LIMIT_TICKS + 20);
		helper.assertTrue(ThorPowers.isFlying(p), "still flying past 30 s with the hammer");
		helper.assertTrue(ThorStormFlight.waitTicks(p) == 0, "no wait from hammer flight");

		// and catching a weapon mid storm flight hands over to normal flight
		ServerPlayer q = thor(helper, null);
		ThorPowers.toggleFlight(q);
		ticks(q, 40);
		q.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MJOLNIR));
		ticks(q, 1);
		helper.assertTrue(ThorPowers.isFlying(q) && !ThorStormFlight.active(q), "caught Mjolnir: normal flight");
		ticks(q, ThorStormFlight.LIMIT_TICKS);
		helper.assertTrue(ThorPowers.isFlying(q), "no limit after the hand-off");
		helper.assertTrue(ThorStormFlight.waitTicks(q) == 0, "and no wait");
		helper.succeed();
	}
}
