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
		String[][] keys = { { EraTwoMk8Moves.REPULSOR_ID, EraTwoMk8Moves.LANCE_ID }, { EraTwoMk8Moves.UNIBEAM_ID, EraTwoMk8Moves.FLARE_ID },
				{ EraTwoMk8Moves.DASH_ID, EraTwoMk8Moves.DIVE_ID }, { EraTwoMk8Moves.WEAPON_ID, EraTwoMk8Moves.SUPERNOVA_ID },
				{ EraTwoMk8Moves.TETHER_ID, EraTwoMk8Moves.WHEEL_ID } };
		for (int slot = 1; slot <= 5; slot++) {
			h.assertTrue(keys[slot - 1][0].equals(IronManComicKit.move(SUIT, slot, false).id()), "tap " + slot);
			h.assertTrue(keys[slot - 1][1].equals(IronManComicKit.move(SUIT, slot, true).id()), "shift " + slot);
		}
		IronManComicKit.Move c = IronManComicKit.kit(SUIT).key(C).tap();
		h.assertTrue(EraTwoMk8Moves.ZERO_G_ID.equals(c.id()) && c.input() == IronManComicKit.Input.HOLD, "C = Zero-G Field / hold Overload");
		h.assertTrue(IronManComicKit.byId("mk7_solar_beam") == null && IronManComicKit.byId("mk7_singularity") == null
				&& IronManComicKit.byId("mk7_flight_boost") == null, "the old comic Mk VIII moves are gone");
		// the user's numbers
		h.assertTrue(IronManComicKit.byId(EraTwoMk8Moves.REPULSOR_ID).damage() == 16f
				&& IronManComicKit.byId(EraTwoMk8Moves.REPULSOR_ID).cooldownTicks() == 15, "Repulsor Blast 16, 0.75 s");
		h.assertTrue(EraTwoMk8Moves.LANCE_DAMAGE == 10f && EraTwoMk8Moves.LANCE_SUN_DAMAGE == 15f, "Solar Lance 10 / 15 in sunlight");
		h.assertTrue(EraTwoMk8Moves.UNIBEAM_DAMAGE == 18f && EraTwoMk8Moves.UNIBEAM_SUN_MULTIPLIER == 1.5f, "Unibeam 18, x1.5 in sunlight");
		h.assertTrue(EraTwoMk8Moves.FLARE_DAMAGE == 15f && EraTwoMk8Moves.FLARE_RADIUS == 8.0, "Solar Flare 15 within 8");
		h.assertTrue(EraTwoMk8Moves.SUPERNOVA_DAMAGE == 50f && EraTwoMk8Moves.SUPERNOVA_RADIUS == 12.0
				&& EraTwoMk8Moves.SUPERNOVA_CHARGE_TICKS == 30 && EraTwoMk8Moves.SUPERNOVA_COOLDOWN_TICKS == 90 * 20
				&& EraTwoMk8Moves.SUPERNOVA_ENERGY == 60f, "Supernova: 1.5 s charge, 50 within 12, 90 s, 60 energy");
		h.assertTrue(EraTwoMk8Moves.ZERO_G_RADIUS == 8.0 && EraTwoMk8Moves.ZERO_G_TICKS == 6 * 20, "Zero-G Field: 8 blocks, 6 s");
		h.assertTrue(EraTwoMk8Moves.MISSILE_COUNT == 6 && EraTwoMk8Moves.MISSILE_DAMAGE == 12f, "missiles 6 x 12");
		h.assertTrue(EraTwoMk8Moves.ORBITAL_DAMAGE == 40f && EraTwoMk8Moves.ORBITAL_RADIUS == 4.0 && EraTwoMk8Moves.ORBITAL_DELAY_TICKS == 40,
				"orbital 40 within 4 after 2 s");
		h.assertTrue(EraTwoMk8Moves.CANNON_CHARGE_TICKS == 30 && EraTwoMk8Moves.CANNON_DAMAGE == 35f, "cannon 1.5 s, 35");
		h.assertTrue(EraTwoMk8Moves.COOLANT_DAMAGE * 20f / EraTwoMk8Moves.COOLANT_HIT_EVERY == 4f, "coolant 4 a second");
		h.assertTrue(EraTwoMk8Moves.MINE_COUNT == 3 && EraTwoMk8Moves.MINE_DAMAGE == 14f && EraTwoMk8Moves.MINE_FUSE_TICKS == 40, "mines 3 x 14 after 2 s");
		h.assertTrue(EraTwoMk8Moves.DRONE_TICKS == 15 * 20 && EraTwoMk8Moves.DRONE_DAMAGE == 4f, "drone 15 s, 4 a bolt");
		h.assertTrue(MK8.strengthBonus() == 7f && EraTwoMk8Moves.MELEE == 7f, "melee 7");
		// energy on the Era II scale
		for (String id : new String[] { EraTwoMk8Moves.REPULSOR_ID, EraTwoMk8Moves.FLARE_ID, EraTwoMk8Moves.DASH_ID, EraTwoMk8Moves.DIVE_ID,
				EraTwoMk8Moves.SUPERNOVA_ID, EraTwoMk8Moves.UNIBEAM_ID, EraTwoMk8Moves.LANCE_ID }) {
			h.assertTrue(IronManComicKit.energyCost(id) > 0f, id + " costs energy");
		}
		for (String w : EraTwoMk8Moves.WEAPONS) {
			h.assertTrue(IronManComicKit.byId(w) != null && (IronManComicKit.energyCost(w) > 0f || IronManComicKit.energyPerSecond(w) > 0f),
					w + " is registered with a price");
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void repulsorBlastHitsSixteenAndPays(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob v = mob(h, p, EntityType.VINDICATOR, 4, 0);
		p.lookAt(EntityAnchorArgument.Anchor.EYES, v.position().add(0, 1.0, 0));
		float e0 = IronManEnergy.energy(p, SUIT);
		h.assertTrue(IronManComicRouter.fireForTests(p, MK8, R, false), "R fires");
		h.assertTrue(near(taken(v), 16f), "16: " + taken(v));
		h.assertTrue(nearEnergy(IronManEnergy.energy(p, SUIT), e0 - EraTwoMk8Moves.REPULSOR_ENERGY, 0f), "paid 10");
		leave(h, p);
		v.discard();
		h.succeed();
	}

	// ------------------------------------------------------------------ solar

	@GameTest(template = EMPTY_STRUCTURE)
	public void solarDamageIsOneAndAHalfInSunlight(GameTestHelper h) {
		h.assertTrue(EraTwoMk8Moves.lanceDamage(false) == 10f && EraTwoMk8Moves.lanceDamage(true) == 15f, "lance 10 / 15");
		h.assertTrue(near(EraTwoMk8Moves.unibeamDamage(true), 27f) && EraTwoMk8Moves.unibeamDamage(false) == 18f, "unibeam 18 / 27");
		h.assertTrue(near(EraTwoMk8Moves.supernovaDamage(true), 75f) && EraTwoMk8Moves.supernovaDamage(false) == 50f, "supernova 50 / 75");
		ServerPlayer p = tony(h);
		Mob v = mob(h, p, EntityType.VINDICATOR, 4, 0);
		p.lookAt(EntityAnchorArgument.Anchor.EYES, v.position().add(0, 1.0, 0));
		// the Solar Lance: 11 ticks = two damage ticks
		EraTwoMk8Moves.sunOverrideForTests(false);
		EraTwoMk8Moves.lanceForTests(p, 11);
		EraTwoMk8Moves.sunOverrideForTests(null);
		h.assertTrue(near(taken(v), 20f), "lance, no sun: 2 x 10 = " + taken(v));
		h.assertTrue(com.projecthero.mod.beamclash.BeamClash.reportedWithin(p, 2), "the lance reports to BeamClash");
		float before = taken(v);
		EraTwoMk8Moves.sunOverrideForTests(true);
		EraTwoMk8Moves.lanceForTests(p, 11);
		EraTwoMk8Moves.sunOverrideForTests(null);
		h.assertTrue(near(taken(v) - before, 30f), "lance in sunlight: 2 x 15 = " + (taken(v) - before));
		// the Unibeam: 18 a damage tick, x1.5 in sunlight; up front 15 + 20 a second
		before = taken(v);
		float e0 = IronManEnergy.energy(p, SUIT);
		EraTwoMk8Moves.sunOverrideForTests(true);
		h.assertTrue(EraTwoMk8Moves.unibeamForTests(p, 11), "G held 11 ticks");
		EraTwoMk8Moves.sunOverrideForTests(null);
		h.assertTrue(near(taken(v) - before, 54f), "unibeam in sunlight: 2 x 27 = " + (taken(v) - before));
		float spent = e0 - IronManEnergy.energy(p, SUIT);
		h.assertTrue(Math.abs(spent - (EraTwoMk8Moves.UNIBEAM_ENERGY + EraTwoMk8Moves.UNIBEAM_ENERGY_PER_SECOND * 10f / 20f)) < 1.5f,
				"15 up front + 20 a second: " + spent);
		h.assertTrue(com.projecthero.mod.beamclash.BeamClash.reportedWithin(p, 2), "the unibeam reports to BeamClash");
		h.assertFalse(TonyStark.abilityReady(p, SUIT, EraTwoMk8Moves.UNIBEAM_ID), "the unibeam's cooldown starts on the release");
		leave(h, p);
		v.discard();
		h.succeed();
	}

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

	// ------------------------------------------------------------------ the weapon wheel

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyWheelWeaponBindsToZ(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertTrue(EraTwoMk8Moves.WEAPONS.length == 7, "seven wedges");
		h.assertTrue(EraTwoMk8Moves.W_MISSILES.equals(EraTwoMk8Moves.selectedWeapon(TonyStark.state(p))), "the missiles by default");
		for (String w : EraTwoMk8Moves.WEAPONS) {
			cool(p);
			full(p);
			// the C2S wheel pick
			com.projecthero.mod.network.IronManWeaponWheelPayload.handleServer(p, w);
			h.assertTrue(w.equals(EraTwoMk8Moves.selectedWeapon(TonyStark.state(p))), w + " equipped (synced)");
			if (EraTwoMk8Moves.W_ORBITAL.equals(w)) {
				EraTwoMk8Moves.skyOverrideForTests(true);
			}
			EraTwoMk8Moves.weaponKeyForTests(p, true);
			EraTwoMk8Moves.skyOverrideForTests(null);
			switch (w) {
				case EraTwoMk8Moves.W_CANNON -> h.assertTrue(EraTwoMk8Moves.cannonCharging(p), "Z charges the Particle Cannon");
				case EraTwoMk8Moves.W_COOLANT -> h.assertTrue(EraTwoMk8Moves.spraying(p), "Z sprays the Coolant");
				default -> h.assertFalse(TonyStark.abilityReady(p, SUIT, w), "Z fired " + w + " (its own cooldown runs)");
			}
			EraTwoMk8Moves.weaponKeyForTests(p, false);
			h.assertFalse(EraTwoMk8Moves.cannonCharging(p) || EraTwoMk8Moves.spraying(p), "the release stops a held weapon");
		}
		h.assertTrue(EraTwoMk8Moves.minesOut(p) == EraTwoMk8Moves.MINE_COUNT, "three mines thrown");
		h.assertTrue(EraTwoMk8Moves.flaresOut(p) == EraTwoMk8Moves.FLARE_COUNT, "four flares out");
		h.assertTrue(EraTwoMk8Moves.droneUp(p, h.getLevel().getGameTime()), "the drone is up");
		h.assertTrue(EraTwoMk8Moves.strikesPending(p) == 1, "an orbital strike counting down");
		// the wheel's hit test with seven wedges: every wedge's centre and both edges select it
		int n = EraTwoMk8Moves.WEAPONS.length;
		for (int i = 0; i < n; i++) {
			double c = IronManUiLayout.sectorCentre(i, n);
			double half = Math.PI / n;
			for (double off : new double[] { 0.0, -half + 0.02, half - 0.02 }) {
				h.assertTrue(IronManUiLayout.wheelSector(Math.cos(c + off) * 70, Math.sin(c + off) * 70, n, 20) == i, "wedge " + i + " hit test");
			}
		}
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void wheelTextWrapsInsideTheCentreDisc(GameTestHelper h) {
		com.google.gson.JsonObject lang;
		try (java.io.InputStream in = IronManSpaceGameTests.class.getResourceAsStream("/assets/projecthero/lang/en_us.json")) {
			lang = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))
					.getAsJsonObject();
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
		for (int[] s : new int[][] { { 320, 240 }, { 426, 240 }, { 960, 540 } }) {
			int tw = IronManUiLayout.wheelTextWidth(IronManUiLayout.wheelRadii(s[0], s[1])[0]);
			for (String w : EraTwoMk8Moves.WEAPONS) {
				String name = lang.get("hud.projecthero.ironman.comic." + w).getAsString();
				String desc = lang.get("screen.projecthero.weapon_wheel.desc.space." + w).getAsString();
				h.assertTrue(IronManUiLayout.wrapLines(name, tw, IronManUiLayout::approxWidth) <= 2, w + " name wraps to two lines at " + tw);
				h.assertTrue(IronManUiLayout.wrapLines(desc, tw, IronManUiLayout::approxWidth) <= 2, w + " description wraps to two lines at " + tw);
			}
		}
		h.assertTrue(IronManUiLayout.approxWidth(lang.get("screen.projecthero.weapon_wheel.space_hint").getAsString()) <= 320 - 12, "hint fits");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void orbitalStrikeLandsTwoSecondsAfterTheMark(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob near = mob(h, p, EntityType.VINDICATOR, 4, 0);
		Mob far = mob(h, p, EntityType.VINDICATOR, 0.5, -3.3); // ~4.8 from the mark: outside the 4-block beam
		Vec3 at = near.position();
		// no open sky over the spot: refused, nothing paid
		h.setBlock(new BlockPos(1, 6, 1), Blocks.STONE);
		Vec3 roofed = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 2, 1)));
		float e0 = IronManEnergy.energy(p, SUIT);
		h.assertFalse(EraTwoMk8Moves.orbitalStrikeAt(p, MK8, roofed), "refused under a roof");
		h.assertTrue(near(IronManEnergy.energy(p, SUIT), e0) && TonyStark.abilityReady(p, SUIT, EraTwoMk8Moves.W_ORBITAL), "nothing spent");
		EraTwoMk8Moves.skyOverrideForTests(true); // the test structure's ceiling: force the open sky for the mark
		h.assertTrue(EraTwoMk8Moves.orbitalStrikeAt(p, MK8, at), "marked");
		EraTwoMk8Moves.skyOverrideForTests(null);
		h.runAfterDelay(EraTwoMk8Moves.ORBITAL_DELAY_TICKS - 8, () -> {
			h.assertTrue(taken(near) == 0f && EraTwoMk8Moves.strikesPending(p) == 1, "nothing yet, still counting down");
		});
		h.runAfterDelay(EraTwoMk8Moves.ORBITAL_DELAY_TICKS + 4, () -> {
			h.assertTrue(near(taken(near), EraTwoMk8Moves.ORBITAL_DAMAGE), "the sky beam: 40 (" + taken(near) + ")");
			h.assertTrue(taken(far) == 0f, "outside 4 blocks: untouched");
			h.assertTrue(EraTwoMk8Moves.strikesPending(p) == 0, "done");
			leave(h, p);
			near.discard();
			far.discard();
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void particleCannonChargesThenPiercesTheLine(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob a = mob(h, p, EntityType.VINDICATOR, 3, 0);
		Mob b = mob(h, p, EntityType.VINDICATOR, 5.5, 0);
		p.lookAt(EntityAnchorArgument.Anchor.EYES, a.position().add(0, 1.0, 0));
		EraTwoMk8Moves.selectWeapon(p, EraTwoMk8Moves.W_CANNON);
		// let go early: nothing fires, nothing spent
		float e0 = IronManEnergy.energy(p, SUIT);
		EraTwoMk8Moves.weaponKeyForTests(p, true);
		EraTwoMk8Moves.weaponKeyForTests(p, false);
		h.assertTrue(!EraTwoMk8Moves.cannonCharging(p) && TonyStark.abilityReady(p, SUIT, EraTwoMk8Moves.W_CANNON)
				&& near(IronManEnergy.energy(p, SUIT), e0), "an early release cancels for free");
		EraTwoMk8Moves.weaponKeyForTests(p, true);
		h.runAfterDelay(EraTwoMk8Moves.CANNON_CHARGE_TICKS - 6, () -> h.assertTrue(taken(a) == 0f && EraTwoMk8Moves.cannonCharging(p), "still charging"));
		h.runAfterDelay(EraTwoMk8Moves.CANNON_CHARGE_TICKS + 4, () -> {
			h.assertTrue(near(taken(a), 35f) && near(taken(b), 35f), "35 to both in the line: " + taken(a) + " / " + taken(b));
			h.assertFalse(TonyStark.abilityReady(p, SUIT, EraTwoMk8Moves.W_CANNON), "its cooldown runs");
			leave(h, p);
			a.discard();
			b.discard();
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void coolantSlowsThenFreezes(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob v = mob(h, p, EntityType.VINDICATOR, 3, 0);
		p.lookAt(EntityAnchorArgument.Anchor.EYES, v.position().add(0, 1.0, 0));
		EraTwoMk8Moves.selectWeapon(p, EraTwoMk8Moves.W_COOLANT);
		EraTwoMk8Moves.coolantForTests(p, 12);
		h.assertTrue(v.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && !EraTwoMk8Moves.frozen(v), "slowed, not frozen yet");
		h.assertTrue(near(taken(v), 4f), "2 every 0.5 s: " + taken(v));
		EraTwoMk8Moves.coolantForTests(p, EraTwoMk8Moves.COOLANT_FREEZE_AFTER_TICKS + 2);
		h.assertTrue(EraTwoMk8Moves.frozen(v), "frozen solid after 2 s of spray");
		leave(h, p);
		v.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void magMinesGoOffTwoSecondsAfterSticking(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob v = mob(h, p, EntityType.VINDICATOR, 4, 0);
		EraTwoMk8Moves.placeMineForTests(p, v.position().add(0, 1.0, 0));
		h.runAfterDelay(EraTwoMk8Moves.MINE_FUSE_TICKS - 10, () -> h.assertTrue(taken(v) == 0f, "the fuse is still running"));
		h.runAfterDelay(EraTwoMk8Moves.MINE_FUSE_TICKS + 4, () -> {
			h.assertTrue(near(taken(v), EraTwoMk8Moves.MINE_DAMAGE), "14 when it goes off: " + taken(v));
			h.assertTrue(taken(v) > 0f && p.getHealth() == p.getMaxHealth(), "never the owner");
			leave(h, p);
			v.discard();
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void satelliteDroneShootsWhatYouAttack(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob v = mob(h, p, EntityType.VINDICATOR, 4, 0);
		EraTwoMk8Moves.selectWeapon(p, EraTwoMk8Moves.W_DRONE);
		EraTwoMk8Moves.weaponKeyForTests(p, true);
		h.assertTrue(EraTwoMk8Moves.droneUp(p, h.getLevel().getGameTime()), "the drone is up for 15 s");
		EraTwoMk8Moves.droneShotForTests(p);
		h.assertTrue(taken(v) == 0f, "nothing attacked yet: it holds fire");
		p.setLastHurtMob(v);
		EraTwoMk8Moves.droneShotForTests(p);
		h.assertTrue(near(taken(v), EraTwoMk8Moves.DRONE_DAMAGE), "a 4-damage bolt at what you hit: " + taken(v));
		leave(h, p);
		v.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void flaresPullHomingShotsOffYou(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob shooter = mob(h, p, EntityType.PILLAGER, 6, 0);
		IronManMissileEntity m = new IronManMissileEntity(h.getLevel(), shooter, new Vec3(-1, 0, 0)).withDamage(10f, 0f).withTarget(p);
		m.setPos(p.getX() + 5, p.getY() + 1.2, p.getZ());
		h.getLevel().addFreshEntity(m);
		h.assertTrue(EraTwoMk8Moves.homing(m), "a homing missile counts");
		EraTwoMk8Moves.selectWeapon(p, EraTwoMk8Moves.W_FLARES);
		EraTwoMk8Moves.weaponKeyForTests(p, true);
		h.assertTrue(EraTwoMk8Moves.flaresOut(p) == EraTwoMk8Moves.FLARE_COUNT, "four flares");
		for (int i = 0; i < 30 && !m.isRemoved(); i++) {
			EraTwoMk8Moves.tickWorldForTests(h.getLevel().getServer(), 1);
			EraTwoMk8Moves.pullForTests(p);
		}
		h.assertTrue(m.isRemoved(), "the missile chased a flare and blew up on it");
		h.assertTrue(p.getHealth() == p.getMaxHealth(), "you were never hit");
		h.assertTrue(shooter.hasEffect(MobEffects.BLINDNESS), "mobs within 8 blinded");
		leave(h, p);
		shooter.discard();
		h.succeed();
	}

	// ------------------------------------------------------------------ the Supernova

	@GameTest(template = EMPTY_STRUCTURE)
	public void supernovaChargesThenBlasts(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob v = mob(h, p, EntityType.VINDICATOR, 6, 0);
		Mob out = mob(h, p, EntityType.VINDICATOR, 5, -3.5); // ~6 away, off to the side: inside 12 as well
		float e0 = IronManEnergy.energy(p, SUIT);
		// let go before 1.5 s: it fizzles -- free, no cooldown
		EraTwoMk8Moves.supernovaForTests(p, 10);
		h.assertTrue(taken(v) == 0f && TonyStark.abilityReady(p, SUIT, EraTwoMk8Moves.SUPERNOVA_ID) && near(IronManEnergy.energy(p, SUIT), e0),
				"an early release fizzles for free");
		cool(p);
		full(p);
		e0 = IronManEnergy.energy(p, SUIT);
		EraTwoMk8Moves.sunOverrideForTests(false);
		EraTwoMk8Moves.supernovaForTests(p, EraTwoMk8Moves.SUPERNOVA_CHARGE_TICKS);
		EraTwoMk8Moves.sunOverrideForTests(null);
		h.assertTrue(near(taken(v), 50f) && near(taken(out), 50f), "50 within 12: " + taken(v) + " / " + taken(out));
		h.assertTrue(near(IronManEnergy.energy(p, SUIT), e0 - EraTwoMk8Moves.SUPERNOVA_ENERGY), "paid 60");
		h.assertTrue(TonyStark.abilityCooldownRemaining(p, SUIT, EraTwoMk8Moves.SUPERNOVA_ID) > 89 * 20, "90 s cooldown");
		// in sunlight: x1.5
		cool(p);
		full(p);
		float before = taken(v);
		EraTwoMk8Moves.sunOverrideForTests(true);
		EraTwoMk8Moves.supernovaForTests(p, EraTwoMk8Moves.SUPERNOVA_CHARGE_TICKS + 5);
		EraTwoMk8Moves.sunOverrideForTests(null);
		h.assertTrue(near(taken(v) - before, 75f), "75 in sunlight: " + (taken(v) - before));
		leave(h, p);
		v.discard();
		out.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void supernovaChargeHoversAndSyncs(GameTestHelper h) {
		ServerPlayer p = tony(h);
		p.setDeltaMovement(0.5, -0.4, 0.2);
		IronManComicRouter.trigger(p, MK8, IronManComicKit.SLOT_Z, false); // (no press behind it: ignored)
		p.setShiftKeyDown(true);
		IronManComicRouter.trigger(p, MK8, IronManComicKit.SLOT_Z, true);
		p.setShiftKeyDown(false);
		h.assertTrue(EraTwoMk8Moves.novaCharging(p), "Shift+Z starts the charge");
		h.assertTrue(EraTwoMk8Moves.novaSynced(TonyStark.state(p)) > 0L, "synced (the gold glow on every client)");
		EraTwoMk8Moves.tickForTests(p);
		h.assertTrue(p.getDeltaMovement().lengthSqr() < 1.0e-6, "hovering in place");
		IronManComicRouter.trigger(p, MK8, IronManComicKit.SLOT_Z, false);
		h.assertFalse(EraTwoMk8Moves.novaCharging(p), "an instant release fizzles");
		h.assertTrue(EraTwoMk8Moves.novaSynced(TonyStark.state(p)) == 0L, "the glow is gone");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ the other moves

	@GameTest(template = EMPTY_STRUCTURE)
	public void solarFlareMeteorDiveZeroGAndTheTether(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob v = mob(h, p, EntityType.VINDICATOR, 4, 0);
		// Solar Flare: 15 + blindness within 8
		h.assertTrue(IronManComicRouter.fireForTests(p, MK8, G, true), "Shift+G");
		h.assertTrue(near(taken(v), 15f) && v.hasEffect(MobEffects.BLINDNESS), "15 and blinded: " + taken(v));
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
		// Gravity Tether: the shared tractor beam under the Mk VIII's id
		v.removeEffect(MobEffects.LEVITATION);
		p.lookAt(EntityAnchorArgument.Anchor.EYES, v.position().add(0, 1.0, 0));
		h.assertTrue(IronManComicRouter.fireForTests(p, MK8, V, false), "V latches the tether");
		h.assertTrue(EraOneMk4Moves.tractorHeld(p) == v, "holding the vindicator");
		EraTwoMk8Moves.tickForTests(p);
		h.assertTrue(v.hasEffect(MobEffects.SLOW_FALLING), "the zero-g look (drifting, no fall)");
		IronManComicRouter.fireForTests(p, MK8, V, false);
		h.assertTrue(EraOneMk4Moves.tractorHeld(p) == null, "V again lets go");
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
