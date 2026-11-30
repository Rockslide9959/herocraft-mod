package com.projecthero.mod.gametest;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.item.RetiredSuitFormItem;
import com.projecthero.mod.ironman.item.SuitcaseContents;
import com.projecthero.mod.ironman.suit.PortableDeploy;
import com.projecthero.mod.ironman.suit.PortableForms;
import com.projecthero.mod.item.ModDataComponents;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/**
 * v0.17.7 (user: "remove every instance of it"): the Mk VI briefcase, Mk VII backpack, Mk VIII thruster pack and Mk IX heat case are
 * gone -- no portable form, no recipe, no Shift+C fold, no platform pack / unpack -- and a stack of one saved in an old world turns
 * back into its four armour pieces (integrity / energy kept) the moment it is in a player's inventory ({@link RetiredSuitFormItem}).
 */
public class IronManRetiredFormsGameTests implements FabricGameTest {
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final String[] SUITS = { "mark_2", "mark_6", "mark_vii", "mark_9" };

	private static ServerPlayer tony(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		return p;
	}

	private static Item retired(String suit) {
		for (Item i : IronManItems.retiredFormItems()) {
			if (((RetiredSuitFormItem) i).suitId().equals(suit)) {
				return i;
			}
		}
		throw new IllegalStateException(suit);
	}

	/** An old packed form holding all four pieces of {@code suit}, the pack and pieces stamped like an old fold did. */
	private static ItemStack oldPack(String suit, float energy, float integrity) {
		ItemStack pack = new ItemStack(retired(suit));
		NonNullList<ItemStack> slots = NonNullList.withSize(SuitcaseContents.SLOTS, ItemStack.EMPTY);
		for (int i = 0; i < 4; i++) {
			ItemStack piece = new ItemStack(IronManItems.armor(suit, TYPES[i]));
			IronManEnergy.stampStack(piece, energy, integrity);
			slots.set(i, piece);
		}
		SuitcaseContents.write(pack, slots);
		pack.set(ModDataComponents.SUIT_INTEGRITY, integrity);
		pack.set(ModDataComponents.SUIT_ENERGY, energy);
		return pack;
	}

