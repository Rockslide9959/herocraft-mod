package com.projecthero.mod.client.doomarmour;

import com.projecthero.mod.client.render.CapeFabrics;
import com.projecthero.mod.client.render.FlowingCapeLayer;
import com.projecthero.mod.cloth.ClothFabric;
import com.projecthero.mod.doomarmour.DoomArmour;
import com.projecthero.mod.doomarmour.DoomSuitUp;
import com.projecthero.mod.doomarmour.data.DoomArmourState;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.resources.ResourceLocation;

/** v0.18.11: Doom's cape on a player in his armour: the boss's cloth and textures on the shared cape. It cracks open late in the suit-up. */
public final class DoomArmourCape extends FlowingCapeLayer {
	public DoomArmourCape(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	protected ClothFabric fabric(AbstractClientPlayer player) {
		return CapeFabrics.DOCTOR_DOOM;
	}

	@Override
	protected float billow(AbstractClientPlayer player, float partialTick) {
		return DoomArmourPose.billow(player, partialTick);
	}

	@Override
	protected boolean wearsCape(AbstractClientPlayer player) {
		return DoomArmour.progress(player, 1f) >= DoomSuitUp.CAPE;
	}

	@Override
	protected ResourceLocation texture(AbstractClientPlayer player) {
		DoomArmourState s = DoomArmour.peek(player);
		return DoomArmourRender.cape(s == null ? 0 : s.look);
	}

	@Override
	protected float unfurl(AbstractClientPlayer player, float partialTick) {
		return Math.min(1f, (DoomArmour.progress(player, partialTick) - DoomSuitUp.CAPE) * 14f);
	}
}
