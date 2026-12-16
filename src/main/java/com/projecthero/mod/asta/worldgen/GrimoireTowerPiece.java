package com.projecthero.mod.asta.worldgen;

import com.projecthero.mod.asta.AstaItems;
import com.projecthero.mod.asta.entity.ArchivistBoss;
import com.projecthero.mod.asta.entity.CursedGrimoire;
import com.projecthero.mod.asta.entity.FallenMage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/**
 * The Lost Grimoire Tower (v0.18.7 Asta), built block by block and clipped to the chunk being generated.
 * <ul>
 *   <li>A round tower of blackstone and nether brick, radius {@link #WALL}, {@link #FLOORS} library floors {@link #STOREY} blocks apart,
 *   with a door on the east side (a short tunnel is cut if it stands against rock).</li>
 *   <li>A <b>spiral ramp</b> runs round the inside of the wall in one unbroken helix from the ground to the roof, rising a half block every
 *   couple of steps (slabs, no jumping), with a low rail on its inner edge.</li>
 *   <li>Each floor: collapsed bookshelf rows, lecterns, cobwebs, soul lanterns and drifting burnt pages ({@link GrimoireAshBlock}); chests
 *   on floors 2 and 4. Guards: Fallen Mages and Cursed Grimoires on every floor, the <b>Archivist</b> on floor 3.</li>
 *   <li>The roof: the altar with the dusty five-leaf grimoire under a broken dome.</li>
 * </ul>
 * All "randomness" is a stable hash of the piece seed and the block position, so the tower is identical across the chunks it spans.
 */
public class GrimoireTowerPiece extends StructurePiece {
	static final int WALL = 9;            // outer wall radius
	static final double RAMP_IN = 6.4;    // the ramp ring: RAMP_IN .. WALL - 0.4
	static final int FLOORS = 5;
	static final int STOREY = 7;

	private final int cx, cz, groundY;
	private final long seed;

	public GrimoireTowerPiece(int centerX, int groundY, int centerZ) {
		super(GrimoireTowerStructure.PIECE, 0, new BoundingBox(centerX - WALL - 2, groundY - 13, centerZ - WALL - 2,
				centerX + WALL + 11, groundY + FLOORS * STOREY + WALL + 2, centerZ + WALL + 2));
		this.cx = centerX;
		this.cz = centerZ;
		this.groundY = groundY;
		this.seed = ((long) centerX * 341873128712L) ^ ((long) centerZ * 132897987541L) ^ 0x415354414C4CL;
	}

	public GrimoireTowerPiece(StructurePieceSerializationContext context, CompoundTag tag) {
		super(GrimoireTowerStructure.PIECE, tag);
		this.cx = tag.getInt("CX");
		this.cz = tag.getInt("CZ");
		this.groundY = tag.getInt("GroundY");
		this.seed = tag.getLong("Seed");
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.putInt("CX", cx);
		tag.putInt("CZ", cz);
		tag.putInt("GroundY", groundY);
		tag.putLong("Seed", seed);
	}

	/** The floor slab level of storey {@code f} (0 = ground; {@link #FLOORS} = the roof). */
	int floorY(int f) {
		return groundY + f * STOREY;
	}

	public BlockPos altarPos() {
		return new BlockPos(cx, floorY(FLOORS) + 1, cz);
	}

	private double noise(int x, int y, int z, int salt) {
		long h = seed ^ (x * 73856093L) ^ (y * 50331653L) ^ (z * 19349663L) ^ (salt * 83492791L);
		h = (h ^ (h >>> 33)) * 0xff51afd7ed558ccdL;
		h = (h ^ (h >>> 33)) * 0xc4ceb9fe1a85ec53L;
		return ((h ^ (h >>> 33)) >>> 11) / (double) (1L << 53);
	}

