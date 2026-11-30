package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.SpaceBodies;
import com.projecthero.mod.space.structure.SpacePads;
import com.projecthero.mod.space.structure.SpaceStructures;
import com.projecthero.mod.space.structure.SpaceTemplateStructure;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * v0.17.7 space travel, phase 2: the four space structures. GameTestServer has no datapack dimensions, so they are tested through
 * their templates (load, loot containers with real loot tables, the phase 3 markers), the registrations and tags, and the pure
 * placement helpers (belt spots, ground pads).
 */
public class SpaceStructureGameTests implements FabricGameTest {
	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceStructureTemplatesLoadWithLootAndMarkers(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		var mgr = level.getStructureManager();
		var server = level.getServer();
		for (String id : SpaceStructures.IDS) {
			ResourceLocation tid = SpaceStructures.template(id);
			StructureTemplate t = mgr.get(tid).orElse(null);
			helper.assertTrue(t != null && t.getSize().getX() > 20 && t.getSize().getY() > 15, id + " template loads: " + (t == null ? null : t.getSize()));
			List<StructureTemplate.StructureBlockInfo> chests = new java.util.ArrayList<>();
			chests.addAll(t.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.CHEST));
			chests.addAll(t.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.BARREL));
			helper.assertTrue(chests.size() >= 3, id + " has loot containers: " + chests.size());
			for (var info : chests) {
				helper.assertTrue(info.nbt() != null && info.nbt().contains("LootTable"), id + " container has a loot table");
				ResourceLocation table = ResourceLocation.parse(info.nbt().getString("LootTable"));
				helper.assertTrue(server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, table)) != LootTable.EMPTY,
						id + " loot table exists: " + table);
			}
		}
		StructureTemplate ruins = mgr.get(SpaceStructures.template("martian_ruins")).orElseThrow();
		var ares = ruins.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), SpaceBlocks.ARES_COLOSSUS_MARKER);
		helper.assertTrue(ares.size() == 1, "one Ares Colossus marker in the ruins: " + ares.size());
		BlockPos m = ares.get(0).pos();
		helper.assertTrue(m.getX() == ruins.getSize().getX() / 2 && m.getZ() == ruins.getSize().getZ() / 2, "the marker is at the arena's centre: " + m);
		helper.assertTrue(m.getY() < 16, "the arena is sunken below the ground layer: " + m);
		var pirate = mgr.get(SpaceStructures.template("pirate_outpost")).orElseThrow()
				.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), SpaceBlocks.PIRATE_SPAWNER_MARKER);
		helper.assertTrue(pirate.size() == 1, "one spawner marker in the outpost");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceStructuresAreRegisteredTaggedAndLocatable(GameTestHelper helper) {
		var access = helper.getLevel().registryAccess();
		var reg = access.registryOrThrow(Registries.STRUCTURE);
		var tag = reg.getTag(SpaceStructures.TAG).orElseThrow();
		helper.assertTrue(tag.size() == SpaceStructures.IDS.size(), "#projecthero:space_structures lists all four");
		var locator = com.projecthero.mod.loot.LocatorSearch.members(access, 3);
		for (String id : SpaceStructures.IDS) {
			Structure s = reg.get(ProjectHeroMod.id(id));
			helper.assertTrue(s instanceof SpaceTemplateStructure, id + " is a space template structure");
			helper.assertTrue(locator.contains(ProjectHeroMod.id(id)), id + " is a tier 3 Locator target");
			helper.assertTrue(access.registryOrThrow(Registries.STRUCTURE_SET).get(ProjectHeroMod.id(id)) != null, id + " has a structure set");
		}
		helper.assertTrue(((SpaceTemplateStructure) reg.get(ProjectHeroMod.id("pirate_outpost"))).belt(), "the outpost floats in the belt");
		helper.assertTrue(SpaceTemplateStructure.beltSpot((SpaceBodies.BELT_INNER + SpaceBodies.BELT_OUTER) / 2, 0)
				&& !SpaceTemplateStructure.beltSpot(0, 0) && !SpaceTemplateStructure.beltSpot(SpaceBodies.BELT_INNER + 10, 0), "only well inside the belt");
		// the pads level the ground under a structure and ramp back out
		List<SpacePads.Pad> pads = List.of(new SpacePads.Pad(0, 0, 20, 20, 70));
		helper.assertTrue(Math.floor(SpacePads.apply(pads, 10, 10, 95)) == 70, "flat inside the footprint");
		helper.assertTrue(SpacePads.apply(pads, 40, 10, 95) == 95, "untouched far away");
		double mid = SpacePads.apply(pads, 25, 10, 95);
		helper.assertTrue(mid > 70 && mid < 95, "a ramp in between: " + mid);
		helper.succeed();
	}
}
