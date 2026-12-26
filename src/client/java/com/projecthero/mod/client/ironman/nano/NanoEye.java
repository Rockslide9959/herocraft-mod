package com.projecthero.mod.client.ironman.nano;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * v0.18.11 Mk XII nanotech: where a wearer's body parts are in this frame, and from there, seen from each part, where the camera and the
 * three lights are that the metal glints in. {@link NanoPainter} works in the parts' own space, so this is all it knows of the frame.
 */
final class NanoEye {
	/** Each part's place in the frame, in the order of {@code NanoRig.PARTS}. */
	final Matrix4f[] pose = new Matrix4f[6];
	/** The camera from each part (blocks of the part's own space), and the directions to the lights. */
	final Vector3f[] at = new Vector3f[6], sun = new Vector3f[6], fill = new Vector3f[6], back = new Vector3f[6];
	/** Is there a camera at the origin of these coordinates (false: a player drawn in a menu)? */
	boolean world;
	/** How large one block of the model is in the world. */
	float size;
	private final Matrix4f in = new Matrix4f();
	private final Vector3f v = new Vector3f();

	NanoEye() {
		for (int i = 0; i < 6; i++) {
			pose[i] = new Matrix4f();
			at[i] = new Vector3f();
			sun[i] = new Vector3f();
			fill[i] = new Vector3f();
			back[i] = new Vector3f();
		}
	}

	void look(PoseStack stack, PlayerModel<?> model) {
		ModelPart[] m = { model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg };
		Matrix4f root = stack.last().pose();
		size = root.getScale(v).x;
		world = size < 4f;
		for (int i = 0; i < 6; i++) {
			stack.pushPose();
			m[i].translateAndRotate(stack);
			pose[i].set(stack.last().pose());
			stack.popPose();
			pose[i].invertAffine(in);
			if (world) {
				in.transformPosition(0f, 0f, 0f, at[i]);
			} else { // a menu is looked at straight from the front, from very far away
				in.transformDirection(0f, 0f, 1f, at[i]).normalize(4096f);
			}
			light(root, -0.45f, -0.75f, -0.62f, sun[i]);
			light(root, 0.7f, -0.25f, -0.35f, fill[i]);
			light(root, 0.25f, -0.5f, 0.85f, back[i]);
		}
	}

	private void light(Matrix4f root, float x, float y, float z, Vector3f to) {
		root.transformDirection(x, y, z, v);
		in.transformDirection(v, to).normalize();
	}

	/** Takes over what the painter needs (not the poses: those are for drawing). */
	void copy(NanoEye o) {
		world = o.world;
		size = o.size;
		for (int i = 0; i < 6; i++) {
			at[i].set(o.at[i]);
			sun[i].set(o.sun[i]);
			fill[i].set(o.fill[i]);
			back[i].set(o.back[i]);
		}
	}
}
