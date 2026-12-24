package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.antman.AntManLock;

import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.11: the creative inventory writes slots straight from the client; while he is tiny ({@link AntManLock}) a write that would
 * replace a worn Ant-Man piece (inventory-menu slots 5-8 are the armour) is refused and his inventory resent.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class AntManCreativeSlotMixin {
	@Shadow
	public ServerPlayer player;

	@Inject(method = "handleSetCreativeModeSlot", at = @At("HEAD"), cancellable = true)
	private void projecthero$antManSuitStaysOnWhileTiny(ServerboundSetCreativeModeSlotPacket packet, CallbackInfo ci) {
		int slot = packet.slotNum();
		if (slot < 5 || slot > 8 || player == null || !player.server.isSameThread()) {
			return;
		}
		ItemStack worn = player.inventoryMenu.getSlot(slot).getItem();
		if (AntManLock.locks(player, worn) && !ItemStack.matches(worn, packet.itemStack())) {
			AntManLock.refused(player);
			player.inventoryMenu.sendAllDataToRemote();
			ci.cancel();
		}
	}
}
