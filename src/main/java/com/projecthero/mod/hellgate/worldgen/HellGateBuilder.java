package com.projecthero.mod.hellgate.worldgen;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.hellgate.HellGateEntityTypes;
import com.projecthero.mod.hellgate.HellGateGuards;
import com.projecthero.mod.hellgate.block.BrittleBasaltBlock;
import com.projecthero.mod.hellgate.block.HellGateBlocks;
import com.projecthero.mod.hellgate.block.HellVaultSealBlock;
import com.projecthero.mod.hellgate.block.InfernalContractBlock;
import com.projecthero.mod.hellgate.block.InfernalGateBlock;
import com.projecthero.mod.hellgate.block.SoulChainAnchorBlock;
import com.projecthero.mod.hellgate.entity.MephistoBoss;
import com.projecthero.mod.hideout.worldgen.HideoutCanvas;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.7: draws the whole <b>Hell Gate</b> on a {@link HideoutCanvas} (local coordinates: the entrance faces local north,
 * {@code y = 0} is the floor block layer, feet stand at {@code y = 1}; every write rotated and clipped to the chunk being
 * generated; mobs spawned only by the chunk that holds their feet). Built from the Nether's own blocks -- polished blackstone
 * bricks, basalt, magma, crying obsidian, soul fire. The Gate runs south (+z):
 * <ol>
 * <li><b>Approach</b> (z -17..-1): a bridge over a lava moat between two burning towers.</li>
 * <li><b>Gate Courtyard</b> (z 3..27): a field of Hellfire Vents down the middle, soul-fire pits, the Warning at the Gate
 * lectern, demons, the damned and a brute gate warden.</li>
 * <li><b>Bridge of Ruin</b> (z 29..50): Brittle Basalt over the lava with one zig-zag solid path, Soul Chain Anchors in the
 * walls that yank you off it.</li>
 * <li><b>Soul-Cage Galleries</b> (z 52..76): two storeys of iron-barred soul cages (some of the damned still inside), anchors on
 * the pillars, vents in the aisle.</li>
 * <li><b>Hall of Contracts</b> (z 78..102): lecterns, the Ledger of Debts, six Infernal Contracts with their signs, the
 * Gate's Reckoning; the throne door (the puzzle opens it); the <b>secret room</b> behind the west wall (the Loose Brick under the
 * skull).</li>
 * <li><b>Throne Room</b> (z 104..136): lava channels, basalt pillars, the dais and throne; <b>Mephisto</b>.</li>
 * <li><b>Infernal Hoard</b> (z 138..145): three Sealed Infernal Hoards (Tier 4 Hero Vaults when he falls).</li>
 * </ol>
 */
public final class HellGateBuilder {
	public static final HellGateBuilder INSTANCE = new HellGateBuilder();

	public final int minX = -22;
	public final int maxX = 17;
	public final int minY = -7;
	public final int maxY = 23;
	public final int minZ = -18;
	public final int maxZ = 146;

	/** The Gate's year: a contract whose sealed year + term is at most this has run out. */
	public static final int RECKONING = 1000;
	public static final BlockPos LORD_HOME = new BlockPos(0, 1, 122);
	public static final BlockPos[] VAULTS = { new BlockPos(-2, 1, 144), new BlockPos(0, 1, 144), new BlockPos(2, 1, 144) };
	/** The six contracts: west side z 83/89/95, then east side. */
	public static final BlockPos[] CONTRACTS = { new BlockPos(-9, 1, 83), new BlockPos(-9, 1, 89), new BlockPos(-9, 1, 95),
			new BlockPos(9, 1, 83), new BlockPos(9, 1, 89), new BlockPos(9, 1, 95) };
	public static final BlockPos LEDGER = new BlockPos(0, 1, 80);
	public static final BlockPos LECTERN_WARNING = new BlockPos(3, 1, 5);
	public static final BlockPos LATCH = new BlockPos(-13, 2, 86);
	public static final BlockPos SECRET_CHEST = new BlockPos(-20, 1, 89);
	public static final BlockPos THRONE_GATE = new BlockPos(0, 3, 103);
	public static final BlockPos VAULT_GATE = new BlockPos(0, 2, 137);
	public static final BlockPos SECRET_GATE = new BlockPos(-13, 2, 89);
	/** Brittle Basalt spans the Bridge of Ruin: z 31..48, x -6..6, except the solid path ({@link #safe}). */
	public static final int BRIDGE_Z0 = 31;
	public static final int BRIDGE_Z1 = 48;
	public static final int[][] ANCHORS = { { -7, 2, 33, 0 }, { -7, 2, 39, 0 }, { -7, 2, 45, 0 }, { 7, 2, 36, 1 }, { 7, 2, 42, 1 },
			{ -8, 2, 58, 0 }, { -8, 2, 62, 0 }, { 8, 2, 63, 1 }, { 8, 2, 73, 1 } };

	public static final String[] SOULS = { "Johnny Blaze", "Vera Kell", "Old Tomas", "Lady Sable", "Brother Ash", "Marrow Jack",
			"Nell Fairweather", "Hollis Grey", "Ida Thorne", "Caspar Vane", "Mother Rook", "Dorian Pike" };
	public static final int[] TERMS = { 7, 13, 21, 40, 66, 99, 100, 150, 200, 250, 333 };
	public static final int[] TERMS_OWED = { 13, 21, 40, 66, 99, 100, 150, 200, 250, 333 };

