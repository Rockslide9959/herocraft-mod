package com.projecthero.mod.gametest;

import com.projecthero.mod.ironman.IronManAirTank;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFaceplate;
import com.projecthero.mod.ironman.IronManPassives;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.IronManComicRouter;
import com.projecthero.mod.ironman.ability.era1.EraOneMk12State;
import com.projecthero.mod.ironman.ability.era1.EraOneMk1Smoke;
import com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves;
import com.projecthero.mod.ironman.ability.era1.IronManEraOne;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user-approved) the Mk IV Hydro moveset ({@code EraOneMk4Moves}, {@code mixin.LivingEntityHydroWalkMixin}) -- the
 * passives and one test per move checking what it does on the server and its number from the user's table.
 *
 * <p>Layout: a stone floor at relative y 1, the wearer standing on it at (3, 2, 1) facing +Z, targets in front (NoAI husks with no
 * armour and 200 HP, so every point of damage shows). Mock players never move themselves, so a launch / pull is checked on the
 * velocity it sets; the underwater walking is checked by running {@code travel} on the mock player.
 */
public class EraOneMk4GameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final float HP = 200f;
	private static final String MK4 = EraOneMk4Moves.SUIT;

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
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(MK4, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, MK4);
		IronManEnergy.setIntegrity(p, MK4, IronManEnergy.maxIntegrity(MK4));
		IronManEnergy.setEnergy(p, MK4, IronManEnergy.capacity(MK4));
		EraOneMk4Moves.eelFieldForTests(p, false); // the move tests count only the move (the Eel Field has its own tests)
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

	private static void near(GameTestHelper h, float got, float want, String what) {
		h.assertTrue(Math.abs(got - want) < 0.6f, what + ": want " + want + ", got " + got);
	}

	/** {@code got} is {@code want}, or up to {@code slack} above it (the reactor regens while a move runs). */
	private static void nearPlus(GameTestHelper h, float got, float want, float slack, String what) {
		h.assertTrue(got >= want - 0.6f && got <= want + slack, what + ": want " + want + " (+" + slack + "), got " + got);
	}

	private static IronManSuit mk4() {
		return IronManSuits.byId(MK4);
	}

	private static boolean fire(ServerPlayer p, int slot, boolean shift) {
		return IronManComicRouter.fireForTests(p, mk4(), slot, shift);
	}

	/** Fire a move by id straight through the Era I registry (no cooldown check -- for a HOLD edge). */
	private static boolean edge(ServerPlayer p, String id, boolean pressed) {
		return IronManEraOne.fire(p, mk4(), IronManComicKit.byId(id), pressed);
	}

	/** Water in the two blocks the wearer stands in (and the fluid flags brought up to date). */
	private static void water(GameTestHelper h, ServerPlayer p) {
		BlockPos feet = p.blockPosition();
		h.getLevel().setBlockAndUpdate(feet, Blocks.WATER.defaultBlockState());
		h.getLevel().setBlockAndUpdate(feet.above(), Blocks.WATER.defaultBlockState());
		p.baseTick();
		p.baseTick(); // "was under water" is last tick's eye state
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	private static boolean hasModifier(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, String id) {
		return p.getAttribute(a).getModifier(ResourceLocation.fromNamespaceAndPath("projecthero", id)) != null;
	}

	// ------------------------------------------------------------------ the kit

	@GameTest(template = EMPTY_STRUCTURE)
	public void mk4KitIsTheApprovedTable(GameTestHelper h) {
		String[][] ids = {
				{ EraOneMk4Moves.AIR_BLAST_ID, EraOneMk4Moves.CANNON_ID }, { EraOneMk4Moves.MISSILE_ID, EraOneMk4Moves.WHIRLPOOL_ID },
				{ EraOneMk4Moves.JETS_ID, EraOneMk4Moves.DIVE_ID }, { EraOneMk4Moves.HARPOON_ID, EraOneMk4Moves.CRUSH_ID },
				{ EraOneMk4Moves.INK_ID, EraOneMk4Moves.TRACTOR_ID }, { EraOneMk4Moves.SONAR_ID, null } };
		IronManComicKit.Kit kit = IronManComicKit.kit(MK4);
		for (int slot = 1; slot <= 6; slot++) {
			IronManComicKit.Key key = kit.key(slot);
			h.assertTrue(key.tap().id().equals(ids[slot - 1][0]), "slot " + slot + " tap is " + ids[slot - 1][0] + ", got " + key.tap().id());
			h.assertTrue(ids[slot - 1][1] == null ? key.shift() == null : key.shift().id().equals(ids[slot - 1][1]),
					"slot " + slot + " Shift is " + ids[slot - 1][1]);
		}
		// the user's numbers (round 2: Harpoon 20, Abyssal Crush 60)
		h.assertTrue(EraOneMk4Moves.AIR_BLAST_DAMAGE == 12f && EraOneMk4Moves.AIR_BLAST_COOLDOWN_TICKS == 20, "Repulsor Blast 12, 1 s");
		h.assertTrue(EraOneMk4Moves.CANNON_DAMAGE == 22f && EraOneMk4Moves.CANNON_CHARGE_TICKS == 20 && EraOneMk4Moves.CANNON_COOLDOWN_TICKS == 120,
				"Pressure Cannon 22, 1 s charge, 6 s");
		h.assertTrue(EraOneMk4Moves.MISSILE_DAMAGE == 23f && EraOneMk4Moves.MISSILE_SPLASH_DAMAGE == 12f && EraOneMk4Moves.MISSILE_SPLASH_RADIUS == 3.0
				&& EraOneMk4Moves.MISSILE_BLOCK_POWER == 2.5f && EraOneMk4Moves.MISSILE_COOLDOWN_TICKS == 100, "Underwater Missile 23 / 12 within 3 (round 3), power 2.5, 5 s");
		h.assertTrue(EraOneMk4Moves.WHIRLPOOL_DAMAGE == 3f && EraOneMk4Moves.WHIRLPOOL_HIT_INTERVAL_TICKS == 10 && EraOneMk4Moves.WHIRLPOOL_TICKS == 100
				&& EraOneMk4Moves.whirlpoolRadius(false) == 5.0 && EraOneMk4Moves.whirlpoolRadius(true) == 7.0 && EraOneMk4Moves.WHIRLPOOL_COOLDOWN_TICKS == 280,
				"Whirlpool 3 / 0.5 s for 5 s, radius 5 / 7, 14 s");
		h.assertTrue(EraOneMk4Moves.HARPOON_DAMAGE == 20f && EraOneMk4Moves.HARPOON_RANGE == 24.0 && EraOneMk4Moves.HARPOON_COOLDOWN_TICKS == 120
				&& EraOneMk4Moves.HARPOON_ATTACH_TICKS == 120, "Harpoon 20, 24 blocks, 6 s cooldown, lets go after 6 s");
		h.assertTrue(EraOneMk4Moves.CRUSH_DAMAGE == 60f && EraOneMk4Moves.CRUSH_EDGE_DAMAGE == 20f && EraOneMk4Moves.crushRadius(false) == 8.0
				&& EraOneMk4Moves.crushRadius(true) == 12.0 && EraOneMk4Moves.CRUSH_COOLDOWN_TICKS == 90 * 20 && EraOneMk4Moves.CRUSH_SLOW_TICKS == 80
				&& EraOneMk4Moves.CRUSH_SLOW_AMPLIFIER == 2, "Abyssal Crush 60 -> 20 (the 3:1 falloff kept), 8 / 12, 90 s, Slowness III 4 s");
		h.assertTrue(EraOneMk4Moves.eelFieldRadius(false) == 2.0 && EraOneMk4Moves.eelFieldRadius(true) == 3.5 && EraOneMk4Moves.eelFieldDamage(false) == 4f
				&& EraOneMk4Moves.eelFieldDamage(true) == 6f && EraOneMk4Moves.EEL_FIELD_INTERVAL_TICKS == 10, "Eel Field 4 / 6 every 0.5 s within 2 / 3.5");
		h.assertTrue(EraOneMk4Moves.jetsBlocks(false) == 6.0 && EraOneMk4Moves.jetsBlocks(true) == 16.0 && EraOneMk4Moves.JETS_COOLDOWN_TICKS == 60,
				"Hydro Jets 6 / 16 blocks, 3 s");
		h.assertTrue(EraOneMk4Moves.DIVE_DAMAGE == 15f && EraOneMk4Moves.DIVE_RADIUS == 3.0 && EraOneMk4Moves.DIVE_COOLDOWN_TICKS == 160,
				"Depth Dive 15 within 3 (round 3), 8 s");
		h.assertTrue(EraOneMk4Moves.INK_TICKS == 120 && EraOneMk4Moves.INK_COOLDOWN_TICKS == 280, "Ink 6 s, 14 s");
		h.assertTrue(EraOneMk4Moves.TRACTOR_RANGE == 30.0 && EraOneMk4Moves.TRACTOR_MIN_DISTANCE == 2f && EraOneMk4Moves.TRACTOR_MAX_DISTANCE == 30f
				&& IronManComicKit.energyPerSecond(EraOneMk4Moves.TRACTOR_ID) == 4f, "Tractor 30 blocks, 2-30, 4/s");
		h.assertTrue(EraOneMk4Moves.SONAR_RADIUS == 32.0 && EraOneMk4Moves.SONAR_MARK_TICKS == 120 && EraOneMk4Moves.SONAR_ORE_RADIUS == 16
				&& EraOneMk4Moves.SONAR_COOLDOWN_TICKS == 240, "Sonar 32 / 6 s / ores 16, 12 s");
		h.assertTrue(EraOneMk4Moves.OVERLOAD_HOLD_TICKS == 20 && EraOneMk4Moves.OVERLOAD_COOLDOWN_TICKS == 400, "Overload 1 s hold, 20 s");
		// energy (Mk I-style low costs)
		float[] want = { 8, 20, 15, 20, 10, 60, 8, 15, 15 };
		String[] who = { EraOneMk4Moves.AIR_BLAST_ID, EraOneMk4Moves.CANNON_ID, EraOneMk4Moves.MISSILE_ID, EraOneMk4Moves.WHIRLPOOL_ID,
				EraOneMk4Moves.HARPOON_ID, EraOneMk4Moves.CRUSH_ID, EraOneMk4Moves.JETS_ID, EraOneMk4Moves.DIVE_ID, EraOneMk4Moves.INK_ID };
		for (int i = 0; i < who.length; i++) {
			h.assertTrue(IronManComicKit.energyCost(who[i]) == want[i], who[i] + " costs " + want[i]);
		}
		h.assertTrue(EraOneMk4Moves.SONAR_ENERGY == 10f && EraOneMk4Moves.OVERLOAD_ENERGY == 50f, "sonar 10, overload 50");
		// the old moves are gone (round 2: the eel moves became the passive Eel Field)
		for (String old : new String[] { "e1mk4_torpedo", "e1mk4_headlamps", "e1mk4_bubble_shield", "e1mk4_mine_field", "e1mk4_eel_lash",
				"e1mk4_eel_discharge" }) {
			h.assertTrue(IronManComicKit.byId(old) == null && !IronManEraOne.has(old), old + " removed");
		}
		h.succeed();
	}

	// ================================================================== passives

	@GameTest(template = EMPTY_STRUCTURE)
	public void landWalksSlowerAndJumpsLowerButFlyingDoesNot(GameTestHelper h) {
		ServerPlayer p = tony(h);
		IronManPassives.tick(p);
		h.assertTrue(hasModifier(p, Attributes.MOVEMENT_SPEED, "iron_man_hydro_land_walk"), "slower walking on land");
		h.assertTrue(hasModifier(p, Attributes.JUMP_STRENGTH, "iron_man_hydro_land_jump"), "lower jumps on land");
		h.assertTrue(p.getAttributeValue(Attributes.JUMP_STRENGTH) < 0.42 && p.getAttributeValue(Attributes.JUMP_STRENGTH) > 0.37,
				"lower, but a block still clears: " + p.getAttributeValue(Attributes.JUMP_STRENGTH));
		h.assertFalse(p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "no Slowness any more");
		p.setAttached(com.projecthero.mod.attachment.ModAttachments.IRON_MAN_FLYING, true);
		IronManPassives.tick(p);
		h.assertFalse(hasModifier(p, Attributes.MOVEMENT_SPEED, "iron_man_hydro_land_walk"), "flying on land: unchanged");
		p.setAttached(com.projecthero.mod.attachment.ModAttachments.IRON_MAN_FLYING, false);
		water(h, p);
		IronManPassives.tick(p);
		h.assertFalse(hasModifier(p, Attributes.MOVEMENT_SPEED, "iron_man_hydro_land_walk"), "in water: no land penalty");
		h.assertFalse(hasModifier(p, Attributes.JUMP_STRENGTH, "iron_man_hydro_land_jump"), "in water: normal jump strength");
		h.assertFalse(hasModifier(p, Attributes.MOVEMENT_SPEED, "iron_man_hydro_swim_speed"), "no swim boost -- it never swims");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void underwaterItNeverSwims(GameTestHelper h) {
		ServerPlayer p = tony(h);
		water(h, p);
		h.assertTrue(p.isUnderWater() && EraOneMk4Moves.noSwimming(p), "underwater in the full Mk IV");
		p.setSprinting(true);
		p.setSwimming(true);
		p.updateSwimming();
		h.assertFalse(p.isSwimming(), "sprinting underwater never starts a swim (no swim pose, no sprint-swim)");
		h.assertTrue(EraOneMk4Moves.walksUnderwater(p), "it walks the seabed instead");
		// without the full suit: vanilla swimming
		p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		p.updateSwimming();
		h.assertTrue(p.isSwimming(), "without the full suit a sprint underwater is a swim");
		p.setSprinting(false);
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void underwaterItWalksTheSeabedLikeLandWithLowGravity(GameTestHelper h) {
		ServerPlayer p = tony(h);
		water(h, p);
		h.assertTrue(p.isInWater() && EraOneMk4Moves.walksUnderwater(p), "walking underwater in the Mk IV");
		p.setDeltaMovement(Vec3.ZERO);
		p.travel(Vec3.ZERO);
		double hydro = p.getDeltaMovement().y;
		double want = -0.08 * EraOneMk4Moves.UNDERWATER_GRAVITY_FACTOR * 0.98;
		h.assertTrue(Math.abs(hydro - want) < 0.004, "land physics with 40% gravity underwater (no float): want " + want + ", got " + hydro);
		// a seabed jump is a land jump, not swimming up
		p.setDeltaMovement(Vec3.ZERO);
		p.setOnGround(true);
		p.setJumping(true);
		p.aiStep();
		p.setJumping(false);
		h.assertTrue(p.getDeltaMovement().y > 0.2, "a full jump off the seabed, got " + p.getDeltaMovement().y);
		// without the suit: the vanilla water physics (slow sink)
		p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		h.assertFalse(EraOneMk4Moves.walksUnderwater(p), "not without the full suit");
		p.setDeltaMovement(Vec3.ZERO);
		p.travel(Vec3.ZERO);
		h.assertTrue(p.getDeltaMovement().y > -0.03, "vanilla water drag otherwise, got " + p.getDeltaMovement().y);
		leave(h, p);
		h.succeed();
	}

	/** A deep water column over the wearer (relative x 2..4, z 0..2, y 2..9) with the fluid flags brought up to date. */
	private static void deepWater(GameTestHelper h, ServerPlayer p) {
		for (int x = 2; x <= 4; x++) {
			for (int z = 0; z <= 2; z++) {
				for (int y = 2; y <= 9; y++) {
					h.setBlock(new BlockPos(x, y, z), Blocks.WATER);
				}
			}
		}
		p.baseTick();
		p.baseTick();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void underwaterItJumpsHigherAndFallsSlower(GameTestHelper h) {
		ServerPlayer p = tony(h);
		deepWater(h, p);
		h.assertTrue(EraOneMk4Moves.walksUnderwater(p), "on the seabed");
		double floor = p.getY();
		p.setDeltaMovement(Vec3.ZERO);
		p.setOnGround(true);
		p.setJumping(true);
		p.aiStep();
		p.setJumping(false);
		double top = p.getY();
		for (int t = 0; t < 80; t++) {
			p.travel(Vec3.ZERO);
			top = Math.max(top, p.getY());
			if (t > 3 && p.onGround()) {
				break;
			}
		}
		double jump = top - floor;
		System.out.println("[e1mk4 movement] underwater jump height " + String.format(java.util.Locale.ROOT, "%.2f", jump) + " blocks (land 1.25)");
		h.assertTrue(jump > 2.2 && jump < 2.9, "an underwater jump rises ~2.5 blocks (land ~1.25), got " + jump);
		// a fall from 5 blocks up: slow -- 40% gravity, capped at 10 b/s
		p.teleportTo(p.getX(), floor + 5.0, p.getZ());
		p.setDeltaMovement(Vec3.ZERO);
		p.setOnGround(false);
		double fastest = 0.0;
		double at8 = 0.0;
		int ticks = 0;
		for (int t = 1; t <= 80 && !p.onGround(); t++) {
			p.travel(Vec3.ZERO);
			fastest = Math.min(fastest, p.getDeltaMovement().y);
			if (t == 8) {
				at8 = p.getDeltaMovement().y;
			}
			ticks = t;
		}
		System.out.println("[e1mk4 movement] 5-block underwater fall: " + ticks + " ticks, fastest " + String.format(java.util.Locale.ROOT, "%.2f", -fastest * 20)
				+ " b/s, after 8 ticks " + String.format(java.util.Locale.ROOT, "%.2f", -at8 * 20) + " b/s");
		h.assertTrue(at8 > -0.3, "after 8 ticks it is still sinking gently (land: ~11 b/s), got " + at8 * 20 + " b/s");
		h.assertTrue(fastest >= -EraOneMk4Moves.UNDERWATER_MAX_FALL_SPEED - 1.0e-6, "never faster than 10 b/s, got " + fastest * 20);
		h.assertTrue(ticks > 14, "a 5-block fall takes a while underwater (land ~12 ticks), took " + ticks);
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void underwaterFlightIsFifteenThirtyFiveAndBoostFiftyFive(GameTestHelper h) {
		double cruise = SpeedsV01515GameTests.flown(EraOneMk4Moves.waterFlightTune(mk4(), false, false));
		double sprint = SpeedsV01515GameTests.flown(EraOneMk4Moves.waterFlightTune(mk4(), true, false));
		double boost = SpeedsV01515GameTests.flown(EraOneMk4Moves.waterFlightTune(mk4(), true, true));
		System.out.println("[e1mk4 movement] underwater flight measured: cruise " + String.format(java.util.Locale.ROOT, "%.2f", cruise) + ", sprint "
				+ String.format(java.util.Locale.ROOT, "%.2f", sprint) + ", boost " + String.format(java.util.Locale.ROOT, "%.2f", boost) + " b/s");
		h.assertTrue(Math.abs(cruise - 15.0) < 0.5, "cruise 15 b/s, got " + cruise);
		h.assertTrue(Math.abs(sprint - 35.0) < 0.5, "sprint 35 b/s, got " + sprint);
		h.assertTrue(Math.abs(boost - 55.0) < 0.5, "boost 55 b/s, got " + boost);
		h.assertTrue(SpeedsV01515GameTests.flown(EraOneMk4Moves.waterFlightTune(mk4(), false, true)) < 15.5, "the boost needs sprint flight");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void hydroBoostNeedsSprintFlightUnderwaterAndEndsWithIt(GameTestHelper h) {
		ServerPlayer p = tony(h);
		deepWater(h, p);
		p.setOnGround(false);
		com.projecthero.mod.ironman.IronManFlight.setFlying(p, true);
		p.setSprinting(false);
		EraOneMk4Moves.requestWaterBoost(p);
		h.assertFalse(EraOneMk4Moves.waterBoostOn(p), "not sprint-flying: no boost");
		p.setSprinting(true);
		EraOneMk4Moves.requestWaterBoost(p);
		h.assertTrue(EraOneMk4Moves.waterBoostOn(p) && EraOneMk4Moves.waterBoosting(p), "sprint-flying underwater: boosted");
		h.runAfterDelay(10, () -> {
			h.assertTrue(EraOneMk4Moves.waterBoostOn(p), "no time limit: still on while it sprint-flies");
			p.setSprinting(false);
			h.runAfterDelay(2, () -> {
				h.assertFalse(EraOneMk4Moves.waterBoostOn(p), "stopping the sprint flight ends it");
				com.projecthero.mod.ironman.IronManFlight.setFlying(p, false);
				leave(h, p);
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void clearWaterVisionUnlimitedAirAndSealedFaceplate(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertFalse(EraOneMk4Moves.clearWaterVision(p), "dry: no water vision needed");
		water(h, p);
		h.assertTrue(EraOneMk4Moves.clearWaterVision(p), "eyes underwater: clear vision (no fog, full brightness)");
		IronManPassives.tick(p);
		h.assertTrue(p.hasEffect(MobEffects.CONDUIT_POWER), "Conduit Power brightness");
		p.setAirSupply(0);
		IronManAirTank.tick(p, mk4());
		h.assertTrue(mk4().waterBreathing() && p.getAirSupply() == p.getMaxAirSupply(),
				"unlimited air (underwater " + p.isUnderWater() + ", air " + p.getAirSupply() + ")");
		// H never opens the sealed dome
		h.assertTrue(IronManFaceplate.sealed(p), "the dome is sealed");
		h.assertFalse(IronManFaceplate.toggle(p), "H refuses");
		h.assertFalse(IronManFaceplate.isOpen(p), "still closed");
		leave(h, p);
		h.succeed();
	}

	// ================================================================== the Eel Field (passive)

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk4_eel", timeoutTicks = 60)
	public void eelFieldShocksWhatComesCloseButNeverSquadmates(GameTestHelper h) {
		ServerPlayer p = tony(h);
		EraOneMk4Moves.eelFieldForTests(p, true);
		LivingEntity close = husk(h, p, 0, 2.0);
		LivingEntity far = husk(h, p, 0, 4.8);
		ServerPlayer mate = h.makeMockServerPlayerInLevel();
		mate.setGameMode(GameType.SURVIVAL);
		mate.teleportTo(p.getX() - 1.2, p.getY(), p.getZ());
		SquadManager squads = SquadManager.get(h.getLevel().getServer());
		Squad squad = squads.create("eel" + p.getUUID().toString().substring(0, 6), p.getUUID());
		squads.addMember(squad, mate.getUUID());
		float mateHp = mate.getHealth();
		h.runAfterDelay(25, () -> {
			float got = lost(close);
			// a pulse every 0.5 s: two or three in 25 ticks, 4 each
			h.assertTrue(got >= 2 * EraOneMk4Moves.EEL_FIELD_DAMAGE - 0.6f && got <= 3 * EraOneMk4Moves.EEL_FIELD_DAMAGE + 0.6f,
					"the creature within 2 blocks is shocked every 0.5 s (4 each), lost " + got);
			near(h, lost(far), 0f, "nothing outside the field");
			h.assertTrue(mate.getHealth() >= mateHp, "never a squadmate");
			h.assertTrue(EraOneMk4Moves.eelShocks(p) >= 2, "shocks counted");
			squads.disband(squad);
			leave(h, mate);
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk4_eel_wet", timeoutTicks = 40)
	public void eelFieldIsBiggerAndHarderUnderwater(GameTestHelper h) {
		ServerPlayer p = tony(h);
		EraOneMk4Moves.eelFieldForTests(p, true);
		water(h, p);
		LivingEntity mid = husk(h, p, 0, 3.3); // its box ~3.0 from the chest: outside 2, inside 3.5
		h.runAfterDelay(4, () -> {
			near(h, lost(mid), EraOneMk4Moves.EEL_FIELD_WATER_DAMAGE, "underwater: one 6 pulse at 3 blocks");
			leave(h, p);
			h.succeed();
		});
	}

	// ================================================================== R / Shift+R

	@GameTest(template = EMPTY_STRUCTURE)
	public void airRepulsorBlastHitsTwelveAndShoves(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity t = husk(h, p, 0, 4);
		float e0 = IronManEnergy.energy(p, MK4);
		h.assertTrue(fire(p, 1, false), "fires");
		near(h, lost(t), EraOneMk4Moves.AIR_BLAST_DAMAGE, "Repulsor Blast (air)");
		h.assertTrue(t.getDeltaMovement().z > 0.5, "knocked back, got " + t.getDeltaMovement());
		near(h, IronManEnergy.energy(p, MK4), e0 - 8f, "8 energy");
		h.assertTrue(com.projecthero.mod.ironman.ability.RepulsorArm.lastLeft(p) != null, "a hand (right or left, alternating)");
		h.assertFalse(TonyStark.abilityReady(p, MK4, EraOneMk4Moves.AIR_BLAST_ID), "1 s cooldown");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void pressureCannonChargesThenPiercesTwentyTwo(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity a = husk(h, p, 0, 2.5);
		LivingEntity b = husk(h, p, 0, 5);
		LivingEntity aside = husk(h, p, 3, 3);
		h.assertTrue(edge(p, EraOneMk4Moves.CANNON_ID, true), "the press commits");
		h.assertTrue(EraOneMk4Moves.cannonCharging(p), "charging");
		h.assertTrue(EraOneMk4Moves.cannonShare(10) == 0.5f && EraOneMk4Moves.cannonShare(20) == 1f, "early release scales down");
		h.runAfterDelay(EraOneMk4Moves.CANNON_CHARGE_TICKS + 2, () -> {
			edge(p, EraOneMk4Moves.CANNON_ID, false);
			h.assertFalse(EraOneMk4Moves.cannonCharging(p), "fired on release");
			near(h, lost(a), 22f, "the first in line: 22");
			near(h, lost(b), 22f, "and the one behind (pierce)");
			near(h, lost(aside), 0f, "nothing off the line");
			h.assertTrue(b.getDeltaMovement().z > 1.0, "strong knockback, got " + b.getDeltaMovement());
			leave(h, p);
			h.succeed();
		});
	}

	// ================================================================== G / Shift+G

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk4_missile", timeoutTicks = 60)
	public void underwaterMissileHitsTwentyThreeAndSplashesTwelve(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity t = husk(h, p, 0, 5);
		LivingEntity side = husk(h, p, 2, 5.5);
		float e0 = IronManEnergy.energy(p, MK4);
		h.assertTrue(fire(p, 2, false), "fires");
		near(h, IronManEnergy.energy(p, MK4), e0 - EraOneMk4Moves.MISSILE_ENERGY, "15 energy");
		h.assertFalse(TonyStark.abilityReady(p, MK4, EraOneMk4Moves.MISSILE_ID), "5 s cooldown");
		h.assertTrue(!h.getLevel().getEntitiesOfClass(com.projecthero.mod.ironman.entity.HydroTorpedoEntity.class, p.getBoundingBox().inflate(4)).isEmpty(),
				"a torpedo is out");
		h.runAfterDelay(14, () -> {
			near(h, lost(t), EraOneMk4Moves.MISSILE_DAMAGE, "23 to what it strikes");
			near(h, lost(side), EraOneMk4Moves.MISSILE_SPLASH_DAMAGE, "12 to the one beside it (within 3)");
			h.assertTrue(p.getHealth() >= p.getMaxHealth() - 0.01f, "never the shooter");
			leave(h, p);
			h.succeed();
		});
	}

	/** A 3x3 stone wall at relative z 5 (x 2..4, y 2..4); how many of its blocks are still stone. */
	private static int wall(GameTestHelper h, boolean build) {
		int n = 0;
		for (int x = 2; x <= 4; x++) {
			for (int y = 2; y <= 4; y++) {
				BlockPos b = new BlockPos(x, y, 5);
				if (build) {
					h.setBlock(b, Blocks.STONE);
				}
				n += h.getBlockState(b).is(Blocks.STONE) ? 1 : 0;
			}
		}
		return n;
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk4_missile_blocks")
	public void underwaterMissileBreaksBlocksOnlyWithMobGriefing(GameTestHelper h) {
		ServerPlayer p = tony(h);
		net.minecraft.server.level.ServerLevel level = h.getLevel();
		net.minecraft.world.level.GameRules.BooleanValue rule = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING);
		boolean was = rule.get();
		boolean cfg = com.projecthero.mod.hero.HeroConfig.get().abilityTerrainDamage;
		try {
			com.projecthero.mod.hero.HeroConfig.get().abilityTerrainDamage = true;
			Vec3 face = Vec3.atCenterOf(h.absolutePos(new BlockPos(3, 3, 5))).add(0, 0, -0.6);
			// mobGriefing on: the blast breaks the wall
			rule.set(true, level.getServer());
			h.assertTrue(wall(h, true) == 9, "a whole wall");
			torpedo(p, face).detonateForTests(face);
			int left = wall(h, false);
			h.assertTrue(left < 9, "mobGriefing on: blocks broken, " + left + " of 9 left");
			// mobGriefing off: nothing breaks
			rule.set(false, level.getServer());
			wall(h, true);
			torpedo(p, face).detonateForTests(face);
			h.assertTrue(wall(h, false) == 9, "mobGriefing off: no block broken");
			// underwater too (a vanilla blast breaks nothing in water) -- and the holes fill back with water
			rule.set(true, level.getServer());
			for (int x = 2; x <= 4; x++) {
				for (int y = 2; y <= 4; y++) {
					for (int z = 3; z <= 4; z++) {
						h.setBlock(new BlockPos(x, y, z), Blocks.WATER);
					}
				}
			}
			wall(h, true);
			torpedo(p, face).detonateForTests(face);
			int wetLeft = wall(h, false);
			h.assertTrue(wetLeft < 9, "underwater it still breaks blocks, " + wetLeft + " of 9 left");
			boolean refilled = false;
			for (int x = 2; x <= 4; x++) {
				for (int y = 2; y <= 4; y++) {
					refilled |= h.getBlockState(new BlockPos(x, y, 5)).is(Blocks.WATER);
				}
			}
			h.assertTrue(refilled, "the holes fill with water (no air pockets)");
		} finally {
			rule.set(was, level.getServer());
			com.projecthero.mod.hero.HeroConfig.get().abilityTerrainDamage = cfg;
		}
		leave(h, p);
		h.succeed();
	}

	private static com.projecthero.mod.ironman.entity.HydroTorpedoEntity torpedo(ServerPlayer p, Vec3 at) {
		return com.projecthero.mod.ironman.entity.HydroTorpedoEntity.fire(p, at, new Vec3(0, 0, 1), EraOneMk4Moves.MISSILE_DAMAGE,
				EraOneMk4Moves.MISSILE_SPLASH_DAMAGE, EraOneMk4Moves.MISSILE_SPLASH_RADIUS, EraOneMk4Moves.MISSILE_BLOCK_POWER);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk4_whirlpool", timeoutTicks = 60)
	public void whirlpoolDragsInSpinsAndHurts(GameTestHelper h) {
		ServerPlayer p = tony(h);
		float e0 = IronManEnergy.energy(p, MK4);
		h.assertTrue(fire(p, 2, true), "opens");
		Vec3 c = EraOneMk4Moves.whirlpoolAt(p);
		h.assertTrue(c != null, "a whirlpool is running");
		near(h, IronManEnergy.energy(p, MK4), e0 - EraOneMk4Moves.WHIRLPOOL_ENERGY, "20 energy");
		h.assertFalse(TonyStark.abilityReady(p, MK4, EraOneMk4Moves.WHIRLPOOL_ID), "14 s cooldown");
		Mob t = EntityType.HUSK.create(h.getLevel());
		double side = c.x > p.getX() ? -2.5 : 2.5;
		t.moveTo(c.x + side, c.y, c.z, 0f, 0f);
		t.setNoAi(true);
		t.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		t.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
		t.setHealth(HP);
		h.getLevel().addFreshEntity(t);
		h.runAfterDelay(1, () -> {
			Vec3 v = t.getDeltaMovement();
			Vec3 in = new Vec3(c.x - t.getX(), 0, c.z - t.getZ()).normalize();
			h.assertTrue(v.horizontalDistance() > 0.1 && (v.x * in.x + v.z * in.z > 0.05 || t.position().distanceTo(c) < 2.4),
					"dragged toward the centre and spun, got " + v + " at " + t.position() + ", centre " + c);
		});
		h.runAfterDelay(22, () -> {
			float got = lost(t);
			h.assertTrue(got >= 2 * EraOneMk4Moves.WHIRLPOOL_DAMAGE - 0.6f && got <= 3 * EraOneMk4Moves.WHIRLPOOL_DAMAGE + 0.6f,
					"3 every 0.5 s inside it, lost " + got);
			leave(h, p);
			h.succeed();
		});
	}

	// ================================================================== Z / Shift+Z

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40, skyAccess = true)
	public void harpoonFiresWithNoTargetAndWindsBackOnAMiss(GameTestHelper h) {
		ServerPlayer p = tony(h);
		p.setXRot(-89f); // straight up into the open sky (no barrier ceiling)
		float e0 = IronManEnergy.energy(p, MK4);
		h.assertTrue(fire(p, 4, false), "fires with nothing aimed at");
		h.assertTrue(EraOneMk4Moves.harpoonPhase(p) == EraOneMk4Moves.HARPOON_FLYING, "the harpoon is flying on its cable");
		near(h, IronManEnergy.energy(p, MK4), e0 - EraOneMk4Moves.HARPOON_ENERGY, "10 energy");
		h.assertTrue(TonyStark.abilityReady(p, MK4, EraOneMk4Moves.HARPOON_ID), "no cooldown while it is out");
		h.runAfterDelay(16, () -> {
			h.assertTrue(EraOneMk4Moves.harpoonPhase(p) == EraOneMk4Moves.HARPOON_NONE, "24 blocks of cable, then it winds back");
			h.assertFalse(TonyStark.abilityReady(p, MK4, EraOneMk4Moves.HARPOON_ID), "the cooldown starts when it is back");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void harpoonSticksForTwentyWaitsAndZAgainReelsIn(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity t = husk(h, p, 0, 5.5);
		h.assertTrue(fire(p, 4, false), "fires");
		h.runAfterDelay(5, () -> {
			h.assertTrue(EraOneMk4Moves.harpoonPhase(p) == EraOneMk4Moves.HARPOON_STUCK_MOB, "stuck in the husk");
			near(h, lost(t), EraOneMk4Moves.HARPOON_DAMAGE, "20");
			h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.harpoonSynced(TonyStark.state(p)) == 2, "the HUD knows (REEL)");
		});
		h.runAfterDelay(25, () -> {
			h.assertTrue(EraOneMk4Moves.harpoonPhase(p) == EraOneMk4Moves.HARPOON_STUCK_MOB, "not reeled in by itself -- it waits for Z");
			h.assertTrue(t.getZ() > p.getZ() + 4.5, "the husk was not pulled, at " + (t.getZ() - p.getZ()));
			h.assertTrue(TonyStark.abilityReady(p, MK4, EraOneMk4Moves.HARPOON_ID), "no cooldown while it holds");
			edge(p, EraOneMk4Moves.HARPOON_ID, true);
			h.assertTrue(EraOneMk4Moves.harpoonPhase(p) == EraOneMk4Moves.HARPOON_REEL_MOB, "Z again: reeling it in");
			h.runAfterDelay(1, () -> h.assertTrue(t.getDeltaMovement().z < -0.2 || t.getZ() < p.getZ() + 5.0,
					"pulled toward you, got " + t.getDeltaMovement()));
			h.runAfterDelay(EraOneMk4Moves.HARPOON_MAX_TICKS + 4, () -> {
				h.assertTrue(EraOneMk4Moves.harpoonPhase(p) == EraOneMk4Moves.HARPOON_NONE, "the reel ends");
				h.assertFalse(TonyStark.abilityReady(p, MK4, EraOneMk4Moves.HARPOON_ID), "and the cooldown runs from then");
				leave(h, p);
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void harpoonLetsGoAfterSixSecondsUnreeled(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.setBlock(new BlockPos(3, 3, 6), Blocks.STONE);
		h.assertTrue(fire(p, 4, false), "fires at the wall");
		h.runAfterDelay(4, () -> h.assertTrue(EraOneMk4Moves.harpoonPhase(p) == EraOneMk4Moves.HARPOON_STUCK_BLOCK, "stuck in the block"));
		h.runAfterDelay(EraOneMk4Moves.HARPOON_ATTACH_TICKS + 8, () -> {
			h.assertTrue(EraOneMk4Moves.harpoonPhase(p) == EraOneMk4Moves.HARPOON_NONE, "no Z within 6 s: it lets go");
			h.assertFalse(TonyStark.abilityReady(p, MK4, EraOneMk4Moves.HARPOON_ID), "the cooldown starts");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void harpoonReelsYouToABigMobOrABlock(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob big = mob(h, EntityType.RAVAGER, p, 0, 5);
		h.assertTrue(fire(p, 4, false), "fires");
		h.runAfterDelay(4, () -> {
			h.assertTrue(EraOneMk4Moves.harpoonPhase(p) == EraOneMk4Moves.HARPOON_STUCK_MOB && EraOneMk4Moves.heavy(big), "stuck in the ravager");
			edge(p, EraOneMk4Moves.HARPOON_ID, true);
			h.assertTrue(EraOneMk4Moves.harpoonPhase(p) == EraOneMk4Moves.HARPOON_REEL_TO_HEAVY, "a big mob reels YOU in");
			h.assertTrue(fallSafe(p), "fall-safe");
			h.runAfterDelay(1, () -> {
				h.assertTrue(p.getDeltaMovement().z > 0.3, "you fly at it, got " + p.getDeltaMovement());
				big.discard();
				leave(h, p);
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk4_crush", timeoutTicks = 80)
	public void abyssalCrushSixtyAtTheCentreWithSlownessThree(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity close = husk(h, p, 0, 1.5);
		LivingEntity mid = husk(h, p, 0, 5.5);
		h.assertTrue(fire(p, 4, true), "the ultimate starts charging");
		h.assertTrue(EraOneMk4Moves.crushCharging(p), "charging 1 s");
		near(h, lost(close), 0f, "nothing during the charge");
		h.runAfterDelay(EraOneMk4Moves.CRUSH_CHARGE_TICKS + 3, () -> {
			h.assertFalse(EraOneMk4Moves.crushCharging(p), "went off");
			near(h, lost(close), 60f, "60 at the centre");
			float m = lost(mid);
			h.assertTrue(m > EraOneMk4Moves.CRUSH_EDGE_DAMAGE - 0.6f && m < EraOneMk4Moves.CRUSH_DAMAGE - 2f, "falling off with distance, got " + m);
			MobEffectInstance slow = close.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
			h.assertTrue(slow != null && slow.getAmplifier() == 2 && slow.getDuration() > 60, "Slowness III for 4 s, got " + slow);
			h.assertFalse(TonyStark.abilityReady(p, MK4, EraOneMk4Moves.CRUSH_ID), "its 90 s cooldown runs");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk4_crush_wet", timeoutTicks = 60)
	public void abyssalCrushUnderwaterIsTwelveAndDragsIn(GameTestHelper h) {
		ServerPlayer p = tony(h);
		water(h, p);
		h.assertTrue(EraOneMk4Moves.soaked(p), "underwater counts");
		LivingEntity far = husk(h, p, 0, 6);
		edge(p, EraOneMk4Moves.CRUSH_ID, true);
		h.runAfterDelay(4, () -> h.assertTrue(far.getDeltaMovement().z < -0.1, "dragged toward you first, got " + far.getDeltaMovement()));
		h.runAfterDelay(EraOneMk4Moves.CRUSH_CHARGE_TICKS + 3, () -> {
			h.assertTrue(lost(far) > 0f, "hit inside the bigger radius");
			leave(h, p);
			h.succeed();
		});
	}

	// ================================================================== X / Shift+X

	@GameTest(template = EMPTY_STRUCTURE)
	public void hydroJetsShortOnLandLongDashUnderwater(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertTrue(fire(p, 3, false), "fires on land");
		Vec3 v = p.getDeltaMovement();
		h.assertTrue(v.z > 0.3 && v.y > 0.0, "a short boost along the aim, got " + v);
		h.assertTrue(v.length() < EraOneMk4Moves.JETS_WATER_SPEED, "smaller than the underwater dash");
		h.assertTrue(fallSafe(p), "no fall damage");
		p.setYRot(-90f); // face +X: more room
		p.setYHeadRot(-90f);
		water(h, p);
		edge(p, EraOneMk4Moves.JETS_ID, true);
		h.assertTrue(EraOneMk4Moves.jetsLength(p) > 2.0, "a long dash underwater, got " + EraOneMk4Moves.jetsLength(p));
		h.assertTrue(Math.abs(p.getDeltaMovement().length() - EraOneMk4Moves.JETS_WATER_SPEED) < 0.05, "fast, got " + p.getDeltaMovement());
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void depthDiveSlamsFifteenWithinThree(GameTestHelper h) {
		ServerPlayer p = tony(h);
		p.setXRot(80f); // aimed down at the floor
		LivingEntity t = husk(h, p, 0, 2);
		LivingEntity far = husk(h, p, 0, 5.5);
		h.assertTrue(fire(p, 3, true), "fires");
		h.assertTrue(EraOneMk4Moves.diving(p), "diving");
		h.runAfterDelay(5, () -> {
			h.assertFalse(EraOneMk4Moves.diving(p), "slammed on impact");
			near(h, lost(t), EraOneMk4Moves.DIVE_DAMAGE, "15 within 3");
			near(h, lost(far), 0f, "nothing further out");
			leave(h, p);
			h.succeed();
		});
	}

	// ================================================================== V / Shift+V

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void inkScreenHidesYouFromMobsAndBlindsThem(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob z = mob(h, EntityType.ZOMBIE, p, 0, 3);
		z.setTarget(p);
		h.assertTrue(fire(p, 5, false), "fires");
		h.assertTrue(EraOneMk1Smoke.inkActive(p), "an ink cloud is up");
		h.assertTrue(z.getTarget() == null, "the zombie drops you");
		z.setTarget(p);
		h.assertTrue(z.getTarget() == null, "and cannot target you inside the ink (the Mk I smoke rules)");
		h.assertTrue(EraOneMk1Smoke.hidden(p), "hidden");
		h.runAfterDelay(12, () -> {
			h.assertTrue(z.hasEffect(MobEffects.BLINDNESS), "blinded inside the ink");
			leave(h, p);
			h.succeed();
		});
	}

	/**
	 * v0.17.7 (user) round 3: the ink has the Smoke Bomb's effect -- a mob inside loses ANY target (not only you), and is blinded;
	 * a boss keeps its target (the Smoke Bomb rule); and there is much more ink than the old 40 / 5 / 8.
	 */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk4_ink_bomb", timeoutTicks = 40)
	public void inkScreenHasTheSmokeBombEffect(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob z = EntityType.ZOMBIE.create(h.getLevel()); // a regular 20 HP zombie (over 100 max health counts as a boss)
		z.moveTo(p.getX() + 1.5, p.getY(), p.getZ() + 2, 180f, 0f);
		z.setNoAi(true);
		h.getLevel().addFreshEntity(z);
		Mob boss = mob(h, EntityType.ZOMBIE, p, -1.5, 2); // 200 HP: shrugs gadgets off
		Mob villagerHater = z;
		LivingEntity villager = EntityType.VILLAGER.create(h.getLevel());
		villager.moveTo(p.getX(), p.getY(), p.getZ() + 6, 0f, 0f);
		h.getLevel().addFreshEntity(villager);
		villagerHater.setTarget(villager);
		boss.setTarget(villager);
		h.assertTrue(fire(p, 5, false), "fires");
		h.assertTrue(villagerHater.getTarget() == null, "a mob in the ink loses its target even when it is not you (the Smoke Bomb)");
		h.assertTrue(villagerHater.hasEffect(MobEffects.BLINDNESS), "and is blinded at once");
		h.assertTrue(boss.getTarget() == villager, "a boss-sized mob keeps its target (the Smoke Bomb rule)");
		h.assertTrue(EraOneMk1Smoke.INK_BURST_PUFFS > 40 && EraOneMk1Smoke.INK_PUFFS_PER_TICK > 5 && EraOneMk1Smoke.INK_WET_PUFFS_PER_TICK > 8,
				"noticeably more ink than before (40 / 5 / 8)");
		villagerHater.setTarget(villager);
		h.runAfterDelay(EraOneMk1Smoke.SMOKE_BOMB_EVERY * 2 + 1, () -> {
			h.assertTrue(villagerHater.getTarget() == null, "it keeps losing it while it stands in the ink");
			villager.discard();
			leave(h, p);
			h.succeed();
		});
	}

	// ================================================================== round 3: the eject (dome off, standing, dome on)

	private static com.projecthero.mod.ironman.crate.StandingSuitEntity standingNear(GameTestHelper h, ServerPlayer p) {
		var list = h.getLevel().getEntitiesOfClass(com.projecthero.mod.ironman.crate.StandingSuitEntity.class, p.getBoundingBox().inflate(8));
		return list.isEmpty() ? null : list.get(0);
	}

	private static java.util.List<com.projecthero.mod.ironman.crate.GlassDomeEntity> domesNear(GameTestHelper h, ServerPlayer p) {
		return h.getLevel().getEntitiesOfClass(com.projecthero.mod.ironman.crate.GlassDomeEntity.class, p.getBoundingBox().inflate(8));
	}

	/**
	 * v0.17.7 (user: "when ejecting from the suit make the bowl on the head fall off the player forwards instead and then it gets
	 * put back on when going back inside the armour"): the Mk IV ejects like the Mk II (left standing, same system), but FIRST its
	 * glass dome tips forward and falls off the front of the head (still worn, nothing fires); it lands on the ground in front --
	 * a visible part, never an item -- and only then is the wearer shot out. The standing suit keeps the dome lying there, and it
	 * goes with the suit if the suit ever leaves the world (sneak + right-click no longer packs it: v0.17.7, user).
	 */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk4_eject", timeoutTicks = 100)
	public void ejectTipsTheDomeOffForwardsThenLeavesTheSuitStanding(GameTestHelper h) {
		ServerPlayer p = tony(h);
		IronManEnergy.setIntegrity(p, MK4, 900f);
		h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraOneEject.standsAfterEject(MK4)
				&& com.projecthero.mod.ironman.ability.era1.EraOneEject.domed(MK4), "the Mk IV stands after its eject and wears the dome");
		final int release = com.projecthero.mod.ironman.ability.era1.EraOneEject.DOME_RELEASE_TICK;
		final int off = com.projecthero.mod.ironman.ability.era1.EraOneEject.DOME_OFF_TICKS;
		h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraOneEject.domeTipAt(0f) == 0f
				&& com.projecthero.mod.ironman.ability.era1.EraOneEject.domeTipAt(release) == 1f && release < off,
				"it tips forward, lets go, and has time to land before the eject");
		h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraOneEject.startDomeEject(p), "the dome starts coming off");
		h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraOneEject.domeComingOff(p)
				&& com.projecthero.mod.ironman.ability.era1.EraOneEject.domeBusy(p), "dome coming off (moves locked)");
		h.assertTrue(com.projecthero.mod.ironman.IronManArmor.wearingFullSuit(p, MK4), "still in the suit while the dome comes off");
		h.assertFalse(com.projecthero.mod.ironman.ability.era1.EraOneEject.launched(p), "not shot out yet");
		h.assertFalse(com.projecthero.mod.ironman.ability.era1.EraOneEject.startDomeEject(p), "a second start is refused");
		h.assertTrue(domesNear(h, p).isEmpty(), "still on the head while it tips");
		final double startZ = p.getZ();
		final com.projecthero.mod.ironman.crate.GlassDomeEntity[] fell = new com.projecthero.mod.ironman.crate.GlassDomeEntity[1];
		h.runAfterDelay(release + 2, () -> {
			var domes = domesNear(h, p);
			h.assertTrue(domes.size() == 1, "the dome has let go of the head: " + domes.size());
			var d = domes.get(0);
			fell[0] = d;
			h.assertTrue(d.falling() && p.getUUID().equals(d.ownerId()), "falling off the wearer's head");
			h.assertTrue(d.getZ() > startZ + 0.15, "off the FRONT of the head (facing +Z): dz " + (d.getZ() - startZ));
			h.assertTrue(com.projecthero.mod.ironman.IronManArmor.wearingFullSuit(p, MK4) && standingNear(h, p) == null,
					"the wearer is still inside, no standing suit yet");
			h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(8)).isEmpty(), "no item drop");
		});
		h.runAfterDelay(off + 3, () -> {
			h.assertFalse(com.projecthero.mod.ironman.IronManArmor.wearingAnyIronMan(p), "then the suit came off");
			h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraOneEject.launched(p), "shot out of the back (fall-safe)");
			h.assertFalse(com.projecthero.mod.ironman.ability.era1.EraOneEject.domeBusy(p), "the dome move is over");
			var s = standingNear(h, p);
			h.assertTrue(s != null && MK4.equals(s.suitId()), "the Mk IV is left standing");
			h.assertTrue(s.hasDome(), "it owns its dome");
			var d = s.domeEntity();
			h.assertTrue(d != null && d == fell[0], "the dome that fell is the one lying in front of it");
			h.assertTrue(domesNear(h, p).size() == 1, "one dome, no copy");
			h.assertTrue(d.getZ() - s.getZ() > 0.3 && d.getY() < s.getY() + 0.6, "on the ground in front of the suit: dz "
					+ (d.getZ() - s.getZ()) + ", dy " + (d.getY() - s.getY()));
			near(h, s.integrity(), 900f, "keeping its integrity");
			h.assertTrue(h.getLevel().getEntitiesOfClass(com.projecthero.mod.ironman.crate.SuitCrateFoldEntity.class,
					s.getBoundingBox().inflate(8)).isEmpty(), "no folding crate");
			h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class, s.getBoundingBox().inflate(8)).isEmpty(), "no item drop");
		});
		h.runAfterDelay(off + 20, () -> {
			var s = standingNear(h, p);
			var d = s.domeEntity();
			h.assertTrue(d != null && d.landed() && d.getDeltaMovement().lengthSqr() < 1.0e-6, "settled after its little bounce");
			h.assertTrue(Math.abs(d.domePitch() - com.projecthero.mod.ironman.crate.GlassDomeEntity.LYING_PITCH) < 0.5f, "lying on its face");
			// v0.17.7 (user): sneak + right-click no longer packs a standing suit into a crate -- suit and dome stay
			p.teleportTo(s.getX() - 1.5, s.getY(), s.getZ());
			h.assertFalse(s.use(p, ItemStack.EMPTY, true), "sneak + right-click does not pack it");
			h.runAfterDelay(2, () -> {
				h.assertTrue(s.isAlive() && d.isAlive(), "the suit and its dome are still there");
				h.assertTrue(domesNear(h, p).size() == 1, "one dome, no copy");
				leave(h, p);
				h.succeed();
			});
		});
	}

	/**
	 * v0.17.7 (user): iron repairs the standing Mk IV; climbing back in picks the dome up off the ground and seats it back on the
	 * head AFTER you are inside, then it seals. The suit is on the wearer the same tick the climb in ends, while the stand is still
	 * there (handed over, drawn until the worn armour shows) -- no armourless frame.
	 */
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk4_reenter", timeoutTicks = 100)
	public void climbingBackInPutsTheDomeBackOnAfterwards(GameTestHelper h) {
		ServerPlayer p = tony(h);
		IronManEnergy.setIntegrity(p, MK4, 700f);
		net.minecraft.world.entity.Entity e = com.projecthero.mod.ironman.ability.era1.EraOneEject.ejectSuit(p);
		h.assertTrue(e instanceof com.projecthero.mod.ironman.crate.StandingSuitEntity, "standing, got " + e);
		var s = (com.projecthero.mod.ironman.crate.StandingSuitEntity) e;
		var lying = s.domeEntity();
		h.assertTrue(lying != null && lying.landed() && !lying.rising(), "an eject without the dome move still lays the dome in front");
		h.assertTrue(lying.getZ() - s.getZ() > 0.5, "in front of the suit: dz " + (lying.getZ() - s.getZ()));
		p.teleportTo(s.getX() - 1.5, s.getY(), s.getZ());
		h.assertTrue(s.use(p, new ItemStack(Items.IRON_INGOT), false), "iron repairs the Mk IV too");
		near(h, s.integrity(), 700f + com.projecthero.mod.ironman.crate.StandingSuitEntity.INGOT_REPAIR, "+100");
		h.assertTrue(s.use(p, ItemStack.EMPTY, false), "climbing in");
		h.assertTrue(!lying.rising() && lying.isAlive(), "the dome stays on the ground while you climb in");
		s.setEntryTickForTests(com.projecthero.mod.ironman.crate.StandingSuitEntity.ENTRY_TICKS - 1);
		h.runAfterDelay(2, () -> {
			h.assertTrue(com.projecthero.mod.ironman.IronManArmor.wearingFullSuit(p, MK4), "wearing the Mk IV again");
			h.assertTrue(s.isAlive() && s.handedOver(), "the stand is still there, handed over (no frame without a suit)");
			h.assertTrue(lying.isAlive() && lying.rising() && lying.boundId() == p.getId(), "the dome is rising back onto the head");
			h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraOneEject.domeBusy(p)
					&& !com.projecthero.mod.ironman.ability.era1.EraOneEject.domeComingOff(p), "inside -- now the dome is going back on");
		});
		h.runAfterDelay(2 + com.projecthero.mod.ironman.ability.era1.EraOneEject.DOME_ON_TICKS + 4, () -> {
			h.assertFalse(com.projecthero.mod.ironman.ability.era1.EraOneEject.domeBusy(p), "sealed");
			h.assertFalse(lying.isAlive(), "seated: the loose dome is gone (the helmet shows it again)");
			h.assertTrue(domesNear(h, p).isEmpty(), "no dome left on the ground");
			h.assertFalse(s.isAlive(), "the stand is gone");
			near(h, IronManEnergy.integrity(p, MK4), 700f + com.projecthero.mod.ironman.crate.StandingSuitEntity.INGOT_REPAIR,
					"with the repaired integrity");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void tractorBeamLatchesHoldsScrollsDrainsAndLetsGo(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertFalse(fire(p, 5, true), "nothing aimed at: refused");
		h.assertTrue(TonyStark.abilityReady(p, MK4, EraOneMk4Moves.TRACTOR_ID), "no cooldown after a refusal");
		LivingEntity t = husk(h, p, 0, 4);
		h.assertTrue(fire(p, 5, true), "latches");
		h.assertTrue(EraOneMk4Moves.tractorHeld(p) == t, "holding the husk");
		h.assertTrue(EraOneMk4Moves.tractorSynced(TonyStark.state(p)) > 0f, "the hold distance is synced for the HUD");
		EraOneMk4Moves.setTractorDistance(p, 50f);
		near(h, EraOneMk4Moves.tractorWanted(p), 30f, "clamped to 30");
		EraOneMk4Moves.setTractorDistance(p, 0.5f);
		near(h, EraOneMk4Moves.tractorWanted(p), 2f, "clamped to 2");
		EraOneMk4Moves.setTractorDistance(p, 6f);
		float e0 = IronManEnergy.energy(p, MK4);
		h.runAfterDelay(20, () -> {
			h.assertTrue(EraOneMk4Moves.tractorHeld(p) == t, "no time limit: still held");
			h.assertTrue(com.projecthero.mod.beamclash.BeamClash.reportedWithin(p, 2), "the live beam reports itself to BeamClash");
			float spent = e0 - IronManEnergy.energy(p, MK4);
			h.assertTrue(spent > 1.5f && spent < 4.6f, "about 4 energy a second (less the regen), spent " + spent);
			h.assertTrue(t.getDeltaMovement().lengthSqr() > 1.0e-4 || t.getZ() > p.getZ() + 4.5, "pulled toward the hold point");
			// Shift+V again lets go and starts the cooldown
			edge(p, EraOneMk4Moves.TRACTOR_ID, true);
			h.assertTrue(EraOneMk4Moves.tractorHeld(p) == null, "let go");
			h.assertTrue(EraOneMk4Moves.tractorSynced(TonyStark.state(p)) < 0f, "HUD readout gone");
			h.assertFalse(TonyStark.abilityReady(p, MK4, EraOneMk4Moves.TRACTOR_ID), "its cooldown runs from the release");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void tractorBeamTakesItemsAndSquadmatesAndLetsGoOutOfRange(GameTestHelper h) {
		ServerPlayer p = tony(h);
		ItemEntity item = new ItemEntity(h.getLevel(), p.getX(), p.getEyeY() - 0.1, p.getZ() + 3, new ItemStack(Items.IRON_INGOT));
		item.setDeltaMovement(Vec3.ZERO);
		item.setNoGravity(true); // floating at eye height, on the aim
		h.getLevel().addFreshEntity(item);
		h.assertTrue(EraOneMk4Moves.tractorable(p, item), "items");
		ServerPlayer mate = h.makeMockServerPlayerInLevel();
		mate.setGameMode(GameType.SURVIVAL);
		SquadManager squads = SquadManager.get(h.getLevel().getServer());
		Squad squad = squads.create("trac" + p.getUUID().toString().substring(0, 6), p.getUUID());
		squads.addMember(squad, mate.getUUID());
		h.assertTrue(EraOneMk4Moves.tractorable(p, mate), "squadmates");
		h.assertTrue(EraOneMk4Moves.TRACTOR_RANGE == 30.0, "30-block reach");
		h.assertTrue(fire(p, 5, true), "latches onto the item");
		h.assertTrue(EraOneMk4Moves.tractorHeld(p) == item, "the item");
		// out of range lets go
		item.teleportTo(item.getX(), item.getY(), item.getZ() + 40);
		h.runAfterDelay(2, () -> {
			h.assertTrue(EraOneMk4Moves.tractorHeld(p) == null, "out of range: let go");
			h.assertFalse(TonyStark.abilityReady(p, MK4, EraOneMk4Moves.TRACTOR_ID), "the cooldown runs from the release");
			// a held squadmate gets no fall damage after the drop
			TonyStark.triggerCooldown(p, MK4, EraOneMk4Moves.TRACTOR_ID, 1);
			mate.teleportTo(p.getX(), p.getY(), p.getZ() + 3);
			h.runAfterDelay(3, () -> {
				h.assertTrue(fire(p, 5, true) && EraOneMk4Moves.tractorHeld(p) == mate, "latches onto the squadmate");
				h.runAfterDelay(1, () -> {
					h.assertTrue(EraOneMk4Moves.tractorGrace(mate), "held: no fly kick, no fall damage");
					edge(p, EraOneMk4Moves.TRACTOR_ID, true);
					h.assertTrue(EraOneMk4Moves.tractorHeld(p) == null && EraOneMk4Moves.tractorGrace(mate), "a short grace after the drop");
					squads.disband(squad);
					leave(h, mate);
					leave(h, p);
					h.succeed();
				});
			});
		});
	}

	/**
	 * v0.17.7 (user: "players caught by the tractor beam can struggle out, like Spider-Man's web struggle"): the held player mashes
	 * A / D alternately (the cocoon minigame, {@code SpiderStruggle}); not too easy -- still held after 2 s -- and free within 6 s
	 * at 10 presses a second; the wearer's cooldown runs from the break.
	 */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 180)
	public void aPlayerInTheTractorBeamStrugglesFree(GameTestHelper h) {
		ServerPlayer p = tony(h);
		ServerPlayer mate = h.makeMockServerPlayerInLevel();
		mate.setGameMode(GameType.SURVIVAL);
		SquadManager squads = SquadManager.get(h.getLevel().getServer());
		Squad squad = squads.create("strg" + p.getUUID().toString().substring(0, 6), p.getUUID());
		squads.addMember(squad, mate.getUUID());
		h.runAfterDelay(1, () -> mate.teleportTo(p.getX(), p.getY(), p.getZ() + 3));
		boolean[] latched = new boolean[1];
		h.runAfterDelay(4, () -> {
			// everything is scheduled at the top level: a delayed step that fails an assertion is re-run the next tick
			if (!latched[0]) {
				latched[0] = fire(p, 5, true);
			}
			h.assertTrue(latched[0] && EraOneMk4Moves.tractorHeld(p) == mate, "latches onto the player");
			h.assertTrue(com.projecthero.mod.spider.SpiderStruggle.held(mate), "held: the struggle counts");
		});
		for (int i = 0; i < 70; i++) {
			int key = i % 2 == 0 ? com.projecthero.mod.spider.SpiderStruggle.LEFT : com.projecthero.mod.spider.SpiderStruggle.RIGHT;
			h.runAfterDelay(6 + (long) i * 2, () -> com.projecthero.mod.spider.SpiderStruggle.press(mate, key));
		}
		h.runAfterDelay(45, () -> h.assertTrue(EraOneMk4Moves.tractorHeld(p) == mate,
				"not too easy: still held after 2 s of mashing (" + com.projecthero.mod.spider.SpiderStruggle.progress(mate) + ")"));
		h.runAfterDelay(130, () -> {
			h.assertTrue(EraOneMk4Moves.tractorHeld(p) == null, "struggled free within 6 s");
			h.assertFalse(com.projecthero.mod.spider.SpiderStruggle.held(mate), "nothing holds them now");
			h.assertFalse(TonyStark.abilityReady(p, MK4, EraOneMk4Moves.TRACTOR_ID), "the beam's cooldown runs from the break");
			squads.disband(squad);
			leave(h, mate);
			leave(h, p);
			h.succeed();
		});
	}

	// ================================================================== C

	@GameTest(template = EMPTY_STRUCTURE)
	public void sonarPingMarksMobsAndFindsOres(GameTestHelper h) {
		ServerPlayer p = tony(h);
		husk(h, p, 0, 4);
		husk(h, p, 2, 5);
		h.setBlock(new BlockPos(6, 1, 6), Blocks.DIAMOND_ORE);
		float e0 = IronManEnergy.energy(p, MK4);
		h.assertTrue(EraOneMk4Moves.cKeyForTests(p, 0), "tap C = Sonar Ping");
		h.assertTrue(EraOneMk4Moves.lastPing(p) >= 2, "both husks outlined, got " + EraOneMk4Moves.lastPing(p));
		h.assertTrue(EraOneMk4Moves.lastOres(p) >= 1, "the diamond ore found");
		near(h, IronManEnergy.energy(p, MK4), e0 - EraOneMk4Moves.SONAR_ENERGY, "10 energy");
		h.assertFalse(TonyStark.abilityReady(p, MK4, EraOneMk4Moves.SONAR_ID), "12 s cooldown");
		h.assertFalse(EraOneMk12State.overloadArmed(p), "a tap is never the overload");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void holdingCArmsTheReactorOverload(GameTestHelper h) {
		ServerPlayer p = tony(h);
		float e0 = IronManEnergy.energy(p, MK4);
		h.assertFalse(edge(p, EraOneMk4Moves.SONAR_ID, true), "the press only marks the time");
		h.assertTrue(EraOneMk4Moves.cHeld(p), "C is down");
		h.runAfterDelay(EraOneMk4Moves.OVERLOAD_HOLD_TICKS - 6, () -> h.assertFalse(EraOneMk12State.overloadArmed(p), "not yet"));
		h.runAfterDelay(EraOneMk4Moves.OVERLOAD_HOLD_TICKS + 3, () -> {
			h.assertTrue(EraOneMk12State.overloadArmed(p), "held 1 s: the shared Reactor Overload is armed");
			nearPlus(h, IronManEnergy.energy(p, MK4), e0 - EraOneMk4Moves.OVERLOAD_ENERGY, 3f, "paid its 50 (+ regen)");
			edge(p, EraOneMk4Moves.SONAR_ID, false);
			h.assertTrue(TonyStark.abilityReady(p, MK4, EraOneMk4Moves.SONAR_ID), "letting go after the hold is not a ping");
			h.assertFalse(TonyStark.abilityReady(p, MK4, EraOneMk4Moves.OVERLOAD_ID), "the overload's 20 s cooldown runs");
			LivingEntity t = husk(h, p, 0, 4);
			fire(p, 1, false);
			near(h, lost(t), EraOneMk4Moves.AIR_BLAST_DAMAGE * 2f, "the next hit (an air blast) lands x2");
			leave(h, p);
			h.succeed();
		});
	}

	/** Fall safety for the wearer (the shared Era I hook). */
	private static boolean fallSafe(ServerPlayer p) {
		return com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.fallSafe(p);
	}
}
