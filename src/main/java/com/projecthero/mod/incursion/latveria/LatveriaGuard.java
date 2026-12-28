package com.projecthero.mod.incursion.latveria;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

import it.unimi.dsi.fastutil.longs.Long2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.11: nobody digs into the castle, its rock, its bridge or the laboratory under it; everywhere else in Latveria whatever is broken
 * grows back after half a minute. Nothing is remembered: what belongs where comes from {@link LatveriaPlan}, and a chunk is looked over
 * when it loads, so damage from before a restart heals too. Blocks that players put down outside the castle stay.
 */
public final class LatveriaGuard {
	static final int HEAL_AFTER = 600, HEAL_AT_ONCE = 60;
	/** Per level, places that aren't as they should be, and since when. */
	private static final Map<Level, Long2LongLinkedOpenHashMap> BROKEN = new WeakHashMap<>();
	/** Per level, chunks that have come in and still have to be looked over. */
	private static final Map<Level, LongLinkedOpenHashSet> LOOK = new WeakHashMap<>();
	/** Our own writing (repairs, and Doom's magic that puts back what it takes). */
	private static int writing;

	private LatveriaGuard() {
	}

	static void initialize() {
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> {
			if (level instanceof ServerLevel s && guarded(s, pos)) {
				if (player instanceof ServerPlayer p) {
					p.displayClientMessage(Component.translatable("message.projecthero.latveria.guarded").withStyle(ChatFormatting.GREEN), true);
				}
				return false;
			}
			if (level instanceof ServerLevel s && !player.isCreative() && worth(s, pos, state)) {
				s.destroyBlock(pos, false, player); // it grows back, so it can't be mined for ever
				return false;
			}
			return true;
		});
	}

	/** One of the land's own blocks that is worth something: metal, lamps, furniture. Wood, snow and stone may be taken. */
	private static boolean worth(Level level, BlockPos pos, BlockState is) {
		LatveriaSite.Place p = LatveriaSite.of(level);
		if (p == null || !p.holds(pos.getX(), pos.getZ()) || is.is(BlockTags.LOGS) || is.is(BlockTags.LEAVES) || is.is(BlockTags.BASE_STONE_OVERWORLD) || is.is(BlockTags.SNOW)
				|| is.is(Blocks.COBBLESTONE) || is.is(Blocks.GRAVEL)) {
			return false;
		}
		BlockState want = p.plan().at(pos.getX() - p.x(), pos.getY(), pos.getZ() - p.z());
		return want != null && want.is(is.getBlock());
	}

	/** An explosion: the castle stands, and what else it breaks here leaves nothing worth taking. */
	public static void explosion(Level level, java.util.List<BlockPos> blow) {
		if (LatveriaSite.of(level) != null) {
			blow.removeIf(pos -> {
				if (guarded(level, pos)) {
					return true;
				}
				if (worth(level, pos, level.getBlockState(pos))) {
					level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
					return true;
				}
				return false;
			});
		}
	}

	/** Is this block one the land put there (so Doom may take it and it comes back)? */
	public static boolean ours(Level level, BlockPos pos, BlockState is) {
		LatveriaSite.Place p = LatveriaSite.of(level);
		if (p == null || !p.holds(pos.getX(), pos.getZ()) || level.getBlockEntity(pos) != null) {
			return false;
		}
		BlockState want = p.plan().at(pos.getX() - p.x(), pos.getY(), pos.getZ() - p.z());
		return want != null && want.is(is.getBlock());
	}

	static void clear() {
		BROKEN.clear();
		LOOK.clear();
		writing = 0;
	}

	/** Runs {@code r} with leave to change the castle. */
	public static void allowed(Runnable r) {
		writing++;
		try {
			r.run();
		} finally {
			writing--;
		}
	}

	/** Part of the castle, its rock, its bridge or the laboratory. */
	public static boolean guarded(Level level, BlockPos pos) {
		LatveriaSite.Place p = LatveriaSite.of(level);
		return p != null && p.holds(pos.getX(), pos.getZ()) && pos.getY() >= p.plan().lowest && p.plan().guarded(pos.getX() - p.x(), pos.getZ() - p.z());
	}

	/** {@code Level.setBlock}: may this change happen? A door may open and snow may fall; the stone stays. */
	public static boolean denies(Level level, BlockPos pos, BlockState to) {
		if (writing > 0 || level.isClientSide || LatveriaSite.of(level) == null || !level.getServer().isSameThread() || !guarded(level, pos)) {
			return false;
		}
		BlockState is = level.getBlockState(pos);
		return is.getBlock() != to.getBlock() && !(is.isAir() && to.is(Blocks.SNOW)) && !(is.is(Blocks.SNOW) && to.isAir()) && !(to.isAir() && is.is(BlockTags.FIRE));
	}

	/** {@code LevelChunk.setBlockState}: something changed. */
	public static void changed(Level level, BlockPos pos, BlockState to) {
		LatveriaSite.Place p = LatveriaSite.of(level);
		if (writing > 0 || p == null || !p.holds(pos.getX(), pos.getZ()) || !level.getServer().isSameThread()) {
			return;
		}
		BlockState want = p.plan().at(pos.getX() - p.x(), pos.getY(), pos.getZ() - p.z());
		if (wrong(want, to, guarded(level, pos))) {
			broken(level).putIfAbsent(pos.asLong(), level.getGameTime());
		}
	}

	private static Long2LongLinkedOpenHashMap broken(Level level) {
		return BROKEN.computeIfAbsent(level, l -> new Long2LongLinkedOpenHashMap());
	}

	/** Chests and other blocks that hold things aren't given back, and what a player built in the open stays. */
	private static boolean wrong(BlockState want, BlockState is, boolean guarded) {
		if (want == null || LatveriaPainter.same(want, is) || want.is(Blocks.CHEST) || want.is(Blocks.SNOW) || want.is(Blocks.BARREL) || want.is(Blocks.FURNACE) || want.is(Blocks.SMOKER)) {
			return false;
		}
		return guarded || !want.isAir() && gap(is);
	}

	private static boolean gap(BlockState s) {
		return s.isAir() || s.canBeReplaced() || s.is(BlockTags.FIRE);
	}

	/** A chunk of the land came in. Where nobody has ever been nothing can be missing; the others are looked over one each tick. */
	static void loaded(ServerLevel level, LevelChunk chunk) {
		LatveriaSite.Place p = LatveriaSite.of(level);
		if (p == null || !p.near(chunk.getPos().x, chunk.getPos().z, 0)) {
			return;
		}
		int cu = chunk.getPos().x - (p.x() >> 4), cv = chunk.getPos().z - (p.z() >> 4);
		if (chunk.getInhabitedTime() > 0 || p.first() || LatveriaLab.near(p.plan(), cu, cv)) {
			LOOK.computeIfAbsent(level, l -> new LongLinkedOpenHashSet()).add(chunk.getPos().toLong());
		}
	}

	/** Looks over the next chunk that waits for it. False: none does. */
	private static boolean lookNext(ServerLevel level) {
		LongLinkedOpenHashSet wait = LOOK.get(level);
		if (wait == null || wait.isEmpty()) {
			return false;
		}
		ChunkPos c = new ChunkPos(wait.removeFirstLong());
		LevelChunk chunk = level.getChunkSource().getChunkNow(c.x, c.z);
		if (chunk != null) {
			look(level, chunk);
		}
		return true;
	}

	/** See what is missing in a chunk. */
	private static void look(ServerLevel level, LevelChunk chunk) {
		LatveriaSite.Place p = LatveriaSite.of(level);
		if (p == null || !p.near(chunk.getPos().x, chunk.getPos().z, 0)) {
			return;
		}
		LatveriaPlan plan = p.plan();
		int cu = chunk.getPos().x - (p.x() >> 4), cv = chunk.getPos().z - (p.z() >> 4), low = plan.lowest, high = 0;
		for (int i = 0; i < 256; i++) {
			high = Math.max(high, plan.height((cu << 4) + (i & 15), (cv << 4) + (i >> 4)));
		}
		high = Math.max(high, plan.highest(cu, cv));
		BlockState[] cells = new BlockState[high - low + 1 << 8];
		plan.fill(cu, cv, low, cells);
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		for (int i = 0; i < 256; i++) {
			int u = (cu << 4) + (i & 15), v = (cv << 4) + (i >> 4), h = plan.height(u, v);
			if (plan.blend(u, v) > 0) {
				continue;
			}
			boolean g = plan.guarded(u, v);
			for (int y = g ? low : h - 3; y <= high; y++) {
				BlockState want = cells[y - low << 8 | i];
				if (want == null) {
					if (y > h && !g) {
						continue;
					}
					want = y > h ? plan.over(u, y, v, h) : plan.ground(u, y, v, h);
				}
				at.set(chunk.getPos().getMinBlockX() + (i & 15), y, chunk.getPos().getMinBlockZ() + (i >> 4));
				if (wrong(want, chunk.getBlockState(at), g)) {
					broken(level).putIfAbsent(at.asLong(), level.getGameTime() - HEAL_AFTER);
				}
			}
		}
	}

	static void tick(ServerLevel level) {
		if (!LOOK.isEmpty()) {
			lookNext(level);
		}
		Long2LongLinkedOpenHashMap map = BROKEN.get(level);
		if (map == null || map.isEmpty() || level.getGameTime() % 10 != 0) {
			return;
		}
		heal(level, map, HEAL_AFTER);
	}

	/** Mends what has been broken for {@code after} ticks. Returns how much. */
	static int heal(ServerLevel level, Long2LongLinkedOpenHashMap map, int after) {
		LatveriaSite.Place p = LatveriaSite.of(level);
		int[] done = { 0 };
		allowed(() -> {
			int looked = 0;
			for (Iterator<it.unimi.dsi.fastutil.longs.Long2LongMap.Entry> it = map.long2LongEntrySet().iterator(); it.hasNext() && done[0] < HEAL_AT_ONCE && looked++ < 2000;) {
				var e = it.next();
				BlockPos pos = BlockPos.of(e.getLongKey());
				if (level.getGameTime() - e.getLongValue() < after) {
					continue;
				}
				if (p == null || !level.isLoaded(pos)) {
					it.remove(); // looked over again when it loads
					continue;
				}
				BlockState want = p.plan().at(pos.getX() - p.x(), pos.getY(), pos.getZ() - p.z()), is = level.getBlockState(pos);
				if (!wrong(want, is, guarded(level, pos))) {
					it.remove();
					continue;
				}
				if (!want.isAir() && !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(0.4)).isEmpty()) {
					continue;
				}
				level.setBlock(pos, want, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
				if (done[0]++ % 6 == 0 && !want.isAir()) {
					level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, want), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 5, 0.4, 0.4, 0.4, 0);
				}
				it.remove();
			}
		});
		return done[0];
	}

	/** Tests: everything mends now. */
	public static int healNow(ServerLevel level) {
		while (lookNext(level)) {
			// all of them now
		}
		Long2LongLinkedOpenHashMap map = BROKEN.get(level);
		int all = 0;
		for (int i = 0; map != null && !map.isEmpty() && i < 1000; i++) {
			int n = heal(level, map, 0);
			all += n;
			if (n == 0) {
				break;
			}
		}
		return all;
	}
}
