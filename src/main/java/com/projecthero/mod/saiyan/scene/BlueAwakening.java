package com.projecthero.mod.saiyan.scene;

import static com.projecthero.mod.saiyan.scene.SaiyanScenes.*;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanForms;
import com.projecthero.mod.saiyan.SaiyanSounds;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5: the Super Saiyan Blue awakening. Every hit on a Blue boss ({@link SaiyanUnlocks#isBlueBoss}) goes into that boss's
 * ledger: all its damage, and each player's damage dealt in God form. When the boss dies, every Saiyan the rule in
 * {@link SaiyanUnlocks#shouldAwakenBlue} picks (two can) gets the 50 s cutscene ({@link SaiyanScenes#BLUE}) about
 * {@link #DELAY} ticks later, once its loot is down. Blue is unlocked at the end -- and also if the scene is cut short (the boss can't
 * be beaten twice). The explosion pushes mobs back; it breaks no blocks and hurts nobody.
 *
 * <p>The ledgers and the waiting awakenings are static scratch state: cleared by {@code ServerStateReset} ({@link #clearStatics}).
 */
public final class BlueAwakening {
	public static final int DELAY = 40;

	private static final class Ledger {
		float total;
		final Map<UUID, Float> god = new HashMap<>();
	}

	private record Pending(long at, ResourceKey<Level> level, Vec3 boss) {
	}

	private static final Map<UUID, Ledger> LEDGERS = new HashMap<>();
	private static final Map<UUID, Pending> PENDING = new HashMap<>();

	private BlueAwakening() {
	}

	public static void initialize() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (taken > 0f && !entity.level().isClientSide() && SaiyanUnlocks.isBlueBoss(entity)) {
				record(entity, source.getEntity() instanceof ServerPlayer p ? p : null, taken);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (SaiyanUnlocks.isBlueBoss(entity)) {
				bossDied(entity);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(BlueAwakening::tick);
	}

	/** {@code taken} damage on {@code boss}, by {@code by} (null: anything else). Counts toward God form when {@code by} is in it. */
	public static void record(LivingEntity boss, ServerPlayer by, float taken) {
		Ledger l = LEDGERS.computeIfAbsent(boss.getUUID(), k -> new Ledger());
		l.total += taken;
		if (by != null && Saiyan.form(by) == SaiyanForm.SSG) {
			l.god.merge(by.getUUID(), taken, Float::sum);
		}
	}

	/** The share (0..1) of {@code boss}'s damage {@code p} dealt in God form so far. */
	public static float godShare(LivingEntity boss, Player p) {
		Ledger l = LEDGERS.get(boss.getUUID());
		return l == null || l.total <= 0f ? 0f : l.god.getOrDefault(p.getUUID(), 0f) / l.total;
	}

	/** The boss is dead: every Saiyan who qualifies is queued. */
	public static void bossDied(LivingEntity boss) {
		if (!(boss.level() instanceof ServerLevel level)) {
			return;
		}
		Ledger l = LEDGERS.get(boss.getUUID());
		if (l != null) {
			for (UUID id : l.god.keySet()) {
				ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
				if (p != null && SaiyanUnlocks.shouldAwakenBlue(p, boss, godShare(boss, p))) {
					PENDING.put(id, new Pending(level.getGameTime() + DELAY, level.dimension(), boss.position()));
				}
			}
		}
		LEDGERS.remove(boss.getUUID());
	}

	/** True while {@code p}'s awakening is waiting to begin (the tests). */
	public static boolean pending(Player p) {
		return PENDING.containsKey(p.getUUID());
	}

	static void tick(MinecraftServer server) {
		if (PENDING.isEmpty()) {
			return;
		}
		for (Iterator<Map.Entry<UUID, Pending>> it = PENDING.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, Pending> e = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			Pending w = e.getValue();
			if (p == null || p.level().dimension() != w.level || SaiyanForms.has(p, SaiyanForms.SSB)) {
				it.remove(); // gone or already Blue: TODO with the 60-minute clock, keep it for their next fight
				continue;
			}
			if (p.serverLevel().getGameTime() < w.at || Cinematics.playing(p)) {
				continue;
			}
			it.remove();
			play(p, w.boss);
		}
	}

	/** Plays the awakening for {@code p}; {@code boss} is where it fell (the first shot looks there). */
	public static boolean play(ServerPlayer p, Vec3 boss) {
		ServerLevel level = p.serverLevel();
		BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.blockPosition());
		double groundY = Math.min(p.getY(), ground.getY());
		if (groundY < p.getY() - 40) {
			groundY = p.getY(); // high over a pit: hover where they are
		}
		Vec3 anchor = new Vec3(p.getX(), groundY, p.getZ());
		float height = (float) (p.getY() - groundY);
		float yaw = p.getYRot();
		if (Saiyan.form(p) != SaiyanForm.SSG) {
			SaiyanForms.set(p, SaiyanForm.SSG);
		}
		return Cinematics.play(p, BLUE, anchor, yaw, boss, height, new int[0], new Cinematics.Director() {
			@Override
			public void tick(ServerPlayer sp, int t) {
				cue(sp, t);
			}

			@Override
			public void finish(ServerPlayer sp) {
				awaken(sp);
			}

			@Override
			public void abort(ServerPlayer sp, Cinematics.Reason why) {
				if (sp != null) {
					awaken(sp); // the boss can't be beaten twice: cut short, Blue is still theirs
				}
			}
		});
	}

	private static void awaken(ServerPlayer p) {
		SaiyanForms.unlock(p, SaiyanForms.SSB, SaiyanForm.SSB); // the chat lines confirm it
		if (p.isAlive() && !Saiyan.form(p).ape()) {
			SaiyanForms.set(p, SaiyanForm.SSB);
			Saiyan.setKi(p, Saiyan.kiMax(p));
		}
	}

	static void cue(ServerPlayer p, int t) {
		if (t % 20 == 0) {
			Saiyan.setKi(p, Math.max(Saiyan.ki(p), Saiyan.kiMax(p) * 0.9f));
		}
		switch (t) {
			case B_FALL -> GodRitual.sound(p, SoundEvents.WITHER_DEATH, 0.35f, 0.5f);
			case B_STIR -> GodRitual.sound(p, SoundEvents.WARDEN_HEARTBEAT, 1.2f, 0.7f);
			case B_CHARGE -> {
				GodRitual.sound(p, SaiyanSounds.KI_CHARGE_START, 1.1f, 0.7f);
				GodRitual.sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.4f, 0.4f);
			}
			case B_COLOURS -> GodRitual.sound(p, SaiyanSounds.KI_CHARGE_LOOP, 1.3f, 0.75f);
			case B_COLOURS + 60 -> GodRitual.sound(p, SaiyanSounds.KI_CHARGE_LOOP, 1.4f, 0.95f);
			case B_STRAIN -> GodRitual.sound(p, SaiyanSounds.KAME_CHARGE, 1.4f, 0.7f);
			case B_BREAK -> {
				GodRitual.sound(p, SaiyanSounds.KAME_CHARGE, 1.5f, 1.1f);
				GodRitual.sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.8f, 0.6f);
			}
			case B_BOOM -> {
				GodRitual.sound(p, SaiyanSounds.SPIRIT_BOMB_EXPLODE, 1.6f, 1.0f);
				GodRitual.sound(p, SoundEvents.GENERIC_EXPLODE, 1.2f, 0.6f);
				SaiyanForms.set(p, SaiyanForm.SSB); // under the crystal shell already
				push(p);
			}
			case B_SHELL -> GodRitual.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, 0.9f);
			case B_CRACK, B_CRACK + 30, B_CRACK + 60 -> GodRitual.sound(p, SoundEvents.GLASS_BREAK, 0.9f, 1.2f + (t - B_CRACK) / 100f);
			case B_CRACK + 90 -> GodRitual.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.3f, 1.4f);
			case B_BLUE -> GodRitual.sound(p, SoundEvents.BEACON_POWER_SELECT, 1.2f, 1.3f);
			default -> {
			}
		}
		if (t > B_STRAIN && t < B_BOOM && (t - B_STRAIN) % 20 == 0) {
			GodRitual.sound(p, SaiyanSounds.WAVE, 0.7f, 0.6f); // a shock ring a second
		}
	}

	/** The explosion: mobs within {@link SaiyanScenes#B_PUSH_RADIUS} thrown back, no damage, no blocks, no players. */
	public static int push(ServerPlayer p) {
		int n = 0;
		for (LivingEntity e : HeroTargets.harmable(p.level(), p, p.getBoundingBox().inflate(B_PUSH_RADIUS))) {
			if (e instanceof Mob && e.isAlive() && e.distanceTo(p) <= B_PUSH_RADIUS) {
				AbilityHelpers.knockbackFrom(e, p.position(), 2.2);
				n++;
			}
		}
		return n;
	}

	public static void clearStatics() {
		LEDGERS.clear();
		PENDING.clear();
	}
}
