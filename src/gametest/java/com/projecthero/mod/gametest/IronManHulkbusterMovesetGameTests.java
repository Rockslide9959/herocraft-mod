package com.projecthero.mod.gametest;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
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
		float sum = 0f;
		for (float v : HulkbusterParts.POOL) {
			sum += v;
		}
		h.assertTrue(Math.abs(sum - IronManEnergy.maxIntegrity(HB)) < 0.01f, "the six pools add up to the suit's 2500 (" + sum + ")");
		h.assertTrue(HulkbusterParts.POD_CHARGES_MAX == 3 && HulkbusterParts.POD_REGEN_TICKS == 2400, "3 pods, one back every 2 minutes");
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

	@GameTest(template = EMPTY_STRUCTURE)
	public void hitsLandOnThePartTheyStrike(GameTestHelper h) {
		ServerPlayer p = tony(h);
		RandomSource rnd = RandomSource.create(7);
		double hgt = p.getBbHeight();
		Vec3 front = p.position().add(0, 0, 3);
		for (int i = 0; i < 40; i++) {
			h.assertTrue(HulkbusterParts.routeFrom(p, front.add(0, HulkbusterParts.SUIT_HEIGHT * 1.1, 0), rnd) == HulkbusterParts.HEAD, "from over the top = the helmet");
			h.assertTrue(HulkbusterParts.routeFrom(p, p.position().add(0, hgt * 1.5, 0.2), rnd) == HulkbusterParts.HEAD, "from straight above = the helmet");
			int mid = HulkbusterParts.routeFrom(p, front.add(0, hgt * 0.6, 0), rnd);
			h.assertTrue(mid == HulkbusterParts.TORSO || mid == HulkbusterParts.LARM || mid == HulkbusterParts.RARM, "the front = chest / arms");
			int low = HulkbusterParts.routeFrom(p, front.add(0, hgt * 0.15, 0), rnd);
			h.assertTrue(low == HulkbusterParts.LLEG || low == HulkbusterParts.RLEG, "low = the legs");
			h.assertTrue(HulkbusterParts.routeFrom(p, p.position().add(0, hgt * 0.6, -3), rnd) == HulkbusterParts.TORSO, "behind = the chest");
			int fall = HulkbusterParts.route(p, h.getLevel().damageSources().fall(), rnd);
			h.assertTrue(fall == HulkbusterParts.LLEG || fall == HulkbusterParts.RLEG, "falls = the legs");
		}
		// a real hit through the shield: the suit and the part lose the same amount
		float max = IronManEnergy.maxIntegrity(HB);
		h.assertTrue(HulkbusterShield.take(p, hb(), from(h, p.position().add(0, HulkbusterParts.SUIT_HEIGHT * 1.2, 0.2)), 60f), "the suit soaks it");
		float[] eff = HulkbusterParts.of(p);
		h.assertTrue(Math.abs(eff[HulkbusterParts.HEAD] - 60f / HulkbusterParts.HEAD_INTEGRITY) < 0.002f, "the helmet took 60 of its 300");
		h.assertTrue(Math.abs(IronManEnergy.integrity(p, HB) - (max - 60f)) < 0.01f, "and the suit 60 of its 2500");
		h.assertTrue(Math.abs(HulkbusterParts.weighted(HulkbusterParts.raw(chest(p))) - 60f / max) < 1e-3f, "parts and integrity agree");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ ejects

	@GameTest(template = EMPTY_STRUCTURE)
	public void anArmEjectsAndTakesThatSidesBlowsAway(GameTestHelper h) {
		ServerPlayer p = tony(h);
		HulkbusterParts.setPods(chest(p), 0, h.getLevel().getGameTime()); // no auto replacement in this test
		float max = IronManEnergy.maxIntegrity(HB);
		IronManEnergy.setIntegrity(p, HB, max - HulkbusterParts.ARM_INTEGRITY);
		HulkbusterParts.hit(p, HulkbusterParts.RARM, HulkbusterParts.ARM_INTEGRITY);
		h.assertTrue(HulkbusterParts.broken(HulkbusterParts.of(p)[HulkbusterParts.RARM]), "the right arm is gone");
		List<HulkbusterDebrisEntity> debris = h.getLevel().getEntities(IronManEntityTypes.HULKBUSTER_DEBRIS,
				new AABB(p.position(), p.position()).inflate(6), d -> d.part() == HulkbusterParts.RARM);
		h.assertTrue(debris.isEmpty(), "v0.17.7 (user): a destroyed part stays on -- nothing blows off by itself");
		h.assertTrue(p.getInventory().items.stream().allMatch(ItemStack::isEmpty), "never an item");
		h.assertFalse(HulkbusterParts.armWorks(p, true), "right arm dead");
		h.assertTrue(Boolean.TRUE.equals(EraTwoHulkbusterMoves.side(p, false)), "the right's blows come from the left");
		h.assertTrue(HulkbusterParts.twoFistFactor(p) == HulkbusterParts.ONE_ARM_FACTOR, "two-fisted moves at x0.6");
		h.assertTrue(HulkbusterParts.blockedBy(EraTwoHulkbusterMoves.PALM_ID, HulkbusterParts.of(p)) == null, "one palm still fires");
		IronManEnergy.setIntegrity(p, HB, IronManEnergy.integrity(p, HB) - HulkbusterParts.ARM_INTEGRITY);
		HulkbusterParts.hit(p, HulkbusterParts.LARM, HulkbusterParts.ARM_INTEGRITY);
		h.assertTrue(EraTwoHulkbusterMoves.side(p, false) == null, "no arms: no side");
		h.assertFalse(IronManComicRouter.fireForTests(p, hb(), 1, false), "no Palm Repulsor");
		h.assertFalse(IronManComicRouter.fireForTests(p, hb(), 4, false), "no Ground Pound");
		h.assertTrue(IronManComicRouter.fireForTests(p, hb(), 3, false), "the boot jets still ram");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aLegEjectsTheWalkSlowsAndTheFlightDrops(GameTestHelper h) {
		ServerPlayer p = tony(h);
		HulkbusterParts.setPods(chest(p), 0, h.getLevel().getGameTime());
		IronManEnergy.setIntegrity(p, HB, IronManEnergy.maxIntegrity(HB) - HulkbusterParts.LEG_INTEGRITY - 50f);
		HulkbusterParts.hit(p, HulkbusterParts.LLEG, HulkbusterParts.LEG_INTEGRITY + 50f); // more than it had: the rest runs into the chest
		HulkbusterParts.tick(p);
		h.assertTrue(p.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(HulkbusterParts.LEG_SLOW_ID) != null, "slower walk");
		h.assertTrue(Math.abs(HulkbusterParts.flightFactor(p) - 0.6) < 1e-6, "flight x0.6 (v0.17.7: harsher)");
		h.assertTrue(HulkbusterParts.of(p)[HulkbusterParts.TORSO] > 0f, "the overflow went into the chest");
		h.assertTrue(HulkbusterParts.helmetWorks(p), "the helmet is still there");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aDestroyedChestShutsTheSuitDownAndThrowsThePilotOut(GameTestHelper h) {
		ServerPlayer p = tony(h);
		float max = IronManEnergy.maxIntegrity(HB);
		float[] d = new float[HulkbusterParts.COUNT];
		d[HulkbusterParts.TORSO] = 0.98f;
		HulkbusterParts.write(chest(p), d);
		IronManEnergy.setIntegrity(p, HB, max - HulkbusterParts.CHEST_INTEGRITY * 0.98f);
		// from behind at chest height = the chest
		h.assertTrue(HulkbusterShield.take(p, hb(), from(h, p.position().add(0, p.getBbHeight() * 0.6, -3)), 40f), "the suit takes it");
		h.assertFalse(IronManArmor.wearingAnyIronMan(p), "the pilot is out");
		h.assertTrue(h.getLevel().getEntities(IronManEntityTypes.SENTRY, new AABB(p.position(), p.position()).inflate(4),
				s -> p.getUUID().equals(s.ownerId())).size() == 1, "the suit stands shut down");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aMissingHelmetLosesTheLockOn(GameTestHelper h) {
		ServerPlayer p = tony(h);
		HulkbusterParts.setPods(chest(p), 0, h.getLevel().getGameTime());
		IronManEnergy.setIntegrity(p, HB, IronManEnergy.maxIntegrity(HB) - HulkbusterParts.HEAD_INTEGRITY);
		HulkbusterParts.hit(p, HulkbusterParts.HEAD, HulkbusterParts.HEAD_INTEGRITY);
		h.assertFalse(HulkbusterParts.helmetWorks(p), "no helmet");
		Vec3 look = p.getLookAngle();
		boolean wandered = false;
		for (int i = 0; i < 40 && !wandered; i++) {
			p.tickCount += 7;
			wandered = HulkbusterParts.beamWobble(p, look).distanceTo(look) > 0.01;
		}
		h.assertTrue(wandered, "the aim wanders");
		leave(h, p);
		h.succeed();
	}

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

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true)
	public void aBrokenPartCallsAPodAndTheReplacementRestoresIt(GameTestHelper h) {
		ServerPlayer p = tony(h);
		float max = IronManEnergy.maxIntegrity(HB);
		IronManEnergy.setIntegrity(p, HB, max - HulkbusterParts.ARM_INTEGRITY);
		HulkbusterParts.hit(p, HulkbusterParts.LARM, HulkbusterParts.ARM_INTEGRITY);
		for (int i = 0; i < 40; i++) {
			p.tickCount++;
			HulkbusterParts.tick(p);
		}
		h.assertTrue(HulkbusterPodEntity.activePart(p) == null, "v0.17.7 (user): nothing is replaced on its own");
		h.assertTrue(EraTwoHulkbusterMoves.pressForTests(p, EraTwoHulkbusterMoves.UPLINK_ID), "V calls Veronica for the missing arm");
		HulkbusterPodEntity pod = HulkbusterPodEntity.activePart(p);
		h.assertTrue(pod != null && pod.part() == HulkbusterParts.LARM, "a pod for the left arm");
		h.assertTrue(HulkbusterParts.podCharges(p) == 2, "a charge spent");
		h.assertTrue(HulkbusterPlateSchedule.partDone(HulkbusterParts.LARM) > HulkbusterPodEntity.PART_ARRIVE, "it builds on after it arrives");
		h.assertTrue(Math.abs(pod.anchor().y - p.getY()) < 1.01 && pod.anchor().subtract(p.position()).horizontalDistance() > 3.0, "it lands beside the suit");
		h.assertTrue(HulkbusterPlateSchedule.PART_LAUNCH - HulkbusterPodEntity.PART_ARRIVE >= 100, "and waits 5 s before the part launches");
		pod.finishPartForTests();
		h.assertTrue(HulkbusterParts.armWorks(p, false), "the left arm is back");
		h.assertTrue(Math.abs(IronManEnergy.integrity(p, HB) - (max - HulkbusterParts.ARM_INTEGRITY)) < 0.5f,
				"v0.17.7 (user): no integrity back above 15% (" + IronManEnergy.integrity(p, HB) + ")");
		h.assertFalse(h.getLevel().getEntities(IronManEntityTypes.HULKBUSTER_DEBRIS, new AABB(p.position(), p.position()).inflate(8),
				d -> d.part() == HulkbusterParts.LARM).isEmpty(), "the old arm blew off as the new one launched");
		// under 15%: the new part brings its whole share back
		IronManEnergy.setIntegrity(p, HB, 300f);
		HulkbusterParts.setPods(chest(p), 3, 0L);
		HulkbusterParts.hit(p, HulkbusterParts.HEAD, HulkbusterParts.HEAD_INTEGRITY);
		IronManEnergy.setIntegrity(p, HB, 300f);
		h.assertTrue(EraTwoHulkbusterMoves.pressForTests(p, EraTwoHulkbusterMoves.UPLINK_ID), "V for the helmet");
		HulkbusterPodEntity pod2 = HulkbusterPodEntity.activePart(p);
		pod2.finishPartForTests();
		h.assertTrue(Math.abs(IronManEnergy.integrity(p, HB) - (300f + HulkbusterParts.HEAD_INTEGRITY)) < 0.5f,
				"below 15%: the helmet's 300 come back (" + IronManEnergy.integrity(p, HB) + ")");
		h.assertTrue(pod.done(), "the pod leaves");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true)
	public void theVeronicaUplinkSwapsTheMostDamagedPart(GameTestHelper h) {
		ServerPlayer p = tony(h);
		float max = IronManEnergy.maxIntegrity(HB);
		h.assertFalse(EraTwoHulkbusterMoves.pressForTests(p, EraTwoHulkbusterMoves.UPLINK_ID), "nothing to swap on a whole suit");
		IronManEnergy.setIntegrity(p, HB, max - 175f);
		HulkbusterParts.hit(p, HulkbusterParts.RLEG, 175f); // half the leg
		h.assertTrue(EraTwoHulkbusterMoves.pressForTests(p, EraTwoHulkbusterMoves.UPLINK_ID), "V swaps it");
		h.assertFalse(HulkbusterParts.broken(HulkbusterParts.of(p)[HulkbusterParts.RLEG]), "the old leg stays on until the new one launches");
		h.assertTrue(Math.abs(IronManEnergy.integrity(p, HB) - (max - 175f)) < 0.5f, "no integrity change on the call");
		HulkbusterPodEntity pod = HulkbusterPodEntity.activePart(p);
		h.assertTrue(pod != null && pod.part() == HulkbusterParts.RLEG, "a pod brings a new one");
		h.assertFalse(EraTwoHulkbusterMoves.pressForTests(p, EraTwoHulkbusterMoves.UPLINK_ID), "one pod at a time");
		pod.finishPartForTests();
		h.assertFalse(HulkbusterParts.broken(HulkbusterParts.of(p)[HulkbusterParts.RLEG]), "a new leg");
		h.assertTrue(Math.abs(IronManEnergy.integrity(p, HB) - (max - 175f)) < 0.5f, "a new leg, but no integrity back above 15%");
		HulkbusterParts.setPods(chest(p), 0, h.getLevel().getGameTime());
		IronManEnergy.setIntegrity(p, HB, max - 100f);
		HulkbusterParts.hit(p, HulkbusterParts.HEAD, 100f);
		h.assertFalse(EraTwoHulkbusterMoves.pressForTests(p, EraTwoHulkbusterMoves.UPLINK_ID), "no charge: refused");
		h.assertTrue(HulkbusterParts.of(p)[HulkbusterParts.HEAD] > 0f, "and the helmet keeps its damage");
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

	// ------------------------------------------------------------------ v0.17.7 (user): exit, recall, the 12-part call

	@GameTest(template = EMPTY_STRUCTURE)
	public void theCallIsTwelvePartsFromTheChestOutEndingWithTheFaceplate(GameTestHelper h) {
		List<com.projecthero.mod.ironman.HulkbusterCallSchedule.Part> parts = com.projecthero.mod.ironman.HulkbusterCallSchedule.PARTS;
		h.assertTrue(parts.size() == 12, "12 parts");
		h.assertTrue("chest".equals(parts.get(0).name()), "the chest first");
		h.assertTrue("faceplate".equals(parts.get(parts.size() - 1).name()), "the faceplate last");
		int lastLaunch = -1;
		for (com.projecthero.mod.ironman.HulkbusterCallSchedule.Part pt : parts) {
			h.assertTrue(pt.launch() >= lastLaunch, pt.name() + " leaves after the one before (chest outwards)");
			h.assertTrue(pt.launch() >= HulkbusterPodEntity.BUILD_ARRIVE, pt.name() + " not before the pod is there");
			h.assertTrue(pt.lock() <= HulkbusterPodEntity.BUILD_DONE, pt.name() + " on before the suit goes on for real");
			lastLaunch = pt.launch();
		}
		com.projecthero.mod.ironman.HulkbusterCallSchedule.Part face = parts.get(parts.size() - 1);
		for (com.projecthero.mod.ironman.HulkbusterCallSchedule.Part pt : parts) {
			h.assertTrue(pt == face || pt.lock() < face.lock(), pt.name() + " locks before the faceplate");
		}
		h.assertTrue(com.projecthero.mod.ironman.HulkbusterCallSchedule.lastLock() <= com.projecthero.mod.ironman.HulkbusterCallSchedule.POWER_ON, "the lights come on as the faceplate shuts");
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
		h.assertTrue(com.projecthero.mod.ironman.HulkbusterCallSchedule.GROUND_POD_DELIVERY, "on the ground a pod delivers the standing suit");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true, timeoutTicks = 200)
	public void shiftCStepsOutAndTheUplinkPodTakesTheSuitAway(GameTestHelper h) {
		ServerPlayer p = tony(h);
		p.setShiftKeyDown(true);
		com.projecthero.mod.ironman.ability.era1.SentryShiftC.key(p, true); // a press, no hold
		p.setShiftKeyDown(false);
		h.assertFalse(IronManArmor.wearingAnyIronMan(p), "Shift+C: out of the suit at once");
		List<com.projecthero.mod.ironman.entity.IronManSentryEntity> left = h.getLevel().getEntities(IronManEntityTypes.SENTRY,
				new AABB(p.position(), p.position()).inflate(5), x -> p.getUUID().equals(x.ownerId()));
		h.assertTrue(left.size() == 1 && left.get(0).hulkbuster(), "the suit is left standing");
		com.projecthero.mod.ironman.entity.IronManSentryEntity suit = left.get(0);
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
	public void aGroundCallLandsAPodOnTheStandingSuit(GameTestHelper h) {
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
		h.assertTrue(com.projecthero.mod.ironman.crate.HulkbusterCrate.use(p, key, false), "a right-click with the Uplink calls it on the ground");
		List<HulkbusterPodEntity> pods = h.getLevel().getEntities(IronManEntityTypes.HULKBUSTER_POD, new AABB(p.position(), p.position()).inflate(80),
				x -> p.getUUID().equals(x.ownerUuid()));
		h.assertTrue(pods.size() == 1 && pods.get(0).mode() == HulkbusterPodEntity.MODE_DELIVER, "a pod comes down to land on the ground");
		h.assertTrue(p.getVehicle() == null, "nobody rides it");
		pods.get(0).finishDeliverForTests();
		List<com.projecthero.mod.ironman.entity.IronManSentryEntity> suits = h.getLevel().getEntities(IronManEntityTypes.SENTRY,
				new AABB(p.position(), p.position()).inflate(40), x -> p.getUUID().equals(x.ownerId()));
		h.assertTrue(suits.size() == 1 && suits.get(0).hulkbuster() && !suits.get(0).crated(), "it opens on the standing suit");
		com.projecthero.mod.ironman.entity.IronManSentryEntity suit = suits.get(0);
		p.teleportTo(suit.getX(), suit.getY(), suit.getZ() - 1.5);
		h.assertTrue(suit.use(p, false), "a right-click climbs in");
		h.assertFalse(com.projecthero.mod.ironman.suit.PortableDeploy.deployFromC(p), "C never calls the Hulkbuster");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void typicalHitsSpreadOverThePartsAndTheHelmetIsTheMinority(GameTestHelper h) {
		// v0.17.7 (user: "the head seems to be the only thing that really takes damage")
		ServerPlayer p = tony(h);
		p.getAttribute(Attributes.SCALE).setBaseValue(1.45); // the full-size suit
		HulkbusterParts.setPods(chest(p), 0, h.getLevel().getGameTime()); // no replacements: see what breaks
		RandomSource rnd = RandomSource.create(42);
		int[] count = new int[HulkbusterParts.COUNT];
		boolean[] broke = new boolean[HulkbusterParts.COUNT];
		float max = IronManEnergy.maxIntegrity(HB);
		float taken = 0f;
		int n = 0;
		for (int i = 0; i < 900; i++) {
			double ang = rnd.nextDouble() * Math.PI * 1.4 - Math.PI * 0.7; // mostly from the front half
			Vec3 dir = new Vec3(Math.sin(ang), 0, Math.cos(ang));
			int part;
			switch (i % 6) {
				case 0 -> part = HulkbusterParts.routeFrom(p, p.position().add(dir.scale(1.2)).add(0, 1.74 - 0.35, 0), rnd); // zombie / skeleton blow
				case 1 -> part = HulkbusterParts.routeFrom(p, p.position().add(dir.scale(0.5)).add(0, 0.6 + rnd.nextDouble() * 2.2, 0), rnd); // an arrow / bolt where it struck
				case 2 -> part = HulkbusterParts.routeFrom(p, p.position().add(dir.scale(1.0)).add(0, 0.65 - 0.35, 0), rnd); // a spider / small mob
				case 3 -> part = HulkbusterParts.routeFrom(p, p.position().add(dir.scale(2.0)).add(0, 0.85, 0), rnd); // a creeper blast
				case 4 -> part = HulkbusterParts.routeFrom(p, p.position().add(dir.scale(1.5)).add(0, 2.4 - 0.35, 0), rnd); // an enderman / a tall mob
				default -> part = HulkbusterParts.route(p, h.getLevel().damageSources().fall(), rnd);
			}
			count[part]++;
			n++;
			if (part != HulkbusterParts.TORSO && !broke[part] && taken + 25f < max - 1f) {
				taken += 25f;
				IronManEnergy.setIntegrity(p, HB, max - taken);
				HulkbusterParts.hit(p, part, 25f);
				broke[part] = HulkbusterParts.broken(HulkbusterParts.of(p)[part]);
			}
		}
		for (int i = 0; i < HulkbusterParts.COUNT; i++) {
			h.assertTrue(count[i] > n / 30, HulkbusterParts.NAMES[i] + " takes its share of hits (" + count[i] + " of " + n + ")");
			if (i != HulkbusterParts.TORSO) {
				h.assertTrue(broke[i], HulkbusterParts.NAMES[i] + " can be shot off");
			}
		}
		h.assertTrue(count[HulkbusterParts.HEAD] < n / 5, "the helmet is the minority (" + count[HulkbusterParts.HEAD] + " of " + n + ")");
		h.assertTrue(count[HulkbusterParts.TORSO] + count[HulkbusterParts.LARM] + count[HulkbusterParts.RARM] > count[HulkbusterParts.HEAD] * 2,
				"chest and arms take far more than the helmet");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ v0.17.7 (user): the pod waits, harsher penalties, an unpowered suit

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true)
	public void theWaitingPodCanBeShotDownAndThePartStaysLost(GameTestHelper h) {
		ServerPlayer p = tony(h);
		float max = IronManEnergy.maxIntegrity(HB);
		IronManEnergy.setIntegrity(p, HB, max - HulkbusterParts.ARM_INTEGRITY);
		HulkbusterParts.hit(p, HulkbusterParts.RARM, HulkbusterParts.ARM_INTEGRITY);
		h.assertTrue(EraTwoHulkbusterMoves.pressForTests(p, EraTwoHulkbusterMoves.UPLINK_ID), "V calls the pod");
		HulkbusterPodEntity pod = HulkbusterPodEntity.activePart(p);
		h.assertFalse(pod.waiting(), "not attackable while it is still flying in");
		h.runAfterDelay(HulkbusterPodEntity.PART_ARRIVE + 4, () -> {
			h.assertTrue(pod.waiting() && pod.isPickable(), "landed: waiting and attackable");
			h.assertFalse(pod.hurt(h.getLevel().damageSources().playerAttack(p), 50f), "its own pilot's blows never count");
			h.assertTrue(pod.podDamageForTests() == 0f, "nothing taken from the pilot");
			h.assertTrue(pod.hurt(h.getLevel().damageSources().generic(), 12f), "a mob's hit lands");
			h.assertFalse(pod.isRemoved(), "12 is not enough");
			pod.hurt(h.getLevel().damageSources().generic(), 8f);
			h.assertTrue(pod.isRemoved(), "20 damage destroys it");
			h.assertTrue(HulkbusterParts.broken(HulkbusterParts.of(p)[HulkbusterParts.RARM]), "no replacement: the arm stays gone");
			h.assertTrue(HulkbusterParts.podCharges(p) == 2, "and the charge is spent");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void missingPartsCrippleTheSuit(GameTestHelper h) {
		ServerPlayer p = tony(h);
		HulkbusterParts.setPods(chest(p), 0, h.getLevel().getGameTime());
		float max = IronManEnergy.maxIntegrity(HB);
		h.assertTrue(HulkbusterParts.damageFactor(p) == 1f, "whole: full damage");
		IronManEnergy.setIntegrity(p, HB, max - HulkbusterParts.ARM_INTEGRITY);
		HulkbusterParts.hit(p, HulkbusterParts.LARM, HulkbusterParts.ARM_INTEGRITY);
		float[] eff = HulkbusterParts.of(p);
		h.assertTrue(Math.abs(HulkbusterParts.damageFactor(p) - HulkbusterParts.ARM_DAMAGE_FACTOR) < 1e-4f, "one arm: x0.75 damage");
		h.assertTrue("arm".equals(HulkbusterParts.blockedBy(EraTwoHulkbusterMoves.CANNON_ID, eff))
				&& "arm".equals(HulkbusterParts.blockedBy(EraTwoHulkbusterMoves.POUND_ID, eff)), "no Palm Cannon / Ground Pound with one arm");
		h.assertTrue(HulkbusterParts.blockedBy(EraTwoHulkbusterMoves.PALM_ID, eff) == null, "the other palm still fires");
		IronManEnergy.setIntegrity(p, HB, IronManEnergy.integrity(p, HB) - HulkbusterParts.LEG_INTEGRITY);
		HulkbusterParts.hit(p, HulkbusterParts.RLEG, HulkbusterParts.LEG_INTEGRITY);
		eff = HulkbusterParts.of(p);
		h.assertTrue("leg".equals(HulkbusterParts.blockedBy(EraTwoHulkbusterMoves.SLAM_ID, eff)), "no Thruster Slam with a leg gone");
		h.assertTrue(HulkbusterParts.blockedBy(EraTwoHulkbusterMoves.CHARGE_ID, eff) == null, "the charge still runs on one boot");
		IronManEnergy.setIntegrity(p, HB, IronManEnergy.integrity(p, HB) - HulkbusterParts.HEAD_INTEGRITY);
		HulkbusterParts.hit(p, HulkbusterParts.HEAD, HulkbusterParts.HEAD_INTEGRITY);
		eff = HulkbusterParts.of(p);
		h.assertTrue("head".equals(HulkbusterParts.blockedBy(EraTwoHulkbusterMoves.MISSILES_ID, eff)), "no Missile Swarm without the helmet");
		float three = HulkbusterParts.ARM_DAMAGE_FACTOR * HulkbusterParts.LEG_DAMAGE_FACTOR * HulkbusterParts.HEAD_DAMAGE_FACTOR;
		h.assertTrue(Math.abs(HulkbusterParts.damageFactor(p) - three) < 1e-4f && three < 0.6f, "three parts gone: under 60% damage (" + three + ")");
		h.assertTrue(HulkbusterParts.flightFactor(p) < 0.61, "flight cut");
		IronManEnergy.setIntegrity(p, HB, IronManEnergy.integrity(p, HB) - HulkbusterParts.LEG_INTEGRITY);
		HulkbusterParts.hit(p, HulkbusterParts.LLEG, HulkbusterParts.LEG_INTEGRITY);
		h.assertTrue("legs".equals(HulkbusterParts.blockedBy(EraTwoHulkbusterMoves.CHARGE_ID, HulkbusterParts.of(p))), "no legs: no thrusters");
		h.assertTrue(HulkbusterParts.flightFactor(p) < 0.37, "both legs: flight x0.36");
		// a cracked chest bleeds the reactor and, past half, the beam is gone
		float[] d = HulkbusterParts.raw(chest(p));
		d[HulkbusterParts.TORSO] = 0.6f;
		HulkbusterParts.write(chest(p), d);
		IronManEnergy.setIntegrity(p, HB, 600f);
		h.assertTrue("torso".equals(HulkbusterParts.blockedBy(EraTwoHulkbusterMoves.C_ID, HulkbusterParts.of(p))), "no Mega-Beam past half the chest");
		float before = IronManEnergy.energy(p, HB);
		p.tickCount = 20;
		HulkbusterParts.tick(p);
		h.assertTrue(IronManEnergy.energy(p, HB) < before, "the cracked chest bleeds the reactor");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void theEmptySuitStandsUnpoweredAndARightClickClimbsIn(GameTestHelper h) {
		ServerPlayer p = tony(h);
		p.setShiftKeyDown(true);
		com.projecthero.mod.ironman.ability.era1.SentryShiftC.key(p, true);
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
	public void anAirCallBuildsOntoYouWhileYouMove(GameTestHelper h) {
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
		h.assertTrue(p.getVehicle() == null, "you are free to move: nobody rides the pod");
		pods.get(0).finishBuild(h.getLevel(), p);
		h.assertTrue(HulkbusterParts.wearing(p), "built on");
		leave(h, p);
		h.succeed();
	}
}
