package com.projecthero.mod.client.saiyan.ape;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import com.projecthero.mod.saiyan.ape.ApeConfig;
import com.projecthero.mod.saiyan.ape.ApeState;
import com.projecthero.mod.saiyan.ape.SaiyanApe;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.texture.AutoGlowingTexture;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * v0.18.2: draws the Great Ape in place of the player ({@code PlayerRendererApeMixin}). GeckoLib multiplies the model by the player's
 * own scale, so {@link #FIT} alone makes the 86 px rig 6 blocks tall at 3x. The brown ape wears Saiyan armour, the golden one a mane
 * and a pelt. {@link #renderArms} is first person: the same forearms and fists.
 */
public class ApeRenderer extends GeoReplacedEntityRenderer<AbstractClientPlayer, ApeAnimatable> {
	public static final float FIT = 96f / 86.07f / 3f;
	private static final String[] FUR = { "gold_mane", "back_fur", "right_shoulder_fur", "left_shoulder_fur" };
	private static final String[] ARMOUR = { "armor_chest", "armor_belly", "armor_hips" };

	private static ApeRenderer instance;

	private final ApeModel ape;
	/** Running the animation only, nothing drawn. */
	private boolean ghost;

	public ApeRenderer(EntityRendererProvider.Context context) {
		super(context, new ApeModel(), ApeAnimatable.INSTANCE);
		this.ape = (ApeModel) getGeoModel();
		withScale(FIT);
		addRenderLayer(new AutoGlowingGeoLayer<>(this) {
			@Override
			public void render(PoseStack pose, ApeAnimatable animatable, BakedGeoModel model, RenderType type, MultiBufferSource buffers,
					VertexConsumer buffer, float partial, int light, int overlay) {
				if (!ghost) {
					super.render(pose, animatable, model, type, buffers, buffer, partial, light, overlay);
				}
			}
		});
	}

	public static void rebuild(EntityRendererProvider.Context context) {
		instance = new ApeRenderer(context);
	}

	public static ApeRenderer get() {
		return instance;
	}

	/** The ape's body is out (until then the trembling player is drawn). */
	public static boolean shown(AbstractClientPlayer player, ApeState s, float partial) {
		return s.exiting() ? player.getScale() > 1.01f || player.level().getGameTime() - s.exitAt() < ApeConfig.SHRINK_TICKS - 2
				: player.level().getGameTime() + partial - s.since() >= ApeConfig.BODY_AT;
	}

	/** {@code ghost}: only keep the clip running, so the change is on the right frame when the body takes over. */
	public void draw(AbstractClientPlayer player, ApeState s, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light,
			boolean ghost) {
		this.ape.golden = s.golden();
		this.ghost = ghost;
		// the size attribute moves once a tick: smooth it
		float smooth = ApeClient.scale(player, partial) / Math.max(0.01f, player.getScale());
		this.scaleWidth = FIT * smooth;
		this.scaleHeight = FIT * smooth;
		try {
			render(player, yaw, partial, pose, buffers, glow(s, light));
		} finally {
			this.ghost = false;
			this.scaleWidth = FIT;
			this.scaleHeight = FIT;
		}
	}

	/** Golden fur lights itself. */
	private static int glow(ApeState s, int light) {
		return s.golden() ? LightTexture.pack(Math.max(LightTexture.block(light), 13), LightTexture.sky(light)) : light;
	}

	@Override
	public void preRender(PoseStack pose, ApeAnimatable animatable, BakedGeoModel model, MultiBufferSource buffers, VertexConsumer buffer,
			boolean isReRender, float partial, int light, int overlay, int colour) {
		if (!isReRender) {
			for (String b : FUR) {
				model.getBone(b).ifPresent(bone -> bone.setHidden(!ape.golden));
			}
			for (String b : ARMOUR) {
				model.getBone(b).ifPresent(bone -> bone.setHidden(ape.golden));
			}
		}
		super.preRender(pose, animatable, model, buffers, buffer, isReRender, partial, light, overlay, colour);
	}

	@Override
	public RenderType getRenderType(ApeAnimatable animatable, ResourceLocation texture, MultiBufferSource buffer, float partialTick) {
		return this.ghost ? null : super.getRenderType(animatable, texture, buffer, partialTick);
	}

	/** Name tags the way a player gets them. */
	@Override
	public boolean shouldShowName(AbstractClientPlayer player) {
		return !this.ghost && super.shouldShowName(player);
	}

	// ---------------------------------------------------------------- first person

	public void renderArms(LocalPlayer player, ApeState s, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		this.ape.golden = s.golden();
		light = glow(s, light);
		float age = player.level().getGameTime() + partial - s.moveAt();
		float walk = Mth.lerp(partial, player.walkDistO, player.walkDist) * 1.6f;
		float sway = Math.min(1f, player.walkAnimation.speed(partial));
		for (int side = 0; side < 2; side++) {
			boolean right = side == 0;
			float step = Mth.sin(walk + side * Mth.PI) * sway;
			float breathe = Mth.sin((player.tickCount + partial) * 0.08f + side) * 0.012f;
			float x = 1.12f;
			float y = -1.1f + breathe + 0.1f * step;
			float z = -1.75f - 0.2f * step;
			float tip = 0f;
			switch (s.move()) {
				case SaiyanApe.MOVE_POUND -> { // up over the head, down into the ground
					float up = Mth.clamp(age / 11f, 0f, 1f) * (1f - Mth.clamp((age - 12f) / 4f, 0f, 1f));
					float down = Mth.clamp((age - 12f) / 4f, 0f, 1f) * (1f - Mth.clamp((age - 22f) / 10f, 0f, 1f));
					y += 1.0f * up - 0.25f * down;
					x -= 0.45f * Math.max(up, down);
					z -= 0.5f * down;
					tip = 35f * up - 35f * down;
				}
				case SaiyanApe.MOVE_CHEST -> {
					float beat = (age - ApeConfig.BEAT_FROM) / ApeConfig.BEAT_EVERY;
					if (beat > -1f && beat < ApeConfig.BEATS) {
						float in = Math.max(0f, Mth.cos((beat + side) * Mth.PI));
						x -= 0.65f * in;
						z += 0.35f * in;
						y += 0.2f;
					}
				}
				case SaiyanApe.MOVE_CHARGE, SaiyanApe.MOVE_FIRE -> {
					x += 0.2f;
					y -= 0.2f;
				}
				case SaiyanApe.MOVE_LEAP -> y += 0.25f;
				default -> {
				}
			}
			pose.pushPose();
			pose.translate(right ? x : -x, y, z);
			pose.scale(0.62f, 0.62f, 0.62f);
			pose.mulPose(Axis.YP.rotationDegrees(right ? 10f : -10f));
			pose.mulPose(Axis.XP.rotationDegrees(112f + tip)); // the elbow down and back, the fist leading
			pose.translate(right ? -21f / 16f : 21f / 16f, -30f / 16f, 0f); // the fist's middle on the origin
			arm(right ? "right_" : "left_", pose, buffers, partial, light);
			pose.popPose();
		}
	}

	private void arm(String side, PoseStack pose, MultiBufferSource buffers, float partial, int light) {
		BakedGeoModel model = this.ape.getBakedModel(this.ape.getModelResource(this.animatable));
		GeoBone forearm = model.getBone(side + "forearm").orElse(null);
		if (forearm == null) {
			return;
		}
		// every clip keys these, so the body's next draw puts them back
		rest(forearm, 0f);
		model.getBone(side + "hand").ifPresent(b -> rest(b, 0f));
		model.getBone(side + "fingers").ifPresent(b -> rest(b, 0.35f));
		ResourceLocation texture = this.ape.getTextureResource(this.animatable);
		for (RenderType type : new RenderType[] { RenderType.entityCutoutNoCull(texture), AutoGlowingTexture.getRenderType(texture) }) {
			renderRecursively(pose, this.animatable, forearm, type, buffers, buffers.getBuffer(type), true, partial, light,
					OverlayTexture.NO_OVERLAY, -1);
		}
	}

	private static void rest(GeoBone bone, float curl) {
		bone.updateRotation(curl, 0f, 0f);
		bone.updatePosition(0f, 0f, 0f);
		bone.updateScale(1f, 1f, 1f);
	}

	static boolean firstPerson(AbstractClientPlayer player) {
		Minecraft mc = Minecraft.getInstance();
		return player == mc.player && mc.options.getCameraType().isFirstPerson();
	}
}
