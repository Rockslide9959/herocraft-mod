package com.projecthero.mod.client.shangchi;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.shangchi.item.ShangOutfitItem;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelPart;

/**
 * v0.18.11 (user: "remove the skin parts of the skin so that the players skin can show"): a costume hides the wearer's own outer skin layer on a
 * whole limb, so where Shang-Chi's outfits leave him bare (forearms and hands, the ankles under the film trousers) that layer is drawn again,
 * from the end of the cloth down.
 */
public final class ShangBareSkin {
	private static final float GROW = 0.25f;
	private static final Set<Direction> ROUND = EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST), END = EnumSet.of(Direction.UP);
	/** The first bare row of a limb, 0 at the shoulder or hip. */
	private static final int FILM_ARM = 7, ROBE_ARM = 11, ANKLE = 11;
	private static final ModelPart[] PARTS = new ModelPart[10];

	private ShangBareSkin() {
	}

	/** One limb's outer layer (its box at u, v) from {@code row} down, open at the top. */
	private static ModelPart limb(int u, int v, float x, float y, int width, int row) {
		return new ModelPart(List.of(
				new ModelPart.Cube(u, v + row, x, y + row, -2, width, 12 - row, 4, GROW, GROW, GROW, false, 64, 64, ROUND),
				new ModelPart.Cube(u, v, x, y, -2, width, 12, 4, GROW, GROW, GROW, false, 64, 64, END)), Map.of());
	}

	private static ModelPart arm(boolean right, boolean slim, boolean film) {
		int i = (right ? 1 : 0) + (slim ? 2 : 0) + (film ? 4 : 0);
		if (PARTS[i] == null) {
			PARTS[i] = limb(right ? 40 : 48, right ? 32 : 48, right ? (slim ? -2 : -3) : -1, -2, slim ? 3 : 4, film ? FILM_ARM : ROBE_ARM);
		}
		return PARTS[i];
	}

	private static ModelPart ankle(boolean right) {
		int i = right ? 8 : 9;
		if (PARTS[i] == null) {
			PARTS[i] = limb(0, right ? 32 : 48, -2, 0, 4, ANKLE);
		}
		return PARTS[i];
	}

	/** On the arms as posed (null: not that one). */
	public static void arms(PoseStack pose, MultiBufferSource buffers, int light, int overlay, AbstractClientPlayer p, @Nullable ModelPart right, @Nullable ModelPart left) {
		if (!ShangOutfitItem.wornIn(p, EquipmentSlot.CHEST)) {
			return;
		}
		boolean slim = p.getSkin().model() == PlayerSkin.Model.SLIM, film = ShangOutfitItem.filmIn(p, EquipmentSlot.CHEST);
		if (draw(pose, buffers, light, overlay, p, right, arm(true, slim, film), PlayerModelPart.RIGHT_SLEEVE)) {
			RingFit.note(p.getSkin().texture(), arm(true, slim, film), true);
		}
		if (draw(pose, buffers, light, overlay, p, left, arm(false, slim, film), PlayerModelPart.LEFT_SLEEVE)) {
			RingFit.note(p.getSkin().texture(), arm(false, slim, film), false);
		}
	}

	/** Under the film trousers, unless he has something on his feet. */
	public static void ankles(PoseStack pose, MultiBufferSource buffers, int light, int overlay, AbstractClientPlayer p, ModelPart right, ModelPart left) {
		if (!ShangOutfitItem.filmIn(p, EquipmentSlot.LEGS) || !p.getItemBySlot(EquipmentSlot.FEET).isEmpty()) {
			return;
		}
		draw(pose, buffers, light, overlay, p, right, ankle(true), PlayerModelPart.RIGHT_PANTS_LEG);
		draw(pose, buffers, light, overlay, p, left, ankle(false), PlayerModelPart.LEFT_PANTS_LEG);
	}

	private static boolean draw(PoseStack pose, MultiBufferSource buffers, int light, int overlay, AbstractClientPlayer p, @Nullable ModelPart limb, ModelPart skin,
			PlayerModelPart shown) {
		if (limb == null || !limb.visible || !p.isModelPartShown(shown)) {
			return false;
		}
		skin.copyFrom(limb);
		skin.render(pose, buffers.getBuffer(RenderType.entityTranslucent(p.getSkin().texture())), light, overlay);
		return true;
	}
}
