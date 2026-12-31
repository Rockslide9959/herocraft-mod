package com.projecthero.mod.gametest;

import java.util.function.Function;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hulk.Hulk;
import com.projecthero.mod.hulk.HulkConfig;
import com.projecthero.mod.hulk.HulkDamage;
import com.projecthero.mod.hulk.data.HulkState;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadKnockdown;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user: "hulk players shouldn't just die they should still get downed"): a killing blow on the Hulk -- melee,
 * explosion, magic, a projectile, a boss attack -- downs him (the fall, the slow change back) and Banner gets up alive; the
 * Hulk is then spent, so a second killing blow on Banner is a real death (or a squad knockdown with a squadmate standing);
 * /kill always kills. Real {@code hurt()} calls go through the whole damage pipeline (ALLOW_DAMAGE, armour, Resistance,
 * ALLOW_DEATH). Mock players are not reliably ticked by the server, so each test drives {@link Hulk#tick} itself.
 */
public class HulkDownedGameTests implements FabricGameTest {
	/** Fall, the change back, the 2 s on the ground, a little slack. */
	private static final int GET_UP = HulkConfig.DEATH_LIE_TICKS + HulkConfig.DEATH_REVERT_TICKS + HulkConfig.DEATH_FINAL_DELAY_TICKS + 8;

	private static ServerPlayer gamma(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.getAbilities().invulnerable = false;
		Vec3 at = helper.absoluteVec(new Vec3(2.5, 2.0, 2.5));
		p.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
		try {
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		BlockPos base = BlockPos.containing(at);
		for (BlockPos pos : BlockPos.betweenClosed(base.offset(-3, 0, -3), base.offset(3, 7, 3))) {
			helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
		}
		if (helper.getLevel().getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
			helper.getLevel().getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true); // mob hits scale to 0 on Peaceful
		}
		helper.assertTrue(Hulk.grant(p), "the Gamma power is granted");
		return p;
	}

	private static ServerPlayer hulk(GameTestHelper helper) {
		ServerPlayer p = gamma(helper);
		Hulk.tryTransform(p);
		helper.assertTrue(Hulk.isHulk(p) && !Hulk.changing(p), "precondition: the Hulk, ready");
		HulkState n = Hulk.state(p).copy(); // v0.18.11 (user): a fully suppressed Hulk is beaten at the first knockdown (without: HulkDefeatV01811GameTests)
		n.rules.gammaLevel = com.projecthero.mod.hulk.AntiGamma.MAX_LEVEL;
		n.rules.gammaFadeAt = p.level().getGameTime() + 10_000L;
		p.setAttached(ModAttachments.HULK_STATE, n);
		return p;
	}

	/** A real hit, clear of the last one's invulnerability frames (mock players are not ticked, so they never run out). */
	private static void hit(ServerPlayer p, DamageSource source, float amount) {
		p.invulnerableTime = 0;
		p.hurt(source, amount);
	}

	private static boolean dead(ServerPlayer p) {
		return p.isDeadOrDying() || !p.isAlive();
	}

	private static void tickWhileAlive(GameTestHelper helper, ServerPlayer p) {
		helper.onEachTick(() -> {
			if (p.isAlive()) {
				Hulk.tick(p);
			}
		});
	}

	private static Husk husk(GameTestHelper helper) {
		Husk z = helper.spawn(EntityType.HUSK, new BlockPos(5, 2, 5));
		z.setNoAi(true);
		return z;
	}

	/** One lethal hit of {@code kind} on a ready Hulk: downed (alive, in the death sequence), never dead. */
	private static void lethalDowns(GameTestHelper helper, String what, Function<ServerPlayer, DamageSource> kind) {
		ServerPlayer p = hulk(helper);
		hit(p, kind.apply(p), 10000.0f);
		helper.assertFalse(dead(p), what + ": the Hulk is not killed");
		helper.assertTrue(Hulk.dying(p), what + ": he is downed (the fall)");
		helper.assertTrue(p.getHealth() >= 1.0f, what + ": on at least 1 health, got " + p.getHealth());
		helper.assertTrue(Hulk.changing(p), what + ": he can't move, act or attack");
		helper.assertFalse(HulkDamage.allowDamage(p, p.damageSources().generic(), 50.0f), what + ": and nothing more hurts him");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aLethalMeleeHitDownsTheHulk(GameTestHelper helper) {
		Husk z = husk(helper);
		lethalDowns(helper, "melee", p -> p.damageSources().mobAttack(z));
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aLethalExplosionDownsTheHulk(GameTestHelper helper) {
		lethalDowns(helper, "explosion", p -> p.damageSources().explosion(null, null));
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aLethalMagicHitDownsTheHulk(GameTestHelper helper) {
		lethalDowns(helper, "magic", p -> p.damageSources().magic());
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aLethalWitherTickDownsTheHulk(GameTestHelper helper) {
		lethalDowns(helper, "wither", p -> p.damageSources().wither());
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aLethalThrownProjectileDownsTheHulk(GameTestHelper helper) {
		Husk z = husk(helper);
		Snowball ball = EntityType.SNOWBALL.create(helper.getLevel());
		lethalDowns(helper, "projectile", p -> p.damageSources().thrown(ball, z));
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aLethalBossAttackDownsTheHulk(GameTestHelper helper) {
		// the Warden's sonic boom: a boss-grade hit that ignores armour
		Warden w = helper.spawn(EntityType.WARDEN, new BlockPos(5, 2, 5));
		w.setNoAi(true);
		lethalDowns(helper, "boss (sonic boom)", p -> p.damageSources().sonicBoom(w));
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aHugeFallNeverKillsTheHulk(GameTestHelper helper) {
		ServerPlayer p = hulk(helper);
		hit(p, p.damageSources().fall(), 10000.0f);
		helper.assertFalse(dead(p), "falls never kill the Hulk");
		helper.assertTrue(Hulk.isHulk(p) && !Hulk.dying(p), "they don't even down him (fall immunity)");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = GET_UP + 80)
	public void downedHeGetsUpAsBannerThenASecondLethalHitIsReal(GameTestHelper helper) {
		ServerPlayer p = hulk(helper);
		hit(p, p.damageSources().magic(), 10000.0f);
		helper.assertTrue(Hulk.dying(p) && !dead(p), "downed");
		tickWhileAlive(helper, p);
		helper.runAfterDelay(GET_UP, () -> {
			helper.assertFalse(dead(p), "he got up");
			helper.assertFalse(Hulk.isHulk(p) || Hulk.dying(p), "as Banner, the sequence over");
			helper.assertTrue(Math.abs(p.getHealth() - Math.min(p.getMaxHealth(), HulkConfig.DOWNED_BANNER_HEALTH)) < 0.01f,
					"on low health, got " + p.getHealth());
			helper.assertTrue(Hulk.spent(p) && !Hulk.deathSaveReady(p), "the Hulk is spent");
			helper.assertTrue(Hulk.getUpShielded(p), "a moment's protection");
			hit(p, p.damageSources().magic(), 10000.0f);
			helper.assertFalse(dead(p), "nothing gets through the get-up protection");
			Hulk.tryTransform(p);
			helper.assertFalse(Hulk.isHulk(p), "hold-H is locked while spent");
		});
		helper.runAfterDelay(GET_UP + HulkConfig.DOWNED_SHIELD_TICKS + 5, () -> {
			helper.assertFalse(Hulk.getUpShielded(p), "the protection is over");
			hit(p, p.damageSources().magic(), 10000.0f);
			helper.assertTrue(dead(p), "a second killing blow on spent Banner is a real death");
			helper.assertFalse(Hulk.isHulk(p), "the Hulk did not come out");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void killAlwaysKillsTheHulk(GameTestHelper helper) {
		ServerPlayer p = hulk(helper);
		hit(p, p.damageSources().genericKill(), Float.MAX_VALUE);
		helper.assertTrue(dead(p), "/kill kills the Hulk outright");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void killStillKillsADownedHulk(GameTestHelper helper) {
		ServerPlayer p = hulk(helper);
		hit(p, p.damageSources().magic(), 10000.0f);
		helper.assertTrue(Hulk.dying(p) && !dead(p), "downed");
		hit(p, p.damageSources().genericKill(), Float.MAX_VALUE);
		helper.assertTrue(dead(p), "/kill gets through being downed");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theVoidStillKillsTheHulk(GameTestHelper helper) {
		ServerPlayer p = hulk(helper);
		hit(p, p.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
		helper.assertTrue(dead(p), "the void kills the Hulk outright");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aSpentBannerInASquadIsKnockedDownNotKilled(GameTestHelper helper) {
		ServerPlayer p = gamma(helper);
		ServerPlayer mate = helper.makeMockServerPlayerInLevel();
		mate.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(5.5, 2.0, 5.5));
		mate.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
		SquadManager squads = SquadManager.get(helper.getLevel().getServer());
		Squad squad = squads.create("hd" + p.getUUID().toString().substring(0, 8), p.getUUID());
		squads.addMember(squad, mate.getUUID());
		try {
			HulkState n = Hulk.state(p).copy();
			n.combat.deathSaveReadyAt = helper.getLevel().getGameTime() + HulkConfig.DOWNED_SPENT_TICKS;
			p.setAttached(ModAttachments.HULK_STATE, n);
			helper.assertTrue(Hulk.spent(p), "precondition: spent");
			hit(p, p.damageSources().magic(), 10000.0f);
			helper.assertFalse(dead(p), "spent Banner with a squadmate standing is not killed");
			helper.assertTrue(SquadKnockdown.isKnocked(p), "he is knocked down like everyone else");
			helper.assertFalse(Hulk.isHulk(p), "and the Hulk did not come out");
		} finally {
			SquadKnockdown.clear(p);
			squads.disband(squad);
		}
		helper.succeed();
	}
}
