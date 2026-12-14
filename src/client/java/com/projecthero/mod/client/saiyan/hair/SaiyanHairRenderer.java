package com.projecthero.mod.client.saiyan.hair;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.client.saiyan.SaiyanFx;
import com.projecthero.mod.client.saiyan.aura.SaiyanAuraRenderer;
import com.projecthero.mod.client.spider.SpiderMaskAnim;
import com.projecthero.mod.greenlantern.item.GreenLanternArmorItem;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanLook;
import com.projecthero.mod.spider.item.SpiderManArmorItem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.2: the Saiyan forms' hair (models made by scratchpad/saiyan_hair_v2/HairLab.java): cubes on the skin's own pixel grid, colours
 * baked in. Follows the head. What hangs below the chin (Super Saiyan 3 and 4) stays upright when he looks up or down and swings
 * out behind him with speed. Drawn from {@code SaiyanLayer}, so never in first person.
 *
 * <p>It grows out of the scalp: at {@link State#grown} 0 every lock is pulled in to a close cap round the head, so the head is never
 * bare while a form changes. Anything worn over the head (a helmet, a skull, another hero's mask) hides it. His own painted hair is
 * covered by {@link SaiyanScalp}.
 */
public final class SaiyanHairRenderer {
	private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath("projecthero", "textures/entity/saiyan/white.png");

	/** Corners in model units, 12 a quad; a colour, a part (0 head, 1 hanging behind, 2 hanging in front) and the way it faces a quad. */
	private record Mesh(float[] xyz, int[] rgb, byte[] part, byte[] face) {
	}

	private static final Map<String, Mesh> MESHES = new HashMap<>();
	private static final Mesh NONE = new Mesh(new float[0], new int[0], new byte[0], new byte[0]);

	private SaiyanHairRenderer() {
	}

	/**
	 * v0.18.7: the model {@code look} wears in a hair style. Vegeta's ({@code vegeta}) is ONE upswept shape in every form (the user: his
	 * hair stays the same regardless of form), coloured like the Goku-style hair of that form, and black in Base and Kaioken (where the
	 * Goku style shows the player's own hair). Super Saiyan 3 is his own bigger, spikier flame fanned far back in gold (no long mane), Super
	 * Saiyan 4 GT's fuller flame with Goku's SSJ4 locks below the hairline (user: "the front locks and the long back hair like gokus"): the
	 * temple locks framing the face past the chin and the long wild mane down the back, near-black with a red-brown sheen (the red body fur is drawn by {@code SaiyanSsj4Fur} as before). Null = his own hair.
	 */
	public static String model(SaiyanLook look, boolean vegeta) {
		if (!vegeta) {
			return model(look);
		}
		return "veg_" + switch (look) {
			case SSJ, SSJ_FULL_POWER -> "ssj";
			case SSJ2 -> "ssj2";
			case SSJ3 -> "ssj3";
			case SSJ4 -> "ssj4";
			case SSG -> "ssg";
			case SSB, SSB_KAIOKEN -> "ssb";
			case UI_SIGN -> "ui_sign";
			case UI_MASTERED -> "ui";
			case SSB_EVOLVED -> "ssb_evolved"; // v0.18.7 Vegeta path: Blue's shape, deeper blue
			case ULTRA_EGO -> "ultra_ego"; // magenta
			default -> "base";
		};
	}

	/** v0.18.7: Vegeta's hair for {@code p} (the N menu's Hair Style row; the server's choice or the local player's unechoed one). */
	public static boolean vegeta(Player p) {
		return com.projecthero.mod.client.saiyan.SaiyanLookScreen.look(p, Saiyan.LOOK_HAIR_VEGETA);
	}

	/** The Goku-style model a look wears, or null for the player's own hair. */
	private static String model(SaiyanLook look) {
		return switch (look) {
			case SSJ, SSJ_FULL_POWER -> "ssj";
			case SSJ2 -> "ssj2";
			case SSJ3 -> "ssj3";
			case SSJ4 -> "ssj4";
			case SSG -> "ssg";
			case SSB, SSB_KAIOKEN -> "ssb";
			case UI_SIGN -> "ui_sign";
			case UI_MASTERED -> "ui";
			case SSB_EVOLVED -> "ssb_evolved";
			case ULTRA_EGO -> "ultra_ego";
			default -> null;
		};
	}

	/**
	 * v0.18.7 Vegeta path: the two forms with no model file of their own wear Blue's shape recoloured: {file, tint} or null. The shading
	 * painted into the Blue colours is kept (brightness), only the colour changes.
	 */
	private static Object[] recolour(String model) {
		return switch (model) {
			case "ssb_evolved" -> new Object[] { "ssb", 0x2448E0 };
			case "veg_ssb_evolved" -> new Object[] { "veg_ssb", 0x2448E0 };
			case "ultra_ego" -> new Object[] { "ssb", 0xE040C8 };
			case "veg_ultra_ego" -> new Object[] { "veg_ssb", 0xE040C8 };
			default -> null;
		};
	}

	private static int tinted(int rgb, int tint) {
		float luma = ((rgb >> 16 & 255) * 0.3f + (rgb >> 8 & 255) * 0.59f + (rgb & 255) * 0.11f) / 255f;
		float k = 0.35f + luma * 0.95f;
		int r = Math.min(255, Math.round((tint >> 16 & 255) * k)), g = Math.min(255, Math.round((tint >> 8 & 255) * k)),
				b = Math.min(255, Math.round((tint & 255) * k));
		return rgb & 0xFF000000 | r << 16 | g << 8 | b;
	}

	// ---------------------------------------------------------------- growing in and out (client tick)

	/** Numbers and a model name only. {@code model} null = his own hair. */
	private static final class State {
		String model;
		/** v0.18.7: Vegeta's one shape changing colour: the old palette's model, fading out over 6 ticks. */
		String from;
		float mixO = 1f, mix = 1f;
		float grownO, grown;
		boolean shrinking;
	}

	private static final float RECOLOUR = 1f / 6f;

	private static final Map<UUID, State> STATES = new HashMap<>();
	/** Set by PlayerModelMixin just before the layers draw that player: another suit covers his head. */
	private static boolean suited;

	private static String wanted(Player p) {
		SaiyanLook scene = com.projecthero.mod.client.saiyan.scene.SaiyanSceneFx.hairLook(p); // v0.18.5: the Blue awakening's hair
		SaiyanLook look = scene != null ? scene : SaiyanFx.look(p);
		if (!Saiyan.hasPower(p) || com.projecthero.mod.client.saiyan.SaiyanLookScreen.hairOff(p) || SaiyanFx.form(p).ape()) {
			return null;
		}
		boolean veg = vegeta(p);
		// v0.18.7 (user: "only make the vegeta hair visible when transformed please for the player"): in Base the player's own hair shows;
		// any form (Kaioken too, black) grows it in, powering down draws it back in
		if (veg && scene == null && SaiyanFx.form(p) == com.projecthero.mod.saiyan.SaiyanForm.BASE) {
			return null;
		}
		return model(look, veg);
	}

	public static void tick(Minecraft mc) {
		if (mc.level == null) {
			STATES.clear();
			return;
		}
		for (Player p : mc.level.players()) {
			String want = wanted(p);
			State s = STATES.get(p.getUUID());
			if (s == null) {
				s = new State();
				s.model = want;
				s.grown = s.grownO = 1f;
				STATES.put(p.getUUID(), s);
				continue;
			}
			s.grownO = s.grown;
			s.mixO = s.mix;
			s.mix = Math.min(1f, s.mix + RECOLOUR);
			s.shrinking = false;
			if (!java.util.Objects.equals(want, s.model)) {
				// the old hair draws in, then the new grows out; v0.18.7: Vegeta's one shape only changes colour, fading across
				boolean recolour = want != null && s.model != null && want.startsWith("veg_") && s.model.startsWith("veg_") && s.grown >= 1f;
				if (recolour) {
					s.from = s.model;
					s.model = want;
					s.mix = s.mixO = 0f;
				} else if (s.model == null || s.grown <= 0.21f) {
					s.model = want;
					s.grown = s.grownO = 0f;
				} else {
					s.grown -= 0.2f;
					s.shrinking = true;
				}
			} else {
				s.grown = Math.min(1f, s.grown + 0.125f);
			}
		}
		STATES.keySet().removeIf(id -> mc.level.getPlayerByUUID(id) == null);
	}

	public static void clear() {
		STATES.clear();
		SaiyanScalp.clear();
	}

	/** The model whose hair shows on him now, or null. */
	private static String shown(Player p) {
		State s = STATES.get(p.getUUID());
		return s == null || suited || p.isInvisible() || p.isSpectator() || !Saiyan.hasPower(p) || headgear(p) ? null : s.model;
	}

	/** Something worn over the head. The Green Lantern suit has no helmet, and a Spider-Man mask can be pulled off. */
	private static boolean headgear(Player p) {
		ItemStack head = p.getItemBySlot(EquipmentSlot.HEAD);
		return !head.isEmpty() && !(head.getItem() instanceof GreenLanternArmorItem)
				&& !(head.getItem() instanceof com.projecthero.mod.saiyan.potara.PotaraEarringItem) // v0.18.2: only two little earrings
				&& !(head.getItem() instanceof SpiderManArmorItem && SpiderMaskAnim.coverage(p) <= 0.001f);
	}

	/** From PlayerModelMixin, last thing in setupAnim: the skin's hat layer goes while the hair covers the head. */
	public static void hideHat(Player p, PlayerModel<?> model, boolean coveredBySuit) {
		suited = coveredBySuit;
		if (shown(p) != null) {
			model.hat.visible = false;
		}
	}

	/**
	 * v0.18.2 (user): "the ss1 ss2 ssb and those hairs spike up way too much ... theyre bigger than the players head and they go out to the
	 * side too much" (God and Ultra Instinct are fine). Squashes what sits above the scalp and out past the sides of the head when a model
	 * loads: {height above the scalp, overhang past each side}, as fractions. Super Saiyan / Blue (11 px tall, 6 px out) and Super Saiyan 2
	 * (14 px) come down to about God's 7 px above the scalp; 3 and 4 a little. Later (user): "the saiyan hair is at a good height, now make
	 * it wide again": the overhang factor is back to 1 (full original width) for every model, only the height stays squashed (their long hair is the
	 * hanging part, untouched). Per axis, so every cube stays a cube and neighbours stay joined.
	 */
	private static float[] squash(String model) {
		return switch (model) {
			case "ssj", "ssb" -> new float[] { 7f / 11f, WIDTH };
			case "ssj2" -> new float[] { 7.5f / 14f, WIDTH };
			case "ssj3" -> new float[] { 7f / 9f, WIDTH };
			case "ssj4" -> new float[] { 7f / 9f, WIDTH };
			default -> null;
		};
	}

	/**
	 * v0.18.2 (user, third pass): "there hair is a bit too wide now again. Make it slightly less wide but dont make it the same width as the
	 * players head". The overhang past each side of the head is 65% of the original spread (chosen from a 50/60/65/70% front, 3/4, side and
	 * back comparison): the spikes still fan out clearly past the head, the back spikes taper, nothing clips. Same for every model.
	 */
	private static final float WIDTH = 0.65f;

	/** The head's top and half its width, model units. */
	private static final float SCALP = -0.5f, SIDE = 0.25f;

	private static Mesh mesh(String model) {
		return MESHES.computeIfAbsent(model, name -> {
			Object[] re = recolour(name);
			String l = re != null ? (String) re[0] : name;
			try (DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(
					SaiyanHairRenderer.class.getResourceAsStream("/assets/projecthero/saiyan_hair/" + l + ".bin")))) {
				int n = in.readInt();
				float[] squash = squash(l);
				Mesh m = new Mesh(new float[n * 12], new int[n], new byte[n], new byte[n]);
				for (int i = 0; i < n; i++) {
					for (int k = 0; k < 12; k++) {
						// half pixels, y up and z forward -> model units, y down and z back
						m.xyz[i * 12 + k] = in.readShort() / 32f * (k % 3 == 0 ? 1f : -1f);
					}
					m.rgb[i] = re != null ? tinted(in.readInt(), (Integer) re[1]) : in.readInt();
					m.part[i] = in.readByte();
					int o = i * 12;
					if (squash != null && m.part[i] == 0) {
						for (int c = o; c < o + 12; c += 3) {
							float x = m.xyz[c], y = m.xyz[c + 1];
							if (y < SCALP) {
								m.xyz[c + 1] = SCALP + (y - SCALP) * squash[0];
							}
							if (Math.abs(x) > SIDE) {
								m.xyz[c] = Math.signum(x) * (SIDE + (Math.abs(x) - SIDE) * squash[1]);
							}
						}
					}
					if (m.part[i] == 1 && m.xyz[o + 2] + m.xyz[o + 8] < 0f) {
						m.part[i] = 2;
					}
					// corners run anticlockwise seen from outside: 0-2 = facing +x +y +z, 3-5 = -x -y -z
					float ax = m.xyz[o + 3] - m.xyz[o], ay = m.xyz[o + 4] - m.xyz[o + 1], az = m.xyz[o + 5] - m.xyz[o + 2];
					float bx = m.xyz[o + 6] - m.xyz[o], by = m.xyz[o + 7] - m.xyz[o + 1], bz = m.xyz[o + 8] - m.xyz[o + 2];
					float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
					m.face[i] = (byte) (nx != 0f ? nx > 0f ? 0 : 3 : ny != 0f ? ny > 0f ? 1 : 4 : nz > 0f ? 2 : 5);
				}
				return m;
			} catch (IOException | NullPointerException e) {
				return NONE;
			}
		});
	}

	/** From SaiyanLayer. */
	public static void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, PlayerModel<?> model, float partial, float age) {
		String look = shown(p);
		if (look == null || !model.head.visible) {
			return;
		}
		int hurt = LivingEntityRenderer.getOverlayCoords(p, 0f);
		ResourceLocation scalp = SaiyanScalp.patch(p.getSkin().texture());
		if (scalp != null && !com.projecthero.mod.client.saiyan.scene.SceneShell.coversHead(p, partial)) { // v0.18.5: not over the crystal shell
			VertexConsumer vc = buffers.getBuffer(RenderType.armorCutoutNoCull(scalp)); // pulled a touch to the viewer, over the skin itself
			model.head.render(pose, vc, light, hurt);
			if (p.isModelPartShown(PlayerModelPart.HAT)) {
				model.hat.visible = true;
				model.hat.render(pose, vc, light, hurt);
				model.hat.visible = false;
			}
		}
		State st = STATES.get(p.getUUID());
		float k = 1f - Mth.lerp(partial, st.grownO, st.grown);
		float grow = st.shrinking ? 1f - k : 1f - k * k * k + 0.5f * k * k * (1f - k); // quick out, a little past full length, then back
		Mesh mesh = mesh(look);
		Mesh from = st.from == null || st.mix >= 1f ? null : mesh(st.from);
		if (from != null && from.rgb.length != mesh.rgb.length) {
			from = null;
		}
		float mix = Mth.lerp(partial, st.mixO, st.mix);
		boolean dark = dark(look) && (from == null || dark(st.from));
		int lit = dark ? light : LightTexture.pack(Math.max(LightTexture.block(light), 13), Math.max(LightTexture.sky(light), 13));
		ModelPart head = model.head;
		pose.pushPose();
		head.translateAndRotate(pose);
		pose.translate(0f, -0.4f, 0f);
		pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(age * 0.053f) * 0.6f));
		pose.translate(0f, 0.4f, 0f);
		Matrix4f up = new Matrix4f(pose.last().pose());
		// the hanging part turns back about the nape against the head's nod, lies along a bent back, and streams out behind with speed
		double sx = p.getX() - p.xo, sz = p.getZ() - p.zo;
		float speed = p.isPassenger() ? 0f : Math.min(1f, (float) Math.sqrt(sx * sx + sz * sz) * 1.6f);
		float back = Math.max(0f, model.body.xRot) + (p.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ElytraItem ? 0.3f : 0f);
		if (p.getSwimAmount(partial) > 0f || p.isFallFlying()) {
			speed = 0f; // lying flat, it already lies along the back
		}
		float nod = head.xRot;
		// looking up carries the nape in under the neck, so it has to lean out further to clear the back
		float turn = nod < 0f ? -nod * 1.25f : Math.max(-nod, -0.5f) * 0.8f;
		Matrix4f hang = new Matrix4f(up).translate(0f, 0f, 0.25f).rotateX(turn + back + speed * 0.7f + 0.03f * Mth.sin(age * 0.08f)).translate(0f, 0f, -0.25f);
		Matrix4f front = new Matrix4f(up).translate(0f, 0f, -0.25f).rotateX(-nod * (p.getSwimAmount(partial) > 0f ? 0.4f : 1f)).translate(0f, 0f, 0.25f);
		Vector3f normal = pose.last().transformNormal(0f, -1f, 0f, new Vector3f());
		Matrix4f[] parts = { up, hang, front };
		// in the world the camera is the origin: from where it stands in each part's own space, the half of the faces looking away is skipped
		boolean cull = SaiyanAuraRenderer.inWorld && grow == 1f;
		float[] eye = new float[9];
		for (int i = 0; cull && i < 3; i++) {
			new Matrix4f(parts[i]).invert().transformPosition(0f, 0f, 0f, V);
			eye[i * 3] = V.x;
			eye[i * 3 + 1] = V.y;
			eye[i * 3 + 2] = V.z;
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		float[] xyz = mesh.xyz;
		// v0.18.5: the Blue awakening -- the Blue shape still in God's colours while he strains, then the crystal shell over it
		float shellT = com.projecthero.mod.client.saiyan.scene.SaiyanSceneFx.shellTime(p, partial);
		boolean godTint = com.projecthero.mod.client.saiyan.scene.SaiyanSceneFx.hairGodTint(p, partial);
		for (int i = 0; i < mesh.rgb.length; i++) {
			int part = mesh.part[i], o = i * 12;
			if (cull) {
				int f = mesh.face[i], axis = f % 3;
				float off = eye[part * 3 + axis] - xyz[o + axis];
				if (f < 3 ? off <= 0f : off >= 0f) {
					continue;
				}
			}
			Matrix4f m = parts[part];
			int rgb = from == null ? mesh.rgb[i] : lerpRgb(from.rgb[i], mesh.rgb[i], mix), quadLight = lit;
			if (shellT >= 0f) {
				int c = com.projecthero.mod.client.saiyan.scene.SceneShell.hairColour(shellT, 1.5f - (xyz[o + 1] + xyz[o + 4] + xyz[o + 7] + xyz[o + 10]) / 4f, i,
						mesh.face[i]);
				if (c >= 0) {
					rgb = c;
					quadLight = 0xF000F0;
				}
			} else if (godTint) {
				rgb = com.projecthero.mod.client.saiyan.scene.SaiyanSceneFx.godHair(rgb);
			}
			int argb = 0xFF000000 | rgb;
			for (int e = o + 12; o < e; o += 3) {
				float x = xyz[o], y = xyz[o + 1], z = xyz[o + 2];
				Matrix4f at = y <= 0.001f ? up : m; // the hanging part's top edge stays joined to the rest
				if (grow != 1f) {
					float rx = Mth.clamp(x, -CAP, CAP), ry = Mth.clamp(y, -0.25f - CAP, 0f), rz = Mth.clamp(z, -CAP, CAP);
					x = rx + (x - rx) * grow;
					y = ry + (y - ry) * grow;
					z = rz + (z - rz) * grow;
				}
				at.transformPosition(x, y, z, V);
				// the shading is painted into the colours; one upward normal keeps the game's own lighting flat over it
				vc.addVertex(V.x, V.y, V.z, argb, 0.5f, 0.5f, hurt, quadLight, normal.x, normal.y, normal.z);
			}
		}
		pose.popPose();
	}

	/** v0.18.7: the black and near-black hairs are lit by the world; the rest glow a little. */
	private static boolean dark(String model) {
		return switch (model) {
			case "ssj4", "ui_sign", "veg_base", "veg_ssj4", "veg_ui_sign" -> true;
			default -> false;
		};
	}

	private static int lerpRgb(int a, int b, float t) {
		int r = Math.round(Mth.lerp(t, a >> 16 & 255, b >> 16 & 255)), g = Math.round(Mth.lerp(t, a >> 8 & 255, b >> 8 & 255));
		return r << 16 | g << 8 | Math.round(Mth.lerp(t, a & 255, b & 255));
	}

	/**
	 * v0.18.7: Vegeta's hair on a mob's head (the Vegeta of the Saiyan Blood trial): the same model the players wear, on the model's
	 * head, lit by the world, no growing and no culling.
	 */
	public static void renderOn(PoseStack pose, MultiBufferSource buffers, int light, int overlay, ModelPart head, String modelName) {
		renderOn(pose, buffers, light, overlay, head, modelName, 0xFFFFFF, 255);
	}

	/** The same, multiplied by {@code tint} at {@code alpha} (under 255: see-through, the afterimages). */
	public static void renderOn(PoseStack pose, MultiBufferSource buffers, int light, int overlay, ModelPart head, String modelName, int tint, int alpha) {
		Mesh mesh = mesh(modelName);
		if (mesh == NONE || !head.visible) {
			return;
		}
		pose.pushPose();
		head.translateAndRotate(pose);
		Matrix4f up = new Matrix4f(pose.last().pose());
		Vector3f normal = pose.last().transformNormal(0f, -1f, 0f, new Vector3f());
		VertexConsumer vc = buffers.getBuffer(alpha < 255 ? RenderType.entityTranslucent(WHITE) : RenderType.entityCutoutNoCull(WHITE));
		float[] xyz = mesh.xyz;
		for (int i = 0; i < mesh.rgb.length; i++) {
			int c = mesh.rgb[i];
			int argb = alpha << 24 | ((c >> 16 & 255) * (tint >> 16 & 255) / 255) << 16 | ((c >> 8 & 255) * (tint >> 8 & 255) / 255) << 8 | (c & 255) * (tint & 255) / 255;
			for (int o = i * 12, e = o + 12; o < e; o += 3) {
				up.transformPosition(xyz[o], xyz[o + 1], xyz[o + 2], V);
				vc.addVertex(V.x, V.y, V.z, argb, 0.5f, 0.5f, overlay, light, normal.x, normal.y, normal.z);
			}
		}
		pose.popPose();
	}

	/** Half the close cap's width (blocks): half a pixel off the head. */
	private static final float CAP = 4.5f / 16f;
	private static final Vector3f V = new Vector3f();
}
