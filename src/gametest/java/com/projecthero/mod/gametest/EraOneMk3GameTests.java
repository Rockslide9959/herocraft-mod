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
				{ "e1mk3_jet_boost", "e1mk3_hover_strike" }, { "e1mk3_oil_slick", "e1mk3_unibeam" },
				{ "e1mk3_tractor_beam", "e1mk3_power_tap" } };
		for (int slot = 1; slot <= 5; slot++) {
			h.assertTrue(kit.key(slot).tap().id().equals(ids[slot - 1][0]) && kit.key(slot).shift().id().equals(ids[slot - 1][1]),
					"key " + slot + " is " + ids[slot - 1][0] + " / " + ids[slot - 1][1]);
		}
		h.assertTrue(kit.key(6).tap().id().equals(EraOneMk3Moves.RAM_ID) && kit.key(6).shift() == null, "C = Turbo Ram (Shift+C = the fold)");
		h.assertTrue(IronManComicKit.byId("e1mk3_targeting_hud") == null && IronManComicKit.byId("e1mk3_hover_lock") == null
				&& IronManComicKit.byId("e1mk3_radar_pulse") == null && IronManComicKit.byId("e1mk3_magnetic_grapple") == null
				&& IronManComicKit.byId("e1mk3_magnetic_pull") == null, "old moves gone (v0.17.7: Magnetic Pull -> Tractor Beam)");
		h.assertTrue(IronManComicKit.byId(EraOneMk3Moves.OIL_ID).input() == IronManComicKit.Input.HOLD, "Z is held to spray");
		h.assertTrue(EraOneMk3Moves.REPULSOR_DAMAGE == 12f && EraOneMk3Moves.REPULSOR_COOLDOWN_TICKS == 20, "Repulsor 12, cd 1 s");
		h.assertTrue(EraOneMk3Moves.BARRAGE_SHOTS == 10 && EraOneMk3Moves.BARRAGE_SHOT_DAMAGE == 7f && EraOneMk3Moves.BARRAGE_COOLDOWN_TICKS == 120
				&& (EraOneMk3Moves.BARRAGE_SHOTS - 1) * EraOneMk3Moves.BARRAGE_INTERVAL_TICKS < 30, "v0.17.7 (user): Barrage 10 x 7 within 1.5 s, cd 6 s");
		h.assertTrue(EraOneMk3Moves.SERVO_PUNCH_DAMAGE == 15f && EraOneMk3Moves.SERVO_PUNCH_COOLDOWN_TICKS == 40, "Servo Punch 15, cd 2 s");
		h.assertTrue(EraOneMk3Moves.DIVE_DAMAGE == 20f && EraOneMk3Moves.DIVE_RADIUS == 4.0 && EraOneMk3Moves.DIVE_GROUND_RADIUS == 3.0
				&& EraOneMk3Moves.DIVE_COOLDOWN_TICKS == 160, "Dive Strike 20 within 4 (3 on the ground), cd 8 s");
		h.assertTrue(EraOneMk3Moves.OIL_MAX == 100f && EraOneMk3Moves.OIL_DRAIN_PER_SECOND == 5f && EraOneMk3Moves.OIL_RECHARGE_PER_SECOND == 3f
				&& EraOneMk3Moves.OIL_BURN_DAMAGE == 8f && EraOneMk3Moves.OIL_PATCH_RADIUS > 2.0, "Oil: 100, 5/s, +3/s, 8/s burning, bigger puddles");
		h.assertTrue(EraOneMk3Moves.UNIBEAM_DAMAGE == 20f && EraOneMk3Moves.UNIBEAM_TICKS == 40 && EraOneMk3Moves.UNIBEAM_PULSE_TICKS == 5
				&& EraOneMk3Moves.UNIBEAM_RANGE == 24.0, "Unibeam 20 every 0.25 s for 2 s, 24 blocks");
		h.assertTrue(EraOneMk3Moves.HOVER_STRIKE_DAMAGE == 16f, "Hover Strike 16");
		h.assertTrue(EraOneMk3Moves.TURBO_RAM_DAMAGE == 15f && EraOneMk3Moves.TURBO_RAM_COOLDOWN_TICKS == 140, "Turbo Ram 15, cd 7 s");
		h.assertTrue(IronManComicKit.energyCost("e1mk3_repulsor") == 8f && IronManComicKit.energyCost("e1mk3_repulsor_barrage") == 2f
				&& IronManComicKit.energyCost("e1mk3_servo_punch") == 10f && IronManComicKit.energyCost("e1mk3_dive_strike") == 20f
				&& IronManComicKit.energyCost(EraOneMk3Moves.OIL_ID) == 0f && IronManComicKit.energyCost(EraOneMk3Moves.UNIBEAM_ID) == 30f
				&& IronManComicKit.energyCost("e1mk3_jet_boost") == 8f && IronManComicKit.energyCost(EraOneMk3Moves.HOVER_STRIKE_ID) == 15f
				&& IronManComicKit.energyPerSecond(EraOneMk3Moves.TRACTOR_ID) == 4f && IronManComicKit.energyCost(EraOneMk3Moves.POWER_TAP_ID) == 0f,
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
	public void repulsorBarrageIsTenShotsOfSeven(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity t = husk(h, p, 0, 4);
		float e0 = IronManEnergy.energy(p, MK3);
		h.assertTrue(edge(p, "e1mk3_repulsor_barrage", true), "the press fires the first shot (cooldown + its energy from the router)");
		h.runAfterDelay(EraOneMk3Moves.BARRAGE_SHOTS * EraOneMk3Moves.BARRAGE_INTERVAL_TICKS + 4, () -> {
			near(h, lost(t), EraOneMk3Moves.BARRAGE_SHOTS * EraOneMk3Moves.BARRAGE_SHOT_DAMAGE, "10 x 7");
			h.assertFalse(EraOneMk3Moves.barraging(p), "done after ten");
			nearPlus(h, IronManEnergy.energy(p, MK3), e0 - (EraOneMk3Moves.BARRAGE_SHOTS - 1) * EraOneMk3Moves.BARRAGE_SHOT_ENERGY, 6f, "shots 2-10 paid 2 each here (+ one or two reactor regen pulses, tick-alignment dependent)");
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
	public void servoPunchHitsFifteen(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity t = husk(h, p, 0, 2.5);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 2, false), "the punch fires");
		near(h, lost(t), 15f, "Servo Punch");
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
		near(h, lost(t), 15f, "the flying punch");
		h.assertTrue(p.getDeltaMovement().z > 0.8, "the suit is carried at the target, got " + p.getDeltaMovement());
		h.assertTrue(EraOneMk3Moves.fallSafe(p), "no fall damage after it");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void diveStrikeOnTheGroundHopsAndSlamsTwentyWithinThree(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity in = husk(h, p, 2.5, 0);
		LivingEntity out = husk(h, p, 0, 3.8);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 2, true), "the dive fires");
		h.assertTrue(EraOneMk3Moves.diving(p) && p.getDeltaMovement().y > 0.4, "a hop first");
		h.runAfterDelay(EraOneMk3Moves.DIVE_HOP_MIN_TICKS + 3, () -> {
			h.assertFalse(EraOneMk3Moves.diving(p), "slammed on landing");
			near(h, lost(in), 20f, "within 3");
			near(h, lost(out), 0f, "past 3 on the ground");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void diveStrikeFromTheAirSlamsTwentyWithinFour(GameTestHelper h) {
		ServerPlayer p = tony(h);
		p.setOnGround(false);
		LivingEntity in = husk(h, p, 3.5, 0);
		LivingEntity out = husk(h, p, 0, 4.9);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 2, true), "the dive fires");
		h.assertTrue(p.getDeltaMovement().y < -1.5, "rockets straight down, got " + p.getDeltaMovement());
		h.runAfterDelay(3, () -> p.setOnGround(true));
		h.runAfterDelay(7, () -> {
			h.assertFalse(EraOneMk3Moves.diving(p), "slammed on touching down");
			near(h, lost(in), 20f, "within 4");
			near(h, lost(out), 0f, "past 4");
			h.assertTrue(EraOneMk3Moves.fallSafe(p), "no fall damage");
			leave(h, p);
			h.succeed();
		});
	}

	// ================================================================== Z (round 3: hold to spray, oil reserve) / Shift+Z (Unibeam)

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 140)
	public void oilSprayDrainsFiveASecondLaysOilAndRefillsThreeASecondToAHundred(GameTestHelper h) {
		ServerPlayer p = tony(h);
		p.setXRot(22f); // round 4: the reach is 7 now -- aim down a little so it lands on this test's own floor (~4 ahead)
		EraOneMk3Moves.setOilForTests(p, 100f);
		h.assertFalse(edge(p, EraOneMk3Moves.OIL_ID, true), "the press starts the spray (always false for the router)");
		h.assertTrue(EraOneMk3Moves.spraying(p), "spraying while Z is held");
		h.runAfterDelay(20, () -> {
			near(h, EraOneMk3Moves.oil(p), 100f - EraOneMk3Moves.OIL_DRAIN_PER_SECOND, "5 oil a second while spraying");
			java.util.List<Vec3> puddles = EraOneMk3Moves.puddles(p);
			h.assertTrue(!puddles.isEmpty(), "oil laid on the ground");
			Vec3 at = puddles.get(0);
			h.assertTrue(at.z > p.getZ() + 1.0, "the puddle is ahead, got " + at);
			h.assertTrue(h.getLevel().getBlockState(BlockPos.containing(at.x, at.y + 0.1, at.z)).isAir(), "no blocks placed");
			h.assertTrue(EraOneMk3Moves.puddleRadius(p, at) > EraOneMk3Moves.OIL_PATCH_RADIUS, "spraying on it grows the puddle");
			h.assertTrue(EraOneMk3Moves.puddleRadius(p, at) <= EraOneMk3Moves.OIL_PATCH_MAX_RADIUS, "up to 3");
			edge(p, EraOneMk3Moves.OIL_ID, false);
			h.assertFalse(EraOneMk3Moves.spraying(p), "let go: the spray stops");
			float stopped = EraOneMk3Moves.oil(p);
			h.runAfterDelay(20, () -> {
				near(h, EraOneMk3Moves.oil(p) - stopped, EraOneMk3Moves.OIL_RECHARGE_PER_SECOND, "3 oil a second back");
				EraOneMk3Moves.setOilForTests(p, 99.5f);
				h.runAfterDelay(20, () -> {
					h.assertTrue(EraOneMk3Moves.oil(p) == EraOneMk3Moves.OIL_MAX, "capped at 100, got " + EraOneMk3Moves.oil(p));
					h.assertTrue(EraOneMk3Moves.oilSynced(TonyStark.state(p)) == EraOneMk3Moves.OIL_MAX, "the HUD copy reads full");
					leave(h, p);
					h.succeed();
				});
			});
		});
	}

	/**
	 * v0.17.7 round 4 (user: "when player sprint flies and sprays oil the trail it makes isn't connected"): squirts landing far
	 * apart (sprint-flying at 1.6 b/t, one every {@code OIL_SPRAY_EVERY_TICKS}) oil the whole path between them -- no gap over 1.5.
	 */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void oilTrailStaysConnectedAtSprintFlightSpeed(GameTestHelper h) {
		ServerPlayer p = tony(h);
		BlockPos o = h.absolutePos(BlockPos.ZERO);
		double y = p.getY();
		double step = 1.6 * EraOneMk3Moves.OIL_SPRAY_EVERY_TICKS;
		h.assertTrue(step > EraOneMk3Moves.OIL_TRAIL_SPACING * 2, "the squirts land well apart at sprint speed");
		for (double z = 0.5; z <= 7.5; z += step) {
			EraOneMk3Moves.squirtForTests(p, new Vec3(o.getX() + 3.5, y, o.getZ() + z));
		}
		java.util.List<Vec3> pts = new java.util.ArrayList<>(EraOneMk3Moves.puddles(p));
		pts.sort(java.util.Comparator.comparingDouble(v -> v.z));
		h.assertTrue(pts.size() >= 7, "a puddle about every block along the path, got " + pts.size());
		h.assertTrue(pts.get(0).z - o.getZ() < 0.6 && pts.get(pts.size() - 1).z - o.getZ() > 6.0, "from the first squirt to the last");
		for (int i = 1; i < pts.size(); i++) {
			double gap = pts.get(i).z - pts.get(i - 1).z;
			h.assertTrue(gap <= 1.5, "no gap over 1.5 along the trail, got " + gap + " at " + pts.get(i));
			h.assertTrue(Math.abs(pts.get(i).y - y) < 0.01, "each one on the floor");
		}
		// the drawn width covers the gaps: every point on the path is inside a puddle (what slows / burns = what is drawn)
		for (double z = 0.6; z <= pts.get(pts.size() - 1).z - o.getZ(); z += 0.25) {
			h.assertTrue(coveredAt(p, o.getX() + 3.5, o.getZ() + z), "oil all along the path at z " + z);
		}
		leave(h, p);
		h.succeed();
	}

	/** v0.17.7 round 4 (user: "remove the unfolding percentage please"): the attache unfold's "Unfolding... x%" readout is gone. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void attacheUnfoldShowsNoPercentage(GameTestHelper h) {
		net.minecraft.locale.Language lang = net.minecraft.locale.Language.getInstance();
		h.assertFalse(lang.has("message.projecthero.ironman.e1mk3.unfolding"), "no unfolding percent text");
		h.assertTrue(lang.has("message.projecthero.ironman.e1mk3.unfolded") && lang.has("message.projecthero.ironman.e1mk3.unfold_cancelled"),
				"the done / stopped messages stay");
		h.succeed();
	}

	private static boolean coveredAt(ServerPlayer p, double x, double z) {
		for (Vec3 c : EraOneMk3Moves.puddles(p)) {
			double r = EraOneMk3Moves.puddleRadius(p, c);
			if ((c.x - x) * (c.x - x) + (c.z - z) * (c.z - z) <= r * r) {
				return true;
			}
		}
		return false;
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void oilSprayRefusesWhenEmptyAndStopsWhenItRunsDry(GameTestHelper h) {
		ServerPlayer p = tony(h);
		EraOneMk3Moves.setOilForTests(p, 0f);
		edge(p, EraOneMk3Moves.OIL_ID, true);
		h.assertFalse(EraOneMk3Moves.spraying(p), "no oil: refused");
		h.assertTrue(EraOneMk3Moves.oilSynced(TonyStark.state(p)) == 0f, "the HUD copy reads 0");
		edge(p, EraOneMk3Moves.OIL_ID, false);
		EraOneMk3Moves.setOilForTests(p, 1.2f);
		edge(p, EraOneMk3Moves.OIL_ID, true);
		h.assertTrue(EraOneMk3Moves.spraying(p), "a little left: it sprays");
		h.runAfterDelay(10, () -> {
			h.assertFalse(EraOneMk3Moves.spraying(p), "ran dry: the spray stops by itself while Z is still held");
			h.assertTrue(EraOneMk3Moves.oil(p) < 1.0f, "dry, got " + EraOneMk3Moves.oil(p));
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void oilSlowsAndARepulsorBlastBlowsItUpThenItBurnsEightASecond(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity t = husk(h, p, 0, 4);
		EraOneMk3Moves.layOilForTests(p, new Vec3(t.getX(), p.getY(), t.getZ()));
		h.runAfterDelay(3, () -> {
			MobEffectInstance slow = t.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
			h.assertTrue(slow != null && slow.getAmplifier() == EraOneMk3Moves.OIL_SLOW_AMPLIFIER, "Slowness III on the oil");
			h.assertFalse(EraOneMk3Moves.slickBurning(p), "not lit yet");
			h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 1, false), "a Repulsor Blast into it");
			h.assertTrue(EraOneMk3Moves.slickBurning(p), "the blast lit the oil");
			float afterShot = lost(t);
			near(h, afterShot, 12f + EraOneMk3Moves.OIL_EXPLOSION_DAMAGE, "the shot (12) + the oil explosion (10)");
			h.assertTrue(p.getHealth() >= p.getMaxHealth() - 0.01f, "never the wearer");
			h.runAfterDelay(EraOneMk3Moves.OIL_BURN_EVERY * 2 + 2, () -> {
				h.assertTrue(lost(t) - afterShot >= 2 * EraOneMk3Moves.OIL_BURN_DAMAGE - 0.6f, "8 a second in the burning oil, got "
						+ (lost(t) - afterShot));
				h.assertTrue(t.getRemainingFireTicks() > 0, "and set alight");
				h.assertTrue(p.getHealth() >= p.getMaxHealth() - 0.01f, "the fire never hurts the wearer");
				leave(h, p);
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void oilCatchesFireAndItSpreadsAlongTouchingPuddles(GameTestHelper h) {
		ServerPlayer p = tony(h);
		// all inside this test's own 8 x 8 (a puddle out past the walls sits in the next test's space and gets lit there)
		BlockPos o = h.absolutePos(BlockPos.ZERO);
		Vec3 a = new Vec3(o.getX() + 0.5, p.getY(), o.getZ() + 0.5);
		Vec3 b = new Vec3(o.getX() + 0.5, p.getY(), o.getZ() + 5.0); // 4.5 apart: the edges overlap
		Vec3 far = new Vec3(o.getX() + 7.5, p.getY(), o.getZ() + 7.5); // over 7 from b: never touches
		EraOneMk3Moves.layOilForTests(p, a);
		EraOneMk3Moves.layOilForTests(p, b);
		EraOneMk3Moves.layOilForTests(p, far);
		h.assertTrue(EraOneMk3Moves.puddles(p).size() == 3, "three puddles");
		h.getLevel().setBlockAndUpdate(BlockPos.containing(a.x + 1, a.y + 0.1, a.z), Blocks.FIRE.defaultBlockState());
		h.runAfterDelay(6 + EraOneMk3Moves.OIL_SPREAD_TICKS + 3, () -> {
			h.assertTrue(EraOneMk3Moves.puddleBurning(p, a), "any fire lights it");
			h.assertTrue(EraOneMk3Moves.puddleBurning(p, b), "the fire ran on into the touching puddle");
			h.assertFalse(EraOneMk3Moves.puddleBurning(p, far), "a puddle far away stays unlit");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void unibeamPiercesTwelveEveryQuarterSecondForTwoSecondsAndReportsToBeamClash(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity near = husk(h, p, 0, 3);
		LivingEntity behind = husk(h, p, 0, 6);
		LivingEntity aside = husk(h, p, 3.5, 3);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 4, true), "the Unibeam fires");
		h.assertTrue(EraOneMk3Moves.unibeaming(p), "firing");
		near(h, lost(near), EraOneMk3Moves.UNIBEAM_DAMAGE, "the first pulse with the press");
		near(h, lost(behind), EraOneMk3Moves.UNIBEAM_DAMAGE, "it pierces");
		h.assertTrue(com.projecthero.mod.beamclash.BeamClash.reportedWithin(p, 1), "the live beam reports itself to BeamClash");
		h.runAfterDelay(EraOneMk3Moves.UNIBEAM_TICKS + 3, () -> {
			h.assertFalse(EraOneMk3Moves.unibeaming(p), "over after 2 s");
			float want = (EraOneMk3Moves.UNIBEAM_TICKS / EraOneMk3Moves.UNIBEAM_PULSE_TICKS) * EraOneMk3Moves.UNIBEAM_DAMAGE;
			near(h, lost(near), want, "12 every 0.25 s for 2 s");
			near(h, lost(aside), 0f, "nothing off to the side");
			h.assertFalse(TonyStark.abilityReady(p, MK3, EraOneMk3Moves.UNIBEAM_ID), "its 15 s cooldown runs");
			leave(h, p);
			h.succeed();
		});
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
	public void hoverStrikeRisesLocksOnThenDivesThroughForFourteen(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity t = husk(h, p, 0, 5);
		LivingEntity aside = husk(h, p, 3.5, 2);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 3, true), "the Hover Strike fires (from the ground too)");
		h.assertTrue(EraOneMk3Moves.strikePhase(p) == 1 && p.getDeltaMovement().y > 0.3, "rising into the hover, got " + p.getDeltaMovement());
		h.assertTrue(EraOneMk3Moves.fallSafe(p), "no fall damage");
		near(h, lost(t), 0f, "nothing hit while it hovers");
		h.runAfterDelay(EraOneMk3Moves.HOVER_STRIKE_HOVER_TICKS + 1, () -> {
			h.assertTrue(EraOneMk3Moves.strikePhase(p) == 2, "diving at the lock");
			h.assertTrue(p.getDeltaMovement().z > 1.0, "jetting toward the target, got " + p.getDeltaMovement());
			h.runAfterDelay(10, () -> {
				near(h, lost(t), EraOneMk3Moves.HOVER_STRIKE_DAMAGE, "16 to the locked target on the path");
				near(h, lost(aside), 0f, "nothing off the path");
				h.assertTrue(EraOneMk3Moves.strikePhase(p) == 0, "done");
				h.assertFalse(TonyStark.abilityReady(p, MK3, EraOneMk3Moves.HOVER_STRIKE_ID), "its 6 s cooldown runs");
				leave(h, p);
				h.succeed();
			});
		});
	}

	// ================================================================== V

	/** v0.17.7 (user): "replace the Magnetic Pull ability with the Mark 4's tractor beam" -- the same beam on the Mk III's V. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void mk3TractorBeamIsTheMk4BeamOnV(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertFalse(IronManComicRouter.fireForTests(p, mk3(), 5, false), "nothing aimed at: refused");
		h.assertTrue(TonyStark.abilityReady(p, MK3, EraOneMk3Moves.TRACTOR_ID), "no cooldown after a refusal");
		LivingEntity t = husk(h, p, 0, 4);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 5, false), "latches");
		h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.tractorHeld(p) == t, "holding the husk");
		h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.tractorSynced(TonyStark.state(p)) > 0f,
				"the hold distance is synced for the HUD / scroll wheel");
		float e0 = IronManEnergy.energy(p, MK3);
		h.runAfterDelay(20, () -> {
			h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.tractorHeld(p) == t, "still held on the Mk III's own tick");
			float spent = e0 - IronManEnergy.energy(p, MK3);
			h.assertTrue(spent > 1.5f && spent < 4.6f, "about 4 energy a second (less the regen), spent " + spent);
			edge(p, EraOneMk3Moves.TRACTOR_ID, true);
			h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.tractorHeld(p) == null, "V again lets go");
			h.assertFalse(TonyStark.abilityReady(p, MK3, EraOneMk3Moves.TRACTOR_ID), "the Mk III's own cooldown runs from the release");
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.17.7 (user): "the oil slick affects its own user too" -- the wearer is slowed in their own oil and burns in it. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void oilSlowsAndBurnsItsOwnWearerToo(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity t = husk(h, p, 0, 4);
		EraOneMk3Moves.layOilForTests(p, p.position());
		EraOneMk3Moves.layOilForTests(p, new Vec3(t.getX(), p.getY(), t.getZ())); // 4 apart: the two puddles touch
		h.runAfterDelay(3, () -> {
			MobEffectInstance slow = p.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
			h.assertTrue(slow != null && slow.getAmplifier() == EraOneMk3Moves.OIL_SLOW_AMPLIFIER, "Slowness III in your own oil");
			h.assertTrue(IronManComicRouter.fireForTests(p, mk3(), 1, false), "a Repulsor Blast into the oil under the husk");
			h.assertTrue(EraOneMk3Moves.slickBurning(p), "lit");
			float hp = p.getHealth();
			h.runAfterDelay(EraOneMk3Moves.OIL_SPREAD_TICKS + EraOneMk3Moves.OIL_BURN_EVERY + 4, () -> {
				h.assertTrue(p.getRemainingFireTicks() > 0 || p.getHealth() < hp - 0.5f,
						"the fire spread to your own puddle and burns you (fire " + p.getRemainingFireTicks() + ", hp " + p.getHealth() + ")");
				EraOneMk3Moves.clearOilForTests(p);
				p.clearFire();
				leave(h, p);
				h.succeed();
			});
		});
	}

	/**
	 * v0.17.7 (user): Mk III flight 15 b/s, 30 sprinting; a double tap of sprint while sprint-flying is the 45 b/s boost
	 * ({@code IronManSprintBoost}, generic per suit), on with no time limit until the sprint flight ends.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void mk3FlightIsFifteenThirtyAndTheSprintBoostFortyFive(GameTestHelper h) {
		ServerPlayer p = tony(h);
		IronManSuit suit = mk3();
		h.assertTrue(suit.flightNormalBps() == 15.0 && suit.flightSprintBps() == 30.0, "15 b/s cruise, 30 sprinting");
		h.assertTrue(com.projecthero.mod.ironman.IronManSprintBoost.speedFor(MK3) == 45.0, "45 b/s boosted");
		h.assertFalse(com.projecthero.mod.ironman.IronManSprintBoost.request(p), "not flying: no boost");
		IronManFlight.setFlying(p, true);
		h.assertFalse(com.projecthero.mod.ironman.IronManSprintBoost.request(p), "flying but not sprinting: no boost");
		p.setSprinting(true);
		h.assertTrue(com.projecthero.mod.ironman.IronManSprintBoost.request(p), "sprint-flying: the double tap boosts");
		h.assertTrue(com.projecthero.mod.ironman.IronManSprintBoost.on(p) && com.projecthero.mod.ironman.IronManSprintBoost.boosting(p), "boosting");
		double k = com.projecthero.mod.ironman.IronManSprintBoost.multiplier(p, suit, true);
		h.assertTrue(Math.abs(k - 1.5) < 1.0e-6, "x1.5 on the 30 b/s sprint, got " + k);
		var tune = com.projecthero.mod.flight.DirectionalFlightModel.ironManSuit(suit.flightSpeed(), suit.flightAcceleration(),
				suit.maxFlightSpeedMps(), suit.flightCruiseFor(true), true, false, k);
		h.assertTrue(Math.abs(tune.speed() * 20.0 - 45.0) < 1.0e-6, "flies at 45 b/s, got " + tune.speed() * 20.0);
		var cruise = com.projecthero.mod.flight.DirectionalFlightModel.ironManSuit(suit.flightSpeed(), suit.flightAcceleration(),
				suit.maxFlightSpeedMps(), suit.flightCruiseFor(false), false, false, 1.0);
		h.assertTrue(Math.abs(cruise.speed() * 20.0 - 15.0) < 1.0e-6, "cruises at 15 b/s, got " + cruise.speed() * 20.0);
		com.projecthero.mod.ironman.IronManSprintBoost.tick(p);
		h.assertTrue(com.projecthero.mod.ironman.IronManSprintBoost.on(p), "no time limit while the sprint flight lasts");
		p.setSprinting(false);
		com.projecthero.mod.ironman.IronManSprintBoost.tick(p);
		h.assertFalse(com.projecthero.mod.ironman.IronManSprintBoost.on(p), "ends with the sprint flight");
		leave(h, p);
		h.succeed();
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
		// v0.17.7 (user) animations: the pieces join one by one (out from the chest, helmet last) -- not the whole suit at 1.5 s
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
			// (+ up to 3 of reactor regen / a neighbouring test's charging in those 4 ticks -- seen once in a full run: 182 for 180)
			float want = IronManEnergy.capacity(MK3) * EraOneMk3Moves.LIGHTNING_SHARE;
			h.assertTrue(got > want - 1f && got < want + 3f, "+15% for a strike within 8, got " + got);
			leave(h, p);
			h.succeed();
		});
	}
	// ------------------------------------------------------------------ v0.17.7 (user) Mark 3 flight look

	/**
	 * v0.17.7 (user: "players stand up straight when flying straight down instead of leaning down, please fix that"): a fast dive
	 * straight down (no horizontal speed, no sprint, no forward speed) lays the body head-first along it; the lean rises smoothly
	 * (never falls) with the path pitch from level to vertical at dive speed; a straight-up climb stays upright; a slow sink and a
	 * still hover stay upright; the landing flare still stands him up.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void steepDiveLeansDownAlongThePath(GameTestHelper h) {
		final double speed = 0.75; // the Mk III's 15 b/s cruise, blocks a tick
		float wDown = com.projecthero.mod.ironman.Mk3FlightLook.pathWeight(0.0, -speed);
		h.assertTrue(wDown > 0.99f, "a fast straight-down dive is all path: " + wDown);
		float straightDown = com.projecthero.mod.ironman.Mk3FlightLook.targetLean(0f, 0f, 0f, 0f,
				com.projecthero.mod.ironman.Mk3FlightLook.pathDive(0.0, -speed), wDown);
		h.assertTrue(straightDown > 150f, "straight down tips him head-first, got " + straightDown);
		// smooth: every 5 degrees from level to straight down, at the same speed, the lean never drops and never jumps
		float prev = -1000f;
		for (int deg = 0; deg <= 90; deg += 5) {
			double rad = Math.toRadians(deg);
			double hz = speed * Math.cos(rad);
			double vy = -speed * Math.sin(rad);
			float fwd = (float) Math.min(1.0, hz / speed);
			float w = com.projecthero.mod.ironman.Mk3FlightLook.pathWeight(hz, vy);
			float lean = com.projecthero.mod.ironman.Mk3FlightLook.targetLean(fwd, 0f, 0f, 0f,
					com.projecthero.mod.ironman.Mk3FlightLook.pathDive(hz, vy), w);
			h.assertTrue(lean >= prev - 0.01f, "the lean never drops diving steeper: " + deg + " deg -> " + lean + " after " + prev);
			if (prev > -1000f) {
				h.assertTrue(lean - prev < 25f, "no jump at " + deg + " deg: " + prev + " -> " + lean);
			}
			prev = lean;
		}
		// straight up: along the path is upright
		float wUp = com.projecthero.mod.ironman.Mk3FlightLook.pathWeight(0.0, speed);
		float up = com.projecthero.mod.ironman.Mk3FlightLook.targetLean(0f, 0f, 0f, 0f,
				com.projecthero.mod.ironman.Mk3FlightLook.pathDive(0.0, speed), wUp);
		h.assertTrue(Math.abs(up) < 5f, "straight up stays upright: " + up);
		// slow sinking / a still hover: no path lean
		h.assertTrue(com.projecthero.mod.ironman.Mk3FlightLook.pathWeight(0.0, -0.1) == 0f, "a slow sink is not a dive");
		h.assertTrue(com.projecthero.mod.ironman.Mk3FlightLook.pathWeight(0.0, 0.0) == 0f, "a hover is not a dive");
		h.assertTrue(com.projecthero.mod.ironman.Mk3FlightLook.pathWeight(speed, 0.0) == 0f, "level flight is not a dive");
		// the landing flare still wins
		float flared = com.projecthero.mod.ironman.Mk3FlightLook.targetLean(0f, 0f, 0f, 1f, 90f, 1f);
		h.assertTrue(Math.abs(flared - com.projecthero.mod.ironman.Mk3FlightLook.LEAN_FLARE) < 0.01f, "the landing flare stands him up: " + flared);
		// the five-argument form (no path) is unchanged
		h.assertTrue(com.projecthero.mod.ironman.Mk3FlightLook.targetLean(1f, 1f, 0f, 0f, 30f) == com.projecthero.mod.ironman.Mk3FlightLook
				.targetLean(1f, 1f, 0f, 0f, 30f, 0f), "no path = the old lean");
		h.succeed();
	}

	/**
	 * The Mk III flight look (Mk3FlightLook): flat out the body lies along the path (a dive tips it past 90, a climb stands it up), a
	 * brake throws it back, the bank follows the turn and is capped; the thrusters react -- the outer hand burns harder in a turn, the
	 * palms blaze braking, climbing burns harder than sinking, a launch is full blast, and every value stays in range.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void mk3FlightLookReactsToMotion(GameTestHelper h) {
		float level = com.projecthero.mod.ironman.Mk3FlightLook.targetLean(1f, 1f, 0f, 0f, 0f);
		float dive = com.projecthero.mod.ironman.Mk3FlightLook.targetLean(1f, 1f, 0f, 0f, 30f);
		float climb = com.projecthero.mod.ironman.Mk3FlightLook.targetLean(1f, 1f, 0f, 0f, -45f);
		h.assertTrue(Math.abs(level - com.projecthero.mod.ironman.Mk3FlightLook.LEAN_SPRINT) < 0.01f, "flat out lies flat: " + level);
		h.assertTrue(dive > level && climb < level, "the body follows the path: dive " + dive + " climb " + climb);
		h.assertTrue(com.projecthero.mod.ironman.Mk3FlightLook.targetLean(0f, 0f, 0f, 0f, 0f) == 0f, "a still hover stands upright");
		h.assertTrue(com.projecthero.mod.ironman.Mk3FlightLook.targetLean(0.5f, 0f, 1f, 0f, 0f) < 0f, "a brake leans back");
		float cruise = com.projecthero.mod.ironman.Mk3FlightLook.targetLean(0.6f, 0f, 0f, 0f, 0f);
		h.assertTrue(cruise > 15f && cruise < 45f, "cruising leans forward: " + cruise);
		float right = com.projecthero.mod.ironman.Mk3FlightLook.targetBank(9f, 0f, 1f);
		h.assertTrue(right > 30f && right <= com.projecthero.mod.ironman.Mk3FlightLook.BANK_FAST_MAX, "turning right banks right: " + right);
		h.assertTrue(com.projecthero.mod.ironman.Mk3FlightLook.targetBank(-9f, 0f, 1f) == -right, "symmetric");
		h.assertTrue(Math.abs(com.projecthero.mod.ironman.Mk3FlightLook.targetBank(50f, 1f, 0f)) <= com.projecthero.mod.ironman.Mk3FlightLook.BANK_HOVER_MAX,
				"hover bank capped");
		h.assertTrue(Math.abs(com.projecthero.mod.ironman.Mk3FlightLook.cameraRoll(48f)) <= com.projecthero.mod.ironman.Mk3FlightLook.CAMERA_ROLL_MAX,
				"camera roll gentle");
		float[] hover = new float[4], turn = new float[4], brake = new float[4], up = new float[4], down = new float[4], launch = new float[4];
		com.projecthero.mod.ironman.Mk3FlightLook.thrust(0f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, hover);
		com.projecthero.mod.ironman.Mk3FlightLook.thrust(0.8f, 0f, 0f, 0f, 0f, 1f, 0f, 1f, 0f, 0f, 0f, 0f, turn);
		com.projecthero.mod.ironman.Mk3FlightLook.thrust(0.4f, 0f, 0f, -1f, 0f, 0f, 0.3f, 0f, 1f, 0f, 0f, 0f, brake);
		com.projecthero.mod.ironman.Mk3FlightLook.thrust(0f, 0f, 1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, up);
		com.projecthero.mod.ironman.Mk3FlightLook.thrust(0f, 0f, -1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, down);
		com.projecthero.mod.ironman.Mk3FlightLook.thrust(0f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f, 0f, launch);
		int rp = com.projecthero.mod.ironman.Mk3FlightLook.R_PALM, lp = com.projecthero.mod.ironman.Mk3FlightLook.L_PALM;
		int rb = com.projecthero.mod.ironman.Mk3FlightLook.R_BOOT;
		h.assertTrue(hover[rp] == hover[lp] && hover[rp] > 0.5f, "hover: steady even palms " + hover[rp]);
		h.assertTrue(turn[lp] > turn[rp] * 1.5f, "turning right: the outer (left) hand burns harder " + turn[lp] + " / " + turn[rp]);
		h.assertTrue(brake[rp] > hover[rp] && brake[rb] < hover[rb] + 0.3f, "braking: palms blaze " + brake[rp]);
		h.assertTrue(up[rb] > down[rb] && up[rp] > down[rp], "climbing burns harder than sinking");
		h.assertTrue(launch[rb] > hover[rb] + 0.5f, "a launch is full blast");
		for (float[] a : new float[][] { hover, turn, brake, up, down, launch }) {
			for (float v : a) {
				h.assertTrue(v >= 0.18f && v <= 2.2f, "thrust in range " + v);
			}
		}
		h.assertTrue(com.projecthero.mod.ironman.Mk3FlightLook.launch(3f) == 1f && com.projecthero.mod.ironman.Mk3FlightLook.launch(20f) == 0f,
				"the launch swells then releases");
		h.assertTrue(com.projecthero.mod.ironman.Mk3FlightLook.flare(1.0, -0.3) > 0.5f && com.projecthero.mod.ironman.Mk3FlightLook.flare(1.0, 0.1) == 0f
				&& com.projecthero.mod.ironman.Mk3FlightLook.flare(8.0, -0.3) == 0f, "flares only sinking near the ground");
		h.succeed();
	}

	/**
	 * v0.17.7 (user: "Give the mark 3s improved flight to every iron man armour please"): every suit flies with the Mk III look (bare
	 * Repulsor Boots keep theirs), each tuned to its own speeds: the Mk III keeps its numbers, a suit's cruise / sprint come from its
	 * own flight speeds, the suits without sprint flight (Hulkbuster, Mk I, Mk II glide) never lie flat, the Hulkbuster leans and banks
	 * shallower with smaller limb offsets.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void everySuitFliesWithTheMk3Look(GameTestHelper h) {
		for (com.projecthero.mod.ironman.suit.IronManSuit suit : com.projecthero.mod.ironman.suit.IronManSuits.all()) {
			h.assertTrue(com.projecthero.mod.ironman.Mk3FlightLook.appliesTo(suit.id()), "flies with the Mk III look: " + suit.id());
			com.projecthero.mod.ironman.Mk3FlightLook.Tuning t = com.projecthero.mod.ironman.Mk3FlightLook.tuning(suit.id());
			h.assertTrue(t.cruise() > 0.0 && t.sprint() >= t.cruise(), "sane speeds for " + suit.id() + ": " + t);
			h.assertTrue(t.lean() > 0f && t.lean() <= 1f && t.bank() > 0f && t.bank() <= 1f, "lean / bank in range for " + suit.id());
		}
		h.assertTrue(!com.projecthero.mod.ironman.Mk3FlightLook.appliesTo(null), "bare Repulsor Boots keep their own pose");
		com.projecthero.mod.ironman.Mk3FlightLook.Tuning mk3 = com.projecthero.mod.ironman.Mk3FlightLook.tuning("mark_iii");
		h.assertTrue(Math.abs(mk3.cruise() - com.projecthero.mod.ironman.Mk3FlightLook.CRUISE) < 1.0e-6
				&& Math.abs(mk3.sprint() - com.projecthero.mod.ironman.Mk3FlightLook.SPRINT) < 1.0e-6 && mk3.sprintPose() && mk3.lean() == 1f,
				"the Mk III keeps its own numbers: " + mk3);
		com.projecthero.mod.ironman.Mk3FlightLook.Tuning space = com.projecthero.mod.ironman.Mk3FlightLook.tuning("mark_vii");
		h.assertTrue(Math.abs(space.cruise() - 30.0 / 20.0) < 1.0e-6 && Math.abs(space.sprint() - 60.0 / 20.0) < 1.0e-6,
				"the Mk VIII is normalised against its own 30 / 60 b/s (v0.17.7 flight table): " + space);
		com.projecthero.mod.ironman.Mk3FlightLook.Tuning hb = com.projecthero.mod.ironman.Mk3FlightLook.tuning(com.projecthero.mod.ironman.Mk3FlightLook.HULKBUSTER);
		h.assertTrue(!hb.sprintPose() && hb.lean() < 1f && hb.bank() < 1f && hb.limbs() < 1f, "the Hulkbuster stays heavy: " + hb);
		h.assertTrue(!com.projecthero.mod.ironman.Mk3FlightLook.tuning("mark_1").sprintPose()
				&& !com.projecthero.mod.ironman.Mk3FlightLook.tuning("mark_1_v2").sprintPose(), "no sprint pose for the Mk I / Mk II air moves");
		h.succeed();
	}
}
