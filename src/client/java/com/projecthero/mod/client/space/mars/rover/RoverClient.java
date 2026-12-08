package com.projecthero.mod.client.space.mars.rover;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.space.SpaceHud;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.mars.rover.MarsRoverEntity;
import com.projecthero.mod.space.mars.rover.RoverVehicle;
import com.projecthero.mod.space.mars.rover.Rovers;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;

/** v0.18.2: rovers on the client: the driver's keys, the view from outside, the motor, the hints and the parked marker. */
public final class RoverClient {
	private static List<GlobalPos> parked = List.of();
	private static CameraType before;
	private static int hint;

	private RoverClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(Rovers.ROVER, Mars::new);
		ClientPlayNetworking.registerGlobalReceiver(Rovers.Parked.TYPE, (p, ctx) -> parked = p.spots());
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(() -> {
			parked = List.of();
			leave(mc);
		}));
		ClientTickEvents.START_CLIENT_TICK.register(RoverClient::tick);
		HudRenderCallback.EVENT.register(RoverClient::hud);
	}

	/** The rover we sit in, or null. */
	public static RoverVehicle mine() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && mc.player.getVehicle() instanceof RoverVehicle r ? r : null;
	}

	/** How far back the third-person camera sits in a rover ({@code RoverCameraMixin}). */
	public static float cameraDistance(float normal) {
		return mine() == null ? normal : 7.5f;
	}

	private static void leave(Minecraft mc) {
		if (before != null) {
			mc.options.setCameraType(before);
			before = null;
		}
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null || mc.isPaused()) {
			return;
		}
		RoverVehicle r = mine();
		if (r == null) {
			leave(mc);
		} else {
			if (before == null) {
				before = mc.options.getCameraType();
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
				mc.player.setYRot(r.getYRot());
				mc.player.yRotO = r.getYRot();
				mc.player.setXRot(12);
				hint = 160;
			}
			hint--;
			if (r.getControllingPassenger() == mc.player) {
				var in = mc.player.input;
				r.input(in.forwardImpulse, -in.leftImpulse, in.jumping, mc.options.keySprint.isDown());
			}
		}
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof MarsRoverEntity m)) {
				continue;
			}
			if (m.drivable()) {
				if (m.isVehicle()) {
					Motor.ensure(mc, m);
				}
			} else if (m.tickCount % 12 == 0) { // a wreck smokes, so it can be seen from afar
				mc.level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, m.getX(), m.getY() + 1.8, m.getZ(), 0, 0.07, 0);
			}
		}
	}

	/** The electric motor: a minecart's roll, higher the faster it goes. */
	private static final class Motor extends AbstractTickableSoundInstance {
		private final MarsRoverEntity rover;

		private Motor(MarsRoverEntity r) {
			super(SoundEvents.MINECART_RIDING, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
			rover = r;
			looping = true;
			delay = 0;
			volume = 0.01f;
			tick();
		}

		static void ensure(Minecraft mc, MarsRoverEntity r) {
			if (r.motorSound instanceof Motor m && mc.getSoundManager().isActive(m) || r.tickCount % 10 != 0) {
				return;
			}
			Motor m = new Motor(r);
			r.motorSound = m;
			mc.getSoundManager().play(m);
		}

		@Override
		public boolean canStartSilent() {
			return true;
		}

		@Override
		public void tick() {
			if (rover.isRemoved() || !rover.isVehicle()) {
				stop();
				return;
			}
			x = rover.getX();
			y = rover.getY() + 1;
			z = rover.getZ();
			float v = (float) Math.min(1, Math.abs(rover.groundSpeed()));
			volume += (v * 0.45f - volume) * 0.2f;
			pitch = 0.6f + v * 0.5f;
		}
	}

	// ---------------------------------------------------------------- HUD

	private static void hud(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || mc.options.hideGui || mc.screen != null) {
			return;
		}
		RoverVehicle r = mine();
		if (r == null) {
			marker(mc, g);
			return;
		}
		if (hint > 0 && r.getControllingPassenger() == mc.player) {
			int y = 36; // under an advancement toast
			for (FormattedCharSequence s : mc.font.split(Component.translatable(r instanceof MarsRoverEntity ? "hud.projecthero.rover.keys_storage" : "hud.projecthero.rover.keys", mc.options.keySprint.getTranslatedKeyMessage(),
					mc.options.keyJump.getTranslatedKeyMessage(), mc.options.keyShift.getTranslatedKeyMessage(), mc.options.keyInventory.getTranslatedKeyMessage()), Math.min(280, g.guiWidth() - 20))) {
				int w = mc.font.width(s), x = (g.guiWidth() - w) / 2;
				g.fill(x - 3, y - 2, x + w + 3, y + 9, 0x70000000);
				g.drawString(mc.font, s, x, y, 0xFFE9E1CC, true);
				y += 11;
			}
		}
	}

	/** On another world: which way your rover is, and how far. Above the rocket's marker. */
	private static void marker(Minecraft mc, GuiGraphics g) {
		if (!SpaceDimensions.isPlanet(mc.level.dimension())) {
			return;
		}
		GlobalPos near = null;
		double best = Double.MAX_VALUE;
		for (GlobalPos p : parked) {
			double d = p.pos().distToCenterSqr(mc.player.position());
			if (p.dimension() == mc.level.dimension() && d < best) {
				best = d;
				near = p;
			}
		}
		if (near == null || best < 12 * 12) {
			return;
		}
		double angle = Math.toDegrees(Math.atan2(-(near.pos().getX() + 0.5 - mc.player.getX()), near.pos().getZ() + 0.5 - mc.player.getZ())) - mc.player.getYRot();
		int i = Math.floorMod(Math.round((float) angle / 45), 8);
		Component c = Component.translatable("hud.projecthero.rover.marker", "↑↗→↘↓↙←↖".substring(i, i + 1), (int) Math.sqrt(best));
		int x = 8, y = SpaceHud.bottomFor(x + mc.font.width(c) + 3, g.guiHeight() - 10) - 25;
		g.fill(x - 3, y - 3, x + mc.font.width(c) + 3, y + 10, 0x80301810);
		g.fill(x - 4, y - 3, x - 3, y + 10, 0xFFE0742C);
		g.drawString(mc.font, c, x, y, 0xFFF0C9A0, true);
	}

	/** The Mars Rover itself: a wreck is drawn without what it lacks. */
	private static final class Mars extends RoverRenderer<MarsRoverEntity> {
		Mars(EntityRendererProvider.Context ctx) {
			super(ctx);
		}

		@Override
		protected boolean hasWheel(MarsRoverEntity e, int index) {
			return (index != 0 || e.has(Rovers.Fix.WHEEL_LEFT)) && (index != 4 || e.has(Rovers.Fix.WHEEL_RIGHT));
		}

		@Override
		protected void parts(MarsRoverEntity e, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
			part(e, "body", pose, buffers, light);
			part(e, "frame", pose, buffers, light);
			part(e, "cargo", pose, buffers, light);
			if (e.has(Rovers.Fix.MOTOR)) {
				part(e, "motor", pose, buffers, light);
			}
			if (e.has(Rovers.Fix.BATTERY)) {
				part(e, "battery", pose, buffers, light);
			}
		}

		@Override
		protected String glass(MarsRoverEntity e) {
			return e.has(Rovers.Fix.CANOPY) ? "canopy" : "shards";
		}
	}
}
