package com.projecthero.mod.city.big;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Draws every new building of the big City. */
final class Architect {
	private Architect() {
	}

	static Model build(Lot l) {
		int h = l.floors() * 5 + 6;
		Kit k = new Kit(l.w(), l.d(), 1, h, new Rng(l.seed()));
		Block[] c = {Blocks.WHITE_WOOL, Blocks.LIGHT_GRAY_WOOL, Blocks.ORANGE_WOOL, Blocks.CYAN_WOOL, Blocks.BRICKS, Blocks.YELLOW_WOOL};
		if (l.w() > 4 && l.d() > 4 && l.floors() > 1) {
			k.fill(1, 0, 1, l.w() - 2, l.floors() * 5, l.d() - 2, c[Math.floorMod(l.type().hashCode(), c.length)]);
		} else {
			k.fill(0, 0, 0, l.w() - 1, 0, l.d() - 1, c[Math.floorMod(l.type().hashCode(), c.length)]);
		}
		return k.build();
	}
}
