package com.projecthero.mod.city.attack;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.projecthero.mod.crime.CrimeConfig;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;

/** v0.18.11 City v2 part 7: the supervillains who attack Cities. */
public class CityAttackGameTests implements FabricGameTest {
	private static CityVillain villain(GameTestHelper helper, VillainKind k, int players) {
		ServerLevel level = helper.getLevel();
		CityVillain v = CityVillain.TYPE.create(level);
		v.setKind(k, players);
		v.setNoAi(true);
		v.moveTo(helper.absolutePos(new BlockPos(3, 2, 3)).getCenter());
		level.addFreshEntity(v);
		return v;
	}

	/** Each has a face, a plan of every kind, and words for every occasion; more players make them tougher. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void fourVillains(GameTestHelper helper) {
		Language lang = Language.getInstance();
		Set<Object> skins = new HashSet<>();
		for (VillainKind k : VillainKind.values()) {
			helper.assertTrue(k == VillainKind.of(k.key()) && skins.add(k.skin) && skins.add(k.army), k + " looks like somebody else");
			helper.assertTrue(new HashSet<>(k.plans).equals(Set.of(AttackGoal.Type.values())), k + " has no plan for everything");
			for (String s : List.of("arrive", "floor", "last", "won", "beaten")) {
				helper.assertTrue(lang.has("event.projecthero.attack.line." + k.key() + "." + s), k + " has nothing to say: " + s);
			}
			helper.assertTrue(lang.has("entity.projecthero.city_villain." + k.key()) && lang.has("entity.projecthero.city_soldier." + k.key()), k + " has no name");
			CityVillain one = villain(helper, k, 1);
			CityVillain three = villain(helper, k, 3);
			helper.assertTrue(one.kind() == k && one.getHealth() == one.getMaxHealth() && one.getMaxHealth() > 500, k + " has " + one.getHealth());
			helper.assertTrue(three.getMaxHealth() > one.getMaxHealth() * 1.8, k + " is no tougher against three");
			one.discard();
			three.discard();
		}
		for (AttackGoal.Type t : AttackGoal.Type.values()) {
			for (String s : List.of("start", "how", "bar", "stopped", "done")) {
				helper.assertTrue(lang.has("event.projecthero.attack.goal." + t.key() + "." + s), t + ": no text for " + s);
			}
		}
		helper.succeed();
	}

	/** They go for whoever hurts them most, and can't be hurt on their way in. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theyUseTheThreatTable(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.setInvulnerable(true);
		p.moveTo(helper.absolutePos(new BlockPos(5, 2, 3)).getCenter());
		for (VillainKind k : VillainKind.values()) {
			CityVillain v = villain(helper, k, 1);
			helper.assertFalse(v.hurt(level.damageSources().playerAttack(p), 30), k + " was hurt on the way in");
			v.mode(CityVillain.Mode.SHOWDOWN);
			Zombie z = EntityType.ZOMBIE.create(level);
			z.moveTo(v.position().add(1, 0, 1));
			v.hurt(level.damageSources().mobAttack(z), 4);
			v.invulnerableTime = 0;
			v.hurt(level.damageSources().playerAttack(p), 60);
			helper.assertTrue(v.getHealth() < v.getMaxHealth(), k + " took nothing");
			helper.assertTrue(v.threat().threatOf(p) > v.threat().threatOf(z), k + " fears " + v.threat().threatOf(p) + " and " + v.threat().threatOf(z));
			v.discard();
		}
		p.discard();
		helper.succeed();
	}

	/** Every step that is stopped makes the villain weaker, and the numbers make sense. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void stoppingThePlanHelps(GameTestHelper helper) {
		CrimeConfig.Attacks c = CrimeConfig.fresh().attacks;
		helper.assertTrue(c.hurtDuringPlan < c.hurtBase && c.hurtPerGoal > 0 && c.planFloor > 0.1 && c.planFloor < 0.6, "the plan makes no difference");
		CrimeConfig.Trigger t = CrimeConfig.fresh().trigger;
		helper.assertTrue(t.cityAttackDaysMin == 7 && t.cityAttackDaysMax == 10, "every " + t.cityAttackDaysMin + " to " + t.cityAttackDaysMax + " days");
		CityAttack a = new CityAttack(java.util.UUID.randomUUID());
		a.who(VillainKind.OVERLOAD, 5, "");
		float before = a.weakness();
		AttackGoal g = new AttackGoal(AttackGoal.Type.BANK, BlockPos.ZERO, List.of());
		g.state = AttackGoal.State.STOPPED;
		a.goals().add(g);
		helper.assertTrue(a.stopped() == 1 && a.weakness() > before, "a stopped step does nothing");
		helper.succeed();
	}
}
