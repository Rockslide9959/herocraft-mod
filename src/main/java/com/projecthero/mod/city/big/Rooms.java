package com.projecthero.mod.city.big;

import java.util.List;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** What rooms look like inside. A room is the free space between its walls, {@code y} the height of one's feet. */
class Rooms extends Draft {
	enum Room {
		LIVING, KITCHEN, BEDROOM, KIDS, BATH, FLAT, HOTEL, SUITE, OFFICE, OPEN_OFFICE, MEETING, LAB, SERVER, STORE, CLASS, READING, LOBBY, RESTAURANT, CELLAR, ARCHIVE, STUDY, LOCKERS
	}

	/** What a shop sells; each has the workplace of its trade. */
	enum Shop {
		BAKERY, BUTCHER, GROCER, FISH, FLORIST, BOOKS, TAILOR, TOOLS, ARMOUR, MAPS, POTIONS, MASON, CAFE, TOYS, BANK, BARBER;

		String key() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	static final Block[] CARPETS = {Blocks.RED_CARPET, Blocks.BLUE_CARPET, Blocks.GREEN_CARPET, Blocks.CYAN_CARPET, Blocks.ORANGE_CARPET, Blocks.LIGHT_GRAY_CARPET, Blocks.PURPLE_CARPET, Blocks.BROWN_CARPET};
	static final Block[] BEDS = {Blocks.RED_BED, Blocks.BLUE_BED, Blocks.GREEN_BED, Blocks.CYAN_BED, Blocks.ORANGE_BED, Blocks.LIGHT_GRAY_BED, Blocks.PURPLE_BED, Blocks.WHITE_BED};

	Rooms(Lot l, int below, int above) {
		super(l, below, above);
		int c = rng.below(CARPETS.length);
		st.carpet = CARPETS[c];
		st.bed = BEDS[c];
		wood(rng.below(5));
	}

	void wood(int k) {
		Block[][] w = {
				{Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_FENCE, Blocks.SPRUCE_DOOR},
				{Blocks.OAK_PLANKS, Blocks.OAK_STAIRS, Blocks.OAK_SLAB, Blocks.OAK_FENCE, Blocks.OAK_DOOR},
				{Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.DARK_OAK_FENCE, Blocks.DARK_OAK_DOOR},
				{Blocks.BIRCH_PLANKS, Blocks.BIRCH_STAIRS, Blocks.BIRCH_SLAB, Blocks.BIRCH_FENCE, Blocks.BIRCH_DOOR},
				{Blocks.ACACIA_PLANKS, Blocks.ACACIA_STAIRS, Blocks.ACACIA_SLAB, Blocks.ACACIA_FENCE, Blocks.ACACIA_DOOR}};
		st.floor = w[k][0];
		st.stair = st.seat = w[k][1];
		st.table = w[k][2];
		st.fence = w[k][3];
		st.door = w[k][4];
	}

	static BlockState[] col(BlockState... s) {
		return s;
	}

	private BlockState[] shelf(int high) {
		BlockState[] s = new BlockState[high];
		java.util.Arrays.fill(s, Blocks.BOOKSHELF.defaultBlockState());
		return s;
	}

	/** Tables and chairs in a wood that shows on this floor. */
	private void contrast(int x, int y, int z) {
		BlockState f = get(x, y - 1, z);
		boolean dark = f != null && (f.is(Blocks.DARK_OAK_PLANKS) || f.is(Blocks.SPRUCE_PLANKS) || f.is(Blocks.MANGROVE_PLANKS) || f.is(Blocks.POLISHED_DEEPSLATE));
		st.table = dark ? Blocks.BIRCH_SLAB : Blocks.DARK_OAK_SLAB;
		st.seat = dark ? Blocks.CHERRY_STAIRS : Blocks.SPRUCE_STAIRS;
	}

