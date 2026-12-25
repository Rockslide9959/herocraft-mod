package com.projecthero.mod.gametest;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.projecthero.mod.ironman.HulkbusterCallSchedule;
import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.HulkbusterPlateSchedule;
import com.projecthero.mod.ironman.HulkbusterShield;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.IronManComicRouter;
import com.projecthero.mod.ironman.ability.IronManComicState;
import com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves;
import com.projecthero.mod.ironman.entity.HulkbusterDebrisEntity;
import com.projecthero.mod.ironman.entity.HulkbusterPodEntity;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.ui.IronManUiLayout;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user-approved) the Hulkbuster moveset ({@link EraTwoHulkbusterMoves}) and its six-part damage ({@link HulkbusterParts}):
 * the kit table and the old ids gone, the pools adding up to the suit's integrity, hit routing by height / direction, ejects (an arm
 * takes that side's blows away, a leg slows the walk and the flight x0.7, the chest shuts the suit down and throws the pilot out),
 * pod charges and their regen, a replacement docking restores the part and its integrity, the Veronica Uplink swap, the Hydraulic
 * Brace, and each move's numbers. Mock players never fire the key events, so the moves are driven through their public hooks.
 */
public class IronManHulkbusterMovesetGameTests implements FabricGameTest {
	private static final String HB = HulkbusterParts.SUIT_ID;
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	/** Under the boss threshold, so the Hulkbuster's x1.5 against bosses never applies. */
	private static final float HP = 250f;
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
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(HB, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, HB);
		IronManEnergy.setIntegrity(p, HB, IronManEnergy.maxIntegrity(HB));
		IronManEnergy.setEnergy(p, HB, hb().energyCapacity());
		EraTwoHulkbusterMoves.resetForTests(p);
		return p;
	}

	private static IronManSuit hb() {
		return IronManSuits.byId(HB);
	}

	private static LivingEntity husk(GameTestHelper h, ServerPlayer p, double dx, double dz) {
		Mob m = EntityType.HUSK.create(h.getLevel());
		m.moveTo(p.getX() + dx, p.getY(), p.getZ() + dz, 180f, 0f);
		m.setNoAi(true);
		m.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
		m.setHealth(HP);
		h.getLevel().addFreshEntity(m);
		return m;
	}

	private static float lost(LivingEntity e) {
		return e.getMaxHealth() - e.getHealth();
	}

	private static boolean near(float a, float b) {
		return Math.abs(a - b) < 0.6f;
	}

	private static ItemStack chest(ServerPlayer p) {
		return p.getItemBySlot(EquipmentSlot.CHEST);
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		EraTwoHulkbusterMoves.resetForTests(p);
		for (HulkbusterPodEntity pod : h.getLevel().getEntities(IronManEntityTypes.HULKBUSTER_POD, new AABB(p.position(), p.position()).inflate(80),
				pod -> p.getUUID().equals(pod.ownerUuid()))) {
			pod.discard();
		}
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	private static String t(String key) {
		if (lang == null) {
			try (InputStream in = IronManHulkbusterMovesetGameTests.class.getResourceAsStream("/assets/projecthero/lang/en_us.json")) {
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

	private static DamageSource from(GameTestHelper h, Vec3 at) {
		return new DamageSource(h.getLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.GENERIC), at);
	}

	// ------------------------------------------------------------------ the table

	@GameTest(template = EMPTY_STRUCTURE)
	public void theKitIsTheApprovedMovesetAndTheOldIdsAreGone(GameTestHelper h) {
		String[][] want = { { EraTwoHulkbusterMoves.PALM_ID, EraTwoHulkbusterMoves.CANNON_ID }, { EraTwoHulkbusterMoves.COMBO_ID, EraTwoHulkbusterMoves.GRAB_ID },
				{ EraTwoHulkbusterMoves.CHARGE_ID, EraTwoHulkbusterMoves.SLAM_ID }, { EraTwoHulkbusterMoves.POUND_ID, EraTwoHulkbusterMoves.MISSILES_ID },
				{ EraTwoHulkbusterMoves.UPLINK_ID, EraTwoHulkbusterMoves.BRACE_ID } };
		for (int slot = 1; slot <= 5; slot++) {
			h.assertTrue(want[slot - 1][0].equals(IronManComicKit.move(HB, slot, false).id()), "slot " + slot + " tap");
			h.assertTrue(want[slot - 1][1].equals(IronManComicKit.move(HB, slot, true).id()), "slot " + slot + " shift");
		}
		h.assertTrue(EraTwoHulkbusterMoves.C_ID.equals(IronManComicKit.move(HB, 6, false).id()), "C = Mega-Beam / hold Overload");
		h.assertTrue(EraTwoHulkbusterMoves.BEAM_ID.equals(IronManComicKit.byId(EraTwoHulkbusterMoves.C_ID).cooldownKey()), "the C cell shows the beam cooldown");
		for (String old : new String[] { "mk8_punch_combo", "mk8_rocket_fist", "mk8_pile_driver", "mk8_earthquake_stomp", "mk8_grab_pound",
				"mk8_grab_throw", "mk8_mega_beam", "mk8_missile_swarm", "mk8_palm_cannon", "mk8_replacement_pod", "mk8_hydraulic_brace" }) {
			h.assertTrue(IronManComicKit.byId(old) == null, old + " is gone");
		}
		h.assertTrue(hb().strengthBonus() == EraTwoHulkbusterMoves.MELEE && EraTwoHulkbusterMoves.MELEE == 24f, "melee 24 (S tier)");
		h.assertTrue(IronManComicKit.byId(EraTwoHulkbusterMoves.PALM_ID).damage() == EraTwoHulkbusterMoves.PALM_DAMAGE
				&& IronManComicKit.byId(EraTwoHulkbusterMoves.SLAM_ID).damage() == EraTwoHulkbusterMoves.SLAM_DAMAGE, "the kit reads the constants");
		h.assertTrue(EraTwoHulkbusterMoves.GROUND_POUND_RADIUS == 6.0 && EraTwoHulkbusterMoves.SLAM_RADIUS == 8.0
				&& EraTwoHulkbusterMoves.MISSILE_COUNT == 10 && EraTwoHulkbusterMoves.CANNON_CHARGE_TICKS == 20
				&& EraTwoHulkbusterMoves.BRACE_TICKS == 100 && Math.abs(EraTwoHulkbusterMoves.BRACE_FACTOR - 0.3f) < 1e-6f,
				"the approved shapes: ring 6, crater 8, 10 missiles, 1 s charge, 5 s brace at -70%");
		h.assertTrue(HulkbusterParts.PIECES == 6 && HulkbusterParts.STEP == 0.15f, "6 pieces (head, torso, arms, legs), one breaks per 15% lost (v0.17.7 user)");
		h.assertTrue(HulkbusterParts.POD_CHARGES_MAX == 3 && HulkbusterParts.POD_REGEN_TICKS == 1200, "3 pods, one back every minute (v0.17.7 user)");
		h.assertTrue(com.projecthero.mod.ironman.ability.era1.SentryShiftC.owns(HB), "Shift + hold C = Sentry Mode");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyMoveHasTextThatFits(GameTestHelper h) {
		for (IronManComicKit.Key key : IronManComicKit.kit(HB).keys()) {
			for (IronManComicKit.Move m : new IronManComicKit.Move[] { key.tap(), key.shift() }) {
				if (m != null) {
					h.assertTrue(IronManUiLayout.approxWidth(t(m.nameKey())) <= IronManUiLayout.approxWidth("Earthquake Stomp"), m.id() + " name fits");
					t(m.descKey());
				}
			}
		}
		for (String id : new String[] { EraTwoHulkbusterMoves.BEAM_ID, EraTwoHulkbusterMoves.OVERLOAD_ID }) {
			t("hud.projecthero.ironman.comic." + id);
			t("projecthero.guide.iron_man.comic." + id);
		}
		for (String k : new String[] { "message.projecthero.ironman.hb_pod.no_charges", "message.projecthero.ironman.hb_pod.part_inbound",
				"message.projecthero.ironman.hb_pod.part_docked", "hud.projecthero.ironman.hud.pods", "message.projecthero.ironman.hbm.brace",
				"message.projecthero.ironman.hbm.nothing_to_swap", "message.projecthero.ironman.hbm.no_target", "message.projecthero.ironman.hbm.too_big",
				"message.projecthero.ironman.hb_part.offline_arms" }) { // (page descriptions wrap)
			h.assertTrue(IronManUiLayout.approxWidth(t(k)) <= 320, k + " fits");
		}
		h.succeed();
	}

	// ------------------------------------------------------------------ routing


	// ------------------------------------------------------------------ ejects





	// ------------------------------------------------------------------ pods

	@GameTest(template = EMPTY_STRUCTURE)
	public void threePodChargesAndOneBackEveryTwoMinutes(GameTestHelper h) {
		ServerPlayer p = tony(h);
		ItemStack c = chest(p);
		long now = h.getLevel().getGameTime();
		h.assertTrue(HulkbusterParts.podCharges(c, now) == 3, "full: 3");
		for (int i = 0; i < 3; i++) {
			h.assertTrue(HulkbusterParts.spendPodCharge(c, now + i), "spend " + i);
		}
		h.assertTrue(HulkbusterParts.podCharges(c, now + 2) == 0, "empty");
		h.assertFalse(HulkbusterParts.spendPodCharge(c, now + 3), "none left");
		h.assertTrue(HulkbusterParts.podCharges(c, now + HulkbusterParts.POD_REGEN_TICKS - 1) == 0, "not back early");
		h.assertTrue(HulkbusterParts.podCharges(c, now + HulkbusterParts.POD_REGEN_TICKS) == 1, "one back after 2 minutes");
		h.assertTrue(HulkbusterParts.podCharges(c, now + HulkbusterParts.POD_REGEN_TICKS * 2) == 2, "two after 4");
		h.assertTrue(HulkbusterParts.podCharges(c, now + HulkbusterParts.POD_REGEN_TICKS * 10) == 3, "never more than 3");
		h.assertTrue(HulkbusterParts.nextChargeIn(c, now + 600) == HulkbusterParts.POD_REGEN_TICKS - 600, "the countdown");
		// spending mid-regen keeps the progress (step sizes, not totals)
		HulkbusterParts.setPods(c, 1, now);
		h.assertTrue(HulkbusterParts.spendPodCharge(c, now + 1000), "spend with one");
		h.assertTrue(HulkbusterParts.nextChargeIn(c, now + 1000) == HulkbusterParts.POD_REGEN_TICKS - 1000, "the regen clock kept going");
		HulkbusterParts.setPods(c, 0, now);
		h.assertTrue(HulkbusterPodEntity.callPart(p, HulkbusterParts.RARM) == null, "no pod with no charge");
		leave(h, p);
		h.succeed();
	}



	// ------------------------------------------------------------------ the brace

	@GameTest(template = EMPTY_STRUCTURE)
	public void theHydraulicBraceCutsDamageAndKnockback(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertTrue(IronManComicRouter.fireForTests(p, hb(), 5, true), "Shift+V braces");
		h.assertTrue(IronManComicState.braced(p), "braced");
		h.assertTrue(Math.abs(IronManComicState.incomingFactor(p, hb(), h.getLevel().damageSources().generic()) - 0.3f) < 1e-3f, "70% less");
		EraTwoHulkbusterMoves.tickForTests(p);
		h.assertTrue(p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 1.0, "no knockback");
		h.assertFalse(TonyStark.abilityReady(p, HB, EraTwoHulkbusterMoves.BRACE_ID), "it cools down");
		IronManComicState.startBrace(p, 0);
		EraTwoHulkbusterMoves.tickForTests(p);
		h.assertTrue(p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) < 1.0, "the knockback guard comes off with it");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ the moves' numbers

	@GameTest(template = EMPTY_STRUCTURE)
	public void thePalmsHitForTheirNumbers(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity a = husk(h, p, 0, 4);
		LivingEntity b = husk(h, p, 0, 6);
		EraTwoHulkbusterMoves.palmShot(p, false);
		h.assertTrue(near(lost(a), EraTwoHulkbusterMoves.PALM_DAMAGE) && lost(b) == 0f, "the palm hits the first for 24 (" + lost(a) + ")");
		a.setHealth(HP);
		h.assertTrue(EraTwoHulkbusterMoves.palmCannon(p), "the cannon fires");
		h.assertTrue(near(lost(a), EraTwoHulkbusterMoves.CANNON_DAMAGE) && near(lost(b), EraTwoHulkbusterMoves.CANNON_DAMAGE),
				"and pierces both for 60 (" + lost(a) + ", " + lost(b) + ")");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theComboJabsThenHammersAndKnocksDown(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity a = husk(h, p, 0, 2.5);
		h.assertTrue(EraTwoHulkbusterMoves.jab(p, false) == 1 && near(lost(a), EraTwoHulkbusterMoves.JAB_DAMAGE), "a jab: 18 (" + lost(a) + ")");
		a.setHealth(HP);
		a.invulnerableTime = 0;
		h.assertTrue(EraTwoHulkbusterMoves.hammer(p, 1f) >= 1 && near(lost(a), EraTwoHulkbusterMoves.HAMMER_DAMAGE), "the hammer: 32 (" + lost(a) + ")");
		h.assertTrue(a.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "knocked down");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theGroundPoundRingReachesSixBlocksAndLaunches(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity in = husk(h, p, 0, 4);
		LivingEntity out = husk(h, p, 4, 6.5);
		h.assertTrue(EraTwoHulkbusterMoves.groundPoundHit(p, 1f) >= 1, "it hits");
		h.assertTrue(near(lost(in), EraTwoHulkbusterMoves.GROUND_POUND_DAMAGE) && in.getDeltaMovement().y > 0.3, "26 and knocked up");
		h.assertTrue(lost(out) == 0f, "nothing past 6 blocks");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theThrusterSlamCratersToEightBlocks(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity in = husk(h, p, 0, 6.5);
		h.assertTrue(EraTwoHulkbusterMoves.slamLanding(p) >= 1 && near(lost(in), EraTwoHulkbusterMoves.SLAM_DAMAGE), "34 at 6.5 blocks (" + lost(in) + ")");
		h.assertTrue(EraTwoHulkbusterMoves.sweep(0f) == EraTwoHulkbusterMoves.BEAM_SWEEP_DEG
				&& Math.abs(EraTwoHulkbusterMoves.sweep((EraTwoHulkbusterMoves.BEAM_END - EraTwoHulkbusterMoves.BEAM_START) / 2f) + EraTwoHulkbusterMoves.BEAM_SWEEP_DEG) < 1e-3f
				&& Math.abs(EraTwoHulkbusterMoves.sweep(EraTwoHulkbusterMoves.BEAM_END - EraTwoHulkbusterMoves.BEAM_START)) < 1e-3f,
				"the beam sweeps right, left, back to the middle");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theChargeRamsWhatIsInTheWay(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity a = husk(h, p, 0, 3);
		h.assertTrue(EraTwoHulkbusterMoves.chargeForTests(p) >= 1, "it rammed the husk");
		h.assertTrue(near(lost(a), EraTwoHulkbusterMoves.CHARGE_DAMAGE), "20 (" + lost(a) + ")");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void theGrabPoundsAndThrows(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity a = husk(h, p, 0, 2.5);
		h.assertTrue(EraTwoHulkbusterMoves.pressForTests(p, EraTwoHulkbusterMoves.GRAB_ID), "Shift+G seizes it");
		h.assertTrue(EraTwoHulkbusterMoves.held(p) == a.getId(), "it is in the hand");
		EraTwoHulkbusterMoves.poundHit(p, a);
		h.assertTrue(near(lost(a), EraTwoHulkbusterMoves.POUND_DAMAGE), "a pound: 16 (" + lost(a) + ")");
		a.invulnerableTime = 0;
		float before = lost(a);
		EraTwoHulkbusterMoves.throwNow(p, a);
		h.assertTrue(near(lost(a) - before, EraTwoHulkbusterMoves.THROW_DAMAGE), "the throw: 20");
		h.assertTrue(a.getDeltaMovement().length() > 2.0, "flying where you look");
		h.assertTrue(EraTwoHulkbusterMoves.held(p) == -1, "let go");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void cTapsTheMegaBeamAndHoldsTheOverload(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity a = husk(h, p, 0, 6);
		h.assertTrue(EraTwoHulkbusterMoves.cKeyForTests(p, 2), "a tap fires the Mega-Beam");
		h.assertTrue(EraTwoHulkbusterMoves.beaming(p), "it is firing");
		h.assertFalse(TonyStark.abilityReady(p, HB, EraTwoHulkbusterMoves.BEAM_ID), "the long cooldown runs");
		EraTwoHulkbusterMoves.beamForTests(p, EraTwoHulkbusterMoves.BEAM_START + 18); // the sweep crosses the middle at ~15
		h.assertTrue(lost(a) >= EraTwoHulkbusterMoves.BEAM_DAMAGE - 0.5f, "the beam burned the husk (" + lost(a) + ")");
		h.assertTrue(EraTwoHulkbusterMoves.cKeyForTests(p, EraTwoHulkbusterMoves.OVERLOAD_HOLD_TICKS), "a 1 s hold overloads");
		h.assertFalse(TonyStark.abilityReady(p, HB, EraTwoHulkbusterMoves.OVERLOAD_ID), "its own cooldown");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shiftGThroughTheRouterGrabsButNeverABoss(GameTestHelper h) {
		ServerPlayer p = tony(h);
		p.getAttribute(Attributes.SCALE).setBaseValue(1.45); // the suit's size: its eyes are over a husk's head looking level
		LivingEntity a = husk(h, p, 0, 2.5);
		p.setShiftKeyDown(true);
		IronManComicRouter.trigger(p, hb(), IronManComicKit.SLOT_G, true);
		h.assertTrue(EraTwoHulkbusterMoves.held(p) == a.getId(), "Shift+G through the router seizes it");
		IronManComicRouter.trigger(p, hb(), IronManComicKit.SLOT_G, false);
		h.assertTrue(EraTwoHulkbusterMoves.held(p) == a.getId(), "letting go of Shift+G keeps holding it");
		EraTwoHulkbusterMoves.resetForTests(p);
		TonyStark.state(p).abilityReadyAt.clear();
		a.discard();
		LivingEntity big = husk(h, p, 0, 2.5);
		big.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
		big.setHealth(1000f);
		IronManComicRouter.trigger(p, hb(), IronManComicKit.SLOT_G, true);
		h.assertTrue(EraTwoHulkbusterMoves.held(p) == -1, "a boss (300+ health) is too big to lift");
		p.setShiftKeyDown(false);
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ v0.17.7 (user): exit, recall, the 12 pieces a replacement is made of

	@GameTest(template = EMPTY_STRUCTURE)
	public void theCallIsTwelvePartsFromTheChestOutEndingWithTheFaceplate(GameTestHelper h) {
		List<com.projecthero.mod.ironman.HulkbusterCallSchedule.Part> parts = com.projecthero.mod.ironman.HulkbusterCallSchedule.PARTS;
		h.assertTrue(parts.size() == 12, "12 parts");
		h.assertTrue("chest".equals(parts.get(0).name()), "the chest first");
		h.assertTrue("faceplate".equals(parts.get(parts.size() - 1).name()), "the faceplate last");
		int lastLaunch = -1;
		for (com.projecthero.mod.ironman.HulkbusterCallSchedule.Part pt : parts) {
			h.assertTrue(pt.launch() >= lastLaunch, pt.name() + " leaves after the one before (chest outwards)");
			lastLaunch = pt.launch();
		}
		com.projecthero.mod.ironman.HulkbusterCallSchedule.Part face = parts.get(parts.size() - 1);
		for (com.projecthero.mod.ironman.HulkbusterCallSchedule.Part pt : parts) {
			h.assertTrue(pt == face || pt.lock() < face.lock(), pt.name() + " locks before the faceplate");
		}
		// every face of every cube of the body is in exactly one part
		com.google.gson.JsonObject geo;
		try (InputStream in = IronManHulkbusterMovesetGameTests.class.getResourceAsStream("/assets/projecthero/geo/ironman/hulkbuster_body.geo.json")) {
			geo = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
		int faces = 0;
		for (com.google.gson.JsonElement be : geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
			com.google.gson.JsonObject bone = be.getAsJsonObject();
			if (!bone.has("cubes")) {
				continue;
			}
			String name = bone.get("name").getAsString();
			for (com.google.gson.JsonElement ce : bone.getAsJsonArray("cubes")) {
				for (String f : ce.getAsJsonObject().getAsJsonObject("uv").keySet()) {
					char c = Character.toUpperCase(f.charAt(0));
					int hits = 0;
					for (com.projecthero.mod.ironman.HulkbusterCallSchedule.Part pt : parts) {
						for (com.projecthero.mod.ironman.HulkbusterCallSchedule.Faces fs : pt.faces()) {
							if (fs.bone().equals(name) && fs.faces().indexOf(c) >= 0) {
								hits++;
							}
						}
					}
					h.assertTrue(hits == 1, name + " " + f + " is in exactly one call part (" + hits + ")");
					faces++;
				}
			}
		}
		h.assertTrue(faces > 100, "the whole body is covered (" + faces + ")");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true, timeoutTicks = 200)
	public void shiftCStepsOutAndTheUplinkPodTakesTheSuitAway(GameTestHelper h) {
		ServerPlayer p = tony(h);
		p.setShiftKeyDown(true);
		// v0.18.11 (user): Shift+C is the Palm Shockwave (IronManSneakC) -- you stay in
		com.projecthero.mod.hero.AbilityRouter.handleInput(p, 6, true);
		h.assertTrue(com.projecthero.mod.ironman.ability.IronManSneakC.holding(p), "the press reached the Sneak+C move");
		p.setShiftKeyDown(false); // Shift let go first: the release still arrives
		com.projecthero.mod.hero.AbilityRouter.handleInput(p, 6, false);
		h.assertFalse(com.projecthero.mod.ironman.ability.IronManSneakC.holding(p), "and so did the release");
		p.setShiftKeyDown(true);
		h.assertTrue(HulkbusterParts.wearing(p), "Shift+C tap: still in the suit");
		h.assertFalse(com.projecthero.mod.ironman.TonyStark.abilityReady(p, HB, EraTwoHulkbusterMoves.CLAP_ID), "the Palm Shockwave fired (on cooldown)");
		// HOLD H (0.9 s) climbs out -- and the climb plays even with Shift held
		h.assertFalse(com.projecthero.mod.ironman.ability.era1.SentryShiftC.holdForTests(p, com.projecthero.mod.ironman.ability.era1.SentryShiftC.HB_CLIMB_HOLD_TICKS - 2),
				"a shorter hold does not climb out");
		h.assertTrue(com.projecthero.mod.ironman.ability.era1.SentryShiftC.holdForTests(p, com.projecthero.mod.ironman.ability.era1.SentryShiftC.HB_CLIMB_HOLD_TICKS),
				"hold H: climbing out");
		h.assertFalse(IronManArmor.wearingAnyIronMan(p), "the suit is off you");
		List<com.projecthero.mod.ironman.entity.IronManSentryEntity> left = h.getLevel().getEntities(IronManEntityTypes.SENTRY,
				new AABB(p.position(), p.position()).inflate(5), x -> p.getUUID().equals(x.ownerId()));
		h.assertTrue(left.size() == 1 && left.get(0).hulkbuster(), "the suit is left standing");
		com.projecthero.mod.ironman.entity.IronManSentryEntity suit = left.get(0);
		h.runAfterDelay(6, () -> h.assertTrue(p.getVehicle() == suit && suit.holdsClimber(p),
				"still climbing out a few ticks later, Shift held (Shift no longer cuts the animation)"));
		h.runAfterDelay(7, () -> p.setShiftKeyDown(false));
		h.succeedWhen(() -> {
		h.assertTrue(suit.phase() == com.projecthero.mod.ironman.entity.IronManSentryEntity.PHASE_IDLE, "stepped out and closed");
		HulkbusterPodEntity pod = HulkbusterPodEntity.callRecall(p, suit);
		h.assertTrue(pod != null && pod.mode() == HulkbusterPodEntity.MODE_RECALL, "the Uplink calls a pod for it");
		h.assertTrue(HulkbusterPodEntity.callRecall(p, suit) == null, "one pod at a time");
		h.assertTrue(Math.abs(pod.anchor().y - suit.getY() - HulkbusterPodEntity.RECALL_HOVER_UP) < 1e-3, "it hovers over the suit");
		pod.finishRecallForTests();
		h.assertTrue(suit.isRemoved(), "the suit is taken away");
		h.assertTrue(pod.done(), "and the pod leaves with it");
		leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true)
	public void aGroundCallBuildsOntoYouAndASneakingOneSetsItDown(GameTestHelper h) {
		ServerPlayer p = tony(h);
		for (EquipmentSlot sl : SLOTS) {
			p.setItemSlot(sl, ItemStack.EMPTY);
		}
		com.projecthero.mod.ironman.crate.HulkbusterOrbit orbit = com.projecthero.mod.ironman.crate.HulkbusterOrbit.get(h.getLevel().getServer());
		java.util.List<ItemStack> fresh = new java.util.ArrayList<>();
		for (ArmorItem.Type t : TYPES) {
			fresh.add(new ItemStack(IronManItems.armor(HB, t)));
		}
		com.projecthero.mod.ironman.crate.HulkbusterOrbit.Slot slot = orbit.create(p.getUUID(), fresh, IronManEnergy.maxIntegrity(HB));
		ItemStack key = new ItemStack(IronManItems.HULKBUSTER_UPLINK);
		com.projecthero.mod.ironman.crate.HulkbusterOrbit.bindKey(key, slot);
		p.getInventory().items.set(3, key);
		p.setOnGround(true);
		p.setXRot(40f); // looking at the ground in front
		// v0.18.11: a plain right-click builds it onto you; cut short before it is yours it goes back up
		h.assertTrue(com.projecthero.mod.ironman.crate.HulkbusterCrate.use(p, key, false), "a right-click with the Uplink calls it on the ground");
		HulkbusterPodEntity build = h.getLevel().getEntities(IronManEntityTypes.HULKBUSTER_POD, new AABB(p.position(), p.position()).inflate(80), x -> p.getUUID().equals(x.ownerUuid())).get(0);
		h.assertTrue(build.goingOn() && HulkbusterPodEntity.building(p), "the workshop pod builds it onto you");
		h.assertTrue(p.getVehicle() == null, "held, riding nothing");
		build.discard();
		h.assertTrue(slot.inOrbit && slot.pieces().size() == 4 && !HulkbusterPodEntity.building(p), "back in orbit");
		// Sneak + right-click: the pod lands where you look and opens on the standing suit, as before
		p.setShiftKeyDown(true);
		h.assertTrue(com.projecthero.mod.ironman.crate.HulkbusterCrate.use(p, key, false), "Sneak + right-click");
		p.setShiftKeyDown(false);
		List<HulkbusterPodEntity> pods = h.getLevel().getEntities(IronManEntityTypes.HULKBUSTER_POD, new AABB(p.position(), p.position()).inflate(80),
				x -> p.getUUID().equals(x.ownerUuid()));
		h.assertTrue(pods.size() == 1 && pods.get(0).mode() == HulkbusterPodEntity.MODE_DELIVER, "the pod lands and opens on the suit");
		pods.get(0).finishDeliverForTests();
		h.assertFalse(HulkbusterParts.wearing(p), "this one doesn't build onto you");
		h.assertTrue(!h.getLevel().getEntities(IronManEntityTypes.SENTRY, new AABB(p.position(), p.position()).inflate(40),
				x -> x.hulkbuster() && p.getUUID().equals(x.ownerId())).isEmpty(), "the suit stands revealed, waiting to be climbed into");
		h.assertFalse(com.projecthero.mod.ironman.suit.PortableDeploy.deployFromC(p), "C never calls the Hulkbuster");
		leave(h, p);
		h.succeed();
	}


	// ------------------------------------------------------------------ v0.17.7 (user): the pod waits, harsher penalties, an unpowered suit



	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void theEmptySuitStandsUnpoweredAndARightClickClimbsIn(GameTestHelper h) {
		ServerPlayer p = tony(h);
		p.setShiftKeyDown(true);
		com.projecthero.mod.ironman.ability.era1.SentryShiftC.holdForTests(p, com.projecthero.mod.ironman.ability.era1.SentryShiftC.HB_CLIMB_HOLD_TICKS); // Shift + hold C
		p.setShiftKeyDown(false);
		com.projecthero.mod.ironman.entity.IronManSentryEntity suit = h.getLevel().getEntities(IronManEntityTypes.SENTRY,
				new AABB(p.position(), p.position()).inflate(5), x -> p.getUUID().equals(x.ownerId())).get(0);
		h.succeedWhen(() -> {
			h.assertTrue(suit.phase() == com.projecthero.mod.ironman.entity.IronManSentryEntity.PHASE_IDLE, "climbed out, standing");
			suit.setMode(com.projecthero.mod.ironman.entity.IronManSentryEntity.DEFENSIVE);
			suit.tick();
			h.assertTrue(suit.mode() == com.projecthero.mod.ironman.entity.IronManSentryEntity.REGULAR, "unpowered: no Defense / Follow, it just stands");
			p.teleportTo(suit.getX(), suit.getY(), suit.getZ() - 1.5);
			h.assertTrue(suit.use(p, false), "a plain right-click climbs in");
			h.assertTrue(suit.phase() == com.projecthero.mod.ironman.entity.IronManSentryEntity.PHASE_STEP_IN, "the climb-in starts");
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true)
	public void anAirCallBuildsOntoYou(GameTestHelper h) {
		ServerPlayer p = tony(h);
		for (EquipmentSlot sl : SLOTS) {
			p.setItemSlot(sl, ItemStack.EMPTY);
		}
		com.projecthero.mod.ironman.crate.HulkbusterOrbit orbit = com.projecthero.mod.ironman.crate.HulkbusterOrbit.get(h.getLevel().getServer());
		java.util.List<ItemStack> fresh = new java.util.ArrayList<>();
		for (ArmorItem.Type t : TYPES) {
			fresh.add(new ItemStack(IronManItems.armor(HB, t)));
		}
		com.projecthero.mod.ironman.crate.HulkbusterOrbit.Slot slot = orbit.create(p.getUUID(), fresh, IronManEnergy.maxIntegrity(HB));
		ItemStack key = new ItemStack(IronManItems.HULKBUSTER_UPLINK);
		com.projecthero.mod.ironman.crate.HulkbusterOrbit.bindKey(key, slot);
		p.getInventory().items.set(3, key);
		h.assertTrue(com.projecthero.mod.ironman.crate.HulkbusterCrate.use(p, key, true), "in the air: the pod builds it onto you");
		List<HulkbusterPodEntity> pods = h.getLevel().getEntities(IronManEntityTypes.HULKBUSTER_POD, new AABB(p.position(), p.position()).inflate(80),
				x -> p.getUUID().equals(x.ownerUuid()));
		h.assertTrue(pods.size() == 1 && pods.get(0).mode() == HulkbusterPodEntity.MODE_BUILD, "the build pod");
		h.assertTrue(p.getVehicle() == null, "held, riding nothing");
		pods.get(0).finishBuild(h.getLevel(), p);
		h.assertTrue(HulkbusterParts.wearing(p), "built on");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ v0.17.7 (user): one pool (1500), a piece per 15%

	/** Break pieces on the worn suit down to {@code integrity} the way a hit would (preferring {@code part}). */
	private static void damageTo(ServerPlayer p, float integrity, int part) {
		IronManEnergy.setIntegrity(p, HB, integrity);
		HulkbusterParts.breakDue(p, part, integrity);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aPieceBreaksForEveryFifteenPercentLost(GameTestHelper h) {
		ServerPlayer p = tony(h);
		float max = IronManEnergy.maxIntegrity(HB);
		h.assertTrue(HulkbusterParts.brokenPieces(chest(p)) == 0, "a fresh suit has every piece");
		h.assertTrue(max == 1500f, "the pool is 1500 (user: \"increase armour integrity to 1.5k\")");
		// a hit that crosses no 15% step breaks nothing
		h.assertTrue(HulkbusterShield.take(p, hb(), from(h, p.position().add(0, HulkbusterParts.SUIT_HEIGHT * 1.2, 0.2)), 100f), "the suit soaks it");
		h.assertTrue(HulkbusterParts.brokenPieces(chest(p)) == 0, "100 of 1500 (under 15%): no piece breaks");
		HulkbusterShield.forget(p.getUUID());
		// a real hit through the shield: from over the top, 140 more -- the 15% step crossed, the head takes it
		h.assertTrue(HulkbusterShield.take(p, hb(), from(h, p.position().add(0, HulkbusterParts.SUIT_HEIGHT * 1.2, 0.2)), 140f), "the suit soaks it");
		int b = HulkbusterParts.brokenPieces(chest(p));
		h.assertTrue(Integer.bitCount(b) == 1 && HulkbusterParts.partOf(Integer.numberOfTrailingZeros(b)) == HulkbusterParts.HEAD,
				"one piece broke, of the part the hit struck (the head)");
		h.assertTrue(Math.abs(IronManEnergy.integrity(p, HB) - (max - 240f)) < 0.01f, "one pool: the suit lost the 100 + 140");
		// step by step: every 15% another piece, the sixth at 10% left
		for (int step = 2; step <= 6; step++) {
			damageTo(p, max * (1f - step * 0.15f) - 1f, -1);
			h.assertTrue(Integer.bitCount(HulkbusterParts.brokenPieces(chest(p))) == step, "at " + (100 - step * 15) + "%: " + step + " pieces broken");
		}
		h.assertTrue(HulkbusterParts.piecesDueAt(0.86f * max, max) == 0 && HulkbusterParts.piecesDueAt(0.85f * max, max) == 1
				&& HulkbusterParts.piecesDueAt(0.25f * max, max) == 5 && HulkbusterParts.piecesDueAt(0.1f * max, max) == 6
				&& HulkbusterParts.piecesDueAt(0f, max) == 6, "one at 85%, five at 25%, all six at 10% (and no more)");
		leave(h, p);
		h.succeed();
	}

	/** v0.17.7: pieces break per 15% threshold a hit CROSSES -- a pod heal that leaves fewer pieces broken than the integrity says doesn't make the next scratch re-break one. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aPodHealIsNotUndoneByTheNextScratch(GameTestHelper h) {
		ServerPlayer p = tony(h);
		float max = IronManEnergy.maxIntegrity(HB);
		damageTo(p, 0.44f * max, -1); // 56% lost: 3 pieces
		h.assertTrue(Integer.bitCount(HulkbusterParts.brokenPieces(chest(p))) == 3, "3 pieces at 44%");
		int k = Integer.numberOfTrailingZeros(HulkbusterParts.brokenPieces(chest(p)));
		HulkbusterParts.restore(p, k); // a pod docks: one piece back, +10%
		float now = IronManEnergy.integrity(p, HB);
		h.assertTrue(Math.abs(now - 0.54f * max) < 0.5f && Integer.bitCount(HulkbusterParts.brokenPieces(chest(p))) == 2, "54%, 2 pieces broken");
		IronManEnergy.setIntegrity(p, HB, now - 10f);
		h.assertTrue(HulkbusterParts.breakCrossed(p, -1, now, now - 10f) == 0 && Integer.bitCount(HulkbusterParts.brokenPieces(chest(p))) == 2,
				"a 10-point scratch crosses no threshold: still 2");
		h.assertTrue(HulkbusterParts.breakCrossed(p, -1, now - 10f, 0.39f * max) == 1 && Integer.bitCount(HulkbusterParts.brokenPieces(chest(p))) == 3,
				"down past 40% (60% lost): one more");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void brokenPiecesTakeTheirPartDown(GameTestHelper h) {
		ServerPlayer p = tony(h);
		ItemStack c = chest(p);
		HulkbusterParts.setPieces(c, 1 << HulkbusterParts.RARM, 0); // the right arm
		h.assertFalse(HulkbusterParts.armWorks(p, true), "a broken right arm");
		h.assertTrue(Boolean.TRUE.equals(EraTwoHulkbusterMoves.side(p, false)), "its blows come from the left");
		h.assertTrue("arm".equals(HulkbusterParts.blockedBy(EraTwoHulkbusterMoves.CANNON_ID, HulkbusterParts.of(p))), "no Palm Cannon with one arm");
		h.assertTrue(Math.abs(HulkbusterParts.damageFactor(p) - HulkbusterParts.ARM_DAMAGE_FACTOR) < 1e-4f, "x0.75 damage");
		HulkbusterParts.setPieces(c, (1 << HulkbusterParts.RARM) | (1 << HulkbusterParts.HEAD), 0); // + the head
		h.assertFalse(HulkbusterParts.helmetWorks(p), "the head down (a flickering HUD, no targeting)");
		h.assertTrue("head".equals(HulkbusterParts.blockedBy(EraTwoHulkbusterMoves.MISSILES_ID, HulkbusterParts.of(p))), "no Missile Swarm");
		IronManEnergy.setIntegrity(p, HB, IronManEnergy.maxIntegrity(HB) * 0.5f); // (a full suit would clear its pieces on the tick)
		HulkbusterParts.setPieces(c, (1 << HulkbusterParts.RARM) | (1 << HulkbusterParts.HEAD) | (1 << HulkbusterParts.LLEG), 0); // + the left leg
		HulkbusterParts.tick(p);
		h.assertTrue(p.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(HulkbusterParts.LEG_SLOW_ID) != null && Math.abs(HulkbusterParts.flightFactor(p) - 0.6) < 1e-6,
				"a broken leg: slower walk, flight x0.6");
		h.assertTrue("leg".equals(HulkbusterParts.blockedBy(EraTwoHulkbusterMoves.SLAM_ID, HulkbusterParts.of(p))), "no Thruster Slam");
		HulkbusterParts.setPieces(c, 1 << HulkbusterParts.TORSO, 0); // the torso
		h.assertTrue("torso".equals(HulkbusterParts.blockedBy(EraTwoHulkbusterMoves.C_ID, HulkbusterParts.of(p))), "a broken torso: no Mega-Beam");
		h.assertTrue(HulkbusterParts.armWorks(p, true) && HulkbusterParts.helmetWorks(p), "the others are back");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true, timeoutTicks = 200)
	public void theOldPieceIsEjectedAt2point5sEvenIfThePodIsShotDown(GameTestHelper h) {
		ServerPlayer p = tony(h);
		float max = IronManEnergy.maxIntegrity(HB);
		damageTo(p, max * 0.84f, HulkbusterParts.RARM); // one 15% step
		int b = HulkbusterParts.brokenPieces(chest(p));
		int piece = Integer.numberOfTrailingZeros(b);
		h.assertTrue(Integer.bitCount(b) == 1 && HulkbusterParts.partOf(piece) == HulkbusterParts.RARM, "a right-arm piece is destroyed");
		h.assertTrue(EraTwoHulkbusterMoves.pressForTests(p, EraTwoHulkbusterMoves.UPLINK_ID), "V calls the pod for it");
		HulkbusterPodEntity pod = HulkbusterPodEntity.activePart(p);
		h.assertTrue(pod != null && pod.part() == piece, "a pod for that piece");
		h.assertTrue(HulkbusterPlateSchedule.PART_LAUNCH == 100 && com.projecthero.mod.ironman.HulkbusterCallSchedule.EJECT_AT == 50, "eject at 2.5 s, launch at 5 s");
		h.runAfterDelay(HulkbusterPodEntity.PART_ARRIVE + 3, () -> {
			h.assertTrue(HulkbusterParts.missingPieces(chest(p)) == 0, "the old piece still on before 2.5 s");
			h.assertTrue(pod.hurt(h.getLevel().damageSources().generic(), 20f) && pod.isRemoved(), "the pod is shot down before the 2.5 s mark");
		});
		h.runAfterDelay(com.projecthero.mod.ironman.HulkbusterCallSchedule.EJECT_AT + 3, () -> {
			h.assertTrue((HulkbusterParts.missingPieces(chest(p)) & (1 << piece)) != 0, "the old piece is ejected anyway at 2.5 s");
			h.assertTrue((HulkbusterParts.brokenPieces(chest(p)) & (1 << piece)) != 0, "and nothing replaces it");
			h.assertTrue(HulkbusterParts.podCharges(p) == 2, "the charge is spent");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true)
	public void aDockedPieceHealsTenPercentUpTo55(GameTestHelper h) {
		ServerPlayer p = tony(h);
		float max = IronManEnergy.maxIntegrity(HB);
		h.assertTrue(Math.abs(HulkbusterParts.healAfterPod(0.40f * max, max) - 0.50f * max) < 0.01f, "40% -> 50%");
		h.assertTrue(Math.abs(HulkbusterParts.healAfterPod(0.50f * max, max) - 0.55f * max) < 0.01f, "50% -> 55% (the cap)");
		h.assertTrue(Math.abs(HulkbusterParts.healAfterPod(0.70f * max, max) - 0.70f * max) < 0.01f, "70% stays 70%");
		damageTo(p, max * 0.40f, -1);
		int before = Integer.bitCount(HulkbusterParts.brokenPieces(chest(p)));
		h.assertTrue(EraTwoHulkbusterMoves.pressForTests(p, EraTwoHulkbusterMoves.UPLINK_ID), "V for one random destroyed piece");
		HulkbusterPodEntity pod = HulkbusterPodEntity.activePart(p);
		int piece = pod.part();
		pod.finishPartForTests();
		h.assertTrue((HulkbusterParts.brokenPieces(chest(p)) & (1 << piece)) == 0 && Integer.bitCount(HulkbusterParts.brokenPieces(chest(p))) == before - 1,
				"exactly that one piece is whole again");
		h.assertTrue(Math.abs(IronManEnergy.integrity(p, HB) - 0.50f * max) < 0.5f, "and the suit healed 10% (" + IronManEnergy.integrity(p, HB) + ")");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void atZeroThePilotIsOutAndThreeChargesFieldRepairIt(GameTestHelper h) {
		ServerPlayer p = tony(h);
		float max = IronManEnergy.maxIntegrity(HB);
		damageTo(p, 40f, -1);
		h.assertTrue(HulkbusterShield.take(p, hb(), h.getLevel().damageSources().generic(), 80f), "the last hit");
		h.assertFalse(IronManArmor.wearingAnyIronMan(p), "at 0 the pilot is thrown out");
		com.projecthero.mod.ironman.entity.IronManSentryEntity suit = h.getLevel().getEntities(IronManEntityTypes.SENTRY,
				new AABB(p.position(), p.position()).inflate(5), x -> p.getUUID().equals(x.ownerId())).get(0);
		h.assertTrue(suit.integrity() <= 0f, "the suit stands empty at 0");
		int brokenBefore = Integer.bitCount(HulkbusterParts.brokenPieces(suit.stack(1)));
		HulkbusterParts.setPods(suit.stack(1), 2, h.getLevel().getGameTime());
		h.assertFalse(suit.fieldRepair(p), "two charges: refused");
		h.assertTrue(suit.integrity() <= 0f, "nothing repaired");
		HulkbusterParts.setPods(suit.stack(1), 3, 0L);
		h.assertTrue(suit.fieldRepair(p), "all three charges: repaired");
		h.assertTrue(Math.abs(suit.integrity() - 0.15f * max) < 0.5f, "to 15% (" + suit.integrity() + ")");
		h.assertTrue(Integer.bitCount(HulkbusterParts.brokenPieces(suit.stack(1))) == Math.max(0, brokenBefore - 3), "three pieces mended");
		h.assertTrue(HulkbusterParts.podCharges(suit.stack(1), h.getLevel().getGameTime()) == 0, "every charge spent");
		h.assertFalse(suit.wrecked(), "working again");
		leave(h, p);
		h.succeed();
	}

	/** v0.18.11 (user): the chest and the helmet never come off: the pod repairs them on the suit, and one shot down leaves them wrecked but on. */
	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true, timeoutTicks = 300)
	public void theChestIsRepairedWhereItIs(GameTestHelper h) {
		ServerPlayer p = tony(h);
		int torso = 1 << HulkbusterParts.TORSO;
		damageTo(p, IronManEnergy.maxIntegrity(HB) * 0.84f, HulkbusterParts.TORSO);
		h.assertTrue(HulkbusterParts.brokenPieces(chest(p)) == torso, "the chest is wrecked");
		h.assertTrue(EraTwoHulkbusterMoves.pressForTests(p, EraTwoHulkbusterMoves.UPLINK_ID), "V calls the pod for it");
		HulkbusterPodEntity pod = HulkbusterPodEntity.activePart(p);
		h.assertTrue(pod != null && pod.repairsInPlace(), "a repair pod");
		h.assertFalse(com.projecthero.mod.ironman.IronManFaceplate.toggle(p), "the helmet stays shut while a pod is at work");
		int hooked = com.projecthero.mod.ironman.hulkbuster1.RepairTime.START + com.projecthero.mod.ironman.hulkbuster1.RepairTime.HOOK;
		h.runAfterDelay(hooked + 10, () -> {
			h.assertTrue(HulkbusterParts.missingPieces(chest(p)) == 0 && HulkbusterParts.brokenPieces(chest(p)) == torso, "nothing has come off");
			h.assertTrue(pod.position().distanceTo(p.position()) < 2.5, "it hangs on the suit: " + pod.position().distanceTo(p.position()));
			h.assertTrue(pod.waiting(), "and can still be shot down");
			pod.finishPartForTests();
			h.assertTrue(HulkbusterParts.brokenPieces(chest(p)) == 0, "whole again");
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.18.11: a pod keeps up with a suit that flies off, and a repair cut short (suit off, death, log-out) costs no charge. */
	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true, timeoutTicks = 200)
	public void aPodKeepsUpAndACutShortRepairIsFree(GameTestHelper h) {
		ServerPlayer p = tony(h);
		damageTo(p, IronManEnergy.maxIntegrity(HB) * 0.84f, HulkbusterParts.RARM);
		h.assertTrue(EraTwoHulkbusterMoves.pressForTests(p, EraTwoHulkbusterMoves.UPLINK_ID), "V calls the pod");
		HulkbusterPodEntity pod = HulkbusterPodEntity.activePart(p);
		p.setPos(p.getX(), p.getY() + 60, p.getZ());
		h.assertTrue(pod.podAt(HulkbusterPodEntity.PART_ARRIVE).distanceTo(p.position()) < 10, "it hovers beside the suit, 60 blocks up");
		ItemStack c = chest(p);
		p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		h.runAfterDelay(3, () -> {
			h.assertTrue(HulkbusterPodEntity.activePart(p) == null, "the suit is off: the pod gives up");
			h.assertTrue(HulkbusterParts.podCharges(c, h.getLevel().getGameTime()) == 3, "and no charge is lost");
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.18.11: both repair clips, played through: a closed box of machinery behind every plate that is off, four old plates off, four new ones on. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theRepairClipsAreWhole(GameTestHelper h) {
		for (int part : new int[] { HulkbusterParts.HEAD, HulkbusterParts.TORSO }) {
			h.assertTrue(HulkbusterCallSchedule.partDone(part) == com.projecthero.mod.ironman.hulkbuster1.RepairTime.done(), "done with the clip");
			com.projecthero.mod.ironman.hulkbuster1.WorkshopClip.Track k = com.projecthero.mod.ironman.hulkbuster1.WorkshopClip.repair(part);
			h.assertTrue(k.length == com.projecthero.mod.ironman.hulkbuster1.RepairTime.END && k.light == com.projecthero.mod.ironman.hulkbuster1.RepairTime.HOME, "the game's clock is the clip's");
			h.assertTrue(k.ends(".old_").size() == 4 && k.ends(".new_").size() == 4, "four plates off, four on");
			for (float t = 0; t < k.length; t += 0.5f) {
				h.assertTrue(k.play(t).stream().anyMatch(q -> q.shape().name().startsWith("bay")), "the box is there at " + t);
			}
			for (com.projecthero.mod.ironman.hulkbuster1.WorkshopClip.Placed q : k.play(com.projecthero.mod.ironman.hulkbuster1.RepairTime.HOME)) {
				float[] m = q.matrix();
				h.assertTrue(!q.shape().name().contains(".new_") || Math.abs(m[3]) + Math.abs(m[7]) + Math.abs(m[11]) + Math.abs(m[0] - 1) + Math.abs(m[5] - 1) < 0.05f, q.shape().name() + " is home");
			}
		}
		h.succeed();
	}

	/** v0.18.11: a new limb docks whole inside the old time: lined up, twisted home, clank, fist / stamp, all before the pod is done. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aNewLimbTwistsHomeAndIsStillWhenThePodIsDone(GameTestHelper h) {
		for (int part = 0; part < HulkbusterParts.COUNT; part++) {
			boolean limb = part >= HulkbusterParts.LARM;
			h.assertTrue(HulkbusterCallSchedule.limb(part) == limb, "limb " + part);
			if (limb) {
				h.assertTrue(HulkbusterCallSchedule.partDone(part) - HulkbusterPlateSchedule.PART_LAUNCH >= HulkbusterCallSchedule.FIST_END, "the fist is done before the dock, part " + part);
			}
		}
		float away = HulkbusterCallSchedule.limbAway(0), turn = HulkbusterCallSchedule.limbTurn(0);
		for (float t = 0; t <= 60; t += 0.25f) {
			float a = HulkbusterCallSchedule.limbAway(t), r = HulkbusterCallSchedule.limbTurn(t);
			h.assertTrue(a <= away + 1e-4 && r <= turn + 1e-3 && away - a < 0.1f && turn - r < 8f, "it closes in without a jump at " + t);
			away = a;
			turn = r;
			if (t >= HulkbusterCallSchedule.LIMB_LOCK) {
				h.assertTrue(a == 0f && r < 1e-3, "home from the clank on, " + t);
			} else {
				h.assertTrue(HulkbusterCallSchedule.fist(t) == 0f && HulkbusterCallSchedule.forearmUp(t) == 0f && HulkbusterCallSchedule.legUp(t) == 0f, "nothing moves before it is on, " + t);
			}
		}
		h.assertTrue(HulkbusterCallSchedule.fist(HulkbusterCallSchedule.FIST_SHUT) > 0.99f && HulkbusterCallSchedule.fist(HulkbusterCallSchedule.FIST_END) < 0.01f, "clenched, then open");
		h.assertTrue(HulkbusterCallSchedule.legUp(HulkbusterCallSchedule.STAMP_LIFT) > 0.99f && HulkbusterCallSchedule.legUp(HulkbusterCallSchedule.STAMP) < 0.01f, "lifted, then stamped");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sixPiecesOldTwelvePieceSavesAndEjectedFirst(GameTestHelper h) {
		ServerPlayer p = tony(h);
		ItemStack c = chest(p);
		// an old (12-piece) save: the right gauntlet and the faceplate -> the right arm and the head
		c.set(com.projecthero.mod.item.ModDataComponents.HULKBUSTER_PIECES, (1 << 4) | (1 << 11) | ((1 << 11) << 12));
		h.assertTrue(HulkbusterParts.brokenPieces(c) == ((1 << HulkbusterParts.RARM) | (1 << HulkbusterParts.HEAD)), "old saves map onto the six");
		h.assertTrue(HulkbusterParts.missingPieces(c) == 0, "a helmet an old save had off is back on, wrecked: only limbs come off now");
		// a leg that dropped when its pod was shot down comes first, every time (it used to wait behind the rest)
		IronManEnergy.setIntegrity(p, HB, IronManEnergy.maxIntegrity(HB) * 0.5f);
		HulkbusterParts.setPieces(c, (1 << HulkbusterParts.RARM) | (1 << HulkbusterParts.LLEG) | (1 << HulkbusterParts.HEAD), 1 << HulkbusterParts.LLEG | 1 << HulkbusterParts.HEAD);
		for (int i = 0; i < 20; i++) {
			h.assertTrue(HulkbusterParts.randomDestroyed(p) == HulkbusterParts.LLEG, "the lost leg first");
		}
		// a replacement arm brings both of its call pieces (shoulder, then gauntlet); nothing of the other limbs
		int mine = 0;
		for (int k = 0; k < com.projecthero.mod.ironman.HulkbusterCallSchedule.PARTS.size(); k++) {
			int l = com.projecthero.mod.ironman.HulkbusterCallSchedule.partLaunch(k, HulkbusterParts.RARM);
			boolean arm = com.projecthero.mod.ironman.HulkbusterCallSchedule.PARTS.get(k).part() == HulkbusterParts.RARM;
			h.assertTrue(arm ? l >= HulkbusterPlateSchedule.PART_LAUNCH : l == -1, "call piece " + k + " in the arm replacement: " + arm);
			mine += arm ? 1 : 0;
		}
		h.assertTrue(mine >= 2 && com.projecthero.mod.ironman.HulkbusterCallSchedule.partDone(HulkbusterParts.RARM) > HulkbusterPlateSchedule.PART_LAUNCH,
				"the whole arm builds on");
		leave(h, p);
		h.succeed();
	}
}
