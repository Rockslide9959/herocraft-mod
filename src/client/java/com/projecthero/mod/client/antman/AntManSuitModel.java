package com.projecthero.mod.client.antman;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/**
 * v0.18.11 round 10: the Ant-Man suit cut into the pieces the film's suit-up grows in (Quantumania 1:51-1:53): chest plate, waist,
 * upper arms, thighs, forearms, shins and boots, gloves. Each segment is a box over the player model's own skin layout (the vanilla
 * limb's UVs, offset to the rows that segment covers), so the suit's skin maps onto it exactly; the outer layer (jacket, sleeves,
 * trousers) gets the same cut. Segments grow ({@link #draw}) about the end nearest the chest, in {@link Seg#order}, so the suit spreads
 * out over him from the chest. Only the ends of a limb are inflated in height (the cuts butt together, no z-fighting at the seams).
 */
public final class AntManSuitModel {
	/** One segment: its base and outer box, which posed part it follows, the point it grows from, and which piece it is part of. */
	public record Seg(String name, ModelPart base, ModelPart outer, int follows, float ax, float ay, float az, float start, EquipmentSlot piece) {
	}

	public static final int BODY = 0, RIGHT_ARM = 1, LEFT_ARM = 2, RIGHT_LEG = 3, LEFT_LEG = 4;

	private static List<Seg> wide;
	private static List<Seg> slim;

	private AntManSuitModel() {
	}

	public static List<Seg> segs(boolean slimArms) {
		if (slimArms) {
			if (slim == null) {
				slim = build(true);
			}
			return slim;
		}
		if (wide == null) {
			wide = build(false);
		}
		return wide;
	}

	private static final float D = 0.05f, O = 0.30f;

	private static List<Seg> build(boolean slimArms) {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		List<Object[]> defs = new ArrayList<>();
		// {name, follows, u, v, ou, ov, x0, w, d, y0(limb), [cut y], piece, start ticks, anchor x}
		float aw = slimArms ? 3f : 4f;
		float rx = slimArms ? -2f : -3f;
		// body: chest plate, waist
		seg(root, defs, "chest", BODY, 16, 16, 16, 32, -4f, 8f, 4f, 0f, 0f, 7f, true, false, EquipmentSlot.CHEST, 0f, 0f, 3.5f);
		seg(root, defs, "waist", BODY, 16, 16, 16, 32, -4f, 8f, 4f, 0f, 7f, 12f, false, true, EquipmentSlot.LEGS, 1.5f, 0f, 7f);
		// arms: upper, forearm, glove (the arm's box starts 2 above its pivot)
		for (int side = 0; side < 2; side++) {
			boolean right = side == 0;
			int u = right ? 40 : 32, v = right ? 16 : 48, ou = right ? 40 : 48, ov = right ? 32 : 48;
			float x0 = right ? rx : -1f;
			float cx = x0 + aw / 2f;
			int follows = right ? RIGHT_ARM : LEFT_ARM;
			String n = right ? "r" : "l";
			seg(root, defs, n + "_upper", follows, u, v, ou, ov, x0, aw, 4f, -2f, -2f, 3f, true, false, EquipmentSlot.CHEST, 2.5f, cx, -2f);
			seg(root, defs, n + "_fore", follows, u, v, ou, ov, x0, aw, 4f, -2f, 3f, 7f, false, false, EquipmentSlot.CHEST, 4.5f, cx, 3f);
			seg(root, defs, n + "_glove", follows, u, v, ou, ov, x0, aw, 4f, -2f, 7f, 10f, false, true, EquipmentSlot.CHEST, 7f, cx, 7f);
		}
		// legs: thigh, shin and boot
		for (int side = 0; side < 2; side++) {
			boolean right = side == 0;
			int u = right ? 0 : 16, v = right ? 16 : 48, ou = 0, ov = right ? 32 : 48;
			int follows = right ? RIGHT_LEG : LEFT_LEG;
			String n = right ? "rl" : "ll";
			seg(root, defs, n + "_thigh", follows, u, v, ou, ov, -2f, 4f, 4f, 0f, 0f, 6f, true, false, EquipmentSlot.LEGS, 3.5f, 0f, 0f);
			seg(root, defs, n + "_shin", follows, u, v, ou, ov, -2f, 4f, 4f, 0f, 6f, 12f, false, true, EquipmentSlot.FEET, 5.5f, 0f, 6f);
		}
		ModelPart baked = LayerDefinition.create(mesh, 64, 64).bakeRoot();
		List<Seg> out = new ArrayList<>();
		for (Object[] d : defs) {
			String name = (String) d[0];
			out.add(new Seg(name, baked.getChild(name), baked.getChild(name + "_o"), (Integer) d[1], (Float) d[2], (Float) d[3], 0f, (Float) d[4],
					(EquipmentSlot) d[5]));
		}
		return out;
	}

	/**
	 * A segment covering limb rows [{@code a}, {@code b}) of a limb box starting at {@code y0} (its height 12): UVs offset down by
	 * {@code a - y0} so the side faces read the right rows; inflated at the limb's own ends only.
	 */
	private static void seg(PartDefinition root, List<Object[]> defs, String name, int follows, int u, int v, int ou, int ov, float x0, float w, float d,
			float y0, float a, float b, boolean top, boolean bottom, EquipmentSlot piece, float start, float ax, float ay) {
		int off = Math.round(a - y0);
		for (int layer = 0; layer < 2; layer++) {
			float g = layer == 0 ? D : O;
			float ya = a - (top ? g : 0f), yb = b + (bottom ? g : 0f);
			CubeListBuilder cube = CubeListBuilder.create().texOffs(layer == 0 ? u : ou, (layer == 0 ? v : ov) + off)
					.addBox(x0, ya, -d / 2f, w, yb - ya, d, new CubeDeformation(g, 0f, g));
			root.addOrReplaceChild(layer == 0 ? name : name + "_o", cube, PartPose.ZERO);
		}
		defs.add(new Object[] { name, follows, ax, ay, start, piece });
	}

	/** The posed part of {@code m} a segment follows. */
	static ModelPart parent(PlayerModel<LivingEntity> m, int follows) {
		return switch (follows) {
			case RIGHT_ARM -> m.rightArm;
			case LEFT_ARM -> m.leftArm;
			case RIGHT_LEG -> m.rightLeg;
			case LEFT_LEG -> m.leftLeg;
			default -> m.body;
		};
	}

	/**
	 * Draws one segment where its part is posed, grown to {@code e} (0 nothing, 1 full; a little over 1 overshoots) about its anchor,
	 * and {@code fist} times bigger about the shoulder for the Giant Fist (1 = normal).
	 */
	static void draw(PoseStack pose, VertexConsumer vc, int light, int overlay, int color, PlayerModel<LivingEntity> m, Seg s, float e, float fist) {
		if (e <= 0.001f) {
			return;
		}
		ModelPart p = parent(m, s.follows());
		pose.pushPose();
		p.translateAndRotate(pose);
		if (fist != 1f) {
			pose.scale(fist, fist, fist);
		}
		if (e < 0.999f || e > 1.001f) {
			pose.translate(s.ax() / 16f, s.ay() / 16f, s.az() / 16f);
			pose.scale(e, e, e);
			pose.translate(-s.ax() / 16f, -s.ay() / 16f, -s.az() / 16f);
		}
		s.base().render(pose, vc, light, overlay, color);
		s.outer().render(pose, vc, light, overlay, color);
		pose.popPose();
	}
}
