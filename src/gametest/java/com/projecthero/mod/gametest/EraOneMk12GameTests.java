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
import com.projecthero.mod.ironman.ability.era1.EraOneMk1Smoke;
import com.projecthero.mod.ironman.ability.era1.EraOneMk12State;
import com.projecthero.mod.ironman.crate.StandingSuitEntity;
import com.projecthero.mod.ironman.crate.SuitCrateBlockEntity;
import com.projecthero.mod.ironman.entity.ScrapMineEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.SuitCrateItem;
import com.projecthero.mod.ironman.ability.era1.EraOneMk1Moves;
import com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves;
import com.projecthero.mod.ironman.ability.era1.EraOneMk2State;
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

	/** v0.17.7 (user): the forearm rocket flies straight -- 16 to what it hits (round 3, was 14), 8 to everything within 3 blocks of the blast. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_arm_rocket", timeoutTicks = 100)
	public void mkOneArmRocketHitsSixteenAndSplashesEight(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		Spider target = dummy(h, new BlockPos(4, 1, 3));
		Spider close = dummy(h, new BlockPos(4, 1, 5)); // 2 blocks to the side of the target
		Spider far = dummy(h, new BlockPos(6, 1, 6)); // over 3 blocks from the blast
		face(p, 15f);
		h.assertTrue(fire(p, mk1(), 2, true), "Arm Rocket fires");
		h.assertFalse(TonyStark.abilityReady(p, "mark_1", "e1mk1_arm_rocket"), "its 6 s cooldown runs");
		h.runAfterDelay(15, () -> {
			near(h, dealt(target), EraOneMk1Moves.ARM_ROCKET_DAMAGE, "16 to what it hits");
			h.assertTrue(EraOneMk1Moves.ARM_ROCKET_DAMAGE == 16f, "Arm Rocket is 16");
			near(h, dealt(close), EraOneMk1Moves.ARM_ROCKET_SPLASH_DAMAGE, "8 to a mob 2 blocks from the blast");
			h.assertTrue(dealt(far) < EPS, "nothing past 3 blocks, took " + dealt(far));
			h.assertTrue(p.getHealth() >= p.getMaxHealth() - EPS, "never the player");
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.17.7 round 4 (user: "make the rocket destroy blocks"): with mob griefing on, the Arm Rocket blasts a dirt wall open. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_arm_rocket_grief", timeoutTicks = 60)
	public void mkOneArmRocketBreaksBlocksWithMobGriefing(GameTestHelper h) {
		armRocketAtWall(h, true);
	}

	/** ... and with the {@code mobGriefing} gamerule off it breaks nothing. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_arm_rocket_nogrief", timeoutTicks = 60)
	public void mkOneArmRocketKeepsBlocksWithoutMobGriefing(GameTestHelper h) {
		armRocketAtWall(h, false);
	}

	private static void armRocketAtWall(GameTestHelper h, boolean grief) {
		net.minecraft.world.level.GameRules.BooleanValue rule = h.getLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING);
		boolean was = rule.get();
		rule.set(grief, h.getLevel().getServer());
		ServerPlayer p = tony(h, "mark_1");
		for (int y = 1; y <= 4; y++) {
			for (int z = 1; z <= 5; z++) {
				h.setBlock(new BlockPos(5, y, z), Blocks.DIRT);
			}
		}
		face(p, 0f);
		h.assertTrue(fire(p, mk1(), 2, true), "Arm Rocket fires");
		h.runAfterDelay(15, () -> {
			int gone = 0;
			for (int y = 1; y <= 4; y++) {
				for (int z = 1; z <= 5; z++) {
					if (h.getBlockState(new BlockPos(5, y, z)).isAir()) {
						gone++;
					}
				}
			}
			rule.set(was, h.getLevel().getServer());
			if (grief) {
				h.assertTrue(gone >= 3, "the blast breaks the wall (power "
						+ com.projecthero.mod.ironman.entity.IronManMissileEntity.EXACT_BLOCK_POWER + "), broke " + gone);
			} else {
				h.assertTrue(gone == 0, "mobGriefing off: no block broken, broke " + gone);
			}
			h.assertTrue(p.getHealth() >= p.getMaxHealth() - EPS, "the block blast never hurts the player");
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

	/** v0.17.7 (user) round 3: 20 + 10 s burning to everything within 5 blocks; nothing further out; no fire left on the ground. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_nova", timeoutTicks = 60)
	public void mkOneFireNovaBurnsTwentyWithinFiveForTenSeconds(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		BlockPos at = h.absolutePos(new BlockPos(1, 1, 1));
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		Spider in = dummy(h, new BlockPos(3, 1, 2));
		Spider edge = dummy(h, new BlockPos(5, 1, 3)); // about 3.6 blocks off
		Spider far = dummy(h, new BlockPos(6, 1, 6)); // over 6 blocks off
		h.assertTrue(fire(p, mk1(), 4, true), "Fire Nova goes off");
		near(h, dealt(in), EraOneMk1Moves.FIRE_NOVA_DAMAGE, "20 close in");
		h.assertTrue(EraOneMk1Moves.FIRE_NOVA_DAMAGE == 20f && EraOneMk1Moves.FIRE_NOVA_FIRE_TICKS == 200, "Fire Nova 20, 10 s burning");
		near(h, dealt(edge), EraOneMk1Moves.FIRE_NOVA_DAMAGE, "20 further out, inside 5");
		h.assertTrue(in.getRemainingFireTicks() >= EraOneMk1Moves.FIRE_NOVA_FIRE_TICKS - 2 && edge.getRemainingFireTicks() >= EraOneMk1Moves.FIRE_NOVA_FIRE_TICKS - 2,
				"and set burning for 10 s, got " + in.getRemainingFireTicks());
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

	/** v0.17.7 (user): iron repairs the standing suit -- ingot +400, block +3600 (capped; v0.17.7 was +150 / +1350), refused at full; one item a click. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_stand_repair")
	public void mkOneIronRepairsTheStandingSuit(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		StandingSuitEntity s = ejectStanding(h, p, "mark_1", 300f);
		p.teleportTo(s.getX() - 1.5, s.getY(), s.getZ());
		ItemStack ingots = new ItemStack(Items.IRON_INGOT, 3);
		h.assertTrue(s.use(p, ingots, false), "an ingot repairs it");
		near(h, s.integrity(), 300f + StandingSuitEntity.INGOT_REPAIR, "+100");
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
		// v0.17.7 round 3 (user: "remove climb percent for mark 1 and mark 2 suit entry"): no "Climbing in: x%" readout
		net.minecraft.locale.Language lang = net.minecraft.locale.Language.getInstance();
		h.assertTrue(!lang.has("message.projecthero.ironman.standing_suit.entering")
				|| !lang.has("message.projecthero.ironman.standing_suit.progress"), "the climb-in percent readout is gone");
		h.runAfterDelay(StandingSuitEntity.ENTRY_TICKS / 2, () -> {
			h.assertTrue(s.isAlive() && !IronManArmor.wearingAnyIronMan(p), "not suited at 5 s");
		});
		h.runAfterDelay(StandingSuitEntity.ENTRY_TICKS + 6 + StandingSuitEntity.HANDOVER_TICKS, () -> {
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
		StandingSuitEntity s = ejectStanding(h, p, "mark_1", 450f); // v0.17.7: the Mk I pool is 600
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
		near(h, IronManEnergy.stackIntegrity(SuitCrateItem.pieces(crate)[1], "mark_1"), 450f, "keeping the integrity");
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
		near(h, s.integrity(), 600f + StandingSuitEntity.INGOT_REPAIR, "+100");
		h.assertTrue(s.use(p, ItemStack.EMPTY, false), "climbing in");
		s.setEntryTickForTests(StandingSuitEntity.ENTRY_TICKS - 1);
		h.runAfterDelay(4 + StandingSuitEntity.HANDOVER_TICKS, () -> {
			h.assertFalse(s.isAlive(), "the stand is gone");
			h.assertTrue(IronManArmor.wearingFullSuit(p, "mark_1_v2"), "wearing the Mk II again");
			near(h, IronManEnergy.integrity(p, "mark_1_v2"), 600f + StandingSuitEntity.INGOT_REPAIR, "with the repaired integrity");
			leave(h, p);
			h.succeed();
		});
	}

	/**
	 * v0.17.7 (user: right after the climb in the wearer showed WITHOUT armour for a frame or two): the hand-over is seamless --
	 * the armour is on the wearer the same tick the climb in ends while the stand is still there (handed over: drawn on the client
	 * until the worn armour has synced, unusable, never saved), and it goes only {@link StandingSuitEntity#HANDOVER_TICKS} later,
	 * so its removal always reaches the client after the equipped armour. Nothing can be packed or dropped from it meanwhile.
	 */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_stand_handover", timeoutTicks = 60)
	public void climbInHandsTheSuitOverBeforeTheStandGoes(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		StandingSuitEntity s = ejectStanding(h, p, "mark_1", 550f); // v0.17.7: the Mk I pool is 600
		p.teleportTo(s.getX() - 1.5, s.getY(), s.getZ());
		p.getInventory().clearContent();
		h.assertTrue(s.use(p, ItemStack.EMPTY, false), "climbing in");
		h.assertFalse(s.handedOver(), "not handed over while climbing in");
		s.setEntryTickForTests(StandingSuitEntity.ENTRY_TICKS - 1);
		h.runAfterDelay(2, () -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, "mark_1"), "the suit is on the wearer");
			h.assertTrue(s.isAlive() && s.handedOver(), "and the stand is still there (handed over), so one suit always shows");
			h.assertFalse(s.isPickable(), "it can't be aimed at any more");
			h.assertFalse(s.shouldBeSaved(), "nor saved (no copy after a reload)");
			h.assertFalse(s.use(p, ItemStack.EMPTY, true), "nor packed (no dupe)");
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				h.assertFalse(p.getInventory().getItem(i).is(IronManItems.SUIT_CRATE), "no Suit Crate copy");
			}
		});
		h.runAfterDelay(2 + StandingSuitEntity.HANDOVER_TICKS + 2, () -> {
			h.assertFalse(s.isAlive(), "then the stand goes");
			h.assertTrue(IronManArmor.wearingFullSuit(p, "mark_1"), "still suited");
			h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(6)).isEmpty(), "nothing dropped (no copy)");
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
			// the reactor's own 1/s regen may tick once inside the hold window (it did on CI-like loaded runs): allow one step
			float paid = e0 - IronManEnergy.energy(p, "mark_1");
			h.assertTrue(paid > EraOneMk1Moves.OVERLOAD_ENERGY - IronManSuits.MARK_1.energyRegenPerSecond() - EPS
					&& paid < EraOneMk1Moves.OVERLOAD_ENERGY + EPS, "it paid its 50, got " + paid);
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
		h.assertTrue(IronManSuits.MARK_1.walkSpeedBonus() == -0.10 && IronManSuits.MARK_1.strengthBonus() == 6f, "walks 10% slower, melee 6 (v0.17.7 user)");
		leave(h, p);
		h.succeed();
	}

	// ================================================================== MK II
	// v0.17.7 (user) moveset: R Repulsor / Charged Repulsor, G Golden Uppercut / Skate Charge, X Jet Skates / Boot Jets, Z Chest
	// Searchlight / Image Reproducer, V Magnetic Pull / Reverse Magnetism, C tap Ground Pound / hold Reactor Overload

	/** Clear one of the Mk II's cooldowns. */
	private static void clearCooldown(ServerPlayer p, String key) {
		var c = TonyStark.state(p).copy();
		c.abilityReadyAt.remove("mark_1_v2/" + key);
		p.setAttached(com.projecthero.mod.attachment.ModAttachments.TONY_STARK_STATE, c);
	}

	/** A still 200 HP mob of {@code type} (no AI) at {@code rel}. */
	private static <T extends net.minecraft.world.entity.Mob> T dummyOf(GameTestHelper h, EntityType<T> type, BlockPos rel) {
		T m = h.spawn(type, rel);
		m.setNoAi(true);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
		m.setHealth(HP);
		m.setPersistenceRequired();
		return m;
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_repulsor")
	public void mkTwoRepulsorHitsTwelve(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		Spider s = dummy(h, new BlockPos(6, 1, 3));
		face(p, 12f);
		h.assertTrue(fire(p, mk2(), 1, false), "Repulsor goes off");
		near(h, dealt(s), EraOneMk2Moves.REPULSOR_DAMAGE, "Repulsor damage");
		near(h, IronManComicKit.energyCost("e1mk2_repulsor"), 8f, "8 energy");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_charged", timeoutTicks = 100)
	public void mkTwoChargedRepulsorHitsTwiceTwelvePlusTwelveAfterASecond(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		Spider s = dummy(h, new BlockPos(6, 1, 3));
		face(p, 12f);
		h.assertTrue(edge(p, mk2(), "e1mk2_charged_repulsor", true), "the press commits the charge");
		h.assertTrue(EraOneMk2State.charging(p), "charging");
		h.runAfterDelay(EraOneMk2Moves.CHARGE_TICKS + 2, () -> {
			h.assertTrue(dealt(s) < EPS, "nothing lands while it charges");
			edge(p, mk2(), "e1mk2_charged_repulsor", false);
			// v0.17.7 (user): two hits -- 12 from the right palm now, 12 from the left a few ticks later (24 in all)
			near(h, dealt(s), 12f, "the first hit of a full Charged Repulsor");
			h.assertFalse(EraOneMk2State.charging(p), "spent");
			h.runAfterDelay(EraOneMk2Moves.CHARGED_SECOND_DELAY_TICKS + 2, () -> {
				near(h, dealt(s), 24f, "the second hit lands: 12 + 12");
				leave(h, p);
				h.succeed();
			});
		});
	}

	/** v0.17.7 (user): the charged bolt pierces one enemy -- the first two on the line are hit, the third is not. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_charged_pierce")
	public void mkTwoChargedRepulsorPiercesOneEnemyHittingTwo(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		var a = dummyOf(h, EntityType.SILVERFISH, new BlockPos(2, 1, 3));
		var b = dummyOf(h, EntityType.SILVERFISH, new BlockPos(4, 1, 3));
		var c = dummyOf(h, EntityType.SILVERFISH, new BlockPos(6, 1, 3));
		Vec3 from = new Vec3(p.getX(), a.getY() + 0.15, p.getZ());
		var hits = EraOneMk2Moves.chargedBolt(p, from, new Vec3(1, 0, 0), EraOneMk2Moves.CHARGED_DAMAGE, true);
		h.assertTrue(hits.size() == EraOneMk2Moves.CHARGED_PIERCE, "two hit, got " + hits.size());
		near(h, HP - a.getHealth(), 24f, "the first takes 24");
		near(h, HP - b.getHealth(), 24f, "the one behind it takes 24 too");
		h.assertTrue(HP - c.getHealth() < EPS, "the third is not hit");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_uppercut")
	public void mkTwoGoldUppercutHitsFourteenAndLaunchesUp(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		Spider s = dummy(h, new BlockPos(3, 1, 3));
		face(p, 30f);
		h.assertTrue(fire(p, mk2(), 2, false), "Golden Uppercut goes off");
		near(h, dealt(s), 14f, "Uppercut damage");
		h.assertTrue(s.getDeltaMovement().y >= 1.0, "launched up, vy " + s.getDeltaMovement().y);
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_skatecharge", timeoutTicks = 80)
	public void mkTwoSkateChargeHitsFifteenAlongTheLineAndGoesFurtherOnSkates(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		Spider s = dummy(h, new BlockPos(4, 1, 3));
		Spider aside = dummy(h, new BlockPos(3, 1, 6));
		face(p, 0f);
		near(h, (float) EraOneMk2Moves.skateChargeBlocks(p), 10f, "about 10 blocks on foot");
		h.assertTrue(fire(p, mk2(), 2, true), "Skate Charge goes off");
		h.assertTrue(EraOneMk2State.skateCharging(p), "charging");
		h.assertTrue(p.getDeltaMovement().horizontalDistance() > 1.0, "moving fast along the look");
		p.fallDistance = 12f;
		h.runAfterDelay(10, () -> {
			near(h, dealt(s), EraOneMk2Moves.SKATE_CHARGE_DAMAGE, "15 to what is in the way");
			h.assertTrue(dealt(aside) < EPS, "nothing off the line");
			h.assertTrue(Math.abs(s.getDeltaMovement().z) > 0.3, "knocked aside, " + s.getDeltaMovement());
			h.assertTrue(p.fallDistance == 0f, "no fall damage");
			h.assertFalse(EraOneMk2State.skateCharging(p), "over");
			// with the skates out it goes further
			h.assertTrue(skatesKey(p), "Jet Skates out (Shift+X held 2 s)");
			near(h, (float) EraOneMk2Moves.skateChargeBlocks(p), 14f, "about 14 blocks on the skates");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_skates", timeoutTicks = 80)
	public void mkTwoJetSkatesToggleTheBoostAndAutoFold(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		double speed = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
		double jump = p.getAttributeValue(Attributes.JUMP_STRENGTH);
		double step = p.getAttributeValue(Attributes.STEP_HEIGHT);
		h.assertTrue(skatesKey(p), "Jet Skates fold out (Shift+X held 2 s)");
		h.assertTrue(EraOneMk2State.skating(p) && EraOneMk2Moves.skatesOn(p), "out");
		near(h, (float) (p.getAttributeValue(Attributes.MOVEMENT_SPEED) / speed), 1.6f, "60% faster");
		h.assertTrue(p.getAttributeValue(Attributes.JUMP_STRENGTH) > jump * 1.2, "higher jumps");
		h.assertTrue(p.getAttributeValue(Attributes.STEP_HEIGHT) >= step + 0.49, "steps up a block");
		h.assertTrue(IronManComicKit.energyPerSecond("e1mk2_jet_skates") == 1f, "1 energy a second");
		h.assertTrue(skatesKey(p), "held again they fold away (no cooldown)");
		h.assertFalse(EraOneMk2Moves.skatesOn(p), "folded");
		near(h, (float) p.getAttributeValue(Attributes.MOVEMENT_SPEED), (float) speed, "speed back");
		near(h, (float) p.getAttributeValue(Attributes.STEP_HEIGHT), (float) step, "step height back");
		// auto-fold: the reactor runs dry
		h.assertTrue(skatesKey(p), "out again");
		IronManEnergy.setEnergy(p, "mark_1_v2", 0.01f);
		h.runAfterDelay(3, () -> {
			h.assertFalse(EraOneMk2Moves.skatesOn(p), "folded when the reactor ran dry");
			IronManEnergy.setEnergy(p, "mark_1_v2", IronManEnergy.capacity("mark_1_v2"));
		});
		// auto-fold: water
		h.runAfterDelay(30, () -> {
			h.assertTrue(skatesKey(p), "out once more");
			h.setBlock(new BlockPos(1, 1, 3), Blocks.WATER);
			p.setPos(p.getX(), p.getY(), p.getZ()); // refresh the in-water flag
		});
		h.runAfterDelay(36, () -> {
			h.assertFalse(EraOneMk2Moves.skatesOn(p), "folded in water");
			h.assertFalse(skatesKey(p), "and they won't come out in water");
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.17.7 round 2 (user): Shift+X held for 2 s (the Jet Skates toggle). True when the skates changed. */
	private static boolean skatesKey(ServerPlayer p) {
		return EraOneMk2Moves.shiftXForTests(p, mk2(), EraOneMk2Moves.SKATES_HOLD_TICKS);
	}

	/** v0.17.7 round 2 (user): X tapped -- the Boot Jets (they check and pay their own cooldown, so the router reports false). */
	private static void xKey(ServerPlayer p) {
		fire(p, mk2(), 3, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_bootjets", timeoutTicks = 80)
	public void mkTwoBootJetsBurstUpThenGlideWithNoFallDamage(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		float e0 = IronManEnergy.energy(p, "mark_1_v2");
		h.assertTrue(EraOneMk2Moves.BOOT_JETS_ID.equals(IronManComicKit.move("mark_1_v2", 3, false).id()), "round 2: X tap = Boot Jets");
		xKey(p);
		h.assertTrue(p.getDeltaMovement().y >= EraOneMk2Moves.BOOT_JETS_VY - 1.0e-3, "a burst straight up (~8 blocks), vy " + p.getDeltaMovement().y);
		h.assertTrue(EraOneMk2Moves.BOOT_JETS_VY >= 1.15, "about 8 blocks up (was 6)");
		h.assertTrue(EraOneMk2State.jetsSafe(p), "fall-safe");
		h.assertFalse(TonyStark.abilityReady(p, "mark_1_v2", EraOneMk2Moves.BOOT_JETS_ID), "its own 4 s cooldown runs");
		near(h, IronManEnergy.energy(p, "mark_1_v2"), e0 - EraOneMk2Moves.BOOT_JETS_ENERGY, "it paid its 10");
		p.setOnGround(false); // the burst took it off the floor (a mock player has no physics)
		h.runAfterDelay(5, () -> {
			// over the top: the glide holds the fall to a slow drift
			p.setDeltaMovement(0, -0.6, 0);
			p.fallDistance = 20f;
		});
		h.runAfterDelay(7, () -> {
			h.assertTrue(EraOneMk2State.gliding(p), "gliding");
			h.assertTrue(p.getDeltaMovement().y >= EraOneMk2Moves.BOOT_JETS_GLIDE_FALL - 1.0e-3, "a slow fall, vy " + p.getDeltaMovement().y);
			h.assertTrue(p.fallDistance == 0f, "no fall damage building up");
			h.assertTrue(EraOneMk2Moves.BOOT_JETS_COOLDOWN_TICKS == 80, "cd 4 s");
			p.setOnGround(true);
		});
		h.runAfterDelay(12, () -> {
			h.assertFalse(EraOneMk2State.jetsSafe(p), "landed: over");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_searchlight", timeoutTicks = 60)
	public void mkTwoSearchlightLightsTheWayAndMobsLoseYouOnce(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		Spider s = dummy(h, new BlockPos(5, 1, 3));
		face(p, 0f);
		s.setTarget(p);
		h.assertTrue(fire(p, mk2(), 4, false), "the searchlight comes on");
		h.assertTrue(EraOneMk2State.searchlight(p) && EraOneMk2Moves.searchlightOn(TonyStark.state(p), "mark_1_v2"), "on (and synced)");
		var lights = EraOneMk2State.lightPositions(p);
		h.assertTrue(!lights.isEmpty() && h.getLevel().getBlockState(lights.get(0)).is(Blocks.LIGHT), "a light block ahead");
		long now = h.getLevel().getGameTime();
		h.assertTrue(EraOneMk2State.scanBeam(p, now) >= 1, "the spider is in the beam");
		h.assertTrue(s.getTarget() == null, "it loses you");
		h.assertTrue(s.hasEffect(MobEffects.GLOWING), "and glows");
		s.setTarget(p);
		EraOneMk2State.scanBeam(p, now + 1);
		h.assertTrue(s.getTarget() == p, "only once: not reset again every tick");
		h.assertFalse(fire(p, mk2(), 4, false), "pressed again it goes off (no cooldown)");
		h.assertFalse(EraOneMk2State.searchlight(p) || EraOneMk2Moves.searchlightOn(TonyStark.state(p), "mark_1_v2"), "off");
		h.assertTrue(EraOneMk2State.lightPositions(p).isEmpty() && h.getLevel().getBlockState(lights.get(0)).isAir(), "the light block is gone");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_decoys", timeoutTicks = 200)
	public void mkTwoImageReproducerDecoysPullAggroForSixSeconds(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		Spider s = dummy(h, new BlockPos(5, 1, 3));
		s.setTarget(p);
		h.assertTrue(fire(p, mk2(), 4, true), "Image Reproducer goes off");
		var decoys = EraOneMk2State.decoys(p);
		h.assertTrue(decoys.size() == EraOneMk2Moves.DECOY_COUNT, "two holograms, got " + decoys.size());
		h.assertTrue(s.getTarget() != null && EraOneMk2State.isDecoyOf(p, s.getTarget()), "the spider goes for a hologram");
		h.assertFalse(decoys.get(0).hurt(h.getLevel().damageSources().mobAttack(s), 10f), "they can't be hurt");
		s.setTarget(p);
		EraOneMk2State.lureForTests(p);
		h.assertTrue(EraOneMk2State.isDecoyOf(p, s.getTarget()), "lured back off you while they stand");
		h.runAfterDelay(EraOneMk2Moves.DECOY_TICKS + 4, () -> {
			h.assertTrue(EraOneMk2State.decoys(p).isEmpty(), "gone after 6 s");
			h.assertTrue(s.getTarget() == null, "the spider is left with nothing");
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

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_reverse", timeoutTicks = 100)
	public void mkTwoReverseMagnetismHitsTenThrowsBackAndDeflects(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		Spider s = dummy(h, new BlockPos(3, 1, 3));
		Spider shooter = dummy(h, new BlockPos(6, 1, 6));
		h.assertTrue(fire(p, mk2(), 5, true), "Reverse Magnetism goes off");
		near(h, dealt(s), EraOneMk2Moves.REVERSE_DAMAGE, "10 within 5 blocks");
		h.assertTrue(s.getDeltaMovement().x > 0.5, "thrown back, vx " + s.getDeltaMovement().x);
		h.assertTrue(EraOneMk2State.deflecting(p), "deflecting");
		Arrow arrow = new Arrow(h.getLevel(), p.getX() + 2.5, p.getY() + 1.0, p.getZ(), new ItemStack(Items.ARROW), null);
		arrow.setOwner(shooter);
		arrow.setDeltaMovement(-0.2, 0, 0);
		h.getLevel().addFreshEntity(arrow);
		Vec3 c = p.position().add(0, p.getBbHeight() * 0.5, 0);
		h.assertTrue(EraOneMk2Moves.deflect(p, c) == 1, "the arrow is caught");
		h.assertTrue(arrow.getDeltaMovement().x > 0.3 && arrow.getOwner() == p, "and turned back (now yours), " + arrow.getDeltaMovement());
		float f = IronManComicState.incomingFactor(p, mk2(), h.getLevel().damageSources().arrow(arrow, shooter));
		h.assertTrue(f == 0f, "a projectile never hurts while it deflects");
		near(h, IronManComicState.incomingFactor(p, mk2(), h.getLevel().damageSources().generic()), 1f, "other hits are not stopped");
		h.runAfterDelay(EraOneMk2Moves.DEFLECT_TICKS + 3, () -> {
			h.assertFalse(EraOneMk2State.deflecting(p), "over after 3 s");
			arrow.discard();
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_pound", timeoutTicks = 60)
	public void mkTwoGroundPoundOnTheFloorLaunchesThenPoundsSixteenWithinFour(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		Spider s = dummy(h, new BlockPos(3, 1, 3));
		Spider far = dummy(h, new BlockPos(6, 1, 3));
		// round 3: on the floor a tap of C launches up first (no slam yet), then dives from the top and pounds 16 within 4
		fire(p, mk2(), 6, false);
		h.assertTrue(EraOneMk2State.pounding(p) && Math.abs(p.getDeltaMovement().y - EraOneMk2Moves.POUND_LAUNCH_VY) < 0.05,
				"launched up at " + EraOneMk2Moves.POUND_LAUNCH_VY + ", got " + p.getDeltaMovement());
		h.assertTrue(dealt(s) < EPS, "no slam on the way up");
		h.assertFalse(TonyStark.abilityReady(p, "mark_1_v2", EraOneMk2Moves.POUND_ID), "its own cooldown started");
		h.assertFalse(EraOneMk12State.overloadArmed(p), "a tap is not the overload");
		p.fallDistance = 30f;
		h.runAfterDelay(EraOneMk2Moves.POUND_LAUNCH_MAX_TICKS + 4, () -> {
			h.assertFalse(EraOneMk2State.pounding(p), "dived from the top and pounded");
			h.assertTrue(p.fallDistance == 0f, "no fall damage");
			near(h, dealt(s), EraOneMk2Moves.POUND_AIR_DAMAGE, "20 within 4 after the launch");
			h.assertTrue(dealt(far) < EPS, "nothing past 4");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_pound", timeoutTicks = 60)
	public void mkTwoGroundPoundSixteenFromTheAir(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		Spider s = dummy(h, new BlockPos(3, 1, 3));
		// from the air: a dive, 16 within 4, fall-safe
		s.setHealth(HP);
		BlockPos air = h.absolutePos(new BlockPos(1, 5, 3));
		p.teleportTo(air.getX() + 0.5, air.getY(), air.getZ() + 0.5);
		p.setOnGround(false);
		h.assertTrue(EraOneMk2Moves.airborne(p), "airborne");
		fire(p, mk2(), 6, false);
		h.assertTrue(EraOneMk2State.pounding(p) && p.getDeltaMovement().y < -1.5, "driving down");
		p.fallDistance = 30f;
		h.runAfterDelay(2, () -> {
			h.assertTrue(p.fallDistance == 0f, "fall-safe on the way down");
			BlockPos floor = h.absolutePos(new BlockPos(1, 1, 3));
			p.teleportTo(floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5);
			p.setOnGround(true);
		});
		h.runAfterDelay(5, () -> {
			h.assertFalse(EraOneMk2State.pounding(p), "landed");
			near(h, dealt(s), EraOneMk2Moves.POUND_AIR_DAMAGE, "20 within 4 from the air");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_overload2", timeoutTicks = 260)
	public void mkTwoHoldCReactorOverloadDoublesTheNextHitAndFades(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		Spider s = dummy(h, new BlockPos(6, 1, 3));
		face(p, 12f);
		h.assertTrue(EraOneMk2Moves.cKeyForTests(p, mk2(), EraOneMk2Moves.OVERLOAD_HOLD_TICKS), "held 1 s: Reactor Overload");
		h.assertTrue(EraOneMk12State.overloadArmed(p), "armed");
		h.assertTrue(TonyStark.abilityReady(p, "mark_1_v2", EraOneMk2Moves.POUND_ID), "the tap's cooldown untouched");
		h.assertTrue(fire(p, mk2(), 1, false), "Repulsor");
		near(h, dealt(s), 24f, "the next hit lands x2 (12 x 2)");
		h.assertFalse(EraOneMk12State.overloadArmed(p), "spent");
		h.assertFalse(EraOneMk2Moves.cKeyForTests(p, mk2(), EraOneMk2Moves.OVERLOAD_HOLD_TICKS), "its own 20 s cooldown");
		// the real key: held down, the overload goes off at the 1 s mark by itself (the release after does nothing)
		clearCooldown(p, EraOneMk2Moves.OVERLOAD_ID);
		edge(p, mk2(), EraOneMk2Moves.POUND_ID, true);
		h.assertTrue(EraOneMk2State.cHeld(p), "C held");
		h.runAfterDelay(EraOneMk2Moves.OVERLOAD_HOLD_TICKS + 3, () -> {
			h.assertTrue(EraOneMk12State.overloadArmed(p), "went off while held");
			edge(p, mk2(), EraOneMk2Moves.POUND_ID, false);
			h.assertTrue(TonyStark.abilityReady(p, "mark_1_v2", EraOneMk2Moves.POUND_ID), "the release did not pound");
		});
		h.runAfterDelay(EraOneMk2Moves.OVERLOAD_HOLD_TICKS + 3 + EraOneMk12State.OVERLOAD_ARMED_TICKS + 3, () -> {
			h.assertFalse(EraOneMk12State.overloadArmed(p), "faded after 10 s");
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.17.7 round 2 (user): one mid-air re-boost per launch (its own 5 energy, the cooldown untouched); a third press is refused. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_reboost", timeoutTicks = 40)
	public void mkTwoBootJetsReboostOncePerLaunch(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		xKey(p);
		p.setOnGround(false);
		p.setDeltaMovement(0, -0.3, 0);
		h.assertTrue(EraOneMk2Moves.canReboost(p), "one re-boost ready in the air");
		float e1 = IronManEnergy.energy(p, "mark_1_v2");
		xKey(p);
		near(h, (float) p.getDeltaMovement().y, (float) EraOneMk2Moves.BOOT_JETS_REBOOST_VY, "boosted back up");
		h.assertTrue(p.getDeltaMovement().horizontalDistance() > 0.3, "with a kick along the look");
		near(h, IronManEnergy.energy(p, "mark_1_v2"), e1 - EraOneMk2Moves.BOOT_JETS_REBOOST_ENERGY, "it paid 5");
		h.assertFalse(EraOneMk2Moves.canReboost(p), "spent for this launch");
		p.setDeltaMovement(0, -0.3, 0);
		xKey(p);
		h.assertTrue(p.getDeltaMovement().y < 0, "a third press does nothing (the launch is still cooling down)");
		p.fallDistance = 15f;
		h.runAfterDelay(2, () -> {
			h.assertTrue(p.fallDistance == 0f, "still fall-safe");
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.17.7 round 2 (user): the glide steers with the look -- level: a slow fall drifting where you look; nose down: faster and steeper. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_glide_steer")
	public void mkTwoGlideSteersWithTheLook(GameTestHelper h) {
		Vec3 v = new Vec3(0, -0.6, 0);
		Vec3 level = EraOneMk2State.glideVelocity(v, new Vec3(1, 0, 0), 0f);
		h.assertTrue(level.y >= EraOneMk2Moves.BOOT_JETS_GLIDE_FALL - 1.0e-6, "a slow fall, vy " + level.y);
		h.assertTrue(level.x > 0.05 && Math.abs(level.z) < 1.0e-6, "turning toward the look (+X), " + level);
		Vec3 turned = EraOneMk2State.glideVelocity(new Vec3(0.5, -0.12, 0), new Vec3(0, 0, 1), 0f);
		h.assertTrue(turned.z > 0.05 && turned.x < 0.5, "looking another way turns the glide, " + turned);
		Vec3 dive = EraOneMk2State.glideVelocity(new Vec3(0.5, -0.12, 0), Vec3.directionFromRotation(70f, -90f), 70f);
		h.assertTrue(dive.y < level.y - 0.05 && dive.y >= EraOneMk2Moves.BOOT_JETS_DIVE_FALL - 1.0e-6, "nose down falls faster, vy " + dive.y);
		Vec3 cruise = new Vec3(0.5, -0.12, 0);
		for (int i = 0; i < 40; i++) {
			cruise = EraOneMk2State.glideVelocity(cruise, Vec3.directionFromRotation(70f, -90f), 70f);
		}
		h.assertTrue(cruise.horizontalDistance() > EraOneMk2Moves.BOOT_JETS_GLIDE_SPEED + 0.1, "and picks up speed, " + cruise.horizontalDistance());
		h.succeed();
	}

	/** v0.17.7 round 2 (user): Shift+X tap = the Magnetic Swing -- latched onto a block above, swinging fall-safe, then let go. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_swing", timeoutTicks = 120)
	public void mkTwoShiftXTapIsTheMagneticSwing(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		h.assertTrue(EraOneMk2Moves.SWING_ID.equals(IronManComicKit.move("mark_1_v2", 3, true).id()), "Shift+X = Magnetic Swing");
		h.assertTrue(IronManComicKit.byId(EraOneMk2Moves.SWING_ID).input() == IronManComicKit.Input.HOLD, "a HOLD key (the hold is the skates)");
		// nothing above to latch onto (looking down at the floor): refused, no cooldown, nothing paid
		face(p, 30f);
		h.assertTrue(EraOneMk2Moves.swingAnchor(p) == null, "no block to latch onto");
		h.assertFalse(EraOneMk2Moves.shiftXForTests(p, mk2(), 3), "a swing at nothing does not go off");
		h.assertTrue(TonyStark.abilityReady(p, "mark_1_v2", EraOneMk2Moves.SWING_ID), "and starts no cooldown");
		// a block up ahead: the real key, pressed and let go quickly
		h.setBlock(new BlockPos(5, 5, 3), Blocks.IRON_BLOCK);
		Vec3 target = Vec3.atCenterOf(h.absolutePos(new BlockPos(5, 5, 3)));
		Vec3 eye = p.getEyePosition();
		Vec3 d = target.subtract(eye);
		p.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
		h.assertTrue(EraOneMk2Moves.swingAnchor(p) != null, "the iron block is in reach, " + d);
		float e0 = IronManEnergy.energy(p, "mark_1_v2");
		edge(p, mk2(), EraOneMk2Moves.SWING_ID, true);
		h.assertTrue(EraOneMk2State.xHeld(p) && !EraOneMk2State.swinging(p), "the press only marks the time");
		h.runAfterDelay(3, () -> {
			edge(p, mk2(), EraOneMk2Moves.SWING_ID, false);
			h.assertTrue(EraOneMk2State.swinging(p), "let go quickly: swinging on the tether");
			h.assertFalse(EraOneMk2Moves.skatesOn(p), "not the skates");
			h.assertFalse(TonyStark.abilityReady(p, "mark_1_v2", EraOneMk2Moves.SWING_ID), "its own cooldown runs");
			near(h, IronManEnergy.energy(p, "mark_1_v2"), e0 - EraOneMk2Moves.SWING_ENERGY, "it paid its 10");
			p.setOnGround(false);
			p.fallDistance = 12f;
		});
		h.runAfterDelay(6, () -> {
			h.assertTrue(p.getDeltaMovement().length() > 0.1, "the tether moves you, " + p.getDeltaMovement());
			h.assertTrue(p.fallDistance == 0f, "fall-safe on the tether");
		});
		h.runAfterDelay(3 + EraOneMk2Moves.SWING_MAX_TICKS + 3, () -> {
			h.assertFalse(EraOneMk2State.swinging(p), "let go by the end of the swing");
			h.assertTrue(EraOneMk2State.swingSafe(p), "still fall-safe until the landing");
			p.setOnGround(true);
		});
		h.runAfterDelay(3 + EraOneMk2Moves.SWING_MAX_TICKS + 12, () -> {
			h.assertFalse(EraOneMk2State.swingSafe(p), "landed: over");
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.17.7 round 2 (user): Shift+X held 2 s toggles the Jet Skates at the 2 s mark -- and the swing never goes off. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_skates_hold", timeoutTicks = 160)
	public void mkTwoShiftHoldXTogglesTheSkatesNotTheSwing(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		h.assertTrue(EraOneMk2Moves.SKATES_HOLD_TICKS == 40, "2 s");
		// a block up ahead, so a swing WOULD latch if it fired
		h.setBlock(new BlockPos(5, 5, 3), Blocks.IRON_BLOCK);
		Vec3 d = Vec3.atCenterOf(h.absolutePos(new BlockPos(5, 5, 3))).subtract(p.getEyePosition());
		p.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
		h.assertTrue(EraOneMk2Moves.swingAnchor(p) != null, "an anchor in reach");
		edge(p, mk2(), EraOneMk2Moves.SWING_ID, true);
		h.runAfterDelay(EraOneMk2Moves.SKATES_HOLD_TICKS - 10, () -> {
			h.assertFalse(EraOneMk2Moves.skatesOn(p), "not yet at 1.5 s");
			h.assertTrue(EraOneMk2State.xHeld(p), "still held");
		});
		h.runAfterDelay(EraOneMk2Moves.SKATES_HOLD_TICKS + 3, () -> {
			h.assertTrue(EraOneMk2Moves.skatesOn(p), "the skates came out at the 2 s mark while still held");
			edge(p, mk2(), EraOneMk2Moves.SWING_ID, false);
			h.assertFalse(EraOneMk2State.swinging(p), "the release after the hold is not a swing");
			h.assertTrue(TonyStark.abilityReady(p, "mark_1_v2", EraOneMk2Moves.SWING_ID), "the swing's cooldown untouched");
			h.assertTrue(EraOneMk2Moves.skatesOn(p), "the skates stay out");
			// held again: they fold away
			edge(p, mk2(), EraOneMk2Moves.SWING_ID, true);
		});
		h.runAfterDelay(2 * EraOneMk2Moves.SKATES_HOLD_TICKS + 8, () -> {
			h.assertFalse(EraOneMk2Moves.skatesOn(p), "held 2 s again: folded away");
			edge(p, mk2(), EraOneMk2Moves.SWING_ID, false);
			h.assertFalse(EraOneMk2State.swinging(p), "still no swing");
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.17.7 round 2 (user): the Charged Repulsor fires from both palms -- two palms either side, still one 24 that pierces one. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_charged_both")
	public void mkTwoChargedRepulsorFiresFromBothPalms(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		h.assertTrue(EraOneMk2Moves.CHARGED_BOTH_HANDS, "both hands");
		Vec3[] palms = EraOneMk2Moves.chargedPalms(p);
		h.assertTrue(palms.length == 2, "two palms");
		double apart = palms[0].distanceTo(palms[1]);
		h.assertTrue(Math.abs(apart - 2 * EraOneMk2Moves.CHARGED_PALM_SPREAD) < 0.01, "side by side, " + apart + " apart");
		Vec3 look = p.getLookAngle();
		for (Vec3 palm : palms) {
			h.assertTrue(palm.subtract(p.getEyePosition()).dot(look) > 0.4, "out in front");
		}
		h.assertTrue(Math.abs(palms[0].y - palms[1].y) < 1.0e-6, "level with each other");
		h.assertTrue(EraOneMk2Moves.CHARGED_DAMAGE == 24f && EraOneMk2Moves.CHARGED_PIERCE == 2, "still 24, pierces one (hits two)");
		h.assertTrue(EraOneMk2Moves.CHARGED_HITS == 2 && EraOneMk2Moves.CHARGED_SECOND_DELAY_TICKS > 0
				&& EraOneMk2Moves.CHARGED_SECOND_DELAY_TICKS <= 6, "v0.17.7 (user): two hits a few ticks apart");
		h.assertTrue(EraOneMk2Moves.POUND_AIR_DAMAGE == 20f, "v0.17.7 (user): Ground Pound 20");
		h.succeed();
	}

	// ================================================================== MK I round 2: the Smoke Screen hides you

	/**
	 * v0.17.7 round 2 (user): "you cant get targeted by mobs when inside the smoke" -- a zombie on you drops you when the cloud goes
	 * off, can't take you again while you stand in it, and can once you step out.
	 */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_smoke_hide", timeoutTicks = 80)
	public void mkOneSmokeHidesYouFromAZombieUntilYouLeave(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1");
		var zombie = dummyOf(h, EntityType.ZOMBIE, new BlockPos(4, 1, 3));
		zombie.setTarget(p);
		h.assertTrue(zombie.getTarget() == p, "the zombie is on you");
		h.assertTrue(EraOneMk1Moves.cKeyForTests(p, mk1(), 3), "Smoke Screen");
		h.assertTrue(EraOneMk1Smoke.active(p), "the cloud is up");
		h.assertTrue(EraOneMk1Smoke.hidden(p), "you are hidden in it");
		h.assertTrue(zombie.getTarget() == null, "the zombie lost you");
		zombie.setTarget(p);
		h.assertTrue(zombie.getTarget() == null, "and can't take you again while you are in the smoke");
		h.runAfterDelay(10, () -> {
			zombie.setTarget(p);
			h.assertTrue(zombie.getTarget() == null, "still hidden 0.5 s in");
			h.assertTrue(zombie.hasEffect(MobEffects.BLINDNESS), "the zombie in the smoke is blinded");
			// step out of the cloud
			p.teleportTo(p.getX() + EraOneMk1Moves.SMOKE_RADIUS + 3.0, p.getY(), p.getZ());
		});
		h.runAfterDelay(12, () -> {
			h.assertFalse(EraOneMk1Smoke.hidden(p), "out of the smoke");
			zombie.setTarget(p);
			h.assertTrue(zombie.getTarget() == p, "the zombie re-targets you once you leave");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk12_mk2_passives")
	public void mkTwoIsLighterThanTheMkOne(GameTestHelper h) {
		h.assertTrue(IronManSuits.MARK_1_V2.walkSpeedBonus() == 0.0, "normal walking speed, no slowdown");
		h.assertTrue(IronManSuits.MARK_1_V2.strengthBonus() == 6f, "melee 6 (v0.17.7 user)");
		h.assertTrue(IronManSuits.MARK_1_V2.mirrorsDamage(), "v0.17.7 (user): absorbs nothing -- takes the damage you take");
		h.assertTrue(IronManEraOne.has("e1mk2_reactor_overload"), "the old C id stays loadable");
		h.succeed();
	}
}
