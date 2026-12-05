package com.projecthero.mod.miraculous.viperion;

import java.util.List;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.miraculous.Kwami;
import com.projecthero.mod.miraculous.Miraculous;
import com.projecthero.mod.rewind.WorldRewind;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * v0.16.7: Viperion's special, SECOND CHANCE (Shift+Z). The first press sets a CHECKPOINT and starts the Miraculous
 * countdown; for {@link ViperionConfig#SECOND_CHANCE_WINDOW} (90 s, user) Shift+Z again REWINDS THE WHOLE WORLD back to
 * that moment, {@link ViperionConfig#SECOND_CHANCE_REWINDS} times, then it is spent.
 *
 * <p>v0.18.2: the rewind itself (the lazy world-wide snapshot, the hooks, the restore) moved to {@link WorldRewind}, which
 * Mandom shares; this class is Viperion's layer on top: the checkpoint's window and rewinds, the countdown and the HUD values,
 * the flashes and sounds, and the killing-blow save ({@link #cheatDeath}). Viperion's checkpoint is stored under his UUID,
 * every dimension, and turns back his power timers too ({@link TimeRewind}).
 */
public final class SecondChance {
	private static final WorldRewind.Options OPTIONS = new WorldRewind.Options(ViperionConfig.SECOND_CHANCE_MAX_MOBS, true, true,
			WorldRewind.GREEN, WorldRewind.TEAL);

	private SecondChance() {
	}

	static void clearSessionState() {
		WorldRewind.clear();
	}

	static void forget(UUID id) {
		WorldRewind.remove(id);
	}

	/** Detransformation, death, logout: the checkpoint goes. */
	static void drop(ServerPlayer p) {
		WorldRewind.remove(p.getUUID());
	}

	private static @Nullable WorldRewind.Checkpoint cp(ServerPlayer p) {
		return WorldRewind.get(p.getUUID());
	}

	/** Server: a checkpoint is live for him (window open, rewinds left). */
	public static boolean live(ServerPlayer p) {
		WorldRewind.Checkpoint cp = cp(p);
		return cp != null && cp.left > 0 && p.level().getGameTime() < cp.until && cp.dim == p.level().dimension();
	}

	/** Gametests: age the live checkpoint by {@code ticks} (its window closes that much sooner). */
	public static void ageCheckpoint(ServerPlayer p, long ticks) {
		WorldRewind.Checkpoint cp = cp(p);
		if (cp != null) {
			cp.until -= ticks;
		}
	}

	/** Gametests: how many block spots the live checkpoint remembers (every dimension). */
	public static int trackedBlocks(ServerPlayer p) {
		WorldRewind.Checkpoint cp = cp(p);
		return cp == null ? 0 : cp.blockCount();
	}

	/** Gametests: how many creatures the live checkpoint noted (every dimension). */
	public static int trackedMobs(ServerPlayer p) {
		WorldRewind.Checkpoint cp = cp(p);
		return cp == null ? 0 : cp.mobCount();
	}

	/** Gametests: chunks still waiting for a rewind's leftovers. */
	public static int pendingChunks() {
		return WorldRewind.pendingChunks();
	}

	/** First Shift+Z: the checkpoint, here and now, for the whole world. Starts the Miraculous countdown. */
	public static boolean checkpoint(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		long now = level.getGameTime();
		Vec3 c = p.position();
		long until = now + ViperionConfig.SECOND_CHANCE_WINDOW;
		Miraculous.edit(p, n -> {
			n.vals.put(Viperion.V_CP_UNTIL, until);
			n.vals.put(Viperion.V_CP_LEFT, (long) ViperionConfig.SECOND_CHANCE_REWINDS);
			n.vals.put(Viperion.V_CHECKPOINT_AT, now);
			n.vecs.put(Viperion.X_CP, List.of(c.x, c.y, c.z));
		});
		Miraculous.setAnim(p, Viperion.ANIM_CHECKPOINT);
		Miraculous.setCooldown(p, ViperionConfig.SECOND_CHANCE, ViperionConfig.SECOND_CHANCE_COOLDOWN);
		Miraculous.startCountdown(p);
		// (his snapshot last: it holds the countdown and the cooldown just started -- a rewind restarts both)
		WorldRewind.Checkpoint cp = WorldRewind.take(p, p.getUUID(), until, OPTIONS);
		cp.left = ViperionConfig.SECOND_CHANCE_REWINDS;
		clockRipple(level, c, 2.2);
		level.sendParticles(ParticleTypes.FLASH, c.x, c.y + 1.0, c.z, 1, 0, 0, 0, 0);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1.4f, 0.8f);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 1.2f, 1.2f);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.6f);
		p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.projecthero.viperion.checkpoint",
				ViperionConfig.SECOND_CHANCE_WINDOW / 20, ViperionConfig.SECOND_CHANCE_REWINDS).withStyle(ChatFormatting.GREEN), true);
		return true;
	}

	/** Shift+Z again (or, {@code auto}, a killing blow): the whole world back to the checkpoint. False if there was nothing to rewind to. */
	public static boolean rewind(ServerPlayer p, boolean auto) {
		WorldRewind.Checkpoint cp = cp(p);
		ServerLevel level = p.serverLevel();
		long now = level.getGameTime();
		if (cp == null || cp.left <= 0 || now >= cp.until || cp.dim != level.dimension()) {
			return false;
		}
		if (!auto && cp.lastRewind > 0L && now - cp.lastRewind < ViperionConfig.SECOND_CHANCE_REWIND_GAP) {
			return false;
		}
		Vec3 from = p.position();
		// what he was doing since is undone (the timers come back from the snapshot)
		WorldRewind.restore(p, cp, () -> ViperionMoves.forget(p.getUUID()));
		cp.left--;
		cp.lastRewind = now;
		// v0.16.7 (user): the window starts again -- a full 90 s from the rewind
		cp.until = now + ViperionConfig.SECOND_CHANCE_WINDOW;
		int left = cp.left;
		long until = cp.until;
		Miraculous.edit(p, n -> {
			n.vals.put(Viperion.V_REWIND_AT, now);
			if (left > 0) {
				n.vals.put(Viperion.V_CP_LEFT, (long) left);
				n.vals.put(Viperion.V_CP_UNTIL, until);
			} else {
				n.vals.remove(Viperion.V_CP_LEFT);
				n.vals.remove(Viperion.V_CP_UNTIL);
				n.vecs.remove(Viperion.X_CP);
			}
		});
		Miraculous.setAnim(p, Viperion.ANIM_REWIND);
		clockRipple(level, from, 1.6);
		clockRipple(level, cp.center, 3.0);
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, cp.center.x, cp.center.y + 1.0, cp.center.z, 60, 0.6, 1.0, 0.6, 0.15);
		level.playSound(null, cp.center.x, cp.center.y, cp.center.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0f, 0.5f);
		level.playSound(null, cp.center.x, cp.center.y, cp.center.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0f, 0.6f);
		level.playSound(null, cp.center.x, cp.center.y, cp.center.z, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 1.2f, 0.5f);
		level.playSound(null, cp.center.x, cp.center.y, cp.center.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2f, 0.5f);
		String key = auto ? "message.projecthero.viperion.rewind_auto" : "message.projecthero.viperion.rewind";
		p.displayClientMessage(net.minecraft.network.chat.Component.translatable(left > 0 ? key : key + "_spent", left).withStyle(ChatFormatting.GREEN), true);
		if (left <= 0) {
			WorldRewind.remove(p.getUUID());
		}
		return true;
	}

	/** A clock face of green light: a ring, twelve marks, two hands. */
	static void clockRipple(ServerLevel level, Vec3 c, double r) {
		WorldRewind.clockRipple(level, c, r, ViperionMoves.GREEN, ViperionMoves.TEAL);
	}

	// ---------------------------------------------------------------- the killing blow

	/** {@code ALLOW_DEATH}: a lethal hit while a checkpoint is live rewinds instead. True if the death was undone. */
	public static boolean cheatDeath(ServerPlayer p, DamageSource source) {
		if (!Miraculous.transformedAs(p, Kwami.SASS) || p.isSpectator() || source.is(DamageTypes.GENERIC_KILL)) {
			return false;
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
			return false;
		}
		if (!live(p)) {
			return false;
		}
		return rewind(p, true);
	}

	// ---------------------------------------------------------------- the world-wide hooks (now in WorldRewind)

	public static void onLethal(LivingEntity e) {
		WorldRewind.onLethal(e);
	}

	public static void onFreshEntity(Entity e) {
		WorldRewind.onFreshEntity(e);
	}

	public static void beforeBlockChange(Level level, BlockPos pos) {
		WorldRewind.beforeBlockChange(level, pos);
	}

	public static void onBlockChanged(Level level, BlockPos pos, @Nullable BlockState old, BlockState neu) {
		WorldRewind.onBlockChanged(level, pos, old, neu);
	}

	// ---------------------------------------------------------------- ticks

	static void tick(ServerPlayer p) {
		WorldRewind.Checkpoint cp = cp(p);
		if (cp == null) {
			return;
		}
		ServerLevel level = p.serverLevel();
		long now = level.getGameTime();
		if (now >= cp.until || cp.dim != level.dimension()) {
			WorldRewind.remove(p.getUUID());
			Miraculous.edit(p, n -> {
				n.vals.remove(Viperion.V_CP_UNTIL);
				n.vals.remove(Viperion.V_CP_LEFT);
				n.vecs.remove(Viperion.X_CP);
			});
			p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.projecthero.viperion.checkpoint_gone").withStyle(ChatFormatting.GRAY), true);
			p.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.6f, 0.6f);
			return;
		}
		if (now % 10 == 0) {
			double a = now * 0.15;
			for (int i = 0; i < 6; i++) {
				double b = a + i * Math.PI / 3;
				level.sendParticles(ViperionMoves.GREEN, cp.center.x + Math.cos(b) * 0.7, cp.center.y + 0.1, cp.center.z + Math.sin(b) * 0.7, 1, 0, 0, 0, 0);
			}
		}
		long left = cp.until - now;
		if (left > 0 && left <= 200 && left % 20 == 0) {
			p.playNotifySound(SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.4f, 1.6f);
		}
	}

	/** {@code CHUNK_LOAD}: a chunk with leftovers from a rewind -- put back on the next server tick. */
	static void onChunkLoad(ServerLevel level, LevelChunk chunk) {
		WorldRewind.onChunkLoad(level, chunk);
	}

	static void serverTick(MinecraftServer server) {
		WorldRewind.serverTick(server);
	}
}
