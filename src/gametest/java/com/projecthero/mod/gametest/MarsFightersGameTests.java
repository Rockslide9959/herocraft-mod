package com.projecthero.mod.gametest;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import com.projecthero.mod.space.mars.api.TrialArena;
import com.projecthero.mod.space.mars.api.TrialHazards;
import com.projecthero.mod.space.mars.api.TrialMatch;
import com.projecthero.mod.space.mars.api.TrialMatches;
import com.projecthero.mod.space.mars.api.TrialRewards;
import com.projecthero.mod.space.mars.fighters.FighterPart;
import com.projecthero.mod.space.mars.fighters.GiantFighter;
import com.projecthero.mod.space.mars.fighters.GladiatorGear;
import com.projecthero.mod.space.mars.fighters.KharakEntity;
import com.projecthero.mod.space.mars.fighters.MarsFighters;
import com.projecthero.mod.space.mars.fighters.TwinEntity;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** v0.18.2 Mars: the Trials' fighters. The matches run in a stand-in arena the size of the test's floor; every mob here has no AI. */
public class MarsFightersGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = h.absoluteVec(new Vec3(4, 2, 4));
		p.moveTo(at.x, at.y, at.z, 0, 0);
		try { // a fresh mock player is spawn-protected
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	private static <T extends GiantFighter> T giant(GameTestHelper h, EntityType<T> type) {
		T e = type.create(h.getLevel());
		Vec3 at = h.absoluteVec(new Vec3(4, 2, 4));
		e.moveTo(at.x, at.y, at.z, 0, 0);
		e.setNoAi(true);
		h.getLevel().addFreshEntity(e);
		return e;
	}

	/** An arena that only keeps what a match spawns. */
	private static TrialArena arena(GameTestHelper h, List<ServerPlayer> team, List<Entity> all) {
		Vec3 mid = h.absoluteVec(new Vec3(4, 2, 4));
		Object hazards = Proxy.newProxyInstance(TrialHazards.class.getClassLoader(), new Class<?>[] { TrialHazards.class }, (o, m, a) -> nothing(m.getReturnType()));
		return (TrialArena) Proxy.newProxyInstance(TrialArena.class.getClassLoader(), new Class<?>[] { TrialArena.class }, (o, m, a) -> switch (m.getName()) {
			case "level" -> h.getLevel();
			case "random" -> h.getLevel().random;
			case "centre" -> BlockPos.containing(mid);
			case "floorRadius", "airHeight" -> 60;
			case "fighters", "standing" -> team;
			case "teamSize", "ease", "bossHealth", "damage" -> m.getReturnType() == int.class ? (Object) Math.max(1, team.size()) : (Object) 1.0;
			case "count" -> a[0];
			case "gates" -> 8;
			case "gate" -> mid;
			case "hazards" -> hazards;
			case "spawn", "spawnBoss" -> {
				Entity e = (Entity) a[0];
				e.moveTo(mid.x, mid.y, mid.z, 0, 0);
				if (e instanceof Mob q) {
					q.setNoAi(true);
				}
				h.getLevel().addFreshEntity(e);
				all.add(e);
				yield e;
			}
			case "track" -> all.add((Entity) a[0]);
			case "enemies" -> all.stream().filter(Entity::isAlive).toList();
			default -> nothing(m.getReturnType());
		});
	}

	private static Object nothing(Class<?> t) {
		return t == boolean.class ? (Object) false : t == int.class ? (Object) 0 : t == float.class ? (Object) 0f : t == double.class ? (Object) 0.0 : t == List.class ? List.of() : null;
	}

	/** A swing from two and a half blocks off lands wherever it meets the body, in every clip. */
	private static void sweep(GameTestHelper h, GiantFighter e, double most) {
		int clip = 0;
		for (String name : e.clips()) {
			for (int k = 0; k < 2; k++) {
				float yaw = (clip * 2 + k) * 37f % 360;
				e.setYRot(yaw);
				e.yBodyRot = yaw;
				e.hold(h.getLevel(), name, k == 0 ? 0.3f : 0.7f);
				List<AABB> boxes = e.parts().stream().map(Entity::getBoundingBox).toList();
				List<Vec3> all = e.skin().values().stream().flatMap(List::stream).toList();
				for (Map.Entry<String, List<Vec3>> bone : e.skin().entrySet()) {
					for (int i = clip % 5; i < bone.getValue().size(); i += 5) {
						Vec3 p = bone.getValue().get(i), in = e.position().subtract(p).multiply(1, 0, 1).normalize();
						for (Vec3 dir : new Vec3[] { in, new Vec3(0, -1, 0) }) {
							Vec3 eye = p.subtract(dir.scale(2.5)), reach = p.add(dir.scale(0.5));
							h.assertTrue(boxes.stream().anyMatch(b -> b.contains(eye) || b.clip(eye, reach).isPresent()), "a gap at the " + bone.getKey() + " in " + name + " at yaw " + yaw);
						}
					}
				}
				for (AABB b : boxes) {
					for (Direction d : Direction.values()) {
						Vec3 side = b.getCenter().add(d.getStepX() * b.getXsize() / 2, d.getStepY() * b.getYsize() / 2, d.getStepZ() * b.getZsize() / 2);
						double air = Math.sqrt(all.stream().mapToDouble(side::distanceToSqr).min().orElse(0));
						h.assertTrue(air < most, "a box sticks " + air + " blocks out of it in " + name + " at yaw " + yaw);
					}
				}
			}
			clip++;
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void kharakIsWhereHeLooks(GameTestHelper h) {
		KharakEntity e = giant(h, MarsFighters.KHARAK);
		sweep(h, e, 1.8);
		e.discard();
		h.assertTrue(e.parts().isEmpty(), "his boxes go with him");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void gorehornIsWhereItLooks(GameTestHelper h) {
		GiantFighter e = giant(h, MarsFighters.GOREHORN);
		sweep(h, e, 2.4);
		e.discard();
		h.succeed();
	}

	/** Nothing skips a phase: the biggest hits, and health written straight into him, stop at the next weapon. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void kharakCantBeSkipped(GameTestHelper h) {
		KharakEntity e = giant(h, MarsFighters.KHARAK);
		ServerPlayer p = mock(h);
		e.hurt(e.damageSources().playerAttack(p), 1_000_000);
		float share = e.getHealth() / e.getMaxHealth();
		h.assertTrue(e.isAlive() && share > 0.85f && share < 1, "a huge hit stops at the first weapon, not " + share);
		e.setHealth(1);
		h.assertTrue(e.getHealth() / e.getMaxHealth() > 0.75f, "so does health set by a power");
		e.hurt(e.damageSources().genericKill(), Float.MAX_VALUE);
		h.assertTrue(!e.isAlive() || e.isRemoved(), "/kill still works");
		e.discard();
		p.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void oneBlastIsOneHit(GameTestHelper h) {
		KharakEntity e = giant(h, MarsFighters.KHARAK);
		e.hold(h.getLevel(), e.clips().iterator().next(), 0);
		ServerPlayer a = mock(h), b = mock(h);
		float full = e.getHealth();
		e.hurt(e.damageSources().playerAttack(a), 20);
		float one = full - e.getHealth(), before = e.getHealth();
		h.assertTrue(one > 1, "a hit hurts: " + one);
		for (FighterPart q : e.parts()) {
			q.invulnerableTime = 0;
			q.hurt(e.damageSources().playerAttack(b), 20);
		}
		h.assertTrue(before - e.getHealth() <= 20 * 1.5f, "one blast is one hit at most half as strong again, not " + (before - e.getHealth()));
		e.discard();
		a.discard();
		b.discard();
		h.succeed();
	}

	/** One Twin down alone gets up after ten seconds; both down within it ends the match. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theTwinsFallTogetherOrNotAtAll(GameTestHelper h) {
		List<Entity> all = new ArrayList<>();
		TrialArena arena = arena(h, List.of(), all);
		TrialMatch m = TrialMatches.create(9);
		AtomicInteger time = new AtomicInteger();
		m.start(arena);
		while (all.size() < 2 && time.get() < 60) {
			m.tick(arena, time.incrementAndGet());
		}
		TwinEntity a = (TwinEntity) all.get(0), b = (TwinEntity) all.get(1);
		a.hurt(a.damageSources().mobAttack(b), 100000);
		h.assertTrue(a.isAlive() && !m.finished(arena), "it kneels");
		int up = 0;
		while (a.getHealth() <= 1 && up < 400) {
			m.tick(arena, time.incrementAndGet());
			up++;
		}
		h.assertTrue(up >= 199 && up <= 202, "up again after 10 s, not " + up + " ticks");
		a.invulnerableTime = 0;
		a.hurt(a.damageSources().mobAttack(b), 100000);
		for (int i = 0; i < 150; i++) {
			m.tick(arena, time.incrementAndGet());
		}
		b.hurt(b.damageSources().mobAttack(a), 100000);
		for (int i = 0; i < 3; i++) {
			m.tick(arena, time.incrementAndGet());
		}
		h.assertTrue(!a.isAlive() && !b.isAlive() && m.finished(arena), "both within 10 s is a win");
		m.cleanup(arena, true);
		all.forEach(Entity::discard);
		h.succeed();
	}

	/** Every match starts, and leaves nothing of its own behind when it is cut short. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void everyMatchCleansUp(GameTestHelper h) {
		for (int n = 1; n <= TrialMatches.COUNT; n++) {
			List<Entity> all = new ArrayList<>();
			TrialArena arena = arena(h, List.of(), all);
			TrialMatch m = TrialMatches.create(n);
			h.assertTrue(m != null, "match " + n + " is there");
			m.start(arena);
			for (int t = 1; t < 200; t++) {
				m.tick(arena, t);
			}
			h.assertTrue(!all.isEmpty(), "match " + n + " sends somebody");
			h.assertTrue(!m.finished(arena), "match " + n + " isn't won by itself");
			m.cleanup(arena, false);
			for (Entity e : all) {
				// a dead one (a Cinderguard burnt up in the lava) takes itself away after its fall
				h.assertTrue(!(e instanceof LivingEntity l) || e.isRemoved() || l.isDeadOrDying(), "match " + n + " leaves " + e);
				e.discard();
			}
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void championsGetTheirPrize(GameTestHelper h) {
		ServerPlayer p = mock(h);
		List<ItemStack> first = TrialRewards.roll(p, true, false);
		h.assertTrue(first.stream().anyMatch(s -> s.is(GladiatorGear.CHESTPLATE)) && first.size() >= 5, "armour and a weapon: " + first);
		h.assertTrue(p.getDisplayName().getString().contains("Champion") || p.getDisplayName().getString().contains("ares_champion"), "the title: " + p.getDisplayName().getString());
		ServerPlayer q = mock(h);
		for (ItemStack s : first) {
			q.getInventory().add(s.copy());
		}
		ItemStack weapon = first.get(4);
		for (int i = 0; i < 12; i++) {
			h.assertTrue(TrialRewards.roll(q, false, false).stream().noneMatch(s -> s.is(weapon.getItem())), "the next win brings another weapon");
		}
		p.discard();
		q.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theArmourBuildsGloryAndHasASecondWind(GameTestHelper h) {
		ServerPlayer p = mock(h);
		Mob pig = h.spawn(EntityType.COW, new BlockPos(5, 2, 4));
		pig.setNoAi(true);
		p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(GladiatorGear.HELMET));
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(GladiatorGear.CHESTPLATE));
		p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(GladiatorGear.LEGGINGS));
		pig.hurt(p.damageSources().playerAttack(p), 0.1f);
		h.assertTrue(!p.hasEffect(GladiatorGear.GLORY), "three pieces do nothing");
		p.setItemSlot(EquipmentSlot.FEET, new ItemStack(GladiatorGear.BOOTS));
		for (int i = 0; i < 14; i++) {
			pig.invulnerableTime = 0;
			pig.hurt(p.damageSources().playerAttack(p), 0.1f);
		}
		h.assertTrue(p.hasEffect(GladiatorGear.GLORY) && p.getEffect(GladiatorGear.GLORY).getAmplifier() == GladiatorGear.MAX_GLORY - 1, "ten times at most");
		p.setHealth(4);
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().magic(), 1);
		h.assertTrue(p.getHealth() > 12, "a second wind: " + p.getHealth());
		p.setHealth(4);
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().magic(), 1);
		h.assertTrue(p.getHealth() < 4, "not twice: " + p.getHealth());
		pig.discard();
		p.discard();
		h.succeed();
	}
}
