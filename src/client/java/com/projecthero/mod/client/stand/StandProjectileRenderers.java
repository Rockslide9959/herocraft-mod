package com.projecthero.mod.client.stand;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.mutation.MutationRender;
import com.projecthero.mod.stand.Stands;
import com.projecthero.mod.stand.entity.SpinHoleEntity;
import com.projecthero.mod.stand.entity.ThrowingKnifeEntity;
import com.projecthero.mod.stand.entity.TuskNailEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: the renderers for The World's knives, Tusk's nails (everyone sees both) and Tusk's holes (Stand users only). */
public final class StandProjectileRenderers {
	private StandProjectileRenderers() {
	}

	/** Turns the pose so +Z points along {@code v}. */
	private static void face(PoseStack pose, Vec3 v) {
		if (v.lengthSqr() < 1.0e-6) {
			return;
		}
		float yaw = (float) (Mth.atan2(v.x, v.z) * Mth.RAD_TO_DEG);
		float pitch = (float) (Mth.atan2(v.y, Math.sqrt(v.x * v.x + v.z * v.z)) * Mth.RAD_TO_DEG);
		pose.mulPose(Axis.YP.rotationDegrees(yaw));
		pose.mulPose(Axis.XP.rotationDegrees(-pitch));
	}

	/** DIO's knife: an iron sword item shrunk to a knife, point first along its flight. */
	public static final class Knife extends EntityRenderer<ThrowingKnifeEntity> {
		private static final ItemStack KNIFE = new ItemStack(Items.IRON_SWORD);

		public Knife(EntityRendererProvider.Context ctx) {
			super(ctx);
		}

		@Override
		public void render(ThrowingKnifeEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
			pose.pushPose();
			pose.translate(0f, e.getBbHeight() * 0.5f, 0f);
			face(pose, e.getDeltaMovement());
			// the item's blade runs corner to corner: lay it along +Z, point forward
			pose.mulPose(Axis.YP.rotationDegrees(90f));
			pose.mulPose(Axis.ZP.rotationDegrees(-45f));
			pose.scale(0.55f, 0.55f, 0.55f);
			Minecraft.getInstance().getItemRenderer().renderStatic(KNIFE, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers,
					e.level(), e.getId());
			pose.popPose();
			super.render(e, yaw, partial, pose, buffers, light);
		}

		@Override
		public ResourceLocation getTextureLocation(ThrowingKnifeEntity e) {
			return MutationRender.WHITE;
		}
	}

	/** Where each nail in the air has been on screen, newest first (it starts at the fingertip that fired it). */
	private static final java.util.Map<TuskNailEntity, Track> TRACKS = new java.util.WeakHashMap<>();

	private static final class Track {
		Vec3 start;
		final java.util.ArrayList<Vec3> path = new java.util.ArrayList<>();
		int tick = -1;
	}

	static void reset() {
		TRACKS.clear();
	}

	/**
	 * Johnny's nail (round 3, {@link TuskFx}): a spinning sliver at the head of twisting streaks. It flies down the crosshair on the
	 * server, but is drawn leaving the fingertip and easing onto that line over its first few blocks.
	 */
	public static final class Nail extends EntityRenderer<TuskNailEntity> {
		public Nail(EntityRendererProvider.Context ctx) {
			super(ctx);
		}

		@Override
		public boolean shouldRender(TuskNailEntity e, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) {
			return true; // a small thing with a long trail
		}

		private static Vec3 shown(Track k, Vec3 at, Vec3 dir) {
			double d = at.distanceTo(k.start);
			float w = (float) Mth.clamp(d / 6.0, 0.0, 1.0);
			return k.start.add(dir.scale(d)).lerp(at, w * w * (3f - 2f * w));
		}

