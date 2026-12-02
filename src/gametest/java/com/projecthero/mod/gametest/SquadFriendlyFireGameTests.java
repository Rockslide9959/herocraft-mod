package com.projecthero.mod.gametest;

import java.util.function.Consumer;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.HeroConfig;
import com.projecthero.mod.item.ModItems;
import com.projecthero.mod.power.ThorPowers;
import com.projecthero.mod.power.ThorTargets;
import com.projecthero.mod.power.WeaponCombo;
import com.projecthero.mod.punisher.ability.PunisherWarzone;
import com.projecthero.mod.quirk.zerogravity.ZeroGravityCombat;
import com.projecthero.mod.sentry.Sentry;
import com.projecthero.mod.shazam.Shazam;
import com.projecthero.mod.spider.SpiderTripMines;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadManager;
import com.projecthero.mod.squad.Squads;
import com.projecthero.mod.worthiness.Worthiness;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 player report: "Thor and Shazam's powers don't work on teammates even with friendly fire on". Every harmful
 * ability now asks {@link Squads#sparesFromHarm} (allies AND friendly fire off) instead of a raw {@link Squads#areAllies}.
 * Each test puts two mock players in one squad, checks the move spares the squadmate with friendly fire off, then turns it
 * on and checks the same move now picks them. Mock players can't take {@code hurt} damage (spawn invulnerability), so the
 * proof is the target rule each move acts on, never health totals. Server PvP and the mod's ability-PvP switch are forced
 * on for the test and restored after; each test has its own batch so that global switch never leaks into other tests.
 */
public class SquadFriendlyFireGameTests implements FabricGameTest {
	private static ServerPlayer at(GameTestHelper helper, double x, double z) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 v = helper.absoluteVec(new Vec3(x, 2.0, z));
		p.moveTo(v.x, v.y, v.z, 0f, 0f);
		return p;
	}

	/**
	 * Runs {@code body} with PvP on and {@code dealer} + {@code mate} in one squad (friendly fire off to start), then
	 * disbands and restores PvP whatever happens.
	 */
	private static void sparring(GameTestHelper helper, ServerPlayer dealer, ServerPlayer mate, Consumer<Squad> body) {
		MinecraftServer server = helper.getLevel().getServer();
		boolean savedPvp = server.isPvpAllowed();
		boolean savedAbilityPvp = HeroConfig.get().abilityPvpDamage;
		server.setPvpAllowed(true);
		HeroConfig.get().abilityPvpDamage = true;
		SquadManager squads = SquadManager.get(server);
		Squad squad = squads.create("ff" + dealer.getUUID().toString().substring(0, 8), dealer.getUUID());
		squads.addMember(squad, mate.getUUID());
		try {
			body.accept(squad);
		} finally {
			squads.disband(squad);
			server.setPvpAllowed(savedPvp);
			HeroConfig.get().abilityPvpDamage = savedAbilityPvp;
		}
	}

	private static void friendlyFire(GameTestHelper helper, ServerPlayer leader, boolean on) {
		helper.assertTrue(Squads.setFriendlyFire(leader, on) == null, "the leader switches friendly fire " + (on ? "on" : "off"));
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "squad_ff_helper")
	public void theSharedHelperFollowsTheFriendlyFireSwitch(GameTestHelper helper) {
		ServerPlayer leader = at(helper, 2.5, 2.5);
		ServerPlayer mate = at(helper, 4.5, 2.5);
		sparring(helper, leader, mate, squad -> {
			helper.assertTrue(Squads.sparesFromHarm(leader, mate) && Squads.sparesFromHarm(mate, leader), "off: spared both ways");
			helper.assertFalse(HeroTargets.canHarm(leader, mate), "off: aimed attacks pass the squadmate by");
			friendlyFire(helper, leader, true);
			helper.assertFalse(Squads.sparesFromHarm(leader, mate) || Squads.sparesFromHarm(mate, leader), "on: nobody spared");
			helper.assertTrue(HeroTargets.canHarm(leader, mate), "on: aimed attacks land");
			helper.assertTrue(Squads.areAllies(leader, mate), "still allies for heals and buffs");
			helper.assertFalse(Squads.sparesFromHarm(leader, leader) || HeroTargets.canHarm(leader, leader), "never yourself");
			helper.assertFalse(HeroTargets.isHostile(leader, mate), "auto-targeting still ignores a squadmate who has not fought you");
			leader.setLastHurtByMob(mate);
			helper.assertTrue(HeroTargets.isHostile(leader, mate), "but a sparring squadmate counts like any other player");
		});
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "squad_ff_thor")
	public void thorsHammerAndLightningReachASquadmateOnlyWithFriendlyFire(GameTestHelper helper) {
		ServerPlayer thor = at(helper, 1.5, 1.5);
		Worthiness.setScore(thor, Worthiness.TEST_WORTHY_SCORE);
		ItemStack hammer = new ItemStack(ModItems.MJOLNIR);
		thor.setItemInHand(InteractionHand.MAIN_HAND, hammer);
		ThorPowers.toggleBinding(thor, hammer);
		ServerPlayer mate = at(helper, 1.5, 4.5);
		thor.lookAt(EntityAnchorArgument.Anchor.EYES, mate.getEyePosition());
		sparring(helper, thor, mate, squad -> {
			helper.assertTrue(WeaponCombo.friendly(thor, mate), "off: the hammer combo skips the squadmate");
			helper.assertFalse(ThorTargets.canAffect(thor, mate), "off: lightning spares them");
			helper.assertFalse(ThorPowers.chainLightningTargets(thor).contains(mate), "off: Chain Lightning passes over them");
			thor.setLastHurtByMob(mate);
			helper.assertFalse(ThorTargets.isHostile(thor, mate), "off: storms never pick a squadmate, even one who swung");
			friendlyFire(helper, thor, true);
			helper.assertFalse(WeaponCombo.friendly(thor, mate), "on: the hammer combo hits the squadmate");
			helper.assertTrue(ThorTargets.canAffect(thor, mate), "on: lightning hits them");
			helper.assertTrue(ThorPowers.chainLightningTargets(thor).contains(mate), "on: Chain Lightning picks them");
			helper.assertTrue(ThorTargets.isHostile(thor, mate), "on: storms and chains pick a sparring squadmate");
			helper.assertTrue(WeaponCombo.friendly(thor, thor) && !ThorTargets.canAffect(thor, thor), "never Thor himself");
		});
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "squad_ff_shazam")
	public void shazamsMovesReachASquadmateOnlyWithFriendlyFire(GameTestHelper helper) {
		ServerPlayer shazam = at(helper, 1.5, 1.5);
		ServerPlayer mate = at(helper, 3.5, 1.5);
		sparring(helper, shazam, mate, squad -> {
			helper.assertFalse(Shazam.areaVictim(shazam, mate), "off: bolts, blasts and punches skip the squadmate");
			friendlyFire(helper, shazam, true);
			helper.assertTrue(Shazam.areaVictim(shazam, mate), "on: they are fair game");
			helper.assertFalse(Shazam.areaVictim(shazam, shazam), "never Shazam himself");
		});
		helper.succeed();
	}
	@GameTest(template = EMPTY_STRUCTURE, batch = "squad_ff_others")
	public void otherPowersReachASquadmateOnlyWithFriendlyFire(GameTestHelper helper) {
		ServerPlayer hero = at(helper, 1.5, 1.5);
		ServerPlayer mate = at(helper, 3.5, 1.5);
		sparring(helper, hero, mate, squad -> {
			helper.assertFalse(Sentry.areaVictim(hero, mate), "off: Sentry's blasts skip the squadmate");
			helper.assertFalse(PunisherWarzone.canHit(hero, mate), "off: Punisher's warzone skips them");
			helper.assertFalse(ZeroGravityCombat.isTarget(hero, mate), "off: Zero Gravity skips them");
			helper.assertFalse(SpiderTripMines.catchable(hero, hero.getUUID(), mate), "off: trip mines ignore them");
			friendlyFire(helper, hero, true);
			helper.assertTrue(Sentry.areaVictim(hero, mate), "on: Sentry's blasts hit them");
			helper.assertTrue(PunisherWarzone.canHit(hero, mate), "on: the warzone hits them");
			helper.assertTrue(ZeroGravityCombat.isTarget(hero, mate), "on: Zero Gravity floats them");
			helper.assertTrue(SpiderTripMines.catchable(hero, hero.getUUID(), mate), "on: trip mines catch them");
			helper.assertFalse(Sentry.areaVictim(hero, hero) || PunisherWarzone.canHit(hero, hero)
					|| ZeroGravityCombat.isTarget(hero, hero), "never the user");
		});
		helper.succeed();
	}
}
