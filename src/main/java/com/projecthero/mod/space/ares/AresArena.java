package com.projecthero.mod.space.ares;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.block.SpaceMarkerBlock;
import com.projecthero.mod.space.block.SpaceMarkerBlockEntity;
import com.projecthero.mod.space.mob.SpaceMobs;
import com.projecthero.mod.space.mob.SpacePirateEntity;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;

/**
 * v0.17.7 space phase 3: where the Ares Colossus (and the Pirate Outpost's guards) come from.
 *
 * <ul>
 *   <li><b>The arena marker</b> (phase 2's {@code projecthero:ares_colossus_marker}, in the sealed chamber on the dais at the centre
 *       of the Martian Ruins arena). When a player comes within 40 blocks, {@link #openChamber}: the chamber's stone and red glass
 *       (r {@link #CHAMBER_RADIUS}, marker Y .. +6) crumbles and a dormant Colossus kneels on the marker spot, its home there. The Colossus
 *       itself wakes when a player comes within its own arena radius (30).
 *       <br>v0.18.5 (replayable for every team): the marker remembers its Colossus and the chamber blocks it broke. When that Colossus is
 *       gone (killed, or missing for {@link #MISSING_SECONDS} while a player is near), the chamber is rebuilt and the marker re-arms: the
 *       next survival/adventure player within 40 blocks, {@link #REARM_TICKS} later at the earliest, raises a new one. Only one at a time
 *       per ruin. Each fighter gets their own reward ({@link #reward}, {@link AresData}).</li>
 *   <li><b>The Pirate Outpost's spawner room</b> ({@code pirate_spawner_marker}): a guard crew of {@link #OUTPOST_GUARDS} Space
 *       Pirates launches from the pedestal when a player first comes within 24 blocks. v0.18.5: once the last of them is dead, a new crew
 *       stands guard {@link #GUARD_RESPAWN_TICKS} (one Minecraft day) later, at the first second nobody is within {@link #GUARD_QUIET_RADIUS}.</li>
 *   <li><b>{@code /phares summon}</b> (op): a dormant Colossus at your feet, home there -- walk off and back in to wake it.
 *       {@code /phares summon awake} wakes it at once; {@code /phares reset} puts every Colossus within 96 blocks back to sleep.
 *       The spawn egg makes a dormant one too.</li>
 * </ul>
 * Worlds from before 0.18.5: a spent (AWAKE) arena marker adopts the Colossus still sleeping there, or re-arms if there is none (no chamber
 * to rebuild: it was not recorded). A spent outpost marker starts its one-day guard timer the first time its chunk is loaded.
 */
public final class AresArena {
	public static final int CHAMBER_RADIUS = 6;
	public static final int OUTPOST_GUARDS = 4;
	/** v0.18.5: seconds a remembered Colossus may be missing (with a player near enough for it to be loaded) before the marker gives up on it. */
	public static final int MISSING_SECONDS = 10;
	/** v0.18.5: ticks after a Colossus's body is gone before the marker may raise the next one (the rebuilt chamber stands that long). */
	public static final int REARM_TICKS = 100;
	/** v0.18.5: one Minecraft day. */
	public static final int GUARD_RESPAWN_TICKS = 24_000;
	public static final int GUARD_QUIET_RADIUS = 48;
	/** v0.18.5: seconds a guard may be missing while the marker is loaded (chased off into unloaded chunks) before it counts as gone. */
	public static final int GUARD_MISSING_SECONDS = 60;
	private static final String GUARD_TAG = "projecthero.outpost_guard.";
	/** Test hook: the quiet radius the guards wait for (gametests shrink it so other tests' players don't count). */
	public static int guardQuietRadiusForTest = GUARD_QUIET_RADIUS;

	private AresArena() {
	}

