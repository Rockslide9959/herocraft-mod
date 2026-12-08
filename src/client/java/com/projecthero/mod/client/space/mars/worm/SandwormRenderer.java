package com.projecthero.mod.client.space.mars.worm;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.space.suit.SpaceGearMesh;
import com.projecthero.mod.space.mars.worm.SandwormEntity;
import com.projecthero.mod.space.mars.worm.SandwormSpine;
import com.projecthero.mod.space.mars.worm.WormGround;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * v0.18.2: the Sandworm (mesh: scratchpad/mars_v0182/worm.js, 8 pixels a block): stiff armour rings set along the spine over one soft
 * glowing tube, four jaws, and the ridge of sand it pushes up from below (the real ground blocks drawn higher; nothing changes in the world).
 */
public final class SandwormRenderer extends EntityRenderer<SandwormEntity> {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/sandworm.png"), FLESH = ProjectHeroMod.id("textures/entity/sandworm_flesh_glow.png");
	private static final int SIDES = 12;
	private static SpaceGearMesh mesh;

	SandwormRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		mesh = mesh == null ? new SpaceGearMesh("sandworm") : mesh;
	}

	@Override
	public ResourceLocation getTextureLocation(SandwormEntity e) {
		return TEXTURE;
	}

	@Override
	public boolean shouldRender(SandwormEntity e, Frustum frustum, double x, double y, double z) {
		if (e.spine.empty() || !e.shouldRender(x, y, z)) {
			return false;
		}
		AABB b = new AABB(e.position(), e.position());
		for (double s = 0; s <= SandwormSpine.LENGTH; s += 5) {
			Vec3 p = e.spine.at(s);
			b = b.minmax(new AABB(p, p));
		}
		return frustum.isVisible(b.inflate(12));
	}

	@Override
	public void render(SandwormEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
		SandwormSpine s = e.spine;
		if (s.empty()) {
			return;
		}
		double behind = 1 - pt;
		pose.pushPose();
		pose.translate(-Mth.lerp(pt, e.xo, e.getX()), -Mth.lerp(pt, e.yo, e.getY()), -Mth.lerp(pt, e.zo, e.getZ()));
		ridge(e, behind, pose, buffers);
		pose.translate(0, -e.sunk(), 0);
		float jaw = Mth.lerp(pt, e.jawO, e.jaw) * 64;
		if (shows(e, 0, behind, 7)) {
			part(e, "throat", 0, behind, 1, pose, buffers);
			part(e, "neck", SandwormSpine.NECK, behind, 1, pose, buffers);
			pose.pushPose();
			place(s, 0, behind, 1, pose);
			int l = light(e, 0, behind);
			for (int i = 0; i < 4; i++) {
				pose.pushPose();
				pose.mulPose(Axis.ZP.rotationDegrees(i * 90));
				pose.translate(0, -22 / 16f, 0);
				pose.mulPose(Axis.XP.rotationDegrees(-jaw));
				pose.translate(0, 22 / 16f, 0);
				mesh.render("jaw/solid", pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), l);
				pose.popPose();
			}
			pose.popPose();
		}
		for (int i = 0; i < SandwormSpine.RINGS; i++) {
			double at = SandwormSpine.ring(i);
			if (shows(e, at, behind, 4)) {
				part(e, i % 2 == 0 ? "ring" : "ringb", at, behind, (float) SandwormSpine.fat(at), pose, buffers);
			}
		}
		if (shows(e, SandwormSpine.TAIL, behind, 4)) {
			part(e, "tail", SandwormSpine.TAIL, behind, 1, pose, buffers);
		}
		flesh(e, behind, pose, buffers);
		pose.popPose();
	}

	private static boolean shows(SandwormEntity e, double at, double behind, double r) {
		Vec3 p = e.spine.at(at, behind);
		return p.y + r - e.sunk() > WormGround.top(e.level(), p.x, p.z) - 0.5;
	}

	/** The light over the sand, for what is still half in it. */
	private static int light(SandwormEntity e, double at, double behind) {
		Vec3 p = e.spine.at(at, behind);
		return LevelRenderer.getLightColor(e.level(), BlockPos.containing(p.x, Math.max(p.y, WormGround.top(e.level(), p.x, p.z) + 0.5), p.z));
	}

	private static void place(SandwormSpine s, double at, double behind, float fat, PoseStack pose) {
		Vec3 p = s.at(at, behind), w = s.way(at, behind), u = s.up(at, behind), x = u.cross(w);
		pose.translate(p.x, p.y, p.z);
		// the model's y is down and its z is back
		pose.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(new Vector3f((float) x.x, (float) x.y, (float) x.z), new Vector3f((float) -u.x, (float) -u.y, (float) -u.z),
				new Vector3f((float) -w.x, (float) -w.y, (float) -w.z))));
		pose.scale(2 * fat, 2 * fat, 2 * Mth.sqrt(fat));
	}

	private static void part(SandwormEntity e, String name, double at, double behind, float fat, PoseStack pose, MultiBufferSource buffers) {
		pose.pushPose();
		place(e.spine, at, behind, fat, pose);
		VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
		mesh.render(name + "/solid", pose, out, light(e, at, behind));
		mesh.render(name + "/glow", pose, out, LightTexture.FULL_BRIGHT);
		pose.popPose();
	}

	/** The soft body: one tube bent along the whole spine, swelling in slow waves. */
	private static void flesh(SandwormEntity e, double behind, PoseStack pose, MultiBufferSource buffers) {
		SandwormSpine s = e.spine;
		VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(FLESH));
		PoseStack.Pose m = pose.last();
		float time = e.tickCount - (float) behind;
		int dim = e.sunk() > 0 ? 0xFF8A6A60 : -1;
		Vec3[] old = null, now;
		for (double at = 0.75; at <= SandwormSpine.TAIL + 0.3; at += 0.75) {
			Vec3 c = s.at(at, behind), w = s.way(at, behind), u = s.up(at, behind), x = u.cross(w);
			double r = SandwormSpine.FLESH * SandwormSpine.fat(at) * (1 + 0.035 * Mth.sin((float) (at * 0.9 + time * 0.12)));
			now = new Vec3[SIDES + 1];
			for (int i = 0; i <= SIDES; i++) {
				double a = i * Math.PI * 2 / SIDES;
				now[i] = c.add(x.scale(Math.sin(a) * r)).add(u.scale(Math.cos(a) * r));
			}
			if (old != null && shows(e, at, behind, 4)) {
				float v1 = (float) (at % 4 / 4), v0 = v1 - 0.1875f;
				for (int i = 0; i < SIDES; i++) {
					Vec3 n = now[i].add(now[i + 1]).scale(0.5).subtract(c).normalize();
					float u0 = i % 3 / 3f, u1 = u0 + 1 / 3f;
					vertex(out, m, old[i], u0, v0, n, dim);
					vertex(out, m, old[i + 1], u1, v0, n, dim);
					vertex(out, m, now[i + 1], u1, v1, n, dim);
					vertex(out, m, now[i], u0, v1, n, dim);
				}
			}
			old = now;
		}
	}

	private static void vertex(VertexConsumer out, PoseStack.Pose m, Vec3 p, float u, float v, Vec3 n, int colour) {
		out.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(m, (float) n.x, (float) n.y, (float) n.z);
	}

	/** Where it swims just under the surface the ground heaves: the top blocks over it, drawn up to a block and a half higher. */
	private static void ridge(SandwormEntity e, double behind, PoseStack pose, MultiBufferSource buffers) {
		Level level = e.level();
		Vec3 head = e.spine.at(0, behind);
		double deep = WormGround.top(level, head.x, head.z) - head.y;
		if (deep < 2 || deep > 9.5 || e.spine.step() < 0.02) {
			return;
		}
		double strength = Math.min(1, (9.5 - deep) / 4) * Math.min(1, (deep - 2) / 1.5);
		Vec3 way = e.spine.way(0, behind);
		Vec3 nose = head.add(way.x * 4, 0, way.z * 4);
		int r = 22;
		Vec3[] back = new Vec3[14];
		for (int i = 0; i < back.length; i++) {
			back[i] = i < 2 ? nose.lerp(head, i / 2.0) : e.spine.at((i - 2) * 1.6, behind);
		}
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		for (int x = Mth.floor(head.x) - r; x <= Mth.floor(head.x) + r; x++) {
			for (int z = Mth.floor(head.z) - r; z <= Mth.floor(head.z) + r; z++) {
				double h = 0;
				for (int i = 0; i < back.length; i++) {
					double dx = x + 0.5 - back[i].x, dz = z + 0.5 - back[i].z, wide = i < 4 ? 3.6 : 3.0, q = 1 - (dx * dx + dz * dz) / (wide * wide);
					if (q > 0) {
						h = Math.max(h, 1.6 * Math.sqrt(q) * (1 - i / (double) back.length));
					}
				}
				h *= strength;
				if (h < 0.08) {
					continue;
				}
				int y = WormGround.top(level, x, z) - 1;
				BlockState s = level.getBlockState(at.set(x, y, z));
				if (!WormGround.sand(s) && !s.isSolidRender(level, at) || s.getRenderShape() != RenderShape.MODEL) {
					continue;
				}
				pose.pushPose();
				pose.translate(x, y + h, z);
				Minecraft.getInstance().getBlockRenderer().renderSingleBlock(s, pose, buffers, LevelRenderer.getLightColor(level, at.above()), OverlayTexture.NO_OVERLAY);
				if (h > 1) { // no gap under a lump that rose more than a block
					pose.translate(0, -1, 0);
					Minecraft.getInstance().getBlockRenderer().renderSingleBlock(s, pose, buffers, LevelRenderer.getLightColor(level, at.above()), OverlayTexture.NO_OVERLAY);
				}
				pose.popPose();
			}
		}
	}
}
