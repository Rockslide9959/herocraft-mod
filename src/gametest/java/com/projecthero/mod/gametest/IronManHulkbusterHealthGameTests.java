package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.near;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;

import java.util.List;

import com.projecthero.mod.ironman.HulkbusterAim;
import com.projecthero.mod.ironman.HulkbusterHealth;
import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.HulkbusterShield;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.item.ModDataComponents;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 (user): one integrity, a random part broken for every 15% of it, and a pilot nothing reaches. Both Hulkbusters, the same rules. */
public class IronManHulkbusterHealthGameTests implements FabricGameTest {
	private static final String[] SUITS = { HulkbusterParts.SUIT_ID, EraThree.HULKBUSTER };

	private static ItemStack chest(ServerPlayer p) {
		return p.getItemBySlot(EquipmentSlot.CHEST);
	}

	private static void fresh(ServerPlayer p, String suit) {
		IronManEnergy.setIntegrity(p, suit, IronManEnergy.maxIntegrity(suit));
		HulkbusterShield.forget(p.getUUID());
		p.invulnerableTime = 0;
		p.setHealth(p.getMaxHealth());
	}

	/** The V2 throws its pilot out on the next suit tick (nothing changes slots inside a hit); the Hulkbuster I at once. */
	private static boolean thrownOut(ServerPlayer p, String suit) {
		if (EraThree.HULKBUSTER.equals(suit)) {
			com.projecthero.mod.ironman.suit.EmergencyExit.tick(p, com.projecthero.mod.ironman.suit.IronManSuits.byId(suit), true);
		}
		return !IronManArmor.wearingAnyIronMan(p);
	}

