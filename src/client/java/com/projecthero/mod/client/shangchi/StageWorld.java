package com.projecthero.mod.client.shangchi;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.11 Shang-Chi: what a cutscene breaks in the real world, on this client only: put back when it is over. */
final class StageWorld {
	private final Map<BlockPos, BlockState> was = new HashMap<>();
	private ClientLevel level;

	boolean empty() {
		return was.isEmpty();
	}

	void set(ClientLevel l, BlockPos at, BlockState s) {
		if (level != l) {
			was.clear(); // (that world is gone)
			level = l;
		}
		BlockState now = l.getBlockState(at);
		if (now != s && l.isLoaded(at) && !now.hasBlockEntity()) {
			was.putIfAbsent(at.immutable(), now);
			l.setBlock(at, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
	}

	void restore() {
		if (level != null && level == net.minecraft.client.Minecraft.getInstance().level) {
			was.forEach((p, s) -> level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
		}
		was.clear();
		level = null;
	}
}
