package com.projecthero.mod.client.shangchi;

import java.util.HashMap;
import java.util.Map;

import com.projecthero.mod.shangchi.temple.MasterArena;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Shang-Chi: what a cutscene breaks in the real world, on this client only: put back when it is over. */
final class StageWorld {
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	private final Map<BlockPos, BlockState> was = new HashMap<>();
	private ClientLevel level;

	void set(ClientLevel l, BlockPos at, BlockState s) {
		if (level != l) {
			was.clear(); // (that world is gone)
			level = l;
		}
		BlockState now = l.getBlockState(at);
		if (now != s && l.isLoaded(at) && !now.hasBlockEntity()) {
			was.putIfAbsent(at.immutable(), now);
			l.setBlock(at, s, FLAGS);
		}
	}

	/** Column {@code x} (from its middle) of the real piece {@code i} is not to be seen. */
	void hide(ClientLevel l, Vec3 sky, int i, int x) {
		BlockPos o = BlockPos.containing(MasterArena.piece(sky, i).add(0, 0.1, 0)).below();
		MasterArena.cells(i, x, x, (a, b, c, s) -> set(l, o.offset(a, b, c), Blocks.AIR.defaultBlockState()));
	}

	void hide(ClientLevel l, Vec3 sky, int i) {
		for (int x = -width(i); x <= width(i); x++) {
			hide(l, sky, i, x);
		}
	}

	static int width(int i) {
		return Mth.ceil(MasterArena.radius(i)) + 1;
	}

	/** Puts back {@code most} of it. */
	void restore(int most) {
		boolean here = level != null && level == Minecraft.getInstance().level;
		for (var it = was.entrySet().iterator(); it.hasNext() && most-- > 0;) {
			var e = it.next();
			if (here) {
				level.setBlock(e.getKey(), e.getValue(), FLAGS);
			}
			it.remove();
		}
	}

	void forget() {
		was.clear();
		level = null;
	}

	void restore() {
		restore(Integer.MAX_VALUE);
		level = null;
	}
}
