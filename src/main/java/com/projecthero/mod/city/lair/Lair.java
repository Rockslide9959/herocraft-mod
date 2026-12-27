package com.projecthero.mod.city.lair;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.city.CityDamageTracker;
import com.projecthero.mod.city.big.LairPlaces;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/** City v2 part 6: one hidden base: where it is, what was there before, and how far the players have got with it. */
public final class Lair {
	public enum State {
		/** The room is being dug (a few ticks). */
		DIGGING,
		OPEN,
		/** The boss is down; it stands for another day. */
		BEATEN,
		/** Everything goes back to how it was. */
		CLOSING
	}

	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
	private static final int A_TICK = 1500;

	public final int id;
	public final long city;
	public final LairPlaces.Site site;
	final long seed;
	State state = State.DIGGING;
	/** Game times. */
	long opened;
	long beatenAt;
	/** What has been found out, in the order it was: 0 lights, 1 strangers, 2 talk, 3 a case, 4 a map. */
	final List<Integer> clues = new ArrayList<>();
	int guards;
	int guardsDown;
	/** Numbers of the citizens in its cells. */
	final List<Integer> prisoners = new ArrayList<>();
	/** What stood at every cell of the board, in the order of {@link #index}. */
	private BlockState[] before;

	// not saved
	private LairDesign design;
	private int step;
	boolean hatchOpen;
	int hatchIdle;
	int hatchWait;
	boolean manned;
	int empty;
	boolean alarm;
	int strangerWait;
	UUID stranger;
	UUID boss;
	final Set<UUID> crew = new HashSet<>();
	final Set<UUID> captives = new HashSet<>();
	final Set<UUID> heroes = new HashSet<>();
	final long[] plateReady = new long[8];
	private BoundingBox box;

	Lair(int id, long city, LairPlaces.Site site, long seed, long now) {
		this.id = id;
		this.city = city;
		this.site = site;
		this.seed = seed;
		this.opened = now;
	}

	public LairKind kind() {
		return site.kind();
	}

	public State state() {
		return state;
	}

	public boolean known() {
		return clues.size() >= Lairs.CLUES;
	}

	public List<Integer> clues() {
		return List.copyOf(clues);
	}

	public LairDesign design() {
		if (design == null) {
			int[] f = site.flat();
			design = f != null ? LairDesign.flat(f[0], f[1], f[2], seed) : LairDesign.hall(site.kind(), site.drop(), seed);
		}
		return design;
	}

	// ---------------------------------------------------------------- the board in the world

	public BlockPos world(BlockPos board) {
		return LairPlaces.world(site.zero(), site.turn(), board.getX(), board.getY(), board.getZ());
	}

	public List<BlockPos> at(String what) {
		return design().at(what).stream().map(this::world).toList();
	}

	public BlockPos one(String what) {
		return world(design().at(what).get(0));
	}

	private int size() {
		return design().model.w * design().model.d * design().model.h;
	}

	private BlockPos cell(int i) {
		int w = design().model.w;
		int d = design().model.d;
		return new BlockPos(i % w, i / w / d + design().model.lowest(), i / w % d);
	}

	private int index(BlockPos board) {
		var m = design().model;
		int y = board.getY() - m.lowest();
		return board.getX() < 0 || board.getZ() < 0 || y < 0 || board.getX() >= m.w || board.getZ() >= m.d || y >= m.h ? -1 : (y * m.d + board.getZ()) * m.w + board.getX();
	}

	private BlockPos board(BlockPos world) {
		BlockPos q = world.subtract(site.zero());
		return switch (site.turn()) {
			case 1 -> new BlockPos(q.getZ(), q.getY(), -q.getX());
			case 2 -> new BlockPos(-q.getX(), q.getY(), -q.getZ());
			case 3 -> new BlockPos(-q.getZ(), q.getY(), q.getX());
			default -> q;
		};
	}

	/** What the base has at a cell of the board, or null. */
	private BlockState drawn(BlockPos b) {
		return design().state(b.getX(), b.getY(), b.getZ(), site.turn());
	}

