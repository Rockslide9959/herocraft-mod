package com.projecthero.mod.client.mixin;

import java.util.Map;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.platform.InputConstants;
import com.projecthero.mod.client.PowerKeyClash;

import net.minecraft.client.KeyMapping;

/**
 * v0.18.7: vanilla gives a key press to only the one mapping {@code MAP} holds for that key, so a power key sharing a key with
 * another mapping (C with Save Toolbar Activator) could never fire. After vanilla's own dispatch, every Project Hero mapping and
 * hotbar activator bound to the same key gets the press and the held state too. See {@link PowerKeyClash}.
 */
@Mixin(KeyMapping.class)
public abstract class KeyMappingFanOutMixin {
	@Shadow
	@Final
	private static Map<InputConstants.Key, KeyMapping> MAP;

	@Shadow
	private int clickCount;

	@Inject(method = "click", at = @At("TAIL"))
	private static void projecthero$clickShared(InputConstants.Key key, CallbackInfo ci) {
		KeyMapping owner = MAP.get(key);
		for (KeyMapping m : PowerKeyClash.fanOutTargets()) {
			if (m != owner && PowerKeyClash.boundTo(m, key)) {
				((KeyMappingFanOutMixin) (Object) m).clickCount++;
			}
		}
	}

	@Inject(method = "set", at = @At("TAIL"))
	private static void projecthero$setShared(InputConstants.Key key, boolean held, CallbackInfo ci) {
		KeyMapping owner = MAP.get(key);
		for (KeyMapping m : PowerKeyClash.fanOutTargets()) {
			if (m != owner && PowerKeyClash.boundTo(m, key)) {
				m.setDown(held);
			}
		}
	}
}
