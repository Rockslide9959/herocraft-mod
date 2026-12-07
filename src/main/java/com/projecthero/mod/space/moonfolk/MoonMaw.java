package com.projecthero.mod.space.moonfolk;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.eclipsetoad.EclipseToads;
import com.projecthero.mod.space.structure.MoonMawStructure;
import com.projecthero.mod.space.village.MoonVillageSounds;
import com.projecthero.mod.space.worldgen.MoonRegions;
import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * v0.18.2: the Maw, the pit the Moon Eater sleeps under ({@code projecthero:moon_maw}, built by the Moon's surface code, with a
 * {@code MOON_MAW} marker at the middle of its floor).
 */
public final class MoonMaw {
	public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE, ProjectHeroMod.id("moon_maw"));
	/** How near the middle of the floor the horn has to be blown: blocks to the side, blocks up or down. */
	public static final int REACH = 43, REACH_Y = 16;

	private MoonMaw() {
	}

	/** The nearest Maw's marker, or null (off the Moon, or every Maw spot about was explored before there were Maws). */
	public static BlockPos nearest(ServerLevel level, BlockPos from) {
		Structure s = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(KEY);
		return s == null || level.dimension() != SpaceDimensions.MOON ? null : MoonMawStructure.nearest(level, s,
				MoonRegions.terrainSeed(level.getChunkSource().randomState(), PlanetTerrain.Planet.MOON), from, false);
	}

	/** The marker of the Maw whose bottom {@code at} is on, or null. */
	public static BlockPos bottom(ServerLevel level, BlockPos at) {
		if (level.dimension() != SpaceDimensions.MOON) {
			return null;
		}
		// from the seed, not the marker block: the boss may use the marker up, and the horn must go on working
		long seed = MoonRegions.terrainSeed(level.getChunkSource().randomState(), PlanetTerrain.Planet.MOON);
		if (Math.abs(at.getY() - MoonRegions.MAW_FLOOR) > REACH_Y || MoonRegions.mawDistance(seed, at.getX(), at.getZ()) > REACH) {
			return null;
		}
		BlockPos maw = nearest(level, at);
		return maw != null && Math.hypot(maw.getX() - at.getX(), maw.getZ() - at.getZ()) <= REACH ? maw : null;
	}

	/** Called on the server when {@code player} blows the Bone Horn at the bottom of a Maw; {@code marker} is the middle of its floor. Wakes the Eclipse Toad. */
	public static void onHorn(ServerLevel level, BlockPos marker, ServerPlayer player) {
		level.playSound(null, marker, MoonVillageSounds.RUMBLE, SoundSource.HOSTILE, 4f, 1f);
		EclipseToads.hornBlown(level, marker, player);
	}
}
