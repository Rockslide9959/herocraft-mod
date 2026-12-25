package com.projecthero.mod.client.ironman;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.item.IronManItems;

import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * v0.17.7 (user) the Stark attache case, drawn: whole, as its two halves (they part down the middle), held in the hand, in the
 * Mk III's or the Mk V's colours. The case is the item's own json model ({@code models/item/stark_attache.json}); the halves are
 * {@code stark_attache_half_neg / _pos} and the handle is drawn here (same boxes, same texture --
 * {@code scratchpad/v0177/gen_stark_attache_model.js}). v0.18.11: what the case does while the suit goes on and off is
 * {@link AttacheFilmProp}; the Suit Platform draws it through {@link AttacheCaseRender}.
 */
final class Mk3AttacheProp {
	static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/item/stark_attache.png");
	static final ResourceLocation HALF_NEG = ProjectHeroMod.id("item/stark_attache_half_neg");
	static final ResourceLocation HALF_POS = ProjectHeroMod.id("item/stark_attache_half_pos");
	/** The case's size: blocks per 16 case pixels (the held item's display scale). */
	static final float S = 0.75f;
	/** Case pixels (gen_stark_attache_model.js): half width, height, half thickness, the seam gap; the json offset. */
	static final float HALF_W = 6f, H = 9f, HALF_T = 2f, GAP = 0.05f;
	static final Vector3f OFFSET = new Vector3f(8f, 2.5f, 8f);
	// texture cells (4x4 texels on the 64 x 32 sheet)
	static final int[] GOLD_DARK = { 60, 4 }, HANDLE = { 56, 8 }, PLATE_RED = { 56, 20 }, PLATE_GOLD = { 60, 20 },
			ARC = { 56, 12 };

	private Mk3AttacheProp() {
	}

	/** The split halves are extra models (not items): loaded with the resources. */
	static void registerModels() {
		ModelLoadingPlugin.register(plugin -> plugin.addModels(HALF_NEG, HALF_POS, HALF_NEG_MK5, HALF_POS_MK5));
		// v0.17.7 (user): a case holding the Mk V draws the Mk V-coloured model (the override in item/stark_attache.json)
		net.minecraft.client.renderer.item.ItemProperties.register(IronManItems.STARK_ATTACHE, ProjectHeroMod.id("attache_mk5"),
				(s, level, entity, seed) -> com.projecthero.mod.ironman.item.StarkAttacheItem.isMk5(s) ? 1f : 0f);
	}

	// ---------------- v0.17.7 (user): "match the colours of the mark 5 suitcase to the mark 5 itself" ----------------
	//
	// The Mk V folds into the same item, recoloured from its stealth armour (gen_stark_attache_model.js: gunmetal navy body,
	// steel-blue trim, the red glow where the Mk III's arc blue is). Every piece of the prop -- the held case, the halves, the
	// handle, the arc light, the plates flying out of / into the chest and the origami panels -- is drawn from {@link #tex()}
	// and {@link #stack()}, so a frame set to the Mk V ({@link #mk5}) draws all of it in the Mk V's colours.

	static final ResourceLocation TEXTURE_MK5 = ProjectHeroMod.id("textures/item/stark_attache_mk5.png");
	static final ResourceLocation HALF_NEG_MK5 = ProjectHeroMod.id("item/stark_attache_mk5_half_neg");
	static final ResourceLocation HALF_POS_MK5 = ProjectHeroMod.id("item/stark_attache_mk5_half_pos");
	/** The colours this frame is drawn in (render thread only): set per player / per platform before drawing. */
	static boolean mk5;

	static ResourceLocation tex() {
		return mk5 ? TEXTURE_MK5 : TEXTURE;
	}

	private static ItemStack stack() {
		return com.projecthero.mod.ironman.item.StarkAttacheItem.display(
				mk5 ? com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.SUIT : null);
	}

	/**
	 * Which case this player's fold / unfold shows: the worn suit's while any of it is on, else the case in a hand (the start of
	 * an unfold, the end of a fold).
	 */
	static boolean mk5For(AbstractClientPlayer player) {
		String worn = com.projecthero.mod.ironman.IronManArmor.wornSuitId(player);
		if (worn != null) {
			return com.projecthero.mod.ironman.item.StarkAttacheItem.isMk5Suit(worn);
		}
		for (ItemStack held : new ItemStack[] { player.getMainHandItem(), player.getOffhandItem() }) {
			if (held.getItem() instanceof com.projecthero.mod.ironman.item.StarkAttacheItem) {
				return com.projecthero.mod.ironman.item.StarkAttacheItem.isMk5(held);
			}
		}
		return false;
	}

	/** The held case: the ordinary item in the right hand (as the vanilla held-item layer would draw it). */
	static void heldItem(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			PlayerModel<AbstractClientPlayer> model) {
		pose.pushPose();
		model.translateToHand(HumanoidArm.RIGHT, pose);
		pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
		pose.mulPose(Axis.YP.rotationDegrees(180.0F));
		pose.translate(-1.0F / 16.0F, 0.125F, -0.625F);
		Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer().renderItem(player, stack(),
				ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, pose, buffers, light);
		pose.popPose();
	}

