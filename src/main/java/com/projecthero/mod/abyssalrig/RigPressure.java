package com.projecthero.mod.abyssalrig;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.abyssalrig.block.BallastValveBlock;
import com.projecthero.mod.abyssalrig.block.PressureDoorBlock;
import com.projecthero.mod.abyssalrig.block.PressureGaugeBlock;
import com.projecthero.mod.abyssalrig.block.RigBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.7 Abyssal Research Rig: the <b>pressure-door puzzle</b>. Each line ({@code channel} 0 = the airlock, 1 = the
 * reactor) has one {@link PressureGaugeBlock} whose needle is the target, some {@link BallastValveBlock}s spread through
 * the rig, and a 3 x 3 {@link PressureDoorBlock}. When every valve on the line within {@link #RADIUS} of its door reads
 * the gauge, the chambers are equalised and the door's panels vanish with a hiss. Stateless: everything is block
 * states, so nothing to clear on a world switch.
 */
public final class RigPressure {
	public static final int CHANNELS = 2;
	public static final int MAX_LEVEL = 3;
	public static final int RADIUS = 40;
	public static final int RADIUS_Y = 10;
	public static final int COLOUR = 0x46D7E8;

	/** What a line looks like right now: the gauge's target (-1 = no gauge), how many valves, how many match. */
	public record Status(int gauge, int valves, int matching, List<BlockPos> doors) {
	}

	private RigPressure() {
	}

	/** Scans round {@code pos} for {@code channel}'s gauge, valves and door panels. */
	public static Status status(ServerLevel level, BlockPos pos, int channel) {
		int gauge = -1;
		double gaugeDist = Double.MAX_VALUE;
		List<Integer> valves = new ArrayList<>();
		List<BlockPos> doors = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(pos.offset(-RADIUS, -RADIUS_Y, -RADIUS), pos.offset(RADIUS, RADIUS_Y, RADIUS))) {
			BlockState s = level.getBlockState(p);
			if (s.is(RigBlocks.VALVE) && s.getValue(BallastValveBlock.CHANNEL) == channel) {
				valves.add(s.getValue(BallastValveBlock.LEVEL));
			} else if (s.is(RigBlocks.GAUGE) && s.getValue(PressureGaugeBlock.CHANNEL) == channel) {
				double d = p.distSqr(pos);
				if (d < gaugeDist) {
					gaugeDist = d;
					gauge = s.getValue(PressureGaugeBlock.LEVEL);
				}
			} else if (s.is(RigBlocks.DOOR) && s.getValue(PressureDoorBlock.CHANNEL) == channel) {
				doors.add(p.immutable());
			}
		}
		int matching = 0;
		for (int v : valves) {
			if (v == gauge) {
				matching++;
			}
		}
		return new Status(gauge, valves.size(), matching, doors);
	}

	/** A valve was turned: report the line and open its door if it is now equalised. */
	public static void valveTurned(ServerLevel level, BlockPos pos, int channel, int newLevel, Player player) {
		Status s = status(level, pos, channel);
		player.displayClientMessage(Component.translatable("block.projecthero.rig_ballast_valve.turned", newLevel, s.matching(), s.valves())
				.withStyle(c -> c.withColor(COLOUR)), true);
		if (s.gauge() >= 0 && s.matching() == s.valves() && !s.doors().isEmpty()) {
			open(level, s.doors(), channel);
		}
	}

	/** Opens {@code channel}'s doors round {@code pos} if every valve there matches (or there is no puzzle). Returns panels opened. */
	public static int check(ServerLevel level, BlockPos pos, int channel) {
		Status s = status(level, pos, channel);
		if (s.gauge() >= 0 && s.valves() > 0 && s.matching() < s.valves()) {
			return 0;
		}
		return open(level, s.doors(), channel);
	}

	private static int open(ServerLevel level, List<BlockPos> doors, int channel) {
		if (doors.isEmpty()) {
			return 0;
		}
		double cx = 0, cy = 0, cz = 0;
		for (BlockPos d : doors) {
			level.setBlock(d, Blocks.AIR.defaultBlockState(), 3);
			level.sendParticles(ParticleTypes.CLOUD, d.getX() + 0.5, d.getY() + 0.5, d.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.02);
			level.sendParticles(ParticleTypes.BUBBLE_POP, d.getX() + 0.5, d.getY() + 0.5, d.getZ() + 0.5, 6, 0.4, 0.4, 0.4, 0.05);
			cx += d.getX();
			cy += d.getY();
			cz += d.getZ();
		}
		BlockPos mid = BlockPos.containing(cx / doors.size(), cy / doors.size(), cz / doors.size());
		level.playSound(null, mid, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.5f, 0.5f);
		level.playSound(null, mid, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.2f, 0.6f);
		Component msg = Component.translatable("projecthero.abyssal_rig.door_open." + channel).withStyle(c -> c.withColor(COLOUR).withBold(true));
		for (ServerPlayer p : level.getPlayers(p -> p.distanceToSqr(mid.getX(), mid.getY(), mid.getZ()) < 48 * 48)) {
			p.displayClientMessage(msg, false);
		}
		return doors.size();
	}
}
