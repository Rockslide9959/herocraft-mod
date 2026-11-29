package com.projecthero.mod.gametest;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.projecthero.mod.ironman.IronManDamage;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.IronManComicRouter;
import com.projecthero.mod.ironman.ability.IronManComicState;
import com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves;
import com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves;
import com.projecthero.mod.ironman.ability.era1.IronManEraOne;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.16.7 Era I (user): the Mk III Classic and Mk IV Hydro moves ({@code EraOneMk3Moves} / {@code EraOneMk4Moves}) --
 * one test per move checking what it does on the server and its number from the kit table.
 *
 * <p>Layout: a stone floor at relative y 1, the wearer standing on it at (3, 2, 1) facing +Z, targets in front (NoAI
 * husks with no armour and 200 HP, so every point of damage shows). Hostiles need {@code Difficulty.NORMAL}.
 */
public class EraOneMk34GameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final float HP = 200f;
	private static JsonObject lang;

	// ------------------------------------------------------------------ helpers

	private static ServerPlayer tony(GameTestHelper h, String suit) {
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
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(suit, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, suit);
		IronManEnergy.setIntegrity(p, suit, IronManEnergy.maxIntegrity(suit));
		return p;
	}

	private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, ServerPlayer p, double dx, double dz) {
		T m = type.create(h.getLevel());
		m.moveTo(p.getX() + dx, p.getY(), p.getZ() + dz, 180f, 0f);
		m.setNoAi(true);
		m.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
		m.setHealth(HP);
		h.getLevel().addFreshEntity(m);
		return m;
	}

	private static LivingEntity husk(GameTestHelper h, ServerPlayer p, double dx, double dz) {
		return mob(h, EntityType.HUSK, p, dx, dz);
	}

	private static float lost(LivingEntity e) {
		return HP - e.getHealth();
	}

	private static float dmg(String moveId) {
		return IronManComicKit.byId(moveId).damage();
	}

	private static void near(GameTestHelper h, float got, float want, String what) {
		h.assertTrue(Math.abs(got - want) < 0.6f, what + ": want " + want + ", got " + got);
	}

	private static void atLeast(GameTestHelper h, float got, float want, String what) {
		h.assertTrue(got >= want - 0.6f, what + ": want at least " + want + ", got " + got);
	}

	private static IronManSuit mk3() {
		return IronManSuits.byId(EraOneMk3Moves.SUIT);
	}

	private static IronManSuit mk4() {
		return IronManSuits.byId(EraOneMk4Moves.SUIT);
	}

	/** Fire a move by id straight through the Era I registry (no cooldown check -- for a second use / a HOLD edge). */
	private static boolean edge(ServerPlayer p, IronManSuit suit, String id, boolean pressed) {
		return IronManEraOne.fire(p, suit, IronManComicKit.byId(id), pressed);
	}

	private static void water(GameTestHelper h, ServerPlayer p) {
		BlockPos feet = p.blockPosition();
		h.getLevel().setBlockAndUpdate(feet, Blocks.WATER.defaultBlockState());
		h.getLevel().setBlockAndUpdate(feet.above(), Blocks.WATER.defaultBlockState());
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	private static String t(String key) {
		if (lang == null) {
			try (InputStream in = EraOneMk34GameTests.class.getResourceAsStream("/assets/projecthero/lang/en_us.json")) {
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

	// ------------------------------------------------------------------ the kits

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyMk34MoveHasAHandlerANameAndADescription(GameTestHelper h) {
		int n = 0;
		for (String suit : new String[] { EraOneMk3Moves.SUIT, EraOneMk4Moves.SUIT }) {
			IronManComicKit.Kit kit = IronManComicKit.kit(suit);
			for (IronManComicKit.Key key : kit.keys()) {
				for (IronManComicKit.Move m : new IronManComicKit.Move[] { key.tap(), key.shift() }) {
					if (m == null) {
						continue; // Shift+C = the eject
					}
					h.assertTrue(IronManEraOne.has(m.id()), m.id() + " has a handler");
					h.assertTrue(!t(m.nameKey()).isBlank() && t(m.descKey()).length() <= 140, m.id() + " has a short name + description");
					n++;
				}
			}
		}
		h.assertTrue(n == 22, "11 moves per suit, got " + n);
		h.succeed();
	}

	// (v0.17.7 (user): the Mk III Classic moveset was rebuilt -- its tests are EraOneMk3GameTests)

	// ================================================================== MK IV HYDRO

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void mk4TorpedoHitsThirty(GameTestHelper h) {
		ServerPlayer p = tony(h, EraOneMk4Moves.SUIT);
		LivingEntity t = husk(h, p, 0, 5);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk4(), 1, false), "the torpedo fires");
		h.runAfterDelay(30, () -> {
			atLeast(h, lost(t), dmg("e1mk4_torpedo"), "Torpedo");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void mk4HomingTorpedoFindsTheNearestTarget(GameTestHelper h) {
		ServerPlayer p = tony(h, EraOneMk4Moves.SUIT);
		LivingEntity t = husk(h, p, 3.5, 1.5); // off to the side, not under the crosshair
		h.assertTrue(IronManComicRouter.fireForTests(p, mk4(), 1, true), "the homing torpedo fires");
		h.runAfterDelay(40, () -> {
			atLeast(h, lost(t), dmg("e1mk4_homing_torpedo"), "Homing Torpedo");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void mk4SonarPingMarksThroughWalls(GameTestHelper h) {
		ServerPlayer p = tony(h, EraOneMk4Moves.SUIT);
		LivingEntity a = husk(h, p, 2, 3);
		BlockPos wall = p.blockPosition().south(2);
		h.getLevel().setBlockAndUpdate(wall.east(2), Blocks.STONE.defaultBlockState());
		h.getLevel().setBlockAndUpdate(wall.east(2).above(), Blocks.STONE.defaultBlockState());
		husk(h, p, -2, 4);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk4(), 2, false), "the ping fires");
		h.assertTrue(EraOneMk4Moves.lastPing(p) >= 2, "both husks outlined, got " + EraOneMk4Moves.lastPing(p));
		h.assertFalse(a.hasGlowingTag() || a.isCurrentlyGlowing(), "privately -- no glow flag");
		h.assertTrue(EraOneMk4Moves.PING_RADIUS == 48.0 && EraOneMk4Moves.PING_TICKS == 200, "48 blocks, 10 s");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void mk4SonicPulseStunsWaterMobsTwiceAsLong(GameTestHelper h) {
		ServerPlayer p = tony(h, EraOneMk4Moves.SUIT);
		LivingEntity land = husk(h, p, 2, 2);
		LivingEntity sea = mob(h, EntityType.GUARDIAN, p, -2, 2);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk4(), 2, true), "the pulse fires");
		near(h, lost(land), dmg("e1mk4_sonic_pulse"), "Sonic Pulse on the husk");
		near(h, lost(sea), dmg("e1mk4_sonic_pulse"), "Sonic Pulse on the guardian");
		MobEffectInstance a = land.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
		MobEffectInstance b = sea.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
		h.assertTrue(a != null && Math.abs(a.getDuration() - EraOneMk4Moves.PULSE_STUN_TICKS) <= 2, "a 2 s stun, got " + a);
		h.assertTrue(b != null && Math.abs(b.getDuration() - EraOneMk4Moves.PULSE_STUN_WATER_TICKS) <= 2, "a 4 s stun on a guardian, got " + b);
		h.assertTrue(EraOneMk4Moves.waterMob(sea) && !EraOneMk4Moves.waterMob(land), "water mobs told apart");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void mk4HydroSurgeIsThreeTimesStrongerInWater(GameTestHelper h) {
		ServerPlayer p = tony(h, EraOneMk4Moves.SUIT);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk4(), 3, false), "the surge fires");
		Vec3 land = p.getDeltaMovement();
		double landFlat = Math.sqrt(land.x * land.x + land.z * land.z);
		h.assertTrue(Math.abs(landFlat - EraOneMk4Moves.SURGE_SPEED) < 0.05 && land.z > 0, "a look-direction dash on land, got " + land);
		water(h, p);
		p.setDeltaMovement(Vec3.ZERO);
		h.assertTrue(EraOneMk4Moves.wet(p), "now in water");
		h.assertTrue(edge(p, mk4(), "e1mk4_hydro_surge", true), "the surge fires in water");
		double wet = p.getDeltaMovement().length();
		h.assertTrue(Math.abs(wet - EraOneMk4Moves.SURGE_SPEED * 3.0) < 0.05, "x3 in water, got " + wet);
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void mk4BallastDropStompsOnLandAndSinksInWater(GameTestHelper h) {
		ServerPlayer p = tony(h, EraOneMk4Moves.SUIT);
		LivingEntity t = husk(h, p, 2, 0.5);
		LivingEntity far = husk(h, p, -3.5, 3.5);
		p.fallDistance = 6f;
		h.assertTrue(IronManComicRouter.fireForTests(p, mk4(), 3, true), "the ballast fires");
		near(h, lost(t), dmg("e1mk4_ballast_drop"), "the stomp in 4 blocks");
		near(h, lost(far), 0f, "outside 4 blocks");
		h.assertTrue(p.fallDistance == 0f, "fall-safe");
		water(h, p);
		h.assertTrue(edge(p, mk4(), "e1mk4_ballast_drop", true), "underwater it sinks");
		h.assertTrue(p.getDeltaMovement().y <= -1.4, "driven down fast, got " + p.getDeltaMovement());
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void mk4DepthChargeBlowsTwentyEight(GameTestHelper h) {
		ServerPlayer p = tony(h, EraOneMk4Moves.SUIT);
		LivingEntity t = husk(h, p, 0, 3);
		LivingEntity far = husk(h, p, 0, -3.5);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk4(), 4, false), "the charge is thrown");
		h.runAfterDelay(EraOneMk4Moves.CHARGE_FUSE_TICKS + 10, () -> {
			near(h, lost(t), dmg("e1mk4_depth_charge"), "Depth Charge");
			near(h, lost(far), 0f, "out of the 4-block blast");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void mk4MineFieldLaysThreeProximityMines(GameTestHelper h) {
		ServerPlayer p = tony(h, EraOneMk4Moves.SUIT);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk4(), 4, true), "the mines are laid");
		h.assertTrue(EraOneMk4Moves.mines(p) == 3, "three mines, got " + EraOneMk4Moves.mines(p));
		long life = EraOneMk4Moves.mineExpiry(p) - p.level().getGameTime();
		h.assertTrue(Math.abs(life - 60 * 20) <= 1, "they last 60 s, got " + life);
		Vec3 at = EraOneMk4Moves.minePositions(p).get(0);
		LivingEntity[] walker = new LivingEntity[1];
		h.runAfterDelay(EraOneMk4Moves.MINE_ARM_TICKS + 5, () -> {
			walker[0] = husk(h, p, 0, -2);
			walker[0].teleportTo(at.x, at.y, at.z);
		});
		h.runAfterDelay(EraOneMk4Moves.MINE_ARM_TICKS + 10, () -> {
			near(h, lost(walker[0]), dmg("e1mk4_mine_field"), "a mine goes off on contact");
			h.assertTrue(EraOneMk4Moves.mines(p) == 2, "and is used up");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 140)
	public void mk4WhirlpoolDealsThreeASecondForFourSeconds(GameTestHelper h) {
		ServerPlayer p = tony(h, EraOneMk4Moves.SUIT);
		LivingEntity t = husk(h, p, 0, 5);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk4(), 5, false), "the whirlpool opens");
		h.runAfterDelay(EraOneMk4Moves.WHIRLPOOL_TICKS + 8, () -> {
			near(h, lost(t), dmg("e1mk4_whirlpool") * 4, "3 a second for 4 s");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 240)
	public void mk4BubbleShieldKeepsYouBreathingAndMobsOut(GameTestHelper h) {
		ServerPlayer p = tony(h, EraOneMk4Moves.SUIT);
		water(h, p);
		LivingEntity t = husk(h, p, 2, 0);
		p.setAirSupply(10);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk4(), 5, true), "the bubble goes up");
		h.runAfterDelay(3, () -> {
			h.assertTrue(EraOneMk4Moves.bubbleUp(p), "up");
			h.assertTrue(p.getAirSupply() >= p.getMaxAirSupply() - 5, "full air inside, got " + p.getAirSupply());
			h.assertTrue(t.getDeltaMovement().x > 0.2, "the husk is pushed out, got " + t.getDeltaMovement());
		});
		h.runAfterDelay(EraOneMk4Moves.BUBBLE_TICKS + 3, () -> {
			h.assertFalse(EraOneMk4Moves.bubbleUp(p), "gone after 8 s");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void mk4HeadlampsLightAndAlwaysCleanUp(GameTestHelper h) {
		ServerPlayer p = tony(h, EraOneMk4Moves.SUIT);
		BlockPos feet = p.blockPosition();
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = 0; dy <= 2; dy++) {
				h.getLevel().setBlockAndUpdate(feet.offset(dx, dy, 6), Blocks.STONE.defaultBlockState());
			}
		}
		h.assertTrue(IronManComicRouter.fireForTests(p, mk4(), 6, false), "the lamps switch on");
		List<BlockPos> lit = EraOneMk4Moves.lightPositions(p);
		BlockPos head = BlockPos.containing(p.getEyePosition());
		h.assertTrue(lit.contains(head) && h.getLevel().getBlockState(head).is(Blocks.LIGHT), "a light at the head");
		BlockPos spot = BlockPos.containing(p.getEyePosition()).south(5);
		h.assertTrue(lit.contains(spot) && h.getLevel().getBlockState(spot).is(Blocks.LIGHT), "a light where the beam meets the wall: " + lit);
		h.assertTrue(edge(p, mk4(), "e1mk4_headlamps", true), "the lamps switch off");
		h.assertTrue(EraOneMk4Moves.lightPositions(p).isEmpty() && h.getLevel().getBlockState(head).isAir()
				&& h.getLevel().getBlockState(spot).isAir(), "every light taken down");
		h.assertTrue(edge(p, mk4(), "e1mk4_headlamps", true), "on again");
		h.assertTrue(h.getLevel().getBlockState(head).is(Blocks.LIGHT), "lit again");
		p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY); // the suit comes off
		h.runAfterDelay(3, () -> {
			h.assertFalse(EraOneMk4Moves.headlampsOn(p), "the lamps go out with the suit");
			h.assertTrue(h.getLevel().getBlockState(head).isAir() && h.getLevel().getBlockState(spot).isAir(), "no light left behind");
			leave(h, p);
			h.succeed();
		});
	}

	/** The comic damage hooks stay neutral for everyone else (no stray i-frames or crits). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void mk34HooksAreNeutralByDefault(GameTestHelper h) {
		ServerPlayer p = tony(h, EraOneMk4Moves.SUIT);
		LivingEntity t = husk(h, p, 0, 3);
		h.assertTrue(IronManComicState.outgoingMultiplier(p, t) == 1f, "no crit without the HUD");
		h.assertTrue(IronManComicState.incomingFactor(p, mk4(), h.getLevel().damageSources().generic()) == 1f, "no i-frames");
		leave(h, p);
		h.succeed();
	}
}
