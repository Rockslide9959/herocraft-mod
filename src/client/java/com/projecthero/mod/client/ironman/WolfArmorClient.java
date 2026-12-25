package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.Map;

import com.projecthero.mod.ironman.entity.IronManSentryEntity;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.WolfRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: which dog wears which suit on this client, and where its shoulder emitters point. */
public final class WolfArmorClient {
	/** Wolf entity id -> the suit on it (or going on / off); rebuilt every tick from the suits themselves. */
	private static final Map<Integer, IronManSentryEntity> WORN = new HashMap<>();
	/** Suit entity id -> yaw, pitch, recoil: last tick's and this one's. */
	private static final Map<Integer, float[]> AIM = new HashMap<>();
	private static final Map<Integer, Integer> SHOTS = new HashMap<>();

	private WolfArmorClient() {
	}

	public static void initialize() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof WolfRenderer wolves) {
				helper.register(new WolfArmorLayer(wolves));
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(WolfArmorClient::tick);
	}

	private static void tick(Minecraft mc) {
		WORN.clear();
		if (mc.level == null) {
			AIM.clear();
			SHOTS.clear();
			return;
		}
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof IronManSentryEntity s && s.onPet() && !s.isRemoved()) {
				WORN.put(s.stepperId(), s);
				if (mc.level.getEntity(s.stepperId()) instanceof Wolf wolf) {
					aimTick(wolf, s);
				}
			}
		}
		AIM.keySet().removeIf(id -> !(mc.level.getEntity(id) instanceof IronManSentryEntity s && s.onPet()));
		SHOTS.keySet().retainAll(AIM.keySet());
	}

	public static IronManSentryEntity on(Wolf wolf) {
		return WORN.isEmpty() ? null : WORN.get(wolf.getId());
	}

	private static void aimTick(Wolf wolf, IronManSentryEntity s) {
		float[] a = AIM.computeIfAbsent(s.getId(), k -> new float[6]);
		System.arraycopy(a, 0, a, 3, 3);
		float yaw = 0f, pitch = 0f;
		if (s.targetId() >= 0 && wolf.level().getEntity(s.targetId()) instanceof Entity t) {
			Vec3 to = t.getBoundingBox().getCenter().subtract(wolf.position().add(0, 0.95, 0));
			yaw = Mth.wrapDegrees((float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90f - wolf.yBodyRot);
			pitch = (float) -(Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG);
		}
		a[0] += Mth.wrapDegrees(yaw - a[0]) * 0.45f;
		a[1] += (pitch - a[1]) * 0.45f;
		int shots = s.shotCounter();
		Integer was = SHOTS.put(s.getId(), shots);
		a[2] = was != null && was != shots ? 1.2f : a[2] * 0.6f;
	}

	/** The emitters' yaw and pitch from the dog's own facing (degrees) and how far they kick back (pixels). */
	static float[] aim(Wolf wolf, IronManSentryEntity s, float partialTick) {
		float[] a = AIM.get(s.getId());
		return a == null ? new float[3] : new float[] { Mth.rotLerp(partialTick, a[3], a[0]), Mth.lerp(partialTick, a[4], a[1]), Mth.lerp(partialTick, a[5], a[2]) };
	}
}