		@Override
		public void render(TuskNailEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
			Vec3 at = e.getPosition(partial), mid = new Vec3(0, e.getBbHeight() * 0.5, 0);
			Vec3 v = e.getDeltaMovement(), dir = v.lengthSqr() < 1.0e-6 ? new Vec3(0, 0, 1) : v.normalize();
			Track k = TRACKS.computeIfAbsent(e, n -> new Track());
			if (k.start == null) {
				k.start = e.fromHand() && e.getOwner() instanceof net.minecraft.world.entity.player.Player p ? TuskHand.tip(p, e.finger(), partial) : at.add(mid);
				k.path.add(k.start);
			}
			Vec3 head = shown(k, at.add(mid), dir);
			if (e.tickCount != k.tick) {
				k.tick = e.tickCount;
				k.path.add(0, shown(k, e.getPosition(0f).add(mid), dir));
				while (k.path.size() > 8) {
					k.path.remove(k.path.size() - 1);
				}
			}
			java.util.List<Vec3> path = new java.util.ArrayList<>(k.path);
			path.add(0, head);
			boolean heavy = e.style() == TuskNailEntity.FOCUS || e.style() == TuskNailEntity.SPIN || e.style() == TuskNailEntity.RECTANGLE;
			Vec3 eye = this.entityRenderDispatcher.camera.getPosition();
			float time = e.tickCount + partial;
			pose.pushPose();
			pose.translate(-at.x, -at.y, -at.z);
			org.joml.Matrix4f m = pose.last().pose();
			var vc = buffers.getBuffer(com.projecthero.mod.client.omnitrix.OmnitrixFxRenderType.FLAT);
			TuskFx.trail(vc, m, path, eye, time, e.act(), heavy);
			TuskFx.spinningNail(vc, m, head, dir, eye, ((heavy ? 0.16f : 0.09f) + e.act() * 0.008f) * TuskFx.close(head, eye), time, e.act(), 1f);
			TuskFx.glint(vc, m, head, eye, (heavy ? 0.5f : 0.3f) * TuskFx.close(head, eye), time * 0.5f, TuskFx.CYAN, 0.9f);
			if (e.style() == TuskNailEntity.RECTANGLE) { // v0.18.3: Act 4's Golden Rectangle shot carries the rectangle round its head, turning
				Vec3 side = Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : dir.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(dir).normalize();
				double turn = time * 0.35;
				Vec3 u = side.scale(Math.cos(turn)).add(up.scale(Math.sin(turn))), w = up.scale(Math.cos(turn)).subtract(side.scale(Math.sin(turn)));
				TuskFx.goldenSpiral(vc, m, head, u, w, eye, 0.55f, 1f, 0.95f);
			}
			pose.popPose();
			super.render(e, yaw, partial, pose, buffers, light);
		}

		@Override
		public ResourceLocation getTextureLocation(TuskNailEntity e) {
			return MutationRender.WHITE;
		}
	}

	/** Tusk Act 2's hole: a dark spinning disc with a gold rim, flat on the ground. Only Stand (and Spin) users see it. */
	public static final class Hole extends EntityRenderer<SpinHoleEntity> {
		private static ModelPart disc, rim;

		public Hole(EntityRendererProvider.Context ctx) {
			super(ctx);
		}

		@Override
		public void render(SpinHoleEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null || !Stands.seesStands(mc.player)) {
				return;
			}
			if (disc == null) {
				disc = MutationRender.bake(CubeListBuilder.create()
						.texOffs(0, 0).addBox(-4f, 0f, -2f, 8f, 0.2f, 4f)
						.texOffs(0, 0).addBox(-2f, 0f, -4f, 4f, 0.2f, 8f)
						.texOffs(0, 0).addBox(-3f, 0f, -3f, 6f, 0.2f, 6f), 4, 4);
				rim = MutationRender.bake(CubeListBuilder.create()
						.texOffs(0, 0).addBox(-5f, 0f, -1f, 1f, 0.4f, 2f)
						.texOffs(0, 0).addBox(4f, 0f, -1f, 1f, 0.4f, 2f)
						.texOffs(0, 0).addBox(-1f, 0f, -5f, 2f, 0.4f, 1f)
						.texOffs(0, 0).addBox(-1f, 0f, 4f, 2f, 0.4f, 1f)
						.texOffs(0, 0).addBox(-4f, 0f, -4f, 1f, 0.4f, 1f)
						.texOffs(0, 0).addBox(3f, 0f, -4f, 1f, 0.4f, 1f)
						.texOffs(0, 0).addBox(-4f, 0f, 3f, 1f, 0.4f, 1f)
						.texOffs(0, 0).addBox(3f, 0f, 3f, 1f, 0.4f, 1f), 4, 4);
			}
			float t = e.tickCount + partial;
			float grow = Mth.clamp(t / 6f, 0.1f, 1f);
			var vc = buffers.getBuffer(RenderType.entitySolid(MutationRender.WHITE));
			pose.pushPose();
			pose.translate(0f, 0.02f, 0f);
			pose.mulPose(Axis.YP.rotationDegrees(t * 24f));
			pose.scale(grow * 1.5f, 1f, grow * 1.5f);
			disc.render(pose, vc, LightTexture.pack(4, 4), OverlayTexture.NO_OVERLAY, MutationRender.argb(255, 14, 8, 22));
			rim.render(pose, vc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, MutationRender.argb(255, 242, 194, 48));
			pose.popPose();
			super.render(e, yaw, partial, pose, buffers, light);
		}

		@Override
		public ResourceLocation getTextureLocation(SpinHoleEntity e) {
			return MutationRender.WHITE;
		}
	}
}
