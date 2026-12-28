package com.projecthero.mod.gametest;

import com.projecthero.mod.hero.PowerGrants;
import com.projecthero.mod.incursion.IncursionConfig;
import com.projecthero.mod.incursion.IncursionItems;
import com.projecthero.mod.incursion.entity.HaazarethEntity;
import com.projecthero.mod.incursion.entity.HeliodorEntity;
import com.projecthero.mod.incursion.entity.IncursionDoomEntity;
import com.projecthero.mod.incursion.entity.Might;
import com.projecthero.mod.incursion.machines.Bots;
import com.projecthero.mod.viltrumite.ViltrumKind;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 (user, 2026-12-28): witches as strong as Thragg, a Doom that takes two, and Doombots at the machines. */
public class IncursionFightGameTests implements FabricGameTest {
	private static ServerPlayer player(GameTestHelper h, Vec3 at) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 v = h.absoluteVec(at);
		p.moveTo(v.x, v.y, v.z);
		return p;
	}

	private static HaazarethEntity witch(GameTestHelper h, Vec3 at) {
		HaazarethEntity w = IncursionItems.EMERALD.create(h.getLevel());
		w.setHome(h.absoluteVec(at), 0, 1);
		h.getLevel().addFreshEntity(w);
		return w;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theWitchesMatchThragg(GameTestHelper h) {
		IncursionConfig c = IncursionConfig.SPEC.fresh(), old = IncursionConfig.SPEC.fromJson("{\"configVersion\":1,\"heliodorHealth\":500,\"pairHealth\":400,\"doomHealth\":1200,\"castleDoomHealth\":2000,\"godHealth\":2400,\"restDays\":5}");
		h.assertTrue(c.heliodorHealth == ViltrumKind.THRAGG.health && c.pairHealth == ViltrumKind.THRAGG.health, "as much health as Thragg");
		h.assertTrue(c.doomHealth > 2 * ViltrumKind.THRAGG.health && c.castleDoomHealth == c.doomHealth, "Doom clearly more");
		h.assertTrue(old.heliodorHealth == c.heliodorHealth && old.pairHealth == c.pairHealth && old.doomHealth == c.doomHealth && old.castleDoomHealth == c.castleDoomHealth, "a file from before gets the new numbers");
		h.assertTrue(old.godHealth == c.godHealth && old.godDamage == c.godDamage && c.godHealth > 2 * ViltrumKind.THRAGG.health, "God Emperor Doom, who is hurt only while he is mortal");
		h.assertTrue(old.restDays == 5, "and keeps everything else");
		h.succeed();
	}

	/** What a witch's and Doom's big moves really take off each of them; printed for the table in the docs. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theyHurtTheStrongest(GameTestHelper h) {
		HaazarethEntity w = witch(h, new Vec3(2.5, 2, 2.5));
		w.setNoAi(true);
		IncursionDoomEntity d = IncursionDoomEntity.spawn(h.getLevel(), h.absoluteVec(new Vec3(5.5, 2, 5.5)), 0, 1, null);
		d.setNoAi(true);
		StringBuilder all = new StringBuilder();
		for (String key : new String[] { "kryptonian", "sentry", "thor", "viltrumite" }) {
			ServerPlayer p = player(h, new Vec3(4.5, 2, 2.5));
			PowerGrants.grantHero(p, key);
			for (int i = 0; i < 65; i++) { // nobody can hurt them in the first three seconds
				p.tick();
			}
			p.setHealth(p.getMaxHealth());
			float most = p.getMaxHealth(), hers = hit(p, w, 9), his = hit(p, d, 15);
			all.append(String.format(java.util.Locale.ROOT, "%s %.0f: witch %.1f, doom %.1f; ", key, most, hers, his));
			boolean ok = hers >= 6 && his >= hers && his <= most * 0.41f;
			p.discard();
			h.assertTrue(ok, "a big hit is felt and never ends it: " + all);
		}
		System.out.println("[incursion hits] " + all);
		w.discard();
		d.discard();
		h.succeed();
	}

	private static float hit(ServerPlayer p, net.minecraft.world.entity.LivingEntity by, float damage) {
		p.setHealth(p.getMaxHealth());
		p.setAbsorptionAmount(0);
		p.invulnerableTime = 0;
		float had = p.getHealth();
		HeliodorEntity.strike(p, by.damageSources().mobAttack(by), damage);
		return had - p.getHealth();
	}

	/** Every way two of them could be fast: 100 damage a second each for as long as it takes. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void doomTakesTwo(GameTestHelper h) {
		IncursionConfig c = IncursionConfig.SPEC.fresh();
		double[] left = new double[3];
		int[] secs = new int[3];
		for (int n = 1; n <= 2; n++) {
			double hp = c.castleDoomHealth;
			float[] full = new float[2];
			int t = 0;
			for (; t < 3600 && hp > 0; t++) {
				boolean open = t % 9 < 2;
				for (int i = 0; i < n; i++) {
					float[] f = Might.field(full[i], 20, open ? 150 : 100, open);
					full[i] = f[1];
					hp -= f[0];
				}
				if (n == 1 && !open) {
					hp = Math.min(c.castleDoomHealth, hp + c.castleDoomHealth * IncursionDoomEntity.MENDS);
				}
			}
			left[n] = hp;
			secs[n] = t;
		}
		System.out.println("[incursion doom] one: " + secs[1] + " s, left " + left[1] + "; two: " + secs[2] + " s");
		h.assertTrue(secs[2] >= 120 && secs[2] <= 600, "two who never miss take minutes, not " + secs[2] + " s");
		h.assertTrue(secs[1] > 3 * secs[2], "one alone gets nowhere in that time: " + secs[1] + " s");
		h.succeed();
	}

	/** How often he has to be made mortal for one third of him, with 100 damage a second each. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aGodTakesFour(GameTestHelper h) {
		int[] windows = new int[5];
		for (int n = 1; n <= 4; n++) {
			double third = IncursionConfig.SPEC.fresh().godHealth / 3;
			while (third > 0) {
				windows[n]++;
				float full = 0;
				for (int t = 0; t < com.projecthero.mod.incursion.battleworld.GodThrone.MORTAL / 20; t++) {
					float[] f = Might.field(full, 20, 100, true);
					full = f[1];
					third -= f[0] * n;
				}
			}
		}
		System.out.println("[incursion god] times mortal per third: " + java.util.Arrays.toString(windows));
		h.assertTrue(windows[4] >= 1 && windows[4] <= 3 && windows[2] > windows[4] && windows[1] >= 2 * windows[4], "made for four: " + java.util.Arrays.toString(windows));
		h.assertTrue(com.projecthero.mod.incursion.battleworld.GodThrone.sources(0) == 3 && com.projecthero.mod.incursion.battleworld.GodThrone.sources(1) == 2 && com.projecthero.mod.incursion.battleworld.GodThrone.sources(4) == 1, "one source fewer for whoever is out");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void twoWitchesAtATimeAndOneBigMove(GameTestHelper h) {
		ServerPlayer p = player(h, new Vec3(4.5, 2, 4.5));
		HaazarethEntity[] w = new HaazarethEntity[3];
		for (int i = 0; i < 3; i++) {
			w[i] = witch(h, new Vec3(2.5 + i, 2, 2.5));
			w[i].setTarget(p);
		}
		int turns = 0;
		for (HaazarethEntity x : w) {
			turns += Might.turn(x, p) ? 1 : 0;
		}
		w[0].begin(h.getLevel(), com.projecthero.mod.incursion.entity.EmeraldEntity.STASIS, p);
		boolean big = Might.mayGoBig(w[1], p), own = Might.mayGoBig(w[0], p);
		for (HaazarethEntity x : w) {
			x.discard();
		}
		p.discard();
		h.assertTrue(turns == Might.ATTACKERS, "two of three fight, not " + turns);
		h.assertTrue(!big && own, "one big move at a time");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theWavesGrowButNotForEver(GameTestHelper h) {
		h.assertTrue(Bots.size(1, 0) == 4 && Bots.size(1, 1) == 8 && Bots.size(4, 0) > Bots.size(1, 0), "more later and against more");
		for (int n = 1; n < 20; n++) {
			for (float l = 0; l <= 1; l += 0.1f) {
				h.assertTrue(Bots.most(n, l) <= Bots.MOST && Bots.size(n, l) <= Bots.MOST && Bots.pause(l) >= 400, "never more than " + Bots.MOST);
			}
		}
		h.succeed();
	}
}
