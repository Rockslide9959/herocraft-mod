package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.greenlantern.GreenLantern;
import com.projecthero.mod.greenlantern.GreenLanternAbilityManager;
import com.projecthero.mod.greenlantern.GreenLanternBattery;
import com.projecthero.mod.greenlantern.GreenLanternCombat;
import com.projecthero.mod.greenlantern.GreenLanternConfig;
import com.projecthero.mod.greenlantern.GreenLanternEnergy;
import com.projecthero.mod.greenlantern.GreenLanternFlight;
import com.projecthero.mod.greenlantern.GreenLanternOath;
import com.projecthero.mod.greenlantern.GreenLanternShield;
import com.projecthero.mod.greenlantern.GreenLanternSuit;
import com.projecthero.mod.greenlantern.block.GreenLanternBlocks;
import com.projecthero.mod.greenlantern.construct.ConstructType;
import com.projecthero.mod.greenlantern.construct.GreenLanternConstructs;
import com.projecthero.mod.greenlantern.data.GreenLanternState;
import com.projecthero.mod.greenlantern.item.GreenLanternSuitArmor;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.maxsteel.MaxSteel;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Block;

/**
 * Server-side coverage for Green Lantern: cross-tier exclusivity, the Ring Charge pool (clamping,
 * emergency reserve, cooldowns), construct slot-cap accounting, and lifecycle cleanup. Movement,
 * worldgen and the Will Trial's wave flow are gametest-unfriendly (real terrain / real time) and
 * belong to the manual test plan; what is checked here is every rule the server enforces around them.
 */
public class GreenLanternGameTests implements FabricGameTest {

	private static ServerPlayer bonded(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		GreenLantern.bond(player);
		// v0.15.16: bonding picks a random suit -- start these tests from the Default one
		GreenLanternState s = GreenLantern.state(player).copy();
		s.suitStyle = 0;
		GreenLantern.save(player, s);
		return player;
	}

	// ---------------- usable unsuited ----------------

