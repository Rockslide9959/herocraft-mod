package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.armor.SuperheroArmorVisuals;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.ReleaseGate;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.ironman.ability.era1.EraThreeCommon;
import com.projecthero.mod.ironman.ability.era1.EraThreeSentinel;
import com.projecthero.mod.ironman.ability.era1.SentryShiftC;
import com.projecthero.mod.ironman.data.StarkSentryRegistry;
import com.projecthero.mod.ironman.entity.AegisDomeEntity;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.fabricator.StarkWorkbench;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.IronManChunkTickets;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Era III: the shared base (look, items, gate), the Mk XI Sentinel's moves, its Sentry Mode on the real reactor and the C call
 * with no Stark Gear (near, from an unloaded chunk, refusals).
 */
public class IronManSentinelGameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final String SUIT = EraThree.SENTINEL;
	private static final float HP = 400f;

	private static ServerPlayer tony(GameTestHelper h) {
		h.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		BlockPos at = h.absolutePos(new BlockPos(3, 2, 1));
		p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
		p.setOnGround(true);
		BlackPantherGameTests.noSpawnProtection(p);
		return p;
	}

	private static ServerPlayer suited(GameTestHelper h) {
		ServerPlayer p = tony(h);
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(SUIT, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, SUIT);
		IronManEnergy.setIntegrity(p, SUIT, IronManEnergy.maxIntegrity(SUIT));
		IronManEnergy.setEnergy(p, SUIT, IronManEnergy.capacity(SUIT));
		return p;
	}

	private static Mob mob(GameTestHelper h, Vec3 at) {
		Mob z = EntityType.HUSK.create(h.getLevel());
		z.moveTo(at.x, at.y, at.z, 0f, 0f);
		z.setNoAi(true);
		z.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
		z.setHealth(HP);
		h.getLevel().addFreshEntity(z);
		return z;
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	private static boolean near(double a, double b) {
		return Math.abs(a - b) < 0.6;
	}

	private static float lost(Mob m) {
		return HP - m.getHealth();
	}

	private static void tap(ServerPlayer p, AbilitySlot slot, boolean shift) {
		p.setShiftKeyDown(shift);
		AbilityRouter.handleInput(p, slot.number(), true); // the way the real key comes in
		AbilityRouter.handleInput(p, slot.number(), false);
		p.setShiftKeyDown(false);
	}

	/** The suit, stepped out of and standing idle. */
	private static IronManSentryEntity park(GameTestHelper h, ServerPlayer p) {
		IronManSentryEntity s = IronManSentryEntity.deploy(p);
		h.assertTrue(s != null, "stepped out into Sentry Mode");
		s.finishEjectForTests();
		return s;
	}

	private static boolean wearingAll(ServerPlayer p) {
		for (EquipmentSlot s : SLOTS) {
			if (!(p.getItemBySlot(s).getItem() instanceof IronManArmorItem a) || !a.suitId().equals(SUIT)) {
				return false;
			}
		}
		return true;
	}

	// ------------------------------------------------------------------ the base

	@GameTest(template = EMPTY_STRUCTURE)
	public void theSentinelHasItsOwnLookAndIsItsOwnSuit(GameTestHelper h) {
		IronManArmorItem chest = (IronManArmorItem) IronManItems.armor(SUIT, ArmorItem.Type.CHESTPLATE);
		h.assertTrue(chest.suitId().equals(SUIT) && chest.armorSetId().equals(SUIT), "own id, own body (the user's skin)");
		h.assertTrue(SuperheroArmorVisuals.get(SUIT) != SuperheroArmorVisuals.get("mark_2"), "its own visuals");
		h.assertTrue(IronManItems.blueprintFor(SUIT) != null && "mark_8".equals(IronManItems.prerequisiteSuit(SUIT)), "a blueprint after the Hulkbuster");
		var suit = IronManSuits.byId(SUIT);
		h.assertTrue(suit.maxIntegrity() == 2000f && suit.energyCapacity() == 2200f && suit.markNumber() == 11, "its numbers");
		ReleaseGate.forceForTests(false);
		try {
			// 2026-12-25 (user: "make sure nothing is held back"): the Sentry Age is public
			h.assertTrue(!EraThree.hidden(SUIT) && !StarkWorkbench.eraSuits(3).isEmpty() && StarkWorkbench.liveEras() == 3
					&& IronManItems.visibleMarks().contains(SUIT), "a public install offers it");
			h.assertTrue(ReleaseGate.hiddenFeatureItems().stream().noneMatch(s -> s.is(chest)), "JEI shows it there");
		} finally {
			ReleaseGate.forceForTests(null);
		}
		h.assertTrue(near(EraThree.callCost(400) * 100, 13) && EraThree.callCost(1.0e6) == EraThree.CALL_COST_MAX, "3% + 1% per 40 blocks, 30% at most");
		h.succeed();
	}

	// ------------------------------------------------------------------ the moves

	@GameTest(template = EMPTY_STRUCTURE)
	public void bashHitsShovesAndSlows(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob front = mob(h, p.position().add(0, 0, 3)), behind = mob(h, p.position().add(3, 0, -0.5));
		float e = IronManEnergy.energy(p, SUIT);
		tap(p, AbilitySlot.SLOT_2, false);
		h.assertTrue(near(lost(front), EraThreeSentinel.BASH_DAMAGE), "Bulwark Bash 26: " + lost(front));
		h.assertTrue(front.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && front.getDeltaMovement().z > 0.3, "shoved and slowed");
		h.assertTrue(lost(behind) == 0f, "only what is in front");
		h.assertTrue(near(e - IronManEnergy.energy(p, SUIT), EraThreeSentinel.BASH_ENERGY), "paid 30");
		tap(p, AbilitySlot.SLOT_2, false);
		h.assertTrue(near(lost(front), EraThreeSentinel.BASH_DAMAGE), "on cooldown");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void challengeTauntsAndHardens(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob a = mob(h, p.position().add(2, 0, 3)), b = mob(h, p.position().add(-2, 0, 3));
		var src = p.damageSources().mobAttack(a);
		float before = EraThreeSentinel.incomingFactor(p, IronManSuits.byId(SUIT), src);
		tap(p, AbilitySlot.SLOT_2, true);
		h.assertTrue(near(lost(a), 16) && near(lost(b), 16), "16 to each: " + lost(a) + " / " + lost(b));
		h.assertTrue(a.getTarget() == p && b.getTarget() == p, "both come for the wearer");
		float after = EraThreeSentinel.incomingFactor(p, IronManSuits.byId(SUIT), src);
		h.assertTrue(near(before * 100, 80) && near(after * 100, 56), "front x0.8, then x0.7 on top: " + before + " / " + after);
		p.setYRot(180f);
		h.assertTrue(near(EraThreeSentinel.incomingFactor(p, IronManSuits.byId(SUIT), src) * 100, 84), "from behind x1.2 (x0.7)");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void chargeCarriesIntoTheWall(GameTestHelper h) {
		ServerPlayer p = suited(h);
		for (int x = 0; x < 8; x++) {
			for (int y = 2; y < 6; y++) {
				h.setBlock(new BlockPos(x, y, 7), Blocks.STONE);
			}
		}
		Mob m = mob(h, p.position().add(0, 0, 2.5));
		tap(p, AbilitySlot.SLOT_3, false);
		h.runAfterDelay(20, () -> {
			h.assertTrue(near(lost(m), EraThreeSentinel.CHARGE_DAMAGE + EraThreeSentinel.CHARGE_WALL_DAMAGE), "22 + 12 at the wall: " + lost(m));
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void leapLandsWithHeartsAndAShockwave(GameTestHelper h) {
		ServerPlayer p = suited(h);
		p.setXRot(35f);
		Mob m = mob(h, p.position().add(1.5, 0, 1.5));
		tap(p, AbilitySlot.SLOT_3, true);
		h.succeedWhen(() -> {
			h.assertTrue(p.hasEffect(MobEffects.ABSORPTION) && p.getAbsorptionAmount() >= 7.9f, "4 bonus hearts");
			h.assertTrue(near(lost(m), EraThreeSentinel.LEAP_DAMAGE), "18 round the landing: " + lost(m));
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void domeStopsShotsAndPushesEnemies(GameTestHelper h) {
		ServerPlayer p = suited(h);
		ServerLevel level = h.getLevel();
		h.assertTrue(EraThreeCommon.cKeyForTests(p, 3), "C tap raises it");
		h.assertFalse(EraThreeCommon.cKeyForTests(p, 3), "then it is on cooldown");
		h.assertTrue(EraThreeCommon.cKeyForTests(p, 20), "C held 1 s is still the Reactor Overload");
		List<AegisDomeEntity> domes = level.getEntitiesOfClass(AegisDomeEntity.class, p.getBoundingBox().inflate(2));
		h.assertTrue(domes.size() == 1 && domes.get(0).radius() == 7f && domes.get(0).hitPoints() == 400f, "radius 7, 400 HP");
		AegisDomeEntity dome = domes.get(0);
		// an enemy outside: its blow lands on the dome, not on the wearer
		Mob outside = mob(h, p.position().add(0, 9, 0));
		outside.setNoGravity(true);
		float hp = p.getHealth(), integ = IronManEnergy.integrity(p, SUIT);
		p.hurt(level.damageSources().mobAttack(outside), 30f);
		h.assertTrue(p.getHealth() == hp && IronManEnergy.integrity(p, SUIT) == integ, "the wearer takes nothing");
		h.assertTrue(near(dome.hitPoints(), 370), "the dome takes the 30: " + dome.hitPoints());
		// its arrow stops at the shell; the wearer's own flies through
		Arrow theirs = new Arrow(level, outside, new ItemStack(Items.ARROW), null);
		theirs.setPos(p.position().add(0, 8, 0));
		theirs.setDeltaMovement(0, -1.5, 0);
		level.addFreshEntity(theirs);
		Arrow mine = new Arrow(level, p, new ItemStack(Items.ARROW), null);
		mine.setPos(p.position().add(1, 4, 0));
		mine.setNoGravity(true);
		mine.setDeltaMovement(0, 0.2, 0);
		level.addFreshEntity(mine);
		Mob inside = mob(h, p.position().add(1.5, 0, 1.5));
		inside.setNoAi(false); // a frozen mob never moves, and 200+ health reads as a boss, which the dome does not push
		inside.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
		inside.setHealth(100f);
		double wasAt = inside.distanceTo(p);
		h.runAfterDelay(4, () -> {
			h.assertTrue(theirs.isRemoved() && !mine.isRemoved(), "enemy shots stop, friendly ones don't");
			h.assertTrue(dome.hitPoints() < 370f, "and cost it");
			h.assertTrue(inside.distanceTo(p) > wasAt + 0.5, "an enemy inside is pushed out: " + wasAt + " -> " + inside.distanceTo(p));
			dome.damage(1000f, outside.position());
			h.assertTrue(dome.isRemoved(), "it breaks at 0");
			leave(h, p);
			h.succeed();
		});
	}

	// ------------------------------------------------------------------ Sentry Mode

	@GameTest(template = EMPTY_STRUCTURE)
	public void theSentryRunsOnItsRealCharge(GameTestHelper h) {
		ServerPlayer p = suited(h);
		h.assertTrue(SentryShiftC.owns(SUIT), "Shift + hold C is Sentry Mode");
		float cap = IronManEnergy.capacity(SUIT);
		IronManEnergy.setEnergy(p, SUIT, cap * 0.5f);
		IronManSentryEntity s = park(h, p);
		h.assertTrue(near(s.reactorCharge(), cap * 0.5f) && s.powered() && s.modeSentry(), "its charge stays with it");
		s.setMode(IronManSentryEntity.FOLLOW);
		s.idleTicksForTests(200);
		h.assertTrue(near(s.reactorCharge(), cap * (0.5f - 10 * EraThree.FOLLOW_DRAIN)), "Follow: 0.1% a second: " + s.reactorCharge());
		s.setMode(IronManSentryEntity.REGULAR);
		float quiet = s.reactorCharge();
		s.idleTicksForTests(EraThree.QUIET_TICKS + 200);
		h.assertTrue(s.reactorCharge() > quiet + cap * EraThree.QUIET_REGEN * 9, "a quiet Stay fills back up");
		// run dry in Defense: dark and in Stay, awake again at 10%
		s.setEnergy(1f);
		s.setMode(IronManSentryEntity.DEFENSIVE);
		s.idleTicksForTests(40);
		h.assertTrue(s.asleep() && !s.powered() && s.mode() == IronManSentryEntity.REGULAR, "empty: dark, back to Stay");
		s.idleTicksForTests(200);
		h.assertTrue(s.asleep() && s.reactorCharge() > 0f && !s.powered(), "filling, still dark");
		// saved and loaded: the same charge, still dark
		CompoundTag tag = new CompoundTag();
		s.saveWithoutId(tag);
		IronManSentryEntity copy = new IronManSentryEntity(IronManEntityTypes.SENTRY, h.getLevel());
		copy.load(tag);
		h.assertTrue(near(copy.reactorCharge(), s.reactorCharge()) && copy.asleep() && copy.pieceCount() == 4 && copy.suitId().equals(SUIT),
				"a reload keeps charge, darkness and all four pieces");
		s.idleTicksForTests(900);
		h.assertTrue(s.powered() && s.reactorCharge() >= cap * EraThree.WAKE_AT - 1f, "awake at 10%: " + s.reactorCharge());
		s.discard();
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theSentryShootsAndRaisesItsDome(GameTestHelper h) {
		ServerPlayer p = suited(h);
		IronManSentryEntity s = park(h, p);
		s.setMode(IronManSentryEntity.REGULAR);
		Mob a = mob(h, s.position().add(0, 0, 4));
		float charge = s.reactorCharge();
		s.idleTicksForTests(10);
		h.assertTrue(near(lost(a), 18), "a Repulsor Blast 18: " + lost(a));
		h.assertTrue(near(charge - s.reactorCharge(), IronManEnergy.capacity(SUIT) * EraThree.SHOT_COST), "which cost charge");
		h.assertTrue(p.getHealth() == p.getMaxHealth(), "never its owner");
		h.assertTrue(h.getLevel().getEntitiesOfClass(AegisDomeEntity.class, s.getBoundingBox().inflate(2)).isEmpty(), "one enemy: no dome");
		p.setHealth(p.getMaxHealth() * 0.4f);
		s.idleTicksForTests(12);
		List<AegisDomeEntity> domes = h.getLevel().getEntitiesOfClass(AegisDomeEntity.class, s.getBoundingBox().inflate(2));
		h.assertTrue(domes.size() == 1 && domes.get(0).radius() == 6f && domes.get(0).hitPoints() == 250f, "its owner hurt: its own dome");
		s.idleTicksForTests(60);
		h.assertTrue(h.getLevel().getEntitiesOfClass(AegisDomeEntity.class, s.getBoundingBox().inflate(2)).size() == 1, "one every 40 s");
		domes.get(0).discard();
		s.discard();
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ the C call

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void tapHBringsTheParkedSuitWithNoGear(GameTestHelper h) {
		ServerPlayer p = suited(h);
		IronManEnergy.setIntegrity(p, SUIT, 1234f);
		IronManSentryEntity s = park(h, p);
		s.setMode(IronManSentryEntity.DEFENSIVE);
		BlockPos away = h.absolutePos(new BlockPos(6, 2, 6));
		s.moveTo(away.getX() + 0.5, away.getY(), away.getZ() + 0.5);
		float charge = s.reactorCharge();
		EraThreeTestKit.tapH(p, false);
		h.assertTrue(s.calledIn() && s.phase() == IronManSentryEntity.PHASE_ARRIVE, "one tap and it takes off");
		h.assertTrue(near(charge - s.reactorCharge(), IronManEnergy.capacity(SUIT) * EraThree.callCost(5.8)) || charge > s.reactorCharge(), "for a little charge");
		h.succeedWhen(() -> {
			h.assertTrue(wearingAll(p) && !IronManSuitUpManager.inTransition(p), "it opened and he stepped in");
			h.assertTrue(near(IronManEnergy.integrity(p, SUIT), 1234), "with its integrity");
			h.assertTrue(s.isRemoved(), "and nothing is left standing");
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void callsThatCannotComeAreRefused(GameTestHelper h) {
		ServerPlayer p = suited(h);
		IronManSentryEntity s = park(h, p);
		s.setEnergy(IronManEnergy.capacity(SUIT) * 0.01f);
		h.assertTrue(EraThreeCall.key(p, true) && !s.calledIn(), "too little charge");
		s.setEnergy(IronManEnergy.capacity(SUIT));
		s.setIntegrity(0f);
		h.assertTrue(EraThreeCall.key(p, true) && !s.calledIn() && !s.isRemoved() && s.pieceCount() == 4, "0 integrity: it stays, never lost");
		s.setIntegrity(500f);
		// a second suit out: the press waits for a tap or a hold
		ServerPlayer q = p;
		for (int i = 0; i < 4; i++) {
			q.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(SUIT, TYPES[i])));
		}
		TonyStark.setActiveSuit(q, SUIT);
		IronManSentryEntity two = park(h, q);
		h.assertTrue(EraThreeCall.key(p, true) && !s.calledIn() && !two.calledIn(), "two out: the press alone calls nothing");
		h.assertTrue(EraThreeCall.options(p).size() == 1, "the list has one card a suit");
		h.assertTrue(EraThreeCall.key(p, false) && (s.calledIn() ^ two.calledIn()), "let go: exactly one comes");
		h.assertTrue(EraThreeCall.key(p, true) && (s.calledIn() ^ two.calledIn()), "a second press meanwhile calls no other");
		s.discard();
		two.discard();
		leave(h, p);
		h.succeed();
	}

	/** The roof of the test's cage off over {@code pos}: a suit that really flies needs a way in and out. */
	static void openAbove(ServerLevel level, BlockPos pos) {
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				for (int y = 2; y < 24; y++) {
					if (level.getBlockState(pos.offset(x, y, z)).is(Blocks.BARRIER)) {
						level.setBlockAndUpdate(pos.offset(x, y, z), Blocks.AIR.defaultBlockState());
					}
				}
			}
		}
	}

	/** v0.18.11: it flies the whole 640 blocks from land that wasn't loaded, and in through the only opening. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
	public void aSuitInAnUnloadedChunkDropsIn(GameTestHelper h) {
		ServerPlayer p = suited(h);
		ServerLevel level = h.getLevel();
		IronManSentryEntity s = park(h, p);
		openAbove(level, p.blockPosition());
		BlockPos far = p.blockPosition().offset(0, 0, 640);
		IronManChunkTickets.hold(level, far);
		level.getChunk(far);
		level.setBlockAndUpdate(far.below(), Blocks.STONE.defaultBlockState());
		s.moveTo(far.getX() + 0.5, far.getY(), far.getZ() + 0.5);
		s.recordPosition(level);
		ChunkPos cp = new ChunkPos(far);
		long[] called = { 0 };
		h.startSequence()
				.thenWaitUntil(() -> h.assertTrue(level.getChunkSource().getChunkNow(cp.x, cp.z) == null && s.isRemoved(), "its chunk unloads"))
				.thenExecute(() -> {
					h.assertTrue(StarkSentryRegistry.get(level.getServer()).ownedBy(p.getUUID()).size() == 1, "its place is remembered");
					called[0] = level.getGameTime();
					EraThreeTestKit.tapH(p, false);
					h.assertTrue(EraThreeCall.onItsWay(p), "on its way");
					EraThreeTestKit.tapH(p, false);
				})
				.thenWaitUntil(() -> h.assertTrue(wearingAll(p) && !IronManSuitUpManager.inTransition(p), "it dropped in and he stepped in"))
				.thenExecute(() -> {
					h.assertTrue(level.getGameTime() - called[0] >= 200, "it flew the 640 blocks: " + (level.getGameTime() - called[0]) + " ticks");
					h.assertTrue(IronManArmor.wearingFullSuit(p, SUIT), "the whole suit");
				})
				// (the landed suit stays drawn round him for a few ticks, then it is gone)
				.thenWaitUntil(() -> h.assertTrue(StarkSentryRegistry.get(level.getServer()).ownedBy(p.getUUID()).isEmpty(), "and none left behind"))
				.thenExecute(() -> {
					leave(h, p);
				})
				.thenSucceed();
	}

	/** The plating through the real damage hook: the same blow costs less from the front than from behind. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void guardPlatingWorksThroughTheDamageHook(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob a = mob(h, p.position().add(0, 0, 3));
		var src = p.damageSources().mobAttack(a);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
		float[] took = new float[2];
		for (int i = 0; i < 2; i++) {
			p.setYRot(i * 180f);
			p.setHealth(p.getMaxHealth());
			p.invulnerableTime = 0;
			p.hurt(src, 40f);
			took[i] = p.getMaxHealth() - p.getHealth();
		}
		h.assertTrue(took[0] < took[1], "front " + took[0] + " < behind " + took[1]);
		leave(h, p);
		h.succeed();
	}
}
