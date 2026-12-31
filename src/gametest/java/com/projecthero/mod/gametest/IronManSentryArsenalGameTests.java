package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.HP;
import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.lost;
import static com.projecthero.mod.gametest.EraThreeTestKit.mob;
import static com.projecthero.mod.gametest.EraThreeTestKit.near;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.wear;

import java.util.List;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManBlade;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.ArmourySpec;
import com.projecthero.mod.ironman.ability.era1.EraThreeArsenal;
import com.projecthero.mod.ironman.ability.era1.EraThreeBarriers;
import com.projecthero.mod.ironman.ability.era1.EraThreeSentinel;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;
import com.projecthero.mod.ironman.entity.AegisDomeEntity;
import com.projecthero.mod.ironman.entity.ArsenalEntity;
import com.projecthero.mod.ironman.entity.BarrierEntity;
import com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.suit.EraThree;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 (user): ten wheel weapons on each Sentry Age suit: the lists, the Sentinel's barriers and their costs, and the eight new weapons. */
public class IronManSentryArsenalGameTests implements FabricGameTest {
	private static final List<String> SUITS = List.of(EraThree.SENTINEL, EraThree.WRAITH, EraThree.STARBOUND, EraThree.LEGION, EraThree.HULKBUSTER);

	private static float fire(ServerPlayer p, String suit, String weapon) {
		float was = IronManEnergy.energy(p, suit);
		IronManArmoury.use(p, ArmourySpec.of(suit), weapon, true);
		IronManArmoury.use(p, ArmourySpec.of(suit), weapon, false);
		return was - IronManEnergy.energy(p, suit);
	}

	private static <T extends Entity> List<T> find(ServerPlayer p, Class<T> type) {
		return p.serverLevel().getEntitiesOfClass(type, AABB.ofSize(p.position(), 30, 30, 30));
	}

	private static BarrierEntity barrier(ServerPlayer p, int kind) {
		return find(p, BarrierEntity.class).stream().filter(b -> b.kind() == kind && b.ownerEntityId() == p.getId()).findFirst().orElse(null);
	}

	private static ArsenalEntity arsenal(ServerPlayer p, int kind) {
		return find(p, ArsenalEntity.class).stream().filter(a -> a.kind() == kind && a.ownerEntityId() == p.getId()).findFirst().orElse(null);
	}

