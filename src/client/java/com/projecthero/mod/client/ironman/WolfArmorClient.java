package com.projecthero.mod.client.ironman;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import com.projecthero.mod.ironman.IronManFlightLook;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.PetBody;
import com.projecthero.mod.ironman.entity.PetPlates;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.WolfRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: which dog wears which suit on this client, and where its shoulder emitters point. */
public final class WolfArmorClient {
	/** Wolf entity id -> the suit on it (or going on / off); rebuilt every tick from the suits themselves. */
	private static final Map<Integer, IronManSentryEntity> WORN = new HashMap<>();
	/** The animals that had a whole suit on at the last tick. */
	private static final java.util.Set<Integer> WHOLE = new java.util.HashSet<>();
	/** Suit entity id -> yaw, pitch, recoil, unfolded (0..1): this tick's and the last one's; then ticks without a target. */
	private static final Map<Integer, float[]> AIM = new HashMap<>();
	private static final Map<Integer, Integer> SHOTS = new HashMap<>();

	/** Suit entity id -> where its two emitters' lenses were last drawn (world). */
	private static final Map<Integer, Vec3[]> MUZZLES = new HashMap<>();
	/** The bolts in the air: from, to, colour, born. */
	private record Bolt(Vec3 from, Vec3 to, int colour, long born) {
	}

	private static final List<Bolt> BOLTS = new ArrayList<>();
	private static final float BOLT_LIFE = 5f;

	private WolfArmorClient() {
	}

