package com.projecthero.mod.client.ironman.nano;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.armor.SuperheroArmorItem;
import com.projecthero.mod.client.ironman.IronManAssemblyClient;
import com.projecthero.mod.client.ironman.IronManBattleDamage;
import com.projecthero.mod.client.ironman.IronManSentryClient;
import com.projecthero.mod.client.ironman.IronManSuitGlowLayer;
import com.projecthero.mod.client.ironman.IronManSuitReveal;
import com.projecthero.mod.client.ironman.SentryFrontPlates;
import com.projecthero.mod.client.render.workbench.WorkbenchBuildFx;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.EraFour;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoArmorRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.RenderUtil;

import java.util.HashMap;
import java.util.Map;

/**
 * v0.18.11: the chest unit on a finished nanotech suit, as its reactor: on a player, a standing suit, a stand, the small figure in the HUD. A
 * handful of pieces worked out once per suit ({@link NanoPainter#worn}) and only put in place here. While the suit grows on or runs off,
 * {@link NanoView} draws the unit in the same place instead.
 */
public final class NanoUnitLayer extends GeoRenderLayer<SuperheroArmorItem> {
	private static final ResourceLocation WHITE = ProjectHeroMod.id("textures/entity/mutation/white.png");
	private static final Map<String, NanoMesh[]> UNITS = new HashMap<>();
	/** The breastplate's place in this draw, in the wearer's own space (y down), and whether it was drawn at all. */
	private static final Matrix4f[] AT = new Matrix4f[6];
	private static boolean placed;

	public NanoUnitLayer(GeoRenderer<SuperheroArmorItem> renderer) {
		super(renderer);
	}

	private static boolean has(String suit) {
		return "mark_12".equals(suit) || EraFour.is(suit);
	}

	/** From the armour renderer, for each bone before it is drawn. */
	public static void bone(PoseStack pose, SuperheroArmorItem item, GeoBone bone, boolean again) {
		if (again || bone.getParent() != null || !"armorBody".equals(bone.getName())) {
			return;
		}
		placed = has(item.armorSetId()) && !bone.isHidden();
		if (placed) {
			pose.pushPose();
			RenderUtil.prepMatrixForBone(pose, bone);
			// the suit's models are y up from the feet, the unit's pieces y down from the neck
			AT[NanoRig.BODY] = new Matrix4f(pose.last().pose()).translate(0f, 1.5f, 0f).scale(-1f, -1f, 1f);
			pose.popPose();
		}
	}

	@Override
	public void render(PoseStack pose, SuperheroArmorItem animatable, BakedGeoModel model, @Nullable RenderType type, MultiBufferSource buffers,
			@Nullable VertexConsumer buffer, float partial, int light, int overlay) {
		if (!placed) {
			return;
		}
		placed = false;
		if (!(animatable instanceof IronManArmorItem item) || !(getRenderer() instanceof GeoArmorRenderer<?> armour) || armour.getCurrentSlot() != EquipmentSlot.CHEST) {
			return;
		}
		Entity wearer = armour.getCurrentEntity();
		Player me = Minecraft.getInstance().player;
		if (wearer == null || wearer.isInvisible() && !IronManSentryClient.dead && (me == null || wearer.isInvisibleTo(me))) {
			return;
		}
		String suit = item.armorSetId();
		if (IronManSuitGlowLayer.building(wearer, EquipmentSlot.CHEST, suit, partial)) {
			return;
		}
		boolean dark;
		if (wearer instanceof Player p) {
			if (!home(pose, model, p, partial)) {
				return; // still being put on (or taken off) plate by plate
			}
			dark = IronManBattleDamage.glowmask(wearer, armour.getCurrentStack(), item, IronManSuitGlowLayer.glowmask(suit)) == null;
		} else {
			// opened up, in parts or half built: the skin's own painted light goes along with the plates
			if (SentryFrontPlates.active() || WorkbenchBuildFx.active() || IronManSuitReveal.standBuild >= 0f && IronManSuitReveal.standBuild < 1f) {
				return;
			}
			dark = IronManSentryClient.dead || IronManSentryClient.dark;
		}
		NanoMesh[] unit = UNITS.computeIfAbsent(suit, s -> new NanoMesh[] { NanoPainter.worn(NanoLook.of(s), 0), NanoPainter.worn(NanoLook.of(s), 1) });
		unit[dark ? 0 : 1].draw(buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), AT, light, OverlayTexture.NO_OVERLAY, false);
	}

	private static boolean home(PoseStack pose, BakedGeoModel model, Player p, float partial) {
		GeoBone chest = model.getBone("chest").orElse(null);
		if (chest == null) {
			return true;
		}
		boolean was = IronManAssemblyClient.glowPass;
		IronManAssemblyClient.glowPass = true;
		pose.pushPose();
		try {
			return IronManAssemblyClient.apply(pose, chest, p, EquipmentSlot.CHEST, partial);
		} finally {
			pose.popPose();
			IronManAssemblyClient.glowPass = was;
		}
	}
}
