package com.projecthero.mod.gametest;

import com.projecthero.mod.allmight.AllMight;
import com.projecthero.mod.allmight.AllMightSuit;
import com.projecthero.mod.armor.PowerlessArmour;
import com.projecthero.mod.armor.TransformArmourLock;
import com.projecthero.mod.doctorfate.DoctorFate;
import com.projecthero.mod.gear.GearItems;
import com.projecthero.mod.ghostrider.GhostRider;
import com.projecthero.mod.greenlantern.GreenLantern;
import com.projecthero.mod.greenlantern.item.GreenLanternSuitArmor;
import com.projecthero.mod.hulk.Hulk;
import com.projecthero.mod.kryptonian.Kryptonian;
import com.projecthero.mod.maxsteel.MaxSteel;
import com.projecthero.mod.maxsteel.MaxSteelSuitArmor;
import com.projecthero.mod.maxsteel.item.MaxSteelArmorItem;
import com.projecthero.mod.moonknight.MoonKnight;
import com.projecthero.mod.moonknight.MoonKnightSuit;
import com.projecthero.mod.nova.Nova;
import com.projecthero.mod.omnitrix.Omnitrix;
import com.projecthero.mod.omnitrix.OmnitrixBody;
import com.projecthero.mod.shazam.Shazam;
import com.projecthero.mod.shazam.ShazamArmour;
import com.projecthero.mod.silversurfer.SilverSurfer;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.suit.SpaceSuit;
import com.projecthero.mod.symbiote.SymbioteSuit;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/**
 * v0.18.11 (user: "make it so that anyone can wear the space suits please even if you have powers"): the Space Suit goes on and stays on
 * with any power, transformed or not; other armour is still refused, a power's own costume is never lost, and no piece is ever copied.
 */
