package com.projecthero.mod.gametest;

import com.projecthero.mod.cosmetic.ArmourLook;
import com.projecthero.mod.cosmetic.CosmeticsMod;
import com.projecthero.mod.cosmetic.HeroTitles;
import com.projecthero.mod.space.mars.fighters.GladiatorGear;

import io.netty.buffer.Unpooled;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;

/** v0.18.8 (user): the comma menu's Armour look and Title picker -- the saved, synced settings behind them. */
public class CommaMenuCosmeticsGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		return p;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void armourLookMathAndLimits(GameTestHelper h) {
		ArmourLook look = ArmourLook.DEFAULT.withMaster(50).withPiece(0, 40);
		h.assertTrue(Math.abs(look.alpha(EquipmentSlot.HEAD) - 0.2f) < 1e-4, "helmet = 50% x 40%: " + look.alpha(EquipmentSlot.HEAD));
		h.assertTrue(Math.abs(look.alpha(EquipmentSlot.CHEST) - 0.5f) < 1e-4, "chest follows the master");
		h.assertTrue(look.alpha(EquipmentSlot.MAINHAND) == 1f, "hands are never touched");
		h.assertTrue(look.withOff(2, true).alpha(EquipmentSlot.LEGS) == 0f, "a piece's Off hides it");
		h.assertTrue(look.withOff(2, true).alpha(EquipmentSlot.FEET) > 0f, "and only it");
		ArmourLook allOff = look.withOff(ArmourLook.MASTER_BIT, true);
		for (EquipmentSlot s : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			h.assertTrue(allOff.alpha(s) == 0f, "master Off hides " + s);
		}
		ArmourLook wild = new ArmourLook(250, -4, 100, 100, 100, 0xFFFF);
		h.assertTrue(wild.master() == 100 && wild.head() == 0 && wild.offMask() == 0x1F, "a bad packet is clamped: " + wild);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void armourLookSyncsSavesAndSurvivesDeath(GameTestHelper h) {
		h.assertTrue(CosmeticsMod.ARMOUR_LOOK.isSynced(), "synced to clients (everyone tracking the player)");
		h.assertTrue(CosmeticsMod.ARMOUR_LOOK.isPersistent() && CosmeticsMod.ARMOUR_LOOK.copyOnDeath(), "saved, and copied on death");

		ArmourLook look = ArmourLook.DEFAULT.withMaster(60).withPiece(1, 30).withOff(3, true);
		// the wire format (the menu's packet and the attachment sync use the same codec)
		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
		ArmourLook.STREAM_CODEC.encode(buf, look);
		h.assertTrue(look.equals(ArmourLook.STREAM_CODEC.decode(buf)), "survives the network codec");

		ServerPlayer p = mock(h);
		CosmeticsMod.setLook(p, look);
		h.assertTrue(CosmeticsMod.look(p).equals(look), "stored on the player");
		CompoundTag tag = p.saveWithoutId(new CompoundTag());
		ServerPlayer fresh = mock(h);
		fresh.load(tag);
		h.assertTrue(CosmeticsMod.look(fresh).equals(look), "a save / load (relog) keeps it: " + CosmeticsMod.look(fresh));

		CosmeticsMod.setLook(p, ArmourLook.DEFAULT);
		h.assertFalse(p.hasAttached(CosmeticsMod.ARMOUR_LOOK), "back to normal stores nothing");
		p.discard();
		fresh.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void hiddenArmourStillProtects(GameTestHelper h) {
		ServerPlayer p = mock(h);
		ItemStack chest = new ItemStack(Items.DIAMOND_CHESTPLATE);
		chest.enchant(p.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION), 3);
		p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
		p.setItemSlot(EquipmentSlot.CHEST, chest);
		p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
		p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
		p.doTick(); // a mock player is never ticked by the server: tick once so the worn gear's armour attributes apply
		h.runAfterDelay(2, () -> {
			int armour = p.getArmorValue();
			double toughness = p.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
			int damage = p.getItemBySlot(EquipmentSlot.CHEST).getDamageValue();
			CosmeticsMod.setLook(p, ArmourLook.DEFAULT.withOff(ArmourLook.MASTER_BIT, true));
			h.runAfterDelay(2, () -> {
				p.doTick();
				h.assertTrue(p.getArmorValue() == armour && armour > 0, "armour points unchanged: " + p.getArmorValue() + " vs " + armour);
				h.assertTrue(p.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == toughness, "toughness unchanged");
				ItemStack worn = p.getItemBySlot(EquipmentSlot.CHEST);
				h.assertTrue(worn.isEnchanted() && worn.getDamageValue() == damage, "enchantments and durability unchanged");
				h.assertTrue(!worn.isEmpty() && worn.is(Items.DIAMOND_CHESTPLATE), "the armour is still worn");
				p.discard();
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void titlePickerAndChampionCommandShareOneSetting(GameTestHelper h) {
		ServerPlayer p = mock(h);
		h.assertTrue(HeroTitles.SELECTED.isSynced() && HeroTitles.SELECTED.isPersistent() && HeroTitles.SELECTED.copyOnDeath(),
				"the worn title is synced, saved and kept on death");
		h.assertFalse(HeroTitles.select(p, HeroTitles.ARES_CHAMPION.id()), "a locked title can't be picked");
		h.assertTrue(HeroTitles.selected(p).isEmpty(), "nothing worn");
		h.assertFalse(HeroTitles.select(p, "no_such_title"), "an unknown title can't be picked");

		p.setAttached(GladiatorGear.TITLE, false); // unlocked (won the Trials), not showing
		h.assertTrue(HeroTitles.select(p, HeroTitles.ARES_CHAMPION.id()), "the picker puts it on");
		h.assertTrue(HeroTitles.wearing(p, HeroTitles.ARES_CHAMPION), "worn");
		h.assertTrue(Boolean.TRUE.equals(p.getAttached(GladiatorGear.TITLE)), "the old flag follows");
		h.assertTrue(p.getDisplayName().getString().contains("Champion") || p.getDisplayName().getString().contains("ares_champion"),
				"on the name: " + p.getDisplayName().getString());

		p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), "champion");
		h.assertFalse(HeroTitles.wearing(p, HeroTitles.ARES_CHAMPION), "/champion takes it off");
		h.assertTrue(p.getAttached(HeroTitles.SELECTED).isEmpty(), "the picker shows None");
		h.assertFalse(p.getDisplayName().getString().contains("Champion"), "off the name");
		p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), "champion");
		h.assertTrue(HeroTitles.wearing(p, HeroTitles.ARES_CHAMPION), "and /champion puts it back on");

		h.assertTrue(HeroTitles.select(p, ""), "None");
		h.assertTrue(HeroTitles.selected(p).isEmpty() && Boolean.FALSE.equals(p.getAttached(GladiatorGear.TITLE)), "None everywhere");

		HeroTitles.select(p, HeroTitles.ARES_CHAMPION.id());
		CompoundTag tag = p.saveWithoutId(new CompoundTag());
		ServerPlayer fresh = mock(h);
		fresh.load(tag);
		h.assertTrue(HeroTitles.wearing(fresh, HeroTitles.ARES_CHAMPION), "a relog keeps the pick");

		// a save from before v0.18.8: only the old flag
		ServerPlayer old = mock(h);
		old.setAttached(GladiatorGear.TITLE, true);
		h.assertTrue(HeroTitles.wearing(old, HeroTitles.ARES_CHAMPION), "an old showing title reads as picked");
		old.setAttached(GladiatorGear.TITLE, false);
		h.assertTrue(HeroTitles.selected(old).isEmpty(), "an old hidden title reads as None");
		p.discard();
		fresh.discard();
		old.discard();
		h.succeed();
	}
}
