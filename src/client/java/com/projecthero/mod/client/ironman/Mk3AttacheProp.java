package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.PortableForm;

import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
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
 * v0.17.7 (user) the Mk III Stark attache case prop -- both of its visual-only portable forms
 * ({@code PortableForms.MK3_ATTACHE_UNFOLD} / {@code MK3_ATTACHE_FOLD}, driven by {@code EraOneAttache}), drawn off the synced
 * clock. The case is the item's own json model ({@code models/item/stark_attache.json}): it splits down the middle into the
 * two half models ({@code stark_attache_half_neg / _pos}) and the handle halves are drawn here (same boxes, same texture --
 * {@code scratchpad/v0177/gen_stark_attache_model.js}).
 *
 * <h2>Unfold (frames count up, Iron Man 2 Mark V style)</h2>
 * <ol>
 *   <li>0 .. dropFrom: in the right hand (the ordinary held item is hidden meanwhile and drawn here);</li>
 *   <li>dropFrom .. dropTo: lowered out of the hand (its live position, captured from the body pass) to stand upright on
 *       the floor in front of the toes, emblem toward you;</li>
 *   <li>dropTo .. openTo: it splits down the middle, both halves tip back flat and slide under your feet as foot plates,
 *       their handle halves telescoping up into two grips at your hands;</li>
 *   <li>the plates fly up out of them to wherever the suit is building, while the foot plates fold away into the boots
 *       (closeFrom ..) and the grips sink back as the arms build.</li>
 * </ol>
 *
 * <h2>Fold (frames count down) -- body pass only, so it follows you while you hold Shift+C</h2>
 * Every plate leaving the body flies into a stack growing in front of the chest (openTo .. dropTo), which compresses into
 * the case between the hands (dropTo .. closeFrom); the right hand takes it down to the side (closeFrom .. dropFrom) where it
 * is the ordinary held case.
 */
final class Mk3AttacheProp implements IronManPortableClient.PortableProp {
	static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/item/stark_attache.png");
	static final ResourceLocation HALF_NEG = ProjectHeroMod.id("item/stark_attache_half_neg");
	static final ResourceLocation HALF_POS = ProjectHeroMod.id("item/stark_attache_half_pos");
	/** The case's size: blocks per 16 case pixels (the held item's display scale). */
	static final float S = 0.75f;
	/** Case pixels (gen_stark_attache_model.js): half width, height, half thickness, the seam gap; the json offset. */
	static final float HALF_W = 6f, H = 9f, HALF_T = 2f, GAP = 0.05f;
	static final Vector3f OFFSET = new Vector3f(8f, 2.5f, 8f);
	/** Unfold: where it stands in front of the toes, where the foot plates lie (their hinge), the grips. */
	static final float FWD = 0.36f, FOOT_Z = -0.21f, GRIP_X = 0.36f, GRIP_Y = 0.62f;
	/** Fold: the stack in front of the chest, in player-model space (blocks, y down, -z forward). */
	static final float STACK_Y = 0.30f, STACK_Z = -0.50f;
	/** Fold: how many plates make the stack (one 0.55 px layer each -- 16 of them are the case's height). */
	static final int STACK_PLATES = 16;
	static final float LAYER = 0.55f;

	// texture cells (4x4 texels on the 64 x 32 sheet)
	private static final int[] GOLD_DARK = { 60, 4 }, HANDLE = { 56, 8 }, PLATE_RED = { 56, 20 }, PLATE_GOLD = { 60, 20 },
			PLATE_SILVER = { 56, 28 }, GUNMETAL = { 60, 28 }, ARC = { 56, 12 };
	private static final int[][] PLATE_CELLS = { PLATE_RED, PLATE_GOLD, PLATE_RED, PLATE_SILVER, PLATE_RED, GUNMETAL };

	private record Capture(Matrix4f matrix, long frame) {
	}

	private static final Map<Integer, Capture> HAND = new HashMap<>();
	private static long renderFrame;
	private static boolean hooked;
	private static ItemStack stack;

	private final boolean fold;

	Mk3AttacheProp(boolean fold) {
		this.fold = fold;
		if (!hooked) {
			hooked = true;
			WorldRenderEvents.START.register(context -> {
				renderFrame++;
				if (HAND.size() > 64) {
					HAND.clear();
				}
			});
		}
	}

	/** The split halves are extra models (not items): loaded with the resources. */
	static void registerModels() {
		ModelLoadingPlugin.register(plugin -> plugin.addModels(HALF_NEG, HALF_POS));
	}

