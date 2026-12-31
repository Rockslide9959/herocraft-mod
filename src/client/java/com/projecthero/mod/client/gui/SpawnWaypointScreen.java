package com.projecthero.mod.client.gui;

import java.util.List;

import com.projecthero.mod.waypoint.SpawnWaypoint;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * v0.18.11 (user): the small window after getting up from a bed that is now your spawn point: a waypoint there, or not now. Esc is
 * "Not now"; a window that something else closes (a portal, dying) gives no answer. The server asks ({@link SpawnWaypoint}).
 */
public final class SpawnWaypointScreen extends Screen {
	private static final int GOLD = 0xFFE8C766, GOLD_DIM = 0xFF8C7536, TEXT = 0xFFE8ECF8, MUTED = 0xFF8D94AD;
	/** How long a question waits for another window to close. */
	private static final int WAIT = 600;

	private static SpawnWaypoint.Ask waiting;
	private static int waited;

	private final boolean move;
	private List<FormattedCharSequence> question = List.of(), later = List.of();
	private int w, h;

	private SpawnWaypointScreen(boolean move) {
		super(Component.translatable("screen.projecthero.spawn_waypoint.title"));
		this.move = move;
	}

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(SpawnWaypoint.Ask.TYPE, (a, ctx) -> {
			waiting = a;
			waited = 0;
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(() -> waiting = null));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (waiting == null) {
				return;
			}
			if (mc.player == null || !mc.player.isAlive() || ++waited > WAIT) {
				waiting = null;
			} else if (mc.screen == null && !mc.player.isSleeping()) {
				mc.setScreen(new SpawnWaypointScreen(waiting.move()));
				waiting = null;
			}
		});
	}

	private String key(String end) {
		return "screen.projecthero.spawn_waypoint." + (move ? "move" : "create") + end;
	}

	@Override
	protected void init() {
		w = Math.min(220, this.width - 16);
		question = this.font.split(Component.translatable(key("")), w - 24);
		later = this.font.split(Component.translatable("screen.projecthero.spawn_waypoint.later"), w - 24);
		h = 24 + question.size() * 10 + 4 + later.size() * 10 + 6 + 18 + 8;
		int half = (w - 24 - 4) / 2;
		int by = top() + h - 26;
		addRenderableWidget(Button.builder(Component.translatable(key(".yes")), b -> answer(true)).bounds(left() + 12, by, half, 18).build());
		addRenderableWidget(Button.builder(Component.translatable("screen.projecthero.spawn_waypoint.no"), b -> answer(false)).bounds(left() + 16 + half, by, half, 18).build());
	}

	private int left() {
		return (this.width - w) / 2;
	}

	private int top() {
		return (this.height - h) / 2;
	}

	private void answer(boolean yes) {
		if (ClientPlayNetworking.canSend(SpawnWaypoint.Answer.TYPE)) {
			ClientPlayNetworking.send(new SpawnWaypoint.Answer(yes));
		}
		Minecraft.getInstance().setScreen(null);
	}

	@Override
	public void onClose() {
		answer(false);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
		int l = left(), t = top();
		g.fillGradient(l, t, l + w, t + h, 0xF2141A2E, 0xF20A0D18);
		g.renderOutline(l, t, w, h, GOLD_DIM);
		g.fill(l + 8, t + 17, l + w - 8, t + 18, GOLD_DIM);
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float partial) {
		super.render(g, mx, my, partial);
		int y = top() + 6;
		g.drawCenteredString(this.font, this.title, this.width / 2, y, GOLD);
		y += 18;
		for (FormattedCharSequence s : question) {
			g.drawCenteredString(this.font, s, this.width / 2, y, TEXT);
			y += 10;
		}
		y += 4;
		for (FormattedCharSequence s : later) {
			g.drawCenteredString(this.font, s, this.width / 2, y, MUTED);
			y += 10;
		}
	}
}
