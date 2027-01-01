package com.projecthero.mod.client.ironman;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.armor.SuperheroArmorVisuals;
import com.projecthero.mod.client.ironman.IronManBoxes.Box;
import com.projecthero.mod.ironman.IronManBladeLook;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/**
 * The first-person Iron Man arm, per mark. Drawn in the vanilla arm's own animated space ({@code ModelPart#translateAndRotate}),
 * so every swing / bob / place animation carries over, and textured from the mark's own 64x64 suit texture.
 *
 * <p>v0.15.1: every mark is now the user's Blockbench skin model, and the armour must look exactly like it -- so the
 * first-person arm is exactly the model's arm too: the base arm and the arm layer, the same two boxes the third-person
 * geometry uses (the v0.14.21 per-mark plates / cuffs / fins sampled arbitrary panels of the old procedural textures and
 * would add shapes the uploaded models do not have). The Mark V blade still slides out with the X toggle.
 * Every mark but the Mark 1 has a fullbright palm repulsor (a glow on the palm and on the end of the fist). The arm
 * follows the chestplate's build-on reveal (the palm lights only once it is locked in).
 */
public final class IronManFirstPersonGauntlets {
	private static final ResourceLocation PALM_GLOW = ProjectHeroMod.id("textures/misc/repulsor_palm_glow.png");
	private static final int TEX = 64;

	/** Texture panels as box-UV origins {right u, right v, left u, left v} and UV dims {w, h, d}. */
	private enum Panel {
		BASE(40, 16, 32, 48, 4, 12, 4),
		SHELL(40, 32, 48, 48, 4, 12, 4);

		final int ru, rv, lu, lv, w, h, d;

		Panel(int ru, int rv, int lu, int lv, int w, int h, int d) {
			this.ru = ru;
			this.rv = rv;
			this.lu = lu;
			this.lv = lv;
			this.w = w;
			this.h = h;
			this.d = d;
		}
	}

	/** A right-arm part: geometry in vanilla right-arm space (x -3..1 is the arm, -x outward, fist end at y 10). */
	private record Part(Panel panel, float x0, float y0, float z0, float x1, float y1, float z1, float inflate) {
		Box box(boolean right) {
			Box b = Box.uv(x0, y0, z0, x1, y1, z1, inflate, panel.ru, panel.rv, panel.w, panel.h, panel.d);
			return right ? b : b.mirrored(panel.lu, panel.lv);
		}
	}

	private static Part p(Panel panel, float x0, float y0, float z0, float x1, float y1, float z1, float inflate) {
		return new Part(panel, x0, y0, z0, x1, y1, z1, inflate);
	}

	private static final Part UNDERSUIT = p(Panel.BASE, -3, -2, -2, 1, 10, 2, 0.25f);
	private static final Part SLEEVE = p(Panel.SHELL, -3, -2, -2, 1, 10, 2, 0.45f);

	/** v0.15.1: the skin model's arm (base + layer) for every mark -- nothing added. */
	private static final List<Part> MODEL_ARM = List.of(UNDERSUIT, SLEEVE);

	/**
	 * v0.17.7 (user: the PMC skin suits, {@link IronManSkinSuits}): the same arm at the skin-tight rig's offsets -- base layer 0.05 px
	 * over the arm, outer layer at vanilla's sleeve inflation -- and its slim copy (3 px wide, the 4-texel faces squeezed, like the
	 * third-person arm) for a slim wearer.
	 */
	private static final List<Part> SKIN_ARM = List.of(p(Panel.BASE, -3, -2, -2, 1, 10, 2, 0.05f), p(Panel.SHELL, -3, -2, -2, 1, 10, 2, 0.25f));
	private static final List<Part> SKIN_ARM_SLIM = List.of(p(Panel.BASE, -2, -2, -2, 1, 10, 2, 0.05f), p(Panel.SHELL, -2, -2, -2, 1, 10, 2, 0.25f));

	private static final Map<String, List<Part>> DESIGNS = IronManSkinSuits.SETS.stream() // v0.18.11: every skin suit, + Era III; no Mark 8: the Hulkbuster is never player armour (its own first-person fists)
			.collect(java.util.stream.Collectors.toUnmodifiableMap(set -> set, set -> SKIN_ARM));

	/** Mark V blade in right-arm space: housing, blade, tip (blade swatch painted at 0..8 x 0..8 of mark_v.png). */
	private static final float BLADE_TOP = 4.6f;

	/**
	 * v0.16.7 (user): set while {@code mixin.ItemInHandRendererCamoMixin} draws the arm of an INVISIBLE Iron Man (the Mk V's
	 * Active Camo) -- vanilla hides an invisible player's first-person hand outright; the wearer sees a faint ghost of the
	 * gauntlet instead, so he still knows where his hand is.
	 */
	public static boolean faint;
	private static final int FAINT_ARGB = 0x48FFFFFF;

