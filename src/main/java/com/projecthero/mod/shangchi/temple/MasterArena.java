package com.projecthero.mod.shangchi.temple;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.galactus.orbit.OrbitDebris;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: where the Temple Master takes the fight from its third phase on ({@code projecthero:ring_realm}, an empty datapack world),
 * so that nobody's own world is ever torn up. Every fight has a slot of its own, {@link #SPACING} blocks apart, holding
 * <ul><li>the <b>clearing</b> among the mountains (phase 3), a tall cliff on its north side;
 * <li>high above it the <b>seven pieces of earth</b> (phase 4) of which only the middle one is left in phase 5.</ul>
 * Built a little at a time while the first two phases are fought. The clearing stays for the next fight; the pieces are made whole again each time.
 * Where everyone came from is saved ({@link Store}): whoever is in here without a fight, after a crash or a log-out too, is sent home.
 */
public final class MasterArena {
	public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, ProjectHeroMod.id("ring_realm"));
	public static final int SPACING = 2000, FALLBACK_X = 1_400_000;
	/** The height they stand at: in the clearing, on the middle piece. */
	public static final int GROUND = 71, SKY = 229;
	/** The clearing's radius, and where its cliffs are too far to walk. */
	public static final double CLEARING = 22, FENCE = 25.5;
	private static final int HALF = 72, FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	/** Each piece: x, z from the middle, radius, height against the middle one, how many small rings carry it. */
	private static final double[][] PIECES = { { 0, 0, 13, 0, 4 }, { 25, -7, 8, 3, 1 }, { 18, 19, 8.5, -3, 1 }, { -7, 26, 8, 1, 1 }, { -26, 9, 8.5, -2, 1 }, { -21, -17, 8, 3, 1 },
			{ 7, -26, 8, 5, 1 } };
	public static final int COUNT = PIECES.length, ALL = (1 << COUNT) - 1;
	/** How far below the middle piece a fall ends. */
	public static final double DEPTH = 16;
	private static final TicketType<ChunkPos> TICKET = TicketType.create("projecthero_ring_realm", Comparator.comparingLong(ChunkPos::toLong), 100);

	/** Slot to the master at home whose fight it is; and what is still to be built. Cleared by {@code ServerStateReset}. */
	private static final Map<Integer, UUID> SLOTS = new HashMap<>();
	private static final Map<Integer, Build> BUILDS = new HashMap<>();

	private record Build(ResourceKey<Level> level, List<Runnable> todo, int[] next) {
	}

	private MasterArena() {
	}

	public static void clearSessionState() {
		SLOTS.clear();
		BUILDS.clear();
	}

	// ================================================================ where

	/** The world itself; without it (the test server) far out in the Overworld. */
	public static ServerLevel level(MinecraftServer server) {
		ServerLevel l = server.getLevel(DIMENSION);
		return l != null ? l : server.overworld();
	}

	/** The lowest corner of slot {@code slot}'s middle column. */
	private static BlockPos origin(ServerLevel l, int slot) {
		return new BlockPos((l.dimension() == DIMENSION ? 0 : FALLBACK_X) + slot * SPACING, 0, 0);
	}

	public static BlockPos clearing(ServerLevel l, int slot) {
		return origin(l, slot).above(GROUND);
	}

	public static BlockPos sky(ServerLevel l, int slot) {
		return origin(l, slot).above(SKY);
	}

	public static boolean inside(ServerPlayer p) {
		return p.level().dimension() == DIMENSION || p.server.getLevel(DIMENSION) == null && p.level() == p.server.overworld() && p.getX() > FALLBACK_X - 500 && p.getX() < FALLBACK_X + 64 * SPACING
				&& Math.abs(p.getZ()) < 500; // (only the strip its slots lie in, not all the land beyond)
	}

	/** Piece {@code i}'s top, from the middle of the sky arena. */
	public static Vec3 piece(Vec3 middle, int i) {
		return middle.add(PIECES[i][0], PIECES[i][3], PIECES[i][1]);
	}

	public static double radius(int i) {
		return PIECES[i][2];
	}

	public static int carriers(int i) {
		return (int) PIECES[i][4];
	}

	/** Over which living piece {@code at} is, or -1. */
	public static int pieceAt(Vec3 middle, int alive, Vec3 at, double more) {
		for (int i = 0; i < COUNT; i++) {
			if ((alive >> i & 1) != 0 && piece(middle, i).subtract(at).horizontalDistance() < PIECES[i][2] + more) {
				return i;
			}
		}
		return -1;
	}

	/** The living piece nearest to {@code at}; {@code not} only if there is no other. */
	public static int nearest(Vec3 middle, int alive, Vec3 at, int not) {
		int best = 0;
		double least = Double.MAX_VALUE;
		for (int i = 0; i < COUNT; i++) {
			double d = piece(middle, i).subtract(at).horizontalDistance() - PIECES[i][2];
			if ((alive >> i & 1) != 0 && i != not && d < least) {
				least = d;
				best = i;
			}
		}
		return best;
	}

	/** An energy ring lying at the edge of piece {@code from} that throws whoever steps into it over to {@code to}. */
	public record Pad(int from, int to, Vec3 at, Vec3 land) {
	}

	/** Between the middle and every other piece, and round the outside. Both sides. */
	public static List<Pad> pads(Vec3 middle, int alive) {
		List<Pad> l = new ArrayList<>();
		for (int i = 1; i < COUNT; i++) {
			pad(l, middle, alive, 0, i);
			pad(l, middle, alive, i, 0);
			int j = i % (COUNT - 1) + 1;
			pad(l, middle, alive, i, j);
			pad(l, middle, alive, j, i);
		}
		return l;
	}

	private static void pad(List<Pad> l, Vec3 middle, int alive, int a, int b) {
		if ((alive >> a & 1) == 0 || (alive >> b & 1) == 0) {
			return;
		}
		Vec3 pa = piece(middle, a), pb = piece(middle, b), way = pb.subtract(pa).multiply(1, 0, 1).normalize();
		l.add(new Pad(a, b, pa.add(way.scale(PIECES[a][2] - 2.2)), pb.subtract(way.scale(PIECES[b][2] * 0.35))));
	}

	// ================================================================ slots

	/** A place for {@code master}'s fight; it is made ready from now on. */
	public static int take(ServerLevel l, UUID master) {
		int s = 0;
		while (SLOTS.containsKey(s) && !SLOTS.get(s).equals(master)) {
			s++;
		}
		SLOTS.put(s, master);
		hold(l, s);
		queue(l, s);
		return s;
	}

	public static void free(int slot) {
		SLOTS.remove(slot);
		BUILDS.remove(slot);
	}

	/** Keeps it loaded for a few seconds more. */
	public static void hold(ServerLevel l, int slot) {
		ChunkPos c = new ChunkPos(origin(l, slot));
		l.getChunkSource().addRegionTicket(TICKET, c, (HALF >> 4) + 3, c);
	}

	/** The same for the temple he left, so that he is there when it ends. */
	public static void holdHome(ServerLevel l, BlockPos at) {
		ChunkPos c = new ChunkPos(at);
		l.getChunkSource().addRegionTicket(TICKET, c, 3, c);
	}

	// ================================================================ building

	private static void queue(ServerLevel l, int slot) {
		BlockPos o = origin(l, slot);
		List<Runnable> todo = new ArrayList<>();
		if (!l.getBlockState(o.above(2)).is(Blocks.BEDROCK)) {
			for (int x = -HALF; x < HALF; x += 2) {
				int x0 = x;
				for (int z = -HALF; z < HALF; z += 24) {
					int z0 = z;
					todo.add(() -> land(l, o, x0, x0 + 2, z0, z0 + 24));
				}
			}
			for (int k = 0; k < 170; k++) {
				int n = k;
				todo.add(() -> spruce(l, o, n));
			}
			todo.add(() -> boulders(l, o));
			todo.add(() -> l.setBlock(o.above(2), Blocks.BEDROCK.defaultBlockState(), FLAGS));
		}
		for (int i = 0; i < COUNT; i++) {
			int n = i, r = Mth.ceil(PIECES[i][2]) + 1;
			for (int x = -r; x <= r; x += 3) {
				int x0 = x;
				todo.add(() -> slice(l, o, n, x0, Math.min(r, x0 + 2), true));
			}
		}
		BUILDS.put(slot, new Build(l.dimension(), todo, new int[1]));
	}

	/** All of it, now: they are on their way. */
	public static void finish(int slot) {
		Build b = BUILDS.remove(slot);
		if (b != null) {
			while (b.next[0] < b.todo.size()) {
				b.todo.get(b.next[0]++).run();
			}
		}
	}

	/** A little of every arena being built, each tick; and nobody stays here without a fight. */
	static void tick(MinecraftServer server) {
		if (!BUILDS.isEmpty()) {
			long until = System.nanoTime() + 6_000_000L;
			for (var e : List.copyOf(BUILDS.entrySet())) {
				Build b = e.getValue();
				do {
					if (b.next[0] >= b.todo.size()) {
						BUILDS.remove(e.getKey());
						break;
					}
					b.todo.get(b.next[0]++).run();
				} while (System.nanoTime() < until);
			}
		}
		if (server.getTickCount() % 20 == 7) {
			for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
				if (inside(p) && !MasterTrial.in(p) && !p.isCreative() && !p.isSpectator() && (p.level().dimension() == DIMENSION || Store.get(server).has(p.getUUID()))) {
					sendHome(p);
				}
			}
		}
	}

	private static double hash(int x, int z, int salt) {
		long h = x * 73856093L ^ z * 19349663L ^ salt * 83492791L;
		h ^= h >>> 13;
		h *= 0x5bd1e995L;
		h ^= h >>> 15;
		return (h & 0xFFFFFF) / (double) 0xFFFFFF;
	}

	private static double noise(double x, double z, int salt) {
		int i = Mth.floor(x), k = Mth.floor(z);
		double a = x - i, b = z - k;
		a = a * a * (3 - 2 * a);
		b = b * b * (3 - 2 * b);
		return Mth.lerp(b, Mth.lerp(a, hash(i, k, salt), hash(i + 1, k, salt)), Mth.lerp(a, hash(i, k + 1, salt), hash(i + 1, k + 1, salt)));
	}

	/** How high the land is over the clearing. */
	public static int height(int x, int z) {
		double r = Math.sqrt(x * x + z * z), out = r - CLEARING - 1.2 * noise(x / 5.0, z / 5.0, 3);
		if (out <= 0) {
			return 0;
		}
		double wall = 5 + 9 * Mth.clamp(out / 7, 0, 1); // too steep to climb at once
		double far = Mth.clamp((out - 5) / 34, 0, 1) * (16 + 26 * noise(x / 17.0, z / 17.0, 5)) + 5 * noise(x / 6.0, z / 6.0, 7) * Mth.clamp(out / 10, 0, 1);
		double peak = 78 * Math.pow(Math.max(0, 1 - Math.hypot(x * 0.8, z + 58) / 52), 0.9) + 40 * Math.pow(Math.max(0, 1 - Math.hypot(x + 50, z + 20) / 34), 1.1);
		return Mth.floor(wall + Math.max(far, peak + 3 * noise(x / 3.0, z / 3.0, 9) * Math.min(1, peak / 10)));
	}

	/** Where the cliff in the north is, from the middle: the third cutscene throws somebody into it. */
	public static double cliff() {
		int z = -20;
		while (z > -50 && !(height(-2, z) > 7 && height(0, z) > 7 && height(2, z) > 7)) {
			z--;
		}
		return z + 1.2;
	}

	private static void land(ServerLevel l, BlockPos o, int x0, int x1, int z0, int z1) {
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int x = x0; x < x1; x++) {
			for (int z = z0; z < z1; z++) {
				int h = height(x, z), low = Math.min(Math.min(height(x - 1, z), height(x + 1, z)), Math.min(height(x, z - 1), height(x, z + 1))), top = GROUND - 1 + h;
				double n = noise(x / 4.0, z / 4.0, 11), d = hash(x, z, 13);
				boolean steep = h - low > 2, snow = h > 26 + 8 * n;
				for (int y = Math.min(top - 3, GROUND - 1 + low - 2); y <= top; y++) {
					BlockState s;
					if (y == top && !steep) {
						s = (snow ? Blocks.SNOW_BLOCK : h == 0 && n > 0.72 ? Blocks.COARSE_DIRT : n < 0.2 ? Blocks.PODZOL : Blocks.GRASS_BLOCK).defaultBlockState();
					} else if (h == 0 || y > top - 3 && !steep) {
						s = (snow ? Blocks.SNOW_BLOCK : Blocks.DIRT).defaultBlockState();
					} else {
						double b = noise(x / 6.0 + y * 0.1, z / 6.0 + y * 0.35, 15);
						s = (b < 0.3 ? Blocks.ANDESITE : b > 0.8 ? Blocks.TUFF : Blocks.STONE).defaultBlockState();
					}
					l.setBlock(m.set(o.getX() + x, y, o.getZ() + z), s, FLAGS);
				}
				m.set(o.getX() + x, top + 1, o.getZ() + z);
				if (!steep && !snow && h > 14 && d < 0.5 || snow && !steep && d < 0.4) {
					l.setBlock(m, Blocks.SNOW.defaultBlockState(), FLAGS);
				} else if (h == 0 && x * x + z * z > 60 && d < 0.12) {
					l.setBlock(m, (d < 0.02 ? Blocks.FERN : Blocks.SHORT_GRASS).defaultBlockState(), FLAGS);
				}
			}
		}
	}

	/** A spruce on the slopes, if there is a place for it. */
	private static void spruce(ServerLevel l, BlockPos o, int n) {
		double a = hash(n, 1, 21) * Mth.TWO_PI, r = CLEARING + 6 + 40 * hash(n, 2, 21);
		int x = Mth.floor(Math.cos(a) * r), z = Mth.floor(Math.sin(a) * r), h = height(x, z), tall = 6 + Mth.floor(5 * hash(n, 3, 21));
		if (h > 44 || Math.abs(h - height(x + 1, z)) > 2 || Math.abs(h - height(x, z + 1)) > 2) {
			return;
		}
		BlockPos at = o.offset(x, GROUND + h, z);
		BlockState leaf = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true).setValue(LeavesBlock.DISTANCE, 1);
		for (int y = 2; y <= tall + 1; y++) {
			int left = tall + 1 - y, w = left == 0 ? 0 : Math.min(3, (left + 1) / 2 - (left % 3 == 0 ? 1 : 0) + 1);
			for (int i = -w; i <= w; i++) {
				for (int k = -w; k <= w; k++) {
					BlockPos b = at.offset(i, y, k);
					if (i * i + k * k <= w * w + 0.5 && l.getBlockState(b).isAir()) {
						l.setBlock(b, leaf, FLAGS);
					}
				}
			}
		}
		for (int y = -1; y < tall; y++) {
			l.setBlock(at.above(y), Blocks.SPRUCE_LOG.defaultBlockState(), FLAGS);
		}
	}

	/** Rocks in the clearing: something to stand behind. */
	private static void boulders(ServerLevel l, BlockPos o) {
		for (int i = 0; i < 6; i++) {
			double a = 0.4 + i * Mth.TWO_PI / 6 + 0.35 * hash(i, 1, 31), r = 13 + 4 * hash(i, 2, 31), size = 1.7 + 0.8 * hash(i, 3, 31);
			for (BlockPos b : BlockPos.betweenClosed(-3, -1, -3, 3, 3, 3)) {
				double d = Math.sqrt(b.getX() * b.getX() + 0.8 * b.getY() * b.getY() + b.getZ() * b.getZ()) + 0.5 * hash(b.getX() * 7 + i, b.getZ() * 5 + b.getY(), 33);
				if (d < size + 0.4) {
					l.setBlock(o.offset(Mth.floor(Math.cos(a) * r) + b.getX(), GROUND + b.getY(), Mth.floor(Math.sin(a) * r) + b.getZ()),
							(hash(b.getX(), b.getZ() + b.getY(), 35) < 0.3 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE).defaultBlockState(), FLAGS);
				}
			}
		}
	}

	/** One block of a piece: from its top's middle. */
	public interface Cell {
		void at(int x, int y, int z, BlockState s);
	}

	/** Columns {@code x0..x1} of piece {@code i}, the grass on it too. The same on both sides. */
	public static void cells(int i, int x0, int x1, Cell to) {
		double r = PIECES[i][2];
		int w = Mth.ceil(r) + 1;
		for (int x = x0; x <= x1; x++) {
			for (int z = -w; z <= w; z++) {
				double d = Math.sqrt(x * x + z * z), t = d / r;
				if (d > r + 0.3 - 0.9 * noise(x / 2.0 + i * 31, z / 2.0, 41)) {
					continue;
				}
				int depth = 2 + (int) ((1 - t * t) * r * 0.85 + 3 * noise(x / 2.5, z / 2.5 + i * 17, 43));
				double n = noise(x / 4.0 + i * 13, z / 4.0, 45), g = hash(x + i * 91, z, 47);
				for (int y = 0; y <= depth; y++) {
					to.at(x, -y, z, (y == 0 ? n > 0.76 ? Blocks.COARSE_DIRT : n < 0.16 ? Blocks.STONE : Blocks.GRASS_BLOCK : y < 3 ? Blocks.DIRT
							: hash(x * 3 + y, z * 5 - y, 49) < 0.03 ? Blocks.IRON_ORE : noise(x / 3.0, z / 3.0 + y * 0.4, 51) < 0.3 ? Blocks.ANDESITE : Blocks.STONE).defaultBlockState());
				}
				to.at(x, 1, z, (g < 0.12 && n >= 0.16 && n <= 0.76 ? Blocks.SHORT_GRASS : Blocks.AIR).defaultBlockState());
			}
		}
	}

	/** Columns {@code x0..x1} of piece {@code i}, made whole or taken away. */
	private static void slice(ServerLevel l, BlockPos o, int i, int x0, int x1, boolean there) {
		int cx = (int) PIECES[i][0], cz = (int) PIECES[i][1], top = SKY - 1 + (int) PIECES[i][3];
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		cells(i, x0, x1, (x, y, z, s) -> {
			if (y < 1 || !there || !s.isAir()) {
				l.setBlock(m.set(o.getX() + cx + x, top + y, o.getZ() + cz + z), there ? s : Blocks.AIR.defaultBlockState(), FLAGS);
			}
		});
	}

	/** Gone without a trace: everyone has just seen it break. */
	public static void remove(ServerLevel l, int slot, int i) {
		int w = Mth.ceil(PIECES[i][2]) + 1;
		slice(l, origin(l, slot), i, -w, w, false);
	}

	/** Its ring has let go: piece {@code i} is gone, lumps of it fall. */
	public static void drop(ServerLevel l, int slot, int i) {
		BlockPos o = origin(l, slot);
		int w = Mth.ceil(PIECES[i][2]) + 1;
		slice(l, o, i, -w, w, false);
		Vec3 c = piece(Vec3.atBottomCenterOf(sky(l, slot)), i);
		var rnd = l.getRandom();
		BlockState[] looks = { Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.DIRT.defaultBlockState(), Blocks.STONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState() };
		for (int k = 0; k < 34; k++) {
			double a = rnd.nextDouble() * Mth.TWO_PI, r = Math.sqrt(rnd.nextDouble()) * (PIECES[i][2] - 1.5);
			float size = 1.4f + 2.4f * rnd.nextFloat();
			int layer = rnd.nextInt(4);
			Vec3 from = c.add(Math.cos(a) * r - size / 2, -size - layer * 1.6, Math.sin(a) * r - size / 2);
			OrbitDebris.fly(l, looks[layer], from, from.add((rnd.nextDouble() - 0.5) * 14, -46 - 22 * rnd.nextDouble(), (rnd.nextDouble() - 0.5) * 14), size, new org.joml.Quaternionf(),
					new org.joml.Quaternionf().rotateXYZ(rnd.nextFloat() * 3, rnd.nextFloat() * 3, rnd.nextFloat() * 3), 1, 44 + rnd.nextInt(16), 0);
		}
	}

	// ================================================================ there and back

	public static void sendIn(ServerPlayer p, ServerLevel l, Vec3 at, float yaw, Level home, Vec3 gate) {
		Store.get(p.server).put(p.getUUID(), home.dimension(), gate);
		p.stopRiding();
		p.teleportTo(l, at.x, at.y, at.z, yaw, 0);
		p.setDeltaMovement(Vec3.ZERO);
		p.hurtMarked = true;
		p.resetFallDistance();
	}

	/** To the gate of the temple they came from. */
	public static void sendHome(ServerPlayer p) {
		Back b = Store.get(p.server).take(p.getUUID());
		if (!inside(p)) {
			return; // (gone by themselves)
		}
		ServerLevel to = b == null ? null : p.server.getLevel(b.level);
		Vec3 at = to == null ? null : b.at;
		if (to == null) {
			to = p.server.overworld();
			at = Vec3.atBottomCenterOf(to.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, to.getSharedSpawnPos()));
		}
		p.stopRiding();
		p.teleportTo(to, at.x, at.y, at.z, p.getYRot(), 0);
		p.setDeltaMovement(Vec3.ZERO);
		p.hurtMarked = true;
		p.resetFallDistance();
		p.invulnerableTime = 60;
	}

	record Back(ResourceKey<Level> level, Vec3 at) {
	}

	/** Where each of them came from. */
	static final class Store extends SavedData {
		private static final SavedData.Factory<Store> FACTORY = new SavedData.Factory<>(Store::new, Store::load, DataFixTypes.LEVEL);
		private final Map<UUID, Back> back = new HashMap<>();

		static Store get(MinecraftServer server) {
			return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "projecthero_ring_realm");
		}

		boolean has(UUID id) {
			return back.containsKey(id);
		}

		void put(UUID id, ResourceKey<Level> level, Vec3 at) {
			back.put(id, new Back(level, at));
			setDirty();
		}

		Back take(UUID id) {
			setDirty();
			return back.remove(id);
		}

		private static Store load(CompoundTag tag, HolderLookup.Provider r) {
			Store s = new Store();
			for (Tag q : tag.getList("Back", Tag.TAG_COMPOUND)) {
				CompoundTag t = (CompoundTag) q;
				ResourceLocation id = ResourceLocation.tryParse(t.getString("Level"));
				if (id != null && t.hasUUID("Id")) {
					s.back.put(t.getUUID("Id"), new Back(ResourceKey.create(Registries.DIMENSION, id), new Vec3(t.getDouble("X"), t.getDouble("Y"), t.getDouble("Z"))));
				}
			}
			return s;
		}

		@Override
		public CompoundTag save(CompoundTag tag, HolderLookup.Provider r) {
			ListTag l = new ListTag();
			back.forEach((id, b) -> {
				CompoundTag t = new CompoundTag();
				t.putUUID("Id", id);
				t.putString("Level", b.level.location().toString());
				t.putDouble("X", b.at.x);
				t.putDouble("Y", b.at.y);
				t.putDouble("Z", b.at.z);
				l.add(t);
			});
			tag.put("Back", l);
			return tag;
		}
	}
}
