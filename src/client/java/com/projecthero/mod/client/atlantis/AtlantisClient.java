package com.projecthero.mod.client.atlantis;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.atlantis.AtlantisEntityTypes;
import com.projecthero.mod.atlantis.block.AtlantisBlocks;
import com.projecthero.mod.atlantis.entity.AtlanteanSoldier;
import com.projecthero.mod.atlantis.CharybdisNet;
import com.projecthero.mod.atlantis.entity.CharybdisBoss;
import com.projecthero.mod.atlantis.entity.CharybdisSpine;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * v0.18.7: the Sunken City's client side. Atlantean soldiers are drawn with the player model in their own skins
 * ({@code textures/entity/atlantis/}), raising the trident to throw like a drowned and tilting into a swim; Charybdis
 * through GeckoLib (its eyes, crest and tail lights glow via {@code charybdis_glowmask.png}; red-eyed {@code charybdis_enraged}
 * in phase 2). Cut-out layers for the see-through blocks. No client state.
 */
public final class AtlantisClient {
	private AtlantisClient() {
	}

	/** Bodies seen for the first time, waiting for their entity (cleared on disconnect). */
	private static final Map<Integer, List<Vector3f>> PATHS = new HashMap<>();

	public static void initialize() {
		EntityRendererRegistry.register(AtlantisEntityTypes.SOLDIER, SoldierRenderer::new);
		EntityRendererRegistry.register(AtlantisEntityTypes.CHARYBDIS, CharybdisRenderer::new);
		EntityRendererRegistry.register(AtlantisEntityTypes.CHARYBDIS_PART, NoopRenderer::new);
		ClientPlayNetworking.registerGlobalReceiver(CharybdisNet.Path.TYPE, (p, ctx) -> {
			if (ctx.client().level != null && ctx.client().level.getEntity(p.id()) instanceof CharybdisBoss b) {
				b.spine.load(p.points().stream().map(Vec3::new).toList());
			} else {
				PATHS.put(p.id(), p.points()); // she isn't here yet: her first frame picks it up
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(PATHS::clear));
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(), AtlantisBlocks.CONCH_SWITCH, AtlantisBlocks.FLOOD_SLUICE);
	}

	/** A path that came before she did, applied on her first frame. */
	static void takePath(CharybdisBoss b) {
		if (!PATHS.isEmpty()) {
			List<Vector3f> path = PATHS.remove(b.getId());
			if (path != null) {
				b.spine.load(path.stream().map(Vec3::new).toList());
			}
			if (PATHS.size() > 16) {
				PATHS.clear();
			}
		}
	}

	/** The player model with the drowned's trident-throw arm; a chanter's arms raised to the sea. */
	public static final class SoldierModel extends PlayerModel<AtlanteanSoldier> {
		public SoldierModel(ModelPart root) {
			super(root, false);
		}

		@Override
		public void prepareMobModel(AtlanteanSoldier entity, float limbSwing, float limbSwingAmount, float partialTick) {
			this.rightArmPose = HumanoidModel.ArmPose.EMPTY;
			this.leftArmPose = HumanoidModel.ArmPose.EMPTY;
			if (entity.getMainHandItem().is(Items.TRIDENT)) {
				HumanoidModel.ArmPose pose = entity.isAggressive() ? HumanoidModel.ArmPose.THROW_SPEAR : HumanoidModel.ArmPose.ITEM;
				if (entity.getMainArm() == HumanoidArm.RIGHT) {
					this.rightArmPose = pose;
				} else {
					this.leftArmPose = pose;
				}
			}
			super.prepareMobModel(entity, limbSwing, limbSwingAmount, partialTick);
		}

		@Override
		public void setupAnim(AtlanteanSoldier entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
			super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
			if (entity.chanter()) {
				float sway = Mth.sin(ageInTicks * 0.15f) * 0.12f;
				this.rightArm.xRot = -2.7f + sway;
				this.leftArm.xRot = -2.7f - sway;
				this.rightArm.zRot = 0.35f;
				this.leftArm.zRot = -0.35f;
				this.rightArm.yRot = 0f;
				this.leftArm.yRot = 0f;
				this.head.xRot = -0.35f + sway * 0.5f;
				this.rightSleeve.copyFrom(this.rightArm);
				this.leftSleeve.copyFrom(this.leftArm);
				this.hat.copyFrom(this.head);
			}
		}
	}

	public static final class SoldierRenderer extends HumanoidMobRenderer<AtlanteanSoldier, SoldierModel> {
		public SoldierRenderer(EntityRendererProvider.Context ctx) {
			super(ctx, new SoldierModel(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
		}

		@Override
		public ResourceLocation getTextureLocation(AtlanteanSoldier entity) {
			return entity.skin().texture();
		}

		@Override
		protected void scale(AtlanteanSoldier entity, PoseStack pose, float partialTick) {
			float s = entity.captain() ? 1.0625f : 0.9375f; // the player model is drawn at 15/16 like a player
			pose.scale(s, s, s);
		}

		@Override
		protected void setupRotations(AtlanteanSoldier entity, PoseStack pose, float bob, float yBodyRot, float partialTick, float scale) {
			super.setupRotations(entity, pose, bob, yBodyRot, partialTick, scale);
			float swim = entity.getSwimAmount(partialTick);
			if (swim > 0.0f) {
				float tilt = Mth.lerp(swim, 0.0f, -10.0f - entity.getXRot());
				pose.rotateAround(Axis.XP.rotationDegrees(tilt), 0.0f, entity.getBbHeight() / 2.0f / scale, 0.0f);
			}
		}
	}

	/**
	 * v0.18.7 rework: Charybdis through GeckoLib, drawn at {@link #SCALE} (one model pixel = 0.625 blocks). Her head and her fourteen body
	 * segments are top-level bones; each frame the head is turned to where she looks and every segment is placed and turned along her
	 * spine (the path her head swam, {@link CharybdisSpine}), with a slow swimming wave and, during the tail slam, the tail lifted and
	 * crashed down. Everything below those bones (the maw's petals, eyes, tendrils, fins, spines) is keyframe-animated as usual. Glow
	 * mask via {@code AutoGlowingGeoLayer}; red-eyed {@code charybdis_enraged} in phase 2.
	 */
	public static final class CharybdisRenderer extends GeoEntityRenderer<CharybdisBoss> {
		public static final float SCALE = 10f;

		private CharybdisBoss current;
		private Vec3 origin = Vec3.ZERO;
		private Quaternionf toModel = new Quaternionf();
		private float pt;

		public CharybdisRenderer(EntityRendererProvider.Context context) {
			super(context, new CharybdisModel());
			withScale(SCALE);
			this.shadowRadius = 0f;
			addRenderLayer(new AutoGlowingGeoLayer<>(this));
		}

		@Override
		public boolean shouldRender(CharybdisBoss e, Frustum frustum, double x, double y, double z) {
			if (!e.shouldRenderAtSqrDistance(e.distanceToSqr(x, y, z))) {
				return false;
			}
			return e.spine.empty() ? frustum.isVisible(e.getBoundingBoxForCulling().inflate(40)) : frustum.isVisible(e.spine.bounds());
		}

		@Override
		public void render(CharybdisBoss entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
			takePath(entity);
			current = entity;
			pt = partialTick;
			origin = new Vec3(Mth.lerp(partialTick, entity.xo, entity.getX()), Mth.lerp(partialTick, entity.yo, entity.getY()),
					Mth.lerp(partialTick, entity.zo, entity.getZ()));
			float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
			toModel = new Quaternionf().rotationY((float) Math.toRadians(-(180f - bodyYaw)));
			super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
			current = null;
		}

		@Override
		protected float getDeathMaxRotation(CharybdisBoss animatable) {
			return 0.0f; // she sinks into the pit instead
		}

		@Override
		public void renderRecursively(PoseStack poseStack, CharybdisBoss animatable, GeoBone bone, RenderType renderType, MultiBufferSource bufferSource,
				VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
			String name = bone.getName();
			CharybdisBoss e = current;
			boolean head = "head".equals(name);
			int seg = name.startsWith("seg") && bone.getParent() == null ? parseSeg(name) : -1;
			if (e == null || e.spine.empty() || (!head && seg < 0)) {
				super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
				return;
			}
			Vec3 at, way, up;
			if (head) {
				at = point(e, 0);
				float pitch = Mth.lerp(pt, e.xRotO, e.getXRot());
				float yaw = Mth.rotLerp(pt, e.yHeadRotO, e.yHeadRot);
				way = Vec3.directionFromRotation(pitch, yaw);
				up = Math.abs(way.y) > 0.95 ? e.spine.up(0, 1 - pt) : new Vec3(0, 1, 0);
			} else {
				double s = CharybdisSpine.segment(seg);
				at = point(e, s);
				Vec3 d = point(e, Math.max(0, s - 1.2)).subtract(point(e, s + 1.2));
				way = d.lengthSqr() < 1e-6 ? e.spine.way(s, 1 - pt) : d.normalize();
				up = e.spine.up(s, 1 - pt);
			}
			Vector3f p1 = model(at.subtract(origin));
			Vector3f w = toModel.transform(way.toVector3f()).normalize();
			Vector3f u = toModel.transform(up.toVector3f());
			// a frame with its -Z along the way to the head and +Y up
			Vector3f zAxis = new Vector3f(w).negate();
			Vector3f yAxis = new Vector3f(u).sub(new Vector3f(zAxis).mul(u.dot(zAxis)));
			if (yAxis.lengthSquared() < 1e-6f) {
				yAxis.set(0, 0, 1).sub(new Vector3f(zAxis).mul(zAxis.z));
			}
			yAxis.normalize();
			Vector3f xAxis = new Vector3f(yAxis).cross(zAxis).normalize();
			Quaternionf q = new Quaternionf().setFromNormalized(new Matrix3f(xAxis, yAxis, zAxis));
			float px = bone.getPivotX() / 16f, py = bone.getPivotY() / 16f, pz = bone.getPivotZ() / 16f;
			poseStack.pushPose();
			poseStack.translate(p1.x, p1.y, p1.z);
			poseStack.mulPose(q);
			poseStack.translate(-px, -py, -pz);
			super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
			poseStack.popPose();
		}

		private static int parseSeg(String name) {
			try {
				return Integer.parseInt(name.substring(3));
			} catch (NumberFormatException ex) {
				return -1;
			}
		}

		/** World offset from the render origin -> model units (blocks / SCALE, in the model's turned frame). */
		private Vector3f model(Vec3 off) {
			return toModel.transform(off.toVector3f()).div(SCALE);
		}

		/** A spot on her body this frame: the spine, a slow swimming wave and the tail slam's lift. */
		private Vec3 point(CharybdisBoss e, double s) {
			double behind = 1 - pt;
			Vec3 p = e.spine.at(s, behind);
			if (s <= 0) {
				return p;
			}
			Vec3 way = e.spine.way(s, behind), up = e.spine.up(s, behind);
			Vec3 side = up.cross(way);
			float t = e.tickCount + pt;
			double k = s / CharybdisSpine.LENGTH;
			double amp = e.isDeadOrDying() ? 0.2 : 0.35 + 1.1 * k;
			p = p.add(side.scale(Math.sin(t * 0.11 - s * 0.16) * amp)).add(up.scale(Math.sin(t * 0.07 - s * 0.1) * amp * 0.35));
			if (e.act() == CharybdisBoss.ACT_TAIL && s > CharybdisBoss.TAIL_FROM - 10) {
				double f = Math.pow((s - (CharybdisBoss.TAIL_FROM - 10)) / (CharybdisSpine.LENGTH - CharybdisBoss.TAIL_FROM + 10), 1.6);
				p = p.add(0, tailLift(e.tickCount - e.actStart + pt) * f * 14.0, 0);
			}
			return p;
		}

		/** The tail slam: up over the wind-up, a crash just past the impact tick, then settling. */
		private static double tailLift(float k) {
			float w = CharybdisBoss.TAIL_WINDUP;
			if (k < w - 4) {
				return Mth.sin((float) (k / (w - 4) * Math.PI * 0.5));
			}
			if (k < w) {
				return 1.0 - (k - (w - 4)) / 4.0 * 1.35;
			}
			if (k < w + 8) {
				return -0.35 * (1 - (k - w) / 8.0);
			}
			return 0;
		}
	}

	static final class CharybdisModel extends GeoModel<CharybdisBoss> {
		private static final ResourceLocation MODEL = ProjectHeroMod.id("geo/charybdis.geo.json");
		private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/charybdis.png");
		private static final ResourceLocation TEXTURE_ENRAGED = ProjectHeroMod.id("textures/entity/charybdis_enraged.png");
		private static final ResourceLocation ANIMATION = ProjectHeroMod.id("animations/charybdis.animation.json");

		@Override
		public ResourceLocation getModelResource(CharybdisBoss animatable) {
			return MODEL;
		}

		@Override
		public ResourceLocation getTextureResource(CharybdisBoss animatable) {
			return animatable.enraged() ? TEXTURE_ENRAGED : TEXTURE;
		}

		@Override
		public ResourceLocation getAnimationResource(CharybdisBoss animatable) {
			return ANIMATION;
		}
	}
}
