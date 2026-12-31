package com.projecthero.mod.armor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mojang.serialization.Codec;
import java.util.UUID;
import java.util.function.Predicate;

import com.projecthero.mod.network.ArmourLockPayload;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.2 (tester on Discord: "can you make it so that powers with transformations, like nova, dr fate, and the miraculous can't wear
 * armor"; user: "make those powers unable to wear armour while transformed please"). One shared rule, fed by each power's own "transformed
 * right now" state ({@link #register}): while a transformation is active the player wears no armour.
 *
 * <ul>
 * <li><b>Transforming with armour on:</b> helmet, chest, legs and boots go into the inventory ({@link #tick}). With no room they drop at the
 * player's feet (no despawn timer) and a chat line says so. Nothing is destroyed. Changing back puts the pieces that went into the
 * inventory back on ({@link #STOWED_FROM}, {@link #restoreNow}); dropped ones, ones moved away and ones whose slot is taken stay put.</li>
 * <li><b>Putting armour on while transformed:</b> refused everywhere -- right-click ({@code TransformArmourLockMixin} on
 * {@code ArmorItem.use}), the inventory screen, shift-click and hot-key swaps ({@code ArmorSlot.mayPlace}) and dispensers
 * ({@code MobCanWearArmorEntitySelector}). Anything else that sneaks a piece in (Creative inventory, commands, other mods) is undone on the
 * next tick by {@link #tick}. An action-bar line says why.</li>
 * <li><b>Not blocked:</b> anything that isn't an {@link ArmorItem} (elytra, carved pumpkins, mob heads), the Potara Earring ({@link #lockable}) and the power's own
 * costume pieces when they are real armour stacks ({@link Source#ownCostume}).</li>
 * <li><b>The Space Suit</b> (v0.18.11, user: "anyone can wear the space suits please even if you have powers"): stays on and can be put on
 * in every transformation. Only a slot that already holds the power's own costume piece refuses it. The powers that clear the slots
 * themselves skip its pieces too ({@code SpaceSuit.isPiece}). Where the form has its own look or body it works but isn't drawn
 * ({@link #coversSpaceSuit}). Green Lantern's ring suit, the Symbiote and the Potara suit still take the slots and give the pieces back.</li>
 * </ul>
 *
 * <p>The server decides; the client is told whether the local player is locked ({@link ArmourLockPayload}) so its own prediction of a
 * click or right-click agrees with the server and the armour slots never flicker. {@link #LOCKED} holds UUIDs only (it remembers what was
 * last sent) and is cleared in {@code ServerStateReset} and on disconnect.
 */
public final class TransformArmourLock {
	/**
	 * One power's transformation.
	 *
	 * @param id          the power's lang id, shown in the action-bar line ({@code projecthero.armour_lock.power.<id>})
	 * @param transformed server-side "transformed right now"
	 * @param ownCostume  the power's own armour stacks that are allowed to stay on (its synthesised suit pieces); never null
	 */
	public record Source(String id, Predicate<Player> transformed, Predicate<ItemStack> ownCostume) {
	}

	private static final net.minecraft.resources.ResourceLocation DEATH_PHASE = com.projecthero.mod.ProjectHeroMod.id("armour_lock_markers");
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final List<Source> SOURCES = new ArrayList<>();
	/** Players the server last told "locked" (UUIDs only). */
	private static final Set<UUID> LOCKED = new HashSet<>();
	/** Client side: is the local player locked (set by {@link ArmourLockPayload}). */
	private static volatile boolean clientLocked;

	private TransformArmourLock() {
	}

	public static void initialize() {
		PayloadTypeRegistry.playS2C().register(ArmourLockPayload.TYPE, ArmourLockPayload.CODEC);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			LOCKED.remove(handler.getPlayer().getUUID());
			RESTORE.remove(handler.getPlayer().getUUID());
		});
		// v0.18.11: after every listener that can still stop the death (a power's second life, a squad knockdown, the Galactus orbit), so
		// someone who doesn't die after all keeps the marks and gets the armour back on
		var allowDeath = net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DEATH;
		allowDeath.addPhaseOrdering(com.projecthero.mod.galactus.orbit.GalactusOrbit.GRAVE_PHASE, DEATH_PHASE);
		allowDeath.register(DEATH_PHASE, (entity, source, amount) -> {
			if (entity instanceof ServerPlayer p) {
				clearMarkers(p);
			}
			return true;
		});
		TransformArmourLockSources.registerAll();
	}

	/** Adds a power's transformation to the rule. Call once at start-up. */
	public static void register(String id, Predicate<Player> transformed) {
		register(id, transformed, s -> false);
	}

	public static void register(String id, Predicate<Player> transformed, Predicate<ItemStack> ownCostume) {
		SOURCES.add(new Source(id, transformed, ownCostume));
	}

	public static List<Source> sources() {
		return List.copyOf(SOURCES);
	}

	/** The transformation that locks this player's armour right now, or null. Server-side state; spectators are never locked. */
	public static Source activeSource(Player p) {
		if (p.isSpectator()) {
			return null;
		}
		for (Source s : SOURCES) {
			try {
				if (s.transformed().test(p)) {
					return s;
				}
			} catch (RuntimeException e) {
				// a power's state check must never take the armour rule (or the tick) down with it
			}
		}
		return null;
	}

	/** Locked right now. On the client this is what the server last said about the local player. */
	public static boolean locked(Player p) {
		if (p.level().isClientSide) {
			return clientLocked && isLocalPlayer(p);
		}
		return activeSource(p) != null;
	}

	/** Would putting {@code stack} on be refused for {@code p} right now? */
	public static boolean refuses(Player p, ItemStack stack) {
		if (PowerlessArmour.refuses(p, stack)) {
			return true; // v0.18.8: armour made for players without powers, and this player has one
		}
		if (!lockable(stack)) {
			return false;
		}
		if (com.projecthero.mod.space.suit.SpaceSuit.isPiece(stack)) {
			return costumeInTheWay(p, stack);
		}
		if (p.level().isClientSide) {
			return clientLocked && isLocalPlayer(p) && !anyOwnCostume(stack);
		}
		Source s = activeSource(p);
		return s != null && !s.ownCostume().test(stack);
	}

	/**
	 * Is this the kind of thing the rule takes off: an {@link ArmorItem} (vanilla or modded armour, the turtle shell). Elytra, pumpkins and
	 * heads aren't armour items; the Potara Earring is, but it's jewellery, so it stays, and the Potara fusion suit belongs to the fusion
	 * ({@code PotaraSuit} puts it on and takes it off), so no transformation ever takes it off.
	 */
	public static boolean lockable(ItemStack stack) {
		return !stack.isEmpty() && stack.getItem() instanceof ArmorItem
				&& !(stack.getItem() instanceof com.projecthero.mod.saiyan.potara.PotaraEarringItem)
				&& !(stack.getItem() instanceof com.projecthero.mod.saiyan.potara.PotaraSuitItem); // v0.18.5: the fusion's suit is the fusion's own
	}

	/** Transformed, and the slot this Space Suit piece goes in holds the power's own costume (or the Potara Earring). Either side. */
	private static boolean costumeInTheWay(Player p, ItemStack piece) {
		ItemStack worn = p.getItemBySlot(((ArmorItem) piece.getItem()).getEquipmentSlot());
		return !worn.isEmpty() && locked(p) && (anyOwnCostume(worn) || !lockable(worn) && worn.getItem() instanceof ArmorItem);
	}

	/** The transformations the Space Suit is drawn on: an ordinary body, with their costume only in the slots the suit leaves free. */
	private static final Set<String> SUIT_SHOWS = Set.of("max_steel", "moon_knight", "all_might",
			// v0.18.11: these were never in this list's way: their own renderers already decide what a worn Space Suit looks like on them
			"the_void", "sentry", "cyborg", "vision", "asta", "raven", "dark_shadow", "thor", "flash", "ant_man", "iron_man");

	/**
	 * v0.18.11: the form has a costume drawn over the body or another body altogether (Nova, the Miraculous, the Hulk, an alien...), so a
	 * worn Space Suit does its job but isn't drawn. Client-safe: every state read here is synced to the viewers.
	 */
	public static boolean coversSpaceSuit(Player p) {
		for (Source s : SOURCES) {
			try {
				if (!SUIT_SHOWS.contains(s.id()) && s.transformed().test(p)) {
					return true;
				}
			} catch (RuntimeException e) {
				// a power's state that isn't ready yet never hides anything
			}
		}
		return false;
	}

	/** Client side: any power's own costume (the client doesn't know which power the server picked). */
	private static boolean anyOwnCostume(ItemStack stack) {
		for (Source s : SOURCES) {
			if (s.ownCostume().test(stack)) {
				return true;
			}
		}
		return false;
	}

	private static boolean isLocalPlayer(Player p) {
		return p.isLocalPlayer();
	}

	/** Server: equipping {@code stack} was refused -- say why (a power and powerless-only armour, or a transformation), and resync. */
	public static void refused(ServerPlayer p, ItemStack stack) {
		if (PowerlessArmour.refuses(p, stack)) {
			p.displayClientMessage(PowerlessArmour.refusedMessage(), true);
			resync(p);
			return;
		}
		if (com.projecthero.mod.space.suit.SpaceSuit.isPiece(stack)) {
			p.displayClientMessage(Component.translatable("message.projecthero.armour_lock.slot_taken", powerName(activeSource(p)))
					.withStyle(ChatFormatting.RED), true);
			resync(p);
			return;
		}
		refused(p);
	}

	/** Server: an equip was refused -- say why, and resend the inventory so the client's guess is undone. */
	public static void refused(ServerPlayer p) {
		Source s = activeSource(p);
		p.displayClientMessage(message(s), true);
		resync(p);
	}

	private static void resync(ServerPlayer p) {
		p.inventoryMenu.sendAllDataToRemote();
		if (p.containerMenu != p.inventoryMenu) {
			p.containerMenu.sendAllDataToRemote();
		}
	}

	private static Component message(Source s) {
		return Component.translatable("message.projecthero.armour_lock.refused", powerName(s)).withStyle(ChatFormatting.RED);
	}

	private static Component powerName(Source s) {
		return Component.translatable("projecthero.armour_lock.power." + (s == null ? "generic" : s.id()));
	}

	/**
	 * Every player, every server tick, after the powers have ticked: tell the client when the lock changes, and while locked move any
	 * armour that isn't allowed out of the armour slots. Returns how many pieces came off.
	 */
	public static int tick(ServerPlayer p) {
		Source s = activeSource(p);
		boolean now = s != null;
		boolean before = now ? !LOCKED.add(p.getUUID()) : LOCKED.remove(p.getUUID());
		if (now != before || p.tickCount % 100 == 0) {
			sync(p, now);
		}
		if (!now) {
			if (before) {
				RESTORE.put(p.getUUID(), RESTORE_WINDOW_TICKS); // just changed back: put the armour back on
			} else if (!RESTORE.containsKey(p.getUUID()) && p.tickCount % 20 == 0 && anyMarked(p)) {
				RESTORE.put(p.getUUID(), RESTORE_WINDOW_TICKS); // changed back while logged out (or a stowed piece came back)
			}
			tickRestore(p);
			return 0;
		}
		RESTORE.remove(p.getUUID());
		int off = 0;
		int dropped = 0;
		for (EquipmentSlot slot : SLOTS) {
			ItemStack worn = p.getItemBySlot(slot);
			if (!lockable(worn) || s.ownCostume().test(worn) || com.projecthero.mod.space.suit.SpaceSuit.isPiece(worn)) {
				continue;
			}
			p.setItemSlot(slot, ItemStack.EMPTY);
			off++;
			if (stowInto(p, slot, worn)) {
				dropped++;
			}
		}
		if (off > 0) {
			p.displayClientMessage(message(s), true);
			if (dropped > 0) {
				p.sendSystemMessage(Component.translatable("message.projecthero.armour_lock.dropped", dropped).withStyle(ChatFormatting.YELLOW));
			}
			p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.PLAYERS, 0.6f, 0.7f);
			p.inventoryMenu.broadcastChanges();
		}
		return off;
	}

	// ---------------------------------------------------------------- putting it back on (user: "Yes, re-equip")

	/**
	 * Marks a stack taken off for a transformation with the armour slot it came from. Only the stack carries it (no server-side copy, so
	 * nothing can be duplicated); not shown in tooltips; cleared when the piece goes back on, is put on by hand, or the player dies.
	 */
	public static final DataComponentType<String> STOWED_FROM = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
			com.projecthero.mod.ProjectHeroMod.id("armour_stowed_from"),
			DataComponentType.<String>builder().persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8).build());
	/** How long after changing back the empty slots are refilled (the power's own suit pieces can take a few ticks to come off). */
	public static final int RESTORE_WINDOW_TICKS = 10;
	/** Players who just changed back -> ticks left to refill their slots (UUIDs only). */
	private static final Map<UUID, Integer> RESTORE = new HashMap<>();

	/**
	 * A piece coming off for a transformation (this rule, or a power's own suit-up that displaces armour): marked with its slot and put
	 * in the inventory, so it goes back on when the player changes back. With no room it drops at their feet, unmarked, with no despawn
	 * timer. Returns true if it dropped.
	 */
	public static boolean stowInto(ServerPlayer p, EquipmentSlot slot, ItemStack worn) {
		if (worn.isEmpty()) {
			return false;
		}
		worn.set(STOWED_FROM, slot.getName());
		if (p.getInventory().add(worn) && worn.isEmpty()) {
			return false;
		}
		worn.remove(STOWED_FROM);
		ItemEntity e = p.drop(worn, false, true);
		if (e != null) {
			e.setUnlimitedLifetime();
			e.setNoPickUpDelay(); // it's theirs: walk over it once there's room
		}
		return true;
	}

	/** A piece in the inventory goes back into {@code slot} when the player changes back: leave that slot free for it. */
	public static boolean awaiting(ServerPlayer p, EquipmentSlot slot) {
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			if (slot.getName().equals(p.getInventory().getItem(i).get(STOWED_FROM))) {
				return true;
			}
		}
		return false;
	}

	private static boolean anyMarked(ServerPlayer p) {
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			if (p.getInventory().getItem(i).has(STOWED_FROM)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Takes the marker off a stack that has it. Never touches one without it: every empty slot is the one shared {@link ItemStack#EMPTY}, and
	 * removing from that in every tick, on the server's and the client's thread, corrupts it and crashes the game.
	 */
	private static void unmark(ItemStack st) {
		if (!st.isEmpty() && st.has(STOWED_FROM)) {
			st.remove(STOWED_FROM);
		}
	}

	/** While a refill window is open: every marked piece in the inventory whose slot is empty goes back on. At the end, markers are cleared. */
	private static void tickRestore(ServerPlayer p) {
		Integer left = RESTORE.get(p.getUUID());
		if (left == null) {
			for (EquipmentSlot slot : SLOTS) { // put on by hand: keep the item clean
				unmark(p.getItemBySlot(slot));
			}
			return;
		}
		int back = restoreNow(p);
		if (back > 0) {
			p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.6f, 1.0f);
			p.inventoryMenu.broadcastChanges();
		}
		if (left <= 1) {
			RESTORE.remove(p.getUUID());
			clearMarkers(p); // the slot was taken, or it never came back: it stays where it is, clean
		} else {
			RESTORE.put(p.getUUID(), left - 1);
		}
	}

	/** Puts every marked piece in the inventory back into its slot if that slot is empty. Returns how many went on. */
	public static int restoreNow(ServerPlayer p) {
		int back = 0;
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack st = inv.getItem(i);
			String from = st.get(STOWED_FROM);
			if (from == null) {
				continue;
			}
			EquipmentSlot slot;
			try {
				slot = EquipmentSlot.byName(from);
			} catch (IllegalArgumentException e) {
				st.remove(STOWED_FROM);
				continue;
			}
			if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR || !p.getItemBySlot(slot).isEmpty() || refuses(p, st)) {
				continue;
			}
			ItemStack piece = inv.removeItemNoUpdate(i);
			piece.remove(STOWED_FROM);
			p.setItemSlot(slot, piece);
			back++;
		}
		return back;
	}

	/** Every marker on the player (inventory and worn). Also on death: drops follow vanilla's rules, clean. */
	public static void clearMarkers(ServerPlayer p) {
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			unmark(inv.getItem(i));
		}
	}

	private static void sync(ServerPlayer p, boolean locked) {
		try {
			if (p.connection != null && ServerPlayNetworking.canSend(p, ArmourLockPayload.TYPE)) {
				ServerPlayNetworking.send(p, new ArmourLockPayload(locked));
			}
		} catch (RuntimeException e) {
			// a gametest mock player has no real connection
		}
	}

	/** Client receiver. */
	public static void setClientLocked(boolean locked) {
		clientLocked = locked;
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		LOCKED.clear();
		RESTORE.clear();
	}
}
