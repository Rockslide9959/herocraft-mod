package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.SaiyanTestKit.near;
import static com.projecthero.mod.gametest.SaiyanTestKit.saiyan;
import static com.projecthero.mod.gametest.SaiyanTestKit.taken;
import static com.projecthero.mod.gametest.SaiyanTestKit.target;

import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.hero.revamp.d.MirrorImageEntity;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanAbilityManager;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.saiyan.kit.SaiyanKit;
import com.projecthero.mod.saiyan.kit.SaiyanKitConfig;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the Saiyan moves at Power 0% and 100%, that none costs Ki, their cooldowns, and what each form changes. The kit ticks itself at the
 * end of every server tick; mock players don't move, so dashes are checked by what they hit.
 */
public class SaiyanKitGameTests implements FabricGameTest {
	private static final double EPS = 0.05;

	/** Presses {@code id} in {@code form} at a target 2 blocks ahead; after {@code ticks} the damage must be {@code want}. */
	private static void deals(GameTestHelper helper, SaiyanForm form, String id, int ticks, double want) {
		ServerPlayer p = saiyan(helper, form);
		Zombie z = target(helper, 0, 2);
		SaiyanKit.press(p, id, true);
		helper.runAfterDelay(ticks, () -> {
			near(helper, taken(z), want, EPS, id + " in " + form);
			helper.assertTrue(SaiyanKit.running(p) == null, "it ended");
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- left click

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void comboIsFourPunchesThenAFinisher(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Saiyan.setKi(p, 50f); // v0.18.5: room on the 100 bar
		Zombie z = target(helper, 0, 2);
		for (int i = 0; i < 5; i++) {
			int k = i;
			helper.runAfterDelay(1 + i * (SaiyanKitConfig.COMBO_STEP_TICKS + 1), () -> {
				float before = taken(z);
				float ki = Saiyan.ki(p);
				SaiyanKit.attack(p);
				SaiyanKit.attack(p); // too fast: ignored
				near(helper, taken(z) - before, k < 4 ? SaiyanKitConfig.PUNCH[0] : SaiyanKitConfig.FINISHER[0], EPS, "hit " + (k + 1)); // v0.18.7: 8.3 / 13.1
				near(helper, Saiyan.ki(p) - ki, k < 4 ? 1 : 2, EPS, "Battle Hunger (v0.18.5: halved) on hit " + (k + 1));
				if (k == 4) {
					helper.assertTrue(z.getDeltaMovement().z > 1.0, "the finisher knocks back: " + z.getDeltaMovement());
					helper.assertTrue(SaiyanKit.comboStep(p) == 0, "the combo starts over");
					helper.succeed();
				}
			});
		}
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void fullPowerDoublesAPunch(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.MASTERED_UI);
		Zombie z = target(helper, 0, 2);
		SaiyanKit.attack(p);
		near(helper, taken(z), 50.0 / 3.0, EPS, "Mastered Ultra Instinct punch (v0.18.7: 16.7)");
		helper.succeed();
	}

	// ---------------------------------------------------------------- R

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void rushDeals20InBase(GameTestHelper helper) {
		deals(helper, SaiyanForm.BASE, SaiyanKit.RUSH, 25, 20);
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void ultraRushDeals40(GameTestHelper helper) {
		deals(helper, SaiyanForm.MASTERED_UI, SaiyanKit.RUSH, 30, 40);
	}

	// v0.18.2: the Dragon Fist moved to Shift+Z (SaiyanSignatureGameTests)
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void kaiokenShortensTheRush(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.KAIOKEN_1);
		SaiyanKit.press(p, SaiyanKit.RUSH, true);
		near(helper, SaiyanKit.cooldownRemaining(p, SaiyanKit.RUSH), SaiyanKitConfig.RUSH_COOLDOWN * 0.7, 1, "30% shorter");
		SaiyanKit.resetCooldowns(p);
		com.projecthero.mod.saiyan.SaiyanForms.set(p, SaiyanForm.SSB_KAIOKEN);
		SaiyanKit.press(p, SaiyanKit.KIAI, true);
		near(helper, SaiyanKit.cooldownRemaining(p, SaiyanKit.KIAI), SaiyanKitConfig.KIAI_COOLDOWN * 0.6, 1, "Blue Kaioken: 40% off everything");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
	public void dragonThrowDeals18(GameTestHelper helper) {
		// v0.18.5 (user): Shift+R grabs, spins and hurls; 40% on the throw, the rest when it crashes (here: the barrier wall ahead)
		ServerPlayer p = saiyan(helper);
		Zombie z = target(helper, 0, 2);
		z.setNoAi(false); // a NoAI mob ignores its velocity, so it would never fly into the wall
		float ki = Saiyan.ki(p);
		SaiyanKit.press(p, SaiyanKit.DRAGON_THROW, true);
		near(helper, ki - Saiyan.ki(p), 0, EPS, "no Ki (the bar is full)");
		helper.runAfterDelay(SaiyanKitConfig.THROW_GRAB + SaiyanKitConfig.THROW_SPIN + 1, () -> near(helper, taken(z),
				SaiyanKitConfig.THROW_TOTAL[0] * SaiyanKitConfig.THROW_RELEASE_SHARE, EPS, "the throw's share"));
		helper.runAfterDelay(50, () -> {
			near(helper, taken(z), SaiyanKitConfig.THROW_TOTAL[0], EPS, "the throw and the crash");
			helper.assertTrue(SaiyanKit.running(p) == null, "it ended");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void noTargetCostsNothingAndMovesWorkWithoutKi(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		SaiyanKit.press(p, SaiyanKit.DRAGON_THROW, true);
		helper.assertTrue(Saiyan.ki(p) == com.projecthero.mod.saiyan.SaiyanConfig.KI_MAX && SaiyanKit.cooldownRemaining(p, SaiyanKit.DRAGON_THROW) == 0, "nobody there: it is free");
		for (String id : new String[] { SaiyanKit.KI_BLAST, SaiyanKit.BEAM, SaiyanKit.EXPLOSION, SaiyanKit.KIAI, SaiyanKit.BREAKER, SaiyanKit.FLARE, SaiyanKit.AFTERIMAGE, SaiyanKit.SPIRIT_BOMB }) {
			Saiyan.setKi(p, 0f);
			SaiyanKit.press(p, id, true);
			helper.assertTrue(Saiyan.ki(p) == 0f && (SaiyanKit.running(p) != null || SaiyanKit.busy(p) || SaiyanKit.cooldownRemaining(p, id) > 0), id + " works at 0 Ki");
			SaiyanKit.cancel(p);
		}
		helper.succeed();
	}

	/** v0.18.5 (user: "Drain only, moves free too"): pressing and letting go of every move, in Base and in Blue, leaves Ki as it is. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void everyMoveLeavesKiAsItIs(GameTestHelper helper) {
		for (SaiyanForm form : new SaiyanForm[] { SaiyanForm.BASE, SaiyanForm.SSB, SaiyanForm.KAIOKEN_1 }) {
			ServerPlayer p = saiyan(helper, form);
			target(helper, 0, 3);
			for (String id : SaiyanKit.IDS) {
				SaiyanKit.resetCooldowns(p);
				Saiyan.setKi(p, 50f);
				SaiyanKit.press(p, id, true);
				SaiyanKit.press(p, id, false);
				near(helper, Saiyan.ki(p), 50, EPS, id + " in " + form + " leaves Ki as it is");
				SaiyanKit.cancel(p);
			}
		}
		helper.succeed();
	}

	// ---------------------------------------------------------------- G

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
	public void volleyIsSixHomingBlasts(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.MASTERED_UI);
		Zombie z = target(helper, 0, 5);
		SaiyanKit.press(p, SaiyanKit.KI_BLAST, true);
		helper.assertTrue(!SaiyanKit.busy(p), "free to move");
		helper.runAfterDelay(60, () -> {
			near(helper, taken(z), 6 * 8, EPS, "six blasts of 8");
			helper.assertTrue(SaiyanKit.running(p) == null, "it ended");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
	public void blueVolleyPiercesAndComesBackSooner(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSB);
		Zombie z = target(helper, 0, 3);
		Zombie behind = target(helper, 0, 5);
		SaiyanKit.press(p, SaiyanKit.KI_BLAST, true);
		near(helper, SaiyanKit.cooldownRemaining(p, SaiyanKit.KI_BLAST), SaiyanKitConfig.BLAST_COOLDOWN * 0.85, 1, "Blue: 15% off");
		helper.runAfterDelay(60, () -> {
			near(helper, taken(z), 6 * 7.2, EPS, "six blasts at 80%");
			helper.assertTrue(taken(behind) >= 7.1f, "they go on through: " + taken(behind));
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 340)
	public void fullKamehamehaIs30Damage(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie z = target(helper, 0, 4.5);
		float[] low = { com.projecthero.mod.saiyan.SaiyanConfig.KI_MAX };
		float[] over = { 0f };
		helper.onEachTick(() -> {
			low[0] = Math.min(low[0], Saiyan.ki(p));
			if (SaiyanKit.running(p) != null) {
				over[0] = SaiyanKit.overcharge(p);
			}
		});
		SaiyanKit.press(p, SaiyanKit.BEAM, true);
		near(helper, Saiyan.ki(p), com.projecthero.mod.saiyan.SaiyanConfig.KI_MAX, EPS, "no Ki to start");
		helper.assertTrue(SaiyanKit.busy(p), "busy while charging");
		helper.runAfterDelay(SaiyanKitConfig.BEAM_FULL_CHARGE + 1, () -> {
			helper.assertTrue(taken(z) == 0f && SaiyanKit.charge(p) >= 0.999f, "fully charged, nothing hit yet: " + SaiyanKit.charge(p));
			helper.assertTrue(low[0] == com.projecthero.mod.saiyan.SaiyanConfig.KI_MAX, "none for the charge: " + low[0]);
			SaiyanKit.press(p, SaiyanKit.BEAM, false);
		});
		// v0.18.7: released at 2.5 s it fires for beamFireTicks(51) (about 4.3 s): look just after it ends, so the cooldown has barely run
		helper.runAfterDelay(SaiyanKitConfig.BEAM_FULL_CHARGE + SaiyanKit.beamFireTicks(SaiyanKitConfig.BEAM_FULL_CHARGE + 1) + 18, () -> {
			helper.assertTrue(SaiyanKit.running(p) == null, "it ends");
			helper.assertTrue(over[0] < 0.05f, "released at full: " + over[0]);
			// v0.18.7: released at 2.5 s it fires a little past 4 s, a tenth of its 30 every half second
			int pulses = SaiyanKit.beamPulses(SaiyanKit.beamFireTicks(SaiyanKitConfig.BEAM_FULL_CHARGE + 1));
			near(helper, taken(z), 30 * SaiyanKitConfig.BEAM_PULSE_SHARE * pulses * SaiyanKit.beamOverMult(over[0]), 0.2, "damage");
			helper.assertTrue(SaiyanKit.cooldownRemaining(p, SaiyanKit.BEAM) > SaiyanKitConfig.BEAM_COOLDOWN - 30, "18 s cooldown, started when the beam ended");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
	public void kamehamehaJoinsABeamClash(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie z = target(helper, 0, 4.5);
		boolean[] done = { false };
		helper.onEachTick(() -> {
			BeamClash.report(z, z.getEyePosition(), p.getEyePosition().subtract(z.getEyePosition()), 32, 1f, 0x00FF00);
			if (!done[0] && BeamClash.inClash(p)) {
				done[0] = true;
				helper.succeed();
			}
		});
		SaiyanKit.press(p, SaiyanKit.BEAM, true);
		helper.runAfterDelay(SaiyanKitConfig.BEAM_MIN_CAST + 1, () -> SaiyanKit.press(p, SaiyanKit.BEAM, false));
	}

	/**
	 * v0.18.7 (user: "only make them 30% slower while charging and firing instead of basically stuck in place"): at every sampled step of
	 * the charge and the fire the Saiyan's movement speed is 70% of what it was (ratios, not totals), the flight-side check agrees, and once
	 * the beam ends (or is cancelled) it is back to 100% with no modifier left.
	 */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 260)
	public void beamsMoveAt70PercentWhileChargingAndFiring(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		double base = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		helper.assertTrue(SaiyanKitConfig.BEAM_MOVE == 0.7, "30% slower");
		java.util.function.Consumer<String> at70 = what -> {
			double k = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) / base;
			helper.assertTrue(SaiyanKit.running(p) != null, what + ": the beam is still going");
			helper.assertTrue(Math.abs(k - 0.7) < 0.01 && SaiyanKit.beamSlowed(p), what + ": 70% of the usual speed, was " + k);
		};
		SaiyanKit.press(p, SaiyanKit.BEAM, true);
		for (int t : new int[] { 2, 10, 20 }) {
			helper.runAfterDelay(t, () -> at70.accept("charging, tick " + t));
		}
		int release = SaiyanKitConfig.BEAM_MIN_CAST + 1;
		helper.runAfterDelay(release, () -> SaiyanKit.press(p, SaiyanKit.BEAM, false));
		int fire = SaiyanKit.beamFireTicks(release);
		for (int t : new int[] { release + 3, release + fire / 2, release + fire - 5 }) {
			helper.runAfterDelay(t, () -> at70.accept("firing, tick " + t));
		}
		helper.runAfterDelay(release + fire + 10, () -> {
			helper.assertTrue(SaiyanKit.running(p) == null, "the beam ended");
			double k = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) / base;
			helper.assertTrue(Math.abs(k - 1.0) < 1.0e-6 && !SaiyanKit.beamSlowed(p), "full speed again, was " + k);
			SaiyanKit.resetCooldowns(p);
			SaiyanKit.press(p, SaiyanKit.BEAM, true);
		});
		helper.runAfterDelay(release + fire + 15, () -> {
			at70.accept("a second charge");
			SaiyanKit.cancel(p);
			helper.assertTrue(!SaiyanKit.beamSlowed(p)
					&& Math.abs(p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) / base - 1.0) < 1.0e-6, "cancelled: the slowdown comes off");
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- v0.18.3: hold G, tap G, Shift+G

	/** Held past full, the Kamehameha's overcharge climbs in equal steps (1/150 a tick) and it fires on its own at 10 s. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 460)
	public void kamehamehaHoldClimbsToThreeTimesAndFiresAt10s(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		SaiyanKit.press(p, SaiyanKit.BEAM, true);
		float[] a = new float[1];
		helper.runAfterDelay(SaiyanKitConfig.BEAM_FULL_CHARGE + 20, () -> a[0] = SaiyanKit.overcharge(p));
		helper.runAfterDelay(SaiyanKitConfig.BEAM_FULL_CHARGE + 50, () -> {
			float step = (SaiyanKit.overcharge(p) - a[0]) / 30f;
			near(helper, step, 1.0 / (SaiyanKitConfig.BEAM_MAX_TOTAL - SaiyanKitConfig.BEAM_FULL_CHARGE), 1.0e-3, "overcharge per tick");
			helper.assertTrue(SaiyanKit.running(p) != null && SaiyanKit.busy(p), "still charging while held");
		});
		helper.runAfterDelay(SaiyanKitConfig.BEAM_MAX_TOTAL - 4, () -> helper.assertTrue(SaiyanKit.chargingBeam(p), "still charging just before 10 s"));
		helper.runAfterDelay(SaiyanKitConfig.BEAM_MAX_TOTAL + 4, () -> {
			helper.assertTrue(SaiyanKit.BEAM.equals(SaiyanKit.running(p)) && !SaiyanKit.chargingBeam(p), "fired on its own at 10 s");
			helper.assertTrue(SaiyanKit.firingTicks(p) == SaiyanKitConfig.BEAM_FIRE_MAX, "a full 10 s charge fires 7 s: " + SaiyanKit.firingTicks(p));
		});
		helper.runAfterDelay(SaiyanKitConfig.BEAM_MAX_TOTAL + SaiyanKitConfig.BEAM_FIRE_MAX + 15, () -> {
			helper.assertTrue(SaiyanKit.running(p) == null, "fired on its own at 10 s and ended, the key still held");
			near(helper, SaiyanKit.beamOverMult(1f), 3, 1.0e-4, "3x at 10 s");
			near(helper, SaiyanKit.beamOverMult(0.5f), 2, 1.0e-4, "smooth: 2x halfway");
			helper.assertTrue(SaiyanKit.cooldownRemaining(p, SaiyanKit.BEAM) > 0, "its cooldown");
			helper.succeed();
		});
	}

	/** A tap of G is the volley and leaves the Kamehameha's cooldown alone; a hold starts the Kamehameha. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 280)
	public void tapIsTheVolleyHoldIsTheKamehameha(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		SaiyanAbilityManager.handle(p, AbilitySlot.SLOT_2, true);
		helper.runAfterDelay(2, () -> {
			SaiyanAbilityManager.handle(p, AbilitySlot.SLOT_2, false);
			helper.assertTrue(SaiyanKit.cooldownRemaining(p, SaiyanKit.KI_BLAST) > 0, "the tap fired the volley");
			helper.assertTrue(SaiyanKit.cooldownRemaining(p, SaiyanKit.BEAM) == 0, "the Kamehameha's cooldown is untouched");
			SaiyanKit.resetCooldowns(p);
			SaiyanAbilityManager.handle(p, AbilitySlot.SLOT_2, true);
		});
		helper.runAfterDelay(2 + SaiyanKitConfig.KAME_HOLD_TICKS + 3, () -> {
			helper.assertTrue(SaiyanKit.BEAM.equals(SaiyanKit.running(p)), "held: the Kamehameha charges, not " + SaiyanKit.running(p));
			helper.assertTrue(SaiyanKit.cooldownRemaining(p, SaiyanKit.KI_BLAST) == 0, "no volley with it");
			SaiyanAbilityManager.handle(p, AbilitySlot.SLOT_2, false);
		});
		helper.runAfterDelay(2 + SaiyanKitConfig.KAME_HOLD_TICKS + 3 + SaiyanKitConfig.BEAM_FIRE_MAX + 15, () -> {
			helper.assertTrue(SaiyanKit.running(p) == null && SaiyanKit.cooldownRemaining(p, SaiyanKit.BEAM) > 0, "let go: it fired");
			helper.succeed();
		});
	}

	/** The Ki Explosion's box: 6 wide, 20 long ahead, 4 tall round the eyes; nothing behind, beside or past the end. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void kiExplosionBoxEdges(GameTestHelper helper) {
		Vec3 from = new Vec3(0, 64, 0), fwd = new Vec3(0, 0, 1);
		double eye = 65.62;
		java.util.function.BiFunction<Double, Double, Boolean> at = (x, z) -> SaiyanKit.inExplosionBox(from, fwd, eye,
				new AABB(x - 0.3, 64, z - 0.3, x + 0.3, 65.95, z + 0.3));
		helper.assertTrue(at.apply(0.0, 2.0) && at.apply(2.9, 10.0) && at.apply(-2.9, 19.5), "inside");
		helper.assertTrue(!at.apply(0.0, 21.0) && !at.apply(3.6, 10.0) && !at.apply(-3.6, 10.0) && !at.apply(0.0, -1.0), "past the end, beside, behind");
		helper.assertTrue(!SaiyanKit.inExplosionBox(from, fwd, eye, new AABB(-0.3, 68.0, 4.7, 0.3, 69.9, 5.3)), "over its top");
		Vec3 east = new Vec3(-1, 0, 0); // it follows the look's yaw
		helper.assertTrue(SaiyanKit.inExplosionBox(from, east, eye, new AABB(-15.3, 64, -0.3, -14.7, 65.95, 0.3)), "turned");
		helper.succeed();
	}

	/** Everyone inside takes the same 15 (Base, 0%) and is thrown back; whoever is behind takes nothing. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 60)
	public void kiExplosionHitsTheWholeBoxAtOnce(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie a = target(helper, 0, 2), b = target(helper, 2.2, 5), behind = target(helper, 0, -1.2);
		SaiyanKit.press(p, SaiyanKit.EXPLOSION, true);
		helper.assertTrue(taken(a) > 0f && Math.abs(taken(a) - taken(b)) < 1.0e-3f, "one hit for everyone inside: " + taken(a) + " / " + taken(b));
		near(helper, taken(a), 15, EPS, "15 in Base");
		helper.assertTrue(taken(behind) == 0f, "nothing behind: " + taken(behind));
		helper.assertTrue(SaiyanKit.cooldownRemaining(p, SaiyanKit.EXPLOSION) > SaiyanKitConfig.EXPLOSION_COOLDOWN - 3, "8 s cooldown");
		helper.succeed();
	}

	/** A squadmate, a villager and somebody's pet inside the box are all spared; the zombie beside them is hit. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 60)
	public void kiExplosionSparesAlliesVillagersAndPets(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie z = target(helper, 0, 2);
		ServerPlayer mate = helper.makeMockServerPlayerInLevel();
		mate.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		Vec3 m = helper.absoluteVec(new Vec3(2.0, 2.0, 4.5));
		mate.moveTo(m.x, m.y, m.z, 0f, 0f);
		com.projecthero.mod.squad.SquadManager squads = com.projecthero.mod.squad.SquadManager.get(helper.getLevel().getServer());
		com.projecthero.mod.squad.Squad squad = squads.create("kiexp" + p.getUUID().toString().substring(0, 6), p.getUUID());
		squads.addMember(squad, mate.getUUID());
		net.minecraft.world.entity.npc.Villager villager = helper.spawn(EntityType.VILLAGER, new net.minecraft.core.BlockPos(5, 2, 4));
		villager.setNoAi(true);
		net.minecraft.world.entity.animal.Wolf wolf = helper.spawn(EntityType.WOLF, new net.minecraft.core.BlockPos(3, 2, 5));
		wolf.setNoAi(true);
		wolf.setTame(true, false);
		wolf.setOwnerUUID(java.util.UUID.randomUUID()); // somebody else's pet
		float mateHp = mate.getHealth(), villagerHp = villager.getHealth(), wolfHp = wolf.getHealth();
		helper.assertTrue(SaiyanKit.inExplosionBox(p.position(), new Vec3(0, 0, 1), p.getEyeY(), villager.getBoundingBox())
				&& SaiyanKit.inExplosionBox(p.position(), new Vec3(0, 0, 1), p.getEyeY(), wolf.getBoundingBox()), "both stand in the box");
		SaiyanKit.press(p, SaiyanKit.EXPLOSION, true);
		helper.assertTrue(taken(z) > 0f, "the zombie is hit");
		helper.assertTrue(mate.getHealth() == mateHp, "the squadmate is spared");
		helper.assertTrue(villager.getHealth() == villagerHp, "the villager is spared");
		helper.assertTrue(wolf.getHealth() == wolfHp, "the pet is spared");
		squads.disband(squad);
		helper.succeed();
	}

	// ---------------------------------------------------------------- X

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void instantTransmissionLandsBehind(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie z = target(helper, 0, 4);
		SaiyanKit.press(p, SaiyanKit.BLINK, true);
		near(helper, Saiyan.ki(p), com.projecthero.mod.saiyan.SaiyanConfig.KI_MAX, EPS, "no Ki");
		helper.runAfterDelay(SaiyanKitConfig.BLINK_WINDUP + 3, () -> {
			Vec3 d = p.position().subtract(z.position());
			helper.assertTrue(d.z > 0.8 && d.z < 2.0 && Math.abs(d.x) < 0.3, "behind it: " + d);
			helper.assertTrue(p.getLookAngle().z < -0.8, "facing its back: " + p.getLookAngle());
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void afterimageLeavesADecoy(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		p.moveTo(helper.absoluteVec(new Vec3(3.5, 2, 6.5)));
		Vec3 from = p.position();
		SaiyanKit.press(p, SaiyanKit.AFTERIMAGE, true);
		helper.assertTrue(from.z - p.getZ() > 3.5, "5 blocks back: " + (from.z - p.getZ()));
		helper.assertTrue(!helper.getLevel().getEntitiesOfClass(MirrorImageEntity.class, new net.minecraft.world.phys.AABB(from, from).inflate(1.0)).isEmpty(), "a decoy stays");
		helper.succeed();
	}

	// ---------------------------------------------------------------- C

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void kiaiBurstHurtsThrowsAndWipesProjectiles(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie z = target(helper, 0, 3);
		Arrow arrow = new Arrow(EntityType.ARROW, helper.getLevel());
		arrow.setOwner(z);
		arrow.setNoGravity(true);
		arrow.setPos(p.position().add(2, 1, 0));
		helper.getLevel().addFreshEntity(arrow);
		SaiyanKit.press(p, SaiyanKit.KIAI, true);
		helper.runAfterDelay(SaiyanKitConfig.KIAI_WINDUP + 2, () -> {
			near(helper, taken(z), 10, EPS, "damage");
			helper.assertTrue(arrow.isRemoved(), "the arrow is gone");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 60)
	public void earthBreakerHitsAllAround(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie front = target(helper, 0, 5);
		Zombie side = target(helper, 3, 1);
		p.setOnGround(true);
		SaiyanKit.press(p, SaiyanKit.BREAKER, true);
		helper.onEachTick(() -> p.setOnGround(true));
		helper.runAfterDelay(SaiyanKitConfig.BREAKER_RISE + 6, () -> {
			near(helper, taken(front), 16, EPS, "in front");
			near(helper, taken(side), 16, EPS, "beside");
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- Shift+Z and the perks

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void solarFlareBlindsButNotBosses(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie z = target(helper, 0, 3);
		Zombie boss = target(helper, 2, 3);
		boss.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
		SaiyanKit.press(p, SaiyanKit.FLARE, true);
		helper.assertTrue(z.hasEffect(MobEffects.BLINDNESS) && z.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && SaiyanKit.flared(z), "blinded and held");
		helper.assertTrue(!boss.hasEffect(MobEffects.BLINDNESS) && !SaiyanKit.flared(boss), "a boss resists");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void superSaiyan2ChainsToThree(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper, SaiyanForm.SSJ2);
		Zombie z = target(helper, 0, 2);
		Zombie[] near = { target(helper, 2, 3), target(helper, -2, 3), target(helper, 0, 4), target(helper, 2.5, 4.5) };
		SaiyanKit.attack(p);
		int chained = 0;
		for (Zombie n : near) {
			if (taken(n) > 0f) {
				chained++;
				near(helper, taken(n), taken(z) * 0.4, EPS, "40% of the punch");
			}
		}
		helper.assertTrue(chained == 3, "three of the four, was " + chained);
		float t = taken(z);
		float plain = SaiyanKitConfig.PUNCH[0] * 1.45f, crit = SaiyanKitConfig.PUNCH[1]; // v0.18.7: 12.1 or 16.7
		helper.assertTrue(Math.abs(t - plain) < EPS || Math.abs(t - crit) < EPS, "a plain punch or a crit: " + t);
		helper.succeed();
	}
}
