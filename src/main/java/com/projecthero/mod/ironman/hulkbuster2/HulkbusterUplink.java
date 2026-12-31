package com.projecthero.mod.ironman.hulkbuster2;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.ironman.HulkbusterInnerSuit;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.crate.HulkbusterCrate;
import com.projecthero.mod.ironman.crate.HulkbusterOrbit;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.EmergencyExit;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.11 (user: "the hulkbuster 2 doesnt get a uplink button when in the suit platform"): the Mk XV's own Uplink. The suit waits in a
 * {@link HulkbusterOrbit} slot as the first Hulkbuster does and the Uplink is the reusable key to it, but it comes and goes its own way:
 *
 * <ul>
 *   <li><b>In orbit</b>: its four pieces go from the slot onto the caller within one tick and Veronica builds it round them
 *       ({@link HulkbusterAssembly#startUp}), on the ground, falling or flying, in any dimension. No room: it stays up there.</li>
 *   <li><b>Worn</b>: the suit-down, and on its last tick the pieces go up as they are ({@link #stow}). Cut short, they stay worn.</li>
 *   <li><b>Standing in Sentry Mode near enough to be loaded, or carried in the pack</b>: straight back up.</li>
 * </ul>
 *
 * The pieces are always in exactly one place: the slot, the player, or the parked suit. An Uplink only ever moves the suit of its own slot.
 */
public final class HulkbusterUplink {
	private static final String MSG = "message.projecthero.ironman.hb_crate.";

	private HulkbusterUplink() {
	}

	/** Is any piece of the V2 worn? */
	public static boolean wearsPiece(Player p) {
		for (EquipmentSlot slot : HulkbusterAssembly.SLOTS) {
			if (IronManArmor.isPieceWorn(p, slot, HulkbusterAssembly.SUIT)) {
				return true;
			}
		}
		return false;
	}

	/** The Uplink was used (the caller has the power). False = nothing happened, and the player was told why. */
	public static boolean use(ServerPlayer p, ItemStack key) {
		if (!TonyStark.hasPower(p) || IronManSuitUpManager.inTransition(p)) {
			return false;
		}
		HulkbusterOrbit.Slot slot = HulkbusterCrate.resolve(p, key);
		if (slot == null) {
			return no(p, HulkbusterOrbit.isKey(key) ? "message.projecthero.ironman.hb_uplink.unlinked.v2" : "message.projecthero.ironman.hb_uplink.spent");
		}
		HulkbusterOrbit.view(key, slot);
		if (wearsPiece(p)) {
			return takeOff(p, slot);
		}
		if (com.projecthero.mod.incursion.battleworld.ClosedWorld.closed(p.server)) { // v0.18.11: its orbit is round the Earth that is gone
			return no(p, MSG + "unreachable.v2");
		}
		return slot.inOrbit ? callDown(p, slot) : recall(p, slot);
	}

	// ------------------------------------------------------------------ down

	/** Also without the Uplink, by the virus ({@code extremis.EveryMark}). */
	public static boolean callDown(ServerPlayer p, HulkbusterOrbit.Slot slot) {
		if (HulkbusterInnerSuit.wearingHulkbusterPiece(p)) {
			return no(p, MSG + "other_on.v2");
		}
		if (EraThreeCall.onItsWay(p)) {
			return no(p, MSG + "other_coming.v2");
		}
		if (EmergencyExit.refuses(p, slot.suit, slot.stacks[1])) {
			return false; // at 0 integrity: a platform has to mend it first
		}
		p.stopRiding();
		if (HulkbusterAssembly.room(p) == null) {
			HulkbusterAssembly.noRoom(p);
			return false;
		}
		float integrity = slot.integrity, energy = slot.energy();
		onto(p, HulkbusterOrbit.get(p.getServer()).takeDown(slot), energy, integrity);
		return true;
	}

	/** Its four pieces onto {@code p}, all in this tick, and it is built round them. (The caller has looked for room.) */
	public static void onto(ServerPlayer p, List<ItemStack> pieces, float energy, float integrity) {
		HulkbusterInnerSuit.stashUnseen(p); // whatever they wear stays on underneath
		for (ItemStack piece : pieces) {
			IronManEnergy.stampStack(piece, energy, integrity);
			if (!IronManSuitUpManager.wearClosed(p, piece) && !piece.isEmpty()) {
				IronManSuitUpManager.giveBack(p, piece);
			}
		}
		IronManEnergy.setEnergy(p, HulkbusterAssembly.SUIT, energy);
		IronManEnergy.setIntegrity(p, HulkbusterAssembly.SUIT, integrity);
		HulkbusterAssembly.startUp(p);
		p.inventoryMenu.broadcastChanges(); // after the suit-up has begun, so that nobody sees the wearer without either suit
	}

	// ------------------------------------------------------------------ up

	private static boolean takeOff(ServerPlayer p, HulkbusterOrbit.Slot slot) {
		if (!IronManArmor.wearingFullSuit(p, slot.suit)) {
			return no(p, MSG + "not_whole.v2");
		}
		if (!slot.id.equals(HulkbusterOrbit.linkOf(p.getItemBySlot(EquipmentSlot.CHEST)))) {
			return no(p, MSG + "not_this_one.v2");
		}
		if (IronManFlight.isFlying(p) || p.isPassenger() || !p.onGround()) {
			return no(p, MSG + "land_first");
		}
		HulkbusterAssembly.startDownToOrbit(p);
		return true;
	}

	/** The suit-down has run: the four worn pieces go up, with the charge, integrity and parts they have. */
	static void stow(ServerPlayer p) {
		float integrity = IronManEnergy.integrity(p, HulkbusterAssembly.SUIT);
		HulkbusterCrate.toOrbit(p.serverLevel(), p, offHim(p), integrity, p.position());
	}

	/** The four worn pieces, off {@code p}. */
	public static List<ItemStack> offHim(ServerPlayer p) {
		String suit = HulkbusterAssembly.SUIT;
		float integrity = IronManEnergy.integrity(p, suit), energy = IronManEnergy.energy(p, suit);
		UUID link = HulkbusterOrbit.linkOf(p.getItemBySlot(EquipmentSlot.CHEST));
		List<ItemStack> up = new ArrayList<>();
		for (EquipmentSlot slot : HulkbusterAssembly.SLOTS) {
			ItemStack s = p.getItemBySlot(slot).copy();
			p.setItemSlot(slot, ItemStack.EMPTY);
			IronManEnergy.stampStack(s, energy, integrity);
			if (link != null) {
				HulkbusterOrbit.link(s, link); // pieces of two V2s worn together: they are the chest's suit now
			}
			up.add(s);
		}
		return up;
	}

	/** It is down here somewhere: parked in Sentry Mode, or in this player's pack, it goes back up. Anything else is explained. */
	private static boolean recall(ServerPlayer p, HulkbusterOrbit.Slot slot) {
		if (EraThreeCall.onItsWay(p)) {
			return no(p, MSG + "on_its_way.v2"); // H has called it
		}
		for (ServerLevel level : p.getServer().getAllLevels()) {
			for (IronManSentryEntity s : level.getEntities(IronManEntityTypes.SENTRY,
					e -> !e.isRemoved() && slot.suit.equals(e.suitId()) && slot.id.equals(HulkbusterOrbit.linkOf(e.stack(1))))) {
				if (s.phase() != IronManSentryEntity.PHASE_IDLE || s.busy() || s.isVehicle()) {
					return no(p, MSG + "busy.v2"); // lent to somebody, being stepped into, ...
				}
				float integrity = s.integrity();
				HulkbusterCall.leave(s);
				HulkbusterCrate.toOrbit(level, p, s.packIntoCrate(), integrity, s.position());
				return true;
			}
		}
		List<ItemStack> carried = carried(p, slot.id);
		if (carried != null) {
			float integrity = Float.MAX_VALUE;
			List<ItemStack> up = new ArrayList<>();
			for (ItemStack s : carried) {
				integrity = Math.min(integrity, IronManEnergy.stackIntegrity(s, slot.suit));
				up.add(s.split(1));
			}
			p.getInventory().setChanged();
			HulkbusterCrate.toOrbit(p.serverLevel(), p, up, integrity, p.position());
			return true;
		}
		for (ServerPlayer other : p.getServer().getPlayerList().getPlayers()) {
			if (slot.id.equals(HulkbusterOrbit.linkOf(other.getItemBySlot(EquipmentSlot.CHEST)))) {
				p.displayClientMessage(Component.translatable(MSG + "worn_by.v2", other.getDisplayName()).withStyle(ChatFormatting.GOLD), true);
				return false;
			}
		}
		return no(p, MSG + "unreachable.v2");
	}

	/** This slot's four pieces out of the pack, or null unless all four are there. */
	private static List<ItemStack> carried(ServerPlayer p, UUID link) {
		ItemStack[] found = new ItemStack[4];
		for (ItemStack s : p.getInventory().items) {
			if (s.getItem() instanceof IronManArmorItem a && HulkbusterAssembly.SUIT.equals(a.suitId()) && link.equals(HulkbusterOrbit.linkOf(s))) {
				found[com.projecthero.mod.ironman.item.SuitcaseContents.slotOf(a.getType())] = s;
			}
		}
		for (ItemStack s : found) {
			if (s == null) {
				return null;
			}
		}
		return List.of(found);
	}

	private static boolean no(ServerPlayer p, String key) {
		p.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.RED), true);
		return false;
	}
}
