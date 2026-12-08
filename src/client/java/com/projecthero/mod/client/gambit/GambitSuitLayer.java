package com.projecthero.mod.client.gambit;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.gambit.item.GambitSuitItem;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * v0.18.2 the parts of Gambit's suit that stand off the body: the open trench coat (panels, high collar, lapels, sleeves, shoulder pads,
 * skirts split at the back that swing with the legs and the wind), the cowl's side pieces and his hair, the knee and shin plates. What
 * lies flat is the costume skin ({@code QuirkCostume}). Texture: {@code scratchpad/gambit/make_gambit_textures.js} (its BOXES are the
 * {@code texOffs} here).
 */
public class GambitSuitLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/gambit/coat.png");
	/** One-pixel-thick cloth, drawn thinner. */
	private static final CubeDeformation THIN = new CubeDeformation(0f, 0f, -0.2f), THIN_X = new CubeDeformation(-0.2f, 0f, 0f);

	private static ModelPart coat, head, rightLeg, leftLeg;
	/** [wide, slim] */
	private static final ModelPart[] RIGHT_ARM = new ModelPart[2], LEFT_ARM = new ModelPart[2];
	private static ModelPart[] tails, tailEnds, fronts, sides;

	public GambitSuitLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	private static CubeListBuilder box(int u, int v, double x, double y, double z, int w, int h, int d, CubeDeformation def) {
		return CubeListBuilder.create().texOffs(u, v).addBox((float) x, (float) y, (float) z, w, h, d, def);
	}

	private static PartPose at(double x, double y, double z, double xr, double yr, double zr) {
		return PartPose.offsetAndRotation((float) x, (float) y, (float) z, (float) xr, (float) yr, (float) zr);
	}

	private static void bake() {
		if (coat != null) {
			return;
		}
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		CubeDeformation none = CubeDeformation.NONE;

		PartDefinition c = root.addOrReplaceChild("coat", CubeListBuilder.create(), PartPose.ZERO);
		c.addOrReplaceChild("back", box(0, 0, -5, 0, 2.05, 10, 12, 1, THIN), PartPose.ZERO);
		c.addOrReplaceChild("front_r", box(24, 0, -5, 0, -3.05, 2, 12, 1, THIN), PartPose.ZERO);
		c.addOrReplaceChild("front_l", box(34, 0, 3, 0, -3.05, 2, 12, 1, THIN), PartPose.ZERO);
		c.addOrReplaceChild("side_r", box(44, 0, -5.05, 0, -2.5, 1, 12, 5, THIN_X), PartPose.ZERO);
		c.addOrReplaceChild("side_l", box(58, 0, 4.05, 0, -2.5, 1, 12, 5, THIN_X), PartPose.ZERO);
		// the high collar: up round the neck, open at the front, leaning out
		c.addOrReplaceChild("collar_b", box(0, 16, -5, -5, -0.5, 10, 5, 1, THIN), at(0, 0.6, 3.4, -0.24, 0, 0));
		c.addOrReplaceChild("collar_r", box(24, 18, -0.5, -5, -2.5, 1, 5, 5, THIN_X), at(-4.75, 0.6, 1.2, 0, 0.16, -0.14));
		c.addOrReplaceChild("collar_l", box(38, 18, -0.5, -5, -2.5, 1, 5, 5, THIN_X), at(4.75, 0.6, 1.2, 0, -0.16, 0.14));
		c.addOrReplaceChild("lapel_r", box(52, 18, -1, 0, -0.5, 2, 7, 1, THIN), at(-3.1, 0.3, -3.1, 0, 0.35, -0.13));
		c.addOrReplaceChild("lapel_l", box(62, 18, -1, 0, -0.5, 2, 7, 1, THIN), at(3.1, 0.3, -3.1, 0, -0.35, 0.13));
		for (int i = 0; i < 2; i++) {
			String s = i == 0 ? "_r" : "_l";
			int m = i == 0 ? -1 : 1;
			c.addOrReplaceChild("tail" + s, box(i == 0 ? 72 : 86, 0, i == 0 ? -5 : 0, 0, -0.5, 5, 6, 1, THIN), at(0, 11.7, 2.55, 0, 0, 0))
					.addOrReplaceChild("end", box(i == 0 ? 72 : 86, 8, i == 0 ? -5 : 0, 0, -0.5, 5, 6, 1, THIN), at(0, 5.9, 0, 0, 0, 0));
			c.addOrReplaceChild("skirt" + s, box(i == 0 ? 100 : 110, 0, i == 0 ? -5 : 2, 0, -0.5, 3, 11, 1, THIN), at(0, 11.7, -2.55, 0, 0, 0));
			c.addOrReplaceChild("hip" + s, box(i == 0 ? 0 : 14, 30, -0.5, 0, -2.5, 1, 11, 5, THIN_X), at(4.6 * m, 11.7, 0, 0, 0, 0));
		}

		PartDefinition h = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
		h.addOrReplaceChild("cowl_r", box(44, 48, -4.85, -6.6, -4.35, 1, 7, 6, none), PartPose.ZERO);
		h.addOrReplaceChild("cowl_l", box(60, 48, 3.85, -6.6, -4.35, 1, 7, 6, none), PartPose.ZERO);
		h.addOrReplaceChild("cowl_b", box(76, 48, -4, -2.2, 3.6, 8, 3, 1, none), PartPose.ZERO);
		h.addOrReplaceChild("jaw", box(96, 48, -4, -0.45, -4.4, 8, 1, 1, new CubeDeformation(0.1f)), PartPose.ZERO);
		h.addOrReplaceChild("hair_top", box(0, 62, -4, -8.6, -4, 8, 2, 8, new CubeDeformation(0.25f)), PartPose.ZERO);
		h.addOrReplaceChild("hair_back", box(34, 62, -3.5, 0, -1, 7, 7, 2, new CubeDeformation(0.3f)), at(0, -7.6, 4.3, 0.12, 0, 0));
		h.addOrReplaceChild("fringe_1", box(54, 62, -1.5, 0, -0.5, 3, 3, 1, none), at(-2.5, -8.7, -4.4, -0.2, 0, 0.3));
		h.addOrReplaceChild("fringe_2", box(64, 62, -1, 0, -0.5, 2, 3, 1, none), at(0.4, -8.8, -4.45, -0.26, 0, -0.15));
		h.addOrReplaceChild("fringe_3", box(72, 62, -1.5, 0, -0.5, 3, 2, 1, none), at(2.9, -8.7, -4.4, -0.2, 0, -0.35));
		h.addOrReplaceChild("tuft", box(82, 62, -2, -2, -2, 4, 2, 4, none), at(0.6, -8.5, -1.2, -0.28, 0.35, 0.1));

		for (int slim = 0; slim < 2; slim++) {
			// the arm boxes: right x -3..1 (slim -2..1), left mirrored, y -2..10; the sleeve stops above the glove
			CubeDeformation sleeve = new CubeDeformation(slim == 1 ? 0.0f : 0.42f, 0f, 0.42f), cuff = new CubeDeformation(slim == 1 ? 0.28f : 0.7f, 0f, 0.7f),
					pad = new CubeDeformation(slim == 1 ? -0.1f : 0.1f, -0.2f, 0.1f);
			double rx = slim == 1 ? -2.5 : -3, lx = -1 + (slim == 1 ? -0.5 : 0);
			PartDefinition r = root.addOrReplaceChild("right" + slim, box(30, 30, rx, -2.2, -2, 4, 9, 4, sleeve), PartPose.ZERO);
			r.addOrReplaceChild("cuff", box(66, 30, rx, 6.2, -2, 4, 2, 4, cuff), PartPose.ZERO);
			r.addOrReplaceChild("pad", box(66, 38, rx - 0.7, -3.1, -2.5, 5, 2, 5, pad), PartPose.ZERO);
			PartDefinition l = root.addOrReplaceChild("left" + slim, box(48, 30, lx, -2.2, -2, 4, 9, 4, sleeve), PartPose.ZERO);
			l.addOrReplaceChild("cuff", box(84, 30, lx, 6.2, -2, 4, 2, 4, cuff), PartPose.ZERO);
			l.addOrReplaceChild("pad", box(88, 38, lx - 0.3, -3.1, -2.5, 5, 2, 5, pad), PartPose.ZERO);
		}
		for (int i = 0; i < 2; i++) {
			PartDefinition leg = root.addOrReplaceChild("leg" + i, CubeListBuilder.create(), PartPose.ZERO);
			leg.addOrReplaceChild("knee", box(i == 0 ? 0 : 12, 48, -2, 4.4, -3.0, 4, 4, 1, new CubeDeformation(0.1f)), PartPose.ZERO);
			leg.addOrReplaceChild("shin", box(i == 0 ? 24 : 34, 48, -1.5, 7.2, -2.8, 3, 5, 1, new CubeDeformation(0.1f, -0.3f, 0f)), PartPose.ZERO);
		}

		ModelPart baked = LayerDefinition.create(mesh, 128, 128).bakeRoot();
		coat = baked.getChild("coat");
		head = baked.getChild("head");
		rightLeg = baked.getChild("leg0");
		leftLeg = baked.getChild("leg1");
		for (int i = 0; i < 2; i++) {
			RIGHT_ARM[i] = baked.getChild("right" + i);
			LEFT_ARM[i] = baked.getChild("left" + i);
		}
		tails = new ModelPart[] { coat.getChild("tail_r"), coat.getChild("tail_l") };
		tailEnds = new ModelPart[] { tails[0].getChild("end"), tails[1].getChild("end") };
		fronts = new ModelPart[] { coat.getChild("skirt_r"), coat.getChild("skirt_l") };
		sides = new ModelPart[] { coat.getChild("hip_r"), coat.getChild("hip_l") };
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbSwing, float limbSwingAmount, float partial,
			float age, float netHeadYaw, float headPitch) {
		if (p.isInvisible()) {
			return;
		}
		boolean chest = GambitSuitItem.wornIn(p, EquipmentSlot.CHEST), helmet = GambitSuitItem.wornIn(p, EquipmentSlot.HEAD),
				boots = GambitSuitItem.wornIn(p, EquipmentSlot.FEET);
		if (!chest && !helmet && !boots) {
			return;
		}
		bake();
		PlayerModel<AbstractClientPlayer> m = getParentModel();
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
		int overlay = LivingEntityRenderer.getOverlayCoords(p, 0f);
		if (helmet && m.head.visible) {
			draw(head, m.head, pose, vc, light, overlay);
		}
		if (boots) {
			draw(rightLeg, m.rightLeg, pose, vc, light, overlay);
			draw(leftLeg, m.leftLeg, pose, vc, light, overlay);
		}
		if (chest) {
			int slim = p.getSkin().model() == PlayerSkin.Model.SLIM ? 1 : 0;
			draw(RIGHT_ARM[slim], m.rightArm, pose, vc, light, overlay);
			draw(LEFT_ARM[slim], m.leftArm, pose, vc, light, overlay);
			if (m.body.visible) {
				swing(p, m, partial, age);
				draw(coat, m.body, pose, vc, light, overlay);
			}
		}
	}

	private static void draw(ModelPart part, ModelPart on, PoseStack pose, VertexConsumer vc, int light, int overlay) {
		if (on.visible) {
			part.copyFrom(on);
			part.render(pose, vc, light, overlay);
		}
	}

	/** The skirts: the front ones ride up over a leg coming forward, the back ones trail with his speed, the fall and a leg going back. */
	private static void swing(AbstractClientPlayer p, PlayerModel<?> m, float partial, float age) {
		float[] cloak = com.projecthero.mod.client.moonknight.MoonKnightCapeLayer.cloakSwing(p, partial);
		float trail = Mth.clamp((cloak[0] - 6f) * Mth.DEG_TO_RAD, 0f, 1.6f);
		float wind = Mth.sin(age * 0.11f) * 0.03f;
		float lean = m.body.xRot; // the skirts hang from the hips: undo the torso's lean
		for (int i = 0; i < 2; i++) {
			int s = i == 0 ? -1 : 1;
			float leg = (i == 0 ? m.rightLeg : m.leftLeg).xRot - lean;
			float back = Math.max(0.1f + trail - lean * 0.6f + wind * (1f + trail), leg + 0.08f);
			tails[i].xRot = Mth.clamp(back, 0.05f, 2.0f);
			tails[i].zRot = -s * 0.06f - s * trail * 0.12f + cloak[1] * 0.004f;
			tailEnds[i].xRot = Mth.clamp(trail * 0.35f + wind * 2f * s, -0.1f, 0.6f);
			fronts[i].xRot = Mth.clamp(Math.min(-0.05f + trail * 0.1f, leg - 0.06f), -1.9f, 0f);
			fronts[i].zRot = -s * (0.05f + trail * 0.2f);
			sides[i].zRot = -s * (0.09f + trail * 0.18f) + wind;
			sides[i].xRot = Mth.clamp(trail * 0.5f + leg * 0.35f, -0.7f, 0.9f);
		}
	}

	/** First person: the coat's sleeve over the arm. */
	public static void renderArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, ModelPart arm, boolean right) {
		if (GambitSuitItem.wornIn(p, EquipmentSlot.CHEST)) {
			bake();
			int slim = p.getSkin().model() == PlayerSkin.Model.SLIM ? 1 : 0;
			draw((right ? RIGHT_ARM : LEFT_ARM)[slim], arm, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light,
					net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
		}
	}
}
