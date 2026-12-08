package com.projecthero.mod.rogue;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.data.ExperimentalState;
import com.projecthero.mod.symbiote.Symbiote;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2 what Rogue takes from whom: one signature move per Hero-Tier power ({@code hero/<key>}), one per Mutation
 * ({@code power/<key>}), a trait per mob ({@code mob/<trait>}) and a big attack per boss ({@code boss/<name>}). The moves themselves are in
 * {@link RogueStolenList}; docs/MUTANTS_REFERENCE.md lists them. A new Hero-Tier power needs an entry there (a gametest asks for it).
 */
public final class RogueSteal {
	/** The stolen move leaves her hand, and her pose ends. */
	public static final int CAST_AT = 4, CAST_TICKS = 14;

	/** {@code boost} multiplies all her hits while she holds it; {@code uses} -1 = as often as the cooldown allows. */
	public record Stolen(String id, int colour, float boost, int uses, int cooldown, Consumer<ServerPlayer> move) {
	}

	private static final Map<String, Stolen> ALL = new LinkedHashMap<>();
	/** EntityType path -> trait. */
	static final Map<String, String> MOBS = new HashMap<>();

	private RogueSteal() {
	}

	/** A Creeper explodes once. */
	static void add(String id, int colour, float boost, int uses, int cooldown, Consumer<ServerPlayer> move) {
		ALL.put(id, new Stolen(id, colour, boost, id.equals("mob/explosion") ? 1 : uses, cooldown, move));
	}

	public static Stolen byId(String id) {
		return id == null ? null : ALL.get(id);
	}

	public static Collection<Stolen> all() {
		return ALL.values();
	}

	public static Component name(String id) {
		return Component.translatable("projecthero.rogue.stolen." + id.replace('/', '.'));
	}

	// ---------------------------------------------------------------- who gives what

	/** What {@code victim} would give her. Never null. */
	public static Stolen from(LivingEntity victim) {
		if (victim instanceof ServerPlayer v) {
			return fromPlayer(v);
		}
		String path = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).getPath(), where = victim.getClass().getName();
		boolean machine = where.contains(".ultron.") || where.contains(".sentinel."), darkseid = where.contains(".darkseid."), frost = where.contains(".frostgiant.");
		if (Rogue.isBoss(victim)) {
			return ALL.get("boss/" + switch (path) {
				case "wither" -> "wither";
				case "ender_dragon" -> "dragon";
				case "warden" -> "warden";
				default -> machine || darkseid ? "beam" : frost ? "frost" : "quake";
			});
		}
		String trait = MOBS.get(path);
		if (trait == null) {
			trait = frost ? "frost" : machine ? "laser" : darkseid ? "fireballs" : where.contains(".syndicate.") || where.contains(".crime.") ? "bullets"
					: victim instanceof Enemy ? "strength" : "vigour";
		}
		return ALL.get("mob/" + trait);
	}

	private static Stolen fromPlayer(ServerPlayer v) {
		for (String key : HeroTiers.HERO_KEYS) {
			if (ALL.containsKey("hero/" + key) && HeroTiers.holdsHero(v, key)) {
				return ALL.get("hero/" + key);
			}
		}
		if (Symbiote.hasSymbiote(v)) {
			return ALL.get("hero/symbiote");
		}
		ExperimentalState st = v.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		if (st != null) {
			for (String key : st.ownedPowers) {
				if (ALL.containsKey("power/" + key)) {
					return ALL.get("power/" + key);
				}
			}
		}
		return ALL.get("mob/strength");
	}

	// ---------------------------------------------------------------- holding and using it

	static void take(ServerPlayer p, LivingEntity victim) {
		Stolen s = from(victim);
		give(p, s.id, victim.getName().getString());
		Rogue.say(p, "message.projecthero.rogue.stole", ChatFormatting.GREEN, name(s.id), victim.getDisplayName());
	}

	/** One at a time: what she held before is gone. */
	public static boolean give(ServerPlayer p, String id, String from) {
		Stolen s = byId(id);
		if (s != null) {
			Rogue.edit(p, n -> {
				n.held = id;
				n.from = from;
				n.heldUntil = Rogue.now(p) + RogueConfig.HOLD_TICKS;
				n.uses = s.uses;
				n.readyAt.remove(RogueMoves.STOLEN);
			});
		}
		return s != null;
	}

	/** Holds something she can still use. Both sides. */
	public static boolean usable(Player p) {
		return !Rogue.held(p).isEmpty() && Rogue.peek(p).uses != 0;
	}

	public static void cast(ServerPlayer p) {
		Stolen s = byId(Rogue.held(p));
		if (s == null || !usable(p)) {
			return;
		}
		Rogue.edit(p, n -> {
			n.readyAt.put(RogueMoves.STOLEN, Rogue.now(p) + s.cooldown);
			n.uses = Math.max(-1, n.uses < 0 ? -1 : n.uses - 1);
		});
		s.move.accept(p);
		if (!usable(p) && s.boost == 1f) {
			Rogue.dropStolen(p); // a boss's strength stays until the time is up
		}
	}
}
