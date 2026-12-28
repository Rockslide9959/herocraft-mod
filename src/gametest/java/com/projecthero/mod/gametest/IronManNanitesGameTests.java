package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.era1.ArmourySpec;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;
import com.projecthero.mod.ironman.entity.SentrySend;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.nanite.EraFourUnit;
import com.projecthero.mod.ironman.nanite.Nanites;
import com.projecthero.mod.ironman.suit.EraFour;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.suit.MicroRepeaterCall;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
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

/** v0.18.11 Era IV: the nanites (pool, borrowing, the 80% shrug, running empty, refilling) and the chest unit, on the Mk XVII. */
public class IronManNanitesGameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final String SUIT = EraFour.BLEEDING_EDGE;
	private static final float HP = 400f, MAX = 1200f;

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
		nanites(p, MAX);
		IronManEnergy.setEnergy(p, SUIT, IronManEnergy.capacity(SUIT));
		return p;
	}

	private static void nanites(ServerPlayer p, float n) {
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

	private static int worn(ServerPlayer p) {
		int n = 0;
		for (EquipmentSlot s : SLOTS) {
			n += p.getItemBySlot(s).isEmpty() ? 0 : 1;
		}
		return n;
	}

	// ------------------------------------------------------------------ hits

	@GameTest(template = EMPTY_STRUCTURE)
	public void whatItStopsCostsNanites(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob m = mob(h, p.position().add(0, 0, 3));
		IronManEraOneArmourGameTests.armour(p);
		float[] raws = { 24f, 40f, 100f }, lands = { 4.224f, 9.6f, 33.6f };
		for (int i = 0; i < raws.length; i++) {
			nanites(p, MAX);
			float took = hit(p, p.damageSources().mobAttack(m), raws[i]);
			h.assertTrue(Math.abs(took - lands[i]) < 0.05f, raws[i] + ": took " + took);
			h.assertTrue(near(MAX - left(p), (raws[i] - took) / EraFour.def(SUIT).stoppedPerNanite()), raws[i] + " cost " + (MAX - left(p)) + " nanites");
		}
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void bareLimbsStopLessAndAnEmptySuitNothing(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob m = mob(h, p.position().add(0, 0, 3));
		DamageSource pierce = p.damageSources().sonicBoom(m);
		nanites(p, MAX * 0.29f);
		IronManEraOneArmourGameTests.armour(p);
		h.assertTrue(Nanites.stage(p, SUIT) == Nanites.STRIPPED, "bare under 30%");
		h.assertTrue(p.getAttributeValue(Attributes.ARMOR) == 11.0, "the legs' and feet's armour is gone: " + p.getAttributeValue(Attributes.ARMOR));
		float took = hit(p, pierce, 40f);
		h.assertTrue(Math.abs(took - 24f) < 0.05f, "bare: Resistance II, took " + took);
		nanites(p, 0f);
		IronManEraOneArmourGameTests.armour(p);
		h.assertTrue(p.getAttributeValue(Attributes.ARMOR) == 0.0 && p.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE) == null, "empty: neither");
		took = hit(p, pierce, 40f);
		h.assertTrue(Math.abs(took - 40f) < 0.05f, "empty: nothing, took " + took);
		h.assertTrue(worn(p) == 4, "an empty suit stays on");
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aHitCanNotTakeMoreNanitesThanThereAre(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Mob m = mob(h, p.position().add(0, 0, 3));
		nanites(p, 5f);
		IronManEraOneArmourGameTests.armour(p);
		hit(p, p.damageSources().mobAttack(m), 100f);
		h.assertTrue(left(p) == 0f && worn(p) == 4, "down to nothing, never below, still worn: " + left(p));
		done(h, p);
	}

	// ------------------------------------------------------------------ the pool

	@GameTest(template = EMPTY_STRUCTURE)
	public void borrowedNanitesComeBackAndLostOnesDoNot(GameTestHelper h) {
		ServerPlayer p = suited(h);
		Nanites.borrow(p, "test", 150f);
		h.assertTrue(left(p) == MAX && Nanites.free(p, SUIT) == MAX - 150f, "borrowed is still the suit's");
		h.assertTrue(near(Nanites.borrowedShare(TonyStark.state(p), SUIT) * MAX, 150f), "the HUD is told");
		Nanites.loseFrom(p, "test", 60f);
		h.assertTrue(left(p) == MAX - 60f && Nanites.borrowed(p) == 90f, "60 destroyed");
		Nanites.giveBack(p, "test");
		h.assertTrue(left(p) == MAX - 60f && Nanites.free(p, SUIT) == MAX - 60f, "the rest comes back");
		h.assertTrue(Nanites.borrowedShare(TonyStark.state(p), SUIT) == 0f, "and the HUD is told");
		nanites(p, 500f);
		h.assertFalse(Nanites.can(p, 10f, true), "under 60% nothing big forms");
		h.assertTrue(Nanites.can(p, 10f, false), "small things do");
		h.assertFalse(Nanites.can(p, 500f, false), "never the last nanite");
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aCanisterFillsIt(GameTestHelper h) {
		ServerPlayer p = suited(h);
		nanites(p, 500f);
		IronManIntegrity.markCombat(p);
		Nanites.second(p, SUIT);
		h.assertTrue(near(left(p), 500f - EraFour.def(SUIT).leak()), "it wastes none: " + left(p));
		p.getInventory().setItem(p.getInventory().selected, new ItemStack(IronManItems.NANITE_CANISTER, 2));
		p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
		h.assertTrue(left(p) == MAX && p.getMainHandItem().getCount() == 1, "a canister fills it: " + left(p));
		p.getCooldowns().removeCooldown(IronManItems.NANITE_CANISTER);
		p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
		h.assertTrue(p.getMainHandItem().getCount() == 1, "a full suit wastes none");
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void anEmptySuitKeepsOneRepulsorHand(GameTestHelper h) {
		ServerPlayer p = suited(h);
		nanites(p, 0f);
		Mob m = mob(h, p.position().add(0, 0, 3));
		tap(p, AbilitySlot.SLOT_2, false);
		h.assertTrue(lost(m) == 0f, "no hammers");
		tap(p, AbilitySlot.SLOT_1, false);
		h.runAfterDelay(8, () -> {
			h.assertTrue(near(lost(m), 24f), "the repulsor still fires: " + lost(m));
			done(h, p);
		});
	}

	// ------------------------------------------------------------------ the chest unit

	/** Each suit takes its own time, the same both ways, twice as fast in a fight; viewers are told whose suit it is and when it is over. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void everySuitHasItsOwnSpeed(GameTestHelper h) {
		ServerPlayer p = suited(h);
		float[] secs = { 2.5f, 2.0f, 1.5f, 1.0f };
		String[] suits = { "mark_17", "mark_18", "mark_19", "mark_20" };
		for (int i = 0; i < 4; i++) {
			h.assertTrue(EraFourUnit.ticks(p, suits[i]) == Math.round(secs[i] * 20), suits[i] + " takes " + EraFourUnit.ticks(p, suits[i]));
		}
		h.assertTrue(EraFourUnit.fold(p), "folding");
		EraFourUnit.Clip c = EraFourUnit.clip(p);
		h.assertTrue(c.running() && !c.folded() && c.dir() < 0 && c.ticks() == 50 && c.suit().equals("mark_17"), "the viewers' clip: " + c);
		p.setAttached(com.projecthero.mod.attachment.ModAttachments.ERA_FOUR_CLIP, new EraFourUnit.Clip(c.suit(), c.dir(), c.start() - 50, c.ticks(), false));
		EraFourUnit.tick(p);
		c = EraFourUnit.clip(p);
		h.assertTrue(EraFourUnit.has(p) && !c.running() && c.folded() && c.dir() < 0, "in the unit, its light still fading: " + c);
		p.setAttached(com.projecthero.mod.attachment.ModAttachments.ERA_FOUR_CLIP, new EraFourUnit.Clip(c.suit(), c.dir(), c.start() - 5, c.ticks(), true));
		EraFourUnit.tick(p);
		c = EraFourUnit.clip(p);
		h.assertTrue(c.dir() == 0 && c.folded() && c.suit().equals("mark_17"), "only the unit: " + c);
		p.fallDistance = 6f;
		h.assertTrue(EraFourUnit.ticks(p, "mark_17") == 25, "falling: twice as fast");
		p.fallDistance = 0f;
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 260)
	public void theSuitFoldsIntoTheUnitAndGrowsBack(GameTestHelper h) {
		ServerPlayer p = suited(h);
		nanites(p, 700f);
		h.assertTrue(EraFourUnit.fold(p) && worn(p) == 4, "folding: still worn until the end");
		h.succeedWhen(() -> {
			if (EraFourUnit.has(p) && !p.getTags().contains("folded")) {
				h.assertTrue(worn(p) == 0 && EraFourUnit.pieces(p).size() == 4, "all four are in the unit");
				p.addTag("folded");
				h.assertTrue(EraFourUnit.unfold(p), "H again");
				h.assertTrue(worn(p) == 4 && !EraFourUnit.has(p), "all four are worn from the first tick");
				h.assertTrue(left(p) >= 699f && left(p) <= 720f, "with its nanites: " + left(p));
			}
			h.assertTrue(p.getTags().contains("folded") && !EraFourUnit.running(p), "grown back");
			h.getLevel().getServer().getPlayerList().remove(p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void deathDropsTheFoldedSuitOnce(GameTestHelper h) {
		ServerPlayer p = suited(h);
		var in = new java.util.ArrayList<ItemStack>();
		for (EquipmentSlot s : SLOTS) {
			in.add(p.getItemBySlot(s).copy());
			p.setItemSlot(s, ItemStack.EMPTY);
		}
		p.setAttached(ModAttachments.ERA_FOUR_UNIT, java.util.List.copyOf(in));
		EraFourUnit.onDeath(p);
		EraFourUnit.onDeath(p);
		int items = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(4),
				e -> e.getItem().getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem a && SUIT.equals(a.suitId())).size();
		boolean keep = p.level().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY);
		h.assertTrue(keep ? items == 0 && EraFourUnit.has(p) : items == 4 && !EraFourUnit.has(p), "four pieces, once: " + items);
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void itHasNoSentryMode(GameTestHelper h) {
		ServerPlayer p = suited(h);
		h.assertFalse(SentrySend.kind(SUIT) || MicroRepeaterCall.callable(SUIT), "not sent, not called in pieces");
		h.assertTrue(com.projecthero.mod.ironman.entity.IronManSentryEntity.deploy(p) == null && worn(p) == 4, "nor left standing");
		done(h, p);
	}

	// ------------------------------------------------------------------ the shield

	@GameTest(template = EMPTY_STRUCTURE)
	public void theShieldIsMadeOfNanites(GameTestHelper h) {
		ServerPlayer p = suited(h);
		h.assertTrue(IronManArmoury.selectWeapon(p, ArmourySpec.W_SHIELD), "on the wheel");
		Mob m = mob(h, p.position().add(0, 0, 3));
		tap(p, AbilitySlot.SLOT_5, false);
		h.assertTrue(near(Nanites.borrowed(p), 200f), "200 are out in it: " + Nanites.borrowed(p));
		float took = hit(p, p.damageSources().mobAttack(m), 40f);
		h.assertTrue(took == 0f, "it stops the hit: " + took);
		h.assertTrue(near(left(p), MAX - 20f), "one nanite for 2 damage: " + left(p));
		hit(p, p.damageSources().mobAttack(m), 400f);
		h.assertTrue(Nanites.borrowed(p) == 0f && near(left(p), MAX - 100f), "broken: half of it is lost, the rest comes back: " + left(p));
		done(h, p);
	}

	// ------------------------------------------------------------------ text

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyMoveHasItsWords(GameTestHelper h) {
		Language lang = Language.getInstance();
		for (String id : EraFour.SUITS) {
			h.assertTrue(IronManSuits.byId(id) != null && IronManComicKit.kit(id) != null, id + " is a suit with a kit");
			for (String k : new String[] { "projecthero.ironman.suit." + id + ".name", "projecthero.ironman.suit." + id + ".comic",
					"projecthero.jei.ironman_" + id, "projecthero.guide.iron_man.step." + id, "projecthero.guide.iron_man." + id,
					"projecthero.ironman_page." + id + ".lore", "projecthero.ironman_page." + id + ".obtain" }) {
				h.assertTrue(lang.has(k), "missing text " + k);
			}
		}
		for (String id : EraFour.SUITS) {
			for (String w : ArmourySpec.of(id).weapons()) {
				h.assertTrue(lang.has("hud.projecthero.ironman.comic." + w) && lang.has("hud.projecthero.ironman.armoury.tag." + w), "missing text " + w);
			}
		}
		h.succeed();
	}
}