	public static void initialize() {
		SpaceMarkerBlock.onSecond(SpaceMarkerBlock.Kind.ARES_COLOSSUS, AresArena::colossusSecond);
		SpaceMarkerBlock.onSecond(SpaceMarkerBlock.Kind.PIRATE_SPAWNER, AresArena::outpostSecond);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 == 0) {
				AresData.get(server).tick(server);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof SpacePirateEntity && entity.level() instanceof ServerLevel level) {
				guardDied(level, entity);
			}
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, ctx, env) -> dispatcher.register(Commands.literal("phares")
				.requires(s -> s.hasPermission(2))
				.then(Commands.literal("summon")
						.executes(c -> summon(c.getSource().getPlayerOrException(), false))
						.then(Commands.literal("awake").executes(c -> summon(c.getSource().getPlayerOrException(), true))))
				.then(Commands.literal("reset").executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					int n = 0;
					for (AresColossusEntity e : p.serverLevel().getEntitiesOfClass(AresColossusEntity.class, p.getBoundingBox().inflate(96))) {
						e.resetToSleep(p.serverLevel());
						n++;
					}
					int fn = n;
					c.getSource().sendSuccess(() -> Component.literal("Reset " + fn + " Ares Colossus"), true);
					return n;
				}))));
	}

	private static int summon(ServerPlayer p, boolean awake) {
		AresColossusEntity e = raise(p.serverLevel(), p.blockPosition(), p.getYRot());
		if (e == null) {
			return 0;
		}
		if (awake) {
			e.wake();
		}
		return 1;
	}

	/** A dormant Colossus kneeling at {@code pos} (its home). */
	public static AresColossusEntity raise(ServerLevel level, BlockPos pos, float yaw) {
		AresColossusEntity e = SpaceMobs.ARES_COLOSSUS.create(level);
		if (e == null) {
			return null;
		}
		e.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0f);
		e.setYHeadRot(yaw);
		e.setYBodyRot(yaw);
		e.setHome(pos);
		e.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
		level.addFreshEntity(e);
		return e;
	}

	/** Is this one of the sealed chamber's blocks (polished Martian rock, Martian rock bricks, red glass)? */
	static boolean chamberBlock(BlockState s) {
		return s.is(Blocks.RED_STAINED_GLASS) || s.is(Blocks.RED_STAINED_GLASS_PANE)
				|| (SpaceBlocks.POLISHED_MARTIAN_ROCK != null && s.is(SpaceBlocks.POLISHED_MARTIAN_ROCK))
				|| (SpaceBlocks.MARTIAN_ROCK_BRICKS != null && s.is(SpaceBlocks.MARTIAN_ROCK_BRICKS));
	}

	/** Breaks the sealed chamber round the marker and raises the dormant Colossus on the marker spot. */
	public static AresColossusEntity openChamber(ServerLevel level, BlockPos marker) {
		return openChamber(level, marker, null);
	}

	/**
	 * As {@link #openChamber(ServerLevel, BlockPos)}; v0.18.5: when {@code record} is given and has no {@code Chamber} list yet, the broken
	 * blocks are written there so {@link #reseal} can put them back.
	 */
	public static AresColossusEntity openChamber(ServerLevel level, BlockPos marker, CompoundTag record) {
		boolean keep = record != null && !record.contains("Chamber");
		ListTag broke = new ListTag();
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		int broken = 0;
		for (int dy = 0; dy <= 6; dy++) {
			for (int dx = -CHAMBER_RADIUS; dx <= CHAMBER_RADIUS; dx++) {
				for (int dz = -CHAMBER_RADIUS; dz <= CHAMBER_RADIUS; dz++) {
					if (dx * dx + dz * dz > CHAMBER_RADIUS * CHAMBER_RADIUS) {
						continue;
					}
					m.set(marker.getX() + dx, marker.getY() + dy, marker.getZ() + dz);
					BlockState s = level.getBlockState(m);
					if (chamberBlock(s)) {
						if (level.random.nextInt(4) == 0) {
							level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), m.getX() + 0.5, m.getY() + 0.5, m.getZ() + 0.5, 4, 0.3, 0.3, 0.3,
									0.05);
						}
						if (keep) {
							CompoundTag c = new CompoundTag();
							c.putLong("P", m.asLong());
							c.put("S", NbtUtils.writeBlockState(s));
							broke.add(c);
						}
						level.setBlock(m, Blocks.AIR.defaultBlockState(), 3);
						broken++;
					}
				}
			}
		}
		if (keep) {
			record.put("Chamber", broke);
		}
		AresColossusEntity e = raise(level, marker, level.random.nextFloat() * 360f);
		ProjectHeroMod.LOGGER.info("[ProjectHero] Ares Colossus raised at {} ({} chamber blocks broken)", marker, broken);
		return e;
	}

	/** v0.18.5: puts back the chamber blocks the first raise broke, where they are air and nobody stands. Returns how many. */
	public static int reseal(ServerLevel level, CompoundTag record) {
		int n = 0;
		var blocks = level.holderLookup(Registries.BLOCK);
		for (Tag t : record.getList("Chamber", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) t;
			BlockPos p = BlockPos.of(c.getLong("P"));
			if (!level.isLoaded(p) || !level.getBlockState(p).isAir()
					|| !level.getEntitiesOfClass(LivingEntity.class, new AABB(p), e -> e.isAlive() && !e.isSpectator()).isEmpty()) {
				continue;
			}
			level.setBlock(p, NbtUtils.readBlockState(blocks, c.getCompound("S")), 3);
			n++;
		}
		return n;
	}

	// ---------------------------------------------------------------- v0.18.5: the arena marker re-arms

	/** The Colossus already about whose home is this marker, or null. */
	static AresColossusEntity colossusOf(ServerLevel level, BlockPos marker) {
		List<AresColossusEntity> all = level.getEntitiesOfClass(AresColossusEntity.class, new AABB(marker).inflate(AresConfig.stats().arenaRadius + 24),
				e -> e.isAlive() && marker.equals(e.home()));
		return all.isEmpty() ? null : all.get(0);
	}

	private static void colossusSecond(ServerLevel level, BlockPos pos, BlockState state, SpaceMarkerBlockEntity be) {
		CompoundTag d = be.data();
		int radius = SpaceMarkerBlock.Kind.ARES_COLOSSUS.radius;
		if (d.hasUUID("Colossus")) {
			Entity e = level.getEntity(d.getUUID("Colossus"));
			if (e instanceof AresColossusEntity && !e.isRemoved()) {
				if (d.contains("Missing")) {
					d.remove("Missing");
					be.setChanged();
				}
				return;
			}
			if (SpaceMarkerBlock.nearestPlayer(level, pos, radius) == null) {
				return; // nobody near: it may only be unloaded
			}
			int miss = d.getInt("Missing") + 1;
			d.putInt("Missing", miss);
			be.setChanged();
			if (miss >= MISSING_SECONDS) {
				rearm(level, d, 0);
				be.setChanged();
			}
			return;
		}
		if (!d.getBoolean("V2")) {
			if (state.getValue(SpaceMarkerBlock.AWAKE)) {
				// spent before 0.18.5: adopt the Colossus still about, or re-arm once it's plainly gone
				AresColossusEntity old = colossusOf(level, pos);
				if (old != null) {
					d.putUUID("Colossus", old.getUUID());
					d.putBoolean("V2", true);
					d.remove("Missing");
					be.setChanged();
					return;
				}
				if (SpaceMarkerBlock.nearestPlayer(level, pos, radius) == null) {
					return;
				}
				int miss = d.getInt("Missing") + 1;
				d.putInt("Missing", miss);
				be.setChanged();
				if (miss < MISSING_SECONDS) {
					return;
				}
				d.remove("Missing");
			}
			d.putBoolean("V2", true);
			be.setChanged();
		}
		if (level.getGameTime() < d.getLong("ReadyAt")) {
			return;
		}
		if (SpaceMarkerBlock.nearestPlayer(level, pos, radius) == null) {
			return;
		}
		AresColossusEntity c = openChamber(level, pos, d);
		if (c != null) {
			d.putUUID("Colossus", c.getUUID());
			d.remove("Missing");
			be.setChanged();
			SpaceMarkerBlock.wake(level, pos);
		}
	}

	private static void rearm(ServerLevel level, CompoundTag d, int delay) {
		d.remove("Colossus");
		d.remove("Missing");
		d.putBoolean("V2", true);
		d.putLong("ReadyAt", level.getGameTime() + delay);
		reseal(level, d);
	}

	/** Called when a Colossus's body is destroyed (its death is over, /kill, discard): its marker, if it has one, re-arms. */
	static void colossusGone(ServerLevel level, AresColossusEntity colossus) {
		BlockPos h = colossus.home();
		if (!level.isLoaded(h) || !(level.getBlockEntity(h) instanceof SpaceMarkerBlockEntity be)) {
			return;
		}
		CompoundTag d = be.data();
		if (d.hasUUID("Colossus") && d.getUUID("Colossus").equals(colossus.getUUID())) {
			rearm(level, d, REARM_TICKS);
			be.setChanged();
		}
	}

	/** One fighter's share of a beaten Colossus: their own roll of {@code entities/ares_colossus} (the Core included) and its experience. */
	public static void reward(ServerPlayer p) {
		com.projecthero.mod.viltrumite.ViltrumClears.safeRecord(p, com.projecthero.mod.viltrumite.ViltrumClears.Planet.MARS); // v0.18.7: the Viltrumite invasion trigger
		var table = p.server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, AresColossusEntity.LOOT));
		LootParams params = new LootParams.Builder(p.serverLevel())
				.withParameter(LootContextParams.THIS_ENTITY, p)
				.withParameter(LootContextParams.ORIGIN, p.position())
				.withParameter(LootContextParams.DAMAGE_SOURCE, p.damageSources().generic())
				.withParameter(LootContextParams.LAST_DAMAGE_PLAYER, p)
				.create(LootContextParamSets.ENTITY);
		for (ItemStack s : table.getRandomItems(params)) {
			if (!p.getInventory().add(s)) {
				p.drop(s, false);
			}
		}
		p.giveExperiencePoints(AresConfig.stats().experience);
		p.sendSystemMessage(Component.translatable("entity.projecthero.ares_colossus.beaten").withStyle(ChatFormatting.GOLD));
	}

	// ---------------------------------------------------------------- the outpost's guards

	/** The outpost's guards: a crew of Space Pirates round the spawner pedestal, already hunting whoever came near. */
	public static int guardCrew(ServerLevel level, BlockPos marker, ServerPlayer player) {
		return spawnCrew(level, marker, player).size();
	}

	private static List<UUID> spawnCrew(ServerLevel level, BlockPos marker, ServerPlayer player) {
		List<UUID> ids = new ArrayList<>();
		for (int i = 0; i < OUTPOST_GUARDS; i++) {
			SpacePirateEntity p = SpaceMobs.SPACE_PIRATE.create(level);
			if (p == null) {
				continue;
			}
			double a = Math.PI * 2 * i / OUTPOST_GUARDS;
			p.moveTo(marker.getX() + 0.5 + Math.cos(a) * 2, marker.getY() + 1.5, marker.getZ() + 0.5 + Math.sin(a) * 2, level.random.nextFloat() * 360f, 0f);
			p.finalizeSpawn(level, level.getCurrentDifficultyAt(marker), MobSpawnType.STRUCTURE, null);
			p.setPersistenceRequired();
			p.addTag(GUARD_TAG + marker.asLong());
			if (player != null && !player.isCreative() && !player.isSpectator()) {
				p.setTarget(player);
			}
			level.addFreshEntity(p);
			ids.add(p.getUUID());
		}
		return ids;
	}

	/** Anyone (creative too, not spectators) within {@code r} of the marker? */
	static boolean anyoneNear(ServerLevel level, BlockPos pos, double r) {
		for (ServerPlayer p : level.players()) {
			if (!p.isSpectator() && p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= r * r) {
				return true;
			}
		}
		return false;
	}

	private static void outpostSecond(ServerLevel level, BlockPos pos, BlockState state, SpaceMarkerBlockEntity be) {
		CompoundTag d = be.data();
		long now = level.getGameTime();
		if (!d.getBoolean("V2")) {
			if (state.getValue(SpaceMarkerBlock.AWAKE)) {
				// spent before 0.18.5: the old crew isn't known, so the one-day timer starts now
				d.putBoolean("V2", true);
				d.putLong("RespawnAt", now + GUARD_RESPAWN_TICKS);
				be.setChanged();
				return;
			}
			ServerPlayer p = SpaceMarkerBlock.nearestPlayer(level, pos, SpaceMarkerBlock.Kind.PIRATE_SPAWNER.radius);
			if (p == null) {
				return;
			}
			putGuards(d, spawnCrew(level, pos, p));
			d.putBoolean("V2", true);
			be.setChanged();
			SpaceMarkerBlock.wake(level, pos);
			return;
		}
		ListTag guards = d.getList("Guards", Tag.TAG_COMPOUND);
		if (!guards.isEmpty()) {
			ListTag left = new ListTag();
			for (Tag t : guards) {
				CompoundTag g = (CompoundTag) t;
				Entity e = level.getEntity(g.getUUID("Id"));
				if (e != null) {
					if (e.isAlive()) {
						g.remove("Miss");
						left.add(g);
					}
					continue;
				}
				int miss = g.getInt("Miss") + 1;
				if (miss < GUARD_MISSING_SECONDS) {
					g.putInt("Miss", miss);
					left.add(g);
				}
			}
			d.put("Guards", left);
			if (left.isEmpty()) {
				d.putLong("RespawnAt", now + GUARD_RESPAWN_TICKS);
			}
			be.setChanged();
			return;
		}
		long at = d.getLong("RespawnAt");
		if (at <= 0) {
			d.putLong("RespawnAt", now + GUARD_RESPAWN_TICKS);
			be.setChanged();
			return;
		}
		if (now >= at && !anyoneNear(level, pos, guardQuietRadiusForTest)) {
			putGuards(d, spawnCrew(level, pos, null));
			d.remove("RespawnAt");
			be.setChanged();
		}
	}

	private static void putGuards(CompoundTag d, List<UUID> ids) {
		ListTag list = new ListTag();
		for (UUID id : ids) {
			CompoundTag g = new CompoundTag();
			g.putUUID("Id", id);
			list.add(g);
		}
		d.put("Guards", list);
	}

	/** A guard died: off its marker's crew list at once (if its marker is loaded; otherwise the marker notices it missing). */
	private static void guardDied(ServerLevel level, LivingEntity guard) {
		for (String tag : guard.getTags()) {
			if (!tag.startsWith(GUARD_TAG)) {
				continue;
			}
			BlockPos pos;
			try {
				pos = BlockPos.of(Long.parseLong(tag.substring(GUARD_TAG.length())));
			} catch (NumberFormatException ex) {
				continue;
			}
			if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof SpaceMarkerBlockEntity be)) {
				continue;
			}
			CompoundTag d = be.data();
			ListTag left = new ListTag();
			for (Tag t : d.getList("Guards", Tag.TAG_COMPOUND)) {
				if (!((CompoundTag) t).getUUID("Id").equals(guard.getUUID())) {
					left.add(t);
				}
			}
			d.put("Guards", left);
			if (left.isEmpty()) {
				d.putLong("RespawnAt", level.getGameTime() + GUARD_RESPAWN_TICKS);
			}
			be.setChanged();
		}
	}
}
