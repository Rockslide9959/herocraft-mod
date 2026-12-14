package com.projecthero.mod.doctordoom;

import java.util.List;

import com.projecthero.mod.event.boss.BigBossKills;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/**
 * v0.18.7: <b>variants</b> -- other-universe copies of the mod's bosses that Doom pulls through rifts (the Doomsday Clock's late
 * waves, and Multiverse phase 3). They are the real boss classes, looked up by id, with 35% health, a purple glow (a scoreboard
 * team colour, so it works on GeckoLib bodies too), a "Variant" name, no loot and no Big Boss credit.
 *
 * <p>Only bosses whose classes neither break blocks nor need their own event to run are in {@link #POOL}.
 */
public final class DoomVariants {
	public static final String TAG = "projecthero.doom_variant";
	public static final String TEAM = "ph_doom_variant";
	public static final float HEALTH_SCALE = 0.35f;
	/** Boss ids that can come through (checked: no block damage, no event dependency). */
	public static final List<String> POOL = List.of("oathbreaker", "abyssal_behemoth", "ares_colossus", "king_laufey", "ultron_prime", "carnage");

	private DoomVariants() {
	}

	public static void initialize() {
		// variants vanish without loot or credit
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (entity instanceof Mob m && isVariant(m) && entity.level() instanceof ServerLevel level) {
				DoomFx.poof(level, m.position());
				DoomFx.forced(level, DoomFx.RIFT_BIG, m.getX(), m.getY() + m.getBbHeight() * 0.5, m.getZ(), 40, m.getBbWidth() * 0.5,
						m.getBbHeight() * 0.5, m.getBbWidth() * 0.5, 0.1);
				collapse(level, m);
				return false;
			}
			return true;
		});
	}

	public static boolean isVariant(Entity e) {
		return e != null && e.getTags().contains(TAG);
	}

	/**
	 * Spawns variant {@code id} at {@code at}. {@code ally} marks one Doom summoned himself (phase 3); both kinds fight on his side.
	 * Returns null if the id isn't a registered mob.
	 */
	public static Mob spawn(ServerLevel level, String id, Vec3 at, boolean ally) {
		if (id == null || id.isEmpty()) {
			return null;
		}
		ResourceLocation rl = ResourceLocation.fromNamespaceAndPath("projecthero", id);
		if (!BuiltInRegistries.ENTITY_TYPE.containsKey(rl)) {
			return null;
		}
		EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(rl);
		Entity e = type.create(level);
		if (!(e instanceof Mob m)) {
			if (e != null) {
				e.discard();
			}
			return null;
		}
		m.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360f, 0f);
		try {
			m.finalizeSpawn(level, level.getCurrentDifficultyAt(m.blockPosition()), MobSpawnType.EVENT, null);
		} catch (RuntimeException ignored) {
			// a boss that wants its own setup still works as a plain mob
		}
		m.addTag(TAG);
		m.addTag(DoomCombat.DOOM_SIDE);
		m.addTag(BigBossKills.NO_CREDIT_TAG);
		m.setPersistenceRequired();
		applyStats(m);
		m.setCustomName(Component.translatable("entity.projecthero.doom_variant", type.getDescription()).withStyle(ChatFormatting.LIGHT_PURPLE));
		m.setCustomNameVisible(true);
		m.setGlowingTag(true);
		level.addFreshEntity(m);
		joinTeam(level, m);
		DoomFx.poof(level, at);
		return m;
	}

	/** Re-applied every event tick: some bosses reset their own health in their tick. */
	public static void applyStats(Mob m) {
		var attr = m.getAttribute(Attributes.MAX_HEALTH);
		if (attr == null) {
			return;
		}
		if (!m.getTags().contains(TAG + ".scaled")) {
			double base = attr.getBaseValue();
			attr.setBaseValue(Math.max(20.0, base * HEALTH_SCALE));
			m.setHealth(m.getMaxHealth());
			m.addTag(TAG + ".scaled");
		}
		if (m.getHealth() > m.getMaxHealth()) {
			m.setHealth(m.getMaxHealth());
		}
	}

	private static void joinTeam(ServerLevel level, Mob m) {
		Scoreboard sb = level.getServer().getScoreboard();
		PlayerTeam team = sb.getPlayerTeam(TEAM);
		if (team == null) {
			team = sb.addPlayerTeam(TEAM);
			team.setColor(ChatFormatting.LIGHT_PURPLE);
		}
		sb.addPlayerToTeam(m.getScoreboardName(), team);
	}

	/** Sends a variant home: no drops, off the glow team. */
	public static void collapse(ServerLevel level, Mob m) {
		Scoreboard sb = level.getServer().getScoreboard();
		PlayerTeam team = sb.getPlayersTeam(m.getScoreboardName());
		if (team != null && TEAM.equals(team.getName())) {
			sb.removePlayerFromTeam(m.getScoreboardName(), team);
		}
		DoomFx.poof(level, m.position());
		m.discard();
	}
}
