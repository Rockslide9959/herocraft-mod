package com.projecthero.mod.gametest;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.PowerGrants;
import com.projecthero.mod.ultron.item.UltronItems;
import com.projecthero.mod.vision.Vision;
import com.projecthero.mod.vision.VisionAbilityManager;
import com.projecthero.mod.vision.VisionConfig;
import com.projecthero.mod.vision.VisionCradle;
import com.projecthero.mod.vision.VisionDamage;
import com.projecthero.mod.vision.VisionEntomb;
import com.projecthero.mod.vision.VisionFlight;
import com.projecthero.mod.vision.VisionMind;
import com.projecthero.mod.vision.VisionMoves;
import com.projecthero.mod.vision.VisionVeil;
import com.projecthero.mod.vision.data.VisionAttachments;
import com.projecthero.mod.vision.data.VisionState;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.3 Vision: the Cradle and the grant, the synthezoid body (health, resistance, immunities, no hunger), the Mind Stone bar (step
 * sizes), the Human Hologram, Phase Dash and Intangibility (nothing lands, he can't attack, the push-out),
 * Diamond Density, and the moves' costs and damage. Mock players are not ticked by the server, so the tests call the power's pieces
 * directly. Mob hits are asserted as ratios of the expected damage (the world may be on Hard); every mock player is discarded at the end.
 */
public class VisionGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper helper, double x, double z) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(x, 2.0, z));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		try { // a fresh mock player is spawn-protected
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	private static ServerPlayer vision(GameTestHelper helper, double x, double z) {
		ServerPlayer p = mock(helper, x, z);
		helper.assertTrue(Vision.grant(p), "the grant works");
		return p;
	}

	private static void edit(ServerPlayer p, java.util.function.Consumer<VisionState> change) {
		VisionState n = Vision.state(p).copy();
		change.accept(n);
		p.setAttached(VisionAttachments.STATE, n);
	}

