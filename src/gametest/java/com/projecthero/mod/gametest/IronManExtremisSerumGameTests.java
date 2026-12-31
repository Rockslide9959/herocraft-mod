package com.projecthero.mod.gametest;

import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.power.p04.SuperSpeedTimeSlow;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.ExtremisArsenal;
import com.projecthero.mod.ironman.ability.era1.ArmourySpec;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.extremis.Extremis;
import com.projecthero.mod.ironman.extremis.ExtremisSerumItem;
import com.projecthero.mod.ironman.fabricator.StarkWorkbench;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraFour;
import com.projecthero.mod.ironman.suit.SuitDefence;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** v0.18.11: the Extremis virus ({@code extremis.Extremis}), its serum and Speed of Thought. */
public class IronManExtremisSerumGameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final String SUIT = EraFour.EXTREMIS;
	private static final float MAX = 2200f;

	private static ServerPlayer suited(GameTestHelper h) {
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
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(SUIT, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, SUIT);
		integrity(p, MAX);
		IronManEnergy.setEnergy(p, SUIT, IronManEnergy.capacity(SUIT));
		return p;
	}

	private static void integrity(ServerPlayer p, float n) {
		IronManEnergy.setIntegrity(p, SUIT, n);
	}

	private static void done(GameTestHelper h, ServerPlayer p) {
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
		h.succeed();
	}

	private static void tap(ServerPlayer p, AbilitySlot slot, boolean shift) {
		p.setShiftKeyDown(shift);
		AbilityRouter.handleInput(p, slot.number(), true);
		AbilityRouter.handleInput(p, slot.number(), false);
		p.setShiftKeyDown(false);
	}

	private static void pick(ServerPlayer p, String weapon) {
		if (!IronManArmoury.selectWeapon(p, weapon)) {
			throw new net.minecraft.gametest.framework.GameTestAssertException("not on the wheel: " + weapon);
		}
	}

	private static ServerPlayer bare(GameTestHelper h) {
		ServerPlayer p = suited(h);
		for (EquipmentSlot s : SLOTS) {
			p.setItemSlot(s, ItemStack.EMPTY);
		}
		return p;
	}

	private static void second(ServerPlayer p, int n) {
		for (int i = 0; i < n; i++) {
			p.tickCount = (p.tickCount / Extremis.HEAL_EVERY + 1) * Extremis.HEAL_EVERY;
			Extremis.tick(p);
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theSerumIsForABareTonyStarkOnce(GameTestHelper h) {
		ServerPlayer p = suited(h);
		h.assertTrue("suit_on".equals(ExtremisSerumItem.refusal(p)), "not through a suit");
		for (EquipmentSlot s : SLOTS) {
			p.setItemSlot(s, ItemStack.EMPTY);
		}
		h.assertTrue(ExtremisSerumItem.refusal(p) == null, "now it goes in");
		p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(IronManItems.EXTREMIS_SERUM));
		IronManItems.EXTREMIS_SERUM.use(h.getLevel(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
		h.assertTrue(Extremis.has(p) && p.getMainHandItem().isEmpty(), "his from the first moment, and used up");
		h.assertTrue(com.projecthero.mod.cinematic.Cinematics.playing(p), "the scene runs");
		com.projecthero.mod.cinematic.Cinematics.stop(p);
		h.assertTrue(Extremis.has(p) && "already".equals(ExtremisSerumItem.refusal(p)), "ending it early loses nothing");
		TonyStark.revoke(p);
		h.assertTrue(!Extremis.has(p) && "not_stark".equals(ExtremisSerumItem.refusal(p)), "gone with the power");
		TonyStark.grant(p);
		h.assertFalse(Extremis.has(p), "and not back with it");
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void itIsSaved(GameTestHelper h) {
		TonyStarkState s = new TonyStarkState();
		s.hasPower = true;
		s.extremis = true;
		var saved = TonyStarkState.CODEC.encodeStart(NbtOps.INSTANCE, s).getOrThrow();
		h.assertTrue(TonyStarkState.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().extremis && s.copy().extremis, "kept");
		h.assertFalse(TonyStarkState.CODEC.parse(NbtOps.INSTANCE, TonyStarkState.CODEC.encodeStart(NbtOps.INSTANCE, new TonyStarkState()).getOrThrow()).getOrThrow().extremis, "not for the others");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void onlyTheWholeMkXvUnlocksIt(GameTestHelper h) {
		TonyStarkState s = new TonyStarkState();
		s.techLevel = 5;
		var r = com.projecthero.mod.ironman.fabricator.FabricatorRecipes.byId("extremis_serum");
		h.assertTrue(r != null && r.requiredTechLevel() > StarkWorkbench.techLevel(s), "not before");
		s.builtSuits.add("hulkbuster_2");
		h.assertTrue(r.requiredTechLevel() <= StarkWorkbench.techLevel(s), "then it is");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void itHealsHimAndMakesTheSuitTheBest(GameTestHelper h) {
		ServerPlayer p = suited(h);
		h.assertTrue(SuitDefence.resistance(p, SUIT) == 3 && Extremis.outgoing(p) == 1f && Extremis.flight(p, SUIT) == 1.0, "nothing without it");
		Extremis.give(p);
		h.assertTrue(SuitDefence.resistance(p, SUIT) == 4 && Extremis.outgoing(p) == Extremis.DAMAGE && Extremis.flight(p, SUIT) > 1.0, "all of it with it");
		p.setHealth(100f);
		second(p, 3);
		h.assertTrue(p.getHealth() >= 102.9f, "healed: " + p.getHealth());
		pick(p, ArmourySpec.W_X_STORM);
		tap(p, AbilitySlot.SLOT_5, false);
		h.assertTrue(SuitDefence.resistance(p, SUIT) == ExtremisArsenal.INNER_RESISTANCE, "but not with the plates out");
		done(h, p);
	}

	/** User: "make it only able to heal itself back up to 60% max please, and make it only heal 1% every 3.5 seconds please". */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theSuitMendsOnePercentEveryThreeAndAHalfSecondsUpToSixty(GameTestHelper h) {
		ServerPlayer p = suited(h);
		float max = IronManEnergy.maxIntegrity(SUIT);
		integrity(p, max * 0.3f);
		mendTicks(p, 140);
		h.assertTrue(near(IronManEnergy.integrity(p, SUIT), max * 0.3f), "nothing without the virus");
		Extremis.give(p);
		mendTicks(p, 69);
		h.assertTrue(near(IronManEnergy.integrity(p, SUIT), max * 0.3f), "nothing before 3.5 seconds: " + IronManEnergy.integrity(p, SUIT));
		mendTicks(p, 70);
		h.assertTrue(near(IronManEnergy.integrity(p, SUIT), max * 0.31f), "1% out of a fight: " + IronManEnergy.integrity(p, SUIT));
		com.projecthero.mod.ironman.IronManIntegrity.markCombat(p);
		mendTicks(p, 140);
		h.assertTrue(near(IronManEnergy.integrity(p, SUIT), max * 0.33f), "the same in a fight: " + IronManEnergy.integrity(p, SUIT));
		integrity(p, max * 0.595f);
		mendTicks(p, 210);
		h.assertTrue(near(IronManEnergy.integrity(p, SUIT), max * 0.6f), "up to 60% and no further: " + IronManEnergy.integrity(p, SUIT));
		integrity(p, max * 0.8f);
		mendTicks(p, 210);
		h.assertTrue(near(IronManEnergy.integrity(p, SUIT), max * 0.8f), "above 60% it stays as it is: " + IronManEnergy.integrity(p, SUIT));
		done(h, p);
	}

	private static boolean near(float a, float b) {
		return Math.abs(a - b) < 0.5f;
	}

	/** {@code n} ticks of the virus, counted from a fresh 3.5 seconds. */
	private static void mendTicks(ServerPlayer p, int n) {
		p.tickCount = Extremis.REPAIR_EVERY * 100;
		for (int i = 0; i < n; i++) {
			p.tickCount++;
			Extremis.tick(p);
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void anEmpCutsTheLink(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Extremis.give(p);
		Extremis.emp(p);
		h.assertTrue(Extremis.has(p) && !Extremis.active(p) && SuitDefence.resistance(p, SUIT) == 3 && Extremis.outgoing(p) == 1f, "in him, but silent");
		p.setHealth(100f);
		second(p, 3);
		h.assertTrue(p.getHealth() < 100.5f, "no healing");
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void bareHeHealsToo(GameTestHelper h) {
		ServerPlayer p = bare(h);
		Extremis.give(p);
		p.setHealth(100f);
		second(p, 2);
		h.assertTrue(p.getHealth() >= 101.9f, "out of a fight: " + p.getHealth());
		h.assertTrue(Extremis.outgoing(p) == 1f, "no more than that");
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void speedOfThoughtNeedsTheVirus(GameTestHelper h) {
		ServerPlayer p = suited(h);
		double was = SuperSpeedTimeSlow.testRadius;
		SuperSpeedTimeSlow.testRadius = 3.0;
		try {
			pick(p, ArmourySpec.W_X_THOUGHT);
			tap(p, AbilitySlot.SLOT_5, false);
			h.assertFalse(SuperSpeedTimeSlow.isCasting(p), "not without it");
			Extremis.give(p);
			if (SuperSpeedTimeSlow.activeIn(h.getLevel())) {
				done(h, p); // another test holds this world's time
				return;
			}
			tap(p, AbilitySlot.SLOT_5, false);
			h.assertTrue(SuperSpeedTimeSlow.isCasting(p) && ExtremisArsenal.thinking(p), "everything slows");
			h.assertTrue(SuperSpeedTimeSlow.ticksLeft(p) <= ExtremisArsenal.THOUGHT_TICKS, "for four seconds");
			for (EquipmentSlot s : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET }) {
				p.setItemSlot(s, ItemStack.EMPTY);
			}
			com.projecthero.mod.ironman.ability.era1.EraFourCommon.tick(p);
			h.assertFalse(SuperSpeedTimeSlow.isCasting(p), "over with the suit");
		} finally {
			SuperSpeedTimeSlow.end(p, false);
			SuperSpeedTimeSlow.testRadius = was;
		}
		done(h, p);
	}
}
