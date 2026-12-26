package com.projecthero.mod.ironman;

import com.projecthero.mod.ironman.entity.HulkbusterPodEntity;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterSwap;
import com.projecthero.mod.item.ModDataComponents;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: a Hulkbuster whose chest is broken has a critical reactor. {@link #TICKS} (15 s) after the chest went the suit gives out, unless
 * Veronica brings a new one: her call stops the clock ({@link ModDataComponents#HULKBUSTER_CORE} on the chestplate: above 0 the game time it
 * runs out, below 0 the ticks left while she works). If her pod is shot down it goes on, with {@link #AFTER_POD} at least. Any repair that
 * gets the chest working ends it. It only runs while the suit is worn: whoever climbs back into one that has run out gets {@link #BACK_IN}.
 */
public final class HulkbusterCore {
	public static final int TICKS = 300;
	/** The least that is left when her call came to nothing. */
	public static final int AFTER_POD = 100;
	/** The least that is left on climbing back in. */
	public static final int BACK_IN = 60;

	/** Whose countdown ran last tick (ids only; ServerStateReset). */
	private static final Map<UUID, Long> RUNNING = new ConcurrentHashMap<>();

	private HulkbusterCore() {
	}

	public static void clearSessionState() {
		RUNNING.clear();
	}

	public static void forget(UUID player) {
		RUNNING.remove(player);
	}

	/** Ticks left on the worn suit's countdown, -1 = none (both sides). */
	public static int left(Player p) {
		Long v = HulkbusterHealth.worn(p) == null ? null : p.getItemBySlot(EquipmentSlot.CHEST).get(ModDataComponents.HULKBUSTER_CORE);
		return v == null ? -1 : v < 0 ? (int) -v : (int) Math.max(0L, Math.min(TICKS, v - p.level().getGameTime()));
	}

	/** Has Veronica stopped it (both sides)? */
	public static boolean held(Player p) {
		Long v = HulkbusterHealth.worn(p) == null ? null : p.getItemBySlot(EquipmentSlot.CHEST).get(ModDataComponents.HULKBUSTER_CORE);
		return v != null && v < 0;
	}

	/** Is a new chest on its way? */
	private static boolean chestComing(ServerPlayer p) {
		HulkbusterSwap swap = HulkbusterPlates.swap(p);
		if (swap.active() && swap.part() == HulkbusterHealth.TORSO) {
			return true;
		}
		HulkbusterPodEntity pod = HulkbusterPodEntity.activePart(p);
		return pod != null && pod.part() == HulkbusterHealth.TORSO;
	}

	/** Every player tick. */
	public static void tick(ServerPlayer p) {
		String suit = HulkbusterHealth.worn(p);
		if (suit == null || !p.isAlive() || IronManEnergy.integrity(p, suit) <= 0f || !HulkbusterHealth.of(p, suit).gone(HulkbusterHealth.TORSO)) {
			RUNNING.remove(p.getUUID());
			return;
		}
		ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
		long now = p.level().getGameTime();
		Long had = chest.get(ModDataComponents.HULKBUSTER_CORE);
		Long last = RUNNING.put(p.getUUID(), now);
		long end = had == null ? now + TICKS : had;
		if (chestComing(p)) {
			if (end >= 0) {
				end = -Math.max(1L, end - now);
			}
		} else {
			if (end < 0) {
				end = now + Math.max(AFTER_POD, -end);
			}
			if (last == null || now - last > 5) {
				end = Math.max(end, now + BACK_IN);
			}
			end = Math.min(end, now + TICKS); // (a chestplate from a world whose clock is further on)
		}
		if (had == null || had != end) {
			chest.set(ModDataComponents.HULKBUSTER_CORE, end);
		}
		if (had == null) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_core.critical", TICKS / 20)
					.withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
		}
		if (end < 0) {
			return;
		}
		long left = end - now;
		ServerLevel level = p.serverLevel();
		if (left <= 0) {
			chest.remove(ModDataComponents.HULKBUSTER_CORE);
			RUNNING.remove(p.getUUID());
			HulkbusterShield.giveOut(p);
			return;
		}
		Vec3 at = p.position().add(0, HulkbusterAim.height(p) * 0.6, 0).add(Vec3.directionFromRotation(0f, p.yBodyRot).scale(0.7));
		if (left % 4 == 0) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 3, 0.25, 0.25, 0.25, 0.15);
			level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 2, 0.2, 0.2, 0.2, 0.03);
		}
		if (left % 20 == 0 || left < 100 && left % 10 == 0) { // the alarm, twice as fast for the last five seconds
			level.playSound(null, at.x, at.y, at.z, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.8f, left < 100 ? 1.6f : 1.2f);
		}
	}
}