	public BoundingBox box() {
		if (box == null) {
			var m = design().model;
			box = BoundingBox.fromCorners(world(new BlockPos(0, m.lowest(), 0)), world(new BlockPos(m.w - 1, m.highest(), m.d - 1)));
		}
		return box;
	}

	/** Does this place belong to the base for now (and not to the City's plan)? */
	public boolean covers(BlockPos p) {
		return box().isInside(p) && drawn(board(p)) != null;
	}

	/** Somebody in its rooms or on its stairs? */
	public boolean inside(Vec3 p) {
		BlockPos at = BlockPos.containing(p);
		if (!box().isInside(at)) {
			return false;
		}
		BlockPos b = board(at);
		return drawn(b) != null && (site.flat() != null || b.getY() <= LairDesign.H || b.getX() < LairDesign.W && b.getY() < site.drop() + (kind().door() ? 4 : 0));
	}

	boolean loaded(ServerLevel level) {
		BoundingBox b = box();
		return level.hasChunksAt(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ());
	}

	// ---------------------------------------------------------------- building and closing

	private boolean isHatch(BlockPos b) {
		return design().at("hatch").contains(b);
	}

	/** Digs on. True when it is done. */
	boolean dig(ServerLevel level) {
		int n = size();
		if (before == null) {
			before = new BlockState[n];
			for (int i = 0; i < n; i++) {
				BlockPos b = cell(i);
				if (drawn(b) != null) {
					before[i] = level.getBlockState(world(b));
				}
			}
			step = 0;
		}
		int to = Math.min(n, step + A_TICK);
		CityDamageTracker.suppressed(() -> {
			for (; step < to; step++) {
				BlockPos b = cell(step);
				BlockState s = drawn(b);
				if (s != null && !isHatch(b)) {
					level.setBlock(world(b), s, FLAGS);
				}
			}
		});
		if (step < n) {
			return false;
		}
		step = 0;
		CityDamageTracker.suppressed(() -> {
			net.minecraft.core.Direction out = net.minecraft.world.level.block.Rotation.values()[site.turn()].rotate(net.minecraft.core.Direction.WEST);
			com.projecthero.mod.loot.HeroVault.place(level, one("vault"), 3, site.flat() != null ? out.getOpposite() : out);
			com.projecthero.mod.loot.HeroVault.place(level, one("vault2"), 2, site.flat() != null ? out.getClockWise() : out.getClockWise());
		});
		return true;
	}

	/** Puts everything back. What a player has built in it stays; what lies in its chests is put in front of the entrance. True when done. */
	boolean fillIn(ServerLevel level) {
		int n = size();
		if (before == null) {
			return true;
		}
		int to = Math.min(n, step + A_TICK);
		Vec3 out = Vec3.atBottomCenterOf(doorstep());
		CityDamageTracker.suppressed(() -> {
			for (; step < to; step++) {
				BlockPos b = cell(step);
				BlockState s = drawn(b);
				if (s == null || before[step] == null) {
					continue;
				}
				BlockPos w = world(b);
				BlockState now = level.getBlockState(w);
				boolean vault = now.is(com.projecthero.mod.loot.LootItems.HERO_VAULT);
				if (!now.isAir() && !now.is(s.getBlock()) && !now.is(before[step].getBlock()) && !vault && !CityDamageTracker.airish(now)) {
					continue; // not the base's
				}
				if (level.getBlockEntity(w) instanceof Container c && !vault) {
					for (int i = 0; i < c.getContainerSize(); i++) {
						if (!c.getItem(i).isEmpty()) {
							Containers.dropItemStack(level, out.x, out.y + 0.5, out.z, c.removeItemNoUpdate(i));
						}
					}
				}
				if (now != before[step]) {
					level.setBlock(w, before[step], FLAGS);
				}
			}
		});
		return step >= n;
	}

	/** In front of the way in, in the building. */
	BlockPos doorstep() {
		return site.flat() != null ? site.near() : one("outside");
	}

	/** Opens or shuts the piece of floor or wall. */
	void hatch(ServerLevel level, boolean open) {
		if (hatchOpen == open || before == null || site.flat() != null) {
			return;
		}
		hatchOpen = open;
		CityDamageTracker.suppressed(() -> {
			for (BlockPos b : design().at("hatch")) {
				BlockState s = open ? drawn(b) : before[index(b)];
				level.setBlock(world(b), s == null ? com.projecthero.mod.city.big.Kit.AIR : s, Block.UPDATE_ALL | Block.UPDATE_KNOWN_SHAPE);
			}
		});
	}

