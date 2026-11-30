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
				{ EraOneMk4Moves.AIR_BLAST_ID, EraOneMk4Moves.CANNON_ID }, { EraOneMk4Moves.EEL_LASH_ID, EraOneMk4Moves.DISCHARGE_ID },
				{ EraOneMk4Moves.JETS_ID, EraOneMk4Moves.DIVE_ID }, { EraOneMk4Moves.HARPOON_ID, EraOneMk4Moves.CRUSH_ID },
				{ EraOneMk4Moves.INK_ID, EraOneMk4Moves.TRACTOR_ID }, { EraOneMk4Moves.SONAR_ID, null } };
		IronManComicKit.Kit kit = IronManComicKit.kit(MK4);
		for (int slot = 1; slot <= 6; slot++) {
			IronManComicKit.Key key = kit.key(slot);
			h.assertTrue(key.tap().id().equals(ids[slot - 1][0]), "slot " + slot + " tap is " + ids[slot - 1][0] + ", got " + key.tap().id());
			h.assertTrue(ids[slot - 1][1] == null ? key.shift() == null : key.shift().id().equals(ids[slot - 1][1]),
					"slot " + slot + " Shift is " + ids[slot - 1][1]);
		}
		// the user's numbers
		h.assertTrue(EraOneMk4Moves.AIR_BLAST_DAMAGE == 12f && EraOneMk4Moves.AIR_BLAST_COOLDOWN_TICKS == 20, "Repulsor Blast 12, 1 s");
		h.assertTrue(EraOneMk4Moves.CANNON_DAMAGE == 22f && EraOneMk4Moves.CANNON_CHARGE_TICKS == 20 && EraOneMk4Moves.CANNON_COOLDOWN_TICKS == 120,
				"Pressure Cannon 22, 1 s charge, 6 s");
		h.assertTrue(EraOneMk4Moves.EEL_LASH_DAMAGE == 10f && EraOneMk4Moves.EEL_CHAIN_DAMAGE == 6f && EraOneMk4Moves.EEL_CHAIN_COUNT == 2
				&& EraOneMk4Moves.EEL_STUN_TICKS == 20 && EraOneMk4Moves.EEL_LASH_COOLDOWN_TICKS == 100, "Eel Lash 10 + 2 x 6, 1 s stun, 5 s");
		h.assertTrue(EraOneMk4Moves.DISCHARGE_DAMAGE == 14f && EraOneMk4Moves.dischargeRadius(false) == 5.0 && EraOneMk4Moves.dischargeRadius(true) == 10.0
				&& EraOneMk4Moves.DISCHARGE_COOLDOWN_TICKS == 200, "Eel Discharge 14 within 5 / 10, 10 s");
		h.assertTrue(EraOneMk4Moves.HARPOON_DAMAGE == 10f && EraOneMk4Moves.HARPOON_RANGE == 24.0 && EraOneMk4Moves.HARPOON_COOLDOWN_TICKS == 120,
				"Harpoon 10, 24 blocks, 6 s");
		h.assertTrue(EraOneMk4Moves.CRUSH_DAMAGE == 30f && EraOneMk4Moves.crushRadius(false) == 8.0 && EraOneMk4Moves.crushRadius(true) == 12.0
				&& EraOneMk4Moves.CRUSH_COOLDOWN_TICKS == 90 * 20 && EraOneMk4Moves.CRUSH_SLOW_TICKS == 80 && EraOneMk4Moves.CRUSH_SLOW_AMPLIFIER == 2,
				"Abyssal Crush 30, 8 / 12, 90 s, Slowness III 4 s");
		h.assertTrue(EraOneMk4Moves.jetsBlocks(false) == 6.0 && EraOneMk4Moves.jetsBlocks(true) == 16.0 && EraOneMk4Moves.JETS_COOLDOWN_TICKS == 60,
				"Hydro Jets 6 / 16 blocks, 3 s");
		h.assertTrue(EraOneMk4Moves.DIVE_DAMAGE == 12f && EraOneMk4Moves.DIVE_RADIUS == 3.0 && EraOneMk4Moves.DIVE_COOLDOWN_TICKS == 160,
				"Depth Dive 12 within 3, 8 s");
		h.assertTrue(EraOneMk4Moves.INK_TICKS == 120 && EraOneMk4Moves.INK_COOLDOWN_TICKS == 280, "Ink 6 s, 14 s");
		h.assertTrue(EraOneMk4Moves.TRACTOR_RANGE == 30.0 && EraOneMk4Moves.TRACTOR_MIN_DISTANCE == 2f && EraOneMk4Moves.TRACTOR_MAX_DISTANCE == 30f
				&& IronManComicKit.energyPerSecond(EraOneMk4Moves.TRACTOR_ID) == 4f, "Tractor 30 blocks, 2-30, 4/s");
		h.assertTrue(EraOneMk4Moves.SONAR_RADIUS == 32.0 && EraOneMk4Moves.SONAR_MARK_TICKS == 120 && EraOneMk4Moves.SONAR_ORE_RADIUS == 16
				&& EraOneMk4Moves.SONAR_COOLDOWN_TICKS == 240, "Sonar 32 / 6 s / ores 16, 12 s");
		h.assertTrue(EraOneMk4Moves.OVERLOAD_HOLD_TICKS == 20 && EraOneMk4Moves.OVERLOAD_COOLDOWN_TICKS == 400, "Overload 1 s hold, 20 s");
		// energy (Mk I-style low costs)
		float[] want = { 8, 20, 12, 20, 10, 60, 8, 15, 15 };
		String[] who = { EraOneMk4Moves.AIR_BLAST_ID, EraOneMk4Moves.CANNON_ID, EraOneMk4Moves.EEL_LASH_ID, EraOneMk4Moves.DISCHARGE_ID,
				EraOneMk4Moves.HARPOON_ID, EraOneMk4Moves.CRUSH_ID, EraOneMk4Moves.JETS_ID, EraOneMk4Moves.DIVE_ID, EraOneMk4Moves.INK_ID };
		for (int i = 0; i < who.length; i++) {
			h.assertTrue(IronManComicKit.energyCost(who[i]) == want[i], who[i] + " costs " + want[i]);
		}
		h.assertTrue(EraOneMk4Moves.SONAR_ENERGY == 10f && EraOneMk4Moves.OVERLOAD_ENERGY == 50f, "sonar 10, overload 50");
		// the old moves are gone
		for (String old : new String[] { "e1mk4_torpedo", "e1mk4_headlamps", "e1mk4_bubble_shield", "e1mk4_mine_field" }) {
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
		h.assertFalse(hasModifier(p, Attributes.JUMP_STRENGTH, "iron_man_hydro_land_jump"), "in water: normal jumps");
		h.assertFalse(hasModifier(p, Attributes.MOVEMENT_SPEED, "iron_man_hydro_swim_speed"), "walking, not swimming");
		p.setSwimming(true);
		IronManPassives.tick(p);
		h.assertTrue(hasModifier(p, Attributes.MOVEMENT_SPEED, "iron_man_hydro_swim_speed"), "sprint-swimming: the swim boost");
		h.assertTrue(p.getAttributeValue(Attributes.WATER_MOVEMENT_EFFICIENCY) >= 1.0 && p.hasEffect(MobEffects.DOLPHINS_GRACE),
				"full water efficiency + Dolphin's Grace");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void underwaterItWalksTheSeabedLikeLand(GameTestHelper h) {
		ServerPlayer p = tony(h);
		water(h, p);
		h.assertTrue(p.isInWater() && EraOneMk4Moves.walksUnderwater(p), "walking underwater in the Mk IV");
		p.setDeltaMovement(Vec3.ZERO);
		p.travel(Vec3.ZERO);
		double hydro = p.getDeltaMovement().y;
		h.assertTrue(hydro < -0.07, "land gravity underwater (no float), got " + hydro);
		// a seabed jump is a normal land jump, not swimming up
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
		// sprint-swimming keeps the (boosted) water physics
		p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(IronManItems.armor(MK4, ArmorItem.Type.HELMET)));
		p.setSwimming(true);
		h.assertFalse(EraOneMk4Moves.walksUnderwater(p), "swimming is swimming");
		leave(h, p);
		h.succeed();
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
		h.assertTrue(EraOneMk4Moves.waterFlightMultiplier(p) == EraOneMk4Moves.WATER_FLIGHT_MULTIPLIER && EraOneMk4Moves.WATER_FLIGHT_MULTIPLIER > 1.0,
				"faster flight underwater");
		// H never opens the sealed dome
		h.assertTrue(IronManFaceplate.sealed(p), "the dome is sealed");
		h.assertFalse(IronManFaceplate.toggle(p), "H refuses");
		h.assertFalse(IronManFaceplate.isOpen(p), "still closed");
		leave(h, p);
		h.succeed();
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
		h.assertTrue(com.projecthero.mod.ironman.ability.RepulsorArm.lastLeft(p) != null, "a random hand");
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
			near(h, lost(a), EraOneMk4Moves.CANNON_DAMAGE, "the first in line");
			near(h, lost(b), EraOneMk4Moves.CANNON_DAMAGE, "and the one behind (pierce)");
			near(h, lost(aside), 0f, "nothing off the line");
			h.assertTrue(b.getDeltaMovement().z > 1.0, "strong knockback, got " + b.getDeltaMovement());
			leave(h, p);
			h.succeed();
		});
	}

	// ================================================================== G / Shift+G

	@GameTest(template = EMPTY_STRUCTURE)
	public void eelLashHitsTenAndArcsToTwoMore(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity t = husk(h, p, 0, 4);
		LivingEntity c1 = husk(h, p, 1.5, 4);
		LivingEntity c2 = husk(h, p, -1.5, 4.5);
		LivingEntity c3 = husk(h, p, 2.5, 5.5);
		h.assertTrue(fire(p, 2, false), "fires");
		near(h, lost(t), EraOneMk4Moves.EEL_LASH_DAMAGE, "the target");
		near(h, lost(c1), EraOneMk4Moves.EEL_CHAIN_DAMAGE, "first arc");
		near(h, lost(c2), EraOneMk4Moves.EEL_CHAIN_DAMAGE, "second arc");
		near(h, lost(c3), 0f, "only two arcs on land");
		h.assertTrue(t.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) || ((Mob) t).isNoAi(), "stunned");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void eelLashUnderwaterArcsToEveryMobInTheWater(GameTestHelper h) {
		ServerPlayer p = tony(h);
		water(h, p);
		LivingEntity t = husk(h, p, 0, 4);
		LivingEntity c1 = husk(h, p, 1.5, 4);
		LivingEntity c2 = husk(h, p, -1.5, 4.5);
		LivingEntity c3 = husk(h, p, 2.5, 5.5);
		for (LivingEntity e : new LivingEntity[] { t, c1, c2, c3 }) {
			h.getLevel().setBlockAndUpdate(e.blockPosition(), Blocks.WATER.defaultBlockState());
		}
		h.runAfterDelay(3, () -> {
			h.assertTrue(c3.isInWater(), "the far one stands in water");
			h.assertTrue(fire(p, 2, false), "fires");
			near(h, lost(t), EraOneMk4Moves.EEL_LASH_DAMAGE, "the target");
			near(h, lost(c3), EraOneMk4Moves.EEL_CHAIN_DAMAGE, "underwater it also arcs to every mob in water within 4");
			leave(h, p);
			h.succeed();
		});
	}

	// the big area moves get batches of their own, so they never reach a neighbouring test's mobs
	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk4_discharge")
	public void eelDischargeFourteenWithinFiveTenUnderwater(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity close = husk(h, p, 0, 3);
		LivingEntity far = husk(h, p, 0, 6.3);
		h.assertTrue(fire(p, 2, true), "fires");
		near(h, lost(close), EraOneMk4Moves.DISCHARGE_DAMAGE, "14 within 5");
		near(h, lost(far), 0f, "nothing at 6 on land");
		water(h, p);
		h.assertTrue(EraOneMk4Moves.wet(p), "underwater");
		edge(p, EraOneMk4Moves.DISCHARGE_ID, true);
		near(h, lost(far), EraOneMk4Moves.DISCHARGE_DAMAGE, "the radius doubles underwater (10)");
		leave(h, p);
		h.succeed();
	}

	// ================================================================== Z / Shift+Z

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void harpoonReelsAMobInOrYouToABigOne(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity t = husk(h, p, 0, 5);
		h.assertTrue(fire(p, 4, false), "fires");
		near(h, lost(t), EraOneMk4Moves.HARPOON_DAMAGE, "10");
		h.assertTrue(EraOneMk4Moves.harpoonPhase(p) == 1, "a small mob is reeled in");
		h.runAfterDelay(1, () -> {
			h.assertTrue(t.getDeltaMovement().z < -0.2 || t.getZ() < p.getZ() + 4.5, "pulled toward you, got " + t.getDeltaMovement());
			t.discard();
			Mob big = mob(h, EntityType.RAVAGER, p, 0, 5);
			edge(p, EraOneMk4Moves.HARPOON_ID, true);
			h.assertTrue(EraOneMk4Moves.heavy(big) && EraOneMk4Moves.harpoonPhase(p) == 2, "a big mob reels YOU in");
			h.assertTrue(fallSafe(p), "fall-safe");
			h.runAfterDelay(1, () -> {
				h.assertTrue(p.getDeltaMovement().z > 0.3, "you fly at it, got " + p.getDeltaMovement());
				big.discard();
				leave(h, p);
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void harpoonIntoABlockPullsYouToIt(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.setBlock(new BlockPos(3, 3, 6), Blocks.STONE);
		h.assertTrue(fire(p, 4, false), "fires at the wall");
		h.assertTrue(EraOneMk4Moves.harpoonPhase(p) == 3, "hooked a block");
		h.runAfterDelay(1, () -> {
			h.assertTrue(p.getDeltaMovement().z > 0.3, "pulled to it, got " + p.getDeltaMovement());
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "e1mk4_crush", timeoutTicks = 80)
	public void abyssalCrushThirtyAtTheCentreWithSlownessThree(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity close = husk(h, p, 0, 1.5);
		LivingEntity mid = husk(h, p, 0, 5.5);
		h.assertTrue(fire(p, 4, true), "the ultimate starts charging");
		h.assertTrue(EraOneMk4Moves.crushCharging(p), "charging 1 s");
		near(h, lost(close), 0f, "nothing during the charge");
		h.runAfterDelay(EraOneMk4Moves.CRUSH_CHARGE_TICKS + 3, () -> {
			h.assertFalse(EraOneMk4Moves.crushCharging(p), "went off");
			near(h, lost(close), EraOneMk4Moves.CRUSH_DAMAGE, "30 at the centre");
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
	public void depthDiveSlamsTwelveWithinThree(GameTestHelper h) {
		ServerPlayer p = tony(h);
		p.setXRot(80f); // aimed down at the floor
		LivingEntity t = husk(h, p, 0, 2);
		LivingEntity far = husk(h, p, 0, 5.5);
		h.assertTrue(fire(p, 3, true), "fires");
		h.assertTrue(EraOneMk4Moves.diving(p), "diving");
		h.runAfterDelay(5, () -> {
			h.assertFalse(EraOneMk4Moves.diving(p), "slammed on impact");
			near(h, lost(t), EraOneMk4Moves.DIVE_DAMAGE, "12 within 3");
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
