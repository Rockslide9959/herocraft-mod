package com.projecthero.mod.rogue;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
 *
 * <p>v0.18.5: a victim with more than one power has a {@link #pool}; each filled Absorb Meter takes a random one into her
 * {@link RogueState#borrowed} slots (three, the oldest goes), a Total Drain lets her {@link #keep} one for good as a psyche. C plays the
 * {@link #selected} one.
 *
 * <p>v0.18.7 (the user's rule): she drains people, not machines. A power that lives in a suit or gadget ({@link #TECH}) gives her nothing:
 * the meter still fills, hurts, weakens and shows her their memories, a Total Drain still knocks them out, but no move comes from it. A
 * second, non-tech power (a Mutation, say) is still hers to take. Moves players borrowed or kept from these before stay working.
 */
public final class RogueSteal {
	/** The stolen move leaves her hand, and her pose ends. */
	public static final int CAST_AT = 4, CAST_TICKS = 14;

	/** {@code boost} multiplies all her hits while she holds it; {@code uses} -1 = as often as the cooldown allows. */
	public record Stolen(String id, int colour, float boost, int uses, int cooldown, Consumer<ServerPlayer> move) {
		public boolean boss() {
			return id.startsWith("boss/");
		}
	}

	private static final Map<String, Stolen> ALL = new LinkedHashMap<>();
	/** EntityType path -> trait. */
	static final Map<String, String> MOBS = new HashMap<>();

	/**
	 * v0.18.7 Hero-Tier powers that are technology, not the person: the suit, armour, gear, morpher or watch holds the power, so there is
	 * nothing in the wearer for her to absorb. Magic items (Green Lantern's ring, the Miraculous, Fate's helmet, Arthur's sword) stay
	 * stealable, and so does Black Panther (the herb is in his blood). Every Hero-Tier key is in RogueStolenList or here (a gametest asks).
	 * Their RogueStolenList entries stay so moves taken before v0.18.7 keep working.
	 */
	public static final Set<String> TECH = Set.of("iron_man", "max_steel", "cyborg", "blue_beetle", "punisher", "red_ranger", "black_ranger", "blue_ranger",
			"green_ranger", "pink_ranger", "omnitrix");

	private RogueSteal() {
	}

	public static boolean tech(String heroKey) {
		return TECH.contains(heroKey);
	}

	/** The tech powers ({@link #TECH}) a player victim holds; empty for anyone else. */
	public static List<String> techHeld(LivingEntity victim) {
		List<String> out = new ArrayList<>();
		if (victim instanceof ServerPlayer v) {
			for (String key : HeroTiers.HERO_KEYS) {
				if (TECH.contains(key) && HeroTiers.holdsHero(v, key)) {
					out.add(key);
				}
			}
		}
		return out;
	}

	/**
	 * "Iron Man is technology..." in grey, when everything a victim has is tech. In chat, not the action bar: chat wraps, and a long line
	 * there ran under her HUD panel. The short name (the Guidebook's; the Rangers have no Guidebook name, theirs is short already).
	 */
	static void sayTech(ServerPlayer p, LivingEntity victim) {
		List<String> tech = techHeld(victim);
		Component what = tech.isEmpty() ? victim.getDisplayName()
				: Component.translatable((tech.get(0).endsWith("_ranger") ? "projecthero.hero_tier." : "projecthero.guide.") + tech.get(0));
		p.displayClientMessage(Component.translatable("message.projecthero.rogue.tech", what).withStyle(ChatFormatting.GRAY), false);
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

	public static int colour(String id) {
		Stolen s = byId(id);
		return s == null ? 0xFFFFFF : s.colour;
	}

	// ---------------------------------------------------------------- who gives what

	/** The first thing {@code victim} would give her. Null only for a player whose every power is technology ({@link #TECH}). */
	public static Stolen from(LivingEntity victim) {
		List<Stolen> pool = pool(victim);
		return pool.isEmpty() ? null : pool.get(0);
	}

	/**
	 * Everything {@code victim} could give her: a player's every power (tech left out), a boss's attack and its strength. Empty only for a
	 * player who holds a tech power and nothing else: no fallback, a suit has nothing in it to take.
	 */
	public static List<Stolen> pool(LivingEntity victim) {
		List<Stolen> out = new ArrayList<>();
		if (victim instanceof ServerPlayer v) {
			boolean tech = false;
			for (String key : HeroTiers.HERO_KEYS) {
				if (TECH.contains(key)) {
					tech |= HeroTiers.holdsHero(v, key);
				} else if (ALL.containsKey("hero/" + key) && HeroTiers.holdsHero(v, key)) {
					out.add(ALL.get("hero/" + key));
				}
			}
			if (Symbiote.hasSymbiote(v) && !out.contains(ALL.get("hero/symbiote"))) {
				out.add(ALL.get("hero/symbiote"));
			}
			ExperimentalState st = v.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
			if (st != null) {
				for (String key : st.ownedPowers) {
					if (ALL.containsKey("power/" + key)) {
						out.add(ALL.get("power/" + key));
					}
				}
			}
			out.remove(null);
			if (out.isEmpty() && !tech) {
				out.add(ALL.get("mob/strength"));
			}
			return out;
		}
		String path = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).getPath(), where = victim.getClass().getName();
		boolean machine = where.contains(".ultron.") || where.contains(".sentinel."), darkseid = where.contains(".darkseid."), frost = where.contains(".frostgiant.");
		if (Rogue.isBoss(victim)) {
			out.add(ALL.get("boss/" + switch (path) {
				case "wither" -> "wither";
				case "ender_dragon" -> "dragon";
				case "warden" -> "warden";
				default -> machine || darkseid ? "beam" : frost ? "frost" : "quake";
			}));
			out.add(ALL.get("mob/strength"));
			return out;
		}
		String trait = MOBS.get(path);
		if (trait == null) {
			trait = frost ? "frost" : machine ? "laser" : darkseid ? "fireballs" : where.contains(".syndicate.") || where.contains(".crime.") ? "bullets"
					: victim instanceof Enemy ? "strength" : "vigour";
		}
		out.add(ALL.get("mob/" + trait));
		return out;
	}

	// ---------------------------------------------------------------- holding and using it

	/** A filled meter: one thing from {@code victim}'s pool, at random. Null (and a grey message) when it is all technology. */
	static Stolen take(ServerPlayer p, LivingEntity victim) {
		List<Stolen> pool = pool(victim);
		if (pool.isEmpty()) {
			sayTech(p, victim);
			return null;
		}
		Stolen s = pool.get(p.getRandom().nextInt(pool.size()));
		give(p, s.id, victim.getName().getString());
		Rogue.say(p, "message.projecthero.rogue.stole", ChatFormatting.GREEN, name(s.id), victim.getDisplayName());
		return s;
	}

	/** Into the borrowed slots (the oldest goes when they are full), selected for C. */
	public static boolean give(ServerPlayer p, String id, String from) {
		Stolen s = byId(id);
		if (s != null) {
			Rogue.edit(p, n -> {
				n.borrowed.removeIf(b -> b.id().equals(id));
				while (n.borrowed.size() >= RogueConfig.BORROWED_SLOTS) {
					n.borrowed.remove(0);
				}
				n.borrowed.add(new RogueState.Borrowed(id, from, Rogue.now(p) + RogueConfig.HOLD_TICKS, s.uses));
				n.selected = id;
			});
		}
		return s != null;
	}

	/** One of her psyches for good. False if the slots are full or she has it already. */
	public static boolean keep(ServerPlayer p, String id, String from) {
		RogueState st = Rogue.peek(p);
		if (byId(id) == null || st == null || st.psyches.size() >= RogueConfig.PSYCHE_SLOTS || st.psyches.stream().anyMatch(x -> x.id().equals(id))) {
			return false;
		}
		Rogue.edit(p, n -> {
			n.psyches.add(new RogueState.Psyche(id, from));
			n.selected = id;
			n.offer.clear();
			n.offerFrom = "";
		});
		Rogue.say(p, "message.projecthero.rogue.kept", ChatFormatting.GOLD, name(id), from);
		return true;
	}

	public static void letGo(ServerPlayer p, String id) {
		RogueState st = Rogue.peek(p);
		if (st != null && st.psyches.stream().anyMatch(x -> x.id().equals(id))) {
			Rogue.edit(p, n -> {
				n.psyches.removeIf(x -> x.id().equals(id));
				if (n.selected.equals(id)) {
					n.selected = "";
				}
			});
			Rogue.say(p, "message.projecthero.rogue.let_go", ChatFormatting.GRAY, name(id));
		}
	}

	/** Picks what C plays: a borrowed move or a psyche she has. */
	public static void select(ServerPlayer p, String id) {
		if (Rogue.has(p, id)) {
			Rogue.edit(p, n -> n.selected = id);
		}
	}

	/** Holds something she can still use. Both sides. */
	public static boolean usable(Player p) {
		String id = Rogue.held(p);
		if (id.isEmpty()) {
			return false;
		}
		RogueState.Borrowed b = Rogue.borrowed(p, id);
		return b == null || b.uses() != 0;
	}

	/** Cooldown of the move on C (a psyche boss move is slower, and has no use limit). */
	public static int cooldown(Player p, String id) {
		Stolen s = byId(id);
		if (s == null) {
			return 1;
		}
		return s.boss() && Rogue.borrowed(p, id) == null ? RogueConfig.PSYCHE_BOSS_COOLDOWN : s.cooldown;
	}

	public static String cooldownKey(String id) {
		return RogueMoves.STOLEN + ":" + id;
	}

	public static void cast(ServerPlayer p) {
		String id = Rogue.held(p);
		Stolen s = byId(id);
		if (s == null || !usable(p)) {
			return;
		}
		boolean borrowed = Rogue.borrowed(p, id) != null;
		Rogue.edit(p, n -> {
			n.readyAt.put(cooldownKey(id), Rogue.now(p) + cooldown(p, id));
			if (borrowed) {
				n.borrowed.replaceAll(b -> b.id().equals(id) ? b.used() : b);
			}
		});
		s.move.accept(p);
		RogueState.Borrowed b = Rogue.borrowed(p, id);
		if (b != null && b.uses() == 0 && s.boost == 1f) {
			Rogue.dropBorrowed(p, id); // a boss's strength stays until the time is up
		}
	}

	/** For the ultimate: plays {@code id} now, no cooldown or use spent. */
	static void play(ServerPlayer p, String id) {
		Stolen s = byId(id);
		if (s != null) {
			s.move.accept(p);
		}
	}
}
