package com.projecthero.mod.client.ghostgalleon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ghostgalleon.entity.GhostCaptainBoss;
import com.projecthero.mod.ghostgalleon.entity.GhostPirate;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

/**
 * v0.18.7 Ghost Galleon: the Ghost Pirates and Captain Vane on the player model (CLAUDE.md: regular mobs are player models with
 * detailed skins), in opaque sea-ghost skins with a full-bright glow layer (eyes, the captain's lantern-green trim). The captain is
 * drawn 1.2x and poses from his synced move ({@link GhostModel}); everyone bobs gently as they drift.
 */
public class GhostRenderer<T extends Mob> extends HumanoidMobRenderer<T, PlayerModel<T>> {
	// v0.18.7 borrowed skins (The Skindex, shipped publicly like every other skin; the _glow layers are made from them):
	//   textures/entity/ghost_galleon/ghost_pirate_a.png <- https://www.minecraftskins.com/skin/20619874/demon-pirate-ghost/
	//   textures/entity/ghost_galleon/ghost_pirate_b.png <- https://www.minecraftskins.com/skin/24285407/ghost-pirate--zqxp2-0-follower-palette-contest-/
	//   textures/entity/ghost_galleon/ghost_captain.png <- https://www.minecraftskins.com/skin/18829108/captain-dark-prismarine/
	static final ResourceLocation[] PIRATE = { tex("ghost_pirate_a"), tex("ghost_pirate_b") };
	static final ResourceLocation[] PIRATE_GLOW = { tex("ghost_pirate_a_glow"), tex("ghost_pirate_b_glow") };
	static final ResourceLocation CAPTAIN = tex("ghost_captain");
	static final ResourceLocation CAPTAIN_GLOW = tex("ghost_captain_glow");

	public GhostRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GhostModel<>(ctx.bakeLayer(ModelLayers.PLAYER)), 0.4f);
		addLayer(new Glow<>(this));
	}

	private static ResourceLocation tex(String name) {
		return ProjectHeroMod.id("textures/entity/ghost_galleon/" + name + ".png");
	}

	@Override
	public ResourceLocation getTextureLocation(T entity) {
		if (entity instanceof GhostPirate p) {
			return PIRATE[Math.floorMod(p.variant(), PIRATE.length)];
		}
		return CAPTAIN;
	}

	static ResourceLocation glow(Mob entity) {
		if (entity instanceof GhostPirate p) {
			return PIRATE_GLOW[Math.floorMod(p.variant(), PIRATE_GLOW.length)];
		}
		return CAPTAIN_GLOW;
	}

	@Override
	protected void scale(T entity, PoseStack pose, float partial) {
		float s = entity instanceof GhostCaptainBoss ? 1.2f : 0.9375f;
		pose.scale(s, s, s);
		// the drift: a slow bob
		pose.translate(0, Mth.sin((entity.tickCount + partial) * 0.08f + entity.getId()) * 0.05f, 0);
	}

	/** The full-bright layer (eyes and trim). */
	static final class Glow<T extends Mob> extends RenderLayer<T, PlayerModel<T>> {
		Glow(RenderLayerParent<T, PlayerModel<T>> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount, float partialTick,
				float ageInTicks, float netHeadYaw, float headPitch) {
			if (entity.isInvisible()) {
				return;
			}
			VertexConsumer vc = buffers.getBuffer(RenderType.eyes(glow(entity)));
			getParentModel().renderToBuffer(pose, vc, 0xF000F0, OverlayTexture.NO_OVERLAY);
		}
	}
}
