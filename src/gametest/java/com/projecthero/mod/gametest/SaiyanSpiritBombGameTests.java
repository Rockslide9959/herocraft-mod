package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.data.SaiyanState;
import com.projecthero.mod.saiyan.kit.SaiyanSpiritBomb;
import com.projecthero.mod.saiyan.kit.SpiritBombState;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * the Spirit Bomb (Z). The rise, the charge's even growth, damage by Power %, charge and life, the caster spared, the crater only with mobGriefing (and never through bedrock), the cooldown, the fizzle. Mock
 * players are not ticked by the server, so every test drives {@link SaiyanSpiritBomb#tick} (a second call in a tick is a
 * no-op). Explosions use {@link SaiyanSpiritBomb#detonateForTest} with a small radius so nothing reaches the next test.
 */
public class SaiyanSpiritBombGameTests implements FabricGameTest {
	private static ServerPlayer saiyan(GameTestHelper helper, Vec3 rel) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(rel);
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		SaiyanState s = new SaiyanState();
		s.hasPower = true;
		s.ki = 100f; // v0.18.5: the full bar
		p.setAttached(ModAttachments.SAIYAN_STATE, s);
		p.setAttached(SpiritBombState.TYPE, SpiritBombState.NONE);
		helper.onEachTick(() -> SaiyanSpiritBomb.tick(p));
		return p;
	}

	private static ServerPlayer saiyan(GameTestHelper helper) {
		return saiyan(helper, new Vec3(2.5, 2.0, 2.5));
	}

	/** A still, armourless zombie with 1024 health whose middle is at {@code rel}. */
	private static Zombie target(GameTestHelper helper, Vec3 rel) {
		Zombie z = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
		z.setNoAi(true);
		z.setNoGravity(true);
		z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
		z.getAttribute(Attributes.ARMOR).setBaseValue(0);
		z.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
		z.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
		z.setHealth(1024);
		z.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100000, 0, false, false));
		Vec3 at = helper.absoluteVec(rel);
		z.moveTo(at.x, at.y - z.getBbHeight() * 0.5, at.z, 0f, 0f);
		return z;
	}

	private static Vec3 middle(Zombie z) {
		return z.getBoundingBox().getCenter();
	}

	private static void griefing(GameTestHelper helper, boolean on) {
		helper.getLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(on, helper.getLevel().getServer());
	}

	private static boolean griefing(GameTestHelper helper) {
		return helper.getLevel().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, skyAccess = true, timeoutTicks = 120)
	public void spiritbombRisesThenCharges(GameTestHelper helper) {
		helper.assertTrue(SaiyanSpiritBomb.riseShare(0) == 0.0 && SaiyanSpiritBomb.riseShare(SaiyanSpiritBomb.RISE_TICKS) == 1.0, "the rise curve ends at 0 and 1");
		for (int t = 1; t <= SaiyanSpiritBomb.RISE_TICKS; t++) {
			helper.assertTrue(SaiyanSpiritBomb.riseShare(t) > SaiyanSpiritBomb.riseShare(t - 1), "the rise only goes up");
		}
		ServerPlayer p = saiyan(helper);
		double startY = p.getY();
		SaiyanSpiritBomb.press(p, true);
		helper.assertTrue(SaiyanSpiritBomb.phase(p) == SaiyanSpiritBomb.RISE, "Z starts the rise");
		helper.assertTrue(Math.abs(SaiyanSpiritBomb.hoverY(p) - (startY + SaiyanSpiritBomb.RISE_HEIGHT)) < 1.0e-6, "the hover height: " + SaiyanSpiritBomb.hoverY(p));
		helper.assertTrue(SaiyanSpiritBomb.busy(p), "rooted while rising");
		helper.assertTrue(Math.abs(Saiyan.ki(p) - 100f) < 0.01f, "no Ki: " + Saiyan.ki(p));
		helper.assertTrue(p.getAbilities().mayfly, "held in the air without a flight kick");
		helper.runAfterDelay(SaiyanSpiritBomb.RISE_TICKS / 2, () -> {
			double up = p.getY() - startY;
			helper.assertTrue(up > 1.0 && up < 5.5, "half way up mid-rise: " + up);
		});
		helper.runAfterDelay(SaiyanSpiritBomb.RISE_TICKS + 3, () -> {
			double up = p.getY() - startY;
			helper.assertTrue(Math.abs(up - SaiyanSpiritBomb.RISE_HEIGHT) < 0.7, "all the way up: " + up);
			helper.assertTrue(SaiyanSpiritBomb.phase(p) == SaiyanSpiritBomb.CHARGE, "then charging");
			SaiyanSpiritBomb.press(p, false); // too little gathered: nothing thrown
		});
		helper.runAfterDelay(SaiyanSpiritBomb.RISE_TICKS + 5, () -> {
			helper.assertTrue(SaiyanSpiritBomb.phase(p) == SaiyanSpiritBomb.NONE, "letting go that early ends it");
			helper.assertTrue(!p.getAbilities().mayfly, "and his borrowed flight is gone");
			helper.assertTrue(SaiyanSpiritBomb.cooldownRemaining(p) <= SaiyanSpiritBomb.CANCEL_COOLDOWN, "only a short cooldown");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, skyAccess = true, timeoutTicks = 120)
	public void spiritbombGrowsInEvenStepsAndLifeHelps(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		for (int i = 0; i < 4; i++) {
			helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(2.5 + i, 2.0, 5.5));
		}
		SaiyanSpiritBomb.press(p, true);
		float life = SaiyanSpiritBomb.life(p);
		helper.assertTrue(life >= 4f / SaiyanSpiritBomb.LIFE_FULL - 1.0e-3f, "the four cows lend energy: " + life);
		float rate = (SaiyanSpiritBomb.radiusFor(1f, life) - SaiyanSpiritBomb.RADIUS_MIN) / SaiyanSpiritBomb.CHARGE_TICKS;
		float[] radius = { 0f };
		int[] steps = { 0 };
		helper.onEachTick(() -> {
			SaiyanSpiritBomb.tick(p);
			float now = SaiyanSpiritBomb.heldRadius(p);
			if (now > 0f && radius[0] > 0f) {
				helper.assertTrue(now - radius[0] < rate * 2.1f && now >= radius[0], "even steps: " + (now - radius[0]));
				steps[0]++;
			}
			radius[0] = now;
		});
		helper.runAfterDelay(SaiyanSpiritBomb.RISE_TICKS + 12, () -> {
			helper.assertTrue(steps[0] > 4, "growing");
			long now = helper.getLevel().getGameTime();
			helper.assertTrue(Math.abs(SaiyanSpiritBomb.state(p).radiusAt(now) - SaiyanSpiritBomb.heldRadius(p)) < 0.2f, "the clients see the same size");
			for (var cow : helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class, p.getBoundingBox().inflate(12))) {
				helper.assertTrue(cow.getHealth() == cow.getMaxHealth(), "nothing is harmed by it");
			}
			SaiyanSpiritBomb.forceChargeForTest(p, 0f);
			SaiyanSpiritBomb.press(p, false);
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void spiritbombDamageByPowerChargeAndLife(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, new Vec3(0.5, 2.0, 0.5));
		// v0.18.3 (user): 500 in Base to 1000 at 100% Power (was 100-200)
		helper.assertTrue(SaiyanSpiritBomb.damageFor(p, 1f, 1f) == 500f, "500 in Base: " + SaiyanSpiritBomb.damageFor(p, 1f, 1f));
		helper.assertTrue(SaiyanSpiritBomb.damageFor(p, 0.5f, 1f) == 250f && SaiyanSpiritBomb.damageFor(p, 1f, 0f) == 250f, "half a charge, or no life: half");
		com.projecthero.mod.saiyan.SaiyanForms.set(p, com.projecthero.mod.saiyan.SaiyanForm.SSB);
		float blue = 500f + 500f * com.projecthero.mod.saiyan.SaiyanForm.SSB.power;
		helper.assertTrue(Math.abs(SaiyanSpiritBomb.damageFor(p, 1f, 1f) - blue) < 0.01f, "Blue on the same line: " + SaiyanSpiritBomb.damageFor(p, 1f, 1f));
		com.projecthero.mod.saiyan.SaiyanForms.set(p, com.projecthero.mod.saiyan.SaiyanForm.MASTERED_UI);
		helper.assertTrue(SaiyanSpiritBomb.damageFor(p, 1f, 1f) == 1000f, "1000 at full Power");
		Zombie mid = target(helper, new Vec3(3.5, 3.0, 2.5));
		Zombie off = target(helper, new Vec3(5.5, 3.0, 6.5));
		boolean was = griefing(helper);
		griefing(helper, false);
		SaiyanSpiritBomb.detonateForTest(p, middle(mid), 1.5f, 1000f);
		Vec3 c = middle(off).add(1.0, 0.0, 0.0);
		SaiyanSpiritBomb.detonateForTest(p, c, 2.0f, 80f);
		griefing(helper, was);
		helper.assertTrue(Math.abs(1024f - mid.getHealth() - 1000f) < 1.0f, "the centre takes all 1000, no cap: " + (1024f - mid.getHealth()));
		double d = Math.max(0.0, middle(off).distanceTo(c) - off.getBbWidth() * 0.5);
		float want = 80f * SaiyanSpiritBomb.falloff(d / 2.0);
		helper.assertTrue(Math.abs(1024f - off.getHealth() - want) < 1.0f, "less off-centre: " + (1024f - off.getHealth()) + ", not " + want);
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void spiritbombSparesItsCaster(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, new Vec3(3.5, 2.0, 3.5));
		Zombie z = target(helper, new Vec3(5.0, 3.0, 3.5));
		float hp = p.getHealth();
		boolean was = griefing(helper);
		griefing(helper, false);
		SaiyanSpiritBomb.detonateForTest(p, p.getBoundingBox().getCenter(), 3f, 200f);
		griefing(helper, was);
		helper.assertTrue(p.getHealth() == hp && p.isAlive(), "the caster takes nothing: " + p.getHealth());
		helper.assertTrue(z.getHealth() < 1024f - 60f, "the zombie beside him does: " + z.getHealth());
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void spiritbombCratersOnlyWithMobGriefing(GameTestHelper helper) {
		for (int x = 1; x <= 6; x++) {
			for (int z = 1; z <= 6; z++) {
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
		helper.setBlock(new BlockPos(4, 1, 4), Blocks.BEDROCK);
		ServerPlayer p = saiyan(helper, new Vec3(6.5, 2.0, 6.5));
		Vec3 hit = helper.absoluteVec(new Vec3(3.5, 2.0, 3.5));
		boolean was = griefing(helper);
		griefing(helper, false);
		SaiyanSpiritBomb.detonateForTest(p, hit, 2.5f, 10f);
		griefing(helper, was);
		helper.assertBlockPresent(Blocks.STONE, new BlockPos(3, 1, 3));
		helper.assertBlockPresent(Blocks.STONE, new BlockPos(2, 1, 3));
		griefing(helper, true);
		SaiyanSpiritBomb.detonateForTest(p, hit, 2.5f, 10f);
		griefing(helper, was);
		helper.runAfterDelay(2, () -> {
			helper.assertBlockPresent(Blocks.AIR, new BlockPos(3, 1, 3));
			helper.assertBlockPresent(Blocks.AIR, new BlockPos(2, 1, 3));
			helper.assertBlockPresent(Blocks.BEDROCK, new BlockPos(4, 1, 4));
			helper.assertBlockPresent(Blocks.STONE, new BlockPos(6, 1, 6));
			helper.assertBlockPresent(Blocks.STONE, new BlockPos(1, 1, 6));
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, skyAccess = true, timeoutTicks = 120)
	public void spiritbombThrowStartsTheCooldown(GameTestHelper helper) {
		helper.assertTrue(SaiyanSpiritBomb.COOLDOWN == 3600 && SaiyanSpiritBomb.FIZZLE_COOLDOWN == 1800, "3 minutes (v0.18.7), a fizzle half");
		ServerPlayer p = saiyan(helper);
		p.setXRot(-60f); // up and away: out over the sky, nowhere near another test
		SaiyanSpiritBomb.press(p, true);
		int flying = SaiyanSpiritBomb.flightsInAir();
		helper.runAfterDelay(SaiyanSpiritBomb.RISE_TICKS + 2, () -> {
			SaiyanSpiritBomb.forceChargeForTest(p, 0.1f);
			SaiyanSpiritBomb.press(p, false);
			helper.assertTrue(SaiyanSpiritBomb.phase(p) == SaiyanSpiritBomb.THROW, "thrown");
			helper.assertTrue(SaiyanSpiritBomb.flightsInAir() > flying, "a bomb is in the air");
			int cd = SaiyanSpiritBomb.cooldownRemaining(p);
			helper.assertTrue(Math.abs(cd - SaiyanSpiritBomb.COOLDOWN) <= 1, "the full cooldown: " + cd);
		});
		helper.runAfterDelay(SaiyanSpiritBomb.RISE_TICKS + SaiyanSpiritBomb.THROW_TICKS + 5, () -> {
			helper.assertTrue(SaiyanSpiritBomb.phase(p) == SaiyanSpiritBomb.NONE, "the throw ends");
			helper.assertTrue(!SaiyanSpiritBomb.busy(p), "free again");
			SaiyanSpiritBomb.press(p, true);
			helper.assertTrue(SaiyanSpiritBomb.phase(p) == SaiyanSpiritBomb.NONE, "on cooldown: a second press does nothing");
			helper.succeed();
		});
	}

	/**
	 * v0.18.5 (user: "When holding the spirit bomb players can ... choose a form to transform into without throwing the spirit bomb ... unless
	 * they turn into a great ape"): entering a form keeps it held with its charge; becoming a Great Ape (or the Power Ball minigame) ends it.
	 */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, skyAccess = true, timeoutTicks = 120)
	public void spiritbombStaysHeldThroughAFormChangeButNotAnApe(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		com.projecthero.mod.saiyan.SaiyanForms.unlockAll(p, true);
		SaiyanSpiritBomb.press(p, true);
		float[] held = { 0f };
		helper.runAfterDelay(SaiyanSpiritBomb.RISE_TICKS + 6, () -> {
			helper.assertTrue(SaiyanSpiritBomb.phase(p) == SaiyanSpiritBomb.CHARGE, "charging");
			SaiyanSpiritBomb.forceChargeForTest(p, 0.6f);
			held[0] = SaiyanSpiritBomb.charge(p);
			helper.assertTrue(com.projecthero.mod.saiyan.SaiyanForms.pick(p, com.projecthero.mod.saiyan.SaiyanForm.SSJ_FULL), "the wheel pick goes through: " + com.projecthero.mod.saiyan.SaiyanForms.refusal(p, com.projecthero.mod.saiyan.SaiyanForm.SSJ_FULL));
			helper.assertTrue(com.projecthero.mod.saiyan.Saiyan.form(p) == com.projecthero.mod.saiyan.SaiyanForm.SSJ_FULL, "Full Power Super Saiyan");
			helper.assertTrue(SaiyanSpiritBomb.phase(p) == SaiyanSpiritBomb.CHARGE && Math.abs(SaiyanSpiritBomb.charge(p) - held[0]) < 1.0e-4f,
					"still held with the same charge: " + SaiyanSpiritBomb.charge(p));
		});
		helper.runAfterDelay(SaiyanSpiritBomb.RISE_TICKS + 10, () -> {
			helper.assertTrue(SaiyanSpiritBomb.phase(p) == SaiyanSpiritBomb.CHARGE && SaiyanSpiritBomb.charge(p) >= held[0],
					"a few ticks on it is still up and gathering: " + SaiyanSpiritBomb.charge(p));
			helper.assertTrue(SaiyanSpiritBomb.boost(p) > 1f, "and the form multiplies it");
			com.projecthero.mod.saiyan.SaiyanMoon.setTail(p, true);
			helper.assertTrue(com.projecthero.mod.saiyan.SaiyanApeControl.playScene(p, 0), "the Power Ball cutscene (the Great Ape change) starts");
		});
		helper.runAfterDelay(SaiyanSpiritBomb.RISE_TICKS + 13, () -> {
			helper.assertTrue(SaiyanSpiritBomb.phase(p) == SaiyanSpiritBomb.NONE, "the Great Ape change breaks it off");
			int cd = SaiyanSpiritBomb.cooldownRemaining(p);
			helper.assertTrue(Math.abs(cd - SaiyanSpiritBomb.FIZZLE_COOLDOWN) <= 4, "it fizzled (half the cooldown): " + cd);
			helper.assertTrue(!SaiyanSpiritBomb.endForChange(p), "nothing left to end");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, skyAccess = true, timeoutTicks = 120)
	public void spiritbombFizzlesWhenHitHard(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		SaiyanSpiritBomb.press(p, true);
		helper.runAfterDelay(SaiyanSpiritBomb.RISE_TICKS + 6, () -> {
			helper.assertTrue(SaiyanSpiritBomb.phase(p) == SaiyanSpiritBomb.CHARGE, "charging");
			// the check is on health lost in a tick (a fresh mock player is still spawn-invulnerable to hurt())
			p.setHealth(p.getHealth() - 10f);
		});
		helper.runAfterDelay(SaiyanSpiritBomb.RISE_TICKS + 8, () -> {
			helper.assertTrue(SaiyanSpiritBomb.phase(p) == SaiyanSpiritBomb.NONE, "a hard hit breaks the charge");
			int cd = SaiyanSpiritBomb.cooldownRemaining(p);
			helper.assertTrue(Math.abs(cd - SaiyanSpiritBomb.FIZZLE_COOLDOWN) <= 3, "half the cooldown: " + cd);
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, skyAccess = true, timeoutTicks = 120)
	public void spiritbombFizzlesWhenThePowerIsLost(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		SaiyanSpiritBomb.press(p, true);
		helper.runAfterDelay(SaiyanSpiritBomb.RISE_TICKS + 4, () -> {
			SaiyanState s = Saiyan.state(p).copy();
			s.hasPower = false;
			p.setAttached(ModAttachments.SAIYAN_STATE, s);
		});
		helper.runAfterDelay(SaiyanSpiritBomb.RISE_TICKS + 6, () -> {
			helper.assertTrue(SaiyanSpiritBomb.phase(p) == SaiyanSpiritBomb.NONE, "losing the power ends it");
			int cd = SaiyanSpiritBomb.cooldownRemaining(p);
			helper.assertTrue(Math.abs(cd - SaiyanSpiritBomb.FIZZLE_COOLDOWN) <= 3, "half the cooldown: " + cd);
			helper.assertTrue(!p.getAbilities().mayfly, "no flight left over");
			helper.succeed();
		});
	}
}
