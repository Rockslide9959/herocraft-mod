package com.projecthero.mod.client.antman;

import com.projecthero.mod.antman.AntMan;
import com.projecthero.mod.antman.AntManConfig;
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
		HudRenderCallback.EVENT.register(AnthillHud::render); // v0.18.11 round 10: the anthill's saturation bar
		WorldRenderEvents.AFTER_ENTITIES.register(AntManAfterimages::render);
		ClientPlayNetworking.registerGlobalReceiver(AntManShakePayload.TYPE, (payload, context) -> {
			shakeTicks = Math.max(shakeTicks, payload.ticks());
			shakeStrength = Math.max(shakeStrength, payload.strength());
		});
		ClientTickEvents.END_CLIENT_TICK.register(AntManClient::tick);
		net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry.INSTANCE.register(AntManItems.HANK_MINIATURE, new MiniatureSuitRenderer());
		net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry.INSTANCE.register(AntManItems.SCOTT_MINIATURE, new MiniatureSuitRenderer());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			AntManAfterimages.clearSessionState();
			cDown = false;
			shakeTicks = 0;
			shakeYaw = shakePitch = 0f;
		});
	}

	/**
	 * v0.18.11 round 10 (the user's layout): with the full suit on, H shrinks it into its miniature (the power selector waits until it
	 * is off) and N folds the helmet; the Primary's own key handlers skip this tick; the six ability keys go to the Ant-Man kit
	 * (AbilityRouter), except C, which {@link #handleC} reads here.
	 */
	public static boolean swallowHeroKeys(Minecraft client) {
		if (client.player == null || !AntMan.ownsH(client.player)) {
			return false;
		}
		while (ModKeyBindings.POWER_SELECT.consumeClick()) {
			if (client.screen == null) {
				ClientPlayNetworking.send(new AntManActionPayload(AntManActionPayload.Action.SUIT));
			}
		}
		while (ModKeyBindings.MAX_STEEL_TRANSFORM.consumeClick()) {
			if (client.screen == null && AntMan.ownsKeys(client.player)) {
				ClientPlayNetworking.send(new AntManActionPayload(AntManActionPayload.Action.HELMET));
			}
		}
		return true;
	}

	private static boolean cDown;
	private static boolean cShift;
	private static int cTicks;
	private static boolean cWheel;

	/**
	 * C while the suit owns the keys (v0.18.11 round 10, user: "calling ants on shift+C and ant command on C and holding C pulls up a
	 * command wheel"): Shift+C goes to the kit as usual (true = leave it to the normal key loop); a plain tap is Ant Command, sent when
	 * C comes up; held {@link AntManConfig#WHEEL_HOLD_TICKS} it opens the {@link AntManWheelScreen} and nothing else is sent.
	 */
	public static boolean handleC(Minecraft client, net.minecraft.client.KeyMapping key) {
		if (client.player == null || !AntMan.ownsKeys(client.player)) {
			cDown = false;
			return false;
		}
		boolean clicked = false;
		while (key.consumeClick()) {
			clicked = true;
		}
		boolean down = key.isDown();
		if (!cDown) {
			if (!clicked && !down) {
				return true;
			}
			cDown = true;
			cShift = client.options.keyShift.isDown();
			cTicks = 0;
			cWheel = false;
			if (cShift) {
				ClientPlayNetworking.send(new com.projecthero.mod.network.AbilityInputPayload(6, true, true, 0));
				ClientPlayNetworking.send(new com.projecthero.mod.network.AbilityInputPayload(6, false));
			}
		}
		if (down) {
			cTicks++;
			if (!cShift && !cWheel && cTicks >= AntManConfig.WHEEL_HOLD_TICKS && client.screen == null) {
				cWheel = true;
				client.setScreen(new AntManWheelScreen());
			}
			return true;
		}
		// let go
		if (!cShift && !cWheel) {
			ClientPlayNetworking.send(new AntManActionPayload(AntManActionPayload.Action.COMMAND));
		}
		cDown = false;
		return true;
	}

	/** The wheel is open off this C hold: the screen-opened cleanup must not send C's release. */
	public static boolean cHeld() {
		return cDown;
	}

	/** Giant-Man's stomp, landing and clap: a short tremor that settles back where the view was. */
	/**
	 * Round 10: a subtle mark over what a giant's moves would hit (the same {@link com.projecthero.mod.antman.GiantAim} the server
	 * uses): a few faint sparks over its head, only for him.
	 */
	private static void highlight(Minecraft mc) {
		var p = mc.player;
		if (p.tickCount % 3 != 0 || !AntMan.ownsKeys(p) || !AntMan.giant(p) || mc.level == null) {
			return;
		}
		double reach = com.projecthero.mod.antman.GiantAim.reach(p, 6.0 * Math.sqrt(Math.max(1.0, p.getScale() / AntManConfig.MOVE_BASE_SCALE)));
		var near = mc.level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, p.getBoundingBox().inflate(reach),
				e -> e != p && e.isAlive() && !(e instanceof com.projecthero.mod.antman.entity.AntEntity a && p.getUUID().equals(a.getOwnerUUID()))
						&& !(e instanceof net.minecraft.world.entity.decoration.ArmorStand));
		var aim = com.projecthero.mod.antman.GiantAim.aim(p, reach - p.getEyeHeight() * 1.1, 1.5, near);
		if (aim.target() != null) {
			var t = aim.target();
			mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, t.getX(), t.getBoundingBox().maxY + 0.35, t.getZ(), 0, 0.02, 0);
		}
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null) {
			shakeTicks = 0;
			return;
		}
		highlight(mc);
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
