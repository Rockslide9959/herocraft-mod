package com.projecthero.mod.client.asta;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.asta.Asta;
import com.projecthero.mod.asta.AstaForm;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.10 Asta's form overlays, drawn over the player's OWN skin (user: "take the black anti magic parts of the skin and put it on the
 * players skin when transformed" / Devil Union: "remove the regular skin parts so that the players skin can show"). The textures
 * ({@code scratchpad/asta_overlays_v0189.js}) hold only the devil's parts: in Black Form the anti-magic (the red eye and the mark round it,
 * the black patch over the chest, the black-and-red arm) on his right, mirrored onto his left in the evolved form; in Devil Union the
 * black armour with its red markings and claws, and a band round the forehead, but not his head or skin, so their face and hair show.
 *
 * <p>They are drawn on a second player model a hair larger than theirs (the way vanilla draws armour), posed as theirs each frame, so the
 * overlay sits just above their skin without flickering into it and follows every pose, sword clip included. Slim and wide arms each
 * have their own model and texture.
 */
public final class AstaOverlay {
	private static final ResourceLocation MARKS = tex("asta_black_marks"), MARKS_SLIM = tex("asta_black_marks_slim");
	private static final ResourceLocation MARKS_FULL = tex("asta_black_marks_full"), MARKS_FULL_SLIM = tex("asta_black_marks_full_slim");
	private static final ResourceLocation ARMOUR = tex("asta_union_armour"), ARMOUR_SLIM = tex("asta_union_armour_slim");
	private static final CubeDeformation LIFT = new CubeDeformation(0.04f);
	private static PlayerModel<AbstractClientPlayer> wide, slim;

	private AstaOverlay() {
	}

	private static ResourceLocation tex(String name) {
		return ProjectHeroMod.id("textures/entity/asta/" + name + ".png");
	}

	public static boolean slim(Player p) {
		return p instanceof AbstractClientPlayer c && c.getSkin().model() == PlayerSkin.Model.SLIM;
	}

	/** His overlay now, or null (not Asta, or in Base: Base keeps his own Black Bull skin). */
	public static ResourceLocation texture(Player p) {
		if (p == null || !Asta.hasPower(p)) {
			return null;
		}
		boolean s = slim(p);
		return switch (Asta.form(p)) {
			case BASE -> null;
			case BLACK_PARTIAL -> s ? MARKS_SLIM : MARKS;
			case BLACK_FULL -> s ? MARKS_FULL_SLIM : MARKS_FULL;
			case DEVIL_UNION -> s ? ARMOUR_SLIM : ARMOUR;
		};
	}

	private static PlayerModel<AbstractClientPlayer> model(boolean s) {
		if (wide == null) {
			wide = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(LIFT, false), 64, 64).bakeRoot(), false);
			slim = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(LIFT, true), 64, 64).bakeRoot(), true);
		}
		return s ? slim : wide;
	}

	/**
	 * Which of their skin's outer layers to hide so they don't cover the overlay: the sleeve over the devil's arm in Black Form (both in
	 * the evolved form), and in Devil Union everything but the hat (so their hair still shows over the armour).
	 */
	public static void hideLayers(AbstractClientPlayer p, PlayerModel<AbstractClientPlayer> m) {
		if (!Asta.hasPower(p)) {
			return;
		}
		AstaForm f = Asta.form(p);
		if (f == AstaForm.DEVIL_UNION) {
			m.jacket.visible = false;
			m.leftSleeve.visible = false;
			m.rightSleeve.visible = false;
			m.leftPants.visible = false;
			m.rightPants.visible = false;
		} else if (f.black()) {
			m.rightSleeve.visible = false;
			if (f == AstaForm.BLACK_FULL) {
				m.leftSleeve.visible = false;
			}
		}
	}

	/** The overlay on the whole body, posed as {@code parent} (third person). */
	public static void render(AbstractClientPlayer p, PlayerModel<AbstractClientPlayer> parent, PoseStack pose, MultiBufferSource buffers, int light) {
		ResourceLocation t = texture(p);
		if (t == null) {
			return;
		}
		PlayerModel<AbstractClientPlayer> m = model(slim(p));
		parent.copyPropertiesTo(m);
		for (ModelPart[] pair : new ModelPart[][] { { parent.jacket, m.jacket }, { parent.leftSleeve, m.leftSleeve }, { parent.rightSleeve, m.rightSleeve },
				{ parent.leftPants, m.leftPants }, { parent.rightPants, m.rightPants } }) {
			pair[1].copyFrom(pair[0]);
		}
		m.setAllVisible(true);
		m.hat.visible = parent.head.visible;
		m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(t)), light, LivingEntityRenderer.getOverlayCoords(p, 0f));
	}

	/** The overlay on the first-person arm: {@code arm} and {@code sleeve} as vanilla just drew them. */
	public static void renderArm(AbstractClientPlayer p, PlayerModel<AbstractClientPlayer> parent, ModelPart arm, ModelPart sleeve, PoseStack pose,
			MultiBufferSource buffers, int light) {
		ResourceLocation t = texture(p);
		if (t == null) {
			return;
		}
		PlayerModel<AbstractClientPlayer> m = model(slim(p));
		boolean right = arm == parent.rightArm;
		ModelPart a = right ? m.rightArm : m.leftArm, s = right ? m.rightSleeve : m.leftSleeve;
		a.copyFrom(arm);
		s.copyFrom(sleeve);
		a.visible = true;
		s.visible = true;
		var vc = buffers.getBuffer(RenderType.entityCutoutNoCull(t));
		a.render(pose, vc, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
		s.render(pose, vc, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
	}
}
