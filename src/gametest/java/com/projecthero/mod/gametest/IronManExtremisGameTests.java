package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.EraFourExtremis;
import com.projecthero.mod.ironman.ability.era1.MachineHack;
import com.projecthero.mod.ironman.ability.era1.ArmourySpec;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;
import com.projecthero.mod.ironman.entity.SentrySend;
import com.projecthero.mod.ironman.nanite.NaniteForm;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.nanite.EraFourUnit;
import com.projecthero.mod.ironman.suit.EraFour;
import com.projecthero.mod.ironman.suit.MicroRepeaterCall;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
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

/** v0.18.11 Era IV: the Mk XVI Extremis is a suit of real plates (docs/EXTREMIS_PLAN.md): its integrity, Sentry Mode, and its own moves. */
public class IronManExtremisGameTests implements FabricGameTest {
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

	private static float left(ServerPlayer p) {
		return IronManEnergy.integrity(p, SUIT);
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

	/** Several ticks of the moves that take their time (nobody ticks a mock player). */
	private static void after(GameTestHelper h, ServerPlayer p, int ticks, Runnable then) {
		h.runAfterDelay(ticks, () -> {
			then.run();
			done(h, p);
		});
	}

	// ------------------------------------------------------------------ plates

	@GameTest(template = EMPTY_STRUCTURE)
	public void itIsPlatesNotNanites(GameTestHelper h) {
		ServerPlayer p = suited(h);
		h.assertTrue(EraFour.is(SUIT) && !EraFour.nano(SUIT) && IronManEnergy.maxIntegrity(SUIT) == MAX, "2200 integrity");
		h.assertTrue(SentrySend.kind(SUIT) && MicroRepeaterCall.callable(SUIT), "it can be sent and called in pieces");
		h.assertFalse(EraFourUnit.fold(p), "no chest unit");
		var stand = com.projecthero.mod.ironman.entity.IronManSentryEntity.deploy(p);
		h.assertTrue(stand != null && p.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "it stands guard");
		stand.discard();
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void anOldFoldedOneComesBackOut(GameTestHelper h) {
		ServerPlayer p = suited(h);
		var in = new java.util.ArrayList<ItemStack>();
		for (EquipmentSlot s : SLOTS) {
			in.add(p.getItemBySlot(s).copy());
			p.setItemSlot(s, ItemStack.EMPTY);
		}
		p.setAttached(ModAttachments.ERA_FOUR_UNIT, java.util.List.copyOf(in));
		EraFourUnit.tick(p);
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			n += p.getInventory().getItem(i).getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem a && SUIT.equals(a.suitId()) ? 1 : 0;
		}
		h.assertTrue(!EraFourUnit.has(p) && n == 4, "all four pieces are his again: " + n);
		done(h, p);
	}

	// ------------------------------------------------------------------ the moves

	@GameTest(template = EMPTY_STRUCTURE)
	public void theBladeCuts(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob m = mob(h, p.position().add(0, 0, 3));
		tap(p, AbilitySlot.SLOT_2, false);
		h.assertTrue(near(lost(m), EraFourExtremis.BLADE_DAMAGE) && NaniteForm.of(p).kind() == NaniteForm.BLADE, "32: " + lost(m));
		h.assertTrue(left(p) == MAX, "and it costs no integrity");
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void aHackedMachineFightsForHim(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob bot = com.projecthero.mod.doctordoom.entity.DoomEntityTypes.DOOMBOT.create(h.getLevel());
		bot.moveTo(p.getX(), p.getY(), p.getZ() + 2.5, 180f, 0f);
		h.getLevel().addFreshEntity(bot);
		Mob foe = mob(h, p.position().add(2, 0, 5));
		Mob cow = EntityType.COW.create(h.getLevel());
		cow.moveTo(p.getX() - 3, p.getY(), p.getZ(), 0f, 0f); // beside him, out of his own blade
		cow.setNoAi(true);
		h.getLevel().addFreshEntity(cow);
		float full = bot.getHealth(), calm = cow.getHealth();
		tap(p, AbilitySlot.SLOT_2, false);
		h.assertTrue(p.getUUID().equals(MachineHack.hacker(bot)) && bot.getHealth() == full && bot.isNoAi(), "hacked, not hurt");
		h.assertTrue(p.getUUID().equals(com.projecthero.mod.combat.HeroTargets.ownerOf(bot)) && !com.projecthero.mod.combat.HeroTargets.isHostile(p, bot), "it is on his side");
		for (int i = 0; i < 60; i++) {
			bot.tickCount++;
			MachineHack.tickForTests(p);
			foe.invulnerableTime = 0;
		}
		h.assertTrue(lost(foe) >= MachineHack.SHOT_DAMAGE * 0.9f, "it shoots his enemy: " + lost(foe));
		h.assertTrue(cow.getHealth() == calm && p.getHealth() == 200f, "nobody else");
		MachineHack.freeForTests(p);
		h.assertTrue(MachineHack.hacker(bot) == null && !bot.isNoAi(), "its own again");
		bot.discard();
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theSonicBlastHurtsAndStuns(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob a = mob(h, p.position().add(0, 0, 4)), b = mob(h, p.position().add(1, 0, 4)), behind = mob(h, p.position().add(0, 0, -1));
		tap(p, AbilitySlot.SLOT_2, true);
		h.assertTrue(near(lost(a), EraFourExtremis.SONIC_DAMAGE) && near(lost(b), EraFourExtremis.SONIC_DAMAGE) && lost(behind) == 0f, "30 to everyone in front: " + lost(a) + " " + lost(b) + " " + lost(behind));
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void theSmartBombsFindTheirOwn(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob a = mob(h, p.position().add(-2, 0, 5)), b = mob(h, p.position().add(3, 0, 4));
		EraFourExtremis.zForTests(p, EraFourExtremis.BOMBS_HOLD_TICKS);
		after(h, p, 60, () -> h.assertTrue(lost(a) >= EraFourExtremis.BOMB_DAMAGE && lost(b) >= EraFourExtremis.BOMB_DAMAGE, "both are hit: " + lost(a) + " " + lost(b)));
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void aTapOnZIsStillTheRocket(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob m = mob(h, p.position().add(0, 0, 4));
		EraFourExtremis.zForTests(p, 2);
		after(h, p, 25, () -> h.assertTrue(lost(m) >= 24f && lost(m) < 40f, "one rocket: " + lost(m)));
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void theBurstRunsThroughAnEnemy(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob m = mob(h, p.position().add(0, 0, 2.5));
		tap(p, AbilitySlot.SLOT_3, false);
		after(h, p, 20, () -> h.assertTrue(near(lost(m), EraFourExtremis.BURST_DAMAGE), "24: " + lost(m)));
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void theMachPunchLandsOnce(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob m = mob(h, p.position().add(0, 0, 4));
		m.setNoAi(false);
		tap(p, AbilitySlot.SLOT_3, true);
		after(h, p, 45, () -> h.assertTrue(near(lost(m), EraFourExtremis.PUNCH_DAMAGE), "55: " + lost(m)));
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void theChokedCanNotAttackAndDoNotDie(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob m = mob(h, p.position().add(0, 0, 4));
		m.setHealth(1.5f);
		h.assertTrue(hit(p, p.damageSources().mobAttack(m), 40f) > 0f, "it could hit him");
		EraFourExtremis.sprites(p);
		after(h, p, 30, () -> {
			h.assertTrue(EraFourExtremis.choked(m) && m.isAlive(), "choking, alive: " + m.getHealth());
			h.assertTrue(hit(p, p.damageSources().mobAttack(m), 40f) == 0f, "and harmless");
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void theFullFormReachesAllAround(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob a = mob(h, p.position().add(0, 0, 4)), b = mob(h, p.position().add(-2, 0, -0.8));
		tap(p, AbilitySlot.SLOT_6, true);
		after(h, p, 30, () -> h.assertTrue(near(lost(a), EraFourExtremis.NOVA_DAMAGE) && near(lost(b), EraFourExtremis.NOVA_DAMAGE), "44 each: " + lost(a) + " " + lost(b)));
	}

	// ------------------------------------------------------------------ text

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyMoveHasItsWords(GameTestHelper h) {
		Language lang = Language.getInstance();
		for (String id : new String[] { EraFourExtremis.BLADE_ID, EraFourExtremis.SONIC_ID, EraFourExtremis.BOMBS_ID, EraFourExtremis.BURST_ID,
				EraFourExtremis.PUNCH_ID, EraFourExtremis.C_ID, EraFourExtremis.OVERLOAD_ID, EraFourExtremis.NOVA_ID }) {
			h.assertTrue(lang.has("hud.projecthero.ironman.comic." + id) && lang.has("projecthero.guide.iron_man.comic." + id), "missing text " + id);
		}
		h.assertTrue(lang.has("projecthero.ironman_page.move.mark_16_sentry.desc"), "its Sentry Mode");
		h.succeed();
	}
}