	private static Zombie zombie(GameTestHelper helper, double x, double z, double maxHealth) {
		Zombie zb = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(x, 2.0, z));
		zb.getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealth);
		zb.setHealth((float) maxHealth);
		return zb;
	}

	private static void look(ServerPlayer p, LivingEntity at) {
		p.lookAt(EntityAnchorArgument.Anchor.EYES, at.position().add(0, at.getBbHeight() * 0.55, 0));
	}

	private static float ratio(float before, LivingEntity e, float expected) {
		return (before - e.getHealth()) / expected;
	}

	private static boolean near(float ratio) {
		return ratio > 0.85f && ratio < 1.15f;
	}

	private static boolean close(double a, double b) {
		return Math.abs(a - b) < 1.0e-3;
	}

	// ---------------------------------------------------------------- the power

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void cradleAwakensVisionAsThePrimary(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 1.5, 1.5);
		com.projecthero.mod.kryptonian.Kryptonian.grant(p);
		BlockPos cradle = helper.absolutePos(new BlockPos(3, 1, 3));
		helper.getLevel().setBlockAndUpdate(cradle, VisionCradle.CRADLE.defaultBlockState());
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND));
		helper.assertTrue(!VisionCradle.awaken(p, cradle, InteractionHand.MAIN_HAND) && !Vision.hasPower(p), "the Cradle needs the Mind Stone");
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(UltronItems.MIND_STONE));
		helper.assertTrue(VisionCradle.awaken(p, cradle, InteractionHand.MAIN_HAND), "the Mind Stone wakes the body");
		helper.assertTrue(Vision.hasPower(p) && HeroTiers.holdsHero(p, Vision.KEY), "Vision is a Hero-Tier power");
		helper.assertTrue(p.getMainHandItem().isEmpty(), "the stone is used up");
		helper.assertTrue(!com.projecthero.mod.kryptonian.Kryptonian.hasPower(p), "it replaced the Kryptonian (one Primary)");
		helper.assertTrue(!PowerGrants.missingHeroTiers(p).contains(Vision.KEY) && PowerGrants.NOT_FROM_SERUMS.contains(Vision.KEY),
				"random serums never give it");
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(UltronItems.MIND_STONE));
		helper.assertTrue(!VisionCradle.awaken(p, cradle, InteractionHand.MAIN_HAND) && !p.getMainHandItem().isEmpty(),
				"a second stone is refused and kept");
		helper.assertTrue(!Vision.grant(p), "a second grant is refused");
		Vision.revoke(p);
		helper.assertTrue(!Vision.hasPower(p) && p.getMaxHealth() == 20f, "revoked: no power, 20 health again");
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void synthezoidBody(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		helper.assertTrue(p.getMaxHealth() == 45f && p.getHealth() == 45f, "45 health, got " + p.getMaxHealth());
		helper.assertTrue(close(VisionDamage.reduced(p, 10f), 2f), "v0.18.7: 80% off every hit");
		var src = p.damageSources();
		helper.assertTrue(VisionDamage.immune(p, src.fall()) && VisionDamage.immune(p, src.drown()) && VisionDamage.immune(p, src.inWall())
				&& VisionDamage.immune(p, src.wither()), "no fall, drowning, suffocation or wither damage");
		helper.assertTrue(!VisionDamage.immune(p, src.generic()), "ordinary damage still lands (reduced)");
		p.getFoodData().setFoodLevel(3);
		p.getFoodData().setSaturation(5f);
		p.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 1));
		p.setAirSupply(0);
		Vision.tickBody(p);
		helper.assertTrue(p.getFoodData().getFoodLevel() == VisionConfig.FOOD_LEVEL && p.getFoodData().getSaturationLevel() == 0f,
				"no hunger: food held at 18, no saturation");
		helper.assertTrue(!p.hasEffect(MobEffects.POISON), "poison is cleared");
		helper.assertTrue(p.getAirSupply() == p.getMaxAirSupply(), "he never runs out of air");
		p.discard();
		helper.succeed();
	}

	/** v0.18.11 (user): the beam and Intangibility cost half: how long a full bar really lasts, drained tick by tick. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aFullBarLastsTwiceAsLong(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		float[][] costs = { { VisionConfig.BEAM_START_COST, VisionConfig.BEAM_COST_PER_SECOND, 15f, 18f },
				{ VisionConfig.PHASE_START_COST, VisionConfig.PHASE_DRAIN_PER_SECOND, 22f, 26f } };
		for (float[] c : costs) {
			Vision.setEnergy(p, VisionConfig.ENERGY_MAX);
			helper.assertTrue(Vision.spend(p, c[0]), "it starts");
			int ticks = 0;
			while (ticks < 2000 && Vision.drain(p, c[1])) {
				ticks++;
			}
			helper.assertTrue(ticks / 20f >= c[2] && ticks / 20f <= c[3], "a full bar lasts " + ticks / 20f + " s, wanted " + c[2] + " to " + c[3]);
		}
		Vision.revoke(p);
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void mindStoneBarRegenerates(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		Vision.setEnergy(p, 50f);
		float step = Vision.regenPerSecond(Vision.sun(p)) / 20f;
		Vision.tickBar(p, Vision.state(p));
		helper.assertTrue(close(Vision.energy(p), 50f + step), "one tick refills regen/20 (" + step + ")");
		helper.assertTrue(VisionConfig.REGEN_SUN > VisionConfig.REGEN_SHADE && VisionConfig.REGEN_SHADE > VisionConfig.REGEN_DARK,
				"faster in the sun, slower in the dark");
		edit(p, s -> s.intangible = true);
		float before = Vision.energy(p);
		Vision.tickBar(p, Vision.state(p));
		helper.assertTrue(close(Vision.energy(p), before), "no regeneration while something drains it");
		Vision.tickToggles(p);
		helper.assertTrue(close(Vision.energy(p), before - VisionConfig.PHASE_DRAIN_PER_SECOND / 20f), "Intangibility drains 4 a second");
		edit(p, s -> s.intangible = false);
		Vision.revoke(p);
		p.discard();
		helper.succeed();
	}

	// ---------------------------------------------------------------- H: the hologram

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void hologramTogglesAndPowersStillWork(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		Zombie zb = zombie(helper, 3.5, 1.5, 100);
		long now = helper.getLevel().getGameTime();
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.HOLOGRAM), "H projects the hologram");
		helper.assertTrue(Vision.hologram(p) && Vision.state(p).holoChangeAt == now, "the hologram is up, its shimmer starts now");
		helper.assertTrue(Vision.cooldownRemaining(p, VisionAbilityManager.HOLOGRAM) == VisionConfig.HOLOGRAM_TOGGLE_COOLDOWN, "a short cooldown");
		helper.assertTrue(close(Vision.energy(p), VisionConfig.ENERGY_MAX), "it's free");
		float before = zb.getHealth();
		VisionMoves.punchHit(p, zb);
		helper.assertTrue(near(ratio(before, zb, VisionConfig.PUNCH_DAMAGE)), "powers still work under the hologram");
		helper.assertTrue(Vision.hologram(p), "a move doesn't drop it (unlike Cyborg's)");
		Vision.clearCooldowns(p);
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.HOLOGRAM) && !Vision.hologram(p), "H again drops it");
		zb.discard();
		p.discard();
		helper.succeed();
	}

	// ---------------------------------------------------------------- X / Shift+V: phasing

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void phaseDashIsIntangible(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		Zombie zb = zombie(helper, 5.5, 5.5, 20);
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.DASH), "X dashes");
		helper.assertTrue(close(Vision.energy(p), VisionConfig.ENERGY_MAX - VisionConfig.DASH_COST), "8 energy");
		helper.assertTrue(Vision.dashing(p) && Vision.phased(p), "intangible during the dash");
		helper.assertTrue(close(VisionMoves.dashStep(), 2.0), "10 blocks over 5 ticks: 2 a tick");
		float hp = p.getHealth();
		boolean allowed = VisionDamage.allowDamage(p, p.damageSources().mobAttack(zb), 6f);
		helper.assertTrue(!allowed && p.getHealth() == hp, "a hit during the dash doesn't land");
		helper.assertTrue(VisionDamage.allowDamage(p, p.damageSources().genericKill(), 1f), "/kill still works");
		helper.assertTrue(!VisionMoves.use(p, VisionAbilityManager.DASH), "on cooldown (1 s)");
		zb.discard();
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void intangibilityBlocksHitsBothWays(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		Zombie zb = zombie(helper, 3.5, 1.5, 40);
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.PHASE) && Vision.intangible(p), "Shift+V: intangible");
		helper.assertTrue(close(Vision.energy(p), VisionConfig.ENERGY_MAX), "it drains over time, nothing up front (10 needed to start)");
		helper.assertTrue(!VisionDamage.allowDamage(p, p.damageSources().mobAttack(zb), 6f), "hits pass through him");
		float before = zb.getHealth();
		zb.hurt(p.damageSources().playerAttack(p), 6f);
		helper.assertTrue(zb.getHealth() == before, "his fists pass through too");
		look(p, zb);
		helper.assertTrue(!VisionMoves.use(p, VisionAbilityManager.PUNCH) && zb.getHealth() == before, "no attacks while phased");
		helper.assertTrue(Vision.wallPhasing(p), "he walks through walls");
		// v0.18.11: turning solid inside a wall pushes him out, and so does an empty bar
		BlockPos feet = p.blockPosition();
		helper.getLevel().setBlockAndUpdate(feet, Blocks.STONE.defaultBlockState());
		helper.getLevel().setBlockAndUpdate(feet.above(), Blocks.STONE.defaultBlockState());
		helper.assertTrue(Vision.insideWall(p), "standing in the stone");
		Vision.clearCooldowns(p);
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.PHASE) && !Vision.intangible(p) && !Vision.insideWall(p), "solid again, out of the wall");
		Vision.clearCooldowns(p);
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.PHASE) && Vision.intangible(p), "intangible again");
		p.moveTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
		helper.assertTrue(Vision.insideWall(p), "back in the stone");
		Vision.setEnergy(p, 0.1f);
		Vision.tickToggles(p);
		helper.assertTrue(!Vision.intangible(p) && !Vision.insideWall(p), "the bar ran dry: solid again, pushed out of the wall");
		helper.getLevel().setBlockAndUpdate(feet, Blocks.AIR.defaultBlockState());
		helper.getLevel().setBlockAndUpdate(feet.above(), Blocks.AIR.defaultBlockState());
		zb.discard();
		p.discard();
		helper.succeed();
	}

	// ---------------------------------------------------------------- Shift+C: Diamond Density

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void diamondDensityResists(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		VisionFlight.start(p);
		helper.assertTrue(Vision.isFlying(p), "flying");
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.DENSITY) && Vision.dense(p), "Shift+C: Diamond Density");
		helper.assertTrue(!Vision.isFlying(p), "too dense to fly: it drops him out of the sky");
		helper.assertTrue(close(VisionDamage.reduced(p, 10f), 1f), "v0.18.7: 90% off in all");
		helper.assertTrue(p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 1.0, "no knockback");
		helper.assertTrue(close(p.getAttributeValue(Attributes.ATTACK_DAMAGE), 1.0 + VisionConfig.MELEE_BONUS + VisionConfig.DENSITY_MELEE),
				"+6 melee on top of the +6");
		VisionFlight.toggle(p);
		helper.assertTrue(!Vision.isFlying(p), "flight won't start while dense");
		float before = Vision.energy(p);
		Vision.tickToggles(p);
		helper.assertTrue(close(Vision.energy(p), before - VisionConfig.DENSITY_DRAIN_PER_SECOND / 20f), "3 energy a second");
		Vision.clearCooldowns(p);
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.DENSITY) && !Vision.dense(p), "off again");
		helper.assertTrue(p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) < 1.0, "knockback back to normal");
		p.discard();
		helper.succeed();
	}

	// ---------------------------------------------------------------- the moves

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void mindStoneBeamDamage(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		Zombie zb = zombie(helper, 4.5, 1.5, 100);
		look(p, zb);
		float shot = zb.getHealth();
		helper.assertTrue(VisionMoves.startHold(p, VisionAbilityManager.BEAM) && !Vision.beaming(p), "R down: not a beam yet");
		VisionMoves.release(p, VisionAbilityManager.BEAM);
		helper.assertTrue(near(ratio(shot, zb, VisionConfig.SHOT_DAMAGE)) && close(Vision.energy(p), VisionConfig.ENERGY_MAX - VisionConfig.SHOT_COST), "let go at once: the quick shot, 9 for 4 energy");
		zb.invulnerableTime = 0;
		edit(p, s -> s.beam = true);
		float before = zb.getHealth();
		helper.assertTrue(VisionMoves.beamHit(p, zb), "a beam hit lands");
		helper.assertTrue(near(ratio(before, zb, VisionConfig.BEAM_DAMAGE)), "7 a hit");
		VisionMoves.release(p, VisionAbilityManager.BEAM);
		helper.assertTrue(!Vision.beaming(p) && Vision.cooldownRemaining(p, VisionAbilityManager.BEAM) == VisionConfig.BEAM_COOLDOWN,
				"release: off, 1.5 s cooldown");
		zb.discard();
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void densityDiveThroughATarget(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		Zombie zb = zombie(helper, 4.5, 4.5, 100);
		look(p, zb);
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.DIVE), "Shift+X: the dive");
		helper.assertTrue(close(Vision.energy(p), VisionConfig.ENERGY_MAX - VisionConfig.DIVE_COST), "25 energy");
		helper.assertTrue(VisionMoves.runOf(p).diveMode() == VisionMoves.DIVE_TARGET && Vision.phased(p), "at the target, phased the whole way");
		float before = zb.getHealth();
		VisionMoves.diveThrough(p, zb);
		helper.assertTrue(near(ratio(before, zb, VisionConfig.DIVE_DAMAGE)), "22 when he turns solid inside it");
		helper.assertTrue(zb.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "stunned");
		helper.assertTrue(VisionMoves.runOf(p).diveMode() == VisionMoves.DIVE_NONE, "the dive is over");
		helper.assertTrue(close(VisionMoves.meteorDamage(0), VisionConfig.METEOR_DAMAGE)
				&& close(VisionMoves.meteorDamage(10) - VisionMoves.meteorDamage(9), VisionConfig.METEOR_PER_BLOCK)
				&& close(VisionMoves.meteorDamage(200), VisionConfig.METEOR_DAMAGE + VisionConfig.METEOR_BONUS_MAX),
				"meteor drop: 14, +0.6 a block, at most +16");
		zb.discard();
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void phaseStrikeIgnoresArmour(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		Zombie zb = zombie(helper, 3.5, 1.5, 100);
		zb.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
		zb.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
		look(p, zb);
		float before = zb.getHealth();
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.STRIKE), "Shift+G: Phase Strike");
		helper.assertTrue(close(Vision.energy(p), VisionConfig.ENERGY_MAX - VisionConfig.STRIKE_COST), "15 energy");
		helper.assertTrue(near(ratio(before, zb, VisionConfig.STRIKE_DAMAGE)), "14 through diamond armour, got " + (before - zb.getHealth()));
		helper.assertTrue(zb.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && zb.hasEffect(MobEffects.WEAKNESS), "stunned");
		zb.discard();
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void energyCostsAndAreaMoves(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		Zombie a = zombie(helper, 3.5, 1.5, 100);
		Zombie b = zombie(helper, 5.5, 1.5, 100);
		// Shift+R: Solar Lance pays up front and charges
		Vision.setEnergy(p, VisionConfig.ENERGY_MAX);
		helper.assertTrue(VisionMoves.startHold(p, VisionAbilityManager.LANCE) && Vision.chargingLance(p), "Shift+R charges the lance");
		helper.assertTrue(close(Vision.energy(p), VisionConfig.ENERGY_MAX - VisionConfig.LANCE_COST), "30 energy");
		// the lance and Unleashed pierce a line
		a.setHealth(100f);
		b.setHealth(100f);
		a.invulnerableTime = 0;
		b.invulnerableTime = 0;
		Vec3 from = p.getEyePosition();
		Vec3 end = new Vec3(b.getX() + 2, b.getY() + 1.0, b.getZ());
		int hit = VisionMoves.unleashHit(p, new Vec3(from.x, a.getY() + 1.0, a.getZ()), end);
		helper.assertTrue(hit == 2, "Unleashed hits everything along the beam, hit " + hit);
		helper.assertTrue(near(ratio(100f, a, VisionConfig.UNLEASH_DAMAGE)) && near(ratio(100f, b, VisionConfig.UNLEASH_DAMAGE)), "7 each");
		// Shift+Z needs 80
		Vision.setEnergy(p, 79f);
		helper.assertTrue(!VisionMoves.use(p, VisionAbilityManager.UNLEASH) && !Vision.unleashing(p), "Unleashed needs 80 energy");
		Vision.setEnergy(p, VisionConfig.ENERGY_MAX);
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.UNLEASH) && Vision.unleashing(p), "Shift+Z: Unleashed");
		helper.assertTrue(close(Vision.energy(p), VisionConfig.ENERGY_MAX - VisionConfig.UNLEASH_COST), "80 energy");
		helper.assertTrue(!VisionMoves.use(p, VisionAbilityManager.VEIL), "nothing else while it channels");
		Vision.clearTransient(p);
		helper.assertTrue(!Vision.unleashing(p), "it ends with the transient state");
		a.discard();
		b.discard();
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void phaseStrikeLiftsThenThrowsOrBlasts(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		Zombie zb = zombie(helper, 3.5, 1.5, 100);
		look(p, zb);
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.STRIKE) && VisionMoves.gripped(p) == zb, "Shift+G lifts it");
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.PUNCH) && VisionMoves.gripped(p) == null, "G throws it");
		helper.assertTrue(zb.getDeltaMovement().length() > 1.5, "hurled");
		Vision.clearCooldowns(p);
		zb.setHealth(100f);
		zb.invulnerableTime = 0;
		look(p, zb);
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.STRIKE) && VisionMoves.gripped(p) == zb, "lifted again");
		float before = zb.getHealth();
		VisionMoves.startHold(p, VisionAbilityManager.BEAM);
		helper.assertTrue(VisionMoves.gripped(p) == null && near(ratio(before, zb, VisionConfig.HOLD_BLAST_DAMAGE)), "R: 22 point-blank");
		Zombie big = zombie(helper, 3.5, 3.5, 300);
		helper.assertTrue(!VisionMoves.grippable(p, big), "a boss-sized creature is never lifted");
		zb.discard();
		big.discard();
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void comboRunsLightPhasedSlam(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		Zombie zb = zombie(helper, 3.5, 1.5, 140);
		float[] want = { VisionConfig.COMBO_LIGHT_DAMAGE, VisionConfig.COMBO_PHASED_DAMAGE, VisionConfig.PUNCH_DAMAGE };
		for (int i = 0; i < 3; i++) {
			look(p, zb);
			helper.assertTrue(VisionMoves.comboStep(p) == i, "hit " + (i + 1) + " is next");
			float before = zb.getHealth();
			zb.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
			helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.PUNCH) && near(ratio(before, zb, want[i])), "hit " + (i + 1) + ": " + (before - zb.getHealth()));
			helper.assertTrue(zb.getDeltaMovement().horizontalDistance() > 0.1 == (i == 2), "only the slam pushes it: " + zb.getDeltaMovement());
			helper.assertTrue(Vision.cooldownRemaining(p, VisionAbilityManager.PUNCH) == (i == 2 ? VisionConfig.PUNCH_COOLDOWN : VisionConfig.COMBO_GAP), "its cooldown");
			Vision.clearCooldowns(p);
		}
		helper.assertTrue(VisionMoves.comboStep(p) == 0, "then it starts over");
		zb.discard();
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void mindControlTurnsAMobAndLetsItGo(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		Zombie zb = zombie(helper, 3.5, 1.5, 40);
		Zombie boss = zombie(helper, 5.5, 5.5, 300);
		ServerPlayer other = mock(helper, 5.5, 1.5);
		helper.assertTrue(!VisionMind.controllable(p, boss) && !VisionMind.controllable(p, other), "never a boss or a player");
		look(p, zb);
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.MIND) && VisionMoves.controlled(p) == zb, "Z controls it");
		helper.assertTrue(p.getUUID().equals(VisionMind.controller(zb)) && !HeroTargets.canHarm(p, zb), "his own attacks leave it alone");
		helper.assertTrue(!VisionDamage.allowDamage(p, p.damageSources().mobAttack(zb), 6f), "it can't hurt him");
		net.minecraft.nbt.CompoundTag saved = zb.saveWithoutId(new net.minecraft.nbt.CompoundTag());
		helper.assertTrue(!saved.toString().contains("vision_controller"), "never saved: a restart frees it");
		Vision.clearTransient(p); // death, log-out, another world
		helper.assertTrue(VisionMind.controller(zb) == null && zb.getTarget() == null && HeroTargets.canHarm(p, zb), "its own mind again");
		zb.discard();
		boss.discard();
		other.discard();
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void entombSinksAndGivesBack(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		helper.setBlock(new BlockPos(4, 1, 1), net.minecraft.world.level.block.Blocks.STONE); // the test room has no floor under y 2
		Zombie zb = zombie(helper, 4.5, 1.5, 100);
		zb.setOnGround(true);
		double y = zb.getY();
		BlockPos under = zb.getOnPos();
		var block = helper.getLevel().getBlockState(under);
		look(p, zb);
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.ENTOMB) && VisionEntomb.entombed(zb), "C entombs it");
		helper.assertTrue(!zb.hurt(zb.damageSources().inWall(), 5f), "the ground never suffocates it");
		helper.assertTrue(zb.saveWithoutId(new net.minecraft.nbt.CompoundTag()).toString().contains("vision_entombed_y"), "its height is saved");
		zb.setPos(zb.getX(), y - 1.0, zb.getZ());
		Vision.clearTransient(p);
		helper.assertTrue(!VisionEntomb.entombed(zb) && close(zb.getY(), y), "back on top when he lets go");
		helper.assertTrue(helper.getLevel().getBlockState(under) == block, "no block changed");
		helper.assertTrue(VisionConfig.ENTOMB_PLAYER_TICKS <= 40, "a player is held only for a moment");
		zb.discard();
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void phaseVeilProtectsHimAndHisPets(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		var wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, new Vec3(3.5, 2.0, 1.5));
		wolf.tame(p);
		Zombie zb = zombie(helper, 5.5, 1.5, 100);
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.VEIL), "V: the veil");
		helper.assertTrue(VisionVeil.veiled(p) && VisionVeil.veiled(wolf) && !VisionVeil.veiled(zb), "him and his wolf, not the zombie");
		helper.assertTrue(!wolf.hurt(wolf.damageSources().mobAttack(zb), 4f), "the wolf can't be hurt");
		float before = zb.getHealth();
		VisionMoves.punchHit(p, zb);
		helper.assertTrue(zb.getHealth() < before, "he can still attack");
		wolf.discard();
		zb.discard();
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void lanceQuakeAndPhaseStun(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		Zombie zb = zombie(helper, 3.5, 1.5, 100);
		helper.assertTrue(close(VisionMoves.lanceDamage(0), 20) && close(VisionMoves.lanceDamage(VisionConfig.LANCE_FULL_TICKS), 40)
				&& VisionMoves.lanceDamage(26) > 20 && VisionMoves.lanceDamage(26) < 40, "20 to 40 with the charge");
		helper.assertTrue(close(VisionMoves.quakeDamage(4), 8) && close(VisionMoves.quakeDamage(500), VisionConfig.QUAKE_MAX_DAMAGE), "6 + 0.5 a block, up to 16");
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.PHASE), "intangible");
		helper.assertTrue(!VisionDamage.allowDamage(p, p.damageSources().mobAttack(zb), 6f) && zb.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "whoever strikes him is dazed");
		zb.discard();
		p.discard();
		helper.succeed();
	}

	/** A save from before v0.18.11 (no marks, cooldowns of moves that are gone) loads and is cleaned on joining. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void oldSavesLoad(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		try {
			var tag = net.minecraft.nbt.TagParser.parseTag("{has_power:1b,energy:55f,hologram:1b,ability_ready_at:{mind_pulse:999999L,grip:999999L,phase_dash:5L}}");
			p.setAttached(VisionAttachments.STATE, VisionState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).getOrThrow());
		} catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
			throw new IllegalStateException(e);
		}
		Vision.onPlayerJoin(p);
		VisionState s = Vision.state(p);
		helper.assertTrue(s.hasPower && close(s.energy, 55) && s.hologram, "power, energy and hologram kept");
		helper.assertTrue(!s.abilityReadyAt.containsKey("mind_pulse") && !s.abilityReadyAt.containsKey("grip") && s.abilityReadyAt.containsKey("phase_dash"),
				"only the gone moves' cooldowns are dropped");
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void keysFollowTheHouseRules(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		helper.assertTrue(VisionAbilityManager.DASH.equals(VisionAbilityManager.moveFor(com.projecthero.mod.hero.AbilitySlot.SLOT_3, false))
				&& VisionAbilityManager.DIVE.equals(VisionAbilityManager.moveFor(com.projecthero.mod.hero.AbilitySlot.SLOT_3, true)),
				"X = Phase Dash, Shift+X = Density Dive");
		helper.assertTrue(VisionAbilityManager.VEIL.equals(VisionAbilityManager.moveFor(com.projecthero.mod.hero.AbilitySlot.SLOT_5, false)), "V = Phase Veil");
		VisionAbilityManager.pressHologram(p);
		helper.assertTrue(Vision.hologram(p), "H = the hologram when Vision has the keys");
		Vision.clearCooldowns(p);
		var exp = p.getAttachedOrCreate(com.projecthero.mod.attachment.ModAttachments.EXPERIMENTAL_STATE);
		String was = exp.activePower;
		exp.activePower = "power_02_laser_vision";
		VisionAbilityManager.pressHologram(p);
		helper.assertTrue(Vision.hologram(p), "with another power selected H is not his");
		exp.activePower = was;
		helper.assertTrue(VisionAbilityManager.idsOf(com.projecthero.mod.hero.AbilitySlot.SLOT_7).length == 0
				&& VisionAbilityManager.idsOf(com.projecthero.mod.hero.AbilitySlot.SLOT_8).length == 0, "H and N are not ability slots of his");
		p.hurt(p.damageSources().source(DamageTypes.FALL), 10f);
		helper.assertTrue(p.getHealth() == p.getMaxHealth(), "no fall damage");
		p.discard();
		helper.succeed();
	}
}
