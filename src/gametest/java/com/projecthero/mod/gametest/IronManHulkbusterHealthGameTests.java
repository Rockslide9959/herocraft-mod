package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.near;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;

import java.util.List;

import com.projecthero.mod.ironman.HulkbusterAim;
import com.projecthero.mod.ironman.HulkbusterCore;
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

/** v0.18.11 (user): six health bars that are the integrity, and a pilot nothing reaches. Both Hulkbusters, the same rules. */
public class IronManHulkbusterHealthGameTests implements FabricGameTest {
	private static final String[] SUITS = { HulkbusterParts.SUIT_ID, EraThree.HULKBUSTER };

	private static ItemStack chest(ServerPlayer p) {
		return p.getItemBySlot(EquipmentSlot.CHEST);
	}

	private static void sums(GameTestHelper h, ServerPlayer p, String suit, String when) {
		h.assertTrue(Math.abs(HulkbusterHealth.of(p, suit).sum() - IronManEnergy.integrity(p, suit)) < 0.06f,
				suit + " " + when + ": the parts add up to " + HulkbusterHealth.of(p, suit).sum() + ", the integrity is " + IronManEnergy.integrity(p, suit));
	}

	private static void fresh(ServerPlayer p, String suit) {
		IronManEnergy.setIntegrity(p, suit, IronManEnergy.maxIntegrity(suit));
		HulkbusterShield.forget(p.getUUID());
		p.invulnerableTime = 0;
		p.setHealth(p.getMaxHealth());
	}

	private static void destroy(ServerPlayer p, String suit, int part) {
		HulkbusterHealth.State s = HulkbusterHealth.of(p, suit);
		HulkbusterHealth.commit(p, HulkbusterHealth.strike(s, part, s.left(part)));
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
				sums(h, p, suit, name);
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
			sums(h, p, suit, "after that");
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

	/** The part a hit lands on: from the front, high, low, left and right, an arrow, a blast; what doesn't fit goes to the chest. */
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
		for (String suit : SUITS) {
			HulkbusterHealth.State s = HulkbusterHealth.whole(suit);
			s = HulkbusterHealth.strike(s, HulkbusterHealth.HEAD, s.max(HulkbusterHealth.HEAD) + 30f);
			h.assertTrue(s.broken() == 1 << HulkbusterHealth.HEAD && near(s.damage()[HulkbusterHealth.TORSO], 30), suit + ": the rest goes to the chest");
			s = HulkbusterHealth.strike(s, HulkbusterHealth.TORSO, s.left(HulkbusterHealth.TORSO) + 80f);
			h.assertTrue(near(s.damage()[HulkbusterHealth.LARM], 20) && near(s.damage()[HulkbusterHealth.RLEG], 20), suit + ": and then to the others alike");
			h.assertTrue(HulkbusterHealth.strike(s, HulkbusterHealth.LARM, 99999f).sum() < 0.01f, suit + ": it can be beaten");
		}
		h.succeed();
	}

