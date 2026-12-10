package com.projecthero.mod.omnitrix.alien;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

/**
 * v0.17.1: the Omnitrix's alien roster. The dial always lists every {@link Alien} declared here, in this order; an alien
 * with no {@link AlienKit} registered shows as "coming soon" and cannot be picked.
 *
 * <h2>Adding an alien's kit (the other eight)</h2>
 * <pre>
 *   // main source set, from your kit's init (called from OmnitrixMod.initialize -- one line per kit):
 *   Aliens.register(new XlrKit());          // XlrKit extends AlienKit, id() == Aliens.XLR8.id
 *   // client source set (from OmnitrixClient.initialize -- one line per kit):
 *   AlienClients.register(Aliens.XLR8.id, new XlrClient());
 * </pre>
 * See {@code docs/OMNITRIX_FRAMEWORK_0171.md}.
 */
public final class Aliens {
	/**
	 * One alien on the dial: its id (lang {@code projecthero.omnitrix.alien.<id>}), its colour, its dial slot and which watch
	 * carries it (v0.17.2: {@code recalibrated} = the Alien Force roster on the Recalibrated Omnitrix).
	 */
	public record Alien(String id, int colour, int order, boolean recalibrated) {
		public String nameKey() {
			return "projecthero.omnitrix.alien." + id;
		}
	}

	private static final Map<String, Alien> ALL = new LinkedHashMap<>();
	/** v0.17.2: the Recalibrated Omnitrix's dial (user: "Alien Force ten only" -- the original ten are not on it). */
	private static final Map<String, Alien> RECAL = new LinkedHashMap<>();
	private static final Map<String, AlienKit> KITS = new LinkedHashMap<>();

	// the original ten (user: "only the original 10 for now"), in the show's dial order
	public static final Alien HEATBLAST = declare("heatblast", 0xFF7A1A);
	public static final Alien FOUR_ARMS = declare("four_arms", 0xD8323A);
	public static final Alien XLR8 = declare("xlr8", 0x3A7BD5);
	public static final Alien DIAMONDHEAD = declare("diamondhead", 0x4FE0C8);
	public static final Alien UPGRADE = declare("upgrade", 0x72D12E);
	public static final Alien GHOSTFREAK = declare("ghostfreak", 0xC8D2D2);
	public static final Alien STINKFLY = declare("stinkfly", 0x9BCB3F);
	public static final Alien WILDMUTT = declare("wildmutt", 0xF08A24);
	public static final Alien RIPJAWS = declare("ripjaws", 0x7A98A4);
	public static final Alien GREY_MATTER = declare("grey_matter", 0xA6ACB4);
	// v0.17.2 (user: "build canonbolt alien for the prototype omnitrix please")
	public static final Alien CANNONBOLT = declare("cannonbolt", 0xDABE0B);
	// v0.17.2 (user: "create a moveset for wildvine please ... Make this another alien you unlock on the 11th mistransformation")
	public static final Alien WILDVINE = declare("wildvine", 0x5FB043);
	// v0.17.2 (user: "also create a moveset for ditto please ... Make this another alien you unlock on the 11th mistransformation")
	public static final Alien DITTO = declare("ditto", 0xE6EEF8);
	// v0.17.2 (user: "add waybig too please ... create an item that lets the user unlock this alien"): unlocked by the To'kustar Shard
	public static final Alien WAY_BIG = declare("way_big", 0xC23D36);
	// v0.17.2 (user: "heres upchucks skin please build him ... Make this another alien you unlock on the 11th mistransformation")
	public static final Alien UPCHUCK = declare("upchuck", 0x7CC83A);
	// v0.17.2 (user: "Also build buzzshock please ... Make this another alien you unlock on the 11th mistransformation")
	public static final Alien BUZZSHOCK = declare("buzzshock", 0x9CFF30);
	// v0.17.2 (user: "build a feedback alien please ... add him to the mistransformation list")
	public static final Alien FEEDBACK = declare("feedback", 0xE0B23C);
	// v0.17.3 (user: "make aliens based on their abilities and stuff they do in the show please"): Snare-oh on the mistransform list
	public static final Alien SNARE_OH = declare("snare_oh", 0xC8C08A);
	// v0.17.3 (user: "make aliens based on their abilities and stuff they do in the show please"): Shock Rock
	public static final Alien SHOCK_ROCK = declare("shock_rock", 0x23DADA);
	// v0.17.3 (user: "make aliens based on their abilities and stuff they do in the show please"): Frankenstrike on the mistransform list
	public static final Alien FRANKENSTRIKE = declare("frankenstrike", 0x9ACB4A);
	// v0.17.3 (user: "make aliens based on their abilities and stuff they do in the show please")
	public static final Alien EYE_GUY = declare("eye_guy", 0xE8C84A);
	// v0.17.3 (user: "make aliens based on their abilities and stuff they do in the show"): Benwolf, a hidden prototype alien
	public static final Alien BENWOLF = declare("benwolf", 0xC7D0E9);
	// v0.17.3 (user: "make aliens based on their abilities and stuff they do in the show")
	public static final Alien ARCTIGUANA = declare("arctiguana", 0x48CFFA);

