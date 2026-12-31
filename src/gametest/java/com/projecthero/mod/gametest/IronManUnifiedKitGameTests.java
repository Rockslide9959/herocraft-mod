package com.projecthero.mod.gametest;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.IronManComicRouter;
import com.projecthero.mod.ironman.ability.era1.ArmouryMelee;
import com.projecthero.mod.ironman.ability.era1.ArmourySpec;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;
import com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/**
 * v0.17.7 (user) the unified Iron Man kit ({@code IronManArmoury} / {@code ArmourySpec}) on the Mk 2, 3, 6, 7, 8 and 9: the user's numbers
 * exactly, the tiers for the Mk 8 / Mk 9, tap vs hold R (both palms at once), the auto barrage, the Arm Rocket breaking blocks only with
 * mobGriefing, the three Unibeams, the heat vent (fill / vent step sizes, lockout at 100, cooldown on release), the shield's durability,
 * the wheel binding and Shift tap vs hold, the Mk 2 clones, the new close-combat moves, text and state reset. Time-based checks assert
 * on step sizes, not totals.
 */
public class IronManUnifiedKitGameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final float HP = 600f;
	private static JsonObject lang;

	// ------------------------------------------------------------------ helpers

	private static ServerPlayer tony(GameTestHelper h, String suitId) {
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
		p.setYRot(0f);
		p.setXRot(0f);
		p.setYHeadRot(0f);
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(suitId, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, suitId);
		IronManEnergy.setIntegrity(p, suitId, IronManEnergy.maxIntegrity(suitId));
		IronManEnergy.setEnergy(p, suitId, suit(suitId).energyCapacity());
		IronManArmoury.resetForTests(p);
		if (EraTwoMk9Moves.SUIT.equals(suitId)) {
			EraTwoMk9Moves.resetForTests(p);
		}
		return p;
	}

	private static IronManSuit suit(String id) {
		return IronManSuits.byId(id);
	}

	private static LivingEntity husk(GameTestHelper h, ServerPlayer p, double dz) {
		Mob m = EntityType.HUSK.create(h.getLevel());
		m.moveTo(p.getX(), p.getY(), p.getZ() + dz, 180f, 0f);
		m.setNoAi(true);
		m.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
		m.setHealth(HP);
		h.getLevel().addFreshEntity(m);
		return m;
	}

	private static float lost(LivingEntity e) {
		return e.getMaxHealth() - e.getHealth();
	}

	private static boolean near(float a, float b) {
		return Math.abs(a - b) < 0.05f;
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		IronManArmoury.resetForTests(p);
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	private static void tick(ServerPlayer p, int n) {
		// game time stands still inside a test body: age the timers one tick, then run the tick
		for (int i = 0; i < n; i++) {
			IronManArmoury.ageForTests(p, 1);
			IronManArmoury.tickForTests(p);
		}
	}

	private static void key(ServerPlayer p, String suitId, String slot, boolean shift, boolean pressed) {
		p.setShiftKeyDown(shift);
		IronManComicRouter.trigger(p, suit(suitId), slot, pressed);
		p.setShiftKeyDown(false);
	}

	private static void dirtWall(GameTestHelper h) {
		for (int x = 1; x <= 6; x++) {
			for (int y = 2; y <= 5; y++) {
				h.setBlock(new BlockPos(x, y, 6), Blocks.DIRT);
			}
		}
	}

	private static int wallGone(GameTestHelper h) {
		int gone = 0;
		for (int x = 1; x <= 6; x++) {
			for (int y = 2; y <= 5; y++) {
				if (h.getBlockState(new BlockPos(x, y, 6)).isAir()) {
					gone++;
				}
			}
		}
		return gone;
	}

	private static String t(String k) {
		if (lang == null) {
			try (InputStream in = IronManUnifiedKitGameTests.class.getResourceAsStream("/assets/projecthero/lang/en_us.json")) {
				lang = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		}
		return lang.has(k) ? lang.get(k).getAsString() : null;
	}

	// ------------------------------------------------------------------ the tables

	@GameTest(template = EMPTY_STRUCTURE)
	public void userNumbersAreExact(GameTestHelper h) {
		ArmourySpec.Spec mk2 = ArmourySpec.of("mark_1_v2"), mk3 = ArmourySpec.of("mark_iii"), mk6 = ArmourySpec.of("mark_2"),
				mk7 = ArmourySpec.of("mark_6");
		h.assertTrue(mk2.chargedPerArm() == 14f && mk2.rocket() == 16f && mk2.unibeamDamage() == 50f && mk2.unibeamCooldown() == 320
				&& mk2.unibeam() == ArmourySpec.UnibeamKind.CONE && !mk2.hasBarrage(), "Mk 2 numbers");
		h.assertTrue(mk3.barrageShot() == 7f && mk3.chargedPerArm() == 14f && mk3.rocket() == 16f && mk3.unibeamTicks() == 160
				&& near(mk3.unibeamDamage() * 20f / ArmourySpec.UNIBEAM_DAMAGE_EVERY_TICKS, 12f), "Mk 3 numbers (12 a second for 8 s)");
		h.assertTrue(mk6.barrageShot() == 9f && mk6.chargedPerArm() == 16f && mk6.rocket() == 18f && mk6.unibeamDamage() == 14f,
				"Mk 6 numbers");
		h.assertTrue(mk7.barrageShot() == 12f && mk7.chargedPerArm() == 19f && mk7.rocket() == 20f && mk7.unibeamDamage() == 17f,
				"Mk 7 numbers");
		for (ArmourySpec.Spec s : ArmourySpec.all()) {
			h.assertTrue(s.rocketCooldown() == 120, s.suit() + " Arm Rocket 6 s");
			h.assertTrue(s.unibeam() == ArmourySpec.UnibeamKind.CONE || ArmourySpec.UNIBEAM_CHARGE_TICKS == 20, "1 s Unibeam charge");
		}
		h.assertTrue(ArmourySpec.BARRAGE_SHOTS == 10, "10 shots");
		h.assertTrue(ArmourySpec.FLASH_DAMAGE == 12f && com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves.UPPERCUT_DAMAGE == 15f,
				"Mk 2 Repulsor Flash 12, Golden Uppercut 15 (user)");
		h.assertTrue(near(ArmourySpec.VENT_MAX, 100f) && near(ArmourySpec.VENT_MAX / ArmourySpec.VENT_FILL_PER_SECOND, 10f)
				&& near(ArmourySpec.VENT_COOL_PER_SECOND, 4f), "vent 100, 10 s to fill, 4 a second");
		for (ArmourySpec.Spec s : List.of(mk6, mk7, ArmourySpec.of("mark_vii"), ArmourySpec.of("mark_9"))) {
			h.assertTrue(s.repulsorCooldown() == 10, s.suit() + " repulsor 0.5 s");
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void mk8AndMk9SitOnTheTiers(GameTestHelper h) {
		ArmourySpec.Spec mk3 = ArmourySpec.of("mark_iii"), mk8 = ArmourySpec.of("mark_vii"), mk6 = ArmourySpec.of("mark_2"),
				mk9 = ArmourySpec.of("mark_9"), mk7 = ArmourySpec.of("mark_6");
		h.assertTrue(mk3.barrageShot() < mk8.barrageShot() && mk8.barrageShot() < mk6.barrageShot(), "Mk 8 barrage between Mk 3 and Mk 6");
		h.assertTrue(mk3.chargedPerArm() < mk8.chargedPerArm() && mk8.chargedPerArm() < mk6.chargedPerArm(), "Mk 8 charged");
		h.assertTrue(mk3.rocket() < mk8.rocket() && mk8.rocket() < mk6.rocket(), "Mk 8 rocket");
		h.assertTrue(mk6.barrageShot() < mk9.barrageShot() && mk9.barrageShot() < mk7.barrageShot(), "Mk 9 barrage between Mk 6 and Mk 7");
		h.assertTrue(mk6.chargedPerArm() < mk9.chargedPerArm() && mk9.chargedPerArm() < mk7.chargedPerArm(), "Mk 9 charged");
		h.assertTrue(mk6.rocket() < mk9.rocket() && mk9.rocket() < mk7.rocket(), "Mk 9 rocket");
		h.assertTrue(mk6.unibeamDamage() < mk9.unibeamDamage() && mk9.unibeamDamage() < mk7.unibeamDamage()
				&& mk8.unibeamDamage() < mk6.unibeamDamage(), "unibeam tiers");
		h.assertTrue(mk8.weapons().equals(mk6.weapons()), "Mk 8 = Mk 6 weapons");
		List<String> mk7NoBlades = new java.util.ArrayList<>(mk7.weapons());
		mk7NoBlades.remove(ArmourySpec.W_BLADES); mk7NoBlades.remove(ArmourySpec.W_MINIGUNS); // the miniguns came later, for the Mk 7 only
		h.assertTrue(mk9.weapons().equals(mk7NoBlades), "Mk 9 = Mk 7 weapons minus the blades (and the Mk 7-only miniguns)");
		h.assertTrue(ArmouryMelee.HAYMAKER_DAMAGE < EraTwoMk9Moves.FIST_DAMAGE && EraTwoMk9Moves.FIST_DAMAGE < ArmouryMelee.PULSE_FIST_DAMAGE
				&& ArmouryMelee.GRAVITON_DAMAGE < ArmouryMelee.HAYMAKER_DAMAGE, "G tiers");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyKitUsesTheSharedKeysAndHasText(GameTestHelper h) {
		for (ArmourySpec.Spec s : ArmourySpec.all()) {
			IronManComicKit.Kit kit = IronManComicKit.kit(s.suit());
			h.assertTrue(kit.key(1).tap().id().equals(s.repulsorId()) && kit.key(1).tap().input() == IronManComicKit.Input.HOLD, s.suit() + " R");
			boolean living = s.suit().equals("mark_18"); // (the Endo-Sym has its own Shift+R and Z)
			h.assertTrue(living || kit.key(1).shift().id().equals(s.hasBarrage() ? s.barrageId() : s.flashId()), s.suit() + " Shift+R");
			h.assertTrue((living || kit.key(4).tap().id().equals(s.rocketId())) && kit.key(4).shift().id().equals(s.unibeamId()), s.suit() + " Z");
			h.assertTrue(kit.key(5).tap().id().equals(s.weaponId()) && kit.key(5).shift().id().equals(s.wheelId()), s.suit() + " V");
			for (IronManComicKit.Key k : kit.keys()) {
				for (IronManComicKit.Move m : new IronManComicKit.Move[] { k.tap(), k.shift() }) {
					if (m != null) {
						h.assertTrue(t(m.nameKey()) != null && t(m.descKey()) != null, "text for " + m.id());
						h.assertTrue(!m.id().startsWith("im") || t(m.nameKey()).length() <= 28, "short name " + m.id());
					}
				}
			}
			for (String w : s.weapons()) {
				h.assertTrue(t("hud.projecthero.ironman.comic." + w) != null && t("screen.projecthero.weapon_wheel.desc.armoury." + w) != null
						&& t("screen.projecthero.weapon_wheel.desc.armoury." + w).length() <= 40, "wheel text " + w);
			}
		}
		h.assertTrue(IronManComicKit.byId("e2mk6_unibeam") == null && IronManComicKit.byId("e2mk8_w_missiles") == null
				&& IronManComicKit.byId("e2mk9_inferno_stream") == null && IronManComicKit.byId("e2mk7_tri_beam") == null
				&& IronManComicKit.byId("e1mk2_searchlight") == null && IronManComicKit.byId("e1mk3_unibeam") == null, "old moves gone");
		h.succeed();
	}

	// ------------------------------------------------------------------ R

	@GameTest(template = EMPTY_STRUCTURE)
	public void tapRFiresOneRepulsorWithItsCooldown(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_2");
		ArmourySpec.Spec s = ArmourySpec.of("mark_2");
		LivingEntity e = husk(h, p, 5);
		key(p, "mark_2", IronManComicKit.SLOT_R, false, true);
		tick(p, 2);
		key(p, "mark_2", IronManComicKit.SLOT_R, false, false);
		h.assertTrue(near(lost(e), s.repulsor()), "one repulsor: " + lost(e));
		h.assertTrue(TonyStark.abilityCooldownRemaining(p, "mark_2", s.repulsorId()) == 10, "0.5 s cooldown");
		h.assertFalse(IronManArmoury.charging(p), "a tap never charges");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void holdRFiresBothPalmsAtOnce(GameTestHelper h) {
		for (String id : new String[] { "mark_1_v2", "mark_iii", "mark_2", "mark_6" }) {
			ServerPlayer p = tony(h, id);
			ArmourySpec.Spec s = ArmourySpec.of(id);
			LivingEntity e = husk(h, p, 4);
			key(p, id, IronManComicKit.SLOT_R, false, true);
			tick(p, ArmourySpec.CHARGE_THRESHOLD_TICKS);
			h.assertTrue(IronManArmoury.charging(p), id + " charging after the threshold");
			tick(p, ArmourySpec.CHARGE_FULL_TICKS);
			key(p, id, IronManComicKit.SLOT_R, false, false);
			h.assertTrue(near(lost(e), s.chargedPerArm() * 2f), id + " both palms: " + lost(e) + " want " + s.chargedPerArm() * 2f);
			h.assertTrue(TonyStark.abilityCooldownRemaining(p, id, s.chargedId()) == s.chargedCooldown(), id + " charged cooldown");
			h.assertTrue(e.getDeltaMovement().horizontalDistance() > 1.0, id + " great knockback");
			e.discard();
			leave(h, p);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shiftRBarrageFiresTenOnItsOwn(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_iii");
		ArmourySpec.Spec s = ArmourySpec.of("mark_iii");
		LivingEntity e = husk(h, p, 4);
		key(p, "mark_iii", IronManComicKit.SLOT_R, true, true);
		key(p, "mark_iii", IronManComicKit.SLOT_R, true, false); // let go at once: it keeps firing
		tick(p, ArmourySpec.BARRAGE_SHOTS * ArmourySpec.BARRAGE_EVERY_TICKS + 2);
		h.assertTrue(IronManArmoury.barrageLeft(p) == 0, "all ten fired");
		h.assertTrue(lost(e) >= s.barrageShot() * 8 - 0.1f && lost(e) <= s.barrageShot() * 10 + 0.1f, "~10 x 7 (spread may miss a couple): " + lost(e));
		h.assertTrue(TonyStark.abilityCooldownRemaining(p, "mark_iii", s.barrageId()) > 0, "barrage cooldown");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ Z

	@GameTest(template = EMPTY_STRUCTURE, batch = "imunified_rocket_grief", timeoutTicks = 100)
	public void armRocketBreaksBlocksWithMobGriefing(GameTestHelper h) {
		h.getLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true, h.getLevel().getServer());
		ServerPlayer p = tony(h, "mark_2");
		dirtWall(h);
		IronManArmoury.armRocket(p, ArmourySpec.of("mark_2"));
		h.succeedWhen(() -> {
			h.assertTrue(wallGone(h) >= 1, "the blast broke the wall");
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "imunified_rocket_nogrief", timeoutTicks = 100)
	public void armRocketKeepsBlocksWithoutMobGriefing(GameTestHelper h) {
		h.getLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false, h.getLevel().getServer());
		ServerPlayer p = tony(h, "mark_2");
		dirtWall(h);
		IronManArmoury.armRocket(p, ArmourySpec.of("mark_2"));
		h.runAfterDelay(40, () -> {
			h.assertTrue(wallGone(h) == 0, "mobGriefing off: nothing broken, broke " + wallGone(h));
			h.getLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true, h.getLevel().getServer());
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void mk2UnibeamIsAConeAfterOneSecond(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		ArmourySpec.Spec s = ArmourySpec.of("mark_1_v2");
		LivingEntity e = husk(h, p, 4);
		key(p, "mark_1_v2", IronManComicKit.SLOT_Z, true, true);
		tick(p, ArmourySpec.UNIBEAM_CHARGE_TICKS - 1);
		h.assertTrue(lost(e) == 0f && IronManArmoury.unibeamPhase(p) == 1, "still charging at 0.95 s");
		tick(p, 1);
		h.assertTrue(near(lost(e), 50f), "50 in the cone: " + lost(e));
		h.assertTrue(TonyStark.abilityCooldownRemaining(p, "mark_1_v2", s.unibeamId()) == 320, "16 s cooldown");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void mk3UnibeamFiresEightSeconds(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_iii");
		ArmourySpec.Spec s = ArmourySpec.of("mark_iii");
		LivingEntity e = husk(h, p, 5);
		key(p, "mark_iii", IronManComicKit.SLOT_Z, true, true);
		tick(p, ArmourySpec.UNIBEAM_CHARGE_TICKS);
		h.assertTrue(IronManArmoury.unibeamPhase(p) == 2, "firing after 1 s");
		float before = lost(e);
		tick(p, 20);
		h.assertTrue(near(lost(e) - before, 12f), "12 a second: " + (lost(e) - before));
		tick(p, 160 - 21);
		h.assertTrue(IronManArmoury.unibeamPhase(p) == 2, "still firing just before 8 s");
		tick(p, 2);
		h.assertTrue(IronManArmoury.unibeamPhase(p) == 0, "stops at 8 s");
		h.assertTrue(TonyStark.abilityCooldownRemaining(p, "mark_iii", s.unibeamId()) > 0, "cooldown after");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ the heat vent

	@GameTest(template = EMPTY_STRUCTURE)
	public void ventFillsVentsLocksAndCoolsDown(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_2");
		ArmourySpec.Spec s = ArmourySpec.of("mark_2");
		key(p, "mark_2", IronManComicKit.SLOT_Z, true, true);
		tick(p, ArmourySpec.UNIBEAM_CHARGE_TICKS + 1);
		h.assertTrue(IronManArmoury.unibeamPhase(p) == 2, "firing");
		float a = IronManArmoury.vent(p);
		tick(p, 1);
		h.assertTrue(near(IronManArmoury.vent(p) - a, ArmourySpec.VENT_FILL_PER_SECOND / 20f), "fills 0.5 a tick (100 in 10 s)");
		key(p, "mark_2", IronManComicKit.SLOT_Z, true, false);
		h.assertTrue(IronManArmoury.unibeamPhase(p) == 0, "let go stops it");
		h.assertTrue(TonyStark.abilityCooldownRemaining(p, "mark_2", s.unibeamId()) == ArmourySpec.VENT_RELEASE_COOLDOWN_TICKS, "release cooldown");
		float b = IronManArmoury.vent(p);
		tick(p, 1);
		h.assertTrue(near(b - IronManArmoury.vent(p), 0.2f), "vents 4 a second");
		// lockout at 100
		IronManArmoury.resetForTests(p);
		TonyStark.triggerCooldown(p, "mark_2", s.unibeamId(), 0);
		key(p, "mark_2", IronManComicKit.SLOT_Z, true, true);
		tick(p, ArmourySpec.UNIBEAM_CHARGE_TICKS);
		IronManArmoury.setVentForTests(p, 99.9f);
		tick(p, 1);
		h.assertTrue(IronManArmoury.ventLocked(p) && IronManArmoury.unibeamPhase(p) == 0, "full vent locks and stops it");
		key(p, "mark_2", IronManComicKit.SLOT_Z, true, false);
		TonyStark.triggerCooldown(p, "mark_2", s.unibeamId(), 0);
		key(p, "mark_2", IronManComicKit.SLOT_Z, true, true);
		h.assertTrue(IronManArmoury.unibeamPhase(p) == 0, "refused while locked");
		key(p, "mark_2", IronManComicKit.SLOT_Z, true, false);
		IronManArmoury.setVentForTests(p, 0.1f);
		tick(p, 1);
		h.assertFalse(IronManArmoury.ventLocked(p), "unlocked once all vented");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void wristLasersShareTheVent(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_6");
		ArmourySpec.Spec s = ArmourySpec.of("mark_6");
		h.assertTrue(IronManArmoury.selectWeapon(p, ArmourySpec.W_LASERS), "pick lasers");
		IronManArmoury.use(p, s, ArmourySpec.W_LASERS, true);
		tick(p, 1);
		float a = IronManArmoury.vent(p);
		tick(p, 1);
		h.assertTrue(near(IronManArmoury.vent(p) - a, ArmourySpec.VENT_LASER_FILL_PER_SECOND / 20f), "lasers fill the vent");
		IronManArmoury.setVentForTests(p, 99.95f);
		tick(p, 1);
		h.assertTrue(IronManArmoury.ventLocked(p) && !IronManArmoury.lasering(p), "full vent cuts the lasers");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ V / the wheel

	@GameTest(template = EMPTY_STRUCTURE)
	public void wheelBindsOnlyTheSuitsWeapons(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_2");
		h.assertFalse(IronManArmoury.selectWeapon(p, ArmourySpec.W_BLADES), "no blades on the Mk 6");
		h.assertFalse(IronManArmoury.selectWeapon(p, ArmourySpec.W_IMAGE), "no image reproducer on the Mk 6");
		h.assertTrue(IronManArmoury.selectWeapon(p, ArmourySpec.W_ROCKETS), "rockets on the Mk 6");
		h.assertTrue(ArmourySpec.W_ROCKETS.equals(IronManArmoury.selectedWeapon(TonyStark.state(p), "mark_2")), "bound");
		leave(h, p);
		ServerPlayer q = tony(h, "mark_6");
		h.assertTrue(IronManArmoury.selectWeapon(q, ArmourySpec.W_BLADES), "blades on the Mk 7");
		leave(h, q);
		ServerPlayer r = tony(h, "mark_9");
		h.assertFalse(IronManArmoury.selectWeapon(r, ArmourySpec.W_BLADES), "no blades on the Mk 9");
		h.assertTrue(IronManArmoury.selectWeapon(r, ArmourySpec.W_PRESSOR), "pressure burst on the Mk 9");
		leave(h, r);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shiftTapVIsTheAltShiftHoldOpensTheWheel(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		ArmourySpec.Spec s = ArmourySpec.of("mark_1_v2");
		h.assertTrue(ArmourySpec.W_MAGNETISM.equals(IronManArmoury.selectedWeapon(TonyStark.state(p), s.suit())), "Magnetism first");
		key(p, s.suit(), IronManComicKit.SLOT_V, true, true);
		tick(p, ArmourySpec.WHEEL_HOLD_TICKS - 2);
		key(p, s.suit(), IronManComicKit.SLOT_V, true, false);
		h.assertTrue(TonyStark.abilityCooldownRemaining(p, s.suit(), ArmourySpec.W_MAGNETISM + "_pull") > 0, "Shift tap = pull");
		h.assertFalse(IronManArmoury.wheelOpened(p), "no wheel on a tap");
		key(p, s.suit(), IronManComicKit.SLOT_V, true, true);
		tick(p, ArmourySpec.WHEEL_HOLD_TICKS);
		h.assertTrue(IronManArmoury.wheelOpened(p), "Shift hold opens the wheel");
		// V (no Shift) pushes
		key(p, s.suit(), IronManComicKit.SLOT_V, false, true);
		key(p, s.suit(), IronManComicKit.SLOT_V, false, false);
		h.assertTrue(TonyStark.abilityCooldownRemaining(p, s.suit(), ArmourySpec.W_MAGNETISM) == ArmourySpec.MAGNET_PUSH_COOLDOWN_TICKS, "V = push");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void imageReproducerSpawnsMk2Clones(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_1_v2");
		ArmourySpec.Spec s = ArmourySpec.of("mark_1_v2");
		h.assertTrue(IronManArmoury.selectWeapon(p, ArmourySpec.W_IMAGE), "pick");
		IronManArmoury.use(p, s, ArmourySpec.W_IMAGE, true);
		List<IronManHoloDecoyEntity> clones = h.getLevel().getEntitiesOfClass(IronManHoloDecoyEntity.class, p.getBoundingBox().inflate(6.0));
		h.assertTrue(clones.size() == ArmourySpec.IMAGE_COUNT, "3 clones: " + clones.size());
		for (IronManHoloDecoyEntity c : clones) {
			h.assertTrue(c.style() == IronManHoloDecoyEntity.STYLE_MK2 && c.maxLife() == ArmourySpec.IMAGE_TICKS, "Mk 2 armour, 10 s");
			c.discard();
		}
		h.assertTrue(TonyStark.abilityCooldownRemaining(p, s.suit(), ArmourySpec.W_IMAGE) == ArmourySpec.IMAGE_COOLDOWN_TICKS, "cooldown");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void energyShieldHasDurability(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_iii");
		ArmourySpec.Spec s = ArmourySpec.of("mark_iii");
		LivingEntity e = husk(h, p, 2);
		h.assertTrue(IronManArmoury.selectWeapon(p, ArmourySpec.W_SHIELD), "pick");
		IronManArmoury.use(p, s, ArmourySpec.W_SHIELD, true);
		h.assertTrue(IronManArmoury.shieldUp(p) && near(IronManArmoury.shieldHp(p), s.shieldMax()), "up at full");
		h.assertTrue(IronManArmoury.shieldAbsorbs(p, p.damageSources().mobAttack(e), 20f), "blocks a blow");
		h.assertTrue(near(IronManArmoury.shieldHp(p), s.shieldMax() - 20f), "durability down by the hit");
		h.assertFalse(IronManArmoury.shieldAbsorbs(p, p.damageSources().fall(), 5f), "falls pass through");
		h.assertTrue(IronManArmoury.shieldAbsorbs(p, p.damageSources().mobAttack(e), 100f), "the breaking hit is still stopped");
		h.assertTrue(IronManArmoury.shieldBroken(p) && !IronManArmoury.shieldUp(p), "broken and down");
		IronManArmoury.use(p, s, ArmourySpec.W_SHIELD, true);
		h.assertFalse(IronManArmoury.shieldUp(p), "can't raise a broken shield");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ G / Shift+G, reset

	@GameTest(template = EMPTY_STRUCTURE)
	public void closeCombatMovesHit(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_6");
		LivingEntity e = husk(h, p, 3);
		h.assertTrue(ArmouryMelee.pulseFist(p) == e && near(lost(e), ArmouryMelee.PULSE_FIST_DAMAGE), "Pulse Fist 24: " + lost(e));
		float before = lost(e);
		e.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
		h.assertTrue(ArmouryMelee.shockwave(p) >= 1 && near(lost(e) - before, ArmouryMelee.SHOCKWAVE_DAMAGE), "Shockwave 26");
		e.discard();
		leave(h, p);
		ServerPlayer q = tony(h, "mark_2");
		LivingEntity f = husk(h, q, 4);
		h.assertTrue(ArmouryMelee.haymaker(q) == f && near(lost(f), ArmouryMelee.HAYMAKER_DAMAGE), "Haymaker 18");
		leave(h, q);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void serverStateResetClearsTheKit(GameTestHelper h) {
		ServerPlayer p = tony(h, "mark_2");
		key(p, "mark_2", IronManComicKit.SLOT_R, false, true);
		h.assertTrue(IronManArmoury.hasState(p), "state while R is down");
		com.projecthero.mod.diagnostics.ServerStateReset.clearAll();
		h.assertFalse(IronManArmoury.hasState(p), "cleared");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ oil catches from energy shots, the Mk 7 miniguns

	@GameTest(template = EMPTY_STRUCTURE)
	public void repulsorsAndLasersIgniteOil(GameTestHelper h) {
		for (String id : new String[] { "mark_1_v2", "mark_2", "mark_9" }) {
			ServerPlayer p = tony(h, id);
			net.minecraft.world.phys.Vec3 at = p.position().add(0, 0, 3);
			com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.layOilForTests(p, at);
			p.setXRot(28f);
			h.assertFalse(com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.puddleBurning(p, at), id + " unlit to start");
			IronManArmoury.repulsorBlast(p, ArmourySpec.of(id));
			h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.puddleBurning(p, at), id + " a repulsor blast lights the oil");
			com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.clearOilForTests(p);
			leave(h, p);
		}
		// a shot at a mob standing in the oil (level aim, the bolt never dips into the puddle short of it) lights it too
		{
			ServerPlayer q = tony(h, "mark_2");
			net.minecraft.world.phys.Vec3 at2 = q.position().add(0, 0, 4);
			com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.layOilForTests(q, at2);
			LivingEntity e = husk(h, q, 4);
			h.assertTrue(IronManArmoury.repulsorBlast(q, ArmourySpec.of("mark_2")) == e, "the bolt hits the husk");
			h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.puddleBurning(q, at2), "a shot at a mob standing in oil lights it");
			com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.clearOilForTests(q);
			e.discard();
			leave(h, q);
		}
		ServerPlayer p = tony(h, "mark_2");
		net.minecraft.world.phys.Vec3 at = p.position().add(0, 0, 3);
		com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.layOilForTests(p, at);
		p.setXRot(28f);
		h.assertTrue(IronManArmoury.selectWeapon(p, ArmourySpec.W_LASERS), "lasers");
		IronManArmoury.use(p, ArmourySpec.of("mark_2"), ArmourySpec.W_LASERS, true);
		tick(p, ArmourySpec.LASER_PULSE_TICKS);
		h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.puddleBurning(p, at), "the wrist lasers light the oil");
		com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.clearOilForTests(p);
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void mk7ShoulderMinigunsSpinUpFireAndHeatTheVent(GameTestHelper h) {
		h.assertTrue(ArmourySpec.of("mark_6").has(ArmourySpec.W_MINIGUNS) && !ArmourySpec.of("mark_9").has(ArmourySpec.W_MINIGUNS)
				&& !ArmourySpec.of("mark_2").has(ArmourySpec.W_MINIGUNS), "Mk 7 only");
		ServerPlayer p = tony(h, "mark_6");
		ArmourySpec.Spec s = ArmourySpec.of("mark_6");
		LivingEntity e = husk(h, p, 5);
		h.assertTrue(IronManArmoury.selectWeapon(p, ArmourySpec.W_MINIGUNS), "pick the miniguns");
		IronManArmoury.use(p, s, ArmourySpec.W_MINIGUNS, true);
		tick(p, ArmourySpec.MINIGUN_SPINUP_TICKS - 1);
		h.assertTrue(lost(e) == 0f && IronManArmoury.vent(p) == 0f, "spinning up: no rounds, no heat");
		tick(p, 1);
		float v = IronManArmoury.vent(p);
		tick(p, 19);
		h.assertTrue(near(IronManArmoury.vent(p) - v, 19 * ArmourySpec.VENT_MINIGUN_FILL_PER_SECOND / 20f), "vent step: " + (IronManArmoury.vent(p) - v));
		h.assertTrue(lost(e) >= ArmourySpec.MINIGUN_DAMAGE * 8 - 0.1f && lost(e) <= ArmourySpec.MINIGUN_DAMAGE * 10 + 0.1f,
				"~10 rounds of 3 in a second: " + lost(e));
		IronManArmoury.use(p, s, ArmourySpec.W_MINIGUNS, false);
		h.assertFalse(IronManArmoury.minigunning(p), "let go stops them");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void mk9EnergyIsItsRepulsorPinkRed(GameTestHelper h) {
		h.assertTrue(IronManArmoury.pink("mark_9") && !IronManArmoury.pink("mark_2") && !IronManArmoury.pink("mark_6"), "only the Mk IX");
		h.assertTrue(IronManArmoury.shieldStyle("mark_9").rgb() == IronManArmoury.MK9_PINK && IronManArmoury.shieldStyle("mark_2") == IronManArmoury.SHIELD_STYLE,
				"pink-red shield on the Mk IX, cyan elsewhere");
		h.assertTrue(IronManArmoury.BEAM_MK9_CHARGED != com.projecthero.mod.ironman.ability.EraOneMk34Access.BEAM_CHARGED
				&& IronManArmoury.BEAM_MK9_UNIBEAM != com.projecthero.mod.ironman.ability.EraOneMk34Access.BEAM_MK3_UNIBEAM, "its own beam kinds");
		h.succeed();
	}

	// ------------------------------------------------------------------ carried suits: quick C, middle-click fold

	/** A fresh Tony with no suit worn and the four pieces of {@code suitId} in the main inventory (slots 0..3). */
	private static ServerPlayer carrying(GameTestHelper h, String suitId) {
		ServerPlayer p = tony(h, suitId);
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], ItemStack.EMPTY);
			p.getInventory().setItem(i, new ItemStack(IronManItems.armor(suitId, TYPES[i])));
		}
		return p;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void cWithACarriedSuitPutsItOnAtOnce(GameTestHelper h) {
		ServerPlayer p = carrying(h, "mark_2");
		h.assertTrue(com.projecthero.mod.ironman.suit.IronManSuitCall.autoEquipInventorySuit(p), "C equips");
		h.assertTrue(com.projecthero.mod.ironman.IronManArmor.wearingFullSuit(p, "mark_2"), "all four pieces on straight away");
		h.assertFalse(com.projecthero.mod.ironman.suit.IronManSuitUpManager.inTransition(p), "no suit-up sequence running");
		for (int i = 0; i < 4; i++) {
			h.assertTrue(p.getInventory().getItem(i).isEmpty(), "pieces left the pack");
		}
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void middleClickFoldsACarriedAttacheSuit(GameTestHelper h) {
		ServerPlayer p = carrying(h, "mark_iii");
		ItemStack chest = p.getInventory().getItem(1);
		com.projecthero.mod.ironman.IronManEnergy.stampStack(chest, 300f, 450f);
		h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraOneAttache.canFoldFromInventory(p, 2), "all four carried");
		ItemStack c = com.projecthero.mod.ironman.ability.era1.EraOneAttache.foldFromInventory(p, 2);
		h.assertTrue(!c.isEmpty() && p.getInventory().getItem(2) == c, "the case takes the clicked slot");
		h.assertTrue(p.getInventory().getItem(0).isEmpty() && p.getInventory().getItem(1).isEmpty() && p.getInventory().getItem(3).isEmpty(),
				"the other pieces are used up");
		h.assertTrue("mark_iii".equals(com.projecthero.mod.ironman.ability.era1.EraOneAttache.suitId(c)), "a Mk III case");
		ItemStack ref = com.projecthero.mod.ironman.ability.era1.EraOneAttache.reference(c);
		h.assertTrue(near(com.projecthero.mod.ironman.IronManEnergy.stackIntegrity(ref, "mark_iii"), 450f), "the stamps travel with it");
		leave(h, p);
		ServerPlayer q = carrying(h, "mark_iii");
		q.getInventory().setItem(3, ItemStack.EMPTY);
		h.assertFalse(com.projecthero.mod.ironman.ability.era1.EraOneAttache.canFoldFromInventory(q, 1), "a piece missing: no fold");
		h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraOneAttache.foldFromInventory(q, 1).isEmpty(), "refused");
		leave(h, q);
		ServerPlayer r = carrying(h, "mark_1_v2");
		h.assertFalse(com.projecthero.mod.ironman.ability.era1.EraOneAttache.canFoldFromInventory(r, 0), "the Mk II has no case");
		leave(h, r);
		h.succeed();
	}
}
