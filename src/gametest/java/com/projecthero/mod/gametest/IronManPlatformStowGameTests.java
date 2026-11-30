package com.projecthero.mod.gametest;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlock;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformMenu;
import com.projecthero.mod.ironman.fabricator.PlatformStow;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user): "Stow Suit" at a Suit Platform ({@link PlatformStow}) -- the player is held in front of the pad, the two arms take
 * the worn suit off two pieces at a time (chest + helmet, then legs + boots), each piece moving off the body onto the rack in the tick
 * it is lifted, integrity and energy kept; refused while the platform is busy / holds a suit / for no suit or the Hulkbuster; safe when
 * the player is knocked away (it stops: nothing lost, nothing copied), logs out (it finishes at once) or the chunk saves mid-way
 * (it resumes from its age).
 */
public class IronManPlatformStowGameTests implements FabricGameTest {
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final String SUIT = "mark_6";
	private static final BlockPos PAD = new BlockPos(3, 2, 2);

	private static ServerPlayer tony(GameTestHelper h, String suit) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		Vec3 at = h.absoluteVec(new Vec3(3.5, 2.0, 5.0));
		p.moveTo(at.x, at.y, at.z);
		p.setOnGround(true);
		if (suit != null) {
			for (int i = 0; i < 4; i++) {
				p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(suit, TYPES[i])));
			}
			TonyStark.setActiveSuit(p, suit);
			IronManEnergy.setIntegrity(p, suit, IronManEnergy.maxIntegrity(suit) * 0.6f);
			IronManEnergy.setEnergy(p, suit, IronManEnergy.capacity(suit) * 0.4f);
		}
		return p;
	}

	/** A platform facing +Z (its open front toward the player standing at z 5). */
	private static IronManSuitPlatformBlockEntity platform(GameTestHelper h, ServerPlayer p) {
		h.setBlock(PAD, IronManBlocks.IRON_MAN_SUIT_PLATFORM.defaultBlockState().setValue(IronManSuitPlatformBlock.FACING, Direction.SOUTH));
		IronManSuitPlatformBlockEntity be = (IronManSuitPlatformBlockEntity) h.getBlockEntity(PAD);
		be.bindTo(p.getUUID());
		return be;
	}

	private static int racked(IronManSuitPlatformBlockEntity be) {
		int n = 0;
		for (ItemStack s : be.pieces()) {
			n += s.getItem() instanceof IronManArmorItem ? 1 : 0;
		}
		return n;
	}

	private static int worn(ServerPlayer p) {
		int n = 0;
		for (EquipmentSlot s : SLOTS) {
			n += p.getItemBySlot(s).getItem() instanceof IronManArmorItem ? 1 : 0;
		}
		return n;
	}

	private static void at(IronManSuitPlatformBlockEntity be, int age) {
		be.setStowAgeForTests(age);
		be.stowTickForTests();
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theArmsStowTheSuitTwoPiecesAtATime(GameTestHelper h) {
		ServerPlayer p = tony(h, SUIT);
		IronManSuitPlatformBlockEntity be = platform(h, p);
		float integ = IronManEnergy.integrity(p, SUIT), energy = IronManEnergy.energy(p, SUIT);
		h.assertTrue(new IronManSuitPlatformMenu(0, p.getInventory(), be, be.data).offersStow(p), "the screen offers Stow Suit");
		h.assertTrue(be.beginStow(p) == null, "the stow starts");
		h.assertTrue(be.stowing() && be.locked() && PlatformStow.stowing(p), "the rack is locked and the player is being stowed");
		h.assertTrue(p.position().distanceTo(be.stowSpot()) < 0.05, "held on the spot in front of the pad");
		h.assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(p.getYRot() - be.stowYaw())) < 1f, "facing the pad");
		h.assertTrue(IronManSuitPlatformBlockEntity.isFrozen(p), "held still");
		// the timetable: about 6 s, two pieces a wave, chest + helmet before legs + boots
		h.assertTrue(PlatformStow.TOTAL >= 100 && PlatformStow.TOTAL <= 140, "5-7 s");
		h.assertTrue(PlatformStow.armOf(1) != PlatformStow.armOf(0) && PlatformStow.armOf(2) != PlatformStow.armOf(3), "two arms in parallel");
		h.assertTrue(Math.max(PlatformStow.takeAt(0), PlatformStow.takeAt(1)) < Math.min(PlatformStow.takeAt(2), PlatformStow.takeAt(3)),
				"chest + helmet first");
		at(be, PlatformStow.takeAt(1) - 1);
		h.assertTrue(worn(p) == 4 && racked(be) == 0, "nothing comes off while the arm grips and folds it");
		at(be, Math.max(PlatformStow.takeAt(0), PlatformStow.takeAt(1)));
		h.assertTrue(racked(be) == 2 && worn(p) == 2, "chest + helmet are on the rack, legs + boots still worn");
		h.assertTrue(be.getItem(0).getItem() instanceof IronManArmorItem && be.getItem(1).getItem() instanceof IronManArmorItem,
				"in the helmet and chest slots");
		at(be, Math.max(PlatformStow.takeAt(2), PlatformStow.takeAt(3)));
		h.assertTrue(racked(be) == 4 && worn(p) == 0, "all four on the rack");
		h.assertTrue(be.locked(), "still locked while the last pieces unfold");
		at(be, PlatformStow.TOTAL);
		h.assertFalse(be.stowing() || be.locked() || PlatformStow.stowing(p), "done: unlocked");
		h.assertFalse(IronManSuitPlatformBlockEntity.isFrozen(p), "and the player is let go");
		h.assertTrue(SUIT.equals(be.storedSuitId()) && be.pieceMask() == 15, "the suit stands on the rack");
		h.assertTrue(Math.abs(be.suitIntegrity() - integ) < 0.5f, "integrity kept (" + integ + " -> " + be.suitIntegrity() + ")");
		for (ItemStack s : be.pieces()) {
			h.assertTrue(Math.abs(IronManEnergy.stackIntegrity(s, SUIT) - integ) < 0.5f, "every piece stamped with it");
			h.assertTrue(Math.abs(IronManEnergy.stackEnergy(s, SUIT) - energy) < 0.5f, "and with the energy (" + energy + ")");
		}
		h.assertFalse(IronManArmor.wearingAnyIronMan(p), "the player wears nothing");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theStowIsRefusedWhenBusyFullOrNoSuit(GameTestHelper h) {
		ServerPlayer p = tony(h, null);
		IronManSuitPlatformBlockEntity be = platform(h, p);
		h.assertTrue("message.projecthero.suit_platform.stow_no_suit".equals(be.beginStow(p)), "no suit worn");
		h.assertFalse(new IronManSuitPlatformMenu(0, p.getInventory(), be, be.data).offersStow(p), "no button without a suit");
		// the Hulkbuster goes home through its Uplink
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor("mark_8", TYPES[i])));
		}
		h.assertTrue("message.projecthero.suit_platform.stow_hulkbuster".equals(be.beginStow(p)), "not the Hulkbuster");
		// a platform holding a suit
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(SUIT, TYPES[i])));
		}
		be.store(new ItemStack(IronManItems.armor("mark_vii", ArmorItem.Type.HELMET)));
		h.assertTrue("message.projecthero.suit_platform.stow_occupied".equals(be.beginStow(p)), "the rack already holds a suit");
		h.assertFalse(new IronManSuitPlatformMenu(0, p.getInventory(), be, be.data).offersStow(p), "no button on a full rack");
		h.assertTrue(worn(p) == 4, "nothing moved");
		be.removeItem(0, 1);
		// busy: a stow already running
		h.assertTrue(be.beginStow(p) == null, "the stow starts");
		h.assertTrue("message.projecthero.suit_platform.stow_busy".equals(be.beginStow(p)), "a second one is refused (busy)");
		at(be, PlatformStow.TOTAL);
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void walkingAwayStopsItWithNothingLostOrCopied(GameTestHelper h) {
		ServerPlayer p = tony(h, SUIT);
		IronManSuitPlatformBlockEntity be = platform(h, p);
		h.assertTrue(be.beginStow(p) == null, "the stow starts");
		at(be, Math.max(PlatformStow.takeAt(0), PlatformStow.takeAt(1)));
		h.assertTrue(racked(be) == 2 && worn(p) == 2, "half way: two on the rack, two worn");
		// knocked away (an explosion, a teleport): the stow stops where it is
		Vec3 far = h.absoluteVec(new Vec3(6.5, 2.0, 7.0));
		p.teleportTo(far.x, far.y, far.z);
		be.stowTickForTests();
		h.assertFalse(be.stowing() || PlatformStow.stowing(p), "the stow ended");
		h.assertFalse(IronManSuitPlatformBlockEntity.isFrozen(p), "the player is free");
		h.assertTrue(racked(be) + worn(p) == 4, "exactly four pieces between the rack and the body (" + racked(be) + " + " + worn(p) + ")");
		h.assertTrue(racked(be) == 2 && worn(p) == 2, "what came off stays racked, the rest stays on");
		// the next tick changes nothing
		be.stowTickForTests();
		h.assertTrue(racked(be) == 2 && worn(p) == 2, "no more pieces move");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void loggingOutFinishesItAndASaveResumesIt(GameTestHelper h) {
		ServerPlayer p = tony(h, SUIT);
		IronManSuitPlatformBlockEntity be = platform(h, p);
		h.assertTrue(be.beginStow(p) == null, "the stow starts");
		at(be, PlatformStow.takeAt(1));
		// a chunk save mid-way: the age is kept and resumed
		CompoundTag tag = be.saveWithoutMetadata(h.getLevel().registryAccess());
		h.assertTrue(tag.contains("StowAge") && tag.getInt("StowAge") >= PlatformStow.takeAt(1) - 1, "the age is saved");
		be.loadWithComponents(tag, h.getLevel().registryAccess());
		h.assertTrue(be.stowing() && be.stowAge(0f) >= PlatformStow.takeAt(1) - 1 && p.getUUID().equals(be.stowPlayer()),
				"and resumed after a load");
		// logout: every piece still worn goes onto the rack at once (the DISCONNECT hook calls this)
		be.finishStowNow(p);
		h.assertTrue(racked(be) == 4 && worn(p) == 0, "all four on the rack, none worn");
		h.assertFalse(be.stowing() || PlatformStow.stowing(p), "finished");
		be.finishStowNow(p);
		h.assertTrue(racked(be) == 4, "a second finish changes nothing");
		leave(h, p);
		h.succeed();
	}
}