	private BlockState wall(int x, int y, int z) {
		double n = noise(x, y, z, 1);
		if (n < 0.18) {
			return Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
		}
		if (n < 0.3) {
			return Blocks.NETHER_BRICKS.defaultBlockState();
		}
		if (n < 0.34) {
			return Blocks.GILDED_BLACKSTONE.defaultBlockState();
		}
		if (n < 0.42) {
			return Blocks.BLACKSTONE.defaultBlockState();
		}
		return Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
	}

	/** The ramp's standing height (feet) at angle {@code a} (0..2pi, from +x toward +z) on storey {@code f}. */
	private double rampFeet(int f, double a) {
		return floorY(f) + 1 + STOREY * a / (Math.PI * 2);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
			BoundingBox box, ChunkPos chunkPos, BlockPos pos) {
		BlockPos.MutableBlockPos c = new BlockPos.MutableBlockPos();
		BlockState air = Blocks.AIR.defaultBlockState();
		int top = floorY(FLOORS);
		BlockState slab = Blocks.POLISHED_BLACKSTONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
		BlockState ramp = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
		BlockState rail = Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState();

		for (int dx = -WALL - 1; dx <= WALL + 1; dx++) {
			for (int dz = -WALL - 1; dz <= WALL + 1; dz++) {
				int x = cx + dx, z = cz + dz;
				if (!inChunk(box, x, z)) {
					continue;
				}
				double r = Math.sqrt(dx * dx + dz * dz);
				if (r > WALL + 0.6) {
					continue;
				}
				double a = Math.atan2(dz, dx);
				if (a < 0) {
					a += Math.PI * 2;
				}
				// footing so it never floats over the lava sea
				for (int y = groundY; y >= groundY - 12; y--) {
					BlockState s = level.getBlockState(c.set(x, y, z));
					if (!s.isAir() && s.getFluidState().isEmpty()) {
						break;
					}
					level.setBlock(c, Blocks.BLACKSTONE.defaultBlockState(), 2);
				}
				boolean isWall = r > WALL - 0.4;
				// how much of the upper wall has crumbled here (more toward the top and on one side)
				double ruin = 0.55 + 0.35 * Math.cos(a - 2.2);
				for (int y = groundY; y <= top + WALL; y++) {
					BlockState s = air;
					int rel = y - groundY;
					if (y == groundY) {
						s = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
					} else if (isWall && y <= top + 3) {
						s = wall(x, y, z);
						int storeyRel = rel % STOREY;
						boolean window = (storeyRel == 3 || storeyRel == 4) && ((int) Math.round(a / (Math.PI / 3))) % 2 == 0
								&& Math.abs(a / (Math.PI / 3) - Math.round(a / (Math.PI / 3))) < 0.08;
						boolean door = rel >= 1 && rel <= 3 && Math.abs(dz) <= 1 && dx > 0
								|| variant() == 2 && rel >= 1 && rel <= 3 && Math.abs(dx) <= 1 && dz < 0; // v0.18.7: the north gate
						boolean crumble = y > top - 10 && noise(x, y, z, 7) < (y - (top - 10)) / 14.0 * ruin;
						if (window || door || crumble || (y > top && noise(x, y, z, 8) < 0.5)) {
							s = air;
						}
					} else if (!isWall && r < WALL - 0.4) {
						// storey floors (inner disc) and the roof (whole)
						if (rel > 0 && rel % STOREY == 0 && (r < RAMP_IN || y == top)) {
							s = floorBlock(x, y, z); // v0.18.7: the floor material differs per variant
						}
					}
					level.setBlock(c.set(x, y, z), s, 2);
				}
				// the dome over the roof: a broken hemisphere
				if (r <= WALL + 0.4) {
					int domeY = top + (int) Math.round(Math.sqrt(Math.max(0, WALL * WALL - r * r)));
					boolean broken = Math.cos(a - 0.9) > 0.35 || noise(x, domeY, z, 9) < 0.35;
					if (!broken && domeY > top + 3) {
						level.setBlock(c.set(x, domeY, z), noise(x, domeY, z, 10) < 0.3 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState()
								: Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), 2);
					}
				}
				// the spiral ramp, one helix from the ground to the roof
				if (r >= RAMP_IN && r < WALL - 0.4) {
					for (int f = 0; f < FLOORS; f++) {
						double feet = rampFeet(f, a);
						int full = (int) Math.floor(feet);
						boolean half = feet - full >= 0.5;
						for (int y = full - 2; y < full; y++) {
							level.setBlock(c.set(x, y, z), ramp, 2);
						}
						level.setBlock(c.set(x, full, z), half ? slab : air, 2);
						for (int y = full + 1; y <= full + 3; y++) {
							if (y < top || f == FLOORS - 1) { // the last stretch comes up through the roof
								level.setBlock(c.set(x, y, z), air, 2);
							}
						}
						// a rail on the inner edge (not at the landings near angle 0)
						if (r < RAMP_IN + 0.7 && a > 0.5 && a < Math.PI * 2 - 0.4) {
							level.setBlock(c.set(x, half ? full + 1 : full, z), rail, 2);
						}
					}
				}
			}
		}
		// door tunnel: cut through any rock in front of the east door (where the ramp starts at floor level)
		for (int dx = WALL; dx <= WALL + 9; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				for (int y = groundY + 1; y <= groundY + 3; y++) {
					place(level, box, c, cx + dx, y, cz + dz, air);
				}
				BlockState under = inChunk(box, cx + dx, cz + dz) ? level.getBlockState(c.set(cx + dx, groundY, cz + dz)) : null;
				if (under != null && (under.isAir() || !under.getFluidState().isEmpty())) {
					level.setBlock(c, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), 2);
				}
			}
		}
		// the central pillar of the library
		for (int y = groundY + 1; y < top; y++) {
			place(level, box, c, cx, y, cz, (y - groundY) % STOREY == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState()
					: Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
		}
		for (int f = 0; f < FLOORS; f++) {
			decorateFloor(level, box, c, f);
		}
		// the altar under the dome
		place(level, box, c, cx, top + 1, cz, AstaItems.GRIMOIRE_ALTAR.defaultBlockState().setValue(GrimoireAltarBlock.HAS_GRIMOIRE, true));
		for (Direction d : Direction.Plane.HORIZONTAL) {
			place(level, box, c, cx + d.getStepX() * 3, top + 1, cz + d.getStepZ() * 3, Blocks.SOUL_LANTERN.defaultBlockState());
		}
		for (int i = 0; i < 6; i++) {
			double a = i * Math.PI / 3 + 0.3;
			place(level, box, c, cx + (int) Math.round(Math.cos(a) * 4), top + 3 + i % 3, cz + (int) Math.round(Math.sin(a) * 4),
					AstaItems.GRIMOIRE_ASH.defaultBlockState());
		}
		spawnGuards(level, box, c);
		extras(level, box, c); // v0.18.7: the variant's extra room and the sealed archive
	}

	private void decorateFloor(WorldGenLevel level, BoundingBox box, BlockPos.MutableBlockPos c, int f) {
		int fy = floorY(f) + 1;
		// collapsed bookshelf arcs round the inner edge, some fallen flat, some broken off short
		for (int i = 0; i < 28; i++) {
			double a = i * Math.PI * 2 / 28;
			if (i % 7 == 0) {
				continue; // gaps to walk through
			}
			int x = cx + (int) Math.round(Math.cos(a) * 5.0), z = cz + (int) Math.round(Math.sin(a) * 5.0);
			int h = 1 + (int) (noise(x, fy, z, 11) * 3.2);
			for (int y = 0; y < h; y++) {
				BlockState s = noise(x, fy + y, z, 12) < 0.15 ? Blocks.CHISELED_BOOKSHELF.defaultBlockState() : Blocks.BOOKSHELF.defaultBlockState();
				place(level, box, c, x, fy + y, z, s);
			}
			if (noise(x, fy, z, 13) < 0.25) {
				// a shelf toppled inward
				int ix = cx + (int) Math.round(Math.cos(a) * 3.6), iz = cz + (int) Math.round(Math.sin(a) * 3.6);
				place(level, box, c, ix, fy, iz, Blocks.BOOKSHELF.defaultBlockState());
			}
		}
		// lectern, cobwebs, soul lanterns and drifting pages
		double la = 1.0 + f * 1.3;
		place(level, box, c, cx + (int) Math.round(Math.cos(la) * 2.5), fy, cz + (int) Math.round(Math.sin(la) * 2.5), Blocks.LECTERN.defaultBlockState());
		for (int i = 0; i < 5; i++) {
			double a = i * 1.27 + f;
			int x = cx + (int) Math.round(Math.cos(a) * 3.0), z = cz + (int) Math.round(Math.sin(a) * 3.0);
			if (noise(x, fy, z, 14) < 0.5) {
				place(level, box, c, x, fy + 5, z, Blocks.COBWEB.defaultBlockState());
			}
			place(level, box, c, x, fy + 2 + (i % 3), z, AstaItems.GRIMOIRE_ASH.defaultBlockState());
		}
		for (int i = 0; i < 4; i++) {
			double a = i * Math.PI / 2 + 0.78;
			place(level, box, c, cx + (int) Math.round(Math.cos(a) * 2.0), fy + 5, cz + (int) Math.round(Math.sin(a) * 2.0),
					Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		}
		if (f == 1 || f == 3) {
			int x = cx + 1, z = cz - 3;
			if (inChunk(box, x, z)) {
				level.setBlock(c.set(x, fy, z), Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), 2);
				if (level.getBlockEntity(c) instanceof ChestBlockEntity be) {
					be.setLootTable(f == 1 ? BuiltInLootTables.BASTION_OTHER : BuiltInLootTables.BASTION_TREASURE, seed ^ (0x51L + f));
				}
			}
		}
	}

	private void spawnGuards(WorldGenLevel level, BoundingBox box, BlockPos.MutableBlockPos c) {
		// [floor, kind (0-2 mage, 3 grimoire, 4 archivist), angle step]
		int[][] guards = {{0, 0, 1}, {0, 1, 4}, {1, 2, 2}, {1, 0, 5}, {1, 3, 0}, {2, 4, 3}, {2, 3, 6}, {3, 1, 1}, {3, 2, 4}, {3, 3, 2},
				{3, 3, 6}, {4, 0, 0}, {4, 1, 3}, {4, 2, 5}, {4, 3, 7}};
		for (int[] g : guards) {
			double a = g[2] * Math.PI / 4 + 0.4;
			double rad = g[1] == 4 ? 2.5 : 3.0;
			int x = cx + (int) Math.round(Math.cos(a) * rad), z = cz + (int) Math.round(Math.sin(a) * rad);
			if (!inChunk(box, x, z)) {
				continue;
			}
			int y = floorY(g[0]) + 1 + (g[1] == 3 ? 2 : 0);
			Mob mob;
			if (g[1] == 4) {
				ArchivistBoss b = AstaItems.ARCHIVIST.create(level.getLevel());
				mob = b;
			} else if (g[1] == 3) {
				CursedGrimoire b = AstaItems.CURSED_GRIMOIRE.create(level.getLevel());
				mob = b;
			} else {
				FallenMage m = AstaItems.FALLEN_MAGE.create(level.getLevel());
				if (m != null) {
					m.setKind(g[1]);
				}
				mob = m;
			}
			if (mob == null) {
				continue;
			}
			mob.moveTo(x + 0.5, y, z + 0.5, (float) (Math.toDegrees(a) + 90), 0f);
			int kind = g[1];
			mob.finalizeSpawn(level, level.getCurrentDifficultyAt(c.set(x, y, z)), MobSpawnType.STRUCTURE, null);
			if (mob instanceof FallenMage m) {
				m.setKind(kind);
			}
			mob.setPersistenceRequired();
			level.addFreshEntityWithPassengers(mob);
		}
	}

	// ---------------------------------------------------------------- v0.18.7: layout variants + the sealed archive

	/** v0.18.7 variants: 0 a crypt under the tower, 1 a scriptorium beside the door tunnel, 2 an ossuary crypt and a north gate. */
	public int variant() {
		return (int) Math.floorMod(seed >>> 23, 3L);
	}

	/** The floor block of a storey disc for this variant. */
	private BlockState floorBlock(int x, int y, int z) {
		double n = noise(x, y, z, 4);
		if (noise(x, y, z, 3) < 0.15) {
			return Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
		}
		return switch (variant()) {
			case 1 -> n < 0.5 ? Blocks.NETHER_BRICKS.defaultBlockState() : Blocks.RED_NETHER_BRICKS.defaultBlockState();
			case 2 -> n < 0.5 ? Blocks.DEEPSLATE_TILES.defaultBlockState() : Blocks.POLISHED_BASALT.defaultBlockState();
			default -> n < 0.5 ? Blocks.POLISHED_BLACKSTONE.defaultBlockState() : Blocks.DEEPSLATE_TILES.defaultBlockState();
		};
	}

	/** Where the sealed archive's chest stands (world). */
	public BlockPos archiveChestPos() {
		return variant() == 1 ? new BlockPos(cx + WALL + 7, groundY + 1, cz + 7) : new BlockPos(cx - 4, groundY - 6, cz);
	}

	private void extras(WorldGenLevel level, BoundingBox box, BlockPos.MutableBlockPos c) {
		BlockState air = Blocks.AIR.defaultBlockState();
		if (variant() == 1) {
			// the scriptorium south of the door tunnel: x WALL+1..WALL+8, z 2..8, a doorway from the tunnel
			int x0 = cx + WALL + 1, x1 = cx + WALL + 8, z0 = cz + 2, z1 = cz + 8;
			for (int x = x0; x <= x1; x++) {
				for (int z = z0; z <= z1; z++) {
					boolean shell = x == x0 || x == x1 || z == z0 || z == z1;
					for (int y = groundY - 3; y < groundY; y++) {
						BlockState s = inChunk(box, x, z) ? level.getBlockState(c.set(x, y, z)) : null;
						if (s != null && (s.isAir() || !s.getFluidState().isEmpty())) {
							level.setBlock(c, Blocks.BLACKSTONE.defaultBlockState(), 2);
						}
					}
					place(level, box, c, x, groundY, z, floorBlock(x, groundY, z));
					for (int y = groundY + 1; y <= groundY + 4; y++) {
						place(level, box, c, x, y, z, shell ? wall(x, y, z) : air);
					}
					place(level, box, c, x, groundY + 5, z, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
				}
			}
			for (int y = groundY + 1; y <= groundY + 2; y++) {
				place(level, box, c, cx + WALL + 4, y, z0, air);
			}
			archive(level, box, c, (cx + WALL + 4), groundY + 1, cz + 5, false);
		} else {
			// a crypt under the ground floor (radius 6, 5 high), a ladder down beside the central pillar
			int fy = groundY - 6;
			for (int dx = -7; dx <= 7; dx++) {
				for (int dz = -7; dz <= 7; dz++) {
					double r = Math.sqrt(dx * dx + dz * dz);
					if (r > 7.3) {
						continue;
					}
					int x = cx + dx, z = cz + dz;
					boolean shell = r > 6.3;
					place(level, box, c, x, fy - 1, z, floorBlock(x, fy - 1, z));
					for (int y = fy; y < groundY; y++) {
						place(level, box, c, x, y, z, shell ? wall(x, y, z) : air);
					}
				}
			}
			for (int y = fy; y < groundY; y++) {
				place(level, box, c, cx, y, cz, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
			}
			for (int y = fy; y <= groundY; y++) {
				place(level, box, c, cx + 1, y, cz, Blocks.LADDER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
			}
			archive(level, box, c, cx - 3, fy, cz, variant() == 2);
			if (variant() == 2) {
				// the north gate: a second doorway and a short cut through any rock in front of it
				for (int dz = -WALL - 1; dz >= -WALL - 2; dz--) {
					for (int dx = -1; dx <= 1; dx++) {
						for (int y = groundY + 1; y <= groundY + 3; y++) {
							place(level, box, c, cx + dx, y, cz + dz, air);
						}
					}
				}
				for (int dz = -WALL; dz <= -WALL + 1; dz++) {
					for (int dx = -1; dx <= 1; dx++) {
						for (int y = groundY + 1; y <= groundY + 3; y++) {
							place(level, box, c, cx + dx, y, cz + dz, air);
						}
					}
				}
				place(level, box, c, cx, groundY + 4, cz - WALL, Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
			}
		}
	}

	/**
	 * The sealed archive (the set piece), centred on (x, y, z) at floor level {@code y} (first air): a ring of chiseled
	 * bookshelves, a reading table with an enchanting table, soul-fire braziers, the archive chest; {@code bones} dresses it
	 * as an ossuary instead (skull niches, bone blocks).
	 */
	private void archive(WorldGenLevel level, BoundingBox box, BlockPos.MutableBlockPos c, int x, int y, int z, boolean bones) {
		for (int dz = -2; dz <= 2; dz++) {
			for (int h = 0; h <= 2; h++) {
				place(level, box, c, x - 2, y + h, z + dz, bones ? (h == 1 ? Blocks.SKELETON_SKULL.defaultBlockState() : Blocks.BONE_BLOCK.defaultBlockState())
						: Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
			}
		}
		place(level, box, c, x, y, z, Blocks.ENCHANTING_TABLE.defaultBlockState());
		place(level, box, c, x + 1, y, z - 1, Blocks.SOUL_CAMPFIRE.defaultBlockState());
		place(level, box, c, x + 1, y, z + 1, Blocks.SOUL_CAMPFIRE.defaultBlockState());
		place(level, box, c, x, y, z - 2, Blocks.LECTERN.defaultBlockState());
		place(level, box, c, x, y + 3, z, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		place(level, box, c, x + 2, y + 2, z + 2, AstaItems.GRIMOIRE_ASH.defaultBlockState());
		BlockPos chest = archiveChestPos();
		if (inChunk(box, chest.getX(), chest.getZ())) {
			level.setBlock(chest, Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST), 2);
			if (level.getBlockEntity(chest) instanceof ChestBlockEntity be) {
				be.setLootTable(BuiltInLootTables.BASTION_TREASURE, seed ^ 0xA2C41FEL);
			}
		}
		// a Fallen Mage keeps the archive
		int gx = x + 2, gz = z;
		if (inChunk(box, gx, gz)) {
			FallenMage m = AstaItems.FALLEN_MAGE.create(level.getLevel());
			if (m != null) {
				m.moveTo(gx + 0.5, y, gz + 0.5, -90f, 0f);
				m.finalizeSpawn(level, level.getCurrentDifficultyAt(c.set(gx, y, gz)), MobSpawnType.STRUCTURE, null);
				m.setKind(2);
				m.setPersistenceRequired();
				level.addFreshEntityWithPassengers(m);
			}
		}
	}

	private static void place(WorldGenLevel level, BoundingBox box, BlockPos.MutableBlockPos c, int x, int y, int z, BlockState state) {
		if (!inChunk(box, x, z)) {
			return;
		}
		level.setBlock(c.set(x, y, z), state, 2);
	}

	private static boolean inChunk(BoundingBox box, int x, int z) {
		return x >= box.minX() && x <= box.maxX() && z >= box.minZ() && z <= box.maxZ();
	}
}
