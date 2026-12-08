package com.projecthero.mod.client.space.mars.fighters;

import com.projecthero.mod.space.mars.fighters.Gladiator;
import com.projecthero.mod.space.mars.fighters.GladiatorGear;
import com.projecthero.mod.space.mars.fighters.MarsFighters;

import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

/** v0.18.2 Mars: the client side of {@code space/mars/fighters}; called once from {@code MarsClient}. */
public final class MarsFightersClient {
	private MarsFightersClient() {
	}

	private static <T extends Gladiator> void person(EntityType<T> type, String name, float size) {
		EntityRendererRegistry.register(type, ctx -> new GladiatorRenderer<>(ctx, name, size));
	}

	public static void initialize() {
		MarsFighterMeshes.initialize();
		person(MarsFighters.RECRUIT, "mars_recruit", 1);
		person(MarsFighters.GUARD, "mars_guard", 1.04f);
		person(MarsFighters.PRISONERS[0], "prisoner_brute", 1.12f);
		person(MarsFighters.PRISONERS[1], "prisoner_archer", 1);
		person(MarsFighters.PRISONERS[2], "prisoner_healer", 1);
		person(MarsFighters.PRISONERS[3], "prisoner_blade", 0.96f);
		person(MarsFighters.WRAITH, "dust_wraith", 1);
		person(MarsFighters.CINDERGUARD, "cinderguard", 1.06f);
		person(MarsFighters.PHOBOS, "phobos", 1.12f);
		person(MarsFighters.DEIMOS, "deimos", 1);
		EntityRendererRegistry.register(MarsFighters.HOUND, BeastRenderer.of("dust_hound", 20, 0.6f));
		EntityRendererRegistry.register(MarsFighters.CRAWLER, BeastRenderer.of("crystal_crawler", 20, 0.8f));
		EntityRendererRegistry.register(MarsFighters.GOREHORN, BeastRenderer.of("gorehorn", 8, 2.4f));
		EntityRendererRegistry.register(MarsFighters.KHARAK, BeastRenderer.of("kharak", 12, 2));
		EntityRendererRegistry.register(MarsFighters.CHARIOT, BeastRenderer.Chariot::new);
		EntityRendererRegistry.register(MarsFighters.PART, NoopRenderer::new);
		EntityRendererRegistry.register(MarsFighters.SHOT, ArenaArmsRenderer.Flying::new);
		EntityRendererRegistry.register(MarsFighters.ARENA_SPEAR, ArenaArmsRenderer.Flying::new);

		ArmorRenderer.register(new GladiatorArmorRenderer(), GladiatorGear.HELMET, GladiatorGear.CHESTPLATE, GladiatorGear.LEGGINGS, GladiatorGear.BOOTS);
		BuiltinItemRendererRegistry.INSTANCE.register(GladiatorGear.CLEAVER, new ArenaArmsRenderer("sword", 0.5f, 0.38f, 19));
		BuiltinItemRendererRegistry.INSTANCE.register(GladiatorGear.SPEAR, new ArenaArmsRenderer("spear", 0.48f, 0.28f, 8));
		BuiltinItemRendererRegistry.INSTANCE.register(GladiatorGear.MAUL, new ArenaArmsRenderer("hammer", 0.45f, 0.36f, 11.5f));
		BuiltinItemRendererRegistry.INSTANCE.register(GladiatorGear.SHIELD, new ArenaArmsRenderer("shield", 0.55f, 0.52f, 0));
		ItemProperties.register(GladiatorGear.SHIELD, ResourceLocation.withDefaultNamespace("blocking"), (s, level, e, seed) -> e != null && e.isUsingItem() && e.getUseItem() == s ? 1 : 0);
	}
}
