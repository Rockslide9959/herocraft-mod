package com.projecthero.mod.gametest;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.IronManComicRouter;
import com.projecthero.mod.ironman.ability.era1.EraOneAttache;
import com.projecthero.mod.ironman.ability.era1.EraOneEject;
import com.projecthero.mod.ironman.ability.era1.EraOneMk12State;
import com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves;
import com.projecthero.mod.ironman.ability.era1.IronManEraOne;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.item.SuitcaseContents;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user-approved) the Mk III Classic moveset ({@code EraOneMk3Moves}, {@code EraOneAttache}) -- one test per move
 * checking what it does on the server and its number from the user's table.
 *
 * <p>Layout: a stone floor at relative y 1, the wearer standing on it at (3, 2, 1) facing +Z, targets in front (NoAI husks with
 * no armour and 200 HP, so every point of damage shows). Mock players never move themselves, so "in the air" is
 * {@code setOnGround(false)} and a pull / launch is checked on the velocity it sets.
 */
public class EraOneMk3GameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final float HP = 200f;
	private static final String MK3 = EraOneMk3Moves.SUIT;

	// ------------------------------------------------------------------ helpers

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
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		p.setYRot(0f); // facing +Z
		p.setXRot(0f);
		p.setYHeadRot(0f);
		p.setOnGround(true);
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(MK3, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, MK3);
		IronManEnergy.setIntegrity(p, MK3, IronManEnergy.maxIntegrity(MK3));
		IronManEnergy.setEnergy(p, MK3, IronManEnergy.capacity(MK3));
		return p;
	}

	private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, ServerPlayer p, double dx, double dz) {
		T m = type.create(h.getLevel());
		m.moveTo(p.getX() + dx, p.getY(), p.getZ() + dz, 180f, 0f);
		m.setNoAi(true);
		m.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
		m.setHealth(HP);
		h.getLevel().addFreshEntity(m);
		return m;
	}

	private static LivingEntity husk(GameTestHelper h, ServerPlayer p, double dx, double dz) {
		return mob(h, EntityType.HUSK, p, dx, dz);
	}

	private static float lost(LivingEntity e) {
		return HP - e.getHealth();
	}

	/** {@code got} is {@code want}, or up to {@code slack} above it (the reactor regens while a move runs). */
	private static void nearPlus(GameTestHelper h, float got, float want, float slack, String what) {
		h.assertTrue(got >= want - 0.6f && got <= want + slack, what + ": want " + want + " (+" + slack + "), got " + got);
	}

	private static void near(GameTestHelper h, float got, float want, String what) {
		h.assertTrue(Math.abs(got - want) < 0.6f, what + ": want " + want + ", got " + got);
	}

	private static IronManSuit mk3() {
		return IronManSuits.byId(MK3);
	}

	/** Fire a move by id straight through the Era I registry (no cooldown check -- for a HOLD edge). */
	private static boolean edge(ServerPlayer p, String id, boolean pressed) {
		return IronManEraOne.fire(p, mk3(), IronManComicKit.byId(id), pressed);
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		if (IronManFlight.isFlying(p)) {
			IronManFlight.setFlying(p, false);
		}
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	private static int count(ServerPlayer p, java.util.function.Predicate<ItemStack> what) {
		int n = 0;
		for (int i = 0; i < p.getInventory().items.size(); i++) {
			if (what.test(p.getInventory().items.get(i))) {
				n += p.getInventory().items.get(i).getCount();
			}
		}
		return n;
	}

	// ------------------------------------------------------------------ the kit

	@GameTest(template = EMPTY_STRUCTURE)
	public void mk3KitIsTheApprovedTable(GameTestHelper h) {
		IronManComicKit.Kit kit = IronManComicKit.kit(MK3);
		String[][] ids = { { "e1mk3_repulsor", "e1mk3_repulsor_barrage" }, { "e1mk3_servo_punch", "e1mk3_dive_strike" },
				{ "e1mk3_jet_boost", "e1mk3_hover_lock" }, { "e1mk3_oil_slick", "e1mk3_radar_pulse" },
				{ "e1mk3_magnetic_grapple", "e1mk3_power_tap" } };
		for (int slot = 1; slot <= 5; slot++) {
			h.assertTrue(kit.key(slot).tap().id().equals(ids[slot - 1][0]) && kit.key(slot).shift().id().equals(ids[slot - 1][1]),
					"key " + slot + " is " + ids[slot - 1][0] + " / " + ids[slot - 1][1]);
		}
		h.assertTrue(kit.key(6).tap().id().equals(EraOneMk3Moves.RAM_ID) && kit.key(6).shift() == null, "C = Turbo Ram (Shift+C = the fold)");
		h.assertTrue(IronManComicKit.byId("e1mk3_unibeam") == null && IronManComicKit.byId("e1mk3_targeting_hud") == null, "old moves gone");
		h.assertTrue(EraOneMk3Moves.REPULSOR_DAMAGE == 12f && EraOneMk3Moves.REPULSOR_COOLDOWN_TICKS == 20, "Repulsor 12, cd 1 s");
		h.assertTrue(EraOneMk3Moves.BARRAGE_SHOTS == 5 && EraOneMk3Moves.BARRAGE_SHOT_DAMAGE == 5f && EraOneMk3Moves.BARRAGE_COOLDOWN_TICKS == 120
				&& (EraOneMk3Moves.BARRAGE_SHOTS - 1) * EraOneMk3Moves.BARRAGE_INTERVAL_TICKS < 20, "Barrage 5 x 5 within 1 s, cd 6 s");
		h.assertTrue(EraOneMk3Moves.SERVO_PUNCH_DAMAGE == 14f && EraOneMk3Moves.SERVO_PUNCH_COOLDOWN_TICKS == 40, "Servo Punch 14, cd 2 s");
		h.assertTrue(EraOneMk3Moves.DIVE_DAMAGE == 16f && EraOneMk3Moves.DIVE_RADIUS == 4.0 && EraOneMk3Moves.DIVE_GROUND_RADIUS == 3.0
				&& EraOneMk3Moves.DIVE_COOLDOWN_TICKS == 160, "Dive Strike 16 within 4 (3 on the ground), cd 8 s");
		h.assertTrue(EraOneMk3Moves.OIL_TICKS == 120 && EraOneMk3Moves.OIL_COOLDOWN_TICKS == 240 && EraOneMk3Moves.OIL_BURN_DAMAGE == 8f,
				"Oil Slick 6 s, cd 12 s, 8/s burning");
		h.assertTrue(EraOneMk3Moves.RADAR_COOLDOWN_TICKS == 300 && EraOneMk3Moves.RADAR_MARK_BONUS == 1.25f, "Radar cd 15 s, +25%");
		h.assertTrue(EraOneMk3Moves.TURBO_RAM_DAMAGE == 15f && EraOneMk3Moves.TURBO_RAM_COOLDOWN_TICKS == 140, "Turbo Ram 15, cd 7 s");
		h.assertTrue(IronManComicKit.energyCost("e1mk3_repulsor") == 8f && IronManComicKit.energyCost("e1mk3_repulsor_barrage") == 4f
				&& IronManComicKit.energyCost("e1mk3_servo_punch") == 10f && IronManComicKit.energyCost("e1mk3_dive_strike") == 20f
				&& IronManComicKit.energyCost("e1mk3_oil_slick") == 15f && IronManComicKit.energyCost("e1mk3_radar_pulse") == 15f
				&& IronManComicKit.energyCost("e1mk3_jet_boost") == 8f && IronManComicKit.energyPerSecond("e1mk3_hover_lock") == 1f
				&& IronManComicKit.energyCost("e1mk3_magnetic_grapple") == 8f && IronManComicKit.energyCost(EraOneMk3Moves.POWER_TAP_ID) == 0f,
				"the Mk I-style low energy costs");
		h.succeed();
	}

	// ================================================================== R

	@GameTest(template = EMPTY_STRUCTURE)
	public void repulsorRayHitsTwelve(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity t = husk(h, p, 0, 4);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 1, false), "the repulsor fires");
		near(h, lost(t), 12f, "Repulsor Ray");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void repulsorBarrageIsFiveShotsOfFive(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity t = husk(h, p, 0, 4);
		float e0 = IronManEnergy.energy(p, MK3);
		h.assertTrue(edge(p, "e1mk3_repulsor_barrage", true), "the press fires the first shot (cooldown + its energy from the router)");
		h.runAfterDelay(EraOneMk3Moves.BARRAGE_SHOTS * EraOneMk3Moves.BARRAGE_INTERVAL_TICKS + 4, () -> {
			near(h, lost(t), EraOneMk3Moves.BARRAGE_SHOTS * EraOneMk3Moves.BARRAGE_SHOT_DAMAGE, "5 x 5");
			h.assertFalse(EraOneMk3Moves.barraging(p), "done after five");
			nearPlus(h, IronManEnergy.energy(p, MK3), e0 - (EraOneMk3Moves.BARRAGE_SHOTS - 1) * EraOneMk3Moves.BARRAGE_SHOT_ENERGY, 3f, "shots 2-5 paid 4 each here (+ the reactor regen)");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void repulsorBarrageStopsOnRelease(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity t = husk(h, p, 0, 4);
		edge(p, "e1mk3_repulsor_barrage", true);
		h.runAfterDelay(EraOneMk3Moves.BARRAGE_INTERVAL_TICKS + 1, () -> {
			edge(p, "e1mk3_repulsor_barrage", false);
			h.runAfterDelay(20, () -> {
				near(h, lost(t), 2 * EraOneMk3Moves.BARRAGE_SHOT_DAMAGE, "two shots, then let go");
				leave(h, p);
				h.succeed();
			});
		});
	}

	// ================================================================== G

	@GameTest(template = EMPTY_STRUCTURE)
	public void servoPunchHitsFourteen(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity t = husk(h, p, 0, 2.5);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 2, false), "the punch fires");
		near(h, lost(t), 14f, "Servo Punch");
		h.assertTrue(t.getDeltaMovement().z > 0.5, "knocked back along the punch, got " + t.getDeltaMovement());
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void servoPunchInTheAirFliesIntoTheTarget(GameTestHelper h) {
		ServerPlayer p = tony(h);
		p.setOnGround(false);
		LivingEntity t = husk(h, p, 0, 5.5);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 2, false), "the flying punch fires");
		near(h, lost(t), 14f, "the flying punch");
		h.assertTrue(p.getDeltaMovement().z > 0.8, "the suit is carried at the target, got " + p.getDeltaMovement());
		h.assertTrue(EraOneMk3Moves.fallSafe(p), "no fall damage after it");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void diveStrikeOnTheGroundHopsAndSlamsSixteenWithinThree(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity in = husk(h, p, 2.5, 0);
		LivingEntity out = husk(h, p, 0, 3.8);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 2, true), "the dive fires");
		h.assertTrue(EraOneMk3Moves.diving(p) && p.getDeltaMovement().y > 0.4, "a hop first");
		h.runAfterDelay(EraOneMk3Moves.DIVE_HOP_MIN_TICKS + 3, () -> {
			h.assertFalse(EraOneMk3Moves.diving(p), "slammed on landing");
			near(h, lost(in), 16f, "within 3");
			near(h, lost(out), 0f, "past 3 on the ground");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void diveStrikeFromTheAirSlamsSixteenWithinFour(GameTestHelper h) {
		ServerPlayer p = tony(h);
		p.setOnGround(false);
		LivingEntity in = husk(h, p, 3.5, 0);
		LivingEntity out = husk(h, p, 0, 4.9);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 2, true), "the dive fires");
		h.assertTrue(p.getDeltaMovement().y < -1.5, "rockets straight down, got " + p.getDeltaMovement());
		h.runAfterDelay(3, () -> p.setOnGround(true));
		h.runAfterDelay(7, () -> {
			h.assertFalse(EraOneMk3Moves.diving(p), "slammed on touching down");
			near(h, lost(in), 16f, "within 4");
			near(h, lost(out), 0f, "past 4");
			h.assertTrue(EraOneMk3Moves.fallSafe(p), "no fall damage");
			leave(h, p);
			h.succeed();
		});
	}

	// ================================================================== Z

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void oilSlickSlowsAndARepulsorLightsItForEightASecond(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity t = husk(h, p, 0, EraOneMk3Moves.OIL_AHEAD);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 4, false), "the oil sprays");
		Vec3 at = EraOneMk3Moves.slickAt(p);
		h.assertTrue(at != null && Math.abs(at.z - (p.getZ() + EraOneMk3Moves.OIL_AHEAD)) < 0.3, "a patch 3 blocks ahead");
		h.assertTrue(h.getLevel().getBlockState(BlockPos.containing(at.x, at.y + 0.1, at.z)).isAir(), "no blocks placed");
		h.runAfterDelay(3, () -> {
			MobEffectInstance slow = t.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
			h.assertTrue(slow != null && slow.getAmplifier() == EraOneMk3Moves.OIL_SLOW_AMPLIFIER, "Slowness III on the oil");
			h.assertFalse(EraOneMk3Moves.slickBurning(p), "not lit yet");
			h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 1, false), "a repulsor through it");
			h.assertTrue(EraOneMk3Moves.slickBurning(p), "the repulsor lit the oil");
			float afterShot = lost(t);
			near(h, afterShot, 12f, "the shot itself");
			h.runAfterDelay(EraOneMk3Moves.OIL_BURN_EVERY * 2 + 2, () -> {
				h.assertTrue(lost(t) - afterShot >= 2 * EraOneMk3Moves.OIL_BURN_DAMAGE - 0.6f, "8 a second while it burns, got "
						+ (lost(t) - afterShot));
				leave(h, p);
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void oilSlickCatchesFire(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 4, false), "the oil sprays");
		Vec3 at = EraOneMk3Moves.slickAt(p);
		h.getLevel().setBlockAndUpdate(BlockPos.containing(at.x + 1, at.y + 0.1, at.z), Blocks.FIRE.defaultBlockState());
		h.runAfterDelay(6, () -> {
			h.assertTrue(EraOneMk3Moves.slickBurning(p), "any fire lights it");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void radarPulseMarksTheClosestHostileForAQuarterMore(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity near = husk(h, p, 0, 4);
		LivingEntity far = husk(h, p, 2.5, 6.3);
		mob(h, EntityType.COW, p, 3, 3);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 4, true), "the radar pulses");
		h.assertTrue(EraOneMk3Moves.radarMarked(p) == near.getId(), "the closest hostile is marked (not the cow, not the far husk)");
		h.assertFalse(near.hasGlowingTag() || near.isCurrentlyGlowing() || far.isCurrentlyGlowing(), "never a glow flag -- private marks");
		h.assertTrue(EraOneMk3Moves.radarLit(TonyStark.state(p), MK3, p.level().getGameTime()), "the HUD's Z box lights");
		h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 1, false), "a repulsor at it");
		near(h, lost(near), 12f * EraOneMk3Moves.RADAR_MARK_BONUS, "12 x 1.25");
		leave(h, p);
		h.succeed();
	}

	// ================================================================== X

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void jetBoostFollowsThePitch(GameTestHelper h) {
		Vec3 up = Vec3.directionFromRotation(-45f, 0f);
		Vec3 down = Vec3.directionFromRotation(45f, 0f);
		h.assertTrue(EraOneMk3Moves.jetBoostVelocity(up, true).y > 0.5, "aimed up, it climbs");
		h.assertTrue(EraOneMk3Moves.jetBoostVelocity(down, false).y < -0.3, "aimed down in the air, it dives");
		h.assertTrue(EraOneMk3Moves.jetBoostVelocity(down, true).y >= 0.0, "never into the ground from the ground");
		ServerPlayer p = tony(h);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 3, false), "the boost fires");
		Vec3 want = EraOneMk3Moves.jetBoostVelocity(p.getLookAngle(), true);
		h.assertTrue(p.getDeltaMovement().distanceTo(want) < 0.05 && want.z > 1.0, "launched along the aim, got " + p.getDeltaMovement());
		h.assertTrue(EraOneMk3Moves.fallSafe(p), "no fall damage");
		// flying: a short x1.8 speed boost instead
		TonyStark.triggerCooldown(p, MK3, "e1mk3_jet_boost", 1);
		IronManFlight.setFlying(p, true);
		h.runAfterDelay(2, () -> {
			h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 3, false), "the boost fires again");
			h.assertTrue(EraOneMk3Moves.flightBoostMultiplier(TonyStark.state(p), MK3, p.level().getGameTime()) == 1.8, "x1.8 while flying");
			h.runAfterDelay(EraOneMk3Moves.JET_BOOST_FLY_TICKS + 2, () -> {
				h.assertTrue(EraOneMk3Moves.flightBoostMultiplier(TonyStark.state(p), MK3, p.level().getGameTime()) == 1.0, "over after 1.5 s");
				leave(h, p);
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void hoverLockHoldsPositionAndAddsATwentiethToRepulsors(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertFalse(IronManComicRouter.fireForTests(p, mk3(), 3, true), "not on the ground");
		p.setOnGround(false);
		LivingEntity t = husk(h, p, 0, 4);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 3, true), "locks in the air");
		h.assertTrue(EraOneMk3Moves.hoverLocked(p) && EraOneMk3Moves.hoverLocked(TonyStark.state(p), MK3, p.level().getGameTime()),
				"on (and the synced flag for the client / HUD)");
		Vec3 lock = p.position();
		p.teleportTo(lock.x + 2, lock.y + 1, lock.z);
		p.setOnGround(false);
		h.runAfterDelay(2, () -> {
			h.assertTrue(p.position().distanceTo(lock) < 0.5, "held at the locked spot, " + p.position().distanceTo(lock) + " off");
			h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 1, false), "a repulsor from the lock");
			near(h, lost(t), 12f * EraOneMk3Moves.HOVER_REPULSOR_BONUS, "12 x 1.2");
			TonyStark.triggerCooldown(p, MK3, "e1mk3_hover_lock", 1);
			h.runAfterDelay(2, () -> {
				h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 3, true), "toggles off");
				h.assertFalse(EraOneMk3Moves.hoverLocked(p), "off");
				leave(h, p);
				h.succeed();
			});
		});
	}

	// ================================================================== V

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void grapplePullsYouToABlock(GameTestHelper h) {
		ServerPlayer p = tony(h);
		for (int x = 0; x < 8; x++) {
			for (int y = 2; y <= 5; y++) {
				h.setBlock(new BlockPos(x, y, 7), Blocks.STONE);
			}
		}
		h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 5, false), "the line catches the wall");
		Vec3 anchor = EraOneMk3Moves.grappleAnchor(p);
		h.assertTrue(anchor != null && anchor.z > p.getZ() + 4, "anchored on the wall ahead, got " + anchor);
		h.assertTrue(p.getDeltaMovement().z > 1.0, "pulled toward it, got " + p.getDeltaMovement());
		h.assertTrue(EraOneMk3Moves.fallSafe(p), "no fall damage");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void grappleYanksASmallMobButNotABigOne(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity golem = mob(h, EntityType.IRON_GOLEM, p, 0, 5);
		h.assertFalse(IronManComicRouter.fireForTests(p, mk3(), 5, false), "an iron golem is too heavy (no cooldown)");
		h.assertTrue(EraOneMk3Moves.grappleMob(p) < 0, "nothing yanked");
		golem.discard();
		net.minecraft.world.entity.animal.Cow cow = EntityType.COW.create(h.getLevel());
		cow.moveTo(p.getX(), p.getY(), p.getZ() + 6, 180f, 0f);
		h.getLevel().addFreshEntity(cow);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 5, false), "the cow is on the line");
		h.assertTrue(EraOneMk3Moves.grappleMob(p) == cow.getId(), "yanking the cow");
		h.runAfterDelay(20, () -> {
			h.assertTrue(cow.distanceTo(p) < 4.0, "yanked in from 6 blocks, now " + cow.distanceTo(p));
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void powerTapGivesFortyPercentNextToRedstone(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.setBlock(new BlockPos(4, 2, 1), Blocks.REDSTONE_BLOCK);
		IronManEnergy.setEnergy(p, MK3, 300f);
		h.assertFalse(edge(p, EraOneMk3Moves.POWER_TAP_ID, true), "the channel starts (the cooldown waits for the end)");
		h.assertTrue(EraOneMk3Moves.tapping(p), "channelling");
		h.runAfterDelay(EraOneMk3Moves.POWER_TAP_TICKS + 3, () -> {
			h.assertFalse(EraOneMk3Moves.tapping(p), "done");
			nearPlus(h, IronManEnergy.energy(p, MK3), 300f + IronManEnergy.capacity(MK3) * EraOneMk3Moves.POWER_TAP_REDSTONE_SHARE, 8f, "+40% (+ regen)");
			h.assertFalse(TonyStark.abilityReady(p, MK3, EraOneMk3Moves.POWER_TAP_ID), "its 20 s cooldown runs");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void powerTapGivesTenPercentElsewhereAndWorksBrownedOut(GameTestHelper h) {
		ServerPlayer p = tony(h);
		IronManEnergy.setEnergy(p, MK3, 0f);
		h.assertTrue(IronManEnergy.brownedOut(p, MK3), "browned out");
		IronManComicRouter.fireForTests(p, mk3(), 5, true);
		h.assertTrue(EraOneMk3Moves.tapping(p), "the Power Tap still starts on a dead reactor");
		h.runAfterDelay(EraOneMk3Moves.POWER_TAP_TICKS + 3, () -> {
			nearPlus(h, IronManEnergy.energy(p, MK3), IronManEnergy.capacity(MK3) * EraOneMk3Moves.POWER_TAP_BASE_SHARE, 8f, "+10% (+ regen)");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void powerTapIsCancelledByMoving(GameTestHelper h) {
		ServerPlayer p = tony(h);
		IronManEnergy.setEnergy(p, MK3, 300f);
		edge(p, EraOneMk3Moves.POWER_TAP_ID, true);
		p.teleportTo(p.getX() + 1, p.getY(), p.getZ());
		h.runAfterDelay(3, () -> {
			h.assertFalse(EraOneMk3Moves.tapping(p), "moving cancels");
			h.assertTrue(TonyStark.abilityReady(p, MK3, EraOneMk3Moves.POWER_TAP_ID), "no cooldown for a cancelled tap");
			leave(h, p);
			h.succeed();
		});
	}

	// ================================================================== C

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void turboRamHitsFifteenAlongThePath(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity a = husk(h, p, 0, 2.5);
		LivingEntity b = husk(h, p, 0.5, 5.0);
		float e0 = IronManEnergy.energy(p, MK3);
		h.assertTrue(EraOneMk3Moves.cKeyForTests(p, 0), "tap C = the Turbo Ram");
		h.assertTrue(EraOneMk3Moves.ramBlocks(true) == 6.0 && EraOneMk3Moves.ramBlocks(false) == 10.0, "6 on the ground, 10 in the air");
		h.runAfterDelay(10, () -> {
			near(h, lost(a), 15f, "the first in the path");
			near(h, lost(b), 15f, "the second in the path (each hit once)");
			nearPlus(h, IronManEnergy.energy(p, MK3), e0 - EraOneMk3Moves.TURBO_RAM_ENERGY, 3f, "paid its 15 (+ regen)");
			h.assertFalse(TonyStark.abilityReady(p, MK3, EraOneMk3Moves.RAM_ID), "its 7 s cooldown runs");
			h.assertTrue(TonyStark.abilityReady(p, MK3, EraOneMk3Moves.OVERLOAD_ID), "the overload's own cooldown is untouched");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void holdingCArmsTheReactorOverload(GameTestHelper h) {
		ServerPlayer p = tony(h);
		float e0 = IronManEnergy.energy(p, MK3);
		h.assertFalse(edge(p, EraOneMk3Moves.RAM_ID, true), "the press only marks the time");
		h.assertTrue(EraOneMk3Moves.cHeld(p), "C is down");
		h.runAfterDelay(EraOneMk3Moves.OVERLOAD_HOLD_TICKS - 6, () -> h.assertFalse(EraOneMk12State.overloadArmed(p), "not yet"));
		h.runAfterDelay(EraOneMk3Moves.OVERLOAD_HOLD_TICKS + 3, () -> {
			h.assertTrue(EraOneMk12State.overloadArmed(p), "held 1 s: the shared Reactor Overload is armed");
			nearPlus(h, IronManEnergy.energy(p, MK3), e0 - EraOneMk3Moves.OVERLOAD_ENERGY, 3f, "paid its 50 (+ regen)");
			edge(p, EraOneMk3Moves.RAM_ID, false);
			h.assertTrue(TonyStark.abilityReady(p, MK3, EraOneMk3Moves.RAM_ID), "letting go after the hold is not a ram");
			h.assertFalse(TonyStark.abilityReady(p, MK3, EraOneMk3Moves.OVERLOAD_ID), "the overload's 20 s cooldown runs");
			LivingEntity t = husk(h, p, 0, 4);
			IronManComicRouter.fireForTests(p, mk3(), 1, false);
			near(h, lost(t), 24f, "the next hit (a repulsor) lands x2");
			leave(h, p);
			h.succeed();
		});
	}

	// ================================================================== Shift+C: Attache Fold

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 140)
	public void attacheFoldPacksTheSuitAndUnfoldsItWithoutDuping(GameTestHelper h) {
		ServerPlayer p = tony(h);
		IronManEnergy.setIntegrity(p, MK3, 900f);
		h.assertTrue(EraOneAttache.folds(MK3) && !EraOneAttache.folds("mark_1") && !EraOneAttache.folds("mark_4"), "only the Mk III folds");
		EraOneEject.ejectSuit(p);
		h.assertFalse(IronManArmor.wearingAnyIronMan(p), "the suit came off");
		ItemStack c = p.getMainHandItem();
		h.assertTrue(c.is(IronManItems.STARK_ATTACHE), "the case is in the hand, got " + c);
		h.assertTrue(SuitcaseContents.nonEmpty(c).size() == 4, "it holds all four pieces");
		near(h, IronManEnergy.stackIntegrity(EraOneAttache.reference(c), MK3), 900f, "the pieces keep the integrity");
		h.assertTrue(p.getUUID().equals(EraOneAttache.owner(c)), "owned by the wearer");
		// someone else's case does not open
		ServerPlayer other = h.makeMockServerPlayerInLevel();
		TonyStark.grant(other);
		other.setItemInHand(InteractionHand.MAIN_HAND, EraOneAttache.makeCase(SuitcaseContents.read(c), p.getUUID(), MK3));
		h.assertFalse(EraOneAttache.beginUnfold(other, InteractionHand.MAIN_HAND), "not the owner's case");
		other.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		h.getLevel().getServer().getPlayerList().remove(other);
		IronManEnergy.setIntegrity(p, MK3, 100f);
		h.assertTrue(EraOneAttache.beginUnfold(p, InteractionHand.MAIN_HAND), "right-click unfolds");
		h.assertTrue(EraOneAttache.unfolding(p), "unfolding");
		// v0.17.7 (user) animations: the pieces join one by one (boots first) -- not the whole suit at 1.5 s
		h.runAfterDelay(EraOneAttache.UNFOLD_TICKS / 2, () -> h.assertFalse(IronManArmor.wearingFullSuit(p, MK3), "not all on yet at 1.5 s"));
		h.runAfterDelay(EraOneAttache.UNFOLD_TICKS + 3, () -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, MK3), "the Mk III is back on");
			near(h, IronManEnergy.integrity(p, MK3), 900f, "with the case's integrity");
			h.assertTrue(p.getMainHandItem().isEmpty(), "the case is used up");
			h.assertTrue(count(p, s -> s.is(IronManItems.STARK_ATTACHE)) == 0, "no case left anywhere");
			h.assertTrue(count(p, s -> s.getItem() instanceof IronManArmorItem) == 0, "no spare pieces: the suit exists once");
			leave(h, p);
			h.succeed();
		});
	}

	// ================================================================== passive: rain / lightning

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void rainAndLightningTopTheReactorUp(GameTestHelper h) {
		ServerPlayer p = tony(h);
		IronManEnergy.setEnergy(p, MK3, 200f);
		EraOneMk3Moves.rainStep(p);
		near(h, IronManEnergy.energy(p, MK3), 200f + IronManEnergy.capacity(MK3) * EraOneMk3Moves.RAIN_SHARE, "+1% a rain step");
		h.assertTrue(EraOneMk3Moves.RAIN_EVERY_TICKS == 40, "every 2 s");
		float before = IronManEnergy.energy(p, MK3);
		LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(h.getLevel());
		bolt.moveTo(p.getX() + 3, p.getY(), p.getZ());
		bolt.setVisualOnly(true);
		h.getLevel().addFreshEntity(bolt);
		h.runAfterDelay(4, () -> {
			float got = IronManEnergy.energy(p, MK3) - before;
			h.assertTrue(Math.abs(got - IronManEnergy.capacity(MK3) * EraOneMk3Moves.LIGHTNING_SHARE) < 1f, "+15% for a strike within 8, got " + got);
			leave(h, p);
			h.succeed();
		});
	}
}
