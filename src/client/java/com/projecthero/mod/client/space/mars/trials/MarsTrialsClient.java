package com.projecthero.mod.client.space.mars.trials;

import com.projecthero.mod.client.cutscene.CutsceneHands;
import com.projecthero.mod.space.mars.trials.TrialTeam.Phase;
import com.projecthero.mod.space.mars.trials.Trials;
import com.projecthero.mod.space.mars.trials.TrialsGuard;
import com.projecthero.mod.space.mars.trials.TrialsNet;
import com.projecthero.mod.space.mars.trials.place.TrialsPlan;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** v0.18.2 Mars: the client side of {@code space/mars/trials}; called once from {@code MarsClient}. Holds what the server last said. */
public final class MarsTrialsClient {
	private static TrialsNet.Hud hud = TrialsNet.Hud.none();
	/** Ticks since {@link #hud} came. */
	private static int since;
	private static float storm, oldStorm, lava, oldLava;

	private MarsTrialsClient() {
	}

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(TrialsNet.Hud.TYPE, (p, ctx) -> {
			hud = p;
			since = 0;
		});
		ClientPlayNetworking.registerGlobalReceiver(TrialsNet.Scene.TYPE, (p, ctx) -> TrialsScene.receive(p));
		ClientPlayNetworking.registerGlobalReceiver(TrialsNet.Fade.TYPE, (p, ctx) -> TrialsScene.fade(p));
		ClientPlayNetworking.registerGlobalReceiver(TrialsNet.Menu.TYPE, (p, ctx) -> TrialsScreen.receive(p));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(() -> {
			hud = TrialsNet.Hud.none();
			storm = oldStorm = lava = oldLava = 0;
			TrialsScene.reset();
		}));
		ClientTickEvents.END_CLIENT_TICK.register(MarsTrialsClient::tick);
		WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
			TrialsArenaFx.render(ctx);
			TrialsScene.renderWorld(ctx);
		});
		HudRenderCallback.EVENT.register(TrialsHud::render);
		CutsceneHands.register(TrialsScene::holdsCamera);
	}

	/** The storm's sand, blowing past the player. */
	private static void dust(Minecraft mc) {
		if (storm < 0.2f || mc.level == null || mc.player == null) {
			return;
		}
		net.minecraft.util.RandomSource rnd = mc.level.random;
		net.minecraft.core.particles.BlockParticleOption sand = new net.minecraft.core.particles.BlockParticleOption(
				net.minecraft.core.particles.ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.RED_SAND.defaultBlockState());
		for (int i = 0; i < storm * 24; i++) {
			mc.level.addParticle(sand, mc.player.getX() - 5 + rnd.nextGaussian() * 6, mc.player.getY() + rnd.nextDouble() * 6, mc.player.getZ() + rnd.nextGaussian() * 7,
					9 + rnd.nextDouble() * 5, 0.4, 2);
		}
	}

	private static void tick(Minecraft mc) {
		if (mc.isPaused()) {
			return;
		}
		since++;
		oldStorm = storm;
		oldLava = lava;
		boolean here = here();
		storm = here ? Mth.approach(storm, hud.storm(), 0.025f) : 0;
		float to = here ? hud.lava() : 0;
		lava = Math.abs(to - lava) < 0.02f ? to : lava + Mth.clamp((to - lava) * 0.12f, -0.2f, 0.2f);
		dust(mc);
		TrialsScene.tick(mc);
		lift(mc.player);
	}

	/** The local player rides the platform: the client knows its height at every tick, so the ride is smooth. */
	private static void lift(LocalPlayer p) {
		if (p == null || !riding() || p.level().dimension() != TrialsPlan.TRIALS) {
			return;
		}
		double y = Trials.liftY(liftTicks(0));
		double ox = TrialsPlan.originX(hud.slot()) + 0.5, oz = TrialsPlan.LIFT_Z + 0.5;
		double dx = p.getX() - ox, dz = p.getZ() - oz, d = Math.hypot(dx, dz);
		if (d > 4.4) {
			dx *= 4.4 / d;
			dz *= 4.4 / d;
		}
		if (Math.abs(p.getY() - y) < 4 || d < 8) {
			p.setPos(ox + dx, y, oz + dz);
			Vec3 v = p.getDeltaMovement();
			p.setDeltaMovement(v.x, 0, v.z);
			p.setOnGround(true);
			p.fallDistance = 0;
		}
	}

	/** In the Trials' dimension, with a team. */
	static boolean here() {
		Minecraft mc = Minecraft.getInstance();
		return mc.level != null && mc.level.dimension() == TrialsPlan.TRIALS && hud.phase() >= 0;
	}

	static TrialsNet.Hud hud() {
		return hud;
	}

	static boolean phase(Phase p) {
		return hud.phase() == p.ordinal();
	}

	static boolean riding() {
		return phase(Phase.LIFT);
	}

	static double liftTicks(float partial) {
		return hud.ticks() + since + partial;
	}

	static float storm(float partial) {
		return Mth.lerp(partial, oldStorm, storm);
	}

	static float lava(float partial) {
		return Mth.lerp(partial, oldLava, lava);
	}

	/** {@code TrialsInputMixin}: limp, no walking. On the lift: no jumping. */
	public static int inputLock() {
		LocalPlayer p = Minecraft.getInstance().player;
		return p == null ? 0 : TrialsGuard.state(p) == TrialsGuard.OUT_COLD || TrialsScene.holdsCamera() ? 2 : riding() ? 1 : 0;
	}
}
