package com.projecthero.mod.saiyan;

import com.projecthero.mod.saiyan.data.SaiyanState;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.7 Vegeta path: Ultra Ego's rule (user: "every hit he takes raises his damage, stacking, capped, decaying when he stops being
 * hit"; "he never auto-dodges"). Each blow from a creature or its projectile (not falls, fire, poison, the void) while in Ultra Ego adds a
 * stack, at most one every {@link #GAP} ticks, up to {@link #MAX}. Each stack is {@link #PER_STACK} more Power % ({@link Saiyan#power}, so
 * every move and punch hits harder by it). {@link #HOLD} ticks without a blow and they fall off one every {@link #DECAY} ticks; leaving the
 * form drops them all. The count and the last blow's time live in {@link SaiyanState#progress} (synced, so the HUD shows them).
 */
public final class SaiyanUltraEgo {
	/** Progress keys: the stacks now, the game time of the last stack-giving blow (or decay step). */
	public static final String STACKS = "ego", LAST = "egot";
	public static final int MAX = 10;
	/** v0.18.7 (user: "a maximum of a 50% increase"): +5% Power a stack, +50% at {@link #MAX} (was +3%, +30%). */
	public static final float PER_STACK = 0.05f;
	/**
	 * v0.18.7 (user: "shrug off 70% of damage without stacks and 90% of damage with max stacks"): the share of a hit Ultra Ego shrugs off
	 * is {@link SaiyanForm#ULTRA_EGO}'s 0.70 plus {@link #TOUGH_PER_STACK} a stack, never past {@link #TOUGH_MAX}.
	 */
	public static final float TOUGH_PER_STACK = 0.02f, TOUGH_MAX = 0.90f;
	/** Ticks between two stack-giving blows, ticks before they start to fall, ticks per stack lost. */
	public static final int GAP = 5, HOLD = 80, DECAY = 20;
	/** Ultra Ego Burst (hold Z): the stacks it gives. */
	public static final int BURST_STACKS = 3;

	private SaiyanUltraEgo() {
	}

	/** Stacks now (0 outside Ultra Ego). Client-safe. */
	public static int stacks(Player p) {
		SaiyanState s = Saiyan.peek(p);
		return s == null || s.form != SaiyanForm.ULTRA_EGO ? 0 : (int) Math.max(0L, Math.min(MAX, s.get(STACKS)));
	}

	/** The extra Power % the stacks give. Client-safe. */
	public static float bonus(Player p) {
		return stacks(p) * PER_STACK;
	}

	/** The share of each hit shrugged off in Ultra Ego now: 70% bare, +2% a stack, 90% at 10 ({@code SaiyanDamage.toughen}). Client-safe. */
	public static float tough(Player p) {
		return Math.min(TOUGH_MAX, SaiyanForm.ULTRA_EGO.tough + stacks(p) * TOUGH_PER_STACK);
	}

	/** How the menus write Ultra Ego's toughness: "70-90". */
	public static String toughRange() {
		return Math.round(SaiyanForm.ULTRA_EGO.tough * 100f) + "-" + Math.round(TOUGH_MAX * 100f);
	}

	/**
	 * v0.18.7 (user: "give it exhaustion aswell so that it works similar to ultra instinct exhaustion ... make it last as long as ultra
	 * instinct"): the Exhaustion meter fills the whole time he is in Ultra Ego, in as long as Mastered UI's full Ki bar lasts (it fills the bar
	 * on entry and drains {@link SaiyanForm#MASTERED_UI}'s 2.25 a second: 44.4 s at 100 Ki, 88.9 s at 200). Full, he drops to Base,
	 * Exhausted, and the staged recovery ({@code SaiyanForms.recover}). Read off the form's start time, so it needs no saving. Client-safe.
	 */
	public static int strain(Player p) {
		SaiyanState s = Saiyan.peek(p);
		if (s == null || s.form != SaiyanForm.ULTRA_EGO || s.formSince == 0L) {
			return 0;
		}
		return (int) Math.max(0L, Math.min(strainMax(p), p.level().getGameTime() - s.formSince));
	}

	/** Ticks the meter takes to fill: the max Ki bar over Mastered UI's drain. Client-safe. */
	public static int strainMax(Player p) {
		return Math.max(20, Math.round(Saiyan.kiMax(p) / SaiyanForm.MASTERED_UI.drain * 20f));
	}

	/** A landed blow on a Saiyan ({@code SaiyanDamage.afterDamage}). */
	static void hit(ServerPlayer p, DamageSource source) {
		if (Saiyan.form(p) != SaiyanForm.ULTRA_EGO || source.getEntity() == null || source.getEntity() == p) {
			return;
		}
		SaiyanState s = Saiyan.state(p);
		long now = p.level().getGameTime();
		long last = s.get(LAST);
		if (s.get(STACKS) > 0 && now - last < GAP && now >= last) {
			return;
		}
		add(p, 1);
	}

	/** Adds {@code n} stacks (capped) and restarts the hold. */
	public static void add(ServerPlayer p, int n) {
		if (Saiyan.form(p) != SaiyanForm.ULTRA_EGO || n <= 0) {
			return;
		}
		SaiyanState c = Saiyan.state(p).copy();
		c.progress.put(STACKS, Math.min((long) MAX, c.get(STACKS) + n));
		c.progress.put(LAST, p.level().getGameTime());
		Saiyan.save(p, c);
	}

	/** Every tick: the decay, and nothing left over outside the form. */
	public static void tick(ServerPlayer p) {
		SaiyanState s = Saiyan.state(p);
		if (s.form == SaiyanForm.ULTRA_EGO && !p.getAbilities().instabuild && strain(p) >= strainMax(p)) {
			com.projecthero.mod.saiyan.SaiyanForms.recover(p, SaiyanForm.ULTRA_EGO); // v0.18.7: the meter is full
			s = Saiyan.state(p);
		}
		long stacks = s.get(STACKS);
		if (stacks <= 0L) {
			return;
		}
		if (s.form != SaiyanForm.ULTRA_EGO) {
			clear(p);
			return;
		}
		long now = p.level().getGameTime();
		long last = s.get(LAST);
		if (now < last) {
			last = now; // the clock went back (a new world): start the hold again
		}
		if (now - last >= HOLD) {
			SaiyanState c = s.copy();
			c.progress.put(STACKS, stacks - 1);
			c.progress.put(LAST, now - HOLD + DECAY); // the next one falls DECAY ticks from now
			if (stacks - 1 <= 0L) {
				c.progress.remove(STACKS);
				c.progress.remove(LAST);
			}
			Saiyan.save(p, c);
		}
	}

	/** Every stack gone (leaving the form, a path change, death). */
	public static void clear(ServerPlayer p) {
		SaiyanState s = Saiyan.state(p);
		if (!s.has(STACKS) && !s.has(LAST)) {
			return;
		}
		SaiyanState c = s.copy();
		c.progress.remove(STACKS);
		c.progress.remove(LAST);
		Saiyan.save(p, c);
	}
}
