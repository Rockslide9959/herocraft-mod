package com.projecthero.mod.ironman.suit;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/**
 * The reusable suit-up / suit-down system (spec sections 22-27, 36). One implementation; the {@link SuitUpType} on the
 * {@link IronManSuit} definition selects the stage order and timing.
 *
 * <h2>Staging</h2>
 * The armour pieces are equipped (or removed) <em>one stage at a time</em> from a per-player timer in {@link #tick}.
 * v0.14.21: each stage is now animated for every viewer through {@link IronManSuitFx}: a piece that reaches the body
 * <b>locks on</b> over {@link IronManSuitFx#LOCK_TICKS} (its plates sweep into place behind a spark edge and the
 * GeckoLib {@code suit_lock_on} clip slides each plate home), and a piece coming off first <b>breaks away</b> over
 * {@link IronManSuitFx#RELEASE_TICKS} (the reverse) and only then leaves the slot. The body pose (arms out, the
 * faceplate-close beat) runs off the same synced clocks.
 *
 * <h2>Item identity</h2>
 * Server-authoritative throughout, and the real {@link ItemStack} always travels: {@link #beginSuitUp} only
 * <em>reserves</em> pieces, each is moved from the inventory onto the body in the very tick its stage fires, so a piece
 * is always in exactly one place (no loss window on logout / death / crash, no duplication window) and keeps its
 * charge, enchantments, custom name and every other component. Couriers, the delivery pod and the Suit Platform hand
 * their real stacks to {@link #receivePart}. (v0.17.7: the old briefcase suit-up / fold into a case is gone.)
 */