	// v0.17.2: the Recalibrated Omnitrix's ten (Ben 10: Alien Force), in the show's order
	public static final Alien SWAMPFIRE = declareRecal("swampfire", 0x3FA34D);
	public static final Alien ECHO_ECHO = declareRecal("echo_echo", 0xE8EEF2);
	public static final Alien HUMUNGOUSAUR = declareRecal("humungousaur", 0xB58A5A);
	public static final Alien JETRAY = declareRecal("jetray", 0xD8304A);
	public static final Alien BIG_CHILL = declareRecal("big_chill", 0x5AA8E8);
	public static final Alien CHROMASTONE = declareRecal("chromastone", 0xB05AE0);
	public static final Alien BRAINSTORM = declareRecal("brainstorm", 0xE0A040);
	public static final Alien SPIDERMONKEY = declareRecal("spidermonkey", 0x3A5AC8);
	public static final Alien GOOP = declareRecal("goop", 0x7CE03A);
	public static final Alien ALIEN_X = declareRecal("alien_x", 0xF4F4FF);

	private Aliens() {
	}

	private static Alien declare(String id, int colour) {
		Alien a = new Alien(id, colour, ALL.size(), false);
		ALL.put(id, a);
		return a;
	}

	private static Alien declareRecal(String id, int colour) {
		Alien a = new Alien(id, colour, RECAL.size(), true);
		RECAL.put(id, a);
		return a;
	}

	/** Registers {@code kit} for its alien ({@link AlienKit#id()} must be one of the declared ids). Replaces any earlier kit. */
	public static void register(AlienKit kit) {
		if (byId(kit.id()) == null) {
			throw new IllegalArgumentException("Unknown Omnitrix alien '" + kit.id() + "' (declare it in Aliens first)");
		}
		KITS.put(kit.id(), kit);
	}

	/** Every alien on the prototype's dial, in order. */
	public static List<Alien> all() {
		return Collections.unmodifiableList(shown(ALL.values()));
	}

	/** v0.17.3: {@code aliens} without the ones a release switch holds back ({@link #heldBack}). */
	private static List<Alien> shown(java.util.Collection<Alien> aliens) {
		List<Alien> out = new ArrayList<>();
		for (Alien a : aliens) {
			if (!heldBack(a.id())) {
				out.add(a);
			}
		}
		return out;
	}

	/**
	 * v0.17.3: {@code id} is held back from this release ({@code OmnitrixFeature.heldBack}, the new prototype aliens): never on a dial,
	 * in a roster, found or transformed into.
	 */
	public static boolean heldBack(String id) {
		return com.projecthero.mod.omnitrix.OmnitrixFeature.heldBack(id);
	}

	/** v0.17.2: every alien on the Recalibrated Omnitrix's dial, in order. */
	public static List<Alien> recalibrated() {
		return Collections.unmodifiableList(shown(RECAL.values()));
	}

	/**
	 * v0.17.2: the dial of the watch {@code p} wears (the prototype's for a player without the recalibrated one). v0.18.3: the
	 * Recalibrated Omnitrix under Master Control lists the prototype's aliens after its own ({@link #osOnRecal}).
	 */
	public static List<Alien> roster(net.minecraft.world.entity.player.Player p) {
		if (!com.projecthero.mod.omnitrix.Omnitrix.recalibrated(p)) {
			return all();
		}
		if (!osOnRecal(p)) {
			return recalibrated();
		}
		Map<String, Alien> out = new LinkedHashMap<>();
		for (Alien a : recalibrated()) {
			out.put(a.id(), a);
		}
		for (Alien a : all()) {
			out.putIfAbsent(a.id(), a); // an alien on both watches shows once, in its Recal slot
		}
		return Collections.unmodifiableList(new ArrayList<>(out.values()));
	}

