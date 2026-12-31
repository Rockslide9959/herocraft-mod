package com.projecthero.mod.ironman.item;

import com.projecthero.mod.ironman.HulkbusterHealth;
import com.projecthero.mod.ironman.HulkbusterInnerSuit;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.ability.era1.EraOneAttache;

import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * v0.18.11 (user: "i want to be able to put iron into a broken suitcase in order to repair it enough to be worn again"): Iron Ingots
 * mend the suit in a Stark attache case, {@link #PER_INGOT} of its integrity each, up to {@link #LIMIT}. Click the case in the
 * inventory with ingots on the cursor (left: all it can use, right: one), or right-click with a broken case in the hand. The rest is
 * a Suit Platform's work. Every piece in the case gets the same stamp; the charge is left alone.
 */
public final class AttacheRepair {
	public static final float PER_INGOT = 0.05f, LIMIT = 0.25f;

	private AttacheRepair() {
	}

	/** The integrity of the suit in {@code c}, 0 to 1; -1 for an empty case. */
	public static float share(ItemStack c) {
		String suit = EraOneAttache.suitId(c);
		ItemStack ref = suit == null ? ItemStack.EMPTY : EraOneAttache.reference(c);
		return ref.isEmpty() ? -1f : IronManEnergy.stackIntegrity(ref, suit) / Math.max(1f, IronManEnergy.maxIntegrity(suit));
	}

	public static boolean broken(ItemStack c) {
		return share(c) == 0f;
	}

	/** How many ingots the case can still use. */
	public static int room(ItemStack c) {
		float share = share(c);
		return share < 0f ? 0 : Math.max(0, (int) Math.ceil((LIMIT - share) / PER_INGOT - 1.0e-3f));
	}

	/** {@code ingots} into the case. Returns how many it used. */
	static int mend(ItemStack c, int ingots) {
		int used = Math.min(room(c), ingots);
		if (used <= 0) {
			return 0;
		}
		String suit = EraOneAttache.suitId(c);
		float next = Math.min(LIMIT, share(c) + used * PER_INGOT) * IronManEnergy.maxIntegrity(suit);
		NonNullList<ItemStack> slots = SuitcaseContents.read(c);
		for (ItemStack piece : slots) {
			if (!piece.isEmpty()) {
				IronManEnergy.stampStack(piece, IronManEnergy.stackEnergy(piece, suit), next);
			}
		}
		SuitcaseContents.write(c, slots);
		return used;
	}

	/** Ingots on the cursor, clicked on the case (both sides run this; the server's result counts). True if the click was used up. */
	static boolean click(Player player, ItemStack c, ItemStack ingots, boolean one) {
		if (!ingots.is(Items.IRON_INGOT) || c.getCount() != 1 || room(c) == 0) {
			return false; // an ordinary click
		}
		if (HulkbusterInnerSuit.wearingOuter(player)) {
			if (player instanceof ServerPlayer sp) {
				HulkbusterHealth.refusesRepairs(sp);
			}
			return true;
		}
		if (player instanceof ServerPlayer sp && EraOneAttache.unfolding(sp)) {
			return true; // its pieces are on their way out
		}
		int used = mend(c, one ? 1 : ingots.getCount());
		if (!player.hasInfiniteMaterials()) {
			ingots.shrink(used);
		}
		player.playSound(SoundEvents.SMITHING_TABLE_USE, 0.5f, 1.3f);
		if (player instanceof ServerPlayer sp) {
			told(sp, c);
		}
		return true;
	}

	/** Right-click with a broken case in the hand: iron out of the pack goes in, or a word about what it needs. True if it was broken. */
	static boolean use(ServerPlayer player, ItemStack c) {
		if (!broken(c)) {
			return false;
		}
		if (HulkbusterHealth.refusesRepairs(player)) {
			return true;
		}
		Inventory inv = player.getInventory();
		int carried = player.hasInfiniteMaterials() ? room(c) : inv.countItem(Items.IRON_INGOT);
		int used = mend(c, carried);
		if (used == 0) {
			say(player, Component.translatable("message.projecthero.ironman.case.needs_iron").withStyle(ChatFormatting.RED));
			return true;
		}
		if (!player.hasInfiniteMaterials()) {
			inv.clearOrCountMatchingItems(s -> s.is(Items.IRON_INGOT), used, player.inventoryMenu.getCraftSlots());
		}
		player.containerMenu.broadcastChanges();
		var level = player.serverLevel();
		level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.45f, 1.3f);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 0.9, player.getZ(), 10, 0.3, 0.2, 0.3, 0.1);
		told(player, c);
		return true;
	}

	private static void told(ServerPlayer player, ItemStack c) {
		boolean done = room(c) == 0;
		say(player, Component.translatable("message.projecthero.ironman.case." + (done ? "limit" : "repaired"), Math.round(share(c) * 100f)).withStyle(ChatFormatting.AQUA));
	}

	private static void say(ServerPlayer player, Component line) {
		player.displayClientMessage(line, true);
	}
}