	/** Random hits and repairs of every kind: the sum is the integrity, and nothing is ever gained by parking, racking or folding. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theSumIsAlwaysTheIntegrity(GameTestHelper h) {
		RandomSource rnd = RandomSource.create(11);
		for (String suit : SUITS) {
			ServerPlayer p = suited(h, suit);
			for (int i = 0; i < 400; i++) {
				float now = IronManEnergy.integrity(p, suit);
				if (rnd.nextInt(3) == 0) {
					IronManEnergy.setIntegrity(p, suit, now + rnd.nextFloat() * 120f);
				} else {
					HulkbusterHealth.State s = HulkbusterHealth.of(p, suit);
					HulkbusterHealth.commit(p, HulkbusterHealth.strike(s, rnd.nextInt(6), Math.min(rnd.nextFloat() * 90f, s.sum() * 0.5f)));
				}
				sums(h, p, suit, "step " + i);
			}
			IronManEnergy.setIntegrity(p, suit, IronManEnergy.maxIntegrity(suit));
			h.assertTrue(HulkbusterHealth.of(p, suit).broken() == 0 && !chest(p).has(ModDataComponents.HULKBUSTER_PARTS), suit + ": whole again, nothing left on it");
			destroy(p, suit, HulkbusterHealth.LARM);
			HulkbusterHealth.commit(p, HulkbusterHealth.strike(HulkbusterHealth.of(p, suit), HulkbusterHealth.TORSO, 100f));
			HulkbusterHealth.State before = HulkbusterHealth.of(p, suit);
			IronManSentryEntity stands = IronManSentryEntity.deploy(p);
			h.assertTrue(stands != null && near(stands.integrity(), before.sum()), suit + ": parked with what it had");
			HulkbusterHealth.State parked = HulkbusterHealth.read(suit, stands.stack(1), stands.integrity());
			for (int i = 0; i < 6; i++) {
				h.assertTrue(near(parked.left(i), before.left(i)) && parked.gone(i) == before.gone(i), suit + ": part " + i + " the same when parked");
			}
			ItemStack folded = stands.stack(1).copy();
			IronManEnergy.stampStack(folded, IronManEnergy.FULL, stands.integrity());
			h.assertTrue(near(HulkbusterHealth.read(suit, folded, stands.integrity()).left(HulkbusterHealth.TORSO), before.left(HulkbusterHealth.TORSO)), suit + ": and folded");
			stands.hurt(p.damageSources().generic(), 60f);
			h.assertTrue(near(HulkbusterHealth.read(suit, stands.stack(1), stands.integrity()).sum(), stands.integrity()), suit + ": a parked suit's parts add up too");
			stands.discard();
			leave(h, p);
		}
		h.succeed();
	}

	/** Suits from before: the integrity they had, split by size; what was broken stays broken. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void oldSavesKeepTheirIntegrity(GameTestHelper h) {
		ItemStack one = new ItemStack(IronManItems.armor(HulkbusterParts.SUIT_ID, ArmorItem.Type.CHESTPLATE));
		HulkbusterHealth.State s = HulkbusterHealth.read(HulkbusterParts.SUIT_ID, one, 750f);
		h.assertTrue(near(s.sum(), 750) && near(s.left(HulkbusterHealth.TORSO), 240) && near(s.left(HulkbusterHealth.HEAD), 90) && s.broken() == 0, "half of everything");
		HulkbusterParts.setPieces(one, 1 << HulkbusterHealth.RARM | 1 << HulkbusterHealth.HEAD, 0);
		s = HulkbusterHealth.read(HulkbusterParts.SUIT_ID, one, 1000f);
		h.assertTrue(near(s.sum(), 1000) && s.broken() == (1 << HulkbusterHealth.RARM | 1 << HulkbusterHealth.HEAD) && s.left(HulkbusterHealth.RARM) < 0.1f, "the broken arm and head carry the loss first");
		s = HulkbusterHealth.read(HulkbusterParts.SUIT_ID, one, 1400f);
		h.assertTrue(near(s.sum(), 1400) && s.gone(HulkbusterHealth.RARM) && s.gone(HulkbusterHealth.HEAD), "a patched-up suit keeps its broken parts");
		ItemStack two = new ItemStack(IronManItems.armor(EraThree.HULKBUSTER, ArmorItem.Type.CHESTPLATE));
		two.set(ModDataComponents.HULKBUSTER_PARTS, List.of(0f, 50f, 0f, 400f, 0f, 0f, 8f));
		s = HulkbusterHealth.read(EraThree.HULKBUSTER, two, 2150f);
		h.assertTrue(near(s.sum(), 2150) && s.gone(HulkbusterHealth.RARM) && near(s.left(HulkbusterHealth.TORSO), 700), "a V2 as it was");
		h.succeed();
	}

	/** Chest broken: 15 s, the others take the hits; a new chest saves it, none ends it. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void aBrokenChestCountsDown(GameTestHelper h) {
		for (String suit : SUITS) {
			ServerPlayer p = suited(h, suit);
			HulkbusterCore.tick(p);
			h.assertTrue(HulkbusterCore.left(p) < 0, suit + ": no countdown on a whole suit");
			destroy(p, suit, HulkbusterHealth.TORSO);
			HulkbusterCore.tick(p);
			h.assertTrue(HulkbusterCore.left(p) == HulkbusterCore.TICKS, suit + ": 15 seconds, " + HulkbusterCore.left(p));
			float before = IronManEnergy.integrity(p, suit);
			p.invulnerableTime = 0;
			p.hurt(p.damageSources().generic(), 40f);
			h.assertTrue(IronManEnergy.integrity(p, suit) < before && IronManArmor.wearingFullSuit(p, suit), suit + ": the other parts take it");
			// a new chest
			HulkbusterHealth.commit(p, HulkbusterHealth.fit(HulkbusterHealth.of(p, suit), HulkbusterHealth.TORSO, HulkbusterHealth.SPARE));
			h.assertTrue(HulkbusterCore.left(p) < 0 && near(HulkbusterHealth.of(p, suit).health(HulkbusterHealth.TORSO) * 100, 50), suit + ": saved, half a chest");
			// and none
			destroy(p, suit, HulkbusterHealth.TORSO);
			HulkbusterCore.tick(p);
			chest(p).set(ModDataComponents.HULKBUSTER_CORE, p.level().getGameTime());
			float hp = p.getHealth();
			HulkbusterCore.tick(p);
			h.assertTrue(thrownOut(p, suit) && p.getHealth() == hp, suit + ": thrown out unhurt");
			leave(h, p);
		}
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