public final class IronManSuitUpManager {
	// slot index used in transitionMask: 0 HEAD, 1 CHEST, 2 LEGS, 3 FEET
	private static final EquipmentSlot[] SLOT_BY_BIT = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
	};

	private IronManSuitUpManager() {
	}

	// ---------------- entry points ----------------

	/** Right-click a suitcase / press the suit-toggle slot. */
	public static boolean toggleSuit(ServerPlayer player, String suitId) {
		if (!TonyStark.hasPower(player)) {
			reject(player);
			return false;
		}
		if (IronManSuits.byId(suitId) == null) {
			return false;
		}
		if (IronManArmor.wearingAnyIronMan(player)) {
			String worn = IronManArmor.wornSuitId(player);
			return beginSuitDown(player, worn != null ? worn : suitId);
		}
		return beginSuitUp(player, suitId);
	}

	/** Length of a whole staged sequence: the mark's stage timeline plus the last piece's lock-on / release. */
	public static int sequenceTicks(SuitUpType type, boolean up) {
		return type.durationTicks() + (up ? IronManSuitFx.LOCK_TICKS : IronManSuitFx.RELEASE_TICKS);
	}

	/**
	 * Equip the suit from the player's inventory as a staged sequence. Returns false (with a message) if the player is
	 * missing every piece or has not developed this mark.
	 */
	public static boolean beginSuitUp(ServerPlayer player, String suitId) {
		return beginSuitUp(player, suitId, false);
	}

	/**
	 * v0.15.11: as {@link #beginSuitUp(ServerPlayer, String)}; {@code byHand} = this is the player pressing C with the suit
	 * in their pack (no gantry, no call), so a Mark 1 is built by hand in the cave (30 s) and a Mark 2-7 put on by hand in
	 * the workshop (25 s) -- {@link IronManManualSuitUp}. Everything else (the Mark 8, the bracelet wrap-on, an emergency
	 * Protocol Phoenix suit-up, commands) keeps its own suit-up.
	 */
	public static boolean beginSuitUp(ServerPlayer player, String suitId, boolean byHand) {
		IronManSuit suit = IronManSuits.byId(suitId);
		if (suit == null || !TonyStark.hasPower(player)) {
			return false;
		}
		if (inTransition(player)) {
			return false;
		}
		if (com.projecthero.mod.ironman.hulkbuster2.HulkbusterAssembly.SUIT.equals(suitId) && hasAllFourPieces(player, suitId) && quickEquip(player, suitId)) {
			return true; // v0.18.11: the Hulkbuster V2 always goes on its own way
		}
		if (com.projecthero.mod.ironman.extremis.ExtremisPlates.fits(player, suitId) && quickEquip(player, suitId)) {
			return true; // v0.18.11: and so do the Mk XVI and, by the virus, the Mk I to V
		}
		// v0.16.7 (user): an Era I suit goes on only in a Stark Gantry (its arms fit it with receivePart directly)
		if (com.projecthero.mod.ironman.ability.era1.EraOneGantry.refuses(player, suitId) || EmergencyExit.refuses(player, suitId)) {
			return false; // v0.18.11: nor a suit at 0 integrity
		}
		// You can wear a suit you have developed OR simply have all four pieces of (creative, a gift, a Hall of Armor
		// you inherited) -- physically having the armour is authorisation enough.
		if (!TonyStark.hasBuilt(player, suitId) && TonyStark.techLevel(player) < suit.techLevel()
				&& !hasAllFourPieces(player, suitId)) {
			player.displayClientMessage(Component.translatable("message.projecthero.ironman.not_developed",
					Component.translatable(suit.nameKey())), true);
			return false;
		}

		// The suit's charge travels with the armour: adopt it from the chestplate in the inventory (or any piece, if the
		// chestplate is already worn), so putting a suit on restores where it was (spec "changes 9").
		if (!IronManArmor.isPieceWorn(player, EquipmentSlot.CHEST, suitId)) {
			ItemStack src = pieceInInventory(player, suitId, ArmorItem.Type.CHESTPLATE);
			if (src == null) {
				src = anyPieceInInventory(player, suitId);
			}
			if (src != null) {
				IronManEnergy.loadFromStack(player, suitId, src);
			}
		}

		// Only RESERVE the pieces here (one mask bit each); each is taken out of the inventory in the tick its stage
		// fires -- see the class doc.
		int mask = 0;
		int worn = 0;
		for (int bit = 0; bit < 4; bit++) {
			EquipmentSlot slot = SLOT_BY_BIT[bit];
			if (IronManArmor.isPieceWorn(player, slot, suitId)) {
				worn++;
				continue;
			}
			if (findInInventory(player, suitId, typeOf(slot)) >= 0) {
				mask |= (1 << bit);
			}
		}
		if (mask == 0 && worn == 0) {
			player.displayClientMessage(Component.translatable("message.projecthero.ironman.no_suit_available",
					Component.translatable(suit.nameKey())), true);
			return false;
		}

		TonyStark.setActiveSuit(player, suitId);
		int handKind = IronManManualSuitUp.kindFor(suitId);
		if (byHand && mask != 0 && handKind >= 0 && !braceletSuitUp(player, suit)) {
			IronManManualSuitUp.start(player, suit, handKind, mask); // v0.15.11: put on by hand
			return true;
		}
		start(player, suit, true, mask, braceletSuitUp(player, suit));
		return true;
	}

	/**
	 * v0.17.7 (user: "If a suit is in your inventory and you press C you shouldnt do that super long animation to put the armour on"): the
	 * carried pieces of {@code suitId} go straight on, whole -- no hand suit-up, no build-on -- with a clamp / servo click, a flash at the
	 * chest and the faceplate sealing. Same rules as {@link #beginSuitUp} (Era I suits still go on only in a Gantry; a suit you neither
	 * developed nor carry whole is refused). Only pieces in the main inventory / offhand are taken. False if nothing went on.
	 */
	public static boolean quickEquip(ServerPlayer player, String suitId) {
		IronManSuit suit = IronManSuits.byId(suitId);
		// the Hulkbuster keeps its own suit-up (user: leave it untouched)
		if (suit == null || !TonyStark.hasPower(player) || inTransition(player) || com.projecthero.mod.ironman.HulkbusterParts.SUIT_ID.equals(suitId)
				|| com.projecthero.mod.ironman.ability.era1.EraOneGantry.refuses(player, suitId) || EmergencyExit.refuses(player, suitId)) {
			return false;
		}
		if (!TonyStark.hasBuilt(player, suitId) && TonyStark.techLevel(player) < suit.techLevel() && !hasAllFourPieces(player, suitId)) {
			player.displayClientMessage(Component.translatable("message.projecthero.ironman.not_developed",
					Component.translatable(suit.nameKey())), true);
			return false;
		}
		boolean giant = com.projecthero.mod.ironman.hulkbuster2.HulkbusterAssembly.SUIT.equals(suitId) && hasAllFourPieces(player, suitId);
		if (giant && com.projecthero.mod.ironman.hulkbuster2.HulkbusterAssembly.room(player) == null) {
			com.projecthero.mod.ironman.hulkbuster2.HulkbusterAssembly.noRoom(player); // v0.18.11: nothing is touched
			return true;
		}
		int[] at = new int[4];
		int found = 0;
		for (int bit = 0; bit < 4; bit++) {
			at[bit] = IronManArmor.isPieceWorn(player, SLOT_BY_BIT[bit], suitId) ? -1 : findCarried(player, suitId, typeOf(SLOT_BY_BIT[bit]));
			if (at[bit] >= 0) {
				found++;
			}
		}
		if (found == 0) {
			return false;
		}
		if (!IronManArmor.isPieceWorn(player, EquipmentSlot.CHEST, suitId)) {
			ItemStack src = at[bitOf(EquipmentSlot.CHEST)] >= 0 ? player.getInventory().getItem(at[bitOf(EquipmentSlot.CHEST)]) : null;
			for (int bit = 0; src == null && bit < 4; bit++) {
				src = at[bit] >= 0 ? player.getInventory().getItem(at[bit]) : null;
			}
			if (src != null) {
				IronManEnergy.loadFromStack(player, suitId, src);
			}
		}
		boolean plates = com.projecthero.mod.ironman.extremis.ExtremisPlates.fits(player, suitId); // v0.18.11 (user): the Mk XVI (by the virus the Mk I to V, too) goes on in its 77 pieces, with no spark and no flash
		if (giant) {
			com.projecthero.mod.ironman.HulkbusterInnerSuit.stashUnseen(player); // v0.18.11: whatever they wear stays on underneath
		}
		TonyStark.setActiveSuit(player, suitId);
		for (int bit = 0; bit < 4; bit++) {
			if (at[bit] >= 0) {
				ItemStack piece = player.getInventory().getItem(at[bit]).split(1);
				if (!(giant || plates ? wearClosed(player, piece) : receivePart(player, piece, false))) {
					giveBack(player, piece);
				}
			}
		}
		if (giant && com.projecthero.mod.ironman.hulkbuster2.HulkbusterAssembly.startUp(player)) {
			player.containerMenu.broadcastChanges();
			return true; // v0.18.11: the pieces are worn, now they are seen flying in and closing round the pilot
		}
		if (plates) {
			com.projecthero.mod.ironman.extremis.ExtremisPlates.on(player, null);
			player.containerMenu.broadcastChanges();
			return true;
		}
		net.minecraft.server.level.ServerLevel level = player.serverLevel();
		net.minecraft.world.phys.Vec3 c = player.position().add(0, player.getBbHeight() * 0.6, 0);
		level.sendParticles(net.minecraft.core.particles.ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		level.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 14, 0.3, 0.6, 0.3, 0.06);
		IronManSuitUpSounds.play(player, IronManSuitUpSounds.LOCK_HEAVY, 1.0f, 1.0f);
		IronManSuitUpSounds.play(player, IronManSuitUpSounds.SLIDE, 0.8f, 1.0f);
		if (IronManArmor.wearingFullSuit(player, suitId)) {
			faceplateClose(player, suitId);
		}
		player.containerMenu.broadcastChanges();
		return true;
	}

	/** The main-inventory / offhand index of a carried {@code suitId} piece of {@code type} (never a worn armour slot), or -1. */
	private static int findCarried(ServerPlayer player, String suitId, ArmorItem.Type type) {
		for (int i = 0; i <= 40; i++) {
			if (i >= 36 && i < 40) {
				continue;
			}
			ItemStack stack = player.getInventory().getItem(i);
			if (stack.getItem() instanceof IronManArmorItem piece && piece.suitId().equals(suitId) && piece.getType() == type) {
				return i;
			}
		}
		return -1;
	}

	private static int bitOf(EquipmentSlot slot) {
		for (int bit = 0; bit < 4; bit++) {
			if (SLOT_BY_BIT[bit] == slot) {
				return bit;
			}
		}
		return 0;
	}

	/** v0.15.4: the one mark the Colantotte Bracelets speed up. */
	public static final String BRACELET_SUIT = "mark_vii";

	/**
	 * v0.15.4: does {@code suit} go on with the quick bracelet wrap-on ({@link SuitUpType#BRACELET_QUICK}) for this player
	 * -- the Mark 7 with the Colantotte Bracelets in the Stark Gear slot?
	 */
	public static boolean braceletSuitUp(net.minecraft.world.entity.player.Player player, IronManSuit suit) {
		return false; // v0.17.7 (user): the Colantotte Bracelets are gone -- the wrap-on is never chosen any more
	}

	/** v0.15.4: the suit-up type {@code suit} actually uses for this player right now (bracelets or its own). */
	public static SuitUpType effectiveSuitUpType(net.minecraft.world.entity.player.Player player, IronManSuit suit) {
		return braceletSuitUp(player, suit) ? SuitUpType.BRACELET_QUICK : suit.suitUpType();
	}

	/**
	 * Fold the worn suit back off as a staged sequence (helmet first) -- storing it in the <b>main</b> inventory, never
	 * the hotbar (spec "changes 12"). Refuses up front, with a message and no side effects at all, if there is not one
	 * free main-inventory slot per piece being stored.
	 */
	public static boolean beginSuitDown(ServerPlayer player, String suitId) {
		if (inTransition(player)) {
			return false;
		}
		IronManSuit suit = IronManSuits.byId(suitId);
		if (suit == null) {
			return false;
		}
		// v0.16.7 (user): an Era I suit comes off only in a Stark Gantry (or by the emergency eject)
		if (com.projecthero.mod.ironman.ability.era1.EraOneGantry.refuses(player, suitId)) {
			return false;
		}
		int mask = wornMask(player, suitId);
		if (mask == 0) {
			return false;
		}
		if (freeMainInventorySlots(player) < Integer.bitCount(mask)) {
			player.displayClientMessage(Component.translatable("message.projecthero.ironman.no_space_to_store")
					.withStyle(ChatFormatting.RED), true);
			return false;
		}
		if (IronManFlight.isFlying(player)) {
			IronManFlight.setFlying(player, false);
		}
		// v0.15.15, explicit user request: the Mark 1 is pulled off by hand (IronManSuitRemoval); v0.15.19: Marks 2-7 are
		// unbuilt off the body by hand the same way (wrench in place of the hammer); the Mark 8 and later keep the
		// reverse build
		if (com.projecthero.mod.ironman.hulkbuster2.HulkbusterAssembly.SUIT.equals(suitId) && mask == 0xF) {
			com.projecthero.mod.ironman.hulkbuster2.HulkbusterAssembly.startDown(player); // v0.18.11: its suit-up in reverse; the pieces are stored at the end
			return true;
		}
		if (com.projecthero.mod.ironman.extremis.ExtremisPlates.fits(player, suitId)) { // v0.18.11: its suit-up backwards; a few loose pieces simply come off
			if (mask != 0xF || !com.projecthero.mod.ironman.extremis.ExtremisPlates.intoPack(player)) {
				for (EquipmentSlot slot : SLOT_BY_BIT) {
					storeWorn(player, suitId, slot);
				}
				if (!IronManArmor.wearingAnyIronMan(player)) {
					TonyStark.setActiveSuit(player, "");
				}
			}
			return true;
		}
		int removal = IronManSuitRemoval.kindFor(suitId);
		if (removal >= 0) {
			IronManSuitRemoval.start(player, suit, removal, mask);
			return true;
		}
		start(player, suit, false, mask, false);
		return true;
	}

	/** v0.16.1: the suit the old briefcase (item id {@code mark_v_suitcase}, retired in v0.17.7) carried -- the Mk VI. */
	public static final String BRIEFCASE_SUIT = "mark_2";

	/**
	 * v0.14.27: the order a sequential suit-up builds its pieces in -- boots, leggings, chestplate, helmet (bits 3, 2, 1,
	 * 0) -- one after another, each over {@link IronManSuitFx#BUILD_TICKS}.
	 */
	public static final int[] BUILD_ORDER = { 3, 2, 1, 0 };

	/** v0.14.27: length of a sequential suit-up of {@code pieces} pieces: 3 s each, plus the first tick. */
	public static int buildSequenceTicks(int pieces) {
		return Math.max(1, pieces * IronManSuitFx.BUILD_TICKS + 1);
	}

	/**
	 * v0.14.27: the sequence tick at which piece {@code bit} of a sequential suit-up reaches the body and starts building:
	 * the first planned piece at tick 1, each later one {@link IronManSuitFx#BUILD_TICKS} after the one before. -1 if the
	 * piece is not in {@code plan}.
	 */
	public static int buildStageTick(int bit, int plan) {
		return stageTickIn(BUILD_ORDER, bit, plan);
	}

	/**
	 * v0.14.28: the order a C suit-down un-builds its pieces in -- helmet, chestplate, leggings, boots (bits 0..3) --
	 * each over {@link IronManSuitFx#BUILD_TICKS}, exactly as long as putting it on took.
	 */
	public static final int[] UNBUILD_ORDER = { 0, 1, 2, 3 };

	/** v0.14.28: the sequence tick at which piece {@code bit} of a suit-down starts un-building (-1 if not in {@code plan}). */
	public static int unbuildStageTick(int bit, int plan) {
		return stageTickIn(UNBUILD_ORDER, bit, plan);
	}

	/** v0.14.28: length of a suit-down of {@code pieces} pieces: the same 3 s each as the suit-up. */
	public static int unbuildSequenceTicks(int pieces) {
		return buildSequenceTicks(pieces);
	}

	private static int stageTickIn(int[] order, int bit, int plan) {
		if ((plan & (1 << bit)) == 0) {
			return -1;
		}
		int before = 0;
		for (int b : order) {
			if (b == bit) {
				break;
			}
			if ((plan & (1 << b)) != 0) {
				before++;
			}
		}
		return 1 + before * IronManSuitFx.BUILD_TICKS;
	}

	/** Shared start of every staged sequence: transition state + the synced pose clock + the launch FX. */
	private static void start(ServerPlayer player, IronManSuit suit, boolean up, int mask, boolean bracelet) {
		TonyStarkState s = TonyStark.state(player);
		s.transitionSuit = suit.id();
		s.transitionUp = up;
		s.transitionBracelet = bracelet && up;
		if (s.transitionBracelet) {
			// v0.15.4: the Mark 7 bracelet wrap-on -- its own 4 s per-piece timetable, pose and style
			s.transitionPlan = 0;
			s.transitionTotal = SuitUpType.BRACELET_QUICK.durationTicks();
			s.transitionTicks = s.transitionTotal;
			s.transitionMask = mask;
			s.transitionReleaseMask = 0;
			IronManSuitFx.startPose(player, IronManSuitFx.POSE_BRACELET_UP, s.transitionTotal, IronManSuitFx.STYLE_BRACELET, 0);
			launchFx(player, true);
			IronManSounds.play(player, IronManSounds.HUD_ON, 0.6f, 1.2f);
			return;
		}
		// v0.14.27: an ordinary suit-up builds the pieces one after another, 3 s each, and completes only once the last
		// one is fully built; the Mark V case build and every suit-down keep the staged timeline
		// v0.14.28: ...and an ordinary C suit-down un-builds them one after another, 3 s each, helmet first -- exactly as
		// long as the suit-up (the Mark V fold into the case keeps its quick staged timeline)
		s.transitionPlan = mask;
		s.transitionTotal = buildSequenceTicks(Integer.bitCount(mask));
		s.transitionTicks = s.transitionTotal;
		s.transitionMask = mask;
		s.transitionReleaseMask = 0;
		int kind = up ? IronManSuitFx.POSE_SUIT_UP : IronManSuitFx.POSE_SUIT_DOWN;
		int style = up ? IronManSuitFx.STYLE_PLATES : IronManSuitFx.STYLE_UNBUILD;
		// v0.14.28: no random pose variant any more -- the pose is a pure function of the piece building right now
		IronManSuitFx.startPose(player, kind, s.transitionTotal + (up ? IronManSuitFx.FACEPLATE_TICKS : 0), style, 0);
		launchFx(player, up);
	}

	/**
	 * Equip a single piece delivered by a suit-part courier / the delivery pod / the Suit Platform. {@code piece} is the
	 * real stack and is consumed only if it was equipped; returns false (stack untouched) if that slot already holds
	 * this suit's piece -- the caller then keeps the stack or stores it, it is never lost.
	 */
	public static boolean receivePart(ServerPlayer player, ItemStack piece) {
		return receivePart(player, piece, true);
	}

	/**
	 * v0.15.1: as {@link #receivePart(ServerPlayer, ItemStack)}; {@code buildOn} false = the piece was fitted whole (the Suit
	 * Platform's robotic arms carry it onto the body), so it shows complete at once instead of building itself on.
	 */
	public static boolean receivePart(ServerPlayer player, ItemStack piece, boolean buildOn) {
		return receivePart(player, piece, buildOn, false, false);
	}

	/**
	 * v0.15.6: as {@link #receivePart(ServerPlayer, ItemStack, boolean)}, for a delivered piece that builds on:
	 * {@code fast} = the owner is falling, so it goes on in half the time (synced per piece, {@link IronManSuitFx#fast});
	 * {@code bracelet} = a Colantotte Bracelets call -- the Mark 7 pod's pieces each wrap on with the quick bracelet look
	 * ({@link IronManSuitFx#STYLE_BRACELET}: split open, onto the body, shut; the helmet swings up out of the back with its
	 * faceplate raised, and the faceplate closes once the suit-up finishes).
	 */
	public static boolean receivePart(ServerPlayer player, ItemStack piece, boolean buildOn, boolean fast, boolean bracelet) {
		return receivePart(player, piece, buildOn, fast, bracelet, false);
	}

	/**
	 * v0.18.11: a piece of a Sentry Mode suit that has already closed around its owner, plate by plate -- it is simply worn from
	 * now on: no lock-on, no sparks, no clamp and no second faceplate.
	 */
	public static boolean wearClosed(ServerPlayer player, ItemStack piece) {
		return receivePart(player, piece, false, false, false, true);
	}

	private static boolean receivePart(ServerPlayer player, ItemStack piece, boolean buildOn, boolean fast, boolean bracelet,
			boolean quiet) {
		if (!(piece.getItem() instanceof IronManArmorItem armor)) {
			return false;
		}
		String suitId = armor.suitId();
		EquipmentSlot slot = slotFor(armor.getType());
		ItemStack current = player.getItemBySlot(slot);
		if (current.getItem() instanceof IronManArmorItem existing && existing.suitId().equals(suitId)) {
			return false;
		}
		evictSlot(player, slot);
		IronManSuitUpSounds.wear(player, slot, piece.copyAndClear());
		TonyStark.setActiveSuit(player, suitId);
		IronManSuitFx fxNow = IronManSuitFx.of(player);
		if (!buildOn) {
			// no lock-on clock: drawn whole straight away (and any stale clock on that slot is cleared)
			player.setAttached(ModAttachments.IRON_MAN_SUIT_FX, fxNow.withPiece(IronManSuitFx.bit(slot), 0L, true));
			if (quiet) {
				if (IronManArmor.wearingFullSuit(player, suitId)) {
					player.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
				}
				return true;
			}
			stageFx(player, slot, true);
			if (IronManArmor.wearingFullSuit(player, suitId) && !inTransition(player)) {
				faceplateClose(player, suitId);
			}
			return true;
		}
		int wantStyle = bracelet ? IronManSuitFx.STYLE_BRACELET : IronManSuitFx.STYLE_PLATES;
		if (fxNow.style() != wantStyle && (bracelet || fxNow.mk5() || fxNow.bracelet())) {
			// v0.14.29: a leftover Mark 5 style must not time this piece's ordinary build-on (v0.15.4: nor a bracelet one)
			// v0.15.6: ...and a bracelet-call piece switches the style to the bracelet wrap-on
			player.setAttached(ModAttachments.IRON_MAN_SUIT_FX, fxNow.withPose(fxNow.poseKind(), fxNow.poseStart(),
					fxNow.poseTicks(), wantStyle));
		}
		IronManSuitFx.markPiece(player, slot, true, fast);
		if (bracelet && slot == EquipmentSlot.HEAD && inTransition(player)) {
			// v0.15.6: the bracelet helmet comes without its faceplate down -- it is raised, and closes when the suit-up
			// finishes (IronManSuitUpManager#finish); outside a suit-up it would be closed again at once, so leave it
			player.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, true);
		}
		stageFx(player, slot, true);
		if (IronManArmor.wearingFullSuit(player, suitId) && !inTransition(player)) {
			faceplateClose(player, suitId);
		}
		return true;
	}

	// ---------------- the staged timer ----------------

	public static void tick(ServerPlayer player) {
		TonyStarkState s = TonyStark.state(player);
		if (s.transitionSuit.isEmpty()) {
			// v0.15.1: a Suit Platform deploy's movement lock never outlives the suit-up it belongs to
			com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity.releaseStrayFreeze(player);
		}
		if (s.transitionSuit.isEmpty() || s.transitionTicks <= 0) {
			if (!s.transitionSuit.isEmpty() && s.transitionTicks <= 0) {
				s.transitionSuit = "";
			}
			return;
		}
		if (s.transitionManual != 0) {
			IronManManualSuitUp.tick(player, s); // v0.15.11: a suit being put on by hand runs its own timetable
			return;
		}
		IronManSuit suit = IronManSuits.byId(s.transitionSuit);
		ServerLevel level = (ServerLevel) player.level();
		SuitUpType type = suit != null ? suit.suitUpType() : SuitUpType.MECHANICAL_REMOTE;

		s.transitionTicks--;
		int elapsed = s.transitionTotal - s.transitionTicks;

		boolean sequential = s.transitionPlan != 0;
		// v0.15.4: the Mark 7 bracelet wrap-on runs on its own per-piece timetable too
		boolean bracelet = s.transitionBracelet && s.transitionUp;
		int releaseTicks = sequential ? IronManSuitFx.BUILD_TICKS : IronManSuitFx.RELEASE_TICKS;
		for (int bit = 0; bit < 4; bit++) {
			EquipmentSlot slot = SLOT_BY_BIT[bit];
			int stage = bracelet ? IronManBraceletSuitUp.upStart(bit)
					: !sequential ? stageTick(bit, s.transitionUp, type)
					: s.transitionUp ? buildStageTick(bit, s.transitionPlan) : unbuildStageTick(bit, s.transitionPlan);
			int buildTicks = IronManSuitFx.BUILD_TICKS;
			if (bracelet) {
				// the clasp: the halves have just shut (body) / the helmet has just landed
				buildTicks = Math.round(IronManBraceletSuitUp.upWindow(bit)
						* (bit == 0 ? IronManBraceletSuitUp.HELMET_LAND : IronManBraceletSuitUp.CLOSE_END)) + 1;
			}
			if ((sequential || bracelet) && s.transitionUp && stage >= 0 && elapsed == stage + buildTicks - 1
					&& player.getItemBySlot(slot).getItem() instanceof IronManArmorItem) {
				// v0.14.27: the piece has finished building itself on -- it clamps home (sparks + the clamp sound)
				stageFx(player, slot, true);
			}
			if (stage < 0) {
				continue;
			}
			// 1. a piece whose stage has come round
			if ((s.transitionMask & (1 << bit)) != 0 && elapsed >= stage) {
				s.transitionMask &= ~(1 << bit);
				if (s.transitionUp) {
					ItemStack piece = takeForSuitUp(player, s, slot);
					if (piece.isEmpty()) {
						continue; // gone (dropped, traded, died) -- skip the stage rather than conjure one
					}
					evictSlot(player, slot);
					IronManSuitUpSounds.wear(player, slot, piece);
					IronManSuitFx.markPiece(player, slot, true);
					if (bracelet && bit == 0) {
						// v0.15.4: the helmet comes without its faceplate -- it is up, and closes last (FACEPLATE_CLOSE_AT)
						player.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, true);
					}
					if (sequential || bracelet) {
						// v0.14.27: the piece starts building on -- a servo whirr now, the clamp when it is done
						IronManSuitUpSounds.play(player, IronManSuitUpSounds.ARM_SERVO, 0.7f, 0.85f + bit * 0.08f);
					} else {
						stageFx(player, slot, true);
					}
				} else if (player.getItemBySlot(slot).getItem() instanceof IronManArmorItem) {
					// suit-down: the plates break away first; the piece leaves the slot when that finishes
					s.transitionReleaseMask |= 1 << bit;
					IronManSuitFx.markPiece(player, slot, false);
					IronManSuitUpSounds.play(player, IronManSuitUpSounds.UNLOCK, 0.8f, 1.0f + bit * 0.05f);
				}
			}
			// 2. a released piece whose break-away has finished (or the sequence is ending)
			if ((s.transitionReleaseMask & (1 << bit)) != 0
					&& (elapsed >= stage + releaseTicks || s.transitionTicks <= 0)) {
				s.transitionReleaseMask &= ~(1 << bit);
				removeForSuitDown(player, s, slot);
				stageFx(player, slot, false);
			}
		}

		// v0.14.27: no more continuous particle sweep up / down the body (its end rods drifted on long after the suit
		// was on). v0.18.11: nor the servo ticking under it all -- every piece has its own film sound now

		if (bracelet && elapsed == IronManBraceletSuitUp.FACEPLATE_CLOSE_AT
				&& player.getAttachedOrElse(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false)) {
			// v0.15.4: last of all the faceplate closes down -- the ordinary H swing, seal and power-up
			if (IronManArmor.wearingFullSuit(player, s.transitionSuit)) {
				faceplateClose(player, s.transitionSuit);
			} else {
				player.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
				IronManSuitFx.faceplateMoved(player);
			}
		}

		if (s.transitionTicks <= 0 && s.transitionUp && s.transitionPlan == 0 && !bracelet
				&& stillBuilding(player)) {
			// v0.14.27: a suit-up whose pieces arrived some other way (couriers, the pod, the platform) completes only
			// once the last piece has finished building itself on
			s.transitionTicks = 1;
			return;
		}
		if (s.transitionTicks <= 0) {
			finish(player, s);
		}
	}

	/** A suit-up pose is still running and some piece is still building itself on (synced clock, real game time). */
	private static boolean stillBuilding(ServerPlayer player) {
		IronManSuitFx fx = IronManSuitFx.of(player);
		return fx.poseKind() != IronManSuitFx.POSE_NONE && fx.anyBuilding(player.level().getGameTime());
	}

	private static void finish(ServerPlayer player, TonyStarkState s) {
		ServerLevel level = (ServerLevel) player.level();
		s.transitionMask = 0;
		if (s.transitionUp) {
			// v0.15.4: a bracelet wrap-on has already closed its faceplate (FACEPLATE_CLOSE_AT) -- no second seal
			if (MicroRepeaterCall.active(player)) {
				// v0.17.7 (user): the Micro-Repeaters faceplate has already swung shut as its last part -- seal without a second swing
				MicroRepeaterCall.sealed(player, s.transitionSuit);
			} else if (IronManArmor.wearingFullSuit(player, s.transitionSuit)
					&& (!s.transitionBracelet || player.getAttachedOrElse(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false))) {
				faceplateClose(player, s.transitionSuit);
			}
			// v0.14.28: the suit is on -- drop the pose clock now (the body pose itself already eases out within
			// 0.25 s of the last piece finishing, see IronManSuitPoses), so nothing holds the suit-up pose afterwards
			IronManSuitFx.endPose(player);
		} else {
			level.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.NETHERITE_BLOCK_BREAK, SoundSource.PLAYERS, 0.6f, 0.9f);
			IronManSounds.play(player, IronManSounds.SUIT_STORED, 0.8f, IronManSounds.markPitch(s.transitionSuit)); // v0.14.31
			IronManSuitFx.endPose(player);
		}
		s.transitionReleaseMask = 0;
		s.transitionPlan = 0;
		s.transitionBracelet = false;
		s.transitionSuit = "";
		// v0.14.28: AFTER the transition is cleared -- setActiveSuit saves a copy of the state, so calling it earlier
		// carried the still-running transition into the new state object and the suit-down ended one tick late
		if (!s.transitionUp && !IronManArmor.wearingAnyIronMan(player)) {
			TonyStark.setActiveSuit(player, "");
		}
	}

	/** Is any worn piece an Era I one (those only come off in a Stark Gantry or by the eject)? */
	public static boolean wearsEraOne(ServerPlayer player) {
		for (EquipmentSlot slot : SLOT_BY_BIT) {
			if (player.getItemBySlot(slot).getItem() instanceof IronManArmorItem a
					&& com.projecthero.mod.ironman.ability.era1.IronManEraOne.isEraOne(a.suitId())) {
				return true;
			}
		}
		return false;
	}

	/** v0.18.11: the worn {@code suitId} piece of that slot, with its charge, into the main inventory (or at the feet if it has filled up). */
	public static void storeWorn(ServerPlayer player, String suitId, EquipmentSlot slot) {
		if (!IronManArmor.isPieceWorn(player, slot, suitId)) {
			return;
		}
		ItemStack out = player.getItemBySlot(slot).copy();
		IronManEnergy.stampStack(out, IronManEnergy.energy(player, suitId), IronManEnergy.integrity(player, suitId));
		player.setItemSlot(slot, ItemStack.EMPTY);
		giveBack(player, out);
	}

	/** Suit-up: the real stack for this slot, out of the inventory. EMPTY if it is gone. */
	private static ItemStack takeForSuitUp(ServerPlayer player, TonyStarkState s, EquipmentSlot slot) {
		int idx = findInInventory(player, s.transitionSuit, typeOf(slot));
		return idx < 0 ? ItemStack.EMPTY : player.getInventory().removeItem(idx, 1);
	}

	/** Suit-down: take the piece off the body into the main inventory, charge stamped on. */
	static void removeForSuitDown(ServerPlayer player, TonyStarkState s, EquipmentSlot slot) {
		ItemStack removed = player.getItemBySlot(slot);
		if (!(removed.getItem() instanceof IronManArmorItem)) {
			return;
		}
		ItemStack out = removed.copy();
		IronManEnergy.stampStack(out, IronManEnergy.energy(player, s.transitionSuit),
				IronManEnergy.integrity(player, s.transitionSuit));
		player.setItemSlot(slot, ItemStack.EMPTY);
		// Main inventory only, never the hotbar (spec "changes 12"); the drop fallback only guards an inventory that
		// filled up mid-sequence.
		if (!addToMainInventoryOnly(player, out) && !player.getInventory().add(out)) {
			player.drop(out, false);
		}
	}

	/**
	 * v0.14.29: where a freshly packed case (v0.17.7: the Hulkbuster Uplink, now) goes -- the main hand if it is empty, else the first free hotbar slot,
	 * else the first free main-inventory slot, else dropped at the player's feet. Returns the inventory index, or -1 if
	 * it was dropped.
	 */
	public static int placeSuitcase(ServerPlayer player, ItemStack caseStack) {
		var inv = player.getInventory();
		int idx = -1;
		if (inv.selected >= 0 && inv.selected < 9 && inv.items.get(inv.selected).isEmpty()) {
			idx = inv.selected;
		}
		for (int i = 0; idx < 0 && i < MAIN_INV_END; i++) {
			if (inv.items.get(i).isEmpty()) {
				idx = i; // hotbar 0..8 first, then the main inventory 9..35
			}
		}
		if (idx < 0) {
			player.drop(caseStack, false);
			return -1;
		}
		inv.items.set(idx, caseStack);
		inv.setChanged();
		return idx;
	}

	// ---------------- FX ----------------

	/** The tick (into the sequence) at which the piece in {@code bit} reaches / starts to leave the body. */
	public static int stageTick(int bit, boolean up, SuitUpType type) {
		return Math.round(stageThreshold(bit, up, type) * type.durationTicks());
	}

	private static float stageThreshold(int bit, boolean up, SuitUpType type) {
		// bit: 0 HEAD 1 CHEST 2 LEGS 3 FEET
		if (up) {
			return switch (bit) { case 3 -> 0.15f; case 2 -> 0.35f; case 1 -> 0.60f; default -> 0.85f; };
		}
		// suit-down: helmet comes away first
		return switch (bit) { case 0 -> 0.10f; case 1 -> 0.35f; case 2 -> 0.60f; default -> 0.80f; };
	}

	/** Height on the body a slot's piece sits at. */
	public static double slotHeight(EquipmentSlot slot) {
		return switch (slot) {
			case FEET -> 0.2;
			case LEGS -> 0.7;
			case CHEST -> 1.2;
			default -> 1.6;
		};
	}

	/** The clamp-on (up) / unlatch (down) burst at a piece's body height. */
	static void stageFx(ServerPlayer player, EquipmentSlot slot, boolean up) {
		ServerLevel level = (ServerLevel) player.level();
		double y = player.getY() + slotHeight(slot);
		// v0.14.27: short-lived sparks only -- the old end rods drifted down the finished suit for seconds
		if (!IronManArmor.isPieceWorn(player, slot, com.projecthero.mod.ironman.extremis.Extremis.SUIT) && !(MicroRepeaterCall.active(player) && MicroRepeaterSchedule.plates(IronManArmor.wornSuitId(player)))) { // v0.18.11 (user): nothing glints on a suit that comes in plates
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), y, player.getZ(), up ? 18 : 10, 0.35, 0.15, 0.35, 0.12);
		}
		if (up && (MicroRepeaterCall.active(player) || com.projecthero.mod.ironman.gantry.StarkGantry.running(player))) {
			return; // the arms / the flying parts play their own, on the tick the plates land
		}
		IronManSuitUpSounds.playOn(player, slotHeight(slot), 0, up ? IronManSuitUpSounds.LOCK : IronManSuitUpSounds.UNLOCK, 0.9f, up ? 1.0f : 0.9f);
	}

	private static void launchFx(ServerPlayer player, boolean up) {
		// v0.14.27: sound only -- the crit burst that rained down the body is gone
		IronManSuitUpSounds.play(player, IronManSuitUpSounds.ARM_SERVO, 0.9f, up ? 0.9f : 0.8f);
	}

	/** The faceplate-close beat that ends a suit-up: the visor swings shut (animated for every viewer), seal + power-up. */
	static void faceplateClose(ServerPlayer player, String suitId) {
		ServerLevel level = (ServerLevel) player.level();
		if (player.getAttachedOrElse(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false)) {
			player.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
		}
		IronManSuitFx.faceplateMoved(player);
		IronManSuitUpSounds.faceplateShut(player, 1.0f);
		IronManSuitUpSounds.reactor(player, 0.7f, 1.0f);
		// v0.16.7 (user) Era II fold polish: the seal sparks are for everyone ELSE -- at eye height they burst as big white
		// crosses right over the wearer's own first-person view
		for (ServerPlayer viewer : level.players()) {
			if (viewer != player && !com.projecthero.mod.ironman.extremis.Extremis.SUIT.equals(suitId)) {
				level.sendParticles(viewer, ParticleTypes.ELECTRIC_SPARK, false, player.getX(), player.getY() + 1.6, player.getZ(),
						8, 0.2, 0.1, 0.2, 0.05);
			}
		}
	}

	// ---------------- helpers ----------------

	public static boolean inTransition(ServerPlayer player) {
		return !TonyStark.state(player).transitionSuit.isEmpty() || MicroRepeaterCall.active(player) // v0.18.11: + a called suit on its way
				|| com.projecthero.mod.ironman.hulkbuster2.HulkbusterAssembly.running(player)
				|| com.projecthero.mod.ironman.nano.NanoUnit.running(player) || com.projecthero.mod.ironman.nanite.EraFourUnit.running(player) || com.projecthero.mod.ironman.extremis.ExtremisPlates.running(player)
				|| com.projecthero.mod.ironman.entity.HulkbusterPodEntity.building(player); // in the Hulkbuster I's workshop pod
	}

	/**
	 * v0.14.27: a suit-up is still running -- the suit is not online until every piece has built itself on, so its
	 * abilities and flight stay locked until then.
	 */
	public static boolean assembling(ServerPlayer player) {
		TonyStarkState s = TonyStark.state(player);
		return !s.transitionSuit.isEmpty() && s.transitionUp || com.projecthero.mod.ironman.hulkbuster2.HulkbusterAssembly.running(player)
				|| com.projecthero.mod.ironman.nano.NanoUnit.running(player) || com.projecthero.mod.ironman.nanite.EraFourUnit.running(player) || com.projecthero.mod.ironman.extremis.ExtremisPlates.running(player)
				|| com.projecthero.mod.ironman.entity.HulkbusterPodEntity.building(player);
	}

	/** {@link #assembling}, telling the player so (action bar) when {@code notify}. */
	public static boolean blockedWhileAssembling(ServerPlayer player, boolean notify) {
		if (!assembling(player)) {
			return false;
		}
		if (notify) {
			player.displayClientMessage(Component.translatable("message.projecthero.ironman.suit_assembling")
					.withStyle(ChatFormatting.GRAY), true);
		}
		return true;
	}

	private static int wornMask(ServerPlayer player, String suitId) {
		int mask = 0;
		for (int bit = 0; bit < 4; bit++) {
			if (IronManArmor.isPieceWorn(player, SLOT_BY_BIT[bit], suitId)) {
				mask |= (1 << bit);
			}
		}
		return mask;
	}

	/**
	 * Empty an armour slot back into the player's inventory (dropping only if it will not fit) before something else is
	 * put there -- {@link ServerPlayer#setItemSlot} overwrites, it does not return what was there. An Iron Man piece
	 * being evicted also gets its live charge / integrity stamped onto the outgoing stack.
	 */
	static void evictSlot(ServerPlayer player, EquipmentSlot slot) {
		ItemStack current = player.getItemBySlot(slot);
		if (current.isEmpty()) {
			return;
		}
		ItemStack out = current.copy();
		boolean foreign = !(current.getItem() instanceof IronManArmorItem);
		if (current.getItem() instanceof IronManArmorItem evicted) {
			IronManEnergy.stampStack(out, IronManEnergy.energy(player, evicted.suitId()),
					IronManEnergy.integrity(player, evicted.suitId()));
		}
		player.setItemSlot(slot, ItemStack.EMPTY);
		boolean toInventory = addToMainInventoryOnly(player, out) || addSafely(player, out);
		if (!toInventory) {
			player.drop(out, false);
		}
		if (foreign) {
			player.displayClientMessage(Component.translatable(
					toInventory ? "message.projecthero.ironman.armour_stowed" : "message.projecthero.ironman.armour_dropped",
					out.getHoverName()).withStyle(ChatFormatting.GRAY), true);
		}
	}

	/**
	 * {@code Inventory.items} indices 9..35 -- the 27 main-inventory slots, deliberately excluding the hotbar (0..8).
	 * Armour pieces are always max-stack-1, so "free space" only ever means an empty slot.
	 */
	private static final int MAIN_INV_START = 9;
	private static final int MAIN_INV_END = 36; // exclusive

	private static int freeMainInventorySlots(ServerPlayer player) {
		var items = player.getInventory().items;
		int free = 0;
		for (int i = MAIN_INV_START; i < MAIN_INV_END; i++) {
			if (items.get(i).isEmpty()) {
				free++;
			}
		}
		return free;
	}

	/** Places {@code stack} into the first empty MAIN-inventory slot (never the hotbar). False = no room. */
	public static boolean addToMainInventoryOnly(ServerPlayer player, ItemStack stack) {
		var items = player.getInventory().items;
		for (int i = MAIN_INV_START; i < MAIN_INV_END; i++) {
			if (items.get(i).isEmpty()) {
				items.set(i, stack);
				return true;
			}
		}
		return false;
	}

	/** {@code Inventory.add}, except that a full pack in Creative says no (vanilla says yes there and deletes the stack). */
	public static boolean addSafely(ServerPlayer player, ItemStack stack) {
		return (player.getInventory().getFreeSlot() >= 0 || !player.hasInfiniteMaterials()) && player.getInventory().add(stack);
	}

	/** Give a stack back to a player safely: main inventory, then anywhere, then dropped at their feet. Never lost. */
	public static void giveBack(ServerPlayer player, ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}
		if (!addToMainInventoryOnly(player, stack) && !addSafely(player, stack)) {
			player.drop(stack, false);
		}
	}

	private static void reject(ServerPlayer player) {
		player.displayClientMessage(Component.translatable("message.projecthero.ironman.armor_rejects")
				.withStyle(ChatFormatting.RED), true);
	}

	private static ItemStack pieceInInventory(ServerPlayer player, String suitId, ArmorItem.Type type) {
		int idx = findInInventory(player, suitId, type);
		return idx < 0 ? null : player.getInventory().getItem(idx);
	}

	private static boolean hasAllFourPieces(ServerPlayer player, String suitId) {
		for (ArmorItem.Type type : new ArmorItem.Type[] {
				ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS }) {
			if (findInInventory(player, suitId, type) < 0
					&& !IronManArmor.isPieceWorn(player, slotFor(type), suitId)) {
				return false;
			}
		}
		return true;
	}

	private static ItemStack anyPieceInInventory(ServerPlayer player, String suitId) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (stack.getItem() instanceof IronManArmorItem piece && piece.suitId().equals(suitId)) {
				return stack;
			}
		}
		return null;
	}

	static int findInInventory(ServerPlayer player, String suitId, ArmorItem.Type type) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (stack.getItem() instanceof IronManArmorItem piece
					&& piece.suitId().equals(suitId) && piece.getType() == type) {
				return i;
			}
		}
		return -1;
	}

	public static ArmorItem.Type typeOf(EquipmentSlot slot) {
		return switch (slot) {
			case HEAD -> ArmorItem.Type.HELMET;
			case CHEST -> ArmorItem.Type.CHESTPLATE;
			case LEGS -> ArmorItem.Type.LEGGINGS;
			default -> ArmorItem.Type.BOOTS;
		};
	}

	public static EquipmentSlot slotFor(ArmorItem.Type type) {
		return switch (type) {
			case HELMET -> EquipmentSlot.HEAD;
			case CHESTPLATE -> EquipmentSlot.CHEST;
			case LEGGINGS -> EquipmentSlot.LEGS;
			case BOOTS -> EquipmentSlot.FEET;
			default -> EquipmentSlot.CHEST;
		};
	}
}
