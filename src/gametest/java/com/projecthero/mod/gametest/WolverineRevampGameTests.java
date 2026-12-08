package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.hero.ExperimentalPowers;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.Powers;
import com.projecthero.mod.wolverine.Wolverine;
import com.projecthero.mod.wolverine.WolverineAbilities;
import com.projecthero.mod.wolverine.WolverineAbilityManager;
import com.projecthero.mod.wolverine.WolverineCombos;
import com.projecthero.mod.wolverine.WolverineConfig;
import com.projecthero.mod.wolverine.WolverineDamage;
import com.projecthero.mod.wolverine.WolverineFocus;
import com.projecthero.mod.wolverine.WolverinePassives;
import com.projecthero.mod.wolverine.WolverineScheduler;
import com.projecthero.mod.wolverine.WolverineTrack;
import com.projecthero.mod.wolverine.chamber.AdamantiumChamber;
import com.projecthero.mod.wolverine.chamber.AdamantiumChamberBlock;
import com.projecthero.mod.wolverine.chamber.ChamberTrial;
import com.projecthero.mod.wolverine.data.WolverineState;
import com.projecthero.mod.wolverine.item.WolverineItems;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: the Wolverine revamp -- claw tiers, the Bone Claw Serum, the healing costs, the new moves, N, and the Adamantium Chamber. */
public class WolverineRevampGameTests implements FabricGameTest {
	private static ServerPlayer wolverine(GameTestHelper h, boolean adamantium) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = h.absoluteVec(new Vec3(4.0, 1.0, 2.0));
		p.teleportTo(at.x, at.y, at.z);
		p.setYRot(0.0f);
		p.setXRot(0.0f);
		Wolverine.grant(p, adamantium);
		return p;
	}

	private static Zombie zombie(GameTestHelper h, ServerPlayer p, double distance) {
		Zombie z = EntityType.ZOMBIE.create(h.getLevel());
		z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
		z.setHealth(100.0f);
		Vec3 look = p.getLookAngle();
		z.moveTo(p.getX() + look.x * distance, p.getY(), p.getZ() + look.z * distance);
		z.setNoAi(true);
		z.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 9999)); // no sunburn in the sums
		h.getLevel().addFreshEntity(z);
		return z;
	}

	private static void edit(ServerPlayer p, java.util.function.Consumer<WolverineState> change) {
		WolverineState c = Wolverine.state(p).copy();
		change.accept(c);
		p.setAttached(ModAttachments.WOLVERINE_STATE, c);
	}

	/** Runs the move on its own clock, whatever rate the server ticks mock players at. */
	private static void afterMove(GameTestHelper h, ServerPlayer p, int ticks, Runnable check) {
		for (int i = 1; i <= ticks; i++) {
			h.runAfterDelay(i, () -> WolverineScheduler.tick(p));
		}
		h.runAfterDelay(ticks + 1, check);
	}

	// ---------------- tiers ----------------

	@GameTest(template = EMPTY_STRUCTURE)
	public void theBoneClawSerumMakesAnyoneAWolverineWithBoneClaws(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		ExperimentalPowers.grant(p, Powers.byKey("power_12_super_regeneration"));
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WolverineItems.BONE_CLAW_SERUM, 2));
		p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
		h.assertTrue(Wolverine.hasPower(p) && !Wolverine.adamantium(p), "Wolverine, with bone claws");
		h.assertTrue(HeroTiers.holdsHero(p, "wolverine"), "a Primary power like any other");
		h.assertTrue(p.getMainHandItem().getCount() == 1, "the serum is used up");
		p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
		h.assertTrue(p.getMainHandItem().getCount() == 1, "a second one is not wasted on him");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void oldSavesKeepAdamantiumAndTheTierRoundTrips(GameTestHelper h) {
		CompoundTag old = (CompoundTag) WolverineState.CODEC.encodeStart(NbtOps.INSTANCE, new WolverineState()).getOrThrow();
		old.remove("revamp");
		h.assertTrue(WolverineState.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow().adamantium(), "a Wolverine from before 0.18.2 keeps his metal");
		ServerPlayer p = wolverine(h, false);
		var tag = WolverineState.CODEC.encodeStart(NbtOps.INSTANCE, Wolverine.state(p)).getOrThrow();
		h.assertFalse(WolverineState.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow().adamantium(), "bone stays bone");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void boneClawsHitTwentyPercentWeakerAndHaveNoExecution(GameTestHelper h) {
		ServerPlayer p = wolverine(h, false);
		Wolverine.setClaws(p, true);
		WolverinePassives.reconcile(p);
		h.assertTrue(Math.abs(p.getAttributeValue(Attributes.ATTACK_DAMAGE) - 9.6) < 1e-3, "12 -> 9.6, got " + p.getAttributeValue(Attributes.ATTACK_DAMAGE));
		p.setShiftKeyDown(true);
		AbilityRouter.handleInput(p, 4, true);
		h.assertTrue(Wolverine.state(p).chargeStartedAt == 0L, "no Execution with bone claws");
		h.assertTrue(Wolverine.setTier(p, true), "now adamantium");
		h.assertTrue(Math.abs(p.getAttributeValue(Attributes.ATTACK_DAMAGE) - 12.0) < 1e-3, "full claw damage at once");
		AbilityRouter.handleInput(p, 4, true);
		h.assertTrue(Wolverine.state(p).chargeStartedAt != 0L, "and the Execution charges");
		h.succeed();
	}

	// ---------------- healing ----------------

	@GameTest(template = EMPTY_STRUCTURE)
	public void woundsLowBarAndFocusChangeWhatHealingCosts(GameTestHelper h) {
		ServerPlayer p = wolverine(h, true);
		WolverineState s = Wolverine.state(p);
		float step = WolverinePassives.healStep(s);
		h.assertTrue(WolverinePassives.healPrice(s) == 1.0f, "1 Healing Factor an HP");
		WolverinePassives.openWound(p);
		h.assertTrue(WolverinePassives.healPrice(Wolverine.state(p)) == 2.0f, "an open wound doubles it");
		p.setHealth(2.0f);
		for (int i = 1; i <= WolverineConfig.WOUND_TICKS / WolverineConfig.REGEN_INTERVAL_TICKS; i++) {
			p.setHealth(2.0f);
			p.tickCount = i * WolverineConfig.REGEN_INTERVAL_TICKS + 1000;
			WolverinePassives.tick(p);
		}
		h.assertTrue(Wolverine.state(p).revamp.woundTicks() == 0, "closed after 5 s of healing");
		edit(p, c -> c.healPool = WolverineConfig.HEAL_POOL_MAX * 0.24f);
		h.assertTrue(Math.abs(WolverinePassives.healStep(Wolverine.state(p)) - step / 2) < 1e-4, "half speed under a quarter of the bar");
		edit(p, c -> {
			c.healPool = WolverineConfig.HEAL_POOL_MAX;
			c.revamp = c.revamp.focus(true);
		});
		h.assertTrue(Math.abs(WolverinePassives.healStep(Wolverine.state(p)) - step * 3) < 1e-4 && WolverinePassives.healPrice(Wolverine.state(p)) == 2.0f,
				"Focus: three times as fast, twice the price");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aFullBarSavesHimTwiceInARow(GameTestHelper h) {
		ServerPlayer p = wolverine(h, true);
		for (int i = 0; i < 3; i++) {
			p.setHealth(1.0f);
			h.assertTrue(WolverineDamage.allowDeath(p, p.damageSources().generic(), 100.0f) == (i == 2), "two saves, then death (" + i + ")");
		}
		h.assertTrue(Math.abs(Wolverine.state(p).healPool - 50.0f) < 1e-3, "80 + 120 spent");
		h.assertTrue(WolverinePassives.surgeCost(Wolverine.state(p)) == 160.0f, "the next would cost 160");
		edit(p, c -> c.skinRecovery = 1.0f);
		h.assertTrue(WolverinePassives.surgeCost(Wolverine.state(p)) == 80.0f, "skin whole: back to 80");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aLethalFallNeedsTheBarToPayForIt(GameTestHelper h) {
		ServerPlayer p = wolverine(h, true);
		p.setHealth(5.0f);
		edit(p, c -> c.healPool = 20.0f);
		h.assertFalse(WolverineDamage.survivedLethalFall(p, 25.0f), "20 left cannot pay for 25");
		edit(p, c -> c.healPool = 25.0f);
		h.assertTrue(WolverineDamage.survivedLethalFall(p, 25.0f), "25 can");
		h.succeed();
	}

	// ---------------- moves ----------------

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void rIsClawRushThreeSlashes(GameTestHelper h) {
		ServerPlayer p = wolverine(h, true);
		Zombie z = zombie(h, p, 1.5);
		AbilityRouter.handleInput(p, 1, true);
		h.assertTrue(Wolverine.clawsOut(p), "a claw move deploys the claws");
		h.assertFalse(Wolverine.abilityReady(p, WolverineAbilities.RUSH), "cooldown started");
		AbilityRouter.handleInput(p, 2, true);
		h.assertTrue(Wolverine.abilityReady(p, WolverineAbilities.IMPALE), "no other claw move starts in the middle of it");
		afterMove(h, p, 20, () -> {
			float dealt = 100.0f - z.getHealth();
			h.assertTrue(dealt >= 27.0f && dealt <= 28.5f, "8 + 8 + 12, dealt " + dealt);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void gImpalesLiftsAndThrows(GameTestHelper h) {
		ServerPlayer p = wolverine(h, true);
		Zombie z = zombie(h, p, 1.5);
		double y = z.getY();
		AbilityRouter.handleInput(p, 2, true);
		afterMove(h, p, WolverineConfig.IMPALE_THROW_TICK - 3, () -> {
			h.assertTrue(z.getY() > y + 0.5, "held up off the ground, up " + (z.getY() - y));
			afterMove(h, p, 6, () -> {
				float dealt = 100.0f - z.getHealth();
				h.assertTrue(dealt >= 21.0f && dealt <= 22.5f, "14 + 8, dealt " + dealt);
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void impaleNeverLiftsAGiant(GameTestHelper h) {
		ServerPlayer p = wolverine(h, true);
		Zombie z = zombie(h, p, 1.5);
		h.assertTrue(WolverineCombos.liftable(z), "a zombie is light enough");
		z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(WolverineConfig.POUNCE_BOSS_HEALTH);
		h.assertFalse(WolverineCombos.liftable(z), "boss health is not");
		var golem = EntityType.RAVAGER.create(h.getLevel());
		h.assertFalse(WolverineCombos.liftable(golem), "nor is a Ravager");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void zIsBerserkerBarrageEightStrikesAndABleed(GameTestHelper h) {
		ServerPlayer p = wolverine(h, true);
		Zombie z = zombie(h, p, 1.5);
		AbilityRouter.handleInput(p, 4, true);
		AbilityRouter.handleInput(p, 4, false);
		h.assertTrue(Wolverine.state(p).chargeStartedAt == 0L, "plain Z does not charge the Execution");
		afterMove(h, p, 28, () -> {
			float dealt = 100.0f - z.getHealth();
			h.assertTrue(dealt >= 46.0f && dealt <= 51.0f, "8 x 6 and the first of the bleed, dealt " + dealt);
			h.succeed();
		});
	}

	// ---------------- N ----------------

	@GameTest(template = EMPTY_STRUCTURE)
	public void focusEndsWhenHeMovesOrLetsGo(GameTestHelper h) {
		ServerPlayer p = wolverine(h, true);
		h.assertFalse(Wolverine.focusing(p), "not yet");
		p.setOnGround(true);
		h.assertTrue(WolverineFocus.start(p), "standing still: Focus");
		WolverineFocus.stop(p);
		h.assertFalse(Wolverine.focusing(p), "let go");
		p.setOnGround(true);
		h.assertTrue(WolverineFocus.start(p), "again");
		p.teleportTo(p.getX() + 1.0, p.getY(), p.getZ());
		WolverineAbilityManager.serverTick(p);
		h.assertFalse(Wolverine.focusing(p), "moving ends it");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void scentTrackFollowsWhatHeLooksAt(GameTestHelper h) {
		ServerPlayer p = wolverine(h, true);
		Zombie z = zombie(h, p, 4.0);
		p.setXRot(10.0f);
		h.assertTrue(WolverineTrack.pick(p) == z, "the zombie he looks at");
		h.assertTrue(WolverineTrack.start(p) && WolverineTrack.tracking(p), "locked on");
		var trail = WolverineTrack.trail(p);
		h.assertTrue(!trail.isEmpty() && trail.get(trail.size() - 1).distanceTo(z.position()) < 1.5, "the trail ends at it");
		z.discard();
		WolverineAbilityManager.serverTick(p);
		h.assertFalse(WolverineTrack.tracking(p), "nothing left to follow");
		h.succeed();
	}

	// ---------------- the chamber ----------------

	private static BlockPos chamber(GameTestHelper h) {
		return AdamantiumChamber.BLOCK.build(h.getLevel(), h.absolutePos(new BlockPos(3, 1, 4)), Direction.NORTH);
	}

	private static ServerPlayer inChamber(GameTestHelper h, BlockPos master) {
		ServerPlayer p = wolverine(h, false);
		p.getInventory().add(new ItemStack(WolverineItems.ADAMANTIUM_SERUM, 2));
		h.assertTrue(AdamantiumChamber.begin(p, master), "a bone-claw Wolverine with a Liquid Adamantium can begin");
		h.assertTrue(Wolverine.inChamber(p) && h.getLevel().getBlockState(master).getValue(AdamantiumChamberBlock.CLOSED), "the lid is shut on him");
		return p;
	}

	private static int liquid(ServerPlayer p) {
		return p.getInventory().countItem(WolverineItems.ADAMANTIUM_SERUM);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theTrialIsFairFromAFullBarAndHardFromHalf(GameTestHelper h) {
		for (int seed = 0; seed < 20; seed++) {
			h.assertTrue(left(seed, 250.0f, 0) > 150.0f, "a clean run leaves plenty");
			h.assertTrue(left(seed, 250.0f, 6) > 0.0f, "a full bar takes one miss in six");
			h.assertTrue(left(seed, 125.0f, 8) <= 0.0f || left(seed, 125.0f, 6) <= 0.0f, "half a bar does not");
			h.assertTrue(left(seed, 250.0f, 1) <= 0.0f, "doing nothing is death");
		}
		h.succeed();
	}

	/** What is left of {@code pool} after missing every {@code every}th beat (0 = none). */
	private static float left(long seed, float pool, int every) {
		ChamberTrial t = new ChamberTrial(seed, pool, 0);
		for (int i = 0; i < t.beatMs.length && !t.over(); i++) {
			if (every == 0 || i % every != every - 1) {
				t.press(t.beatMs[i] + 40, t.beatLane[i]);
			}
		}
		t.advance(ChamberTrial.END_MS);
		return t.won() ? t.pool() : 0.0f;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void lastingTheChamberBondsTheMetal(GameTestHelper h) {
		BlockPos master = chamber(h);
		ServerPlayer p = inChamber(h, master);
		ServerPlayer other = wolverine(h, false);
		other.getInventory().add(new ItemStack(WolverineItems.ADAMANTIUM_SERUM));
		h.assertFalse(AdamantiumChamber.begin(other, master), "one at a time");
		AdamantiumChamber.playTo(p, ChamberTrial.END_MS, true);
		h.assertTrue(Wolverine.adamantium(p), "adamantium");
		h.assertTrue(Wolverine.state(p).healPool == 0.0f, "the bar ends at 0 whatever was left");
		h.assertTrue(liquid(p) == 1, "one Liquid Adamantium used up, has " + liquid(p));
		for (int i = 0; i <= AdamantiumChamber.SETTING_TICKS; i++) {
			AdamantiumChamber.tickPlayer(p);
		}
		h.assertTrue(Wolverine.clawsOut(p), "he bursts out with the claws");
		h.assertFalse(h.getLevel().getBlockState(master).getValue(AdamantiumChamberBlock.CLOSED), "the tank is open again");
		h.assertFalse(AdamantiumChamber.begin(p, master), "and not for a second go");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void runningOutInTheChamberIsARealDeath(GameTestHelper h) {
		BlockPos master = chamber(h);
		ServerPlayer p = inChamber(h, master);
		p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(net.minecraft.world.item.Items.TOTEM_OF_UNDYING));
		AdamantiumChamber.playTo(p, ChamberTrial.END_MS, false);
		h.assertTrue(p.isDeadOrDying(), "no Death Surge, no totem");
		h.assertFalse(Wolverine.adamantium(p) || Wolverine.inChamber(p), "still bone, the run is over");
		h.assertFalse(h.getLevel().getBlockState(master).getValue(AdamantiumChamberBlock.CLOSED), "the tank opens");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void leavingTheGameIsNoWayOutAndABrokenTankCostsNothing(GameTestHelper h) {
		BlockPos master = chamber(h);
		ServerPlayer p = inChamber(h, master);
		AdamantiumChamber.playTo(p, 8_000, true);
		AdamantiumChamber.onDisconnect(p);
		int ms = Wolverine.state(p).revamp.chamber().ms();
		float pool = Wolverine.state(p).healPool;
		h.assertTrue(ms >= 8_000 && pool < WolverineConfig.HEAL_POOL_MAX, "the run is saved on him, at " + ms);
		AdamantiumChamber.tickPlayer(p); // back in the game
		h.assertTrue(Wolverine.inChamber(p) && AdamantiumChamber.busy(h.getLevel(), master), "it picks up again");
		h.assertTrue(Wolverine.state(p).healPool <= pool, "with no Healing Factor won back");
		h.getLevel().removeBlock(master, false); // creative, commands, an explosion mod...
		AdamantiumChamber.tickPlayer(p);
		h.assertFalse(Wolverine.inChamber(p), "the tank is gone: he is free");
		h.assertTrue(p.isAlive() && liquid(p) == 2 && Wolverine.state(p).healPool == 0.0f, "alive, nothing used up, the bar empty");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void onlyBoneClawsWithLiquidAdamantiumCanStart(GameTestHelper h) {
		BlockPos master = chamber(h);
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = h.absoluteVec(new Vec3(4.0, 1.0, 2.0));
		p.teleportTo(at.x, at.y, at.z);
		p.getInventory().add(new ItemStack(WolverineItems.ADAMANTIUM_SERUM));
		h.assertFalse(AdamantiumChamber.begin(p, master), "not a Wolverine");
		Wolverine.grant(p, true);
		h.assertFalse(AdamantiumChamber.begin(p, master), "already adamantium");
		Wolverine.setTier(p, false);
		p.getInventory().clearContent();
		h.assertFalse(AdamantiumChamber.begin(p, master), "no Liquid Adamantium");
		h.succeed();
	}
}
