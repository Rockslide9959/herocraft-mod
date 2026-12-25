package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraThree;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** v0.18.11 (user): the new Era III line-up, and the removed Leviathan in an old world giving its materials back. */
public class IronManLineUpGameTests implements FabricGameTest {
	private static ItemStack old(int i) {
		return new ItemStack(IronManItems.retiredLeviathanItems().get(i));
	}

	private static int count(ServerPlayer p, net.minecraft.world.item.Item item) {
		return p.getInventory().countItem(item);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void fourSuitsInOrder(GameTestHelper h) {
		h.assertTrue(EraThree.SUITS.subList(0, 4).equals(java.util.List.of("mark_11", "mark_12", "mark_14", "mark_15")) && !EraThree.is("mark_13"), "" + EraThree.SUITS);
		h.assertTrue(EraThree.def(EraThree.STARBOUND).mark() == 13 && EraThree.def(EraThree.LEGION).mark() == 14, "shown as Mk XIII and Mk XIV");
		h.assertTrue("mark_12".equals(IronManItems.prerequisiteSuit("mark_14")) && "mark_14".equals(IronManItems.prerequisiteSuit("mark_15")), "Wraith, Starbound, Legion");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void oldLeviathanPiecesTurnIntoTheirMaterials(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		for (var slot : IronManSentryEntity.SLOTS) {
			p.setItemSlot(slot, ItemStack.EMPTY);
		}
		p.getInventory().clearContent();
		p.setItemSlot(EquipmentSlot.CHEST, old(1));
		p.getInventory().items.set(4, old(0));
		p.getInventory().items.set(5, old(4));
		p.getInventory().tick();
		h.assertTrue(p.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "the worn one too");
		h.assertTrue(count(p, IronManItems.TITANIUM_GOLD_PLATE) == 25 && count(p, IronManItems.ARC_REACTOR_MK3) == 1 && count(p, IronManItems.AI_CORE) == 1
				&& count(p, IronManItems.PRESSURE_HULL) == 3 && count(p, IronManItems.BLANK_BLUEPRINT) == 1, "what they were built from");
		p.getInventory().tick();
		h.assertTrue(count(p, IronManItems.TITANIUM_GOLD_PLATE) == 25, "once");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void aParkedLeviathanFromAnOldWorldDoesToo(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		CompoundTag tag = s.saveWithoutId(new CompoundTag());
		s.discard();
		tag.remove("UUID");
		tag.putString("Suit", "mark_13");
		for (int i = 0; i < 4; i++) {
			tag.put("Piece" + i, old(i).save(h.getLevel().registryAccess()));
		}
		IronManSentryEntity was = new IronManSentryEntity(IronManEntityTypes.SENTRY, h.getLevel());
		was.load(tag);
		h.getLevel().addFreshEntity(was);
		h.succeedWhen(() -> {
			h.assertTrue(was.isRemoved(), "gone");
			int here = count(p, IronManItems.TITANIUM_GOLD_PLATE);
			for (var e : h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, was.getBoundingBox().inflate(4))) {
				here += e.getItem().is(IronManItems.TITANIUM_GOLD_PLATE) ? e.getItem().getCount() : 0;
			}
			h.assertTrue(here == 44, "44 plates back (" + here + ")");
			h.assertFalse(IronManArmor.wearingAnyIronMan(p), "nothing on them");
			leave(h, p);
		});
	}
}
