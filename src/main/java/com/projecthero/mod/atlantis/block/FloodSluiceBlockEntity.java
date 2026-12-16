package com.projecthero.mod.atlantis.block;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.atlantis.AtlantisMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.7: the brain of a <b>flooding chamber</b> (one per air room that is a trap). Its room is a box of offsets from the
 * sluice ({@code Min}/{@code Max}). A survival player stepping on a {@link FloodTriggerBlock} tile in the room starts it:
 * <ol>
 * <li>every door in the room slams shut (iron doors can't be opened by hand),</li>
 * <li>the sea pours in, one layer of the room's air every {@link #LAYER_TICKS} ticks from the floor up,</li>
 * <li>full, it holds {@link #HOLD_TICKS} ticks (about 13 s of breath at most, counting the rise),</li>
 * <li>then it drains (only the cells it flooded go back to air), the doors open, and it rests {@link #REST_TICKS}.</li>
 * </ol>
 * The flooded cells are saved, so an unloaded or reloaded trap still drains what it filled.
 */
public class FloodSluiceBlockEntity extends BlockEntity {
	public static final int LAYER_TICKS = 12;
	public static final int HOLD_TICKS = 100;
	public static final int REST_TICKS = 400;

	public enum Stage { IDLE, RISING, HOLDING, RESTING }

	private BlockPos min = new BlockPos(-2, -4, -2);
	private BlockPos max = new BlockPos(2, -1, 2);
	private Stage stage = Stage.IDLE;
	private int timer;
	private int layer;
	private final List<BlockPos> flooded = new ArrayList<>();

	public FloodSluiceBlockEntity(BlockPos pos, BlockState state) {
		super(AtlantisBlocks.FLOOD_SLUICE_BE, pos, state);
	}

	/** Sets the room as offsets from the sluice (inclusive). */
	public void setRoom(BlockPos min, BlockPos max) {
		this.min = new BlockPos(Math.min(min.getX(), max.getX()), Math.min(min.getY(), max.getY()), Math.min(min.getZ(), max.getZ()));
		this.max = new BlockPos(Math.max(min.getX(), max.getX()), Math.max(min.getY(), max.getY()), Math.max(min.getZ(), max.getZ()));
		setChanged();
	}

	public Stage stage() {
		return stage;
	}

	public int floodedCount() {
		return flooded.size();
	}

	/** The room in world coordinates. */
	public AABB room() {
		BlockPos a = worldPosition.offset(min);
		BlockPos b = worldPosition.offset(max);
		return new AABB(a.getX(), a.getY(), a.getZ(), b.getX() + 1, b.getY() + 1, b.getZ() + 1);
	}

	public boolean contains(BlockPos p) {
		BlockPos a = worldPosition.offset(min);
		BlockPos b = worldPosition.offset(max);
		return p.getX() >= a.getX() && p.getX() <= b.getX() && p.getY() >= a.getY() && p.getY() <= b.getY() && p.getZ() >= a.getZ() && p.getZ() <= b.getZ();
	}

	/** Springs the trap (a no-op unless idle). Returns whether it started. */
	public boolean trigger(ServerLevel level) {
		if (stage != Stage.IDLE) {
			return false;
		}
		stage = Stage.RISING;
		timer = 0;
		layer = 0;
		setDoors(level, false);
		level.playSound(null, worldPosition, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.6f, 0.6f);
		level.playSound(null, worldPosition, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, SoundSource.BLOCKS, 2.0f, 0.6f);
		for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, room().inflate(1))) {
			p.displayClientMessage(Component.translatable("projecthero.atlantis.flood.sprung").withStyle(c -> c.withColor(AtlantisMod.COLOUR).withBold(true)), true);
		}
		setChanged();
		return true;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, FloodSluiceBlockEntity be) {
		if (level instanceof ServerLevel server) {
			be.tick(server);
		}
	}

	/** One server tick (test seam too). */
	public void tick(ServerLevel level) {
		switch (stage) {
			case IDLE -> {
			}
			case RISING -> {
				if (++timer % LAYER_TICKS == 0) {
					int y = worldPosition.getY() + min.getY() + layer;
					floodLayer(level, y);
					layer++;
					if (worldPosition.getY() + min.getY() + layer > worldPosition.getY() + max.getY()) {
						stage = Stage.HOLDING;
						timer = 0;
					}
					setChanged();
				}
			}
			case HOLDING -> {
				if (++timer >= HOLD_TICKS) {
					drain(level);
				}
			}
			case RESTING -> {
				if (++timer >= REST_TICKS) {
					stage = Stage.IDLE;
					timer = 0;
					setChanged();
				}
			}
		}
	}

	private void floodLayer(ServerLevel level, int y) {
		BlockPos a = worldPosition.offset(min);
		BlockPos b = worldPosition.offset(max);
		for (int x = a.getX(); x <= b.getX(); x++) {
			for (int z = a.getZ(); z <= b.getZ(); z++) {
				BlockPos p = new BlockPos(x, y, z);
				if (level.getBlockState(p).isAir()) {
					level.setBlock(p, Blocks.WATER.defaultBlockState(), 2 | 16);
					flooded.add(p);
					if (level.random.nextInt(3) == 0) {
						level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, x + 0.5, y + 0.2, z + 0.5, 2, 0.2, 0.1, 0.2, 0.02);
					}
				}
			}
		}
		level.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.2f, 0.6f + layer * 0.08f);
	}

	/** Pumps the room dry again (top first), opens the doors, rests. Test seam too. */
	public void drain(ServerLevel level) {
		flooded.sort((p, q) -> Integer.compare(q.getY(), p.getY()));
		for (BlockPos p : flooded) {
			if (level.getBlockState(p).is(Blocks.WATER) && level.getFluidState(p).isSource()) {
				level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
			}
		}
		flooded.clear();
		setDoors(level, true);
		level.playSound(null, worldPosition, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.4f, 0.6f);
		level.playSound(null, worldPosition, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.4f, 0.7f);
		stage = Stage.RESTING;
		timer = 0;
		setChanged();
	}

	/** Opens or shuts every door in (or in the wall around) the room. */
	private void setDoors(ServerLevel level, boolean open) {
		BlockPos a = worldPosition.offset(min).offset(-1, -1, -1);
		BlockPos b = worldPosition.offset(max).offset(1, 1, 1);
		for (BlockPos p : BlockPos.betweenClosed(a, b)) {
			BlockState s = level.getBlockState(p);
			if (s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER && s.getValue(DoorBlock.OPEN) != open) {
				level.setBlock(p, s.setValue(DoorBlock.OPEN, open), 2 | 8);
				BlockState top = level.getBlockState(p.above());
				if (top.getBlock() instanceof DoorBlock) {
					level.setBlock(p.above(), top.setValue(DoorBlock.OPEN, open), 2 | 8);
				}
			}
		}
	}

	/** Is the sea in the room right now (any cell it flooded still water)? */
	public boolean wet(ServerLevel level) {
		for (BlockPos p : flooded) {
			if (level.getFluidState(p).is(Fluids.WATER)) {
				return true;
			}
		}
		return false;
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putLong("Min", min.asLong());
		tag.putLong("Max", max.asLong());
		tag.putString("Stage", stage.name());
		tag.putInt("Timer", timer);
		tag.putInt("Layer", layer);
		long[] cells = new long[flooded.size()];
		for (int i = 0; i < cells.length; i++) {
			cells[i] = flooded.get(i).asLong();
		}
		tag.putLongArray("Flooded", cells);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		if (tag.contains("Min")) {
			min = BlockPos.of(tag.getLong("Min"));
			max = BlockPos.of(tag.getLong("Max"));
		}
		try {
			stage = Stage.valueOf(tag.getString("Stage"));
		} catch (IllegalArgumentException e) {
			stage = Stage.IDLE;
		}
		timer = tag.getInt("Timer");
		layer = tag.getInt("Layer");
		flooded.clear();
		for (long l : tag.getLongArray("Flooded")) {
			flooded.add(BlockPos.of(l));
		}
	}
}
