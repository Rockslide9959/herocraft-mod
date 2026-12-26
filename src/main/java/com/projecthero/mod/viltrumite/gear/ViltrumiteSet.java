package com.projecthero.mod.viltrumite.gear;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;

/**
 * v0.18.11, the set bonus <b>Smart Atoms</b>: Viltrumites heal fast once a fight lets up. All four pieces worn and nothing has hurt you
 * for {@link #CALM_TICKS}: {@link #HEAL} health every {@link #INTERVAL} ticks, twice that with the Regent's Cuirass as the chestplate.
 */
public final class ViltrumiteSet {
	public static final int CALM_TICKS = 100, INTERVAL = 20;
	public static final float HEAL = 1f;
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	/** When each player in the full set was last hurt (server game time). UUIDs only; cleared in {@code ServerStateReset}. */
	private static final Map<UUID, Long> LAST_HURT = new HashMap<>();

	private ViltrumiteSet() {
	}

	static void initialize() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, source, base, taken, blocked) -> {
			if (e instanceof ServerPlayer p && taken > 0) {
				hurt(p);
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> LAST_HURT.remove(h.getPlayer().getUUID()));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % INTERVAL == 0) {
				for (ServerPlayer p : server.getPlayerList().getPlayers()) {
					pulse(p);
				}
			}
		});
	}

	public static void hurt(ServerPlayer p) {
		LAST_HURT.put(p.getUUID(), p.server.overworld().getGameTime());
	}

	public static boolean isWorn(LivingEntity e) {
		for (EquipmentSlot s : SLOTS) {
			if (!(e.getItemBySlot(s).getItem() instanceof ViltrumiteArmorItem)) {
				return false;
			}
		}
		return true;
	}

	/** Health a pulse gives {@code p} right now: 0 without the full set or within the calm time after a hit. */
	public static float healing(ServerPlayer p) {
		if (!p.isAlive() || p.isSpectator() || !isWorn(p)) {
			return 0;
		}
		Long at = LAST_HURT.get(p.getUUID());
		if (at != null && p.server.overworld().getGameTime() - at < CALM_TICKS) {
			return 0;
		}
		return p.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ViltrumiteArmorItem a && a.regent() ? HEAL * 2 : HEAL;
	}

	/** One pulse. Returns how much health came back. */
	public static float pulse(ServerPlayer p) {
		float heal = healing(p);
		if (heal <= 0 || p.getHealth() >= p.getMaxHealth() || com.projecthero.mod.squad.SquadKnockdown.isKnocked(p)) {
			return 0;
		}
		float before = p.getHealth();
		p.heal(heal);
		if (p.level() instanceof ServerLevel sl) {
			sl.sendParticles(new DustParticleOptions(new Vector3f(0.95f, 0.95f, 1f), 0.7f), p.getX(), p.getY() + 1, p.getZ(), 3, 0.3, 0.5, 0.3, 0);
		}
		return p.getHealth() - before;
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		LAST_HURT.clear();
	}
}
