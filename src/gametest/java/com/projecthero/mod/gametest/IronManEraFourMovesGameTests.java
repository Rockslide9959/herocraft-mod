package com.projecthero.mod.gametest;

import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.ArmourySpec;
import com.projecthero.mod.ironman.ability.era1.EraFourBleedingEdge;
import com.projecthero.mod.ironman.ability.era1.EraFourCommon;
import com.projecthero.mod.ironman.ability.era1.EraFourEndoSym;
import com.projecthero.mod.ironman.ability.era1.EraFourGodkiller;
import com.projecthero.mod.ironman.ability.era1.EraFourModelPrime;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.nanite.Nanites;
import com.projecthero.mod.ironman.suit.EraFour;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Era IV: the moves of the Mk XVII to XX, one test a move (the system itself: {@link IronManExtremisGameTests}). */
public class IronManEraFourMovesGameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final String EDGE = EraFour.BLEEDING_EDGE, ENDO = EraFour.ENDO_SYM, PRIME = EraFour.MODEL_PRIME, GOD = EraFour.GODKILLER;
	private static final float HP = 400f;

	private static ServerPlayer suited(GameTestHelper h, String suit) {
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
		p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
		p.setOnGround(true);
		BlackPantherGameTests.noSpawnProtection(p);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
		p.setHealth(200f);
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(suit, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, suit);
		nanites(p, max(suit));
		IronManEnergy.setEnergy(p, suit, IronManEnergy.capacity(suit));
		return p;
	}

	private static void nanites(ServerPlayer p, float n) {
		IronManEnergy.setIntegrity(p, Nanites.worn(p), n);
	}

	private static float max(String suit) {
		return EraFour.def(suit).nanites();
	}

	private static float left(ServerPlayer p) {
		return IronManEnergy.integrity(p, Nanites.worn(p));
	}

	private static Mob mob(GameTestHelper h, Vec3 at) {
		Mob z = EntityType.HUSK.create(h.getLevel());
		z.moveTo(at.x, at.y, at.z, 0f, 0f);
		z.setNoAi(true);
		z.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
		z.setHealth(HP);
		h.getLevel().addFreshEntity(z);
		return z;
	}

	private static void done(GameTestHelper h, ServerPlayer p) {
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
		h.succeed();
	}

	private static float lost(Mob m) {
		return HP - m.getHealth();
	}

	private static boolean near(double a, double b) {
		return Math.abs(a - b) < 0.6;
	}

	private static void tap(ServerPlayer p, AbilitySlot slot, boolean shift) {
		p.setShiftKeyDown(shift);
		AbilityRouter.handleInput(p, slot.number(), true);
		AbilityRouter.handleInput(p, slot.number(), false);
		p.setShiftKeyDown(false);
	}

	/** What a hit takes off the wearer. */
	private static float hit(ServerPlayer p, DamageSource source, float amount) {
		p.setHealth(200f);
		p.setAbsorptionAmount(0f);
		p.invulnerableTime = 0;
		p.hurt(source, amount);
		return 200f - p.getHealth();
	}

	// ------------------------------------------------------------------ all of them

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyNanotechSuitStopsFourFifths(GameTestHelper h) {
		Mob[] m = new Mob[1];
		ServerPlayer p = null;
		for (String suit : EraFour.SUITS) {
			if (p != null) {
				h.getLevel().getServer().getPlayerList().remove(p);
			}
			p = suited(h, suit);
			m[0] = m[0] == null ? mob(h, p.position().add(0, 0, 3)) : m[0];
			float took = hit(p, p.damageSources().sonicBoom(m[0]), 40f);
			h.assertTrue(Math.abs(took - 8f) < 0.05f, suit + ": 80% of a hit through armour, took " + took);
			h.assertTrue(near(max(suit) - left(p), 32f / EraFour.def(suit).stoppedPerNanite()), suit + " paid " + (max(suit) - left(p)));
			took = hit(p, p.damageSources().mobAttack(m[0]), 100f);
			h.assertTrue(took <= 20.01f, suit + ": 80% of a 100, took " + took);
		}
		done(h, p);
	}

	/** Heliodor, the other witches and every Doom strike like this. */
	private static float struck(ServerPlayer p, Mob by, float amount) {
		p.setHealth(200f);
		p.setAbsorptionAmount(0f);
		p.invulnerableTime = 0;
		com.projecthero.mod.incursion.entity.HeliodorEntity.strike(p, p.damageSources().mobAttack(by), amount);
		return 200f - p.getHealth();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void heliodorsBlowsRespectTheNanotechSuits(GameTestHelper h) {
		Mob m = null;
		ServerPlayer p = null;
		for (String suit : EraFour.SUITS) {
			if (p != null) {
				h.getLevel().getServer().getPlayerList().remove(p);
			}
			p = suited(h, suit);
			m = m == null ? mob(h, p.position().add(0, 0, 3)) : m;
			float took = struck(p, m, 40f);
			h.assertTrue(took > 0f && took <= 8.01f, suit + ": 80% of it stays out, took " + took);
			nanites(p, 1f); // the last one goes with this hit: what the suit was before it counts
			float alone = hit(p, p.damageSources().mobAttack(m), 40f);
			nanites(p, 1f);
			took = struck(p, m, 40f);
			h.assertTrue(left(p) == 0f && Math.abs(took - alone) < 0.05f, suit + ": nothing extra on the last nanite, took " + took + ", not " + alone);
		}
		// the same blow on somebody in ordinary armour, as tough as it gets: a third gets through
		h.getLevel().getServer().getPlayerList().remove(p);
		p = suited(h, EDGE);
		net.minecraft.world.item.Item[] plain = { net.minecraft.world.item.Items.NETHERITE_HELMET, net.minecraft.world.item.Items.NETHERITE_CHESTPLATE,
				net.minecraft.world.item.Items.NETHERITE_LEGGINGS, net.minecraft.world.item.Items.NETHERITE_BOOTS };
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(plain[i]));
		}
		p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 200, 3));
		h.assertTrue(hit(p, p.damageSources().mobAttack(m), 40f) < 13f, "the armour alone would stop more");
		float took = struck(p, m, 40f);
		h.assertTrue(Math.abs(took - 40f * 0.33f) < 0.05f, "a third gets through ordinary armour, took " + took);
		done(h, p);
	}

	// ------------------------------------------------------------------ Mk XVII

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 70)
	public void theHammersComeDown(GameTestHelper h) {
		ServerPlayer p = suited(h, EDGE);
		Mob m = mob(h, p.position().add(0, 0, 3));
		tap(p, AbilitySlot.SLOT_2, false);
		h.runAfterDelay(30, () -> {
			h.assertTrue(near(lost(m), EraFourBleedingEdge.HAMMERS_DAMAGE), "damage " + lost(m));
			h.assertTrue(Nanites.borrowed(p) == 0f, "everything borrowed is back: " + Nanites.borrowed(p));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160)
	public void theFullArsenalIsAHundredAndThirty(GameTestHelper h) {
		ServerPlayer p = suited(h, EDGE);
		Mob m = mob(h, p.position().add(0, 0, 4));
		tap(p, AbilitySlot.SLOT_2, true);
		h.assertTrue(near(left(p), max(EDGE) - 350f), "350 used up: " + left(p));
		h.runAfterDelay(100, () -> {
			h.assertTrue(lost(m) >= 110f && lost(m) <= 140f, "about 130 in all: " + lost(m));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 70)
	public void theWingsCutThrough(GameTestHelper h) {
		ServerPlayer p = suited(h, EDGE);
		Mob m = mob(h, p.position().add(0, 0, 2.5));
		tap(p, AbilitySlot.SLOT_3, false);
		h.runAfterDelay(30, () -> {
			h.assertTrue(near(lost(m), EraFourBleedingEdge.WINGS_DAMAGE), "damage " + lost(m));
			h.assertTrue(Nanites.borrowed(p) == 0f, "everything borrowed is back: " + Nanites.borrowed(p));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 90)
	public void theCannonsHitForThirtyEach(GameTestHelper h) {
		ServerPlayer p = suited(h, EDGE);
		Mob m = mob(h, p.position().add(0, 0, 4));
		tap(p, AbilitySlot.SLOT_6, false);
		h.runAfterDelay(50, () -> {
			h.assertTrue(near(lost(m), 2 * EraFourBleedingEdge.CANNON_DAMAGE), "damage " + lost(m));
			h.assertTrue(Nanites.borrowed(p) == 0f, "everything borrowed is back: " + Nanites.borrowed(p));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 70)
	public void theImpalerReaches(GameTestHelper h) {
		ServerPlayer p = suited(h, EDGE);
		Mob m = mob(h, p.position().add(0, 0, 5));
		tap(p, AbilitySlot.SLOT_6, true);
		h.runAfterDelay(30, () -> {
			h.assertTrue(near(lost(m), EraFourBleedingEdge.IMPALER_DAMAGE), "damage " + lost(m));
			h.assertTrue(Nanites.borrowed(p) == 0f, "everything borrowed is back: " + Nanites.borrowed(p));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void theDartsAndTheWhip(GameTestHelper h) {
		ServerPlayer p = suited(h, EDGE);
		Mob m = mob(h, p.position().add(0, 0, 4));
		h.assertTrue(IronManArmoury.selectWeapon(p, ArmourySpec.W_RAZOR), "on the wheel");
		tap(p, AbilitySlot.SLOT_5, false);
		h.runAfterDelay(20, () -> {
			h.assertTrue(near(lost(m), 30f), "six darts of 5: " + lost(m));
			IronManArmoury.selectWeapon(p, ArmourySpec.W_WHIP);
			tap(p, AbilitySlot.SLOT_5, false);
			h.assertTrue(near(lost(m), 54f), "the whip's 24: " + lost(m));
			done(h, p);
		});
	}

	// ------------------------------------------------------------------ Mk XVIII

	@GameTest(template = EMPTY_STRUCTURE)
	public void theLashReachesFive(GameTestHelper h) {
		ServerPlayer p = suited(h, ENDO);
		Mob a = mob(h, p.position().add(0, 0, 4)), b = mob(h, p.position().add(1.5, 0, 3));
		tap(p, AbilitySlot.SLOT_2, false);
		h.assertTrue(near(lost(a), 28f) && near(lost(b), 28f), "28 each: " + lost(a) + " " + lost(b));
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160)
	public void theSwarmBitesAndLeavesYouOpen(GameTestHelper h) {
		ServerPlayer p = suited(h, ENDO);
		Mob m = mob(h, p.position().add(0, 0, 4));
		tap(p, AbilitySlot.SLOT_2, true);
		h.assertTrue(EraFourEndoSym.swarming(p) && EraFourCommon.shrugCap(p) == 0.6f, "it is out");
		float took = hit(p, p.damageSources().sonicBoom(m), 40f);
		h.assertTrue(Math.abs(took - 16f) < 0.05f, "60% while it is out, took " + took);
		h.runAfterDelay(110, () -> {
			h.assertTrue(near(lost(m), 80f), "ten bites of 8: " + lost(m));
			h.assertTrue(!EraFourEndoSym.swarming(p) && Nanites.borrowed(p) == 0f, "and home again");
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 70)
	public void theSlipstreamRunsThrough(GameTestHelper h) {
		ServerPlayer p = suited(h, ENDO);
		Mob m = mob(h, p.position().add(0, 0, 2.5));
		tap(p, AbilitySlot.SLOT_3, false);
		h.runAfterDelay(30, () -> {
			h.assertTrue(near(lost(m), EraFourEndoSym.SLIP_DAMAGE), "damage " + lost(m));
			h.assertTrue(Nanites.borrowed(p) == 0f, "everything borrowed is back: " + Nanites.borrowed(p));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void absorbGivesNanitesBack(GameTestHelper h) {
		ServerPlayer p = suited(h, ENDO);
		nanites(p, 1000f);
		Mob m = mob(h, p.position().add(0, 0, 3));
		tap(p, AbilitySlot.SLOT_6, false);
		h.runAfterDelay(30, () -> {
			h.assertTrue(near(lost(m), 30f), "30: " + lost(m));
			h.assertTrue(left(p) >= 1055f && left(p) < 1075f, "60 back: " + left(p));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80, batch = "era4_theliquidspikeshit")
	public void theLiquidSpikesHit(GameTestHelper h) {
		ServerPlayer p = suited(h, ENDO);
		Mob m = mob(h, p.position().add(0, 0, 3));
		tap(p, AbilitySlot.SLOT_6, true);
		h.runAfterDelay(40, () -> {
			h.assertTrue(near(lost(m), EraFourEndoSym.SPIKES_DAMAGE), "damage " + lost(m));
			h.assertTrue(Nanites.borrowed(p) == 0f, "everything borrowed is back: " + Nanites.borrowed(p));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void lostNanitesCrawlBack(GameTestHelper h) {
		ServerPlayer p = suited(h, ENDO);
		Mob m = mob(h, p.position().add(0, 0, 4));
		hit(p, p.damageSources().sonicBoom(m), 100f);
		float after = left(p);
		h.assertTrue(near(EraFourEndoSym.onTheGround(p), (max(ENDO) - after) * EraFourEndoSym.SPILL_SHARE), "some lie on the ground: " + EraFourEndoSym.onTheGround(p));
		h.runAfterDelay(60, () -> {
			h.assertTrue(EraFourEndoSym.onTheGround(p) == 0f && left(p) > after + 8f, "and come back: " + after + " -> " + left(p));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theHybridShieldCostsHalf(GameTestHelper h) {
		ServerPlayer p = suited(h, ENDO);
		Mob m = mob(h, p.position().add(0, 0, 4));
		IronManArmoury.selectWeapon(p, ArmourySpec.W_SHIELD);
		tap(p, AbilitySlot.SLOT_5, false);
		h.assertTrue(near(Nanites.borrowed(p), 110f), "half of 220: " + Nanites.borrowed(p));
		h.assertTrue(hit(p, p.damageSources().mobAttack(m), 40f) == 0f && near(left(p), max(ENDO) - 20f), "a 40 costs 20: " + left(p));
		done(h, p);
	}

	// ------------------------------------------------------------------ Mk XIX

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60, batch = "era4_theenergybladesareacombo")
	public void theEnergyBladesAreACombo(GameTestHelper h) {
		ServerPlayer p = suited(h, PRIME);
		Mob m = mob(h, p.position().add(0, 0, 3));
		tap(p, AbilitySlot.SLOT_2, false);
		h.assertTrue(near(lost(m), 20f), "20: " + lost(m));
		h.runAfterDelay(11, () -> tap(p, AbilitySlot.SLOT_2, false));
		h.runAfterDelay(22, () -> tap(p, AbilitySlot.SLOT_2, false));
		h.runAfterDelay(24, () -> {
			h.assertTrue(near(lost(m), 74f), "20 + 20 + 34: " + lost(m));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 70)
	public void thePrimeStrikeSwings(GameTestHelper h) {
		ServerPlayer p = suited(h, PRIME);
		Mob m = mob(h, p.position().add(0, 0, 4));
		tap(p, AbilitySlot.SLOT_2, true);
		h.runAfterDelay(30, () -> {
			h.assertTrue(near(lost(m), EraFourModelPrime.STRIKE_DAMAGE), "damage " + lost(m));
			h.assertTrue(Nanites.borrowed(p) == 0f, "everything borrowed is back: " + Nanites.borrowed(p));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void thePhaseDashHasTwoCharges(GameTestHelper h) {
		ServerPlayer p = suited(h, PRIME);
		Mob m = mob(h, p.position().add(0, 0, 2.5));
		tap(p, AbilitySlot.SLOT_3, false);
		h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraThreeCommon.lit(TonyStark.state(p), PRIME, 3) == 1L, "one left");
		h.runAfterDelay(14, () -> {
			h.assertTrue(near(lost(m), 22f), "22: " + lost(m));
			tap(p, AbilitySlot.SLOT_3, false);
			h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraThreeCommon.lit(TonyStark.state(p), PRIME, 3) == 0L, "none left");
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void theShieldBouncesOn(GameTestHelper h) {
		ServerPlayer p = suited(h, PRIME);
		Mob a = mob(h, p.position().add(0, 0, 3)), b = mob(h, p.position().add(2, 0, 4));
		tap(p, AbilitySlot.SLOT_6, false);
		h.runAfterDelay(20, () -> {
			h.assertTrue(near(lost(a), 30f) && near(lost(b), 30f), "30 each, once: " + lost(a) + " " + lost(b));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 115)
	public void theLightCageBursts(GameTestHelper h) {
		ServerPlayer p = suited(h, PRIME);
		Mob m = mob(h, p.position().add(0, 0, 4));
		tap(p, AbilitySlot.SLOT_6, true);
		h.runAfterDelay(75, () -> {
			h.assertTrue(near(lost(m), EraFourModelPrime.CAGE_DAMAGE), "damage " + lost(m));
			h.assertTrue(Nanites.borrowed(p) == 0f, "everything borrowed is back: " + Nanites.borrowed(p));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void theFireFormStopsFire(GameTestHelper h) {
		ServerPlayer p = suited(h, PRIME);
		h.assertTrue(IronManArmoury.selectWeapon(p, ArmourySpec.W_FIRE), "on the wheel");
		tap(p, AbilitySlot.SLOT_5, false);
		h.assertTrue(EraFourModelPrime.form(TonyStark.state(p), PRIME) == EraFourModelPrime.FIRE, "in it");
		h.assertTrue(EraFourModelPrime.fireProof(p) && com.projecthero.mod.ironman.IronManDamage.fireProof(p, com.projecthero.mod.ironman.suit.IronManSuits.byId(PRIME), p.damageSources().lava()), "lava does nothing");
		h.runAfterDelay(15, () -> {
			tap(p, AbilitySlot.SLOT_5, false);
			h.assertTrue(EraFourModelPrime.form(TonyStark.state(p), PRIME) == EraFourModelPrime.PRIME, "and out of it");
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theEnergyShieldCostsNoNanites(GameTestHelper h) {
		ServerPlayer p = suited(h, PRIME);
		Mob m = mob(h, p.position().add(0, 0, 4));
		IronManArmoury.selectWeapon(p, ArmourySpec.W_SHIELD);
		tap(p, AbilitySlot.SLOT_5, false);
		h.assertTrue(hit(p, p.damageSources().mobAttack(m), 100f) == 0f && left(p) == max(PRIME) && Nanites.borrowed(p) == 0f, "none: " + left(p));
		done(h, p);
	}

	// ------------------------------------------------------------------ Mk XX

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 70, batch = "era4_thetitanfistlands")
	public void theTitanFistLands(GameTestHelper h) {
		ServerPlayer p = suited(h, GOD);
		Mob m = mob(h, p.position().add(0, 0, 4));
		tap(p, AbilitySlot.SLOT_2, false);
		h.runAfterDelay(30, () -> {
			h.assertTrue(near(lost(m), EraFourGodkiller.FIST_DAMAGE), "damage " + lost(m));
			h.assertTrue(Nanites.borrowed(p) == 0f, "everything borrowed is back: " + Nanites.borrowed(p));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 110)
	public void theGodshieldFeedsTheBeam(GameTestHelper h) {
		ServerPlayer p = suited(h, GOD);
		Mob m = mob(h, p.position().add(0, 0, 5));
		h.assertTrue(EraFourGodkiller.beamDamage(0f) == 60f && EraFourGodkiller.beamDamage(200f) == 200f, "60 to 200");
		IronManArmoury.selectWeapon(p, ArmourySpec.W_SHIELD);
		tap(p, AbilitySlot.SLOT_5, false);
		hit(p, p.damageSources().mobAttack(m), 200f);
		h.assertTrue(near(EraFourGodkiller.stored(p), 100f), "half is kept: " + EraFourGodkiller.stored(p));
		tap(p, AbilitySlot.SLOT_2, true);
		h.runAfterDelay(60, () -> {
			h.assertTrue(Math.abs(lost(m) - 130f) < 2f, "130 with half a store: " + lost(m));
			h.assertTrue(EraFourGodkiller.stored(p) == 0f, "all of it went out");
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void lightningFeedsIt(GameTestHelper h) {
		ServerPlayer p = suited(h, GOD);
		IronManEnergy.setEnergy(p, GOD, 100f);
		h.assertTrue(hit(p, p.damageSources().lightningBolt(), 40f) == 0f, "it does nothing to you");
		h.assertTrue(EraFourGodkiller.drinksLightning(p, p.damageSources().lightningBolt()), "drunk");
		h.assertTrue(IronManEnergy.energy(p, GOD) >= 499f && EraFourGodkiller.stored(p) == 40f, "charged once: " + IronManEnergy.energy(p, GOD) + " " + EraFourGodkiller.stored(p));
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theWarpStepsForward(GameTestHelper h) {
		ServerPlayer p = suited(h, GOD);
		Vec3 from = p.position();
		tap(p, AbilitySlot.SLOT_3, false);
		h.assertTrue(p.position().z > from.z + 2.0, "further on: " + p.position().subtract(from));
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 70)
	public void theGreatswordCutsOnce(GameTestHelper h) {
		ServerPlayer p = suited(h, GOD);
		Mob m = mob(h, p.position().add(0, 0, 3));
		tap(p, AbilitySlot.SLOT_6, false);
		h.runAfterDelay(30, () -> {
			h.assertTrue(near(lost(m), EraFourGodkiller.SWORD_DAMAGE), "damage " + lost(m));
			h.assertTrue(Nanites.borrowed(p) == 0f, "everything borrowed is back: " + Nanites.borrowed(p));
			done(h, p);
		});
	}

	/** Alone in its batch: it reaches 28 blocks, which is into the neighbouring tests. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80, batch = "era4_judgement")
	public void judgementStrikesFiveTimes(GameTestHelper h) {
		ServerPlayer p = suited(h, GOD);
		h.getLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(48.0)).forEach(Mob::discard);
		Mob m = mob(h, p.position().add(0, 0, 4));
		tap(p, AbilitySlot.SLOT_6, true);
		h.runAfterDelay(40, () -> {
			h.assertTrue(near(lost(m), 5 * EraFourGodkiller.JUDGEMENT_DAMAGE), "five of 36: " + lost(m));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void theAnchorPins(GameTestHelper h) {
		ServerPlayer p = suited(h, GOD);
		Mob m = mob(h, p.position().add(0, 0, 4));
		IronManArmoury.selectWeapon(p, ArmourySpec.W_ANCHOR);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60.0); // (400 health counts as a boss)
		Mob boss = mob(h, p.position().add(1.5, 0, 4));
		tap(p, AbilitySlot.SLOT_5, false);
		m.setDeltaMovement(1, 0, 0);
		boss.setDeltaMovement(1, 0, 0);
		h.runAfterDelay(5, () -> {
			h.assertTrue(m.getDeltaMovement().horizontalDistance() < 0.01, "it stays: " + m.getDeltaMovement());
			h.assertTrue(boss.getDeltaMovement().horizontalDistance() > 0.5 && boss.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "a boss is only slowed: " + boss.getDeltaMovement());
			done(h, p);
		});
	}

	// ------------------------------------------------------------------ leaps, dives, forms, the copy, the boosters

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80, batch = "era4_thesplashsteplandshard")
	public void theSplashStepLandsHard(GameTestHelper h) {
		ServerPlayer p = suited(h, ENDO); // (a mock player always stands on the ground, so it lands at once)
		Mob m = mob(h, p.position().add(0, 0, 2));
		tap(p, AbilitySlot.SLOT_3, true);
		h.runAfterDelay(20, () -> {
			h.assertTrue(near(lost(m), EraFourEndoSym.SPLASH_DAMAGE), "damage where it lands: " + lost(m));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void theSkyhookLandsHard(GameTestHelper h) {
		ServerPlayer p = suited(h, PRIME); // (a mock player always stands on the ground, so it lands at once)
		Mob m = mob(h, p.position().add(0, 0, 2));
		tap(p, AbilitySlot.SLOT_3, true);
		h.runAfterDelay(40, () -> {
			h.assertTrue(near(lost(m), EraFourModelPrime.HOOK_DAMAGE), "damage where it lands: " + lost(m));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void theMeteorDiveLandsHard(GameTestHelper h) {
		ServerPlayer p = suited(h, GOD); // (a mock player always stands on the ground, so it lands at once)
		Mob m = mob(h, p.position().add(0, 0, 2));
		tap(p, AbilitySlot.SLOT_3, true);
		h.runAfterDelay(40, () -> {
			h.assertTrue(near(lost(m), EraFourGodkiller.DIVE_DAMAGE), "damage where it lands: " + lost(m));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void theLiquidCopyComesBack(GameTestHelper h) {
		ServerPlayer p = suited(h, ENDO);
		IronManArmoury.selectWeapon(p, ArmourySpec.W_COPY);
		tap(p, AbilitySlot.SLOT_5, false);
		h.assertTrue(Nanites.borrowed(p) == EraFourEndoSym.COPY_NANITES, "100 are out in it: " + Nanites.borrowed(p));
		h.runAfterDelay(EraFourEndoSym.COPY_TICKS + 10, () -> {
			h.assertTrue(Nanites.borrowed(p) == 0f && left(p) == max(ENDO), "all of them come back: " + left(p));
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160)
	public void theBoosterNeedsFlightAndDoublesIt(GameTestHelper h) {
		ServerPlayer p = suited(h, EDGE);
		tap(p, AbilitySlot.SLOT_3, true);
		h.assertFalse(EraFourBleedingEdge.boosting(TonyStark.state(p), EDGE), "not on the ground");
		com.projecthero.mod.ironman.IronManFlight.setFlying(p, true);
		tap(p, AbilitySlot.SLOT_3, true);
		h.assertTrue(EraFourBleedingEdge.boosting(TonyStark.state(p), EDGE) && Nanites.borrowed(p) == EraFourBleedingEdge.BOOSTER_NANITES, "lit in the air");
		h.runAfterDelay(EraFourBleedingEdge.BOOSTER_TICKS + 5, () -> {
			h.assertTrue(!EraFourBleedingEdge.boosting(TonyStark.state(p), EDGE) && Nanites.borrowed(p) == 0f, "four seconds, then folded away");
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void everyFormGoesOnOneAtATime(GameTestHelper h) {
		ServerPlayer p = suited(h, PRIME);
		String[] ids = { ArmourySpec.W_WATER, ArmourySpec.W_SPACE, ArmourySpec.W_FIRE, ArmourySpec.W_STEALTH };
		int[] forms = { EraFourModelPrime.WATER, EraFourModelPrime.SPACE, EraFourModelPrime.FIRE, EraFourModelPrime.STEALTH };
		for (int i = 0; i < 4; i++) {
			int k = i;
			h.runAfterDelay(1 + i * 15, () -> {
				IronManArmoury.selectWeapon(p, ids[k]);
				tap(p, AbilitySlot.SLOT_5, false);
				h.assertTrue(EraFourModelPrime.form(TonyStark.state(p), PRIME) == forms[k], ids[k] + " is on, got " + EraFourModelPrime.form(TonyStark.state(p), PRIME));
			});
		}
		h.runAfterDelay(65, () -> done(h, p));
	}
}