	private static void aim(ServerPlayer p, Entity at) {
		Vec3 d = at.position().add(0, at.getBbHeight() * 0.5, 0).subtract(p.getEyePosition());
		p.setYRot((float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90));
		p.setYHeadRot(p.getYRot());
		p.setXRot((float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())));
	}

	private static void end(GameTestHelper h, ServerPlayer p, Entity... rest) {
		find(p, ArsenalEntity.class).stream().filter(a -> a.ownerEntityId() == p.getId()).forEach(Entity::discard);
		find(p, BarrierEntity.class).stream().filter(a -> a.ownerEntityId() == p.getId()).forEach(Entity::discard);
		for (Entity e : rest) {
			e.discard();
		}
		leave(h, p);
	}

	// ------------------------------------------------------------------ the lists and the costs

	@GameTest(template = EMPTY_STRUCTURE)
	public void tenWeaponsEach(GameTestHelper h) {
		for (String suit : SUITS) {
			List<String> w = ArmourySpec.of(suit).weapons();
			h.assertTrue(w.size() == 10 && w.stream().distinct().count() == 10, suit + " has ten: " + w);
			for (String old : List.of(ArmourySpec.W_OIL, ArmourySpec.W_MAGNETISM, ArmourySpec.W_IMAGE, ArmourySpec.W_SEARCHLIGHT)) {
				h.assertFalse(w.contains(old), suit + " leaves " + old + " to the older suits");
			}
			h.assertFalse(w.contains(ArmourySpec.W_PRESSOR) && ArmourySpec.of(suit).pressorDamage() <= 0f, suit + " Pressure Burst hits");
		}
		for (EraThreeArsenal.Weapon w : EraThreeArsenal.all()) {
			h.assertTrue(SUITS.stream().filter(s -> ArmourySpec.of(s).has(w.id())).count() == 1
					|| com.projecthero.mod.ironman.suit.EraFour.SUITS.stream().anyMatch(s -> ArmourySpec.of(s).has(w.id())), w.id() + " belongs to one Sentry Age suit, or to the nanotech ones");
			h.assertTrue(ArmourySpec.isWeapon(w.id()), w.id() + " can be picked");
		}
		h.succeed();
	}

	/** Every barrier the moment it is ready, the shield up and being hit: the reactor lasts about a minute. One now and then: many minutes. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void barriersWithoutABreakEmptyTheReactorInAMinute(GameTestHelper h) {
		float[] cost = { EraThreeBarriers.WALL_ENERGY, EraThreeBarriers.DISC_ENERGY, EraThreeBarriers.CAGE_ENERGY, EraThreeBarriers.LINK_ENERGY, EraThreeSentinel.DOME_ENERGY };
		int[] rest = { EraThreeBarriers.WALL_COOLDOWN_TICKS, EraThreeBarriers.DISC_COOLDOWN_TICKS, EraThreeBarriers.CAGE_COOLDOWN_TICKS,
				EraThreeBarriers.LINK_COOLDOWN_TICKS, EraThreeSentinel.DOME_COOLDOWN_TICKS };
		float left = IronManEnergy.capacity(EraThree.SENTINEL) - EraThreeBarriers.SHIELD_RAISE_ENERGY;
		int t = 0;
		for (; left > 0f && t < 20 * 300; t++) {
			left += (3f - EraThreeBarriers.SHIELD_ENERGY_PER_SECOND - 8f * EraThreeBarriers.SHIELD_ENERGY_PER_DAMAGE) / 20f; // 8 damage a second on the shield
			for (int i = 0; i < cost.length; i++) {
				left -= t % rest[i] == 0 ? cost[i] : 0f;
			}
		}
		h.assertTrue(t >= 45 * 20 && t <= 75 * 20, "non-stop: empty after " + t / 20 + " s");
		float careful = EraThreeBarriers.WALL_ENERGY + EraThreeBarriers.DISC_ENERGY; // a wall and a disc a minute
		h.assertTrue(careful < 3f * 60f + 1f, "picking the moment, the reactor keeps up");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "arsenal")
	public void theRealKeyFiresThePickedWeaponAndPaysOnce(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManArmoury.selectWeapon(p, ArmourySpec.W_BARRIER_WALL);
		float was = IronManEnergy.energy(p, EraThree.SENTINEL);
		EraThreeTestKit.tap(p, AbilitySlot.SLOT_5, false);
		EraThreeTestKit.tap(p, AbilitySlot.SLOT_5, false);
		h.assertTrue(barrier(p, BarrierEntity.WALL) != null, "V put the wall up");
		h.assertTrue(near(was - IronManEnergy.energy(p, EraThree.SENTINEL), EraThreeBarriers.WALL_ENERGY), "paid once, 120");
		h.assertTrue(TonyStark.abilityCooldownRemaining(p, EraThree.SENTINEL, ArmourySpec.W_BARRIER_WALL) > 0, "on cooldown");
		end(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "arsenal")
	public void theSentinelsShieldCostsPowerForWhatItStops(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		Mob m = mob(h, p.position().add(0, 0, 3));
		h.assertTrue(near(fire(p, EraThree.SENTINEL, ArmourySpec.W_SHIELD), EraThreeBarriers.SHIELD_RAISE_ENERGY), "20 to raise");
		float was = IronManEnergy.energy(p, EraThree.SENTINEL);
		h.assertTrue(IronManArmoury.shieldAbsorbs(p, p.damageSources().mobAttack(m), 40f), "stops the blow");
		h.assertTrue(near(was - IronManEnergy.energy(p, EraThree.SENTINEL), 20), "40 stopped = 20 power");
		end(h, p, m);
		h.succeed();
	}

	// ------------------------------------------------------------------ the barriers

	@GameTest(template = EMPTY_STRUCTURE, batch = "arsenal", timeoutTicks = 80)
	public void theWallStopsShotsAndBlowsOneWay(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		Mob m = mob(h, p.position().add(0, 0, 5));
		fire(p, EraThree.SENTINEL, ArmourySpec.W_BARRIER_WALL);
		BarrierEntity wall = barrier(p, BarrierEntity.WALL);
		h.assertTrue(wall != null && wall.side(p.position()) < 0 && wall.side(m.position()) > 0, "between them");
		float hp = p.getHealth();
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().mobAttack(m), 10f);
		h.assertTrue(p.getHealth() == hp && near(wall.hitPoints(), EraThreeBarriers.WALL_HP - 10f), "a blow through it hits the wall");
		m.hurt(m.damageSources().playerAttack(p), 10f);
		h.assertTrue(lost(m) > 5f, "his own goes through");
		Arrow shot = new Arrow(EntityType.ARROW, h.getLevel());
		shot.setOwner(m);
		shot.moveTo(m.getX(), m.getY() + 1.2, m.getZ() - 0.6);
		shot.setDeltaMovement(0, 0, -1.2);
		shot.setNoGravity(true);
		h.getLevel().addFreshEntity(shot);
		h.runAfterDelay(8, () -> {
			h.assertTrue(shot.isRemoved(), "the arrow stopped at the wall");
			wall.damage(EraThreeBarriers.WALL_HP, wall.position());
			h.assertTrue(wall.isRemoved() && find(p, BarrierEntity.class).stream().anyMatch(b -> b.kind() == BarrierEntity.SHARDS), "it breaks into pieces");
			end(h, p, m);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "arsenal", timeoutTicks = 80)
	public void theWallHoldsEnemiesBack(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		fire(p, EraThree.SENTINEL, ArmourySpec.W_BARRIER_WALL);
		BarrierEntity wall = barrier(p, BarrierEntity.WALL);
		Mob m = mob(h, p.position().add(0, 0, EraThreeBarriers.WALL_AHEAD + 0.4));
		m.setNoAi(false);
		m.setTarget(p);
		h.runAfterDelay(40, () -> {
			h.assertTrue(wall.side(m.position()) > 0, "still on its own side: " + wall.side(m.position()));
			h.assertTrue(wall.hitPoints() < EraThreeBarriers.WALL_HP, "and wearing the wall down");
			end(h, p, m);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "arsenal", timeoutTicks = 100)
	public void theDiscBouncesAndComesBack(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		Mob a = mob(h, p.position().add(0, 0, 4)), b = mob(h, p.position().add(2, 0, 5)), c = mob(h, p.position().add(-2, 0, 3));
		aim(p, a);
		fire(p, EraThree.SENTINEL, ArmourySpec.W_BARRIER_DISC);
		BarrierEntity disc = barrier(p, BarrierEntity.DISC);
		h.runAfterDelay(50, () -> {
			for (Mob m : new Mob[] { a, b, c }) {
				h.assertTrue(near(lost(m), EraThreeBarriers.DISC_DAMAGE), "hit once each: " + lost(m));
			}
			h.assertTrue(disc.isRemoved(), "back on the arm");
			end(h, p, a, b, c);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "arsenal", timeoutTicks = 160)
	public void theCageHoldsOneEnemyAndTakesItsBlows(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		h.assertTrue(near(fire(p, EraThree.SENTINEL, ArmourySpec.W_BARRIER_CAGE), 0), "nobody there: free");
		Mob m = mob(h, p.position().add(0, 0, 4));
		m.setNoAi(false);
		m.setTarget(p);
		aim(p, m);
		fire(p, EraThree.SENTINEL, ArmourySpec.W_BARRIER_CAGE);
		BarrierEntity cage = barrier(p, BarrierEntity.CAGE);
		h.assertTrue(cage != null && cage.life() == EraThreeBarriers.CAGE_TICKS, "caged");
		Vec3 at = m.position();
		float hp = p.getHealth();
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().mobAttack(m), 30f);
		h.assertTrue(p.getHealth() == hp && near(cage.hitPoints(), EraThreeBarriers.CAGE_HP - 30f), "its blow hits the cage");
		m.hurt(m.damageSources().playerAttack(p), 10f);
		h.assertTrue(lost(m) > 5f, "it can be hit in there");
		h.runAfterDelay(60, () -> {
			h.assertTrue(m.position().distanceTo(at) < 0.5, "held");
			h.runAfterDelay(50, () -> {
				h.assertTrue(cage.isRemoved(), "for 5 s");
				end(h, p, m);
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "arsenal")
	public void aBossIsCagedOnlyBriefly(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		Mob m = mob(h, p.position().add(0, 0, 4));
		m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(900);
		m.setHealth(900);
		aim(p, m);
		fire(p, EraThree.SENTINEL, ArmourySpec.W_BARRIER_CAGE);
		h.assertTrue(barrier(p, BarrierEntity.CAGE).life() == EraThreeBarriers.CAGE_BOSS_TICKS, "about a second");
		end(h, p, m);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "arsenal")
	public void theLinkGuardsAFriendOrYourself(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		Mob m = mob(h, p.position().add(3, 0, 0));
		net.minecraft.world.entity.animal.Wolf dog = EntityType.WOLF.create(h.getLevel());
		dog.moveTo(p.getX(), p.getY(), p.getZ() + 4, 0, 0);
		dog.setNoAi(true);
		dog.tame(p);
		h.getLevel().addFreshEntity(dog);
		aim(p, dog);
		fire(p, EraThree.SENTINEL, ArmourySpec.W_GUARDIAN_LINK);
		BarrierEntity link = barrier(p, BarrierEntity.LINK);
		h.assertTrue(link != null && link.targetEntityId() == dog.getId(), "on the dog");
		float hp = dog.getHealth();
		dog.hurt(dog.damageSources().mobAttack(m), 30f);
		h.assertTrue(dog.getHealth() == hp && near(link.hitPoints(), EraThreeBarriers.LINK_HP - 30f), "it took the bite");
		p.setYRot(180f);
		p.setYHeadRot(180f);
		TonyStark.state(p).abilityReadyAt.remove(EraThree.SENTINEL + "/" + ArmourySpec.W_GUARDIAN_LINK);
		fire(p, EraThree.SENTINEL, ArmourySpec.W_GUARDIAN_LINK);
		h.assertTrue(link.isRemoved() && barrier(p, BarrierEntity.LINK).targetEntityId() == p.getId(), "one at a time; looking at nobody = yourself");
		end(h, p, m, dog);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "arsenal")
	public void aBrokenDomeShattersToo(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		AegisDomeEntity dome = AegisDomeEntity.raise(p, p.position(), 3f, 10f, 200);
		dome.damage(20f, p.position().add(5, 1, 0));
		h.assertTrue(dome.isRemoved() && find(p, BarrierEntity.class).stream().anyMatch(b -> b.kind() == BarrierEntity.SHARDS), "into pieces");
		end(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ the Wraith

	@GameTest(template = EMPTY_STRUCTURE, batch = "arsenal", timeoutTicks = 60)
	public void smokeBlindsEnemiesAndHidesYou(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.WRAITH);
		Mob in = mob(h, p.position().add(0, 0, 4)), out = mob(h, p.position().add(3, 0, 6));
		in.setTarget(p);
		out.setTarget(p);
		aim(p, in);
		fire(p, EraThree.WRAITH, ArmourySpec.W_SMOKE);
		h.assertTrue(arsenal(p, ArsenalEntity.SMOKE) != null, "a cloud");
		h.runAfterDelay(12, () -> {
			h.assertTrue(in.hasEffect(MobEffects.BLINDNESS) && in.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && in.getTarget() == null, "blind, slow, lost");
			h.assertTrue(!p.hasEffect(MobEffects.BLINDNESS) && out.getTarget() == null, "you see, and they don't see you in it");
			end(h, p, in, out);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "arsenal", timeoutTicks = 120)
	public void dartsStickAndShock(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.WRAITH);
		Mob m = mob(h, p.position().add(0, 0, 5));
		aim(p, m);
		fire(p, EraThree.WRAITH, ArmourySpec.W_DARTS);
		h.runAfterDelay(80, () -> {
			float all = EraThreeArsenal.DARTS * (EraThreeArsenal.DART_DAMAGE + EraThreeArsenal.DART_SHOCKS * EraThreeArsenal.DART_SHOCK);
			h.assertTrue(near(lost(m), all), "five darts, three shocks each: " + lost(m) + " of " + all);
			h.assertTrue(arsenal(p, ArsenalEntity.DART) == null, "spent");
			end(h, p, m);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "arsenal", timeoutTicks = 240)
	public void theDecoyDroneDrawsThemAndBlows(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.WRAITH);
		fire(p, EraThree.WRAITH, ArmourySpec.W_DECOY_DRONE);
		ArsenalEntity drone = arsenal(p, ArsenalEntity.DECOY);
		IronManHoloDecoyEntity image = find(p, IronManHoloDecoyEntity.class).stream().findFirst().orElse(null);
		h.assertTrue(drone != null && image != null, "a drone and its image");
		Mob m = mob(h, image.position().add(1.5, 0, 0));
		m.setTarget(p);
		h.runAfterDelay(20, () -> {
			h.assertTrue(m.getTarget() == image, "it goes for the image");
			h.runAfterDelay(EraThreeArsenal.DRONE_TICKS - 10, () -> {
				h.assertTrue(image.isRemoved() && drone.isRemoved(), "gone");
				h.assertTrue(near(lost(m), EraThreeArsenal.DRONE_DAMAGE), "with a bang: " + lost(m));
				end(h, p, m);
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "arsenal", timeoutTicks = 60)
	public void theBladesComeOutOnTheNewSuitsAndWhirl(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.WRAITH);
		Mob m = mob(h, p.position().add(0, 0, 2));
		IronManArmoury.selectWeapon(p, ArmourySpec.W_BLADES);
		EraThreeTestKit.tap(p, AbilitySlot.SLOT_5, false);
		h.assertTrue(IronManBlade.active(p), "out");
		h.runAfterDelay(6, () -> {
			h.assertTrue(IronManBlade.active(p), "and they stay out");
			com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.useKey(p, true); // the right-click
			h.runAfterDelay(14, () -> {
				h.assertTrue(lost(m) > 5f, "the whirl cut it");
				EraThreeTestKit.tap(p, AbilitySlot.SLOT_5, false);
				h.assertFalse(IronManBlade.active(p), "back in");
				end(h, p, m);
				h.succeed();
			});
		});
	}

	// ------------------------------------------------------------------ the Starbound

	@GameTest(template = EMPTY_STRUCTURE, batch = "arsenal", timeoutTicks = 140)
	public void theWellPullsAndCollapses(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.STARBOUND);
		Mob mid = mob(h, p.position().add(0, 0, 4)), side = mob(h, p.position().add(3, 0, 5));
		side.setNoAi(false);
		aim(p, mid);
		fire(p, EraThree.STARBOUND, ArmourySpec.W_GRAVITY_WELL);
		h.runAfterDelay(40, () -> {
			h.assertTrue(side.position().distanceTo(mid.position()) < 2.6, "dragged in: " + side.position().distanceTo(mid.position()));
			h.runAfterDelay(55, () -> {
				h.assertTrue(lost(mid) >= EraThreeArsenal.WELL_COLLAPSE + 5 * EraThreeArsenal.WELL_DAMAGE, "pulses and the collapse: " + lost(mid));
				h.assertTrue(arsenal(p, ArsenalEntity.WELL) == null, "shut");
				end(h, p, mid, side);
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "arsenal", timeoutTicks = 60)
	public void theFlareBurnsAndBlinds(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.STARBOUND);
		Mob m = mob(h, p.position().add(0, 0, 4));
		fire(p, EraThree.STARBOUND, ArmourySpec.W_SOLAR_FLARE);
		h.assertTrue(lost(m) == 0f, "it charges first");
		h.runAfterDelay(14, () -> {
			float want = EraThreeArsenal.FLARE_DAMAGE * (ArsenalEntity.sunOn(h.getLevel(), p) ? EraThreeArsenal.FLARE_SUN : 1f);
			h.assertTrue(lost(m) >= want - 0.6f && lost(m) <= want + 3f && m.isOnFire() && m.hasEffect(MobEffects.BLINDNESS), "burst: " + lost(m) + " of " + want);
			end(h, p, m);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "arsenal", timeoutTicks = 60)
	public void theMeteorLandsOnItsTarget(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.STARBOUND);
		Mob m = mob(h, p.position().add(0, 0, 5));
		aim(p, m);
		fire(p, EraThree.STARBOUND, ArmourySpec.W_METEOR);
		h.runAfterDelay(15, () -> {
			h.assertTrue(lost(m) >= EraThreeArsenal.METEOR_DAMAGE_MIN && lost(m) < EraThreeArsenal.METEOR_DAMAGE_MIN + 7, "small this close: " + lost(m));
			h.assertTrue(m.isOnFire(), "burning");
			end(h, p, m);
			h.succeed();
		});
	}

	// ------------------------------------------------------------------ the Legion Command

	@GameTest(template = EMPTY_STRUCTURE, batch = "arsenal", timeoutTicks = 100)
	public void theSwarmShootsEnemiesOnly(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.LEGION);
		Mob m = mob(h, p.position().add(0, 0, 5));
		LivingEntity cow = EntityType.COW.create(h.getLevel());
		cow.moveTo(p.getX() + 1.5, p.getY(), p.getZ() + 1, 0, 0);
		((Mob) cow).setNoAi(true);
		h.getLevel().addFreshEntity(cow);
		fire(p, EraThree.LEGION, ArmourySpec.W_SWARM);
		h.runAfterDelay(52, () -> {
			ArsenalEntity swarm = arsenal(p, ArsenalEntity.SWARM);
			h.assertTrue(swarm != null && swarm.shots() >= 6, "firing");
			h.assertTrue(lost(m) >= EraThreeArsenal.SWARM_DAMAGE * 5 && cow.getHealth() == cow.getMaxHealth(), "at the husk, not the cow: " + lost(m));
			end(h, p, m, cow);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "arsenal", timeoutTicks = 120)
	public void aParkedSuitFliesTheAirstrikeAndRestsNearIt(GameTestHelper h) {
		ServerPlayer p = suited(h, "mark_2");
		Vec3 was = p.position();
		IronManSentryEntity six = park(h, p);
		six.setMode(IronManSentryEntity.REGULAR);
		Vec3 post = was.add(2.5, 0, 0);
		six.moveTo(post.x, post.y, post.z, 0f, 0f);
		p.teleportTo(was.x, was.y, was.z);
		wear(p, EraThree.LEGION);
		Mob m = mob(h, p.position().add(0, 0, 5));
		aim(p, m);
		fire(p, EraThree.LEGION, ArmourySpec.W_AIRSTRIKE);
		ArsenalEntity strike = arsenal(p, ArsenalEntity.STRIKE);
		h.assertTrue(strike != null && strike.count() == 1 && six.striking() && six.busy(), "the Mk VI takes the run");
		h.runAfterDelay(EraThreeArsenal.STRIKE_WARN_TICKS + EraThreeArsenal.STRIKE_RUN_TICKS + 2, () -> {
			h.assertTrue(near(lost(m), EraThreeArsenal.STRIKE_DAMAGE * EraThreeArsenal.STRIKE_MAX_HITS), "two blasts, no more: " + lost(m));
			h.succeedWhen(() -> {
				h.assertTrue(!six.striking() && !six.busy() && !six.noPhysics && !six.isNoGravity() && six.position().distanceTo(post) < 40, "down again near the end of its run: " + six.position().subtract(post));
				end(h, p, m, six);
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "arsenal", timeoutTicks = 100)
	public void withNoSuitOutTwoDronesStrike(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.LEGION);
		Mob m = mob(h, p.position().add(0, 0, 5));
		aim(p, m);
		fire(p, EraThree.LEGION, ArmourySpec.W_AIRSTRIKE);
		ArsenalEntity strike = arsenal(p, ArsenalEntity.STRIKE);
		h.assertTrue(strike != null && strike.count() == 0, "drones");
		h.runAfterDelay(EraThreeArsenal.STRIKE_WARN_TICKS + EraThreeArsenal.STRIKE_RUN_TICKS + 2, () -> {
			h.assertTrue(strike.shots() == EraThreeArsenal.STRIKE_SHOTS && lost(m) > 10f && m.getHealth() < HP, "eight blasts: " + strike.shots() + ", " + lost(m));
			end(h, p, m);
			h.succeed();
		});
	}
}