	/** One Gate's contract puzzle: names (indices into {@link #SOULS}), sealed years, terms and which have run out. */
	public record Puzzle(int[] names, int[] sealed, int[] terms, boolean[] expired) {
	}

	private HellGateBuilder() {
	}

	/** The contract puzzle for this Gate (from the seed): exactly three of the six have run out. */
	public static Puzzle puzzle(HideoutCanvas c) {
		int[] order = { 0, 1, 2, 3, 4, 5 };
		shuffle(c, order, 700);
		boolean[] expired = new boolean[6];
		for (int i = 0; i < 3; i++) {
			expired[order[i]] = true;
		}
		int[] souls = new int[SOULS.length];
		for (int i = 0; i < souls.length; i++) {
			souls[i] = i;
		}
		shuffle(c, souls, 740);
		int[] names = new int[6];
		int[] sealed = new int[6];
		int[] terms = new int[6];
		for (int k = 0; k < 6; k++) {
			names[k] = souls[k];
			double r1 = c.noise(k, 1, 760 + k);
			double r2 = c.noise(k, 2, 780 + k);
			if (expired[k]) {
				int t = TERMS[(int) (r1 * TERMS.length) % TERMS.length];
				int hi = RECKONING - t;
				terms[k] = t;
				sealed[k] = 600 + (int) (r2 * (hi - 600 + 1));
			} else {
				int t = TERMS_OWED[(int) (r1 * TERMS_OWED.length) % TERMS_OWED.length];
				int lo = Math.max(600, RECKONING + 1 - t);
				int hi = 990;
				terms[k] = t;
				sealed[k] = lo + (int) (r2 * (hi - lo + 1));
			}
			sealed[k] = Math.min(sealed[k], 999);
		}
		return new Puzzle(names, sealed, terms, expired);
	}

	private static void shuffle(HideoutCanvas c, int[] a, int salt) {
		for (int i = a.length - 1; i > 0; i--) {
			int j = (int) (c.noise(i, 0, salt + i) * (i + 1)) % (i + 1);
			int t = a[i];
			a[i] = a[j];
			a[j] = t;
		}
	}

	/** Is local (x, z) on the Bridge of Ruin's solid path (or a landing)? */
	public static boolean safe(int x, int z) {
		if (z < BRIDGE_Z0 || z > BRIDGE_Z1) {
			return true;
		}
		if (z <= 34 && x == -4) {
			return true;
		}
		if (z == 34 && x >= -4 && x <= 3) {
			return true;
		}
		if (z >= 34 && z <= 38 && x == 3) {
			return true;
		}
		if (z == 38 && x >= -3 && x <= 3) {
			return true;
		}
		if (z >= 38 && z <= 42 && x == -3) {
			return true;
		}
		if (z == 42 && x >= -3 && x <= 4) {
			return true;
		}
		if (z >= 42 && z <= 46 && x == 4) {
			return true;
		}
		if (z == 46 && x >= 0 && x <= 4) {
			return true;
		}
		return z >= 46 && x == 0;
	}

	public void build(HideoutCanvas c) {
		foundation(c);
		approach(c);
		courtyard(c);
		bridge(c);
		galleries(c);
		secretRoom(c);
		hall(c);
		throne(c);
		hoard(c);
		openings(c);
		guards(c);
	}

	// ================================================================ palette

	private BlockState wall(HideoutCanvas c, int x, int y, int z) {
		double n = c.noise(x, y, z, 11);
		if (n < 0.04) {
			return Blocks.GILDED_BLACKSTONE.defaultBlockState();
		}
		if (n < 0.12) {
			return Blocks.BLACKSTONE.defaultBlockState();
		}
		if (n < 0.32) {
			return Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
		}
		return Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
	}

	private BlockState floor(HideoutCanvas c, int x, int y, int z) {
		double n = c.noise(x, y, z, 23);
		if (n < 0.1) {
			return Blocks.BLACKSTONE.defaultBlockState();
		}
		if (n < 0.16) {
			return Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
		}
		return Blocks.POLISHED_BLACKSTONE.defaultBlockState();
	}

	private BlockState ceiling(HideoutCanvas c, int x, int y, int z) {
		double n = c.noise(x, y, z, 37);
		if (n < 0.05) {
			return Blocks.SHROOMLIGHT.defaultBlockState();
		}
		return n < 0.5 ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.BASALT.defaultBlockState();
	}

	/** A hollow room: walls, floor, ceiling, air inside. */
	private void shell(HideoutCanvas c, int x0, int y0, int z0, int x1, int y1, int z1) {
		c.fill(x0, y0, z0, x1, y1, z1, a -> {
			int x = a[0], y = a[1], z = a[2];
			boolean edge = x == x0 || x == x1 || y == y0 || y == y1 || z == z0 || z == z1;
			if (!edge) {
				return Blocks.AIR.defaultBlockState();
			}
			if (y == y0) {
				return floor(c, x, y, z);
			}
			if (y == y1) {
				return ceiling(c, x, y, z);
			}
			return wall(c, x, y, z);
		});
	}

