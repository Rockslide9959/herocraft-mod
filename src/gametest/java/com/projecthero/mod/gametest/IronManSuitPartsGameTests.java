package com.projecthero.mod.gametest;

import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.EraFourExtremis;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.extremis.Extremis;
import com.projecthero.mod.ironman.extremis.ExtremisCall;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraFour;
import com.projecthero.mod.ironman.suit.MicroRepeaterCall;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part;
import com.projecthero.mod.ironman.suit.SuitParts;
import com.projecthero.mod.ironman.suit.SuitParts.Need;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** v0.18.11: a suit that comes in parts works part by part, breaks up before it leaves, and catches its wearer in the air. */
public class IronManSuitPartsGameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
	private static final String SUIT = EraFour.EXTREMIS;

	private static ServerPlayer tony(GameTestHelper h) {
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
		Extremis.give(p);
		return p;
	}

	private static void wear(ServerPlayer p, int... which) {
		for (int i : which) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(SUIT, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, SUIT);
		IronManEnergy.setIntegrity(p, SUIT, IronManEnergy.maxIntegrity(SUIT));
		IronManEnergy.setEnergy(p, SUIT, IronManEnergy.capacity(SUIT));
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		p.serverLevel().getEntitiesOfClass(IronManSentryEntity.class, p.getBoundingBox().inflate(40), s -> s.isOwner(p)).forEach(net.minecraft.world.entity.Entity::discard);
		h.getLevel().getServer().getPlayerList().remove(p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void eachMoveNeedsOnlyItsOwnParts(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertTrue(SuitParts.jets(p) == null && SuitParts.suitId(p) == null, "nothing on, nothing works");
		wear(p, 3);
		h.assertTrue(SUIT.equals(SuitParts.jets(p)), "boots alone fly");
		h.assertTrue(SuitParts.can(p, SUIT, EraFourExtremis.BURST_ID), "and burst");
		h.assertFalse(SuitParts.has(p, SUIT, Need.HAND) || SuitParts.can(p, SUIT, EraFourExtremis.BLADE_ID), "no gauntlet, no blade");
		AbilityRouter.handleInput(p, 2, true);
		AbilityRouter.handleInput(p, 2, false);
		h.assertTrue(TonyStark.abilityReady(p, SUIT, EraFourExtremis.BLADE_ID), "and its key does nothing");
		p.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
		wear(p, 1);
		h.assertTrue(SuitParts.jets(p) == null, "no boots, no jets");
		h.assertTrue(SuitParts.can(p, SUIT, EraFourExtremis.BLADE_ID) && SuitParts.can(p, SUIT, EraFourExtremis.C_ID), "gauntlets and chest are on");
		h.assertFalse(SuitParts.can(p, SUIT, EraFourExtremis.NOVA_ID), "the big one takes the whole suit");
		AbilityRouter.handleInput(p, 2, true);
		AbilityRouter.handleInput(p, 2, false);
		h.assertFalse(TonyStark.abilityReady(p, SUIT, EraFourExtremis.BLADE_ID), "the blade came out");
		wear(p, 0, 2, 3);
		h.assertTrue(SuitParts.can(p, SUIT, EraFourExtremis.NOVA_ID), "whole");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void theVirusAlwaysRegenerates(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.succeedWhen(() -> {
			var r = p.getEffect(MobEffects.REGENERATION);
			h.assertTrue(r != null && r.getAmplifier() == 0, "Regeneration I");
			h.assertFalse(r.isVisible() || r.showIcon(), "without particles or an icon");
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void whatIsLeftOfTheArmourStaysWhereItStands(GameTestHelper h) {
		ServerPlayer p = tony(h);
		wear(p, 0, 1, 2, 3);
		IronManSentryEntity s = IronManSentryEntity.deploy(p);
		h.assertTrue(s != null, "it stands");
		boolean[] step = new boolean[3];
		net.minecraft.world.phys.Vec3[] stood = new net.minecraft.world.phys.Vec3[1];
		h.onEachTick(() -> {
			if (!step[0] && h.getTick() > 60) {
				step[0] = true;
				stood[0] = s.position().add(0, 1, 0);
				BlockPos away = h.absolutePos(new BlockPos(6, 2, 6));
				p.moveTo(away.getX() + 0.5, away.getY(), away.getZ() + 0.5, 0f, 0f);
				h.assertTrue(ExtremisCall.summon(p), "it comes");
			}
			var f = step[0] ? MicroRepeaterCall.flight(p) : null;
			if (f == null) {
				return;
			}
			step[1] = true;
			boolean held = false;
			for (Part q : MicroRepeaterSchedule.PARTS) {
				held |= f.held(q);
			}
			if (held) {
				h.assertTrue(s.isRemoved(), "never the whole suit and its pieces at once");
				for (Part q : MicroRepeaterSchedule.PARTS) {
					h.assertTrue(!f.held(q) || f.pos(q).distanceTo(stood[0]) < 1, q + " is still on the suit: " + f.pos(q).distanceTo(stood[0]));
				}
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(step[1], "it flew in parts");
			h.assertTrue(IronManArmor.wearingFullSuit(p, SUIT) && !MicroRepeaterCall.active(p), "and it is on");
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void oneBootAndOneGauntletCatchHim(GameTestHelper h) {
		ServerPlayer p = tony(h);
		wear(p, 0, 1, 2, 3);
		IronManSentryEntity.deploy(p);
		boolean[] step = new boolean[2];
		double floor = p.getY();
		p.setNoGravity(true);
		h.onEachTick(() -> {
			if (!step[0] && h.getTick() > 60) {
				step[0] = true;
				p.setOnGround(false);
				p.fallDistance = 8f;
				p.setPos(p.getX(), floor + 4.5, p.getZ());
				MicroRepeaterCall.forceSituation(p, MicroRepeaterSchedule.FALLING);
				h.assertTrue(ExtremisCall.summon(p), "it comes");
			}
			if (step[0] && !step[1]) {
				p.setOnGround(false);
				p.setPos(p.getX(), Math.max(floor + 3, p.getY() - 0.02), p.getZ());
				if (IronManFlight.isFlying(p)) {
					step[1] = true;
					h.assertTrue(MicroRepeaterCall.active(p) && !IronManArmor.wearingFullSuit(p, SUIT), "long before the whole suit is on");
					h.assertTrue(SUIT.equals(SuitParts.jets(p)), "on a boot and a gauntlet");
				}
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(step[1], "he never flew: called " + step[0] + ", on its way " + MicroRepeaterCall.active(p) + ", on him "
					+ (MicroRepeaterCall.state(p) == null ? IronManArmor.wornSuitId(p) : MicroRepeaterCall.state(p).landed().toString()) + ", jets " + SuitParts.jets(p) + ", up " + (p.getY() - floor));
			h.assertTrue(IronManArmor.wearingFullSuit(p, SUIT), "and the rest comes on in the air");
			MicroRepeaterCall.forceSituation(p, null);
			leave(h, p);
		});
	}
}