	/**
	 * v0.18.3 (user: "let players with recalibrated omnitrix transform into os aliens by adding the os aliens to the recalibrated
	 * omnitrix please, but only when master control is unlocked with recal, thats the only way recal has access to the prototype
	 * omnitrix's aliens"): the Recalibrated Omnitrix with Master Control on also carries every prototype ("OS") alien -- all of them,
	 * the hidden / unlockable ones too (Master Control is full access), never one held back from the release. The only route: no
	 * Master Control, or the prototype on the wrist, and they are gone again. Client-safe (the synced state).
	 */
	public static boolean osOnRecal(net.minecraft.world.entity.player.Player p) {
		return p != null && com.projecthero.mod.omnitrix.Omnitrix.recalibrated(p) && com.projecthero.mod.omnitrix.Omnitrix.masterControl(p);
	}

	/** v0.18.3: {@code id} is a prototype ("OS") alien offered on {@code p}'s Recalibrated Omnitrix through Master Control right now. */
	public static boolean osBorrowed(net.minecraft.world.entity.player.Player p, String id) {
		Alien a = byId(id);
		return a != null && !a.recalibrated() && !RECAL.containsKey(id) && osOnRecal(p) && KITS.containsKey(id) && !heldBack(id);
	}

	/** v0.18.3: {@code id} is a prototype alien and {@code p} wears the Recalibrated Omnitrix (with or without Master Control). */
	public static boolean osOnRecalWatch(net.minecraft.world.entity.player.Player p, String id) {
		Alien a = byId(id);
		return a != null && !a.recalibrated() && com.projecthero.mod.omnitrix.Omnitrix.recalibrated(p);
	}

	/**
	 * v0.17.2 (user: "for the canonbolt alien i want ben to accidentally transform into the alien like a mistransformation"): aliens
	 * the dial does not offer until a mistransform lands on one -- the prototype's 11th mistransform (then 22nd...) finds one still
	 * hidden, and from then on it is on the dial for good ({@link #discover}). v0.17.2 (user: "When it comes to unlocking new aliens make
	 * it an even chance to unlock either cannonbolt or wildvine"): an even pick among the ones still hidden ({@link #pickHidden}) -- add
	 * an id here and it joins the draw.
	 */
	private static final java.util.Set<String> HIDDEN = java.util.Set.of("cannonbolt", "wildvine", "ditto", "way_big", "upchuck", "buzzshock", "feedback",
			"snare_oh", "frankenstrike", "shock_rock", "eye_guy", "benwolf", "arctiguana"); // v0.17.3
	/**
	 * v0.17.2: hidden aliens no mistransform finds -- only their unlock item (Way Big: the To'kustar Shard, the Abyssal Behemoth's
	 * drop).
	 */
	private static final java.util.Set<String> ITEM_ONLY = java.util.Set.of("way_big");

	/** {@code id} is found only by its unlock item, never by a mistransform. */
	public static boolean itemOnly(String id) {
		return ITEM_ONLY.contains(id);
	}

	/** The persisted Omnitrix timer that marks {@code id} found (1 = found). */
	public static String foundKey(String id) {
		return "omnitrix.found." + id;
	}

	/** {@code id} is found by accident (a mistransform), not dialled. */
	public static boolean hidden(String id) {
		return HIDDEN.contains(id);
	}

	/** {@code p} may dial {@code id}: never hidden, or found already (client-safe: the synced state). */
	public static boolean found(net.minecraft.world.entity.player.Player p, String id) {
		if (heldBack(id)) {
			return false; // v0.17.3: held back from this release, found or not
		}
		return !HIDDEN.contains(id) || com.projecthero.mod.omnitrix.Omnitrix.state(p).readyAt(foundKey(id)) == 1L;
	}

	/** Puts a hidden alien on {@code p}'s dial for good ({@code on}), or takes it off again (tests, the tune command). */
	public static void discover(net.minecraft.server.level.ServerPlayer p, String id, boolean on) {
		var n = com.projecthero.mod.omnitrix.Omnitrix.state(p).copy();
		if (on) {
			n.timers.put(foundKey(id), 1L);
		} else {
			n.timers.remove(foundKey(id));
		}
		com.projecthero.mod.omnitrix.Omnitrix.save(p, n);
	}

	/**
	 * v0.17.2: whether a mistransform can find hidden alien {@code id}. Every hidden alien today; one unlocked some other way (an item)
	 * is filtered out here -- one line.
	 */
	private static boolean byMistransform(String id) {
		return HIDDEN.contains(id) && !ITEM_ONLY.contains(id) && !heldBack(id);
	}

