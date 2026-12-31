package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManPassives;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.ArmourySpec;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.extremis.Extremis;
import com.projecthero.mod.ironman.extremis.ExtremisCall;
import com.projecthero.mod.ironman.extremis.Undersheath;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraFour;

import com.projecthero.mod.ironman.suit.SuitMenuOrders;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;

/** v0.18.11: the Extremis virus -- N for the inner suit, then H for its armour, the menu to send it back, and Armour Split. */
public class IronManExtremisCallGameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
	private static final String SUIT = EraFour.EXTREMIS;

	private static ServerPlayer tony(GameTestHelper h, boolean virus) {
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
		BlockPos at = h.absolutePos(new BlockPos(3, 2, 3));
		p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
		p.setOnGround(true);
		BlackPantherGameTests.noSpawnProtection(p);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
		p.setHealth(200f);
		if (virus) {
			Extremis.give(p);
		}
		return p;
	}

	private static void wear(ServerPlayer p) {
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(SUIT, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, SUIT);
		IronManEnergy.setIntegrity(p, SUIT, IronManEnergy.maxIntegrity(SUIT));
		IronManEnergy.setEnergy(p, SUIT, IronManEnergy.capacity(SUIT));
	}

	private static List<? extends IronManSentryEntity> suits(ServerPlayer p) {
		return p.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class), s -> s.isOwner(p) && !s.isRemoved());
	}

	private static int pieces(ServerPlayer p) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			n += p.getInventory().getItem(i).getItem() instanceof IronManArmorItem ? p.getInventory().getItem(i).getCount() : 0;
		}
		return n + suits(p).stream().mapToInt(IronManSentryEntity::pieceCount).sum();
	}

	private static void n(ServerPlayer p, boolean pressed) {
		AbilityRouter.handleInput(p, AbilitySlot.SLOT_8.number(), pressed);
	}

	private static void tapN(ServerPlayer p) {
		n(p, true);
		n(p, false);
	}

	private static void done(GameTestHelper h, ServerPlayer p) {
		suits(p).forEach(net.minecraft.world.entity.Entity::discard);
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void nDoesNothingWithoutTheVirus(GameTestHelper h) {
		ServerPlayer p = tony(h, false);
		tapN(p);
		h.assertFalse(Undersheath.out(p), "nothing in his bones");
		h.assertFalse(Undersheath.key(p, AbilitySlot.SLOT_1, true), "R is nobody's");
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void aTapBringsTheInnerSuitOutAndBackIn(GameTestHelper h) {
		ServerPlayer p = tony(h, true);
		double bare = p.getAttributeValue(Attributes.ARMOR);
		tapN(p);
		h.assertTrue(Undersheath.out(p) && !Undersheath.on(p), "on its way out");
		h.runAfterDelay(Undersheath.OUT_TICKS + 4, () -> {
			IronManPassives.tick(p);
			h.assertTrue(Undersheath.on(p), "all over him");
			h.assertTrue(Math.abs(p.getAttributeValue(Attributes.ARMOR) - bare - Undersheath.ARMOUR) < 0.01, "it protects: " + p.getAttributeValue(Attributes.ARMOR));
			h.assertTrue(p.hasEffect(MobEffects.DAMAGE_RESISTANCE) && p.getEffect(MobEffects.DAMAGE_RESISTANCE).getAmplifier() == Undersheath.RESISTANCE - 1, "Resistance I");
			h.assertTrue(pieces(p) == 0 && !IronManArmor.wearingAnyIronMan(p), "never an item");
			tapN(p);
		});
		h.runAfterDelay(Undersheath.OUT_TICKS + Undersheath.IN_TICKS + 12, () -> {
			IronManPassives.tick(p);
			h.assertTrue(!Undersheath.out(p) && Undersheath.progress(p, 0f) == 0f, "back in his bones");
			h.assertTrue(Math.abs(p.getAttributeValue(Attributes.ARMOR) - bare) < 0.01 && !p.hasEffect(MobEffects.DAMAGE_RESISTANCE), "and so is what it gave");
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void theInnerSuitShootsAndDashes(GameTestHelper h) {
		ServerPlayer p = tony(h, true);
		Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 2, 6));
		Undersheath.set(p, true);
		h.runAfterDelay(Undersheath.OUT_TICKS + 2, () -> {
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, z.getEyePosition());
			float was = z.getHealth();
			AbilityRouter.handleInput(p, 1, true);
			AbilityRouter.handleInput(p, 1, false);
			h.assertTrue(z.getHealth() < was, "a weak repulsor");
			AbilityRouter.handleInput(p, 3, true);
			h.assertTrue(p.getDeltaMovement().horizontalDistance() > 1.5, "a repulsor dash: " + p.getDeltaMovement());
			h.assertTrue(TonyStark.abilityCooldownRemaining(p, SUIT, Undersheath.DASH_KEY) > 0, "with its own cooldown");
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void anEmpPullsTheInnerSuitInAndCutsTheCall(GameTestHelper h) {
		ServerPlayer p = tony(h, true);
		Undersheath.set(p, true);
		h.runAfterDelay(30, () -> {
			Extremis.emp(p);
			h.assertFalse(ExtremisCall.tapH(p) || ExtremisCall.summon(p), "no call");
			ExtremisCall.tap(p);
		});
		h.runAfterDelay(60, () -> {
			h.assertFalse(Undersheath.out(p), "in, and it stays in");
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
	public void nThenHBringsTheStandingArmourAndTheMenuSendsItBack(GameTestHelper h) {
		ServerPlayer p = tony(h, true);
		wear(p);
		IronManSentryEntity s = IronManSentryEntity.deploy(p);
		h.assertTrue(s != null, "it stands");
		net.minecraft.world.phys.Vec3[] spot = new net.minecraft.world.phys.Vec3[1];
		boolean[] step = new boolean[3];
		h.onEachTick(() -> {
			if (!step[0] && h.getTick() > 60) {
				step[0] = true;
				spot[0] = s.position();
				BlockPos away = h.absolutePos(new BlockPos(5, 2, 5));
				p.moveTo(away.getX() + 0.5, away.getY(), away.getZ() + 0.5, 0f, 0f);
				h.assertFalse(ExtremisCall.ownsH(p), "with the inner suit in, H is not its own");
				tapN(p);
				EraThreeTestKit.tapH(p, false);
				h.assertTrue(com.projecthero.mod.ironman.suit.MicroRepeaterCall.active(p), "N, then H: it comes, in its parts");
			}
			if (step[0] && !step[1] && IronManArmor.wearingFullSuit(p, SUIT) && IronManSentryEntity.canLeave(p)) {
				step[1] = true;
				h.assertTrue(Undersheath.out(p), "the inner suit came first");
				h.assertTrue(pieces(p) == 4, "four pieces, not one more: " + pieces(p));
				SuitMenuOrders.one(p, SUIT, false);
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(step[1], "not on him yet");
			h.assertFalse(IronManArmor.wearingAnyIronMan(p), "off him");
			h.assertTrue(suits(p).size() == 1 && suits(p).get(0).phase() == IronManSentryEntity.PHASE_IDLE && suits(p).get(0).position().distanceTo(spot[0]) < 1.5, "back where it stood");
			h.assertTrue(Undersheath.out(p) && pieces(p) == 4, "the inner suit stays");
			suits(p).forEach(net.minecraft.world.entity.Entity::discard);
			h.getLevel().getServer().getPlayerList().remove(p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void hPutsACarriedArmourOnAndTheMenuPutsItAway(GameTestHelper h) {
		ServerPlayer p = tony(h, true);
		for (ArmorItem.Type t : TYPES) {
			p.getInventory().add(new ItemStack(IronManItems.armor(SUIT, t)));
		}
		tapN(p);
		EraThreeTestKit.tapH(p, false);
		boolean[] step = new boolean[1];
		h.onEachTick(() -> {
			if (!step[0] && IronManArmor.wearingFullSuit(p, SUIT) && IronManSentryEntity.canLeave(p)) {
				step[0] = true;
				SuitMenuOrders.one(p, SUIT, false);
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(step[0], "on first: " + IronManArmor.wornSuitId(p) + " moving " + com.projecthero.mod.ironman.suit.IronManSuitUpManager.inTransition(p));
			h.assertTrue(!IronManArmor.wearingAnyIronMan(p) && pieces(p) == 4 && suits(p).isEmpty(), "back in the pack: " + pieces(p) + " standing " + suits(p).size());
			h.getLevel().getServer().getPlayerList().remove(p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void armourSplitStepsOffAndComesBack(GameTestHelper h) {
		ServerPlayer p = tony(h, true);
		wear(p);
		IronManArmoury.selectWeapon(p, ArmourySpec.W_X_SPLIT);
		AbilityRouter.handleInput(p, 5, true);
		AbilityRouter.handleInput(p, 5, false);
		h.assertTrue(ExtremisCall.isSplit(p) && !IronManArmor.wearingAnyIronMan(p) && Undersheath.out(p), "off him, the inner suit out");
		h.assertTrue(suits(p).size() == 1 && pieces(p) == 4, "one suit beside him");
		h.assertTrue(TonyStark.abilityCooldownRemaining(p, SUIT, ArmourySpec.W_X_SPLIT) > 0, "with its cooldown");
		h.runAfterDelay(60, () -> {
			h.assertTrue(suits(p).get(0).mode() == IronManSentryEntity.DEFENSIVE, "it fights beside him");
			EraThreeTestKit.tapH(p, false); // called back early
		});
		h.succeedWhen(() -> {
			h.assertTrue(h.getTick() > 70 && IronManArmor.wearingFullSuit(p, SUIT) && pieces(p) == 4 && !ExtremisCall.isSplit(p), "on again");
			h.getLevel().getServer().getPlayerList().remove(p);
		});
	}

	/** v0.18.11: the Mk XVIII drives the virus out; whatever the Mk XVI is in the middle of, all four pieces of it stay his. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void theVirusGoneInASplitLeavesTheArmourStanding(GameTestHelper h) {
		ServerPlayer p = tony(h, true);
		wear(p);
		h.assertTrue(ExtremisCall.split(p), "off him");
		h.runAfterDelay(20, () -> Extremis.remove(p));
		h.succeedWhen(() -> {
			h.assertTrue(h.getTick() > 60 && !ExtremisCall.isSplit(p) && !Undersheath.out(p), "over");
			h.assertTrue(suits(p).size() == 1 && pieces(p) == 4, "it stands there whole: " + pieces(p));
			suits(p).forEach(net.minecraft.world.entity.Entity::discard);
			h.getLevel().getServer().getPlayerList().remove(p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void theVirusGoneWhileItGoesHomeLosesNothing(GameTestHelper h) {
		ServerPlayer p = tony(h, true);
		wear(p);
		h.runAfterDelay(20, () -> SuitMenuOrders.one(p, SUIT, false));
		h.runAfterDelay(30, () -> Extremis.remove(p));
		h.succeedWhen(() -> {
			h.assertTrue(h.getTick() > 60 && !IronManArmor.wearingAnyIronMan(p), "off him");
			h.assertTrue(pieces(p) == 4, "all four are his: " + pieces(p));
			suits(p).forEach(net.minecraft.world.entity.Entity::discard);
			h.getLevel().getServer().getPlayerList().remove(p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void armourSplitNeedsTheVirus(GameTestHelper h) {
		ServerPlayer p = tony(h, false);
		wear(p);
		IronManArmoury.selectWeapon(p, ArmourySpec.W_X_SPLIT);
		AbilityRouter.handleInput(p, 5, true);
		h.assertTrue(IronManArmor.wearingFullSuit(p, SUIT) && suits(p).isEmpty(), "it stays on");
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theInnerSuitIsSaved(GameTestHelper h) {
		Undersheath.State s = new Undersheath.State(true, 1234L, 24);
		var tag = Undersheath.State.CODEC.encodeStart(NbtOps.INSTANCE, s).getOrThrow();
		h.assertTrue(s.equals(Undersheath.State.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow()), "the same again");
		h.succeed();
	}

	/** Out of a chest, and into the same chest again. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void itComesOutOfAChestAndGoesBackIntoIt(GameTestHelper h) {
		ServerPlayer p = tony(h, true);
		BlockPos at = h.absolutePos(new BlockPos(6, 2, 6));
		h.getLevel().setBlockAndUpdate(at, Blocks.CHEST.defaultBlockState());
		for (ArmorItem.Type t : TYPES) {
			ItemStack s = new ItemStack(IronManItems.armor(SUIT, t));
			IronManEnergy.stampStack(s, IronManEnergy.capacity(SUIT), IronManEnergy.maxIntegrity(SUIT));
			com.projecthero.mod.ironman.storage.StorageCall.giveBack(h.getLevel(), at, p.getUUID(), s);
		}
		h.assertTrue(com.projecthero.mod.ironman.storage.StorageCall.has(p, SUIT), "it lies in the chest");
		tapN(p);
		EraThreeTestKit.tapH(p, false);
		h.assertTrue(com.projecthero.mod.ironman.storage.StorageCall.leaving(p, SUIT), "N, then H gets it out");
		int[] step = { 0 };
		h.onEachTick(() -> {
			if (p.isRemoved()) {
				return;
			}
			p.setOnGround(true);
			Extremis.tick(p);
			if (step[0] == 0 && IronManArmor.wearingFullSuit(p, SUIT) && !com.projecthero.mod.ironman.suit.IronManSuitUpManager.inTransition(p)) {
				step[0] = 1;
				SuitMenuOrders.one(p, SUIT, false);
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(step[0] == 1, "worn first: " + IronManArmor.wornSuitId(p) + " standing " + suits(p).size() + (suits(p).isEmpty() ? "" : " phase " + suits(p).get(0).phase() + " at " + suits(p).get(0).position().distanceTo(p.position())));
			h.assertTrue(com.projecthero.mod.ironman.storage.StorageCall.has(p, SUIT) && !IronManArmor.wearingAnyIronMan(p), "back in its chest");
			h.assertTrue(p.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class), s -> s.isOwner(p) && !s.isRemoved()).isEmpty(), "and nowhere else");
			h.getLevel().getServer().getPlayerList().remove(p);
		});
	}
}
