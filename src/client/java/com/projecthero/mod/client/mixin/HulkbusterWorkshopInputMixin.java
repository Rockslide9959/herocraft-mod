package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.ironman.hulkbuster1.WorkshopView;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Hulkbuster I: the pilot stands (or hangs) still while the workshop pod has them; looking round stays free. */
@Mixin(KeyboardInput.class)
public abstract class HulkbusterWorkshopInputMixin {
	@Inject(method = "tick", at = @At("RETURN"))
	private void projecthero$workshopHold(boolean slow, float factor, CallbackInfo ci) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || !WorkshopView.locks(player)) {
			return;
		}
		Input in = (Input) (Object) this;
		in.forwardImpulse = 0f;
		in.leftImpulse = 0f;
		in.up = false;
		in.down = false;
		in.left = false;
		in.right = false;
		in.jumping = false;
		in.shiftKeyDown = false;
		Vec3 v = player.getDeltaMovement();
		player.setDeltaMovement(0.0, WorkshopView.hovering(player) ? 0.0 : Math.min(0.0, v.y), 0.0);
		player.setSprinting(false);
	}
}
