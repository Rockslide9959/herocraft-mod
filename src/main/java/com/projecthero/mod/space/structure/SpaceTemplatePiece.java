package com.projecthero.mod.space.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/** v0.17.7 space travel, phase 2: the one piece of a {@link SpaceTemplateStructure} (a template, rotated round its centre). */
public final class SpaceTemplatePiece extends TemplateStructurePiece {
	public SpaceTemplatePiece(StructureTemplateManager mgr, ResourceLocation template, BlockPos pos, Rotation rot) {
		super(SpaceStructures.PIECE, 0, mgr, template, template.toString(), settings(rot, mgr.getOrCreate(template).getSize()), pos);
	}

	public SpaceTemplatePiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
		super(SpaceStructures.PIECE, tag, ctx.structureTemplateManager(),
				id -> settings(Rotation.valueOf(tag.getString("Rot")), ctx.structureTemplateManager().getOrCreate(id).getSize()));
	}

	/** The place settings: the given rotation round the template's centre column, no structure blocks. */
	public static StructurePlaceSettings settings(Rotation rot, Vec3i size) {
		return new StructurePlaceSettings().setRotation(rot).setMirror(Mirror.NONE)
				.setRotationPivot(new BlockPos(size.getX() / 2, 0, size.getZ() / 2)).addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
		super.addAdditionalSaveData(ctx, tag);
		tag.putString("Rot", placeSettings.getRotation().name());
	}

	@Override
	protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {
		// markers are real blocks (SpaceMarkerBlock), not data structure blocks
	}

	/** v0.18.7: the pirate outpost and the crashed ship add their puzzle wing after the template ({@link SpacePuzzleWings}). */
	@Override
	public void postProcess(net.minecraft.world.level.WorldGenLevel level, net.minecraft.world.level.StructureManager structureManager,
			net.minecraft.world.level.chunk.ChunkGenerator generator, RandomSource random, BoundingBox box, net.minecraft.world.level.ChunkPos chunkPos, BlockPos pos) {
		super.postProcess(level, structureManager, generator, random, box, chunkPos, pos);
		SpacePuzzleWings.build(level, box, makeTemplateLocation().getPath(), placeSettings, templatePosition);
	}
}
