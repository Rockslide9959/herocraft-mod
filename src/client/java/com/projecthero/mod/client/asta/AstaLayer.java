package com.projecthero.mod.client.asta;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.asta.Asta;
import com.projecthero.mod.asta.AstaForm;
import com.projecthero.mod.asta.AstaItems;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.7 Asta's extras on the player model: the five-leaf grimoire floating at his left hip (every form but Devil Union, which has its
 * own body); in Black Form (one wing) one horn and one tattered black wing on his right; in the full form two horns and two wings that
 * spread and beat while he flies.
 *
 * <p>v0.18.10 (user: "upgrade his wing model to look like the wings in the reference images ... change the position of his horn ... For
 * asta 2 wing form just put whats on the one side of his body on the other side of his body like mirrored"): the wing and horn are
 * {@link AstaWingModel} -- a big ragged devil wing rising from his right shoulder blade, taller than his head, violet along its torn
 * edges (a full-bright glow pass) and trailing wisps of smoke; the horn comes up out of his hair above the right temple and curves back.
 * The evolved form is the exact mirror on the left as well.
 */
public class AstaLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final ResourceLocation WING = ProjectHeroMod.id("textures/entity/asta/asta_wing.png");
	private static final ResourceLocation WING_GLOW = ProjectHeroMod.id("textures/entity/asta/asta_wing_glow.png");
	private static final ResourceLocation UNION_WING = ProjectHeroMod.id("textures/entity/asta/asta_union_wing.png");
	private static final ResourceLocation UNION_WING_GLOW = ProjectHeroMod.id("textures/entity/asta/asta_union_wing_glow.png");
	/**
	 * v0.18.10 wings round 3 (user: "look at how his wings look, make the wings in the mod look like these wings please"; the Devil Union
	 * manga page and anime model sheet): every wing is one flat bat/dragon silhouette from {@code scratchpad/asta_wing_v3_shape.js} -- a thin
	 * arm rising up and out from the shoulder blade to a hooked tip over his head, one membrane hanging under it with five ragged tatters --
	 * drawn at {@link #WING_DEPTH} deep (membrane 0.75 px, arm 1.5 px). Union: 34 px out, the tip 16 px over the shoulder blade, the
	 * tatters down to the waist. Black Form: the same at three quarters (25 px out). At rest it folds down ({@code REST_FOLD}, about the
	 * root in its own plane, so the tip sits about shoulder high) and back; in flight it rises, spreads wide and beats.
	 */
	private static final float WING_DEPTH = 0.75f, REST_FOLD = 0.62f;
	private static final org.joml.Vector3f WISP = new org.joml.Vector3f(0.35f, 0.16f, 0.62f);
	private static final org.joml.Vector3f EMBER = new org.joml.Vector3f(0.62f, 0.06f, 0.1f);

	public AstaLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial,
			float age, float netYaw, float pitch) {
		if (p.isInvisible()) {
			return;
		}
		if (AstaPose.holds(p)) {
			AstaPose.renderThirdPerson(p, getParentModel(), pose, buffers, light); // v0.18.7 rework: the sword along each cut
		}
		if (!Asta.hasPower(p)) {
			return;
		}
		AstaForm f = Asta.form(p);
		PlayerModel<AbstractClientPlayer> model = getParentModel();
		AstaOverlay.render(p, model, pose, buffers, light); // v0.18.10: the devil's parts over the player's own skin
		if (f == AstaForm.DEVIL_UNION) {
			renderUnion(p, model, pose, buffers, light, limbAmount, age);
			return;
		}
		// the grimoire at his left hip, bobbing
		pose.pushPose();
		model.body.translateAndRotate(pose);
		pose.translate(0.33, 0.62 + Mth.sin(age * 0.08f) * 0.02, 0.02);
		pose.mulPose(Axis.YP.rotationDegrees(90f));
		pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(age * 0.05f) * 4f));
		pose.scale(0.32f, 0.32f, 0.32f);
		Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(AstaItems.FIVE_LEAF_GRIMOIRE), ItemDisplayContext.FIXED, light,
				OverlayTexture.NO_OVERLAY, pose, buffers, p.level(), p.getId());
		pose.popPose();
		if (!f.black()) {
			return;
		}
		// every buffer is fetched right before it is drawn into: asking for another render type ends the last one in an immediate
		// buffer source (the first-person body draw), and drawing into an ended one crashes
		boolean both = f == AstaForm.BLACK_FULL;
		ModelPart horn = AstaWingModel.horn(), wing = AstaWingModel.wing();
		// his right (model -x) first; the evolved form mirrors everything onto his left
		for (int side = 0; side < (both ? 2 : 1); side++) {
			pose.pushPose();
			model.head.translateAndRotate(pose);
			if (side == 1) {
				pose.scale(-1f, 1f, 1f);
			}
			// out of the hair above the right temple, leaning out a little, then curving up and back
			pose.translate(-2.9f / 16f, -7.4f / 16f, -1.4f / 16f);
			pose.mulPose(Axis.ZP.rotation(-0.42f));
			pose.mulPose(Axis.XP.rotation(0.32f));
			horn.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(WING)), light, OverlayTexture.NO_OVERLAY);
			pose.popPose();
		}
		// the wing spreads and beats in flight (the one-wing form through the dash and the hover too) and settles behind him at rest
		boolean flying = Asta.isFlying(p) || (f == AstaForm.BLACK_PARTIAL && !p.onGround());
		float beat = flying ? Mth.sin(age * 0.45f) : Mth.sin(age * 0.06f) * 0.25f;
		float moving = Mth.clamp(limbAmount, 0f, 1f);
		boolean wisp = !Minecraft.getInstance().isPaused() && p.level().random.nextFloat() < 0.1f;
		for (int side = 0; side < (both ? 2 : 1); side++) {
			pose.pushPose();
			model.body.translateAndRotate(pose);
			if (side == 1) {
				pose.scale(-1f, 1f, 1f);
			}
			pose.translate(-2.4f / 16f, 2.2f / 16f, 2.3f / 16f);
			// spread: how far it swings out from his back (0 = flat out to the side); folds back a little as he runs
			float spread = (flying ? 0.22f : 1.05f + moving * 0.15f) + beat * (flying ? 0.4f : 0.05f);
			pose.mulPose(Axis.YP.rotation(Mth.PI + spread));
			pose.mulPose(Axis.XP.rotation(flying ? -0.05f : -0.12f)); // the top leans back over his shoulder
			// in flight the arm rises to its hooked tip and beats; at rest it folds down so the tip sits about shoulder high
			pose.mulPose(Axis.ZP.rotation(flying ? -0.22f + beat * 0.16f : REST_FOLD + moving * 0.08f));
			pose.scale(1f, 1f, WING_DEPTH);
			wing.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(WING)), light, OverlayTexture.NO_OVERLAY);
			wing.render(pose, buffers.getBuffer(RenderType.eyes(WING_GLOW)), 0xF000F0, OverlayTexture.NO_OVERLAY);
			if (wisp && p.level().random.nextInt(both ? 2 : 1) == 0) {
				wisp(pose, p);
			}
			pose.popPose();
		}
	}

	/**
	 * v0.18.10 Devil Union on the player model (user: "Update the wing model to look like the reference image and the horn model please
	 * and the positioning"): two wide jagged wings with flame-like tendrils off their tops, black smoke rising off them; two thick ram
	 * horns curling round the sides of his head above the ears; a long thin tail with a spade tip hanging behind him, swaying as he walks
	 * and streaming out behind him in flight. All {@link AstaUnionModel}.
	 */
	private static void renderUnion(AbstractClientPlayer p, PlayerModel<AbstractClientPlayer> model, PoseStack pose, MultiBufferSource buffers, int light,
			float limbAmount, float age) {
		ModelPart horn = AstaUnionModel.horn(), wing = AstaUnionModel.wing(), tail = AstaUnionModel.tail();
		for (int side = 0; side < 2; side++) {
			pose.pushPose();
			model.head.translateAndRotate(pose);
			if (side == 1) {
				pose.scale(-1f, 1f, 1f);
			}
			// out of the hair over the ear: up and out, back behind the head, down past the ear and forward again at its tip, every
			// segment clear of the head and hat (worked out in scratchpad/asta_union_parts_v0189.js's notes)
			pose.translate(-3.6f / 16f, -6.4f / 16f, 0.4f / 16f);
			pose.mulPose(Axis.YP.rotation(-0.8f));
			pose.mulPose(Axis.ZP.rotation(-0.3f));
			pose.mulPose(Axis.XP.rotation(-0.6f));
			horn.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(UNION_WING)), light, OverlayTexture.NO_OVERLAY);
			pose.popPose();
		}
		boolean flying = Asta.isFlying(p) || !p.onGround();
		float beat = flying ? Mth.sin(age * 0.4f) : Mth.sin(age * 0.06f) * 0.25f;
		float moving = Mth.clamp(limbAmount, 0f, 1f);
		boolean smoke = !Minecraft.getInstance().isPaused() && p.level().random.nextFloat() < 0.15f;
		for (int side = 0; side < 2; side++) {
			pose.pushPose();
			model.body.translateAndRotate(pose);
			if (side == 1) {
				pose.scale(-1f, 1f, 1f);
			}
			pose.translate(-2.2f / 16f, 2.6f / 16f, 2.4f / 16f);
			// wide out to the side behind him; spread flat and beating in flight, folded back a little at rest and more as he runs
			float spread = (flying ? 0.14f : 1.05f + moving * 0.15f) + beat * (flying ? 0.4f : 0.05f);
			pose.mulPose(Axis.YP.rotation(Mth.PI + spread));
			pose.mulPose(Axis.XP.rotation(flying ? -0.04f : -0.1f));
			pose.mulPose(Axis.ZP.rotation(flying ? -0.22f + beat * 0.16f : REST_FOLD + moving * 0.08f));
			pose.scale(1f, 1f, WING_DEPTH);
			wing.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(UNION_WING)), light, OverlayTexture.NO_OVERLAY);
			wing.render(pose, buffers.getBuffer(RenderType.eyes(UNION_WING_GLOW)), 0xF000F0, OverlayTexture.NO_OVERLAY);
			if (smoke && p.level().random.nextInt(3) == 0) {
				puff(pose, p, AstaUnionModel.TIPS, false);
			}
			pose.popPose();
		}
		// round 3: the smoky black flame wisps rising straight up from behind each shoulder, separate from the wings, curling over his
		// head and swaying like smoke; two crossed sheets each so they read from the side too
		ModelPart wisp = AstaUnionModel.wisp();
		for (int side = 0; side < 2; side++) {
			pose.pushPose();
			model.body.translateAndRotate(pose);
			if (side == 1) {
				pose.scale(-1f, 1f, 1f);
			}
			pose.translate(-4.4f / 16f, 0.8f / 16f, 3.0f / 16f);
			pose.mulPose(Axis.ZP.rotation(Mth.sin(age * 0.09f + side * 2.1f) * 0.07f - 0.16f)); // leaning out over the shoulder
			pose.mulPose(Axis.XP.rotation(0.12f + Mth.sin(age * 0.07f + side) * 0.05f)); // leaning back a little
			for (int k = 0; k < 2; k++) {
				pose.pushPose();
				pose.mulPose(Axis.YP.rotation(Mth.PI + (k == 0 ? 0.25f : 1.75f)));
				if (k == 1) {
					pose.scale(0.8f, 0.8f, 0.8f);
				}
				pose.scale(1.5f, 1.5f, WING_DEPTH); // tall: up past his head
				wisp.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(UNION_WING)), light, OverlayTexture.NO_OVERLAY);
				if (k == 0 && smoke && p.level().random.nextBoolean()) {
					puff(pose, p, AstaUnionModel.TOPS, true);
				}
				pose.popPose();
			}
			pose.popPose();
		}
		// the tail: out from the base of his spine, then down; each segment bends a little more and sways a beat behind the one before
		float speed = (float) p.getDeltaMovement().horizontalDistance();
		for (int k = 0; k < AstaUnionModel.TAIL_SEGMENTS; k++) {
			ModelPart s = AstaUnionModel.segment(k);
			float wave = Mth.sin(age * (0.09f + moving * 0.12f) - k * 0.45f);
			s.xRot = flying ? 0.03f + wave * 0.03f : -0.07f + wave * 0.02f; // curls back up a little towards the tip at rest
			s.zRot = wave * (0.05f + moving * 0.06f);
			s.yRot = 0f;
		}
		pose.pushPose();
		model.body.translateAndRotate(pose);
		pose.translate(0f, 11.2f / 16f, 2.0f / 16f);
		pose.mulPose(Axis.XP.rotation(flying ? 1.25f + Mth.clamp(speed, 0f, 1f) * 0.2f : 0.45f + moving * 0.35f));
		tail.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(UNION_WING)), light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
	}

	/** A wisp of smoke (and now and then a violet mote) off one of the wing's torn tips, where it is in the world. */
	private static void wisp(PoseStack pose, AbstractClientPlayer p) {
		net.minecraft.world.phys.Vec3 at = world(pose, p, AstaWingModel.TIPS);
		if (at == null) {
			return;
		}
		add(p, p.level().random.nextInt(3) == 0 ? new net.minecraft.core.particles.DustParticleOptions(WISP, 0.7f)
				: net.minecraft.core.particles.ParticleTypes.SMOKE, at, 0.012);
	}

	/** Devil Union: black smoke rising off a tendril end, or a wisp (now and then a dark red ember) falling off a strip tip. */
	private static void puff(PoseStack pose, AbstractClientPlayer p, float[][] points, boolean up) {
		net.minecraft.world.phys.Vec3 at = world(pose, p, points);
		if (at == null) {
			return;
		}
		if (up) {
			add(p, net.minecraft.core.particles.ParticleTypes.SMOKE, at, 0.03); // v0.18.10 slim pass: no more large smoke
		} else {
			add(p, p.level().random.nextInt(3) == 0 ? new net.minecraft.core.particles.DustParticleOptions(EMBER, 0.8f)
					: net.minecraft.core.particles.ParticleTypes.SMOKE, at, 0.005);
		}
	}

	/** One of {@code points} (in the part's pixels) where it is in the world, or null when this isn't a world draw. */
	private static net.minecraft.world.phys.Vec3 world(PoseStack pose, AbstractClientPlayer p, float[][] points) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.gameRenderer == null) {
			return null;
		}
		float[] tip = points[p.level().random.nextInt(points.length)];
		org.joml.Vector4f v = new org.joml.Vector4f(tip[0] / 16f, tip[1] / 16f, 0f, 1f).mul(pose.last().pose());
		net.minecraft.world.phys.Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
		net.minecraft.world.phys.Vec3 at = new net.minecraft.world.phys.Vec3(cam.x + v.x(), cam.y + v.y(), cam.z + v.z());
		return p.distanceToSqr(at) > 20.0 ? null : at; // not a world draw (the inventory figure, a GUI preview)
	}

	private static void add(AbstractClientPlayer p, net.minecraft.core.particles.ParticleOptions o, net.minecraft.world.phys.Vec3 at, double up) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null) {
			mc.level.addParticle(o, at.x, at.y, at.z, 0, up, 0);
		}
	}
}