	private static ItemStack stack() {
		if (stack == null) {
			stack = new ItemStack(IronManItems.STARK_ATTACHE);
		}
		return stack;
	}

	// ================================================================ the body pass

	@Override
	public void renderBody(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			PlayerModel<AbstractClientPlayer> model, PortableForm form, float frame) {
		PortableForm.Beats b = form.beats();
		boolean inside = IronManPortableClient.viewedFromInside(player);
		Matrix4f hand = handMatrix(pose, model, player);
		if (!fold) {
			HAND.put(player.getId(), new Capture(hand, renderFrame));
			if (frame <= b.dropFrom() && !inside) {
				heldItem(pose, buffers, light, player, model);
			}
			return;
		}
		// ---- the fold (frames count down)
		if (frame <= b.dropFrom()) {
			heldItem(pose, buffers, light, player, model);
			return;
		}
		Matrix4f stackM = new Matrix4f(pose.last().pose()).mul(stackLocal());
		if (frame < b.closeFrom()) {
			// the right hand takes the finished case down to the side
			float t = smooth((b.closeFrom() - frame) / (float) (b.closeFrom() - b.dropFrom()));
			drawWhole(pose, buffers, light, blend(stackM, hand, t));
			return;
		}
		if (frame < b.dropTo()) {
			// the stack compresses into the case between the hands
			float c = smooth((b.dropTo() - frame) / (float) (b.dropTo() - b.closeFrom()));
			if (c < 0.5f) {
				pose.pushPose();
				pose.last().pose().set(stackM);
				drawStack(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, STACK_PLATES, 0f, 1f - c * 2f);
				pose.popPose();
			} else {
				float k = Mth.lerp((c - 0.5f) * 2f, 0.9f, 1f);
				Matrix4f m = new Matrix4f(stackM).translate(0f, H * 0.5f, 0f).scale(k, k, k).translate(0f, -H * 0.5f, 0f);
				drawWhole(pose, buffers, light, m);
			}
		} else if (frame <= b.openTo()) {
			// plates landing on the growing stack
			float grown = (b.openTo() - frame) / (float) (b.openTo() - b.dropTo()) * STACK_PLATES;
			int n = Math.min(STACK_PLATES, (int) Math.ceil(grown));
			float landing = 1f - (grown - (n - 1)); // the newest plate's last bit of fall
			pose.pushPose();
			pose.last().pose().set(stackM);
			drawStack(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, n, Mth.clamp(landing, 0f, 1f), 1f);
			pose.popPose();
		}
		foldChips(pose, buffers, light, form, frame);
	}