	public static void initialize() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof WolfRenderer wolves) {
				helper.register(new WolfArmorLayer(wolves));
			} else if (PetBody.of(type) != null && PetArmorPlates.has(PetBody.of(type))) {
				helper.register(PetArmorLayer.of(renderer, PetBody.of(type)));
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(WolfArmorClient::tick);
		PetFlightClient.initialize();
		com.projecthero.mod.ironman.entity.PetClimbs.clientHolds = pet -> on(pet) != null && (DogClimbClient.climbing(on(pet)) || on(pet).overPet());
		com.projecthero.mod.ironman.IronManHighlight.armouredPet = e -> e instanceof LivingEntity pet && on(pet) != null;
		WorldRenderEvents.AFTER_ENTITIES.register(WolfArmorClient::drawBolts);
		WorldRenderEvents.AFTER_ENTITIES.register(DogClimbClient::render);
		WorldRenderEvents.AFTER_ENTITIES.register(PetAboveClient::render);
	}

	private static void tick(Minecraft mc) {
		WORN.clear();
		WHOLE.clear();
		DogClimbClient.tick(mc);
		PetAboveClient.tick(mc);
		if (mc.level == null) {
			AIM.clear();
			SHOTS.clear();
			MUZZLES.clear();
			BOLTS.clear();
			return;
		}
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof IronManSentryEntity s && s.onPet() && !s.isRemoved()) {
				WORN.put(s.stepperId(), s);
				if (s.stepKind() == IronManSentryEntity.STEP_PET) {
					WHOLE.add(s.stepperId());
				}
				if (mc.level.getEntity(s.stepperId()) instanceof LivingEntity wolf) {
					aimTick(wolf, s);
				}
			}
		}
		AIM.keySet().removeIf(id -> !(mc.level.getEntity(id) instanceof IronManSentryEntity s && s.onPet()));
		SHOTS.keySet().retainAll(AIM.keySet());
		MUZZLES.keySet().retainAll(AIM.keySet());
		BOLTS.removeIf(b -> mc.level.getGameTime() - b.born() > BOLT_LIFE + 1);
	}

	public static IronManSentryEntity on(LivingEntity wolf) {
		IronManSentryEntity s = WORN.isEmpty() ? null : WORN.get(wolf.getId());
		if (s == null || s.onPet() && s.stepperId() == wolf.getId()) {
			return s;
		}
		// it has just been taken off in parts, and those aren't on this screen yet: whole for the few frames until they are
		return WHOLE.contains(wolf.getId()) && !s.isRemoved() && !LentPartsClient.showing(wolf) ? s : null;
	}

	private static void aimTick(LivingEntity wolf, IronManSentryEntity s) {
		float[] a = AIM.computeIfAbsent(s.getId(), k -> new float[] { 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, PetPlates.FOLD_AFTER });
		System.arraycopy(a, 0, a, 4, 4);
		a[8] = s.targetId() >= 0 && s.stepKind() == IronManSentryEntity.STEP_PET ? 0f : a[8] + 1f;
		a[3] = Mth.clamp(a[3] + (a[8] < PetPlates.FOLD_AFTER ? 1f / PetPlates.UNFOLD : -1f / 12f), 0f, 1f);
		float yaw = 0f, pitch = 0f;
		if (s.targetId() >= 0 && wolf.level().getEntity(s.targetId()) instanceof Entity t) {
			Vec3 to = t.getBoundingBox().getCenter().subtract(PetBody.shoulders(wolf));
			yaw = Mth.wrapDegrees((float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90f - wolf.yBodyRot);
			pitch = (float) -(Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG);
		}
		a[0] += Mth.wrapDegrees(yaw - a[0]) * 0.45f;
		a[1] += (pitch - a[1]) * 0.45f;
		int shots = s.shotCounter();
		Integer was = SHOTS.put(s.getId(), shots);
		boolean shot = was != null && was != shots;
		a[2] = shot ? 1.2f : a[2] * 0.6f;
		if (shot && wolf.level().getEntity(s.targetId()) instanceof Entity t) {
			Vec3[] at = MUZZLES.get(s.getId());
			Vec3 from = at == null || at[shots & 1] == null || at[shots & 1].distanceTo(wolf.position()) > 3.0 + wolf.getBbHeight() ? PetBody.shoulders(wolf) : at[shots & 1];
			BOLTS.add(new Bolt(from, t.getBoundingBox().getCenter(), IronManFlightLook.thrustColour(s.suitId()), wolf.level().getGameTime()));
		}
	}

	/** From the layer, in the camera's space. */
	static void muzzle(IronManSentryEntity s, int side, org.joml.Vector3f at) {
		MUZZLES.computeIfAbsent(s.getId(), k -> new Vec3[2])[side & 1] = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().add(at.x, at.y, at.z);
	}

	/** A short streak from the lens to the target, in the suit's own light, and its flash at both ends. */
	private static void drawBolts(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (BOLTS.isEmpty() || mc.level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		Vec3 cam = ctx.camera().getPosition();
		PoseStack.Pose pose = ctx.matrixStack().last();
		VertexConsumer vc = ctx.consumers().getBuffer(RenderType.lightning());
		float now = mc.level.getGameTime() + ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		for (Bolt b : BOLTS) {
			float t = Mth.clamp((now - b.born()) / BOLT_LIFE, 0f, 1f), fade = 1f - t;
			Vec3 way = b.to().subtract(b.from());
			Vec3 head = b.from().add(way.scale(Math.min(1.0, t * 2.5))), tail = b.from().add(way.scale(Math.max(0.0, t * 1.6 - 0.35)));
			streak(vc, pose, tail.subtract(cam), head.subtract(cam), 0.075f, b.colour(), 0.55f * fade);
			streak(vc, pose, tail.subtract(cam), head.subtract(cam), 0.03f, 0xFFFFFF, fade);
			flash(vc, pose, b.from().subtract(cam), 0.2f * fade, b.colour(), 0.8f * fade);
			if (t > 0.4f) {
				flash(vc, pose, head.subtract(cam), 0.45f * fade, b.colour(), fade);
			}
		}
	}

	private static void streak(VertexConsumer vc, PoseStack.Pose pose, Vec3 a, Vec3 b, float half, int rgb, float alpha) {
		Vec3 way = b.subtract(a);
		if (way.lengthSqr() < 1.0e-6) {
			return;
		}
		Vec3 side = way.cross(Math.abs(way.y) > 0.9 * way.length() ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize().scale(half);
		Vec3 up = side.cross(way).normalize().scale(half);
		for (Vec3 s : new Vec3[] { side, up }) {
			quad(vc, pose, a.subtract(s), a.add(s), b.add(s), b.subtract(s), rgb, alpha);
		}
	}

	private static void flash(VertexConsumer vc, PoseStack.Pose pose, Vec3 at, float half, int rgb, float alpha) {
		Vec3 to = at.normalize(), side = to.cross(new Vec3(0, 1, 0)).normalize().scale(half), up = side.cross(to).normalize().scale(half);
		quad(vc, pose, at.subtract(side), at.add(up), at.add(side), at.subtract(up), rgb, alpha);
		Vec3 d = side.add(up).scale(0.45), e = side.subtract(up).scale(0.45);
		quad(vc, pose, at.subtract(d), at.subtract(e), at.add(d), at.add(e), 0xFFFFFF, alpha);
	}

	private static void quad(VertexConsumer vc, PoseStack.Pose pose, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, float alpha) {
		Vec3[] v = { a, b, c, d };
		for (int i = 0; i < 8; i++) { // both ways round
			Vec3 p = v[i < 4 ? i : 7 - i];
			vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, alpha);
		}
	}

	/** The emitters' yaw and pitch from the dog's own facing (degrees), how far they kick back (pixels) and how far they are unfolded (0..1). */
	static float[] aim(LivingEntity wolf, IronManSentryEntity s, float partialTick) {
		float[] a = AIM.get(s.getId());
		return a == null ? new float[4] : new float[] { Mth.rotLerp(partialTick, a[4], a[0]), Mth.lerp(partialTick, a[5], a[1]), Mth.lerp(partialTick, a[6], a[2]),
				Mth.lerp(partialTick, a[7], a[3]) };
	}

	/** v0.18.11 the suit's battle damage on a pet's plates: the end of its textures' name (three stages, painted from tiers 3, 6 and 9). */
	static String hurt(IronManSentryEntity suit) {
		int stage = com.projecthero.mod.ironman.IronManDamageTiers.tier(IronManBattleDamage.sentryIntegrity(suit)) / 3;
		return stage <= 0 ? "" : "_hurt" + Math.min(3, stage);
	}
}