	/**
	 * v0.17.2: the hidden aliens (with a kit) on the dial of the watch {@code p} wears that a mistransform can still find for {@code p},
	 * in dial order.
	 */
	public static List<Alien> unfound(net.minecraft.world.entity.player.Player p) {
		List<Alien> out = new ArrayList<>();
		for (Alien a : dial(com.projecthero.mod.omnitrix.Omnitrix.recalibrated(p))) {
			if (byMistransform(a.id()) && !found(p, a.id())) {
				out.add(a);
			}
		}
		return out;
	}

	/** v0.17.2: every hidden alien (with a kit) a mistransform can find, on either watch, found or not (the tune command). */
	public static List<Alien> mistransformFinds() {
		List<Alien> out = new ArrayList<>();
		for (Alien a : ALL.values()) {
			if (byMistransform(a.id()) && KITS.containsKey(a.id())) {
				out.add(a);
			}
		}
		for (Alien a : RECAL.values()) {
			if (byMistransform(a.id()) && KITS.containsKey(a.id())) {
				out.add(a);
			}
		}
		return out;
	}

	/** Whether a mistransform still has a hidden alien to find for {@code p}: the first unfound one in dial order, or null. */
	@Nullable
	public static Alien nextHidden(net.minecraft.world.entity.player.Player p) {
		List<Alien> left = unfound(p);
		return left.isEmpty() ? null : left.get(0);
	}

	/**
	 * v0.17.2 (user: "make it an even chance to unlock either cannonbolt or wildvine if you dont unlock any of them ... im gonna add more
	 * new laiens still"): the hidden alien an unlocking mistransform lands on -- an even pick among every one {@code p} has not found
	 * yet (Cannonbolt, Wildvine and Ditto a third each at first), or null when none is left.
	 */
	@Nullable
	public static Alien pickHidden(net.minecraft.world.entity.player.Player p, net.minecraft.util.RandomSource random) {
		List<Alien> left = unfound(p);
		return left.isEmpty() ? null : left.get(random.nextInt(left.size()));
	}

	/** v0.17.2: the playable aliens on the dial of the watch {@code p} wears, in order (a hidden one only once found). */
	public static List<Alien> playable(net.minecraft.world.entity.player.Player p) {
		List<Alien> out = new ArrayList<>();
		for (Alien a : dial(com.projecthero.mod.omnitrix.Omnitrix.recalibrated(p))) {
			if (found(p, a.id())) {
				out.add(a);
			}
		}
		if (osOnRecal(p)) {
			// v0.18.3: Master Control on the Recalibrated Omnitrix -- every prototype alien after the Recal ones, found or not
			for (Alien a : dial(false)) {
				if (osBorrowed(p, a.id())) {
					out.add(a);
				}
			}
		}
		return out;
	}

	/** v0.17.2: the playable aliens on the prototype's dial, or ({@code recal}) the Recalibrated Omnitrix's, in order. */
	public static List<Alien> dial(boolean recal) {
		List<Alien> out = new ArrayList<>();
		for (Alien a : recal ? RECAL.values() : ALL.values()) {
			if (KITS.containsKey(a.id()) && !heldBack(a.id())) {
				out.add(a);
			}
		}
		return out;
	}

	/** v0.17.2: {@code id} has a kit AND is on the dial of the watch {@code p} wears. */
	public static boolean available(net.minecraft.world.entity.player.Player p, String id) {
		Alien a = byId(id);
		if (a != null && osBorrowed(p, id)) {
			return true; // v0.18.3: a prototype alien on the Recalibrated Omnitrix under Master Control
		}
		return a != null && KITS.containsKey(id) && a.recalibrated() == com.projecthero.mod.omnitrix.Omnitrix.recalibrated(p) && found(p, id);
	}

	@Nullable
	public static Alien byId(String id) {
		if (id == null) {
			return null;
		}
		Alien a = ALL.get(id);
		return a != null ? a : RECAL.get(id);
	}

	/** The kit, or null while the alien is "coming soon". */
	@Nullable
	public static AlienKit kit(String id) {
		return id == null ? null : KITS.get(id);
	}

	public static boolean playable(String id) {
		return kit(id) != null && !heldBack(id);
	}

	/** The playable aliens, in dial order. */
	public static List<Alien> playable() {
		List<Alien> out = new ArrayList<>();
		for (Alien a : ALL.values()) {
			if (KITS.containsKey(a.id()) && !heldBack(a.id())) {
				out.add(a);
			}
		}
		return out;
	}
}
