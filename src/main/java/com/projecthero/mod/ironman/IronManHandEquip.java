package com.projecthero.mod.ironman;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.item.ModDataComponents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.phys.AABB;

/**
 * v0.17.7 (user: "make it so that youre able to put on the armours as if they were regular armour please, like you can put
 * them in the armour slot, right click them to equip them and just able to equip them like regular armour please"): every
 * Iron Man piece goes on and comes off like vanilla armour -- dragged / shift-clicked / hot-key swapped into or out of the
 * armour slots ({@code IronManArmorSlotMixin}), right-clicked on (swapping with the worn piece, {@code IronManArmorItem.use}),
 * or put on by a dispenser ({@link #DISPENSE}). The suit-up paths (Gantry, C, calls, cases, crates, Sentry) are unchanged.
 *
 * <p><b>Rules kept.</b> Only Tony Stark can wear them: a right-click by anyone else is refused with "Stark armor rejects
 * unauthorized user.", and a piece anyone else gets into a slot by any other route is handed back by
 * {@link IronManArmor#enforce} with the same line. While a managed suit-up / suit-down / fold is running ({@link #locked}) the
 * armour slots take and give nothing by hand (and dispensers skip that player), so a hand can never race a build into a dupe
 * or a lost piece.
 *
 * <p><b>The suit comes online by itself.</b> Every Iron Man system (abilities, flight, HUD, passives, melee, Resistance) already
 * keys off the pieces worn, so a suit finished by hand runs exactly as one the Gantry put on. What a suit-up adds is the
 * suit's charge: {@link #tick} (every player tick, after the enforcement) notices the first piece of a suit going on outside a
 * managed path -- the managed paths mark the suit active before their first piece lands -- and adopts the integrity (and an
 * Era I suit's reactor charge) the pieces carry (the most worn piece's), then marks it the active suit. When the last Iron Man
 * piece comes off by hand the active suit is cleared like a C suit-down. So the charge can travel with the pieces, every worn
 * piece is kept stamped with the live integrity / energy ({@link #STAMP_INTERVAL}, only when it changed): a piece pulled off
 * by hand carries the suit's real condition into the pack, a chest, a rack or another player.
 *
 * <p>{@link #LAST} holds suit-id strings per player UUID (no worlds or entities); cleared on server stop and logout anyway.
 */
public final class IronManHandEquip {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	/** How often (ticks) the worn pieces' carried integrity / energy are brought up to date. */
	public static final int STAMP_INTERVAL = 10;
	private static final Map<UUID, String[]> LAST = new ConcurrentHashMap<>();
	/** How many more of each worn (or just taken off) piece the player carried last tick. */
	private static final Map<UUID, int[]> CARRIED = new ConcurrentHashMap<>();

	/**
	 * Dispensers strap Iron Man armour on like any armour (vanilla {@link ArmorItem#dispenseArmor}) -- except onto a player in
	 * the middle of a managed suit-up / suit-down, where the piece is just dropped.
	 */
	public static final DefaultDispenseItemBehavior DISPENSE = new DefaultDispenseItemBehavior() {
		@Override
		protected ItemStack execute(BlockSource source, ItemStack stack) {
			BlockPos front = source.pos().relative(source.state().getValue(DispenserBlock.FACING));
			for (Player p : source.level().getEntitiesOfClass(Player.class, new AABB(front))) {
				if (locked(p)) {
					return super.execute(source, stack);
				}
			}
			return ArmorItem.dispenseArmor(source, stack) ? stack : super.execute(source, stack);
		}
	};

	private IronManHandEquip() {
	}

