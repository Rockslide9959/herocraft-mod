package com.projecthero.mod.client.arthur;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.arthur.StoneTrial;
import com.projecthero.mod.arthur.network.StoneTrialPayload;
import com.projecthero.mod.client.gui.VanillaHud;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 the Trial of the Stone, client side ({@link StoneTrial} decides everything): the Worthiness bar (a plain Meter bar with the
 * gold zone and the sweeping marker, three step pips and a wrapped hint), right-click during the trial (sent as a
 * {@link StoneTrialPayload.Press} with the marker the player saw, and kept from vanilla), and the two-handed grip pose on anyone
 * holding a hilt ({@code StoneGripPoseMixin}).
 */
public final class StoneTrialClient {
	private StoneTrialClient() {
	}

	private static StoneTrialPayload trial;
	/** The last press's result and when (client ticks), for the bar's flash. */
	private static int flash;
	private static long flashAt = -100;
	private static long clientTicks;
	private static final Map<Integer, BlockPos> GRIPS = new HashMap<>();

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(StoneTrialPayload.TYPE, (payload, context) -> context.client().execute(() -> {
			trial = payload.active() ? payload : null;
			if (payload.result() != StoneTrialPayload.NONE) {
				flash = payload.result();
				flashAt = clientTicks;
			}
		}));
		ClientPlayNetworking.registerGlobalReceiver(StoneTrialPayload.Grip.TYPE, (payload, context) -> context.client().execute(() -> {
			if (payload.gripping()) {
				GRIPS.put(payload.entityId(), payload.pos());
			} else {
				GRIPS.remove(payload.entityId());
			}
		}));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			trial = null;
			GRIPS.clear();
		});
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
			trial = null;
			GRIPS.clear();
		});
		// START: before vanilla handles the use key, so a press during the trial goes to the trial only
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			clientTicks++;
			if (trial == null || client.player == null || client.level == null) {
				return;
			}
			boolean pressed = false;
			while (client.options.keyUse.consumeClick()) {
				pressed = true;
			}
			if (pressed && client.screen == null) {
				ClientPlayNetworking.send(new StoneTrialPayload.Press(marker(client, 0f)));
			}
		});
		HudRenderCallback.EVENT.register(StoneTrialClient::render);
	}

	/** Whether the local player is mid-trial. */
	public static boolean active() {
		return trial != null;
	}

	/** The local player's trial (null when none). */
	public static StoneTrialPayload current() {
		return trial;
	}

	/** The marker the local player sees now (0..1). */
	public static float marker(Minecraft mc, float partial) {
		StoneTrialPayload t = trial;
		if (t == null || mc.level == null) {
			return 0f;
		}
		return StoneTrial.marker(mc.level.getGameTime() - t.stepStart() + partial, t.period());
	}

	private static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		StoneTrialPayload t = trial;
		boolean flashing = clientTicks - flashAt < 16 && flash != StoneTrialPayload.NONE;
		if ((t == null && !flashing) || mc.options.hideGui || mc.player == null) {
			return;
		}
		Font font = mc.font;
		int w = 140;
		int x = (g.guiWidth() - w) / 2;
		int y = g.guiHeight() / 2 - 44; // above the crosshair: the action bar and the hotbar keep the space below
		// the label and the step pips
		Component label = Component.translatable("hud.projecthero.arthur.worthiness");
		g.drawString(font, label, x, y - 11, 0xFFE9C46A, true);
		int steps = StoneTrial.STEPS;
		int done = t != null ? t.step() : flash == StoneTrialPayload.WON ? steps : 0;
		for (int i = 0; i < steps; i++) {
			int px = x + w - (steps - i) * 9;
			int c = i < done ? 0xFFFFD34E : 0xFF555555;
			g.fill(px, y - 9, px + 6, y - 3, 0xFF000000);
			g.fill(px + 1, y - 8, px + 5, y - 4, c);
		}
		// the bar: plain Meter, empty; then the gold zone and the marker on it
		VanillaHud.bar(g, x, y, w, 0f, 0xFFFFFFFF);
		if (t != null) {
			int zx0 = x + Math.round(w * (t.zone() - t.width() / 2f));
			int zx1 = x + Math.round(w * (t.zone() + t.width() / 2f));
			g.fill(zx0, y, zx1, y + 5, 0xC0FFC21A);
			g.fill(zx0, y - 1, zx1, y, 0xFFFFE27A);
			g.fill(zx0, y + 5, zx1, y + 6, 0xFFB8860B);
			float m = marker(mc, delta.getGameTimeDeltaPartialTick(false));
			int mx = x + Math.round(w * m);
			g.fill(mx - 1, y - 3, mx + 2, y + 8, 0xFF000000);
			g.fill(mx, y - 2, mx + 1, y + 7, 0xFFFFFFFF);
		}
		if (flashing) {
			int a = (int) (Mth.clamp(1f - (clientTicks - flashAt) / 16f, 0f, 1f) * 140);
			int rgb = flash == StoneTrialPayload.MISSED ? 0x802020 : 0xFFD34E;
			g.fill(x - 1, y - 1, x + w + 1, y + 6, (a << 24) | rgb);
		}
		// the hint, wrapped to the bar's width
		Component hint = Component.translatable("hud.projecthero.arthur.worthiness_hint");
		List<FormattedCharSequence> lines = font.split(hint, w);
		int ly = y + 10;
		for (FormattedCharSequence line : lines) {
			g.drawString(font, line, x + (w - font.width(line)) / 2, ly, 0xFFBBBBBB, true);
			ly += 10;
		}
	}

	/** The two-handed grip on the hilt: both arms reach forward and down, hands together, while this player holds a hilt. */
	public static void pose(Player player, HumanoidModel<?> model) {
		BlockPos pos = GRIPS.get(player.getId());
		if (pos == null) {
			return;
		}
		// the hilt is about 1.6 blocks above the stone's foot; aim the arms at it from the shoulders
		Vec3 hilt = Vec3.atBottomCenterOf(pos).add(0, 1.6, 0);
		Vec3 shoulder = player.position().add(0, 1.35, 0);
		Vec3 d = hilt.subtract(shoulder);
		float down = (float) Math.atan2(-d.y, Math.max(0.2, d.horizontalDistance()));
		float pitch = -Mth.HALF_PI + Mth.clamp(down, -0.6f, 0.9f);
		model.rightArm.xRot = pitch;
		model.leftArm.xRot = pitch;
		model.rightArm.yRot = -0.35f;
		model.leftArm.yRot = 0.35f;
		model.rightArm.zRot = 0f;
		model.leftArm.zRot = 0f;
	}
}
