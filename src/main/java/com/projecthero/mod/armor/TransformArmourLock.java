package com.projecthero.mod.armor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

import com.projecthero.mod.network.ArmourLockPayload;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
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
 * player's feet (no despawn timer) and a chat line says so. Nothing is destroyed and nothing is put back on afterwards.</li>
 * <li><b>Putting armour on while transformed:</b> refused everywhere -- right-click ({@code TransformArmourLockMixin} on
 * {@code ArmorItem.use}), the inventory screen, shift-click and hot-key swaps ({@code ArmorSlot.mayPlace}) and dispensers
 * ({@code MobCanWearArmorEntitySelector}). Anything else that sneaks a piece in (Creative inventory, commands, other mods) is undone on the
 * next tick by {@link #tick}. An action-bar line says why.</li>
 * <li><b>Not blocked:</b> anything that isn't an {@link ArmorItem} (elytra, carved pumpkins, mob heads), the Potara Earring ({@link #lockable}) and the power's own
 * costume pieces when they are real armour stacks ({@link Source#ownCostume}).</li>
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
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LOCKED.remove(handler.getPlayer().getUUID()));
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
		if (!lockable(stack)) {
			return false;
		}
		if (p.level().isClientSide) {
			return clientLocked && isLocalPlayer(p) && !anyOwnCostume(stack);
		}
		Source s = activeSource(p);
		return s != null && !s.ownCostume().test(stack);
	}

	/**
	 * Is this the kind of thing the rule takes off: an {@link ArmorItem} (vanilla or modded armour, the turtle shell). Elytra, pumpkins and
	 * heads aren't armour items; the Potara Earring is, but it's jewellery, so it stays.
	 */
	public static boolean lockable(ItemStack stack) {
		return !stack.isEmpty() && stack.getItem() instanceof ArmorItem
				&& !(stack.getItem() instanceof com.projecthero.mod.saiyan.potara.PotaraEarringItem);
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

	/** Server: an equip was refused -- say why, and resend the inventory so the client's guess is undone. */
	public static void refused(ServerPlayer p) {
		Source s = activeSource(p);
		p.displayClientMessage(message(s), true);
		p.inventoryMenu.sendAllDataToRemote();
		if (p.containerMenu != p.inventoryMenu) {
			p.containerMenu.sendAllDataToRemote();
		}
	}

	private static Component message(Source s) {
		Component power = Component.translatable("projecthero.armour_lock.power." + (s == null ? "generic" : s.id()));
		return Component.translatable("message.projecthero.armour_lock.refused", power).withStyle(ChatFormatting.RED);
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
			return 0;
		}
		int off = 0;
		int dropped = 0;
		for (EquipmentSlot slot : SLOTS) {
			ItemStack worn = p.getItemBySlot(slot);
			if (!lockable(worn) || s.ownCostume().test(worn)) {
				continue;
			}
			p.setItemSlot(slot, ItemStack.EMPTY);
			off++;
			if (!p.getInventory().add(worn) || !worn.isEmpty()) {
				ItemEntity e = p.drop(worn, false, true);
				if (e != null) {
					e.setUnlimitedLifetime();
					e.setNoPickUpDelay(); // it's theirs: walk over it once there's room
				}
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
	}
}
