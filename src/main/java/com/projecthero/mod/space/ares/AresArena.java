package com.projecthero.mod.space.ares;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceSpawnRules;
import com.projecthero.mod.space.mob.SpaceMobs;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * v0.17.7 space phase 3: where the Ares Colossus comes from.
 *
 * <ul>
 *   <li><b>The arena marker.</b> Phase 2's Martian Ruins boss arena places the block {@value #MARKER_ID} on the centre of its dais.
 *       Every {@link SpaceSpawnRules#INTERVAL} ticks, per player on Mars, the loaded chunks within {@link #SCAN_CHUNKS} of the
 *       player are checked for it -- cheaply: a chunk section's palette says whether the marker can be in it at all, and only a
 *       section that has one is searched. A found marker becomes the dais's centre stone ({@code polished_martian_rock}) and a
 *       dormant Colossus kneels on it ({@link #raise}), so each arena raises exactly one. The marker is looked up by id at run
 *       time, so this works the moment phase 2's block exists and does nothing before.</li>
 *   <li><b>{@code /phares summon}</b> (op): a dormant Colossus at your feet, home there -- walk away and back to wake it.
 *       {@code /phares summon awake} wakes it at once; {@code /phares reset} puts every Colossus nearby back to sleep. The spawn egg
 *       makes a dormant one too.</li>
 * </ul>
 */
public final class AresArena {
	public static final String MARKER_ID = "projecthero:ares_colossus_marker";
	public static final int SCAN_CHUNKS = 4;

	private AresArena() {
	}

	public static void initialize() {
		SpaceSpawnRules.register(SpaceDimensions.MARS, AresArena::scan);
		CommandRegistrationCallback.EVENT.register((dispatcher, ctx, env) -> dispatcher.register(Commands.literal("phares")
				.requires(s -> s.hasPermission(2))
				.then(Commands.literal("summon")
						.executes(c -> summon(c.getSource().getPlayerOrException(), false))
						.then(Commands.literal("awake").executes(c -> summon(c.getSource().getPlayerOrException(), true))))
				.then(Commands.literal("reset").executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					int n = 0;
					for (AresColossusEntity e : p.serverLevel().getEntitiesOfClass(AresColossusEntity.class, p.getBoundingBox().inflate(96))) {
						e.resetToSleep(p.serverLevel());
						n++;
					}
					int fn = n;
					c.getSource().sendSuccess(() -> Component.literal("Reset " + fn + " Ares Colossus"), true);
					return n;
				}))));
	}

	/** The marker block, or null until phase 2 registers it. */
	public static Block marker() {
		return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(MARKER_ID)).filter(b -> b != Blocks.AIR).orElse(null);
	}

	private static int summon(ServerPlayer p, boolean awake) {
		AresColossusEntity e = raise(p.serverLevel(), p.blockPosition(), p.getYRot());
		if (e == null) {
			return 0;
		}
		if (awake) {
			e.wake();
		}
		return 1;
	}

	/** A dormant Colossus kneeling at {@code pos} (its home). */
	public static AresColossusEntity raise(ServerLevel level, BlockPos pos, float yaw) {
		AresColossusEntity e = SpaceMobs.ARES_COLOSSUS.create(level);
		if (e == null) {
			return null;
		}
		e.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0f);
		e.setYHeadRot(yaw);
		e.setYBodyRot(yaw);
		e.setHome(pos);
		e.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
		level.addFreshEntity(e);
		return e;
	}

	/** The Mars rule: raise a Colossus on any arena marker in the loaded chunks round the player. */
	static void scan(ServerLevel level, ServerPlayer p) {
		Block marker = marker();
		if (marker == null) {
			return;
		}
		int pcx = SectionPos.blockToSectionCoord(p.getBlockX()), pcz = SectionPos.blockToSectionCoord(p.getBlockZ());
		for (int dx = -SCAN_CHUNKS; dx <= SCAN_CHUNKS; dx++) {
			for (int dz = -SCAN_CHUNKS; dz <= SCAN_CHUNKS; dz++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(pcx + dx, pcz + dz);
				if (chunk != null) {
					BlockPos at = find(chunk, marker);
					if (at != null) {
						level.setBlock(at, SpaceBlocks.POLISHED_MARTIAN_ROCK != null ? SpaceBlocks.POLISHED_MARTIAN_ROCK.defaultBlockState()
								: Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState(), 3);
						AresColossusEntity e = raise(level, at.above(), level.random.nextFloat() * 360f);
						ProjectHeroMod.LOGGER.info("[ProjectHero] Ares Colossus raised at {} ({})", at, e != null);
					}
				}
			}
		}
	}

	/** The first marker in this chunk, or null. Sections whose palette can't hold it are skipped without a block scan. */
	static BlockPos find(LevelChunk chunk, Block marker) {
		LevelChunkSection[] sections = chunk.getSections();
		for (int i = 0; i < sections.length; i++) {
			LevelChunkSection s = sections[i];
			if (s == null || s.hasOnlyAir() || !s.maybeHas(st -> st.is(marker))) {
				continue;
			}
			int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
			for (int y = 0; y < 16; y++) {
				for (int z = 0; z < 16; z++) {
					for (int x = 0; x < 16; x++) {
						if (s.getBlockState(x, y, z).is(marker)) {
							return new BlockPos(chunk.getPos().getMinBlockX() + x, baseY + y, chunk.getPos().getMinBlockZ() + z);
						}
					}
				}
			}
		}
		return null;
	}
}