	/** Alternating merlons along the top of a wall line (x or z fixed). */
	private void crenels(HideoutCanvas c, int x0, int z0, int x1, int z1, int y) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
			for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
				if (((x + z) & 1) == 0) {
					c.set(x, y, z, Blocks.POLISHED_BLACKSTONE_BRICKS);
				}
			}
		}
	}

	private void pillar(HideoutCanvas c, int x, int z, int y0, int y1) {
		for (int y = y0; y <= y1; y++) {
			c.set(x, y, z, (y - y0) % 6 == 5 ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : Blocks.POLISHED_BASALT.defaultBlockState());
		}
	}

	private void brazier(HideoutCanvas c, int x, int y, int z, boolean soul) {
		c.set(x, y, z, Blocks.CHISELED_POLISHED_BLACKSTONE);
		c.set(x, y + 1, z, (soul ? Blocks.SOUL_CAMPFIRE : Blocks.CAMPFIRE).defaultBlockState().setValue(CampfireBlock.LIT, true)
				.setValue(CampfireBlock.SIGNAL_FIRE, false));
	}

	private void hangingLantern(HideoutCanvas c, int x, int yCeil, int z, int chain, boolean soul) {
		for (int i = 1; i <= chain; i++) {
			c.set(x, yCeil - i, z, Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y));
		}
		c.set(x, yCeil - chain - 1, z, (soul ? Blocks.SOUL_LANTERN : Blocks.LANTERN).defaultBlockState().setValue(LanternBlock.HANGING, true));
	}

	private void chains(HideoutCanvas c, int x, int yCeil, int z, int len) {
		for (int i = 1; i <= len; i++) {
			c.set(x, yCeil - i, z, Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y));
		}
	}

	private void soulPit(HideoutCanvas c, int cx, int cz) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				c.set(cx + dx, 0, cz + dz, Blocks.SOUL_SOIL);
				c.set(cx + dx, 1, cz + dz, Blocks.SOUL_FIRE);
			}
		}
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
					c.set(cx + dx, 1, cz + dz, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
				}
			}
		}
	}

	private void vent(HideoutCanvas c, int x, int z) {
		c.set(x, 0, z, HellGateBlocks.VENT.defaultBlockState());
	}

	private void anchor(HideoutCanvas c, int x, int y, int z, Direction facing) {
		c.set(x, y, z, HellGateBlocks.ANCHOR.defaultBlockState().setValue(SoulChainAnchorBlock.FACING, facing));
	}

	private void gate(HideoutCanvas c, int x0, int y0, int z0, int x1, int y1, int z1, InfernalGateBlock.Group g) {
		c.fill(x0, y0, z0, x1, y1, z1, HellGateBlocks.GATE.defaultBlockState().setValue(InfernalGateBlock.GROUP, g));
	}

	private BlockState bars(boolean ns) {
		return Blocks.IRON_BARS.defaultBlockState().setValue(CrossCollisionBlock.NORTH, ns).setValue(CrossCollisionBlock.SOUTH, ns)
				.setValue(CrossCollisionBlock.EAST, !ns).setValue(CrossCollisionBlock.WEST, !ns);
	}

	private BlockState fence(boolean ns) {
		return Blocks.NETHER_BRICK_FENCE.defaultBlockState().setValue(CrossCollisionBlock.NORTH, ns).setValue(CrossCollisionBlock.SOUTH, ns)
				.setValue(CrossCollisionBlock.EAST, !ns).setValue(CrossCollisionBlock.WEST, !ns);
	}

	private void lectern(HideoutCanvas c, BlockPos l, Direction facing, ItemStack book) {
		BlockPos at = c.at(l.getX(), l.getY(), l.getZ());
		if (!c.inClip(at)) {
			return;
		}
		c.set(l.getX(), l.getY(), l.getZ(), Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, facing).setValue(LecternBlock.HAS_BOOK, true));
		if (c.level.getBlockEntity(at) instanceof LecternBlockEntity lec) {
			lec.setBook(book);
		}
	}

	/** A waxed, glowing crimson wall sign facing local {@code facing} with up to four lines. */
	private void sign(HideoutCanvas c, int x, int y, int z, Direction facing, Component... lines) {
		BlockPos at = c.at(x, y, z);
		if (!c.inClip(at)) {
			return;
		}
		c.set(x, y, z, Blocks.CRIMSON_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, facing));
		if (c.level.getBlockEntity(at) instanceof SignBlockEntity s) {
			SignText t = new SignText().setColor(DyeColor.ORANGE).setHasGlowingText(true);
			for (int i = 0; i < lines.length && i < 4; i++) {
				t = t.setMessage(i, lines[i]);
			}
			// through NBT, not setText/setWaxed: during worldgen the sign has no level yet and those push a block update (crash)
			net.minecraft.resources.RegistryOps<net.minecraft.nbt.Tag> ops = c.level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
			SignText.DIRECT_CODEC.encodeStart(ops, t).result().ifPresent(tg -> {
				net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
				tag.put("front_text", tg);
				tag.put("back_text", tg.copy());
				tag.putBoolean("is_waxed", true);
				s.loadCustomOnly(tag, c.level.registryAccess());
			});
		}
	}

	/** A book of translatable pages {@code <prefix>.p1 .. pN}. */
	public static ItemStack book(String prefix, String title, int pages) {
		List<Filterable<Component>> list = new ArrayList<>();
		for (int i = 1; i <= pages; i++) {
			list.add(Filterable.passThrough(Component.translatable(prefix + ".p" + i)));
		}
		ItemStack b = new ItemStack(Items.WRITTEN_BOOK);
		b.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title), "Mephisto", 0, list, true));
		return b;
	}

	public static ItemStack warningBook() {
		return book("projecthero.hellgate.book.warning", "Warning at the Gate", 3);
	}

	public static ItemStack ledgerBook() {
		return book("projecthero.hellgate.book.ledger", "The Ledger of Debts", 4);
	}

	public static ItemStack debtBook() {
		return book("projecthero.hellgate.book.debt", "A Contract", 2);
	}

	private Mob guard(HideoutCanvas c, HellGateGuards.Role role, int x, int y, int z, Direction facing, int leash) {
		BlockPos at = c.at(x, y, z);
		if (!c.inClip(at)) {
			return null;
		}
		return HellGateGuards.spawn(c.level, role, at, c.yaw(facing), leash);
	}

	// ================================================================ the Gate

	/** Solid blackstone under every room (the fortress stands on the lava sea's shore). */
	private void foundation(HideoutCanvas c) {
		c.fill(-17, -3, 0, 17, -1, 28, Blocks.BLACKSTONE);
		c.fill(-14, -3, 51, 14, -1, 77, Blocks.BLACKSTONE);
		c.fill(-22, -3, 77, 13, -1, 103, Blocks.BLACKSTONE);
		c.fill(-17, -3, 103, 17, -1, 137, Blocks.BLACKSTONE);
		c.fill(-6, -3, 137, 6, -1, 146, Blocks.BLACKSTONE);
		// footings down into whatever is below
		for (int[] f : new int[][] { { -16, 1 }, { 16, 1 }, { -16, 27 }, { 16, 27 }, { -14, 52 }, { 14, 52 }, { -14, 76 }, { 14, 76 },
				{ -16, 104 }, { 16, 104 }, { -16, 136 }, { 16, 136 } }) {
			c.fill(f[0], -7, f[1], f[0], -4, f[1], Blocks.POLISHED_BASALT);
		}
	}

	private void approach(HideoutCanvas c) {
		// open air in front of the gate, a lava moat under the bridge
		c.air(-10, 0, -17, 10, 14, -1);
		c.fill(-10, -6, -17, 10, -1, -1, a -> {
			int x = a[0], y = a[1], z = a[2];
			boolean rim = Math.abs(x) >= 9 || z == -17 || z == -1 || y == -6;
			if (rim) {
				return y == -1 ? floor(c, x, y, z) : Blocks.BLACKSTONE.defaultBlockState();
			}
			if (y <= -4) {
				return Blocks.LAVA.defaultBlockState();
			}
			return Blocks.AIR.defaultBlockState();
		});
		// the bridge, its supports and lantern posts
		c.fill(-2, 0, -17, 2, 0, -1, Blocks.POLISHED_BLACKSTONE_BRICKS);
		for (int z = -17; z <= -1; z++) {
			c.set(-2, 0, z, Blocks.CHISELED_POLISHED_BLACKSTONE);
			c.set(2, 0, z, Blocks.CHISELED_POLISHED_BLACKSTONE);
		}
		for (int z : new int[] { -13, -7 }) {
			c.fill(-2, -5, z, 2, -1, z, Blocks.POLISHED_BLACKSTONE_BRICKS);
		}
		for (int z : new int[] { -15, -10, -5 }) {
			for (int x : new int[] { -2, 2 }) {
				c.set(x, 1, z, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
				c.set(x, 2, z, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
				c.set(x, 3, z, Blocks.SOUL_LANTERN.defaultBlockState());
			}
		}
		// two burning towers flank the gate
		for (int side : new int[] { -1, 1 }) {
			int x0 = side < 0 ? -17 : 11;
			int x1 = side < 0 ? -11 : 17;
			c.fill(x0, 0, -5, x1, 21, 3, a -> wall(c, a[0], a[1], a[2]));
			c.air(x0 + 1, 1, -4, x1 - 1, 20, 2);
			c.fill(x0 + 1, 21, -4, x1 - 1, 21, 2, Blocks.BLACKSTONE);
			crenels(c, x0, -5, x1, -5, 22);
			crenels(c, x0, 3, x1, 3, 22);
			crenels(c, x0, -5, x0, 3, 22);
			crenels(c, x1, -5, x1, 3, 22);
			c.fill(x0, -3, -5, x1, -1, 3, Blocks.BLACKSTONE);
			int cx = (x0 + x1) / 2;
			brazier(c, cx, 21, -1, true);
			brazier(c, cx - 2, 21, -3, false);
			brazier(c, cx + 2, 21, 1, false);
			for (int y : new int[] { 6, 12, 18 }) { // arrow slits glowing from within
				c.set(cx, y, -5, Blocks.MAGMA_BLOCK);
			}
		}
		// the gatehouse wall, its arch of crying obsidian and the two great braziers before it
		c.fill(-11, 0, 0, 11, 17, 2, a -> wall(c, a[0], a[1], a[2]));
		crenels(c, -11, 0, 11, 0, 18);
		for (int y = 1; y <= 8; y++) {
			c.set(-3, y, -1, Blocks.CRYING_OBSIDIAN);
			c.set(3, y, -1, Blocks.CRYING_OBSIDIAN);
		}
		c.fill(-3, 8, -1, 3, 8, -1, Blocks.CRYING_OBSIDIAN);
		c.set(0, 9, -1, Blocks.GILDED_BLACKSTONE);
		brazier(c, -5, 0, -2, true);
		brazier(c, 5, 0, -2, true);
		for (int x : new int[] { -8, 8 }) {
			chains(c, x, 14, -2, 5);
		}
	}

	private void courtyard(HideoutCanvas c) {
		shell(c, -16, 0, 2, 16, 16, 28);
		crenels(c, -16, 2, -16, 28, 17);
		crenels(c, 16, 2, 16, 28, 17);
		for (int x = -15; x <= 15; x++) {
			for (int z = 3; z <= 27; z++) {
				if (Math.abs(x) <= 2) {
					c.set(x, 0, z, Blocks.POLISHED_BLACKSTONE_BRICKS);
				} else if (Math.abs(x) == 6) {
					c.set(x, 0, z, z % 2 == 0 ? Blocks.RED_NETHER_BRICKS : Blocks.NETHER_BRICKS);
				}
			}
		}
		for (int x = -2; x <= 2; x += 2) {
			for (int z = 8; z <= 22; z += 2) {
				vent(c, x, z);
			}
		}
		soulPit(c, -12, 7);
		soulPit(c, 12, 7);
		soulPit(c, -12, 23);
		soulPit(c, 12, 23);
		for (int z : new int[] { 5, 11, 17, 23 }) {
			pillar(c, -15, z, 1, 15);
			pillar(c, 15, z, 1, 15);
		}
		for (int z : new int[] { 8, 14, 20, 26 }) {
			hangingLantern(c, -8, 16, z, 3, true);
			hangingLantern(c, 8, 16, z, 3, true);
		}
		for (int z = 4; z <= 26; z += 4) {
			c.set(0, 16, z, Blocks.SHROOMLIGHT);
		}
		lectern(c, LECTERN_WARNING, Direction.NORTH, warningBook());
		c.set(-3, 1, 5, Blocks.CHISELED_POLISHED_BLACKSTONE);
		c.set(-3, 2, 5, Blocks.WITHER_SKELETON_SKULL);
		// spikes of basalt and bone round the walls
		for (int x = -13; x <= 13; x += 4) {
			c.set(x, 1, 27, Blocks.BASALT);
			c.set(x, 2, 27, Blocks.BONE_BLOCK);
		}
	}

	private void bridge(HideoutCanvas c) {
		shell(c, -7, -6, 28, 7, 10, 51);
		// the pit: magma bed, two deep of lava, air above
		c.fill(-6, -5, 29, 6, -5, 50, Blocks.MAGMA_BLOCK);
		c.fill(-6, -4, BRIDGE_Z0, 6, -3, BRIDGE_Z1, Blocks.LAVA);
		c.air(-6, -2, BRIDGE_Z0, 6, -1, BRIDGE_Z1);
		// landings stand solid down to the bed
		c.fill(-6, -4, 29, 6, 0, 30, a -> a[1] == 0 ? floor(c, a[0], 0, a[2]) : Blocks.BLACKSTONE.defaultBlockState());
		c.fill(-6, -4, 49, 6, 0, 50, a -> a[1] == 0 ? floor(c, a[0], 0, a[2]) : Blocks.BLACKSTONE.defaultBlockState());
		for (int x = -6; x <= 6; x++) {
			for (int z = BRIDGE_Z0; z <= BRIDGE_Z1; z++) {
				c.set(x, 0, z, safe(x, z) ? Blocks.POLISHED_BLACKSTONE.defaultBlockState()
						: HellGateBlocks.BRITTLE_BASALT.defaultBlockState().setValue(BrittleBasaltBlock.STAGE, 0));
			}
		}
		// escape ladders out of the lava at both ends
		for (int x : new int[] { -5, 5 }) {
			for (int y = -3; y <= -1; y++) {
				c.set(x, y, BRIDGE_Z0, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
				c.set(x, y, BRIDGE_Z1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
			}
		}
		for (int[] a : ANCHORS) {
			if (a[2] < 52) {
				anchor(c, a[0], a[1], a[2], a[3] == 0 ? Direction.EAST : Direction.WEST);
			}
		}
		for (int z = 32; z <= 48; z += 4) {
			hangingLantern(c, 0, 10, z, 2, true);
		}
		c.set(-6, 1, 29, Blocks.SOUL_LANTERN);
		c.set(6, 1, 29, Blocks.SOUL_LANTERN);
		c.set(-6, 1, 50, Blocks.SOUL_LANTERN);
		c.set(6, 1, 50, Blocks.SOUL_LANTERN);
	}

	private void galleries(HideoutCanvas c) {
		shell(c, -14, 0, 51, 14, 14, 77);
		for (int z = 52; z <= 76; z++) {
			c.set(0, 0, z, Blocks.RED_NETHER_BRICKS);
		}
		for (int side : new int[] { -1, 1 }) {
			int s = side;
			// the balcony (y 5) along the wall, its fence rail, and a stepped ramp up from the aisle
			c.fill(9 * s, 5, 52, 13 * s, 5, 76, Blocks.POLISHED_BLACKSTONE_BRICKS);
			for (int z = 52; z <= 76; z++) {
				if (z != 66) {
					c.set(9 * s, 6, z, fence(true));
				}
			}
			for (int i = 0; i < 5; i++) {
				c.fill(7 * s, 1, 70 - i, 8 * s, 1 + i, 70 - i, Blocks.POLISHED_BLACKSTONE_BRICKS);
			}
			// soul cages under the balcony: bars on x = 10, soul soil, fire or a skull, chains
			for (int z0 : new int[] { 53, 58, 63, 68, 73 }) {
				for (int z = z0; z <= z0 + 2; z++) {
					for (int y = 1; y <= 4; y++) {
						c.set(10 * s, y, z, bars(true));
					}
					c.set(11 * s, 0, z, Blocks.SOUL_SOIL);
					c.set(12 * s, 0, z, Blocks.SOUL_SOIL);
				}
				for (int y = 1; y <= 4; y++) { // cage dividers
					c.set(10 * s, y, z0 + 3, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
					c.set(11 * s, y, z0 + 3, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
					c.set(12 * s, y, z0 + 3, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
				}
				c.set(13 * s - s, 1, z0 + 1, (z0 / 5) % 2 == 0 ? Blocks.SOUL_FIRE.defaultBlockState() : Blocks.SKELETON_SKULL.defaultBlockState());
				chains(c, 11 * s, 5, z0 + 1, 2);
			}
			pillar(c, 8 * s, 56, 1, 13);
			pillar(c, 8 * s, 75, 1, 13);
		}
		// two cages stand open: the bars bent away
		for (int y = 1; y <= 3; y++) {
			c.set(-10, y, 69, Blocks.AIR.defaultBlockState());
			c.set(10, y, 59, Blocks.AIR.defaultBlockState());
		}
		for (int[] a : ANCHORS) {
			if (a[2] >= 52 && a[2] <= 76) {
				int x = a[0];
				c.set(x, 1, a[2], Blocks.POLISHED_BASALT);
				c.set(x, 3, a[2], Blocks.POLISHED_BASALT);
				anchor(c, x, a[1], a[2], a[3] == 0 ? Direction.EAST : Direction.WEST);
			}
		}
		for (int z : new int[] { 60, 66, 72 }) {
			vent(c, -4, z);
			vent(c, 4, z);
		}
		for (int z = 54; z <= 74; z += 5) {
			hangingLantern(c, 0, 14, z, 4, true);
			chains(c, -5, 14, z + 2, 6);
			chains(c, 5, 14, z + 2, 6);
		}
	}

	private void secretRoom(HideoutCanvas c) {
		shell(c, -22, 0, 83, -13, 6, 95);
		c.fill(-21, 0, 84, -14, 0, 94, Blocks.BLACKSTONE);
		c.container(SECRET_CHEST.getX(), SECRET_CHEST.getY(), SECRET_CHEST.getZ(),
				Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST), HideoutCanvas.table("chests/hellgate_secret"));
		c.container(-20, 1, 85, Blocks.BARREL.defaultBlockState(), HideoutCanvas.table("chests/vault_tier3"));
		c.set(-21, 1, 92, Blocks.BONE_BLOCK);
		c.set(-21, 2, 92, Blocks.SKELETON_SKULL);
		c.set(-20, 1, 93, Blocks.BONE_BLOCK);
		c.set(-15, 1, 84, Blocks.SOUL_LANTERN);
		c.set(-15, 1, 94, Blocks.SOUL_LANTERN);
		c.set(-21, 1, 87, Blocks.CANDLE);
		c.set(-21, 1, 91, Blocks.CANDLE);
		for (int z = 85; z <= 93; z += 2) {
			c.set(-21, 3, z, Blocks.BOOKSHELF);
		}
		sign(c, -21, 2, 89, Direction.EAST, Component.translatable("projecthero.hellgate.sign.secret.1"),
				Component.translatable("projecthero.hellgate.sign.secret.2"), Component.translatable("projecthero.hellgate.sign.secret.3"),
				Component.translatable("projecthero.hellgate.sign.secret.4"));
	}

	private void hall(HideoutCanvas c) {
		shell(c, -13, 0, 77, 13, 12, 103);
		for (int z = 78; z <= 102; z++) {
			for (int x = -1; x <= 1; x++) {
				c.set(x, 0, z, Blocks.RED_NETHER_BRICKS);
			}
		}
		// bookshelves and candles along both walls between the contract alcoves
		for (int z = 78; z <= 102; z++) {
			for (int y = 1; y <= 4; y++) {
				if (z % 6 != 2) {
					c.set(-12, y, z, Blocks.BOOKSHELF);
					c.set(12, y, z, Blocks.BOOKSHELF);
				}
			}
		}
		// the Ledger, and rows of lecterns with signed contracts
		lectern(c, LEDGER, Direction.NORTH, ledgerBook());
		for (int z : new int[] { 85, 91, 97 }) {
			lectern(c, new BlockPos(-4, 1, z), Direction.EAST, debtBook());
			lectern(c, new BlockPos(4, 1, z), Direction.WEST, debtBook());
			hangingLantern(c, -4, 12, z, 5, false);
			hangingLantern(c, 4, 12, z, 5, false);
		}
		// the six contracts: a pedestal pillar behind each with its sign facing the aisle
		Puzzle pz = puzzle(c);
		for (int k = 0; k < 6; k++) {
			BlockPos l = CONTRACTS[k];
			int side = l.getX() < 0 ? -1 : 1;
			c.set(l.getX(), l.getY(), l.getZ(), HellGateBlocks.CONTRACT.defaultBlockState().setValue(InfernalContractBlock.EXPIRED, pz.expired()[k]));
			for (int y = 1; y <= 4; y++) {
				c.set(l.getX() + 2 * side, y, l.getZ(), Blocks.CHISELED_POLISHED_BLACKSTONE);
			}
			c.set(l.getX() + 2 * side, 5, l.getZ(), Blocks.SOUL_LANTERN);
			sign(c, l.getX() + side, 2, l.getZ(), side < 0 ? Direction.EAST : Direction.WEST,
					Component.translatable("projecthero.hellgate.sign.contract_of"), Component.literal(SOULS[pz.names()[k]]),
					Component.translatable("projecthero.hellgate.sign.sealed", pz.sealed()[k]),
					Component.translatable("projecthero.hellgate.sign.term", pz.terms()[k]));
			c.set(l.getX() + side, 1, l.getZ(), Blocks.CANDLE);
		}
		// the Reckoning over the throne door
		for (int x = -3; x <= 3; x++) {
			c.set(x, 7, 102, Blocks.CRYING_OBSIDIAN);
		}
		c.set(0, 8, 102, Blocks.CHISELED_POLISHED_BLACKSTONE);
		sign(c, 0, 8, 101, Direction.NORTH, Component.translatable("projecthero.hellgate.sign.reckoning.1"),
				Component.translatable("projecthero.hellgate.sign.reckoning.2"),
				Component.translatable("projecthero.hellgate.sign.reckoning.3", RECKONING), Component.empty());
		for (int y = 1; y <= 6; y++) {
			c.set(-3, y, 102, Blocks.CRYING_OBSIDIAN);
			c.set(3, y, 102, Blocks.CRYING_OBSIDIAN);
		}
		brazier(c, -5, 0, 101, true);
		brazier(c, 5, 0, 101, true);
		// the debtor's way out: a skull over the loose brick in the west wall
		c.set(LATCH.getX(), LATCH.getY(), LATCH.getZ(), HellGateBlocks.LATCH);
		c.set(LATCH.getX(), LATCH.getY() + 1, LATCH.getZ(), Blocks.CHISELED_POLISHED_BLACKSTONE);
		c.set(LATCH.getX() + 1, LATCH.getY() + 1, LATCH.getZ(), Blocks.WITHER_SKELETON_WALL_SKULL.defaultBlockState().setValue(WallSkullBlock.FACING, Direction.EAST));
		c.set(-12, 1, 86, Blocks.AIR);
		c.set(-12, 2, 86, Blocks.AIR);
		for (int z = 88; z <= 90; z++) {
			for (int y = 1; y <= 3; y++) {
				c.set(-12, y, z, Blocks.AIR);
			}
		}
	}

	private void throne(HideoutCanvas c) {
		shell(c, -17, 0, 103, 17, 21, 137);
		for (int z = 104; z <= 136; z++) {
			for (int x = -2; x <= 2; x++) {
				c.set(x, 0, z, Blocks.RED_NETHER_BRICKS);
			}
			// lava channels (the floor stays solid under them)
			if (z >= 106 && z <= 134) {
				c.set(-11, 0, z, Blocks.LAVA);
				c.set(11, 0, z, Blocks.LAVA);
				c.set(-11, -1, z, Blocks.BLACKSTONE);
				c.set(11, -1, z, Blocks.BLACKSTONE);
			}
		}
		for (int z : new int[] { 108, 116, 124, 132 }) {
			pillar(c, -7, z, 1, 20);
			pillar(c, 7, z, 1, 20);
			pillar(c, -15, z, 1, 20);
			pillar(c, 15, z, 1, 20);
			hangingLantern(c, -7, 21, z + 4, 6, true);
			hangingLantern(c, 7, 21, z + 4, 6, true);
		}
		for (int z = 106; z <= 134; z += 7) {
			chains(c, -3, 21, z, 9);
			chains(c, 3, 21, z, 9);
		}
		// the dais (two steps) and the throne
		c.fill(-6, 1, 126, 6, 1, 135, Blocks.POLISHED_BLACKSTONE_BRICKS);
		c.fill(-3, 2, 129, 3, 2, 135, Blocks.POLISHED_BLACKSTONE);
		for (int x = -6; x <= 6; x++) {
			c.set(x, 1, 126, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
		}
		for (int x = -3; x <= 3; x++) {
			c.set(x, 2, 129, Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
		}
		c.set(0, 3, 133, Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
		c.set(-1, 3, 133, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
		c.set(1, 3, 133, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
		for (int y = 3; y <= 8; y++) {
			c.set(0, y, 134, y >= 7 ? Blocks.GILDED_BLACKSTONE.defaultBlockState() : Blocks.CRYING_OBSIDIAN.defaultBlockState());
			c.set(-1, y, 134, Blocks.CRYING_OBSIDIAN);
			c.set(1, y, 134, Blocks.CRYING_OBSIDIAN);
		}
		for (int side : new int[] { -1, 1 }) { // the throne's horns
			c.set(2 * side, 7, 134, Blocks.BASALT);
			c.set(2 * side, 8, 134, Blocks.BASALT);
			c.set(3 * side, 9, 134, Blocks.BASALT);
			c.set(3 * side, 10, 134, Blocks.BONE_BLOCK);
		}
		brazier(c, -6, 1, 127, true);
		brazier(c, 6, 1, 127, true);
		brazier(c, -3, 2, 130, false);
		brazier(c, 3, 2, 130, false);
		for (int x = -14; x <= 14; x += 7) {
			c.set(x, 21, 120, Blocks.SHROOMLIGHT);
		}
		BlockPos h = c.at(LORD_HOME.getX(), LORD_HOME.getY(), LORD_HOME.getZ());
		if (c.inClip(h)) {
			MephistoBoss b = HellGateEntityTypes.MEPHISTO.create(c.level.getLevel());
			if (b != null) {
				float yaw = c.yaw(Direction.NORTH);
				b.moveTo(h.getX() + 0.5, h.getY(), h.getZ() + 0.5, yaw, 0f);
				b.setYHeadRot(yaw);
				b.setYBodyRot(yaw);
				b.finalizeSpawn(c.level, c.level.getCurrentDifficultyAt(h), MobSpawnType.STRUCTURE, null);
				b.setHome(h);
				b.setPersistenceRequired();
				c.level.addFreshEntityWithPassengers(b);
			}
		}
	}

	private void hoard(HideoutCanvas c) {
		shell(c, -6, 0, 137, 6, 8, 146);
		for (int x = -5; x <= 5; x++) {
			for (int z = 138; z <= 145; z++) {
				c.set(x, 0, z, (x + z) % 2 == 0 ? Blocks.GILDED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE);
			}
		}
		c.set(-5, 1, 145, Blocks.GOLD_BLOCK);
		c.set(5, 1, 145, Blocks.GOLD_BLOCK);
		c.set(-5, 1, 138, Blocks.GILDED_BLACKSTONE);
		c.set(5, 1, 138, Blocks.GILDED_BLACKSTONE);
		for (BlockPos v : VAULTS) {
			c.set(v.getX(), v.getY(), v.getZ(), HellGateBlocks.VAULT_SEAL.defaultBlockState().setValue(HellVaultSealBlock.FACING, Direction.NORTH));
			c.set(v.getX(), v.getY() + 1, v.getZ(), Blocks.CHISELED_POLISHED_BLACKSTONE);
		}
		c.set(-3, 8, 141, Blocks.SHROOMLIGHT);
		c.set(3, 8, 141, Blocks.SHROOMLIGHT);
		chains(c, 0, 8, 141, 3);
	}

	/** Doorways between the rooms, then the gates. */
	private void openings(HideoutCanvas c) {
		c.air(-2, 1, 0, 2, 6, 2);   // the main gate
		c.air(-2, 1, 28, 2, 4, 28); // courtyard -> Bridge of Ruin
		c.air(-2, 1, 51, 2, 4, 51); // -> galleries
		c.air(-2, 1, 77, 2, 4, 77); // -> Hall of Contracts
		gate(c, -2, 1, 103, 2, 5, 103, InfernalGateBlock.Group.THRONE);
		gate(c, -2, 1, 137, 2, 4, 137, InfernalGateBlock.Group.VAULT);
		gate(c, -13, 1, 88, -13, 3, 90, InfernalGateBlock.Group.SECRET);
	}

	private void guards(HideoutCanvas c) {
		// courtyard: demons, the damned, the gate warden by the inner door
		guard(c, HellGateGuards.Role.DEMON, -6, 1, 10, Direction.NORTH, 10);
		guard(c, HellGateGuards.Role.DEMON, 6, 1, 16, Direction.NORTH, 10);
		guard(c, HellGateGuards.Role.BRUTE, 0, 1, 25, Direction.NORTH, 8);
		guard(c, HellGateGuards.Role.DAMNED, -8, 1, 20, Direction.NORTH, 10);
		guard(c, HellGateGuards.Role.DAMNED, 8, 1, 8, Direction.NORTH, 10);
		// the far landing of the Bridge of Ruin
		guard(c, HellGateGuards.Role.DEMON, -4, 1, 50, Direction.NORTH, 3);
		guard(c, HellGateGuards.Role.DEMON, 4, 1, 50, Direction.NORTH, 3);
		// galleries: demons on the balconies, the damned below, and the caged
		guard(c, HellGateGuards.Role.DEMON, -11, 6, 60, Direction.EAST, 8);
		guard(c, HellGateGuards.Role.DEMON, 11, 6, 70, Direction.WEST, 8);
		guard(c, HellGateGuards.Role.DAMNED, -3, 1, 62, Direction.NORTH, 10);
		guard(c, HellGateGuards.Role.DAMNED, 3, 1, 68, Direction.NORTH, 10);
		guard(c, HellGateGuards.Role.DAMNED, 0, 1, 74, Direction.NORTH, 10);
		guard(c, HellGateGuards.Role.DAMNED, -11, 1, 54, Direction.EAST, 1);
		guard(c, HellGateGuards.Role.DAMNED, 11, 1, 64, Direction.WEST, 1);
		guard(c, HellGateGuards.Role.DAMNED, -11, 1, 74, Direction.EAST, 1);
		guard(c, HellGateGuards.Role.DAMNED, 11, 1, 59, Direction.WEST, 6);
		guard(c, HellGateGuards.Role.DAMNED, -11, 1, 69, Direction.EAST, 6);
		// the Hall of Contracts: a demon clerk and two of the damned
		guard(c, HellGateGuards.Role.DAMNED, -6, 1, 92, Direction.NORTH, 8);
		guard(c, HellGateGuards.Role.DAMNED, 6, 1, 88, Direction.NORTH, 8);
		guard(c, HellGateGuards.Role.DEMON, 0, 1, 98, Direction.NORTH, 6);
		// the throne room: two brutes at the dais, two demons at the door
		guard(c, HellGateGuards.Role.BRUTE, -5, 2, 128, Direction.NORTH, 6);
		guard(c, HellGateGuards.Role.BRUTE, 5, 2, 128, Direction.NORTH, 6);
		guard(c, HellGateGuards.Role.DEMON, -5, 1, 108, Direction.NORTH, 8);
		guard(c, HellGateGuards.Role.DEMON, 5, 1, 108, Direction.NORTH, 8);
	}
}
