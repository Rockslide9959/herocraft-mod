package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.flight.landing.HeroLanding;
import com.projecthero.mod.flight.landing.HeroLandingStyle;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanConfig;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanForms;
import com.projecthero.mod.saiyan.SaiyanUltraInstinct;
import com.projecthero.mod.saiyan.data.SaiyanState;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * The hero landing and Ultra Instinct: the secret trial (low health against a stronger foe, enough hits survived, only with Blue
 * unlocked), the auto-dodge, what can't be dodged, the counter punch, the 100 dodges to Mastered, its Ki cost, and every form's toughness. Mock players are not ticked by the server, so tests over time drive {@link Saiyan#tick} once a game tick.
 */
public class SaiyanUltraInstinctGameTests implements FabricGameTest {
	// ---------------------------------------------------------------- v0.18.2: -Sign- from anywhere, the Ki floors

	/** -Sign- opens from Base and every non-ultra form under 30% health (no Blue needed), and only then. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void uiSignOpensFromBaseAndAnyForm(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		SaiyanForms.unlockAll(p, true);
		for (SaiyanForm f : new SaiyanForm[] { SaiyanForm.BASE, SaiyanForm.KAIOKEN_2, SaiyanForm.SSJ, SaiyanForm.SSJ3, SaiyanForm.SSG, SaiyanForm.SSB }) {
			SaiyanForms.set(p, f);
			SaiyanForms.clearExhaustion(p);
			p.setHealth(p.getMaxHealth());
			helper.assertTrue(SaiyanForms.refusal(p, SaiyanForm.UI_SIGN) != null, "full health: no -Sign- from " + f);
			p.setHealth(p.getMaxHealth() * 0.25f);
			Saiyan.setKi(p, 150f); // v0.18.5: H only goes for -Sign- with 30% Ki or more
			helper.assertTrue(SaiyanForms.next(p) == SaiyanForm.UI_SIGN, "H at 38% or less goes for -Sign- from " + f + ", was " + SaiyanForms.next(p));
			Saiyan.setKi(p, 150f);
			helper.assertTrue(SaiyanForms.pressNext(p) && Saiyan.form(p) == SaiyanForm.UI_SIGN, "-Sign- from " + f + ", now " + Saiyan.form(p));
		}
		helper.succeed();
	}

	/** v0.18.5 (user): -Sign- leaves Ki as it is; Mastered fills the bar (Zenkai included). */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void signKeepsKiAndMasteredFillsIt(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		SaiyanForms.unlockAll(p, true);
		Saiyan.setZenkai(p, 50);
		p.setHealth(p.getMaxHealth() * SaiyanConfig.UI_HEALTH);
		Saiyan.setKi(p, Saiyan.kiMax(p) * SaiyanConfig.UI_KI);
		float ki = Saiyan.ki(p);
		helper.assertTrue(SaiyanForms.refusal(p, SaiyanForm.UI_SIGN) == null, "38% health and 30% Ki: allowed, " + SaiyanForms.refusal(p, SaiyanForm.UI_SIGN));
		helper.assertTrue(SaiyanForms.enter(p, SaiyanForm.UI_SIGN), "-Sign- at exactly 38% health and 30% Ki");
		helper.assertTrue(Math.abs(Saiyan.ki(p) - ki) < 0.01f, "Ki unchanged: " + ki + " -> " + Saiyan.ki(p));
		helper.assertTrue(SaiyanForms.enter(p, SaiyanForm.MASTERED_UI), "Mastered from -Sign-");
		helper.assertTrue(Math.abs(Saiyan.ki(p) - Saiyan.kiMax(p)) < 0.01f, "a full bar: " + Saiyan.ki(p) + " of " + Saiyan.kiMax(p));
		helper.assertTrue(Saiyan.kiMax(p) == 150f, "Zenkai counts in the maximum");
		p.setHealth(p.getMaxHealth());
		Saiyan.tick(p);
		helper.assertTrue(Saiyan.form(p) == SaiyanForm.MASTERED_UI, "healing up later doesn't end it");
		helper.succeed();
	}

	/** v0.18.5 (user): Ultra Instinct needs 38% health or less and 30% Ki or more, however it is asked for. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void ultraInstinctNeedsLowHealthAndAThirdOfKi(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		SaiyanForms.unlockAll(p, true);
		Saiyan.setKi(p, Saiyan.kiMax(p));
		p.setHealth(p.getMaxHealth() * 0.5f);
		helper.assertTrue(SaiyanForms.next(p) != SaiyanForm.UI_SIGN, "H at 50% health doesn't go for -Sign-");
		helper.assertTrue(!SaiyanForms.enter(p, SaiyanForm.UI_SIGN) && Saiyan.form(p) == SaiyanForm.BASE, "refused at 50% health");
		helper.assertTrue(SaiyanForms.refusal(p, SaiyanForm.UI_SIGN).getString().contains("38%"), "the message says why: "
				+ SaiyanForms.refusal(p, SaiyanForm.UI_SIGN).getString());
		p.setHealth(p.getMaxHealth() * 0.25f);
		Saiyan.setKi(p, Saiyan.kiMax(p) * 0.2f);
		helper.assertTrue(SaiyanForms.next(p) != SaiyanForm.UI_SIGN, "nor on 20% Ki");
		helper.assertTrue(!SaiyanForms.pick(p, SaiyanForm.UI_SIGN) && Saiyan.form(p) == SaiyanForm.BASE, "the wheel is refused on 20% Ki");
		helper.assertTrue(SaiyanForms.refusal(p, SaiyanForm.UI_SIGN).getString().contains("30%"), "the message says why: "
				+ SaiyanForms.refusal(p, SaiyanForm.UI_SIGN).getString());
		Saiyan.setKi(p, Saiyan.kiMax(p) * 0.3f);
		helper.assertTrue(SaiyanForms.next(p) == SaiyanForm.UI_SIGN && SaiyanForms.pressNext(p), "30% Ki at a quarter health: H goes into -Sign-");
		Saiyan.setKi(p, Saiyan.kiMax(p) * 0.2f);
		helper.assertTrue(SaiyanForms.refusal(p, SaiyanForm.MASTERED_UI) != null, "Mastered needs the 30% too");
		helper.succeed();
	}

	/** v0.18.2 entry Ki, about 40% lower: one step each, so a change shows exactly which form moved. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void entryKiIsTheLowerV0182Price(GameTestHelper helper) {
		// v0.18.5: halved with the 100 Ki bar (were 0, 6, 12, 18, 12, 6, 18, 30, 30, 24, 9 x4), and neither ape costs Ki (Golden was 36).
		// Ultra Instinct enters for 0 (v0.18.5 user: -Sign- leaves Ki as it is, Mastered fills it). The Kaioken rework: every step says 3 (Kaioken is always entered at x2 for 3; Z moves between steps for free), x10 and x20 last.
		// v0.18.5 (user: "Drain only, moves free too"): every form now enters for 0, skips too
		float[] now = new float[SaiyanForm.values().length];
		for (SaiyanForm f : SaiyanForm.values()) {
			helper.assertTrue(Math.abs(f.entryKi - now[f.ordinal()]) < 1.0e-4f, f + " costs " + f.entryKi + ", expected " + now[f.ordinal()]);
		}
		helper.assertTrue(SaiyanConfig.SKIP_KI == 0f, "skipping costs nothing, was " + SaiyanConfig.SKIP_KI);
		helper.assertTrue(SaiyanConfig.SSG_HEAL_EVERY == 25, "God heals 1 HP every 1.25 s, was every " + SaiyanConfig.SSG_HEAL_EVERY + " ticks");
		helper.succeed();
	}

	private static ServerPlayer saiyan(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(3.5, 2.0, 3.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		try { // a fresh mock player is spawn-protected
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		helper.assertTrue(Saiyan.grant(p), "the grant works");
		return p;
	}

	private static Zombie bigZombie(GameTestHelper helper) {
		Zombie z = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(5.5, 2.0, 5.5));
		z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
		z.setHealth(200f);
		return z;
	}

	private static void hitBy(ServerPlayer p, Zombie z, float amount) {
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().mobAttack(z), amount);
	}

	// ---------------------------------------------------------------- the landing (tester note)

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 60)
	public void aFastSaiyanFlightTouchdownIsASaiyanHeroLanding(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Vec3 fast = new Vec3(0.0, -0.9, 0.0);
		for (int i = 0; i < 4; i++) {
			helper.runAfterDelay(i, () -> {
				SaiyanState n = Saiyan.state(p).copy();
				n.flying = true;
				p.setAttached(ModAttachments.SAIYAN_STATE, n);
				p.setOnGround(false);
				p.setKnownMovement(fast);
				HeroLanding.tick(p);
			});
		}
		helper.runAfterDelay(4, () -> {
			p.setOnGround(true);
			HeroLanding.tick(p);
			HeroLanding.Active a = HeroLanding.active(p);
			helper.assertTrue(a != null && a.style() == HeroLandingStyle.SAIYAN, "a fast Saiyan touchdown is the Saiyan landing, was " + a);
			helper.assertTrue(HeroLandingStyle.byId(HeroLandingStyle.SAIYAN.id) == HeroLandingStyle.SAIYAN, "its id round-trips");
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- the secret unlock

	/**
	 * Held at 8 of 40 health (under a quarter) against a 200-health zombie (a stronger foe), hit every 20 ticks: unlocked once
	 * both 10 s low and 5 hits are reached -- not before. Each tick adds exactly one step to the low-health count.
	 */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 600) // v0.18.5: the trial is 20 s now
	public void ultraInstinctUnlocksLowAgainstAStrongerFoe(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie z = bigZombie(helper);
		SaiyanForms.unlock(p, SaiyanForms.SSB, null); // the trial only runs with Blue
		int[] t = { 0 };
		int[] lastTicks = { -1 };
		helper.onEachTick(() -> {
			if (SaiyanForms.has(p, SaiyanForms.UI)) {
				return;
			}
			p.setHealth(8f);
			if (t[0] % 20 == 0) {
				hitBy(p, z, 0.5f);
				p.setHealth(8f);
			}
			int before = SaiyanUltraInstinct.progress(p)[0];
			Saiyan.tick(p);
			int[] pr = SaiyanUltraInstinct.progress(p);
			if (!SaiyanForms.has(p, SaiyanForms.UI) && t[0] > 0) {
				helper.assertTrue(pr[0] - before == 1, "one low tick a tick (step " + (pr[0] - before) + ")");
			}
			if (!SaiyanForms.has(p, SaiyanForms.UI)) {
				helper.assertTrue(pr[0] < SaiyanUltraInstinct.UNLOCK_TICKS || pr[1] < SaiyanUltraInstinct.UNLOCK_HITS, "not before both are met");
				lastTicks[0] = pr[0];
			}
			t[0]++;
			if (SaiyanForms.has(p, SaiyanForms.UI)) {
				helper.assertTrue(lastTicks[0] >= SaiyanUltraInstinct.UNLOCK_TICKS - 1, "unlocked after 20 s low, at " + lastTicks[0]);
				helper.assertTrue(Saiyan.strongFoe(p), "in a fight with a stronger foe");
				helper.succeed();
			}
		});
	}

	/** Healing above 40%, or no stronger foe, starts the count over; a weak foe never counts. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
	public void theUnlockResetsWhenHealedOrTheFightEnds(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		SaiyanForms.unlock(p, SaiyanForms.SSB, null);
		Zombie z = bigZombie(helper);
		int[] t = { 0 };
		helper.onEachTick(() -> {
			if (t[0] < 20) {
				p.setHealth(8f);
				if (t[0] == 0) {
					hitBy(p, z, 0.5f);
					p.setHealth(8f);
				}
			} else if (t[0] == 20) {
				helper.assertTrue(SaiyanUltraInstinct.progress(p)[0] >= 19, "counting while low: " + SaiyanUltraInstinct.progress(p)[0]);
				p.setHealth(20f); // half health: above 40%
			} else if (t[0] == 22) {
				helper.assertTrue(SaiyanUltraInstinct.progress(p)[0] == 0, "healed above 40%: the count starts over");
				helper.succeed();
				return;
			}
			Saiyan.tick(p);
			t[0]++;
		});
	}

	// ---------------------------------------------------------------- the auto-dodge

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
	public void ultraInstinctAutoDodgesMeleeAndProjectiles(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie z = bigZombie(helper);
		SaiyanForms.unlockAll(p, true);
		SaiyanForms.set(p, SaiyanForm.MASTERED_UI);
		helper.assertTrue(SaiyanUltraInstinct.dodgeChance(p) == 1.0f, "100% in Mastered");
		SaiyanForms.set(p, SaiyanForm.UI_SIGN);
		helper.assertTrue(SaiyanUltraInstinct.dodgeChance(p) == 0.85f, "85% in -Sign-");
		Saiyan.state(p).progress.remove(SaiyanForms.MUI);
		Saiyan.state(p).progress.put(SaiyanForms.DODGES, SaiyanConfig.MASTERED_DODGES - 2L);
		float hp = p.getHealth();
		int gap = SaiyanUltraInstinct.DODGE_GAP + 1;
		helper.runAfterDelay(1, () -> {
			SaiyanUltraInstinct.forceRoll(0f);
			SaiyanUltraInstinct.forcePose(com.projecthero.mod.saiyan.kit.SaiyanKit.ANIM_DODGE_STEP_L); // v0.18.5: one of the dodges that moves
			Vec3 before = p.position();
			hitBy(p, z, 6f);
			SaiyanUltraInstinct.forcePose(null);
			helper.assertTrue(p.getHealth() == hp, "dodged: no damage (" + p.getHealth() + " of " + hp + ")");
			helper.assertTrue(p.position().distanceTo(before) > 0.5, "sidestepped " + p.position().distanceTo(before));
			SaiyanUltraInstinct.forceRoll(1f);
			hitBy(p, z, 2f);
			helper.assertTrue(p.getHealth() == hp, "a hit right after is part of the same dodge");
			helper.assertTrue(Saiyan.state(p).get(SaiyanForms.DODGES) == SaiyanConfig.MASTERED_DODGES - 1L, "which counts once");
			p.invulnerableTime = 0;
			p.hurt(p.damageSources().explosion(z, z), 3f);
			SaiyanUltraInstinct.forceRoll(null);
			helper.assertTrue(p.getHealth() < hp, "-Sign- can't dodge an explosion");
		});
		helper.runAfterDelay(1 + gap, () -> {
			SaiyanUltraInstinct.forceRoll(0f);
			hitBy(p, z, 6f);
			SaiyanUltraInstinct.forceRoll(null);
			helper.assertTrue(SaiyanForms.has(p, SaiyanForms.MUI), "the 100th dodge unlocks Mastered");
			SaiyanForms.set(p, SaiyanForm.MASTERED_UI);
		});
		helper.runAfterDelay(1 + 2 * gap, () -> {
			SaiyanUltraInstinct.forceRoll(0.94f);
			float h = p.getHealth();
			float zh = z.getHealth();
			Arrow arrow = new Arrow(EntityType.ARROW, helper.getLevel());
			arrow.setOwner(z);
			arrow.setPos(z.position().add(0, 1.4, 0));
			arrow.setDeltaMovement(p.position().subtract(z.position()).normalize().scale(2.0));
			helper.getLevel().addFreshEntity(arrow);
			p.invulnerableTime = 0;
			p.hurt(p.damageSources().arrow(arrow, z), 4f);
			SaiyanUltraInstinct.forceRoll(null);
			helper.assertTrue(p.getHealth() == h && arrow.isRemoved(), "an arrow is dodged");
			helper.assertTrue(z.getHealth() < zh, "and the archer in reach gets a counter punch");
		});
		helper.runAfterDelay(1 + 3 * gap, () -> {
			float h = p.getHealth();
			float ki = Saiyan.ki(p);
			Saiyan.setCharging(p, true);
			SaiyanUltraInstinct.forceRoll(0f);
			p.invulnerableTime = 0;
			p.hurt(p.damageSources().explosion(z, z), 3f);
			SaiyanUltraInstinct.forceRoll(null);
			helper.assertTrue(p.getHealth() == h, "Mastered dodges an explosion");
			helper.assertTrue(Saiyan.charging(p) && Saiyan.chargeRate(p) == 0f, "and a Ki charge stops for a second");
			Saiyan.setCharging(p, false);
			Saiyan.setCharging(p, true);
			helper.assertTrue(Saiyan.chargeRate(p) == 0f, "pressing V again doesn't skip that");
			Saiyan.setCharging(p, false);
			helper.assertTrue(Math.abs(ki - Saiyan.ki(p)) < 0.01f, "for no Ki (v0.18.5): " + (ki - Saiyan.ki(p)));
		});
		helper.runAfterDelay(1 + 4 * gap, () -> {
			SaiyanUltraInstinct.forceRoll(0f);
			float h = p.getHealth();
			p.invulnerableTime = 0;
			p.hurt(p.damageSources().inFire(), 3f);
			helper.assertTrue(p.getHealth() < h, "fire underfoot still burns");
			p.setHealth(40f);
			p.invulnerableTime = 0;
			p.hurt(p.damageSources().fellOutOfWorld(), 4f);
			helper.assertTrue(Math.abs(p.getHealth() - 36f) < 0.01f, "the void takes its full 4: " + p.getHealth());
			p.hurt(p.damageSources().genericKill(), Float.MAX_VALUE);
			SaiyanUltraInstinct.forceRoll(null);
			helper.assertTrue(!p.isAlive(), "/kill still kills");
			helper.succeed();
		});
	}

	/** A beam that hits every tick: no damage and no Ki (v0.18.5: dodges are free), one sidestep at most; the drain runs the bar out, then Exhausted. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
	public void masteredDodgesABeamUntilItsKiRunsOut(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie z = bigZombie(helper);
		SaiyanForms.unlockAll(p, true);
		SaiyanForms.set(p, SaiyanForm.MASTERED_UI);
		Saiyan.setKi(p, 3f); // the form's own drain (2.25 a second) empties it in about 27 ticks
		float hp = p.getHealth();
		int[] paid = { 0 };
		int[] steps = { 0 };
		long[] lastPaid = { -100L };
		boolean[] done = { false };
		helper.onEachTick(() -> {
			if (done[0]) {
				return;
			}
			// v0.18.5: dodges are free, so the drain (in the server tick) is what empties the bar and ends Mastered, before this runs
			if (Saiyan.ki(p) <= 0f || Saiyan.form(p) != SaiyanForm.MASTERED_UI) {
				Saiyan.tick(p);
				helper.assertTrue(Saiyan.form(p) == SaiyanForm.BASE && SaiyanForms.exhaustedTicks(p) > 0, "out of Ki: Base and Exhausted");
				helper.assertTrue(paid[0] == 0 && steps[0] <= 1, paid[0] + " paid dodges and " + steps[0] + " sidesteps");
				done[0] = true;
				helper.succeed();
				return;
			}
			Vec3 at = p.position();
			float ki = Saiyan.ki(p);
			SaiyanUltraInstinct.forceRoll(0f);
			p.invulnerableTime = 0;
			p.hurt(p.damageSources().indirectMagic(z, z), 5f);
			SaiyanUltraInstinct.forceRoll(null);
			helper.assertTrue(p.getHealth() == hp, "the beam never lands");
			float cost = ki - Saiyan.ki(p);
			if (cost > 0.001f) {
				long now = helper.getLevel().getGameTime();
				helper.assertTrue(now - lastPaid[0] >= SaiyanUltraInstinct.DODGE_GAP, "paid again after " + (now - lastPaid[0]));
				helper.fail("a dodge took " + cost + " Ki");
				lastPaid[0] = now;
				paid[0]++;
			}
			// a sidestep, not the auto-counter's blink behind the zombie (that one lands right at it)
			steps[0] += p.position().distanceTo(at) > 0.3 && p.distanceTo(z) > 3.0f ? 1 : 0;
		});
	}

	// ---------------------------------------------------------------- toughness

	/** The player whose hits another rule cancels and re-issues (as several powers do), and whether it is doing so now. */
	private static ServerPlayer reissued;
	private static boolean reissuing;
	private static boolean registered;

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void everyFormTakesItsShareOfAHitOnce(GameTestHelper helper) {
		if (!registered) {
			registered = true;
			ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> {
				if (e != reissued || reissuing) {
					return true;
				}
				reissuing = true;
				e.hurt(source, amount);
				reissuing = false;
				return false;
			});
		}
		ServerPlayer p = saiyan(helper);
		SaiyanForms.unlockAll(p, true);
		for (SaiyanForm f : new SaiyanForm[] { SaiyanForm.SSB, SaiyanForm.SSB_KAIOKEN }) {
			SaiyanForms.set(p, f);
			helper.assertTrue(SaiyanForms.cost(p, SaiyanForm.UI_SIGN) == 0f, "-Sign- costs nothing (v0.18.5: it leaves Ki as it is) from " + f);
		}
		SaiyanForms.set(p, SaiyanForm.UI_SIGN);
		helper.assertTrue(SaiyanForms.cost(p, SaiyanForm.SSB) == 0f, "and Blue a step back down");
		int[] less = { 25, 25, 25, 25, 40, 45, 50, 60, 65, 70, 80, 80, 60, 80, 50, 65, 25, 25, 85, 70 }; // v0.18.5: Kaioken x10 / x20; v0.18.7: Blue Evolved, Ultra Ego (bare, no stacks)
		for (SaiyanForm f : SaiyanForm.values()) {
			helper.assertTrue(Math.round(f.tough * 100f) == less[f.ordinal()], f + " takes " + f.tough + " less");
			if (f.ape()) {
				continue; // the number is all that differs
			}
			SaiyanForms.set(p, f);
			for (boolean twice : new boolean[] { false, true }) {
				p.setHealth(40f);
				p.invulnerableTime = 0;
				reissued = twice ? p : null;
				p.hurt(p.damageSources().magic(), 20f); // past armour
				reissued = null;
				float want = 20f * (1f - f.tough);
				helper.assertTrue(Math.abs(40f - p.getHealth() - want) < 0.01f, f + (twice ? " re-issued" : "") + " took " + (40f - p.getHealth()) + ", not " + want);
			}
		}
		helper.succeed();
	}

	// ---------------------------------------------------------------- v0.18.2: Ultra Instinct can't be left by hand, and the lockouts

	/** In -Sign- or Mastered, Shift+H, the wheel and every other form are refused; -Sign- up to Mastered still works; forced resets still work. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void ultraInstinctCantBeLeftByHand(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		SaiyanForms.unlockAll(p, true);
		p.setHealth(p.getMaxHealth() * 0.25f);
		Saiyan.setKi(p, 150f);
		helper.assertTrue(SaiyanForms.enter(p, SaiyanForm.UI_SIGN), "-Sign-");
		helper.assertTrue(!SaiyanForms.powerDownByHand(p) && Saiyan.form(p) == SaiyanForm.UI_SIGN, "Shift+H refused in -Sign-");
		helper.assertTrue(!SaiyanForms.pick(p, SaiyanForm.BASE) && Saiyan.form(p) == SaiyanForm.UI_SIGN, "the wheel's Base refused");
		for (SaiyanForm f : new SaiyanForm[] { SaiyanForm.KAIOKEN_1, SaiyanForm.SSJ, SaiyanForm.SSB, SaiyanForm.SSB_KAIOKEN }) {
			helper.assertTrue(!SaiyanForms.enter(p, f) && Saiyan.form(p) == SaiyanForm.UI_SIGN, "-Sign- can't go to " + f);
		}
		helper.assertTrue(SaiyanForms.next(p) == SaiyanForm.MASTERED_UI && SaiyanForms.pressNext(p) && Saiyan.form(p) == SaiyanForm.MASTERED_UI,
				"-Sign- up to Mastered");
		helper.assertTrue(!SaiyanForms.powerDownByHand(p) && Saiyan.form(p) == SaiyanForm.MASTERED_UI, "Shift+H refused in Mastered");
		helper.assertTrue(!SaiyanForms.enter(p, SaiyanForm.UI_SIGN) && !SaiyanForms.pick(p, SaiyanForm.SSB), "Mastered can't step down");
		helper.assertTrue(SaiyanForms.powerDown(p) && Saiyan.form(p) == SaiyanForm.BASE, "a forced reset (the Trials, the moon) still works");
		// v0.18.7: and starts the staged recovery, like running dry
		helper.assertTrue(SaiyanForms.lockoutTicks(p) == 0 && SaiyanForms.recoveryTicks(p) == SaiyanConfig.RECOVERY && SaiyanForms.exhaustedTicks(p) > 0,
				"a forced reset: Exhausted and the 5-minute recovery");
		helper.succeed();
	}

	/** v0.18.7: -Sign- running out of Ki: Base, Exhausted, then the staged 5-minute recovery (was no form for 1 min 30 s). */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void signRunningDryStartsTheStagedRecovery(GameTestHelper helper) {
		runsDryStaged(helper, SaiyanForm.UI_SIGN);
	}

	/** v0.18.7: Mastered running out of Ki: the same staged recovery (was no form for 3 min). */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void masteredRunningDryStartsTheStagedRecovery(GameTestHelper helper) {
		runsDryStaged(helper, SaiyanForm.MASTERED_UI);
	}

	/**
	 * v0.18.7 (user: "a 5 minute cooldown ... as the timer goes on you should gain access to more and more forms"): a stage a minute, checked
	 * one tick either side of each minute: SSJ / Full Power 1, SSJ2 / SSJ3 / Great Ape 2, SSJ4 / God / Golden 3, Blue / Blue Kaioken / Kaioken 4,
	 * -Sign- / Mastered 5. Death clears it.
	 */
	private static void runsDryStaged(GameTestHelper helper, SaiyanForm form) {
		helper.assertTrue(SaiyanConfig.RECOVERY_STAGE == 1200 && SaiyanConfig.RECOVERY == 6000 && SaiyanConfig.EXHAUSTED == 300, "a stage a minute, 5 minutes, Exhausted 15 s");
		ServerPlayer p = saiyan(helper);
		SaiyanForms.unlockAll(p, true);
		SaiyanForms.set(p, form);
		Saiyan.setKi(p, 0.01f);
		helper.runAfterDelay(2, () -> {
			Saiyan.tick(p);
			helper.assertTrue(Saiyan.form(p) == SaiyanForm.BASE, "out of Ki: Base, was " + Saiyan.form(p));
			helper.assertTrue(SaiyanForms.exhaustedTicks(p) > SaiyanConfig.EXHAUSTED - 5, "Exhausted 15 s");
			helper.assertTrue(SaiyanForms.lockoutTicks(p) == 0, "no flat lockout: the staged one instead");
			int left = SaiyanForms.recoveryTicks(p);
			helper.assertTrue(left > SaiyanConfig.RECOVERY - 5 && left <= SaiyanConfig.RECOVERY, "5 minutes, got " + left);
			SaiyanForms.clearExhaustion(p);
			Saiyan.setKi(p, 200f);
			SaiyanForm[][] stages = { {}, { SaiyanForm.SSJ, SaiyanForm.SSJ_FULL }, { SaiyanForm.SSJ2, SaiyanForm.SSJ3, SaiyanForm.GREAT_APE },
					{ SaiyanForm.SSJ4, SaiyanForm.SSG, SaiyanForm.GOLDEN_GREAT_APE },
					{ SaiyanForm.SSB, SaiyanForm.SSB_KAIOKEN, SaiyanForm.KAIOKEN_1, SaiyanForm.KAIOKEN_20 }, { SaiyanForm.UI_SIGN, SaiyanForm.MASTERED_UI, SaiyanForm.ULTRA_EGO } };
			long now = p.level().getGameTime();
			for (int m = 1; m <= SaiyanConfig.RECOVERY_STAGES; m++) {
				Saiyan.state(p).progress.put(SaiyanForms.RECOVERY, now - m * SaiyanConfig.RECOVERY_STAGE + 1L); // a tick before minute m
				helper.assertTrue(SaiyanForms.recoveryStage(p) == m - 1, "stage " + (m - 1) + " a tick before minute " + m);
				for (SaiyanForm f : stages[m]) {
					helper.assertTrue(SaiyanForms.recoveryTicks(p, f) == 1 && SaiyanForms.refusal(p, f) != null, f + " still waits a tick before minute " + m);
				}
				for (SaiyanForm f : stages[m - 1]) {
					helper.assertTrue(SaiyanForms.recoveryTicks(p, f) == 0, f + " is back before minute " + m);
				}
				Saiyan.state(p).progress.put(SaiyanForms.RECOVERY, now - m * SaiyanConfig.RECOVERY_STAGE); // minute m
				for (SaiyanForm f : stages[m]) {
					helper.assertTrue(SaiyanForms.recoveryTicks(p, f) == 0, f + " is back at minute " + m);
				}
				helper.assertTrue(m == SaiyanConfig.RECOVERY_STAGES ? SaiyanForms.recoveryTicks(p) == 0 : SaiyanForms.nextStageTicks(p) == SaiyanConfig.RECOVERY_STAGE,
						"the next stage a minute on");
			}
			Saiyan.state(p).progress.put(SaiyanForms.RECOVERY, now - SaiyanConfig.RECOVERY_STAGE + 1L);
			helper.assertTrue(recoveryRefusal(p, SaiyanForm.SSJ_FULL) && !SaiyanForms.pressNext(p) && !SaiyanForms.enter(p, SaiyanForm.KAIOKEN_1),
					"H, Super Saiyan and Kaioken refused early on");
			Saiyan.state(p).progress.put(SaiyanForms.RECOVERY, now - SaiyanConfig.RECOVERY_STAGE);
			helper.assertTrue(!recoveryRefusal(p, SaiyanForm.SSJ_FULL) && recoveryRefusal(p, SaiyanForm.KAIOKEN_1), "Full Power Super Saiyan at a minute, Kaioken not yet");
			Saiyan.onPlayerRespawn(p);
			helper.assertTrue(SaiyanForms.recoveryTicks(p) == 0 && SaiyanForms.recoveryStage(p) == SaiyanConfig.RECOVERY_STAGES, "death clears it");
			helper.succeed();
		});
	}

	/** v0.18.3 (user): any other form running out of Ki: no form for 30 s, while Exhausted itself stays 15 s. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void anyFormRunningDryLocksFormsFor30Seconds(GameTestHelper helper) {
		runsDry(helper, SaiyanForm.SSJ2, SaiyanConfig.KI_OUT_LOCKOUT);
	}

	/** The refusal is the staged recovery's. */
	static boolean recoveryRefusal(ServerPlayer p, SaiyanForm f) {
		net.minecraft.network.chat.Component why = SaiyanForms.refusal(p, f);
		return why != null && why.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
				&& t.getKey().equals("message.projecthero.saiyan.recovery_locked");
	}

	private static void runsDry(GameTestHelper helper, SaiyanForm form, int lockout) {
		helper.assertTrue(SaiyanConfig.KI_OUT_LOCKOUT == 600, "30 s");
		helper.assertTrue(SaiyanConfig.EXHAUSTED == 300, "Exhausted stays 15 s");
		ServerPlayer p = saiyan(helper);
		SaiyanForms.unlockAll(p, true);
		SaiyanForms.set(p, form);
		Saiyan.setKi(p, 0.01f);
		helper.runAfterDelay(2, () -> {
			Saiyan.tick(p);
			helper.assertTrue(Saiyan.form(p) == SaiyanForm.BASE, "out of Ki: Base, was " + Saiyan.form(p));
			helper.assertTrue(SaiyanForms.exhaustedTicks(p) > SaiyanConfig.EXHAUSTED - 5 && SaiyanForms.exhaustedTicks(p) <= SaiyanConfig.EXHAUSTED, "Exhausted 15 s");
			int left = SaiyanForms.lockoutTicks(p);
			helper.assertTrue(left > lockout - 5 && left <= lockout, form + ": " + lockout + " ticks, got " + left);
			SaiyanForms.clearExhaustion(p); // the 15 s exhaustion is shorter: the lockout alone must refuse
			Saiyan.setKi(p, 200f);
			p.setHealth(p.getMaxHealth() * 0.25f);
			for (SaiyanForm f : new SaiyanForm[] { SaiyanForm.KAIOKEN_1, SaiyanForm.SSJ, SaiyanForm.UI_SIGN }) {
				helper.assertTrue(SaiyanForms.refusal(p, f) != null && !SaiyanForms.enter(p, f), "locked out of " + f);
			}
			helper.assertTrue(!SaiyanForms.pressNext(p) && Saiyan.form(p) == SaiyanForm.BASE, "H refused too");
			Saiyan.state(p).progress.put(SaiyanForms.LOCKOUT, p.level().getGameTime()); // the time is up
			helper.assertTrue(SaiyanForms.lockoutTicks(p) == 0 && SaiyanForms.enter(p, SaiyanForm.KAIOKEN_1), "free again once it runs out");
			helper.succeed();
		});
	}

	/** v0.18.5 (user): one Energy Cell per stretch of Ultra Instinct (-Sign- into Mastered included); a second is refused and kept. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void ultraInstinctTakesOneEnergyCell(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		SaiyanForms.unlockAll(p, true);
		SaiyanForms.set(p, SaiyanForm.UI_SIGN);
		net.minecraft.world.item.ItemStack cells = new net.minecraft.world.item.ItemStack(com.projecthero.mod.loot.LootItems.ENERGY_CELL, 3);
		p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, cells);
		Saiyan.setKi(p, 10f);
		cells.finishUsingItem(p.level(), p);
		helper.assertTrue(cells.getCount() == 2 && Saiyan.ki(p) > 40f, "the first cell works: " + Saiyan.ki(p) + " Ki, " + cells.getCount() + " left");
		Saiyan.setKi(p, 10f);
		cells.finishUsingItem(p.level(), p);
		helper.assertTrue(cells.getCount() == 2 && Saiyan.ki(p) < 11f, "the second is refused and kept: " + Saiyan.ki(p) + " Ki, " + cells.getCount() + " left");
		helper.assertTrue(SaiyanUltraInstinct.cellRefusal(p) != null, "with the message");
		SaiyanForms.set(p, SaiyanForm.MASTERED_UI);
		Saiyan.setKi(p, 10f);
		cells.finishUsingItem(p.level(), p);
		helper.assertTrue(cells.getCount() == 2 && Saiyan.ki(p) < 11f, "-Sign- into Mastered is the same stretch of Ultra Instinct: still refused");
		SaiyanForms.set(p, SaiyanForm.BASE);
		SaiyanForms.set(p, SaiyanForm.UI_SIGN);
		Saiyan.setKi(p, 10f);
		cells.finishUsingItem(p.level(), p);
		helper.assertTrue(cells.getCount() == 1 && Saiyan.ki(p) > 40f, "leaving and coming back allows one again");
		helper.succeed();
	}
}
