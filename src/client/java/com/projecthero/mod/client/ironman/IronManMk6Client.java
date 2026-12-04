package com.projecthero.mod.client.ironman;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves;
import com.projecthero.mod.network.IronManActionPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user) Mk VI Suitcase, the client side of its Flight Boost and Overcharge: "change the flight boost to double tap ctrl please
 * while sprinting similar to the mark 4 armour please".
 * <ul>
 *   <li>Two presses of the (physical) sprint key within {@link EraTwoMk6Moves#BOOST_DOUBLE_TAP_TICKS} while the Mk VI sprint-flies send
 *       {@link IronManActionPayload.Action#MK6_FLIGHT_BOOST} (the server re-checks and sets the synced flag; the speed itself is
 *       {@code DirectionalFlight} reading {@link EraTwoMk6Moves#flightSpeedMultiplier}). The Mk IV's gesture, {@code IronManMk4HydroClient}.</li>
 *   <li>The boost's look for every Mk VI in view, all DRAWN (no particles): long white-hot flame jets off both boots and palms and a
 *       fading ribbon trail along the path; for you an FOV kick ({@link #fovFactor}, read by {@code IronManSpaceBoostFovMixin}).</li>
 *   <li>The Overcharge's look: the arc reactor and both eye slits blazing blue-white with a pulsing halo for its 6 s.</li>
 * </ul>
 */
public final class IronManMk6Client {
	private static final int FLAME_CORE = 0xFFF4E0;
	private static final int FLAME = 0xFF9A3C;
	private static final int ARC = 0x9FE8FF;
	/** Trail samples kept per boosting player (one a tick). */
	private static final int TRAIL_LENGTH = 14;

	private static boolean sprintWasDown;
	private static int sinceSprintPress = Integer.MAX_VALUE;
	private static long localBoostStart = -1L;
	private static final Map<UUID, Deque<Vec3>> TRAILS = new HashMap<>();

	private IronManMk6Client() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(IronManMk6Client::tick);
		WorldRenderEvents.AFTER_ENTITIES.register(IronManMk6Client::render);
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> {
			TRAILS.clear();
			localBoostStart = -1L;
		});
	}

	/** The local player sprint-flies in the Mk VI (the boost gesture counts only then). */
	private static boolean sprintFlying(LocalPlayer p) {
		return p.isSprinting() && p.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false) && EraTwoMk6Moves.wearing(p);
	}

	private static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null) {
			TRAILS.clear();
			localBoostStart = -1L;
			return;
		}
		if (sinceSprintPress != Integer.MAX_VALUE) {
			sinceSprintPress++;
		}
		boolean down = mc.screen == null && com.projecthero.mod.client.speedforce.SpeedForceSprintKey.physicallyDown(mc);
		boolean pressed = down && !sprintWasDown;
		sprintWasDown = down;
		if (pressed) {
			boolean second = sinceSprintPress <= EraTwoMk6Moves.BOOST_DOUBLE_TAP_TICKS;
			sinceSprintPress = 0;
			if (second && sprintFlying(p) && !EraTwoMk6Moves.boosting(p) && ClientPlayNetworking.canSend(IronManActionPayload.TYPE)) {
				ClientPlayNetworking.send(new IronManActionPayload(IronManActionPayload.Action.MK6_FLIGHT_BOOST));
				sinceSprintPress = Integer.MAX_VALUE;
			}
		}
		boolean localOn = EraTwoMk6Moves.boosting(p);
		if (!localOn) {
			localBoostStart = -1L;
		} else if (localBoostStart < 0L) {
			localBoostStart = mc.level.getGameTime();
		}
		// the trail history for every boosting Mk VI in view
		for (Player other : mc.level.players()) {
			if (!EraTwoMk6Moves.boosting(other) || other.isInvisible() || other.distanceToSqr(p) > 128.0 * 128.0) {
				TRAILS.remove(other.getUUID());
				continue;
			}
			Deque<Vec3> trail = TRAILS.computeIfAbsent(other.getUUID(), k -> new ArrayDeque<>());
			// v0.17.7 (user): sampled between the posed boots, so the ribbon follows the flight pose
			Vec3[] np = new Vec3[2];
			int nn = com.projecthero.mod.client.IronManFlightFxClient.posedNozzles(other, 1f, np, null);
			trail.addFirst(nn >= 2 ? np[0].add(np[1]).scale(0.5) : other.position().add(0, other.getBbHeight() * 0.35, 0));
			while (trail.size() > TRAIL_LENGTH) {
				trail.removeLast();
			}
		}
		TRAILS.keySet().removeIf(id -> mc.level.getPlayerByUUID(id) == null);
	}

	/** The local player's FOV kick while boosting: hard as it kicks in, then a little wide while it runs. */
	public static float fovFactor() {
		Minecraft mc = Minecraft.getInstance();
		if (localBoostStart < 0L || mc.level == null || mc.player == null || !EraTwoMk6Moves.boosting(mc.player)) {
			return 1.0f;
		}
		long age = mc.level.getGameTime() - localBoostStart;
		return age < 5 ? 1.18f : 1.09f;
	}

	private static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		boolean any = false;
		for (Player p : mc.level.players()) {
			if (EraTwoMk6Moves.boosting(p) || EraTwoMk6Moves.overchargedSynced(p)) {
				any = true;
				break;
			}
		}
		if (!any) {
			return;
		}
		MultiBufferSource buffers = ctx.consumers();
		float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		float now = mc.level.getGameTime() + pt;
		Vec3 cam = ctx.camera().getPosition();
		PoseStack pose = ctx.matrixStack();
		pose.pushPose();
		pose.translate(-cam.x, -cam.y, -cam.z);
		PoseStack.Pose last = pose.last();
		boolean firstPerson = mc.options.getCameraType().isFirstPerson();
		for (int pass = 0; pass < 2; pass++) {
			boolean glow = pass == 0;
			VertexConsumer vc = buffers.getBuffer(glow ? RenderType.debugQuads() : RenderType.lightning());
			for (Player p : mc.level.players()) {
				if (p.isInvisible()) {
					continue;
				}
				boolean self = p == mc.player && firstPerson;
				if (EraTwoMk6Moves.boosting(p)) {
					boost(vc, glow, last, p, pt, now, cam, self);
				}
				if (EraTwoMk6Moves.overchargedSynced(p) && !self) {
					overcharge(vc, glow, last, p, pt, now, cam);
				}
			}
		}
		pose.popPose();
	}

	/** The boosted flight: long flame jets off the boots and palms, and the ribbon trail. */
	private static void boost(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, float pt, float now, Vec3 cam, boolean self) {
		Vec3 base = p.getPosition(pt);
		Vec3 look = p.getViewVector(pt);
		Vec3 back = look.scale(-1);
		Vec3 right = look.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : right.normalize();
		Vec3 up = right.cross(look).normalize();
		double h = p.getBbHeight();
		float flicker = 0.85f + 0.15f * Mth.sin(now * 2.9f);
		// v0.17.7 (user: "boosting trails for mark 6 doesnt match up properly with the players flight pose"): the jets come off the POSED
		// boot soles and palms (the same limbs, lean, bank and bob the body is drawn with) and point out of them
		Vec3[] np = new Vec3[4], nd = new Vec3[4];
		int nn = com.projecthero.mod.client.IronManFlightFxClient.posedNozzles(p, pt, np, nd);
		if (nn >= 2) {
			for (int i = 0; i < Math.min(nn, 4); i++) {
				boolean boot = i < 2;
				if (self && !boot) {
					continue; // first person: your own palms are in view -- only the boot jets below you
				}
				Vec3 tip = np[i].add(nd[i].scale((boot ? 2.6 : 1.4) * flicker));
				BeamDraw.segment(vc, pose, np[i], tip, cam, glow ? (boot ? 0.28f : 0.16f) : (boot ? 0.09f : 0.05f), 0.01f, glow ? FLAME : FLAME_CORE,
						boot ? 0.9f : 0.75f, 0f);
			}
		} else if (!self) {
			// boots: at the body's trailing end (the suit flies laid out along the look)
			Vec3 feet = base.add(0, h * 0.5, 0).add(back.scale(h * 0.5));
			for (int side = -1; side <= 1; side += 2) {
				Vec3 boot = feet.add(right.scale(side * 0.13));
				Vec3 tip = boot.add(back.scale(2.6 * flicker));
				BeamDraw.segment(vc, pose, boot, tip, cam, glow ? 0.28f : 0.09f, glow ? 0.04f : 0.01f, glow ? FLAME : FLAME_CORE, 0.9f, 0f);
			}
			// palms: arms swept back at the sides
			Vec3 mid = base.add(0, h * 0.5, 0).add(back.scale(0.1));
			for (int side = -1; side <= 1; side += 2) {
				Vec3 palm = mid.add(right.scale(side * 0.42)).add(up.scale(-0.05));
				BeamDraw.segment(vc, pose, palm, palm.add(back.scale(1.4 * flicker)), cam, glow ? 0.16f : 0.05f, 0.01f, glow ? FLAME : FLAME_CORE,
						0.75f, 0f);
			}
		}
		// the trail: a ribbon along the last positions, thinning and fading
		Deque<Vec3> trail = TRAILS.get(p.getUUID());
		if (trail == null || trail.size() < 2) {
			return;
		}
		Vec3 prev = null;
		int i = 0;
		int n = trail.size();
		for (Vec3 at : trail) {
			// the ribbon starts between the posed boots (where the jets are), not at a fixed height
			Vec3 pt2 = i == 0 ? (nn >= 2 ? np[0].add(np[1]).scale(0.5) : base.add(0, h * 0.35, 0)) : at;
			if (prev != null && !(self && i < 3)) {
				float a0 = 1f - (i - 1) / (float) n;
				float a1 = 1f - i / (float) n;
				BeamDraw.segment(vc, pose, prev, pt2, cam, (glow ? 0.22f : 0.06f) * a0, (glow ? 0.22f : 0.06f) * a1, glow ? FLAME : FLAME_CORE,
						0.55f * a0, 0.55f * a1);
			}
			prev = pt2;
			i++;
		}
	}

	/** The Overcharge: the arc reactor and the eye slits blazing, a halo pulsing round the chest. */
	private static void overcharge(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, float pt, float now, Vec3 cam) {
		Vec3 base = p.getPosition(pt);
		float yaw = Mth.lerp(pt, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
		Vec3 fwd = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
		Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
		double h = p.getBbHeight();
		float pulse = 0.75f + 0.25f * Mth.sin(now * 0.9f);
		Vec3 reactor = base.add(0, h * 0.7, 0).add(fwd.scale(0.17));
		IronManMk6Visuals.ring(vc, pose, reactor, fwd, 0.09f * pulse + 0.03f, glow ? ARC : 0xFFFFFF, 0.95f, cam, 14, glow ? 0.07f : 0.03f);
		IronManMk6Visuals.ring(vc, pose, reactor, fwd, 0.3f + 0.1f * pulse, ARC, glow ? 0.35f * pulse : 0f, cam, 20, 0.04f);
		Vec3 look = p.getViewVector(pt);
		Vec3 eyes = p.getEyePosition(pt).add(look.scale(0.27));
		Vec3 eyeRight = look.cross(new Vec3(0, 1, 0));
		eyeRight = eyeRight.lengthSqr() < 1.0e-4 ? right : eyeRight.normalize();
		for (int side = -1; side <= 1; side += 2) {
			Vec3 e = eyes.add(eyeRight.scale(side * 0.12)).add(0, 0.02, 0);
			BeamDraw.segment(vc, pose, e.subtract(eyeRight.scale(0.05)), e.add(eyeRight.scale(0.05)), cam, glow ? 0.06f : 0.02f, glow ? 0.06f : 0.02f,
					glow ? ARC : 0xFFFFFF, 0.95f, 0.95f);
		}
	}
}
