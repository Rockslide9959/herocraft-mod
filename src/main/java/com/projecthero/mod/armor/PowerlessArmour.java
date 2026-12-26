package com.projecthero.mod.armor;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.network.PowerlessArmourPayload;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.8 (user: "players with powers cant wear the added armours like the celestial armour and vibranium armour and hero alloy armour
 * ... the armours are made for people without powers"). The mod's craftable armour sets are for players without powers:
 *
 * <ul>
 * <li><b>Blocked sets</b> ({@link #powerlessOnly}): Hero Alloy, Vibranium and Celestial (the gear tiers), Star Alloy, Crimsonite (the Mars gladiators' set) and, v0.18.11 (user:
 * "Only without a power"), Viltrumite Battle Armour with the Regent's Cuirass. Picked by armour material, so every piece of
 * a set counts. Power Armour, hero suits (Iron Man, the Superman / Sentry / Undead suits and the rest), vanilla and other mods' armour
 * are not touched. v0.18.11 (user): nor is the Space Suit, which anyone can wear.</li>
 * <li><b>Who counts as powered</b> ({@link #powered}): the same rule as the Grimoire's "a player with any power" -- any Hero-Tier power
 * (Primary powers, the Miraculous, Quirks, the Omnitrix, Stands...), any experimental mutation, a bonded Symbiote
 * ({@link HeroTiers#hasAnyPower}), or the Falcon kit.</li>
 * <li><b>Putting one on:</b> refused by every route {@link TransformArmourLock} already guards (right-click, the inventory's armour slots,
 * shift-click and number keys, dispensers), through {@link TransformArmourLock#refuses}, with an action-bar line.</li>
 * <li><b>Already wearing one</b> (gaining a power, logging in, respawning, a command or other code that puts it on): every tick
 * ({@link #tick}) it comes off into the inventory, or drops at the player's feet when there is no room (no despawn timer).</li>
 * </ul>
 *
 * <p>The server decides; the client is told whether the local player counts as powered ({@link PowerlessArmourPayload}) so its own guess
 * of a click agrees and the armour slot never flickers. {@link #POWERED} holds UUIDs only and is cleared on disconnect and in
 * {@code ServerStateReset}.
 */
public final class PowerlessArmour {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	/** Players the server last told "powered" (UUIDs only). */
	private static final Set<UUID> POWERED = new HashSet<>();
	/** Client side: does the local player count as powered (set by {@link PowerlessArmourPayload}). */
	private static volatile boolean clientPowered;

	private PowerlessArmour() {
	}

	public static void initialize() {
		PayloadTypeRegistry.playS2C().register(PowerlessArmourPayload.TYPE, PowerlessArmourPayload.CODEC);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> POWERED.remove(handler.getPlayer().getUUID()));
	}

	/** The armour materials made for players without powers. */
	private static List<Holder<ArmorMaterial>> materials() {
		return List.of(com.projecthero.mod.gear.GearMaterials.HERO_ALLOY, com.projecthero.mod.gear.GearMaterials.VIBRANIUM,
				com.projecthero.mod.gear.GearMaterials.CELESTIAL,
				com.projecthero.mod.space.gear.SpaceGear.STAR_ALLOY, com.projecthero.mod.space.mars.fighters.GladiatorGear.MATERIAL,
				com.projecthero.mod.viltrumite.gear.ViltrumGear.MATERIAL, com.projecthero.mod.viltrumite.gear.ViltrumGear.REGENT_MATERIAL);
	}

	/** Is this a piece of one of the sets made for players without powers? */
	public static boolean powerlessOnly(ItemStack stack) {
		if (stack.isEmpty() || !(stack.getItem() instanceof ArmorItem a)) {
			return false;
		}
		if (a instanceof com.projecthero.mod.gear.GearArmorItem) {
			return true;
		}
		Holder<ArmorMaterial> m = a.getMaterial();
		for (Holder<ArmorMaterial> h : materials()) {
			if (h.equals(m) || (h.unwrapKey().isPresent() && m.is(h.unwrapKey().get()))) {
				return true;
			}
		}
		return false;
	}

	/** Has any power at all (server side): the Grimoire's rule. */
	public static boolean powered(ServerPlayer p) {
		try {
			return HeroTiers.hasAnyPower(p) || com.projecthero.mod.falcon.Falcon.hasPower(p);
		} catch (RuntimeException e) {
			return false; // a power's state check must never take the armour rule (or the tick) down with it
		}
	}

	/** Would putting {@code stack} on be refused for {@code p} because it is powerless-only armour and they have a power? */
	public static boolean refuses(Player p, ItemStack stack) {
		if (p.isSpectator() || !powerlessOnly(stack)) {
			return false;
		}
		if (p.level().isClientSide) {
			return clientPowered && p.isLocalPlayer();
		}
		return p instanceof ServerPlayer sp && powered(sp);
	}

	public static Component refusedMessage() {
		return Component.translatable("message.projecthero.powerless_armour.refused").withStyle(ChatFormatting.RED);
	}

	/**
	 * Every player, every server tick, after the powers have ticked: tell the client when "powered" changes, and while powered move any
	 * powerless-only armour out of the armour slots. Returns how many pieces came off.
	 */
	public static int tick(ServerPlayer p) {
		boolean wearing = false;
		for (EquipmentSlot slot : SLOTS) {
			if (powerlessOnly(p.getItemBySlot(slot))) {
				wearing = true;
				break;
			}
		}
		// the power check only runs when it matters: a blocked piece is on, or the client is due its flag
		if (!wearing && p.tickCount % 10 != 0) {
			return 0;
		}
		boolean now = !p.isSpectator() && powered(p);
		boolean before = now ? !POWERED.add(p.getUUID()) : POWERED.remove(p.getUUID());
		if (now != before || p.tickCount % 100 == 0) {
			sync(p, now);
		}
		if (!now || !wearing) {
			return 0;
		}
		int off = 0;
		int dropped = 0;
		for (EquipmentSlot slot : SLOTS) {
			ItemStack worn = p.getItemBySlot(slot);
			if (!powerlessOnly(worn)) {
				continue;
			}
			p.setItemSlot(slot, ItemStack.EMPTY);
			off++;
			if (stow(p, worn)) {
				dropped++;
			}
		}
		if (off > 0) {
			p.displayClientMessage(Component.translatable(dropped > 0 ? "message.projecthero.powerless_armour.dropped"
					: "message.projecthero.powerless_armour.off").withStyle(ChatFormatting.RED), true);
			p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.PLAYERS, 0.6f, 0.7f);
			p.inventoryMenu.broadcastChanges();
		}
		return off;
	}

	/** Into the inventory; with no room, at the player's feet with no despawn timer. Returns true if it dropped. */
	private static boolean stow(ServerPlayer p, ItemStack worn) {
		// v0.18.11: only into a free slot -- with a full inventory, add() on a player in creative deletes the piece and says it fit
		if (p.getInventory().getFreeSlot() >= 0 && p.getInventory().add(worn) && worn.isEmpty()) {
			return false;
		}
		ItemEntity e = p.drop(worn, false, true);
		if (e != null) {
			e.setUnlimitedLifetime();
			e.setPickUpDelay(40); // not straight back into the full inventory's way: it's theirs once there's room
		}
		return true;
	}

	private static void sync(ServerPlayer p, boolean powered) {
		try {
			if (p.connection != null && ServerPlayNetworking.canSend(p, PowerlessArmourPayload.TYPE)) {
				ServerPlayNetworking.send(p, new PowerlessArmourPayload(powered));
			}
		} catch (RuntimeException e) {
			// a gametest mock player has no real connection
		}
	}

	/** Client receiver. */
	public static void setClientPowered(boolean powered) {
		clientPowered = powered;
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		POWERED.clear();
	}
}
