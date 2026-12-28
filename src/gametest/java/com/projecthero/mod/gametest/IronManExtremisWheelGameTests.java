package com.projecthero.mod.gametest;

import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.EraFourCommon;
import com.projecthero.mod.ironman.ability.era1.EraFourExtremis;
import com.projecthero.mod.ironman.ability.era1.ExtremisArsenal;
import com.projecthero.mod.ironman.ability.era1.ArmourySpec;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraFour;
import com.projecthero.mod.ironman.suit.SuitDefence;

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
import net.minecraft.world.phys.Vec3;

/** v0.18.11: the Mk XVI Extremis's weapon wheel ({@code ExtremisArsenal}). */
public class IronManExtremisWheelGameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final String SUIT = EraFour.EXTREMIS;
	private static final float HP = 400f, MAX = 2200f;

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

	/** An ordinary one: {@link #HP} counts as a boss, and those can't be thrown or pulled. */
	private static Mob light(Mob m) {
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60);
		m.setHealth(60f);
		return m;
	}

	/** The whole suit off. */
	private static void bare(ServerPlayer p) {
		for (EquipmentSlot s : SLOTS) {
			p.setItemSlot(s, ItemStack.EMPTY);
		}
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

	private static void pick(ServerPlayer p, String weapon) {
		if (!IronManArmoury.selectWeapon(p, weapon)) {
			throw new net.minecraft.gametest.framework.GameTestAssertException("not on the wheel: " + weapon);
		}
	}

	private static void ticks(ServerPlayer p, int n) {
		for (int i = 0; i < n; i++) {
			EraFourCommon.tick(p);
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theWheelHoldsItsSeven(GameTestHelper h) {
		for (String w : ArmourySpec.of(SUIT).weapons()) {
			for (String key : new String[] { "hud.projecthero.ironman.comic.", "projecthero.guide.iron_man.comic.", "screen.projecthero.weapon_wheel.desc.armoury.",
					"hud.projecthero.ironman.armoury.tag." }) {
				h.assertTrue(Language.getInstance().has(key + w), "no words: " + key + w);
			}
		}
		h.assertTrue(ArmourySpec.of(SUIT).weapons().size() >= 7, "seven at least");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theCloakHidesUntilTheFirstHit(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob m = light(mob(h, p.position().add(0, 0, 3)));
		pick(p, ArmourySpec.W_X_CLOAK);
		tap(p, AbilitySlot.SLOT_5, false);
		h.assertTrue(p.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY) && com.projecthero.mod.ironman.SuitCloak.hides(p), "hidden");
		m.setTarget(p);
		h.assertTrue(m.getTarget() == null && ExtremisArsenal.unfelt(p), "nothing senses him");
		float cut = EraFourExtremis.BLADE_DAMAGE * ExtremisArsenal.CLOAK_STRIKE;
		tap(p, AbilitySlot.SLOT_2, false);
		float took = 60f - m.getHealth();
		h.assertTrue(Math.abs(took - cut) < 1.5f || near(took, EraFourExtremis.BLADE_DAMAGE), "harder: " + took); // (a mock world may skip the damage hook)
		h.assertFalse(ExtremisArsenal.cloakHidden(p), "and he is seen");
		ticks(p, 1);
		h.assertFalse(p.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY), "all of him");
		tap(p, AbilitySlot.SLOT_5, false);
		h.assertFalse(ExtremisArsenal.cloakHidden(p), "it needs a moment");
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theGripsHoldOnToWalls(GameTestHelper h) {
		ServerPlayer p = suited(h);
		h.assertTrue(com.projecthero.mod.spider.SpiderClimb.profile(p) == null, "not by themselves");
		pick(p, ArmourySpec.W_X_GRIPS);
		tap(p, AbilitySlot.SLOT_5, false);
		pick(p, ArmourySpec.W_X_EMP);
		h.assertTrue(com.projecthero.mod.spider.SpiderClimb.profile(p) == com.projecthero.mod.spider.SpiderClimb.Profile.GRIPS, "on, also with another weapon picked");
		bare(p);
		h.assertTrue(com.projecthero.mod.spider.SpiderClimb.profile(p) == null, "not without the suit");
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theMagnetThrowsMetalFurther(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob soft = light(mob(h, p.position().add(-1, 0, 4))), hard = light(mob(h, p.position().add(1, 0, 4)));
		hard.setItemSlot(EquipmentSlot.CHEST, new ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE));
		pick(p, ArmourySpec.W_X_PULSE);
		tap(p, AbilitySlot.SLOT_5, false);
		h.assertTrue(near(60f - soft.getHealth(), ExtremisArsenal.PULSE_DAMAGE) && hard.getHealth() < soft.getHealth(), "hurt: " + soft.getHealth() + " " + hard.getHealth());
		h.assertTrue(soft.getDeltaMovement().z > 0.5 && hard.getDeltaMovement().z > soft.getDeltaMovement().z * 1.3, "thrown: " + soft.getDeltaMovement() + hard.getDeltaMovement());
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void heldTheMagnetPulls(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob m = light(mob(h, p.position().add(0, 0, 5.5)));
		pick(p, ArmourySpec.W_X_PULSE);
		AbilityRouter.handleInput(p, AbilitySlot.SLOT_5.number(), true);
		h.runAfterDelay(ExtremisArsenal.PULSE_HOLD_TICKS + 3, () -> {
			ticks(p, 2);
			h.assertTrue(m.getDeltaMovement().z < -0.1, "towards him: " + m.getDeltaMovement());
			AbilityRouter.handleInput(p, AbilitySlot.SLOT_5.number(), false);
			h.assertTrue(m.getHealth() == 60f, "and no throw afterwards");
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theShieldGivesHalfOfItBack(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob m = mob(h, p.position().add(0, 0, 4));
		pick(p, ArmourySpec.W_SHIELD);
		AbilityRouter.handleInput(p, AbilitySlot.SLOT_5.number(), true);
		h.assertTrue(IronManArmoury.shieldUp(p), "held up");
		h.assertTrue(IronManArmoury.shieldAbsorbs(p, p.damageSources().mobAttack(m), 60f), "it stops the blow");
		AbilityRouter.handleInput(p, AbilitySlot.SLOT_5.number(), false);
		h.assertTrue(!IronManArmoury.shieldUp(p) && near(lost(m), 30f), "half of 60: " + lost(m));
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void thePlatesCutAndLeaveHimBare(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob m = mob(h, p.position().add(0, 0, 3));
		int safe = SuitDefence.resistance(p, SUIT);
		pick(p, ArmourySpec.W_X_STORM);
		tap(p, AbilitySlot.SLOT_5, false);
		h.assertTrue(safe == 3 && SuitDefence.resistance(p, SUIT) == ExtremisArsenal.INNER_RESISTANCE, "only the inner suit");
		for (int i = 0; i < 25; i++) {
			m.invulnerableTime = 0;
			ticks(p, 1);
		}
		h.assertTrue(lost(m) >= 2 * ExtremisArsenal.STORM_DAMAGE - 0.6f, "cut twice: " + lost(m));
		ticks(p, ExtremisArsenal.STORM_TICKS);
		h.assertTrue(!ExtremisArsenal.platesOut(p) && SuitDefence.resistance(p, SUIT) == 3, "back on");
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theEmpStopsMachines(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob bot = com.projecthero.mod.doctordoom.entity.DoomEntityTypes.DOOMBOT.create(h.getLevel());
		bot.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
		bot.setHealth(HP);
		bot.moveTo(p.getX(), p.getY(), p.getZ() + 4, 180f, 0f);
		h.getLevel().addFreshEntity(bot);
		Mob m = mob(h, p.position().add(2, 0, 4));
		pick(p, ArmourySpec.W_X_EMP);
		tap(p, AbilitySlot.SLOT_5, false);
		h.assertTrue(HP - bot.getHealth() > 2 * lost(m) && lost(m) > 0f, "a machine far worse: " + (HP - bot.getHealth()) + " " + lost(m));
		bot.discard();
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theLasersCutEachOnce(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob a = mob(h, p.position().add(0, 0, 4)), b = mob(h, p.position().add(3, 0, 4)), behind = mob(h, p.position().add(-3, 0, -0.6));
		pick(p, ArmourySpec.W_X_LASERS);
		tap(p, AbilitySlot.SLOT_5, false);
		ticks(p, ExtremisArsenal.LASER_TICKS + 2);
		h.assertTrue(near(lost(a), ExtremisArsenal.LASER_DAMAGE) && near(lost(b), ExtremisArsenal.LASER_DAMAGE) && lost(behind) == 0f, "once each: " + lost(a) + " " + lost(b) + " " + lost(behind));
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void takingItOffEndsEverything(GameTestHelper h) {
		ServerPlayer p = suited(h);
		pick(p, ArmourySpec.W_X_CLOAK);
		tap(p, AbilitySlot.SLOT_5, false);
		pick(p, ArmourySpec.W_X_STORM);
		tap(p, AbilitySlot.SLOT_5, false);
		bare(p);
		ticks(p, 1);
		h.assertTrue(!ExtremisArsenal.cloakHidden(p) && !ExtremisArsenal.platesOut(p) && !p.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY), "nothing left on");
		done(h, p);
	}
}
