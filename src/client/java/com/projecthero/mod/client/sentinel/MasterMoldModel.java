package com.projecthero.mod.client.sentinel;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.sentinel.entity.MasterMoldEntity;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

/**
 * v0.18.11: Master Mold's new body (preview 2, picked by the user), written by {@code scratchpad/master_mold_v01811/gen.js}. The
 * clips move the big parts; this moves what has a life of its own: seventeen heads that glance about, turn to where the light of the
 * Purge Beam gathers and go dark one by one, the flickering grin, and which parts are still on the body in which phase.
 */
final class MasterMoldModel extends GeoModel<MasterMoldEntity> {
	private static final ResourceLocation MODEL = ProjectHeroMod.id("geo/master_mold.geo.json");
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/master_mold.png");
	private static final ResourceLocation ANIMATION = ProjectHeroMod.id("animations/master_mold.animation.json");

	/** Parts that are gone from phase 2 / 3 on, and those that only show from then on. */
	private static final String[] GONE_2 = { "a2_light", "a2_shoulder" }, GONE_3 = { "a3_thigh", "a3_back", "a3_arm" };
	private static final String[] TORN_2 = { "b2_shin", "b2_guts", "b2_light", "b2_shoulder" };
	private static final String[] TORN_3 = { "b3_thigh", "b3_jaw", "b3_chest", "b3_back", "b3_stub", "b3_fore" };

	/** Per head: where it sits (x, y, z in model pixels, 120 tall) and which way it looks at rest (yaw, pitch; + = to its right, down). */
	private static final float[][] HEAD = {
			{ 0f, 90.6f, -7.5f, 0f, -10f },
			{ -11.5f, 93.0f, -6.6f, 14f, -6f },
			{ 11f, 96.1f, -5f, -12f, -4f },
			{ -22.5f, 96.4f, -3f, 34f, -4f },
			{ -6f, 101.1f, -4.6f, 10f, -2f },
			{ 5.6f, 103.3f, -3f, -16f, 2f },
			{ -15.5f, 105.5f, -1f, 24f, 0f },
			{ -29f, 85.8f, -2f, 52f, -12f },
			{ -4f, 112.8f, 1f, 4f, 6f },
			{ 15.6f, 105.1f, 2f, -34f, 4f },
			{ -13f, 115.0f, 4f, 28f, 8f },
			{ 8.4f, 116.0f, 5f, -24f, 10f },
			{ 17f, 112.6f, 8f, -60f, 0f },
			{ -23f, 106.7f, 7f, 78f, 0f },
			{ 2f, 108.5f, 13f, 176f, 0f },
			{ -12f, 102.4f, 14f, 190f, -4f },
			{ 12f, 99.2f, 14f, 160f, -6f } };
	/** Where the light gathers, in the same pixels ({@link MasterMoldEntity#beamOrigin}). */
	private static final float FX = 0f, FY = 84f, FZ = -33f;
	static final String[] HEAD_BONE = new String[MasterMoldEntity.HEADS], EYE_BONE = new String[MasterMoldEntity.HEADS];
	private static final String[] GRIN = { "grin0", "grin1", "grin2" };
	static {
		for (int i = 0; i < MasterMoldEntity.HEADS; i++) {
			HEAD_BONE[i] = i == 0 ? "head" : "h" + i;
			EYE_BONE[i] = "e" + i;
		}
	}

	@Override
	public ResourceLocation getModelResource(MasterMoldEntity e) {
		return MODEL;
	}

	@Override
	public ResourceLocation getTextureResource(MasterMoldEntity e) {
		return TEXTURE;
	}

	@Override
	public ResourceLocation getAnimationResource(MasterMoldEntity e) {
		return ANIMATION;
	}

	private void show(String bone, boolean on) {
		GeoBone b = getAnimationProcessor().getBone(bone);
		if (b != null) {
			b.setHidden(!on);
		}
	}

