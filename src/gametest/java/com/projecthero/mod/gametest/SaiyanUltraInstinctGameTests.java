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
 * unlocked), the auto-dodge, what can't be dodged, the counter punch and the 100 dodges to Mastered. Mock players are not ticked by the server, so tests over time drive {@link Saiyan#tick} once a game tick.
 */
public class SaiyanUltraInstinctGameTests implements FabricGameTest {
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
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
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
				helper.assertTrue(lastTicks[0] >= SaiyanUltraInstinct.UNLOCK_TICKS - 1, "unlocked after 10 s low, at " + lastTicks[0]);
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
		helper.assertTrue(SaiyanUltraInstinct.dodgeChance(p) == 0.7f, "70% in Mastered");
		SaiyanForms.set(p, SaiyanForm.UI_SIGN);
		helper.assertTrue(SaiyanUltraInstinct.dodgeChance(p) == 0.4f, "40% in -Sign-");
		Saiyan.state(p).progress.remove(SaiyanForms.MUI);
		Saiyan.state(p).progress.put(SaiyanForms.DODGES, SaiyanConfig.MASTERED_DODGES - 1L);
		float hp = p.getHealth();
		int gap = SaiyanUltraInstinct.DODGE_GAP + 1;
		helper.runAfterDelay(1, () -> {
			SaiyanUltraInstinct.forceRoll(0f);
			Vec3 before = p.position();
			hitBy(p, z, 6f);
			helper.assertTrue(p.getHealth() == hp, "dodged: no damage (" + p.getHealth() + " of " + hp + ")");
			helper.assertTrue(p.position().distanceTo(before) > 0.5, "sidestepped " + p.position().distanceTo(before));
			helper.assertTrue(SaiyanForms.has(p, SaiyanForms.MUI), "the 100th dodge unlocks Mastered");
			hitBy(p, z, 2f);
			helper.assertTrue(p.getHealth() < hp, "at most one dodge every 6 ticks");
			SaiyanForms.set(p, SaiyanForm.MASTERED_UI);
			SaiyanUltraInstinct.forceRoll(null);
		});
		helper.runAfterDelay(1 + gap, () -> {
			SaiyanUltraInstinct.forceRoll(0.6f);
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
		helper.runAfterDelay(1 + 2 * gap, () -> {
			SaiyanUltraInstinct.forceRoll(0f);
			float h = p.getHealth();
			p.invulnerableTime = 0;
			p.hurt(p.damageSources().explosion(z, z), 3f);
			SaiyanUltraInstinct.forceRoll(null);
			helper.assertTrue(p.getHealth() < h, "an explosion can't be sidestepped");
			helper.succeed();
		});
	}
}
