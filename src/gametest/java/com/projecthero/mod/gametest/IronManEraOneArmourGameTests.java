package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.item.ModDataComponents;
import com.projecthero.mod.ironman.HulkbusterShield;
import com.projecthero.mod.ironman.IronManDamage;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.IronManPassives;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.crate.StandingSuitEntity;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.ui.IronManComicText;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/**
 * v0.17.7 (user, one armour system for every suit -- began as the Mk I / II / III "Era I armour"): no suit absorbs a share
 * of a hit. The wearer takes every hit after the suit's armour / toughness and its Resistance ({@code SuitDefence}) and
 * integrity drops by the suit's share of the final damage taken. The Hulkbuster keeps its shield: the suit soaks
 * every hit itself and the pilot takes none. Platform / Gantry repair in 4 minutes for every suit, standing-suit iron +100 / +900,
 * and integrity saved against an older max is rescaled proportionally.
 */
public class IronManEraOneArmourGameTests implements FabricGameTest {
	/** The user's table: id, h/c/l/b, toughness a piece, Resistance level (0 = none), max integrity. */
	private static final String[] IDS = { "mark_1", "mark_1_v2", "mark_iii", "mark_4", "mark_v", "mark_2", "mark_6", "mark_vii",
			"mark_9", "mark_8", "mark_11", "mark_12", "mark_14", "mark_15", "hulkbuster_2", "mark_16" }; // v0.18.11: + the Mk XI Sentinel and on; the Mk XVI is real plates
	/** v0.18.11 (user): diamond in every suit but the two Hulkbusters, and this Resistance. Written out here on purpose, not read from the table. */
	private static final int[] DIAMOND = { 3, 8, 6, 3 };
	private static final int[] RESISTANCE = { 1, 1, 1, 1, 1, 1, 1, 1, 2, 0, 2, 2, 3, 3, 2, 3 };
	private static final String[] NANO = { "mark_17", "mark_18", "mark_19", "mark_20" };
	private static final int[] NANO_RESISTANCE = { 3, 3, 3, 4 };
	private static final float[] POOLS = { 600f, 700f, 900f, 1000f, 800f, 1100f, 1300f, 1400f, 1500f, 1500f, 2000f, 1300f, 1600f, 1800f, 2600f, 2200f }; // v0.17.7 (user): the Hulkbuster 1500

	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };

	private static ServerPlayer tony(GameTestHelper h, String suit) {
		h.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		p.removeAllEffects();
		BlockPos at = h.absolutePos(new BlockPos(1, 1, 3));
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		wear(p, suit);
		IronManEnergy.setIntegrity(p, suit, IronManEnergy.maxIntegrity(suit));
		return p;
	}

	private static void wear(ServerPlayer p, String suit) {
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(suit, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, suit);
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	private static DamageSource zombieHit(GameTestHelper h) {
		Zombie z = h.spawn(EntityType.ZOMBIE, new BlockPos(5, 1, 5));
		z.setNoAi(true);
		return h.getLevel().damageSources().mobAttack(z);
	}

	private static boolean near(float a, float b) {
		return Math.abs(a - b) < 0.01f;
	}

	// ------------------------------------------------------------------ stats

	@GameTest(template = EMPTY_STRUCTURE)
	public void everySuitHasTheApprovedArmourResistanceAndIntegrity(GameTestHelper h) {
		h.assertTrue(IronManSuits.all().size() == IDS.length + NANO.length, "the table and the nanotech suits below cover every suit: " + IronManSuits.all().size());
		for (int i = 0; i < IDS.length; i++) {
			IronManSuit s = IronManSuits.byId(IDS[i]);
			h.assertTrue(s != null, IDS[i] + " exists");
			h.assertTrue(s.mirrorsDamage() == !com.projecthero.mod.ironman.HulkbusterHealth.has(IDS[i]), IDS[i] + ": takes-what-you-take unless it is a Hulkbuster");
			h.assertTrue(s.maxIntegrity() == POOLS[i] && IronManEnergy.maxIntegrity(IDS[i]) == POOLS[i],
					IDS[i] + " max integrity " + POOLS[i] + ", got " + s.maxIntegrity());
			plate(h, s, IDS[i].equals("hulkbuster_2") ? new int[] { 5, 10, 9, 6 } : DIAMOND, IDS[i].equals("hulkbuster_2") ? 6f : 2f);
			h.assertTrue(s.resistanceAmplifier() == RESISTANCE[i] - 1, IDS[i] + " Resistance level " + RESISTANCE[i]);
			h.assertTrue(IronManEnergy.platformIntegrityPerSecond(s) == IronManEnergy.maxIntegrity(s.id()) / (IDS[i].equals("mark_8") || IDS[i].equals("hulkbuster_2") ? 600f : 240f), IDS[i] + " repairs in 4 minutes on a platform / at the Gantry, a Hulkbuster in 10");
		}
		h.assertTrue(com.projecthero.mod.ironman.suit.EraFour.SUITS.stream().filter(com.projecthero.mod.ironman.suit.EraFour::nano).toList().equals(java.util.List.of(NANO)), "the four nanotech suits");
		for (int i = 0; i < NANO.length; i++) { // nanites for integrity, two minutes on a platform
			String id = NANO[i];
			IronManSuit s = IronManSuits.byId(id);
			plate(h, s, DIAMOND, 2f);
			h.assertTrue(s.resistanceAmplifier() == NANO_RESISTANCE[i] - 1, id + " Resistance level " + NANO_RESISTANCE[i]);
			h.assertTrue(s.maxIntegrity() == com.projecthero.mod.ironman.suit.EraFour.def(id).nanites(), id + " nanites " + s.maxIntegrity());
		}
		h.assertTrue(IronManDamage.hullShare(IronManSuits.MARK_1) == 1f && IronManDamage.hullShare(IronManSuits.MARK_8) == 1f, "the Mk I and the Hulkbuster wear one for one");
		h.succeed();
	}

	private static void plate(GameTestHelper h, IronManSuit s, int[] plate, float tough) {
		int sum = 0;
		for (int k = 0; k < 4; k++) {
			IronManArmorItem a = s.armor(TYPES[k]);
			sum += plate[k];
			h.assertTrue(a.getDefense() == plate[k] && a.getToughness() == tough, s.id() + " " + TYPES[k].getName() + ": " + plate[k] + " / t" + tough + ", got " + a.getDefense() + " / t" + a.getToughness());
		}
		int[] total = IronManComicText.armourTotals(s);
		h.assertTrue(total[0] == sum && total[1] == Math.round(tough * 4f), s.id() + " totals " + total[0] + " / " + total[1]);
	}

	/** What the pieces really give (nobody ticks a mock player: its armour never counts by itself), and the worn effects. */
	static void armour(ServerPlayer p) {
		for (EquipmentSlot slot : SLOTS) {
			p.getItemBySlot(slot).forEachModifier(slot, (what, by) -> p.getAttribute(what).addOrUpdateTransientModifier(by));
		}
		IronManPassives.tick(p);
	}

	private static float hit(ServerPlayer p, DamageSource source, float amount) {
		p.setHealth(200f);
		p.setAbsorptionAmount(0f);
		p.invulnerableTime = 0;
		p.hurt(source, amount);
		return 200f - p.getHealth();
	}

	/**
	 * v0.18.11 (user): a hit of 40 in every suit, for real. Diamond leaves 24 of it, then 20% a level comes off: 19.2, 14.4, 9.6 and 4.8. One that
	 * goes through armour is only cut by the Resistance. Nothing else may take anything off, and nobody but a Hulkbuster stands firm.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aHitOfFortyLandsAsTheTableSays(GameTestHelper h) {
		DamageSource plain = zombieHit(h), pierce = h.getLevel().damageSources().indirectMagic(plain.getEntity(), plain.getEntity());
		for (int i = 0; i < IDS.length + NANO.length; i++) {
			String id = i < IDS.length ? IDS[i] : NANO[i - IDS.length];
			if (com.projecthero.mod.ironman.HulkbusterHealth.has(id)) {
				continue; // takes it whole, below
			}
			float left = 1f - 0.2f * (i < IDS.length ? RESISTANCE[i] : NANO_RESISTANCE[i - IDS.length]);
			ServerPlayer p = tony(h, id);
			BlackPantherGameTests.noSpawnProtection(p);
			p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
			armour(p);
			h.assertTrue(p.getAttributeValue(Attributes.ARMOR) == 20.0 && p.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 8.0, id + ": diamond, " + p.getAttributeValue(Attributes.ARMOR));
			h.assertTrue(p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 0.0, id + ": no knockback resistance, " + p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
			for (int turn = 0; turn < 2; turn++) { // from the front and from behind
				p.setYRot(p.getYRot() + 180f);
				float took = hit(p, plain, 40f);
				h.assertTrue(Math.abs(took - 24f * left) < 0.02f, id + ": 40 leaves " + 24f * left + ", took " + took);
			}
			float before = IronManEnergy.integrity(p, id), took = hit(p, pierce, 40f), lost = before - IronManEnergy.integrity(p, id);
			h.assertTrue(Math.abs(took - 40f * left) < 0.02f, id + ": through armour " + 40f * left + ", took " + took);
			float cost = i < IDS.length ? took * IronManDamage.hullShare(IronManSuits.byId(id)) : (40f - took) / com.projecthero.mod.ironman.suit.EraFour.def(id).stoppedPerNanite();
			h.assertTrue(Math.abs(lost - cost) < 0.05f, id + ": it cost the suit " + lost + ", not " + cost);
			// a stronger Resistance from elsewhere counts instead, never on top
			p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 600, 3));
			IronManPassives.tick(p);
			took = hit(p, plain, 40f);
			h.assertTrue(Math.abs(took - 4.8f) < 0.02f, id + ": with a Resistance IV potion, took " + took);
			leave(h, p);
		}
		h.succeed();
	}

	/** One player's own level (for upgrades), the same place for everyone else untouched. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void anUpgradeCanRaiseOnePlayersLevel(GameTestHelper h) {
		ServerPlayer a = tony(h, "mark_16"), b = tony(h, "mark_16");
		java.util.UUID chosen = a.getUUID();
		com.projecthero.mod.ironman.suit.SuitDefence.change((p, suit, level) -> p.getUUID().equals(chosen) && suit.equals("mark_16") ? level + 1 : level);
		IronManPassives.tick(a);
		IronManPassives.tick(b);
		h.assertTrue(a.getEffect(MobEffects.DAMAGE_RESISTANCE).getAmplifier() == 3 && b.getEffect(MobEffects.DAMAGE_RESISTANCE).getAmplifier() == 2, "IV for the one, III for the other");
		leave(h, a);
		leave(h, b);
		h.succeed();
	}

	// ------------------------------------------------------------------ Resistance

	@GameTest(template = EMPTY_STRUCTURE)
	public void resistanceLevelsWhileTheWholeSuitIsWornAndGoneAfter(GameTestHelper h) {
		for (int i = 0; i < IDS.length; i++) {
			String id = IDS[i];
			ServerPlayer p = tony(h, id);
			IronManPassives.tick(p);
			MobEffectInstance res = p.getEffect(MobEffects.DAMAGE_RESISTANCE);
			if (RESISTANCE[i] == 0) {
				h.assertTrue(res == null, id + ": no Resistance");
			} else {
				h.assertTrue(res != null && res.getAmplifier() == RESISTANCE[i] - 1 && res.isInfiniteDuration(),
						id + ": Resistance " + RESISTANCE[i] + " (infinite) while worn, got " + res);
				IronManPassives.tick(p);
				h.assertTrue(p.getEffect(MobEffects.DAMAGE_RESISTANCE) != null, id + ": still there next tick");
				p.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
				IronManPassives.tick(p);
				h.assertTrue(p.getEffect(MobEffects.DAMAGE_RESISTANCE) == null, id + ": gone once a piece comes off");
			}
			leave(h, p);
		}
		// Mk IX -> Mk I: the level follows the suit
		ServerPlayer swap = tony(h, "mark_9");
		IronManPassives.tick(swap);
		h.assertTrue(swap.getEffect(MobEffects.DAMAGE_RESISTANCE).getAmplifier() == 1, "Mk IX: Resistance II");
		wear(swap, "mark_1");
		IronManEnergy.setIntegrity(swap, "mark_1", 600f);
		IronManPassives.tick(swap);
		h.assertTrue(swap.getEffect(MobEffects.DAMAGE_RESISTANCE).getAmplifier() == 0, "then the Mk I: Resistance I");
		leave(h, swap);
		// a stronger Resistance potion is left alone, on and after
		ServerPlayer p = tony(h, "mark_1");
		p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 600, 1));
		IronManPassives.tick(p);
		h.assertTrue(p.getEffect(MobEffects.DAMAGE_RESISTANCE).getAmplifier() == 1, "Resistance II potion kept while worn");
		for (EquipmentSlot slot : SLOTS) {
			p.setItemSlot(slot, ItemStack.EMPTY);
		}
		IronManPassives.tick(p);
		MobEffectInstance potion = p.getEffect(MobEffects.DAMAGE_RESISTANCE);
		h.assertTrue(potion != null && potion.getAmplifier() == 1 && !potion.isInfiniteDuration(), "and kept after the suit comes off");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ damage -> integrity

	@GameTest(template = EMPTY_STRUCTURE)
	public void integrityDropsByTheSuitsShareOfTheDamageTaken(GameTestHelper h) {
		DamageSource hit = zombieHit(h);
		for (int i = 0; i < IDS.length; i++) {
			String id = IDS[i];
			if (com.projecthero.mod.ironman.HulkbusterHealth.has(id)) {
				continue; // the shield, below
			}
			ServerPlayer p = tony(h, id);
			float wear = com.projecthero.mod.ironman.suit.SuitDefence.of(id).wear();
			h.assertTrue(wear > 0.3f && wear <= 1f && near(IronManDamage.wearHull(p, hit, 5f), 5f * wear), id + ": 5 taken = " + 5f * wear + " lost");
			h.assertTrue(near(IronManEnergy.integrity(p, id), POOLS[i] - 5f * wear), id + ": integrity " + IronManEnergy.integrity(p, id));
			// ALLOW_DAMAGE lets a plain hit through untouched (nothing absorbed, nothing taken before it lands)
			h.assertTrue(IronManDamage.onAllowDamage(p, hit, 10f), id + ": the hit is not cancelled / reduced");
			h.assertTrue(near(IronManEnergy.integrity(p, id), POOLS[i] - 5f * wear), id + ": and nothing comes off before the hit lands");
			h.assertTrue(IronManDamage.wearHull(p, p.damageSources().fall(), 5f) == 0f, id + ": falls do not wear it");
			IronManEnergy.setIntegrity(p, id, 3f);
			h.assertTrue(IronManDamage.wearHull(p, hit, 20f) == 3f && IronManEnergy.integrity(p, id) == 0f, id + ": bottoms out at 0");
			h.assertTrue(IronManIntegrity.disabled(p, id), id + ": a 0-integrity suit is disabled");
			h.assertTrue(IronManDamage.wearHull(p, hit, 5f) == 0f && IronManEnergy.integrity(p, id) == 0f, id + ": stays at 0");
			leave(h, p);
		}
		h.succeed();
	}

	/** A real hit through {@code hurt}: the suit loses its share of the health the wearer loses (after armour + Resistance). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void everySuitIsWornByThePostArmourHit(GameTestHelper h) {
		DamageSource hit = zombieHit(h);
		for (int i = 0; i < IDS.length; i++) {
			String id = IDS[i];
			if (com.projecthero.mod.ironman.HulkbusterHealth.has(id)) {
				continue;
			}
			ServerPlayer p = tony(h, id);
			BlackPantherGameTests.noSpawnProtection(p);
			p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
			p.setHealth(200f);
			p.setAbsorptionAmount(0f);
			p.invulnerableTime = 0;
			IronManPassives.tick(p); // Resistance on
			float before = IronManEnergy.integrity(p, id);
			h.assertTrue(p.hurt(hit, 20f) || p.getHealth() < 200f, id + ": the hit lands");
			float healthLost = 200f - p.getHealth();
			float hullLost = before - IronManEnergy.integrity(p, id);
			// (a mock player's armour attributes refresh on its own tick, so only Resistance is guaranteed here)
			h.assertTrue(healthLost > 0f && healthLost < 20f, id + ": Resistance cut the 20 down, took " + healthLost);
			h.assertTrue(Math.abs(hullLost - healthLost * com.projecthero.mod.ironman.suit.SuitDefence.of(id).wear()) < 1e-3f, id + ": the suit lost " + hullLost + ", the wearer " + healthLost);
			leave(h, p);
		}
		h.succeed();
	}

	/** The Hulkbuster keeps its shield: the suit soaks the hit itself, the pilot takes none. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void hulkbusterPilotTakesNoneTheSuitTakesItAll(GameTestHelper h) {
		DamageSource hit = zombieHit(h);
		ServerPlayer p = tony(h, "mark_8");
		HulkbusterShield.forget(p.getUUID());
		p.setHealth(20f);
		IronManPassives.tick(p);
		h.assertTrue(p.getEffect(MobEffects.DAMAGE_RESISTANCE) == null, "no Resistance in the Hulkbuster");
		h.assertTrue(!IronManDamage.onAllowDamage(p, hit, 30f), "the hit is cancelled for the pilot");
		h.assertTrue(p.getHealth() == 20f, "the pilot took none, health " + p.getHealth());
		h.assertTrue(near(IronManEnergy.integrity(p, "mark_8"), 1500f - 30f), "the suit took all 30: " + IronManEnergy.integrity(p, "mark_8"));
		HulkbusterShield.forget(p.getUUID());
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ old saves

	@GameTest(template = EMPTY_STRUCTURE)
	public void oldIntegrityIsRescaledToTheNewMaxima(GameTestHelper h) {
		// 0.17.7 testing stamp (max 4000 recorded): full stays full, half stays half
		ItemStack chest = new ItemStack(IronManItems.armor("mark_1", ArmorItem.Type.CHESTPLATE));
		chest.set(ModDataComponents.SUIT_INTEGRITY, 4000f);
		chest.set(ModDataComponents.SUIT_INTEGRITY_MAX, 4000f);
		h.assertTrue(near(IronManEnergy.stackIntegrity(chest, "mark_1"), 600f), "4000 / 4000 -> 600 / 600, got " + IronManEnergy.stackIntegrity(chest, "mark_1"));
		chest.set(ModDataComponents.SUIT_INTEGRITY, 2000f);
		h.assertTrue(near(IronManEnergy.stackIntegrity(chest, "mark_1"), 300f), "2000 / 4000 -> 300 / 600");
		// a 0.17.6 stamp (no max recorded = the 0.17.6 pool)
		ItemStack m1 = new ItemStack(IronManItems.armor("mark_1", ArmorItem.Type.HELMET));
		m1.set(ModDataComponents.SUIT_INTEGRITY, 350f);
		h.assertTrue(near(IronManEnergy.stackIntegrity(m1, "mark_1"), 300f), "350 / 700 -> 300 / 600");
		ItemStack hb = new ItemStack(IronManItems.armor("mark_8", ArmorItem.Type.CHESTPLATE));
		hb.set(ModDataComponents.SUIT_INTEGRITY, 4500f);
		h.assertTrue(near(IronManEnergy.stackIntegrity(hb, "mark_8"), 1500f), "Hulkbuster 4500 / 4500 -> 1500 / 1500");
		ItemStack mv = new ItemStack(IronManItems.armor("mark_v", ArmorItem.Type.CHESTPLATE));
		mv.set(ModDataComponents.SUIT_INTEGRITY, 250f);
		h.assertTrue(near(IronManEnergy.stackIntegrity(mv, "mark_v"), 400f), "Mk V 250 / 500 -> 400 / 800 (a bigger pool scales up)");
		// stamped now: kept as is
		IronManEnergy.stampStack(chest, 100f, 350f);
		h.assertTrue(IronManEnergy.stackIntegrity(chest, "mark_1") == 350f, "a new stamp is on today's scale");
		// entity / orbit saves share the same rule
		h.assertTrue(near(IronManEnergy.rescale("mark_8", 2250f, null), 750f) && near(IronManEnergy.rescale("mark_8", 2250f, 2500f), 1350f)
				&& near(IronManEnergy.rescale("mark_8", 900f, 1500f), 900f),
				"rescale: unknown max = 0.17.6 pool, today's max = untouched");
		// v0.17.7 (user: "increase armour integrity to 1.5k"): a Hulkbuster saved at 1000 keeps its share
		h.assertTrue(near(IronManEnergy.rescale("mark_8", 800f, 1000f), 1200f), "Hulkbuster 800 / 1000 -> 1200 / 1500");

		// the worn pool: a 0.17.7-testing Mk I entry (hullScaled), a 0.17.6 Centurion entry, a recorded old-max Mk III entry
		ServerPlayer p = tony(h, "mark_iii");
		TonyStarkState s = TonyStark.state(p).copy();
		s.suitIntegrity.put("mark_1", 4000f);
		s.hullMax.remove("mark_1");
		s.hullScaled.add("mark_1");
		s.suitIntegrity.put("mark_6", 1100f);
		s.hullMax.remove("mark_6");
		s.suitIntegrity.put("mark_iii", 2500f);
		s.hullMax.put("mark_iii", 5000f);
		p.setAttached(ModAttachments.TONY_STARK_STATE, s);
		h.assertTrue(IronManEnergy.integrity(p, "mark_1") <= 600f, "never read above today's max, even before the migration");
		IronManEnergy.migrateHull(p);
		h.assertTrue(near(IronManEnergy.integrity(p, "mark_1"), 600f), "testing Mk I 4000 / 4000 -> 600, got " + IronManEnergy.integrity(p, "mark_1"));
		h.assertTrue(near(IronManEnergy.integrity(p, "mark_6"), 650f), "0.17.6 Centurion 1100 / 2200 -> 650 / 1300, got " + IronManEnergy.integrity(p, "mark_6"));
		h.assertTrue(near(IronManEnergy.integrity(p, "mark_iii"), 450f), "Mk III 2500 / 5000 -> 450 / 900, got " + IronManEnergy.integrity(p, "mark_iii"));
		IronManEnergy.migrateHull(p);
		h.assertTrue(near(IronManEnergy.integrity(p, "mark_6"), 650f) && near(IronManEnergy.integrity(p, "mark_iii"), 450f), "only once");
		IronManEnergy.setIntegrity(p, "mark_iii", 300f);
		IronManEnergy.migrateHull(p);
		h.assertTrue(IronManEnergy.integrity(p, "mark_iii") == 300f, "a value written now is never scaled");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ repairs

	@GameTest(template = EMPTY_STRUCTURE)
	public void aFullRepairIsFourMinutesAndIronIsHundred(GameTestHelper h) {
		net.minecraft.world.item.ItemStack worn = new net.minecraft.world.item.ItemStack(com.projecthero.mod.ironman.item.IronManItems.armor("mark_6", net.minecraft.world.item.ArmorItem.Type.CHESTPLATE));
		com.projecthero.mod.ironman.suit.PartyWear.mark(worn);
		for (IronManSuit s : IronManSuits.all()) { // (user) four minutes, the two Hulkbusters ten; and ten for whatever was at a House Party
			boolean big = s.id().equals("mark_8") || s.id().equals("hulkbuster_2");
			float secs = big ? 600f : com.projecthero.mod.ironman.suit.EraFour.nano(s.id()) ? 120f : 240f; // v0.18.11: nanites refill in two
			float whole = IronManEnergy.maxIntegrity(s.id());
			h.assertTrue(Math.abs(IronManEnergy.platformIntegrityPerSecond(s) * secs - whole) < 0.01f, s.id() + " is whole after " + secs + " s");
			h.assertTrue(com.projecthero.mod.ironman.suit.EraFour.nano(s.id()) /* never at a party */ || Math.abs(IronManEnergy.platformIntegrityPerSecond(s, worn) * 600f - whole) < 0.01f, s.id() + " after a party: 600 s, never longer");
		}
		h.assertTrue(StandingSuitEntity.INGOT_REPAIR == 100f && StandingSuitEntity.BLOCK_REPAIR == 900f,
				"standing suit: ingot +100, block +900, got " + StandingSuitEntity.INGOT_REPAIR + " / " + StandingSuitEntity.BLOCK_REPAIR);
		h.succeed();
	}
}
