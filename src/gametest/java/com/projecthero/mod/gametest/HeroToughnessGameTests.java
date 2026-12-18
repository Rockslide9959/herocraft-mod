package com.projecthero.mod.gametest;

import com.projecthero.mod.combat.HeroToughness;
import com.projecthero.mod.doctorfate.DoctorFate;
import com.projecthero.mod.ghostrider.GhostRider;
import com.projecthero.mod.hero.UniquePowers;
import com.projecthero.mod.maxsteel.MaxSteel;
import com.projecthero.mod.maxsteel.MaxSteelMode;
import com.projecthero.mod.maxsteel.data.MaxSteelState;
import com.projecthero.mod.quirk.Quirk;
import com.projecthero.mod.quirk.Quirks;
import com.projecthero.mod.sentry.Sentry;
import com.projecthero.mod.silversurfer.SilverSurfer;
import com.projecthero.mod.undead.Undead;
import com.projecthero.mod.vision.Vision;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 S-tier toughness (user: "i just want some of the other S tier powers to take 80% less damage such as Sentry/Void, Ghost Rider,
 * Vision, Silver Surfer, Doctor Fate, make all these powers also not take fall damage, powers that can freely fly shouldnt take fall
 * damage"). Magic hits (no armour, no difficulty scaling) show the plain cut as a ratio; {@code /kill} and the void still land in full;
 * the five and a sample of the free fliers take no fall damage; a grounded form of a form-dependent flier still does.
 */
public class HeroToughnessGameTests implements FabricGameTest {
	private static final float EPS = 0.02f;

	private static ServerPlayer mock(GameTestHelper helper, double x) {
		GhostRider.testDayTime = 18000L; // the Spirit only rises at night
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(x, 2.0, 1.5));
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

	private static ServerPlayer sentry(GameTestHelper h) {
		ServerPlayer p = mock(h, 1.5);
		h.assertTrue(UniquePowers.forced(() -> Sentry.grant(p)), "Sentry granted");
		return p;
	}

	private static ServerPlayer rider(GameTestHelper h) {
		ServerPlayer p = mock(h, 2.5);
		h.assertTrue(UniquePowers.forced(() -> GhostRider.grant(p)), "Ghost Rider granted");
		GhostRider.transform(p);
		h.assertTrue(GhostRider.transformed(p), "the Rider is out");
		return p;
	}

	private static ServerPlayer vision(GameTestHelper h) {
		ServerPlayer p = mock(h, 3.5);
		h.assertTrue(UniquePowers.forced(() -> Vision.grant(p)), "Vision granted");
		return p;
	}

	private static ServerPlayer surfer(GameTestHelper h) {
		ServerPlayer p = mock(h, 4.5);
		h.assertTrue(UniquePowers.forced(() -> SilverSurfer.grant(p)), "Silver Surfer granted");
		return p;
	}

	private static ServerPlayer fate(GameTestHelper h, boolean helmet) {
		ServerPlayer p = mock(h, 5.5);
		h.assertTrue(UniquePowers.forced(() -> DoctorFate.grant(p)), "Doctor Fate granted");
		DoctorFate.setHelmet(p, helmet);
		return p;
	}

	/** The share of a {@code amount} hit of {@code source} that landed. */
	private static float taken(ServerPlayer p, DamageSource source, float amount) {
		p.setHealth(p.getMaxHealth());
		p.invulnerableTime = 0;
		float before = p.getHealth();
		p.hurt(source, amount);
		return (before - p.getHealth()) / amount;
	}

	private static void cut(GameTestHelper h, ServerPlayer p, float expect, String who) {
		float t = taken(p, p.damageSources().magic(), 10f);
		h.assertTrue(Math.abs(t - expect) < EPS, who + ": takes " + expect + " of a hit, took " + t);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theFiveTakeAFifthOfAHit(GameTestHelper helper) {
		cut(helper, sentry(helper), HeroToughness.DAMAGE_TAKEN_FACTOR, "Sentry");
		ServerPlayer voidForm = sentry(helper);
		SentryGameTests.edit(voidForm, n -> n.voidForm = true);
		helper.assertTrue(Sentry.voidForm(voidForm), "in Void Form");
		cut(helper, voidForm, HeroToughness.DAMAGE_TAKEN_FACTOR, "Sentry in Void Form");
		cut(helper, rider(helper), HeroToughness.DAMAGE_TAKEN_FACTOR, "Ghost Rider");
		cut(helper, vision(helper), HeroToughness.DAMAGE_TAKEN_FACTOR, "Vision");
		cut(helper, fate(helper, true), HeroToughness.DAMAGE_TAKEN_FACTOR, "Doctor Fate");
		// the Surfer already had more: 90% off, kept
		cut(helper, surfer(helper), 0.10f, "Silver Surfer");
		helper.assertTrue(Math.abs(HeroToughness.DAMAGE_TAKEN_FACTOR - com.projecthero.mod.power.ThorPassives.DAMAGE_TAKEN_FACTOR) < 1.0e-6f,
				"the same 20% as Thor");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void killAndTheVoidStillLand(GameTestHelper helper) {
		ServerPlayer[] all = { sentry(helper), rider(helper), vision(helper), surfer(helper), fate(helper, true) };
		for (ServerPlayer p : all) {
			float t = taken(p, p.damageSources().fellOutOfWorld(), 4f);
			helper.assertTrue(Math.abs(t - 1f) < EPS, "the void lands in full on " + p.getScoreboardName() + ", took " + t);
		}
		for (ServerPlayer p : all) {
			p.invulnerableTime = 0;
			p.kill();
			helper.assertTrue(p.isDeadOrDying() || p.getHealth() <= 0f || p.isRemoved(), "/kill still kills " + p.getScoreboardName());
		}
		helper.succeed();
	}

	private static void noFall(GameTestHelper h, ServerPlayer p, String who) {
		h.assertTrue(HeroToughness.fallImmune(p) || who.equals("Vision") || who.equals("Silver Surfer"), who + " is on the no-fall list");
		float t = taken(p, p.damageSources().fall(), 12f);
		h.assertTrue(t < 1.0e-3f, who + ": no fall damage, took " + t);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theFiveTakeNoFallDamage(GameTestHelper helper) {
		ServerPlayer s = sentry(helper);
		helper.assertTrue(!Sentry.isFlying(s), "Sentry on foot, not flying");
		noFall(helper, s, "Sentry");
		ServerPlayer gr = mock(helper, 6.5); // the host too, not changed
		helper.assertTrue(UniquePowers.forced(() -> GhostRider.grant(gr)), "Ghost Rider granted");
		noFall(helper, gr, "Ghost Rider (human)");
		noFall(helper, rider(helper), "Ghost Rider");
		noFall(helper, vision(helper), "Vision");
		noFall(helper, surfer(helper), "Silver Surfer");
		noFall(helper, fate(helper, false), "Doctor Fate (helmet off)");
		noFall(helper, fate(helper, true), "Doctor Fate");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void freeFliersTakeNoFallDamage(GameTestHelper helper) {
		ServerPlayer undead = mock(helper, 1.5);
		helper.assertTrue(UniquePowers.forced(() -> Undead.grant(undead)), "Undead granted");
		helper.assertTrue("undead".equals(HeroToughness.fallRule(undead)), "Undead flies at will: " + HeroToughness.fallRule(undead));
		float t = taken(undead, undead.damageSources().fall(), 12f);
		helper.assertTrue(t < 1.0e-3f, "Undead: no fall damage, took " + t);

		ServerPlayer endeavor = mock(helper, 2.5);
		helper.assertTrue(UniquePowers.forced(() -> Quirks.grant(endeavor, Quirk.HELLFLAME)), "Hellflame granted");
		helper.assertTrue("hellflame".equals(HeroToughness.fallRule(endeavor)), "Hellflame: hold-X flight, " + HeroToughness.fallRule(endeavor));
		t = taken(endeavor, endeavor.damageSources().fall(), 12f);
		helper.assertTrue(t < 1.0e-3f, "Hellflame: no fall damage, took " + t);

		ServerPlayer steel = maxSteel(helper, MaxSteelMode.FLIGHT);
		helper.assertTrue("max_steel_flight".equals(HeroToughness.fallRule(steel)), "Max Steel in Flight mode: " + HeroToughness.fallRule(steel));
		t = taken(steel, steel.damageSources().fall(), 12f);
		helper.assertTrue(t < 1.0e-3f, "Max Steel Flight mode: no fall damage, took " + t);
		helper.succeed();
	}

	private static ServerPlayer maxSteel(GameTestHelper h, MaxSteelMode mode) {
		ServerPlayer p = mock(h, 3.5);
		MaxSteel.bond(p);
		MaxSteelState s = MaxSteel.state(p).copy();
		s.transformed = true;
		s.mode = mode.ordinal();
		s.fallGraceUntil = 0L;
		MaxSteel.save(p, s);
		h.assertTrue(MaxSteel.isTransformed(p) && MaxSteel.mode(p) == mode, "Max Steel suited in " + mode);
		return p;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void groundedFormsStillTakeFalls(GameTestHelper helper) {
		ServerPlayer steel = maxSteel(helper, MaxSteelMode.BASE);
		helper.assertTrue(!HeroToughness.fallImmune(steel), "Max Steel in Base mode can't fly: no fall rule");
		float t = taken(steel, steel.damageSources().fall(), 12f);
		helper.assertTrue(t > 0.05f, "Max Steel in Base mode still takes falls, took " + t);

		ServerPlayer plain = mock(helper, 4.5);
		helper.assertTrue(!HeroToughness.fallImmune(plain), "no power, no fall rule");
		helper.assertTrue(taken(plain, plain.damageSources().fall(), 6f) > 0.9f, "no power: falls land in full");

		// the cut needs the power's active state: Kent with the helmet off takes hits in full (falls stay off)
		ServerPlayer kent = fate(helper, false);
		float k = taken(kent, kent.damageSources().magic(), 10f);
		helper.assertTrue(Math.abs(k - 1f) < EPS, "Kent (helmet off) takes the whole hit, took " + k);
		helper.succeed();
	}
	// ---------------------------------------------------------------- v0.18.7 S tier: natural diamond armour, cosmetic suits

	private static ServerPlayer thor(GameTestHelper h) {
		ServerPlayer p = mock(h, 6.5);
		com.projecthero.mod.worthiness.Worthiness.setScore(p, com.projecthero.mod.worthiness.Worthiness.TEST_WORTHY_SCORE);
		net.minecraft.world.item.ItemStack hammer = new net.minecraft.world.item.ItemStack(com.projecthero.mod.item.ModItems.MJOLNIR);
		p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, hammer);
		com.projecthero.mod.power.ThorPowers.toggleBinding(p, hammer);
		h.assertTrue(com.projecthero.mod.power.ThorPassives.hasPowerOfThor(p), "bound Thor");
		return p;
	}

	private static ServerPlayer kryptonian(GameTestHelper h) {
		ServerPlayer p = mock(h, 7.0);
		h.assertTrue(UniquePowers.forced(() -> com.projecthero.mod.kryptonian.Kryptonian.grant(p)), "Kryptonian granted");
		return p;
	}

	private static void armour(GameTestHelper h, ServerPlayer p, boolean want, String who) {
		com.projecthero.mod.combat.HeroNaturalArmour.reconcile(p);
		double a = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
		double t = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS);
		if (want) {
			h.assertTrue(Math.abs(a - 20.0) < 0.01 && Math.abs(t - 8.0) < 0.01, who + ": natural 20 armour / 8 toughness, got " + a + " / " + t);
		} else {
			h.assertTrue(a < 0.01 && t < 0.01, who + ": no natural armour, got " + a + " / " + t);
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sTierHasNaturalDiamondArmour(GameTestHelper helper) {
		armour(helper, thor(helper), true, "Thor");
		armour(helper, kryptonian(helper), true, "Kryptonian");
		armour(helper, sentry(helper), true, "Sentry");
		ServerPlayer voidForm = sentry(helper);
		SentryGameTests.edit(voidForm, n -> n.voidForm = true);
		armour(helper, voidForm, true, "Sentry in Void Form");
		armour(helper, vision(helper), true, "Vision");
		armour(helper, fate(helper, true), true, "Doctor Fate");
		armour(helper, rider(helper), true, "Ghost Rider (full Spirit)");
		armour(helper, surfer(helper), true, "Silver Surfer");
		helper.assertTrue("ghost_rider".equals(com.projecthero.mod.combat.HeroNaturalArmour.rule(rider(helper))), "the full Spirit's own rule");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void naturalArmourOnlyWhileActive(GameTestHelper helper) {
		armour(helper, fate(helper, false), false, "Kent (helmet off)");
		ServerPlayer host = mock(helper, 6.5);
		helper.assertTrue(UniquePowers.forced(() -> GhostRider.grant(host)), "Ghost Rider granted");
		armour(helper, host, false, "Ghost Rider's human host");
		ServerPlayer gr = rider(helper);
		armour(helper, gr, true, "the Rider");
		GhostRider.revert(gr);
		armour(helper, gr, false, "the Rider changed back");
		ServerPlayer v = vision(helper);
		Vision.revoke(v);
		armour(helper, v, false, "Vision, power taken");
		armour(helper, mock(helper, 7.5), false, "no power");
		// Saiyan keeps its own per-form toughness: not on the S-tier list
		ServerPlayer saiyan = mock(helper, 2.0);
		com.projecthero.mod.saiyan.Saiyan.grant(saiyan);
		helper.assertTrue(com.projecthero.mod.combat.HeroNaturalArmour.rule(saiyan) == null, "Saiyan: no natural-armour rule");
		helper.assertTrue(!HeroToughness.S_TIER.contains("saiyan"), "Saiyan is not S tier here");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void thorAndKryptonianTakeAFifth(GameTestHelper helper) {
		// generic damage skips armour and difficulty, so the plain cut shows as a ratio
		for (ServerPlayer p : new ServerPlayer[] { thor(helper), kryptonian(helper) }) {
			float t = taken(p, p.damageSources().generic(), 10f);
			helper.assertTrue(Math.abs(t - HeroToughness.DAMAGE_TAKEN_FACTOR) < EPS, p.getScoreboardName() + ": takes 0.2 of a hit, took " + t);
		}
		// the Surfer's 90% was the user's own v0.17.1 pick: kept
		cut(helper, surfer(helper), 0.10f, "Silver Surfer");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sTierSuitsAreCosmetic(GameTestHelper helper) {
		net.minecraft.world.item.ArmorItem[] suits = { com.projecthero.mod.thorarmor.ThorArmorItems.CHESTPLATE,
				com.projecthero.mod.thorarmor.ThorArmorItems.LEGGINGS, com.projecthero.mod.thorarmor.ThorArmorItems.BOOTS,
				com.projecthero.mod.kryptonian.SupermanSuit.CHESTPLATE, com.projecthero.mod.kryptonian.SupermanSuit.LEGGINGS,
				com.projecthero.mod.sentry.item.SentrySuitItem.TOP, com.projecthero.mod.sentry.item.SentrySuitItem.TROUSERS };
		for (net.minecraft.world.item.ArmorItem a : suits) {
			helper.assertTrue(a.getDefense() == 0 && a.getToughness() == 0f && a.getMaterial().value().knockbackResistance() == 0f,
					a + ": 0 armour / 0 toughness, got " + a.getDefense() + " / " + a.getToughness());
			var mods = a.getDefaultInstance().getOrDefault(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS,
					net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY);
			for (var e : mods.modifiers()) {
				helper.assertTrue(e.modifier().amount() == 0.0, a + ": no attribute bonus, has " + e.attribute() + " " + e.modifier().amount());
			}
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sTierSuitsRefillTheMeter30PercentFaster(GameTestHelper helper) {
		float k = com.projecthero.mod.combat.HeroNaturalArmour.SUIT_REGEN_MULTIPLIER;
		helper.assertTrue(Math.abs(k - 1.3f) < 1e-6f, "+30%");
		// Kryptonian: Solar Energy a second (the step), bare vs the full suit
		ServerPlayer kp = kryptonian(helper);
		com.projecthero.mod.kryptonian.Kryptonian.setSolarGainForTests(kp, 6f);
		float bare = com.projecthero.mod.kryptonian.Kryptonian.solarGainPerSecond(kp);
		kp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.projecthero.mod.kryptonian.SupermanSuit.CHESTPLATE));
		kp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(com.projecthero.mod.kryptonian.SupermanSuit.LEGGINGS));
		float suited = com.projecthero.mod.kryptonian.Kryptonian.solarGainPerSecond(kp);
		com.projecthero.mod.kryptonian.Kryptonian.setSolarGainForTests(kp, null);
		helper.assertTrue(Math.abs(suited / bare - k) < 1e-4f, "Kryptonian: Solar step x1.3 in the suit, got " + suited + " / " + bare);
		armour(helper, kp, true, "Kryptonian in the suit (the suit adds nothing)");
		// Sentry: the Sun step multiplier
		ServerPlayer sp = sentry(helper);
		helper.assertTrue(Math.abs(Sentry.sunGainScale(sp) - 1f) < 1e-6f, "Sentry bare: x1");
		sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.projecthero.mod.sentry.item.SentrySuitItem.TOP));
		sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(com.projecthero.mod.sentry.item.SentrySuitItem.TROUSERS));
		helper.assertTrue(Math.abs(Sentry.sunGainScale(sp) - k) < 1e-6f, "Sentry in the suit: Sun x1.3, got " + Sentry.sunGainScale(sp));
		// Thor: the full set, and only the full set
		ServerPlayer tp = thor(helper);
		tp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.projecthero.mod.thorarmor.ThorArmorItems.CHESTPLATE));
		helper.assertTrue(!com.projecthero.mod.thorarmor.ThorArmor.fullSetWorn(tp), "one piece is not the set");
		tp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(com.projecthero.mod.thorarmor.ThorArmorItems.LEGGINGS));
		tp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new net.minecraft.world.item.ItemStack(com.projecthero.mod.thorarmor.ThorArmorItems.BOOTS));
		helper.assertTrue(com.projecthero.mod.thorarmor.ThorArmor.fullSetWorn(tp), "all three: the set");
		helper.assertTrue(Math.abs(com.projecthero.mod.power.StormEnergy.ARMOUR_REGEN_MULTIPLIER - k) < 1e-6f, "Thor: Storm Energy step x1.3");
		helper.succeed();
	}
}
