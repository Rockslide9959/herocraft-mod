package com.projecthero.mod.prison.worldgen;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.prison.PrisonBlocks;
import com.projecthero.mod.prison.block.ContainmentRelayBlock;
import com.projecthero.mod.prison.block.PowerBreakerBlock;
import com.projecthero.mod.prison.block.SecurityGateBlock;
import com.projecthero.mod.prison.boss.PrisonBoss;
import com.projecthero.mod.prison.mob.PrisonMob;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * v0.18.7 Supervillain Prison: what {@link PrisonBuilder} draws on (the same discipline as the hideouts'
 * {@code HideoutCanvas}, kept separate so the prison never touches hideout / alarm code). Local coordinates: {@code (0, 0,
 * 0)} is the origin, {@code y = 0} the first air layer above the ground floor ({@code y = -1}), the main gate faces local
 * north ({@code -z}). Every write is rotated into the world and clipped to the chunk being generated; mobs are only spawned
 * by the chunk that holds their feet, and block entities are wired by the chunk that holds the block.
 */
public final class PrisonCanvas {
	public final ServerLevelAccessor level;
	public final BoundingBox clip;
	public final BlockPos origin;
	public final Rotation rot;
	public final long seed;

	public PrisonCanvas(ServerLevelAccessor level, BoundingBox clip, BlockPos origin, Rotation rot, long seed) {
		this.level = level;
		this.clip = clip;
		this.origin = origin;
		this.rot = rot;
		this.seed = seed;
	}

	/** Local -> world. */
	public BlockPos at(int x, int y, int z) {
		int wx;
		int wz;
		switch (rot) {
			case CLOCKWISE_90 -> {
				wx = -z;
				wz = x;
			}
			case CLOCKWISE_180 -> {
				wx = -x;
				wz = -z;
			}
			case COUNTERCLOCKWISE_90 -> {
				wx = z;
				wz = -x;
			}
			default -> {
				wx = x;
				wz = z;
			}
		}
		return origin.offset(wx, y, wz);
	}

	/** A local horizontal direction -> world. */
	public Direction dir(Direction local) {
		return rot.rotate(local);
	}

	/** A stable 0..1 value per (x, z, salt), the same in every chunk. */
	public double noise(int x, int z, int salt) {
		long h = seed ^ (x * 73856093L) ^ (z * 19349663L) ^ (salt * 83492791L);
		h = (h ^ (h >>> 33)) * 0xff51afd7ed558ccdL;
		h = (h ^ (h >>> 33)) * 0xc4ceb9fe1a85ec53L;
		return ((h ^ (h >>> 33)) >>> 11) / (double) (1L << 53);
	}

	public double noise(int x, int y, int z, int salt) {
		return noise(x * 31 + y * 7919, z, salt);
	}

	public boolean inClip(int x, int y, int z) {
		return clip.isInside(at(x, y, z));
	}

	public BlockState get(int x, int y, int z) {
		BlockPos p = at(x, y, z);
		if (!clip.isInside(p)) {
			return Blocks.AIR.defaultBlockState();
		}
		return level.getBlockState(p);
	}

	/** Sets a block (local state, rotated into the world) if it falls in this chunk. */
	public void set(int x, int y, int z, BlockState state) {
		BlockPos p = at(x, y, z);
		if (clip.isInside(p)) {
			level.setBlock(p, state.rotate(rot), 2);
		}
	}

	public void set(int x, int y, int z, Block block) {
		set(x, y, z, block.defaultBlockState());
	}