	private IronManFirstPersonGauntlets() {
	}

	/** v0.16.7 (user): draw the faint arm for this invisible local player (wearing an Iron Man chestplate)? */
	public static boolean faintArm(Player player) {
		return player.isInvisible() && player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof com.projecthero.mod.armor.SuperheroArmorItem piece
				&& handles(piece.armorSetId());
	}

	public static boolean handles(String setId) {
		return DESIGNS.containsKey(setId);
	}

	/** The gauntlet's boxes for one side (exposed for the asset gametest: every mark has a design). */
	public static List<Box> boxes(String setId, boolean right) {
		List<Box> out = new ArrayList<>();
		for (Part part : DESIGNS.getOrDefault(setId, List.of())) {
			out.add(part.box(right));
		}
		return out;
	}

	public static void render(PoseStack pose, MultiBufferSource buffers, int light, ModelPart vanillaArm, boolean right,
			String setId, Player player, float partialTick) {
		ResourceLocation texture = SuperheroArmorVisuals.get(setId).texture();
		float reveal = IronManSuitReveal.progress(player, EquipmentSlot.CHEST, partialTick);
		texture = IronManSuitReveal.texture(player, setId, EquipmentSlot.CHEST, texture, partialTick);
		texture = IronManBattleDamage.firstPersonTexture(player, setId, texture); // v0.15.15 battle damage
		texture = com.projecthero.mod.client.ironman.extremis.ExtremisSuitUp.armour(player, setId, texture);
		pose.pushPose();
		com.projecthero.mod.client.ironman.nanite.NanitePose.firstPerson(pose, player, partialTick);
		vanillaArm.translateAndRotate(pose);
		if (player instanceof net.minecraft.client.player.AbstractClientPlayer cp && !faint) { // v0.18.11 Era IV: the weapon formed on it
			com.projecthero.mod.client.ironman.nanite.NaniteFormLayer.firstPerson(pose, buffers, light, cp, right, partialTick);
		}
		if (com.projecthero.mod.client.ironman.nanite.NaniteView.bare(player, right ? com.projecthero.mod.client.ironman.nanite.NaniteView.RIGHT_ARM : com.projecthero.mod.client.ironman.nanite.NaniteView.LEFT_ARM)) {
			pose.popPose();
			return; // no nanites left for this arm
		}
		// v0.14.21 self-assembly: the gauntlet flies in to the hand on the same timetable as the third-person bone
		if (!IronManAssemblyClient.applyFirstPerson(pose, player, right, partialTick)) {
			pose.popPose();
			return;
		}
		if (com.projecthero.mod.ironman.suit.EraThree.HULKBUSTER.equals(setId) && player instanceof net.minecraft.client.player.AbstractClientPlayer big) { // v0.18.12: its own forearm and fist
			com.projecthero.mod.client.ironman.hulkbuster2.HulkbusterBody.hand(pose, buffers, light, right, big);
			pose.popPose();
			return;
		}
		boolean ghost = faint;
		int argb = ghost ? FAINT_ARGB : 0xFFFFFFFF;
		VertexConsumer vc = buffers.getBuffer(ghost ? RenderType.entityTranslucent(texture) : RenderType.armorCutoutNoCull(texture));
		List<Box> arm = boxes(setId, right);
		if (IronManSkinSuits.skinTight(setId) && IronManSkinSuits.slim(player)) {
			arm = new ArrayList<>();
			for (Part part : SKIN_ARM_SLIM) {
				arm.add(part.box(right));
			}
		}
		for (Box b : arm) {
			IronManBoxes.draw(pose, vc, b, TEX, TEX, light, OverlayTexture.NO_OVERLAY, argb);
		}
		if ("mark_v".equals(setId) && reveal >= 1f) { // no blades mid-assembly
			float ext = IronManBladeClient.extension(player, partialTick);
			if (IronManBladeLook.visible(ext)) {
				for (Box b : bladeBoxes(right, ext)) {
					IronManBoxes.draw(pose, vc, b, TEX, TEX, light, OverlayTexture.NO_OVERLAY, argb);
				}
			}
		}
		if (ghost) {
			pose.popPose();
			return; // camo: no glowing palm to give the hand away
		}
		// v0.15.15: no palm glow while the plates retract (powered down); the texture above already carries the retract
		if (!"mark_1".equals(setId) && reveal >= 1f && !com.projecthero.mod.client.ironman.extremis.ExtremisSuitUp.active(player) && !IronManGantryBuild.retracting(player)) {
			VertexConsumer glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(PALM_GLOW));
			int full = LightTexture.FULL_BRIGHT;
			float[] palm = palm(setId); // {inner face x, fist end y} of this design, right arm
			float palmX = right ? palm[0] : -palm[0]; // palm = the inner face of the hand
			// v0.17.7 (user: the Mk V's Repulsor Blast is red, "hand glow" included): the Mk V's palm repulsors glow red
			boolean mk5 = "mark_v".equals(setId);
			IronManBoxes.glowQuad(pose, glow, 0, right ? 1 : -1, palmX, 8.6f, 0f, 1.25f, full, OverlayTexture.NO_OVERLAY, mk5 ? 0xFFFF4A3A : 0xFFFFFFFF);
			float endX = right ? -1f : 1f;
			IronManBoxes.glowQuad(pose, glow, 1, 1, endX, palm[1], 0f, 1.1f, full, OverlayTexture.NO_OVERLAY, mk5 ? 0xE0FF4A3A : 0xE0FFFFFF);
			if (mk5) {
				// firing the Repulsor Blast from this hand: a big red flare on the palm for a few ticks
				IronManAbilityPose.Play play = IronManAbilityPose.current(player);
				if (play != null && (play.anim() == (right ? com.projecthero.mod.ironman.IronManAbilityFx.MK5_BLAST
						: com.projecthero.mod.ironman.IronManAbilityFx.MK5_BLAST_LEFT))) {
					float k = 1f - Math.min(1f, IronManAbilityPose.age(play) / 6f);
					if (k > 0f) {
						IronManBoxes.glowQuad(pose, glow, 0, right ? 1 : -1, palmX + (right ? 0.06f : -0.06f), 8.6f, 0f, 3.2f * k, full,
								OverlayTexture.NO_OVERLAY, (Math.round(0xC0 * k) << 24) | 0xFF2A1E);
					}
				}
			}
			// v0.16.7 (user) flight VFX: while flying the palm repulsor burns -- a big flickering suit-tinted halo on the palm
			// and the fist end, so first-person flight reads too (not the Stealth's air jets, not the Mk II's boot hover)
			com.projecthero.mod.ironman.IronManFlightLook.ThrusterStyle st = com.projecthero.mod.ironman.IronManFlightLook.style(setId);
			if (player.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.IRON_MAN_FLYING, false)
					&& (st == com.projecthero.mod.ironman.IronManFlightLook.ThrusterStyle.REPULSOR
							|| st == com.projecthero.mod.ironman.IronManFlightLook.ThrusterStyle.HYDRO)) {
				if (!com.projecthero.mod.ironman.IronManFlightLook.bootsOnly(setId)) {
					int tint = com.projecthero.mod.ironman.IronManFlightLook.thrustColour(setId);
					float f = com.projecthero.mod.ironman.IronManFlightLook.flicker(player.tickCount + partialTick, right ? 2 : 3);
					IronManBoxes.glowQuad(pose, glow, 0, right ? 1 : -1, palmX + (right ? 0.05f : -0.05f), 8.6f, 0f, 2.7f * f, full,
							OverlayTexture.NO_OVERLAY, 0x9A000000 | tint);
					IronManBoxes.glowQuad(pose, glow, 0, right ? 1 : -1, palmX + (right ? 0.08f : -0.08f), 8.6f, 0f, 1.5f * f, full,
							OverlayTexture.NO_OVERLAY, 0xF0FFFFFF);
					IronManBoxes.glowQuad(pose, glow, 1, 1, endX, palm[1] + 0.05f, 0f, 2.2f * f, full, OverlayTexture.NO_OVERLAY,
							0x80000000 | tint);
				}
			}
		}
		pose.popPose();
	}

	/** Where the palm glow sits for a design (right arm): just outside the widest part around the palm, and the fist end. */
	static float[] palm(String setId) {
		float x = 1.3f;
		float y = 10.3f;
		for (Part part : DESIGNS.getOrDefault(setId, List.of())) {
			float g = part.inflate();
			if (part.y0() - g <= 8.6f && part.y1() + g >= 8.6f) {
				x = Math.max(x, part.x1() + g + 0.04f);
			}
			y = Math.max(y, part.y1() + g + 0.04f);
		}
		return new float[] { x, y };
	}

	/** The first-person Mark V blade at extension {@code ext} (0..1), grown down from the housing like the bone. */
	static List<Box> bladeBoxes(boolean right, float ext) {
		float s = IronManBladeLook.boneScale(ext);
		float len = 10.4f * s;
		float tip = 1.7f * s;
		List<Box> r = new ArrayList<>();
		r.add(Box.swatch(-4.35f, BLADE_TOP, -1.1f, -3.6f, BLADE_TOP + 3.0f * s, 1.1f, 6, 0, 2, 8));     // red housing
		r.add(Box.swatch(-4.1f, BLADE_TOP + 0.4f, -0.9f, -3.75f, BLADE_TOP + 0.4f + len, 0.9f, 0, 0, 5, 8)); // blade
		r.add(Box.swatch(-4.08f, BLADE_TOP + 0.4f + len, -0.42f, -3.77f, BLADE_TOP + 0.4f + len + tip, 0.42f, 0, 0, 5, 8));
		if (!right) {
			r.replaceAll(Box::mirrored);
		}
		return r;
	}
}
