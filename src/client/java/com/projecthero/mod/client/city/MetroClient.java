package com.projecthero.mod.client.city;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.city.metro.MetroContent;
import com.projecthero.mod.city.metro.MetroPayloads;
import com.projecthero.mod.city.metro.MetroTrainEntity;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/** v0.18.11: the metro on the player's side: walking about in the train, its sound, and what the boards show. */
public final class MetroClient {
	private static MetroPayloads.Info info;
	private static long heard;
	private static final Map<Integer, Rolling> SOUNDS = new HashMap<>();
	private static boolean jumped;
	private static int sent;

	private MetroClient() {
	}

	static void initialize() {
		EntityRendererRegistry.register(MetroContent.TRAIN, MetroTrainRenderer::new);
		BlockEntityRenderers.register(MetroContent.BOARD_ENTITY, MetroBoardRenderer::new);
		BlockRenderLayerMap.INSTANCE.putBlock(MetroContent.GATE, RenderType.translucent());
		ClientPlayNetworking.registerGlobalReceiver(MetroPayloads.Info.TYPE, (p, c) -> {
			info = p;
			heard = System.currentTimeMillis();
		});
		ClientPlayNetworking.registerGlobalReceiver(MetroPayloads.Machine.TYPE, (p, c) -> c.client().setScreen(new MetroTicketScreen(p.pos())));
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(() -> {
			info = null;
			SOUNDS.clear();
		}));
		MetroTrainEntity.clientTick = MetroClient::tick;
	}

	/** The station a block belongs to, or null if nothing is known (any more). */
	static MetroPayloads.Stop at(BlockPos pos) {
		if (info == null || System.currentTimeMillis() - heard > 5000) {
			return null;
		}
		MetroPayloads.Stop best = null;
		for (MetroPayloads.Stop s : info.stops()) {
			if (Math.abs(s.middle().getY() - pos.getY()) < 6 && s.middle().distSqr(pos) < 40 * 40 && (best == null || s.middle().distSqr(pos) < best.middle().distSqr(pos))) {
				best = s;
			}
		}
		return best;
	}

	static List<List<String>> lines() {
		return info == null ? List.of() : info.lines();
	}

	/** Seconds until this train comes. */
	static int seconds(MetroPayloads.Call c) {
		return Mth.ceil(Math.max(0, c.ticks() - (c.held() ? 0 : (System.currentTimeMillis() - heard) / 50.0)) / 20.0);
	}

	private static void tick(MetroTrainEntity t) {
		Rolling r = SOUNDS.get(t.getId());
		if ((r == null || r.isStopped()) && Math.abs(t.speed()) > 0.02) {
			SOUNDS.put(t.getId(), r = new Rolling(t));
			Minecraft.getInstance().getSoundManager().play(r);
		}
		LocalPlayer p = Minecraft.getInstance().player;
		if (p != null && p.getVehicle() == t) {
			walk(t, p);
		}
	}

	private static void walk(MetroTrainEntity t, LocalPlayer p) {
		MetroTrainEntity.Seat q = t.seat(p);
		boolean jump = p.input.jumping;
		boolean press = jump && !jumped;
		jumped = jump;
		if (press) {
			if (q.sits) {
				q.sits = false;
				q.s = (float) (Math.signum(q.s) * 0.45);
				send(t, q, MetroPayloads.Walk.STAND);
			} else {
				double[] seat = t.freeSeat(q);
				if (seat != null) {
					q.a = (float) seat[0];
					q.s = (float) seat[1];
					q.sits = true;
					send(t, q, MetroPayloads.Walk.SIT);
				}
			}
			return;
		}
		float f = p.input.forwardImpulse;
		float l = p.input.leftImpulse;
		if (f == 0 && l == 0) {
			return;
		}
		if (q.sits) { // getting up by walking away
			q.sits = false;
			q.s = (float) (Math.signum(q.s) * 0.45);
		}
		float len = Math.max(1, Mth.sqrt(f * f + l * l));
		double v = (f > 0 && Minecraft.getInstance().options.keySprint.isDown() || p.isSprinting() ? 0.24 : 0.18) / len;
		float yaw = p.getYRot() * Mth.DEG_TO_RAD;
		double dx = (l * Mth.cos(yaw) - f * Mth.sin(yaw)) * v;
		double dz = (f * Mth.cos(yaw) + l * Mth.sin(yaw)) * v;
		double da = t.alongX() ? dx : dz;
		double ds = (t.alongX() ? dz : dx) * t.side();
		if (room(t, q.a + da, q.s)) {
			q.a += (float) da;
		}
		if (room(t, q.a, q.s + ds)) {
			q.s += (float) ds;
		}
		if (t.doorsOpen() && q.s > MetroTrainEntity.HALF_WIDTH - 0.1) {
			send(t, q, MetroPayloads.Walk.OUT);
		} else if (p.tickCount % 2 == 0 || p.tickCount - sent > 2) {
			send(t, q, MetroPayloads.Walk.STAND);
		}
	}

	private static boolean room(MetroTrainEntity t, double a, double s) {
		return MetroTrainEntity.roomAt(a, s) || t.doorsOpen() && s > 0 && s <= MetroTrainEntity.HALF_WIDTH + 0.05 && MetroTrainEntity.doorAt(a, 0.05) >= 0;
	}

	private static void send(MetroTrainEntity t, MetroTrainEntity.Seat q, int pose) {
		sent = Minecraft.getInstance().player.tickCount;
		ClientPlayNetworking.send(new MetroPayloads.Walk(t.getId(), q.a, q.s, pose));
	}

	/** The rumble of a train, from its nearest part, louder the faster it goes. */
	private static final class Rolling extends AbstractTickableSoundInstance {
		private final MetroTrainEntity train;

		Rolling(MetroTrainEntity t) {
			super(MetroContent.ROLLING, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
			train = t;
			looping = true;
			delay = 0;
			volume = 0.05f;
			tick();
		}

		@Override
		public boolean canStartSilent() {
			return true;
		}

		@Override
		public void tick() {
			LocalPlayer p = Minecraft.getInstance().player;
			if (train.isRemoved() || p == null) {
				stop();
				return;
			}
			double a = Mth.clamp(train.along(p.position()), -MetroTrainEntity.HALF_LENGTH, MetroTrainEntity.HALF_LENGTH);
			var at = train.spot(a, 0, 0.5);
			x = at.x;
			y = at.y;
			z = at.z;
			float fast = (float) Math.min(1, Math.abs(train.speed()));
			volume = Mth.lerp(0.2f, volume, fast < 0.02f ? 0 : (0.25f + 0.75f * fast) * (p.getVehicle() == train ? 0.55f : 1));
			pitch = 0.6f + 0.45f * fast;
			if (fast < 0.02f && volume < 0.01f) {
				stop();
			}
		}
	}
}