	void furnish(Room kind, int x1, int z1, int x2, int z2, int y, int top) {
		if (x2 < x1 || z2 < z1) {
			return;
		}
		lights(x1, z1, x2, z2, top);
		List<int[]> edge = edge(x1, z1, x2, z2);
		int w = x2 - x1 + 1;
		int d = z2 - z1 + 1;
		int area = w * d;
		int mx = (x1 + x2) / 2;
		int mz = (z1 + z2) / 2;
		int tall = Math.min(3, top - y);
		BlockState work = (st.modern ? Blocks.SMOOTH_QUARTZ : Blocks.POLISHED_ANDESITE).defaultBlockState();
		switch (kind) {
			case LIVING -> {
				sofa(edge, y, w > 4 ? 3 : 2);
				if (area > 24) {
					sofa(edge(x1, z1, x2, z2), y, 2);
				}
				stand(edge, y, f -> shelf(tall));
				stand(edge, y, f -> shelf(2));
				stand(edge, y, f -> col(plant()));
				if (w > 4 && d > 4) {
					put(mx, y, mz, slab(st.table, false));
					rug(mx - 1, y, mz - 1, mx + 1, mz + 1, st.carpet);
				}
				if (area > 110) { // a whole floor: seats, tables and plants all over it, not only along the walls
					contrast(mx, y, mz);
					int n = 0;
					for (int z = z1 + 3; z <= z2 - 3; z += 5) {
						for (int x = x1 + 3; x <= x2 - 3; x += 6, n++) {
							if (Math.abs(x - mx) < 3 && Math.abs(z - mz) < 3) {
								continue;
							}
							if (n % 3 == 2) {
								put(x, y, z, plant());
							} else if (table(x, y, z, 1 + n % 2, n % 2 == 0)) {
								rug(x - 2, y, z - 2, x + 2, z + 2, st.carpet);
							}
						}
					}
				}
			}
			case KITCHEN -> {
				counter(edge, y, Math.min(5, Math.max(3, Math.max(w, d) - 2)), work, Blocks.FURNACE.defaultBlockState(), Blocks.CRAFTING_TABLE.defaultBlockState());
				if (w > 4 && d > 4 && !table(mx, y, mz, Math.min(3, w - 4), true)) {
					table(mx, y, mz, 1, false);
				}
				stand(edge, y, Blocks.CHEST);
				stand(edge, y, f -> col(plant()));
			}
			case BEDROOM, KIDS, HOTEL, SUITE -> {
				beds(edge, y, kind == Room.KIDS ? 2 : area > 20 || kind == Room.HOTEL && area > 14 ? 2 : 1);
				stand(edge, y, f -> col(facing(Blocks.CHISELED_BOOKSHELF, f), facing(Blocks.CHISELED_BOOKSHELF, f)));
				stand(edge, y, Blocks.CHEST);
				stand(edge, y, f -> col(plant()));
				if (kind == Room.KIDS) {
					put(mx, y, mz, rng.pick(Blocks.SLIME_BLOCK, Blocks.CARVED_PUMPKIN, Blocks.TARGET, Blocks.JUKEBOX));
				}
				if (kind == Room.SUITE) {
					sofa(edge, y, 3);
					stand(edge, y, f -> shelf(tall));
				}
				rug(x1 + 1, y, z1 + 1, x2 - 1, z2 - 1, st.carpet);
			}
			case BATH -> {
				stand(edge, y, f -> col(stair(Blocks.QUARTZ_STAIRS, f.getOpposite(), false)));
				stand(edge, y, f -> col(Blocks.QUARTZ_PILLAR.defaultBlockState()));
				counter(edge, y, 2, Blocks.WHITE_GLAZED_TERRACOTTA.defaultBlockState());
				stand(edge, y, f -> col(plant()));
			}
			case FLAT -> {
				beds(edge, y, area > 44 ? 2 : 1);
				counter(edge, y, 3, work, Blocks.FURNACE.defaultBlockState());
				stand(edge, y, Blocks.CHEST);
				stand(edge, y, f -> shelf(tall));
				if (w > 5 && d > 5) {
					table(mx, y, mz, 1, rng.chance(0.5));
				} else {
					stand(edge, y, f -> col(seat(f)));
				}
				sofa(edge, y, 2);
				stand(edge, y, f -> col(plant()));
			}
			case OFFICE, STUDY -> {
				if (!desk(mx, y, mz, rng.chance(0.5) ? N : S)) {
					desk(mx, y, mz, E);
				}
				stand(edge, y, f -> shelf(tall));
				stand(edge, y, f -> shelf(2));
				stand(edge, y, rng.pick(Blocks.LECTERN, Blocks.CARTOGRAPHY_TABLE));
				stand(edge, y, f -> col(facing(Blocks.CHISELED_BOOKSHELF, f)));
				stand(edge, y, f -> col(plant()));
				sofa(edge, y, 2);
				rug(mx - 1, y, mz - 1, mx + 1, mz + 1, st.carpet);
			}
			case OPEN_OFFICE -> {
				for (int z = z1 + 2; z <= z2 - 2; z += 4) {
					for (int x = x1 + 1; x <= x2 - 1; x++) {
						if ((x - x1) % 4 != 0) {
							if (desk(x, y, z, N)) {
								desk(x, y, z - 1, S);
							}
						}
					}
				}
				stand(edge, y, rng.pick(Blocks.LECTERN, Blocks.CARTOGRAPHY_TABLE));
				for (int k = 0; k < 3; k++) {
					stand(edge, y, f -> col(facing(Blocks.CHISELED_BOOKSHELF, f), facing(Blocks.CHISELED_BOOKSHELF, f)));
					stand(edge, y, f -> col(plant()));
				}
			}
			case MEETING -> {
				table(w >= d ? x1 + 2 : mx, y, w >= d ? mz : z1 + 2, Math.max(1, Math.max(w, d) - 4), w >= d);
				stand(edge, y, f -> col(Blocks.LECTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LecternBlock.FACING, f)));
				stand(edge, y, f -> col(plant()));
				stand(edge, y, f -> col(plant()));
			}
			case LAB -> {
				BlockState bench = Blocks.SMOOTH_QUARTZ.defaultBlockState();
				counter(edge, y, 4, bench, bench);
				counter(edge(x1, z1, x2, z2), y, 3, bench);
				stand(edge, y, Blocks.BREWING_STAND);
				for (int k = 0; k < 1 + area / 30; k++) { // tanks with something glowing in them
					Block g = rng.pick(Blocks.LIME_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.PURPLE_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS);
					stand(edge, y, f -> tall < 2 ? col(Blocks.SEA_LANTERN.defaultBlockState()) : col(Blocks.SEA_LANTERN.defaultBlockState(), g.defaultBlockState(), Blocks.IRON_BLOCK.defaultBlockState()));
				}
				if (w > 5 && d > 5 && canPut(mx, y, mz) && canPut(mx + 1, y, mz)) {
					set(mx, y, mz, bench);
					set(mx + 1, y, mz, bench);
					set(mx, y + 1, mz, Blocks.AMETHYST_CLUSTER);
					set(mx + 1, y + 1, mz, trap(Blocks.IRON_TRAPDOOR, S, false, true));
				}
			}
			case SERVER -> {
				for (int x = x1 + 1; x <= x2 - 1; x += 3) {
					for (int z = z1 + 1; z <= z2 - 1; z++) {
						if (put(x, y, z, Blocks.BLACK_CONCRETE)) {
							set(x, y + 1, z, rng.chance(0.4) ? facing(Blocks.OBSERVER, E) : Blocks.BLACK_CONCRETE.defaultBlockState());
							set(x, y + 2, z, rng.chance(0.3) ? Blocks.SEA_LANTERN : Blocks.POLISHED_BLACKSTONE);
						}
					}
				}
			}
			case STORE, CELLAR -> {
				int n = Math.min(12, 2 + area / 7);
				for (int k = 0; k < n; k++) {
					Block b = rng.pick(Blocks.SPRUCE_PLANKS, Blocks.OAK_LOG, Blocks.HAY_BLOCK, Blocks.CHEST, Blocks.STRIPPED_SPRUCE_WOOD, Blocks.OAK_PLANKS);
					boolean two = b != Blocks.CHEST && rng.chance(0.4);
					stand(edge, y, f -> two ? col(b.defaultBlockState(), b.defaultBlockState()) : col(facing(b, f)));
				}
				if (kind == Room.CELLAR) {
					stand(edge, y, f -> tall < 2 ? col(facing(Blocks.FURNACE, f)) : col(facing(Blocks.FURNACE, f), Blocks.IRON_BLOCK.defaultBlockState(), Blocks.QUARTZ_PILLAR.defaultBlockState()));
				} else {
					stand(edge, y, Blocks.BARREL);
				}
			}
			case CLASS -> {
				Direction f = N; // the board hangs on the back wall
				for (int z = z1 + 3; z <= z2 - 1; z += 2) {
					for (int x = x1 + 1; x <= x2 - 1; x++) {
						if ((x - x1) % 3 != 0 && canPut(x, y, z) && canPut(x, y, z + 1)) {
							set(x, y, z, slab(st.table, true));
							set(x, y, z + 1, seat(f));
						}
					}
				}
				for (int x = mx - 1; x <= mx + 2 && x < x2; x++) {
					if (solid(x, y + 1, z1 - 1)) {
						set(x, y + 1, z1 - 1, Blocks.GREEN_TERRACOTTA);
					}
				}
				put(mx, y, z1 + 1, facing(Blocks.LECTERN, S));
				stand(edge, y, f2 -> shelf(tall));
			}
			case READING, ARCHIVE -> {
				for (int x = x1 + 2; x <= x2 - 2; x += 3) {
					for (int z = z1 + 1; z <= z2 - 1; z++) {
						if ((z - z1) % 6 != 0 && canPut(x, y, z)) {
							for (int k = 0; k < Math.max(2, tall); k++) {
								set(x, y + k, z, kind == Room.ARCHIVE ? facing(Blocks.CHISELED_BOOKSHELF, E) : Blocks.BOOKSHELF.defaultBlockState());
							}
						}
					}
				}
				stand(edge, y, Blocks.LECTERN);
			}
			case LOBBY -> {
				sofa(edge, y, 3);
				sofa(edge(x1, z1, x2, z2), y, 3);
				for (int k = 0; k < 4; k++) {
					stand(edge, y, f -> col(plant()));
				}
				contrast(mx, y, mz);
				for (int z = z1 + 3; z <= z2 - 3; z += 6) { // groups of seats on a carpet, planters between them
					for (int x = x1 + 3; x <= x2 - 3; x += 6) {
						if (table(x, y, z, 2, rng.chance(0.5))) {
							rug(x - 2, y, z - 2, x + 2, z + 2, st.carpet);
						}
						if (put(x + 3, y, z + 3, Blocks.POLISHED_ANDESITE)) {
							put(x + 3, y + 1, z + 3, leaves(Blocks.FLOWERING_AZALEA_LEAVES));
						}
					}
				}
			}
			case RESTAURANT -> {
				contrast(mx, y, mz);
				counter(edge, y, Math.min(5, Math.max(w, d) - 2), work, Blocks.SMOKER.defaultBlockState(), Blocks.FURNACE.defaultBlockState());
				for (int z = z1 + 2; z <= z2 - 2; z += 4) {
					for (int x = x1 + 2; x <= x2 - 2; x += 4) {
						table(x, y, z, 1, rng.chance(0.5));
					}
				}
				stand(edge, y, f -> col(plant()));
			}
			case LOCKERS -> {
				for (int k = 0; k < 6; k++) {
					stand(edge, y, f -> col(facing(Blocks.CHISELED_BOOKSHELF, f), facing(Blocks.CHISELED_BOOKSHELF, f)));
				}
				if (w > 4 && d > 4) {
					put(mx, y, mz, seat(S));
					put(mx + 1, y, mz, seat(S));
				}
			}
		}
	}