	public void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
			for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
				for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
					set(x, y, z, state);
				}
			}
		}
	}

	public void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
		fill(x0, y0, z0, x1, y1, z1, block.defaultBlockState());
	}

	/** Fills with a per-block choice ({@code pick} returns null to skip). */
	public void fill(int x0, int y0, int z0, int x1, int y1, int z1, Pick pick) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
			for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
				for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
					BlockState s = pick.at(x, y, z);
					if (s != null) {
						set(x, y, z, s);
					}
				}
			}
		}
	}

	/** A per-block palette choice. */
	@FunctionalInterface
	public interface Pick {
		BlockState at(int x, int y, int z);
	}

	public void air(int x0, int y0, int z0, int x1, int y1, int z1) {
		fill(x0, y0, z0, x1, y1, z1, Blocks.AIR.defaultBlockState());
	}

	/** The four vertical walls of a box (no floor or ceiling). */
	public void walls(int x0, int y0, int z0, int x1, int y1, int z1, Pick pick) {
		fill(x0, y0, z0, x1, y1, z0, pick);
		fill(x0, y0, z1, x1, y1, z1, pick);
		fill(x0, y0, z0, x0, y1, z1, pick);
		fill(x1, y0, z0, x1, y1, z1, pick);
	}

	/** A hollow room: shell walls / floor / ceiling, air inside. */
	public void room(int x0, int y0, int z0, int x1, int y1, int z1, Pick shell) {
		fill(x0, y0, z0, x1, y1, z1, shell);
		air(x0 + 1, y0 + 1, z0 + 1, x1 - 1, y1 - 1, z1 - 1);
	}

	/**
	 * Solid footing under the local column {@code (x, z)} from {@code y} down to the first solid block (at most
	 * {@code depth}); water counts as empty, so in the sea this raises an island.
	 */
	public void footing(int x, int y, int z, int depth, Pick pick) {
		for (int d = 0; d < depth; d++) {
			BlockPos p = at(x, y - d, z);
			if (!clip.isInside(p)) {
				return;
			}
			BlockState here = level.getBlockState(p);
			if (!here.isAir() && level.getFluidState(p).isEmpty() && !here.canBeReplaced()) {
				return;
			}
			level.setBlock(p, pick.at(x, y - d, z), 2);
		}
	}

	/** A door (both halves) facing local {@code facing}. */
	public void door(int x, int y, int z, Block door, Direction facing, boolean open) {
		BlockState lower = door.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER)
				.setValue(DoorBlock.OPEN, open);
		set(x, y, z, lower);
		set(x, y + 1, z, lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
	}

	/** A bed whose foot is at local {@code (x, y, z)} and head one block along {@code facing}. */
	public void bed(int x, int y, int z, Block bed, Direction facing) {
		BlockState foot = bed.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, facing)
				.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT);
		set(x, y, z, foot);
		set(x + facing.getStepX(), y, z + facing.getStepZ(), foot.setValue(net.minecraft.world.level.block.BedBlock.PART,
				net.minecraft.world.level.block.state.properties.BedPart.HEAD));
	}

	/** A barrel / chest with a loot table. */
	public void container(int x, int y, int z, BlockState state, ResourceKey<LootTable> table) {
		BlockPos p = at(x, y, z);
		if (!clip.isInside(p)) {
			return;
		}
		level.setBlock(p, state.rotate(rot), 2);
		if (level.getBlockEntity(p) instanceof RandomizableContainerBlockEntity c) {
			c.setLootTable(table, seed ^ p.asLong());
		}
	}

	public static ResourceKey<LootTable> table(String path) {
		return ResourceKey.create(Registries.LOOT_TABLE, com.projecthero.mod.ProjectHeroMod.id(path));
	}

	// ---------------------------------------------------------------- prison pieces

	/** Fills the local box with Security Gate panels of {@code lock}. */
	public void gate(int x0, int y0, int z0, int x1, int y1, int z1, SecurityGateBlock.Lock lock) {
		fill(x0, y0, z0, x1, y1, z1, PrisonBlocks.GATE.defaultBlockState().setValue(SecurityGateBlock.LOCK, lock));
	}

	/** A Breaker Panel facing local {@code facing}, wired to the relay at local {@code relay}. */
	public void breaker(int x, int y, int z, Direction facing, BlockPos relayLocal) {
		set(x, y, z, PrisonBlocks.BREAKER.defaultBlockState().setValue(PowerBreakerBlock.FACING, facing));
		BlockPos p = at(x, y, z);
		if (clip.isInside(p) && level.getBlockEntity(p) instanceof PowerBreakerBlock.Entity e) {
			e.setRelay(at(relayLocal.getX(), relayLocal.getY(), relayLocal.getZ()));
		}
	}

	/** The Containment Relay facing local {@code facing}: counts {@code breakersLocal}, opens the gate at {@code gateLocal}. */
	public void relay(int x, int y, int z, Direction facing, List<BlockPos> breakersLocal, BlockPos gateLocal) {
		set(x, y, z, PrisonBlocks.RELAY.defaultBlockState().setValue(ContainmentRelayBlock.FACING, facing));
		BlockPos p = at(x, y, z);
		if (clip.isInside(p) && level.getBlockEntity(p) instanceof ContainmentRelayBlock.Entity e) {
			List<BlockPos> world = new ArrayList<>();
			for (BlockPos b : breakersLocal) {
				world.add(at(b.getX(), b.getY(), b.getZ()));
			}
			e.wire(world, at(gateLocal.getX(), gateLocal.getY(), gateLocal.getZ()));
		}
	}

	/** World yaw for a mob facing local {@code facing}. */
	public float yaw(Direction localFacing) {
		return dir(localFacing).toYRot();
	}

	/** An inmate / guard of {@code kind} at local feet {@code (x, y, z)}, spawned only by the chunk that holds it. */
	public PrisonMob mob(EntityType<PrisonMob> type, PrisonMob.Kind kind, int x, int y, int z, Direction facing, int leash) {
		return mob(type, kind, x, y, z, facing, leash, false);
	}

	/** As above; {@code puppet} = already under Mesmera's control. */
	public PrisonMob mob(EntityType<PrisonMob> type, PrisonMob.Kind kind, int x, int y, int z, Direction facing, int leash, boolean puppet) {
		BlockPos p = at(x, y, z);
		if (!clip.isInside(p)) {
			return null;
		}
		ServerLevel server = level.getLevel();
		PrisonMob mob = type.create(server);
		if (mob == null) {
			return null;
		}
		float yaw = yaw(facing);
		mob.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0f);
		mob.setYHeadRot(yaw);
		mob.setYBodyRot(yaw);
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null);
		mob.setKind(kind);
		if (puppet) {
			mob.setPuppet(true);
		}
		mob.setPersistenceRequired();
		mob.restrictTo(p, leash);
		level.addFreshEntityWithPassengers(mob);
		return mob;
	}

	/** A boss at local feet {@code (x, y, z)} whose home is that spot, spawned only by the chunk that holds it. */
	public <T extends PrisonBoss> T boss(EntityType<T> type, int x, int y, int z, Direction facing) {
		return boss(type, x, y, z, facing, m -> {
		});
	}

	/**
	 * As {@link #boss(EntityType, int, int, int, Direction)}, with {@code setup} run before the boss is added (in worldgen
	 * the entity is saved into the chunk the moment it is added, so later changes would be lost).
	 */
	public <T extends PrisonBoss> T boss(EntityType<T> type, int x, int y, int z, Direction facing, java.util.function.Consumer<T> setup) {
		BlockPos p = at(x, y, z);
		if (!clip.isInside(p)) {
			return null;
		}
		ServerLevel server = level.getLevel();
		T mob = type.create(server);
		if (mob == null) {
			return null;
		}
		float yaw = yaw(facing);
		mob.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0f);
		mob.setYHeadRot(yaw);
		mob.setYBodyRot(yaw);
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null);
		mob.setHome(p);
		mob.setPersistenceRequired();
		mob.restrictTo(p, 18);
		setup.accept(mob);
		level.addFreshEntityWithPassengers(mob);
		return mob;
	}
}