	private static int pieces(ServerPlayer p, String suit) {
		int n = 0;
		for (ItemStack s : p.getInventory().items) {
			n += s.getItem() instanceof IronManArmorItem a && suit.equals(a.suitId()) ? s.getCount() : 0;
		}
		return n;
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theOldFormsAreGone(GameTestHelper h) {
		for (String suit : SUITS) {
			h.assertTrue(PortableForms.byId(suit) == null, suit + ": no portable form");
			h.assertFalse(PortableDeploy.foldsOnShiftC(suit), suit + ": no Shift+C fold");
			Item old = retired(suit);
			h.assertTrue(PortableForms.byItem(old) == null, suit + ": its old item is no packed form");
			String path = BuiltInRegistries.ITEM.getKey(old).getPath();
			h.assertTrue(h.getLevel().getRecipeManager().byKey(ProjectHeroMod.id(path)).isEmpty(), path + ": no recipe");
		}
		// what is left of the framework: the Hulkbuster's crate, and the attache's visual forms on their old pose kinds
		h.assertTrue(PortableForms.byId("mark_8") == PortableForms.HULKBUSTER_CRATE && PortableForms.all().size() == 1,
				"the Hulkbuster's crate is the only portable form");
		h.assertTrue(PortableForms.poseKind(PortableForms.HULKBUSTER_CRATE, true) == PortableForms.POSE_BASE + 6,
				"the crate keeps its synced pose kind");
		h.assertTrue(PortableForms.poseKind(PortableForms.MK3_ATTACHE_UNFOLD, true) == PortableForms.POSE_BASE + 10
				&& PortableForms.poseKind(PortableForms.MK3_ATTACHE_FOLD, false) == PortableForms.POSE_BASE + 13,
				"the attache forms keep theirs (retired slots stay reserved)");
		h.assertTrue(PortableForms.byPoseKind(PortableForms.POSE_BASE) == null && PortableForms.byPoseKind(PortableForms.POSE_BASE + 8) == null,
				"a retired form's pose kind maps to nothing");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void anOldPackTurnsBackIntoItsArmour(GameTestHelper h) {
		for (String suit : SUITS) {
			ServerPlayer p = tony(h);
			float integ = IronManEnergy.maxIntegrity(suit) * 0.45f, energy = IronManEnergy.capacity(suit) * 0.3f;
			p.getInventory().items.set(4, oldPack(suit, energy, integ));
			// the inventory tick (what a player carrying it in an old save runs)
			ItemStack pack = p.getInventory().items.get(4);
			pack.inventoryTick(h.getLevel(), p, 4, false);
			h.assertTrue(p.getInventory().countItem(retired(suit)) == 0, suit + ": the old pack is gone");
			h.assertTrue(pieces(p, suit) == 4, suit + ": four armour pieces (" + pieces(p, suit) + ")");
			h.assertTrue(p.getInventory().items.get(4).getItem() instanceof IronManArmorItem, suit + ": the first piece takes its slot");
			for (ItemStack s : p.getInventory().items) {
				if (s.getItem() instanceof IronManArmorItem) {
					h.assertTrue(Math.abs(IronManEnergy.stackIntegrity(s, suit) - integ) < 0.5f, suit + ": integrity kept on " + s);
				}
			}
			// nothing left to convert: a second pass does nothing (no dupes)
			h.assertTrue(RetiredSuitFormItem.convertAll(p) == 0 && pieces(p, suit) == 4, suit + ": no duplicates");
			leave(h, p);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aNeverUsedOldPackGivesAFreshSuitAndAFullInventoryDropsTheRest(GameTestHelper h) {
		ServerPlayer p = tony(h);
		// a crafted / creative pack that never held a suit stood for a whole fresh one
		p.getInventory().items.set(0, new ItemStack(retired("mark_9")));
		h.assertTrue(RetiredSuitFormItem.convertAll(p) == 1 && pieces(p, "mark_9") == 4, "a never-used heat case gives a whole Mk IX");
		p.getInventory().clearContent();
		// full inventory: the first piece takes the pack's slot, the rest land at the feet -- never lost
		for (int i = 0; i < 36; i++) {
			p.getInventory().items.set(i, new ItemStack(net.minecraft.world.item.Items.STONE));
		}
		p.getInventory().items.set(7, oldPack("mark_6", 100f, 500f));
		RetiredSuitFormItem.convertAll(p);
		h.assertTrue(pieces(p, "mark_6") == 1, "one piece in the pack's slot");
		int dropped = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(3),
				e -> e.getItem().getItem() instanceof IronManArmorItem).size();
		h.assertTrue(dropped == 3, "the other three dropped at the feet (" + dropped + ")");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void anOldSavesPlatformFoldIsIgnored(GameTestHelper h) {
		ServerPlayer p = tony(h);
		BlockPos rel = new BlockPos(2, 2, 2);
		h.setBlock(rel, IronManBlocks.IRON_MAN_SUIT_PLATFORM);
		IronManSuitPlatformBlockEntity be = (IronManSuitPlatformBlockEntity) h.getBlockEntity(rel);
		be.bindTo(p.getUUID());
		for (ArmorItem.Type t : TYPES) {
			be.store(new ItemStack(IronManItems.armor("mark_vii", t)));
		}
		// an old save caught mid pack / unpack on the rack (the keys of the removed fold)
		CompoundTag tag = be.saveWithoutMetadata(h.getLevel().registryAccess());
		tag.putLong("PackStart", 5L);
		tag.putLong("UnpackStart", 5L);
		be.loadWithComponents(tag, h.getLevel().registryAccess());
		h.assertFalse(be.locked(), "the old fold keys are ignored: the rack is not locked");
		h.assertTrue(be.pieceMask() == 15 && "mark_vii".equals(be.storedSuitId()), "the suit simply stands on the rack");
		leave(h, p);
		h.succeed();
	}
}
