package com.projecthero.mod.leviathan.worldgen;

import com.projecthero.mod.leviathan.LeviathanEntityTypes;
import com.projecthero.mod.leviathan.LeviathanGuards;
import com.projecthero.mod.leviathan.block.GlowNodeBlock;
import com.projecthero.mod.leviathan.block.GlowNodeBlockEntity;
import com.projecthero.mod.leviathan.block.LeviathanBlocks;
import com.projecthero.mod.leviathan.block.ReliquarySealBlock;
import com.projecthero.mod.leviathan.block.RiptideVentBlock;
import com.projecthero.mod.leviathan.entity.BoneLeviathanBoss;
import com.projecthero.mod.loot.HeroVault;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * v0.18.7: draws the whole <b>Leviathan's Graveyard</b> on a {@link GraveCanvas}. Local coordinates: {@code y = 0} is the
 * seabed, the jaw faces local north (-z) and the skeleton runs south (+z) about 125 blocks, half sunk in a trench of
 * flattened silt with open water up to {@code y = 16}. Mobs are spawned only by the chunk that holds their feet.
 * <ol>
 * <li><b>The Maw</b> (z -8..6): the open jaw, teeth up and down, a 3-high flooded gap to swim in.</li>
 * <li><b>The Skull Chamber</b> (z 8..20, floor y 0): an air pocket behind a warped door; five Glow Nodes on coloured
 * pedestals and the Litany Mural (the puzzle); a ladder up the back corner to the Bone Seal hatch and the <b>secret
 * chamber</b> in the crown (y 9..10: a Tier 4 Hero Vault and a chest).</li>
 * <li><b>The Neck</b> (z 23..34): a flooded vertebra tunnel; three Riptide Vents shove swimmers into magma pits.</li>
 * <li><b>The Rib Halls</b> (z 35..63, floor y -3): the flooded nave under the ribs (kelp, sea pickles, bone pillars, the
 * cult's skull shrine) with two air-pocket rooms: the Cult Quarters (west) and the Ossuary (east).</li>
 * <li><b>The Heart Cavern</b> (z 64..90, floor y -7): a fleshy domed air pocket, the heart pool at its centre, the
 * <b>Bone Leviathan</b>.</li>
 * <li><b>The Reliquary</b> (z 88..96): two Reliquary Seals (Tier 4 Hero Vaults once the Leviathan falls).</li>
 * <li>The tail runs on into the silt to z 118; four bone flippers splay over the seabed.</li>
 * </ol>
 */
public final class GraveyardBuilder {
	public static final GraveyardBuilder INSTANCE = new GraveyardBuilder();

	public final int minX = -17;
	public final int maxX = 17;
	public final int minY = -10;
	public final int maxY = 16;
	public final int minZ = -11;
	public final int maxZ = 119;

	/** The nave's floor block y (stand at y + 1). */
	public static final int NAVE_F = -3;
	/** The Heart Cavern's floor block y (stand at y + 1). */
	public static final int HEART_F = -7;
	public static final int HEART_Z = 77;
	public static final BlockPos BOSS_HOME = new BlockPos(0, -8, HEART_Z);
	public static final int POOL_R2 = 15;

	public static final BlockPos SKULL_FRONT_DOOR = new BlockPos(0, 1, 7);
	public static final BlockPos SKULL_BACK_DOOR = new BlockPos(0, 1, 21);
	public static final BlockPos HEART_DOOR = new BlockPos(0, -2, 66);
	public static final BlockPos WEST_DOOR = new BlockPos(-4, -2, 42);
	public static final BlockPos EAST_DOOR = new BlockPos(4, -2, 52);
	/** The five Glow Nodes (on their pedestals one block below). */
	public static final BlockPos[] NODES = { new BlockPos(-4, 2, 16), new BlockPos(-2, 2, 14), new BlockPos(0, 2, 13), new BlockPos(2, 2, 14),
			new BlockPos(4, 2, 16) };
	/** Litany Mural slot k (k = 0 is first in the order: leftmost as you face the back wall). */
	public static final int[] MURAL_X = { 2, 0, -2 };
	public static final int MURAL_Z = 21;
	public static final BlockPos HATCH = new BlockPos(5, 8, 20);
	public static final BlockPos SECRET_VAULT = new BlockPos(0, 9, 15);
	public static final BlockPos SECRET_CHEST = new BlockPos(-2, 9, 15);
	public static final BlockPos[] VENTS = { new BlockPos(-2, 2, 25), new BlockPos(-2, 2, 28), new BlockPos(-2, 2, 31) };
	public static final BlockPos[] RELIQUARY = { new BlockPos(-2, -6, 95), new BlockPos(2, -6, 95) };
	public static final BlockPos WEST_BARREL = new BlockPos(-8, -2, 44);
	public static final BlockPos EAST_CHEST = new BlockPos(8, -2, 55);

	/** The pedestal colours (concrete), indexed by the colour number a pedestal shows. */
	public static final Block[] COLOURS = { Blocks.CYAN_CONCRETE, Blocks.MAGENTA_CONCRETE, Blocks.LIME_CONCRETE, Blocks.ORANGE_CONCRETE,
			Blocks.YELLOW_CONCRETE };

	private GraveyardBuilder() {
	}

	// ---------------------------------------------------------------- the puzzle, from the seed

	/** Which colour each of the five pedestals shows (a permutation of 0..4 from the seed). */
	public static int[] pedestalColours(GraveCanvas c) {
		int[] o = { 0, 1, 2, 3, 4 };
		for (int i = 4; i > 0; i--) {
			int j = (int) (c.noise(i, 0, 600 + i) * (i + 1));
			int t = o[i];
			o[i] = o[j];
			o[j] = t;
		}
		return o;
	}

	/** The Litany: the three pedestals (indices into {@link #NODES}) to touch, in order. */
	public static int[] litany(GraveCanvas c) {
		int[] o = { 0, 1, 2, 3, 4 };
		for (int i = 4; i > 0; i--) {
			int j = (int) (c.noise(i, 0, 700 + i) * (i + 1));
			int t = o[i];
			o[i] = o[j];
			o[j] = t;
		}
		return new int[] { o[0], o[1], o[2] };
	}

	// ---------------------------------------------------------------- palettes

	private BlockState bone(GraveCanvas c, int x, int y, int z, Direction.Axis axis) {
		double n = c.noise(x, y, z, 11);
		if (n < 0.80) {
			return Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
		}
		if (n < 0.90) {
			return Blocks.CALCITE.defaultBlockState();
		}
		if (n < 0.95) {
			return Blocks.DRIPSTONE_BLOCK.defaultBlockState();
		}
		return Blocks.DEAD_BRAIN_CORAL_BLOCK.defaultBlockState(); // barnacles
	}

	private BlockState bone(GraveCanvas c, int x, int y, int z) {
		return bone(c, x, y, z, Direction.Axis.Y);
	}

	private BlockState silt(GraveCanvas c, int x, int z) {
		double n = c.noise(x, z, 21);
		return n < 0.5 ? Blocks.SAND.defaultBlockState() : n < 0.75 ? Blocks.GRAVEL.defaultBlockState()
				: n < 0.87 ? Blocks.CLAY.defaultBlockState() : Blocks.MUD.defaultBlockState();
	}

	private BlockState flesh(GraveCanvas c, int x, int y, int z) {
		if (Math.floorMod(z, 4) == 1) {
			return bone(c, x, y, z, Direction.Axis.X); // the rib bands of the heart's cage
		}
		double n = c.noise(x, y, z, 31);
		return n < 0.55 ? Blocks.NETHER_WART_BLOCK.defaultBlockState() : n < 0.92 ? Blocks.RED_NETHER_BRICKS.defaultBlockState()
				: Blocks.SHROOMLIGHT.defaultBlockState();
	}

	private BlockState hallFloor(GraveCanvas c, int x, int z) {
		double n = c.noise(x, z, 41);
		return n < 0.4 ? Blocks.PRISMARINE_BRICKS.defaultBlockState() : n < 0.6 ? Blocks.DARK_PRISMARINE.defaultBlockState() : silt(c, x, z);
	}

	private static BlockState wet(BlockState s) {
		return s.hasProperty(BlockStateProperties.WATERLOGGED) ? s.setValue(BlockStateProperties.WATERLOGGED, true) : s;
	}

	// ---------------------------------------------------------------- build

	public void build(GraveCanvas c) {
		clearing(c);
		approach(c);
		skull(c);
		neck(c);
		ribHalls(c);
		heartCavern(c);
		reliquary(c);
		spine(c);
		tail(c);
		flippers(c);
		guards(c);
	}

	/** The trench: flattened silt at y 0 over a silt bed, open water up to the top of the box. */
	private void clearing(GraveCanvas c) {
		for (int x = minX + 1; x <= maxX - 1; x++) {
			for (int z = minZ + 1; z <= maxZ - 1; z++) {
				for (int y = minY + 1; y <= -5; y++) {
					BlockState here = c.get(x, y, z);
					if (here.isAir() || !here.getFluidState().isEmpty()) {
						c.set(x, y, z, Blocks.STONE.defaultBlockState()); // no caves or water under the air pockets
					}
				}
				for (int y = -4; y <= -1; y++) {
					c.set(x, y, z, silt(c, x + y * 3, z));
				}
				c.set(x, 0, z, silt(c, x, z));
				for (int y = 1; y <= maxY - 1; y++) {
					c.set(x, y, z, Blocks.WATER.defaultBlockState());
				}
				double n = c.noise(x, z, 51);
				if (n < 0.06) {
					c.set(x, 1, z, Blocks.SEAGRASS);
				} else if (n < 0.075) {
					c.set(x, 1, z, wet(Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 1 + (int) (n * 100) % 4)));
				}
			}
		}
	}

	/** Four bone posts with sea lanterns lead the way to the jaw. */
	private void approach(GraveCanvas c) {
		for (int[] p : new int[][] { { -5, -10 }, { 5, -10 }, { -6, -5 }, { 6, -5 } }) {
			c.fill(p[0], 1, p[1], p[0], 3, p[1], Blocks.BONE_BLOCK);
			c.set(p[0], 4, p[1], Blocks.SEA_LANTERN);
			c.set(p[0], 5, p[1], Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 8));
		}
	}

	// ---------------------------------------------------------------- the skull

	private static double pow4(double v) {
		return v * v * v * v;
	}

	private boolean inCranium(int x, int y, int z) {
		return pow4(x / 8.5) + pow4((y - 5) / 8.5) + pow4((z - 14) / 8.5) <= 1.0;
	}

	private boolean inSnout(int x, int y, int z) {
		return z <= 7 && pow4(x / 5.5) + pow4((y - 6) / 2.6) + pow4(z / 6.6) <= 1.0;
	}

	private void skull(GraveCanvas c) {
		// lower jaw: a slab on the seabed with teeth jutting up along its rim
		c.fill(-5, -1, -8, 5, 0, 6, a -> bone(c, a[0], a[1], a[2], Direction.Axis.Z));
		// cranium + snout (upper jaw)
		c.fill(-9, -3, -7, 9, 14, 23, a -> inCranium(a[0], a[1], a[2]) || inSnout(a[0], a[1], a[2]) ? bone(c, a[0], a[1], a[2]) : null);
		// the mouth gap: y 1..3 under the snout, the jaw floor below
		c.water(-4, 1, -8, 4, 3, 5);
		for (int z = -7; z <= 5; z += 2) {
			for (int x : new int[] { -5, -4, 4, 5 }) {
				if (c.noise(x, z, 61) < 0.75) {
					c.set(x, 1, z, wet(Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP)));
				}
			}
		}
		// upper teeth hanging from the snout's rim
		for (int z = -6; z <= 4; z += 2) {
			for (int x : new int[] { -4, 4 }) {
				c.set(x, 3, z, wet(Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.DOWN)));
				if (c.noise(x, z, 62) < 0.5) {
					c.set(x, 2, z, wet(Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.DOWN)));
				}
			}
		}
		// nostrils
		c.water(-3, 8, -4, -2, 8, -3);
		c.water(2, 8, -4, 3, 8, -3);
		// eye sockets: dark recesses with glowing eyes deep inside
		for (int s : new int[] { -1, 1 }) {
			c.water(s * 4, 7, 6, s * 5, 8, 6);
			c.fill(s * 4, 7, 7, s * 5, 8, 7, Blocks.SEA_LANTERN);
		}
		// horns sweeping back and up from the crown
		for (int s : new int[] { -1, 1 }) {
			for (int i = 0; i <= 8; i++) {
				int x = s * (6 + i / 3), y = 11 + Math.min(4, i / 2), z = 18 + i;
				c.set(x, y, z, bone(c, x, y, z, Direction.Axis.Z));
			}
		}
		// the Skull Chamber (air)
		c.air(-6, 1, 8, 6, 7, 20);
		c.fill(-6, 0, 8, 6, 0, 20, a -> (Math.abs(a[0]) + Math.abs(a[2] - 14)) % 3 == 0 ? Blocks.DARK_PRISMARINE.defaultBlockState()
				: (a[0] + a[2]) % 2 == 0 ? Blocks.PRISMARINE_BRICKS.defaultBlockState() : Blocks.BONE_BLOCK.defaultBlockState());
		// front door from the Maw (the opening in the outer wall is water; the door holds it back)
		c.water(0, 1, 6, 0, 2, 6);
		c.door(SKULL_FRONT_DOOR.getX(), SKULL_FRONT_DOOR.getY(), SKULL_FRONT_DOOR.getZ(), Blocks.WARPED_DOOR, Direction.SOUTH);
		// back door to the Neck
		c.water(0, 1, 22, 0, 2, 22);
		c.door(SKULL_BACK_DOOR.getX(), SKULL_BACK_DOOR.getY(), SKULL_BACK_DOOR.getZ(), Blocks.WARPED_DOOR, Direction.NORTH);
		// light: soul lanterns hung from the dome, candles round the room
		for (int[] l : new int[][] { { -4, 10 }, { 4, 10 }, { -4, 18 }, { 4, 18 }, { 0, 10 } }) {
			c.set(l[0], 7, l[1], Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		}
		for (int[] l : new int[][] { { -6, 9 }, { 6, 9 }, { -6, 19 } }) {
			c.set(l[0], 1, l[1], Blocks.CYAN_CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
		}
		// the Litany puzzle: five Glow Nodes on coloured pedestals...
		int[] colours = pedestalColours(c);
		int[] litany = litany(c);
		for (int i = 0; i < NODES.length; i++) {
			BlockPos n = NODES[i];
			c.set(n.getX(), n.getY() - 1, n.getZ(), COLOURS[colours[i]]);
			c.set(n.getX(), n.getY(), n.getZ(), LeviathanBlocks.GLOW_NODE.defaultBlockState());
			int order = -1;
			for (int k = 0; k < litany.length; k++) {
				if (litany[k] == i) {
					order = k;
				}
			}
			BlockPos p = c.at(n.getX(), n.getY(), n.getZ());
			if (c.inClip(p) && c.level.getBlockEntity(p) instanceof GlowNodeBlockEntity be) {
				be.setOrder(order);
			}
		}
		// ...and the Litany Mural on the back wall: three colours, read left to right as you face it
		c.fill(-4, 4, MURAL_Z, 4, 8, MURAL_Z, Blocks.DARK_PRISMARINE);
		for (int k = 0; k < 3; k++) {
			int x = MURAL_X[k];
			c.fill(x, 5, MURAL_Z, x, 6, MURAL_Z, COLOURS[colours[litany[k]]]);
			c.set(x, 7, MURAL_Z, Blocks.SEA_LANTERN);
			c.set(x, 4, MURAL_Z, Blocks.PRISMARINE_BRICKS);
		}
		for (int x : new int[] { -3, -1, 1, 3 }) {
			c.set(x, 6, MURAL_Z, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
		}
		// the ladder up the back corner and the Bone Seal hatch
		for (int y = 1; y <= 7; y++) {
			c.set(HATCH.getX(), y, HATCH.getZ(), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
		}
		c.set(HATCH.getX(), HATCH.getY(), HATCH.getZ(), LeviathanBlocks.BONE_SEAL);
		// the secret chamber in the crown
		c.air(-3, 9, 14, 3, 10, 19);
		c.air(4, 9, 19, 5, 10, 20);
		c.fill(-3, 8, 14, 5, 8, 20, a -> a[0] == HATCH.getX() && a[2] == HATCH.getZ() ? null
				: (a[0] + a[2]) % 2 == 0 ? Blocks.GOLD_BLOCK.defaultBlockState() : Blocks.DARK_PRISMARINE.defaultBlockState());
		c.set(-3, 10, 14, Blocks.OCHRE_FROGLIGHT);
		c.set(3, 10, 14, Blocks.VERDANT_FROGLIGHT);
		c.set(-3, 10, 19, Blocks.PEARLESCENT_FROGLIGHT);
		BlockPos v = c.at(SECRET_VAULT.getX(), SECRET_VAULT.getY(), SECRET_VAULT.getZ());
		if (c.inClip(v)) {
			HeroVault.place(c.level, v, 4, c.dir(Direction.SOUTH));
		}
		c.container(SECRET_CHEST.getX(), SECRET_CHEST.getY(), SECRET_CHEST.getZ(),
				Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH), GraveCanvas.table("chests/leviathan_secret"));
		c.set(2, 9, 15, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 0));
	}

	// ---------------------------------------------------------------- the neck

	private void neck(GraveCanvas c) {
		for (int z = 23; z <= 34; z++) {
			// vertebra rings round the tunnel
			if (z % 3 == 0) {
				for (int x = -3; x <= 3; x++) {
					for (int y = -1; y <= 6; y++) {
						if (Math.abs(x) == 3 || y == -1 || y == 6) {
							c.set(x, y, z, bone(c, x, y, z, Direction.Axis.Z));
						}
					}
				}
			}
			for (int y = 0; y <= 5; y++) {
				c.set(-2, y, z, bone(c, -2, y, z));
				c.set(2, y, z, bone(c, 2, y, z));
			}
			c.fill(-1, 0, z, 1, 0, z, a -> bone(c, a[0], 0, a[2], Direction.Axis.Z));
			c.fill(-1, 5, z, 1, 5, z, a -> bone(c, a[0], 5, a[2], Direction.Axis.Z));
			c.water(-1, 1, z, 1, 4, z);
			if (z % 4 == 0) {
				c.set(0, 4, z, wet(Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.UP), true)));
			}
		}
		// the Riptide Vents (west wall) and the magma pits they shove you into (east)
		for (BlockPos vp : VENTS) {
			int z = vp.getZ();
			c.set(vp.getX(), vp.getY(), z, LeviathanBlocks.RIPTIDE_VENT.defaultBlockState().setValue(RiptideVentBlock.FACING, Direction.EAST));
			c.fill(2, -5, z - 1, 5, 4, z + 1, a -> bone(c, a[0], a[1], a[2]));
			c.water(2, 1, z - 1, 4, 3, z + 1);
			for (int x = 2; x <= 4; x++) {
				for (int dz = -1; dz <= 1; dz++) {
					c.set(x, -4, z + dz, Blocks.MAGMA_BLOCK);
					for (int y = -3; y <= 3; y++) {
						c.set(x, y, z + dz, Blocks.BUBBLE_COLUMN.defaultBlockState().setValue(BubbleColumnBlock.DRAG_DOWN, true));
					}
				}
			}
		}
	}

	// ---------------------------------------------------------------- the rib halls

	private void ribHalls(GraveCanvas c) {
		// dig the nave and lay its floor
		for (int z = 35; z <= 63; z++) {
			for (int x = -10; x <= 10; x++) {
				c.set(x, NAVE_F, z, hallFloor(c, x, z));
				for (int y = NAVE_F + 1; y <= 0; y++) {
					c.set(x, y, z, Blocks.WATER.defaultBlockState());
				}
			}
		}
		// the ribs: arcs from deep in the silt up to the spine
		for (int z = 37; z <= 61; z += 4) {
			for (int s : new int[] { -1, 1 }) {
				for (int y = -6; y <= -3; y++) {
					c.set(s * 12, y, z, bone(c, s * 12, y, z));
				}
				for (int i = 0; i <= 40; i++) {
					double t = i * Math.PI / 80;
					int x = (int) Math.round(s * 12 * Math.cos(t));
					int y = (int) Math.round(-3 + 14 * Math.sin(t));
					c.set(x, y, z, bone(c, x, y, z));
				}
			}
		}
		// bone pillars
		for (int z : new int[] { 39, 47, 59 }) {
			for (int x : new int[] { -6, 6 }) {
				if ((x < 0 && z >= 38 && z <= 46) || (x > 0 && z >= 48 && z <= 56)) {
					continue;
				}
				for (int y = NAVE_F + 1; y <= 7; y++) {
					c.set(x, y, z, bone(c, x, y, z));
				}
				c.set(x, 8, z, Blocks.SEA_LANTERN);
			}
		}
		// kelp, sea pickles and glow lichen over the nave floor
		for (int z = 35; z <= 63; z++) {
			for (int x = -10; x <= 10; x++) {
				double n = c.noise(x, z, 71);
				if (n < 0.07) {
					int h = 2 + (int) (c.noise(x, z, 72) * 5);
					for (int y = NAVE_F + 1; y < NAVE_F + h; y++) {
						c.set(x, y, z, Blocks.KELP_PLANT);
					}
					c.set(x, NAVE_F + h, z, Blocks.KELP);
				} else if (n < 0.12) {
					c.set(x, NAVE_F + 1, z, wet(Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 1 + (int) (n * 1000) % 4)));
				} else if (n < 0.16) {
					c.set(x, NAVE_F + 1, z, wet(Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true)));
				}
			}
		}
		// the cult's skull shrine in the middle of the nave
		c.fill(-1, NAVE_F + 1, 49, 1, NAVE_F + 1, 51, Blocks.BONE_BLOCK);
		c.set(0, NAVE_F + 2, 50, Blocks.BONE_BLOCK);
		c.set(0, NAVE_F + 3, 50, Blocks.SEA_LANTERN);
		for (int[] s : new int[][] { { -1, 49, 6 }, { 1, 49, 10 }, { -1, 51, 2 }, { 1, 51, 14 }, { 0, 49, 8 } }) {
			c.set(s[0], NAVE_F + 2, s[1], wet(Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, s[2])));
		}
		cultRoom(c, -9, -4, 38, 46, WEST_DOOR, Direction.EAST);
		cultRoom(c, 4, 9, 48, 56, EAST_DOOR, Direction.WEST);
		// Cult Quarters: dried-kelp bunks, a barrel of plunder
		for (int z = 39; z <= 45; z += 3) {
			c.fill(-8, NAVE_F + 1, z, -7, NAVE_F + 1, z, Blocks.DRIED_KELP_BLOCK);
		}
		c.container(WEST_BARREL.getX(), WEST_BARREL.getY(), WEST_BARREL.getZ(),
				Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), GraveCanvas.table("chests/vault_tier3"));
		// the Ossuary: skulls on shelves, the cult's chest of offerings
		for (int z = 49; z <= 55; z += 2) {
			c.set(8, NAVE_F + 2, z, Blocks.BONE_BLOCK);
			c.set(8, NAVE_F + 3, z, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 4));
		}
		c.container(EAST_CHEST.getX(), EAST_CHEST.getY(), EAST_CHEST.getZ(),
				Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST), GraveCanvas.table("chests/vault_tier3"));
	}

	/** An air-pocket room of dark prismarine and bone inside the ribs, with a warped door in its {@code doorSide} wall. */
	private void cultRoom(GraveCanvas c, int x0, int x1, int z0, int z1, BlockPos door, Direction facing) {
		c.fill(x0, NAVE_F, z0, x1, NAVE_F + 5, z1, a -> (a[0] == x0 || a[0] == x1) && (a[2] == z0 || a[2] == z1)
				? Blocks.BONE_BLOCK.defaultBlockState() : c.noise(a[0], a[1], a[2], 81) < 0.7 ? Blocks.DARK_PRISMARINE.defaultBlockState()
						: Blocks.PRISMARINE_BRICKS.defaultBlockState());
		c.air(x0 + 1, NAVE_F + 1, z0 + 1, x1 - 1, NAVE_F + 4, z1 - 1);
		c.door(door.getX(), door.getY(), door.getZ(), Blocks.WARPED_DOOR, facing);
		int cx = (x0 + x1) / 2, cz = (z0 + z1) / 2;
		c.set(cx, NAVE_F + 4, cz, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		c.set(cx, NAVE_F + 1, z0 + 1, Blocks.CYAN_CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 2).setValue(CandleBlock.LIT, true));
	}

	// ---------------------------------------------------------------- the heart cavern

	private static boolean inHeart(int x, int y, int z) {
		if (y < HEART_F + 1) {
			return false;
		}
		double dx = x / 11.0, dy = (y - (HEART_F + 1)) / 14.0, dz = (z - HEART_Z) / 10.5;
		return dx * dx + dy * dy + dz * dz < 1.0;
	}

	private static boolean inHeartShell(int x, int y, int z) {
		if (y < HEART_F - 1) {
			return false;
		}
		double dx = x / 13.0, dy = (y - (HEART_F + 1)) / 16.0, dz = (z - HEART_Z) / 12.5;
		return dx * dx + dy * dy + dz * dz < 1.0;
	}

	private void heartCavern(GraveCanvas c) {
		c.fill(-14, HEART_F - 1, 63, 14, 12, 91, a -> inHeartShell(a[0], a[1], a[2]) && !inHeart(a[0], a[1], a[2])
				? (a[1] <= HEART_F ? Blocks.DARK_PRISMARINE.defaultBlockState() : flesh(c, a[0], a[1], a[2])) : null);
		c.fill(-12, HEART_F + 1, 65, 12, 8, 89, a -> inHeart(a[0], a[1], a[2]) ? Blocks.AIR.defaultBlockState() : null);
		// the floor: bone and dark prismarine, a ring of sea lanterns, the heart pool in the middle
		for (int x = -11; x <= 11; x++) {
			for (int z = 66; z <= 88; z++) {
				if (!inHeart(x, HEART_F + 1, z)) {
					continue;
				}
				int dz = z - HEART_Z;
				int r2 = x * x + dz * dz;
				if (r2 <= POOL_R2) {
					c.set(x, HEART_F - 2, z, Blocks.DARK_PRISMARINE);
					c.set(x, HEART_F - 1, z, Blocks.WATER.defaultBlockState());
					c.set(x, HEART_F, z, Blocks.WATER.defaultBlockState());
				} else if (r2 <= 25) {
					c.set(x, HEART_F, z, Blocks.PRISMARINE_BRICKS);
				} else if (r2 >= 34 && r2 <= 38 && (x == 0 || dz == 0 || Math.abs(x) == Math.abs(dz))) {
					c.set(x, HEART_F, z, Blocks.SEA_LANTERN);
				} else {
					c.set(x, HEART_F, z, c.noise(x, z, 91) < 0.6 ? Blocks.BONE_BLOCK.defaultBlockState() : Blocks.DARK_PRISMARINE.defaultBlockState());
				}
			}
		}
		// weeping arteries hanging from the dome
		for (int i = 0; i < 18; i++) {
			int x = (int) Math.round((c.noise(i, 0, 92) - 0.5) * 18);
			int z = HEART_Z + (int) Math.round((c.noise(i, 0, 93) - 0.5) * 16);
			int top = HEART_F + 1;
			while (top < 9 && inHeart(x, top + 1, z)) {
				top++;
			}
			if (top <= HEART_F + 4) {
				continue;
			}
			int len = 2 + (int) (c.noise(i, 0, 94) * 4);
			for (int k = 0; k < len; k++) {
				c.set(x, top - k, z, k == len - 1 ? Blocks.WEEPING_VINES : Blocks.WEEPING_VINES_PLANT);
			}
		}
		// the door in from the nave and the steps down
		c.water(-1, -2, 64, 1, -1, 65);
		c.fill(-2, -3, 64, 2, -3, 65, a -> hallFloor(c, a[0], a[2]));
		c.door(HEART_DOOR.getX(), HEART_DOOR.getY(), HEART_DOOR.getZ(), Blocks.WARPED_DOOR, Direction.SOUTH);
		c.fill(-1, -3, 67, 1, -3, 68, Blocks.PRISMARINE_BRICKS);
		c.air(-1, -2, 67, 1, 0, 68);
		for (int k = 0; k < 3; k++) {
			int z = 69 + k, y = -4 - k;
			c.fill(-1, HEART_F, z, 1, y - 1, z, Blocks.PRISMARINE_BRICKS);
			c.fill(-1, y, z, 1, y, z, Blocks.PRISMARINE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
			c.air(-1, y + 1, z, 1, y + 3, z);
		}
		c.fill(-1, HEART_F, 67, 1, -4, 68, Blocks.PRISMARINE_BRICKS);
		// the boss
		BlockPos home = c.at(BOSS_HOME.getX(), BOSS_HOME.getY(), BOSS_HOME.getZ());
		if (c.inClip(home)) {
			BoneLeviathanBoss boss = LeviathanEntityTypes.BONE_LEVIATHAN.create(c.level.getLevel());
			if (boss != null) {
				float yaw = c.yaw(Direction.NORTH);
				boss.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, yaw, 0f);
				boss.setYHeadRot(yaw);
				boss.setYBodyRot(yaw);
				boss.setHome(home);
				boss.finalizeSpawn(c.level, c.level.getCurrentDifficultyAt(home), MobSpawnType.STRUCTURE, null);
				boss.setPersistenceRequired();
				c.level.addFreshEntityWithPassengers(boss);
			}
		}
	}

	private void reliquary(GraveCanvas c) {
		c.fill(-4, HEART_F, 88, 4, -2, 96, a -> c.noise(a[0], a[1], a[2], 101) < 0.6 ? Blocks.PRISMARINE_BRICKS.defaultBlockState()
				: bone(c, a[0], a[1], a[2]));
		c.air(-3, HEART_F + 1, 89, 3, -3, 95);
		c.air(-1, HEART_F + 1, 86, 1, HEART_F + 3, 89);
		c.fill(-3, HEART_F, 89, 3, HEART_F, 95, a -> (a[0] + a[2]) % 2 == 0 ? Blocks.DARK_PRISMARINE.defaultBlockState() : Blocks.GOLD_BLOCK.defaultBlockState());
		for (BlockPos r : RELIQUARY) {
			c.set(r.getX(), r.getY(), r.getZ(), LeviathanBlocks.RELIQUARY_SEAL.defaultBlockState().setValue(ReliquarySealBlock.FACING, Direction.NORTH));
		}
		c.set(0, HEART_F + 1, 93, Blocks.DARK_PRISMARINE);
		c.set(0, HEART_F + 2, 93, Blocks.SHROOMLIGHT);
		c.set(-3, -3, 89, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		c.set(3, -3, 89, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		c.set(0, -3, 95, Blocks.OCHRE_FROGLIGHT);
	}

	// ---------------------------------------------------------------- spine, tail, flippers

	/** The spine's height over local {@code z}. */
	public static int spineY(int z) {
		if (z < 35) {
			return 6 + (int) Math.round((z - 23) * 0.4);
		}
		if (z <= 64) {
			return 11;
		}
		if (z <= 90) {
			return 12;
		}
		return (int) Math.round(12 - (z - 90) * 14.0 / 28.0);
	}

	private void spine(GraveCanvas c) {
		for (int z = 35; z <= 117; z++) {
			int sy = spineY(z);
			if (z % 3 == 0) {
				for (int x = -1; x <= 1; x++) {
					for (int y = sy - 1; y <= sy + 1; y++) {
						c.set(x, y, z, bone(c, x, y, z, Direction.Axis.Z));
					}
				}
				int h = 2 + (int) (c.noise(0, z, 111) * 3);
				for (int y = sy + 2; y <= Math.min(maxY - 1, sy + 1 + h); y++) {
					c.set(0, y, z, bone(c, 0, y, z));
				}
				c.set(-2, sy, z, bone(c, -2, sy, z, Direction.Axis.X));
				c.set(2, sy, z, bone(c, 2, sy, z, Direction.Axis.X));
			} else {
				c.set(0, sy, z, bone(c, 0, sy, z, Direction.Axis.Z));
			}
		}
	}

	private void tail(GraveCanvas c) {
		// the fluke: bone rays fanning out over the silt at the tail's end
		for (int s : new int[] { -1, 1 }) {
			for (int ray = 0; ray < 3; ray++) {
				for (int i = 0; i <= 8; i++) {
					int x = s * (1 + i * (ray + 2) / 3), z = 110 + i, y = 0 + (i < 3 ? 1 : 0);
					if (z <= maxZ - 1 && Math.abs(x) <= maxX - 1) {
						c.set(x, y, z, bone(c, x, y, z, Direction.Axis.Z));
					}
				}
			}
		}
	}

	private void flippers(GraveCanvas c) {
		for (int[] f : new int[][] { { 35, -1 }, { 35, 1 }, { 92, -1 }, { 92, 1 } }) {
			int z0 = f[0], s = f[1];
			for (int ray = -2; ray <= 2; ray++) {
				for (int i = 0; i <= 5; i++) {
					int x = s * (12 + i), z = z0 + ray * (i + 1) / 2, y = i < 2 ? 1 : 0;
					if (Math.abs(x) <= maxX - 1) {
						c.set(x, y + 1, z, bone(c, x, y + 1, z, Direction.Axis.X));
					}
				}
			}
		}
	}

	// ---------------------------------------------------------------- guards

	private void guard(GraveCanvas c, LeviathanGuards.Role role, int x, int y, int z, Direction facing, int leash) {
		if (c.level == null) {
			return;
		}
		BlockPos p = c.at(x, y, z);
		if (!c.inClip(p)) {
			return;
		}
		LeviathanGuards.spawn(c.level, role, p, c.yaw(facing), leash);
	}

	private void guards(GraveCanvas c) {
		// outside the jaw: the deep's own guardians, and two cultists keeping the Maw
		guard(c, LeviathanGuards.Role.GUARDIAN, -7, 5, -6, Direction.NORTH, 12);
		guard(c, LeviathanGuards.Role.GUARDIAN, 7, 6, 0, Direction.NORTH, 12);
		guard(c, LeviathanGuards.Role.CULTIST, -1, 1, -2, Direction.NORTH, 8);
		guard(c, LeviathanGuards.Role.CULTIST, 1, 1, 3, Direction.NORTH, 8);
		// the Skull Chamber
		guard(c, LeviathanGuards.Role.PRIEST, 0, 1, 18, Direction.NORTH, 6);
		guard(c, LeviathanGuards.Role.CULTIST, -4, 1, 10, Direction.EAST, 6);
		guard(c, LeviathanGuards.Role.BONEMASK, 4, 1, 10, Direction.WEST, 6);
		// the Rib Halls
		guard(c, LeviathanGuards.Role.CULTIST, -3, NAVE_F + 1, 44, Direction.NORTH, 10);
		guard(c, LeviathanGuards.Role.CULTIST, 3, NAVE_F + 1, 40, Direction.NORTH, 10);
		guard(c, LeviathanGuards.Role.CULTIST, -2, NAVE_F + 1, 58, Direction.NORTH, 10);
		guard(c, LeviathanGuards.Role.BONEMASK, 2, NAVE_F + 1, 60, Direction.NORTH, 10);
		guard(c, LeviathanGuards.Role.GUARDIAN, 0, 4, 44, Direction.NORTH, 12);
		guard(c, LeviathanGuards.Role.GUARDIAN, 0, 5, 56, Direction.NORTH, 12);
		guard(c, LeviathanGuards.Role.CULTIST, -7, NAVE_F + 1, 41, Direction.EAST, 4);
		guard(c, LeviathanGuards.Role.BONEMASK, -6, NAVE_F + 1, 44, Direction.EAST, 4);
		guard(c, LeviathanGuards.Role.PRIEST, 6, NAVE_F + 1, 52, Direction.WEST, 4);
		guard(c, LeviathanGuards.Role.CULTIST, 7, NAVE_F + 1, 50, Direction.WEST, 4);
	}
}
