package com.projecthero.mod.client.viltrumite;

import com.projecthero.mod.viltrumite.gear.ViltrumGear;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.Item;

/** v0.18.11, the Viltrumite gear on the client: the battle armour's raised plates and the trophies' cut-out hair layer. */
public final class ViltrumGearClient {
	private ViltrumGearClient() {
	}

	public static void initialize() {
		ArmorRenderer.register(new ViltrumiteArmorRenderer(), ViltrumGear.armour().toArray(new Item[0]));
		ViltrumGear.TROPHIES.values().forEach(b -> BlockRenderLayerMap.INSTANCE.putBlock(b, RenderType.cutout()));
	}
}
