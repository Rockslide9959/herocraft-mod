package com.projecthero.mod.ironman.gear;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.11 (user: "make it return to your inventory when a player dies or fall on the floor if the inventory is full"): what a player wore in
 * a Stark slot of their own when they died without keepInventory: Stark Gear, a nanotech suit folded into its chest unit, the suit under a
 * Hulkbuster. It used to drop where they died, where lava, the void or five minutes took it. Now it waits on the player
 * ({@link ModAttachments#KEPT_ON_DEATH}, saved) and is in their inventory as soon as they are back; what doesn't fit lies at their feet and
 * never despawns.
 */
public final class KeptOnDeath {
	private KeptOnDeath() {
	}

	/** After Fabric has carried the attachments over to the new player: it does so in this same event, before or after us as the mods happen to load. */
	public static final net.minecraft.resources.ResourceLocation RESPAWNED = com.projecthero.mod.ProjectHeroMod.id("respawned");

	static void initialize() {
		ServerPlayerEvents.AFTER_RESPAWN.addPhaseOrdering(net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE, RESPAWNED);
		ServerPlayerEvents.AFTER_RESPAWN.register(RESPAWNED, (old, now, alive) -> give(now));
	}

	/** Keep {@code stack} for {@code player} until they are alive again. */
	public static void keep(ServerPlayer player, ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}
		List<ItemStack> all = new ArrayList<>(player.getAttachedOrElse(ModAttachments.KEPT_ON_DEATH, List.of()));
		all.add(stack.copy());
		player.setAttached(ModAttachments.KEPT_ON_DEATH, List.copyOf(all));
	}

	/** Hand everything back, once they are alive. Also every tick, for someone who logged out on the death screen. */
	public static void give(ServerPlayer player) {
		List<ItemStack> all = player.getAttachedOrElse(ModAttachments.KEPT_ON_DEATH, List.of());
		if (all.isEmpty() || !player.isAlive() || player.isSpectator()) {
			return;
		}
		player.removeAttached(ModAttachments.KEPT_ON_DEATH); // first: nothing may ever come back twice
		boolean dropped = false;
		for (ItemStack kept : all) {
			ItemStack stack = kept.copy();
			if (!player.getInventory().add(stack) || !stack.isEmpty()) {
				ItemEntity item = new ItemEntity(player.level(), player.getX(), player.getY() + 0.3, player.getZ(), stack, 0, 0.1, 0);
				item.setDefaultPickUpDelay();
				item.setUnlimitedLifetime();
				player.level().addFreshEntity(item);
				dropped = true;
			}
		}
		player.displayClientMessage(Component.translatable(dropped ? "message.projecthero.stark_gear.returned_floor" : "message.projecthero.stark_gear.returned")
				.withStyle(ChatFormatting.AQUA), true);
	}
}