public class SpaceSuitPowersGameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	/** Damage on every worn piece, so a torn or fresh copy is noticed. */
	private static final int WEAR = 7;

	private static Item[] suit() {
		return new Item[] { SpaceItems.SPACE_HELMET, SpaceSuit.CHESTPLATE, SpaceSuit.LEGGINGS, SpaceSuit.BOOTS };
	}

	private static ServerPlayer plain(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.moveTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 2.0, 2.5)));
		p.getInventory().clearContent();
		return p;
	}

	private static ItemStack piece(int i) {
		ItemStack s = new ItemStack(suit()[i]);
		s.setDamageValue(Math.min(WEAR, Math.max(0, s.getMaxDamage() - 1)));
		return s;
	}

	private static void wear(ServerPlayer p) {
		for (int i = 0; i < SLOTS.length; i++) {
			p.setItemSlot(SLOTS[i], piece(i));
		}
	}

	private static int carried(ServerPlayer p) {
		int n = 0;
		for (Item i : suit()) {
			n += p.getInventory().countItem(i); // worn pieces included
		}
		return n;
	}

	/** Both armour rules run, and the same four pieces are still on: undamaged, uncopied. */
	private static void stillOn(GameTestHelper h, ServerPlayer p, String when) {
		h.assertTrue(TransformArmourLock.tick(p) == 0, when + ": the transformation rule takes nothing off");
		h.assertTrue(PowerlessArmour.tick(p) == 0, when + ": nor does the no-powers rule");
		h.assertTrue(SpaceSuit.full(p), when + ": the full suit is on");
		for (int i = 0; i < SLOTS.length; i++) {
			h.assertTrue(ItemStack.isSameItemSameComponents(p.getItemBySlot(SLOTS[i]), piece(i)), when + ": " + SLOTS[i] + " unchanged, got "
					+ p.getItemBySlot(SLOTS[i]) + " " + p.getItemBySlot(SLOTS[i]).getComponentsPatch());
		}
		h.assertTrue(carried(p) == 4, when + ": four pieces and no copies, got " + carried(p));
	}

	/** Every other kind of armour is still refused in this form. */
	private static void otherArmourRefused(GameTestHelper h, ServerPlayer p, String when) {
		h.assertTrue(TransformArmourLock.refuses(p, new ItemStack(Items.DIAMOND_CHESTPLATE)), when + ": a diamond chestplate is refused");
		h.assertTrue(TransformArmourLock.refuses(p, new ItemStack(GearItems.VIBRANIUM_CHESTPLATE)), when + ": a Vibranium one too");
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aPoweredPlayerPutsItOnByHand(GameTestHelper h) {
		ServerPlayer p = plain(h);
		Kryptonian.grant(p);
		p.getInventory().clearContent();
		h.assertTrue(PowerlessArmour.powered(p), "precondition: powered");
		for (int i = 0; i < SLOTS.length; i++) {
			ItemStack s = piece(i);
			h.assertFalse(PowerlessArmour.powerlessOnly(s), s + " is for everyone");
			h.assertFalse(TransformArmourLock.refuses(p, s), s + " isn't refused");
			Slot slot = p.inventoryMenu.getSlot(8 - SLOTS[i].getIndex());
			h.assertTrue(slot.mayPlace(s), s + ": the armour slot takes it");
			p.setItemInHand(InteractionHand.MAIN_HAND, s);
			s.use(p.level(), p, InteractionHand.MAIN_HAND);
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); // the mock player counts as creative: the item stays in hand
		}
		stillOn(h, p, "Kryptonian");
		h.assertTrue(TransformArmourLock.refuses(p, new ItemStack(GearItems.CELESTIAL_HELMET)), "a Celestial helmet is still refused");
		h.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void novaKeepsItThroughSuitingUpAndBack(GameTestHelper h) {
		ServerPlayer p = plain(h);
		Nova.grant(p);
		p.getInventory().clearContent();
		wear(p);
		stillOn(h, p, "before");
		Nova.suitUp(p);
		h.assertTrue(Nova.suited(p), "suited");
		stillOn(h, p, "suited");
		otherArmourRefused(h, p, "suited");
		h.assertTrue(TransformArmourLock.coversSpaceSuit(p), "the uniform shows instead");
		// off and on again by hand, while suited
		p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		ItemStack chest = piece(1);
		h.assertFalse(TransformArmourLock.refuses(p, chest), "it can be put on while suited");
		p.setItemInHand(InteractionHand.MAIN_HAND, chest);
		chest.use(p.level(), p, InteractionHand.MAIN_HAND);
		p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); // (creative mock player)
		stillOn(h, p, "put on while suited");
		Nova.suitDown(p);
		for (int i = 0; i < TransformArmourLock.RESTORE_WINDOW_TICKS + 2; i++) {
			TransformArmourLock.tick(p);
		}
		stillOn(h, p, "changed back");
		h.assertFalse(TransformArmourLock.coversSpaceSuit(p), "and it shows again");
		h.succeed();
	}

	/** The powers that empty the armour slots themselves. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void hulkAndGhostRiderKeepIt(GameTestHelper h) {
		ServerPlayer p = plain(h);
		h.assertTrue(Hulk.grant(p), "Gamma granted");
		p.getInventory().clearContent();
		wear(p);
		Hulk.transform(p, false);
		h.assertTrue(Hulk.isHulk(p), "the Hulk is out");
		stillOn(h, p, "Hulk");
		for (int i = 0; i < 6; i++) { // the bounce runs every 5th tick
			p.tickCount++;
			Hulk.tick(p);
		}
		stillOn(h, p, "Hulk, ticking");
		otherArmourRefused(h, p, "Hulk");
		Hulk.revoke(p);
		stillOn(h, p, "Banner");

		ServerPlayer g = plain(h);
		GhostRider.grant(g);
		g.getInventory().clearContent();
		wear(g);
		GhostRider.stripArmour(g, true);
		stillOn(h, g, "Ghost Rider");
		h.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void shazamFateAndTheSurferKeepIt(GameTestHelper h) {
		ServerPlayer z = plain(h);
		Shazam.grant(z);
		z.getInventory().clearContent();
		wear(z);
		h.assertTrue(Shazam.speak(z) == Shazam.Spoken.TRANSFORMED, "transformed");
		h.assertFalse(ShazamArmour.hasStored(z), "nothing was put away");
		stillOn(h, z, "Shazam");
		Shazam.forceUntransform(z);
		stillOn(h, z, "turned back");

		ServerPlayer f = plain(h);
		DoctorFate.grant(f);
		DoctorFate.setHelmet(f, true);
		f.getInventory().clearContent();
		wear(f);
		DoctorFate.tick(f);
		h.assertTrue(DoctorFate.wearsHelmet(f), "the Helmet of Fate is on");
		stillOn(h, f, "Doctor Fate");

		ServerPlayer s = plain(h);
		SilverSurfer.grant(s);
		s.getInventory().clearContent();
		wear(s);
		SilverSurfer.tick(s);
		stillOn(h, s, "Silver Surfer");
		h.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void anAlienKeepsItAndOtherArmourIsStillStashed(GameTestHelper h) {
		ServerPlayer p = plain(h);
		h.assertTrue(Omnitrix.grant(p), "the Omnitrix goes on");
		p.getInventory().clearContent();
		wear(p);
		h.assertTrue(Omnitrix.transform(p), "transformed");
		OmnitrixBody.keepArmourOff(p);
		OmnitrixBody.stashArmour(p);
		stillOn(h, p, "alien");
		p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
		OmnitrixBody.keepArmourOff(p);
		h.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "a diamond helmet still comes off an alien");
		h.assertTrue(SpaceSuit.chest(p), "and only that");
		h.succeed();
	}

	/** Costumes made of armour pieces fill only the slots the suit leaves free, and go away again without touching it. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void maxSteelAndMoonKnightFillOnlyTheFreeSlots(GameTestHelper h) {
		ServerPlayer p = plain(h);
		MaxSteel.bond(p);
		p.getInventory().clearContent();
		wear(p);
		MaxSteelSuitArmor.equip(p);
		stillOn(h, p, "Max Steel over a full suit");
		p.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
		MaxSteelSuitArmor.reequipMissing(p);
		h.assertTrue(p.getItemBySlot(EquipmentSlot.LEGS).getItem() instanceof MaxSteelArmorItem, "his own leggings fill the free slot");
		h.assertTrue(SpaceSuit.chest(p) && SpaceSuit.helmet(p), "the suit's other pieces stay");
		MaxSteelSuitArmor.strip(p);
		h.assertTrue(p.getItemBySlot(EquipmentSlot.LEGS).isEmpty() && carried(p) == 3, "his piece goes, the three suit pieces stay");

		ServerPlayer m = plain(h);
		MoonKnight.grant(m, false);
		m.getInventory().clearContent();
		m.setItemSlot(EquipmentSlot.HEAD, piece(0));
		m.setItemSlot(EquipmentSlot.CHEST, piece(1));
		m.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
		MoonKnight.setTransformedForTesting(m, true);
		h.assertTrue(MoonKnight.isTransformed(m) && SpaceSuit.helmet(m) && SpaceSuit.chest(m), "both suit pieces stay on");
		h.assertTrue(MoonKnightSuit.isPiece(m.getItemBySlot(EquipmentSlot.LEGS).getItem())
				&& MoonKnightSuit.isPiece(m.getItemBySlot(EquipmentSlot.FEET).getItem()), "his own legs and boots");
		h.assertTrue(TransformArmourLock.tick(m) == 0, "nothing comes off");
		MoonKnight.setTransformedForTesting(m, false);
		h.assertTrue(SpaceSuit.helmet(m) && SpaceSuit.chest(m) && carried(m) == 2, "still two pieces, no copies: " + carried(m));
		h.assertFalse(MoonKnightSuit.wearing(m), "no costume left behind");
		h.assertTrue(m.getItemBySlot(EquipmentSlot.FEET).is(Items.DIAMOND_BOOTS) && m.getInventory().countItem(Items.DIAMOND_BOOTS) == 1,
				"the boots came back once");
		h.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void allMightKeepsItAndHisCostumeWaitsInTheLocker(GameTestHelper h) {
		ServerPlayer p = plain(h);
		AllMight.grant(p);
		p.getInventory().clearContent();
		var costume = java.util.List.of(new ItemStack(com.projecthero.mod.allmight.item.AllMightItems.CHESTPLATE),
				new ItemStack(com.projecthero.mod.allmight.item.AllMightItems.LEGGINGS));
		p.setAttached(com.projecthero.mod.attachment.ModAttachments.ALL_MIGHT_LOCKER,
				net.minecraft.world.item.component.ItemContainerContents.fromItems(costume));
		wear(p);
		AllMight.toggleForm(p);
		h.assertTrue(AllMight.isFullPower(p), "the Power Form");
		AllMightSuit.bounceRegularArmour(p);
		stillOn(h, p, "Power Form");
		h.assertTrue(p.getAttached(com.projecthero.mod.attachment.ModAttachments.ALL_MIGHT_LOCKER).nonEmptyStream().count() == 2,
				"both costume pieces are still in the locker");
		// with the slot free the costume goes on, and then the suit piece is refused instead of swapping it out
		p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		AllMightSuit.equip(p);
		h.assertTrue(p.getItemBySlot(EquipmentSlot.CHEST).is(com.projecthero.mod.allmight.item.AllMightItems.CHESTPLATE), "the costume's chest");
		h.assertTrue(TransformArmourLock.refuses(p, piece(1)), "a slot with the power's own costume refuses the suit");
		h.assertFalse(TransformArmourLock.refuses(p, piece(3)), "the boots are fine");
		h.succeed();
	}

	/** The ring suit and the Symbiote need the slots (and breathe in space): the suit goes away and comes back, once. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theRingSuitAndTheSymbioteGiveItBack(GameTestHelper h) {
		ServerPlayer p = plain(h);
		wear(p);
		GreenLanternSuitArmor.equip(p);
		h.assertTrue(GreenLanternSuitArmor.wearing(p) && !SpaceSuit.chest(p), "the ring suit is on");
		h.assertTrue(carried(p) == 4, "the suit is in the inventory: " + carried(p));
		h.assertFalse(GreenLantern.isSuited(p), "(only the pieces here)");
		GreenLanternSuitArmor.strip(p);
		h.assertTrue(TransformArmourLock.restoreNow(p) == 4, "all four go back on");
		stillOn(h, p, "ring suit off");

		ItemStack[] stowed = SymbioteSuit.equipAndCapture(p);
		h.assertTrue(SymbioteSuit.wearingFullSet(p) && carried(p) == 0, "the Symbiote covers him and holds the suit");
		SymbioteSuit.strip(p);
		SymbioteSuit.restoreCaptured(p, stowed);
		stillOn(h, p, "Symbiote off");
		h.succeed();
	}
}
