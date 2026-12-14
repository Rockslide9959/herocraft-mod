package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadKnockdown;
import com.projecthero.mod.squad.SquadManager;
import com.projecthero.mod.stand.StandType;
import com.projecthero.mod.stand.Stands;
import com.projecthero.mod.stand.Tusk;
import com.projecthero.mod.stand.TuskFinale;
import com.projecthero.mod.stand.data.SpinCharge;
import com.projecthero.mod.stand.data.TuskFinaleLook;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: Tusk Act 4's Infinite Rotation used to force-kill its victim after the last punch ({@code setHealth(0)} + {@code die}), so a
 * squad member with a squadmate standing died outright instead of being knocked down. Now a squadded victim crawls (and the Spin Charge
 * waits for the revive), a solo player still dies, and a mob still dies. Outcomes only, no elapsed totals.
 */
public class TuskFinaleKnockdownGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper helper, double x, double z) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.getAbilities().invulnerable = false;
		Vec3 at = helper.absoluteVec(new Vec3(x, 2.0, z));
		p.moveTo(at.x, at.y, at.z, 180f, 0f);
		p.setOnGround(true);
		try {
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	private static ServerPlayer johnny(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 1.5, 1.5);
		p.setYRot(0f);
		p.setYHeadRot(0f);
		p.setAttached(ModAttachments.TUSK_AWAKENING, 2);
		helper.assertTrue(Stands.grant(p, StandType.TUSK), "granted Tusk");
		Tusk.setAct(p, 4);
		var look = p.getAttachedOrElse(ModAttachments.TUSK_LOOK, com.projecthero.mod.stand.data.TuskLook.NONE);
		p.setAttached(ModAttachments.TUSK_LOOK, look.evolve(0, look.act(), 0L));
		return p;
	}

	private static Squad squad(GameTestHelper helper, ServerPlayer leader, ServerPlayer mate) {
		SquadManager squads = SquadManager.get(helper.getLevel().getServer());
		Squad squad = squads.create("tf" + leader.getUUID().toString().substring(0, 8), leader.getUUID());
		squads.addMember(squad, mate.getUUID());
		return squad;
	}

	private static void runTo(ServerPlayer p, int to) {
		TuskFinale.tick(p, TuskFinale.look(p).start() + to);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "tuskFinaleKnockdown", timeoutTicks = 80)
	public void aSquaddedVictimIsKnockedDownNotKilled(GameTestHelper helper) {
		ServerPlayer johnny = johnny(helper);
		ServerPlayer victim = mock(helper, 1.5, 4.5);
		ServerPlayer mate = mock(helper, 5.5, 5.5);
		Squad squad = squad(helper, victim, mate);
		TuskFinale.start(johnny, victim);
		helper.assertTrue(TuskFinale.held(victim), "the scene holds the player");
		runTo(johnny, TuskFinaleLook.FINAL - 1);
		helper.assertTrue(victim.isAlive() && !SquadKnockdown.isKnocked(victim), "held on the brink, not knocked, before the last punch");
		helper.assertTrue(SquadKnockdown.hasStandingSquadmate(victim), "the squadmate counts as standing");
		runTo(johnny, TuskFinaleLook.END);
		helper.assertTrue(victim.isAlive() && !victim.isDeadOrDying(), "alive after the last punch, health " + victim.getHealth()
				+ " knocked " + SquadKnockdown.isKnocked(victim) + " removed " + victim.isRemoved());
		helper.assertTrue(SquadKnockdown.isKnocked(victim), "knocked down by the squad knockdown");
		helper.assertTrue(Math.abs(victim.getHealth() - SquadKnockdown.KNOCKED_HEALTH) < 0.01f, "at the knocked 1 health: " + victim.getHealth());
		// the Spin Charge is carried, but waits while they are down
		SpinCharge c = TuskFinale.charge(victim);
		helper.assertTrue(c != null && victim.hasEffect(TuskFinale.SPIN_CHARGED), "Spin Charged");
		long now = helper.getLevel().getGameTime();
		victim.setAttached(ModAttachments.SPIN_CHARGE, c.due(now)); // due now
		TuskFinale.tickCharge(victim);
		helper.assertTrue(victim.isAlive() && SquadKnockdown.isKnocked(victim), "a due Spin tick doesn't kill a knocked player");
		SpinCharge waiting = TuskFinale.charge(victim);
		helper.assertTrue(waiting != null && waiting.due() > now, "its clock was pushed back, not spent");
		SquadKnockdown.revive(victim, mate);
		helper.assertTrue(!SquadKnockdown.isKnocked(victim) && TuskFinale.charge(victim) != null, "revived, and the Spin Charge is still on them");
		SquadKnockdown.clear(victim);
		SquadManager.get(helper.getLevel().getServer()).disband(squad);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "tuskFinaleKnockdown", timeoutTicks = 80)
	public void aSoloVictimStillDies(GameTestHelper helper) {
		ServerPlayer johnny = johnny(helper);
		ServerPlayer victim = mock(helper, 1.5, 4.5);
		TuskFinale.start(johnny, victim);
		runTo(johnny, TuskFinaleLook.FINAL - 1);
		helper.assertTrue(victim.isAlive(), "held alive until the last punch");
		runTo(johnny, TuskFinaleLook.END);
		helper.assertTrue(!victim.isAlive() && !SquadKnockdown.isKnocked(victim), "nobody to pick them up: a normal death");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "tuskFinaleKnockdown", timeoutTicks = 80)
	public void aMobStillDies(GameTestHelper helper) {
		ServerPlayer johnny = johnny(helper);
		Zombie zb = EntityType.ZOMBIE.create(helper.getLevel());
		Vec3 at = helper.absoluteVec(new Vec3(1.5, 2.0, 4.5));
		zb.moveTo(at.x, at.y, at.z, 180f, 0f);
		zb.setNoAi(true);
		zb.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, -1));
		zb.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
		zb.setHealth(20f);
		helper.getLevel().addFreshEntity(zb);
		TuskFinale.start(johnny, zb);
		runTo(johnny, TuskFinaleLook.FINAL - 1);
		helper.assertTrue(zb.isAlive(), "held alive until the last punch");
		runTo(johnny, TuskFinaleLook.END);
		helper.assertTrue(!zb.isAlive(), "the mob dies on the last punch");
		helper.succeed();
	}
}