	/** The held case: the ordinary item in the right hand (as the vanilla held-item layer would draw it). */
	private static void heldItem(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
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
	private static Matrix4f handMatrix(PoseStack pose, PlayerModel<AbstractClientPlayer> model, AbstractClientPlayer player) {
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

	/** Fold: the stack / case frame in front of the chest, relative to player-model space (upright, emblem forward). */
	private static Matrix4f stackLocal() {
		return new Matrix4f().translate(0f, STACK_Y, STACK_Z).rotateZ((float) Math.PI).scale(S / 16f).translate(0f, -H * 0.5f, 0f);
	}

	/** The stacked plates (case pixels): {@code n} layers, the top one still {@code landing} (0..1) of its fall to go. */
	private static void drawStack(PoseStack pose, VertexConsumer vc, int light, int n, float landing, float jitter) {
		PoseStack.Pose p = pose.last();
		for (int i = 0; i < n; i++) {
			float y = 0.25f + i * LAYER;
			float r1 = hash(i, 21), r2 = hash(i, 22), r3 = hash(i, 23);
			float drop = i == n - 1 ? landing * 4f : 0f;
			pose.pushPose();
			pose.translate((r1 - 0.5f) * 1.6f * jitter, y + drop, (r2 - 0.5f) * 0.9f * jitter);
			pose.mulPose(Axis.YP.rotationDegrees((r3 - 0.5f) * 24f * jitter + (i == n - 1 ? landing * 50f : 0f)));
			float w = HALF_W - 0.4f - 0.6f * hash(i, 24) * jitter;
			emit(pose.last(), vc, -w, 0f, -HALF_T + 0.2f, w, LAYER * 0.92f, HALF_T - 0.2f, PLATE_CELLS[i % PLATE_CELLS.length],
					255, light);
			pose.popPose();
		}
	}

	/** Fold: the plates flying off the body into the stack -- head, then arms, legs, torso (a pure function of the frame). */
	private static void foldChips(PoseStack pose, MultiBufferSource buffers, int light, PortableForm form, float frame) {
		PortableForm.Beats b = form.beats();
		float age = b.total() - frame;
		float first = 5f, last = b.total() - b.dropTo() - 2f, flight = 6f, every = 0.5f;
		if (age < first || age > last + flight) {
			return;
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
		Matrix4f local = stackLocal();
		int n = (int) ((last - first) / every);
		for (int i = 0; i < n; i++) {
			float launch = first + i * every;
			float t = (age - launch) / flight;
			if (t <= 0f || t >= 1f) {
				continue;
			}
			float r1 = hash(i, 31), r2 = hash(i, 32), r3 = hash(i, 33);
			Vector3f src = foldSource(launch, r1, r2, i);
			// to the top of the stack as it is when the plate lands
			float landFrame = b.total() - (launch + flight);
			float grown = Mth.clamp((b.openTo() - landFrame) / (float) (b.openTo() - b.dropTo()), 0f, 1f) * STACK_PLATES;
			Vector3f dst = local.transformPosition(new Vector3f((r3 - 0.5f) * 6f, 0.25f + grown * LAYER + 0.5f, 0f));
			float e = t * t * (3f - 2f * t);
			float x = Mth.lerp(e, src.x, dst.x), y = Mth.lerp(e, src.y, dst.y) - 0.18f * (float) Math.sin(Math.PI * t);
			float z = Mth.lerp(e, src.z, dst.z) - 0.12f * (float) Math.sin(Math.PI * t);
			float s = 0.045f * (1f - 0.35f * t) + 0.015f * r1;
			pose.pushPose();
			pose.translate(x, y, z);
			pose.mulPose(Axis.YP.rotationDegrees(360f * r3 + 380f * t));
			pose.mulPose(Axis.XP.rotationDegrees(180f * r1 + 280f * t));
			emit(pose.last(), vc, -s * 1.4f, -s * 0.4f, -s, s * 1.4f, s * 0.4f, s, i % 3 == 1 ? PLATE_GOLD : PLATE_RED, 255, light);
			pose.popPose();
		}
	}

	/** Fold: where on the body (player-model space) a plate launched at {@code age} comes from -- the part folding then. */
	private static Vector3f foldSource(float age, float r1, float r2, int i) {
		float side = (i % 2 == 0) ? -1f : 1f;
		if (age < 16f) {
			return new Vector3f((r1 - 0.5f) * 0.4f, -0.3f + r2 * 0.3f, 0.05f); // the helmet, down the back of the head
		}
		if (age < 27f) {
			return new Vector3f(side * (0.33f + 0.06f * r1), 0.1f + r2 * 0.55f, -0.05f); // the arms, up into the shoulders
		}
		if (age < 39f) {
			return new Vector3f(side * (0.1f + 0.06f * r1), 0.8f + r2 * 0.6f, -0.08f); // the legs, up from the soles
		}
		return new Vector3f((r1 - 0.5f) * 0.4f, 0.1f + r2 * 0.55f, -0.16f); // the torso
	}

	// ================================================================ the world pass: the unfold on the floor

	@Override
	public void renderWorld(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			PortableForm form, float frame, IronManPortableClient.Anchor anchor) {
		if (fold) {
			return; // the fold is drawn on the body
		}
		PortableForm.Beats b = form.beats();
		boolean inside = IronManPortableClient.viewedFromInside(player);
		if (frame <= b.dropFrom() && !inside) {
			return; // third person: still in the body pass's hand
		}
		if (frame < b.dropTo() || frame <= b.dropFrom()) {
			net.minecraft.world.phys.Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
			Matrix4f here = new Matrix4f().translate((float) (anchor.pos().x - cam.x), (float) (anchor.pos().y - cam.y),
					(float) (anchor.pos().z - cam.z)).rotateY((float) Math.toRadians(-anchor.yaw()));
			Matrix4f m = lowered(player, b, frame, here, inside ? IronManPortableClient.firstPersonHand(anchor) : null);
			Matrix4f abs = new Matrix4f(pose.last().pose()).mul(m);
			drawWhole(pose, buffers, light, abs);
			return;
		}
		// split into the two foot plates, then folded away into the boots
		float open = smooth((frame - b.dropTo()) / (float) (b.openTo() - b.dropTo()));
		float vanish = smooth((frame - b.closeFrom()) / 6f);
		float floorScale = S / 16f;
		if (vanish < 0.999f) {
			for (int s = -1; s <= 1; s += 2) {
				float angle = (float) Math.toRadians(90f) * open;
				float flat = Mth.lerp(open, 1f, 0.4f);
				float sc = floorScale * (1f - vanish);
				float lift = HALF_T * sc * flat * (float) Math.sin(angle) + 0.004f + 0.5f * sc * (1f - open);
				float z = Mth.lerp(open, FWD, FOOT_Z);
				float x = s * 0.025f * open;
				float land = frame - b.dropTo();
				if (land > 0f && land < 4f) {
					lift += 0.02f * (float) Math.sin(Math.PI * land / 4f);
				}
				Matrix4f m = new Matrix4f(pose.last().pose()).translate(x, lift, z).rotateX(angle).scale(sc, sc, sc * flat);
				drawHalf(pose, buffers, light, m, s);
			}
		}
		renderGrips(pose, buffers, light, b, frame);
		renderChips(pose, buffers, light, form, frame, inside);
	}

	/** Unfold, dropFrom .. dropTo: out of the hand (live) down to stand upright on the floor in front of the toes. */
	private static Matrix4f lowered(AbstractClientPlayer player, PortableForm.Beats b, float frame, Matrix4f here, Matrix4f fpHand) {
		float floorScale = S / 16f;
		Capture c = HAND.get(player.getId());
		Matrix4f hand;
		if (fpHand != null) {
			// your own view: held low on the right like any held item, following the camera, set down from there
			hand = new Matrix4f(fpHand).rotateY((float) Math.toRadians(-20)).scale(floorScale * 0.62f)
					.translate(0f, -H * 0.85f, 0f);
		} else if (c != null && c.frame() == renderFrame) {
			hand = new Matrix4f(here).invert().mul(c.matrix());
		} else {
			hand = new Matrix4f().translate(-0.36f, 0.25f, 0.05f).rotateY((float) Math.toRadians(90)).scale(floorScale);
		}
		float t = Mth.clamp((frame - b.dropFrom()) / (float) (b.dropTo() - b.dropFrom()), 0f, 1f);
		float move = smooth(t);
		Vector3f tH = hand.getTranslation(new Vector3f());
		float sH = hand.getScale(new Vector3f()).x;
		Matrix3f r3 = hand.get3x3(new Matrix3f());
		Vector3f cx = r3.getColumn(0, new Vector3f()).normalize(), cy = r3.getColumn(1, new Vector3f()).normalize();
		Vector3f cz = new Vector3f(cx).cross(cy).normalize();
		cy = new Vector3f(cz).cross(cx).normalize();
		Quaternionf qH = new Quaternionf().setFromNormalized(new Matrix3f(cx, cy, cz)).normalize();
		Vector3f pos = new Vector3f(tH).lerp(new Vector3f(0f, 0.5f * floorScale, FWD), move);
		pos.y += 0.05f * (float) Math.sin(Math.PI * t) * (1f - t);
		Quaternionf rot = new Quaternionf(qH).slerp(new Quaternionf(), smooth(Mth.clamp(t * 1.2f, 0f, 1f)));
		float s = Mth.lerp(move, sH, floorScale);
		return new Matrix4f().translationRotateScale(pos.x, pos.y, pos.z, rot.x, rot.y, rot.z, rot.w, s, s, s);
	}

	/** The handle halves telescope up out of the foot plates into two grips at the hands, and sink back as the arms build. */
	private static void renderGrips(PoseStack pose, MultiBufferSource buffers, int light, PortableForm.Beats b, float frame) {
		float rise = smooth((frame - 12f) / 6f) * (1f - smooth((frame - 36f) / 5f));
		if (rise <= 0.001f) {
			return;
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
		for (int s = -1; s <= 1; s += 2) {
			float x = s * Mth.lerp(rise, 0.16f, GRIP_X);
			float top = 0.05f + rise * (GRIP_Y - 0.05f);
			float zc = Mth.lerp(rise, FOOT_Z + 0.2f, -0.02f);
			PoseStack.Pose p = pose.last();
			// two telescoping rod sections and a collar
			emit(p, vc, x - 0.02f, 0.02f, zc - 0.02f, x + 0.02f, top, zc + 0.02f, GOLD_DARK, 255, light);
			emit(p, vc, x - 0.028f, 0.02f, zc - 0.028f, x + 0.028f, 0.02f + (top - 0.02f) * 0.5f, zc + 0.028f, GOLD_DARK, 255, light);
			emit(p, vc, x - 0.034f, top - 0.012f, zc - 0.034f, x + 0.034f, top + 0.012f, zc + 0.034f, ARC, 255,
					net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
			// the grip (the handle half)
			emit(p, vc, x - 0.03f, top, zc - 0.1f, x + 0.03f, top + 0.06f, zc + 0.1f, HANDLE, 255, light);
		}
	}

	/** Unfold: red / gold plates fly up out of the foot plates to wherever the suit is building (pure function of the frame). */
	private static void renderChips(PoseStack pose, MultiBufferSource buffers, int light, PortableForm form, float frame,
			boolean inside) {
		int first = form.pieceOnAt(3);
		int last = form.beats().sealAt() - 5;
		float flight = 6f, every = 0.6f;
		if (frame < first || frame > last + flight) {
			return;
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
		int n = (int) ((last - first) / every);
		for (int i = 0; i < n; i++) {
			float launch = first + i * every;
			float t = (frame - launch) / flight;
			if (t <= 0f || t >= 1f) {
				continue;
			}
			float r1 = hash(i, 1), r2 = hash(i, 2), r3 = hash(i, 3);
			float side = i % 2 == 0 ? -1f : 1f;
			float sx = side * (0.1f + 0.08f * r1), sz = FOOT_Z + 0.1f + r2 * 0.25f, sy = 0.06f;
			float h = Mk6BriefcaseProp.buildHeight(form, launch + flight);
			boolean arms = h > 0.75f && h < 1.45f && launch > 36f;
			float ex = arms ? side * (0.3f + 0.12f * r3) : (r3 - 0.5f) * 0.45f;
			float ez = launch > 29f && launch < 42f ? 0.2f : 0.02f + (r2 - 0.5f) * 0.12f; // the chest and back come round from behind
			float e = t * t * (3f - 2f * t);
			float x = Mth.lerp(e, sx, ex), z = Mth.lerp(e, sz, ez);
			float y = Mth.lerp(e, sy, h) + 0.25f * (float) Math.sin(Math.PI * t);
			float s = (0.045f * (1f - 0.4f * t) + 0.015f * r1) * IronManPortableClient.nearEyeScale(inside, x, y, z);
			if (s <= 0.001f) {
				continue;
			}
			pose.pushPose();
			pose.translate(x, y, z);
			pose.mulPose(Axis.YP.rotationDegrees(360f * r3 + 400f * t));
			pose.mulPose(Axis.XP.rotationDegrees(180f * r1 + 300f * t));
			emit(pose.last(), vc, -s * 1.4f, -s * 0.4f, -s, s * 1.4f, s * 0.4f, s, i % 3 == 1 ? PLATE_GOLD : PLATE_RED, 255, light);
			pose.popPose();
		}
	}

	// ================================================================ drawing the case

	/** The whole case at {@code m} (an absolute case-pixel frame): both halves and the handle. */
	private static void drawWhole(PoseStack pose, MultiBufferSource buffers, int light, Matrix4f m) {
		drawHalf(pose, buffers, light, m, -1);
		drawHalf(pose, buffers, light, m, 1);
		pose.pushPose();
		pose.last().pose().set(m);
		pose.last().normal().set(new Matrix3f(m).normal());
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
		for (int s = -1; s <= 1; s += 2) {
			float p0 = s > 0 ? 2.2f : -3.2f, p1 = s > 0 ? 3.2f : -2.2f;
			emit(pose.last(), vc, p0, H, -0.6f, p1, H + 1.5f, 0.6f, GOLD_DARK, 255, light);
			float h0 = s > 0 ? GAP : -3.4f, h1 = s > 0 ? 3.4f : -GAP;
			emit(pose.last(), vc, h0, H + 1.5f, -0.7f, h1, H + 2.6f, 0.7f, HANDLE, 255, light);
		}
		pose.popPose();
	}

	/** One half model ({@code side} -1 / +1) at {@code m} (an absolute case-pixel frame). */
	private static void drawHalf(PoseStack pose, MultiBufferSource buffers, int light, Matrix4f m, int side) {
		BakedModel model = Minecraft.getInstance().getModelManager().getModel(side < 0 ? HALF_NEG : HALF_POS);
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
	private static Matrix4f blend(Matrix4f a, Matrix4f b, float t) {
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

	private static void emit(PoseStack.Pose p, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1,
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

	private static float hash(int i, int salt) {
		int h = i * 374761393 + salt * 668265263;
		h = (h ^ (h >>> 13)) * 1274126177;
		return ((h ^ (h >>> 16)) & 0xFFFFFF) / (float) 0x1000000;
	}

	static float smooth(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
	}
}
