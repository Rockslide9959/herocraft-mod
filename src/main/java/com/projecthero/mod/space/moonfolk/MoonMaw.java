package com.projecthero.mod.space.moonfolk;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.allmight.AllMightShockwave;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.structure.MoonMawStructure;
import com.projecthero.mod.space.village.MoonVillageSounds;
import com.projecthero.mod.space.worldgen.MoonRegions;
import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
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

	/**
	 * <b>The boss's way in.</b> Called on the server when {@code player} blows the Bone Horn at the bottom of a Maw; {@code marker} is
	 * the middle of its floor. Until the Moon Eater is built, something only turns over in its sleep. When it is: wake or spawn it
	 * here, and call {@code MoonVillages.bossBeaten(players)} when it dies.
	 */
	public static void onHorn(ServerLevel level, BlockPos marker, ServerPlayer player) {
		level.playSound(null, marker, MoonVillageSounds.RUMBLE, SoundSource.HOSTILE, 4f, 1f);
		AllMightShockwave.shake(level, player.position(), 0.6f, 60);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.TUFF.defaultBlockState()), marker.getX() + 0.5, marker.getY() + 0.2,
				marker.getZ() + 0.5, 160, 7, 0.2, 7, 0.1);
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(marker.getCenter()) < 64 * 64) {
				p.displayClientMessage(Component.translatable("message.projecthero.moon_maw.stirs").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), false);
			}
		}
	}
}