	/** A shop floor: a till near the back, the trade's workplace, wares along the walls. */
	void shop(Shop k, int x1, int z1, int x2, int z2, int y, int top) {
		lights(x1, z1, x2, z2, top);
		List<int[]> edge = edge(x1, z1, x2, z2);
		int mx = (x1 + x2) / 2;
		int tall = Math.min(3, top - y);
		BlockState job = switch (k) {
			case BAKERY, BUTCHER, CAFE -> Blocks.SMOKER.defaultBlockState();
			case GROCER, FLORIST -> Blocks.COMPOSTER.defaultBlockState();
			case FISH -> Blocks.BARREL.defaultBlockState();
			case BOOKS, BANK -> Blocks.LECTERN.defaultBlockState();
			case TAILOR, BARBER -> Blocks.LOOM.defaultBlockState();
			case TOOLS -> Blocks.SMITHING_TABLE.defaultBlockState();
			case ARMOUR -> Blocks.BLAST_FURNACE.defaultBlockState();
			case MAPS -> Blocks.CARTOGRAPHY_TABLE.defaultBlockState();
			case POTIONS -> Blocks.BREWING_STAND.defaultBlockState();
			case MASON -> Blocks.STONECUTTER.defaultBlockState();
			case TOYS -> Blocks.FLETCHING_TABLE.defaultBlockState();
		};
		Block[] wares = switch (k) {
			case BAKERY -> new Block[] {Blocks.HAY_BLOCK, Blocks.CAKE, Blocks.SMOOTH_SANDSTONE};
			case BUTCHER -> new Block[] {Blocks.RED_NETHER_BRICKS, Blocks.CHEST, Blocks.PACKED_ICE};
			case GROCER -> new Block[] {Blocks.MELON, Blocks.PUMPKIN, Blocks.HAY_BLOCK, Blocks.CHEST};
			case FISH -> new Block[] {Blocks.PACKED_ICE, Blocks.DRIED_KELP_BLOCK, Blocks.CHEST};
			case FLORIST -> new Block[] {Blocks.FLOWERING_AZALEA_LEAVES, Blocks.POTTED_RED_TULIP, Blocks.POTTED_BLUE_ORCHID, Blocks.POTTED_ALLIUM, Blocks.POTTED_LILY_OF_THE_VALLEY};
			case BOOKS -> new Block[] {Blocks.BOOKSHELF, Blocks.CHISELED_BOOKSHELF};
			case TAILOR -> new Block[] {Blocks.RED_WOOL, Blocks.BLUE_WOOL, Blocks.YELLOW_WOOL, Blocks.WHITE_WOOL};
			case TOOLS -> new Block[] {Blocks.CHEST, Blocks.IRON_BLOCK, Blocks.CRAFTING_TABLE, Blocks.STRIPPED_OAK_LOG};
			case ARMOUR -> new Block[] {Blocks.ANVIL, Blocks.IRON_BLOCK, Blocks.CHEST};
			case MAPS -> new Block[] {Blocks.CHISELED_BOOKSHELF, Blocks.BOOKSHELF, Blocks.CHEST};
			case POTIONS -> new Block[] {Blocks.PURPLE_STAINED_GLASS, Blocks.LIME_STAINED_GLASS, Blocks.BOOKSHELF, Blocks.POTTED_WARPED_FUNGUS};
			case MASON -> new Block[] {Blocks.CHISELED_STONE_BRICKS, Blocks.POLISHED_GRANITE, Blocks.CHISELED_SANDSTONE, Blocks.QUARTZ_BRICKS};
			case CAFE -> new Block[] {Blocks.POTTED_FERN, Blocks.CHEST};
			case TOYS -> new Block[] {Blocks.SLIME_BLOCK, Blocks.NOTE_BLOCK, Blocks.TARGET, Blocks.JACK_O_LANTERN, Blocks.JUKEBOX};
			case BANK -> new Block[] {Blocks.IRON_BLOCK, Blocks.CHEST};
			case BARBER -> new Block[] {Blocks.QUARTZ_PILLAR, Blocks.POTTED_FERN};
		};
		// the till: a counter across the room with a way round it
		int cz = z1 + 2;
		if (z2 - z1 >= 5) {
			for (int x = x1 + 1; x <= x2; x++) {
				if (x != x1 + 1 || x2 - x1 < 4) {
					put(x, y, cz, slab(st.modern ? Blocks.SMOOTH_QUARTZ_SLAB : st.table, true));
				}
			}
			put(x2, y, z1, turnedTo(job, S));
			villager(Math.max(x1, x2 - 1), y, z1);
		} else {
			stand(edge, y, f -> col(turnedTo(job, f)));
		}
		int n = Math.max(3, edge.size() / 3);
		for (int i = 0; i < n; i++) {
			Block a = rng.pick(wares);
			Block b = rng.pick(wares);
			boolean full = a.defaultBlockState().isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO);
			stand(edge, y, f -> full && tall > 1 && f.getAxis() == Direction.Axis.X ? col(facing(a, f), facing(b, f)) : col(facing(a, f)));
		}
		if (k == Shop.CAFE || k == Shop.BAKERY) {
			for (int z = cz + 3; z <= z2 - 2; z += 4) {
				table(mx, y, z, 1, true);
			}
		} else if (z2 - cz > 6 && x2 - x1 > 5) { // an island of wares
			for (int z = cz + 3; z <= z2 - 3; z++) {
				put(mx, y, z, facing(rng.pick(wares), E));
			}
		}
	}
}
