package com.projecthero.mod.gametest;

import java.util.function.Consumer;

import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.era1.ArmourySpec;
import com.projecthero.mod.ironman.ability.era1.BleedingEdgeArsenal;
import com.projecthero.mod.ironman.ability.era1.EraFourHold;
import com.projecthero.mod.ironman.ability.era1.ExtremisPlateArsenal;
import com.projecthero.mod.ironman.ability.era1.GodkillerArsenal;
import com.projecthero.mod.ironman.ability.era1.ModelPrimeArsenal;
import com.projecthero.mod.ironman.ability.era1.EndoSymArsenal;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.nanite.Nanites;
import com.projecthero.mod.ironman.suit.EraFour;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** v0.18.11: the held G and Z and the new wheel weapons of the last five suits: what each does, costs and leaves standing. */
public class IronManLastFiveGameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
	private static final String EDGE = EraFour.BLEEDING_EDGE;
	private static final String ENDO = EraFour.ENDO_SYM;
	private static final String PRIME = EraFour.MODEL_PRIME;
	private static final String GOD = EraFour.GODKILLER;
	private static final String EXTREMIS = EraFour.EXTREMIS;
	private static final int G = 2, Z = 4, V = 5;
	private static final float HP = 400f;

	private static ServerPlayer suited(GameTestHelper h, String suit) {
		h.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.GLASS); // (the softest floor there is: whatever breaks blocks would show)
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
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(suit, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, suit);
		IronManEnergy.setIntegrity(p, suit, IronManEnergy.maxIntegrity(suit));
		IronManEnergy.setEnergy(p, suit, IronManEnergy.capacity(suit));
		return p;
	}

	private static Mob mob(GameTestHelper h, ServerPlayer p, double x, double z) {
		Mob m = EntityType.HUSK.create(h.getLevel());
		m.moveTo(p.getX() + x, p.getY(), p.getZ() + z, 180f, 0f);
		m.setNoAi(true);
		m.setBaby(false);
		m.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
		m.setHealth(HP);
		h.getLevel().addFreshEntity(m);
		return m;
	}

	private static float lost(Mob m) {
		return HP - m.getHealth();
	}

	private static void v(GameTestHelper h, ServerPlayer p, String weapon) {
		h.assertTrue(IronManArmoury.selectWeapon(p, weapon), "on the wheel: " + weapon);
		AbilityRouter.handleInput(p, V, true);
		AbilityRouter.handleInput(p, V, false);
	}

	/** Does it, waits, and looks: damage between the two numbers, energy and cooldown paid, nanites back, no block gone. */
	private static void check(GameTestHelper h, String suit, String move, double z, Consumer<ServerPlayer> fire, int wait, double least, double most) {
		ServerPlayer p = suited(h, suit);
		Mob m = mob(h, p, 0, z);
		float cost = IronManComicKit.energyCost(move), refill = IronManEnergy.wornEnergyPerSecond(p, suit);
		IronManEnergy.setEnergy(p, suit, IronManEnergy.capacity(suit) / 2f); // (half: what the reactor gives back never meets the top)
		float[] energy = { IronManEnergy.energy(p, suit), 0f };
		Runnable count = () -> { // the reactor's refill comes once a second, sometimes in the very tick that pays: then one refill is missing below
			float now = IronManEnergy.energy(p, suit), change = now - energy[0];
			energy[1] += change > 0f ? Math.max(0f, refill - change) : -change;
			energy[0] = now;
		};
		fire.accept(p);
		count.run();
		h.onEachTick(count);
		h.runAfterDelay(wait, () -> {
			h.assertTrue(lost(m) >= least - 0.6 && lost(m) <= most + 0.6, move + " did " + lost(m) + ", not " + least + " to " + most);
			h.assertTrue(cost == 0f || energy[1] >= Math.max(0.1f, cost * 0.9f - refill), move + " cost " + energy[1] + " energy, not " + cost);
			h.assertFalse(TonyStark.abilityReady(p, suit, move), move + " has no cooldown");
			h.assertTrue(Nanites.borrowed(p) == 0f, move + " keeps nanites: " + Nanites.borrowed(p));
			for (int x = 0; x < 8; x++) {
				for (int k = 0; k < 8; k++) {
					h.assertBlockPresent(Blocks.GLASS, new BlockPos(x, 1, k));
				}
			}
			h.getLevel().getServer().getPlayerList().remove(p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyNewWeaponHasItsWords(GameTestHelper h) {
		Language lang = Language.getInstance();
		for (String suit : EraFour.SUITS) {
			for (String w : ArmourySpec.of(suit).weapons()) {
				for (String key : new String[] { "hud.projecthero.ironman.comic.", "projecthero.guide.iron_man.comic.", "screen.projecthero.weapon_wheel.desc.armoury.", "hud.projecthero.ironman.armoury.tag." }) {
					h.assertTrue(lang.has(key + w), "no words: " + key + w);
				}
			}
			for (int slot : new int[] { G, Z }) {
				String id = EraFourHold.heldMove(suit, slot);
				h.assertTrue(id == null || IronManComicKit.byId(id) != null && lang.has("hud.projecthero.ironman.comic." + id) && lang.has("projecthero.guide.iron_man.comic." + id), "held move: " + id);
			}
		}
		h.succeed();
	}

	/** A quick press is still the old move, and only that. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void aTapIsStillTheOldMove(GameTestHelper h) {
		ServerPlayer p = suited(h, EDGE);
		Mob m = mob(h, p, 0, 3);
		AbilityRouter.handleInput(p, G, true);
		h.runAfterDelay(3, () -> AbilityRouter.handleInput(p, G, false));
		h.runAfterDelay(40, () -> {
			h.assertTrue(Math.abs(lost(m) - 36f) < 0.6f, "the hammers' 36: " + lost(m));
			h.assertTrue(TonyStark.abilityReady(p, EDGE, BleedingEdgeArsenal.GLOVES_ID), "the held move was not used");
			h.getLevel().getServer().getPlayerList().remove(p);
			h.succeed();
		});
	}

	// ------------------------------------------------------------------ Mk XVII

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void giantGloves(GameTestHelper h) {
		check(h, EDGE, BleedingEdgeArsenal.GLOVES_ID, 2.5, p -> EraFourHold.holdForTests(p, G, 10), 45, 58, 58);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void missileRack(GameTestHelper h) {
		check(h, EDGE, BleedingEdgeArsenal.RACK_ID, 5, p -> EraFourHold.holdForTests(p, Z, 10), 80, 42, 100);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void armCannonQuick(GameTestHelper h) {
		check(h, EDGE, ArmourySpec.W_BE_CANNON, 4, p -> v(h, p, ArmourySpec.W_BE_CANNON), 25, 14, 14);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 110)
	public void armCannonFull(GameTestHelper h) {
		check(h, EDGE, ArmourySpec.W_BE_CANNON, 4, p -> {
			IronManArmoury.selectWeapon(p, ArmourySpec.W_BE_CANNON);
			AbilityRouter.handleInput(p, V, true);
			h.runAfterDelay(40, () -> AbilityRouter.handleInput(p, V, false));
		}, 65, 44, 44);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 90)
	public void gatlingArms(GameTestHelper h) {
		check(h, EDGE, ArmourySpec.W_BE_GATLING, 4, p -> {
			IronManArmoury.selectWeapon(p, ArmourySpec.W_BE_GATLING);
			AbilityRouter.handleInput(p, V, true);
			h.runAfterDelay(26, () -> AbilityRouter.handleInput(p, V, false));
		}, 45, 21, 36);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 70)
	public void energySword(GameTestHelper h) {
		check(h, EDGE, ArmourySpec.W_BE_SWORD, 3, p -> v(h, p, ArmourySpec.W_BE_SWORD), 40, 40, 40);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 70, batch = "last5_taser")
	public void taserLinesJump(GameTestHelper h) {
		Mob[] second = new Mob[1];
		check(h, EDGE, ArmourySpec.W_BE_TASER, 3, p -> {
			second[0] = mob(h, p, 2, 5);
			v(h, p, ArmourySpec.W_BE_TASER);
			h.assertTrue(Math.abs(lost(second[0]) - 7f) < 0.6f, "it jumps: " + lost(second[0]));
		}, 35, 12, 12);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 90)
	public void sawDiscs(GameTestHelper h) {
		check(h, EDGE, ArmourySpec.W_BE_SAWS, 3, p -> v(h, p, ArmourySpec.W_BE_SAWS), 60, 9, 36);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 70)
	public void railLanceGoesThrough(GameTestHelper h) {
		Mob[] second = new Mob[1];
		check(h, EDGE, ArmourySpec.W_BE_RAIL, 3, p -> {
			second[0] = mob(h, p, 0, 5);
			v(h, p, ArmourySpec.W_BE_RAIL);
			h.runAfterDelay(20, () -> h.assertTrue(Math.abs(lost(second[0]) - 42f) < 0.6f, "the one behind too: " + lost(second[0])));
		}, 40, 42, 42);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void sonicCannon(GameTestHelper h) {
		check(h, EDGE, ArmourySpec.W_BE_SONIC, 3, p -> v(h, p, ArmourySpec.W_BE_SONIC), 35, 18, 18);
	}

	// ------------------------------------------------------------------ Mk XVIII

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void clawFrenzy(GameTestHelper h) {
		check(h, ENDO, EndoSymArsenal.CLAWS_ID, 2.5, p -> EraFourHold.holdForTests(p, G, 10), 50, 65, 65);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void liquidVolleySticksAndBursts(GameTestHelper h) {
		check(h, ENDO, EndoSymArsenal.VOLLEY_ID, 4, p -> EraFourHold.holdForTests(p, Z, 10), 70, 80, 80);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80, batch = "last5_grab")
	public void tendrilGrab(GameTestHelper h) {
		check(h, ENDO, ArmourySpec.W_ES_GRAB, 5, p -> v(h, p, ArmourySpec.W_ES_GRAB), 45, 24, 24);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void spikeShot(GameTestHelper h) {
		check(h, ENDO, ArmourySpec.W_ES_SPIKE, 4, p -> v(h, p, ArmourySpec.W_ES_SPIKE), 30, 26, 26);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 220, batch = "last5_blade")
	public void livingBladeCutsByItself(GameTestHelper h) {
		check(h, ENDO, ArmourySpec.W_ES_BLADE, 4, p -> v(h, p, ArmourySpec.W_ES_BLADE), 175, 54, 108);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
	public void smother(GameTestHelper h) {
		check(h, ENDO, ArmourySpec.W_ES_SMOTHER, 4, p -> v(h, p, ArmourySpec.W_ES_SMOTHER), 115, 40, 50);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 70)
	public void liquidHammer(GameTestHelper h) {
		check(h, ENDO, ArmourySpec.W_ES_HAMMER, 3.5, p -> v(h, p, ArmourySpec.W_ES_HAMMER), 40, 38, 38);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 130)
	public void metalRain(GameTestHelper h) {
		check(h, ENDO, ArmourySpec.W_ES_RAIN, 4, p -> v(h, p, ArmourySpec.W_ES_RAIN), 90, 42, 42);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void mindShock(GameTestHelper h) {
		check(h, ENDO, ArmourySpec.W_ES_MIND, 4, p -> v(h, p, ArmourySpec.W_ES_MIND), 25, 16, 16);
	}

	/** Red Anger, then a Spike Shot: 26 x 1.35. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void redAngerHitsHarder(GameTestHelper h) {
		check(h, ENDO, ArmourySpec.W_ES_ANGER, 4, p -> {
			v(h, p, ArmourySpec.W_ES_ANGER);
			h.assertTrue(EndoSymArsenal.loss(p) == EndoSymArsenal.ANGER_LOSS, "and loses more");
			v(h, p, ArmourySpec.W_ES_SPIKE);
		}, 30, 35.1, 35.1);
	}

	// ------------------------------------------------------------------ Mk XIX

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 90)
	public void hulkbusterFists(GameTestHelper h) {
		check(h, PRIME, ModelPrimeArsenal.FISTS_ID, 3, p -> EraFourHold.holdForTests(p, G, 10), 55, 58, 58);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void gunArm(GameTestHelper h) {
		check(h, PRIME, ModelPrimeArsenal.GUN_ID, 4, p -> EraFourHold.holdForTests(p, Z, 10), 65, 54, 72);
	}

	/** Two bolts that have flown 3 or 4 of 48 blocks. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void pulseBolts(GameTestHelper h) {
		check(h, PRIME, ArmourySpec.W_MP_PULSE, 3.5, p -> v(h, p, ArmourySpec.W_MP_PULSE), 35, 16, 21);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void energyLance(GameTestHelper h) {
		check(h, PRIME, ArmourySpec.W_MP_LANCE, 4, p -> v(h, p, ArmourySpec.W_MP_LANCE), 35, 40, 40);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 90)
	public void lightBowDrawn(GameTestHelper h) {
		Mob[] behind = new Mob[1];
		h.runAfterDelay(50, () -> h.assertTrue(Math.abs(lost(behind[0]) - 19f) < 0.6f, "half for the one behind: " + lost(behind[0])));
		check(h, PRIME, ArmourySpec.W_MP_BOW, 4, p -> {
			behind[0] = mob(h, p, 0, 6);
			IronManArmoury.selectWeapon(p, ArmourySpec.W_MP_BOW);
			AbilityRouter.handleInput(p, V, true);
			h.runAfterDelay(28, () -> AbilityRouter.handleInput(p, V, false));
		}, 55, 38, 38);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 90)
	public void triBeam(GameTestHelper h) {
		check(h, PRIME, ArmourySpec.W_MP_TRI, 4, p -> {
			IronManArmoury.selectWeapon(p, ArmourySpec.W_MP_TRI);
			AbilityRouter.handleInput(p, V, true);
			h.runAfterDelay(26, () -> AbilityRouter.handleInput(p, V, false));
		}, 45, 15, 45);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void theHulkbusterFormPunchesHarder(GameTestHelper h) {
		ServerPlayer p = suited(h, PRIME);
		double punch = p.getAttributeValue(Attributes.ATTACK_DAMAGE), walk = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
		v(h, p, ArmourySpec.W_MP_BUSTER);
		h.assertTrue(p.getAttributeValue(Attributes.ATTACK_DAMAGE) > punch * 1.7, "harder: " + punch + " " + p.getAttributeValue(Attributes.ATTACK_DAMAGE));
		h.assertTrue(p.getAttributeValue(Attributes.MOVEMENT_SPEED) < walk * 0.8, "slower");
		h.runAfterDelay(12, () -> {
			v(h, p, ArmourySpec.W_MP_BUSTER);
			h.assertTrue(p.getAttributeValue(Attributes.MOVEMENT_SPEED) > walk * 0.95, "and back");
			h.getLevel().getServer().getPlayerList().remove(p);
			h.succeed();
		});
	}

	// ------------------------------------------------------------------ Mk XX

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 90, batch = "last5_stomp")
	public void celestialStomp(GameTestHelper h) {
		check(h, GOD, GodkillerArsenal.STOMP_ID, 4.5, p -> EraFourHold.holdForTests(p, G, 10), 40, 48, 48);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "last5_reactors")
	public void eightReactors(GameTestHelper h) {
		check(h, GOD, GodkillerArsenal.REACTORS_ID, 4, p -> EraFourHold.holdForTests(p, Z, 10), 50, 112, 112);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "last5_orbital")
	public void orbitalCannon(GameTestHelper h) {
		check(h, GOD, ArmourySpec.W_GK_ORBITAL, 4, p -> v(h, p, ArmourySpec.W_GK_ORBITAL), 60, 70, 70);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 260, batch = "last5_hands")
	public void giantHandsCopyAPunch(GameTestHelper h) {
		check(h, GOD, ArmourySpec.W_GK_HANDS, 4, p -> {
			v(h, p, ArmourySpec.W_GK_HANDS);
			h.runAfterDelay(20, () -> p.swing(net.minecraft.world.InteractionHand.MAIN_HAND));
		}, 215, 9, 9);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 70)
	public void starLance(GameTestHelper h) {
		check(h, GOD, ArmourySpec.W_GK_LANCE, 4, p -> v(h, p, ArmourySpec.W_GK_LANCE), 40, 48, 48);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 90, batch = "last5_crush")
	public void gravityCrush(GameTestHelper h) {
		check(h, GOD, ArmourySpec.W_GK_CRUSH, 4, p -> v(h, p, ArmourySpec.W_GK_CRUSH), 55, 51, 51);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60, batch = "last5_bolts")
	public void chainLightningJumps(GameTestHelper h) {
		Mob[] second = new Mob[1];
		check(h, GOD, ArmourySpec.W_GK_LIGHTNING, 3, p -> {
			second[0] = mob(h, p, 2, 5);
			v(h, p, ArmourySpec.W_GK_LIGHTNING);
			h.assertTrue(Math.abs(lost(second[0]) - 25.5f) < 0.6f, "it jumps: " + lost(second[0]));
		}, 35, 30, 30);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60, batch = "last5_ring")
	public void shockRing(GameTestHelper h) {
		check(h, GOD, ArmourySpec.W_GK_RING, 4, p -> v(h, p, ArmourySpec.W_GK_RING), 35, 28, 28);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160, batch = "last5_meteors")
	public void meteorRain(GameTestHelper h) {
		check(h, GOD, ArmourySpec.W_GK_METEORS, 4, p -> v(h, p, ArmourySpec.W_GK_METEORS), 115, 16, 140);
	}

	/** Overdrive, then a Star Lance: 48 x 1.4. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 70)
	public void reactorOverdrive(GameTestHelper h) {
		check(h, GOD, ArmourySpec.W_GK_OVERDRIVE, 4, p -> {
			v(h, p, ArmourySpec.W_GK_OVERDRIVE);
			v(h, p, ArmourySpec.W_GK_LANCE);
		}, 40, 67.2, 67.2);
	}

	// ------------------------------------------------------------------ Mk XVI

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 90)
	public void vibroRush(GameTestHelper h) {
		check(h, EXTREMIS, ExtremisPlateArsenal.RUSH_ID, 2.5, p -> EraFourHold.holdForTests(p, G, 10), 45, 60, 60);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 90, batch = "last5_satellite")
	public void satelliteStrike(GameTestHelper h) {
		check(h, EXTREMIS, ArmourySpec.W_X_SATELLITE, 4, p -> v(h, p, ArmourySpec.W_X_SATELLITE), 50, 55, 55);
	}

	/** An arrow from the front turns round and is his; a blow from far off does nothing and goes back; a punch gets through. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 90, batch = "last5_dish")
	public void deflectorDish(GameTestHelper h) {
		ServerPlayer p = suited(h, EXTREMIS);
		Mob far = mob(h, p, 0, 6.5);
		Mob close = mob(h, p, 1.2, 1.5);
		IronManArmoury.selectWeapon(p, ArmourySpec.W_X_DISH);
		AbilityRouter.handleInput(p, V, true);
		h.assertTrue(ExtremisPlateArsenal.dishHeld(p), "the dish is up");
		var arrow = EntityType.ARROW.create(h.getLevel());
		arrow.setOwner(far);
		arrow.setPos(p.getX(), p.getEyeY(), p.getZ() + 2.5);
		arrow.setDeltaMovement(0, 0, -0.6);
		h.getLevel().addFreshEntity(arrow);
		p.invulnerableTime = 0;
		h.assertFalse(p.hurt(h.getLevel().damageSources().indirectMagic(far, far), 20f), "a beam from far off is stopped");
		h.assertTrue(ExtremisPlateArsenal.stops(p, h.getLevel().damageSources().mobAttack(close), 5f) == false, "a punch is not");
		h.runAfterDelay(3, () -> h.assertTrue(arrow.isRemoved() || arrow.getOwner() == p, "the arrow is his now"));
		h.runAfterDelay(30, () -> {
			AbilityRouter.handleInput(p, V, false);
			h.assertFalse(ExtremisPlateArsenal.dishHeld(p), "let go");
			h.assertTrue(lost(far) >= 19.4f, "the beam went back: " + lost(far));
			h.assertFalse(TonyStark.abilityReady(p, EXTREMIS, ArmourySpec.W_X_DISH), "it cools down");
			h.getLevel().getServer().getPlayerList().remove(p);
			h.succeed();
		});
	}
}
