package com.projecthero.mod.gametest;

import com.projecthero.mod.ironman.IronManDamage;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.IronManComicRouter;
import com.projecthero.mod.ironman.ability.IronManComicState;
import com.projecthero.mod.ironman.ability.IronManDash;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.era1.EraOneEject;
import com.projecthero.mod.ironman.ability.era1.EraOneMk1Heat;
import com.projecthero.mod.ironman.ability.era1.EraOneMk12State;
import com.projecthero.mod.ironman.crate.StandingSuitEntity;
import com.projecthero.mod.ironman.crate.SuitCrateBlockEntity;
import com.projecthero.mod.ironman.entity.ScrapMineEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.SuitCrateItem;
import com.projecthero.mod.ironman.ability.era1.EraOneMk1Moves;
import com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves;
import com.projecthero.mod.ironman.ability.era1.IronManEraOne;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.16.7 (user) Iron Man Era I: every Mk I Cave-Forged / Mk II Golden Avenger move (the MK12 rows of
 * {@code docs/IRONMAN_ERA1_PLAN.md}) does what its row says -- its damage, knockback, effect, duration and fall safety.
 * Each test is its own batch: the area moves (repel, pull, glare...) would otherwise reach a neighbour test's dummies.
 */
public class EraOneMk12GameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final float HP = 200f;
	private static final float EPS = 0.05f;
	// ------------------------------------------------------------------ helpers

	/** A Tony Stark mock player in the given suit at (1, 1, 3), facing +X. */
	private static ServerPlayer tony(GameTestHelper h, String suit) {
		h.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		BlockPos at = h.absolutePos(new BlockPos(1, 1, 3));
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		face(p, 0f);
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(suit, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, suit);
		IronManEnergy.setIntegrity(p, suit, IronManEnergy.maxIntegrity(suit));
		p.setOnGround(true);
		return p;
	}

	/** Face +X, pitched {@code pitch} degrees down. */
	private static void face(ServerPlayer p, float pitch) {
		p.setYRot(-90f);
		p.setYHeadRot(-90f);
		p.setXRot(pitch);
	}

	/** A still 200 HP spider (no AI, no natural armour, no daylight burning) at {@code rel} (keep x <= 6: a 1.4-wide spider at 7 sticks into the wall round the 8-block test area). */
	private static Spider dummy(GameTestHelper h, BlockPos rel) {
		Spider s = h.spawn(EntityType.SPIDER, rel);
		s.setNoAi(true);
		s.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
		s.setHealth(HP);
		s.setPersistenceRequired();
		return s;
	}

	private static float dealt(Spider s) {
		return HP - s.getHealth();
	}

	private static void near(GameTestHelper h, float got, float want, String what) {
		h.assertTrue(Math.abs(got - want) < EPS, what + ": expected " + want + ", got " + got);
	}

	private static IronManSuit mk1() {
		return IronManSuits.byId("mark_1");
	}

	private static IronManSuit mk2() {
		return IronManSuits.byId("mark_1_v2");
	}

	private static boolean fire(ServerPlayer p, IronManSuit suit, int slot, boolean shift) {
		p.setShiftKeyDown(shift);
		boolean ok = IronManComicRouter.fireForTests(p, suit, slot, shift);
		p.setShiftKeyDown(false);
		return ok;
	}

	private static boolean edge(ServerPlayer p, IronManSuit suit, String moveId, boolean pressed) {
		return IronManEraOne.fire(p, suit, IronManComicKit.byId(moveId), pressed);
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	// ------------------------------------------------------------------ registry

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_registry")
	public void everyMkOneAndMkTwoMoveHasAHandlerAndText(GameTestHelper h) {
		int n = 0;
		for (String suit : new String[] { "mark_1", "mark_1_v2" }) {
			IronManComicKit.Kit kit = IronManComicKit.kit(suit);
			h.assertTrue(kit != null && kit.keys().size() == 6, suit + ": a six-key Era I kit");
			for (IronManComicKit.Key k : kit.keys()) {
				for (IronManComicKit.Move m : new IronManComicKit.Move[] { k.tap(), k.shift() }) {
					if (m == null) {
						continue;
					}
					h.assertTrue(IronManEraOne.has(m.id()), "a handler for " + m.id());
					h.assertTrue(net.minecraft.locale.Language.getInstance().has(m.nameKey()), "a name for " + m.id());
					h.assertTrue(net.minecraft.locale.Language.getInstance().has(m.descKey()), "a description for " + m.id());
					n++;
				}
			}
		}
		h.assertTrue(n == 22, "22 moves (11 per suit), got " + n);
		h.succeed();
	}

	// ================================================================== MK I
	// v0.17.7 (user) moveset: R Iron Fist / Gauntlet Smash, G Flamethrower / Arm Rocket, X Rocket Jump / Leap, Z Scrap Shotgun /
	// Fire Nova, V Iron Shell / Scrap Mine (round 2; was Scrap Repair), C tap Smoke Screen / hold Reactor Overload

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_flame", timeoutTicks = 100)
	public void mkOneFlamethrowerBurnsEightASecondInSixBlocks(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		Spider near = dummy(h, new BlockPos(4, 1, 3));
		Spider far = dummy(h, new BlockPos(10, 1, 3));
		face(p, 15f);
		h.assertTrue(edge(p, mk1(), "e1mk1_flamethrower", true), "the stream lights");
		h.assertTrue(EraOneMk12State.flaming(p), "flaming while held");
		h.runAfterDelay(20, () -> {
			float d = dealt(near);
			h.assertTrue(d >= 8f - EPS && d <= 11f, "about 8 a second (+ burning), got " + d);
			h.assertTrue(near.getRemainingFireTicks() > 0, "and it burns");
			h.assertTrue(dealt(far) < EPS, "nothing 8 blocks out (6-block cone)");
			edge(p, mk1(), "e1mk1_flamethrower", false);
			h.assertFalse(EraOneMk12State.flaming(p), "the release stops it");
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.17.7 (user): the stream melts ice to water and burns cobwebs away where it is aimed. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_flame_melt")
	public void mkOneFlamethrowerMeltsIceAndBurnsCobwebs(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		face(p, 0f);
		BlockPos web = new BlockPos(3, 2, 3);
		BlockPos ice = new BlockPos(5, 2, 3);
		h.setBlock(web, Blocks.COBWEB);
		h.setBlock(ice, Blocks.ICE);
		Vec3 eye = p.getEyePosition();
		Vec3 dir = p.getLookAngle();
		double len = com.projecthero.mod.ironman.ability.IronManComicAccess.wallDistance(p, eye, dir, EraOneMk1Moves.FLAME_RANGE);
		int n = EraOneMk1Moves.meltAlong(p, eye, dir, len);
		h.assertTrue(n == 2, "two blocks changed, got " + n);
		h.assertTrue(h.getBlockState(web).isAir(), "the cobweb burned away");
		h.assertTrue(h.getBlockState(ice).is(Blocks.WATER), "the ice melted to water, got " + h.getBlockState(ice));
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_fist")
	public void mkOneIronFistHitsTwelveWithBigKnockback(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		Spider s = dummy(h, new BlockPos(3, 1, 3));
		face(p, 30f);
		h.assertTrue(fire(p, mk1(), 1, false), "Iron Fist goes off");
		near(h, dealt(s), EraOneMk1Moves.IRON_FIST_DAMAGE, "Iron Fist damage");
		h.assertTrue(EraOneMk1Moves.IRON_FIST_DAMAGE == 12f, "the user's 12");
		h.assertTrue(s.getDeltaMovement().x > 1.5, "thrown back hard, vx " + s.getDeltaMovement().x);
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_smash", timeoutTicks = 100)
	public void mkOneGauntletSmashChargesToFifteenAndHammersItDown(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		Spider s = dummy(h, new BlockPos(3, 1, 3));
		face(p, 30f);
		h.assertTrue(edge(p, mk1(), "e1mk1_gauntlet_smash", true), "the press commits the Gauntlet Smash");
		h.assertTrue(EraOneMk12State.smashing(p) && dealt(s) < EPS, "nothing lands while the fists go up");
		h.runAfterDelay(EraOneMk1Moves.GAUNTLET_SMASH_CHARGE_TICKS + 2, () -> {
			edge(p, mk1(), "e1mk1_gauntlet_smash", false);
			near(h, dealt(s), EraOneMk1Moves.GAUNTLET_SMASH_DAMAGE, "a full Gauntlet Smash");
			h.assertTrue(EraOneMk1Moves.GAUNTLET_SMASH_DAMAGE == 15f && EraOneMk1Moves.GAUNTLET_SMASH_SPLASH_DAMAGE == 10f, "the user's 15 / 10");
			h.assertTrue(s.getDeltaMovement().y < -0.5, "hammered down, vy " + s.getDeltaMovement().y);
			MobEffectInstance slow = s.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
			h.assertTrue(slow != null && slow.getAmplifier() >= 4, "staggered");
			h.assertTrue(EraOneMk1Moves.chargeShare(5) == 0.5f && EraOneMk1Moves.chargeShare(20) == 1f, "early release = half power");
			h.assertFalse(EraOneMk12State.smashing(p), "over");
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.17.7 (user): 15 to the target, 10 to everything else within 3 blocks of it, nothing 5 blocks away. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_smash_splash", timeoutTicks = 100)
	public void mkOneGauntletSmashSplashesTenWithinThreeBlocks(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		BlockPos at = h.absolutePos(new BlockPos(1, 1, 1));
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		face(p, 30f);
		Spider target = dummy(h, new BlockPos(3, 1, 1));
		Spider close = dummy(h, new BlockPos(3, 1, 3)); // 2 blocks from the target
		Spider far = dummy(h, new BlockPos(6, 1, 5)); // 5 blocks from the target (3 across, 4 along)
		h.assertTrue(edge(p, mk1(), "e1mk1_gauntlet_smash", true), "the press commits the Gauntlet Smash");
		h.runAfterDelay(EraOneMk1Moves.GAUNTLET_SMASH_CHARGE_TICKS + 2, () -> {
			double closeZ = close.getZ();
			edge(p, mk1(), "e1mk1_gauntlet_smash", false);
			near(h, dealt(target), 15f, "the target takes 15");
			near(h, dealt(close), 10f, "a mob 2 blocks from it takes the 10 splash");
			h.assertTrue(close.getDeltaMovement().z > 0.1 || close.getZ() > closeZ, "and is shoved away, vz " + close.getDeltaMovement().z);
			h.assertTrue(dealt(far) < EPS, "a mob 5 blocks away is untouched, took " + dealt(far));
			h.assertTrue(p.getHealth() >= p.getMaxHealth() - EPS, "never the player");
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.17.7 (user): the forearm rocket flies straight -- 14 to what it hits, 8 to everything within 3 blocks of the blast. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_arm_rocket", timeoutTicks = 100)
	public void mkOneArmRocketHitsFourteenAndSplashesEight(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		Spider target = dummy(h, new BlockPos(4, 1, 3));
		Spider close = dummy(h, new BlockPos(4, 1, 5)); // 2 blocks to the side of the target
		Spider far = dummy(h, new BlockPos(6, 1, 6)); // over 3 blocks from the blast
		face(p, 15f);
		h.assertTrue(fire(p, mk1(), 2, true), "Arm Rocket fires");
		h.assertFalse(TonyStark.abilityReady(p, "mark_1", "e1mk1_arm_rocket"), "its 6 s cooldown runs");
		h.runAfterDelay(15, () -> {
			near(h, dealt(target), EraOneMk1Moves.ARM_ROCKET_DAMAGE, "14 to what it hits");
			near(h, dealt(close), EraOneMk1Moves.ARM_ROCKET_SPLASH_DAMAGE, "8 to a mob 2 blocks from the blast");
			h.assertTrue(dealt(far) < EPS, "nothing past 3 blocks, took " + dealt(far));
			h.assertTrue(p.getHealth() >= p.getMaxHealth() - EPS, "never the player");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_rocketjump", timeoutTicks = 60)
	public void mkOneRocketJumpGoesEightBlocksUpFallSafe(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		h.assertTrue(fire(p, mk1(), 3, false), "Rocket Jump goes off");
		near(h, (float) p.getDeltaMovement().y, (float) EraOneMk1Moves.ROCKET_JUMP_VY, "launch speed");
		// 1.18 b/t under vanilla gravity + drag tops out ~8 blocks up
		double y = 0;
		double vy = EraOneMk1Moves.ROCKET_JUMP_VY;
		double top = 0;
		for (int t = 0; t < 60; t++) {
			y += vy;
			top = Math.max(top, y);
			vy = (vy - 0.08) * 0.98;
		}
		h.assertTrue(top > 7.5 && top < 8.6, "about 8 blocks up, sim " + top);
		h.assertTrue(EraOneMk12State.rocketSafe(p), "fall-safe");
		p.fallDistance = 25f;
		h.runAfterDelay(2, () -> {
			h.assertTrue(p.fallDistance == 0f, "fall distance wiped while rocketing");
			h.assertFalse(IronManDamage.onAllowDamage(p, h.getLevel().damageSources().fall(), 12f), "no fall damage");
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.17.7 (user): the leap follows the look pitch -- aimed up it goes higher and less far than a level leap. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_rocketleap", timeoutTicks = 60)
	public void mkOneRocketLeapFollowsThePitchFallSafe(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		face(p, -35f); // looking 35 degrees up
		h.assertTrue(fire(p, mk1(), 3, true), "Rocket Leap goes off");
		Vec3 v = p.getDeltaMovement();
		Vec3 want = EraOneMk1Moves.leapVelocity(p.getLookAngle(), true);
		h.assertTrue(v.distanceTo(want) < 0.02, "the launch for where it looks, " + v + " vs " + want);
		Vec3 level = EraOneMk1Moves.leapVelocity(new Vec3(1, 0, 0), true);
		Vec3 up = EraOneMk1Moves.leapVelocity(Vec3.directionFromRotation(-35f, -90f), true);
		Vec3 down = EraOneMk1Moves.leapVelocity(Vec3.directionFromRotation(40f, -90f), true);
		h.assertTrue(v.x > 0.3 && Math.abs(v.z) < 0.05, "forward (+X), " + v);
		h.assertTrue(up.y / Math.hypot(up.x, up.z) > level.y / Math.hypot(level.x, level.z) + 0.3, "aimed up = a steeper launch: " + up + " vs " + level);
		h.assertTrue(level.y > 0.2, "a level leap still arcs, " + level);
		h.assertTrue(down.distanceTo(level) < 1.0e-6, "from the ground a downward look leaps level, never into the floor");
		Vec3 old = com.projecthero.mod.hero.power.AbilityHelpers.ballisticLaunch(new Vec3(1, 0.45, 0), EraOneMk1Moves.ROCKET_LEAP_BLOCKS, true);
		h.assertTrue(v.distanceTo(old) > 0.05, "not the old fixed arc any more");
		h.assertTrue(EraOneMk12State.rocketSafe(p), "fall-safe");
		p.fallDistance = 25f;
		h.runAfterDelay(2, () -> {
			h.assertTrue(p.fallDistance == 0f, "fall distance wiped");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_scrap")
	public void mkOneScrapShotgunFiresFivePelletsOfFourAndKnocksBack(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		Spider s = dummy(h, new BlockPos(4, 1, 3));
		face(p, 22f);
		h.assertTrue(fire(p, mk1(), 4, false), "Scrap Shotgun goes off");
		h.assertTrue(EraOneMk1Moves.SCRAP_PELLETS == 5 && EraOneMk1Moves.SCRAP_PELLET_DAMAGE == 4f, "the user's 5 x 4");
		near(h, dealt(s), 20f, "5 x 4 at close range");
		h.assertTrue(s.getDeltaMovement().x > 0.4, "a small mob is knocked back, vx " + s.getDeltaMovement().x);
		h.assertFalse(TonyStark.abilityReady(p, "mark_1", "e1mk1_scrap_shotgun"), "its 5 s cooldown runs");
		leave(h, p);
		h.succeed();
	}

	/** v0.17.7 (user): 10 + burning to everything within 5 blocks; nothing further out; no fire left on the ground. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_nova", timeoutTicks = 60)
	public void mkOneFireNovaBurnsTenWithinFive(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		BlockPos at = h.absolutePos(new BlockPos(1, 1, 1));
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		Spider in = dummy(h, new BlockPos(3, 1, 2));
		Spider edge = dummy(h, new BlockPos(5, 1, 3)); // about 3.6 blocks off
		Spider far = dummy(h, new BlockPos(6, 1, 6)); // over 6 blocks off
		h.assertTrue(fire(p, mk1(), 4, true), "Fire Nova goes off");
		near(h, dealt(in), EraOneMk1Moves.FIRE_NOVA_DAMAGE, "10 close in");
		near(h, dealt(edge), EraOneMk1Moves.FIRE_NOVA_DAMAGE, "10 further out, inside 5");
		h.assertTrue(in.getRemainingFireTicks() > 0 && edge.getRemainingFireTicks() > 0, "and set burning");
		h.assertTrue(dealt(far) < EPS && far.getRemainingFireTicks() <= 0, "nothing past 5 blocks");
		h.assertTrue(p.getHealth() >= p.getMaxHealth() - EPS, "never the player");
		h.runAfterDelay(EraOneMk1Moves.FIRE_NOVA_RING_TICKS + 2, () -> {
			for (int x = 0; x < 8; x++) {
				for (int z = 0; z < 8; z++) {
					h.assertFalse(h.getBlockState(new BlockPos(x, 1, z)).is(Blocks.FIRE), "no fire blocks left at " + x + ", " + z);
				}
			}
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.17.7 (user): the old Brace + projectiles bounce off. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_shell", timeoutTicks = 140)
	public void mkOneIronShellStopsSixtyPercentRootsAndBouncesArrows(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		Spider shooter = dummy(h, new BlockPos(6, 1, 3));
		h.assertTrue(fire(p, mk1(), 5, false), "Iron Shell goes off");
		h.assertTrue(EraOneMk12State.shelled(p), "shell up");
		near(h, IronManComicState.incomingFactor(p, mk1(), h.getLevel().damageSources().generic()), 0.4f, "60% stopped");
		h.assertTrue(p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 1.0, "full knockback resistance");
		h.assertTrue(p.getAttributeValue(Attributes.MOVEMENT_SPEED) < 1.0e-4, "rooted (no walking)");
		h.assertTrue(p.getAttributeValue(Attributes.JUMP_STRENGTH) < 1.0e-4, "rooted (no jumping)");
		p.setDeltaMovement(Vec3.ZERO);
		p.knockback(2.0, 1.0, 0.0);
		h.assertTrue(p.getDeltaMovement().lengthSqr() < 1.0e-6, "no knockback, " + p.getDeltaMovement());
		Arrow arrow = new Arrow(h.getLevel(), p.getX() + 1.2, p.getY() + 1.0, p.getZ(), new ItemStack(Items.ARROW), null);
		arrow.setOwner(shooter);
		arrow.setDeltaMovement(-0.6, 0, 0);
		h.getLevel().addFreshEntity(arrow);
		h.assertTrue(EraOneMk1Moves.bounce(p) == 1, "the arrow bounces off");
		h.assertTrue(arrow.getDeltaMovement().x > 0.2 && arrow.getOwner() == shooter, "turned back the way it came (still the shooter's), "
				+ arrow.getDeltaMovement());
		h.assertTrue(EraOneMk1Moves.bounce(p) == 0, "and is left alone once it is going away");
		h.assertTrue(IronManComicState.incomingFactor(p, mk1(), h.getLevel().damageSources().arrow(arrow, shooter)) == 0f,
				"a projectile never hurts through it");
		h.runAfterDelay(EraOneMk1Moves.IRON_SHELL_TICKS + 2, () -> {
			h.assertFalse(EraOneMk12State.shelled(p), "over after 4 s");
			h.assertTrue(p.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.05, "walking again");
			h.assertTrue(p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) < 1.0, "knockback back");
			near(h, IronManComicState.incomingFactor(p, mk1(), h.getLevel().damageSources().generic()), 1f, "hits land in full again");
			arrow.discard();
			leave(h, p);
			h.succeed();
		});
	}

	// ------------------------------------------------------------------ v0.17.7 (user) round 2: Heat, Scrap Mine, the standing eject

	/** v0.17.7 (user): Scrap Repair is gone -- no kit row, no handler. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_repair_gone")
	public void mkOneScrapRepairIsGone(GameTestHelper h) {
		h.assertTrue(IronManComicKit.byId("e1mk1_scrap_repair") == null, "no Scrap Repair in the kit");
		h.assertFalse(IronManEraOne.has("e1mk1_scrap_repair"), "no Scrap Repair handler");
		IronManComicKit.Move m = IronManComicKit.kit("mark_1").key(5).shift();
		h.assertTrue(m != null && "e1mk1_scrap_mine".equals(m.id()), "Shift+V is the Scrap Mine, got " + (m == null ? null : m.id()));
		h.succeed();
	}

	/** v0.17.7 (user): the heat rules -- step sizes, the bar hidden at 0, the 100% lock and the 50% release. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_heat_rules")
	public void mkOneHeatRulesAndBarHiddenAtZero(GameTestHelper h) {
		h.assertFalse(EraOneMk1Heat.showsBar(0f), "no bar at 0 heat");
		h.assertTrue(EraOneMk1Heat.showsBar(0.5f), "a bar with any heat");
		near(h, EraOneMk1Heat.step(0f, EraOneMk1Heat.FLAME_PER_SECOND, true), EraOneMk1Heat.FLAME_PER_SECOND / 20f, "flame heats per tick");
		near(h, EraOneMk1Heat.step(50f, 0f, true), 50f - EraOneMk1Heat.COOL_PER_SECOND / 20f, "cools per tick");
		near(h, EraOneMk1Heat.step(50f, 0f, false), 50f, "no cooling inside the delay");
		near(h, EraOneMk1Heat.step(99.9f, EraOneMk1Heat.LAVA_PER_SECOND, true), EraOneMk1Heat.MAX, "capped at 100");
		near(h, EraOneMk1Heat.step(0.1f, 0f, true), 0f, "never below 0");
		h.assertFalse(EraOneMk1Heat.cooledEnough(EraOneMk1Heat.RESUME_AT + 1f), "still locked above 50%");
		h.assertTrue(EraOneMk1Heat.cooledEnough(EraOneMk1Heat.RESUME_AT), "free again at 50%");
		h.succeed();
	}

	/** v0.17.7 (user): the flamethrower and fire heat the worn Mk I; at 100% it overheats, the stream cuts out and won't relight. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_heat", timeoutTicks = 60)
	public void mkOneHeatRisesWithFlameAndFireAndOverheats(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		EraOneMk1Heat.setHeatForTests(p, 0f, false);
		h.assertTrue(EraOneMk1Heat.heatingPerSecond(p) == 0f, "nothing heats an idle suit");
		h.assertTrue(edge(p, mk1(), "e1mk1_flamethrower", true), "the stream lights");
		float a = EraOneMk1Heat.heat(p);
		EraOneMk1Heat.tick(p);
		near(h, EraOneMk1Heat.heat(p) - a, EraOneMk1Heat.FLAME_PER_SECOND / 20f, "the flamethrower heats the suit (one tick)");
		edge(p, mk1(), "e1mk1_flamethrower", false);
		// standing in fire (a lit campfire: a loose fire block may not survive on the test floor)
		h.setBlock(new BlockPos(1, 1, 3), Blocks.CAMPFIRE);
		h.assertTrue(EraOneMk1Heat.inFire(p) && Math.abs(EraOneMk1Heat.heatingPerSecond(p) - EraOneMk1Heat.FIRE_PER_SECOND) < EPS,
				"fire heats it, got " + EraOneMk1Heat.heatingPerSecond(p));
		h.setBlock(new BlockPos(1, 1, 3), Blocks.AIR);
		// 100%: overheated, the stream cuts out and refuses to relight
		EraOneMk1Heat.setHeatForTests(p, EraOneMk1Heat.MAX - 0.2f, false);
		h.assertTrue(edge(p, mk1(), "e1mk1_flamethrower", true), "lit just under the top");
		EraOneMk1Heat.tick(p);
		h.assertTrue(EraOneMk1Heat.overheated(p), "overheated at 100%");
		h.runAfterDelay(2, () -> {
			h.assertFalse(EraOneMk12State.flaming(p), "the stream cut out");
			edge(p, mk1(), "e1mk1_flamethrower", false);
			h.assertFalse(edge(p, mk1(), "e1mk1_flamethrower", true), "won't relight while overheated");
			// cooling: still locked above 50%, free at 50%
			EraOneMk1Heat.setHeatForTests(p, 60f, true);
			EraOneMk1Heat.tick(p);
			h.assertTrue(EraOneMk1Heat.overheated(p), "still locked at 60%");
			h.assertTrue(EraOneMk1Heat.heat(p) < 60f, "and cooling");
			EraOneMk1Heat.setHeatForTests(p, EraOneMk1Heat.RESUME_AT + 0.3f, true);
			EraOneMk1Heat.tick(p);
			h.assertFalse(EraOneMk1Heat.overheated(p), "unlocked once cooled to 50%");
			h.assertTrue(edge(p, mk1(), "e1mk1_flamethrower", true), "lights again");
			edge(p, mk1(), "e1mk1_flamethrower", false);
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.17.7 (user): Shift+V Scrap Mine -- arms after 1 s, then a hostile near it sets it off: 12 within 3 blocks, none beyond. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_mine", timeoutTicks = 80)
	public void mkOneScrapMineArmsThenBurstsForTwelve(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		h.assertTrue(fire(p, mk1(), 5, true), "Scrap Mine goes off");
		java.util.List<ScrapMineEntity> mines = ScrapMineEntity.owned(p);
		h.assertTrue(mines.size() == 1, "one mine set, got " + mines.size());
		ScrapMineEntity mine = mines.get(0);
		h.assertTrue(mine.getX() > p.getX() + 0.5, "set down ahead of the feet");
		h.assertFalse(mine.armed(), "not armed straight away");
		// a spider right beside it (inside the trigger) and one past the 3-block burst
		Spider close = dummy(h, new BlockPos(3, 1, 3));
		Spider far = dummy(h, new BlockPos(6, 1, 3));
		h.runAfterDelay(EraOneMk1Moves.SCRAP_MINE_ARM_TICKS - 6, () -> {
			h.assertTrue(mine.isAlive() && dealt(close) < EPS, "nothing goes off before it arms");
		});
		h.runAfterDelay(EraOneMk1Moves.SCRAP_MINE_ARM_TICKS + 6, () -> {
			h.assertFalse(mine.isAlive(), "armed, then set off by the spider beside it");
			near(h, dealt(close), EraOneMk1Moves.SCRAP_MINE_DAMAGE, "12 to the spider in the burst");
			h.assertTrue(dealt(far) < EPS, "nothing past 3 blocks, got " + dealt(far));
			near(h, IronManComicKit.byId("e1mk1_scrap_mine").damage(), EraOneMk1Moves.SCRAP_MINE_DAMAGE, "the kit row's damage");
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.17.7 (user): at most two Scrap Mines out -- a third retires the oldest. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_mine_cap")
	public void mkOneScrapMineKeepsTwoOut(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		for (int i = 0; i < 3; i++) {
			h.assertTrue(edge(p, mk1(), "e1mk1_scrap_mine", true), "mine " + (i + 1));
		}
		h.assertTrue(ScrapMineEntity.owned(p).size() == EraOneMk1Moves.SCRAP_MINE_MAX, "two out, got " + ScrapMineEntity.owned(p).size());
		for (ScrapMineEntity m : ScrapMineEntity.owned(p)) {
			m.discard();
		}
		leave(h, p);
		h.succeed();
	}

	private static StandingSuitEntity ejectStanding(GameTestHelper h, ServerPlayer p, String suit, float integrity) {
		IronManEnergy.setIntegrity(p, suit, integrity);
		net.minecraft.world.entity.Entity e = EraOneEject.ejectSuit(p);
		h.assertTrue(e instanceof StandingSuitEntity, suit + ": the eject leaves a standing suit, got " + e);
		return (StandingSuitEntity) e;
	}

	private static SuitCrateBlockEntity crateNear(GameTestHelper h) {
		for (BlockPos q : BlockPos.betweenClosed(h.absolutePos(new BlockPos(0, 0, 0)), h.absolutePos(new BlockPos(7, 4, 7)))) {
			if (h.getLevel().getBlockEntity(q) instanceof SuitCrateBlockEntity c) {
				return c;
			}
		}
		return null;
	}

	/** v0.17.7 (user): the Mk I's eject leaves the suit standing (not a crate) with its integrity; it stays standing. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_eject_stand", timeoutTicks = 120)
	public void mkOneEjectLeavesTheSuitStanding(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		StandingSuitEntity s = ejectStanding(h, p, "mark_1", 420f);
		h.assertFalse(IronManArmor.wearingAnyIronMan(p), "the suit came off");
		h.assertTrue(EraOneEject.launched(p), "shot out of the back (fall-safe)");
		h.assertTrue(s.stack(1).getItem() instanceof IronManArmorItem a && "mark_1".equals(a.suitId()), "the Mk I stands there");
		near(h, s.integrity(), 420f, "with the suit's integrity");
		h.assertTrue(p.getUUID().equals(s.ownerId()), "owned by the wearer");
		h.assertTrue(EraOneEject.standsAfterEject("mark_1") && !EraOneEject.standsAfterEject("mark_iii"), "only the gated suits stand");
		h.runAfterDelay(80, () -> {
			h.assertTrue(s.isAlive(), "still standing after 4 s");
			h.assertTrue(crateNear(h) == null, "never folded into a crate block");
			h.assertTrue(h.getLevel().getEntitiesOfClass(com.projecthero.mod.ironman.crate.SuitCrateFoldEntity.class, s.getBoundingBox().inflate(8)).isEmpty(),
					"no folding crate suit");
			s.discard();
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.17.7 (user): iron repairs the standing suit -- ingot +150, block +1350 (capped), refused at full; one item a click. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_stand_repair")
	public void mkOneIronRepairsTheStandingSuit(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		StandingSuitEntity s = ejectStanding(h, p, "mark_1", 300f);
		p.teleportTo(s.getX() - 1.5, s.getY(), s.getZ());
		ItemStack ingots = new ItemStack(Items.IRON_INGOT, 3);
		h.assertTrue(s.use(p, ingots, false), "an ingot repairs it");
		near(h, s.integrity(), 300f + StandingSuitEntity.INGOT_REPAIR, "+150");
		h.assertTrue(ingots.getCount() == 2, "one ingot used");
		ItemStack block = new ItemStack(Items.IRON_BLOCK, 2);
		h.assertTrue(s.use(p, block, false), "an iron block repairs more");
		float max = IronManEnergy.maxIntegrity("mark_1");
		near(h, s.integrity(), max, "capped at the suit's max");
		h.assertFalse(s.use(p, block, false), "refused when full");
		h.assertTrue(block.getCount() == 1, "the block is kept when refused");
		for (int i = 0; i < 4; i++) {
			near(h, IronManEnergy.stackIntegrity(s.stack(i), "mark_1"), max, "piece " + i + " stamped");
		}
		s.discard();
		leave(h, p);
		h.succeed();
	}

	/** v0.17.7 (user): right-click (empty hand) climbs in over 10 s; then the suit is worn again with the stand's integrity. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_stand_enter", timeoutTicks = 280)
	public void mkOneClimbingInTakesTenSeconds(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		StandingSuitEntity s = ejectStanding(h, p, "mark_1", 500f);
		p.teleportTo(s.getX() - 1.5, s.getY(), s.getZ());
		h.assertTrue(s.use(p, ItemStack.EMPTY, false), "an empty-hand right-click starts the climb in");
		h.assertTrue(s.enteredBy(p) && p.getVehicle() == s, "held at the suit while the panels open");
		h.assertFalse(s.use(p, ItemStack.EMPTY, false), "a second start is refused");
		near(h, StandingSuitEntity.openAt(0, StandingSuitEntity.OPEN_SWING_TICKS), 1f, "helmet panel open first");
		near(h, StandingSuitEntity.openAt(3, StandingSuitEntity.OPEN_SWING_TICKS), 0f, "boots panel still shut then");
		h.assertTrue(StandingSuitEntity.ENTRY_TICKS == 200, "the whole climb in is 10 s");
		h.runAfterDelay(StandingSuitEntity.ENTRY_TICKS / 2, () -> {
			h.assertTrue(s.isAlive() && !IronManArmor.wearingAnyIronMan(p), "not suited at 5 s");
		});
		h.runAfterDelay(StandingSuitEntity.ENTRY_TICKS + 6, () -> {
			h.assertFalse(s.isAlive(), "the standing suit is gone");
			h.assertTrue(IronManArmor.wearingFullSuit(p, "mark_1"), "wearing the Mk I again");
			near(h, IronManEnergy.integrity(p, "mark_1"), 500f, "with the stand's integrity");
			h.assertFalse(p.isPassenger(), "off the stand");
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.17.7 (user): sneak + right-click packs it into a Suit Crate item (no copy left behind); a stranger can't climb in. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_stand_pack")
	public void mkOneStandingSuitPacksAndIsOwnersOnly(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		StandingSuitEntity s = ejectStanding(h, p, "mark_1", 650f);
		ServerPlayer other = h.makeMockServerPlayerInLevel();
		TonyStark.grant(other);
		other.teleportTo(s.getX() + 1.0, s.getY(), s.getZ());
		h.assertFalse(s.use(other, ItemStack.EMPTY, false), "a stranger can't climb in");
		h.assertFalse(s.use(other, ItemStack.EMPTY, true), "nor pack it");
		p.teleportTo(s.getX() - 1.5, s.getY(), s.getZ());
		p.getInventory().clearContent();
		h.assertTrue(s.use(p, ItemStack.EMPTY, true), "the owner packs it");
		h.assertFalse(s.isAlive(), "gone from the world");
		ItemStack crate = ItemStack.EMPTY;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			if (p.getInventory().getItem(i).is(IronManItems.SUIT_CRATE)) {
				crate = p.getInventory().getItem(i);
			}
		}
		h.assertTrue(!crate.isEmpty() && SuitCrateItem.mask(crate) == 15, "a Suit Crate with all four pieces");
		near(h, IronManEnergy.stackIntegrity(SuitCrateItem.pieces(crate)[1], "mark_1"), 650f, "keeping the integrity");
		h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class, s.getBoundingBox().inflate(4)).isEmpty(), "nothing dropped (no copy)");
		leave(h, other);
		leave(h, p);
		h.succeed();
	}

	/** v0.17.7 (user): the Mk II gets the same standing eject -- its own pieces on the stand, and it climbs back in. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_stand_mk2", timeoutTicks = 60)
	public void mkTwoEjectLeavesTheSuitStandingToo(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		StandingSuitEntity s = ejectStanding(h, p, "mark_1_v2", 600f);
		h.assertTrue(s.stack(0).getItem() instanceof IronManArmorItem a && "mark_1_v2".equals(a.suitId()), "the Mk II stands there");
		near(h, s.integrity(), 600f, "with the Mk II's integrity");
		p.teleportTo(s.getX() - 1.5, s.getY(), s.getZ());
		ItemStack ingot = new ItemStack(Items.IRON_INGOT);
		h.assertTrue(s.use(p, ingot, false), "iron repairs the Mk II too");
		near(h, s.integrity(), 600f + StandingSuitEntity.INGOT_REPAIR, "+150");
		h.assertTrue(s.use(p, ItemStack.EMPTY, false), "climbing in");
		s.setEntryTickForTests(StandingSuitEntity.ENTRY_TICKS - 1);
		h.runAfterDelay(4, () -> {
			h.assertFalse(s.isAlive(), "the stand is gone");
			h.assertTrue(IronManArmor.wearingFullSuit(p, "mark_1_v2"), "wearing the Mk II again");
			near(h, IronManEnergy.integrity(p, "mark_1_v2"), 600f + StandingSuitEntity.INGOT_REPAIR, "with the repaired integrity");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_smoke", timeoutTicks = 60)
	public void mkOneSmokeScreenMakesMobsLoseYou(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		Spider in = dummy(h, new BlockPos(3, 1, 3));
		Spider out = dummy(h, new BlockPos(13, 1, 3));
		in.setTarget(p);
		out.setTarget(p);
		fire(p, mk1(), 6, false); // C tapped (pressed and let go at once)
		h.assertFalse(TonyStark.abilityReady(p, "mark_1", EraOneMk1Moves.SMOKE_ID), "the Smoke Screen went off (its cooldown runs)");
		h.assertFalse(EraOneMk12State.overloadArmed(p), "a tap is never the overload");
		h.assertTrue(in.getTarget() == null && out.getTarget() == null, "everything near drops you");
		h.runAfterDelay(3, () -> {
			h.assertTrue(in.hasEffect(MobEffects.BLINDNESS), "blinded inside the cloud");
			out.setTarget(p);
		});
		h.runAfterDelay(5, () -> {
			h.assertTrue(out.getTarget() == null, "standing in your smoke: no mob within 16 keeps you");
			leave(h, p);
			h.succeed();
		});
	}

	/**
	 * v0.17.7 (user): tap C = Smoke Screen, hold C 1 s = Reactor Overload -- never both. Held, the overload goes off at the 1 s mark
	 * (still held) and letting go after it does nothing more; each keeps its own cooldown and energy.
	 */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_c_key", timeoutTicks = 80)
	public void mkOneTapCIsSmokeHoldCIsOverload(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		float e0 = IronManEnergy.energy(p, "mark_1");
		h.assertFalse(edge(p, mk1(), EraOneMk1Moves.SMOKE_ID, true), "the press only marks the time");
		h.assertTrue(EraOneMk1Moves.cHeld(p), "C is down");
		h.runAfterDelay(EraOneMk1Moves.OVERLOAD_HOLD_TICKS - 6, () -> h.assertFalse(EraOneMk12State.overloadArmed(p), "not yet at 0.7 s"));
		h.runAfterDelay(EraOneMk1Moves.OVERLOAD_HOLD_TICKS + 3, () -> {
			h.assertTrue(EraOneMk12State.overloadArmed(p), "held 1 s: the overload goes off while still held");
			near(h, IronManEnergy.energy(p, "mark_1"), e0 - EraOneMk1Moves.OVERLOAD_ENERGY, "it paid its 50");
			edge(p, mk1(), EraOneMk1Moves.SMOKE_ID, false);
			h.assertTrue(TonyStark.abilityReady(p, "mark_1", EraOneMk1Moves.SMOKE_ID), "letting go after the hold is not a Smoke Screen");
			h.assertFalse(TonyStark.abilityReady(p, "mark_1", EraOneMk1Moves.OVERLOAD_ID), "the overload's 20 s cooldown runs");
			float e1 = IronManEnergy.energy(p, "mark_1");
			// a tap (under 1 s) is the Smoke Screen, even with the overload cooling down
			h.assertTrue(EraOneMk1Moves.cKeyForTests(p, mk1(), 5), "a tap is the Smoke Screen");
			h.assertFalse(TonyStark.abilityReady(p, "mark_1", EraOneMk1Moves.SMOKE_ID), "its 14 s cooldown runs");
			near(h, IronManEnergy.energy(p, "mark_1"), e1 - EraOneMk1Moves.SMOKE_ENERGY, "it paid its 15");
			// another hold is refused by the overload's own cooldown (and does not smoke instead)
			h.assertFalse(EraOneMk1Moves.cKeyForTests(p, mk1(), 25), "the overload is cooling down");
			h.assertTrue(EraOneMk1Moves.SMOKE_COOLDOWN_TICKS == 280 && EraOneMk1Moves.OVERLOAD_COOLDOWN_TICKS == 400, "14 s / 20 s");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_overload1", timeoutTicks = 60)
	public void mkOneReactorOverloadDoublesTheNextHitOrTheFlame(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		Spider s = dummy(h, new BlockPos(3, 1, 3));
		face(p, 30f);
		h.assertTrue(EraOneMk1Moves.cKeyForTests(p, mk1(), EraOneMk1Moves.OVERLOAD_HOLD_TICKS + 2), "Reactor Overload goes off (C held)");
		h.assertTrue(EraOneMk12State.overloadArmed(p), "armed");
		h.assertTrue(fire(p, mk1(), 1, false), "Iron Fist");
		near(h, dealt(s), EraOneMk1Moves.IRON_FIST_DAMAGE * 2f, "the next hit lands x2 (12 x 2)");
		h.assertFalse(EraOneMk12State.overloadArmed(p), "spent");
		// re-armed (straight to the handler, past its cooldown): the flamethrower takes it as 3 s of double flame
		EraOneMk1Moves.armOverloadForTests(p, mk1());
		s.discard();
		Spider s2 = dummy(h, new BlockPos(4, 1, 3));
		face(p, 15f);
		edge(p, mk1(), "e1mk1_flamethrower", true);
		h.runAfterDelay(2, () -> {
			float d = dealt(s2);
			// (the burning it lit may add its 1 on the next tick: the reissued x2 hit leaves no hit cooldown behind)
			h.assertTrue(d >= 4f - EPS && d <= 5f + EPS, "the first flame hit doubled (2 x 2), got " + d);
			h.assertFalse(EraOneMk12State.overloadArmed(p), "the flame spent it");
			edge(p, mk1(), "e1mk1_flamethrower", false);
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.17.7 (user) passives: fire and lava do not hurt the full Mk I, and it is hard to knock back. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_passives")
	public void mkOneIsFireProofAndHeavy(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		h.assertTrue(IronManSuits.MARK_1.fireImmune(), "fire-proof suit");
		h.assertTrue(IronManDamage.fireProof(p, IronManSuits.MARK_1, p.damageSources().lava()), "lava does nothing (full suit)");
		h.assertTrue(IronManDamage.fireProof(p, IronManSuits.MARK_1, p.damageSources().inFire()), "fire does nothing");
		h.assertFalse(IronManDamage.fireProof(p, IronManSuits.MARK_1, p.damageSources().generic()), "an ordinary hit is not stopped");
		p.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
		h.assertFalse(IronManDamage.fireProof(p, IronManSuits.MARK_1, p.damageSources().lava()), "only with the whole suit on");
		h.assertTrue(EraOneMk1Moves.KNOCKBACK_RESISTANCE >= 0.5, "high knockback resistance");
		h.assertTrue(IronManSuits.MARK_1.walkSpeedBonus() == -0.10 && IronManSuits.MARK_1.strengthBonus() == 8f, "walks 10% slower, melee +8");
		leave(h, p);
		h.succeed();
	}

	// ================================================================== MK II

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_repulsor")
	public void mkTwoRepulsorHitsTwelve(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		Spider s = dummy(h, new BlockPos(6, 1, 3));
		face(p, 12f);
		h.assertTrue(fire(p, mk2(), 1, false), "Repulsor goes off");
		near(h, dealt(s), 12f, "Repulsor damage");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_charged", timeoutTicks = 100)
	public void mkTwoChargedRepulsorHitsTwentySixAfterASecond(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		Spider s = dummy(h, new BlockPos(6, 1, 3));
		face(p, 12f);
		h.assertTrue(edge(p, mk2(), "e1mk2_charged_repulsor", true), "the press commits the charge");
		h.runAfterDelay(EraOneMk12State.CHARGE_TICKS + 2, () -> {
			h.assertTrue(dealt(s) < EPS, "nothing lands while it charges");
			edge(p, mk2(), "e1mk2_charged_repulsor", false);
			near(h, dealt(s), 26f, "a full Charged Repulsor");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_uppercut")
	public void mkTwoGoldUppercutHitsFourteenAndLaunchesUp(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		Spider s = dummy(h, new BlockPos(3, 1, 3));
		face(p, 30f);
		h.assertTrue(fire(p, mk2(), 2, false), "Gold Uppercut goes off");
		near(h, dealt(s), 14f, "Uppercut damage");
		h.assertTrue(s.getDeltaMovement().y >= 1.0, "launched up, vy " + s.getDeltaMovement().y);
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_pound", timeoutTicks = 60)
	public void mkTwoGroundPoundFromTheAirHitsSixteenInFourFallSafe(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		Spider s = dummy(h, new BlockPos(3, 1, 3));
		Spider far = dummy(h, new BlockPos(10, 1, 3));
		h.assertFalse(fire(p, mk2(), 2, true), "refused on the ground");
		h.assertTrue(TonyStark.abilityReady(p, "mark_1_v2", "e1mk2_ground_pound"), "a refusal costs no cooldown");
		BlockPos air = h.absolutePos(new BlockPos(1, 5, 3));
		p.teleportTo(air.getX() + 0.5, air.getY(), air.getZ() + 0.5);
		p.setOnGround(false);
		h.assertTrue(fire(p, mk2(), 2, true), "from the air it goes off");
		h.assertTrue(EraOneMk12State.pounding(p) && p.getDeltaMovement().y < -1.5, "driving down");
		p.fallDistance = 30f;
		h.runAfterDelay(2, () -> {
			h.assertTrue(p.fallDistance == 0f, "fall-safe on the way down");
			BlockPos floor = h.absolutePos(new BlockPos(1, 0, 3)); // the floor under the empty structure
			p.teleportTo(floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5);
		});
		h.runAfterDelay(5, () -> {
			h.assertFalse(EraOneMk12State.pounding(p), "landed");
			near(h, dealt(s), 16f, "16 within 4 blocks");
			h.assertTrue(dealt(far) < EPS, "nothing 9 blocks out");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_hover", timeoutTicks = 160)
	public void mkTwoBootHoverLastsFiveSeconds(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		h.assertTrue(fire(p, mk2(), 3, false), "Boot Hover goes off");
		h.assertTrue(IronManFlight.isFlying(p) && EraOneMk12State.hovering(p), "airborne on the boot jets");
		p.setOnGround(false); // the hop took it off the floor (a mock player has no physics; touching down ends a flight)
		h.runAfterDelay(EraOneMk12State.HOVER_TICKS - 10, () -> {
			h.assertTrue(IronManFlight.isFlying(p), "still up at 4.5 s");
			p.fallDistance = 10f;
		});
		h.runAfterDelay(EraOneMk12State.HOVER_TICKS - 8, () -> h.assertTrue(p.fallDistance == 0f, "fall-safe while hovering"));
		h.runAfterDelay(EraOneMk12State.HOVER_TICKS + 3, () -> {
			h.assertFalse(IronManFlight.isFlying(p), "the jets cut out after 5 s");
			h.assertFalse(EraOneMk12State.hovering(p), "hover over");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_jetdash")
	public void mkTwoJetDashHitsFourteen(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		Spider s = dummy(h, new BlockPos(3, 1, 3));
		h.assertTrue(fire(p, mk2(), 3, true), "Jet Dash goes off");
		h.assertTrue(IronManDash.dashing(p) && p.getDeltaMovement().x > 0.5, "dashing forward");
		IronManDash.tick(p); // the suit ticker drives the dash
		near(h, dealt(s), 14f, "14 to what it passes");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_glare", timeoutTicks = 120)
	public void mkTwoGoldenGlareBlindsATwelveBlockConeForFourSeconds(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		Spider s = dummy(h, new BlockPos(6, 1, 3));
		Spider behind = dummy(h, new BlockPos(0, 1, 6));
		face(p, 10f);
		s.setTarget(p);
		h.assertTrue(fire(p, mk2(), 4, false), "Golden Glare goes off");
		MobEffectInstance blind = s.getEffect(MobEffects.BLINDNESS);
		h.assertTrue(blind != null && blind.getDuration() >= EraOneMk12State.GLARE_TICKS - 2, "blinded 4 s");
		h.assertTrue(s.getTarget() == null && EraOneMk12State.glared(p, s), "it loses you");
		h.assertFalse(behind.hasEffect(MobEffects.BLINDNESS), "nothing outside the cone");
		s.setTarget(p);
		h.runAfterDelay(2, () -> h.assertTrue(s.getTarget() == null, "still dazzled: it cannot pick you again"));
		h.runAfterDelay(EraOneMk12State.GLARE_TICKS + 3, () -> {
			h.assertFalse(EraOneMk12State.glared(p, s), "over after 4 s");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_skates", timeoutTicks = 220)
	public void mkTwoJetSkatesGlideFastForEightSeconds(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		double step = p.getAttributeValue(Attributes.STEP_HEIGHT);
		h.assertTrue(fire(p, mk2(), 4, true), "Jet Skates go off");
		MobEffectInstance speed = p.getEffect(MobEffects.MOVEMENT_SPEED);
		h.assertTrue(speed != null && speed.getAmplifier() == EraOneMk2Moves.SKATES_SPEED_AMP
				&& speed.getDuration() >= EraOneMk12State.SKATES_TICKS - 2, "Speed IV for 8 s");
		h.assertTrue(EraOneMk12State.skating(p) && p.getAttributeValue(Attributes.STEP_HEIGHT) >= 1.0, "steps up full blocks");
		h.runAfterDelay(EraOneMk12State.SKATES_TICKS + 3, () -> {
			h.assertFalse(EraOneMk12State.skating(p), "over after 8 s");
			near(h, (float) p.getAttributeValue(Attributes.STEP_HEIGHT), (float) step, "step height back");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_pull")
	public void mkTwoMagneticPullYanksMobsAndItemsInFourteen(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		Spider s = dummy(h, new BlockPos(11, 1, 3));
		Spider far = dummy(h, new BlockPos(17, 1, 3));
		BlockPos ip = h.absolutePos(new BlockPos(7, 1, 3));
		ItemEntity item = new ItemEntity(h.getLevel(), ip.getX() + 0.5, ip.getY(), ip.getZ() + 0.5, new ItemStack(Items.IRON_INGOT));
		item.setDeltaMovement(Vec3.ZERO);
		h.getLevel().addFreshEntity(item);
		h.assertTrue(fire(p, mk2(), 5, false), "Magnetic Pull goes off");
		h.assertTrue(s.getDeltaMovement().x < -1.0, "the spider 10 blocks out is yanked in, vx " + s.getDeltaMovement().x);
		h.assertTrue(far.getDeltaMovement().lengthSqr() < 0.1, "nothing 16 blocks out");
		h.assertTrue(item.getDeltaMovement().x < -0.3, "loose items too");
		h.assertTrue(dealt(s) < EPS, "no damage");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_shield", timeoutTicks = 140)
	public void mkTwoMagneticShieldTurnsBackProjectilesForFiveSeconds(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		Spider shooter = dummy(h, new BlockPos(6, 1, 3));
		h.assertTrue(fire(p, mk2(), 5, true), "Magnetic Shield goes off");
		h.assertTrue(EraOneMk12State.magnetShield(p), "up");
		Arrow arrow = new Arrow(h.getLevel(), p.getX() + 2.5, p.getY() + 1.0, p.getZ(), new ItemStack(Items.ARROW), null);
		arrow.setOwner(shooter);
		arrow.setDeltaMovement(-0.2, 0, 0);
		h.getLevel().addFreshEntity(arrow);
		Vec3 c = p.position().add(0, p.getBbHeight() * 0.5, 0);
		h.assertTrue(EraOneMk2Moves.deflect(p, c) == 1, "the arrow is caught");
		h.assertTrue(arrow.getDeltaMovement().x > 0.3 && arrow.getOwner() == p, "and turned back (now yours), " + arrow.getDeltaMovement());
		float f = IronManComicState.incomingFactor(p, mk2(), h.getLevel().damageSources().arrow(arrow, shooter));
		h.assertTrue(f == 0f, "a projectile never hurts through it");
		near(h, IronManComicState.incomingFactor(p, mk2(), h.getLevel().damageSources().generic()), 1f, "other hits are not stopped");
		h.runAfterDelay(EraOneMk12State.SHIELD_TICKS + 3, () -> {
			h.assertFalse(EraOneMk12State.magnetShield(p), "down after 5 s");
			arrow.discard();
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_overload2", timeoutTicks = 260)
	public void mkTwoReactorOverloadDoublesTheNextHitAndFades(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		Spider s = dummy(h, new BlockPos(6, 1, 3));
		face(p, 12f);
		h.assertTrue(fire(p, mk2(), 6, false), "Reactor Overload goes off");
		h.assertTrue(fire(p, mk2(), 1, false), "Repulsor");
		near(h, dealt(s), 24f, "the next hit lands x2 (12 x 2)");
		h.assertFalse(EraOneMk12State.overloadArmed(p), "spent");
		// armed but unused: it fades after 10 s
		edge(p, mk2(), "e1mk2_reactor_overload", true);
		h.runAfterDelay(EraOneMk12State.OVERLOAD_ARMED_TICKS + 3, () -> {
			h.assertFalse(EraOneMk12State.overloadArmed(p), "faded after 10 s");
			leave(h, p);
			h.succeed();
		});
	}
}
