package com.projecthero.mod.abyssalrig.block;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7 Abyssal Research Rig: a <b>Loose Hull Panel</b> -- looks like the rig's plating with a rust-streaked seam.
 * Right-click and it (and every panel touching it, up to {@link #MAX}) swings away, revealing Doctor Benthos's secret
 * lab. Unbreakable otherwise, so the lab is found, not dug into.
 */
public class SecretHatchBlock extends Block {
	public static final MapCodec<SecretHatchBlock> CODEC = simpleCodec(SecretHatchBlock::new);
	public static final int MAX = 16;

	public SecretHatchBlock(BlockBehaviour.Properties props) {
		super(props);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) {
			int n = open(server, pos);
			if (n > 0) {
				player.displayClientMessage(Component.translatable("block.projecthero.rig_secret_hatch.found").withStyle(c -> c.withColor(0x9CFF6A)), true);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	/** Opens the panel at {@code pos} and every connected one. Returns how many. */
	public static int open(ServerLevel level, BlockPos pos) {
		Set<BlockPos> seen = new HashSet<>();
		ArrayDeque<BlockPos> todo = new ArrayDeque<>();
		todo.add(pos.immutable());
		int n = 0;
		while (!todo.isEmpty() && n < MAX) {
			BlockPos p = todo.poll();
			if (!seen.add(p) || !level.getBlockState(p).is(RigBlocks.SECRET_HATCH)) {
				continue;
			}
			level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
			level.sendParticles(ParticleTypes.CLOUD, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.01);
			n++;
			for (Direction d : Direction.values()) {
				todo.add(p.relative(d));
			}
		}
		if (n > 0) {
			level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1.2f, 0.5f);
			level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.0f, 0.7f);
		}
		return n;
	}
}