	/** From {@code IronManItems.initialize}, once the pieces exist: dispenser behaviour + logout cleanup. */
	public static void initialize(Iterable<IronManArmorItem> pieces) {
		for (IronManArmorItem piece : pieces) {
			DispenserBlock.registerBehavior(piece, DISPENSE);
		}
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> forget(handler.getPlayer().getUUID()));
	}

	/** A managed suit-up / suit-down / fold is running: the armour slots are hands-off. Safe on both sides (synced state). */
	public static boolean locked(Player player) {
		TonyStarkState s = player.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
		if (s != null && !s.transitionSuit.isEmpty()) {
			return true;
		}
		if (com.projecthero.mod.ironman.nano.NanoClip.of(player).running() || com.projecthero.mod.ironman.nanite.EraFourUnit.running(player) || com.projecthero.mod.ironman.extremis.ExtremisPlates.running(player)) {
			return true; // v0.18.11: the Mk XII growing out of its chest unit or back into it
		}
		return player instanceof ServerPlayer sp && (com.projecthero.mod.ironman.crate.HulkbusterCrate.folding(sp)
				// v0.17.7 (user): the Mk III attache unfold, and its fold animation while the Shift+C hold runs
				|| com.projecthero.mod.ironman.ability.era1.EraOneAttache.unfolding(sp)
				|| com.projecthero.mod.ironman.ability.era1.EraOneAttache.foldAnimating(sp));
	}

	/** Every player tick (from {@link IronManSuitTicker}, right after the enforcement). */
	public static void tick(ServerPlayer p) {
		String[] now = new String[4];
		for (int i = 0; i < 4; i++) {
			now[i] = p.getItemBySlot(SLOTS[i]).getItem() instanceof IronManArmorItem a ? a.suitId() : null;
		}
		String[] last = LAST.put(p.getUUID(), now);
		int[] carried = new int[4];
		for (int i = 0; i < 4; i++) {
			String suit = now[i] != null ? now[i] : last == null ? null : last[i];
			carried[i] = suit == null ? 0 : carried(p, suit, SLOTS[i]);
		}
		int[] had = CARRIED.put(p.getUUID(), carried);
		if (last == null || !TonyStark.hasPower(p) || locked(p)) {
			return; // first tick seen (a login keeps its suit as it was), no power, or a managed path owns the slots
		}
		if (now[0] != null && !now[0].equals(last[0]) && IronManFaceplate.isOpen(p)) {
			// v0.18.11 (user: "the hb 2 helmet doesnt show"): a helmet swapped in by hand is shut, however the one before it was left
			p.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
		}
		for (int i = 0; i < 4 && had != null; i++) {
			// v0.18.11: from the body into the pack (or onto the cursor), and not into a stand, a case or a platform: its plates fold away
			if (last[i] != null && now[i] == null && carried[i] > had[i]) {
				com.projecthero.mod.ironman.suit.SuitShed.play(p, last[i], 1 << i);
			}
		}
		TonyStarkState s = TonyStark.state(p);
		for (int i = 0; i < 4; i++) {
			String suit = now[i];
			if (suit != null && !contains(last, suit) && firstSlotOf(now, suit) == i && !suit.equals(s.activeSuit)) {
				adopt(p, suit);
				s = TonyStark.state(p);
			}
		}
		if (!allNull(now)) {
			if (p.tickCount % STAMP_INTERVAL == 0) {
				stampWorn(p);
			}
		} else if (!allNull(last) && !s.activeSuit.isEmpty()) {
			s.activeSuit = ""; // the last piece came off by hand: the suit is down, like a C suit-down (server-only field)
		}
	}

	/**
	 * The first piece of {@code suitId} went on by hand: load the condition the worn pieces carry (the most worn one's; a
	 * piece that never left a suit carries none and the suit keeps its saved pool) and make it the active suit.
	 */
	static void adopt(ServerPlayer p, String suitId) {
		ItemStack worst = ItemStack.EMPTY;
		float least = Float.MAX_VALUE;
		for (EquipmentSlot slot : SLOTS) {
			ItemStack st = p.getItemBySlot(slot);
			if (st.getItem() instanceof IronManArmorItem a && suitId.equals(a.suitId()) && st.has(ModDataComponents.SUIT_INTEGRITY)) {
				float v = IronManEnergy.stackIntegrity(st, suitId);
				if (v < least) {
					least = v;
					worst = st;
				}
			}
		}
		if (!worst.isEmpty()) {
			IronManEnergy.loadFromStack(p, suitId, worst);
		}
		// in place, not through setActiveSuit's copy: the field is server-only (never drawn), and anything holding the state
		// object this tick keeps writing to the live one
		TonyStark.state(p).activeSuit = suitId;
	}

	/** Brings each worn piece's carried integrity / energy up to the live pool -- only a piece whose value moved is touched. */
	static void stampWorn(ServerPlayer p) {
		for (EquipmentSlot slot : SLOTS) {
			ItemStack st = p.getItemBySlot(slot);
			if (!(st.getItem() instanceof IronManArmorItem a)) {
				continue;
			}
			String suitId = a.suitId();
			float integrity = IronManEnergy.integrity(p, suitId);
			float energy = IronManEnergy.energy(p, suitId);
			Float carried = st.get(ModDataComponents.SUIT_INTEGRITY);
			Float carriedMax = st.get(ModDataComponents.SUIT_INTEGRITY_MAX);
			boolean stale = carried == null || carriedMax == null || Math.abs(carried - integrity) >= 0.5f
					|| carriedMax != IronManEnergy.maxIntegrity(suitId);
			if (!stale && st.has(ModDataComponents.SUIT_ENERGY)) {
				Float e = st.get(ModDataComponents.SUIT_ENERGY);
				stale = e == null || Math.abs(e - energy) >= Math.max(1f, IronManEnergy.capacity(suitId) * 0.01f);
			}
			if (stale) {
				IronManEnergy.stampStack(st, energy, integrity);
			}
		}
	}

	private static int carried(ServerPlayer p, String suitId, EquipmentSlot slot) {
		int n = is(p.containerMenu.getCarried(), suitId, slot) + is(p.getOffhandItem(), suitId, slot);
		for (ItemStack st : p.getInventory().items) {
			n += is(st, suitId, slot);
		}
		return n;
	}

	private static int is(ItemStack st, String suitId, EquipmentSlot slot) {
		return st.getItem() instanceof IronManArmorItem a && a.getEquipmentSlot() == slot && suitId.equals(a.suitId()) ? st.getCount() : 0;
	}

	/** Logout. */
	public static void forget(UUID player) {
		LAST.remove(player);
		CARRIED.remove(player);
	}

	public static void clearSessionState() {
		LAST.clear();
		CARRIED.clear();
	}

	private static boolean contains(String[] a, String v) {
		for (String s : a) {
			if (v.equals(s)) {
				return true;
			}
		}
		return false;
	}

	private static int firstSlotOf(String[] a, String v) {
		for (int i = 0; i < a.length; i++) {
			if (v.equals(a[i])) {
				return i;
			}
		}
		return -1;
	}

	private static boolean allNull(String[] a) {
		for (String s : a) {
			if (s != null) {
				return false;
			}
		}
		return true;
	}
}
