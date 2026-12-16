package com.projecthero.mod.subpen;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.subpen.entity.DrownedSailor;
import com.projecthero.mod.subpen.entity.SalvageGunner;
import com.projecthero.mod.subpen.entity.SalvageMerc;
import com.projecthero.mod.subpen.entity.SubCommanderBoss;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * v0.18.7: the Sunken Submarine Pen's people -- drowned sailors, salvage mercenaries, salvage gunners and Commander
 * Varga (all player models in detailed skins). None spawns naturally: the dungeon places them (and Varga calls more).
 */
public final class SubPenEntityTypes {
	public static final EntityType<DrownedSailor> DROWNED_SAILOR = register("drowned_sailor",
			EntityType.Builder.<DrownedSailor>of(DrownedSailor::new, MobCategory.MONSTER)
					.sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(8).build("drowned_sailor"));

	public static final EntityType<SalvageMerc> SALVAGE_MERC = register("salvage_merc",
			EntityType.Builder.<SalvageMerc>of(SalvageMerc::new, MobCategory.MONSTER)
					.sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(10).build("salvage_merc"));

	public static final EntityType<SalvageGunner> SALVAGE_GUNNER = register("salvage_gunner",
			EntityType.Builder.<SalvageGunner>of(SalvageGunner::new, MobCategory.MONSTER)
					.sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(10).build("salvage_gunner"));

	/** Commander Varga: player-sized, scaled by his SCALE attribute. */
	public static final EntityType<SubCommanderBoss> SUB_COMMANDER = register("sub_commander",
			EntityType.Builder.<SubCommanderBoss>of(SubCommanderBoss::new, MobCategory.MONSTER)
					.sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(10).build("sub_commander"));

	private SubPenEntityTypes() {
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(DROWNED_SAILOR, DrownedSailor.createAttributes());
		FabricDefaultAttributeRegistry.register(SALVAGE_MERC, SalvageMerc.createAttributes());
		FabricDefaultAttributeRegistry.register(SALVAGE_GUNNER, SalvageGunner.createAttributes());
		FabricDefaultAttributeRegistry.register(SUB_COMMANDER, SubCommanderBoss.createAttributes());
	}

	private static <T extends Entity> EntityType<T> register(String path, EntityType<T> type) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(path)), type);
	}
}