	/** Takes away what holds the cells and the strongroom shut. */
	void unlock(ServerLevel level) {
		CityDamageTracker.suppressed(() -> {
			for (BlockPos p : at("strongbars")) {
				if (level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.IRON_BARS)) {
					level.destroyBlock(p, false);
				}
			}
			for (BlockPos p : at("cell_door")) {
				BlockState s = level.getBlockState(p);
				if (s.getBlock() instanceof net.minecraft.world.level.block.DoorBlock d) {
					d.setOpen(null, level, s, p, true);
				}
			}
		});
	}

	// ---------------------------------------------------------------- saving

	CompoundTag save() {
		CompoundTag t = new CompoundTag();
		t.putInt("Id", id);
		t.putLong("City", city);
		t.putString("Kind", site.kind().key());
		t.putInt("Lot", site.lot());
		t.putLong("Zero", site.zero().asLong());
		t.putInt("Turn", site.turn());
		t.putInt("Drop", site.drop());
		if (site.flat() != null) {
			t.putIntArray("Flat", site.flat());
		}
		t.putLong("Near", site.near().asLong());
		t.putLong("Seed", seed);
		t.putString("State", state.name());
		t.putLong("Opened", opened);
		t.putLong("BeatenAt", beatenAt);
		t.putIntArray("Clues", clues.stream().mapToInt(i -> i).toArray());
		t.putInt("Guards", guards);
		t.putBoolean("Hatch", hatchOpen);
		t.putInt("GuardsDown", guardsDown);
		t.putIntArray("Prisoners", prisoners.stream().mapToInt(i -> i).toArray());
		if (before != null) {
			IdentityHashMap<BlockState, Integer> ids = new IdentityHashMap<>();
			ListTag palette = new ListTag();
			int[] cells = new int[before.length];
			for (int i = 0; i < before.length; i++) {
				if (before[i] != null) {
					Integer k = ids.get(before[i]);
					if (k == null) {
						palette.add(NbtUtils.writeBlockState(before[i]));
						k = palette.size();
						ids.put(before[i], k);
					}
					cells[i] = k;
				}
			}
			t.put("Palette", palette);
			t.putIntArray("Before", cells);
		}
		return t;
	}

	static Lair load(CompoundTag t, HolderGetter<Block> blocks) {
		LairPlaces.Site s = new LairPlaces.Site(LairKind.of(t.getString("Kind")), t.getInt("Lot"), BlockPos.of(t.getLong("Zero")), t.getInt("Turn"), t.getInt("Drop"),
				t.contains("Flat") ? t.getIntArray("Flat") : null, BlockPos.of(t.getLong("Near")));
		Lair l = new Lair(t.getInt("Id"), t.getLong("City"), s, t.getLong("Seed"), t.getLong("Opened"));
		try {
			l.state = State.valueOf(t.getString("State"));
		} catch (IllegalArgumentException e) {
			l.state = State.CLOSING;
		}
		l.beatenAt = t.getLong("BeatenAt");
		for (int c : t.getIntArray("Clues")) {
			l.clues.add(c);
		}
		l.guards = t.getInt("Guards");
		l.hatchOpen = t.getBoolean("Hatch");
		l.guardsDown = t.getInt("GuardsDown");
		for (int c : t.getIntArray("Prisoners")) {
			l.prisoners.add(c);
		}
		if (t.contains("Before")) {
			ListTag palette = t.getList("Palette", Tag.TAG_COMPOUND);
			BlockState[] states = new BlockState[palette.size()];
			for (int i = 0; i < states.length; i++) {
				states[i] = NbtUtils.readBlockState(blocks, palette.getCompound(i));
			}
			int[] cells = t.getIntArray("Before");
			l.before = new BlockState[cells.length];
			for (int i = 0; i < cells.length; i++) {
				l.before[i] = cells[i] == 0 || cells[i] > states.length ? null : states[cells[i] - 1];
			}
		}
		return l;
	}
}
