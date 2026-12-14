package com.projecthero.mod.client.asta;

import java.util.function.Function;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.asta.entity.ArchivistBoss;
import com.projecthero.mod.asta.entity.FallenMage;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;

/**
 * v0.18.7 the Lost Grimoire Tower's mages on the player model with their own detailed robe skins (CLAUDE.md: regular mobs are player
 * models). Fallen Mages by attribute (fire red, wind pale green, thorn deep green); the Archivist a little taller in grey.
 */
public class TowerMageRenderer<T extends Mob> extends HumanoidMobRenderer<T, PlayerModel<T>> {
	static final ResourceLocation FIRE = ProjectHeroMod.id("textures/entity/asta/fallen_mage_fire.png");
	static final ResourceLocation WIND = ProjectHeroMod.id("textures/entity/asta/fallen_mage_wind.png");
	static final ResourceLocation THORN = ProjectHeroMod.id("textures/entity/asta/fallen_mage_thorn.png");
	static final ResourceLocation ARCHIVIST = ProjectHeroMod.id("textures/entity/asta/archivist.png");

	private final Function<T, ResourceLocation> skin;

	public TowerMageRenderer(EntityRendererProvider.Context ctx, Function<T, ResourceLocation> skin) {
		super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
		this.skin = skin;
	}

	static ResourceLocation mageSkin(FallenMage m) {
		return switch (m.kind()) {
			case FallenMage.FIRE -> FIRE;
			case FallenMage.WIND -> WIND;
			default -> THORN;
		};
	}

	@Override
	public ResourceLocation getTextureLocation(T entity) {
		return skin.apply(entity);
	}

	@Override
	protected void scale(T entity, PoseStack pose, float partial) {
		if (entity instanceof ArchivistBoss) {
			pose.scale(1.1f, 1.1f, 1.1f);
		} else {
			pose.scale(0.9375f, 0.9375f, 0.9375f);
		}
	}
}
