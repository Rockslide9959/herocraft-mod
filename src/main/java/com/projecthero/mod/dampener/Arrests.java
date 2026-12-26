package com.projecthero.mod.dampener;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.city.CityBlocks;
import com.projecthero.mod.city.CityCops;
import com.projecthero.mod.crime.CrimeAI;
import com.projecthero.mod.crime.CrimeEvent;
import com.projecthero.mod.event.EventInstance;
import com.projecthero.mod.event.EventManager;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * v0.18.11: criminals in cuffs. A street-crime crook or a Syndicate thug, gunman or enforcer who is beaten down (or dampened) can be cuffed
 * instead of killed. For the crime he counts as stopped, and he follows whoever holds his lead. A City Cop or a Precinct Desk within four
 * blocks takes him in: emeralds, experience and the cuffs back. Left alone he slips away after five minutes.
 */
public final class Arrests {
	private static final double HAND_IN = 4.5;

	/** Every criminal in cuffs that is loaded. */
	private static final Map<UUID, Mob> HELD = new HashMap<>();

	private Arrests() {
	}

	static void initialize() {
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (e instanceof Mob m && Cuffs.worn(m) != null) {
				quiet(m); // its goals come back with it from disk
				HELD.put(m.getUUID(), m);
			}
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((e, level) -> {
			if (!HELD.isEmpty()) {
				HELD.remove(e.getUUID(), e);
			}
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(DampenerMod.EARLY, (victim, source, amount) -> {
			if (HELD.isEmpty()) {
				return true;
			}
			// harmless now, and the golems and cops know it
			return !(source.getEntity() instanceof Mob a && arrested(a))
					&& !(arrested(victim) && (source.getEntity() instanceof AbstractGolem || source.getEntity() instanceof AbstractVillager));
		});
	}

	/** Somebody the cuffs are for: a crook of a running crime, or one of the Syndicate's men. */
	public static boolean criminal(Mob m) {
		return arrested(m) || m.getTags().contains(CrimeAI.CROOK_TAG) || switch (BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).toString()) {
			case "projecthero:syndicate_thug", "projecthero:syndicate_gunman", "projecthero:syndicate_enforcer" -> true;
			default -> false;
		};
	}

	public static boolean arrested(LivingEntity e) {
		return e instanceof Mob && Cuffs.worn(e) != null;
	}

	static void arrest(ServerPlayer by, Mob m) {
		ServerLevel level = (ServerLevel) m.level();
		EventInstance event = EventManager.owning(m);
		if (event instanceof CrimeEvent crime) {
			crime.arrested(level, m, by); // counts like putting him down; spills the loot he carries
		} else if (event != null) {
			event.disown(m.getUUID());
		}
		m.removeTag(CrimeAI.CROOK_TAG);
		quiet(m);
		HELD.put(m.getUUID(), m);
		Cuffs.lead(by, m);
	}

	private static void quiet(Mob m) {
		m.removeAllGoals(g -> true);
		((com.projecthero.mod.mixin.MobGoalsAccessor) m).projecthero$targetSelector().removeAllGoals(g -> true);
		m.setTarget(null);
		m.setAggressive(false);
		m.setPersistenceRequired();
		m.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		m.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
	}

	static void tick(MinecraftServer server) {
		if (HELD.isEmpty()) {
			return;
		}
		int now = server.getTickCount();
		for (Mob m : List.copyOf(HELD.values())) {
			Cuffs.Worn w = Cuffs.worn(m);
			if (m.isRemoved() || !m.isAlive() || w == null) {
				HELD.remove(m.getUUID());
				continue;
			}
			m.setTarget(null);
			if (server.overworld().getGameTime() >= w.until()) {
				Cuffs.off(m, true, null);
				slipAway(m);
				continue;
			}
			LivingEntity by = Cuffs.holder(m);
			if (by == null) {
				m.getNavigation().stop();
			} else {
				m.getLookControl().setLookAt(by, 30f, 30f);
				if (m.distanceTo(by) < 2.5) {
					m.getNavigation().stop();
				} else if (now % 5 == 0) {
					m.getNavigation().moveTo(by, 1.2);
				}
				m.resetFallDistance();
			}
			if (now % 10 == 0) {
				ServerPlayer owner = by instanceof ServerPlayer p ? p : server.getPlayerList().getPlayer(w.by());
				if (owner != null && owner.level() == m.level() && owner.distanceTo(m) < 16 && lawNear(m)) {
					handIn(owner, m);
				}
			}
		}
	}

	private static boolean lawNear(Mob m) {
		if (!m.level().getEntitiesOfClass(Villager.class, m.getBoundingBox().inflate(HAND_IN), v -> v.isAlive() && CityCops.isCop(v)).isEmpty()) {
			return true;
		}
		BlockPos at = m.blockPosition();
		for (BlockPos p : BlockPos.betweenClosed(at.offset(-4, -2, -4), at.offset(4, 2, 4))) {
			if (m.level().getBlockState(p).is(CityBlocks.PRECINCT_DESK)) {
				return true;
			}
		}
		return false;
	}

	/** Taken in: the reward, the cuffs back, and he is gone. */
	public static void handIn(ServerPlayer by, Mob m) {
		ServerLevel level = (ServerLevel) m.level();
		DampenerConfig.Arrests cfg = DampenerConfig.arrests();
		int emeralds = cfg.emeraldsMin + level.random.nextInt(Math.max(1, cfg.emeraldsMax - cfg.emeraldsMin + 1));
		ItemStack pay = new ItemStack(Items.EMERALD, Math.max(1, emeralds));
		if (!by.getInventory().add(pay)) {
			by.drop(pay, false);
		}
		by.giveExperiencePoints(cfg.experience);
		Component name = m.getDisplayName();
		HELD.remove(m.getUUID());
		Cuffs.off(m, true, by);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, m.getX(), m.getY() + 1, m.getZ(), 14, 0.4, 0.6, 0.4, 0);
		level.sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + 0.8, m.getZ(), 10, 0.25, 0.4, 0.25, 0.02);
		level.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1f, 0.9f);
		level.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.NEUTRAL, 0.8f, 1f);
		by.displayClientMessage(Component.translatable("projecthero.cuffs.handed_in", name, emeralds).withStyle(ChatFormatting.GREEN), false);
		m.discard();
	}

	/** Out of the cuffs without anyone to stop him: gone in the smoke. */
	static void slipAway(Mob m) {
		HELD.remove(m.getUUID());
		if (m.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, m.getX(), m.getY() + 1, m.getZ(), 10, 0.3, 0.5, 0.3, 0.01);
			m.discard();
		}
	}

	static void clearSessionState() {
		HELD.clear();
	}
}
