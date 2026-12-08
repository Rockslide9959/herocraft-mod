package com.projecthero.mod.client.wolverine.chamber;

import com.projecthero.mod.wolverine.chamber.AdamantiumChamber;
import com.projecthero.mod.wolverine.chamber.ChamberInputPayload;
import com.projecthero.mod.wolverine.chamber.ChamberPayload;
import com.projecthero.mod.wolverine.chamber.ChamberTrial;

import it.unimi.dsi.fastutil.ints.IntArrayList;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.Util;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;

/**
 * v0.18.2: the Adamantium Chamber on the player's own screen. It runs its own copy of {@link ChamberTrial} on real time (standing still
 * while the game is paused or frozen) and reports how far it has got and which keys went down; the server's copy decides. The run goes on
 * whatever happens to the screen: if something closes it or puts another menu over it, it comes back.
 */
public final class ChamberClient {
	private static final int REPORT_EVERY_MS = 150;
	/** After the burst the camera stays out in front this long. */
	private static final int AFTER_TICKS = 30;

	static ChamberTrial trial;
	/** He lasted: waiting for the burst. */
	static boolean won;
	static float startPool;
	private static BlockPos pos = BlockPos.ZERO;
	private static double clock;
	private static long lastNano;
	private static int lastReport;
	private static int beatsHeard;
	private static final IntArrayList PRESSES = new IntArrayList();
	private static CameraType savedCamera;
	private static int after;
	/** How far the camera has sunk (0..1), so the body stands above the minigame. */
	private static float sink, sinkO;

	private ChamberClient() {
	}

	public static void initialize() {
		BlockRenderLayerMap.INSTANCE.putBlock(AdamantiumChamber.BLOCK, RenderType.cutout());
		BlockEntityRenderers.register(AdamantiumChamber.BLOCK_ENTITY, AdamantiumChamberRenderer::new);
		ClientPlayNetworking.registerGlobalReceiver(ChamberPayload.TYPE, (p, ctx) -> ctx.client().execute(() -> accept(ctx.client(), p)));
		ClientTickEvents.END_CLIENT_TICK.register(ChamberClient::tick);
		net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.BLOCK_OUTLINE.register((ctx, outline) -> !active());
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(() -> {
			trial = null;
			won = false;
			restoreCamera(c);
		}));
	}

	/** A run is on (or the metal is setting): the ordinary HUD makes way. */
	public static boolean active() {
		return trial != null || won;
	}

	private static void accept(Minecraft mc, ChamberPayload p) {
		switch (p.kind()) {
			case WARN -> {
				if (trial == null && mc.screen == null) {
					mc.setScreen(new ChamberWarningScreen(p.pos(), p.pool()));
				}
			}
			case START -> {
				trial = new ChamberTrial(p.seed(), p.pool(), p.ms());
				startPool = p.pool();
				won = false;
				pos = p.pos();
				clock = trial.clock();
				lastNano = Util.getNanos();
				lastReport = trial.clock();
				beatsHeard = trial.index();
				PRESSES.clear();
				if (savedCamera == null) {
					savedCamera = mc.options.getCameraType();
				}
				mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
				mc.setScreen(new ChamberScreen());
			}
			case WON -> {
				trial = null;
				won = true;
			}
			case ENDED -> {
				after = won ? AFTER_TICKS : 0;
				trial = null;
				won = false;
				if (mc.screen instanceof ChamberScreen) {
					mc.setScreen(null);
				}
				if (after == 0) {
					restoreCamera(mc);
				}
			}
		}
	}

	private static void restoreCamera(Minecraft mc) {
		if (savedCamera != null) {
			mc.options.setCameraType(savedCamera);
			savedCamera = null;
		}
	}

	static void begin(BlockPos at) {
		ClientPlayNetworking.send(new ChamberInputPayload(true, at, 0, new int[0]));
	}

	/** The run's own clock, in fractional milliseconds (for smooth drawing). */
	static double clock() {
		return clock;
	}

	/** Bring the run up to now. Called every frame and every tick. */
	static void update() {
		Minecraft mc = Minecraft.getInstance();
		long nano = Util.getNanos();
		double step = Math.min(100.0, (nano - lastNano) / 1.0e6);
		lastNano = nano;
		if (trial == null || mc.isPaused() || mc.player == null || !mc.player.isAlive()) {
			return;
		}
		clock += step;
		trial.advance((int) clock);
		while (beatsHeard < trial.beatMs.length && trial.beatMs[beatsHeard] <= clock) {
			float pitch = 0.8f + 0.25f * ChamberTrial.stage(trial.beatMs[beatsHeard++]);
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.WARDEN_HEARTBEAT, pitch, 1.0f));
		}
	}

	static void press(int lane) {
		update();
		if (trial == null || trial.over()) {
			return;
		}
		PRESSES.add((int) clock);
		PRESSES.add(lane);
		if (trial.press((int) clock, lane) == ChamberTrial.Result.HIT) {
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.CHAIN_HIT, 1.4f, 0.6f));
		}
		report();
	}

	private static void report() {
		lastReport = (int) clock;
		ClientPlayNetworking.send(new ChamberInputPayload(false, pos, (int) clock, PRESSES.toIntArray()));
		PRESSES.clear();
	}

	/** How many blocks below its usual spot the camera sits. */
	public static float cameraDrop(float partial) {
		return 1.1f * (sinkO + (sink - sinkO) * partial);
	}

	private static void tick(Minecraft mc) {
		sinkO = sink;
		sink = savedCamera == null ? 0.0f : Math.clamp(sink + (active() ? 0.12f : -0.12f), 0.0f, 1.0f);
		sinkO = savedCamera == null ? 0.0f : sinkO;
		if (mc.level != null) {
			for (net.minecraft.world.entity.player.Player p : mc.level.players()) {
				if (com.projecthero.mod.wolverine.Wolverine.inChamber(p)) { // the needles hold him square to the glass
					p.yBodyRot = p.yBodyRotO = p.yHeadRot = p.yHeadRotO = p.getYRot();
				}
			}
		}
		if (after > 0 && --after == 0) {
			restoreCamera(mc);
		}
		if (!active() || mc.player == null) {
			return;
		}
		if (mc.options.getCameraType() != CameraType.THIRD_PERSON_FRONT) {
			mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
		}
		Screen s = mc.screen;
		if (mc.player.isAlive() && (s == null || s instanceof AbstractContainerScreen<?> || s instanceof ChatScreen)) {
			mc.setScreen(new ChamberScreen()); // no walking out of it, whatever another mod's key opened
		}
		if (trial == null) {
			return;
		}
		update();
		if (clock - lastReport >= REPORT_EVERY_MS) {
			report();
		}
	}
}
