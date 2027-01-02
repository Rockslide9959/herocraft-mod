package com.projecthero.mod.client.sentry.mind;

import java.util.function.BiFunction;
import java.util.function.Function;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;
import com.projecthero.mod.client.gui.VanillaBars;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.client.sentry.VoidTakeoverClient;
import com.projecthero.mod.sentry.Sentry;
import com.projecthero.mod.sentry.SentryConfig;
import com.projecthero.mod.sentry.ShameRooms;
import com.projecthero.mod.sentry.SunTrial;
import com.projecthero.mod.sentry.VoidTakeover;
import com.projecthero.mod.sentry.data.SentryState;
import com.projecthero.mod.sentry.mind.FaceRoom;
import com.projecthero.mod.sentry.mind.FloorRoom;
import com.projecthero.mod.sentry.mind.MazeRoom;
import com.projecthero.mod.sentry.mind.MindLevel;
import com.projecthero.mod.sentry.mind.SunClimb;
import com.projecthero.mod.sentry.network.ShameRoomPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * v0.18.12 (user): the Sentry's mind, in first person: the climb to the sun after the serum, and the three Shame Rooms that replaced the clicking game.
 * His body stays in the world (kneeling, or in the Void's hands), so like the Hulk's mind hall ({@code HulkMindScreen}) this is drawn over the finished
 * world picture, on his client alone. The levels ({@link MindLevel}) decide everything in there, 20 ticks a second; this feeds them his keys and
 * mouse, draws them ({@link MindPainter}), plays their sounds and tells the server how it went ({@link ShameRoomPayload}), which has the last word.
 * <p>
 * Nothing pauses it but a paused game: with a chat or menu open on a server he just stands there.
 */
public final class MindScene {
	private static final int SUN = ShameRoomPayload.SUN, NONE = -1;
	private static final long END_MS = 1700L, IN_MS = 1500L;

	private static MindLevel level;
	private static int playing = NONE;
	private static long startedMs, endedMs, leftMs = -1L;
	private static boolean leftGold;
	/** The trial or takeover this belongs to. */
	private static long key;
	private static float yaw, pitch;
	private static boolean clicked, clickWas;
	static int swingAge = 100;

	/** Somebody else at the controls (films). */
	public static Function<MindLevel, MindLevel.Input> pilot;
	/** ... and somebody else choosing the level (which, how hard). */
	public static BiFunction<Integer, Float, MindLevel> casting;

	private MindScene() {
	}

	public static void initialize() {
		ClientTickEvents.START_CLIENT_TICK.register(MindScene::tick);
		HudRenderCallback.EVENT.register(MindScene::hud);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			level = null;
			playing = NONE;
			leftMs = -1L;
		});
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> { // (after everybody else has set theirs)
			var before = VanillaHud.muteOthers;
			VanillaHud.muteOthers = () -> before.getAsBoolean() || showing();
		});
	}

	public static boolean showing() {
		return level != null;
	}

	public static MindLevel level() {
		return level;
	}

	/** Mouse look, same scale as {@code Entity.turn}. */
	public static void turn(double dx, double dy) {
		yaw += (float) dx * 0.15f;
		pitch = Mth.clamp(pitch + (float) dy * 0.15f, -90f, 90f);
	}

	private static SentryState state(Minecraft mc) {
		return mc.player == null || mc.level == null ? null : Sentry.peek(mc.player);
	}

	private static int wanted(Minecraft mc, SentryState s) {
		return SunTrial.running(s) ? SUN : s != null && s.hasPower && ShameRooms.mindOpen(s, mc.level.getGameTime()) ? s.room : NONE;
	}

	private static long keyOf(SentryState s, int want) {
		return want == SUN ? s.sunTrialStart : s.takeoverStart;
	}

	/** The longer the takeover has run the harder; friends holding on make it easier (cleared rooms don't count). Never outside what the bots were tuned for. */
	private static float difficulty(Minecraft mc, SentryState s) {
		long ticks = Math.max(0L, mc.level.getGameTime() - s.takeoverStart);
		float longer = 1f + Math.min(0.15f, ticks / 6000f * 0.15f);
		float held = Mth.clamp(s.grip / Math.max(1f, VoidTakeover.ceiling(s.room)), 0f, 1f);
		return Mth.clamp(longer * (0.8f + 0.2f * held), 0.82f, 1.15f);
	}

	private static void tick(Minecraft mc) {
		SentryState s = state(mc);
		if (s == null) {
			level = null;
			playing = NONE;
			return;
		}
		int want = wanted(mc, s);
		long ms = Util.getMillis();
		if (level != null && level.state != MindLevel.State.RUNNING) {
			swallow(mc);
			if (ms - endedMs < END_MS) {
				return; // the last look at it
			}
			boolean answered = want != playing || keyOf(s, want) != key;
			if (!answered && ms - endedMs < END_MS + 3000L) {
				return; // waiting on the server's word
			}
			leave(level.state == MindLevel.State.WON); // (not answered: it didn't count, and it starts again)
		}
		if (level != null && (want != playing || keyOf(s, want) != key)) {
			leave(!s.inTakeover()); // friends broke the Void's hold, or a fresh start
		}
		if (level == null) {
			if (want == NONE) {
				return;
			}
			start(mc, s, want);
		}
		swallow(mc);
		if (mc.isPaused()) {
			return;
		}
		swingAge++;
		if (clicked) {
			swingAge = 0;
		}
		MindLevel.Input in = pilot != null ? pilot.apply(level) : input(mc);
		if (pilot != null) {
			yaw += Mth.wrapDegrees(in.yaw() - yaw) * 0.35f;
			pitch = in.pitch();
			swingAge = in.act() ? 0 : swingAge;
		}
		clicked = false;
		level.tick(in);
		sounds(mc);
		if (level.state != MindLevel.State.RUNNING) {
			endedMs = ms;
			boolean won = level.state == MindLevel.State.WON;
			ClientPlayNetworking.send(new ShameRoomPayload(playing, won, level.score));
			play(mc, won ? SoundEvents.BEACON_ACTIVATE : SoundEvents.WARDEN_ROAR, 0.8f, won ? 1.4f : 0.6f);
		}
	}

	private static void start(Minecraft mc, SentryState s, int want) {
		if (mc.screen != null && !mc.screen.isPauseScreen()) {
			mc.screen.onClose(); // a chest or the crafting grid he drank it in front of
		}
		long seed = Util.getNanos();
		float hard = want == SUN ? 1f : difficulty(mc, s);
		level = casting != null ? casting.apply(want, hard) : switch (want) {
			case SUN -> new SunClimb(seed, 1f);
			case 0 -> new MazeRoom(seed, hard);
			case 1 -> new FloorRoom(seed, hard);
			default -> new FaceRoom(seed, hard);
		};
		playing = want;
		key = keyOf(s, want);
		yaw = level.yaw;
		pitch = want == SUN ? -8f : 0f;
		startedMs = Util.getMillis();
		leftMs = -1L;
		clicked = false;
		clickWas = true;
		swingAge = 100;
		MindPainter.begin();
		play(mc, SoundEvents.WARDEN_HEARTBEAT, 1f, 0.6f);
	}

	private static void leave(boolean gold) {
		level = null;
		playing = NONE;
		leftMs = Util.getMillis();
		leftGold = gold;
	}

	// ---------------------------------------------------------------- his keys

	private static boolean held(Minecraft mc, KeyMapping k) {
		InputConstants.Key key = KeyBindingHelper.getBoundKeyOf(k);
		long win = mc.getWindow().getWindow();
		if (key.getType() == InputConstants.Type.MOUSE) {
			return GLFW.glfwGetMouseButton(win, key.getValue()) == GLFW.GLFW_PRESS;
		}
		return key.getType() == InputConstants.Type.KEYSYM && key.getValue() != InputConstants.UNKNOWN.getValue() && InputConstants.isKeyDown(win, key.getValue());
	}

	private static MindLevel.Input input(Minecraft mc) {
		if (mc.screen != null) {
			return new MindLevel.Input(0, 0, false, false, false, yaw, pitch);
		}
		float f = (held(mc, mc.options.keyUp) ? 1f : 0f) - (held(mc, mc.options.keyDown) ? 1f : 0f);
		float st = (held(mc, mc.options.keyLeft) ? 1f : 0f) - (held(mc, mc.options.keyRight) ? 1f : 0f);
		return new MindLevel.Input(f, st, held(mc, mc.options.keyJump), held(mc, mc.options.keySprint), clicked, yaw, pitch);
	}

	/** Chat, the player list, screenshots and the menu still work; every other key is swallowed, so the body in the world does nothing. */
	private static void swallow(Minecraft mc) {
		var o = mc.options;
		while (o.keyAttack.consumeClick()) {
			clicked = true;
		}
		boolean down = mc.screen == null && held(mc, o.keyAttack);
		clicked |= down && !clickWas;
		clickWas = down;
		for (KeyMapping k : o.keyMappings) {
			if (k == o.keyChat || k == o.keyCommand || k == o.keyPlayerList || k == o.keyScreenshot || k == o.keyFullscreen || k == o.keySocialInteractions) {
				continue;
			}
			while (k.consumeClick()) {
				// swallowed
			}
			k.setDown(false);
		}
	}

	// ---------------------------------------------------------------- what he hears

	private static void sounds(Minecraft mc) {
		for (MindLevel.Cue c : level.cues) {
			switch (c) {
				case STEP -> play(mc, level instanceof FloorRoom || level instanceof MazeRoom ? SoundEvents.WOOD_STEP : SoundEvents.STONE_STEP, 0.25f, 0.9f);
				case LAND -> play(mc, SoundEvents.STONE_FALL, 0.5f, 0.9f);
				case HURT -> play(mc, SoundEvents.WARDEN_HURT, 0.7f, 1.2f);
				case FALL -> play(mc, SoundEvents.WARDEN_SONIC_BOOM, 0.4f, 0.5f);
				case LIGHT -> play(mc, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.5f);
				case FLARE -> play(mc, SoundEvents.FIRECHARGE_USE, 0.5f, 1.5f);
				case GRAB, CAUGHT -> play(mc, SoundEvents.WARDEN_ATTACK_IMPACT, 1f, 0.7f);
				case WARN -> play(mc, SoundEvents.SCULK_CLICKING, 1f, 0.6f);
				case CRACK -> play(mc, SoundEvents.DEEPSLATE_BREAK, 0.45f, 0.7f);
				case BURST -> play(mc, SoundEvents.SCULK_BLOCK_BREAK, 0.9f, 0.5f);
				case WAVE -> play(mc, SoundEvents.WARDEN_SONIC_CHARGE, 0.6f, 1.3f);
				case OPEN -> play(mc, SoundEvents.BELL_RESONATE, 1f, 1.5f);
				case STRIKE -> play(mc, SoundEvents.PLAYER_ATTACK_CRIT, 1f, 0.7f);
				case DOOR -> play(mc, SoundEvents.BEACON_POWER_SELECT, 1f, 1.2f);
			}
		}
		// the maze: its heart, quicker the nearer it is
		if (level instanceof MazeRoom m) {
			double d = m.flat(m.voidX, m.voidZ);
			int every = d < 5 ? 9 : d < 9 ? 15 : d < 15 ? 24 : 40;
			if (m.age % every == 0) {
				play(mc, SoundEvents.WARDEN_HEARTBEAT, (float) Mth.clamp(1.3 - d / 24, 0.25, 1), 0.8f);
			}
		}
	}

	private static void play(Minecraft mc, SoundEvent ev, float volume, float pitch) {
		mc.getSoundManager().play(new SimpleSoundInstance(ev.getLocation(), SoundSource.PLAYERS, volume, pitch, SoundInstance.createUnseededRandom(), false, 0,
				SoundInstance.Attenuation.NONE, 0, 0, 0, true));
	}

	private static void play(Minecraft mc, net.minecraft.core.Holder<SoundEvent> ev, float volume, float pitch) {
		play(mc, ev.value(), volume, pitch);
	}

	// ---------------------------------------------------------------- the picture

	/** At the head of the HUD pass ({@code GuiHulkRampageMixin}): over the finished world. */
	public static void renderScene(DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (level != null && mc.level != null) {
			MindPainter.paint(mc, level, delta.getGameTimeDeltaPartialTick(false), yaw, pitch);
		}
	}

	private static String name() {
		return switch (playing) {
			case SUN -> "sun";
			case 0 -> "maze";
			case 1 -> "floor";
			default -> "face";
		};
	}

	private static int alpha(float a, int rgb) {
		return Math.round(Mth.clamp(a, 0f, 1f) * 255f) << 24 | rgb;
	}

	private static void hud(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		int w = g.guiWidth(), h = g.guiHeight();
		long ms = Util.getMillis();
		if (level == null) {
			if (leftMs >= 0L) { // out through gold, or through black
				float t = (ms - leftMs) / 900f;
				if (t >= 1f) {
					leftMs = -1L;
				} else {
					g.fill(0, 0, w, h, alpha(1f - t, leftGold ? 0xFFF0C0 : 0x000000));
				}
			}
			return;
		}
		SentryState s = state(mc);
		if (s == null) {
			return;
		}
		float since = (ms - startedMs) / 1000f;
		// the dark creeping in: the less Light the closer, and a flash of it when he is hurt
		float hurt = Math.max(0f, 1f - level.sinceHurt / 14f);
		vignette(g, w, h, 0.25f + 0.6f * (1f - level.light / 100f), 0x05010A);
		if (hurt > 0f) {
			vignette(g, w, h, hurt, 0x7A1FC0);
		}
		if (level.state == MindLevel.State.RUNNING) {
			int cx = w / 2, cy = h / 2;
			g.fill(cx - 1, cy - 1, cx + 1, cy + 1, 0xC0FFFFFF);
			if (level instanceof FaceRoom f && f.open()) {
				float d = (float) f.flat(f.voidX, f.voidZ);
				int c = d < FaceRoom.REACH ? 0xFFFFC83A : 0x80FFC83A;
				g.fill(cx - 7, cy - 1, cx - 3, cy + 1, c);
				g.fill(cx + 3, cy - 1, cx + 7, cy + 1, c);
			}
		}
		// what to do, at the top: the name fades, the line and the count stay
		String id = "hud.projecthero.sentry.mind." + name();
		int y = 10;
		g.drawCenteredString(mc.font, Component.translatable(id), w / 2, y, 0xFFFFC83A);
		y += 12;
		if (playing != SUN) {
			if (level.state != MindLevel.State.WON) { // (the third is his again: the bar would jump)
				VoidTakeoverClient.control(g, s, w / 2, y, Math.min(182, w - 40), ms / 50f);
			}
			y += 24;
		}
		Component count = Component.translatable(id + ".count", level.score, level.goal());
		if (level instanceof MazeRoom m && m.doorOpen) {
			count = Component.translatable(id + ".door");
		} else if (level instanceof FaceRoom f && f.open()) {
			count = Component.translatable(id + ".open");
		}
		g.drawCenteredString(mc.font, count, w / 2, y, 0xFFE8D8A0);
		y += 14;
		float show = Mth.clamp(Math.min(since - 0.6f, 11f - since), 0f, 1f); // how it goes: the first seconds
		if (show > 0.05f) {
			for (FormattedCharSequence line : mc.font.split(Component.translatable(id + ".hint"), Math.min(300, w - 40))) {
				g.drawCenteredString(mc.font, line, w / 2, y, alpha(show, 0xC8B8E0));
				y += 10;
			}
		}
		// his Light
		int bw = Math.min(200, w - 40), bx = (w - bw) / 2, by = h - 30;
		boolean low = level.light < 30f && ms / 200L % 2L == 0L;
		VanillaBars.gauge(g, bx, by, bw, Mth.clamp(level.light / 100f, 0f, 1f), low ? 0xFFFFF0B0 : 0xFFFFC83A);
		g.drawCenteredString(mc.font, Component.translatable("hud.projecthero.sentry.mind.light", Math.max(0, Math.round(level.light))), w / 2, by + 10, 0xFFE8D8A0);
		// in from black, out at the end
		float in = 1f - (ms - startedMs) / (float) IN_MS;
		if (in > 0f) {
			g.fill(0, 0, w, h, alpha(in * 1.3f, 0x000000));
		}
		if (level.state != MindLevel.State.RUNNING) {
			boolean won = level.state == MindLevel.State.WON;
			float t = Mth.clamp((ms - endedMs) / (float) END_MS, 0f, 1f);
			g.fill(0, 0, w, h, alpha(t * t, won ? 0xFFF0C0 : 0x000000));
			Component v = Component.translatable("hud.projecthero.sentry.mind." + (playing == SUN ? "sun." : "") + (won ? "won" : "lost"));
			int vy = playing == 0 || playing == 1 ? h / 2 : h * 3 / 4; // (the last room and the climb end under a big title)
			g.fill(0, vy - 12, w, vy + 14, 0xB0000000);
			g.drawCenteredString(mc.font, v, w / 2, vy - 3, won ? 0xFFFFC83A : 0xFFFF5A5A);
		}
	}

	private static void vignette(GuiGraphics g, int w, int h, float k, int rgb) {
		int band = Math.round(Math.min(w, h) * 0.32f), c = alpha(k, rgb);
		g.fillGradient(0, 0, w, band, c, rgb);
		g.fillGradient(0, h - band, w, h, rgb, c);
		for (int x = 0; x < band; x += 4) {
			int cc = alpha(k * (1f - x / (float) band) * 0.9f, rgb);
			g.fill(x, 0, x + 4, h, cc);
			g.fill(w - x - 4, 0, w - x, h, cc);
		}
	}

	static ResourceLocation block(String name) {
		return ResourceLocation.withDefaultNamespace("block/" + name);
	}
}
