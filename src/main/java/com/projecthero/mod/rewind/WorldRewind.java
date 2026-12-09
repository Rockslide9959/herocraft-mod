package com.projecthero.mod.rewind;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.miraculous.viperion.TimeRewind;
import com.projecthero.mod.squad.Squads;
import com.projecthero.mod.titanshifter.TitanCombat;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.18.2: the world rewind, shared by Viperion's Second Chance ({@code miraculous.viperion.SecondChance}) and Mandom
 * ({@code stand.Mandom}). Moved here out of {@code SecondChance} (v0.16.7) unchanged in what it does; only the checkpoint is
 * now keyed (Mandom keeps a rolling history of several at once) and carries its own {@link Options}.
 *
 * <p>Snapshotting a whole world would freeze the server, so it is lazy:
 * <ul>
 *   <li>at the checkpoint: a cheap note (position, health, effects, fire, air) of every loaded creature -- no save data;</li>
 *   <li>the moment anything is about to DIE ({@code ALLOW_DEATH}, anywhere): its full save data is copied ({@link #onLethal});</li>
 *   <li>every block change in every loaded chunk ({@code CityLevelChunkMixin}): the first old state per spot, AND the block
 *       entity's data;</li>
 *   <li>everything ADDED to the world since ({@code SecondChanceSpawnMixin}): new hostiles, drops, XP orbs and arrows are
 *       removed by the rewind (never a pet, never an item a player threw);</li>
 *   <li>a block or a creature whose chunk is unloaded when the rewind comes is put back the moment that chunk loads.</li>
 * </ul>
 * Players: the owner and every squadmate (with {@link Options#everyoneWithin}, every player that close too, as Mandom's rewind does):
 * position, health, hunger, effects, fire, air and
 * (per {@link Options}) every power timer ({@link TimeRewind}). A dead boss stays dead.
 */
public final class WorldRewind {
	/** How a checkpoint is taken and restored. */
	public record Options(int maxMobs, boolean allDimensions, boolean restoreOwnerPowers, DustParticleOptions colour,
			DustParticleOptions accent, double everyoneWithin) {
		/** Only the squad goes back with the owner (Viperion's fairness rule). */
		public Options(int maxMobs, boolean allDimensions, boolean restoreOwnerPowers, DustParticleOptions colour, DustParticleOptions accent) {
			this(maxMobs, allDimensions, restoreOwnerPowers, colour, accent, 0);
		}
	}

	public static final int MAX_BLOCKS = 250_000;
	public static final int MAX_NEW = 20_000;
	public static final double FX_RANGE = 48.0;
	public static final int FX_BLOCKS = 300;
	public static final float BOSS_HEALTH = 300f;

	public static final DustParticleOptions GREEN = new DustParticleOptions(new Vector3f(0.35f, 0.95f, 0.45f), 1.4f);
	public static final DustParticleOptions TEAL = new DustParticleOptions(new Vector3f(0.18f, 0.78f, 0.74f), 1.2f);

	record PlayerSnap(UUID id, ResourceKey<Level> dim, Vec3 pos, float yRot, float xRot, float health, float absorption, int food,
			float saturation, List<MobEffectInstance> effects, int fire, int air, TimeRewind.Snap powers) {
	}

	/** A creature as it was at the checkpoint (cheap: no save data). */
	record MobSnap(UUID id, ResourceKey<Level> dim, Vec3 pos, float yRot, float xRot, float health, boolean boss,
			List<MobEffectInstance> effects, int fire, int air) {
	}

	/** A creature that died since: its save data from the moment before it died, and where it fell. */
	record Dead(ResourceKey<Level> dim, CompoundTag tag, Vec3 pos, float yRot, float xRot) {
	}

	/** A block spot as it was: the state and (if it had one) its block entity's data. */
	public record BlockMemo(BlockState state, @Nullable CompoundTag be) {
	}

	/** One checkpoint. The owner's power ({@code SecondChance}, {@code Mandom}) keeps the extra counters it needs here. */
	public static final class Checkpoint {
		public final UUID key;
		public final UUID owner;
		public final ResourceKey<Level> dim;
		public final Vec3 center;
		public final long at;
		/** Changes are recorded until this game time (and the owner's power treats it as the window). */
		public long until;
		/** Viperion: rewinds left / the last rewind. */
		public int left;
		public long lastRewind;
		final Options options;
		final PlayerSnap self;
		final List<PlayerSnap> mates;
		final Map<UUID, MobSnap> mobs;
		final Map<UUID, Dead> dead = new HashMap<>();
		final Set<UUID> spawned = new HashSet<>();
		final Map<ResourceKey<Level>, Long2ObjectLinkedOpenHashMap<BlockMemo>> blocks = new HashMap<>();
		int blockCount;

		Checkpoint(UUID key, UUID owner, ResourceKey<Level> dim, Vec3 center, long at, long until, Options options, PlayerSnap self,
				List<PlayerSnap> mates, Map<UUID, MobSnap> mobs) {
			this.key = key;
			this.owner = owner;
			this.dim = dim;
			this.center = center;
			this.at = at;
			this.until = until;
			this.options = options;
			this.self = self;
			this.mates = mates;
			this.mobs = mobs;
		}

		/** Is that player one of the squadmates this checkpoint moves back with its owner? */
		public boolean moves(UUID player) {
			return mates.stream().anyMatch(s -> s.id().equals(player));
		}

		public int blockCount() {
			return blockCount;
		}

		public int mobCount() {
			return mobs.size();
		}
	}

	private static final class Pending {
		final Long2ObjectLinkedOpenHashMap<BlockMemo> blocks = new Long2ObjectLinkedOpenHashMap<>();
		final List<Runnable> mobs = new ArrayList<>();
	}

	private record ChunkKey(ResourceKey<Level> dim, long chunk) {
	}

	private static final Map<UUID, Checkpoint> CHECKPOINTS = new ConcurrentHashMap<>();
	private static final Map<ResourceKey<Level>, Long2ObjectOpenHashMap<Pending>> PENDING = new HashMap<>();
	private static final ArrayDeque<ChunkKey> READY = new ArrayDeque<>();
	/**
	 * Block entity data between the two halves of a {@code setBlockState}, per thread: v0.18.2 fix -- one shared stack was touched by
	 * the render thread too (a client-world block update) while the integrated server used it, and peeked an emptied stack (crash).
	 */
	private static final ThreadLocal<ArrayDeque<Object[]>> BE_STACK = ThreadLocal.withInitial(ArrayDeque::new);
	private static int restoring;

	private WorldRewind() {
	}

	/** {@code ServerStateReset}: every checkpoint and leftover (they hold block states and save data of whole worlds). */
	public static void clear() {
		CHECKPOINTS.clear();
		PENDING.clear();
		READY.clear();
		BE_STACK.get().clear();
		restoring = 0;
	}

	public static @Nullable Checkpoint get(UUID key) {
		return CHECKPOINTS.get(key);
	}

	public static void remove(UUID key) {
		CHECKPOINTS.remove(key);
	}

	public static void removeOwner(UUID owner) {
		CHECKPOINTS.values().removeIf(cp -> cp.owner.equals(owner));
	}

	/** Gametests: chunks still waiting for a rewind's leftovers. */
	public static int pendingChunks() {
		int n = 0;
		for (var m : PENDING.values()) {
			n += m.size();
		}
		return n;
	}

	public static boolean isBoss(LivingEntity e) {
		return e.getMaxHealth() >= BOSS_HEALTH || TitanCombat.isBoss(e);
	}

	// ---------------------------------------------------------------- the snapshots

	private static List<MobEffectInstance> effects(LivingEntity e) {
		List<MobEffectInstance> out = new ArrayList<>();
		for (MobEffectInstance i : e.getActiveEffects()) {
			out.add(new MobEffectInstance(i));
		}
		return out;
	}

	private static PlayerSnap snap(ServerPlayer p) {
		return new PlayerSnap(p.getUUID(), p.level().dimension(), p.position(), p.getYRot(), p.getXRot(), p.getHealth(), p.getAbsorptionAmount(),
				p.getFoodData().getFoodLevel(), p.getFoodData().getSaturationLevel(), effects(p), p.getRemainingFireTicks(), p.getAirSupply(),
				TimeRewind.snap(p));
	}

	private static MobSnap snap(LivingEntity e) {
		return new MobSnap(e.getUUID(), e.level().dimension(), e.position(), e.getYRot(), e.getXRot(), e.getHealth(), isBoss(e), effects(e),
				e.getRemainingFireTicks(), e.getAirSupply());
	}

	private static boolean noted(Entity e) {
		return e instanceof LivingEntity le && le.isAlive() && !(e instanceof Player) && !(e instanceof ArmorStand);
	}

	/**
	 * A checkpoint for {@code p} here and now, stored under {@code key} (replacing any there). Every loaded creature of the owner's
	 * dimension (nearest first, up to the cap) and, with {@link Options#allDimensions}, of every other dimension; the squad. Call it
	 * after any change to the owner's power state the snapshot should hold.
	 */
	public static Checkpoint take(ServerPlayer p, UUID key, long until, Options o) {
		ServerLevel level = p.serverLevel();
		long now = level.getGameTime();
		Vec3 c = p.position();
		Map<UUID, MobSnap> mobs = new LinkedHashMap<>();
		List<LivingEntity> here = new ArrayList<>();
		for (Entity e : level.getAllEntities()) {
			if (noted(e)) {
				here.add((LivingEntity) e);
			}
		}
		here.sort((a, b) -> Double.compare(a.distanceToSqr(c), b.distanceToSqr(c)));
		for (LivingEntity e : here) {
			if (mobs.size() >= o.maxMobs()) {
				break;
			}
			mobs.put(e.getUUID(), snap(e));
		}
		if (o.allDimensions()) {
			for (ServerLevel other : p.server.getAllLevels()) {
				if (other == level) {
					continue;
				}
				for (Entity e : other.getAllEntities()) {
					if (mobs.size() >= o.maxMobs()) {
						break;
					}
					if (noted(e)) {
						mobs.put(e.getUUID(), snap((LivingEntity) e));
					}
				}
			}
		}
		List<PlayerSnap> mates = new ArrayList<>();
		for (ServerPlayer other : p.server.getPlayerList().getPlayers()) {
			if (other != p && other.isAlive() && !other.isSpectator() && (Squads.areAllies(p, other) || within(p, other, o))) {
				mates.add(snap(other));
			}
		}
		Checkpoint cp = new Checkpoint(key, p.getUUID(), level.dimension(), c, now, until, o, snap(p), mates, mobs);
		CHECKPOINTS.put(key, cp);
		return cp;
	}

	// ---------------------------------------------------------------- the rewind

	/**
	 * The whole world back to {@code cp}: blocks, what was added since, the creatures, the dead, the squad, then the owner
	 * ({@code beforeOwner} runs just before the owner is put back). The checkpoint's records are used up (it stays stored, empty,
	 * so the owner's power can keep counting rewinds on it).
	 */
	public static void restore(ServerPlayer p, Checkpoint cp, @Nullable Runnable beforeOwner) {
		MinecraftServer server = p.server;
		restoring++;
		try {
			restoreBlocks(server, cp, p);
			removeNew(server, cp);
			for (MobSnap m : cp.mobs.values()) {
				ServerLevel ml = server.getLevel(m.dim());
				if (ml == null) {
					continue;
				}
				if (ml.getEntity(m.id()) instanceof LivingEntity le && le.isAlive() && !le.isRemoved() && ml.hasChunkAt(BlockPos.containing(m.pos()))
						&& le.getPassengers().stream().noneMatch(Player.class::isInstance)) {
					restore(le, m, near(p, le), cp.options);
				}
			}
			for (var en : new ArrayList<>(cp.dead.entrySet())) {
				UUID id = en.getKey();
				Dead d = en.getValue();
				MobSnap m = cp.mobs.get(id);
				ServerLevel ml = server.getLevel(m != null ? m.dim() : d.dim());
				if (ml == null) {
					continue;
				}
				Vec3 at = m != null ? m.pos() : d.pos();
				cp.dead.remove(id);
				UUID key = cp.key;
				Options o = cp.options;
				Runnable revive = () -> {
					LivingEntity back = revive(ml, d, m, o);
					if (back != null && !back.getUUID().equals(id)) {
						Checkpoint live = CHECKPOINTS.get(key);
						if (live != null && m != null) {
							live.mobs.remove(id);
							live.mobs.put(back.getUUID(), new MobSnap(back.getUUID(), m.dim(), m.pos(), m.yRot(), m.xRot(), m.health(), m.boss(), m.effects(),
									m.fire(), m.air()));
						}
					}
				};
				if (ml.hasChunkAt(BlockPos.containing(at))) {
					revive.run();
				} else {
					pending(ml.dimension(), new ChunkPos(BlockPos.containing(at)).toLong()).mobs.add(revive);
				}
			}
		} finally {
			restoring--;
		}
		cp.spawned.clear();
		for (PlayerSnap s : cp.mates) {
			ServerPlayer o = server.getPlayerList().getPlayer(s.id());
			ServerLevel sl = server.getLevel(s.dim());
			if (o != null && sl != null && o.isAlive() && !o.isSpectator() && (Squads.areAllies(p, o) || cp.options.everyoneWithin() > 0)) {
				restorePlayer(sl, o, s, true);
			}
		}
		if (beforeOwner != null) {
			beforeOwner.run();
		}
		ServerLevel ownLevel = server.getLevel(cp.self.dim());
		restorePlayer(ownLevel != null ? ownLevel : p.serverLevel(), p, cp.self, cp.options.restoreOwnerPowers());
	}

	/** Close enough to be taken back with the owner although not in their squad ({@link Options#everyoneWithin}). */
	private static boolean within(ServerPlayer p, ServerPlayer other, Options o) {
		return o.everyoneWithin() > 0 && other.level() == p.level() && other.distanceToSqr(p) <= o.everyoneWithin() * o.everyoneWithin();
	}

	private static boolean near(ServerPlayer p, Entity e) {
		return e.level() == p.level() && e.distanceToSqr(p) < FX_RANGE * FX_RANGE;
	}

	private static void removeNew(MinecraftServer server, Checkpoint cp) {
		for (UUID id : cp.spawned) {
			Entity e = null;
			for (ServerLevel l : server.getAllLevels()) {
				e = l.getEntity(id);
				if (e != null) {
					break;
				}
			}
			if (e == null || e.isRemoved()) {
				continue;
			}
			boolean gone = false;
			if (e instanceof Mob m && m instanceof Enemy && !isBoss(m) && !(m instanceof OwnableEntity o && o.getOwnerUUID() != null)) {
				gone = true;
			} else if (e instanceof ItemEntity item && item.getOwner() == null) {
				gone = true;
			} else if (e instanceof ExperienceOrb || e instanceof AbstractArrow) {
				gone = true;
			}
			if (gone) {
				if (e.level() instanceof ServerLevel sl && sl.random.nextInt(3) == 0) {
					sl.sendParticles(ParticleTypes.REVERSE_PORTAL, e.getX(), e.getY() + 0.5, e.getZ(), 6, 0.2, 0.3, 0.2, 0.02);
				}
				e.discard();
			}
		}
	}

	private static @Nullable LivingEntity revive(ServerLevel level, Dead d, @Nullable MobSnap m, Options o) {
		Entity still = level.getEntity(d.tag().hasUUID("UUID") ? d.tag().getUUID("UUID") : UUID.randomUUID());
		if (still != null) {
			if (still.isAlive() && !still.isRemoved()) {
				return null;
			}
			still.discard();
		}
		Entity back = EntityType.create(d.tag().copy(), level).orElse(null);
		if (!(back instanceof LivingEntity bl)) {
			return null;
		}
		if (level.getEntity(bl.getUUID()) != null) {
			bl.setUUID(UUID.randomUUID());
		}
		Vec3 at = m != null ? m.pos() : d.pos();
		bl.moveTo(at.x, at.y, at.z, m != null ? m.yRot() : d.yRot(), m != null ? m.xRot() : d.xRot());
		bl.deathTime = 0;
		bl.hurtTime = 0;
		bl.removeAllEffects();
		bl.clearFire();
		bl.setDeltaMovement(Vec3.ZERO);
		bl.resetFallDistance();
		if (m != null) {
			bl.setHealth(Math.min(bl.getMaxHealth(), Math.max(1f, m.health())));
			for (MobEffectInstance i : m.effects()) {
				bl.addEffect(new MobEffectInstance(i));
			}
			bl.setRemainingFireTicks(m.fire());
			bl.setAirSupply(m.air());
		} else {
			bl.setHealth(bl.getMaxHealth());
		}
		restoring++;
		try {
			if (!level.addFreshEntity(bl)) {
				return null;
			}
		} finally {
			restoring--;
		}
		if (level.random.nextInt(2) == 0) {
			level.sendParticles(o.colour(), bl.getX(), bl.getY() + bl.getBbHeight() * 0.5, bl.getZ(), 16, 0.3, 0.5, 0.3, 0.0);
		}
		return bl;
	}

	private static void restore(LivingEntity e, MobSnap m, boolean fx, Options o) {
		if (e.isPassenger()) {
			e.stopRiding();
		}
		e.teleportTo(m.pos().x, m.pos().y, m.pos().z);
		e.setYRot(m.yRot());
		e.setXRot(m.xRot());
		e.setYHeadRot(m.yRot());
		e.setYBodyRot(m.yRot());
		e.setDeltaMovement(Vec3.ZERO);
		e.hurtMarked = true;
		e.resetFallDistance();
		e.clearFire();
		e.setHealth(Math.min(e.getMaxHealth(), Math.max(1f, m.health())));
		if (m.fire() > 0) {
			e.setRemainingFireTicks(m.fire());
		}
		e.setAirSupply(m.air());
		e.hurtTime = 0;
		e.invulnerableTime = 0;
		e.removeAllEffects();
		for (MobEffectInstance i : m.effects()) {
			e.addEffect(new MobEffectInstance(i));
		}
		if (e instanceof Mob mob) {
			mob.getNavigation().stop();
		}
		if (fx) {
			((ServerLevel) e.level()).sendParticles(o.colour(), e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), 8, 0.3, 0.4, 0.3, 0.0);
		}
	}

	private static void restorePlayer(ServerLevel level, ServerPlayer o, PlayerSnap s, boolean powers) {
		if (o.isPassenger()) {
			o.stopRiding();
		}
		o.teleportTo(level, s.pos().x, s.pos().y, s.pos().z, s.yRot(), s.xRot());
		o.setDeltaMovement(Vec3.ZERO);
		o.hurtMarked = true;
		o.resetFallDistance();
		o.setHealth(Math.min(o.getMaxHealth(), Math.max(1f, s.health())));
		o.setAbsorptionAmount(s.absorption());
		o.getFoodData().setFoodLevel(s.food());
		o.getFoodData().setSaturation(s.saturation());
		o.removeAllEffects();
		for (MobEffectInstance i : s.effects()) {
			o.addEffect(new MobEffectInstance(i));
		}
		o.setRemainingFireTicks(s.fire());
		o.setAirSupply(s.air());
		if (powers) {
			TimeRewind.restore(o, s.powers());
		}
	}

	private static void restoreBlocks(MinecraftServer server, Checkpoint cp, ServerPlayer p) {
		int fx = 0;
		for (var dimEntry : cp.blocks.entrySet()) {
			ServerLevel level = server.getLevel(dimEntry.getKey());
			if (level == null) {
				continue;
			}
			for (var en : dimEntry.getValue().long2ObjectEntrySet()) {
				BlockPos bp = BlockPos.of(en.getLongKey());
				if (!level.hasChunkAt(bp)) {
					pending(level.dimension(), ChunkPos.asLong(SectionPos.blockToSectionCoord(bp.getX()), SectionPos.blockToSectionCoord(bp.getZ())))
							.blocks.put(en.getLongKey(), en.getValue());
					continue;
				}
				putBack(level, bp, en.getValue());
				if (fx < FX_BLOCKS && level == p.level() && level.random.nextInt(4) == 0 && bp.distToCenterSqr(p.position()) < FX_RANGE * FX_RANGE) {
					fx++;
					level.sendParticles(cp.options.accent(), bp.getX() + 0.5, bp.getY() + 0.5, bp.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.0);
				}
			}
		}
		cp.blocks.clear();
		cp.blockCount = 0;
	}

	private static void putBack(ServerLevel level, BlockPos bp, BlockMemo memo) {
		restoring++;
		try {
			if (level.getBlockState(bp) != memo.state()) {
				level.setBlock(bp, memo.state(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
			if (memo.be() != null) {
				BlockEntity be = level.getBlockEntity(bp);
				if (be != null) {
					be.loadWithComponents(memo.be(), level.registryAccess());
					be.setChanged();
					level.sendBlockUpdated(bp, memo.state(), memo.state(), Block.UPDATE_ALL);
				}
			}
		} finally {
			restoring--;
		}
	}

	private static Pending pending(ResourceKey<Level> dim, long chunk) {
		return PENDING.computeIfAbsent(dim, k -> new Long2ObjectOpenHashMap<>()).computeIfAbsent(chunk, k -> new Pending());
	}

	/** A ring of particles round {@code c}. */
	public static void ring(ServerLevel level, ParticleOptions particle, Vec3 c, double r, int n) {
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n;
			level.sendParticles(particle, c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
		}
	}

	/** A clock face of light: a ring, twelve marks, two hands. */
	public static void clockRipple(ServerLevel level, Vec3 c, double r, DustParticleOptions colour, DustParticleOptions accent) {
		ring(level, colour, c.add(0, 0.1, 0), r, 36);
		ring(level, accent, c.add(0, 0.15, 0), r * 0.6, 20);
		for (int i = 0; i < 12; i++) {
			double a = Math.PI * 2 * i / 12;
			level.sendParticles(ParticleTypes.END_ROD, c.x + Math.cos(a) * r * 0.85, c.y + 0.12, c.z + Math.sin(a) * r * 0.85, 1, 0, 0.02, 0, 0.0);
		}
		for (int k = 1; k <= 6; k++) {
			double t = k / 6.0;
			level.sendParticles(colour, c.x + t * r * 0.7, c.y + 0.14, c.z, 1, 0, 0, 0, 0);
			level.sendParticles(colour, c.x, c.y + 0.14, c.z - t * r * 0.45, 1, 0, 0, 0, 0);
		}
		level.sendParticles(colour, c.x, c.y + 1.0, c.z, 30, 0.5, 0.9, 0.5, 0.0);
	}

	// ---------------------------------------------------------------- the world-wide hooks (one empty-map check when nothing is live)

	/** {@code ALLOW_DEATH}, any creature anywhere: about to die -- its save data, for the rewind to rebuild it. */
	public static void onLethal(LivingEntity e) {
		if (CHECKPOINTS.isEmpty() || restoring > 0 || e.level().isClientSide() || e instanceof Player || e instanceof ArmorStand
				|| isBoss(e) || !e.getType().canSerialize()) {
			return;
		}
		UUID id = e.getUUID();
		long now = e.level().getGameTime();
		CompoundTag tag = null;
		for (Checkpoint cp : CHECKPOINTS.values()) {
			if (now >= cp.until || cp.spawned.contains(id) || cp.dead.containsKey(id)) {
				continue;
			}
			if (tag == null) {
				tag = new CompoundTag();
				tag.putString("id", EntityType.getKey(e.getType()).toString());
				e.saveWithoutId(tag);
				tag.remove("Passengers");
			}
			cp.dead.put(id, new Dead(e.level().dimension(), tag, e.position(), e.getYRot(), e.getXRot()));
		}
	}

	/** {@code SecondChanceSpawnMixin}: something was added to the world (not loaded from disk). */
	public static void onFreshEntity(Entity e) {
		if (CHECKPOINTS.isEmpty() || restoring > 0 || e instanceof Player) {
			return;
		}
		long now = e.level().getGameTime();
		for (Checkpoint cp : CHECKPOINTS.values()) {
			if (now < cp.until && cp.spawned.size() < MAX_NEW) {
				cp.spawned.add(e.getUUID());
			}
		}
	}

	/** {@code CityLevelChunkMixin}, HEAD of {@code setBlockState}: the spot's block entity data, before it changes. */
	public static void beforeBlockChange(Level level, BlockPos pos) {
		if (CHECKPOINTS.isEmpty() || level.isClientSide()) {
			return;
		}
		CompoundTag be = null;
		if (restoring == 0 && !rememberedEverywhere(level.dimension(), pos.asLong())) {
			BlockEntity b = level.getChunkAt(pos).getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK);
			if (b != null) {
				be = b.saveWithFullMetadata(level.registryAccess());
			}
		}
		BE_STACK.get().push(new Object[] { pos.asLong(), be });
	}

	private static boolean rememberedEverywhere(ResourceKey<Level> dim, long key) {
		for (Checkpoint cp : CHECKPOINTS.values()) {
			var m = cp.blocks.get(dim);
			if (m == null || !m.containsKey(key)) {
				return false;
			}
		}
		return true;
	}

	/** {@code CityLevelChunkMixin}, RETURN of {@code setBlockState}: a block changed (old null: nothing did). Must stay cheap. */
	public static void onBlockChanged(Level level, BlockPos pos, @Nullable BlockState old, BlockState neu) {
		if (level.isClientSide()) {
			return; // the rewind records the server's world only (a client world's block updates come from packets)
		}
		CompoundTag be = null;
		ArrayDeque<Object[]> stack = BE_STACK.get();
		Object[] top = stack.peek();
		if (top != null && (long) top[0] == pos.asLong()) {
			stack.pop();
			be = (CompoundTag) top[1];
		}
		if (old == null || CHECKPOINTS.isEmpty() || restoring > 0 || old == neu) {
			return;
		}
		ResourceKey<Level> dim = level.dimension();
		long now = level.getGameTime();
		long key = pos.asLong();
		for (Checkpoint cp : CHECKPOINTS.values()) {
			if (now >= cp.until || cp.blockCount >= MAX_BLOCKS) {
				continue;
			}
			var m = cp.blocks.computeIfAbsent(dim, k -> new Long2ObjectLinkedOpenHashMap<>());
			if (!m.containsKey(key)) {
				m.put(key, new BlockMemo(old, be));
				cp.blockCount++;
			}
		}
	}

	/** {@code CHUNK_LOAD}: a chunk with leftovers from a rewind -- put back on the next server tick. */
	public static void onChunkLoad(ServerLevel level, LevelChunk chunk) {
		if (PENDING.isEmpty()) {
			return;
		}
		var m = PENDING.get(level.dimension());
		if (m != null && m.containsKey(chunk.getPos().toLong())) {
			READY.add(new ChunkKey(level.dimension(), chunk.getPos().toLong()));
		}
	}

	public static void serverTick(MinecraftServer server) {
		BE_STACK.get().clear();
		while (!READY.isEmpty()) {
			ChunkKey k = READY.poll();
			ServerLevel level = server.getLevel(k.dim());
			var m = PENDING.get(k.dim());
			if (level == null || m == null) {
				continue;
			}
			ChunkPos cp = new ChunkPos(k.chunk());
			if (!level.hasChunk(cp.x, cp.z)) {
				continue;
			}
			Pending pend = m.remove(k.chunk());
			if (m.isEmpty()) {
				PENDING.remove(k.dim());
			}
			if (pend == null) {
				continue;
			}
			for (var en : pend.blocks.long2ObjectEntrySet()) {
				putBack(level, BlockPos.of(en.getLongKey()), en.getValue());
			}
			restoring++;
			try {
				for (Runnable r : pend.mobs) {
					r.run();
				}
			} finally {
				restoring--;
			}
		}
		if (CHECKPOINTS.isEmpty()) {
			return;
		}
		CHECKPOINTS.values().removeIf(cp -> server.getPlayerList().getPlayer(cp.owner) == null);
	}
}
