package com.projecthero.mod.client.antman;

import com.projecthero.mod.antman.AntMan;
import com.projecthero.mod.antman.AntManItems;
import com.projecthero.mod.antman.entity.AntKind;
import com.projecthero.mod.antman.entity.AntManEntityTypes;
import com.projecthero.mod.antman.network.AntManActionPayload;
import com.projecthero.mod.antman.network.AntManShakePayload;
import com.projecthero.mod.client.ModKeyBindings;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/**
 * v0.18.11: Ant-Man's client side -- the suit layer, the four ants' renderers, the mushrooms' cut-out look, the HUD, the
 * afterimages, Giant-Man's camera tremor, and the suit's own keys: while it owns them H shrinks / unshrinks, Shift+H grows to
 * Giant-Man / back, N folds the helmet; the power selector waits until the suit comes off (the Falcon's terms).
 */
public final class AntManClient {
	private static int shakeTicks;
	private static float shakeStrength;
	private static float shakeYaw, shakePitch;

	private AntManClient() {
	}

	public static void initialize() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
			if (entityRenderer instanceof PlayerRenderer playerRenderer) {
				helper.register(new AntManLayer(playerRenderer));
			}
		});
		for (AntKind kind : AntKind.values()) {
			EntityRendererRegistry.register(AntManEntityTypes.type(kind), ctx -> new AntRenderer(ctx, kind));
		}
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(), AntManItems.RED_MUSHROOM_BLOCK, AntManItems.BLUE_MUSHROOM_BLOCK,
				AntManItems.PYM_WORKBENCH, AntManItems.ANTHILL);
		HudRenderCallback.EVENT.register(AntManHud::render);
		WorldRenderEvents.AFTER_ENTITIES.register(AntManAfterimages::render);
		ClientPlayNetworking.registerGlobalReceiver(AntManShakePayload.TYPE, (payload, context) -> {
			shakeTicks = Math.max(shakeTicks, payload.ticks());
			shakeStrength = Math.max(shakeStrength, payload.strength());
		});
		ClientTickEvents.END_CLIENT_TICK.register(AntManClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			AntManAfterimages.clearSessionState();
			shakeTicks = 0;
			shakeYaw = shakePitch = 0f;
		});
	}

	/**
	 * While the suit owns the keys: H / Shift+H / N are the suit's (the user assigned them), the power selector waits, and the
	 * Primary's own key handlers skip this tick; the six ability keys go to the Ant-Man kit (AbilityRouter).
	 */
	public static boolean swallowHeroKeys(Minecraft client) {
		if (client.player == null || !AntMan.ownsKeys(client.player)) {
			return false;
		}
		while (ModKeyBindings.POWER_SELECT.consumeClick()) {
			if (client.screen == null) {
				ClientPlayNetworking.send(new AntManActionPayload(client.options.keyShift.isDown() ? AntManActionPayload.Action.GIANT
						: AntManActionPayload.Action.SHRINK));
			}
		}
		while (ModKeyBindings.MAX_STEEL_TRANSFORM.consumeClick()) {
			if (client.screen == null) {
				ClientPlayNetworking.send(new AntManActionPayload(AntManActionPayload.Action.HELMET));
			}
		}
		return true;
	}

	/** Giant-Man's stomp, landing and clap: a short tremor that settles back where the view was. */
	private static void tick(Minecraft mc) {
		if (mc.player == null) {
			shakeTicks = 0;
			return;
		}
		if (shakeTicks <= 0 && shakeYaw == 0f && shakePitch == 0f) {
			return;
		}
		float yaw = 0f, pitch = 0f;
		if (shakeTicks > 0) {
			float k = shakeStrength * Math.min(1f, shakeTicks / 8f) * 1.6f;
			yaw = (mc.player.getRandom().nextFloat() - 0.5f) * k;
			pitch = (mc.player.getRandom().nextFloat() - 0.5f) * k;
			shakeTicks--;
			if (shakeTicks == 0) {
				shakeStrength = 0f;
			}
		}
		mc.player.setYRot(mc.player.getYRot() + yaw - shakeYaw);
		mc.player.setXRot(mc.player.getXRot() + pitch - shakePitch);
		shakeYaw = yaw;
		shakePitch = pitch;
	}
}
