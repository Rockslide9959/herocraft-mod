package com.projecthero.mod.city.big;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.city.cars.CarKind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The vehicles of blocks in v0.16.2's buildings: the precinct's cruisers, the hospital's ambulance, the fire engine and the depot's
 * truck, each found by the light on its roof. The templates still have them; wherever they are used, those blocks are taken out and
 * a real one parks there.
 */
public final class TemplateCars {
	/** One of them, in the template's own coordinates: where the real car stands, and every block of the old one. */
	public record Car(BlockPos at, Direction nose, CarKind kind, int reach, Map<BlockPos, BlockState> blocks) {
	}

	/** The light, another block next to it, the box of the whole thing as seen from the light, and where its middle is. */
	private record Look(CarKind kind, Direction nose, Block light, BlockPos beside, Block other, BlockPos from, BlockPos to, BlockPos middle, int reach) {
	}

	private static final Map<String, Look> LOOKS = Map.of(
			"police_precinct", new Look(CarKind.POLICE, Direction.EAST, Blocks.RED_STAINED_GLASS, new BlockPos(0, 0, 1), Blocks.BLUE_STAINED_GLASS, new BlockPos(-2, -2, 0), new BlockPos(2, 0, 1), new BlockPos(0, -2, 0), 2),
			"hospital", new Look(CarKind.AMBULANCE, Direction.EAST, Blocks.RED_STAINED_GLASS, new BlockPos(0, 0, 1), Blocks.BLUE_STAINED_GLASS, new BlockPos(-2, -3, 0), new BlockPos(3, 0, 1), new BlockPos(0, -3, 0), 3),
			"fire_station", new Look(CarKind.FIRE_ENGINE, Direction.SOUTH, Blocks.RED_STAINED_GLASS, new BlockPos(2, 0, 0), Blocks.RED_STAINED_GLASS, new BlockPos(-1, -3, -10), new BlockPos(3, 0, 1), new BlockPos(1, -3, -4), 7),
			"maintenance_depot", new Look(CarKind.PICKUP, Direction.SOUTH, Blocks.ORANGE_STAINED_GLASS, new BlockPos(0, -1, 0), Blocks.YELLOW_CONCRETE, new BlockPos(-1, -3, -5), new BlockPos(1, 0, 0), new BlockPos(0, -3, -2), 3));

	private static final Map<String, List<Car>> KNOWN = new ConcurrentHashMap<>();

	private TemplateCars() {
	}

	public static List<Car> of(String template) {
		Look l = LOOKS.get(template);
		if (l == null) {
			return List.of();
		}
		List<Car> known = KNOWN.get(template);
		if (known == null) {
			known = find(CityLook.as(CityLook.TRAINS, () -> Templates.load(template)), l);
			KNOWN.put(template, known);
		}
		return known;
	}

	private static List<Car> find(Model m, Look l) {
		List<Car> out = new ArrayList<>();
		int g = -m.lowest();
		for (int y = m.lowest(); y <= m.highest(); y++) {
			for (int z = 0; z < m.d; z++) {
				for (int x = 0; x < m.w; x++) {
					BlockPos p = new BlockPos(x, y, z);
					if (!is(m, p, l.light) || !is(m, p.offset(l.beside), l.other)) {
						continue;
					}
					Map<BlockPos, BlockState> blocks = new HashMap<>();
					for (BlockPos q : BlockPos.betweenClosed(p.offset(l.from), p.offset(l.to))) {
						BlockState s = m.at(q.getX(), q.getY(), q.getZ(), 0);
						if (s != null && !s.isAir() && !s.is(Blocks.LANTERN)) {
							blocks.put(q.above(g).immutable(), s);
						}
					}
					out.add(new Car(p.offset(l.middle).above(g), l.nose, l.kind, l.reach, blocks));
				}
			}
		}
		return List.copyOf(out);
	}

	private static boolean is(Model m, BlockPos p, Block b) {
		BlockState s = m.at(p.getX(), p.getY(), p.getZ(), 0);
		return s != null && s.is(b);
	}
}
