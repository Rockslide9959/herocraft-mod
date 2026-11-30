package com.projecthero.mod.gametest;

import com.mojang.serialization.JsonOps;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.item.SuitcaseContents;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/** v0.15.6: numbered Iron Man item ids (+ old ids still load), repulsor cooldowns, the Mark 5 Suitcase tab. */
public class IronManV0156GameTests implements FabricGameTest {
	private static final ArmorItem.Type[] TYPES = {
			ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };

	@GameTest(template = EMPTY_STRUCTURE)
	public void armourItemIdsUseTheMarkNumber(GameTestHelper h) {
		String[][] ids = { { "mark_iii", "mark_3" }, { "mark_v", "mark_5" }, { "mark_vii", "mark_7" }, { "mark_1", "mark_1" } };
		for (String[] pair : ids) {
			for (ArmorItem.Type t : TYPES) {
				var item = IronManItems.armor(pair[0], t);
				String want = "iron_man_" + pair[1] + "_" + t.getName();
				h.assertTrue(BuiltInRegistries.ITEM.getKey(item).getPath().equals(want), pair[0] + " " + t.getName() + " is " + want
						+ ", got " + BuiltInRegistries.ITEM.getKey(item));
			}
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void oldRomanNumeralIdsStillLoad(GameTestHelper h) {
		var legs = IronManItems.armor("mark_vii", ArmorItem.Type.LEGGINGS);
		h.assertTrue(BuiltInRegistries.ITEM.get(ProjectHeroMod.id("iron_man_mark_vii_leggings")) == legs, "old id -> the Mark 7 leggings");
		h.assertTrue(BuiltInRegistries.ITEM.get(ProjectHeroMod.id("iron_man_mark_iii_helmet")) == IronManItems.armor("mark_iii",
				ArmorItem.Type.HELMET), "old Mark III id");
		h.assertTrue(BuiltInRegistries.ITEM.get(ProjectHeroMod.id("iron_man_mark_v_boots")) == IronManItems.armor("mark_v",
				ArmorItem.Type.BOOTS), "old Mark V id");
		// a stack saved before the rename (old id in its data) decodes as the renamed item
		var json = com.google.gson.JsonParser.parseString("{\"id\":\"projecthero:iron_man_mark_vii_leggings\",\"count\":1}");
		ItemStack old = ItemStack.CODEC.parse(h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE), json)
				.result().orElse(ItemStack.EMPTY);
		h.assertTrue(old.is(legs), "a saved old-id stack loads as the Mark 7 leggings, got " + old);
		h.assertTrue(BuiltInRegistries.ITEM.get(ProjectHeroMod.id("iron_man_mark_ix_helmet")) != legs, "unknown ids are untouched");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void repulsorCooldowns(GameTestHelper h) {
		// v0.16.1 comic rework
		h.assertTrue(IronManSuits.MARK_2.repulsorTapCooldownTicks() == 16, "Mark 2 tap: 0.8 s");
		h.assertTrue(IronManSuits.MARK_4.repulsorTapCooldownTicks() == 10, "Mark 4 tap: 0.5 s");
		h.assertTrue(IronManSuits.MARK_VII.repulsorTapCooldownTicks() == 10, "Mark 7 tap: 0.5 s");
		h.succeed();
	}

}