	/** Every kind of damage there is, the mod's own too: the suit pays, the pilot doesn't. Only the void and /kill are left. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void everyKindOfDamageIsTheSuits(GameTestHelper h) {
		List<Holder.Reference<DamageType>> kinds = h.getLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).holders().toList();
		for (String suit : SUITS) {
			ServerPlayer p = suited(h, suit);
			for (Holder.Reference<DamageType> kind : kinds) {
				DamageSource source = new DamageSource(kind);
				if (HulkbusterShield.absolute(source)) {
					continue;
				}
				fresh(p, suit);
				float hp = p.getHealth(), whole = IronManEnergy.integrity(p, suit);
				p.hurt(source, 30f);
				String name = suit + " " + kind.key().location();
				h.assertTrue(p.getHealth() == hp && p.isAlive(), name + ": the pilot lost " + (hp - p.getHealth()));
				h.assertTrue(p.hurtTime == 0, name + ": the pilot flinched");
				h.assertTrue(IronManEnergy.integrity(p, suit) < whole, name + ": the suit lost nothing");
			}
			leave(h, p);
		}
		h.succeed();
	}

	/** The target scanner: the pilot loses nothing, the suit the whole hit, and a harder one that has landed is the number from then on. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theScannerReadsWhatTheSuitReallyTakes(GameTestHelper h) {
		for (String suit : SUITS) {
			ServerPlayer p = suited(h, suit);
			fresh(p, suit);
			var spec = com.projecthero.mod.ironman.suit.IronManSuits.byId(suit);
			var zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new net.minecraft.core.BlockPos(5, 2, 5));
			float strength = com.projecthero.mod.ironman.scan.IronManScan.scaleForDifficulty(
					(float) zombie.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE), h.getLevel().getDifficulty());
			var before = com.projecthero.mod.ironman.scan.IronManScan.assess(p, spec, zombie);
			h.assertTrue(before.toYou() == 0f && near(before.hull(), strength) && !before.has(com.projecthero.mod.ironman.scan.IronManScan.MEASURED),
					suit + ": unmet, " + before);
			float whole = IronManEnergy.integrity(p, suit);
			p.hurt(p.damageSources().mobAttack(zombie), 40f);
			float took = whole - IronManEnergy.integrity(p, suit);
			var after = com.projecthero.mod.ironman.scan.IronManScan.assess(p, spec, zombie);
			h.assertTrue(took > strength && after.toYou() == 0f && Math.abs(after.hull() - took) < 0.1f
					&& after.has(com.projecthero.mod.ironman.scan.IronManScan.MEASURED), suit + ": it took " + took + ", the scanner says " + after);
			zombie.discard();
			leave(h, p);
		}
		h.succeed();
	}

	/** What reaches round armour: health set by hand, a kill, poison and frost. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void nothingReachesRoundTheArmour(GameTestHelper h) {
		for (String suit : SUITS) {
			ServerPlayer p = suited(h, suit);
			fresh(p, suit);
			float hp = p.getHealth(), whole = IronManEnergy.integrity(p, suit);
			p.setHealth(hp - 7f);
			h.assertTrue(p.getHealth() == hp && near(whole - IronManEnergy.integrity(p, suit), 7), suit + ": hearts taken directly come off the suit");
			for (Holder<MobEffect> bad : List.of(MobEffects.POISON, MobEffects.WITHER, MobEffects.HUNGER)) {
				p.addEffect(new MobEffectInstance(bad, 200));
				h.assertFalse(p.hasEffect(bad), suit + ": " + bad.getRegisteredName() + " stuck");
			}
			p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200));
			h.assertTrue(p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), suit + ": slowness is not harm");
			p.setTicksFrozen(100);
			HulkbusterShield.tick(p);
			h.assertTrue(p.getTicksFrozen() == 0, suit + ": no frost inside");
			p.die(p.damageSources().generic());
			h.assertTrue(p.getHealth() == hp && p.isAlive() && thrownOut(p, suit), suit + ": a killing move spends the suit, not the pilot");
			p.hurt(p.damageSources().generic(), 15f);
			h.assertTrue(p.getHealth() == hp, suit + ": and they are safe for a moment");
			leave(h, p);
		}
		h.succeed();
	}

	/** The hit that ends the suit doesn't spill over; the void still kills. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theLastHitStopsAtTheSuit(GameTestHelper h) {
		for (String suit : SUITS) {
			ServerPlayer p = suited(h, suit);
			IronManEnergy.setIntegrity(p, suit, 10f);
			float hp = p.getHealth();
			p.hurt(p.damageSources().generic(), 5000f);
			h.assertTrue(p.getHealth() == hp && thrownOut(p, suit) && p.getHealth() == hp, suit + ": thrown out unhurt, " + p.getHealth());
			leave(h, p);
			ServerPlayer q = suited(h, suit);
			q.hurt(q.damageSources().fellOutOfWorld(), 4f);
			h.assertTrue(q.getHealth() < q.getMaxHealth(), suit + ": the void still hurts");
			leave(h, q);
		}
		h.succeed();
	}

	private static int broken(ServerPlayer p, String suit) {
		return HulkbusterHealth.of(p, suit).broken();
	}

	/** One part for every 15% lost, by the threshold and not by the hit; the sixth at 10% left; the hit that empties it breaks no more. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aPartBreaksForEveryFifteenPercent(GameTestHelper h) {
		h.assertTrue(HulkbusterHealth.dueAt(86f, 100f) == 0 && HulkbusterHealth.dueAt(85f, 100f) == 1 && HulkbusterHealth.dueAt(25f, 100f) == 5
				&& HulkbusterHealth.dueAt(10f, 100f) == 6 && HulkbusterHealth.dueAt(0f, 100f) == 6, "one at 85%, five at 25%, all six at 10%");
		for (String suit : SUITS) {
			ServerPlayer p = suited(h, suit);
			float max = IronManEnergy.maxIntegrity(suit);
			for (int step = 0; step <= 6; step++) {
				for (float at : new float[] { 0.02f, 0.13f }) { // (just past the step, and just before the next)
					if (step == 6 && at > 0.05f) {
						continue;
					}
					HulkbusterShield.forget(p.getUUID());
					p.invulnerableTime = 0;
					p.hurt(p.damageSources().generic(), IronManEnergy.integrity(p, suit) - max * (1f - 0.15f * step - at));
					h.assertTrue(Integer.bitCount(broken(p, suit)) == step, suit + " with " + IronManEnergy.integrity(p, suit) + ": " + broken(p, suit));
				}
			}
			fresh(p, suit);
			HulkbusterParts.setPieces(chest(p), 0, 0);
			p.hurt(p.damageSources().generic(), max * 0.5f);
			h.assertTrue(Integer.bitCount(broken(p, suit)) == 3, suit + ": one big hit over three steps breaks three");
			leave(h, p);
		}
		h.succeed();
	}

	/** A new part gives 10%, not 15%: the next scratch must not break one for that. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aNewPartIsNotUndoneByTheNextScratch(GameTestHelper h) {
		for (String suit : SUITS) {
			ServerPlayer p = suited(h, suit);
			float max = IronManEnergy.maxIntegrity(suit);
			p.hurt(p.damageSources().generic(), max * 0.56f);
			int three = broken(p, suit);
			h.assertTrue(Integer.bitCount(three) == 3, suit + ": three at 44%");
			HulkbusterHealth.fitted(p, suit, Integer.numberOfTrailingZeros(three));
			h.assertTrue(near(IronManEnergy.integrity(p, suit), 0.54f * max) && Integer.bitCount(broken(p, suit)) == 2, suit + ": 54%, two broken");
			HulkbusterShield.forget(p.getUUID());
			p.invulnerableTime = 0;
			p.hurt(p.damageSources().generic(), 10f);
			h.assertTrue(Integer.bitCount(broken(p, suit)) == 2, suit + ": a scratch breaks nothing");
			HulkbusterShield.forget(p.getUUID());
			p.invulnerableTime = 0;
			p.hurt(p.damageSources().generic(), max * 0.15f);
			h.assertTrue(Integer.bitCount(broken(p, suit)) == 3, suit + ": past the next step one more");
			leave(h, p);
		}
		h.succeed();
	}

	/** User: "the head and kinda the chest get mainly targetted": a blow at the head breaks any part, each about as often as the others. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void whichPartBreaksIsChance(GameTestHelper h) {
		RandomSource rnd = RandomSource.create(7);
		float[] head = { 1f, 0f, 0f, 0f, 0f, 0f };
		for (String suit : SUITS) {
			float max = IronManEnergy.maxIntegrity(suit);
			int[] first = new int[HulkbusterHealth.COUNT];
			for (int i = 0; i < 1200; i++) {
				ItemStack c = new ItemStack(IronManItems.armor(suit, ArmorItem.Type.CHESTPLATE));
				int one = HulkbusterHealth.struck(c, max, max * 0.84f, head, rnd);
				h.assertTrue(Integer.bitCount(one) == 1 && HulkbusterParts.brokenPieces(c) == one, suit + ": one part");
				first[Integer.numberOfTrailingZeros(one)]++;
				int two = HulkbusterHealth.struck(c, max * 0.84f, max * 0.69f, head, rnd);
				h.assertTrue(Integer.bitCount(two) == 1 && (two & one) == 0, suit + ": then another one, never the same");
			}
			for (int n : first) { // 200 each on average
				h.assertTrue(n > 140 && n < 260, suit + ": " + java.util.Arrays.toString(first));
			}
		}
		h.succeed();
	}

	/** Parked, folded and hit while parked: the same broken parts, and the same rule. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aParkedSuitKeepsItsBrokenParts(GameTestHelper h) {
		for (String suit : SUITS) {
			ServerPlayer p = suited(h, suit);
			float max = IronManEnergy.maxIntegrity(suit);
			EraThreeTestKit.breakParts(p, HulkbusterHealth.LARM, HulkbusterHealth.HEAD);
			int was = broken(p, suit);
			IronManSentryEntity stands = IronManSentryEntity.deploy(p);
			h.assertTrue(stands != null && near(stands.integrity(), max * 0.7f) && HulkbusterParts.brokenPieces(stands.stack(1)) == was, suit + ": parked as it was");
			ItemStack folded = stands.stack(1).copy();
			IronManEnergy.stampStack(folded, IronManEnergy.FULL, stands.integrity());
			h.assertTrue(HulkbusterParts.brokenPieces(folded) == was, suit + ": and folded");
			stands.setIntegrity(max * 0.56f);
			stands.hurt(p.damageSources().generic(), max * 0.04f); // (parked, the V2 takes half)
			h.assertTrue(Integer.bitCount(HulkbusterParts.brokenPieces(stands.stack(1))) == 3, suit + ": hit past the next step, one more breaks");
			stands.setIntegrity(max);
			h.assertTrue(HulkbusterParts.brokenPieces(stands.stack(1)) == 0, suit + ": repaired in full, all back");
			stands.discard();
			leave(h, p);
		}
		h.succeed();
	}

	private static ItemStack partHealth(String suit, float... v) {
		ItemStack c = new ItemStack(IronManItems.armor(suit, ArmorItem.Type.CHESTPLATE));
		List<Float> l = new java.util.ArrayList<>();
		for (float f : v) {
			l.add(f);
		}
		c.set(ModDataComponents.HULKBUSTER_PARTS, List.copyOf(l));
		return c;
	}

	/** Suits from the days of the part health: the integrity they had, and what was broken stays broken as far as the 15% allow. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void suitsWithPartHealthComeOver(GameTestHelper h) {
		String one = HulkbusterParts.SUIT_ID, two = EraThree.HULKBUSTER;
		int rarm = 1 << HulkbusterHealth.RARM, head = 1 << HulkbusterHealth.HEAD, larm = 1 << HulkbusterHealth.LARM;
		// 440 of 1500 lost (29%): one step, so one of the two broken parts stays, and that the arm
		ItemStack c = partHealth(one, 180, 50, 0, 210, 0, 0, head | rarm);
		h.assertTrue(HulkbusterParts.brokenPieces(c) == rarm, "one of two: " + HulkbusterParts.brokenPieces(c));
		IronManEnergy.stampStack(c, IronManEnergy.FULL, 1060f);
		h.assertTrue(HulkbusterParts.brokenPieces(c) == rarm && !c.has(ModDataComponents.HULKBUSTER_PARTS) && near(IronManEnergy.stackIntegrity(c, one), 1060), "written over, the same");
		// 850 lost (32%): both stay
		c = partHealth(two, 250, 0, 200, 400, 0, 0, head | rarm);
		h.assertTrue(HulkbusterParts.brokenPieces(c) == (head | rarm), "both");
		// a scratch (4%): nothing stays broken, and a suit nobody broke has nothing broken
		h.assertTrue(HulkbusterParts.brokenPieces(partHealth(one, 0, 0, 60, 0, 0, 0, larm)) == 0, "under 15%");
		h.assertTrue(HulkbusterParts.brokenPieces(partHealth(two, 100, 300, 200, 200, 100, 100, 0)) == 0, "none broken, none made up");
		for (String suit : SUITS) { // worn: the next look at it writes it over, integrity untouched, and it saves and loads
			ServerPlayer p = suited(h, suit);
			float left = IronManEnergy.maxIntegrity(suit) * 0.6f;
			IronManEnergy.setIntegrity(p, suit, left);
			ItemStack worn = chest(p);
			worn.set(ModDataComponents.HULKBUSTER_PARTS, List.of(0f, IronManEnergy.maxIntegrity(suit) * 0.3f, 210f, 0f, 0f, 0f, (float) larm));
			worn.set(ModDataComponents.HULKBUSTER_CORE, 12345L);
			ItemStack loaded = ItemStack.parseOptional(h.getLevel().registryAccess(), (net.minecraft.nbt.CompoundTag) worn.save(h.getLevel().registryAccess()));
			h.assertTrue(HulkbusterParts.brokenPieces(loaded) == larm, suit + ": saved and loaded");
			HulkbusterHealth.follow(worn, left);
			h.assertTrue(broken(p, suit) == larm && near(IronManEnergy.integrity(p, suit), left) && !worn.has(ModDataComponents.HULKBUSTER_PARTS)
					&& !worn.has(ModDataComponents.HULKBUSTER_CORE), suit + ": worn");
			leave(h, p);
		}
		h.succeed();
	}

	/** Where a hit lands: the sparks, and the part that would break if it were not left to chance ({@code RANDOM_PART}). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aHitWearsWhereItLands(GameTestHelper h) {
		RandomSource rnd = RandomSource.create(5);
		Vec3 feet = Vec3.ZERO; // facing +Z: its right is -X
		double tall = 3.75;
		Vec3 back = new Vec3(0, 0, -1);
		h.assertTrue(HulkbusterAim.along(feet, 0f, tall, new Vec3(0, tall * 0.55, 6), back) == HulkbusterHealth.TORSO, "the middle is the chest");
		h.assertTrue(HulkbusterAim.along(feet, 0f, tall, new Vec3(0, tall * 0.96, 6), back) == HulkbusterHealth.HEAD, "the top is the head");
		h.assertTrue(HulkbusterAim.along(feet, 0f, tall, new Vec3(-tall * 0.13, tall * 0.1, 6), back) == HulkbusterHealth.RLEG, "low on its right: the right leg");
		h.assertTrue(HulkbusterAim.along(feet, 0f, tall, new Vec3(tall * 0.13, tall * 0.1, 6), back) == HulkbusterHealth.LLEG, "low on its left: the left leg");
		h.assertTrue(HulkbusterAim.along(feet, 0f, tall, new Vec3(6, tall * 0.6, 0), new Vec3(-1, 0, 0)) == HulkbusterHealth.LARM, "from its left: the left arm");
		h.assertTrue(HulkbusterAim.along(feet, 90f, tall, new Vec3(0, tall * 0.6, -6), new Vec3(0, 0, 1)) == HulkbusterHealth.RARM, "turned to -X, from the north: its right arm");
		float[] blast = HulkbusterAim.facing(feet, 0f, tall, new Vec3(5, 0.2, 0));
		h.assertTrue(blast[HulkbusterHealth.LLEG] > blast[HulkbusterHealth.RLEG] && blast[HulkbusterHealth.LARM] > blast[HulkbusterHealth.RARM] && blast[HulkbusterHealth.RARM] > 0f,
				"a blast on its left wears its left the most, every part a little");
		Arrow arrow = new Arrow(EntityType.ARROW, h.getLevel());
		arrow.setPos(0, tall * 0.96, 3);
		arrow.setDeltaMovement(0, 0, -2);
		float[] w = HulkbusterAim.weights(feet, 0f, tall, h.getLevel().damageSources().arrow(arrow, null), rnd);
		h.assertTrue(w[HulkbusterHealth.HEAD] == 1f, "an arrow in the face");
		w = HulkbusterAim.weights(feet, 0f, tall, h.getLevel().damageSources().fall(), rnd);
		h.assertTrue(w[HulkbusterHealth.LLEG] == w[HulkbusterHealth.RLEG] && w[HulkbusterHealth.TORSO] == 0f, "a fall is the legs'");
		h.succeed();
	}

	/** Whoever hits a sealed pilot has hit somebody: aggro, thorns and drains go on working. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theHitStillCounts(GameTestHelper h) {
		for (String suit : SUITS) {
			ServerPlayer p = suited(h, suit);
			fresh(p, suit);
			Mob m = EraThreeTestKit.mob(h, p.position().add(0, 0, 2));
			float was = HulkbusterShield.vitality(p);
			h.assertTrue(p.hurt(p.damageSources().mobAttack(m), 20f), suit + ": the blow landed");
			h.assertTrue(p.getLastHurtByMob() == m, suit + ": the pilot knows who did it");
			h.assertTrue(HulkbusterShield.vitality(p) < was && p.getHealth() == p.getMaxHealth(), suit + ": a drain sees the suit's loss");
			p.invulnerableTime = 0;
			HulkbusterShield.forget(p.getUUID());
			ServerPlayer other = h.makeMockServerPlayerInLevel();
			float before = IronManEnergy.integrity(p, suit);
			boolean pvp = p.server.isPvpAllowed();
			p.server.setPvpAllowed(true); // (off on the test server)
			p.hurt(p.damageSources().playerAttack(other), 20f);
			p.server.setPvpAllowed(pvp);
			h.assertTrue(IronManEnergy.integrity(p, suit) < before && p.getHealth() == p.getMaxHealth(), suit + ": another player's blow is the suit's too");
			leave(h, other);
			m.discard();
			leave(h, p);
		}
		h.succeed();
	}
}
