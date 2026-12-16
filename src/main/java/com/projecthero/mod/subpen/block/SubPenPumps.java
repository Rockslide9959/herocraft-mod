package com.projecthero.mod.subpen.block;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * v0.18.7: the Sunken Submarine Pen's pump puzzle. Static helpers only (no state: a running pump is a block state
 * with a scheduled tick).
 * <ul>
 * <li>{@link #tryStart}: refuses (and says how many valves are open) until every valve on the pump's line within
 * {@link #VALVE_RADIUS} is open -- the pen pump needs <i>every</i> valve, the barracks pump only the barracks ones.</li>
 * <li>{@link #step}: one layer of water drained -- every water block (sources, flowing, kelp, seagrass, waterlogged
 * blocks) connected to an intake of its line, within {@link #DRAIN_RADIUS} of it, is found by a capped flood fill and
 * the top layer of it removed. Empty = the pump stops; the pen pump then opens every bulkhead within
 * {@link #BULKHEAD_RADIUS}.</li>
 * </ul>
 */
public final class SubPenPumps {
	public static final int VALVE_RADIUS = 48;
	public static final int INTAKE_RADIUS = 36;
	public static final int DRAIN_RADIUS = 34;
	public static final int DRAIN_DY = 18;
	public static final int FILL_CAP = 24000;
	public static final int STEP_TICKS = 6;
	public static final int BULKHEAD_RADIUS = 44;

	private SubPenPumps() {
	}

	/** Every valve within reach of {@code pos} whose line counts for {@code line} (pen = all of them). */
	public static List<BlockPos> valves(ServerLevel level, BlockPos pos, PumpLine line) {
		return find(level, pos, VALVE_RADIUS, 16, s -> s.is(SubPenBlocks.VALVE) && (line == PumpLine.PEN || s.getValue(PumpLine.PROPERTY) == line));
	}

	/** {open, total} valves for a pump of {@code line} near {@code pos}. */
	public static int[] valveCount(ServerLevel level, BlockPos pos, PumpLine line) {
		List<BlockPos> all = valves(level, pos, line);
		int open = 0;
		for (BlockPos v : all) {
			if (level.getBlockState(v).getValue(ValveBlock.OPEN)) {
				open++;
			}
		}
		return new int[] { open, all.size() };
	}

	public static List<BlockPos> intakes(ServerLevel level, BlockPos pos, PumpLine line) {
		return find(level, pos, INTAKE_RADIUS, 12, s -> s.is(SubPenBlocks.INTAKE) && s.getValue(PumpLine.PROPERTY) == line);
	}

	private static List<BlockPos> find(ServerLevel level, BlockPos pos, int r, int dy, java.util.function.Predicate<BlockState> what) {
		List<BlockPos> out = new ArrayList<>();
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int x = -r; x <= r; x++) {
			for (int z = -r; z <= r; z++) {
				for (int y = -dy; y <= dy; y++) {
					m.set(pos.getX() + x, pos.getY() + y, pos.getZ() + z);
					if (what.test(level.getBlockState(m))) {
						out.add(m.immutable());
					}
				}
			}
		}
		return out;
	}

	/** A pump was used. Returns the message for the player (null = nothing to say). */
	public static Component tryStart(ServerLevel level, BlockPos pos, BlockState state) {
		PumpLine line = state.getValue(PumpLine.PROPERTY);
		Component name = Component.translatable("projecthero.sub_pen.line." + line.getSerializedName());
		switch (state.getValue(PumpBlock.PHASE)) {
			case 1 -> {
				return Component.translatable("block.projecthero.sub_pen_pump.running", name);
			}
			case 2 -> {
				return Component.translatable("block.projecthero.sub_pen_pump.done", name);
			}
			default -> {
			}
		}
		int[] n = valveCount(level, pos, line);
		if (n[0] < n[1]) {
			level.playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.0f, 0.5f);
			return Component.translatable("block.projecthero.sub_pen_pump.no_pressure", name, n[0], n[1]);
		}
		start(level, pos, state);
		return Component.translatable("block.projecthero.sub_pen_pump.started", name);
	}

	/** Starts the pump at {@code pos} regardless of its valves (tests, the harness). */
	public static void start(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state.setValue(PumpBlock.PHASE, 1), 3);
		level.scheduleTick(pos, state.getBlock(), STEP_TICKS);
		level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1.4f, 0.5f);
		level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0f, 0.6f);
		Component msg = Component.translatable("projecthero.sub_pen.pump_started." + state.getValue(PumpLine.PROPERTY).getSerializedName())
				.withStyle(ChatFormatting.AQUA);
		for (ServerPlayer p : level.getPlayers(p -> p.distanceToSqr(pos.getX(), pos.getY(), pos.getZ()) < 64 * 64)) {
			p.displayClientMessage(msg, false);
		}
	}

	/** One pump stroke. Returns how many water blocks were removed. */
	public static int step(ServerLevel level, BlockPos pos, BlockState state) {
		PumpLine line = state.getValue(PumpLine.PROPERTY);
		List<BlockPos> region = waterRegion(level, intakes(level, pos, line));
		if (region.isEmpty()) {
			finish(level, pos, state);
			return 0;
		}
		int top = Integer.MIN_VALUE;
		for (BlockPos p : region) {
			top = Math.max(top, p.getY());
		}
		int n = 0;
		for (BlockPos p : region) {
			if (p.getY() == top) {
				drain(level, p);
				n++;
			}
		}
		level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, SoundSource.BLOCKS, 0.9f, 0.6f);
		if (level.random.nextInt(3) == 0) {
			level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.5f, 0.4f);
		}
		level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 3, 0.2, 0.1, 0.2, 0.02);
		level.scheduleTick(pos, state.getBlock(), STEP_TICKS);
		return n;
	}

	private static void drain(ServerLevel level, BlockPos p) {
		BlockState s = level.getBlockState(p);
		if (s.hasProperty(BlockStateProperties.WATERLOGGED)) {
			level.setBlock(p, s.setValue(BlockStateProperties.WATERLOGGED, false), 2);
		} else {
			level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
		}
		if (level.random.nextInt(14) == 0) {
			level.sendParticles(ParticleTypes.SPLASH, p.getX() + 0.5, p.getY() + 0.2, p.getZ() + 0.5, 4, 0.3, 0.0, 0.3, 0.0);
		}
	}

	private static void finish(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state.setValue(PumpBlock.PHASE, 2), 3);
		level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.2f, 0.7f);
		PumpLine line = state.getValue(PumpLine.PROPERTY);
		int opened = line == PumpLine.PEN ? openBulkheads(level, pos) : 0;
		Component msg = Component.translatable("projecthero.sub_pen.drained." + line.getSerializedName()).withStyle(ChatFormatting.AQUA);
		for (ServerPlayer p : level.getPlayers(p -> p.distanceToSqr(pos.getX(), pos.getY(), pos.getZ()) < 80 * 80)) {
			p.displayClientMessage(msg, false);
			if (opened > 0) {
				p.displayClientMessage(Component.translatable("projecthero.sub_pen.bulkhead_open").withStyle(ChatFormatting.GOLD), true);
			}
		}
	}

	/** Every bulkhead within {@link #BULKHEAD_RADIUS} of {@code pos} swings open (turns to air). Returns how many blocks. */
	public static int openBulkheads(ServerLevel level, BlockPos pos) {
		List<BlockPos> list = find(level, pos, BULKHEAD_RADIUS, 16, s -> s.is(SubPenBlocks.BULKHEAD));
		for (BlockPos b : list) {
			level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
			level.sendParticles(ParticleTypes.CLOUD, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.03);
		}
		if (!list.isEmpty()) {
			BlockPos b = list.get(0);
			level.playSound(null, b, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 3.0f, 0.4f);
			level.playSound(null, b, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 2.0f, 0.4f);
		}
		return list.size();
	}

	/** Water counts as anything holding water (source, flowing, kelp, seagrass, bubble columns, waterlogged blocks). */
	public static boolean isWater(BlockState s) {
		return s.getFluidState().is(FluidTags.WATER);
	}

	/** Every water block connected to one of {@code intakes} (6-way, capped, within the drain box of its intake). */
	public static List<BlockPos> waterRegion(ServerLevel level, List<BlockPos> intakes) {
		List<BlockPos> out = new ArrayList<>();
		Set<Long> seen = new HashSet<>();
		for (BlockPos intake : intakes) {
			ArrayDeque<BlockPos> queue = new ArrayDeque<>();
			for (Direction d : Direction.values()) {
				queue.add(intake.relative(d));
			}
			while (!queue.isEmpty() && out.size() < FILL_CAP) {
				BlockPos p = queue.poll();
				if (Math.abs(p.getX() - intake.getX()) > DRAIN_RADIUS || Math.abs(p.getZ() - intake.getZ()) > DRAIN_RADIUS
						|| Math.abs(p.getY() - intake.getY()) > DRAIN_DY || !seen.add(p.asLong())) {
					continue;
				}
				if (!level.isLoaded(p) || !isWater(level.getBlockState(p))) {
					continue;
				}
				out.add(p);
				for (Direction d : Direction.values()) {
					queue.add(p.relative(d));
				}
			}
		}
		return out;
	}
}
