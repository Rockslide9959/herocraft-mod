package com.projecthero.mod.ironman.nanite;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManDamage;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.suit.EraFour;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Era IV: what a nanotech suit is made of ({@code docs/IRONMAN_ERA4_PLAN.md}).
 *
 * <p><b>The pool.</b> A suit's nanites ARE its integrity number ({@link IronManEnergy#integrity}), so saves, stamped pieces, the Suit
 * Platform and the pages carry them without a second system. Two things come on top:
 * <ul>
 *   <li><b>Borrowed</b> ({@link #borrow}): what is in a weapon or a shield right now. It still counts as the suit's, but the body has to do
 *       without it: every threshold looks at {@link #free}. {@link #giveBack} returns it, {@link #loseFrom} destroys part of it.</li>
 *   <li><b>Used</b> ({@link #use}): gone for good.</li>
 * </ul>
 * Borrowed amounts live here while they last (never saved: a log-out folds every weapon away) and are synced for the HUD and the look.
 *
 * <p><b>The shrug</b> (user: "S tier ... 80% damage shrug"): {@link #shrug} is the one place, called from {@code
 * LivingEntityIronManHullMixin} with the hit before armour and after everything. At least 80% of every hit is stopped, 60% with the limbs
 * bare, nothing when empty; armour and Resistance count when they do better. What was stopped costs nanites.
 *
 * <p><b>Empty</b> is not broken: the suit stays on as its chest unit and one repulsor hand, and regrows.
 */
public final class Nanites {
	/** Under this share the biggest weapons don't form. */
	public static final float LOW = 0.6f;
	/** Under this share arms and legs are bare. */
	public static final float BARE = 0.3f;

	public static final float SHRUG = 0.8f;
	public static final float SHRUG_BARE = 0.6f;

	/** Out of a fight a suit regrows from nothing in this many seconds; a platform needs {@link #PLATFORM_SECONDS}. */
	public static final float REGROW_SECONDS = 300f;
	public static final int PLATFORM_SECONDS = 120;

	/** 0 whole, 1 low, 2 bare limbs, 3 empty. */
	public static final int WHOLE = 0, THIN = 1, STRIPPED = 2, EMPTY = 3;

	private static final String BORROWED_KEY = "nn_borrowed";

	/** What one player's suit has formed: weapon id -> nanites in it. */
	private static final class Out {
		final String suit;
		final Map<String, Float> parts = new LinkedHashMap<>();
		int stage = -1;

		Out(String suit) {
			this.suit = suit;
		}

		float sum() {
			float n = 0f;
			for (float f : parts.values()) {
				n += f;
			}
			return n;
		}
	}

	private static final Map<UUID, Out> OUT = new HashMap<>();

	private Nanites() {
	}

	public static void clearSessionState() {
		OUT.clear();
	}

	public static void forget(UUID player) {
		OUT.remove(player);
	}

	// ------------------------------------------------------------------ reading (either side)

	/** Everything the suit has, 0..1, with what is borrowed. */
	public static float share(TonyStarkState s, String suitId) {
		float max = IronManEnergy.maxIntegrity(suitId);
		return s == null || max <= 0f ? 1f : clamp(s.suitIntegrity.getOrDefault(suitId, max) / max);
	}

	/** The part of the bar that is out in a weapon or a shield, 0..1. */
	public static float borrowedShare(TonyStarkState s, String suitId) {
		float max = IronManEnergy.maxIntegrity(suitId);
		return s == null || max <= 0f ? 0f : clamp(s.abilityReadyAt.getOrDefault(suitId + "/" + BORROWED_KEY, 0L) / max);
	}

	/** What the body has left, 0..1. */
	public static float freeShare(TonyStarkState s, String suitId) {
		return Math.max(0f, share(s, suitId) - borrowedShare(s, suitId));
	}

	public static int stage(float total, float free) {
		return total <= 0f ? EMPTY : free < BARE ? STRIPPED : free < LOW ? THIN : WHOLE;
	}

	/** How much of the suit is there; {@link #WHOLE} for a suit that isn't nanotech. */
	public static int stage(TonyStarkState s, String suitId) {
		return s == null || !EraFour.nano(suitId) ? WHOLE : stage(share(s, suitId), freeShare(s, suitId));
	}

	private static float clamp(float f) {
		return Math.max(0f, Math.min(1f, f));
	}

	// ------------------------------------------------------------------ server

	/** The worn nanotech suit's id, or null. */
	public static String worn(ServerPlayer p) {
		String id = IronManArmor.wornSuitId(p);
		return EraFour.nano(id) && IronManArmor.hasChestplate(p, id) ? id : null;
	}

	private static Out out(ServerPlayer p, String suit) {
		Out o = OUT.get(p.getUUID());
		if (o == null || !o.suit.equals(suit)) {
			OUT.put(p.getUUID(), o = new Out(suit));
		}
		return o;
	}

	public static float borrowed(ServerPlayer p) {
		Out o = OUT.get(p.getUUID());
		return o == null ? 0f : o.sum();
	}

	public static float borrowed(ServerPlayer p, String part) {
		Out o = OUT.get(p.getUUID());
		return o == null ? 0f : o.parts.getOrDefault(part, 0f);
	}

	/** What the body has and could still form something from. */
	public static float free(ServerPlayer p, String suit) {
		return Math.max(0f, IronManEnergy.integrity(p, suit) - borrowed(p));
	}

	public static int stage(ServerPlayer p, String suit) {
		float max = Math.max(1f, IronManEnergy.maxIntegrity(suit));
		return stage(IronManEnergy.integrity(p, suit) / max, free(p, suit) / max);
	}

	/** Worn and with nothing left. */
	public static boolean empty(ServerPlayer p, String suit) {
		return EraFour.nano(suit) && IronManEnergy.integrity(p, suit) <= 0f;
	}

	/**
	 * May something of {@code cost} nanites form (or be used up) now? Says why not. {@code big}: one of the suit's biggest weapons, which
	 * need {@link #LOW}.
	 */
	public static boolean can(ServerPlayer p, float cost, boolean big) {
		String suit = worn(p);
		if (suit == null) {
			return false;
		}
		float free = free(p, suit);
		if (big && free < LOW * IronManEnergy.maxIntegrity(suit)) {
			say(p, "too_big", Math.round(LOW * 100));
			return false;
		}
		if (free <= cost) {
			say(p, "too_few", Math.round(cost));
			return false;
		}
		return true;
	}

	/** Puts {@code amount} nanites into {@code part} (what was in it before comes back first). Check {@link #can} first. */
	public static void borrow(ServerPlayer p, String part, float amount) {
		String suit = worn(p);
		if (suit != null) {
			out(p, suit).parts.put(part, Math.min(amount, free(p, suit) + borrowed(p, part)));
			sync(p, suit);
		}
	}

	/** The weapon folds away: what is still in it is the body's again. */
	public static void giveBack(ServerPlayer p, String part) {
		Out o = OUT.get(p.getUUID());
		if (o != null && o.parts.remove(part) != null) {
			sync(p, o.suit);
		}
	}

	/** {@code amount} of what is in {@code part} is destroyed. */
	public static void loseFrom(ServerPlayer p, String part, float amount) {
		Out o = OUT.get(p.getUUID());
		Float in = o == null ? null : o.parts.get(part);
		if (in == null) {
			return;
		}
		float gone = Math.min(in, Math.max(0f, amount));
		o.parts.put(part, in - gone);
		take(p, o.suit, gone);
		sync(p, o.suit);
	}

	/** {@code amount} nanites are gone for good. */
	public static void use(ServerPlayer p, float amount) {
		String suit = worn(p);
		if (suit != null) {
			take(p, suit, amount);
		}
	}

	private static void take(ServerPlayer p, String suit, float amount) {
		if (amount > 0f) {
			IronManEnergy.setIntegrity(p, suit, Math.max(0f, IronManEnergy.integrity(p, suit) - amount));
		}
	}

	/** {@code amount} nanites back into the worn suit. Returns how many it had room for. */
	public static float add(ServerPlayer p, float amount) {
		String suit = worn(p);
		if (suit == null) {
			return 0f;
		}
		float cur = IronManEnergy.integrity(p, suit), next = Math.min(IronManEnergy.maxIntegrity(suit), cur + Math.max(0f, amount));
		if (next > cur) {
			IronManEnergy.setIntegrity(p, suit, next);
		}
		return next - cur;
	}

	/** Every weapon folds away. */
	public static void foldAll(ServerPlayer p) {
		Out o = OUT.get(p.getUUID());
		if (o != null && !o.parts.isEmpty()) {
			o.parts.clear();
			sync(p, o.suit);
		}
	}

	private static void sync(ServerPlayer p, String suit) {
		String k = suit + "/" + BORROWED_KEY;
		long now = (long) Math.ceil(borrowed(p) - 1.0e-3f);
		TonyStarkState s = TonyStark.state(p);
		if (s.abilityReadyAt.getOrDefault(k, 0L) == now) {
			return;
		}
		TonyStarkState c = s.copy();
		if (now <= 0L) {
			c.abilityReadyAt.remove(k);
		} else {
			c.abilityReadyAt.put(k, now);
		}
		p.setAttached(ModAttachments.TONY_STARK_STATE, c);
	}

	// ------------------------------------------------------------------ the shrug

	/** The least of a hit the suit stops at this stage; {@code cap}: a move that weakens it for a while (1 = none does). */
	public static float shrugShare(int stage, float cap) {
		return Math.min(cap, stage == EMPTY ? 0f : stage == STRIPPED ? SHRUG_BARE : SHRUG);
	}

	/**
	 * Would the worn nanotech suit stop its share of a hit like this right now? For enemies whose blows otherwise always do a least damage: they
	 * ask before the hit, because it can cost the last nanites. False when the suit is empty or not whole.
	 */
	public static boolean shrugs(ServerPlayer p, DamageSource source) {
		String suit = IronManDamage.absorbable(source) && TonyStark.hasPower(p) ? worn(p) : null;
		return suit != null && stage(p, suit) != EMPTY && IronManArmor.wearingFullSuit(p, suit);
	}

	/**
	 * A hit on the worn suit: {@code raw} before armour, {@code landed} after armour, Resistance and Protection. Returns what the wearer
	 * takes and wears the nanites. {@code landed} unchanged for anything that isn't a nanotech suit's business (falls, drowning, the void,
	 * {@code /kill}).
	 */
	public static float shrug(ServerPlayer p, DamageSource source, float raw, float landed) {
		if (raw <= 0f || landed < 0f || !IronManDamage.absorbable(source) || !TonyStark.hasPower(p)) {
			return landed;
		}
		String suit = worn(p);
		if (suit == null) {
			return landed;
		}
		IronManIntegrity.markCombat(p);
		int stage = stage(p, suit);
		if (stage == EMPTY || !IronManArmor.wearingFullSuit(p, suit)) {
			return landed;
		}
		raw = Math.max(raw, landed);
		float taken = Math.min(landed, raw * (1f - shrugShare(stage, com.projecthero.mod.ironman.ability.era1.EraFourCommon.shrugCap(p))));
		float gone = (raw - taken) / EraFour.def(suit).stoppedPerNanite();
		take(p, suit, gone);
		if (EraFour.ENDO_SYM.equals(suit)) {
			com.projecthero.mod.ironman.ability.era1.EraFourEndoSym.spilled(p, gone); // liquid metal: some of it crawls back
		}
		Vec3 c = p.position().add(0, 1.1, 0);
		p.serverLevel().sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, Math.min(10, 2 + (int) (raw / 8)), 0.25, 0.4, 0.25, 0.15);
		return taken;
	}

	// ------------------------------------------------------------------ every tick

	/** From {@code IronManSuitTicker} for the worn suit. */
	public static void tick(ServerPlayer p, String suit) {
		if (!EraFour.nano(suit)) {
			OUT.remove(p.getUUID());
			return;
		}
		Out o = OUT.get(p.getUUID());
		if (o != null && !o.suit.equals(suit)) {
			OUT.remove(p.getUUID());
		}
		if (borrowed(p) > IronManEnergy.integrity(p, suit)) { // the body gave its last and the weapons are taken for it
			com.projecthero.mod.ironman.ability.era1.EraFourCommon.collapse(p);
			foldAll(p);
		}
		sync(p, suit); // (a flag left over from a log-out)
		if (p.level().getGameTime() % 20L == 0L) {
			second(p, suit);
		}
		announce(p, suit);
	}

	/** One second: regrowing out of a fight, the prototype's waste in one. Public for the gametests. */
	public static void second(ServerPlayer p, String suit) {
		if (IronManIntegrity.outOfCombat(p)) {
			add(p, IronManEnergy.maxIntegrity(suit) / REGROW_SECONDS);
		} else {
			take(p, suit, EraFour.def(suit).leak());
		}
	}

	private static void announce(ServerPlayer p, String suit) {
		Out o = out(p, suit);
		int now = stage(p, suit), was = o.stage;
		if (now == was) {
			return;
		}
		o.stage = now;
		if (was < 0) {
			return;
		}
		if (now == EMPTY) {
			com.projecthero.mod.ironman.ability.era1.EraFourCommon.collapse(p);
			foldAll(p);
			IronManSounds.play(p, IronManSounds.POWER_FAIL, 1f, 0.8f);
			say(p, "empty");
		} else if (now > was && borrowed(p) <= 0f) { // (not for what a shield borrows for a moment)
			IronManSounds.play(p, IronManSounds.POWER_FAIL, 0.6f, now == STRIPPED ? 1.0f : 1.4f);
			say(p, now == STRIPPED ? "bare" : "low");
		} else if (was == EMPTY) {
			say(p, now == WHOLE ? "filled" : "regrowing"); // whole at once: a canister
		}
	}

	public static void say(ServerPlayer p, String key, Object... args) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.nanites." + key, args)
				.withStyle("regrowing".equals(key) || "filled".equals(key) ? ChatFormatting.AQUA : ChatFormatting.RED), true);
	}
}
