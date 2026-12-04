package com.projecthero.mod.client.shazam;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 animation pass: where Shazam's posed hands and shoulders really are this frame, so the held lightning (Zeus's Wrath's
 * stream, the Haymaker's charging fist, Titan's Grip's arcs) starts at the hand the pose put there instead of a guessed point in
 * front of him. Recorded from {@link ShazamSuitLayer#render} with the player model as posed (every move clip, the flight lean, the
 * body turn), read back by {@link ShazamBoltFx} in the same frame. Client-only, keyed by UUID (no worlds or entities held); entries
 * older than this frame are ignored, and the map is cleared on disconnect.
 */
public final class ShazamHands {
	/** Per player: {frame stamp, right hand xyz, left hand xyz, right shoulder xyz, left shoulder xyz} (world). */
	private static final Map<UUID, double[]> AT = new HashMap<>();
	private static final Vector3f TMP = new Vector3f();

	private ShazamHands() {
	}

	/** This render frame's stamp (game time + partial): equal for every reader in the same frame. */
	public static double stamp(float partial) {
		Minecraft mc = Minecraft.getInstance();
		return mc.level == null ? -1 : mc.level.getGameTime() + partial;
	}

	public static void clear() {
		AT.clear();
	}

	/** From the suit layer: the pose stack is at the model root, camera-relative. */
	static void record(Player p, HumanoidModel<?> m, PoseStack pose, boolean slim, float partial) {
		Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		double[] v = AT.computeIfAbsent(p.getUUID(), k -> new double[13]);
		v[0] = stamp(partial);
		float in = slim ? 0.5f : 1f;
		point(pose, m.rightArm, -in, 10.0f, 0f, cam, v, 1);
		point(pose, m.leftArm, in, 10.0f, 0f, cam, v, 4);
		point(pose, m.rightArm, -in, -0.5f, 0f, cam, v, 7);
		point(pose, m.leftArm, in, -0.5f, 0f, cam, v, 10);
	}

	private static void point(PoseStack pose, ModelPart part, float x, float y, float z, Vec3 cam, double[] out, int at) {
		pose.pushPose();
		part.translateAndRotate(pose);
		pose.last().pose().transformPosition(x / 16f, y / 16f, z / 16f, TMP);
		pose.popPose();
		out[at] = cam.x + TMP.x;
		out[at + 1] = cam.y + TMP.y;
		out[at + 2] = cam.z + TMP.z;
	}

	/** {@code p}'s right (or left) fist this frame, or null when it wasn't drawn this frame (first person, out of view). */
	public static Vec3 hand(Player p, boolean right, float partial) {
		return get(p, right ? 1 : 4, partial);
	}

	/** {@code p}'s right (or left) shoulder this frame, or null. */
	public static Vec3 shoulder(Player p, boolean right, float partial) {
		return get(p, right ? 7 : 10, partial);
	}

	private static Vec3 get(Player p, int at, float partial) {
		double[] v = AT.get(p.getUUID());
		if (v == null || Math.abs(v[0] - stamp(partial)) > 1.0e-4) {
			return null;
		}
		return new Vec3(v[at], v[at + 1], v[at + 2]);
	}
}