	private static float noise(int a, int b) {
		int h = a * 374761393 + b * 668265263;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xFFFF) / 65535f;
	}

	/** A glance: held for a while, then a quick turn to the next one. */
	private static float glance(int head, int axis, float t) {
		int hold = 46 + head * 23 % 41;
		float u = (t + head * 37) / hold;
		int k = Mth.floor(u);
		float f = Mth.clamp((u - k) * 4f, 0f, 1f);
		f = f * f * (3f - 2f * f);
		return Mth.lerp(f, noise(head * 7 + axis, k), noise(head * 7 + axis, k + 1)) * 2f - 1f;
	}

	/** Everything here is set, never added: the bones are shared by every Master Mold and keep what the last one left. */
	@Override
	public void setCustomAnimations(MasterMoldEntity e, long instanceId, AnimationState<MasterMoldEntity> state) {
		super.setCustomAnimations(e, instanceId, state);
		float pt = state.getPartialTick();
		float t = e.tickCount + pt + e.getId() % 97 * 13;
		int beat = Mth.floor(t / 2f);
		int phase = e.shownPhase();
		float dying = e.isDeadOrDying() ? e.deathTime + pt : -1f;
		for (String s : GONE_2) show(s, phase < 2);
		for (String s : GONE_3) show(s, phase < 3);
		for (String s : TORN_2) show(s, phase >= 2);
		for (String s : TORN_3) show(s, phase >= 3);

		// the furnace and the Sentinel in it: only while the chest is open
		GeoBone jaw = getAnimationProcessor().getBone("jaw"), unit = getAnimationProcessor().getBone("unit");
		boolean open = jaw != null && Math.abs(jaw.getRotX()) > 0.03f;
		show("maw", open);
		show("unit", open && unit != null && unit.getScaleX() > 0.05f);

		float focus = Mth.lerp(pt, e.focusO, e.focus), gaze = Mth.lerp(pt, e.gazeO, e.gaze);
		EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
		float look = data == null ? 0f : Mth.clamp(data.netHeadYaw(), -50f, 50f) * gaze;
		for (int i = 0; i < MasterMoldEntity.HEADS; i++) {
			GeoBone head = getAnimationProcessor().getBone(HEAD_BONE[i]);
			if (head == null) {
				continue;
			}
			float[] h = HEAD[i];
			boolean dead = MasterMoldEntity.headDead(i, phase);
			// all in "to its right" and "down" degrees
			float yaw = i == 0 ? -look : glance(i, 0, t) * 20f - look * 0.25f;
			float pitch = i == 0 ? 0f : 2f + glance(i, 1, t) * 8f;
			float roll = i == 0 ? 0f : glance(i, 2, t) * 4f;
			float dx = FX - h[0], dy = FY - h[1], dz = FZ - h[2];
			float toYaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, -dz)) - h[3]);
			if (focus > 0.001f && Math.abs(toYaw) < 80f) { // the ones at the back can't see it
				float toPitch = (float) Math.toDegrees(Math.atan2(-dy, Math.sqrt(dx * dx + dz * dz))) - h[4];
				yaw = Mth.lerp(focus, yaw, Mth.clamp(toYaw, -38f, 38f));
				pitch = Mth.lerp(focus, pitch, Mth.clamp(toPitch, -24f, 24f));
				roll *= 1f - focus;
			}
			float limp = dead ? 1f : 0f;
			boolean lit = !dead;
			if (dying >= 0f && !dead) {
				float left = MasterMoldEntity.headDarkAt(i) - dying;
				lit = left > 0f && (left > 9f || noise(i + 90, beat) > 0.45f);
				yaw += left > 0f ? (noise(i, beat) - 0.5f) * 10f : 0f;
				float k = Mth.clamp(-left / 9f, 0f, 1f);
				limp = k * k * (3f - 2f * k);
			} else if (lit) {
				lit = noise(i + 50, beat) > (phase >= 3 ? 0.03f : phase == 2 ? 0.012f : 0.003f) || focus > 0.3f;
			}
			if (limp > 0f) {
				yaw *= 1f - limp;
				pitch = Mth.lerp(limp, pitch, i == 0 ? 16f : 22f);
				roll = Mth.lerp(limp, roll, (i % 2 == 0 ? 13f : -13f));
			}
			head.setRotX(-pitch * Mth.DEG_TO_RAD);
			head.setRotY(-yaw * Mth.DEG_TO_RAD);
			head.setRotZ(roll * Mth.DEG_TO_RAD);
			GeoBone eyes = getAnimationProcessor().getBone(EYE_BONE[i]);
			if (eyes != null) {
				eyes.setHidden(!lit);
				float wide = 1f + 0.22f * focus;
				eyes.setScaleX(wide);
				eyes.setScaleY(wide);
				eyes.setTrackingMatrices(e.beamTicks > 0);
			}
		}

		// the grin: steady when whole, stuttering when broken, out just before the last head
		int slow = Mth.floor(t / 3f);
		boolean out = dying >= MasterMoldEntity.GRIN_DARK_AT;
		float weak = dying >= 0f ? 0.4f : phase >= 3 ? 0.13f : phase == 2 ? 0.06f : 0.025f;
		boolean blink = noise(77, slow) < weak * 0.5f;
		for (int g = 0; g < GRIN.length; g++) {
			show(GRIN[g], !out && !blink && noise(60 + g, slow) >= weak);
		}
	}
}
