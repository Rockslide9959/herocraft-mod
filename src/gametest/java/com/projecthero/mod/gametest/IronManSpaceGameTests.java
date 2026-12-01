package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.flight.DirectionalFlightModel;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManSprintBoost;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.IronManComicRouter;
import com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.entity.IronManMissileEntity;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.ui.IronManUiLayout;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user-approved, from the comics' Space Armour) the Mk VIII Space's own moveset ({@code era1.EraTwoMk8Moves}): the kit numbers,
 * the solar x1.5 / x2, the seven wheel weapons binding to Z, the Orbital Strike's delay and open-sky rule, the flares pulling homing
 * shots off you, the Supernova's charge / release, Sealed Life Support, Radiation Shielding, the speeds and the y > 200 bonus.
 *
 * <p>Sunlight is forced with {@code sunOverrideForTests} and always reset within the same synchronous step (the override is global).
 */
public class IronManSpaceGameTests implements FabricGameTest {
	private static final String SUIT = EraTwoMk8Moves.SUIT;
	private static final IronManSuit MK8 = IronManSuits.MARK_VII;
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final int R = 1, G = 2, X = 3, Z = 4, V = 5, C = 6;
	private static final float HP = 400f;

	private static void floor(GameTestHelper h) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
	}

	private static ServerPlayer tony(GameTestHelper h) {
		h.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		floor(h);
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(SUIT, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, SUIT);
		IronManEnergy.setIntegrity(p, SUIT, IronManEnergy.maxIntegrity(SUIT));
		IronManEnergy.setEnergy(p, SUIT, MK8.energyCapacity());
		BlockPos at = h.absolutePos(new BlockPos(1, 2, 4));
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		p.setYRot(-90f); // facing +x
		p.setXRot(0f);
		EraTwoMk8Moves.resetForTests(p);
		return p;
	}

	private static void full(ServerPlayer p) {
		IronManEnergy.setEnergy(p, SUIT, MK8.energyCapacity());
	}

	/** Clears the Mk VIII's cooldowns (keeps the synced weapon pick). */
	private static void cool(ServerPlayer p) {
		TonyStarkState c = TonyStark.state(p).copy();
		c.abilityReadyAt.keySet().removeIf(k -> k.startsWith(SUIT + "/") && !k.endsWith(EraTwoMk8Moves.WEAPON_PICK_KEY)
				&& !k.endsWith(EraTwoMk8Moves.DRONE_KEY) && !k.endsWith(EraTwoMk8Moves.NOVA_KEY) && !k.endsWith(EraTwoMk8Moves.CANNON_KEY));
		p.setAttached(ModAttachments.TONY_STARK_STATE, c);
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		EraTwoMk8Moves.sunOverrideForTests(null);
		EraTwoMk8Moves.skyOverrideForTests(null);
		EraTwoMk8Moves.shutDownForTests(p);
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	private static <T extends Mob> T mob(GameTestHelper h, ServerPlayer p, EntityType<T> type, double dx, double dz) {
		T m = type.create(h.getLevel());
		m.moveTo(p.getX() + dx, p.getY(), p.getZ() + dz, 90f, 0f);
		m.setNoAi(true);
		m.setPersistenceRequired();
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
		m.setHealth(HP);
		h.getLevel().addFreshEntity(m);
		return m;
	}

	private static float taken(Mob m) {
		return HP - m.getHealth();
	}

	private static boolean near(float a, float b) {
		return Math.abs(a - b) < 0.05f;
	}

	/** Energy within {@code slack} of {@code want} (the reactor's regen pulse can land between ticks: 2.5, x2 in sunlight). */
	private static boolean nearEnergy(float got, float want, float slack) {
		return got >= want - 0.05f && got <= want + slack + 0.05f;
	}

	// ------------------------------------------------------------------ the kit

	@GameTest(template = EMPTY_STRUCTURE)
	public void kitTableAndTheUsersNumbers(GameTestHelper h) {
		// v0.17.7 (user) the unified kit: R / Shift+R, Z / Shift+Z and V / Shift+V are the shared IronManArmoury moves
		String[][] keys = { { "im8_repulsor", "im8_barrage" }, { com.projecthero.mod.ironman.ability.era1.ArmouryMelee.GRAVITON_ID, EraTwoMk8Moves.FLARE_ID },
				{ EraTwoMk8Moves.DASH_ID, EraTwoMk8Moves.DIVE_ID }, { "im8_arm_rocket", "im8_unibeam" }, { "im8_weapon", "im8_wheel" } };
		for (int slot = 1; slot <= 5; slot++) {
			h.assertTrue(keys[slot - 1][0].equals(IronManComicKit.move(SUIT, slot, false).id()), "tap " + slot);
			h.assertTrue(keys[slot - 1][1].equals(IronManComicKit.move(SUIT, slot, true).id()), "shift " + slot);
		}
		IronManComicKit.Move c = IronManComicKit.kit(SUIT).key(C).tap();
		h.assertTrue(EraTwoMk8Moves.ZERO_G_ID.equals(c.id()) && c.input() == IronManComicKit.Input.HOLD, "C = Zero-G Field / hold Overload");
		for (String old : new String[] { "mk7_solar_beam", "mk7_singularity", "mk7_flight_boost",
				// v0.17.7 (user) the unified kit: the Mk VIII's own R / Z / V moves and its seven-weapon wheel are gone
				EraTwoMk8Moves.REPULSOR_ID, EraTwoMk8Moves.LANCE_ID, EraTwoMk8Moves.UNIBEAM_ID, EraTwoMk8Moves.WEAPON_ID, EraTwoMk8Moves.SUPERNOVA_ID, EraTwoMk8Moves.TETHER_ID, EraTwoMk8Moves.WHEEL_ID }) {
			h.assertTrue(IronManComicKit.byId(old) == null, "old move gone: " + old);
		}
		for (String w : EraTwoMk8Moves.WEAPONS) {
			h.assertTrue(IronManComicKit.byId(w) == null, "old wheel weapon gone: " + w);
		}
		// the user's numbers
		var spec = com.projecthero.mod.ironman.ability.era1.ArmourySpec.of(SUIT);
		h.assertTrue(spec.repulsor() == 13f && spec.repulsorCooldown() == 15, "Repulsor Blast 13, 0.75 s");
		h.assertTrue(EraTwoMk8Moves.FLARE_DAMAGE == 18f && EraTwoMk8Moves.FLARE_RADIUS == 8.0 && EraTwoMk8Moves.FLARE_COOLDOWN_TICKS == 8 * 20, "Solar Flare 18 within 8, cd 8 s");
		h.assertTrue(EraTwoMk8Moves.ZERO_G_RADIUS == 8.0 && EraTwoMk8Moves.ZERO_G_TICKS == 6 * 20, "Zero-G Field: 8 blocks, 6 s");
		h.assertTrue(MK8.strengthBonus() == 7f && EraTwoMk8Moves.MELEE == 7f, "melee 7");
		// energy on the Era II scale
		for (String id : new String[] { "im8_repulsor", EraTwoMk8Moves.FLARE_ID, EraTwoMk8Moves.DASH_ID, EraTwoMk8Moves.DIVE_ID, "im8_arm_rocket", "im8_unibeam" }) {
			h.assertTrue(IronManComicKit.energyCost(id) > 0f, id + " costs energy");
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void repulsorBlastHitsThirteenAndPays(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob v = mob(h, p, EntityType.VINDICATOR, 4, 0);
		p.lookAt(EntityAnchorArgument.Anchor.EYES, v.position().add(0, 1.0, 0));
		float e0 = IronManEnergy.energy(p, SUIT);
		IronManComicRouter.fireForTests(p, MK8, R, false); // the unified kit's Repulsor checks and pays its own (the router reports false)
		h.assertTrue(near(taken(v), 13f), "13: " + taken(v));
		h.assertTrue(nearEnergy(IronManEnergy.energy(p, SUIT), e0 - com.projecthero.mod.ironman.ability.era1.ArmourySpec.of(SUIT).repulsorEnergy(), 0f), "paid its energy");
		leave(h, p);
		v.discard();
		h.succeed();
	}

	// ------------------------------------------------------------------ solar

	@GameTest(template = EMPTY_STRUCTURE)
	public void solarCellsDoubleTheRegenInSunlight(GameTestHelper h) {
		ServerPlayer p = tony(h);
		EraTwoMk8Moves.sunOverrideForTests(true);
		h.assertTrue(EraTwoMk8Moves.solarMultiplier(p) == 2f && EraTwoMk8Moves.solarOn(p), "x2 in sunlight (and the HUD sun marker)");
		IronManEnergy.setEnergy(p, SUIT, 500f);
		IronManEnergy.rechargeStep(p, MK8);
		float sunny = IronManEnergy.energy(p, SUIT) - 500f;
		EraTwoMk8Moves.sunOverrideForTests(false);
		h.assertTrue(EraTwoMk8Moves.solarMultiplier(p) == 0.5f && !EraTwoMk8Moves.solarOn(p), "x0.5 at night");
		IronManEnergy.setEnergy(p, SUIT, 500f);
		IronManEnergy.rechargeStep(p, MK8);
		float night = IronManEnergy.energy(p, SUIT) - 500f;
		EraTwoMk8Moves.sunOverrideForTests(null);
		h.assertTrue(near(sunny, MK8.energyRegenPerSecond() * 2f), "one second of sun: +" + sunny);
		h.assertTrue(near(night, MK8.energyRegenPerSecond() * 0.5f), "one second of night: +" + night);
		// another suit is never touched by the solar cells
		h.assertTrue(near(EraTwoMk8Moves.solarMultiplier(h.makeMockServerPlayerInLevel()), 1f), "no suit, no solar cells");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ the other moves

	@GameTest(template = EMPTY_STRUCTURE)
	public void solarFlareMeteorDiveAndZeroG(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob v = mob(h, p, EntityType.VINDICATOR, 4, 0);
		// Solar Flare: 18 + blindness within 8 (v0.17.7 unified kit)
		h.assertTrue(IronManComicRouter.fireForTests(p, MK8, G, true), "Shift+G");
		h.assertTrue(near(taken(v), 18f) && v.hasEffect(MobEffects.BLINDNESS), "18 and blinded: " + taken(v));
		// Meteor Dive: refused on the ground; the impact scales 15 + 1.5 a block up to 60
		h.assertFalse(IronManComicRouter.fireForTests(p, MK8, X, true), "too low to dive on the ground");
		h.assertTrue(EraTwoMk8Moves.meteorDamage(0) == 15f && near(EraTwoMk8Moves.meteorDamage(10), 30f) && EraTwoMk8Moves.meteorDamage(100) == 60f,
				"15 + 1.5 a block, max 60");
		float before = taken(v);
		EraTwoMk8Moves.impact(p, 20);
		h.assertTrue(near(taken(v) - before, 45f), "a 20-block dive lands 45: " + (taken(v) - before));
		// Zero-G Field (C tap): mobs inside float; hold C = the Reactor Overload
		h.assertTrue(EraTwoMk8Moves.cKeyForTests(p, 0), "C tap = Zero-G Field");
		h.assertTrue(v.hasEffect(MobEffects.LEVITATION), "floating");
		h.assertFalse(TonyStark.abilityReady(p, SUIT, EraTwoMk8Moves.ZERO_G_ID), "its cooldown runs");
		h.assertTrue(EraTwoMk8Moves.cKeyForTests(p, 20), "hold C = Reactor Overload");
		h.assertFalse(TonyStark.abilityReady(p, SUIT, EraTwoMk8Moves.OVERLOAD_ID), "the overload's own cooldown");
		leave(h, p);
		v.discard();
		h.succeed();
	}

	// ------------------------------------------------------------------ passives

	@GameTest(template = EMPTY_STRUCTURE)
	public void sealedLifeSupportImmunities(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertTrue(EraTwoMk8Moves.lifeSupportBlocks(p, MK8, p.damageSources().drown()), "no drowning");
		h.assertTrue(EraTwoMk8Moves.lifeSupportBlocks(p, MK8, p.damageSources().inWall()), "no suffocation");
		h.assertTrue(EraTwoMk8Moves.lifeSupportBlocks(p, MK8, p.damageSources().freeze()), "no freezing");
		h.assertTrue(EraTwoMk8Moves.lifeSupportBlocks(p, MK8, p.damageSources().wither()), "no wither damage");
		h.assertFalse(EraTwoMk8Moves.lifeSupportBlocks(p, MK8, p.damageSources().generic()), "an ordinary hit still lands");
		h.assertFalse(p.canBeAffected(new MobEffectInstance(MobEffects.POISON, 100)), "poison can't take hold");
		p.addEffect(new MobEffectInstance(MobEffects.WITHER, 100));
		h.assertFalse(p.hasEffect(MobEffects.WITHER), "nor wither");
		h.assertTrue(p.canBeAffected(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100)), "other effects still apply");
		ServerPlayer bare = h.makeMockServerPlayerInLevel();
		h.assertTrue(bare.canBeAffected(new MobEffectInstance(MobEffects.POISON, 100)), "without the suit poison works as usual");
		h.assertTrue(MK8.waterBreathing(), "and it breathes underwater");
		h.getLevel().getServer().getPlayerList().remove(bare);
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void radiationShieldingHalvesBossBeams(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob boss = mob(h, p, EntityType.VINDICATOR, 5, 0);
		boss.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		boss.setHealth(1000);
		h.assertTrue(EraTwoMk8Moves.incomingFactor(p, MK8, p.damageSources().mobAttack(boss)) == 1f, "a boss's melee: full");
		com.projecthero.mod.beamclash.BeamClash.report(boss, boss.getEyePosition(), new Vec3(-1, 0, 0), 10, 1f, 0xFFFFFF);
		h.assertTrue(near(EraTwoMk8Moves.incomingFactor(p, MK8, p.damageSources().mobAttack(boss)), 0.5f), "a boss beam: halved");
		h.assertTrue(EraTwoMk8Moves.shieldsRadiation(p, MK8, p.damageSources().mobAttack(boss)), "the shielding steps in over the fire immunity");
		Mob grunt = mob(h, p, EntityType.VINDICATOR, 3, 2);
		grunt.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
		grunt.setHealth(40);
		com.projecthero.mod.beamclash.BeamClash.report(grunt, grunt.getEyePosition(), new Vec3(-1, 0, 0), 10, 1f, 0xFFFFFF);
		h.assertTrue(EraTwoMk8Moves.incomingFactor(p, MK8, p.damageSources().mobAttack(grunt)) == 1f, "a regular mob's beam is not a boss beam");
		h.assertTrue(EraTwoMk8Moves.incomingFactor(p, IronManSuits.MARK_6, p.damageSources().mobAttack(boss)) == 1f, "only the Mk VIII");
		leave(h, p);
		boss.discard();
		grunt.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void speedsEscapeVelocityAndTheHighAltitudeBonus(GameTestHelper h) {
		h.assertTrue(MK8.flightNormalBps() == 30.0 && MK8.flightSprintBps() == 60.0, "30 / 60");
		h.assertTrue(IronManSprintBoost.speedFor(SUIT) == 120.0, "Escape Velocity 120 (the shared double-tap boost)");
		ServerPlayer p = tony(h);
		h.assertTrue(EraTwoMk8Moves.altitudeMultiplier(p) == 1.0, "x1 down here");
		p.teleportTo(p.getX(), EraTwoMk8Moves.HIGH_ALTITUDE_Y + 10, p.getZ());
		h.assertTrue(EraTwoMk8Moves.altitudeMultiplier(p) == 1.2, "x1.2 above y 200");
		double k = EraTwoMk8Moves.altitudeMultiplier(p);
		DirectionalFlightModel.Tune cruise = DirectionalFlightModel.ironManSuit(MK8.flightSpeed(), MK8.flightAcceleration(), MK8.maxFlightSpeedMps(),
				MK8.flightCruiseFor(false), false, false, k);
		DirectionalFlightModel.Tune sprint = DirectionalFlightModel.ironManSuit(MK8.flightSpeed(), MK8.flightAcceleration(), MK8.maxFlightSpeedMps(),
				MK8.flightCruiseFor(true), true, false, k);
		DirectionalFlightModel.Tune escape = DirectionalFlightModel.ironManSuit(MK8.flightSpeed(), MK8.flightAcceleration(), MK8.maxFlightSpeedMps(),
				MK8.flightCruiseFor(true), true, false, k * 120.0 / 60.0);
		h.assertTrue(Math.abs(cruise.speed() * 20 - 36.0) < 0.01, "cruise 30 -> 36 up high: " + cruise.speed() * 20);
		h.assertTrue(Math.abs(sprint.speed() * 20 - 72.0) < 0.01, "sprint 60 -> 72 up high: " + sprint.speed() * 20);
		h.assertTrue(Math.abs(escape.speed() * 20 - 144.0) < 0.01, "Escape Velocity 120 -> 144 up high: " + escape.speed() * 20);
		leave(h, p);
		h.succeed();
	}
}