	/** The case frame (case pixels, origin at the bottom centre) of the case held in the right hand, absolute. */
	static Matrix4f handMatrix(PoseStack pose, PlayerModel<AbstractClientPlayer> model, AbstractClientPlayer player) {
		pose.pushPose();
		model.translateToHand(HumanoidArm.RIGHT, pose);
		pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
		pose.mulPose(Axis.YP.rotationDegrees(180.0F));
		pose.translate(-1.0F / 16.0F, 0.125F, -0.625F);
		BakedModel baked = Minecraft.getInstance().getItemRenderer().getModel(stack(), player.level(), player, player.getId());
		baked.getTransforms().getTransform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND).apply(false, pose);
		pose.translate(-0.5F, -0.5F, -0.5F);
		Matrix4f m = new Matrix4f(pose.last().pose()).scale(1f / 16f).translate(OFFSET);
		pose.popPose();
		return m;
	}

	// ================================================================ drawing the case

	/** The whole case at {@code m} (an absolute case-pixel frame): both halves and the handle. */
	static void drawWhole(PoseStack pose, MultiBufferSource buffers, int light, Matrix4f m) {
		drawHalf(pose, buffers, light, m, -1);
		drawHalf(pose, buffers, light, m, 1);
		pose.pushPose();
		pose.last().pose().set(m);
		pose.last().normal().set(new Matrix3f(m).normal());
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(tex()));
		for (int s = -1; s <= 1; s += 2) {
			float p0 = s > 0 ? 2.2f : -3.2f, p1 = s > 0 ? 3.2f : -2.2f;
			emit(pose.last(), vc, p0, H, -0.6f, p1, H + 1.5f, 0.6f, GOLD_DARK, 255, light);
			float h0 = s > 0 ? GAP : -3.4f, h1 = s > 0 ? 3.4f : -GAP;
			emit(pose.last(), vc, h0, H + 1.5f, -0.7f, h1, H + 2.6f, 0.7f, HANDLE, 255, light);
		}
		pose.popPose();
	}

	/** One half model ({@code side} -1 / +1) at {@code m} (an absolute case-pixel frame). */
	static void drawHalf(PoseStack pose, MultiBufferSource buffers, int light, Matrix4f m, int side) {
		BakedModel model = Minecraft.getInstance().getModelManager().getModel(mk5 ? (side < 0 ? HALF_NEG_MK5 : HALF_POS_MK5)
				: side < 0 ? HALF_NEG : HALF_POS);
		if (model == null || model == Minecraft.getInstance().getModelManager().getMissingModel()) {
			return;
		}
		pose.pushPose();
		pose.last().pose().set(m);
		pose.last().normal().set(new Matrix3f(m).normal());
		// case pixels -> the baked model's block units (json / 16, recentred by the item renderer's -0.5)
		pose.scale(16f, 16f, 16f);
		pose.translate(0.5f - OFFSET.x / 16f, 0.5f - OFFSET.y / 16f, 0.5f - OFFSET.z / 16f);
		Minecraft.getInstance().getItemRenderer().render(stack(), ItemDisplayContext.NONE, false, pose, buffers, light,
				OverlayTexture.NO_OVERLAY, model);
		pose.popPose();
	}

	/** {@code a} (t = 0) to {@code b} (t = 1): translation lerped, rotation slerped, uniform scale lerped. */
	static Matrix4f blend(Matrix4f a, Matrix4f b, float t) {
		Vector3f ta = a.getTranslation(new Vector3f()), tb = b.getTranslation(new Vector3f());
		float sa = a.getScale(new Vector3f()).x, sb = b.getScale(new Vector3f()).x;
		Quaternionf qa = rotation(a), qb = rotation(b);
		Vector3f tp = ta.lerp(tb, t);
		Quaternionf q = qa.slerp(qb, t);
		float s = Mth.lerp(t, sa, sb);
		return new Matrix4f().translationRotateScale(tp.x, tp.y, tp.z, q.x, q.y, q.z, q.w, s, s, s);
	}

	private static Quaternionf rotation(Matrix4f m) {
		Matrix3f r3 = m.get3x3(new Matrix3f());
		Vector3f cx = r3.getColumn(0, new Vector3f()).normalize(), cy = r3.getColumn(1, new Vector3f()).normalize();
		Vector3f cz = new Vector3f(cx).cross(cy).normalize();
		cy = new Vector3f(cz).cross(cx).normalize();
		return new Quaternionf().setFromNormalized(new Matrix3f(cx, cy, cz)).normalize();
	}

	// ---------------- geometry helpers

	static void emit(PoseStack.Pose p, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1,
			int[] cell, int a, int light) {
		float u0 = (cell[0] + 0.5f) / 64f, u1 = (cell[0] + 3.5f) / 64f, v0 = (cell[1] + 0.5f) / 32f, v1 = (cell[1] + 3.5f) / 32f;
		float[][] faces = {
				{ 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1 },
				{ 0, 0, -1, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0 },
				{ 1, 0, 0, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1 },
				{ -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0 },
				{ 0, 1, 0, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0 },
				{ 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1 } };
		float[][] uv = { { u0, v1 }, { u1, v1 }, { u1, v0 }, { u0, v0 } };
		for (float[] f : faces) {
			for (int k = 0; k < 4; k++) {
				vc.addVertex(p, f[3 + k * 3], f[4 + k * 3], f[5 + k * 3]).setColor(255, 255, 255, a).setUv(uv[k][0], uv[k][1])
						.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, f[0], f[1], f[2]);
			}
		}
	}

	static float smooth(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
	}
}