	@GameTest(template = EMPTY_STRUCTURE)
	public void ringBoltWorksWithoutTheSuitOn(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		helper.assertFalse(GreenLantern.isSuited(player), "this test needs an unsuited player");
		float before = GreenLantern.state(player).ringCharge;
		// v0.15.15: a quick tap of R (press + release) fires the bolt
		GreenLanternAbilityManager.handle(player, AbilitySlot.SLOT_1, true);
		GreenLanternAbilityManager.handle(player, AbilitySlot.SLOT_1, false);
		helper.assertTrue(GreenLantern.state(player).ringCharge == before - GreenLanternConfig.BOLT_COST,
				"Ring Bolt should spend its charge cost even while unsuited");
		helper.assertFalse(GreenLantern.abilityReady(player, "ring_bolt"),
				"Ring Bolt should set its cooldown even while unsuited");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void flightTogglesOnWithoutTheSuitOn(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		helper.assertFalse(GreenLantern.isSuited(player), "this test needs an unsuited player");
		// v0.11.5: Ring Flight moved off ability slot 3 (X now fires Ring Grapple) to a double-tap of the
		// vanilla jump key -- GreenLanternAbilityManager#toggleFlight is the server-side landing spot both
		// that gesture and this test now go through directly.
		GreenLanternAbilityManager.toggleFlight(player);
		helper.assertTrue(GreenLanternFlight.isFlying(player), "Ring Flight should engage even while unsuited");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void suitingDownDoesNotInterruptFlightOrTheBarrier(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternFlight.onEnter(player);
		player.setAttached(com.projecthero.mod.attachment.ModAttachments.GREEN_LANTERN_BARRIER_HP,
				GreenLanternConfig.SHIELD_HP);

		// Fast-forward a suit-down animation that's already in progress to its completion tick.
		GreenLanternState s = GreenLantern.state(player).copy();
		s.suited = true;
		s.suitAnimDir = GreenLanternState.SUIT_SUITING_DOWN;
		s.suitAnimStartTick = player.level().getGameTime() - GreenLanternConfig.SUIT_UP_TICKS;
		GreenLantern.save(player, s);
		com.projecthero.mod.greenlantern.GreenLanternSuit.tick(player);

		helper.assertFalse(GreenLantern.state(player).suited, "the suit should have finished retracting");
		helper.assertTrue(GreenLanternFlight.isFlying(player),
				"suiting down must not interrupt an in-progress unsuited-capable flight");
		helper.assertTrue(player.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.GREEN_LANTERN_BARRIER_HP, 0f)
				== GreenLanternConfig.SHIELD_HP, "suiting down must not dismiss an active barrier");
		helper.succeed();
	}

	// ---------------- flight (v0.11.2: speed/animation parity with the Flight power) ----------------

	@GameTest(template = EMPTY_STRUCTURE)
	public void ringFlightCruiseSpeedMatchesTheFlightPower(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		GreenLantern.save(player, s);
		GreenLanternFlight.onEnter(player);
		GreenLanternFlight.tick(player, false);
		helper.assertTrue(player.getAbilities().getFlyingSpeed()
				== GreenLanternConfig.FLIGHT_FLYING_SPEED,
				"Ring Flight's cruise speed should be its own FLIGHT_FLYING_SPEED (30 blocks/s sprinting), was "
						+ player.getAbilities().getFlyingSpeed());
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void ringFlightBoostIsFasterAndCostsDouble(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		GreenLantern.save(player, s);
		GreenLanternFlight.onEnter(player);
		float plain = GreenLanternFlight.tick(player, false), boosted = GreenLanternFlight.tick(player, true);
		helper.assertTrue(plain > 0f && Math.abs(boosted - plain * 2f) < 1e-5f, "boosting costs double: " + plain + " -> " + boosted);
		com.projecthero.mod.flight.FlightSpeeds speeds = com.projecthero.mod.flight.FlightSpeeds.of(player);
		helper.assertTrue(speeds != null && speeds.boost > speeds.sprint && speeds.sprint > speeds.cruise, "boost > sprint > cruise: " + speeds);
		helper.succeed();
	}

	// ---------------- cross-tier exclusivity ----------------

	@GameTest(template = EMPTY_STRUCTURE)
	public void bondingGrantsThePower(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		helper.assertTrue(GreenLantern.hasPower(player), "bond() should grant the power");
		helper.assertTrue(GreenLantern.state(player).ringCharge == GreenLanternConfig.MAX_RING_CHARGE,
				"a freshly bonded ring should start at full charge");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void bondingRefusesASecondTime(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		boolean second = GreenLantern.bond(player);
		helper.assertFalse(second, "bonding an already-bonded player must be a no-op");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void wipeAllStripsGreenLanternWhenGrantingAnotherTier(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		HeroTiers.wipeAll(player);
		MaxSteel.bond(player);
		helper.assertFalse(GreenLantern.hasPower(player), "wipeAll() should have stripped Green Lantern");
		helper.assertTrue(MaxSteel.hasPower(player), "Max Steel should now be the sole power");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void hasHeroTierReportsGreenLantern(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		helper.assertTrue(HeroTiers.hasHeroTier(player), "HeroTiers.hasHeroTier must see a bonded Green Lantern");
		helper.succeed();
	}

	// ---------------- Ring Charge ----------------

	@GameTest(template = EMPTY_STRUCTURE)
	public void spendClampsAtZeroAndNeverGoesNegative(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = 100f;
		GreenLantern.save(player, s);
		boolean ok = GreenLanternEnergy.spend(player, 5000f);
		helper.assertFalse(ok, "spend() must refuse a cost greater than the spendable pool");
		helper.assertTrue(GreenLantern.state(player).ringCharge == 100f, "a refused spend must not touch the pool");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spendCannotDipIntoTheEmergencyReserve(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.EMERGENCY_RESERVE; // exactly the reserve, nothing spendable
		GreenLantern.save(player, s);
		helper.assertFalse(GreenLanternEnergy.canSpend(player, 1f),
				"only the emergency reserve remains -- canSpend must refuse even 1 point");
		boolean ok = GreenLanternEnergy.spend(player, 1f);
		helper.assertFalse(ok, "spend() must refuse to touch the emergency reserve");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spendEmergencyCanDrainBelowTheReserve(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.EMERGENCY_RESERVE;
		GreenLantern.save(player, s);
		boolean ok = GreenLanternEnergy.spendEmergency(player, GreenLanternConfig.EMERGENCY_RESERVE);
		helper.assertTrue(ok, "spendEmergency() should be able to spend the full reserve");
		helper.assertTrue(GreenLantern.state(player).ringCharge == 0f, "the reserve should now be fully spent");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void addChargeNeverExceedsTheMax(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternEnergy.addCharge(player, 999999f);
		helper.assertTrue(GreenLantern.state(player).ringCharge == GreenLanternConfig.MAX_RING_CHARGE,
				"addCharge() must clamp at the pool maximum");
		helper.succeed();
	}

	// ---------------- cooldowns ----------------

	@GameTest(template = EMPTY_STRUCTURE)
	public void triggeredCooldownBlocksImmediateReuse(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLantern.triggerCooldown(player, "ring_bolt", 200);
		helper.assertFalse(GreenLantern.abilityReady(player, "ring_bolt"), "a fresh cooldown must not be ready");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void cooldownClearsOnceItsAbsoluteTimeHasPassed(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.abilityReadyAt.put("ring_bolt", player.level().getGameTime() - 5L); // already in the past
		GreenLantern.save(player, s);
		helper.assertTrue(GreenLantern.abilityReady(player, "ring_bolt"), "a past-due cooldown must report ready");
		helper.succeed();
	}

	// ---------------- constructs ----------------

	@GameTest(template = EMPTY_STRUCTURE)
	public void constructLimitHasBeenRemoved(GameTestHelper helper) {
		// v0.11.7: the old generic weighted-slot cap is gone outright (explicit user request, "remove
		// construct limit") -- deploying well past the old 20-slot ceiling must never be refused.
		// Atmosphere Bubble (slot weight 2, marker-only, no cooldown, no block placement to collide with
		// itself at a fixed anchor) deploys deterministically regardless of what the mock player is
		// looking at, unlike a block-based or raycast-target construct.
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		GreenLantern.save(player, s);

		int deploys = 25; // comfortably past the old CONSTRUCT_MAX_SLOTS=20 cap
		for (int i = 0; i < deploys; i++) {
			GreenLanternConstructs.deploy(player, ConstructType.ATMOSPHERE_BUBBLE);
		}
		int expectedWeight = deploys * ConstructType.ATMOSPHERE_BUBBLE.slotWeight();
		int actualWeight = GreenLanternConstructs.activeWeight(player.getUUID());
		helper.assertTrue(actualWeight == expectedWeight,
				"every deploy past the old cap should have succeeded, expected weight " + expectedWeight
						+ " got " + actualWeight);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void dismissAllClearsEveryOwnedConstruct(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		GreenLantern.save(player, s);
		GreenLanternConstructs.deploy(player, ConstructType.ENERGY_BLADE); // raycast-free marker construct
		helper.assertTrue(GreenLanternConstructs.activeWeight(player.getUUID()) > 0, "the construct should be tracked");
		GreenLanternConstructs.dismissAll(player.getUUID());
		helper.assertTrue(GreenLanternConstructs.activeWeight(player.getUUID()) == 0,
				"dismissAll() must clear every owned construct");
		helper.succeed();
	}

	// ---------------- construct wheel (v0.11.2: hold C to select) ----------------

	@GameTest(template = EMPTY_STRUCTURE)
	public void selectConstructAppliesAValidChoice(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternAbilityManager.selectConstruct(player, ConstructType.SENTRY_TURRET.ordinal());
		helper.assertTrue(GreenLantern.state(player).selectedConstruct == ConstructType.SENTRY_TURRET.ordinal(),
				"a valid ordinal from the wheel should become the selected construct");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void selectConstructRefusesAnOutOfRangeOrdinal(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.selectedConstruct = ConstructType.LANTERN_LIGHT.ordinal();
		GreenLantern.save(player, s);
		GreenLanternAbilityManager.selectConstruct(player, -1);
		GreenLanternAbilityManager.selectConstruct(player, ConstructType.values().length + 5);
		helper.assertTrue(GreenLantern.state(player).selectedConstruct == ConstructType.LANTERN_LIGHT.ordinal(),
				"a negative or past-the-end ordinal must be ignored rather than throwing or corrupting state");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shortTapOfAbilitySixStillDeploysDirectly(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		// ENERGY_BLADE rather than a block-placing construct -- it's a pure attribute-modifier "marker"
		// construct with no raycast/placement step, so this test (which is really about the tap/hold
		// gesture timing, not placement) can't spuriously fail from a raycast reaching a neighbouring
		// gametest structure when many tests are packed into the same batch.
		s.selectedConstruct = ConstructType.ENERGY_BLADE.ordinal();
		GreenLantern.save(player, s);
		GreenLanternAbilityManager.handle(player, AbilitySlot.SLOT_6, true);
		GreenLanternAbilityManager.handle(player, AbilitySlot.SLOT_6, false); // released same tick -- a tap
		helper.assertTrue(GreenLanternConstructs.activeWeight(player.getUUID()) > 0,
				"a quick tap of C must still deploy the selected construct, unchanged by the wheel gesture");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void longHoldOfAbilitySixNoLongerCyclesTheSelection(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		s.selectedConstruct = ConstructType.ENERGY_BLADE.ordinal(); // raycast-free marker construct, see the sibling test's comment
		GreenLantern.save(player, s);
		GreenLanternAbilityManager.handle(player, AbilitySlot.SLOT_6, true);
		// v0.11.2: a hold past the wheel threshold used to cycle the selection server-side as a
		// no-screen fallback; that responsibility now belongs entirely to the client construct wheel
		// (GreenLanternConstructSelectPayload), so a long hold-then-release must be a pure no-op here --
		// no deploy (it was not a quick tap) and no selection change (cycling was removed). This exact
		// press/wait/release sequence is really only exercised at the server-method level now: the real
		// client (ProjectHeroModClient#handleGreenLanternConstructWheelHold) deliberately withholds the
		// release payload entirely once it opens the wheel (see the screen-cleanup special case for slot
		// 6), so a live client never actually sends a release this late for a genuine hold -- this test
		// exists to pin the server method's own contract, not to reproduce live client behaviour.
		helper.runAfterDelay(GreenLanternConfig.CONSTRUCT_WHEEL_HOLD_TICKS, () -> {
			GreenLanternAbilityManager.handle(player, AbilitySlot.SLOT_6, false);
			helper.assertTrue(GreenLantern.state(player).selectedConstruct == ConstructType.ENERGY_BLADE.ordinal(),
					"a long hold-then-release must not silently cycle the selection any more");
			helper.assertTrue(GreenLanternConstructs.activeWeight(player.getUUID()) == 0,
					"a long hold-then-release must not deploy anything either -- it is not a tap");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void justUnderTheWheelThresholdStillDeploysAsATap(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		s.selectedConstruct = ConstructType.ENERGY_BLADE.ordinal(); // raycast-free marker construct, see the sibling test's comment
		GreenLantern.save(player, s);
		GreenLanternAbilityManager.handle(player, AbilitySlot.SLOT_6, true);
		// One tick short of the wheel threshold is still a "tap" by the server's own definition
		// (held < CONSTRUCT_WHEEL_HOLD_TICKS) -- pins the exact boundary the deploy-vs-wheel decision
		// sits on, since GreenLanternConfig.CONSTRUCT_WHEEL_HOLD_TICKS - 1 was the elapsed time the old
		// client/server race in this method's sibling test used to mis-fire a deploy at.
		helper.runAfterDelay(GreenLanternConfig.CONSTRUCT_WHEEL_HOLD_TICKS - 1, () -> {
			GreenLanternAbilityManager.handle(player, AbilitySlot.SLOT_6, false);
			helper.assertTrue(GreenLanternConstructs.activeWeight(player.getUUID()) > 0,
					"a release just under the wheel threshold is a tap and should still deploy");
			helper.succeed();
		});
	}

	// ---------------- shield / mastery ----------------

	@GameTest(template = EMPTY_STRUCTURE)
	public void barrierReturnsOverflowInsteadOfNoSellingIt(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		player.setAttached(ModAttachments.GREEN_LANTERN_BARRIER_HP, 1f);
		float overflow = GreenLanternShield.absorb(player, 200f);
		helper.assertTrue(overflow == 199f, "a 1-HP shield must only absorb 1 of a 200-damage hit, got overflow " + overflow);
		helper.assertFalse(GreenLanternShield.isActive(player), "the barrier should have broken");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void barrierAbsorbsFullyWhenItHasEnoughHp(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		player.setAttached(ModAttachments.GREEN_LANTERN_BARRIER_HP, GreenLanternConfig.SHIELD_HP);
		float overflow = GreenLanternShield.absorb(player, 30f);
		helper.assertTrue(overflow == 0f, "a full-HP shield should fully absorb a 30-damage hit, got overflow " + overflow);
		helper.assertTrue(GreenLanternShield.isActive(player), "the barrier should still be up");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shiftZDismissesAnActiveDomeVoluntarily(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		GreenLantern.save(player, s);
		player.setShiftKeyDown(true);

		GreenLanternAbilityManager.handle(player, AbilitySlot.SLOT_4, true); // Shift+Z: deploy the dome
		helper.assertTrue(GreenLanternShield.isActive(player) && GreenLanternShield.isDome(player),
				"the dome should be up before testing its dismiss");

		GreenLanternAbilityManager.handle(player, AbilitySlot.SLOT_4, true); // Shift+Z again: voluntary dismiss
		helper.assertFalse(GreenLanternShield.isActive(player), "a second Shift+Z should dismiss an active dome");
		helper.assertFalse(GreenLantern.abilityReady(player, "protective_dome"),
				"a voluntary dismiss should still cost a (shorter) cooldown, or a full-HP dome could be "
						+ "soaked and instantly redeployed for free");
		helper.succeed();
	}

	/** v0.11.8: a voluntary dismiss now applies the flat {@link GreenLanternConfig#BARRIER_TOGGLE_COOLDOWN_TICKS}
	 *  (8s, explicit user request) rather than half of the HP-break cooldown -- still shorter than a real
	 *  break, since {@code BARRIER_TOGGLE_COOLDOWN_TICKS < DOME_COOLDOWN_TICKS}. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void voluntaryDomeDismissCooldownIsShorterThanABreak(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		GreenLantern.save(player, s);
		player.setShiftKeyDown(true);
		GreenLanternAbilityManager.handle(player, AbilitySlot.SLOT_4, true); // deploy
		GreenLanternAbilityManager.handle(player, AbilitySlot.SLOT_4, true); // voluntary dismiss
		int voluntaryCooldown = GreenLantern.cooldownRemaining(player, "protective_dome");
		helper.assertTrue(voluntaryCooldown == GreenLanternConfig.BARRIER_TOGGLE_COOLDOWN_TICKS
				&& voluntaryCooldown < GreenLanternConfig.DOME_COOLDOWN_TICKS,
				"a voluntary dismiss's cooldown should be the flat toggle-off cooldown, shorter than a full "
						+ "break's, was " + voluntaryCooldown);
		helper.succeed();
	}

	// ---------------- lifecycle ----------------

	@GameTest(template = EMPTY_STRUCTURE)
	public void clearTransientStopsFlightAndDismissesConstructs(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		s.suited = true;
		GreenLantern.save(player, s);
		GreenLanternFlight.onEnter(player);
		GreenLanternConstructs.deploy(player, ConstructType.ENERGY_BLADE); // raycast-free marker construct

		GreenLantern.clearTransient(player);

		helper.assertFalse(GreenLanternFlight.isFlying(player), "clearTransient() must stop Ring Flight");
		helper.assertTrue(GreenLanternConstructs.activeWeight(player.getUUID()) == 0,
				"clearTransient() must dismiss every owned construct");
		helper.assertFalse(GreenLantern.state(player).suited, "clearTransient() must retract the suit");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void barrierIsClearedButRingChargeSurvivesRevoke(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = 4242f;
		GreenLantern.save(player, s);
		player.setAttached(ModAttachments.GREEN_LANTERN_BARRIER_HP, GreenLanternConfig.SHIELD_HP);
		GreenLanternShield.dismissAll(player);
		helper.assertFalse(GreenLanternShield.isActive(player), "dismissAll() must end the active barrier");
		helper.assertTrue(GreenLantern.state(player).ringCharge == 4242f,
				"dismissing the barrier must not touch Ring Charge");
		helper.succeed();
	}

	// ================ v0.11.4: no passive regen / Oath recharge / rebalance / diamond suit / Tool Kit ================

	/** v0.15.15: charging is Sneak + use with the Power Battery in the OFF hand -- tests call the server side directly. */
	private static void holdBattery(ServerPlayer player) {
		player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(GreenLanternBlocks.POWER_BATTERY_ITEM));
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void noPassiveRegenWithoutABattery(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = 100f;
		GreenLantern.save(player, s);
		for (int i = 0; i < 200; i++) {
			GreenLanternAbilityManager.serverTick(player);
		}
		helper.assertTrue(GreenLantern.state(player).ringCharge == 100f,
				"with passive regen removed, charge must never increase on its own, was "
						+ GreenLantern.state(player).ringCharge);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void oathRefusedWhenAlreadyAtMaxCharge(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		holdBattery(player);
		GreenLanternBattery.beginCharge(player);
		helper.assertFalse(GreenLanternBattery.isRecitingOath(player),
				"starting a charge at full charge should be refused outright");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void usingAnAbilityDuringTheOathCancelsIt(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = 500f;
		GreenLantern.save(player, s);
		holdBattery(player);

		GreenLanternBattery.beginCharge(player);
		helper.assertTrue(GreenLanternBattery.isRecitingOath(player), "the charge should have started");
		GreenLanternCombat.ringBolt(player); // any ability firing calls GreenLanternBattery.onAbilityUsed
		helper.assertFalse(GreenLanternBattery.isRecitingOath(player), "using Ring Bolt during the charge must cancel it");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void suitingUpCancelsAnInProgressOath(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = 500f;
		GreenLantern.save(player, s);
		holdBattery(player);

		GreenLanternBattery.beginCharge(player);
		GreenLanternSuit.toggle(player);
		helper.assertFalse(GreenLanternBattery.isRecitingOath(player), "suiting up during the charge must cancel it");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void ringBoltUsesTheV0114DamageAndCost(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		float before = GreenLantern.state(player).ringCharge;
		GreenLanternCombat.ringBolt(player);
		helper.assertTrue(GreenLantern.state(player).ringCharge == before - GreenLanternConfig.BOLT_COST,
				"Ring Bolt should spend the v0.11.4 cost of " + GreenLanternConfig.BOLT_COST);
		helper.assertTrue(GreenLanternConfig.BOLT_DAMAGE == 12f, "Ring Bolt damage should now be 12 (v0.17.1 balance)");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void constructFistAndWarHammerUseTheV0114Numbers(GameTestHelper helper) {
		// v0.14.3 buff
		helper.assertTrue(GreenLanternConfig.FIST_DAMAGE == 16f, "Construct Fist damage should now be 16 (v0.17.1 balance)");
		helper.assertTrue(GreenLanternConfig.FIST_COST == 30f, "Construct Fist cost should now be 30");
		helper.assertTrue(GreenLanternConfig.FIST_COOLDOWN_TICKS == 30, "Construct Fist cooldown should now be 1.5s (30 ticks)");
		helper.assertTrue(GreenLanternConfig.HAMMER_CENTER_DAMAGE == 18f && GreenLanternConfig.HAMMER_OUTER_DAMAGE == 18f,
				"War Hammer Slam damage should now be a flat 18 (v0.17.1 balance)");
		helper.assertTrue(GreenLanternConfig.HAMMER_COST == 40f, "War Hammer Slam cost should now be 40");
		helper.assertTrue(GreenLanternConfig.HAMMER_COOLDOWN_TICKS == 80, "War Hammer Slam cooldown should now be 4s (80 ticks)");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void warHammerSlamDealsTheSameFlatDamageAtBothRadii(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		GreenLantern.save(player, s);
		// v0.14.3: the hammer lands 3 blocks ahead on the flat look, HAMMER_SWING_TICKS after the key -- and it is a
		// ticking entity now, so the player must stand in the test's own (ticking) area rather than at world spawn
		Vec3 spot = helper.absoluteVec(new Vec3(1.5, 2.0, 1.5));
		player.moveTo(spot.x, spot.y, spot.z, 0f, 0f);
		Vec3 look = player.getLookAngle();
		Vec3 center = player.position().add(new Vec3(look.x, 0, look.z).normalize().scale(3.0));

		net.minecraft.world.entity.monster.Husk near = EntityType.HUSK.create(helper.getLevel());
		near.moveTo(center.x, center.y, center.z, 0f, 0f); // inside the old 1.5-block "center" ring
		helper.getLevel().addFreshEntity(near);
		net.minecraft.world.entity.monster.Husk outer = EntityType.HUSK.create(helper.getLevel());
		outer.moveTo(center.x + GreenLanternConfig.HAMMER_RADIUS - 0.5, center.y, center.z, 0f, 0f); // near the outer edge
		helper.getLevel().addFreshEntity(outer);
		float nearBefore = near.getHealth();
		float outerBefore = outer.getHealth();

		GreenLanternCombat.warHammerSlam(player);
		near.setNoAi(true);
		outer.setNoAi(true);
		helper.runAfterDelay(GreenLanternConfig.HAMMER_SWING_TICKS + 3, () -> {
		// Not compared against the raw HAMMER_CENTER_DAMAGE/HAMMER_OUTER_DAMAGE constants directly --
		// AbilityHelpers.hurt() runs the real damage pipeline, and a vanilla Zombie's own base armour
		// mitigates a small fraction of it (17 lands as ~16.7), so the config value isn't what actually
		// reaches health. What v0.11.4 actually changed is that center and outer used to differ (14 vs 9)
		// and now must not -- so the real assertion is that both identical zombies took identical damage.
		float nearDamage = nearBefore - near.getHealth();
		float outerDamage = outerBefore - outer.getHealth();
		// A loose floor (not an exact 17) tolerates armour mitigation while still pinning the "flat 17"
		// magnitude -- a regression that shrank both constants to, say, 2 would still pass the pure
		// near==outer equality check below without this.
		helper.assertTrue(nearDamage > 10f, "the center-radius target should take roughly the flat hammer damage, took " + nearDamage);
		helper.assertTrue(Math.abs(nearDamage - outerDamage) < 0.01f,
				"center and outer radius should now deal identical damage (the old 14/9 split is gone), got "
						+ nearDamage + " vs " + outerDamage);
		helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void continuousBeamDrainsTenEnergyPerSecondForEightDps(GameTestHelper helper) {
		// v0.14.3 buff: 5 damage every 6 ticks (~17 DPS), same 5 charge per damage tick
		helper.assertTrue(GreenLanternConfig.BEAM_DAMAGE_PER_TICK == 3.5f && GreenLanternConfig.BEAM_TICK_INTERVAL == 6,
				"Continuous Beam should now deal 3.5 damage every 6 ticks (v0.17.1 balance)");
		float drainPerSecond = GreenLanternConfig.BEAM_COST_PER_TICK * (20f / GreenLanternConfig.BEAM_TICK_INTERVAL);
		helper.assertTrue(Math.abs(drainPerSecond - 16.67f) < 0.05f, "Continuous Beam should drain ~16.7 energy/sec, computed " + drainPerSecond);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void suitMaterialIsDiamondLevel(GameTestHelper helper) {
		// Checked directly against the ArmorMaterial record rather than a live player's getArmorValue():
		// a mock GameTest player doesn't run the ordinary equipment-attribute-recompute tick cycle
		// (LivingEntity#collectEquipmentChanges) a real player does, so getArmorValue() reads 0 right
		// after setItemSlot() regardless of the material -- this checks the actual thing v0.11.4 changed.
		net.minecraft.world.item.ArmorMaterial material = com.projecthero.mod.item.ModArmorMaterials.GREEN_LANTERN.value();
		int total = material.defense().values().stream().mapToInt(Integer::intValue).sum();
		helper.assertTrue(total == 20, "the suit's total defence should be diamond-level 20, was " + total);
		helper.assertTrue(material.toughness() == 2.0f, "the suit's toughness should be diamond-level 2.0, was " + material.toughness());
		helper.assertTrue(material.knockbackResistance() == 0.0f,
				"the suit should carry no bonus knockback resistance from the material itself now, was "
						+ material.knockbackResistance());
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void suitingUpGrantsTheMeleeBonusAndStrippingRemovesIt(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		double baseAttack = player.getAttributeValue(Attributes.ATTACK_DAMAGE);

		GreenLanternSuitArmor.equip(player);
		helper.assertTrue(player.getAttributeValue(Attributes.ATTACK_DAMAGE) == baseAttack + GreenLanternConfig.SUIT_MELEE_BONUS,
				"the suit should add a flat +8 melee bonus while worn");

		GreenLanternSuitArmor.strip(player);
		helper.assertTrue(player.getAttributeValue(Attributes.ATTACK_DAMAGE) == baseAttack,
				"stripping the suit should remove the melee bonus again");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void boostDrainsDouble(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		GreenLantern.save(player, s);
		GreenLanternFlight.onEnter(player);
		float drain = GreenLanternFlight.tick(player, true); // boosting
		float expected = GreenLanternConfig.FLIGHT_COST_PER_SEC * com.projecthero.mod.flight.FlightBoost.COST_MULTIPLIER / 20f;
		helper.assertTrue(drain == expected,
				"the flight boost drains double the flight's cost, got " + drain + " expected " + expected);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void constructCostsMatchTheV0117Renumbering(GameTestHelper helper) {
		helper.assertTrue(GreenLanternConfig.WALL_COST == 20f && GreenLanternConfig.WALL_UPKEEP_PER_SEC == 1f,
				"Hard-Light Wall cost/upkeep should now be 20/1");
		helper.assertTrue(GreenLanternConfig.PLATFORM_COST == 20f && GreenLanternConfig.PLATFORM_UPKEEP_PER_SEC == 1f,
				"Platform cost/upkeep should now be 20/1");
		helper.assertTrue(GreenLanternConfig.TURRET_COST == 20f && GreenLanternConfig.TURRET_UPKEEP_PER_SEC == 1f,
				"Sentry Turret cost/upkeep should now be 20/1");
		// v0.11.8: cap cut from 10 to 5 -- explicit user request.
		helper.assertTrue(GreenLanternConfig.TURRET_MAX_LIVE == 5, "Sentry Turret should cap at 5 live");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void turretDeployIsRefusedPastItsOwnLiveCap(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		GreenLantern.save(player, s);
		for (int i = 0; i < GreenLanternConfig.TURRET_MAX_LIVE; i++) {
			GreenLanternConstructs.deploy(player, ConstructType.SENTRY_TURRET);
		}
		int liveAtCap = GreenLanternConstructs.activeWeight(player.getUUID());
		float chargeAtCap = GreenLantern.state(player).ringCharge;

		GreenLanternConstructs.deploy(player, ConstructType.SENTRY_TURRET); // one more -- should be refused

		helper.assertTrue(GreenLanternConstructs.activeWeight(player.getUUID()) == liveAtCap,
				"a turret past the live cap must be refused once TURRET_MAX_LIVE are already live");
		helper.assertTrue(GreenLantern.state(player).ringCharge == chargeAtCap,
				"a refused-for-cap turret deploy must not spend any charge");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void toolKitGrantsFourTaggedToolsWithoutTouchingAPreExistingOne(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		GreenLantern.save(player, s);
		// The player already owns an ordinary diamond pickaxe -- it must not be counted as (or replaced
		// by) a hard-light one; only the CustomData-tagged pieces the deploy grants should count.
		player.getInventory().add(new ItemStack(Items.DIAMOND_PICKAXE));
		float before = GreenLantern.state(player).ringCharge;

		GreenLanternConstructs.deploy(player, ConstructType.HARD_LIGHT_TOOLS);
		helper.assertTrue(GreenLantern.state(player).ringCharge == before - GreenLanternConfig.TOOL_KIT_COST,
				"deploying the Tool Kit should spend its configured cost");
		helper.assertTrue(GreenLanternConstructs.activeWeight(player.getUUID()) == GreenLanternConfig.TOOL_KIT_SLOT_WEIGHT,
				"the Tool Kit should occupy its configured slot weight");

		long ordinaryPickaxes = player.getInventory().items.stream().filter(st -> st.getItem() == Items.DIAMOND_PICKAXE
				&& !st.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA)).count();
		helper.assertTrue(ordinaryPickaxes == 1, "the player's own diamond pickaxe must be untouched, found " + ordinaryPickaxes);
		long tagged = countHardLightTools(player);
		// v0.11.7: a flint and steel joined the pickaxe/axe/shovel, so a full kit is now 4 pieces.
		// v0.16.1: and a spyglass, so a full kit is 5 pieces
		helper.assertTrue(tagged == 5, "deploying the Tool Kit should grant exactly 5 tagged tools, got " + tagged);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void droppingAToolEndsTheKitAndThePickedUpPieceIsDeletedNotDuplicated(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		GreenLantern.save(player, s);
		GreenLanternConstructs.deploy(player, ConstructType.HARD_LIGHT_TOOLS);

		// Simulates a drop (Q) by copying the stack out then clearing the slot, rather than calling
		// player.drop() -- what matters for this test is the piece leaving the inventory and later
		// coming back with no live kit behind it; the bug this guards against is that becoming a free
		// PERMANENT tool once picked back up.
		ItemStack pickaxe = ItemStack.EMPTY;
		for (int i = 0; i < player.getInventory().items.size(); i++) {
			if (isHardLightTool(player.getInventory().items.get(i))) {
				pickaxe = player.getInventory().items.get(i).copy();
				player.getInventory().items.set(i, ItemStack.EMPTY);
				break;
			}
		}
		helper.assertFalse(pickaxe.isEmpty(), "test setup: should have found a tagged tool to simulate dropping");
		GreenLanternConstructs.tick(helper.getLevel().getServer());

		helper.assertTrue(countHardLightTools(player) == 0,
				"dropping one tool should dismiss the whole kit and strip the remaining pieces too");
		helper.assertTrue(GreenLanternConstructs.activeWeight(player.getUUID()) == 0,
				"the Tool Kit construct should no longer be tracked once dismissed");

		// Now simulate picking the dropped piece back up -- with no live kit behind it any more, the
		// periodic all-players sweep (ProjectHeroMod -> GreenLanternConstructs.sweepLooseToolKitPieces,
		// which runs for every online player, not just this one, so a traded/gifted piece is caught too)
		// must delete it rather than let it become a permanent item.
		player.getInventory().add(pickaxe);
		helper.assertTrue(countHardLightTools(player) == 1, "test setup: the picked-up piece should be back in the inventory");
		GreenLanternConstructs.sweepLooseToolKitPieces(helper.getLevel().getServer());
		helper.assertTrue(countHardLightTools(player) == 0,
				"picking up a tool with no live Tool Kit behind it must delete it, not hand back a free permanent tool");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void movingAToolOntoTheContainerCursorDoesNotFalselyEndTheKit(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		GreenLantern.save(player, s);
		GreenLanternConstructs.deploy(player, ConstructType.HARD_LIGHT_TOOLS);

		// Rearranging the hotbar picks a stack up onto the container-menu cursor for a moment -- it is
		// not in Inventory.items during that window, but it must still count towards the kit's 3 pieces.
		for (int i = 0; i < player.getInventory().items.size(); i++) {
			if (isHardLightTool(player.getInventory().items.get(i))) {
				ItemStack carried = player.getInventory().items.get(i).copy();
				player.getInventory().items.set(i, ItemStack.EMPTY);
				player.containerMenu.setCarried(carried);
				break;
			}
		}
		GreenLanternConstructs.tick(helper.getLevel().getServer());

		helper.assertTrue(GreenLanternConstructs.activeWeight(player.getUUID()) == GreenLanternConfig.TOOL_KIT_SLOT_WEIGHT,
				"a tool held on the container cursor must still count -- the kit must not end just from a hotbar rearrange");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void secondToolKitDeployIsRefused(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		GreenLantern.save(player, s);
		GreenLanternConstructs.deploy(player, ConstructType.HARD_LIGHT_TOOLS);
		float afterFirst = GreenLantern.state(player).ringCharge;

		GreenLanternConstructs.deploy(player, ConstructType.HARD_LIGHT_TOOLS); // second attempt
		helper.assertTrue(GreenLantern.state(player).ringCharge == afterFirst,
				"a second Tool Kit deploy must be refused outright and must not spend any charge");
		helper.assertTrue(GreenLanternConstructs.activeWeight(player.getUUID()) == GreenLanternConfig.TOOL_KIT_SLOT_WEIGHT,
				"only one Tool Kit's worth of slot weight should be tracked, not two");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void toolKitDeployWithoutRoomIsRefundedNotDropped(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		GreenLantern.save(player, s);
		// Fill every inventory slot but two -- not enough room for all three tools.
		var inv = player.getInventory();
		for (int i = 0; i < inv.items.size() - 2; i++) {
			inv.items.set(i, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 64));
		}
		float before = GreenLantern.state(player).ringCharge;

		GreenLanternConstructs.deploy(player, ConstructType.HARD_LIGHT_TOOLS);

		helper.assertTrue(GreenLantern.state(player).ringCharge == before,
				"a Tool Kit deploy that can't fit must be fully refunded, not partially granted");
		helper.assertTrue(GreenLanternConstructs.activeWeight(player.getUUID()) == 0,
				"a refused-for-space Tool Kit must not be tracked as an active construct");
		helper.assertTrue(countHardLightTools(player) == 0, "no tools should have been granted at all");
		long droppedItems = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
				player.getBoundingBox().inflate(8)).stream().filter(e -> isHardLightTool(e.getItem())).count();
		helper.assertTrue(droppedItems == 0, "a refused deploy must not leave any tool dropped on the ground either");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void codecStillDecodesASaveWithFieldsRemovedByLaterVersions(GameTestHelper helper) {
		// A save written before v0.11.4/v0.11.5 still has "last_ability_use_tick" and the whole Mastery
		// progression's fields in its NBT -- the codec must keep decoding it (RecordCodecBuilder simply
		// ignores map entries it doesn't declare a field for) rather than failing to load an existing
		// player's Green Lantern state.
		net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
		tag.putBoolean("has_power", true);
		tag.putFloat("ring_charge", 4242f);
		tag.putLong("last_ability_use_tick", 999L);
		tag.putInt("mastery_level", 3);
		tag.putLong("total_energy_spent", 12345L);
		tag.putFloat("total_damage_blocked", 500f);
		tag.putDouble("total_flight_distance", 10000.0);
		tag.putBoolean("night_survived", true);
		tag.putBoolean("boss_defeated_while_bonded", true);

		com.mojang.serialization.DataResult<GreenLanternState> result =
				GreenLanternState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag);
		helper.assertTrue(result.result().isPresent(),
				"a save with fields removed by later versions should still decode: " + result.error());
		GreenLanternState decoded = result.result().get();
		helper.assertTrue(decoded.hasPower, "has_power should round-trip");
		helper.assertTrue(decoded.ringCharge == 4242f, "ring_charge should round-trip, was " + decoded.ringCharge);
		helper.succeed();
	}

	// ================ v0.11.7: Oath empowerment mode / construct toggles / dome expansion ================

	@GameTest(template = EMPTY_STRUCTURE)
	public void oathModePressStartsRecitingAndReleaseCancelsItEarly(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternOath.onPress(player);
		helper.assertTrue(GreenLanternOath.isReciting(player), "pressing X should start the recitation");
		helper.assertFalse(GreenLanternOath.isActive(player), "the mode isn't active until the recitation finishes");

		GreenLanternOath.onRelease(player);
		helper.assertFalse(GreenLanternOath.isReciting(player), "releasing X before the oath finishes must cancel it");
		helper.assertFalse(GreenLanternOath.isActive(player), "an early release must never activate the mode");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void oathModeActivatesAfterFullRecitationAndDoublesCosts(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		GreenLantern.save(player, s);

		GreenLanternOath.onPress(player);
		helper.runAfterDelay(GreenLanternConfig.OATH_MODE_RECITE_TICKS + 1, () -> {
			GreenLanternOath.tick(player);
			helper.assertTrue(GreenLanternOath.isActive(player), "a full recitation should activate the mode");
			helper.assertFalse(GreenLanternOath.isReciting(player), "activation should clear the reciting flag");

			float before = GreenLantern.state(player).ringCharge;
			GreenLanternEnergy.spend(player, 10f);
			float spent = before - GreenLantern.state(player).ringCharge;
			helper.assertTrue(spent == 20f, "spend() should double the cost while the mode is active, spent " + spent);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void secondDeployOfMiningDrillTogglesTheExistingInstanceInsteadOfAddingAnother(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		GreenLantern.save(player, s);

		GreenLanternConstructs.deploy(player, ConstructType.MINING_DRILL);
		helper.assertTrue(GreenLanternConstructs.of(player.getUUID()).size() == 1, "the drill should equip as one instance");
		helper.assertFalse(GreenLanternConstructs.of(player.getUUID()).get(0).toggledOn,
				"a freshly-equipped drill should start toggled off");

		GreenLanternConstructs.deploy(player, ConstructType.MINING_DRILL); // second press: toggle on
		helper.assertTrue(GreenLanternConstructs.of(player.getUUID()).size() == 1,
				"toggling an already-active drill must not deploy a second instance");
		helper.assertTrue(GreenLanternConstructs.of(player.getUUID()).get(0).toggledOn, "the second press should toggle it on");

		GreenLanternConstructs.deploy(player, ConstructType.MINING_DRILL); // third press: toggle off
		helper.assertFalse(GreenLanternConstructs.of(player.getUUID()).get(0).toggledOn, "a third press should toggle it back off");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void energyBladeOnlyAppliesItsMeleeBonusWhileToggledOn(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		GreenLantern.save(player, s);
		double baseAttack = player.getAttributeValue(Attributes.ATTACK_DAMAGE);

		GreenLanternConstructs.deploy(player, ConstructType.ENERGY_BLADE); // equip -- no bonus yet
		helper.assertTrue(player.getAttributeValue(Attributes.ATTACK_DAMAGE) == baseAttack,
				"merely equipping the blade must not grant its melee bonus yet");

		GreenLanternConstructs.deploy(player, ConstructType.ENERGY_BLADE); // toggle on
		helper.assertTrue(player.getAttributeValue(Attributes.ATTACK_DAMAGE) > baseAttack,
				"toggling the blade on should grant its melee bonus");

		GreenLanternConstructs.deploy(player, ConstructType.ENERGY_BLADE); // toggle off
		helper.assertTrue(player.getAttributeValue(Attributes.ATTACK_DAMAGE) == baseAttack,
				"toggling the blade back off should remove its melee bonus");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void domeRadiusGrowsFromZeroToFullOverTheExpandWindow(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		GreenLantern.save(player, s);
		player.setShiftKeyDown(true);

		GreenLanternAbilityManager.handle(player, AbilitySlot.SLOT_4, true); // Shift+Z: deploy the dome
		double radiusAtDeploy = GreenLanternShield.currentDomeRadius(player);
		helper.assertTrue(radiusAtDeploy < GreenLanternConfig.DOME_RADIUS,
				"the dome should start below its full radius, was " + radiusAtDeploy);

		helper.runAfterDelay(GreenLanternConfig.DOME_EXPAND_TICKS + 1, () -> {
			double radiusAfter = GreenLanternShield.currentDomeRadius(player);
			helper.assertTrue(radiusAfter == GreenLanternConfig.DOME_RADIUS,
					"the dome should be at its full radius once the expand window has passed, was " + radiusAfter);
			helper.succeed();
		});
	}

	// ================ v0.13.21: suit sweep / hard-light constructs ================

	@GameTest(template = EMPTY_STRUCTURE)
	public void suitUpPutsTheArmourOnAtTheStartSoTheSweepCanShow(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternSuit.toggle(player);
		helper.assertTrue(GreenLantern.state(player).suitAnimDir == GreenLanternState.SUIT_SUITING_UP, "V should start a suit-up");
		helper.assertFalse(GreenLantern.isSuited(player), "not suited until the sweep finishes");
		helper.assertTrue(GreenLanternSuitArmor.wearing(player),
				"the pieces must be worn from the first tick of a suit-up -- the client reveals them row by row");

		GreenLanternState s = GreenLantern.state(player).copy();
		s.suitAnimStartTick = player.level().getGameTime() - GreenLanternConfig.SUIT_UP_TICKS;
		GreenLantern.save(player, s);
		GreenLanternSuit.tick(player);
		helper.assertTrue(GreenLantern.isSuited(player) && GreenLanternSuitArmor.wearing(player), "suited once the sweep ends");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void suitDownKeepsTheArmourOnUntilTheSweepEnds(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternSuitArmor.equip(player);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.suited = true;
		GreenLantern.save(player, s);

		GreenLanternSuit.toggle(player);
		helper.assertTrue(GreenLantern.state(player).suitAnimDir == GreenLanternState.SUIT_SUITING_DOWN, "V should start a suit-down");
		helper.assertTrue(GreenLanternSuitArmor.wearing(player), "the suit stays on while it sweeps off");

		GreenLanternState c = GreenLantern.state(player).copy();
		c.suitAnimStartTick = player.level().getGameTime() - GreenLanternConfig.SUIT_UP_TICKS;
		GreenLantern.save(player, c);
		GreenLanternSuit.tick(player);
		helper.assertFalse(GreenLanternSuitArmor.wearing(player), "the pieces come off when the sweep ends");
		helper.succeed();
	}

	/** Puts the mock player in mid-air inside the test's own volume, looking straight down. */
	private static ServerPlayer airborne(GameTestHelper helper, float pitch) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
		GreenLantern.save(player, s);
		BlockPos at = helper.absolutePos(new BlockPos(1, 4, 1));
		player.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		player.setYRot(0f);
		player.setXRot(pitch);
		player.setOnGround(false);
		return player;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void platformCatchesAFallingCasterUnderTheirFeetInHardLight(GameTestHelper helper) {
		// v0.13.21: falling + looking down = the platform forms right under you (no aim raycast involved, so this is
		// deterministic unlike the placement-raycast constructs)
		ServerPlayer player = airborne(helper, 80f);
		BlockPos below = player.blockPosition().below();
		GreenLanternConstructs.deploy(player, ConstructType.PLATFORM);
		helper.assertTrue(helper.getLevel().getBlockState(below).is(GreenLanternBlocks.HARD_LIGHT),
				"the catch platform's middle should be hard light right under the caster, was " + helper.getLevel().getBlockState(below));
		helper.assertTrue(GreenLanternConstructs.isTrackedCell(helper.getLevel(), below), "a placed cell must be indexed");

		GreenLanternConstructs.dismissAll(player.getUUID());
		helper.assertTrue(helper.getLevel().getBlockState(below).isAir(), "dismissing restores the air that was there");
		helper.assertFalse(GreenLanternConstructs.isTrackedCell(helper.getLevel(), below), "and drops the cell from the index");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void stairRampIsBuiltFromWalkableStairSteps(GameTestHelper helper) {
		ServerPlayer player = airborne(helper, 0f);
		BlockPos firstStep = player.blockPosition().relative(player.getDirection());
		GreenLanternConstructs.deploy(player, ConstructType.STAIR_RAMP);
		net.minecraft.world.level.block.state.BlockState step = helper.getLevel().getBlockState(firstStep);
		// dismissed straight away so the rest of the ramp never builds out into a neighbouring test's space
		GreenLanternConstructs.dismissAll(player.getUUID());
		helper.assertTrue(step.is(GreenLanternBlocks.HARD_LIGHT_STAIRS), "the ramp's first step should be a hard-light stair, was " + step);
		helper.assertTrue(step.getValue(net.minecraft.world.level.block.StairBlock.FACING) == player.getDirection(),
				"the steps should climb away from the caster");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void orphanedHardLightRemovesItself(GameTestHelper helper) {
		BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
		helper.getLevel().setBlock(pos, GreenLanternBlocks.HARD_LIGHT.defaultBlockState(), Block.UPDATE_ALL);
		helper.assertFalse(GreenLanternConstructs.isTrackedCell(helper.getLevel(), pos), "test setup: nothing owns this cell");
		helper.runAfterDelay(com.projecthero.mod.greenlantern.block.HardLightBlock.ORPHAN_CHECK_TICKS + 5, () -> {
			helper.assertTrue(helper.getLevel().getBlockState(pos).isAir(),
					"a hard-light block no construct owns must remove itself, was " + helper.getLevel().getBlockState(pos));
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void batteringRamHeadSmashesTheFirstCreatureAlongItsPath(GameTestHelper helper) {
		// moved into the test's own volume: every mock player spawns on the same world-spawn block, and a parallel
		// test's player/mob there would be "the first creature along the path" instead of this zombie
		ServerPlayer player = bonded(helper);
		BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
		player.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		player.setYRot(0f);
		player.setXRot(0f);
		Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
		zombie.moveTo(player.getX(), player.getY(), player.getZ() + 3.0, 0f, 0f);
		zombie.setNoAi(true);
		helper.getLevel().addFreshEntity(zombie);
		float before = zombie.getHealth();
		GreenLanternConstructs.deploy(player, ConstructType.BATTERING_RAM);
		helper.assertTrue(zombie.getHealth() < before, "the ram head should reach and hit a zombie 3 blocks ahead on its first step");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void atmosphereBubbleFormsAroundTheCaster(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternConstructs.deploy(player, ConstructType.ATMOSPHERE_BUBBLE);
		helper.assertTrue(GreenLanternConstructs.of(player.getUUID()).size() == 1, "the bubble should deploy");
		helper.assertTrue(GreenLanternConstructs.of(player.getUUID()).get(0).anchor.distanceTo(player.position()) < 1.0e-6,
				"the bubble is centred on the caster, not out on the aim point");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void energyBladeTogglePublishesTheHandConstructForRendering(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternConstructs.deploy(player, ConstructType.ENERGY_BLADE); // equip
		helper.assertTrue(player.getAttachedOrElse(ModAttachments.GREEN_LANTERN_HAND_CONSTRUCTS, 0) == 0,
				"merely equipped: nothing drawn on the hand yet");
		GreenLanternConstructs.deploy(player, ConstructType.ENERGY_BLADE); // on
		helper.assertTrue(player.getAttachedOrElse(ModAttachments.GREEN_LANTERN_HAND_CONSTRUCTS, 0) == GreenLanternConstructs.HAND_BLADE,
				"switched on: the blade flag is synced so every client draws it");
		GreenLanternConstructs.dismissAll(player.getUUID());
		helper.assertTrue(player.getAttachedOrElse(ModAttachments.GREEN_LANTERN_HAND_CONSTRUCTS, 0) == 0,
				"dismissed: the flag clears");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void toolKitPiecesAreUnbreakableHardLight(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternConstructs.deploy(player, ConstructType.HARD_LIGHT_TOOLS);
		long unbreakable = player.getInventory().items.stream().filter(GreenLanternGameTests::isHardLightTool)
				.filter(st -> st.has(net.minecraft.core.component.DataComponents.UNBREAKABLE)).count();
		helper.assertTrue(unbreakable == 5, "all five hard-light tools should be unbreakable, got " + unbreakable);
		helper.succeed();
	}

	private static long countHardLightTools(ServerPlayer player) {
		return player.getInventory().items.stream().filter(GreenLanternGameTests::isHardLightTool).count();
	}

	private static boolean isHardLightTool(ItemStack stack) {
		return (stack.getItem() == Items.DIAMOND_PICKAXE || stack.getItem() == Items.DIAMOND_AXE
				|| stack.getItem() == Items.DIAMOND_SHOVEL || stack.getItem() == Items.FLINT_AND_STEEL || stack.getItem() == Items.SPYGLASS)
				&& stack.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
	}

	/** v0.14.4: a Carry Platform rider sits ON the platform (hips at its surface), not two blocks above it. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void carryPlatformRidersSitOnThePlatform(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		net.minecraft.core.BlockPos cell = helper.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1));
		net.minecraft.world.entity.decoration.ArmorStand seat =
				com.projecthero.mod.greenlantern.construct.GreenLanternConstructs.newCarrySeat(helper.getLevel(), cell);
		helper.getLevel().addFreshEntity(seat);
		player.teleportTo(seat.getX(), seat.getY(), seat.getZ());
		helper.assertTrue(player.startRiding(seat, true), "the player takes the seat");
		double surface = cell.getY() + 1.0;
		double feet = seat.getPassengerRidingPosition(player).y - player.getVehicleAttachmentPoint(seat).y;
		helper.assertTrue(seat.isMarker(), "the seat is a zero-size marker");
		helper.assertTrue(feet < surface && feet > surface - 1.0,
				"a seated rider's feet sit just under the platform surface (hips on it), got " + (feet - surface));
		player.stopRiding();
		seat.discard();
		helper.succeed();
	}

	// ---------------- v0.15.15: suit styles (N suit screen) ----------------

	@GameTest(template = EMPTY_STRUCTURE)
	public void aNewRingFormsARandomSuitAndEverySuitHasAMenuAction(GameTestHelper helper) {
		java.util.Set<Integer> seen = new java.util.HashSet<>();
		for (int i = 0; i < 40; i++) {
			ServerPlayer player = helper.makeMockServerPlayerInLevel();
			GreenLantern.bond(player);
			int style = GreenLantern.state(player).suitStyle;
			helper.assertTrue(style >= 0 && style < com.projecthero.mod.greenlantern.GreenLanternSuitStyle.values().length, "a real suit");
			seen.add(style);
			player.discard();
		}
		helper.assertTrue(seen.size() >= 3, "the starting suit varies, saw " + seen);
		for (var style : com.projecthero.mod.greenlantern.GreenLanternSuitStyle.values()) {
			var action = com.projecthero.mod.network.GreenLanternActionPayload.Action.forSuitStyle(style.ordinal());
			helper.assertTrue(action.suitStyle() == style.ordinal(), "the menu action round-trips for " + style);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void suitStylePickIsStoredWhileUnsuitedWithoutFormingTheSuit(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		helper.assertTrue(GreenLantern.state(player).suitStyle == 0, "a new Lantern starts in the Default suit");
		float charge = GreenLantern.state(player).ringCharge;
		helper.assertTrue(GreenLanternSuit.selectStyle(player, com.projecthero.mod.greenlantern.GreenLanternSuitStyle.CORPS.ordinal()),
				"picking a different suit should succeed");
		GreenLanternState s = GreenLantern.state(player);
		helper.assertTrue(s.suitStyle == com.projecthero.mod.greenlantern.GreenLanternSuitStyle.CORPS.ordinal(), "the pick is stored");
		helper.assertFalse(s.suited, "picking a suit must not put it on");
		helper.assertTrue(s.suitAnimDir == GreenLanternState.SUIT_IDLE, "picking a suit while unsuited starts no transition");
		helper.assertTrue(s.ringCharge == charge, "picking a suit is free");
		helper.assertFalse(GreenLanternSuit.selectStyle(player, com.projecthero.mod.greenlantern.GreenLanternSuitStyle.CORPS.ordinal()),
				"picking the suit you already have changes nothing");
		helper.assertFalse(GreenLanternSuit.selectStyle(player, 99), "an out-of-range style is refused");
		helper.assertTrue(GreenLantern.state(player).suitStyle == com.projecthero.mod.greenlantern.GreenLanternSuitStyle.CORPS.ordinal(),
				"a refused pick leaves the stored one alone");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void suitStylePickWhileSuitedReformsTheSuitFromTheRing(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternSuit.toggle(player);
		GreenLanternState s = GreenLantern.state(player).copy();
		s.suitAnimStartTick = player.level().getGameTime() - GreenLanternConfig.SUIT_UP_TICKS;
		GreenLantern.save(player, s);
		GreenLanternSuit.tick(player);
		helper.assertTrue(GreenLantern.isSuited(player), "this test needs a settled suit");
		float charge = GreenLantern.state(player).ringCharge;

		helper.assertTrue(GreenLanternSuit.selectStyle(player, com.projecthero.mod.greenlantern.GreenLanternSuitStyle.STEWART.ordinal()),
				"picking a different suit while suited should succeed");
		s = GreenLantern.state(player);
		helper.assertTrue(s.suitStyle == com.projecthero.mod.greenlantern.GreenLanternSuitStyle.STEWART.ordinal(), "the pick is stored");
		helper.assertTrue(s.suited, "re-forming keeps the suit (and its protection) on");
		helper.assertTrue(s.suitAnimDir == GreenLanternState.SUIT_SUITING_UP, "the new suit pours out of the ring again");
		helper.assertTrue(s.ringCharge == charge, "re-forming is free");
		helper.assertTrue(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).getItem()
				instanceof com.projecthero.mod.greenlantern.item.GreenLanternArmorItem, "the armour stays worn while it re-forms");

		GreenLanternState fast = s.copy();
		fast.suitAnimStartTick = player.level().getGameTime() - GreenLanternConfig.SUIT_UP_TICKS;
		GreenLantern.save(player, fast);
		GreenLanternSuit.tick(player);
		helper.assertTrue(GreenLantern.isSuited(player) && GreenLantern.state(player).suitAnimDir == GreenLanternState.SUIT_IDLE,
				"the re-form settles back to a worn suit");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void suitStyleSurvivesTheCodecAndBadOrdinalsFallBackToDefault(GameTestHelper helper) {
		GreenLanternState s = new GreenLanternState();
		s.hasPower = true;
		s.suitStyle = com.projecthero.mod.greenlantern.GreenLanternSuitStyle.CLASSIC.ordinal();
		var tag = GreenLanternState.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, s).getOrThrow();
		GreenLanternState back = GreenLanternState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).getOrThrow();
		helper.assertTrue(back.suitStyle == s.suitStyle, "suit_style must round-trip through the save codec");
		// a save from before v0.15.15 has no suit_style field
		var old = (net.minecraft.nbt.CompoundTag) tag;
		old.remove("suit_style");
		helper.assertTrue(GreenLanternState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, old).getOrThrow().suitStyle == 0,
				"an old save loads in the Default suit");
		helper.assertTrue(com.projecthero.mod.greenlantern.GreenLanternSuitStyle.byOrdinal(-1)
				== com.projecthero.mod.greenlantern.GreenLanternSuitStyle.DEFAULT, "a negative ordinal falls back to Default");
		helper.assertTrue(com.projecthero.mod.greenlantern.GreenLanternSuitStyle.byOrdinal(42)
				== com.projecthero.mod.greenlantern.GreenLanternSuitStyle.DEFAULT, "an unknown ordinal falls back to Default");
		// the N-screen actions line up with the styles, in order
		for (com.projecthero.mod.greenlantern.GreenLanternSuitStyle style : com.projecthero.mod.greenlantern.GreenLanternSuitStyle.values()) {
			helper.assertTrue(com.projecthero.mod.network.GreenLanternActionPayload.Action.forSuitStyle(style.ordinal()).suitStyle()
					== style.ordinal(), "the suit action for " + style.id() + " must map back to it");
		}
		helper.assertTrue(com.projecthero.mod.network.GreenLanternActionPayload.Action.CLEAR_CONSTRUCTS.suitStyle() == -1,
				"other actions pick no suit");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void glowAndTrailSwitchesToggleAndSurviveTheCodec(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		GreenLanternState s = GreenLantern.state(player);
		helper.assertTrue(s.bodyGlow && s.flightTrail, "glow and trail start on");
		helper.assertTrue(GreenLanternSuit.toggleBodyGlow(player), "the glow switch works for a bonded Lantern");
		helper.assertTrue(!GreenLantern.state(player).bodyGlow && GreenLantern.state(player).flightTrail,
				"the glow switch flips only the glow");
		helper.assertTrue(GreenLanternSuit.toggleFlightTrail(player), "the trail switch works for a bonded Lantern");
		helper.assertTrue(!GreenLantern.state(player).flightTrail, "the trail switch flips the trail");
		GreenLanternSuit.toggleBodyGlow(player);
		helper.assertTrue(GreenLantern.state(player).bodyGlow, "a second click turns the glow back on");

		GreenLanternState off = new GreenLanternState();
		off.bodyGlow = false;
		off.flightTrail = false;
		var tag = (net.minecraft.nbt.CompoundTag) GreenLanternState.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, off).getOrThrow();
		GreenLanternState back = GreenLanternState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).getOrThrow();
		helper.assertTrue(!back.bodyGlow && !back.flightTrail, "both switches round-trip through the save codec");
		helper.assertTrue(!back.copy().bodyGlow && !back.copy().flightTrail, "copy() keeps both switches");
		tag.remove("body_glow");
		tag.remove("flight_trail");
		GreenLanternState old = GreenLanternState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).getOrThrow();
		helper.assertTrue(old.bodyGlow && old.flightTrail, "a save from before v0.15.20 loads with both on");

		ServerPlayer plain = helper.makeMockServerPlayerInLevel();
		helper.assertFalse(GreenLanternSuit.toggleBodyGlow(plain), "no ring, no switch");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void hSuitsUpAndVNoLongerDoes(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		// V (slot 5) is the Giant Hand now -- it must not start a suit-up
		GreenLanternAbilityManager.handle(player, AbilitySlot.SLOT_5, true);
		GreenLanternAbilityManager.handle(player, AbilitySlot.SLOT_5, false);
		helper.assertTrue(GreenLantern.state(player).suitAnimDir == GreenLanternState.SUIT_IDLE && !GreenLantern.isSuited(player),
				"V must no longer suit up");
		// H (the SUIT_TOGGLE action) does
		GreenLanternAbilityManager.suitToggle(player);
		helper.assertTrue(GreenLantern.state(player).suitAnimDir == GreenLanternState.SUIT_SUITING_UP, "H should start a suit-up");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void removeRingButtonTakesTheRingOff(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		player.getInventory().clearContent();
		GreenLanternAbilityManager.removeRingFromMenu(player);
		helper.assertFalse(GreenLantern.hasPower(player), "Remove Ring should end the power");
		boolean ringBack = false;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ringBack |= !player.getInventory().getItem(i).isEmpty();
		}
		helper.assertTrue(ringBack, "the Power Ring should come back into the inventory");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void ringHandSitsOutInFrontOnTheRightSide(GameTestHelper helper) {
		ServerPlayer player = bonded(helper);
		player.setYBodyRot(0f); // facing south (+Z): the right hand is to the west (-X)
		net.minecraft.world.phys.Vec3 ring = GreenLanternSuit.ringHand(player);
		helper.assertTrue(ring.z > player.getZ() + 0.3, "the raised ring is in front of the body");
		helper.assertTrue(ring.x < player.getX() - 0.1, "the ring is on the right hand");
		helper.assertTrue(ring.y > player.getY() + 1.1 && ring.y < player.getY() + 1.7, "the ring is raised to about shoulder height");
		helper.succeed();
	}
}
