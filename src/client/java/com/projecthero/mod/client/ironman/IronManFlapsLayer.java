package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.backpack.BackpackLayer;
import com.projecthero.mod.client.ironman.nanite.NaniteFormLayer;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManFlightLook;
import com.projecthero.mod.ironman.IronManFlightLook.ThrusterStyle;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.SuitCloak;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak;
import com.projecthero.mod.ironman.item.IronManArmorItem;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * v0.18.12 (user asked for "flaps with repulsors in flight", film approved): in flight eight pieces of the armour lift off on a hinge, two on
 * the upper back, one on each shoulder and one on each calf, and under each a small repulsor lights. They open one pair after the other soon
 * after take-off and shut after landing.
 *
 * <p>A flap is the armour that is there already: it wears that piece of the suit's own texture, so shut it isn't drawn at all. Every suit on a
 * skin has them, but the Mark I (rockets) and the Hulkbusters. Drawn in each limb's own space, so they follow every pose.
 */
public final class IronManFlapsLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final ResourceLocation BAY = ProjectHeroMod.id("textures/entity/iron_man/flight_flap.png");
	private static final float PX = 1f / 16f;
	/** The armour's outer face on the back of a limb, and how far over it the bay and the shut flap lie (px). */
	private static final float FACE = 2.25f, BAY_UP = 0.1f, FLAP_UP = 0.12f, THICK = 0.3f;
	/** Ticks in the air before the back, the shoulders and the calves open, and on the ground before they shut; how long each takes. */
	private static final int[] OPENS = { 12, 20, 28 }, SHUTS = { 8, 4, 0 };
	private static final float TAKES = 9f;

	private static final class Flaps {
		boolean flying;
		int since = 100;
		final float[] open = new float[3], was = new float[3];
	}

	private static final Map<UUID, Flaps> FLAPS = new HashMap<>();

	private IronManFlapsLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	public static void initialize() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
			if (entityRenderer instanceof PlayerRenderer playerRenderer) {
				helper.register(new IronManFlapsLayer(playerRenderer));
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(IronManFlapsLayer::tick);
	}

	/** Does this suit have flaps? */
	private static boolean has(String suitId) {
		return suitId != null && IronManFlightLook.style(suitId) != ThrusterStyle.ROCKET && !com.projecthero.mod.ironman.HulkbusterHealth.has(suitId);
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null) {
			FLAPS.clear();
			return;
		}
		if (mc.isPaused()) {
			return;
		}
		for (AbstractClientPlayer p : mc.level.players()) {
			boolean flying = p.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false) && has(IronManArmor.wornSuitId(p));
			Flaps f = FLAPS.get(p.getUUID());
			if (f == null) {
				if (!flying) {
					continue;
				}
				FLAPS.put(p.getUUID(), f = new Flaps());
			}
			if (flying != f.flying) {
				f.flying = flying;
				f.since = 0;
			}
			f.since++;
			boolean shut = true;
			for (int i = 0; i < 3; i++) {
				f.was[i] = f.open[i];
				boolean go = f.since > (flying ? OPENS[i] : SHUTS[i]);
				if (go) {
					if (flying && f.open[i] == 0f && !hidden(p)) {
						mc.level.playLocalSound(p.getX(), p.getY() + 1.0, p.getZ(), IronManSounds.SERVO, SoundSource.PLAYERS, 0.18f, 1.5f + 0.15f * i, false);
					}
					f.open[i] = Mth.clamp(f.open[i] + (flying ? 1f : -1.3f) / TAKES, 0f, 1f);
				}
				shut &= f.open[i] <= 0f;
			}
			if (!flying && shut && f.was[0] + f.was[1] + f.was[2] <= 0f) {
				FLAPS.remove(p.getUUID());
			}
		}
		FLAPS.keySet().removeIf(id -> mc.level.getPlayerByUUID(id) == null);
	}

	private static boolean hidden(AbstractClientPlayer p) {
		return p.isInvisible() || SuitCloak.hides(p) || EraOneMk5Cloak.cloaked(p) || NaniteFormLayer.buster(p);
	}

	/** Fast out, a little too far, and back. */
	private static float snap(float t) {
		if (t <= 0f || t >= 1f) {
			return t <= 0f ? 0f : 1f;
		}
		float u = t - 1f;
		return Math.max(0f, 1f + 2.2f * u * u * u + 1.2f * u * u);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbSwing, float limbSwingAmount, float partialTick,
			float ageInTicks, float netHeadYaw, float headPitch) {
		Flaps f = FLAPS.get(p.getUUID());
		if (f == null || hidden(p)) {
			return;
		}
		float[] open = new float[3];
		float speed = Mth.clamp((float) p.getDeltaMovement().length() / 1.5f, 0f, 1f);
		for (int i = 0; i < 3; i++) {
			open[i] = snap(Mth.lerp(partialTick, f.was[i], f.open[i])) * (1f + 0.025f * speed * Mth.sin(ageInTicks * 2.3f + i * 2f)); // they tremble at speed
		}
		PlayerModel<AbstractClientPlayer> m = getParentModel();
		ResourceLocation chest = skin(p, EquipmentSlot.CHEST), legs = skin(p, EquipmentSlot.LEGS);
		String suit = IronManArmor.wornSuitId(p);
		if (suit == null && p.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof IronManArmorItem a) {
			suit = a.suitId();
		}
		int tint = IronManFlightLook.thrustColour(suit);
		float shine = IronManFlightLook.style(suit) == ThrusterStyle.AIR ? 0.3f : 1f; // the Stealth's hardly show
		float flick = shine * (0.93f + 0.07f * Mth.sin(ageInTicks * 2f));
		if (chest != null) {
			if (open[0] > 0.01f && BackpackLayer.backClearance(p, 2f) <= 0f && !IronManSkinOverlay.bare(p, IronManSkinOverlay.JACKET)) {
				flap(pose, buffers, light, m.body, chest, 0.4f, 3.6f, 1f, 7f, 32.4f, 21f, 32.4f, 37f, 3.2f, 52f, open[0], tint, flick);
				flap(pose, buffers, light, m.body, chest, -3.6f, -0.4f, 1f, 7f, 36.4f, 21f, 36.4f, 37f, 3.2f, 52f, open[0], tint, flick);
			}
			if (open[1] > 0.01f && !IronManSkinOverlay.bare(p, IronManSkinOverlay.SLEEVES)) {
				float w = IronManSkinSuits.slim(p) ? 3f : 4f, in = w / 8f;
				flap(pose, buffers, light, m.leftArm, chest, -1f + in, -1f + w - in, -1.2f, 3f, 44.5f, 52.8f, 60.5f, 52.8f, 3f, 48f, open[1], tint, flick);
				flap(pose, buffers, light, m.rightArm, chest, 1f - w + in, 1f - in, -1.2f, 3f, 52.5f, 20.8f, 52.5f, 36.8f, 3f, 48f, open[1], tint, flick);
			}
		}
		if (legs != null && open[2] > 0.01f && !IronManSkinOverlay.bare(p, IronManSkinOverlay.PANTS)) {
			flap(pose, buffers, light, m.leftLeg, legs, -1.5f, 1.5f, 3.6f, 8.6f, 28.5f, 55.6f, 12.5f, 55.6f, 3f, 46f, open[2], tint, flick);
			flap(pose, buffers, light, m.rightLeg, legs, -1.5f, 1.5f, 3.6f, 8.6f, 12.5f, 23.6f, 12.5f, 39.6f, 3f, 46f, open[2], tint, flick);
		}
	}

	private static ResourceLocation skin(AbstractClientPlayer p, EquipmentSlot slot) {
		return p.getItemBySlot(slot).getItem() instanceof IronManArmorItem a && has(a.suitId()) && IronManSkinSuits.skinTight(a.armorSetId())
				? ProjectHeroMod.id("textures/armor/" + a.armorSetId() + ".png") : null;
	}

	/**
	 * One flap on the back (+z) of {@code part}: {@code x0..x1}, {@code y0..y1} in the limb's own pixels, hinged along its top edge ({@code y0}), its
	 * lower edge {@code angle} degrees off when open. {@code u, v} and {@code ou, ov}: where that piece starts in the suit's skin and in its outer
	 * layer, {@code uw} wide (the picture runs from +x to -x: it is seen from behind).
	 */
	private static void flap(PoseStack pose, MultiBufferSource buffers, int light, ModelPart part, ResourceLocation skin, float x0, float x1, float y0, float y1,
			float u, float v, float ou, float ov, float uw, float angle, float open, int tint, float shine) {
		if (!part.visible) {
			return;
		}
		pose.pushPose();
		part.translateAndRotate(pose);
		pose.scale(PX, PX, PX);
		float lit = Mth.clamp((open - 0.25f) / 0.6f, 0f, 1f) * shine, z = FACE + BAY_UP, h = y1 - y0;
		// ---- the bay with its repulsor
		VertexConsumer metal = buffers.getBuffer(RenderType.entityCutoutNoCull(BAY));
		back(metal, pose.last(), x0, x1, y0, y1, z, 0f, 0f, 0.5f, 0.5f, -1, light, 1f);
		if (lit > 0f) {
			back(buffers.getBuffer(RenderType.entityTranslucentEmissive(BAY)), pose.last(), x0, x1, y0, y1, z + 0.03f, 0.5f, 0f, 1f, 0.5f, Math.round(255f * Math.min(1f, lit)) << 24
					| mix(tint), LightTexture.FULL_BRIGHT, 1f);
		}
		// ---- the flap
		pose.pushPose();
		pose.translate(0f, y0, FACE + FLAP_UP);
		pose.mulPose(Axis.XP.rotationDegrees(angle * open));
		metal = buffers.getBuffer(RenderType.entityCutoutNoCull(BAY));
		PoseStack.Pose at = pose.last();
		back(metal, at, x0, x1, 0f, h, 0f, 0f, 0.5f, 0.5f, 1f, -1, light, -1f); // the ribbed inner side
		for (int i = 0; i < 2; i++) { // the edges: lower, upper, both sides
			float y = i == 0 ? h : 0f, n = i == 0 ? 1f : -1f, x = i == 0 ? x1 : x0;
			vertex(metal, at, x0, y, 0f, 0.6f, 0.6f, -1, light, 0f, n, 0f);
			vertex(metal, at, x1, y, 0f, 0.9f, 0.6f, -1, light, 0f, n, 0f);
			vertex(metal, at, x1, y, THICK, 0.9f, 0.9f, -1, light, 0f, n, 0f);
			vertex(metal, at, x0, y, THICK, 0.6f, 0.9f, -1, light, 0f, n, 0f);
			vertex(metal, at, x, 0f, 0f, 0.6f, 0.6f, -1, light, n, 0f, 0f);
			vertex(metal, at, x, h, 0f, 0.9f, 0.6f, -1, light, n, 0f, 0f);
			vertex(metal, at, x, h, THICK, 0.9f, 0.9f, -1, light, n, 0f, 0f);
			vertex(metal, at, x, 0f, THICK, 0.6f, 0.9f, -1, light, n, 0f, 0f);
		}
		VertexConsumer armour = buffers.getBuffer(RenderType.entityCutoutNoCull(skin));
		back(armour, at, x0, x1, 0f, h, THICK, u / 64f, v / 64f, (u + uw) / 64f, (v + h) / 64f, -1, light, 1f);
		back(armour, at, x0, x1, 0f, h, THICK + 0.08f, ou / 64f, ov / 64f, (ou + uw) / 64f, (ov + h) / 64f, -1, light, 1f);
		pose.popPose();
		// ---- its light: a soft plume down and away from the back
		if (lit > 0f) {
			plume(buffers.getBuffer(RenderType.lightning()), pose.last(), (x0 + x1) / 2f, (y0 + y1) / 2f, z + 0.1f, Math.min(x1 - x0, h) * 0.42f, 6.5f * (0.5f + 0.5f * lit), tint, lit);
		}
		pose.popPose();
	}

	/** The repulsor itself: nearly white, in the suit's tint. */
	private static int mix(int rgb) {
		int out = 0;
		for (int s = 0; s <= 16; s += 8) {
			out |= Math.round(Mth.lerp(0.35f, rgb >> s & 255, 255)) << s;
		}
		return out;
	}

	private static void plume(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, float r, float len, int rgb, float a) {
		float dy = 0.755f, dz = 0.656f; // the way it blows; (0, dz, -dy) is across it
		for (int k = 0; k < 2; k++) { // a wide coloured one, a narrow white one in it
			float w = k == 0 ? r : r * 0.5f, l = k == 0 ? len : len * 0.55f;
			int c = k == 0 ? rgb : 0xFFFFFF, near = Math.round((k == 0 ? 130 : 170) * a);
			for (int side = 0; side < 4; side++) {
				double t = Math.PI * side / 4;
				float ax = (float) Math.cos(t) * w, s = (float) Math.sin(t) * w, ay = s * dz, az = -s * dy;
				float ex = x, ey = y + dy * l, ez = z + dz * l;
				for (int turn = 1; turn >= -1; turn -= 2) { // both ways round: this buffer hides backs
					light(vc, p, x, y, z, c, near);
					light(vc, p, x + ax * turn, y + ay * turn, z + az * turn, c, 0);
					light(vc, p, ex, ey, ez, c, 0);
					light(vc, p, x, y, z, c, near);
					light(vc, p, ex, ey, ez, c, 0);
					light(vc, p, x + ax * turn, y + ay * turn, z + az * turn, c, 0);
					light(vc, p, x, y, z, c, near);
					light(vc, p, x, y, z, c, near);
				}
			}
		}
	}

	private static void light(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, int rgb, int a) {
		vc.addVertex(p, x, y, z).setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, a);
	}

	/** A flat piece facing away from the back ({@code n} 1) or to it (-1), its picture as seen from behind. */
	private static void back(VertexConsumer vc, PoseStack.Pose p, float x0, float x1, float y0, float y1, float z, float u0, float v0, float u1, float v1, int argb, int light, float n) {
		vertex(vc, p, x1, y0, z, u0, v0, argb, light, 0f, 0f, n);
		vertex(vc, p, x1, y1, z, u0, v1, argb, light, 0f, 0f, n);
		vertex(vc, p, x0, y1, z, u1, v1, argb, light, 0f, 0f, n);
		vertex(vc, p, x0, y0, z, u1, v0, argb, light, 0f, 0f, n);
	}

	private static void vertex(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, float u, float v, int argb, int light, float nx, float ny, float nz) {
		vc.addVertex(p, x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
	}
}
