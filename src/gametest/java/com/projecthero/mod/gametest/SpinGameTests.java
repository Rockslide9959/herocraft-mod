package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.spin.Spin;
import com.projecthero.mod.spin.SpinAbilityManager;
import com.projecthero.mod.spin.SpinBalls;
import com.projecthero.mod.spin.SpinConfig;
import com.projecthero.mod.spin.SpinDamage;
import com.projecthero.mod.spin.SpinDisguise;
import com.projecthero.mod.spin.SpinItems;
import com.projecthero.mod.spin.SpinLearning;
import com.projecthero.mod.spin.SpinMarks;
import com.projecthero.mod.spin.SpinMoves;
import com.projecthero.mod.spin.SpinValkyrie;
import com.projecthero.mod.spin.data.SpinState;
import com.projecthero.mod.spin.entity.SteelBallEntity;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.PowerGrants;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.3 the Spin, re-laid in the v0.17.7 revamp: the item and the grant, the stats, the Spin bar, every move's damage and cost, the balls going out
 * and coming back (and the moves greyed meanwhile), the Golden Rectangle's Perfect Spin, Ball Breaker needing one, Valkyrie, Healing
 * Spin, Face Spin and squad safety. Mock players are not ticked by the server, so tests over time drive {@link Spin#tick} themselves
 * (one onEachTick per test, registered at the start; every check is a runAfterDelay registered at the start too). Mob hits are
 * asserted as ratios of the expected damage.
 */
public class SpinGameTests implements FabricGameTest {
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

	private static ServerPlayer spin(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 1.5, 1.5);
		helper.assertTrue(Spin.grant(p), "the grant works");
		return p;
	}

	private static void edit(ServerPlayer p, java.util.function.Consumer<SpinState> change) {
		SpinState n = Spin.state(p).copy();
		change.accept(n);
		p.setAttached(ModAttachments.SPIN_STATE, n);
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

	/** Lost health as a share of what was expected (1.0 = exactly). */
	private static float ratio(float before, LivingEntity e, float expected) {
		return (before - e.getHealth()) / expected;
	}

	private static boolean near(float ratio) {
		return ratio > 0.85f && ratio < 1.15f;
	}

	/** Spin.tick for {@code p} once a game tick for the whole test (registered once, at the start). */
	private static void ticker(GameTestHelper helper, ServerPlayer p) {
		helper.onEachTick(() -> Spin.tick(p));
	}

	// ---------------------------------------------------------------- v0.17.5

	/** v0.17.7 revamp: in Valkyrie's saddle plain G is the Ball Breaker hold (Shift would dismount) and Z stays the Golden Spin. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
	public void valkyrieSaddleMakesGTheBallBreakerHold(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		helper.assertTrue(SpinAbilityManager.moveFor(p, AbilitySlot.SLOT_2, false).equals(SpinAbilityManager.SPIN_TOUCH), "on foot: G is Spin Touch");
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.VALKYRIE), "Valkyrie comes");
		ticker(helper, p);
		helper.runAfterDelay(SpinConfig.VALKYRIE_GALLOP_TICKS + 5, () -> {
			helper.assertTrue(p.getVehicle() == SpinValkyrie.find(p) && SpinAbilityManager.ridingValkyrie(p), "in her saddle");
			helper.assertTrue(SpinAbilityManager.moveFor(p, AbilitySlot.SLOT_2, false).equals(SpinAbilityManager.BALL_BREAKER), "G: Ball Breaker");
			helper.assertTrue(SpinAbilityManager.moveFor(p, AbilitySlot.SLOT_4, false).equals(SpinAbilityManager.GOLDEN_SPIN), "Z: Golden Spin");
			helper.assertTrue(SpinAbilityManager.moveFor(p, AbilitySlot.SLOT_1, false).equals(SpinAbilityManager.STEEL_BALL), "R is unchanged");
			p.stopRiding();
			helper.assertTrue(SpinAbilityManager.moveFor(p, AbilitySlot.SLOT_2, false).equals(SpinAbilityManager.SPIN_TOUCH), "off her: G is Spin Touch again");
			helper.succeed();
		});
	}

	/** v0.17.5 (user): a ball on its way home hits what it passes through, once. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
	public void returningBallHitsWhatItPasses(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		Zombie zb = zombie(helper, 1.5, 4.0, 100.0);
		ticker(helper, p);
		Vec3 from = helper.absoluteVec(new Vec3(1.5, 3.2, 6.5));
		SteelBallEntity ball = SteelBallEntity.recall(p, 0, from, InteractionHand.MAIN_HAND);
		float[] after = { -1f };
		helper.onEachTick(() -> {
			if (after[0] < 0f && zb.getHealth() < 100f) {
				after[0] = zb.getHealth();
			}
		});
		helper.runAfterDelay(40, () -> {
			helper.assertTrue(after[0] > 0f, "the zombie in the way was hit: " + zb.getHealth());
			// the spin mark it leaves ticks a little on its own; a second ball hit would cost another ~BALL_RETURN_DAMAGE
			helper.assertTrue(after[0] - zb.getHealth() < SpinConfig.BALL_RETURN_DAMAGE * 0.5f, "only one ball hit: " + after[0] + " then " + zb.getHealth());
			helper.assertTrue(ball.isRemoved(), "the ball still came home");
			helper.succeed();
		});
	}

	/** v0.17.5 (user): Spin users see Stands. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void spinUsersSeeStands(GameTestHelper helper) {
		ServerPlayer plain = mock(helper, 4.5, 4.5);
		helper.assertFalse(com.projecthero.mod.stand.Stands.seesStands(plain), "no power: no Stands");
		ServerPlayer p = spin(helper);
		helper.assertTrue(com.projecthero.mod.stand.Stands.seesStands(p), "the Spin sees them");
		helper.assertTrue(com.projecthero.mod.stand.Stands.SYNC_PREDICATE.test(plain, p), "and receives a Stand user's state");
		helper.succeed();
	}

	// ---------------------------------------------------------------- the power

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void steelBallsTeachTheSpinAsTheOnePrimary(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 1.5, 1.5);
		com.projecthero.mod.kryptonian.Kryptonian.grant(p);
		helper.assertTrue(SpinLearning.item() == SpinItems.ZEPPELI_STEEL_BALLS, "the right-click hook finds ART's item by id");
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SpinItems.ZEPPELI_STEEL_BALLS));
		helper.assertTrue(SpinLearning.learn(p, InteractionHand.MAIN_HAND), "right-click learns the Spin");
		helper.assertTrue(Spin.hasPower(p) && HeroTiers.holdsHero(p, Spin.KEY), "Spin is a Hero-Tier power");
		helper.assertTrue(!SpinLearning.isBalls(p.getMainHandItem()), "the loot item is spent");
		helper.assertTrue(SpinBalls.inHand(p, InteractionHand.MAIN_HAND) == 0 && SpinBalls.inHand(p, InteractionHand.OFF_HAND) == 1,
				"it became his two Steel Balls: ball 0 in the main hand, ball 1 in the off hand");
		helper.assertTrue(p.getMainHandItem().is(SpinItems.STEEL_BALL) && SpinBalls.id(p.getMainHandItem()).owner().equals(p.getUUID()),
				"a real steel_ball item, bound to him");
		helper.assertTrue(!com.projecthero.mod.kryptonian.Kryptonian.hasPower(p), "it replaced the Kryptonian (one Primary)");
		helper.assertTrue(!PowerGrants.missingHeroTiers(p).contains(Spin.KEY) && PowerGrants.NOT_FROM_SERUMS.contains(Spin.KEY),
				"random serums never give it");
		helper.assertTrue(Spin.spin(p) == SpinConfig.SPIN_MAX && Spin.ballsReady(p) == 2, "a full bar and both balls to start");
		p.getInventory().add(new ItemStack(SpinItems.ZEPPELI_STEEL_BALLS));
		int slot = p.getInventory().findSlotMatchingItem(new ItemStack(SpinItems.ZEPPELI_STEEL_BALLS));
		ItemStack second = p.getInventory().getItem(slot);
		ItemStack ball0 = p.getMainHandItem();
		p.setItemInHand(InteractionHand.MAIN_HAND, second);
		p.getInventory().setItem(slot, ball0);
		helper.assertTrue(!SpinLearning.learn(p, InteractionHand.MAIN_HAND) && SpinLearning.isBalls(p.getMainHandItem()), "a second set does nothing");
		Spin.revoke(p);
		helper.assertTrue(!Spin.hasPower(p), "revoked");
		boolean anyBall = false;
		for (int k = 0; k < p.getInventory().getContainerSize(); k++) {
			anyBall |= p.getInventory().getItem(k).is(SpinItems.STEEL_BALL);
		}
		helper.assertTrue(!anyBall, "revoking took both balls away");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
	public void passiveRegenerationOne(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		p.setHealth(10f);
		helper.onEachTick(() -> Spin.tick(p));
		helper.runAfterDelay(SpinConfig.REGEN_EVERY_TICKS * 2 + 2, () -> {
			float gained = p.getHealth() - 10f;
			helper.assertTrue(gained >= 1.5f && gained <= 3.5f, "Regeneration I: about 1 health per 2.5 s, gained " + gained);
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void statsAndDamageResistance(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		helper.assertTrue(Math.abs(p.getMaxHealth() - 20f) < 0.01f, "no extra hearts (20), got " + p.getMaxHealth());
		double speedBase = p.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue();
		helper.assertTrue(Math.abs(p.getAttributeValue(Attributes.MOVEMENT_SPEED) - speedBase * 1.15) < 1.0e-4, "+15% speed");
		helper.assertTrue(Math.abs(p.getAttributeValue(Attributes.ATTACK_DAMAGE) - (p.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() + SpinConfig.MELEE_BONUS)) < 1.0e-4,
				"+11 melee (v0.17.7 City tier)");
		p.setHealth(20f);
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().magic(), 10f);
		helper.assertTrue(Math.abs(p.getHealth() - (20f - 6f)) < 0.05f, "40% off a hit (10 -> 6, v0.17.7 City tier), health " + p.getHealth());
		Spin.revoke(p);
		helper.assertTrue(Math.abs(p.getMaxHealth() - 20f) < 0.01f, "still 20 without the power");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void spinBarRefillsFourASecond(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		Spin.setSpin(p, 10f);
		float[] last = { -1f };
		boolean[] ok = { true };
		helper.onEachTick(() -> {
			Spin.tick(p);
			float now = Spin.spin(p);
			if (last[0] >= 0f && now < SpinConfig.SPIN_MAX && Math.abs(now - last[0] - SpinConfig.SPIN_REGEN_PER_TICK) > 1.0e-3f) {
				ok[0] = false;
			}
			last[0] = now;
		});
		helper.runAfterDelay(30, () -> {
			helper.assertTrue(ok[0], "every tick adds exactly 0.2 Spin (4 a second)");
			helper.assertTrue(Spin.spin(p) > 10f && Spin.spin(p) <= SpinConfig.SPIN_MAX, "and it's filling");
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- the balls

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
	public void steelBallHitsSpinsAndComesBack(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		Zombie z = zombie(helper, 5.5, 1.5, 100);
		look(p, z);
		float before = z.getHealth();
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.STEEL_BALL), "R throws");
		helper.assertTrue(Math.abs(Spin.spin(p) - (100f - SpinConfig.BALL_COST)) < 0.01f, "15 Spin");
		helper.assertTrue(Spin.ballsReady(p) == 1 && (Spin.state(p).thrown & 1) != 0, "ball 0 is out");
		helper.assertTrue(p.getMainHandItem().isEmpty() && SpinBalls.inHand(p, InteractionHand.OFF_HAND) == 1, "the throw emptied the main hand");
		helper.assertTrue(!SpinAbilityManager.ballsAllow(p, SpinAbilityManager.SPIN_SCAN) && !SpinAbilityManager.ballsAllow(p, SpinAbilityManager.WRECKING_BALL)
				&& !SpinAbilityManager.ballsAllow(p, SpinAbilityManager.SPIN_SHIELD), "ball moves need a ball in the main hand");
		helper.runAfterDelay(15, () -> {
			helper.assertTrue(near(ratio(before, z, SpinConfig.BALL_DAMAGE)), "12 damage, lost " + (before - z.getHealth()));
			helper.assertTrue(SpinMarks.spun(z), "the target spins");
			z.setTarget(p);
			helper.assertTrue(z.getTarget() == null, "a spun mob can't aim (no target)");
		});
		helper.runAfterDelay(80, () -> {
			helper.assertTrue(Spin.ballsReady(p) == 2 && Spin.state(p).thrown == 0, "the ball came back to the hand");
			helper.assertTrue(SpinBalls.inHand(p, InteractionHand.MAIN_HAND) == 0, "into the same (main) hand");
			helper.assertTrue(helper.getLevel().getEntitiesOfClass(SteelBallEntity.class, p.getBoundingBox().inflate(40)).isEmpty(), "no ball left out");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void bothBallsOutGreyTheRest(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.STEEL_BALL), "R throws the main-hand ball");
		Spin.clearCooldowns(p);
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.STEEL_BALL), "R again throws the off-hand ball");
		helper.assertTrue(Math.abs(Spin.spin(p) - (100f - 2 * SpinConfig.BALL_COST)) < 0.01f, "15 Spin each");
		helper.assertTrue(Spin.state(p).thrown == 3 && Spin.ballsReady(p) == 0, "both balls are out");
		Spin.clearCooldowns(p);
		helper.assertTrue(!SpinMoves.use(p, SpinAbilityManager.WRECKING_BALL), "Shift+R is refused with no ball in hand");
		helper.assertTrue(!SpinMoves.startCharge(p, SpinAbilityManager.GOLDEN_SPIN), "and so is the Golden Spin");
		helper.assertTrue(!SpinMoves.startShield(p), "and the Spin Shield");
		helper.assertTrue(SpinAbilityManager.ballsAllow(p, SpinAbilityManager.SPIN_STEP), "Spin Step needs no ball");
		helper.assertTrue(Math.abs(Spin.spin(p) - 70f) < 0.01f, "refused moves cost nothing");
		helper.succeed();
	}

	/**
	 * v0.17.4 Gyro's suit: with the coat and trousers on, a ball anywhere in the inventory works without holding it (the hand keeps
	 * what it holds), the throw takes it from its slot and the catch puts it back in the inventory, not the hand; the Spin bar refills
	 * 30% faster in the suit and 30% faster on a horse, adding up.
	 */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
	public void gyroSuitThrowsFromTheHolstersAndChargesFaster(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		ticker(helper, p);
		helper.assertTrue(Math.abs(Spin.spinRegenMultiplier(p) - 1f) < 1.0e-4f, "plain refill without the suit");
		// both balls into the inventory, a sword in the main hand
		ItemStack b0 = p.getMainHandItem().copy(), b1 = p.getOffhandItem().copy();
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
		p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
		p.getInventory().setItem(12, b0);
		p.getInventory().setItem(13, b1);
		helper.assertTrue(SpinBalls.inHand(p, InteractionHand.MAIN_HAND) < 0, "no suit: an inventory ball is not ready");
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(com.projecthero.mod.spin.GyroSuitItem.COAT));
		p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(com.projecthero.mod.spin.GyroSuitItem.TROUSERS));
		helper.assertTrue(SpinBalls.inHand(p, InteractionHand.MAIN_HAND) == 0 && SpinBalls.inHand(p, InteractionHand.OFF_HAND) == 1,
				"in the suit both holstered balls are ready");
		helper.assertTrue(SpinBalls.holsteredCount(p) == 2 && Spin.ballsReady(p) == 2, "two on the belt");
		helper.assertTrue(Math.abs(Spin.spinRegenMultiplier(p) - 1.3f) < 1.0e-4f, "+30% in the suit");
		Zombie z = zombie(helper, 5.5, 1.5, 100);
		look(p, z);
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.STEEL_BALL), "R throws a holstered ball");
		helper.assertTrue(p.getMainHandItem().is(Items.IRON_SWORD), "the sword stays in the hand");
		helper.assertTrue(p.getInventory().getItem(12).isEmpty() && (Spin.state(p).thrown & 1) != 0, "ball 0 left its slot");
		helper.assertTrue(SpinBalls.holsteredCount(p) == 1, "one left on the belt");
		helper.runAfterDelay(80, () -> {
			helper.assertTrue(Spin.state(p).thrown == 0 && SpinBalls.inInventory(p, 0), "the ball came back");
			helper.assertTrue(p.getMainHandItem().is(Items.IRON_SWORD) && SpinBalls.heldIndex(p, InteractionHand.MAIN_HAND) < 0,
					"back onto the holsters, not into the hand");
			helper.assertTrue(SpinBalls.holsteredCount(p) == 2, "both on the belt again");
			Horse h = helper.spawnWithNoFreeWill(EntityType.HORSE, new Vec3(1.5, 2.0, 3.5));
			p.startRiding(h, true);
			helper.assertTrue(Math.abs(Spin.spinRegenMultiplier(p) - 1.6f) < 1.0e-4f, "suit and horse add up: +60%, got " + Spin.spinRegenMultiplier(p));
			p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
			helper.assertTrue(Math.abs(Spin.spinRegenMultiplier(p) - 1.3f) < 1.0e-4f, "the horse alone: +30%");
			helper.assertTrue(SpinBalls.inHand(p, InteractionHand.MAIN_HAND) < 0, "without the coat the holsters don't work");
			p.stopRiding();
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- the balls are items he holds

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void movesNeedTheBallsInHand(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		ItemStack b0 = p.getMainHandItem(), b1 = p.getOffhandItem();
		p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		p.getInventory().setItem(9, b0); // in the backpack, not in hand
		helper.assertTrue(!SpinAbilityManager.ballsAllow(p, SpinAbilityManager.SPIN_TOUCH) && !SpinAbilityManager.ballsAllow(p, SpinAbilityManager.SPIN_SCAN),
				"ball moves are greyed with no ball in the main hand (the off hand doesn't count)");
		helper.assertTrue(SpinAbilityManager.ballsAllow(p, SpinAbilityManager.STEEL_BALL), "...except R, which throws the off-hand ball");
		helper.assertTrue(!SpinMoves.use(p, SpinAbilityManager.SPIN_QUAKE) && !SpinMoves.startCharge(p, SpinAbilityManager.GOLDEN_SPIN)
				&& !SpinMoves.startShield(p), "nor Shift+G, nor Z, nor C");
		helper.assertTrue(Math.abs(Spin.spin(p) - SpinConfig.SPIN_MAX) < 0.01f, "nothing paid");
		helper.assertTrue(SpinAbilityManager.ballsAllow(p, SpinAbilityManager.SPIN_STEP) && SpinAbilityManager.ballsAllow(p, SpinAbilityManager.VALKYRIE),
				"Spin Step and Valkyrie need no ball");
		// one ball in the main hand only: every move is fine (no move needs two since the v0.17.7 revamp)
		p.getInventory().setItem(9, ItemStack.EMPTY);
		p.setItemInHand(InteractionHand.MAIN_HAND, b0);
		p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
		p.getInventory().setItem(10, b1);
		for (String id : new String[] { SpinAbilityManager.STEEL_BALL, SpinAbilityManager.WRECKING_BALL, SpinAbilityManager.SPIN_SHIELD,
				SpinAbilityManager.SPIN_HEAL, SpinAbilityManager.FACE_SPIN, SpinAbilityManager.BALL_BREAKER }) {
			helper.assertTrue(SpinAbilityManager.ballsAllow(p, id), "one ball in the main hand: " + id + " is fine");
		}
		// someone else's ball is no use
		ServerPlayer other = mock(helper, 4.5, 4.5);
		Spin.grant(other);
		p.setItemInHand(InteractionHand.MAIN_HAND, other.getMainHandItem().copy());
		helper.assertTrue(!SpinAbilityManager.ballsAllow(p, SpinAbilityManager.SPIN_TOUCH), "another player's ball doesn't count");
		p.setItemInHand(InteractionHand.MAIN_HAND, b0);
		helper.assertTrue(SpinAbilityManager.ballsAllow(p, SpinAbilityManager.SPIN_TOUCH), "his own: Spin Touch is ready");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
	public void twoThrowsEmptyBothHandsAndRefillThem(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.STEEL_BALL), "R (main hand)");
		Spin.clearCooldowns(p);
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.STEEL_BALL), "R again (off hand)");
		helper.assertTrue(p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty(), "both hands emptied: the balls really left");
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT)); // he picks something up meanwhile
		helper.runAfterDelay(80, () -> {
			helper.assertTrue(Spin.state(p).thrown == 0, "both came back");
			helper.assertTrue(SpinBalls.inHand(p, InteractionHand.OFF_HAND) == 1, "ball 1 went back into the (empty) off hand");
			helper.assertTrue(p.getMainHandItem().is(Items.DIRT) && SpinBalls.inInventory(p, 0), "ball 0 found the main hand full: a free slot");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
	public void droppedBallOwnerOnlyAndRecalled(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		ServerPlayer stranger = mock(helper, 5.5, 5.5);
		ItemStack b0 = p.getMainHandItem().copy();
		p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		Vec3 at = helper.absoluteVec(new Vec3(5.5, 2.0, 5.5));
		net.minecraft.world.entity.item.ItemEntity drop = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(), at.x, at.y, at.z, b0);
		drop.setNoPickUpDelay();
		helper.getLevel().addFreshEntity(drop);
		drop.playerTouch(stranger);
		helper.assertTrue(drop.isAlive() && !drop.getItem().isEmpty(), "nobody but the owner picks it up");
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.STEEL_BALL), "R with an empty main hand recalls it");
		helper.assertTrue(drop.isRemoved() && Spin.state(p).thrown == 1, "it lifted off the ground and is flying home");
		// the other ball "left in a chest": gone from his inventory without a trace
		ItemStack inChest = p.getOffhandItem().copy();
		p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
		helper.runAfterDelay(40, () -> {
			helper.assertTrue(SpinBalls.inHand(p, InteractionHand.MAIN_HAND) == 0, "the dropped ball is back in his main hand");
			p.getInventory().setItem(9, p.getMainHandItem());
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.STEEL_BALL), "R again: the chest ball is recalled too");
			helper.assertTrue(SpinBalls.stale(helper.getLevel().getServer(), inChest), "the copy in the chest is no longer his ball");
		});
		helper.runAfterDelay(100, () -> {
			helper.assertTrue(SpinBalls.inHand(p, InteractionHand.MAIN_HAND) == 1, "the chest ball flew into his main hand");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aBallMarkedOutWithNoEntityIsGivenBack(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		edit(p, s -> s.thrown = 1); // "out", but its entity is gone (or stuck where nothing ticks)
		SpinBalls.settleStuckBalls(p);
		helper.assertTrue(Spin.state(p).thrown == 0 && SpinBalls.inHand(p, InteractionHand.MAIN_HAND) == 0, "the ball is back in his hand");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
	public void destroyedBallComesBack(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		ItemStack b1 = p.getOffhandItem().copy();
		p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
		Vec3 at = helper.absoluteVec(new Vec3(4.5, 2.0, 4.5));
		net.minecraft.world.entity.item.ItemEntity drop = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(), at.x, at.y, at.z, b1);
		helper.getLevel().addFreshEntity(drop);
		helper.runAfterDelay(2, () -> drop.kill()); // lava, the void, /kill: it's gone with the ball inside
		helper.runAfterDelay(5, () -> {
			long due = Spin.state(p).respawn(1);
			helper.assertTrue(due > 0L && due - helper.getLevel().getGameTime() > SpinConfig.BALL_RESPAWN_TICKS - 10,
					"a new ball is due in 30 s, due " + due);
			edit(p, s -> s.respawn1 = 1L); // skip the wait
			Spin.tick(p);
			helper.assertTrue(SpinBalls.inInventory(p, 1), "ball 1 is back in his inventory");
			helper.assertTrue(SpinBalls.stale(helper.getLevel().getServer(), b1), "and the old one would be stale");
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- curving after the look
	// These need more room than the 8x8 barrier box, so they run high above it (open sky, nothing to hit but the targets),
	// with the targets floating (no AI, no gravity) and fire-proof (daylight would add burn damage).

	/**
	 * Each sky test flies at its own height (set by {@link #skySpin}, read straight after it in the same setup): in a batch their
	 * structures sit side by side, and a ball flying 14 blocks would otherwise reach a neighbour's zombie or wolf first.
	 */
	private static double sky = 80.0;

	/**
	 * The gametest server only ticks entities in the chunks under each test's structure, so a ball or target more than a few blocks
	 * outside the 8x8 box may sit in a chunk that never ticks (it depends on where the batch lays the test out). Force-load the
	 * chunks round the test. They are not released: a neighbouring test may rely on one of them, and the test world is thrown away.
	 */
	private static void forceSky(GameTestHelper helper) {
		Vec3 c = helper.absoluteVec(new Vec3(1.5, sky, 1.5));
		int cx = ((int) Math.floor(c.x)) >> 4, cz = ((int) Math.floor(c.z)) >> 4;
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				helper.getLevel().setChunkForced(cx + dx, cz + dz, true);
			}
		}
	}

	/**
	 * Runs {@code steps} (tick offset -> action) once every chunk round the sky test ticks entities (forcing them may have to load
	 * them first, which takes a while under a full batch: a ball flying into a chunk that isn't ticking yet just stops). Offsets
	 * count from that moment. One onEachTick, registered at the start.
	 */
	private static void skySteps(GameTestHelper helper, java.util.Map<Integer, Runnable> steps) {
		Vec3 c = helper.absoluteVec(new Vec3(1.5, sky, 1.5));
		int[] tick = { 0 }, start = { -1 };
		helper.onEachTick(() -> {
			tick[0]++;
			if (start[0] < 0) {
				for (int dx = -32; dx <= 32; dx += 16) {
					for (int dz = -32; dz <= 32; dz += 16) {
						if (!helper.getLevel().isPositionEntityTicking(net.minecraft.core.BlockPos.containing(c.x + dx, c.y, c.z + dz))) {
							helper.assertTrue(tick[0] < 150, "the chunks round the test never started ticking");
							return;
						}
					}
				}
				start[0] = tick[0];
			}
			Runnable r = steps.get(tick[0] - start[0]);
			if (r != null) {
				r.run();
			}
		});
	}

	private static ServerPlayer skySpin(GameTestHelper helper, double height) {
		sky = height;
		forceSky(helper);
		ServerPlayer p = mock(helper, 1.5, 1.5);
		Vec3 at = helper.absoluteVec(new Vec3(1.5, sky, 1.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f); // facing +z, level
		p.setNoGravity(true);
		helper.assertTrue(Spin.grant(p), "the grant works");
		return p;
	}

	private static <T extends LivingEntity> T floating(T e) {
		e.setNoGravity(true);
		if (e instanceof net.minecraft.world.entity.Mob m) {
			m.setNoAi(true);
		}
		e.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1000));
		return e;
	}

	/** {@code dist} blocks from the player's spot, {@code deg} degrees to his left of straight ahead (+z). */
	private static Vec3 skyAt(double dist, double deg) {
		double r = Math.toRadians(deg);
		return new Vec3(1.5 + dist * Math.sin(r), sky, 1.5 + dist * Math.cos(r));
	}

	private static SteelBallEntity ballOf(GameTestHelper helper, ServerPlayer p) {
		var balls = helper.getLevel().getEntitiesOfClass(SteelBallEntity.class, p.getBoundingBox().inflate(40), b -> b.getOwner() == p);
		return balls.isEmpty() ? null : balls.get(0);
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 250)
	public void ballCurvesOntoAMobHeTurnsToFace(GameTestHelper helper) {
		ServerPlayer p = skySpin(helper, 80.0);
		Zombie z = floating(zombie(helper, skyAt(14, 30).x, skyAt(14, 30).z, 100));
		z.moveTo(helper.absoluteVec(skyAt(14, 30)));
		float before = z.getHealth();
		boolean[] locked = { false };
		double[] closest = { 999 };
		int[] ticksSeen = { 0 };
		StringBuilder trace = new StringBuilder();
		helper.onEachTick(() -> {
			SteelBallEntity b = ballOf(helper, p);
			if (b != null && b.homing() == z) {
				locked[0] = true;
			}
			if (b != null) {
				ticksSeen[0]++;
				closest[0] = Math.min(closest[0], b.position().distanceTo(z.getBoundingBox().getCenter()));
				if (trace.length() < 400) {
					Vec3 r = b.position().subtract(p.position());
					trace.append(String.format("[%d %.1f,%.1f,%.1f%s]", b.tickCount, r.x, r.y, r.z, b.returning() ? "R" : ""));
				}
			}
		});
		skySteps(helper, java.util.Map.of(
				0, () -> helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.STEEL_BALL), "R throws straight ahead, 7 blocks wide of the zombie"),
				2, () -> look(p, z), // the flick: 30 degrees onto the zombie
				30, () -> {
			helper.assertTrue(locked[0], "the ball homed onto the zombie under the crosshair");
			helper.assertTrue(near(ratio(before, z, SpinConfig.BALL_DAMAGE)), "it curved in and hit: lost " + (before - z.getHealth())
					+ " (zombie removed " + z.isRemoved() + " alive " + z.isAlive() + " hurtTime " + z.invulnerableTime + "; ball seen " + ticksSeen[0]
					+ " ticks, closest " + String.format("%.2f", closest[0]) + "; zombie at " + z.position().subtract(p.position()) + " " + trace + ")");
			helper.succeed();
		}));
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 250)
	public void ballWontCurveOntoAMobBehindIt(GameTestHelper helper) {
		ServerPlayer p = skySpin(helper, 110.0);
		// 60 degrees off and close to him: once the ball is 18 blocks out, it would need a turn of over 160 degrees
		Zombie z = floating(zombie(helper, 1.5, 1.5, 100));
		z.moveTo(helper.absoluteVec(skyAt(5, 60)));
		float before = z.getHealth();
		boolean[] locked = { false };
		float[] turned = { 0f };
		helper.onEachTick(() -> {
			SteelBallEntity b = ballOf(helper, p);
			if (b != null) {
				locked[0] |= b.homing() == z;
				turned[0] = Math.max(turned[0], b.turned());
			}
		});
		skySteps(helper, java.util.Map.of(
				0, () -> helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.STEEL_BALL), "R throws straight ahead"),
				15, () -> look(p, z),
				45, () -> {
			helper.assertTrue(!locked[0], "never homed: the curve it needs is far too sharp");
			helper.assertTrue(turned[0] <= SpinConfig.CURVE_MAX_TOTAL_DEG + 0.5f, "and it never turned more than 120, turned " + turned[0]);
			helper.assertTrue(z.getHealth() == before, "missed, lost " + (before - z.getHealth()));
			helper.succeed();
		}));
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 250)
	public void ballNeverHomesOnSquadmatesOrTheirPets(GameTestHelper helper) {
		ServerPlayer p = skySpin(helper, 140.0);
		ServerPlayer mate = mock(helper, 1.5, 1.5);
		mate.setNoGravity(true);
		mate.moveTo(helper.absoluteVec(skyAt(10, 25)));
		Wolf wolf = floating(helper.spawnWithNoFreeWill(EntityType.WOLF, new Vec3(1.5, 2.0, 1.5)));
		wolf.moveTo(helper.absoluteVec(skyAt(12, 25)));
		var squads = com.projecthero.mod.squad.SquadManager.get(helper.getLevel().getServer());
		var squad = squads.create("SpinCurve" + helper.getLevel().getGameTime(), p.getUUID());
		squads.addMember(squad, mate.getUUID());
		wolf.tame(mate);
		float m0 = mate.getHealth(), w0 = wolf.getHealth();
		boolean[] bad = { false };
		helper.onEachTick(() -> {
			SteelBallEntity b = ballOf(helper, p);
			if (b != null && (b.homing() == mate || b.homing() == wolf)) {
				bad[0] = true;
			}
		});
		skySteps(helper, java.util.Map.of(
				0, () -> helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.STEEL_BALL), "R throws"),
				2, () -> look(p, mate),
				14, () -> look(p, wolf),
				40, () -> {
			try {
				helper.assertTrue(!bad[0], "the ball never homed onto the squadmate or their wolf");
				helper.assertTrue(mate.getHealth() == m0 && wolf.getHealth() == w0, "both untouched");
			} finally {
				squads.disband(squad);
			}
			helper.succeed();
		}));
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void turnNeededMatchesTheTurningCircle(GameTestHelper helper) {
		Vec3 o = Vec3.ZERO, fwd = new Vec3(0, 0, 1);
		helper.assertTrue(Math.abs(SteelBallEntity.turnNeeded(o, fwd, new Vec3(0, 0, 10), 5)) < 1.0e-6, "dead ahead: no turn");
		helper.assertTrue(SteelBallEntity.turnNeeded(o, fwd, new Vec3(3, 0, 1), 5) < 0, "inside the turning circle: can't reach");
		double side = SteelBallEntity.turnNeeded(o, fwd, new Vec3(15, 0, 0), 5); // 90 degrees off, outside the circle
		helper.assertTrue(side > Math.toRadians(90) && side < Math.toRadians(180), "a target square to the side needs more than 90, got "
				+ Math.toDegrees(side));
		helper.succeed();
	}

	// ---------------------------------------------------------------- the Golden Rectangle

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
	public void perfectSpinWindowAndGoldenSpinDamage(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		int t = SpinConfig.GOLDEN_CHARGE_TICKS;
		helper.assertTrue(Spin.isPerfect(t, t) && Spin.isPerfect(t - SpinConfig.PERFECT_WINDOW, t) && Spin.isPerfect(t + SpinConfig.PERFECT_WINDOW, t),
				"the window is the close +-3 ticks");
		helper.assertTrue(!Spin.isPerfect(t - SpinConfig.PERFECT_WINDOW - 1, t) && !Spin.isPerfect(t + SpinConfig.PERFECT_WINDOW + 1, t), "outside it isn't");
		Zombie a = zombie(helper, 4.5, 1.5, 200);
		Zombie b = zombie(helper, 6.5, 1.5, 200);
		a.setNoAi(true);
		b.setNoAi(true); // knocked-back zombies wandered off the line now and then
		b.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
		b.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
		b.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
		b.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
		look(p, a);
		float[] b1 = new float[1];
		float[] a0 = new float[1];
		// a plain release (not Perfect): just an ordinary Steel Ball throw (user, 2026-11-12)
		helper.runAfterDelay(3, () -> {
			a0[0] = a.getHealth();
			helper.assertTrue(SpinMoves.startCharge(p, SpinAbilityManager.GOLDEN_SPIN), "Z starts the rectangle");
			helper.assertTrue(Spin.charging(p) == SpinState.CHARGE_GOLDEN && Spin.chargeTarget(p) == t, "charging, 30 ticks to close");
			helper.assertTrue(SpinMoves.releaseCharge(p, SpinAbilityManager.GOLDEN_SPIN), "released at once: still fires, not Perfect");
			helper.assertTrue(SpinMoves.lastGoldenHits == 0, "no piercing golden line, got " + SpinMoves.lastGoldenHits);
			SteelBallEntity ball = helper.getLevel().getEntitiesOfClass(SteelBallEntity.class, p.getBoundingBox().inflate(10)).stream().findFirst().orElse(null);
			helper.assertTrue(ball != null && ball.mode() == SteelBallEntity.MODE_HIT && !ball.golden(), "the ball went as a plain R throw");
			helper.assertTrue(Math.abs(Spin.spin(p) - (100f - SpinConfig.BALL_COST)) < 0.01f, "paid like R: 15 Spin, got " + Spin.spin(p));
			helper.assertTrue(SpinAbilityManager.cooldownRemaining(p, SpinAbilityManager.GOLDEN_SPIN) == 0, "no Golden Spin cooldown");
		});
		helper.runAfterDelay(12, () -> {
			helper.assertTrue(near(ratio(a0[0], a, SpinConfig.BALL_DAMAGE)), "the same 12 as R to the first zombie, lost " + (a0[0] - a.getHealth()));
			// get ready for the Perfect one: the ball home, the bar full, no cooldown
			helper.getLevel().getEntitiesOfClass(SteelBallEntity.class, p.getBoundingBox().inflate(60)).forEach(SteelBallEntity::discard);
			Spin.clearCooldowns(p);
			Spin.setSpin(p, 100f);
			look(p, a);
			b1[0] = b.getHealth();
			helper.assertTrue(SpinMoves.startCharge(p, SpinAbilityManager.GOLDEN_SPIN), "charging again (" + Spin.readyBall(p) + ")");
		});
		// released right on the close: a Perfect Spin, through the armour
		helper.runAfterDelay(12 + t, () -> {
			b.invulnerableTime = 0;
			look(p, b);
			helper.assertTrue(SpinMoves.releaseCharge(p, SpinAbilityManager.GOLDEN_SPIN), "released on the close");
			helper.assertTrue(near(ratio(b1[0], b, SpinConfig.GOLDEN_PERFECT_DAMAGE)), "Perfect: 24 straight through diamond, lost " + (b1[0] - b.getHealth()));
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void ridingHitsHarderAndClosesTwiceAsFast(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		Horse h = helper.spawnWithNoFreeWill(EntityType.HORSE, new Vec3(1.5, 2.0, 1.5));
		p.startRiding(h, true);
		helper.assertTrue(Spin.riding(p), "on a horse");
		helper.assertTrue(Spin.chargeTicksFor(p) == SpinConfig.GOLDEN_CHARGE_TICKS / 2, "the rectangle closes twice as fast");
		Zombie z = zombie(helper, 1.5, 4.5, 100);
		float before = z.getHealth();
		helper.assertTrue(Spin.hit(p, z, 10f, false), "a Spin hit lands");
		helper.assertTrue(near(ratio(before, z, 13f)), "+30% riding (13), lost " + (before - z.getHealth()));
		helper.succeed();
	}

	// ---------------------------------------------------------------- v0.17.7 revamp: Ball Breaker and the Perfect streak

	/**
	 * v0.18.3 rework: the ULTIMATE only starts with a FULL bar; let go and the golden ball is thrown (paid at once, 3 min cooldown). It hits,
	 * the tiny Ball Breaker comes out, and BREAKER_STRIKE_DELAY ticks later the target takes a flat 150 through armour. No aging any more.
	 */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120, batch = "spin_breaker_hit") // SpinMoves.lastBreakerHit is shared: never beside another Ball Breaker test
	public void ballBreakerHitDeals150(GameTestHelper helper) {
		helper.assertTrue(SpinConfig.BREAKER_DAMAGE == 150f && SpinConfig.BREAKER_COST == SpinConfig.SPIN_MAX
				&& SpinConfig.BREAKER_COOLDOWN == 3 * 60 * 20, "150 damage, the whole bar, 3 min");
		ServerPlayer p = spin(helper);
		Zombie z = zombie(helper, 5.5, 1.5, 1000);
		z.setNoAi(true);
		z.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_CHESTPLATE));
		look(p, z);
		// v0.18.3 (user): on foot it refuses outright, a full bar or not, and nothing is spent
		Spin.setSpin(p, SpinConfig.SPIN_MAX);
		helper.assertTrue(!SpinMoves.startCharge(p, SpinAbilityManager.BALL_BREAKER) && SpinMoves.lastRefusal.equals("not riding"),
				"on foot: Shift+Z refuses (" + SpinMoves.lastRefusal + ")");
		helper.assertTrue(Spin.charging(p) == SpinState.CHARGE_NONE && Spin.spin(p) >= SpinConfig.SPIN_MAX - 0.01f
				&& SpinAbilityManager.cooldownRemaining(p, SpinAbilityManager.BALL_BREAKER) <= 0, "on foot: no bar spent, no cooldown");
		mount(helper, p);
		look(p, z);
		Spin.setSpin(p, SpinConfig.SPIN_MAX - 1f);
		helper.assertTrue(!SpinMoves.startCharge(p, SpinAbilityManager.BALL_BREAKER) && SpinMoves.lastRefusal.equals("bar not full"),
				"99 Spin: Shift+Z won't even start");
		helper.assertTrue(Spin.charging(p) == SpinState.CHARGE_NONE && Math.abs(Spin.spin(p) - 99f) < 0.01f, "and nothing is paid");
		Spin.setSpin(p, SpinConfig.SPIN_MAX);
		helper.assertTrue(SpinMoves.startCharge(p, SpinAbilityManager.BALL_BREAKER), "a full bar: the wind-up starts");
		float before = z.getHealth();
		helper.assertTrue(SpinMoves.releaseCharge(p, SpinAbilityManager.BALL_BREAKER), "let go: the ball is thrown (" + SpinMoves.lastRefusal + ")");
		helper.assertTrue(Spin.spin(p) < 0.01f, "the whole bar spent on the throw");
		helper.assertTrue(SpinAbilityManager.cooldownRemaining(p, SpinAbilityManager.BALL_BREAKER) > SpinConfig.BREAKER_COOLDOWN - 5, "3 min cooldown");
		helper.assertTrue(Spin.perfectStreak(p) == 0, "no Perfect streak from Ball Breaker");
		helper.assertTrue(!helper.getLevel().getEntitiesOfClass(SteelBallEntity.class, p.getBoundingBox().inflate(40),
				b -> b.mode() == SteelBallEntity.MODE_BREAKER && b.golden()).isEmpty(), "a golden Ball Breaker ball is in the air");
		ticker(helper, p);
		long[] landedAt = { -1 };
		helper.onEachTick(() -> {
			if (landedAt[0] < 0 && SpinMoves.lastBreakerHit == z) {
				landedAt[0] = helper.getLevel().getGameTime();
				helper.assertTrue(SpinMoves.strikePending(p), "the tiny Ball Breaker is out");
				helper.assertTrue(z.getHealth() == before, "the ball itself deals nothing: the explosion does");
			}
		});
		helper.runAfterDelay(15 + SpinConfig.BREAKER_STRIKE_DELAY + 5, () -> {
			helper.assertTrue(landedAt[0] > 0, "the ball hit the zombie");
			helper.assertTrue(!SpinMoves.strikePending(p), "it exploded");
			helper.assertTrue(near(ratio(before, z, SpinConfig.BREAKER_DAMAGE)), "150 through armour, lost " + (before - z.getHealth()));
			helper.assertTrue(!SpinMarks.aged(z) && !z.hasEffect(MobEffects.WEAKNESS) && !z.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
					"no more Weakness / Slowness");
			helper.succeed();
		});
	}

	/** v0.18.3: Ball Breaker only works on horseback: put the player on a horse where he stands. */
	private static Horse mount(GameTestHelper helper, ServerPlayer p) {
		Horse h = EntityType.HORSE.create(helper.getLevel());
		h.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0f);
		h.setNoAi(true);
		helper.getLevel().addFreshEntity(h);
		p.startRiding(h, true);
		helper.assertTrue(Spin.riding(p), "riding the horse");
		return h;
	}

	/** v0.18.3: a miss still spends the whole bar and starts the cooldown; nothing is hurt and the ball comes home. No splash either. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 160, batch = "spin_breaker_miss") // SpinMoves.lastBreakerHit is shared: never beside another Ball Breaker test
	public void ballBreakerMissStillSpends(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		Zombie z = zombie(helper, 5.5, 5.5, 100); // off to the side, not aimed at
		z.setNoAi(true);
		z.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.FIRE_RESISTANCE, 400)); // daylight would burn it over the 5 s wait
		mount(helper, p); // v0.18.3: Ball Breaker only works on horseback
		p.setYRot(180f); // facing away from it, into the test area's wall
		p.setXRot(-10f);
		Spin.setSpin(p, SpinConfig.SPIN_MAX);
		helper.assertTrue(SpinMoves.startCharge(p, SpinAbilityManager.BALL_BREAKER), "a full bar: the wind-up starts");
		helper.assertTrue(SpinMoves.releaseCharge(p, SpinAbilityManager.BALL_BREAKER), "let go: thrown");
		helper.assertTrue(Spin.spin(p) < 0.01f && SpinAbilityManager.cooldownRemaining(p, SpinAbilityManager.BALL_BREAKER) > SpinConfig.BREAKER_COOLDOWN - 5,
				"paid and on cooldown at once");
		ticker(helper, p);
		helper.runAfterDelay(100, () -> {
			helper.assertTrue(SpinMoves.lastBreakerHit == null && !SpinMoves.strikePending(p), "it hit no one");
			helper.assertTrue(z.getHealth() == 100f, "nothing nearby was hurt, lost " + (100f - z.getHealth()));
			helper.assertTrue(Spin.spin(p) < SpinConfig.SPIN_MAX && SpinAbilityManager.cooldownRemaining(p, SpinAbilityManager.BALL_BREAKER) > 0,
					"still spent, still cooling down");
			helper.assertTrue(helper.getLevel().getEntitiesOfClass(SteelBallEntity.class, p.getBoundingBox().inflate(60)).isEmpty() && Spin.readyBall(p) >= 0,
					"the ball came home");
			helper.succeed();
		});
	}

	/** Each Perfect Spin in a row closes the next Golden Spin's rectangle sooner and refunds 10 Spin; a miss resets it. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 140)
	public void perfectStreakSpeedsTheRectangleAndRefunds(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		int t = SpinConfig.GOLDEN_CHARGE_TICKS, step = SpinConfig.STREAK_STEP_TICKS;
		helper.assertTrue(Spin.goldenChargeTicks(p) == t, "no streak: 30 ticks");
		Runnable ready = () -> {
			helper.getLevel().getEntitiesOfClass(SteelBallEntity.class, p.getBoundingBox().inflate(60)).forEach(SteelBallEntity::discard);
			Spin.clearCooldowns(p);
			Spin.setSpin(p, 100f);
			p.setXRot(-30f); // aim over the empty test area
		};
		helper.runAfterDelay(1, () -> {
			ready.run();
			helper.assertTrue(SpinMoves.startCharge(p, SpinAbilityManager.GOLDEN_SPIN) && Spin.chargeTarget(p) == t, "Z charges, 30 ticks");
		});
		helper.runAfterDelay(1 + t, () -> {
			helper.assertTrue(SpinMoves.releaseCharge(p, SpinAbilityManager.GOLDEN_SPIN), "a Perfect Golden Spin");
			helper.assertTrue(Spin.perfectStreak(p) == 1, "streak 1");
			helper.assertTrue(Math.abs(Spin.spin(p) - (100f - SpinConfig.GOLDEN_COST + SpinConfig.STREAK_REFUND)) < 0.01f,
					"50 paid, 10 refunded: " + Spin.spin(p));
			helper.assertTrue(Spin.goldenChargeTicks(p) == t - step, "the next rectangle closes 3 ticks sooner");
			ready.run();
			helper.assertTrue(SpinMoves.startCharge(p, SpinAbilityManager.GOLDEN_SPIN) && Spin.chargeTarget(p) == t - step, "charging with 27 ticks");
		});
		helper.runAfterDelay(1 + t + (t - step), () -> {
			helper.assertTrue(SpinMoves.releaseCharge(p, SpinAbilityManager.GOLDEN_SPIN) && Spin.perfectStreak(p) == 2, "Perfect again: streak 2");
			helper.assertTrue(Spin.goldenChargeTicks(p) == t - 2 * step, "24 ticks next");
			ready.run();
			helper.assertTrue(SpinMoves.startCharge(p, SpinAbilityManager.GOLDEN_SPIN), "charging");
			helper.assertTrue(SpinMoves.releaseCharge(p, SpinAbilityManager.GOLDEN_SPIN), "let go at once: a miss (a plain throw)");
			helper.assertTrue(Spin.perfectStreak(p) == 0 && Spin.goldenChargeTicks(p) == t, "the miss resets the streak");
			// the cap and the floor
			edit(p, s -> s.perfectStreak = 40);
			helper.assertTrue(Spin.goldenChargeTicks(p) == t - SpinConfig.STREAK_MAX * step, "counted up to 5 Perfects: 15 ticks");
			Horse h = helper.spawnWithNoFreeWill(EntityType.HORSE, new Vec3(1.5, 2.0, 1.5));
			p.startRiding(h, true);
			helper.assertTrue(Spin.goldenChargeTicks(p) == Math.max(SpinConfig.STREAK_MIN_CHARGE, (t - SpinConfig.STREAK_MAX * step) / 2),
					"halved on a horse, never under the floor: " + Spin.goldenChargeTicks(p));
			p.stopRiding();
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void ultimateNumbersSitInCityTier(GameTestHelper helper) {
		// v0.18.3 (user): Ball Breaker is a flat 150 now (lowered from 500), far past the City tier on purpose
		helper.assertTrue(SpinConfig.BREAKER_DAMAGE == 150f, "Ball Breaker explodes for 150, got " + SpinConfig.BREAKER_DAMAGE);
		helper.assertTrue(SpinConfig.GOLDEN_PERFECT_DAMAGE <= SpinConfig.MAX_HIT, "the other big hit stays inside the cap");
		helper.succeed();
	}

	/** v0.17.7 City tier: a Steel Ball hit sits in City's ability range, and no buff lifts a Spin hit past 30. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void cityTierBallHitAndCap(GameTestHelper helper) {
		helper.assertTrue(SpinConfig.BALL_DAMAGE >= 11f && SpinConfig.BALL_DAMAGE <= 15f, "Steel Ball inside City's 11-15, got " + SpinConfig.BALL_DAMAGE);
		ServerPlayer p = spin(helper);
		Zombie z = zombie(helper, 1.5, 4.5, 100);
		float before = z.getHealth();
		helper.assertTrue(Spin.hit(p, z, SpinConfig.BALL_DAMAGE, false), "a ball-sized Spin hit lands");
		float lost = before - z.getHealth();
		helper.assertTrue(lost >= 11f * 0.85f && lost <= 15f * 1.15f, "lands inside City's ability range, lost " + lost);
		Horse h = helper.spawnWithNoFreeWill(EntityType.HORSE, new Vec3(1.5, 2.0, 1.5));
		p.startRiding(h, true);
		z.invulnerableTime = 0;
		float b2 = z.getHealth();
		helper.assertTrue(Spin.hit(p, z, SpinConfig.MAX_HIT, true), "a riding cap-sized hit lands");
		helper.assertTrue(b2 - z.getHealth() <= SpinConfig.MAX_HIT + 0.01f, "riding x1.3 is capped at 30, lost " + (b2 - z.getHealth()));
		helper.succeed();
	}

	// ---------------------------------------------------------------- v0.17.7 revamp: the other moves

	/** G Spin Touch: hit and slowed; a mob drops what it holds, a player never does. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void spinTouchSlowsAndDisarmsMobsButNeverPlayers(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		Zombie z = zombie(helper, 1.5, 3.5, 100);
		z.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
		look(p, z);
		float z0 = z.getHealth();
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.SPIN_TOUCH), "G touches");
		helper.assertTrue(near(ratio(z0, z, SpinConfig.TOUCH_DAMAGE)), "11 damage, lost " + (z0 - z.getHealth()));
		helper.assertTrue(z.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && z.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() == SpinConfig.TOUCH_SLOW_AMP
				&& z.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getDuration() <= SpinConfig.TOUCH_SLOW_TICKS, "Slowness III for 3 s");
		helper.assertTrue(z.getMainHandItem().isEmpty(), "the mob dropped its sword");
		helper.assertTrue(!helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, z.getBoundingBox().inflate(3),
				e -> e.getItem().is(Items.IRON_SWORD)).isEmpty(), "the sword lies on the ground");
		helper.assertTrue(Math.abs(Spin.spin(p) - (100f - SpinConfig.TOUCH_COST)) < 0.01f, "20 Spin");
		// a player: slowed only, keeps his sword
		z.discard();
		ServerPlayer victim = mock(helper, 1.5, 3.5);
		victim.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
		Spin.clearCooldowns(p);
		Spin.setSpin(p, 100f);
		look(p, victim);
		boolean touched = SpinMoves.use(p, SpinAbilityManager.SPIN_TOUCH);
		helper.assertTrue(victim.getMainHandItem().is(Items.DIAMOND_SWORD), "a player is never made to drop his item");
		if (touched) { // (only where PvP lets the touch land)
			helper.assertTrue(victim.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "the player is slowed");
		}
		helper.succeed();
	}

	/** Shift+G Spin Quake: only the cone ahead -- hit, thrown up and spun; behind and beside are spared. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void spinQuakeConeThrowsUpAndSpins(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 3.5, 2.0);
		helper.assertTrue(Spin.grant(p), "the grant works");
		p.setYRot(0f); // facing +z
		p.setXRot(0f);
		Zombie front = zombie(helper, 3.5, 5.5, 100);
		Zombie side = zombie(helper, 6.5, 2.0, 100);
		Zombie behind = zombie(helper, 3.5, 0.5, 100);
		float f0 = front.getHealth();
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.SPIN_QUAKE), "Shift+G quakes");
		helper.assertTrue(near(ratio(f0, front, SpinConfig.QUAKE_DAMAGE)), "14 to the one ahead, lost " + (f0 - front.getHealth()));
		helper.assertTrue(SpinMarks.spun(front) && front.getDeltaMovement().y > SpinConfig.QUAKE_LAUNCH * 0.8, "thrown up and spun, vy " + front.getDeltaMovement().y);
		helper.assertTrue(side.getHealth() == side.getMaxHealth() && behind.getHealth() == behind.getMaxHealth(), "beside and behind: untouched");
		helper.assertTrue(SpinMoves.lastQuakeHits == 1, "one in the cone, got " + SpinMoves.lastQuakeHits);
		helper.assertTrue(Math.abs(Spin.spin(p) - (100f - SpinConfig.QUAKE_COST)) < 0.01f && Spin.ballsReady(p) == 1, "25 Spin; the ball is busy a moment");
		Vec3 o = Vec3.ZERO, fwd = new Vec3(0, 0, 1);
		helper.assertTrue(SpinMoves.inCone(o, fwd, new Vec3(0, 0, 7.9)) && SpinMoves.inCone(o, fwd, new Vec3(2.5, 0, 5)), "inside the cone");
		helper.assertTrue(!SpinMoves.inCone(o, fwd, new Vec3(0, 0, 8.5)) && !SpinMoves.inCone(o, fwd, new Vec3(5, 0, 4)) && !SpinMoves.inCone(o, fwd, new Vec3(0, 0, -3)),
				"too far, too wide, behind");
		helper.succeed();
	}

	/** X Spin Step: a fast, low skating dash along the flat look, no fall damage, over in a few ticks. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 40)
	public void spinStepSkatesLowAndFast(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		p.setYRot(0f);
		p.setXRot(-50f); // looking up: the step still stays on the ground
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.SPIN_STEP), "X steps");
		Vec3 v = p.getDeltaMovement();
		helper.assertTrue(Math.abs(Math.hypot(v.x, v.z) - SpinConfig.STEP_SPEED) < 1.0e-3 && v.z > 0 && v.y <= 1.0e-6, "fast, forward and low: " + v);
		helper.assertTrue(SpinMoves.stepping(p) && Math.abs(Spin.spin(p) - (100f - SpinConfig.STEP_COST)) < 0.01f, "skating; 10 Spin");
		helper.assertTrue(!SpinDamage.allowDamage(p, p.damageSources().fall(), 10f), "no fall damage off a ledge");
		ticker(helper, p);
		helper.runAfterDelay(SpinConfig.STEP_TICKS + 2, () -> {
			helper.assertTrue(!SpinMoves.stepping(p), "the step is over after 8 ticks");
			helper.succeed();
		});
	}

	/** V Spin Scan: mobs glow, players don't count. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void spinScanFindsMobsNotPlayers(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		Zombie z = zombie(helper, 5.5, 5.5, 20);
		ServerPlayer other = mock(helper, 4.5, 1.5);
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.SPIN_SCAN), "V scans");
		// (other tests' mobs may be in the 40 blocks too: check by id)
		boolean zombieFound = java.util.Arrays.stream(SpinMoves.lastScanIds).anyMatch(id -> id == z.getId());
		boolean playerFound = java.util.Arrays.stream(SpinMoves.lastScanIds).anyMatch(id -> id == other.getId());
		helper.assertTrue(zombieFound && !playerFound, "the zombie glows, the other player doesn't");
		helper.assertTrue(Math.abs(Spin.spin(p) - (100f - SpinConfig.SCAN_COST)) < 0.01f && Spin.ballsReady(p) == 1, "15 Spin; the ball spins on the ground");
		helper.succeed();
	}

	/** Hold C Spin Shield: arrows from the front are knocked back (his now), from behind they aren't; it drains while held. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void spinShieldDeflectsArrowsFromTheFront(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 3.5, 3.5);
		helper.assertTrue(Spin.grant(p), "the grant works");
		p.setYRot(-90f); // facing +x (a living entity looks along its head rotation)
		p.setYHeadRot(-90f);
		p.setXRot(0f);
		helper.assertTrue(SpinMoves.startShield(p), "C held");
		helper.assertTrue(SpinMoves.shieldUp(p) && Spin.shielding(p) && Spin.ballsReady(p) == 1, "the main-hand ball spins in front");
		helper.assertTrue(Math.abs(Spin.spin(p) - (100f - SpinConfig.SHIELD_COST)) < 0.01f, "10 Spin to raise");
		double chest = p.getEyeY() - 0.4;
		Arrow front = new Arrow(EntityType.ARROW, helper.getLevel());
		front.moveTo(p.getX() + 2.0, chest, p.getZ());
		front.setDeltaMovement(-1.5, 0, 0);
		helper.getLevel().addFreshEntity(front);
		Arrow back = new Arrow(EntityType.ARROW, helper.getLevel());
		back.moveTo(p.getX() - 2.0, chest, p.getZ());
		back.setDeltaMovement(1.5, 0, 0);
		helper.getLevel().addFreshEntity(back);
		int before = SpinMoves.deflected;
		float s0 = Spin.spin(p);
		Spin.tick(p);
		helper.assertTrue(front.getDeltaMovement().x > 0 && front.getOwner() == p, "the arrow from the front is knocked back the way he faces, and it's his");
		helper.assertTrue(back.getDeltaMovement().x > 0 && back.getOwner() != p, "the one from behind flies on");
		helper.assertTrue(SpinMoves.deflected == before + 1, "one deflection");
		helper.assertTrue(Spin.spin(p) < s0, "it drains while held: " + s0 + " -> " + Spin.spin(p));
		SpinMoves.stopShield(p);
		helper.assertTrue(!SpinMoves.shieldUp(p) && !Spin.shielding(p), "let go: down");
		helper.assertTrue(SpinAbilityManager.cooldownRemaining(p, SpinAbilityManager.SPIN_SHIELD) > 0, "a short cooldown");
		// (Spin.tick runs once a game tick: the rest happens on the next ticks)
		helper.runAfterDelay(1, () -> {
			Spin.tick(p);
			helper.assertTrue(SpinBalls.inHand(p, InteractionHand.MAIN_HAND) == 0, "the ball dropped back into his hand");
			// it drops by itself when the bar runs dry
			Spin.clearCooldowns(p);
			Spin.setSpin(p, 100f);
			helper.assertTrue(SpinMoves.startShield(p), "up again");
			Spin.setSpin(p, 0f);
		});
		helper.runAfterDelay(2, () -> {
			Spin.tick(p);
			helper.assertTrue(!SpinMoves.shieldUp(p), "a dry bar drops it");
			helper.succeed();
		});
	}

	/** Shift+R Wrecking Ball on a mob: the ball, the studs on its left side, and the left side gone (it veers, can't target leftward). */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
	public void wreckingBallDisorientsAMob(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		Zombie z = zombie(helper, 5.5, 1.5, 200);
		z.setNoAi(true);
		look(p, z);
		float before = z.getHealth();
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.WRECKING_BALL), "Shift+R throws the Wrecking Ball");
		helper.assertTrue(Math.abs(Spin.spin(p) - (100f - SpinConfig.WRECK_COST)) < 0.01f
				&& SpinAbilityManager.cooldownRemaining(p, SpinAbilityManager.WRECKING_BALL) > 0, "30 Spin, cooldown");
		ticker(helper, p);
		int volley = SpinConfig.WRECK_ORBIT_TICKS + SpinConfig.WRECK_STUDS * SpinConfig.WRECK_PELT_GAP;
		helper.runAfterDelay(12, () -> helper.assertTrue(SpinMoves.wreckPending(p), "the ball landed: the studs orbit"));
		float expected = SpinConfig.WRECK_BALL_DAMAGE + SpinConfig.WRECK_STUDS * SpinConfig.WRECK_STUD_DAMAGE;
		float[] yaw = new float[1];
		helper.runAfterDelay(12 + volley + 6, () -> {
			helper.assertTrue(!SpinMoves.wreckPending(p) && SpinMoves.lastWreckStuds == SpinConfig.WRECK_STUDS, "all 6 studs landed: " + SpinMoves.lastWreckStuds);
			helper.assertTrue(near(ratio(before, z, expected)), "12 + 6 x 3, lost " + (before - z.getHealth()));
			helper.assertTrue(SpinMarks.wrecked(z), "its left side is gone");
			// it can't see leftward: a target on its left is refused, one on its right is taken
			z.setYRot(0f);
			z.setYHeadRot(0f);
			ServerPlayer onLeft = mock(helper, 5.5 + 2.0, 1.5); // yaw 0 faces +z: its left is +x
			ServerPlayer onRight = mock(helper, 5.5 - 2.0, 1.5);
			onLeft.setPos(z.getX() + 2.0, z.getY(), z.getZ());
			onRight.setPos(z.getX() - 2.0, z.getY(), z.getZ());
			helper.assertTrue(SpinMarks.onLeft(z, onLeft) && !SpinMarks.onLeft(z, onRight), "left and right worked out from its heading");
			z.setTarget(onLeft);
			helper.assertTrue(z.getTarget() == null, "a target on its left is out of sight");
			z.setTarget(onRight);
			helper.assertTrue(z.getTarget() == onRight, "one on its right it still sees");
			z.setTarget(null);
			yaw[0] = z.getYRot();
		});
		helper.runAfterDelay(12 + volley + 8, () -> {
			float turned = net.minecraft.util.Mth.wrapDegrees(z.getYRot() - yaw[0]);
			helper.assertTrue(turned > SpinConfig.WRECK_VEER_DEG * 0.9f, "it veers right, turned " + turned);
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void faceSpinStillNeedsItsBall(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		helper.assertTrue(SpinAbilityManager.ballsNeeded(SpinAbilityManager.FACE_SPIN) == 1 && SpinAbilityManager.ballsNeeded(SpinAbilityManager.SPIN_HEAL) == 1,
				"the old ball rule stays on Face Spin and Spin Heal");
		helper.assertTrue(SpinAbilityManager.ballsNeeded(SpinAbilityManager.SPIN_STEP) == 0 && SpinAbilityManager.ballsNeeded(SpinAbilityManager.VALKYRIE) == 0,
				"Spin Step and Valkyrie need none");
		helper.assertTrue(SpinAbilityManager.isHeld(SpinAbilityManager.SPIN_SHIELD) && !SpinAbilityManager.isHold(SpinAbilityManager.SPIN_SHIELD),
				"the shield is held but has no rectangle");
		p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		helper.assertTrue(!SpinMoves.use(p, SpinAbilityManager.FACE_SPIN), "no ball: no Face Spin");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
	public void offHandBallIsThrownWhenTheMainHandHasNone(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		ItemStack b0 = p.getMainHandItem();
		p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		p.getInventory().setItem(9, b0); // in the backpack: not lost, so R doesn't recall
		Zombie z = zombie(helper, 5.5, 1.5, 100);
		look(p, z);
		float before = z.getHealth();
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.STEEL_BALL), "R with only an off-hand ball throws it");
		helper.assertTrue(p.getOffhandItem().isEmpty() && (Spin.state(p).thrown & 2) != 0, "ball 1 left the off hand");
		helper.assertTrue(Math.abs(Spin.spin(p) - (100f - SpinConfig.BALL_COST)) < 0.01f, "15 Spin, like any R");
		helper.runAfterDelay(15, () -> helper.assertTrue(near(ratio(before, z, SpinConfig.BALL_DAMAGE)), "12 damage, lost " + (before - z.getHealth())));
		helper.runAfterDelay(80, () -> {
			helper.assertTrue(Spin.state(p).thrown == 0 && SpinBalls.inHand(p, InteractionHand.OFF_HAND) == 1, "it came back into the off hand");
			helper.assertTrue(p.getMainHandItem().isEmpty(), "the main hand stays empty");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 260)
	public void valkyrieReCallRunsTheSameHorseNoSecond(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.VALKYRIE), "the first call brings Valkyrie");
		AbstractHorse h = SpinValkyrie.find(p);
		helper.assertTrue(h != null && SpinValkyrie.countLoaded(p) == 1, "one Valkyrie");
		ticker(helper, p);
		AbstractHorse[] seen = new AbstractHorse[1];
		helper.runAfterDelay(SpinConfig.VALKYRIE_GALLOP_TICKS + 5, () -> {
			helper.assertTrue(p.getVehicle() == h, "he's in the saddle");
			p.stopRiding();
			h.teleportTo(p.getX() + 4, p.getY(), p.getZ() + 4);
			Spin.clearCooldowns(p);
			// a Shift+X tap while she is out: press (the hold starts), release (the call)
			p.setShiftKeyDown(true);
			SpinAbilityManager.handle(p, AbilitySlot.SLOT_3, true);
			helper.assertTrue(SpinAbilityManager.valkyrieHoldTicks(p) >= 0 && !SpinValkyrie.galloping(p), "the press only starts the hold");
			p.setShiftKeyDown(false);
			SpinAbilityManager.handle(p, AbilitySlot.SLOT_3, false);
			seen[0] = SpinValkyrie.find(p);
			helper.assertTrue(seen[0] == h, "the tap called the same horse");
			helper.assertTrue(SpinValkyrie.countLoaded(p) == 1, "no second Valkyrie, got " + SpinValkyrie.countLoaded(p));
			helper.assertTrue(SpinValkyrie.galloping(p), "she runs to him");
		});
		helper.runAfterDelay(2 * SpinConfig.VALKYRIE_GALLOP_TICKS + 15, () -> {
			helper.assertTrue(p.getVehicle() == h, "she reached him and he mounted");
			helper.assertTrue(SpinValkyrie.countLoaded(p) == 1 && SpinValkyrie.find(p) == h, "still only the one Valkyrie");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
	public void holdShiftXSendsValkyrieAwayAndCallWaitsTenSeconds(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.VALKYRIE), "Valkyrie comes");
		AbstractHorse h = SpinValkyrie.find(p);
		helper.assertTrue(h != null, "she's out");
		Spin.clearCooldowns(p);
		ticker(helper, p);
		p.setShiftKeyDown(true);
		SpinAbilityManager.handle(p, AbilitySlot.SLOT_3, true); // held down from here on
		helper.runAfterDelay(SpinConfig.VALKYRIE_DISMISS_HOLD / 2, () -> {
			helper.assertTrue(SpinValkyrie.find(p) == h && SpinAbilityManager.valkyrieHoldTicks(p) > 0, "half a second in: still holding, she's still his");
		});
		helper.runAfterDelay(SpinConfig.VALKYRIE_DISMISS_HOLD + 3, () -> {
			helper.assertTrue(SpinValkyrie.find(p) == null, "held 1 s: she's no longer his Valkyrie");
			helper.assertTrue(p.getVehicle() == null, "he's not on her");
			int cd = SpinAbilityManager.cooldownRemaining(p, SpinAbilityManager.VALKYRIE);
			helper.assertTrue(cd > SpinConfig.VALKYRIE_DISMISS_COOLDOWN - 10 && cd <= SpinConfig.VALKYRIE_DISMISS_COOLDOWN,
					"Call Valkyrie waits 10 s, got " + cd);
			helper.assertTrue(SpinAbilityManager.maxCooldown(p, SpinAbilityManager.VALKYRIE) == SpinConfig.VALKYRIE_DISMISS_COOLDOWN, "the HUD shows a 10 s cooldown");
			p.setShiftKeyDown(false);
			SpinAbilityManager.handle(p, AbilitySlot.SLOT_3, false);
			helper.assertTrue(SpinValkyrie.find(p) == null && !SpinValkyrie.galloping(p), "letting go after the dismissal calls nobody");
			helper.assertTrue(!SpinMoves.use(p, SpinAbilityManager.VALKYRIE), "a tap during the cooldown does nothing");
			helper.assertTrue(SpinValkyrie.countLoaded(p) == 0, "and no new horse came");
		});
		helper.runAfterDelay(SpinConfig.VALKYRIE_DISMISS_HOLD + SpinConfig.VALKYRIE_LEAVE_TICKS + 10, () -> {
			helper.assertTrue(h.isRemoved() && !SpinValkyrie.leaving(p), "she ran off and is gone");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 160)
	public void valkyrieComesAndHasADeathCooldown(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.VALKYRIE), "Shift+X whistles");
		AbstractHorse h = SpinValkyrie.find(p);
		helper.assertTrue(h != null, "Valkyrie is in the world (state " + Spin.state(p).valkyrie + ")");
		helper.assertTrue(h.isTamed() && p.getUUID().equals(h.getOwnerUUID()) && SpinValkyrie.isValkyrie(h), "Valkyrie, tamed to him: tamed "
				+ h.isTamed() + " owner " + h.getOwnerUUID() + " tags " + h.getTags());
		helper.assertTrue(h.isSaddled() && h.getBodyArmorItem().is(Items.DIAMOND_HORSE_ARMOR), "saddled and armoured");
		helper.assertTrue(armourLocked(helper, p, h), "her armour can't be taken off");
		h.setDropChance(net.minecraft.world.entity.EquipmentSlot.BODY, 2f); // (it would drop for sure)
		helper.assertTrue(Math.abs(h.getAttributeValue(Attributes.MOVEMENT_SPEED) - SpinConfig.VALKYRIE_SPEED) < 1.0e-4, "very fast");
		helper.assertTrue(SpinValkyrie.galloping(p), "she gallops in");
		ticker(helper, p);
		helper.runAfterDelay(SpinConfig.VALKYRIE_GALLOP_TICKS + 5, () -> {
			helper.assertTrue(p.getVehicle() == h, "he's in the saddle");
			p.stopRiding();
			h.kill();
		});
		helper.runAfterDelay(SpinConfig.VALKYRIE_GALLOP_TICKS + 8, () -> {
			helper.assertTrue(Spin.valkyrieCooldown(p) > SpinConfig.VALKYRIE_DEAD_COOLDOWN - 20, "her death starts the 60 s cooldown");
			helper.assertTrue(!SpinMoves.use(p, SpinAbilityManager.VALKYRIE), "no whistling her back yet");
			helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, h.getBoundingBox().inflate(6),
					i -> i.getItem().is(Items.DIAMOND_HORSE_ARMOR)).isEmpty(), "her armour never drops");
			helper.succeed();
		});
	}

	/** The armour slot of the horse's own screen, for a Survival player (the server mock counts as Creative). */
	private static boolean armourLocked(GameTestHelper helper, ServerPlayer p, AbstractHorse h) {
		var menu = new net.minecraft.world.inventory.HorseInventoryMenu(1, p.getInventory(), new net.minecraft.world.SimpleContainer(1), h, 0);
		return !menu.getSlot(1).mayPickup(helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL));
	}

	/** v0.18.2: a Valkyrie from before the lock gets it on the next call; anything that is clearly the player's own stays free. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 40)
	public void oldValkyriesArmourIsLockedOnTheNextCall(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.VALKYRIE), "Shift+X whistles");
		AbstractHorse h = SpinValkyrie.find(p);
		ItemStack named = new ItemStack(Items.DIAMOND_HORSE_ARMOR);
		named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Mine"));
		for (ItemStack own : new ItemStack[] { new ItemStack(Items.GOLDEN_HORSE_ARMOR), named, ItemStack.EMPTY }) {
			h.setBodyArmorItem(own.copy());
			Spin.clearCooldowns(p);
			helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.VALKYRIE) && SpinValkyrie.find(p) == h, "the same horse");
			helper.assertTrue(ItemStack.matches(own, h.getBodyArmorItem()), "left as it was: " + own);
		}
		h.setBodyArmorItem(new ItemStack(Items.DIAMOND_HORSE_ARMOR));
		helper.assertTrue(!armourLocked(helper, p, h), "plain armour comes off");
		Spin.clearCooldowns(p);
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.VALKYRIE) && h.getBodyArmorItem().is(Items.DIAMOND_HORSE_ARMOR) && armourLocked(helper, p, h),
				"after the next call it doesn't");
		h.discard();
		helper.succeed();
	}

	/** v0.17.7 Spin Heal (Shift+V): on himself, or on the player he looks at (an ally here). */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
	public void spinHealHealsSelfAndAlly(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		ServerPlayer mate = mock(helper, 1.5, 4.5);
		var squads = com.projecthero.mod.squad.SquadManager.get(helper.getLevel().getServer());
		var squad = squads.create("SpinHeal" + helper.getLevel().getGameTime(), p.getUUID());
		squads.addMember(squad, mate.getUUID());
		p.setHealth(6f); // 20 max: room for the full 12
		p.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.POISON, 200));
		p.setXRot(90f); // looking at the floor: nobody to heal but himself
		helper.assertTrue(SpinMoves.healTarget(p) == p, "looking at nobody: himself");
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.SPIN_HEAL), "Shift+V heals");
		helper.assertTrue(!p.hasEffect(MobEffects.POISON), "poison cleared");
		helper.assertTrue(Math.abs(Spin.spin(p) - (100f - SpinConfig.HEAL_COST)) < 0.01f
				&& SpinAbilityManager.cooldownRemaining(p, SpinAbilityManager.SPIN_HEAL) > 0, "25 Spin, 15 s cooldown");
		mate.setHealth(6f);
		look(p, mate);
		helper.assertTrue(SpinMoves.healTarget(p) == mate, "looking at the ally: the heal goes to them");
		Spin.clearCooldowns(p);
		Spin.setSpin(p, 100f);
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.SPIN_HEAL), "Shift+V on the ally");
		helper.assertTrue(SpinMarks.mark(mate).healing(helper.getLevel().getGameTime()), "the ally is healing");
		helper.runAfterDelay(SpinConfig.HEAL_TICKS + 5, () -> {
			helper.assertTrue(p.getHealth() - (6f + SpinConfig.HEAL_TOTAL) > -0.6f && p.getHealth() - (6f + SpinConfig.HEAL_TOTAL) < 2.6f, "6 hearts over 3 s, health " + p.getHealth());
			helper.assertTrue(mate.getHealth() - (6f + SpinConfig.HEAL_TOTAL) > -0.6f && mate.getHealth() - (6f + SpinConfig.HEAL_TOTAL) < 2.6f,
					"the ally too, health " + mate.getHealth());
			squads.disband(squad);
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void squadmatesAndTheirPetsAreNeverHurt(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		p.setYRot(0f); // facing +z: the Spin Quake's cone runs up the test area
		p.setXRot(0f);
		ServerPlayer mate = mock(helper, 2.0, 4.5);
		var squads = com.projecthero.mod.squad.SquadManager.get(helper.getLevel().getServer());
		var squad = squads.create("SpinSafe" + helper.getLevel().getGameTime(), p.getUUID());
		squads.addMember(squad, mate.getUUID());
		try {
			Wolf wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, new Vec3(1.5, 2.0, 3.5));
			wolf.tame(mate);
			Zombie z = zombie(helper, 1.5, 5.5, 100);
			float m0 = mate.getHealth(), w0 = wolf.getHealth(), z0 = z.getHealth();
			helper.assertTrue(!Spin.hit(p, mate, 20f, true) && !Spin.hit(p, wolf, 20f, false), "a Spin hit never lands on a squadmate or their pet");
			helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.SPIN_QUAKE), "Shift+G quakes with them all in the cone");
			helper.assertTrue(mate.getHealth() == m0 && wolf.getHealth() == w0, "the squadmate and the wolf are untouched");
			helper.assertTrue(near(ratio(z0, z, SpinConfig.QUAKE_DAMAGE)), "the zombie isn't");
		} finally {
			squads.disband(squad);
		}
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void faceSpinHidesHimFromMobsThatHaventSeenHimAttack(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		Zombie z = zombie(helper, 5.5, 1.5, 100);
		z.setTarget(p);
		helper.assertTrue(z.getTarget() == p, "hunting him");
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.FACE_SPIN), "Shift+V");
		helper.assertTrue(Spin.disguised(p) && Math.abs(Spin.spin(p) - 80f) < 0.01f, "disguised, 20 Spin");
		helper.assertTrue(z.getTarget() == null, "the zombie lost him");
		z.setTarget(p);
		helper.assertTrue(z.getTarget() == null, "and can't take him as a target");
		z.invulnerableTime = 0;
		z.hurt(p.damageSources().playerAttack(p), 2f);
		helper.assertTrue(SpinDisguise.isWitness(p, z), "struck: it saw him attack");
		z.setTarget(p);
		helper.assertTrue(z.getTarget() == p, "a witness may come for him");
		helper.succeed();
	}

	/** v0.17.7 revamp: the approved layout, key by key; the holds route their release to the same move. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void keysRouteToTheSpinAndHAndNDoNothing(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		String[][] layout = { { "R", SpinAbilityManager.STEEL_BALL, SpinAbilityManager.WRECKING_BALL },
				{ "G", SpinAbilityManager.SPIN_TOUCH, SpinAbilityManager.SPIN_QUAKE }, { "X", SpinAbilityManager.SPIN_STEP, SpinAbilityManager.VALKYRIE },
				{ "Z", SpinAbilityManager.GOLDEN_SPIN, SpinAbilityManager.BALL_BREAKER }, { "V", SpinAbilityManager.SPIN_SCAN, SpinAbilityManager.SPIN_HEAL },
				{ "C", SpinAbilityManager.SPIN_SHIELD, SpinAbilityManager.FACE_SPIN } };
		AbilitySlot[] slots = { AbilitySlot.SLOT_1, AbilitySlot.SLOT_2, AbilitySlot.SLOT_3, AbilitySlot.SLOT_4, AbilitySlot.SLOT_5, AbilitySlot.SLOT_6 };
		for (int i = 0; i < slots.length; i++) {
			helper.assertTrue(SpinAbilityManager.moveFor(slots[i], false).equals(layout[i][1]) && SpinAbilityManager.moveFor(slots[i], true).equals(layout[i][2]),
					layout[i][0] + " = " + layout[i][1] + ", Shift+" + layout[i][0] + " = " + layout[i][2]);
		}
		helper.assertTrue(SpinAbilityManager.moveFor(AbilitySlot.SLOT_7, false) == null && SpinAbilityManager.moveFor(AbilitySlot.SLOT_8, true) == null,
				"no H or N ability");
		SpinAbilityManager.handle(p, AbilitySlot.SLOT_4, true);
		helper.assertTrue(Spin.charging(p) == SpinState.CHARGE_GOLDEN, "Z held charges the Golden Spin");
		SpinAbilityManager.handle(p, AbilitySlot.SLOT_4, false);
		helper.assertTrue(Spin.charging(p) == SpinState.CHARGE_NONE, "letting go fires");
		Spin.clearCooldowns(p);
		helper.getLevel().getEntitiesOfClass(SteelBallEntity.class, p.getBoundingBox().inflate(60)).forEach(SteelBallEntity::discard);
		Spin.setSpin(p, 100f);
		mount(helper, p); // v0.18.3: Ball Breaker only works on horseback
		p.setShiftKeyDown(true);
		SpinAbilityManager.handle(p, AbilitySlot.SLOT_4, true);
		helper.assertTrue(Spin.charging(p) == SpinState.CHARGE_BREAKER, "Shift+Z held (full bar) charges Ball Breaker");
		p.setShiftKeyDown(false);
		SpinAbilityManager.handle(p, AbilitySlot.SLOT_4, false);
		helper.assertTrue(Spin.charging(p) == SpinState.CHARGE_NONE, "letting go ends it (even after letting go of Shift)");
		p.stopRiding();
		Spin.clearCooldowns(p); // the release threw the ball: bring it home for C
		helper.getLevel().getEntitiesOfClass(SteelBallEntity.class, p.getBoundingBox().inflate(60)).forEach(SteelBallEntity::discard);
		Spin.setSpin(p, 100f);
		SpinAbilityManager.handle(p, AbilitySlot.SLOT_6, true);
		helper.assertTrue(SpinMoves.shieldUp(p) && SpinAbilityManager.heldId(p, AbilitySlot.SLOT_6).equals(SpinAbilityManager.SPIN_SHIELD), "C held: the Spin Shield");
		SpinAbilityManager.handle(p, AbilitySlot.SLOT_6, false);
		helper.assertTrue(!SpinMoves.shieldUp(p), "letting go of C drops it");
		helper.succeed();
	}

	// ---------------------------------------------------------------- v0.17.3 tester note: the ball's hit box

	/** A fast ball (3 blocks a tick, faster than a zombie is wide) thrown at a zombie 4.5 blocks off hits it: no tunnelling. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80, batch = "spin_fast_ball")
	public void aFastBallThrownAtAMobHitsIt(GameTestHelper helper) {
		// v0.17.7: its own batch (it flaked only next to other tests), both inside the 8x8 area clear of the barrier walls, and it
		// waits for the hit to happen instead of reading a total at a fixed tick
		ServerPlayer p = mock(helper, 3.5, 2.0);
		helper.assertTrue(Spin.grant(p), "the grant works");
		Zombie z = zombie(helper, 3.5, 5.5, 100);
		z.setNoAi(true);
		look(p, z);
		float before = z.getHealth();
		float self = p.getHealth();
		boolean[] hit = new boolean[1];
		helper.onEachTick(() -> {
			if (z.getHealth() < before || z.getLastHurtByMob() == p) {
				hit[0] = true;
			}
		});
		helper.runAfterDelay(2, () -> {
			look(p, z);
			Vec3 from = Spin.handPos(p);
			Vec3 at = z.getBoundingBox().getCenter();
			helper.assertTrue(SteelBallEntity.launch(p, 0, SteelBallEntity.MODE_HIT, at.subtract(from).normalize().scale(3.0), at, false,
					SpinConfig.BALL_RANGE, false) != null, "the fast ball is out");
		});
		helper.runAfterDelay(4, () -> helper.succeedWhen(() -> {
			helper.assertTrue(hit[0], "the fast ball hit the zombie (health " + z.getHealth() + " of " + before + ")");
			helper.assertTrue(p.getHealth() >= self, "it never hit the thrower");
		}));
	}

	/**
	 * The swept test itself, at every speed from a slow toss to 5 blocks a tick and offsets up to 0.65 blocks wide of the
	 * zombie's middle (its half-width is 0.3, the margin 0.45): every path hits; a path 1.2 wide misses; the thrower is never hit.
	 */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void ballSweepHitsGrazingAndFastPathsButNeverTheThrower(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		Zombie z = zombie(helper, 4.5, 4.5, 100);
		Vec3 c = z.getBoundingBox().getCenter();
		SteelBallEntity ball = new SteelBallEntity(com.projecthero.mod.spin.entity.SpinEntities.STEEL_BALL, helper.getLevel());
		ball.setOwner(p);
		int hits = 0;
		int tries = 0;
		for (double speed : new double[] { 0.6, 1.2, 2.5, 5.0 }) {
			for (double off : new double[] { 0.0, 0.3, 0.5, 0.65 }) {
				tries++;
				// start 2 blocks short of the zombie along x, the path shifted sideways along z; the steps must cross it
				Vec3 pos = c.add(-2.0, -0.15, off);
				Vec3 v = new Vec3(speed, 0, 0);
				boolean hit = false;
				for (int t = 0; t < 12 && !hit; t++) {
					hit = ball.sweep(pos, v) instanceof net.minecraft.world.phys.EntityHitResult e && e.getEntity() == z;
					pos = pos.add(v);
				}
				hits += hit ? 1 : 0;
			}
		}
		helper.assertTrue(hits == tries, "every grazing / fast path hits: " + hits + " of " + tries);
		helper.assertTrue(!(ball.sweep(c.add(-2.0, -0.15, 1.2), new Vec3(4.0, 0, 0)) instanceof net.minecraft.world.phys.EntityHitResult),
				"a path 1.2 blocks wide misses");
		Vec3 pc = p.getBoundingBox().getCenter();
		helper.assertTrue(!(ball.sweep(pc.add(-1.0, -0.15, 0), new Vec3(2.0, 0, 0)) instanceof net.minecraft.world.phys.EntityHitResult e2
				&& e2.getEntity() == p), "the thrower is never hit");
		helper.succeed();
	}
	// ---------------------------------------------------------------- v0.18.5

	/**
	 * v0.18.5 (user, like Tusk): on any horse a Shift used for a Shift+key move never dismounts him, Shift held 1 s alone does, and a
	 * quick tap alone does on release. Mock players aren't ticked, so each tick asks the rule the way {@code SaddleShiftMixin} does.
	 */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
	public void saddleShiftOnlyDismountsWhenNotUsedForAMove(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		Horse h = EntityType.HORSE.create(helper.getLevel());
		h.moveTo(p.getX(), p.getY(), p.getZ(), 0f, 0f);
		h.setTamed(true);
		h.setNoAi(true);
		helper.getLevel().addFreshEntity(h);
		helper.assertTrue(p.startRiding(h, true) && p.getVehicle() == h, "on a plain horse");
		helper.assertTrue(com.projecthero.mod.hero.SaddleShift.applies(p), "the saddle rule covers a Spin user on any horse");
		int[] t = { 0 };
		helper.onEachTick(() -> {
			int now = t[0]++;
			if (p.isPassenger() && com.projecthero.mod.hero.SaddleShift.applies(p) && com.projecthero.mod.hero.SaddleShift.dismounts(p)) {
				p.stopRiding();
			}
			switch (now) {
				case 2 -> p.setShiftKeyDown(true);
				case 5 -> { // Shift+V while Shift is down: the press was for a move
					SpinAbilityManager.handle(p, AbilitySlot.SLOT_5, true);
					SpinAbilityManager.handle(p, AbilitySlot.SLOT_5, false);
				}
				case 40 -> helper.assertTrue(p.getVehicle() == h, "Shift held 38 ticks, used for Shift+V: still mounted");
				case 41 -> p.setShiftKeyDown(false);
				case 44 -> helper.assertTrue(p.getVehicle() == h, "letting go of a used Shift doesn't dismount");
				case 50 -> p.setShiftKeyDown(true);
				case 60 -> helper.assertTrue(p.getVehicle() == h, "half a second of Shift alone: still mounted");
				case 75 -> {
					helper.assertTrue(!p.isPassenger(), "Shift held 1 s with no move dismounts");
					p.setShiftKeyDown(false);
				}
				case 80 -> helper.assertTrue(p.startRiding(h, true), "back on");
				case 82 -> p.setShiftKeyDown(true);
				case 85 -> p.setShiftKeyDown(false);
				case 88 -> {
					helper.assertTrue(!p.isPassenger(), "a quick tap of Shift alone dismounts on release");
					helper.succeed();
				}
				default -> {
				}
			}
		});
	}
	// ---------------------------------------------------------------- v0.18.5: always the same horse

	/**
	 * The test's horse leaves with it (a horse left roaming must never wander into another test), and so does the mock player:
	 * these run in their own batch, and the next batch's tests are laid out on the same spots (structure clearing spares players).
	 */
	private static void done(GameTestHelper helper, ServerPlayer p) {
		if (p.isPassenger()) {
			p.stopRiding();
		}
		for (net.minecraft.server.level.ServerLevel l : p.server.getAllLevels()) {
			for (AbstractHorse h : l.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(AbstractHorse.class),
					h -> p.getUUID().equals(h.getOwnerUUID()))) {
				h.discard();
			}
		}
		helper.succeed();
		helper.getLevel().getServer().getPlayerList().remove(p);
	}

	private static void readyToCall(ServerPlayer p) {
		if (p.isPassenger()) {
			p.stopRiding();
		}
		Spin.clearCooldowns(p);
	}

	/** v0.18.5 (user): calling over and over never makes a second horse: it is always the same one. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100, batch = "spin_one_horse") // horses roam: never beside the ball tests
	public void repeatedCallsAlwaysBringTheSameHorse(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.VALKYRIE), "the first call");
		AbstractHorse first = SpinValkyrie.find(p);
		helper.assertTrue(first != null, "she came");
		for (int i = 0; i < 4; i++) {
			readyToCall(p);
			helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.VALKYRIE), "call " + (i + 2));
			helper.assertTrue(SpinValkyrie.find(p) == first && SpinValkyrie.countLoaded(p) == 1, "still the one horse after call " + (i + 2)
					+ ", got " + SpinValkyrie.countLoaded(p));
		}
		done(helper, p);
	}

	/** v0.18.5: loaded but far off (past the fetch distance): the same horse, brought round to him. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100, batch = "spin_one_horse") // horses roam: never beside the ball tests
	public void aFarLoadedHorseIsBroughtNotReplaced(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.VALKYRIE), "she comes");
		AbstractHorse h = SpinValkyrie.find(p);
		SpinValkyrie.endCall(p); // (her run in would pull her back to him)
		java.util.UUID id = h.getUUID();
		net.minecraft.server.level.ServerLevel level = helper.getLevel();
		int fx = (int) p.getX() - 1500, fz = (int) p.getZ() - 1500; // (well off the test grid: never in another test's area)
		level.getChunk(fx >> 4, fz >> 4); // loaded (and kept so) for the move
		net.minecraft.world.level.ChunkPos cp = new net.minecraft.world.level.ChunkPos(fx >> 4, fz >> 4);
		level.getChunkSource().addRegionTicket(SpinValkyrie.HORSE_TICKET, cp, 2, cp);
		h.teleportTo(fx + 0.5, p.getY(), fz + 0.5);
		helper.runAfterDelay(20, () -> { // (the ticket takes a few ticks to make her chunk entity-ticking)
			helper.assertTrue(h.distanceTo(p) > SpinConfig.VALKYRIE_FETCH_DISTANCE && level.getEntity(id) == h, "she's far off, loaded");
			readyToCall(p);
			helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.VALKYRIE), "the call");
			AbstractHorse again = SpinValkyrie.find(p);
			helper.assertTrue(again != null && again.getUUID().equals(id), "the same horse (UUID)");
			helper.assertTrue(again.distanceTo(p) < 16.0, "brought round to him, got " + again.distanceTo(p));
			helper.assertTrue(SpinValkyrie.countLoaded(p) == 1, "and no second one");
			level.getChunkSource().removeRegionTicket(SpinValkyrie.HORSE_TICKET, cp, 2, cp);
			done(helper, p);
		});
	}

	/** v0.18.5: her chunk asleep 2,000 blocks away: the whistle loads it and brings the same horse (no new one). */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 400, batch = "spin_one_horse") // horses roam: never beside the ball tests
	public void aHorseInAnUnloadedChunkIsFetched(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.VALKYRIE), "she comes");
		AbstractHorse h = SpinValkyrie.find(p);
		SpinValkyrie.endCall(p); // (her run in would pull her back to him)
		java.util.UUID id = h.getUUID();
		net.minecraft.server.level.ServerLevel level = helper.getLevel();
		int fx = (int) p.getX() - 3000, fz = (int) p.getZ() - 3000; // (well off the test grid)
		level.getChunk(fx >> 4, fz >> 4);
		int fy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, fx, fz);
		net.minecraft.world.level.ChunkPos cp = new net.minecraft.world.level.ChunkPos(fx >> 4, fz >> 4);
		level.getChunkSource().addRegionTicket(SpinValkyrie.HORSE_TICKET, cp, 2, cp);
		h.teleportTo(fx + 0.5, fy, fz + 0.5);
		int[] t = { 0 };
		int[] phase = { 0 };
		helper.onEachTick(() -> {
			int now = t[0]++;
			if (phase[0] >= 2) {
				Spin.tick(p); // (only now: the first call's run must not pull her back before she sleeps)
			}
			if (phase[0] == 0 && now >= 5 && level.getEntity(id) == h) {
				// she is in the world out there. Now her chunk "goes to sleep" the way the game does it: she is written out and
				// taken out of the world as UNLOADED_TO_CHUNK (that fires the real unload hook). (A test server won't reliably
				// unload a chunk on cue, so the test does that step; the record, the whistle, the ticket and the fetch are the real ones.)
				net.minecraft.nbt.CompoundTag body = new net.minecraft.nbt.CompoundTag();
				helper.assertTrue(h.save(body), "she can be written out");
				h.remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
				level.getChunkSource().removeRegionTicket(SpinValkyrie.HORSE_TICKET, cp, 2, cp);
				com.projecthero.mod.spin.SpinHorses.Entry e = com.projecthero.mod.spin.SpinHorses.get(level.getServer()).entry(p.getUUID());
				helper.assertTrue(e != null && e.horse.equals(id) && !e.dead && e.pos.distSqr(new net.minecraft.core.BlockPos(fx, fy, fz)) < 256,
						"the unload hook put her sleeping place on record: " + (e == null ? "no record" : e.horse.equals(id) + " dead=" + e.dead + " stowed=" + e.stowed() + " at " + e.pos.toShortString()) + ", she was at " + h.blockPosition().toShortString() + " want " + fx + "," + fy + "," + fz);
				helper.assertTrue(SpinValkyrie.find(p) == null, "nowhere loaded");
				readyToCall(p);
				helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.VALKYRIE) && SpinValkyrie.locating(p), "the whistle goes out to fetch her (her chunk under our ticket)");
				helper.assertTrue(SpinValkyrie.countLoaded(p) == 0, "and nothing new was made");
				// her chunk wakes and reads her back in: the same body, same UUID, where she slept
				net.minecraft.world.entity.Entity back = EntityType.create(body, level).orElse(null);
				helper.assertTrue(back != null && back.getUUID().equals(id) && level.addFreshEntity(back), "her body is read back in");
				phase[0] = 2;
			} else if (phase[0] == 2 && SpinValkyrie.find(p) != null) {
				AbstractHorse again = SpinValkyrie.find(p);
				helper.assertTrue(again.getUUID().equals(id), "the same horse (UUID)");
				helper.assertTrue(again.level() == p.level() && again.distanceTo(p) < 16.0, "brought to him, got " + again.distanceTo(p));
				helper.assertTrue(SpinValkyrie.countLoaded(p) == 1, "only the one");
				phase[0] = 3;
				done(helper, p);
			} else if (phase[0] == 2 && !SpinValkyrie.locating(p)) {
				helper.fail("the fetch gave up without bringing her");
			}
		});
	}

	/** v0.18.5: only a dead horse is replaced. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100, batch = "spin_one_horse") // horses roam: never beside the ball tests
	public void aKilledHorseIsReplacedByOneNewHorse(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.VALKYRIE), "she comes");
		AbstractHorse h = SpinValkyrie.find(p);
		java.util.UUID id = h.getUUID();
		h.kill();
		helper.runAfterDelay(5, () -> {
			com.projecthero.mod.spin.SpinHorses.Entry e = com.projecthero.mod.spin.SpinHorses.get(helper.getLevel().getServer()).entry(p.getUUID());
			helper.assertTrue(e != null && e.horse.equals(id) && e.dead, "her death is on record");
			helper.assertTrue(!SpinMoves.use(p, SpinAbilityManager.VALKYRIE), "the 60 s wait first");
			readyToCall(p);
			helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.VALKYRIE), "then the call");
			AbstractHorse fresh = SpinValkyrie.find(p);
			helper.assertTrue(fresh != null && !fresh.getUUID().equals(id), "a new horse");
			helper.assertTrue(SpinValkyrie.countLoaded(p) == 1, "just the one");
			done(helper, p);
		});
	}

	/** v0.18.5: sent away (hold Shift+X) and called again: she comes back as herself. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300, batch = "spin_one_horse") // horses roam: never beside the ball tests
	public void aSentAwayHorseComesBackAsItself(GameTestHelper helper) {
		ServerPlayer p = spin(helper);
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.VALKYRIE), "she comes");
		AbstractHorse h = SpinValkyrie.find(p);
		java.util.UUID id = h.getUUID();
		h.setCustomName(net.minecraft.network.chat.Component.literal("Silver Bullet"));
		readyToCall(p);
		helper.assertTrue(SpinValkyrie.dismiss(p), "sent away");
		ticker(helper, p);
		helper.runAfterDelay(SpinConfig.VALKYRIE_LEAVE_TICKS + 10, () -> {
			helper.assertTrue(h.isRemoved() && SpinValkyrie.countLoaded(p) == 0, "she ran off and is gone");
			readyToCall(p);
			helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.VALKYRIE), "the call");
			AbstractHorse again = SpinValkyrie.find(p);
			helper.assertTrue(again != null && again.getUUID().equals(id), "the same horse (UUID)");
			helper.assertTrue(again.getCustomName() != null && again.getCustomName().getString().equals("Silver Bullet"), "with her name");
			helper.assertTrue(SpinValkyrie.countLoaded(p) == 1, "just the one");
			done(helper, p);
		});
	}
}
