package com.projecthero.mod.gametest;

import com.projecthero.mod.galactus.item.GalactusItems;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.PowerGrants;
import com.projecthero.mod.kryptonian.Kryptonian;
import com.projecthero.mod.silversurfer.SilverSurfer;
import com.projecthero.mod.silversurfer.SilverSurferAbilities;
import com.projecthero.mod.silversurfer.SilverSurferAttachments;
import com.projecthero.mod.silversurfer.SilverSurferConfig;
import com.projecthero.mod.silversurfer.SilverSurferFlight;
import com.projecthero.mod.silversurfer.SilverSurferStatues;
import com.projecthero.mod.silversurfer.data.SilverSurferState;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.1 Silver Surfer: the board grant (and the one-Primary rule), the flight numbers, the Power Cosmic's cost and refill,
 * the passives, and smoke tests of the moves (Transmutation's freeze / shatter included). Mock players are not ticked by
 * the server, so tests over time drive {@link SilverSurfer#tick} ({@link #pump}).
 */
public class SilverSurferGameTests implements FabricGameTest {
	private static final float EPS = 0.6f;

	private static ServerPlayer mock(GameTestHelper helper, double x, double y, double z) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
		p.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
		p.setYHeadRot(0f);
		try {
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	/** The Surfer, full Power Cosmic, facing +Z. */
	private static ServerPlayer surfer(GameTestHelper helper, double x, double y, double z) {
		ServerPlayer p = mock(helper, x, y, z);
		SilverSurfer.grant(p);
		SilverSurferState n = SilverSurfer.state(p).copy();
		n.animId = SilverSurferState.ANIM_NONE;
		p.setAttached(SilverSurferAttachments.STATE, n);
		p.removeAllEffects();
		return p;
	}

	private static void pump(GameTestHelper helper, ServerPlayer p) {
		helper.onEachTick(() -> {
			p.tickCount++;
			SilverSurfer.tick(p);
		});
	}

	private static void floor(GameTestHelper helper) {
		for (int x = 0; x <= 7; x++) {
			for (int z = 0; z <= 7; z++) {
				helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState(), 3);
			}
		}
	}

	private static <T extends Mob> T mob(GameTestHelper helper, EntityType<T> type, double x, double y, double z, double health) {
		helper.getLevel().getServer().setDifficulty(Difficulty.HARD, true);
		T m = type.create(helper.getLevel());
		Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
		m.moveTo(at.x, at.y, at.z, 180.0f, 0.0f);
		m.setNoAi(true);
		m.setPersistenceRequired();
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
		m.setHealth((float) health);
		if (m.getAttribute(Attributes.ARMOR) != null) {
			m.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		}
		m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
		helper.getLevel().addFreshEntity(m);
		return m;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void boardRightClickGrantsAndClaimsPrimary(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 2.5, 2.0, 2.5);
		helper.assertTrue(HeroTiers.HERO_KEYS.contains("silver_surfer") && PowerGrants.HERO_TIER_KEYS.contains("silver_surfer"),
				"silver_surfer is a Hero-Tier key");
		Kryptonian.grant(p);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GalactusItems.SURFBOARD));
		p.getMainHandItem().use(helper.getLevel(), p, InteractionHand.MAIN_HAND);
		helper.assertTrue(SilverSurfer.hasPower(p), "right-click: the Power Cosmic floods in");
		helper.assertTrue(!Kryptonian.hasPower(p) && HeroTiers.heroCount(p) == 1, "the Surfer replaced the Kryptonian (one Primary)");
		helper.assertTrue(p.getMainHandItem().isEmpty(), "the board bonded to him (used up)");
		helper.assertTrue(SilverSurfer.cosmic(p) == SilverSurferConfig.COSMIC_MAX, "a full Power Cosmic");
		// a second board: already the Surfer, it calls the board under his feet and stays
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GalactusItems.SURFBOARD));
		p.getMainHandItem().use(helper.getLevel(), p, InteractionHand.MAIN_HAND);
		helper.assertTrue(SilverSurfer.surfing(p) && p.getAbilities().mayfly, "surfing, flight lent");
		helper.assertTrue(p.getMainHandItem().is(GalactusItems.SURFBOARD), "the spare board is kept");
		SilverSurferFlight.stop(p, false);
		helper.assertTrue(!SilverSurfer.surfing(p) && !p.getAbilities().mayfly, "off the board: flight taken back");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void boardHasAnEndgameRecipe(GameTestHelper helper) {
		var recipe = helper.getLevel().getRecipeManager().byKey(com.projecthero.mod.ProjectHeroMod.id("silver_surfer_board"));
		helper.assertTrue(recipe.isPresent(), "the board recipe");
		helper.assertTrue(recipe.get().value().getResultItem(helper.getLevel().registryAccess()).is(GalactusItems.SURFBOARD), "makes the board");
		boolean star = false;
		for (var ing : recipe.get().value().getIngredients()) {
			star |= ing.test(new ItemStack(Items.NETHER_STAR));
		}
		helper.assertTrue(star, "it takes a Nether Star");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void fastestFlightNumbers(GameTestHelper helper) {
		helper.assertTrue(Math.abs(SilverSurferFlight.tune(20.0, true).forcedForward() * 20.0 - 150.0) < 1.0e-6, "Light-Speed 150 b/s");
		for (com.projecthero.mod.flight.FlightSpeeds f : com.projecthero.mod.flight.FlightSpeeds.values()) {
			helper.assertTrue(f == com.projecthero.mod.flight.FlightSpeeds.SILVER_SURFER || f.sprint < com.projecthero.mod.flight.FlightSpeeds.SILVER_SURFER.sprint && f.boost < com.projecthero.mod.flight.FlightSpeeds.SILVER_SURFER.boost, "faster than " + f);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void lightSpeedCallsTheBoardAndCosts(GameTestHelper helper) {
		ServerPlayer p = surfer(helper, 2.5, 2.0, 2.5);
		SilverSurferAbilities.lightSpeed(p);
		helper.assertTrue(SilverSurfer.surfing(p) && SilverSurfer.lightSpeed(p), "on the board, at Light-Speed");
		helper.assertTrue(Math.abs(SilverSurfer.cosmic(p) - (SilverSurferConfig.COSMIC_MAX - SilverSurferConfig.LIGHT_SPEED_COST)) < 0.01, "35 spent");
		helper.assertTrue(SilverSurfer.cooldownRemaining(p, SilverSurferAbilities.LIGHT_SPEED) == SilverSurferConfig.LIGHT_SPEED_COOLDOWN, "20 s cooldown");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void cosmicBoltHitsForSeven(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = surfer(helper, 3.5, 2.0, 1.5);
		Zombie z = mob(helper, EntityType.ZOMBIE, 3.5, 2.0, 6.5, 100);
		pump(helper, p);
		SilverSurferAbilities.pressBlast(p);
		SilverSurferAbilities.releaseBlast(p);
		helper.assertTrue(Math.abs(SilverSurfer.cosmic(p) - (SilverSurferConfig.COSMIC_MAX - SilverSurferConfig.BOLT_COST)) < 0.01, "the bolt's cost spent");
		helper.assertTrue(SilverSurfer.cooldownRemaining(p, SilverSurferAbilities.BLAST) > 0, "on cooldown");
		helper.runAfterDelay(6, () -> {
			float taken = 100f - z.getHealth();
			helper.assertTrue(Math.abs(taken - SilverSurferConfig.BOLT_DAMAGE) < EPS, "the bolt's damage, took " + taken);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void cosmicNovaHitsAround(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = surfer(helper, 3.5, 2.0, 3.5);
		Zombie near = mob(helper, EntityType.ZOMBIE, 3.5, 2.0, 5.0, 100);
		pump(helper, p);
		SilverSurferAbilities.nova(p);
		helper.runAfterDelay(12, () -> {
			float taken = 100f - near.getHealth();
			helper.assertTrue(taken >= SilverSurferConfig.NOVA_DAMAGE_EDGE - EPS && taken <= SilverSurferConfig.NOVA_DAMAGE_CENTRE + EPS,
					"edge..centre, took " + taken);
			helper.assertTrue(SilverSurfer.cooldownRemaining(p, SilverSurferAbilities.NOVA) > 0, "on cooldown");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void cosmicDashBlinksAndHits(GameTestHelper helper) {
		ServerPlayer p = surfer(helper, 3.5, 2.0, 1.0);
		Zombie z = mob(helper, EntityType.ZOMBIE, 3.5, 2.0, 5.0, 100);
		double z0 = p.getZ();
		SilverSurferAbilities.dash(p);
		// the gametest cage is 8 blocks across: the 30-block dash stops at its barrier wall, past the zombie
		helper.assertTrue(p.getZ() - z0 > 4.0, "blinked forward through the zombie, moved " + (p.getZ() - z0));
		helper.assertTrue(Math.abs((100f - z.getHealth()) - SilverSurferConfig.DASH_DAMAGE) < EPS, "the dash's damage to what it passed");
		helper.assertTrue(Math.abs(SilverSurfer.cosmic(p) - (SilverSurferConfig.COSMIC_MAX - SilverSurferConfig.DASH_COST)) < 0.01, "the dash's cost spent");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void transmutationFreezesThenShatters(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = surfer(helper, 3.5, 2.0, 1.5);
		Zombie z = mob(helper, EntityType.ZOMBIE, 3.5, 2.0, 5.5, 100);
		SilverSurferAbilities.transmute(p);
		helper.assertTrue(SilverSurferStatues.isStatue(z), "turned to silver");
		helper.assertTrue(z.getHealth() == 100f, "the change itself does no harm");
		helper.assertTrue(z.hurt(helper.getLevel().damageSources().playerAttack(p), 2f) || true, "hit");
		float taken = 100f - z.getHealth();
		helper.assertTrue(Math.abs(taken - (2f + SilverSurferConfig.SHATTER_BONUS)) < EPS, "the hit shatters it for the bonus, took " + taken);
		helper.assertFalse(SilverSurferStatues.isStatue(z), "shattered");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void bossesAreOnlySlowedByTransmutation(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = surfer(helper, 3.5, 2.0, 1.5);
		Zombie boss = mob(helper, EntityType.ZOMBIE, 3.5, 2.0, 5.5, 600);
		SilverSurferAbilities.transmute(p);
		helper.assertFalse(SilverSurferStatues.isStatue(boss), "a boss is never frozen");
		helper.assertTrue(boss.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "only slowed");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void powerCosmicSpendsAndRefills(GameTestHelper helper) {
		ServerPlayer p = surfer(helper, 2.5, 2.0, 2.5);
		SilverSurfer.setCosmic(p, 10f);
		SilverSurferAbilities.nova(p);
		helper.assertTrue(SilverSurfer.cosmic(p) == 10f && SilverSurfer.cooldownRemaining(p, SilverSurferAbilities.NOVA) == 0,
				"not enough: nothing spent, no cooldown");
		float rate = SilverSurfer.regenPerSecond(p);
		helper.assertTrue(rate == SilverSurferConfig.COSMIC_REGEN, "the flat rate (v0.18.8)");
		pump(helper, p);
		helper.runAfterDelay(21, () -> {
			float now = SilverSurfer.cosmic(p);
			helper.assertTrue(now >= 10f + rate * 0.7f, "refilled about " + rate + " in a second, at " + now);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void passivesNoFallFireOrDrowning(GameTestHelper helper) {
		ServerPlayer p = surfer(helper, 2.5, 2.0, 2.5);
		float hp = p.getHealth();
		p.hurt(p.damageSources().fall(), 8f);
		helper.assertTrue(p.getHealth() == hp, "no fall damage");
		p.hurt(p.damageSources().inFire(), 4f);
		p.hurt(p.damageSources().lava(), 4f);
		helper.assertTrue(p.getHealth() == hp, "no fire or lava");
		p.hurt(p.damageSources().drown(), 4f);
		p.hurt(p.damageSources().inWall(), 4f);
		helper.assertTrue(p.getHealth() == hp, "no drowning or suffocation");
		SilverSurfer.tick(p);
		helper.assertTrue(p.hasEffect(MobEffects.REGENERATION), "Regeneration");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void molecularPhaseCantBeHit(GameTestHelper helper) {
		ServerPlayer p = surfer(helper, 2.5, 2.0, 2.5);
		SilverSurferAbilities.phase(p);
		helper.assertTrue(SilverSurfer.phasing(p), "phased");
		float hp = p.getHealth();
		p.hurt(p.damageSources().generic(), 6f);
		helper.assertTrue(p.getHealth() == hp, "nothing lands while phased");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void barrierSoaksFromTheFront(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = surfer(helper, 3.5, 2.0, 1.5);
		Zombie z = mob(helper, EntityType.ZOMBIE, 3.5, 2.0, 3.5, 100);
		SilverSurferAbilities.raiseBarrier(p);
		helper.assertTrue(SilverSurfer.barrierUp(p), "the barrier stands");
		float hp = p.getHealth();
		p.hurt(helper.getLevel().damageSources().mobAttack(z), 6f);
		helper.assertTrue(p.getHealth() == hp, "a hit from the front is soaked");
		helper.assertTrue(SilverSurfer.state(p).barrierHp < SilverSurferConfig.BARRIER_HP, "and wears the barrier down");
		SilverSurferAbilities.lowerBarrier(p);
		helper.assertTrue(!SilverSurfer.barrierUp(p) && SilverSurfer.cooldownRemaining(p, SilverSurferAbilities.BARRIER) > 0, "lowered, cooldown");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void revokeClearsEverything(GameTestHelper helper) {
		ServerPlayer p = surfer(helper, 2.5, 2.0, 2.5);
		SilverSurferFlight.start(p);
		SilverSurfer.revoke(p);
		helper.assertTrue(!SilverSurfer.hasPower(p) && !p.getAbilities().mayfly, "power and lent flight gone");
		helper.succeed();
	}

	/** v0.17.1 (user): no armour, a melee bonus; v0.18.11 (user): 80% less damage (was 90%) and Regeneration I (was II), all the time. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void powerCosmicArmourRules(GameTestHelper helper) {
		ServerPlayer p = surfer(helper, 3.5, 2.0, 3.5);
		p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE));
		SilverSurfer.tick(p);
		helper.assertTrue(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty(), "no armour on the Surfer");
		helper.assertTrue(p.getInventory().contains(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE)),
				"it went back into the inventory");
		helper.assertTrue(p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) >= 1.0 + SilverSurferConfig.MELEE_BONUS - 0.01,
				"the melee bonus");
		net.minecraft.world.effect.MobEffectInstance regen = p.getEffect(MobEffects.REGENERATION);
		helper.assertTrue(regen != null && regen.getAmplifier() == 0, "Regeneration I");
		p.removeEffect(MobEffects.REGENERATION);
		p.setHealth(20f);
		p.invulnerableTime = 0;
		p.hurt(helper.getLevel().damageSources().generic(), 10f);
		helper.assertTrue(Math.abs((20f - p.getHealth()) - 2f) < 0.05f, "a 10-damage hit takes 2, took " + (20f - p.getHealth()));
		helper.runAfterDelay(2, () -> { // (his tick runs once a game tick)
			SilverSurfer.tick(p);
			helper.assertTrue(p.hasEffect(MobEffects.REGENERATION), "all the time: it comes straight back");
			helper.succeed();
		});
	}

	// ================================================================ v0.18.8 revamp

	/** v0.18.8 (user): one flat refill everywhere -- a roof over his head changes nothing, and every 5-tick step is a quarter of it. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void powerCosmicRefillIsFlat(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = surfer(helper, 3.5, 2.0, 3.5);
		float open = SilverSurfer.regenPerSecond(p);
		helper.getLevel().setBlock(helper.absolutePos(new BlockPos(3, 4, 3)), Blocks.STONE.defaultBlockState(), 3);
		float covered = SilverSurfer.regenPerSecond(p);
		helper.assertTrue(open == SilverSurferConfig.COSMIC_REGEN && covered == SilverSurferConfig.COSMIC_REGEN, "4 a second, sky or not: " + open + " / " + covered);
		SilverSurfer.setCosmic(p, 10f);
		float[] last = { 10f };
		int[] steps = { 0 };
		helper.onEachTick(() -> {
			p.tickCount++;
			SilverSurfer.tick(p);
			float now = SilverSurfer.cosmic(p);
			if (now != last[0]) {
				float step = now - last[0];
				helper.assertTrue(Math.abs(step - SilverSurferConfig.COSMIC_REGEN / 4f) < 0.01f, "each refill step is a quarter of 4, got " + step);
				steps[0]++;
				last[0] = now;
			}
		});
		helper.runAfterDelay(40, () -> {
			helper.assertTrue(steps[0] >= 4, "it kept refilling under the roof, steps " + steps[0]);
			helper.succeed();
		});
	}

	/** v0.18.8 (user): hold G -- the board circles him and cuts what is close, each creature at most once every 10 ticks. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void boardOrbitCutsWhatIsClose(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = surfer(helper, 3.5, 2.0, 3.5);
		Zombie z = mob(helper, EntityType.ZOMBIE, 3.5, 2.0, 5.5, 200);
		pump(helper, p);
		SilverSurferAbilities.pressBoard(p);
		helper.runAfterDelay(SilverSurferConfig.HOLD_TICKS + 2, () -> {
			helper.assertTrue(SilverSurferAbilities.running(p, SilverSurferAbilities.ORBIT), "holding G set the board circling");
			helper.assertTrue(SilverSurfer.cooldownRemaining(p, SilverSurferAbilities.BOARD) == 0, "not the Board Strike");
			// the refill steps once every 5 ticks, so up to one step may land between the spend and this check
			float left = SilverSurfer.cosmic(p) - (SilverSurferConfig.COSMIC_MAX - SilverSurferConfig.ORBIT_COST);
			helper.assertTrue(left > -0.3f && left < SilverSurferConfig.COSMIC_REGEN / 4f + 0.3f, "its cost spent, " + left);
			SilverSurferAbilities.releaseBoard(p); // letting go after the hold does nothing more
			helper.assertTrue(SilverSurfer.cooldownRemaining(p, SilverSurferAbilities.BOARD) == 0, "the release threw nothing");
		});
		helper.runAfterDelay(SilverSurferConfig.HOLD_TICKS + 32, () -> {
			float taken = 200f - z.getHealth();
			float hits = taken / SilverSurferConfig.ORBIT_DAMAGE;
			helper.assertTrue(hits >= 1f - 0.03f && Math.abs(hits - Math.round(hits)) < 0.03f, "cut in whole hits, took " + taken);
			helper.assertTrue(Math.round(hits) <= 30 / SilverSurferConfig.ORBIT_HIT_INTERVAL + 1, "at most once every 10 ticks, hits " + hits);
			helper.succeed();
		});
	}

	/** v0.18.8 (user, "pull them in"): the orbit draws creatures in to the ring and never shoves them out; bosses are never pulled. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void boardOrbitPullsInNeverOut(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = surfer(helper, 3.5, 2.0, 3.5);
		Zombie inside = mob(helper, EntityType.ZOMBIE, 3.5, 2.0, 5.5, 200);
		Zombie outside = mob(helper, EntityType.ZOMBIE, 7.2, 2.0, 3.5, 200);
		Zombie boss = mob(helper, EntityType.ZOMBIE, 0.2, 2.0, 3.5, 600);
		Vec3 c = p.position();
		double start = Math.hypot(inside.getX() - c.x, inside.getZ() - c.z);
		double[] worstOut = { -1.0 };
		helper.onEachTick(() -> {
			p.tickCount++;
			SilverSurfer.tick(p);
			// v0.18.8: the cut never shoves a creature out of the ring (the old knockback gave about 0.35 a hit)
			Vec3 d = new Vec3(inside.getX() - c.x, 0, inside.getZ() - c.z).normalize();
			Vec3 iv = inside.getDeltaMovement();
			worstOut[0] = Math.max(worstOut[0], iv.x * d.x + iv.z * d.z);
		});
		SilverSurferAbilities.boardOrbit(p);
		helper.runAfterDelay(6, () -> {
			Vec3 outDir = new Vec3(outside.getX() - c.x, 0, outside.getZ() - c.z).normalize();
			Vec3 v = outside.getDeltaMovement();
			helper.assertTrue(v.x * outDir.x + v.z * outDir.z < -0.01, "a creature outside the ring is drawn in, " + v);
			Vec3 bossDir = new Vec3(boss.getX() - c.x, 0, boss.getZ() - c.z).normalize();
			Vec3 bv = boss.getDeltaMovement();
			helper.assertTrue(bv.x * bossDir.x + bv.z * bossDir.z > -0.01, "the boss is never pulled, " + bv);
		});
		helper.runAfterDelay(40, () -> {
			double now = Math.hypot(inside.getX() - c.x, inside.getZ() - c.z);
			helper.assertTrue(now <= start + 0.05, "a creature in the ring ends up no further out: " + start + " -> " + now);
			helper.assertTrue(worstOut[0] < 0.02, "no outward shove on any tick, worst " + worstOut[0]);
			float hits = (200f - inside.getHealth()) / SilverSurferConfig.ORBIT_DAMAGE;
			helper.assertTrue(hits >= 2f - 0.03f && Math.abs(hits - Math.round(hits)) < 0.03f, "it keeps taking whole hits, " + hits);
			helper.assertTrue(600f - boss.getHealth() > 0f || Math.hypot(boss.getX() - c.x, boss.getZ() - c.z) > SilverSurferConfig.ORBIT_RADIUS
					+ SilverSurferConfig.ORBIT_REACH, "a boss in reach still takes the damage");
			helper.succeed();
		});
	}

	/** v0.18.8: a quick tap of G is still the Board Strike. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void tapGIsStillTheBoardStrike(GameTestHelper helper) {
		ServerPlayer p = surfer(helper, 3.5, 2.0, 3.5);
		SilverSurferAbilities.pressBoard(p);
		SilverSurferAbilities.releaseBoard(p);
		helper.assertTrue(SilverSurfer.cooldownRemaining(p, SilverSurferAbilities.BOARD) > 0, "the Board Strike went off");
		helper.assertTrue(SilverSurfer.cooldownRemaining(p, SilverSurferAbilities.ORBIT) == 0, "no orbit");
		helper.assertTrue(Math.abs(SilverSurfer.cosmic(p) - (SilverSurferConfig.COSMIC_MAX - SilverSurferConfig.BOARD_COST)) < 0.01, "its cost spent");
		helper.succeed();
	}

	/** v0.18.8 (user): hold Z -- the Gravity Well drags enemies to the point, then collapses for 30; a boss takes it but is never pulled. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void gravityWellPullsThenCollapses(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = surfer(helper, 3.5, 2.0, 0.6);
		Zombie aim = mob(helper, EntityType.ZOMBIE, 3.5, 2.0, 5.0, 100);
		Zombie side = mob(helper, EntityType.ZOMBIE, 6.5, 2.0, 6.5, 100);
		Zombie boss = mob(helper, EntityType.ZOMBIE, 0.8, 2.0, 6.5, 600);
		Vec3 centre = aim.position().add(0, aim.getBbHeight() * 0.5, 0);
		pump(helper, p);
		SilverSurferAbilities.pressNova(p);
		helper.runAfterDelay(SilverSurferConfig.HOLD_TICKS + 4, () -> {
			helper.assertTrue(SilverSurferAbilities.running(p, SilverSurferAbilities.WELL), "holding Z opened the Gravity Well");
			helper.assertTrue(SilverSurfer.cooldownRemaining(p, SilverSurferAbilities.NOVA) == 0, "not the Nova");
			Vec3 toCentre = centre.subtract(side.position());
			helper.assertTrue(side.getDeltaMovement().dot(toCentre) > 0.0, "a creature is dragged toward the point");
			Vec3 bossTo = centre.subtract(boss.position());
			helper.assertTrue(boss.getDeltaMovement().dot(bossTo) < 0.05, "the boss is never pulled");
		});
		helper.runAfterDelay(SilverSurferConfig.HOLD_TICKS + SilverSurferConfig.WELL_TICKS + 6, () -> {
			helper.assertFalse(SilverSurferAbilities.running(p, SilverSurferAbilities.WELL), "collapsed");
			float sideTaken = 100f - side.getHealth();
			float bossTaken = 600f - boss.getHealth();
			helper.assertTrue(Math.abs(sideTaken - SilverSurferConfig.WELL_DAMAGE) < EPS, "the collapse: 30, took " + sideTaken);
			helper.assertTrue(Math.abs(bossTaken - SilverSurferConfig.WELL_DAMAGE) < EPS, "the boss takes it too, took " + bossTaken);
			helper.succeed();
		});
	}

	/** v0.18.8: a quick tap of Z is the Nova (it moved here from C). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void tapZIsTheNova(GameTestHelper helper) {
		ServerPlayer p = surfer(helper, 3.5, 2.0, 3.5);
		SilverSurferAbilities.pressNova(p);
		SilverSurferAbilities.releaseNova(p);
		helper.assertTrue(SilverSurfer.cooldownRemaining(p, SilverSurferAbilities.NOVA) > 0, "the Nova went off");
		helper.assertTrue(SilverSurfer.cooldownRemaining(p, SilverSurferAbilities.WELL) == 0, "no well");
		helper.assertTrue(com.projecthero.mod.silversurfer.SilverSurferAbilityManager.idsOf(com.projecthero.mod.hero.AbilitySlot.SLOT_6)[0]
				.equals(SilverSurferAbilities.BARRIER), "C is the barrier now");
		helper.succeed();
	}

	/** v0.18.8 (user): letting the barrier go fires what it soaked forward -- the hit as it came in, at most 30. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void barrierReleaseFiresWhatItSoaked(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = surfer(helper, 3.5, 2.0, 1.5);
		Zombie z = mob(helper, EntityType.ZOMBIE, 3.5, 2.0, 4.0, 100);
		SilverSurferAbilities.raiseBarrier(p);
		p.hurt(helper.getLevel().damageSources().mobAttack(z), 6f);
		// the hit as it came in (difficulty may have scaled the 6) = what the barrier lost / the share he takes
		float raw = (SilverSurferConfig.BARRIER_HP - SilverSurfer.state(p).barrierHp) / SilverSurferConfig.DAMAGE_TAKEN;
		float blast = SilverSurferAbilities.barrierBlastDamage(p);
		helper.assertTrue(raw >= 5.9f && Math.abs(blast - raw) < 0.05f, "it soaked the hit as it came in: " + blast + " vs " + raw);
		SilverSurferAbilities.lowerBarrier(p);
		float taken = 100f - z.getHealth();
		helper.assertTrue(Math.abs(taken - blast) < EPS, "the release fires it back, took " + taken + " of " + blast);
		// a big hit: the blast is capped
		z.setHealth(100f);
		z.invulnerableTime = 0;
		p.invulnerableTime = 0;
		p.setAttached(SilverSurferAttachments.STATE, withReadyBarrier(SilverSurfer.state(p)));
		SilverSurferAbilities.raiseBarrier(p);
		p.hurt(helper.getLevel().damageSources().mobAttack(z), 100f); // (20 of its 40 points, 30 on Hard: v0.18.11, his cut is 80%)
		helper.assertTrue(SilverSurferAbilities.barrierBlastDamage(p) == SilverSurferConfig.BARRIER_BLAST_MAX, "capped at 30");
		helper.succeed();
	}

	private static SilverSurferState withReadyBarrier(SilverSurferState s) {
		SilverSurferState n = s.copy();
		n.abilityReadyAt.remove(SilverSurferAbilities.BARRIER);
		return n;
	}

	/** v0.18.8: the S-tier rule -- no single Surfer hit is over 60, and the moves sit in the 22-30 band. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void sTierDamageBand(GameTestHelper helper) {
		float[] moves = { SilverSurferConfig.BOLT_DAMAGE, SilverSurferConfig.BARRAGE_DAMAGE, SilverSurferConfig.BOARD_DAMAGE, SilverSurferConfig.RAM_DAMAGE,
				SilverSurferConfig.ORBIT_DAMAGE, SilverSurferConfig.SHATTER_BONUS, SilverSurferConfig.BOSS_TRANSMUTE_DAMAGE, SilverSurferConfig.DASH_DAMAGE,
				SilverSurferConfig.LIGHT_SPEED_RAM_DAMAGE, SilverSurferConfig.NOVA_DAMAGE_CENTRE, SilverSurferConfig.NOVA_DAMAGE_EDGE,
				SilverSurferConfig.WELL_DAMAGE, SilverSurferConfig.METEOR_DAMAGE, SilverSurferConfig.BARRIER_BLAST_MAX };
		for (float m : moves) {
			helper.assertTrue(m >= 22f && m <= 30f, "a move in the 22-30 band: " + m);
		}
		helper.assertTrue(SilverSurferConfig.GIANT_METEOR_DAMAGE <= 60f, "the finale never over 60");
		helper.assertTrue(Math.abs(SilverSurferConfig.BEAM_DAMAGE * 20f / SilverSurferConfig.BEAM_INTERVAL - 18f) < 1.0e-4f, "the beam: 18 a second");
		helper.assertTrue(SilverSurferConfig.BOSS_MAX_FRACTION_PER_HIT == 0.08f, "the boss cap stays");
		helper.succeed();
	}
}
