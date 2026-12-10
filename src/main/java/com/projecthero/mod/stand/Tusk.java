package com.projecthero.mod.stand;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.armor.PowerEquipmentLock;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.stand.data.StandState;
import com.projecthero.mod.stand.data.TuskLook;
import com.projecthero.mod.stand.network.StandFxPayload;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Variant;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 <b>Tusk</b> (Johnny Joestar's Stand), {@code docs/TUSK_DESIGN.md}: the body, the Acts, the tea and the horse. The attacks are
 * {@link TuskMoves}.
 *
 * <p>Round 3 (user: "players cant change what act theyre using, when they evolve to a new act then they stick with that act all the time
 * and get the upgraded moveset"): Tusk XP (damage dealt with Tusk, +10 a kill) evolves Tusk by itself, for good, with a short scene
 * ({@link #evolve}): Act 2 at {@link #ACT2_XP}, Act 3 at {@link #ACT3_XP}, Act 4 at {@link #ACT4_XP}. Only the admin command moves an Act
 * by hand ({@link #setAct}).
 *
 * <p>In Acts 1-3 the user is Johnny: crippled (user: "make him slow on foot as he can crawl around, give him a leap ability and he can
 * still jump 1 block gaps and he can run but hes still not very fast, hes also basically 1 block tall since hes crawling, make him fast
 * on the horse aswell") -- the crawl pose ({@code TuskCrawlPoseMixin}), a slow crawl and a slow run (attribute modifiers here), no
 * jump (X Leap is his only one, in every Act), and +50% speed for the horse he rides. At Act 4 he gets up ("Yes, walk at Act 4"): normal height
 * and walking speed, jumping, and (v0.18.2, user: "make tusk act 4 able to sprint") sprinting -- the old {@code TuskWalkMixin} is gone.
 */
public final class Tusk {
	// ---------------------------------------------------------------- Acts
	public static final int ACT2_XP = 300;
	public static final int ACT3_XP = 1000;
	public static final int ACT4_XP = 2500;
	public static final int KILL_XP = 10;
	/** The evolution scene (Act 4's is longer: he gets up, {@link #STAND_AT} ticks in). */
	public static final int EVOLVE = 60;
	public static final int EVOLVE_4 = 100;
	public static final int STAND_AT = 50;
	/** The awakening scene (39 s, as long as its track, the user's storyboard): the hand (first person), it hops round him, the feet, the fingers, the words, his face. */
	public static final int AWAKEN = 781;
	/** The scene's own clock ({@link #scene}) ends here: it dawdles while Tusk peeks and climbs out. */
	public static final int AWAKEN_END = 737;
	public static final int AWAKEN_HOP = 250, AWAKEN_FEET = 352, AWAKEN_FINGERS = 489, AWAKEN_CARVE = 537, AWAKEN_FACE = 642, AWAKEN_SHOW = 696;
	/** The first toenail, after the cut to his feet. */
	public static final int AWAKEN_TOES = 86;
	/** The words: the first letter, and ticks a letter. */
	public static final int AWAKEN_CUT = 560, AWAKEN_LETTER = 7;
	/** When the voices in {@link StandSounds#TUSK_AWAKENING} speak (the scene's clock): on his hand (never before it is all the way out of it), on his head, at his feet, cutting the words; "chumimi". */
	public static final int[] AWAKEN_VOICE = { 214, 310, 396, 600, 679 };
	/** Holding Shift this long skips it. */
	private static final int SKIP = 20;
	/** Saves from before round 3 have version 1 and the old thresholds (150 / 400 / 800), {@link #migrate}. */
	public static final int VERSION = 2;

	// ---------------------------------------------------------------- nails
	public static final int NAILS = 10;
	public static final int NAIL_REGROW = 30;

	public static final int HORSE_COOLDOWN = 200;
	/** Herbal Tea (Shift+V): two seconds to pull the cup out and drink it, then what it gives. */
	public static final int TEA_COOLDOWN = 400;
	public static final float TEA_COST = 20f;
	public static final int TEA_DRINK = 40;
	public static final int TEA_FREE_NAILS = 40;
	public static final int TEA_REGEN = 140;
	public static final int TEA_REGEN_AMPLIFIER = 2;

	/** X held this long is the Nail Glide; let go sooner, the Leap. */
	public static final int GLIDE_HOLD = 5;
	/** Nail Glide per Act: blocks a second, and Stamina a second. */
	public static final double[] GLIDE_SPEED = { 0, 15, 15, 15, 15 };
	public static final float[] GLIDE_COST = { 0, 6f, 5.5f, 5f, 4.5f };
	public static final int GLIDE_COOLDOWN = 20;
	public static final double GLIDE_STEP = 0.5;

	// ---------------------------------------------------------------- the crippled body
	/** His only jump, so it is quick and cheap, but needs the ground (or water) under him. */
	public static final int LEAP_COOLDOWN = 20;
	public static final float LEAP_COST = 4f;
	public static final double LEAP_FORWARD = 0.8;
	public static final double LEAP_UP = 0.5;
	/** Crawl: x0.4 of walking (about 1.7 blocks a second). */
	public static final double CRAWL_SPEED = -0.6;
	/** Run (sprint-crawl): on top of the sprint's own +30%, about 3 blocks a second. */
	public static final double RUN_BONUS = 0.35;
	public static final double HORSE_BONUS = 0.5;

	private static final ResourceLocation CRAWL_ID = ProjectHeroMod.id("tusk_crawl");
	private static final ResourceLocation RUN_ID = ProjectHeroMod.id("tusk_run");
	private static final ResourceLocation HORSE_ID = ProjectHeroMod.id("tusk_horse_speed");

	private static final ResourceLocation GLIDE_ID = ProjectHeroMod.id("tusk_glide_step");

	/** The horse each Tusk user is riding (its speed bonus comes off when he gets down). */
	private static final Map<UUID, UUID> RIDDEN = new ConcurrentHashMap<>();

	/** X went down at this game time and is still held. */
	private static final Map<UUID, Long> X_DOWN = new ConcurrentHashMap<>();
	/** In the saddle with Shift down: since when, and whether a Shift move was used ({@link #dismounts}). */
	private static final Map<UUID, long[]> SADDLE = new ConcurrentHashMap<>();
	/** The awakening: ticks Shift has been held. */
	private static final Map<UUID, Integer> SKIPPING = new ConcurrentHashMap<>();

	/** Where each crawler was last tick ({@link #turnBody}). */
	private static final Map<UUID, Vec3> LAST_POS = new ConcurrentHashMap<>();

	private Tusk() {
	}

	static void clearSessionState() {
		RIDDEN.clear();
		X_DOWN.clear();
		SADDLE.clear();
		SKIPPING.clear();
		LAST_POS.clear();
		TuskMoves.clearSessionState();
	}

	static void forget(UUID id) {
		RIDDEN.remove(id);
		X_DOWN.remove(id);
		SADDLE.remove(id);
		SKIPPING.remove(id);
		LAST_POS.remove(id);
		TuskMoves.forget(id);
	}

	// ---------------------------------------------------------------- client-safe reads

	/** Holds Tusk (the crippled body), client-safe. */
	public static boolean crippled(Player p) {
		return Boolean.TRUE.equals(p.getAttachedOrElse(ModAttachments.TUSK_CRIPPLED, false));
	}

	/** Game time the cup of tea is empty (0: not drinking). Synced to everyone, so every client draws the cup. */
	public static long teaUntil(Player p) {
		Long until = p.getAttachedOrElse(ModAttachments.TUSK_TEA_UNTIL, 0L);
		return until == null ? 0L : until;
	}

	/** Ticks into the drink (0..{@link #TEA_DRINK}), or -1 when not drinking. Client-safe. */
	public static float teaAge(Player p, float partial) {
		long until = teaUntil(p);
		if (until == 0L) {
			return -1f;
		}
		float age = p.level().getGameTime() - (until - TEA_DRINK) + partial;
		return age >= 0f && age <= TEA_DRINK ? age : -1f;
	}

	/** Shots use no nails right now (the two seconds after a cup of tea). */
	public static boolean freeNails(StandState s, long now) {
		return s.freeNailsUntil > now && s.freeNailsUntil - now <= TEA_FREE_NAILS;
	}

	/** What everyone sees of him: the Act, the raised hand, the glide, the scenes. Client-safe, never null. */
	public static TuskLook look(Player p) {
		TuskLook l = p.getAttachedOrElse(ModAttachments.TUSK_LOOK, TuskLook.NONE);
		return l == null ? TuskLook.NONE : l;
	}

	static void look(ServerPlayer p, TuskLook l) {
		if (!l.equals(look(p))) {
			p.setAttached(ModAttachments.TUSK_LOOK, l);
		}
	}

	public static int evolveTicks(int act) {
		return act >= 4 ? EVOLVE_4 : act == 1 ? AWAKEN : EVOLVE; // nothing evolves into Act 1: that is the awakening
	}

	/** Ticks into the awakening scene, or -1. Client-safe. */
	public static float awakenAge(Player p, float partial) {
		float t = look(p).act() == 1 ? evolveAge(p, partial) : -1f;
		return scene(t);
	}

	/** Real ticks to the scene's clock: the hand a little faster, the peek and the climb (112-206) much slower, then 1 to 1. */
	private static float scene(float t) {
		return t <= 0f ? t : t < 98f ? t * 112f / 98f : t < 228f ? 112f + (t - 98f) * 78f / 130f : t < 250f ? 190f + (t - 228f) * 16f / 22f : t - 44f;
	}

	/** Ticks into the evolution scene, or -1. Client-safe. */
	public static float evolveAge(Player p, float partial) {
		TuskLook l = look(p);
		if (l.evolveAt() == 0L) {
			return -1f;
		}
		float age = p.level().getGameTime() - l.evolveAt() + partial;
		return age >= 0f && age <= evolveTicks(l.act()) ? age : -1f;
	}

	/** Act 4: his legs work (from the moment in the scene he pushes himself up). Client-safe. */
	public static boolean walks(Player p) {
		TuskLook l = look(p);
		if (l.act() < 4) {
			return false;
		}
		float age = evolveAge(p, 0f);
		return age < 0f || age >= STAND_AT || l.evolveFrom() >= 4;
	}

	/** Can't move or act: an evolution scene, under the ground for the Uppercut, or in Wormhole Travel. Client-safe. */
	public static boolean rooted(Player p) {
		return crippled(p) && (evolveAge(p, 0f) >= 0f || look(p).sunkAt() != 0L || look(p).travelAt() != 0L);
	}

	/** Ticks into Wormhole Travel, or -1. Client-safe. */
	public static float travelAge(Player p, float partial) {
		TuskLook l = look(p);
		float age = l.travelAt() == 0L ? -1f : p.level().getGameTime() - l.travelAt() + partial;
		return age >= 0f && age <= TuskTravel.IN + l.travel() + TuskTravel.OUT ? age : -1f;
	}

	/** Act 4's fists are free: its punches replace his own (empty hand, Tusk out). Client-safe. */
	public static boolean fists(Player p) {
		TuskLook l = look(p);
		return l.act() >= 4 && l.out() && l.beat() < 0 && l.sunkAt() == 0L && l.travelAt() == 0L && evolveAge(p, 0f) < 0f && teaUntil(p) == 0L;
	}

	/** On foot in Acts 1-3: the crawl pose and the slow speeds. Client-safe (the pose mixin runs on both sides). */
	public static boolean crawls(Player p) {
		return crippled(p) && !walks(p) && !p.isPassenger() && !p.isSpectator() && !p.getAbilities().flying && !p.isFallFlying() && !p.isInWater()
				&& !p.isSleeping() && p.isAlive();
	}

	/** The highest Act unlocked at {@code xp}. */
	public static int unlocked(int xp) {
		return xp >= ACT4_XP ? 4 : xp >= ACT3_XP ? 3 : xp >= ACT2_XP ? 2 : 1;
	}

	/** XP needed for Act {@code act} (0 for Act 1). */
	public static int xpFor(int act) {
		return switch (act) {
			case 2 -> ACT2_XP;
			case 3 -> ACT3_XP;
			case 4 -> ACT4_XP;
			default -> 0;
		};
	}

	/** The stat card per Act (Power, Speed, Range, Stamina, Precision, Potential). */
	public static String[] stats(int act) {
		return switch (act) {
			case 2 -> new String[] { "D", "D", "D", "C", "C", "A" };
			case 3 -> new String[] { "D", "D", "D", "D", "C", "A" };
			case 4 -> new String[] { "A", "B", "C", "A", "B", "E" };
			default -> StandType.TUSK.stats();
		};
	}

	// ---------------------------------------------------------------- keys

	public static void handle(ServerPlayer p, AbilitySlot slot, boolean pressed, boolean shift) {
		if (!pressed) {
			if (slot == AbilitySlot.SLOT_1) {
				if (StarPlatinum.rUp(p) && !busy(p)) {
					TuskMoves.nailShot(p); // Act 4: a short press of R
				}
			} else if (slot == AbilitySlot.SLOT_3) {
				xReleased(p);
			} else if (slot == AbilitySlot.SLOT_4) {
				TuskFinale.release(p); // v0.18.3: a tap of Shift+Z is the Golden Rectangle, a charge the ultimate
			}
			return;
		}
		if (shift && p.isPassenger()) {
			long now = p.level().getGameTime();
			SADDLE.compute(p.getUUID(), (k, v) -> new long[] { v == null ? now : v[0], 1L }); // this Shift was for a move, not to get down
		}
		if (busy(p)) {
			return;
		}
		if (Stands.state(p).tuskAct >= 4 && act4(p, slot, shift)) {
			return;
		}
		switch (slot) {
			case SLOT_1 -> {
				if (shift) {
					TuskMoves.volley(p);
				} else {
					TuskMoves.nailShot(p);
				}
			}
			case SLOT_2 -> {
				if (shift && Stands.state(p).tuskAct <= 1) {
					TuskMoves.groundSlash(p);
				} else if (shift) {
					TuskMoves.focusedNail(p);
				} else {
					TuskMoves.slash(p);
				}
			}
			case SLOT_3 -> {
				if (shift) {
					TuskMoves.wormholeTravel(p);
				} else {
					X_DOWN.put(p.getUUID(), p.level().getGameTime());
				}
			}
			case SLOT_4 -> {
				if (!shift) {
					TuskMoves.wormholeNails(p);
				}
			}
			case SLOT_6 -> {
				if (!shift) {
					TuskMoves.uppercut(p);
				}
			}
			case SLOT_5 -> {
				if (shift) {
					herbalTea(p);
				} else {
					slowDancer(p);
				}
			}
			case SLOT_8 -> {
				if (!shift) {
					Stands.togglePose(p);
				}
			}
			default -> {
			}
		}
	}

	/** Act 4's own keys ({@link TuskAct4}), true if this was one; X, V and N are the same in every Act. */
	private static boolean act4(ServerPlayer p, AbilitySlot slot, boolean shift) {
		switch (slot) {
			case SLOT_1 -> {
				if (shift) {
					TuskAct4.nailStorm(p);
				} else if (look(p).beat() >= 0) {
					TuskMoves.nailShot(p);
				} else if (!TuskAct4.busy(p)) {
					StarPlatinum.rDown(p); // a tap is a nail, holding it the ORA Barrage
				}
			}
			case SLOT_2 -> {
				if (shift) {
					TuskAct4.goldenRipper(p);
				} else {
					TuskAct4.infinitePunch(p);
				}
			}
			case SLOT_4 -> {
				if (!shift) {
					TuskAct4.wormholeBarrage(p);
				} else if (!TuskAct4.busy(p) && !TuskMoves.away(p)) {
					TuskFinale.press(p); // v0.18.3 Infinite Rotation (hold) / Golden Rectangle (tap)
				}
			}
			case SLOT_6 -> {
				if (shift) {
					TuskAct4.spinCounter(p);
				} else {
					TuskAct4.dimensionTear(p);
				}
			}
			default -> {
				return slot == AbilitySlot.SLOT_3 && shift && TuskAct4.busy(p); // not into a wormhole in the middle of a blow
			}
		}
		return true;
	}

	/** Both hands on the cup, evolving, or under the ground: no moves. */
	private static boolean busy(ServerPlayer p) {
		return teaUntil(p) != 0L || rooted(p);
	}

	/**
	 * In the saddle, Shift is also the Shift+key modifier (Golden Spin, the tea). So Shift only gets him down when it was not used for a
	 * move: a short tap does it on release, holding it does it after a second. Asked once a tick by {@code TuskSaddleMixin} (server).
	 */
	public static boolean dismounts(ServerPlayer p) {
		long now = p.level().getGameTime();
		long[] s = SADDLE.get(p.getUUID());
		if (p.isShiftKeyDown()) {
			if (s == null) {
				SADDLE.put(p.getUUID(), new long[] { now, 0L });
				return false;
			}
			if (s[1] == 0L && now - s[0] >= 20) {
				SADDLE.remove(p.getUUID());
				return true;
			}
			return false;
		}
		SADDLE.remove(p.getUUID());
		return s != null && s[1] == 0L && now - s[0] < 20;
	}

	private static ServerLevel level(ServerPlayer p) {
		return (ServerLevel) p.level();
	}

	private static boolean cooling(ServerPlayer p, String id) {
		if (Stands.ready(p, id)) {
			return false;
		}
		Stands.say(p, "message.projecthero.stand.cooldown", ChatFormatting.GRAY, (Stands.cooldownRemaining(p, id) + 19) / 20);
		return true;
	}

	/** Tusk XP: {@code amount} more; enough of it and Tusk evolves. */
	public static void gainXp(ServerPlayer p, int amount) {
		StandState s = Stands.state(p);
		if (amount <= 0 || !StandType.TUSK.id().equals(s.standId)) {
			return;
		}
		StandState n = s.copy();
		n.tuskXp = Math.min(1_000_000, s.tuskXp + amount);
		Stands.save(p, n);
		if (unlocked(n.tuskXp) > s.tuskAct) {
			evolve(p, unlocked(n.tuskXp));
		}
	}

	/** Tusk evolves, for good: the Act changes now, and the scene plays (no moves, rooted, nothing can hurt him until it ends). */
	private static void evolve(ServerPlayer p, int to) {
		StandState s = Stands.state(p);
		int from = s.tuskAct;
		stopAll(p);
		StandState n = Stands.state(p).copy();
		n.tuskAct = to;
		Stands.save(p, n);
		if (!n.summoned) {
			Stands.summon(p);
		}
		Stands.breakPose(p);
		long now = p.level().getGameTime();
		p.setAttached(ModAttachments.TUSK_CRIPPLED, true);
		look(p, look(p).body(true, to).evolve(from, to, now));
		TuskMoves.fx(level(p), StandFxPayload.SPIRAL, p.position().add(0, 0.8, 0), new Vec3(0, 1, 0), to);
		Stands.sound(level(p), p.position().add(0, 1, 0), StandSounds.TUSK_ACT, 1.0f, 0.8f);
	}

	// ---------------------------------------------------------------- the awakening

	/** Tusk was just granted: is this the first time? Then the scene is on its way ({@link #tickAwakening}). */
	static boolean awakens(ServerPlayer p) {
		if (p.getAttachedOrElse(ModAttachments.TUSK_AWAKENING, 0) == 2) {
			return false;
		}
		p.setAttached(ModAttachments.TUSK_AWAKENING, 1);
		return true;
	}

	static void replayAwakening(ServerPlayer p) {
		if (Stands.summoned(p)) {
			Stands.dismiss(p);
		}
		p.setAttached(ModAttachments.TUSK_AWAKENING, 1);
	}

	/** Starts the scene once he is lying on the ground, and runs it. A logout in between plays it again. */
	public static void tickAwakening(ServerPlayer p, long now) {
		if (p.getAttachedOrElse(ModAttachments.TUSK_AWAKENING, 0) != 1) {
			return;
		}
		TuskLook l = look(p);
		if (Stands.state(p).tuskAct != 1) {
			p.setAttached(ModAttachments.TUSK_AWAKENING, 2); // raised by command first: too late for it
			return;
		}
		if (l.evolveAt() == 0L) {
			if (p.onGround() && crawls(p) && !TimeStop.active()) {
				stopAll(p);
				look(p, look(p).evolve(0, 1, now));
			}
			return;
		}
		long age = now - l.evolveAt();
		int held = p.isShiftKeyDown() ? SKIPPING.merge(p.getUUID(), 1, Integer::sum) : 0;
		if (held == 0) {
			SKIPPING.remove(p.getUUID());
		}
		boolean skip = held >= SKIP;
		if (!skip) {
			awakeningSounds(p, scene(age - 1), scene(age));
		}
		if ((skip || age >= AWAKEN_SHOW) && !Stands.summoned(p)) { // it is at his shoulder now (its "chumimi" is one of the pieces)
			StandState n = Stands.state(p).copy();
			n.summoned = true;
			n.animId = StandState.ANIM_NONE;
			n.animStart = now;
			Stands.save(p, n);
			Stands.reconcile(p);
		}
		if (skip || age < 0 || age >= AWAKEN) {
			SKIPPING.remove(p.getUUID());
			p.setAttached(ModAttachments.TUSK_AWAKENING, 2);
			look(p, look(p).evolve(0, 1, 0L));
			Stands.title(p, StandType.TUSK);
		}
	}

	/** Quiet little noises under the track: the skin, its hops, the nails. */
	private static void awakeningSounds(ServerPlayer p, float from, float to) {
		Vec3 at = p.position().add(0, 0.5, 0);
		for (int t = (int) Math.floor(from) + 1; t <= to; t++) {
			switch (t) {
				case 62, 76, 88, 98, 107 -> Stands.sound(level(p), at, net.minecraft.sounds.SoundEvents.TURTLE_EGG_CRACK, 0.35f, 0.6f + t * 0.002f); // the skin tears
				case 190 -> Stands.sound(level(p), at, net.minecraft.sounds.SoundEvents.ITEM_PICKUP, 0.25f, 0.7f); // pop
				case 250, 350, 486, 535 -> Stands.sound(level(p), at, StandSounds.TUSK_HOP, 0.15f, 0.96f + p.getRandom().nextFloat() * 0.08f); // off it goes
				case 206, 269, 288, 308, 372, 506, 557 -> Stands.sound(level(p), at, StandSounds.TUSK_BOUNCE, 0.16f, 0.96f + p.getRandom().nextFloat() * 0.08f); // and lands
				default -> {
				}
			}
			int toe = t - AWAKEN_FEET - AWAKEN_TOES, finger = t - AWAKEN_FINGERS - 4;
			if (toe >= 0 && toe < 40 && toe % 4 == 0 || finger >= 0 && finger < 30 && finger % 3 == 0) {
				Stands.sound(level(p), at, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, 0.35f, 1.2f + (toe < 40 ? toe : finger) * 0.015f); // one more nail
			}
		}
	}

	private static void tickEvolve(ServerPlayer p, long now) {
		tickAwakening(p, now);
		TuskLook l = look(p);
		if (l.evolveAt() == 0L) {
			return;
		}
		if (l.act() == 1) {
			p.fallDistance = 0f;
			return;
		}
		long age = now - l.evolveAt();
		int length = evolveTicks(l.act());
		if (age < 0 || age > length) {
			look(p, l.evolve(0, l.act(), 0L));
			return;
		}
		p.fallDistance = 0f;
		if (age == length / 2) {
			Stands.sound(level(p), p.position().add(0, 1, 0), StandSounds.TUSK_ACT, 1.0f, 1.2f);
			Stands.vfx(level(p), StandFxPayload.WORLD, p.position(), Vec3.ZERO, 1f);
			TuskMoves.fx(level(p), StandFxPayload.SPIRAL, p.position().add(0, 1, 0), p.getLookAngle(), l.act());
		}
		if (age == (l.act() == 4 ? 88 : length / 2)) { // Act 4: not over him getting up
			p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
					Component.translatable("message.projecthero.tusk.evolved_title", l.act()).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)));
			p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
					Component.translatable("message.projecthero.tusk.evolved_" + l.act()).withStyle(ChatFormatting.GOLD)));
			p.displayClientMessage(Component.translatable("message.projecthero.tusk.evolved", l.act()).withStyle(ChatFormatting.LIGHT_PURPLE), false);
		}
	}

	/** The admin command: Tusk is Act {@code act} now, up (with the scene) or down (at once), its XP set to match. */
	public static void setAct(ServerPlayer p, int act) {
		StandState n = Stands.state(p).copy();
		int was = n.tuskAct;
		n.tuskXp = xpFor(act);
		Stands.save(p, n);
		if (act > was) {
			evolve(p, act);
			return;
		}
		stopAll(p);
		n = Stands.state(p).copy();
		n.tuskAct = act;
		Stands.save(p, n);
		look(p, look(p).evolve(0, act, 0L));
	}

	/** Whatever he is in the middle of ends. */
	private static void stopAll(ServerPlayer p) {
		StarPlatinum.stopBarrage(p);
		StarPlatinum.forget(p.getUUID());
		X_DOWN.remove(p.getUUID());
		stopGlide(p);
		spillTea(p);
		TuskMoves.cancel(p);
	}

	/** A save from before round 3 keeps the Act it had earned (150 / 400 / 800 XP then) and gets at least that Act's new XP. */
	static void migrate(StandState n) {
		if (n.tuskVersion < VERSION) {
			int act = n.tuskXp >= 800 ? 4 : n.tuskXp >= 400 ? 3 : n.tuskXp >= 150 ? 2 : 1;
			n.tuskXp = Math.max(n.tuskXp, xpFor(act));
			n.tuskVersion = VERSION;
		}
		n.tuskAct = unlocked(n.tuskXp);
	}

	/** A Tusk hit that landed: XP = the damage (at least 1), +10 if it killed. */
	static void hitXp(ServerPlayer p, LivingEntity target, float damage) {
		gainXp(p, Math.max(1, Math.round(damage)) + (target.isAlive() ? 0 : KILL_XP));
	}

	// ---------------------------------------------------------------- hold X: Nail Glide

	private static void xReleased(ServerPlayer p) {
		Long down = X_DOWN.remove(p.getUUID());
		if (look(p).gliding()) {
			stopGlide(p);
		} else if (down != null && p.level().getGameTime() - down < GLIDE_HOLD && !busy(p)) {
			leap(p);
		}
	}

	/** On the ground, dry and on his own: he can ride his nails. */
	private static boolean canGlide(ServerPlayer p) {
		return p.isAlive() && !p.isPassenger() && !p.isInWater() && !p.isInLava() && !p.isFallFlying() && !p.getAbilities().flying && !rooted(p)
				&& !TimeStop.frozen(p);
	}

	/**
	 * Hold X (user: "add nail glide to the moveset"): the nails on his hands and feet spin against the ground and carry him where he
	 * looks, 15 blocks a second ({@link #GLIDE_SPEED}; his own client moves him, {@code TuskClient}). Other moves work meanwhile. Ends
	 * when X is let go, the Stamina runs out, or he leaves the ground for water, a saddle or the air.
	 */
	public static void startGlide(ServerPlayer p) {
		if (look(p).gliding() || !canGlide(p) || !StarPlatinum.begin(p, StandMove.NAIL_GLIDE, 1f)) {
			return;
		}
		look(p, look(p).body(true, Stands.state(p).tuskAct).glide(true));
		level(p).playSound(null, p.getX(), p.getY(), p.getZ(), StandSounds.TUSK_LEAP, SoundSource.PLAYERS, 0.5f, 1.4f);
	}

	static void stopGlide(ServerPlayer p) {
		if (!look(p).gliding()) {
			return;
		}
		look(p, look(p).glide(false));
		Stands.setCooldown(p, StandMove.NAIL_GLIDE, GLIDE_COOLDOWN);
	}

	private static void tickGlide(ServerPlayer p, long now) {
		Long down = X_DOWN.get(p.getUUID());
		if (down != null && now - down >= GLIDE_HOLD) {
			X_DOWN.remove(p.getUUID());
			startGlide(p);
		}
		boolean on = look(p).gliding();
		AttributeInstance step = p.getAttribute(Attributes.STEP_HEIGHT);
		if (step != null) {
			boolean has = step.getModifier(GLIDE_ID) != null;
			if (on && !has) {
				step.addTransientModifier(new AttributeModifier(GLIDE_ID, GLIDE_STEP, AttributeModifier.Operation.ADD_VALUE));
			} else if (!on && has) {
				step.removeModifier(GLIDE_ID);
			}
		}
		if (!on) {
			return;
		}
		StandState s = Stands.state(p);
		float left = s.stamina - (TimeStop.isCaster(p) ? 0f : GLIDE_COST[s.tuskAct] / 20f);
		if (left <= 0f || !canGlide(p)) {
			stopGlide(p);
			return;
		}
		StandState n = s.copy();
		n.stamina = left;
		Stands.save(p, n);
		if (now % 6 == 0 && p.onGround()) {
			level(p).playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.12f, 1.8f);
		}
	}

	// ---------------------------------------------------------------- X: Leap

	public static void leap(ServerPlayer p) {
		if (p.isPassenger() || !p.onGround() && !p.isInWater() || cooling(p, StandMove.TUSK_LEAP) || !Stands.spendStamina(p, LEAP_COST)) {
			return;
		}
		Vec3 look = p.getLookAngle();
		Vec3 flat = new Vec3(look.x, 0, look.z);
		flat = flat.lengthSqr() < 1.0e-4 ? StarPlatinum.forward(p) : flat.normalize();
		p.setDeltaMovement(flat.scale(LEAP_FORWARD).add(0, LEAP_UP, 0));
		p.hurtMarked = true;
		long now = p.level().getGameTime();
		StandState n = Stands.state(p).copy();
		n.abilityReadyAt.put(StandMove.TUSK_LEAP, now + LEAP_COOLDOWN);
		n.tuskLeapAt = now;
		Stands.save(p, n);
		level(p).playSound(null, p.getX(), p.getY(), p.getZ(), StandSounds.TUSK_LEAP, SoundSource.PLAYERS, 0.6f, 1.0f);
	}

	// ---------------------------------------------------------------- V: Slow Dancer, Shift+V: Herbal Tea

	/** V: whistle for Slow Dancer -- your horse comes to you (a new one if it's gone). */
	public static final String SLOW_DANCER_TAG = "projecthero_slow_dancer";

	/** Johnny's whistled horse (the tag, or the name it has had since v0.18.2 for older ones). */
	public static boolean isSlowDancer(Entity e) {
		if (!(e instanceof net.minecraft.world.entity.animal.horse.AbstractHorse)) {
			return false;
		}
		if (e.getTags().contains(SLOW_DANCER_TAG)) {
			return true;
		}
		Component name = e.getCustomName();
		return name != null && name.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
				&& t.getKey().equals("entity.projecthero.slow_dancer");
	}

	public static void slowDancer(ServerPlayer p) {
		if (p.getVehicle() instanceof AbstractHorse || cooling(p, StandMove.SLOW_DANCER)) {
			return;
		}
		ServerLevel level = level(p);
		StandState s = Stands.state(p);
		AbstractHorse horse = null;
		if (!s.horse.isEmpty()) {
			try {
				if (level.getEntity(UUID.fromString(s.horse)) instanceof AbstractHorse h && h.isAlive()) {
					horse = h;
				}
			} catch (IllegalArgumentException ignored) {
				// a bad id: a new horse
			}
		}
		Vec3 spot = p.position().add(StarPlatinum.forward(p).scale(-2.0));
		if (!level.noCollision(EntityType.HORSE.getDimensions().makeBoundingBox(spot))) {
			spot = p.position();
		}
		if (horse == null) {
			Horse h = EntityType.HORSE.create(level);
			if (h == null) {
				return;
			}
			h.setVariant(Variant.WHITE); // (user: "make slow dancer a white horse"); a new horse has no markings
			h.setTamed(true);
			h.setOwnerUUID(p.getUUID());
			h.equipSaddle(new ItemStack(Items.SADDLE), null);
			setBase(h, Attributes.MAX_HEALTH, 30.0);
			setBase(h, Attributes.MOVEMENT_SPEED, 0.3375);
			setBase(h, Attributes.JUMP_STRENGTH, 0.95);
			h.setHealth(h.getMaxHealth());
			h.setPersistenceRequired();
			h.setCustomName(Component.translatable("entity.projecthero.slow_dancer"));
			h.addTag(SLOW_DANCER_TAG);
			h.moveTo(spot.x, spot.y, spot.z, p.getYRot(), 0f);
			level.addFreshEntity(h);
			horse = h;
		} else {
			horse.teleportTo(spot.x, spot.y, spot.z);
		}
		whiten(horse);
		armour(p, horse);
		level.sendParticles(ParticleTypes.CLOUD, spot.x, spot.y + 0.5, spot.z, 12, 0.5, 0.4, 0.5, 0.02);
		StandState n = Stands.state(p).copy();
		n.horse = horse.getUUID().toString();
		n.abilityReadyAt.put(StandMove.SLOW_DANCER, level.getGameTime() + HORSE_COOLDOWN);
		Stands.save(p, n);
		level.playSound(null, p.getX(), p.getY() + 1, p.getZ(), StandSounds.TUSK_WHISTLE, SoundSource.PLAYERS, 1.0f, 1.0f);
	}

	/** Slow Dancers from before they were white. */
	private static void whiten(Entity e) {
		if (e instanceof Horse h && h.getVariant() != Variant.WHITE) {
			h.setVariant(Variant.WHITE);
		}
	}

	/**
	 * Diamond horse armour like Valkyrie's (user), also for Slow Dancers from before they had it. Armour the player put on stays.
	 * It can't be taken off and never drops ({@link PowerEquipmentLock#lockHorseArmour}).
	 */
	private static void armour(ServerPlayer p, AbstractHorse horse) {
		if (horse instanceof Horse && horse.getBodyArmorItem().isEmpty()) {
			horse.setBodyArmorItem(PowerEquipmentLock.lockHorseArmour(p, new ItemStack(Items.DIAMOND_HORSE_ARMOR)));
		}
	}

	private static void setBase(LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double v) {
		AttributeInstance i = e.getAttribute(a);
		if (i != null) {
			i.setBaseValue(v);
		}
	}

	/**
	 * Shift+V (user: "Herbal Tea"): he pulls out a cup of tea and drinks it. Two seconds with his hands full (no other Tusk moves;
	 * he can still crawl, ride and be hit), and only then {@link #finishTea}. Dying, changing dimension, logging out or losing the
	 * Stand first spills it: nothing is given, the Stamina is gone, but the cooldown is handed back ({@link #spillTea}).
	 */
	public static void herbalTea(ServerPlayer p) {
		if (teaUntil(p) != 0L || !StarPlatinum.begin(p, StandMove.HERBAL_TEA, TEA_COST)) {
			return;
		}
		long now = p.level().getGameTime();
		StandState n = Stands.state(p).copy();
		n.abilityReadyAt.put(StandMove.HERBAL_TEA, now + TEA_COOLDOWN);
		Stands.save(p, n);
		p.setAttached(ModAttachments.TUSK_TEA_UNTIL, now + TEA_DRINK);
		level(p).playSound(null, p.getX(), p.getY() + 0.5, p.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.6f, 1.3f);
	}

	private static void tickTea(ServerPlayer p, long now) {
		long until = teaUntil(p);
		if (until == 0L) {
			return;
		}
		long left = until - now;
		if (left <= 0L) {
			finishTea(p, now);
		} else if (left > TEA_DRINK) {
			spillTea(p); // a clock from another world
		} else if (left <= 24 && left % 6 == 0) {
			level(p).playSound(null, p.getX(), p.getY() + 0.5, p.getZ(), SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.5f,
					0.95f + p.getRandom().nextFloat() * 0.15f);
		}
	}

	/** The cup is empty: ten nails, two seconds of free ones, Regeneration III for seven seconds. */
	private static void finishTea(ServerPlayer p, long now) {
		p.setAttached(ModAttachments.TUSK_TEA_UNTIL, 0L);
		StandState n = Stands.state(p).copy();
		n.nails = NAILS;
		n.freeNailsUntil = now + TEA_FREE_NAILS;
		Stands.save(p, n);
		p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, TEA_REGEN, TEA_REGEN_AMPLIFIER));
		Stands.burst(p, false, 0.6f);
		level(p).playSound(null, p.getX(), p.getY() + 0.5, p.getZ(), SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 0.5f, 1.2f);
	}

	/** The drink was cut short: no benefit, but the tea can be brewed again at once. */
	static void spillTea(ServerPlayer p) {
		if (teaUntil(p) == 0L) {
			return;
		}
		p.setAttached(ModAttachments.TUSK_TEA_UNTIL, 0L);
		StandState n = Stands.state(p).copy();
		n.abilityReadyAt.remove(StandMove.HERBAL_TEA);
		Stands.save(p, n);
	}

	// ---------------------------------------------------------------- the body and the tick

	/** Sets (or clears) the crippled body: the synced flag and the speed modifiers. */
	static void body(ServerPlayer p, boolean tusk) {
		if (crippled(p) != tusk) {
			p.setAttached(ModAttachments.TUSK_CRIPPLED, tusk);
		}
		StandState st = Stands.state(p);
		look(p, tusk ? look(p).body(st.summoned, st.tuskAct) : TuskLook.NONE);
		AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed == null) {
			return;
		}
		boolean crawl = tusk && crawls(p);
		boolean run = crawl && p.isSprinting();
		toggle(speed, CRAWL_ID, crawl, CRAWL_SPEED);
		toggle(speed, RUN_ID, run, RUN_BONUS);
		// his horse: +50% while he rides it
		Entity v = p.getVehicle();
		UUID was = RIDDEN.get(p.getUUID());
		if (tusk && v instanceof AbstractHorse h) {
			if (was != null && !was.equals(h.getUUID())) {
				dropHorseBonus(p, was);
			}
			AttributeInstance hs = h.getAttribute(Attributes.MOVEMENT_SPEED);
			if (hs != null) {
				toggle(hs, HORSE_ID, true, HORSE_BONUS);
			}
			RIDDEN.put(p.getUUID(), h.getUUID());
		} else if (was != null) {
			dropHorseBonus(p, was);
			RIDDEN.remove(p.getUUID());
		}
	}

	private static void dropHorseBonus(ServerPlayer p, UUID horse) {
		if (level(p).getEntity(horse) instanceof LivingEntity h) {
			AttributeInstance hs = h.getAttribute(Attributes.MOVEMENT_SPEED);
			if (hs != null) {
				hs.removeModifier(HORSE_ID);
			}
		}
	}

	private static void toggle(AttributeInstance i, ResourceLocation id, boolean want, double amount) {
		boolean has = i.getModifier(id) != null;
		if (want && !has) {
			i.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		} else if (!want && has) {
			i.removeModifier(id);
		}
	}

	/** Revoke / swap: the body back to normal. */
	static void clear(ServerPlayer p) {
		spillTea(p);
		stopGlide(p);
		body(p, false);
		AttributeInstance step = p.getAttribute(Attributes.STEP_HEIGHT);
		if (step != null) {
			step.removeModifier(GLIDE_ID);
		}
		forget(p.getUUID());
	}

	/**
	 * The server never turns a player's body with their steps (only clients do), so a crawler's legs would lie somewhere else for an
	 * arrow than on screen: the same easing as {@code LivingEntity.tick}, from how far he really moved.
	 */
	private static void turnBody(ServerPlayer p) {
		Vec3 now = p.position(), was = LAST_POS.put(p.getUUID(), now);
		if (was == null || !crawls(p)) {
			return;
		}
		double dx = now.x - was.x, dz = now.z - was.z;
		float to = p.yBodyRot;
		if (dx * dx + dz * dz > 0.0025) {
			to = (float) (net.minecraft.util.Mth.atan2(dz, dx) * net.minecraft.util.Mth.RAD_TO_DEG) - 90f;
			if (Math.abs(net.minecraft.util.Mth.wrapDegrees(p.getYRot() - to)) > 95f) {
				to -= 180f; // crawling backwards
			}
		}
		float body = p.yBodyRot + net.minecraft.util.Mth.wrapDegrees(to - p.yBodyRot) * 0.3f;
		float off = net.minecraft.util.Mth.wrapDegrees(p.getYRot() - body);
		p.setYBodyRot(Math.abs(off) > 50f ? body + off - Math.signum(off) * 50f : body);
	}

	/** Death, logout, another dimension, the Stand put away: the hand drops, the glide and the moves stop. */
	public static void clearTransient(ServerPlayer p) {
		spillTea(p);
		stopGlide(p);
		TuskLook l = look(p);
		if (l != TuskLook.NONE) {
			TuskMoves.cancel(p);
			look(p, look(p).evolve(0, l.act(), 0L));
		}
	}

	/** The Stand was put away (H): what needs it stops. */
	static void dismissed(ServerPlayer p) {
		stopGlide(p);
		TuskMoves.cancel(p);
	}

	static void tick(ServerPlayer p) {
		long now = p.level().getGameTime();
		body(p, true);
		turnBody(p);
		tickTea(p, now);
		tickEvolve(p, now);
		tickGlide(p, now);
		StarPlatinum.tickR(p, now);
		StandState s = Stands.state(p);
		if (s.tuskLeapAt != 0L) {
			if (now - s.tuskLeapAt < 60 && !p.onGround()) {
				p.fallDistance = 0f;
			} else if (now - s.tuskLeapAt >= 5 && p.onGround()) {
				StandState n = s.copy();
				n.tuskLeapAt = 0L;
				Stands.save(p, n);
				s = n;
			}
		}
		if (s.nails < NAILS && now >= s.nailAt) {
			StandState n = s.copy();
			n.nails = Math.min(NAILS, n.nails + 1);
			n.nailAt = now + NAIL_REGROW;
			Stands.save(p, n);
		}
		if (now % 40 == 0 && !s.horse.isEmpty()) {
			try {
				whiten(level(p).getEntity(UUID.fromString(s.horse)));
			} catch (IllegalArgumentException ignored) {
				// a bad id
			}
		}
		TuskMoves.tick(p, now);
	}
}
