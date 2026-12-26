package com.projecthero.mod.shangchi.dojo;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** v0.18.11 Shang-Chi: the dojo's structure and piece, its posts, and the {@link MartialArtist} who teaches there. */
public final class Dojo {
	public static final EntityType<MartialArtist> ARTIST = Registry.register(BuiltInRegistries.ENTITY_TYPE,
			ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id("martial_artist")),
			EntityType.Builder.of(MartialArtist::new, MobCategory.MISC).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(10).updateInterval(2).build("martial_artist"));
	public static final StructureType<DojoStructure> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
			ResourceKey.create(Registries.STRUCTURE_TYPE, ProjectHeroMod.id("martial_dojo")), () -> DojoStructure.CODEC);
	public static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
			ResourceKey.create(Registries.STRUCTURE_PIECE, ProjectHeroMod.id("martial_dojo")), DojoPiece::new);

	private Dojo() {
	}

	public static void initialize() {
		TrainingPostBlock.initialize();
		FabricDefaultAttributeRegistry.register(ARTIST, MartialArtist.createAttributes());
		AttackBlockCallback.EVENT.register((player, level, hand, pos, side) -> {
			if (!level.isClientSide() && player instanceof ServerPlayer p && Lesson.of(p) instanceof FocusLesson l && l.struck(pos)) {
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
	}
}
