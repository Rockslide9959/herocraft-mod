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

	// (v0.17.7 (user): the Mk III Classic and Mk IV Hydro movesets were rebuilt -- their tests are EraOneMk3GameTests / EraOneMk4GameTests)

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
