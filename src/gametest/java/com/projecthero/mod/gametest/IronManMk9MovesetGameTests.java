package com.projecthero.mod.gametest;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManSprintBoost;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.IronManComicRouter;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.ui.IronManUiLayout;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user-approved) the Mk IX Inferno moveset ({@code EraTwoMk9Moves}): the kit and its numbers (at or above the Mk VIII's),
 * the Heat bar (moves, fire / lava, venting), White-Hot x1.5 and its burning ground, the overheat vs a Heat Dump, the Hellfire Nova's
 * half-bar rule and scaling, the Thermal Siphon, the Heat Shield's fireball deflection, Lava Diving, the moves' own effects and the
 * UI text widths. Time-based checks assert on step sizes, not totals.
 */
public class IronManMk9MovesetGameTests implements FabricGameTest {
	private static final String MK9 = EraTwoMk9Moves.SUIT;
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final float HP = 400f;
	private static JsonObject lang;

	// ------------------------------------------------------------------ helpers

	private static ServerPlayer tony(GameTestHelper h) {
		h.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		BlockPos at = h.absolutePos(new BlockPos(3, 2, 1));
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		p.setYRot(0f); // facing +Z
		p.setXRot(0f);
		p.setYHeadRot(0f);
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(MK9, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, MK9);
		IronManEnergy.setIntegrity(p, MK9, IronManEnergy.maxIntegrity(MK9));
		IronManEnergy.setEnergy(p, MK9, mk9().energyCapacity());
		EraTwoMk9Moves.resetForTests(p);
		return p;
	}

	private static LivingEntity husk(GameTestHelper h, ServerPlayer p, double dx, double dz) {
		return husk(h, p, dx, dz, HP);
	}

	/** A husk with {@code hp} health (under 300 it is not a boss for the yank / launch resistance). */
	private static LivingEntity husk(GameTestHelper h, ServerPlayer p, double dx, double dz, float hp) {
		Mob m = EntityType.HUSK.create(h.getLevel());
		m.moveTo(p.getX() + dx, p.getY(), p.getZ() + dz, 180f, 0f);
		m.setNoAi(true);
		m.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
		m.setHealth(hp);
		h.getLevel().addFreshEntity(m);
		return m;
	}

	private static float lost(LivingEntity e) {
		return e.getMaxHealth() - e.getHealth();
	}

	private static IronManSuit mk9() {
		return IronManSuits.byId(MK9);
	}

	private static boolean near(float a, float b) {
		return Math.abs(a - b) < 0.05f;
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		EraTwoMk9Moves.resetForTests(p);
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	private static String t(String key) {
		if (lang == null) {
			try (InputStream in = IronManMk9MovesetGameTests.class.getResourceAsStream("/assets/projecthero/lang/en_us.json")) {
				lang = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			} catch (Exception e) {
				throw new IllegalStateException("cannot read en_us.json", e);
			}
		}
		if (!lang.has(key)) {
			throw new IllegalStateException("missing lang key " + key);
		}
		return lang.get(key).getAsString();
	}

	// ------------------------------------------------------------------ the kit + numbers

	@GameTest(template = EMPTY_STRUCTURE)
	public void theKitIsTheApprovedMovesetWithItsOwnNumbers(GameTestHelper h) {
		IronManComicKit.Kit kit = IronManComicKit.kit(MK9);
		// v0.17.7 (user) the unified kit: R / Shift+R, Z / Shift+Z and V / Shift+V are the shared IronManArmoury moves; Shift+G = the Nova
		String[][] ids = { { "im9_repulsor", "im9_barrage" }, { EraTwoMk9Moves.FIST_ID, EraTwoMk9Moves.NOVA_ID },
				{ EraTwoMk9Moves.BURNER_ID, EraTwoMk9Moves.LEAP_ID }, { "im9_arm_rocket", "im9_unibeam" }, { "im9_weapon", "im9_wheel" } };
		for (int slot = 1; slot <= 5; slot++) {
			h.assertTrue(ids[slot - 1][0].equals(kit.key(slot).tap().id()) && ids[slot - 1][1].equals(kit.key(slot).shift().id()),
					"slot " + slot + " = " + ids[slot - 1][0] + " / " + ids[slot - 1][1]);
		}
		h.assertTrue(EraTwoMk9Moves.C_ID.equals(kit.key(6).tap().id()) && kit.key(6).shift() == null
				&& kit.key(6).tap().input() == IronManComicKit.Input.HOLD, "C = tap Heat Dump / hold Reactor Overload");
		for (String gone : new String[] { "mk9_fire_blast", "mk9_inferno_stream", "mk9_eruption", "mk9_lava_geyser", "mk9_firestorm",
				"mk9_thermal_siphon", "mk9_heat_dump", "mk9_molten_lash",
				// v0.17.7 (user) the unified kit
				EraTwoMk9Moves.BLAST_ID, EraTwoMk9Moves.STREAM_ID, EraTwoMk9Moves.LASH_ID, EraTwoMk9Moves.BOMB_ID, EraTwoMk9Moves.SIPHON_ID, EraTwoMk9Moves.DUMP_ID }) {
			h.assertTrue(IronManComicKit.byId(gone) == null, "the old move " + gone + " is gone");
		}
		// the unified kit's numbers (v0.17.7 user)
		var spec = com.projecthero.mod.ironman.ability.era1.ArmourySpec.of(MK9);
		h.assertTrue(spec.repulsor() == 15f && spec.repulsorCooldown() == 15, "Repulsor 15, cd 0.75 s");
		h.assertTrue(EraTwoMk9Moves.FIST_DAMAGE == 21f, "Magma Fist 21");
		h.assertTrue(EraTwoMk9Moves.NOVA_MIN_HEAT == 0f && EraTwoMk9Moves.NOVA_BASE_DAMAGE == 23f && EraTwoMk9Moves.NOVA_DAMAGE_PER_HEAT == 0.3f && EraTwoMk9Moves.NOVA_RADIUS == 6.0,
				"Hellfire Nova: always usable, 23 + 0.3 a Heat point, radius 6");
		h.assertTrue(EraTwoMk9Moves.NOVA_TORNADO_TICKS == 20 && EraTwoMk9Moves.NOVA_COOLDOWN_TICKS == 160 && IronManComicKit.energyCost(EraTwoMk9Moves.NOVA_ID) == 20f,
				"a 1 s tornado, 8 s cooldown, 20 energy");
		h.assertTrue(EraTwoMk9Moves.SLAM_DAMAGE >= EraTwoMk8Moves.DIVE_BASE_DAMAGE, "the slam >= the Meteor Dive's base");
		h.assertTrue(EraTwoMk9Moves.MELEE == 7f && mk9().strengthBonus() == 7f, "melee 7");
		h.assertTrue(mk9().flightNormalBps() == 15.0 && mk9().flightSprintBps() == 35.0 && IronManSprintBoost.speedFor(MK9) == 55.0,
				"flies 15 / 35 / 55");
		h.assertTrue(IronManComicKit.energyCost(EraTwoMk9Moves.FIST_ID) == EraTwoMk9Moves.FIST_ENERGY, "the kit reads the constants");
		h.succeed();
	}

	// ------------------------------------------------------------------ Heat

	@GameTest(template = EMPTY_STRUCTURE)
	public void fireMovesAndLavaBuildHeatAndItCoolsOtherwise(GameTestHelper h) {
		ServerPlayer p = tony(h);
		husk(h, p, 0, 5);
		// v0.17.7 (user) the unified kit: the Mk IX's Repulsor burns -- each blast adds 4 Heat (self-managed: the router reports false)
		IronManComicRouter.fireForTests(p, mk9(), 1, false);
		h.assertTrue(near(EraTwoMk9Moves.heat(p), 4f), "+4 Heat: " + EraTwoMk9Moves.heat(p));
		// cools when nothing heats it
		EraTwoMk9Moves.setHeat(p, 40f);
		EraTwoMk9Moves.tickForTests(p);
		h.assertTrue(near(EraTwoMk9Moves.heat(p), 40f - EraTwoMk9Moves.VENT_PER_SECOND / 20f), "cools 2/s: " + EraTwoMk9Moves.heat(p));
		// standing in lava builds it fast
		h.getLevel().setBlockAndUpdate(p.blockPosition(), Blocks.LAVA.defaultBlockState());
		float before = EraTwoMk9Moves.heat(p);
		EraTwoMk9Moves.tickForTests(p);
		h.assertTrue(near(EraTwoMk9Moves.heat(p) - before, EraTwoMk9Moves.LAVA_HEAT_PER_SECOND / 20f), "lava: +15/s a tick step");
		h.assertTrue(EraTwoMk9Moves.LAVA_HEAT_PER_SECOND > EraTwoMk9Moves.FIRE_HEAT_PER_SECOND, "lava faster than fire");
		h.getLevel().setBlockAndUpdate(p.blockPosition(), Blocks.AIR.defaultBlockState());
		h.assertTrue(near(EraTwoMk9Moves.syncedHeat(p), EraTwoMk9Moves.heat(p)) || Math.abs(EraTwoMk9Moves.syncedHeat(p) - EraTwoMk9Moves.heat(p)) < 0.6f,
				"the HUD attachment follows");
		// a blaze's fire hit heats it too
		float b2 = EraTwoMk9Moves.heat(p);
		LivingEntity blaze = EntityType.BLAZE.create(h.getLevel());
		EraTwoMk9Moves.onFireShrugged(p, p.damageSources().fireball(null, blaze), 4f);
		h.assertTrue(near(EraTwoMk9Moves.heat(p) - b2, 4f * EraTwoMk9Moves.HIT_HEAT_PER_DAMAGE), "a blaze fireball heats the bar");
		// suit off: the bar empties
		p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		EraTwoMk9Moves.tickForTests(p);
		h.assertTrue(EraTwoMk9Moves.heat(p) == 0f, "suit off: no Heat");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void whiteHotHitsHalfAgainHarderAndScorchesTheGround(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity cold = husk(h, p, 0, 2);
		EraTwoMk9Moves.punch(p, EraTwoMk9Moves.fireMultiplier(p));
		float coldHit = lost(cold);
		cold.discard();
		h.assertTrue(coldHit >= EraTwoMk9Moves.FIST_DAMAGE - 1f, "a cold Magma Fist lands ~21: " + coldHit);
		EraTwoMk9Moves.setHeat(p, EraTwoMk9Moves.HEAT_MAX);
		h.assertTrue(EraTwoMk9Moves.whiteHot(p), "a full bar = White-Hot");
		h.assertTrue(EraTwoMk9Moves.fireMultiplier(p) == 1.5f, "fire moves x1.5");
		h.assertTrue(TonyStark.state(p).abilityReadyAt.getOrDefault(MK9 + "/" + EraTwoMk9Moves.WHITE_HOT_KEY, 0L) > p.level().getGameTime(),
				"White-Hot synced for the HUD");
		LivingEntity hot = husk(h, p, 0, 2);
		int patches = EraTwoMk9Moves.patchesOf(p);
		EraTwoMk9Moves.punch(p, EraTwoMk9Moves.fireMultiplier(p));
		float hotHit = lost(hot);
		h.assertTrue(hotHit / coldHit > 1.35f && hotHit / coldHit < 1.65f, "White-Hot x1.5 (ratio " + hotHit / coldHit + ")");
		h.assertTrue(EraTwoMk9Moves.patchesOf(p) > patches, "and it leaves burning ground");
		h.assertTrue(h.getLevel().getBlockState(BlockPos.containing(hot.position())).isAir(), "visual fire only: no fire block placed");
		// White-Hot ignores more Heat (the bar is its clock)
		EraTwoMk9Moves.addHeat(p, 10f);
		h.assertTrue(EraTwoMk9Moves.whiteHot(p), "still White-Hot");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void whiteHotRunningOutOverheatsUnlessHeatDumpVentedIt(GameTestHelper h) {
		ServerPlayer p = tony(h);
		husk(h, p, 0, 4);
		// run out: the overheat lockout
		EraTwoMk9Moves.setHeat(p, EraTwoMk9Moves.HEAT_MAX);
		EraTwoMk9Moves.expireWhiteHotForTests(p);
		h.assertFalse(EraTwoMk9Moves.whiteHot(p), "White-Hot is over");
		h.assertTrue(EraTwoMk9Moves.overheated(p), "it overheated");
		h.assertTrue(EraTwoMk9Moves.heat(p) == 0f, "the bar is empty");
		h.assertFalse(IronManComicRouter.fireForTests(p, mk9(), 2, false), "every move is locked while overheated");
		h.assertTrue(TonyStark.abilityReady(p, MK9, EraTwoMk9Moves.FIST_ID), "a locked move starts no cooldown");
		EraTwoMk9Moves.addHeat(p, 30f);
		h.assertTrue(EraTwoMk9Moves.heat(p) == 0f, "no Heat builds while overheated");
		h.assertTrue(EraTwoMk9Moves.OVERHEAT_TICKS >= 40 && EraTwoMk9Moves.OVERHEAT_TICKS <= 120, "a few seconds");
		EraTwoMk9Moves.endOverheatForTests(p);
		h.assertTrue(EraTwoMk9Moves.pressForTests(p, EraTwoMk9Moves.FIST_ID), "cooled: moves work again");
		// vented in time: no overheat
		EraTwoMk9Moves.resetForTests(p);
		EraTwoMk9Moves.setHeat(p, EraTwoMk9Moves.HEAT_MAX);
		IronManComicRouter.fireForTests(p, mk9(), 6, false); // v0.17.7 (user) the unified kit: a C tap = the Heat Dump (C pays its own)
		h.assertFalse(EraTwoMk9Moves.whiteHot(p), "it ends White-Hot");
		h.assertTrue(EraTwoMk9Moves.heat(p) == 0f, "and vents every point");
		EraTwoMk9Moves.expireWhiteHotForTests(p);
		h.assertFalse(EraTwoMk9Moves.overheated(p), "no overheat after a vent");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theHeatDumpBlindsTheConeAndScalesWithHeat(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity front = husk(h, p, 0, 4);
		LivingEntity behind = husk(h, p, 0, -1.5);
		EraTwoMk9Moves.setHeat(p, 50f);
		IronManComicRouter.fireForTests(p, mk9(), 6, false); // v0.17.7 (user) the unified kit: a C tap = the Heat Dump (C pays its own)
		h.assertTrue(Math.abs(lost(front) - EraTwoMk9Moves.dumpDamage(50f)) < 1.0f, "10 + 0.2 x 50 = 20: " + lost(front));
		h.assertTrue(front.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS), "blinded");
		h.assertTrue(lost(behind) == 0f, "only the cone in front");
		h.assertTrue(EraTwoMk9Moves.dumpDamage(EraTwoMk9Moves.HEAT_MAX) > EraTwoMk9Moves.dumpDamage(0f), "more Heat, more damage");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ Hellfire Nova

	@GameTest(template = EMPTY_STRUCTURE)
	public void theNovaIsAlwaysUsableAndScalesWithHeatSpent(GameTestHelper h) {
		ServerPlayer p = tony(h);
		// v0.17.7 (user) the unified kit: Shift+G, no Heat needed (NOVA_MIN_HEAT 0) -- an empty bar is the 23 base
		float energy = IronManEnergy.energy(p, MK9);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk9(), 2, true), "0 Heat: the Nova still goes off");
		h.assertTrue(EraTwoMk9Moves.novaSpinning(p), "the tornado spins");
		h.assertTrue(near(EraTwoMk9Moves.novaPending(p), 23f), "the base 23: " + EraTwoMk9Moves.novaPending(p));
		h.assertTrue(near(IronManEnergy.energy(p, MK9), energy - EraTwoMk9Moves.NOVA_ENERGY), "paid its 20");
		h.assertFalse(TonyStark.abilityReady(p, MK9, EraTwoMk9Moves.NOVA_ID), "its 8 s cooldown runs");
		// 60: dumps it all, damage from what it spent
		EraTwoMk9Moves.resetForTests(p);
		EraTwoMk9Moves.setHeat(p, 60f);
		h.assertTrue(EraTwoMk9Moves.pressForTests(p, EraTwoMk9Moves.NOVA_ID), "60 Heat: the Nova goes off");
		h.assertTrue(EraTwoMk9Moves.novaSpinning(p) && EraTwoMk9Moves.heat(p) == 0f, "the tornado spins and the bar is dumped");
		h.assertTrue(near(EraTwoMk9Moves.novaPending(p), 23f + 0.3f * 60f), "23 + 0.3 x 60 = 41: " + EraTwoMk9Moves.novaPending(p));
		// scaling
		h.assertTrue(near(EraTwoMk9Moves.novaDamage(EraTwoMk9Moves.HEAT_MAX, true), EraTwoMk9Moves.novaDamage(EraTwoMk9Moves.HEAT_MAX, false) * 1.5f),
				"White-Hot x1.5");
		h.assertTrue(EraTwoMk9Moves.novaDamage(100f, false) > EraTwoMk9Moves.novaDamage(50f, false), "more Heat, bigger blast");
		// White-Hot: counts as a full bar x1.5 and ends safely
		EraTwoMk9Moves.resetForTests(p);
		EraTwoMk9Moves.setHeat(p, EraTwoMk9Moves.HEAT_MAX);
		h.assertTrue(EraTwoMk9Moves.pressForTests(p, EraTwoMk9Moves.NOVA_ID), "White-Hot Nova");
		h.assertTrue(near(EraTwoMk9Moves.novaPending(p), EraTwoMk9Moves.novaDamage(EraTwoMk9Moves.HEAT_MAX, true)), "(23 + 30) x 1.5: " + EraTwoMk9Moves.novaPending(p));
		EraTwoMk9Moves.expireWhiteHotForTests(p);
		h.assertTrue(!EraTwoMk9Moves.whiteHot(p) && !EraTwoMk9Moves.overheated(p), "the Nova vents: no overheat");
		// the explosion lands its number
		LivingEntity husk = husk(h, p, 0, 4);
		EraTwoMk9Moves.novaExplode(p, EraTwoMk9Moves.novaDamage(60f, false));
		h.assertTrue(Math.abs(lost(husk) - EraTwoMk9Moves.novaDamage(60f, false)) < 1.0f, "the blast deals 41: " + lost(husk));
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ V: Thermal Siphon

	// ------------------------------------------------------------------ passives

	@GameTest(template = EMPTY_STRUCTURE)
	public void theHeatShieldBouncesFireballsBackAtTheShooter(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob blaze = EntityType.BLAZE.create(h.getLevel());
		blaze.moveTo(p.getX(), p.getY(), p.getZ() + 5, 180f, 0f);
		blaze.setNoAi(true);
		h.getLevel().addFreshEntity(blaze);
		SmallFireball fb = new SmallFireball(h.getLevel(), blaze, new Vec3(0, 0, -1));
		fb.moveTo(p.getX(), p.getY() + 1.0, p.getZ() + 2.0);
		fb.setDeltaMovement(0, 0, -0.6);
		h.getLevel().addFreshEntity(fb);
		h.assertTrue(EraTwoMk9Moves.heatShield(p) == 1, "the fireball heading at the suit bounces");
		h.assertTrue(fb.getOwner() == p, "it is the wearer's now");
		Vec3 toBlaze = blaze.position().subtract(fb.position()).normalize();
		h.assertTrue(fb.getDeltaMovement().normalize().dot(toBlaze) > 0.9, "flying back at the blaze: " + fb.getDeltaMovement());
		h.assertTrue(EraTwoMk9Moves.heatShield(p) == 0, "its own fireballs are left alone");
		// not without the whole suit
		SmallFireball fb2 = new SmallFireball(h.getLevel(), blaze, new Vec3(0, 0, -1));
		fb2.moveTo(p.getX(), p.getY() + 1.0, p.getZ() + 2.0);
		fb2.setDeltaMovement(0, 0, -0.6);
		h.getLevel().addFreshEntity(fb2);
		p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		h.assertTrue(EraTwoMk9Moves.heatShield(p) == 0, "the Heat Shield needs the whole suit");
		fb.discard();
		fb2.discard();
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void lavaDivingSwimsAtFlightSpeedWithClearVision(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertTrue(EraTwoMk9Moves.lavaSwimSpeed(false) == mk9().flightNormalBps() / 20.0, "swims at the cruise flight speed (15 b/s)");
		h.assertTrue(EraTwoMk9Moves.lavaSwimSpeed(true) == mk9().flightSprintBps() / 20.0, "sprinting at the sprint flight speed (35 b/s)");
		h.assertTrue(EraTwoMk9Moves.lavaSwimSpeed(false) > 0.42, "faster than the old 8 b/s lava swim");
		h.assertTrue(EraTwoMk9Moves.clearLavaVision(p), "the full suit sees clearly through lava");
		h.getLevel().setBlockAndUpdate(p.blockPosition(), Blocks.LAVA.defaultBlockState());
		h.assertTrue(EraTwoMk9Moves.inLava(p), "in lava");
		h.assertFalse(com.projecthero.mod.ironman.IronManDamage.onAllowDamage(p, p.damageSources().lava(), 4f), "lava does nothing");
		h.getLevel().setBlockAndUpdate(p.blockPosition(), Blocks.AIR.defaultBlockState());
		p.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
		h.assertFalse(EraTwoMk9Moves.clearLavaVision(p), "not without the whole suit");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ the moves' own effects

	@GameTest(template = EMPTY_STRUCTURE)
	public void theAfterburnerTrailAndTheSlamGeysersDoTheirThing(GameTestHelper h) {
		// v0.17.7 (user) the unified kit: the Fire Blast, Molten Lash and Magma Bomb are gone (R / Z are the shared kit's)
		ServerPlayer p = tony(h);
		// the afterburner trail burns
		EraTwoMk9Moves.resetForTests(p);
		EraTwoMk9Moves.trail(p, p.position(), p.level().getGameTime());
		h.assertTrue(EraTwoMk9Moves.patchesOf(p) == 1, "the dash leaves a trail patch");
		// the slam's geysers launch what stands on them (geyser 0 is straight ahead, 4 blocks)
		LivingEntity onGeyser = husk(h, p, 0, EraTwoMk9Moves.GEYSER_RING_RADIUS, 100f);
		int hits = EraTwoMk9Moves.slamLanding(p);
		h.assertTrue(hits >= 1 && onGeyser.getDeltaMovement().y > 0.8, "launched by a geyser: " + onGeyser.getDeltaMovement());
		h.assertTrue(lost(onGeyser) >= EraTwoMk9Moves.SLAM_DAMAGE + EraTwoMk9Moves.GEYSER_DAMAGE - 2f, "slam + geyser: " + lost(onGeyser));
		// ServerStateReset clears it all
		EraTwoMk9Moves.clearSessionState();
		h.assertTrue(EraTwoMk9Moves.activePatches() == 0 && EraTwoMk9Moves.activeBombs() == 0, "ServerStateReset clears patches and bombs");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void holdCOverloads(GameTestHelper h) {
		ServerPlayer p = tony(h);
		float before = IronManEnergy.energy(p, MK9);
		h.assertFalse(EraTwoMk9Moves.cKeyForTests(p, 5), "a C tap is not the overload (it is the Heat Dump)");
		h.assertTrue(EraTwoMk9Moves.cKeyForTests(p, EraTwoMk9Moves.OVERLOAD_HOLD_TICKS), "held 1 s: the Reactor Overload");
		h.assertTrue(near(IronManEnergy.energy(p, MK9), before - EraTwoMk9Moves.OVERLOAD_ENERGY), "paid its energy");
		h.assertFalse(TonyStark.abilityReady(p, MK9, EraTwoMk9Moves.OVERLOAD_ID), "its own cooldown");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ UI text

	@GameTest(template = EMPTY_STRUCTURE)
	public void theMk9TextFitsTheHud(GameTestHelper h) {
		int widest = 0;
		// v0.17.7 (user) the unified kit: the widest name on the other Era II kits (the shared kit's names included)
		for (String suit : new String[] { "mark_2", "mark_6", "mark_vii", "mark_8" }) {
			for (IronManComicKit.Key key : IronManComicKit.kit(suit).keys()) {
				for (IronManComicKit.Move m : new IronManComicKit.Move[] { key.tap(), key.shift() }) {
					if (m != null) {
						widest = Math.max(widest, IronManUiLayout.approxWidth(t(m.nameKey())));
					}
				}
			}
		}
		for (IronManComicKit.Key key : IronManComicKit.kit(MK9).keys()) {
			for (IronManComicKit.Move m : new IronManComicKit.Move[] { key.tap(), key.shift() }) {
				if (m != null) {
					h.assertTrue(IronManUiLayout.approxWidth(t(m.nameKey())) <= widest, m.id() + " is no wider than the existing Era II names");
					t(m.descKey());
				}
			}
		}
		int row = IronManUiLayout.approxWidth(t("hud.projecthero.vanilla.ironman.e2mk9.white_hot")) + 6 + IronManUiLayout.approxWidth("10.0s");
		h.assertTrue(row <= IronManUiLayout.HUD_W, "the White-Hot Meter row fits: " + row);
		for (String k : new String[] { "message.projecthero.ironman.e2mk9.white_hot", "message.projecthero.ironman.e2mk9.overheat",
				"message.projecthero.ironman.e2mk9.overheated", "message.projecthero.ironman.e2mk9.nova_heat",
				"message.projecthero.ironman.e2mk9.siphon_none", "message.projecthero.ironman.e2mk9.vented" }) {
			h.assertTrue(IronManUiLayout.approxWidth(t(k)) <= IronManUiLayout.MIN_W - 40, k + " fits the action bar at 320");
		}
		for (String k : new String[] { "hud.projecthero.ironman.e2mk9.white_hot_tag", "hud.projecthero.ironman.e2mk9.nova_tag",
				"projecthero.jei.ironman_mark_9", "projecthero.jei.ironman_mark_9.heat", "projecthero.jei.ironman_mark_9.passives" }) {
			t(k);
		}
		h.succeed();
	}
}
