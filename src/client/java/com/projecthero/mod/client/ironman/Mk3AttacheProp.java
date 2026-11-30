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
import com.projecthero.mod.ironman.gantry.GantryTimeline;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.PortableForm;

import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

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
 * v0.17.7 (user) the Mk III Stark attache case prop -- both of its visual-only portable forms
 * ({@code PortableForms.MK3_ATTACHE_UNFOLD} / {@code MK3_ATTACHE_FOLD}, driven by {@code EraOneAttache}), drawn off the synced
 * clock. The case is the item's own json model ({@code models/item/stark_attache.json}): it splits down the middle into the
 * two half models ({@code stark_attache_half_neg / _pos}) and the handle is drawn here (same boxes, same texture --
 * {@code scratchpad/v0177/gen_stark_attache_model.js}).
 *
 * <h2>Round 2: out from the chest (user: "when putting on the armour the suit starts unfolding from the chest ... and do the
 * same for the reverse")</h2>
 * Both forms share one timetable and this prop draws the same picture for a frame either way -- the unfold plays the
 * frames forwards, the fold backwards. All of it is in the body pass, so it rides the body.
 * <ol>
 *   <li>0 .. dropFrom: the case in the right hand (the ordinary held item is hidden meanwhile and drawn here);</li>
 *   <li>dropFrom .. dropTo: raised from the hand to the chest, upright, emblem out, both hands on it;</li>
 *   <li>dropTo .. openTo: pressed flat on the chest, the arc reactor lights and the case splits down its seam, each half
 *       swinging round to lie along a side of the torso;</li>
 *   <li>openTo .. closeFrom: the halves sink into the torso sides while the chest plate spreads from the arc reactor;</li>
 *   <li>meanwhile red / gold plates fly out of the chest to wherever the suit is building (arms, legs, helmet), and hinged
 *       origami chains unfold over each part from its chest-side root ({@link #drawPanels}).</li>
 * </ol>
 * First person, unfold only: frames 0 .. dropTo are drawn by the world pass from your first-person hand (the body's hand
 * hangs out of view) up to the chest point, where the body pass takes over.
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
	/** The case held to the chest, player-model space (blocks, y down, -z forward): its centre height and depth. */
	static final float CHEST_Y = 0.32f, HOLD_Z = -0.30f, PRESS_Z = -0.225f;
	/** Model pixels -> case pixels (1 model px = 1/16 block; 1 case px = S/16 block). */
	static final float MPX = 1f / S;

	// texture cells (4x4 texels on the 64 x 32 sheet)
	static final int[] GOLD_DARK = { 60, 4 }, HANDLE = { 56, 8 }, PLATE_RED = { 56, 20 }, PLATE_GOLD = { 60, 20 },
			ARC = { 56, 12 };

	private record Capture(Matrix4f matrix, long frame) {
	}

	private static final Map<Integer, Capture> HAND = new HashMap<>();
	private static long renderFrame;
	private static boolean hooked;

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

	// ================================================================ the body pass

	@Override
	public void renderBody(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			PlayerModel<AbstractClientPlayer> model, PortableForm form, float frame) {
		PortableForm.Beats b = form.beats();
		mk5 = mk5For(player); // v0.17.7 (user): the Mk V's case and plates in the Mk V's colours
		boolean inside = IronManPortableClient.viewedFromInside(player);
		drawPanels(pose, buffers, light, model, form, frame, inside);
		chestChips(pose, buffers, light, form, frame, inside);
		Matrix4f hand = handMatrix(pose, model, player);
		// where the body pass holds the case at the chest this frame (the first-person world pass ends its lift there)
		HAND.put(player.getId(), new Capture(new Matrix4f(pose.last().pose()).mul(chestLocal(HOLD_Z)), renderFrame));
		// your own unfold, before the case reaches the chest: the world pass draws it from your first-person hand
		boolean worldPassOwns = inside && !fold && frame < b.dropTo();
		if (frame <= b.dropFrom()) {
			if (!worldPassOwns) {
				heldItem(pose, buffers, light, player, model);
			}
			return;
		}
		Matrix4f body = new Matrix4f(pose.last().pose());
		if (frame < b.dropTo()) {
			if (!worldPassOwns) {
				// raised from the hand to the chest (the fold: brought down from the chest into the hand)
				float t = smooth((frame - b.dropFrom()) / (float) (b.dropTo() - b.dropFrom()));
				drawWhole(pose, buffers, light, blend(hand, new Matrix4f(body).mul(chestLocal(HOLD_Z)), t));
			}
			return;
		}
		drawOpening(pose, buffers, light, body, b, frame);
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

	/**
	 * The case frame at the chest, relative to player-model space: upright (case +y up), emblem forward, its centre
	 * {@link #CHEST_Y} below the neck and {@code z} in front of the body's centre (case pixels, origin at the bottom centre).
	 */
	private static Matrix4f chestLocal(float z) {
		return new Matrix4f().translate(0f, CHEST_Y, z).rotateZ((float) Math.PI).scale(S / 16f).translate(0f, -H * 0.5f, 0f);
	}

	/**
	 * dropTo .. closeFrom: pressed onto the chest, split down the seam, each half swinging round its outer edge to lie along a
	 * side of the torso (front face out), then shrinking into it. The arc reactor glows through the seam as it opens.
	 */
	private static void drawOpening(PoseStack pose, MultiBufferSource buffers, int light, Matrix4f body, PortableForm.Beats b,
			float frame) {
		float press = smooth((frame - b.dropTo()) / 2.5f);
		float open = smooth((frame - b.dropTo() - 1.5f) / (b.openTo() - b.dropTo() - 1.5f));
		float sink = smooth((frame - b.openTo()) / (float) (b.closeFrom() - b.openTo()));
		Matrix4f chest = new Matrix4f(body).mul(chestLocal(Mth.lerp(press, HOLD_Z, PRESS_Z)));
		if (open <= 0f) {
			drawWhole(pose, buffers, light, chest);
		} else if (sink < 0.999f) {
			// the case frame's z origin is PRESS_Z in front of the body's centre line
			float torsoZ = -PRESS_Z * 16f * MPX;
			float sideX = 4f * MPX + HALF_T; // a half's centre once it lies along a torso side
			for (int s = -1; s <= 1; s += 2) {
				float cx0 = s * (HALF_W * 0.5f + GAP), cx1 = s * sideX;
				float cx = Mth.lerp(open, cx0, cx1) * (1f - 0.25f * sink);
				float cz = Mth.lerp(open, 0f, torsoZ - 0.6f * MPX) - 1.6f * open * (1f - open) * HALF_W; // bows out round the chest
				float k = 1f - sink;
				Matrix4f m = new Matrix4f(chest).translate(cx, H * 0.5f, cz).rotateY((float) Math.toRadians(-s * 90f * open))
						.scale(Mth.lerp(open, 1f, 0.8f) * k, Mth.lerp(open, 1f, 0.9f) * k, k)
						.translate(-s * HALF_W * 0.5f, -H * 0.5f, 0f);
				drawHalf(pose, buffers, light, m, s);
			}
		}
		// the arc reactor lights behind the seam as the case opens, and fades into the finished chest plate
		float glow = smooth((frame - b.dropTo()) / 3f) * (1f - smooth((frame - b.openTo() - 2f) / 6f));
		if (glow > 0.01f) {
			VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(tex()));
			pose.pushPose();
			pose.last().pose().set(body);
			pose.last().normal().set(new Matrix3f(body).normal());
			float r = 0.03f + 0.025f * glow, y = 0.27f, z = -0.135f;
			emit(pose.last(), vc, -r, y - r, z - 0.012f, r, y + r, z + 0.01f, ARC, 255, LightTexture.FULL_BRIGHT);
			pose.popPose();
		}
	}

	/**
	 * Red / gold plates flying out of the chest to wherever the suit is building -- the torso, the arms, the legs, the helmet
	 * (a pure function of the frame, so the fold, running backwards, flies them back into the chest).
	 */
	private static void chestChips(PoseStack pose, MultiBufferSource buffers, int light, PortableForm form, float frame,
			boolean inside) {
		float first = form.beats().dropTo() + 2f, last = form.beats().sealAt() - 6f, flight = 5f, every = 0.5f;
		if (frame < first || frame > last + flight) {
			return;
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(tex()));
		int n = (int) ((last - first) / every);
		for (int i = 0; i < n; i++) {
			float launch = first + i * every;
			float t = (frame - launch) / flight;
			if (t <= 0f || t >= 1f) {
				continue;
			}
			float r1 = hash(i, 1), r2 = hash(i, 2), r3 = hash(i, 3);
			Vector3f dst = buildSpot(form, launch + flight, i, r2, r3);
			if (dst == null || inside && dst.y < 0.05f) {
				continue; // nothing building then / the helmet, never in front of your own eyes
			}
			float e = t * t * (3f - 2f * t);
			float x = Mth.lerp(e, (r1 - 0.5f) * 0.08f, dst.x);
			float y = Mth.lerp(e, 0.27f, dst.y) - 0.06f * (float) Math.sin(Math.PI * t);
			float z = Mth.lerp(e, -0.17f, dst.z) - 0.14f * (float) Math.sin(Math.PI * t);
			float s = 0.04f * (1f - 0.35f * t) + 0.012f * r1;
			pose.pushPose();
			pose.translate(x, y, z);
			pose.mulPose(Axis.YP.rotationDegrees(360f * r3 + 400f * t));
			pose.mulPose(Axis.XP.rotationDegrees(180f * r1 + 300f * t));
			emit(pose.last(), vc, -s * 1.4f, -s * 0.4f, -s, s * 1.4f, s * 0.4f, s, i % 3 == 1 ? PLATE_GOLD : PLATE_RED, 255, light);
			pose.popPose();
		}
	}

	/** Where (player-model space) the suit is building at frame {@code f}, for chip {@code i}; null when nothing is. */
	private static Vector3f buildSpot(PortableForm form, float f, int i, float r2, float r3) {
		float side = i % 2 == 0 ? -1f : 1f;
		int[] groups = { GantryTimeline.JACKET, GantryTimeline.R_SLEEVE, GantryTimeline.PANTS, GantryTimeline.HELMET };
		int[] live = new int[groups.length];
		int nLive = 0;
		for (int g : groups) {
			float a = form.appear(g, 0f), z = form.appear(g, 1f);
			if (!Float.isNaN(a) && f >= a && f <= z) {
				live[nLive++] = g;
			}
		}
		if (nLive == 0) {
			return null;
		}
		int g = live[(i / 2) % nLive];
		float p = Mth.clamp((f - form.appear(g, 0f)) / Math.max(1f, form.appear(g, 1f) - form.appear(g, 0f)), 0f, 1f);
		return switch (g) {
			case GantryTimeline.JACKET -> new Vector3f(side * (0.06f + 0.2f * p * r3), 0.27f + (r2 - 0.5f) * 0.6f * (0.3f + p),
					p > 0.6f && r3 > 0.5f ? 0.15f : -0.15f);
			case GantryTimeline.R_SLEEVE -> new Vector3f(side * (0.33f + 0.06f * r3), 0.05f + 0.62f * p, -0.04f);
			case GantryTimeline.PANTS -> new Vector3f(side * (0.12f + 0.05f * r3), 0.78f + 0.68f * p, -0.1f);
			default -> new Vector3f((r3 - 0.5f) * 0.3f, -0.05f - 0.35f * p, 0.08f);
		};
	}

	// ================================================================ the folding faces (both directions, the body pass)
	//
	// v0.17.7 (user): "it should look like the model faces itself are folding and unfolding ... combine this with the suit
	// building and extending itself". Over every part a few hinged chains of thin red / gold plates (origami strips) ride the
	// same frame windows as the texel build. Round 2: every chain's root is on the chest side of its part -- the torso bands
	// start at the arc reactor and wrap round to the back, the arms at the shoulders, the legs at the hips, the helmet at the
	// neck -- so the plates open out from the chest. A strip arrives as a folded stack at its root, unfolds panel by panel
	// along the part (each hinge swinging ~170 degrees flat onto the surface) with the armour building in underneath it, then
	// the laid plates sink into the finished armour. The fold plays the same frames backwards: plates rise out of the armour,
	// fold up hinge by hinge toward the chest and are gone.

	/** A hinged chain on one model part (part-local pixels, y down, -z forward). */
	private record Strip(int part, float[] start, float[] u, float[] n, float width, float[] seg, float[] rest, int stage,
			float lift) {
	}

	private static final int HEAD = 0, BODY = 1, R_ARM = 2, L_ARM = 3, R_LEG = 4, L_LEG = 5;
	private static final float[] FOUR3 = { 3f, 3f, 3f, 3f }, NO_TURN4 = { 0f, 0f, 0f, 0f };
	private static java.util.List<Strip> strips;

	private static java.util.List<Strip> strips() {
		if (strips != null) {
			return strips;
		}
		java.util.List<Strip> l = new java.util.ArrayList<>();
		// torso: bands from the chest centre round each side to the back (the arc reactor band first)
		int jk = GantryTimeline.JACKET;
		float[] wrapSeg = { 2f, 2f, 2f, 2f, 2f, 2f }, wrapTurn = { 0f, 0f, 90f, 0f, 90f, 0f };
		for (float yc : new float[] { 4f, 9f }) {
			for (float side : new float[] { -1f, 1f }) {
				l.add(new Strip(BODY, v(0, yc, -2), v(side, 0, 0), v(0, 0, -1), yc < 6f ? 6f : 5f, wrapSeg, wrapTurn, jk, 1.3f));
			}
		}
		// arms: from the shoulder down to the fingers
		for (int arm : new int[] { R_ARM, L_ARM }) {
			float side = arm == R_ARM ? -1f : 1f, cx = side;
			int st = arm == R_ARM ? GantryTimeline.R_SLEEVE : GantryTimeline.L_SLEEVE;
			l.add(new Strip(arm, v(cx, -2, -2), v(0, 1, 0), v(0, 0, -1), 4f, FOUR3, NO_TURN4, st, 1.3f));
			l.add(new Strip(arm, v(cx, -2, 2), v(0, 1, 0), v(0, 0, 1), 4f, FOUR3, NO_TURN4, st, 1.3f));
			l.add(new Strip(arm, v(cx + 2f * side, -2, 0), v(0, 1, 0), v(side, 0, 0), 4f, FOUR3, NO_TURN4, st, 1.3f));
		}
		// legs: from the hips down to the soles
		for (int leg : new int[] { R_LEG, L_LEG }) {
			float side = leg == R_LEG ? -1f : 1f;
			int g = GantryTimeline.PANTS;
			l.add(new Strip(leg, v(0, 0, -2), v(0, 1, 0), v(0, 0, -1), 4f, FOUR3, NO_TURN4, g, 0.9f));
			l.add(new Strip(leg, v(0, 0, 2), v(0, 1, 0), v(0, 0, 1), 4f, FOUR3, NO_TURN4, g, 0.9f));
			l.add(new Strip(leg, v(2f * side, 0, 0), v(0, 1, 0), v(side, 0, 0), 4f, FOUR3, NO_TURN4, g, 0.9f));
		}
		// helmet: up from the nape, over the top, down the face; and up each side from the jaw
		int hm = GantryTimeline.HELMET;
		l.add(new Strip(HEAD, v(0, 0, 4), v(0, -1, 0), v(0, 0, 1), 8f, new float[] { 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2 },
				new float[] { 0, 0, 0, 0, 90, 0, 0, 0, 90, 0, 0, 0 }, hm, 1.4f));
		for (float side : new float[] { -1f, 1f }) {
			l.add(new Strip(HEAD, v(4f * side, 0, 0), v(0, -1, 0), v(side, 0, 0), 8f, new float[] { 2, 2, 2, 2 }, NO_TURN4, hm, 1.4f));
		}
		strips = java.util.List.copyOf(l);
		return strips;
	}

	private static float[] v(float x, float y, float z) {
		return new float[] { x, y, z };
	}

	/** How long (frames) the laid plates take to sink into the finished armour. */
	static final float SINK = 5f;

	private static void drawPanels(PoseStack pose, MultiBufferSource buffers, int light, PlayerModel<AbstractClientPlayer> model,
			PortableForm form, float frame, boolean inside) {
		VertexConsumer vc = null;
		for (Strip s : strips()) {
			if (inside && s.part() == HEAD) {
				continue; // never over your own eyes
			}
			float a = form.appear(s.stage(), 0f), b = form.appear(s.stage(), 1f);
			if (Float.isNaN(a) || frame <= a || frame >= b + SINK) {
				continue;
			}
			float prog = Mth.clamp((frame - a) / Math.max(1f, b - a), 0f, 1f);
			float sink = Mth.clamp((frame - b) / SINK, 0f, 1f);
			if (vc == null) {
				vc = buffers.getBuffer(RenderType.entityCutoutNoCull(tex()));
			}
			net.minecraft.client.model.geom.ModelPart part = switch (s.part()) {
				case HEAD -> model.head;
				case BODY -> model.body;
				case R_ARM -> model.rightArm;
				case L_ARM -> model.leftArm;
				case R_LEG -> model.rightLeg;
				default -> model.leftLeg;
			};
			pose.pushPose();
			part.translateAndRotate(pose);
			pose.scale(1f / 16f, 1f / 16f, 1f / 16f);
			drawStrip(pose.last(), vc, light, s, prog, sink);
			pose.popPose();
		}
	}

	/** Rotates the frame ({@code u} along, {@code n} out) about the hinge axis by {@code deg} (positive turns u toward -n). */
	private static void hinge(Vector3f u, Vector3f n, float deg) {
		float r = (float) Math.toRadians(deg), c = Mth.cos(r), sn = Mth.sin(r);
		Vector3f u2 = new Vector3f(u).mul(c).sub(new Vector3f(n).mul(sn));
		Vector3f n2 = new Vector3f(n).mul(c).add(new Vector3f(u).mul(sn));
		u.set(u2.normalize());
		n.set(n2.normalize());
	}

	/** One chain at unfold progress {@code prog} (0 a folded stack at the root .. 1 laid flat), {@code sink} into the armour. */
	private static void drawStrip(PoseStack.Pose p, VertexConsumer vc, int light, Strip s, float prog, float sink) {
		int k = s.seg().length;
		Vector3f pos = new Vector3f(s.start()[0], s.start()[1], s.start()[2]);
		Vector3f u = new Vector3f(s.u()[0], s.u()[1], s.u()[2]);
		Vector3f n = new Vector3f(s.n()[0], s.n()[1], s.n()[2]);
		Vector3f w = new Vector3f(u).cross(n).normalize();
		float arrive = smooth(prog * k * 1.5f);
		float lift = s.lift() * (1f - 1.6f * sink) + 0.4f * (1f - arrive);
		float th = 0.45f * (1f - sink);
		if (th <= 0.02f) {
			return;
		}
		for (int i = 0; i < k; i++) {
			if (i > 0) {
				// the hinge between panel i-1 and i: folded (alternating ~170 deg, a zig-zag stack) until the unfold reaches it
				float open = smooth(Mth.clamp(prog * k - (i - 0.15f), 0f, 1f));
				float sign = (i % 2 == 1) ? -1f : 1f;
				hinge(u, n, s.rest()[i] * open + sign * 170f * (1f - open));
			} else if (arrive < 1f) {
				hinge(u, n, -70f * (1f - arrive)); // the stack tips up off the surface as it arrives
			}
			float len = s.seg()[i];
			Vector3f o = new Vector3f(pos).add(new Vector3f(n).mul(lift + 0.02f * i)).sub(new Vector3f(w).mul(s.width() * 0.5f));
			int[] cell = (i % 3 == 2) ? PLATE_GOLD : (i % 3 == 1 ? PLATE_RED : RED_DARK_PLATE);
			box(p, vc, o, new Vector3f(u).mul(len * 0.96f), new Vector3f(w).mul(s.width()), new Vector3f(n).mul(th), cell, light);
			// a gold hinge pin along the leading edge
			Vector3f e = new Vector3f(o).add(new Vector3f(u).mul(len * 0.9f));
			box(p, vc, e, new Vector3f(u).mul(len * 0.1f), new Vector3f(w).mul(s.width()), new Vector3f(n).mul(th * 1.3f), PLATE_GOLD,
					light);
			pos.add(new Vector3f(u).mul(len));
		}
	}

	private static final int[] RED_DARK_PLATE = { 60, 0 };

	/** An oriented box: corner {@code o}, edges {@code a}, {@code b}, {@code c}. */
	private static void box(PoseStack.Pose p, VertexConsumer vc, Vector3f o, Vector3f a, Vector3f b, Vector3f c, int[] cell,
			int light) {
		float u0 = (cell[0] + 0.5f) / 64f, u1 = (cell[0] + 3.5f) / 64f, v0 = (cell[1] + 0.5f) / 32f, v1 = (cell[1] + 3.5f) / 32f;
		Vector3f[] q = new Vector3f[8];
		for (int i = 0; i < 8; i++) {
			q[i] = new Vector3f(o);
			if ((i & 1) != 0) {
				q[i].add(a);
			}
			if ((i & 2) != 0) {
				q[i].add(b);
			}
			if ((i & 4) != 0) {
				q[i].add(c);
			}
		}
		int[][] faces = { { 0, 2, 3, 1 }, { 4, 5, 7, 6 }, { 0, 1, 5, 4 }, { 2, 6, 7, 3 }, { 0, 4, 6, 2 }, { 1, 3, 7, 5 } };
		float[][] uv = { { u0, v1 }, { u1, v1 }, { u1, v0 }, { u0, v0 } };
		for (int[] f : faces) {
			Vector3f e1 = new Vector3f(q[f[1]]).sub(q[f[0]]), e2 = new Vector3f(q[f[3]]).sub(q[f[0]]);
			Vector3f nn = e1.cross(e2);
			if (nn.lengthSquared() < 1e-8f) {
				continue;
			}
			nn.normalize();
			for (int kk = 0; kk < 4; kk++) {
				Vector3f vv = q[f[kk]];
				vc.addVertex(p, vv.x, vv.y, vv.z).setColor(255, 255, 255, 255).setUv(uv[kk][0], uv[kk][1])
						.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nn.x, nn.y, nn.z);
			}
		}
	}

	// ================================================================ the world pass: your own unfold, from the first-person hand

	@Override
	public void renderWorld(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			PortableForm form, float frame, IronManPortableClient.Anchor anchor) {
		PortableForm.Beats b = form.beats();
		if (fold || !IronManPortableClient.viewedFromInside(player) || frame >= b.dropTo()) {
			return; // everything else is drawn on the body
		}
		mk5 = mk5For(player); // v0.17.7 (user)
		// held low on the right in your view (as the held item draws it), raised from there to the chest point -- the body
		// pass's chest frame mapped into the anchor frame (model: y down, -z forward; anchor: y up, +z forward)
		Matrix4f hand = new Matrix4f(IronManPortableClient.firstPersonHand(anchor)).rotateY((float) Math.toRadians(-20))
				.scale(S / 16f * 0.62f).translate(0f, -H * 0.85f, 0f);
		Matrix4f chest;
		Capture c = HAND.get(player.getId());
		if (c != null && c.frame() == renderFrame) {
			// the body pass's own chest frame this frame (the full-body first-person view may shift the body), into the anchor frame
			net.minecraft.world.phys.Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
			Matrix4f here = new Matrix4f().translate((float) (anchor.pos().x - cam.x), (float) (anchor.pos().y - cam.y),
					(float) (anchor.pos().z - cam.z)).rotateY((float) Math.toRadians(-anchor.yaw()));
			chest = here.invert().mul(c.matrix());
		} else {
			chest = new Matrix4f().translate(0f, 1.501f, 0f).rotateX((float) Math.PI).mul(chestLocal(HOLD_Z));
		}
		float t = frame <= b.dropFrom() ? 0f : smooth((frame - b.dropFrom()) / (float) (b.dropTo() - b.dropFrom()));
		drawWhole(pose, buffers, light, new Matrix4f(pose.last().pose()).mul(blend(hand, chest, t)));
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
