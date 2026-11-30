package com.projecthero.mod.space.ares;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.block.SpaceMarkerBlock;
import com.projecthero.mod.space.mob.SpaceMobs;
import com.projecthero.mod.space.mob.SpacePirateEntity;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.17.7 space phase 3: where the Ares Colossus (and the Pirate Outpost's guards) come from.
 *
 * <ul>
 *   <li><b>The arena marker</b> (phase 2's {@code projecthero:ares_colossus_marker}, in the sealed chamber on the dais at the centre
 *       of the Martian Ruins arena). When a player first comes within 40 blocks, {@link SpaceMarkerBlock#onPlayerNear} calls
 *       {@link #openChamber}: the chamber's stone and red glass (r {@link #CHAMBER_RADIUS}, marker Y .. +6) crumbles and a dormant
 *       Colossus kneels on the marker spot, its home there; the marker is then woken (fires once). The Colossus itself wakes when a
 *       player comes within its own arena radius (30).</li>
 *   <li><b>The Pirate Outpost's spawner room</b> ({@code pirate_spawner_marker}): a guard crew of {@link #OUTPOST_GUARDS} Space
 *       Pirates launches from the pedestal, once.</li>
 *   <li><b>{@code /phares summon}</b> (op): a dormant Colossus at your feet, home there -- walk off and back in to wake it.
 *       {@code /phares summon awake} wakes it at once; {@code /phares reset} puts every Colossus within 96 blocks back to sleep.
 *       The spawn egg makes a dormant one too.</li>
 * </ul>
 */
public final class AresArena {
	public static final int CHAMBER_RADIUS = 6;
	public static final int OUTPOST_GUARDS = 4;

	private AresArena() {
	}

	public static void initialize() {
		SpaceMarkerBlock.onPlayerNear(SpaceMarkerBlock.Kind.ARES_COLOSSUS, (level, pos, player) -> {
			openChamber(level, pos);
			SpaceMarkerBlock.wake(level, pos);
		});
		SpaceMarkerBlock.onPlayerNear(SpaceMarkerBlock.Kind.PIRATE_SPAWNER, (level, pos, player) -> {
			guardCrew(level, pos, player);
			SpaceMarkerBlock.wake(level, pos);
		});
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

	/** Is this one of the sealed chamber's blocks (polished Martian rock, Martian rock bricks, red glass)? */
	static boolean chamberBlock(BlockState s) {
		return s.is(Blocks.RED_STAINED_GLASS) || s.is(Blocks.RED_STAINED_GLASS_PANE)
				|| (SpaceBlocks.POLISHED_MARTIAN_ROCK != null && s.is(SpaceBlocks.POLISHED_MARTIAN_ROCK))
				|| (SpaceBlocks.MARTIAN_ROCK_BRICKS != null && s.is(SpaceBlocks.MARTIAN_ROCK_BRICKS));
	}

	/** Breaks the sealed chamber round the marker and raises the dormant Colossus on the marker spot. */
	public static AresColossusEntity openChamber(ServerLevel level, BlockPos marker) {
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		int broken = 0;
		for (int dy = 0; dy <= 6; dy++) {
			for (int dx = -CHAMBER_RADIUS; dx <= CHAMBER_RADIUS; dx++) {
				for (int dz = -CHAMBER_RADIUS; dz <= CHAMBER_RADIUS; dz++) {
					if (dx * dx + dz * dz > CHAMBER_RADIUS * CHAMBER_RADIUS) {
						continue;
					}
					m.set(marker.getX() + dx, marker.getY() + dy, marker.getZ() + dz);
					BlockState s = level.getBlockState(m);
					if (chamberBlock(s)) {
						if (level.random.nextInt(4) == 0) {
							level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), m.getX() + 0.5, m.getY() + 0.5, m.getZ() + 0.5, 4, 0.3, 0.3, 0.3,
									0.05);
						}
						level.setBlock(m, Blocks.AIR.defaultBlockState(), 3);
						broken++;
					}
				}
			}
		}
		AresColossusEntity e = raise(level, marker, level.random.nextFloat() * 360f);
		ProjectHeroMod.LOGGER.info("[ProjectHero] Ares Colossus raised at {} ({} chamber blocks broken)", marker, broken);
		return e;
	}

	/** The outpost's guards: a crew of Space Pirates round the spawner pedestal, already hunting whoever came near. */
	public static int guardCrew(ServerLevel level, BlockPos marker, ServerPlayer player) {
		int n = 0;
		for (int i = 0; i < OUTPOST_GUARDS; i++) {
			SpacePirateEntity p = SpaceMobs.SPACE_PIRATE.create(level);
			if (p == null) {
				continue;
			}
			double a = Math.PI * 2 * i / OUTPOST_GUARDS;
			p.moveTo(marker.getX() + 0.5 + Math.cos(a) * 2, marker.getY() + 1.5, marker.getZ() + 0.5 + Math.sin(a) * 2, level.random.nextFloat() * 360f, 0f);
			p.finalizeSpawn(level, level.getCurrentDifficultyAt(marker), MobSpawnType.STRUCTURE, null);
			p.setPersistenceRequired();
			if (player != null && !player.isCreative() && !player.isSpectator()) {
				p.setTarget(player);
			}
			level.addFreshEntity(p);
			n++;
		}
		return n;
	}
}
