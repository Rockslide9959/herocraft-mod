package com.projecthero.mod.viltrumite;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user): Viltrumites fight at your height, wear no armour, and have their new numbers (also the ones in older saves). The fights are
 * stepped by hand on a stone field of their own, far from every other test's players.
 */
public class ViltrumiteHeightGameTests implements FabricGameTest {
	private static final int HALF = 32, TOP = 200;

	/** A stone field in its own corner of the world; the middle of its top. */
	private static Vec3 field(GameTestHelper helper, int n) {
		ServerLevel l = helper.getLevel();
		l.getServer().setDifficulty(Difficulty.NORMAL, true);
		BlockPos c = new BlockPos(6000 + n * 400, TOP, 6000);
		for (BlockPos p : BlockPos.betweenClosed(c.offset(-HALF, -1, -HALF), c.offset(HALF, -1, HALF))) {
			l.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
		return Vec3.atBottomCenterOf(c);
	}

	private static void fill(GameTestHelper helper, Vec3 mid, int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
		BlockPos c = BlockPos.containing(mid);
		for (BlockPos p : BlockPos.betweenClosed(c.offset(x0, y0, z0), c.offset(x1, y1, z1))) {
			helper.getLevel().setBlock(p, b.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			helper.getLevel().getPathTypeCache().invalidate(p); // the game does this itself where chunks tick; these don't
		}
	}

	private static ViltrumiteEntity make(GameTestHelper helper, ViltrumKind k, Vec3 at) {
		ViltrumiteEntity v = k == ViltrumKind.REGULAR ? ViltrumiteMod.VILTRUMITE.create(helper.getLevel()) : ViltrumiteMod.boss(k).create(helper.getLevel());
		v.moveTo(at.x, at.y, at.z, 0, 0);
		return v;
	}

	/** Someone standing there: can't be hurt, falls back to the ground after a throw. */
	private static Husk target(GameTestHelper helper, Vec3 at) {
		Husk h = EntityType.HUSK.create(helper.getLevel());
		h.moveTo(at.x, at.y, at.z, 0, 0);
		h.setNoAi(true);
		h.setInvulnerable(true);
		h.setOnGround(true);
		return h;
	}

	private interface Look {
		void at(int tick);
	}

	private static void run(ViltrumiteEntity v, Husk h, Vec3 stand, boolean flying, int ticks, Look look) {
		for (int i = 0; i < ticks; i++) {
			v.setTarget(h);
			v.setOldPosAndRot();
			v.tickCount++;
			ViltrumiteEntity.lastWide = -1000; // the game time stands still here
			v.tick();
			if (i % ViltrumiteEntity.GRAB_REST == 0) {
				ViltrumiteEntity.forgetGrabForTest(h); // so does the server's clock: the 4 s without a grab would never end
			}
			if (v.grabbedForTest() != h) {
				// back to where they stood, falling like anyone
				double y = Math.max(stand.y, h.getY() - 0.6);
				h.setPos(stand.x, y, stand.z);
				h.setOnGround(!flying && y == stand.y);
			}
			look.at(i);
		}
	}

	/** Share of a long fight each kind spends within a block of the height of someone on the ground, and in reach. Prints them all. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void theyFightAtYourHeight(GameTestHelper helper) {
		Vec3 mid = field(helper, 0);
		for (ViltrumKind k : ViltrumKind.values()) {
			for (float health : k == ViltrumKind.THRAGG || k == ViltrumKind.CONQUEST ? new float[] { 0.9f, 0.3f } : new float[] { 0.9f }) {
				ViltrumiteEntity v = make(helper, k, mid.add(0, 6, 10));
				Husk h = target(helper, mid);
				int[] n = new int[4];
				run(v, h, mid, false, 6000, i -> {
					v.setHealth(v.getMaxHealth() * health);
					if (i < 80) {
						return;
					}
					n[0]++;
					n[1] += Math.abs(v.getY() - h.getY()) <= 1 ? 1 : 0;
					n[2] += v.distanceTo(h) <= 3.5 ? 1 : 0;
					n[3] += helper.getLevel().noCollision(v, v.getBoundingBox().deflate(0.05)) ? 0 : 1;
				});
				double level = n[1] / (double) n[0], reach = n[2] / (double) n[0];
				ProjectHeroMod.LOGGER.info("[viltrum height] {} at {}: at your height {}%, within 3.5 {}%", k, health, Math.round(level * 100), Math.round(reach * 100));
				double want = k == ViltrumKind.THULA ? 0.6 : 0.7;
				helper.assertTrue(level >= want, k + " is at your height for " + level + " of the fight, wanted " + want);
				helper.assertTrue(reach >= 0.5, k + " is in reach for only " + reach + " of the fight");
				helper.assertTrue(n[3] == 0, k + " was inside blocks for " + n[3] + " ticks");
				v.discard();
				h.discard();
			}
		}
		helper.succeed();
	}

	/** It gets to you wherever you stand, and comes up to a flier's height. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void theyReachYouOnRoughGroundAndInTheAir(GameTestHelper helper) {
		Vec3 mid = field(helper, 1);
		reaches(helper, "in the air", mid, mid.add(0, 14, 0), true);
		fill(helper, mid, -6, 0, 4, 6, 4, 4, Blocks.STONE);
		reaches(helper, "behind a wall", mid, mid, false);
		fill(helper, mid, -6, 0, 4, 6, 4, 4, Blocks.AIR);
		for (int i = 0; i < 6; i++) {
			fill(helper, mid, -4, 0, i, 4, 5 - i, i, Blocks.STONE);
		}
		reaches(helper, "at the top of steps", mid, mid.add(0, 6, 0), false);
		fill(helper, mid, -4, 0, 0, 4, 5, 6, Blocks.AIR);
		fill(helper, mid, 0, 0, 0, 0, 3, 0, Blocks.STONE);
		reaches(helper, "on a pillar", mid, mid.add(0, 4, 0), false);
		fill(helper, mid, 0, 0, 0, 0, 3, 0, Blocks.AIR);
		fill(helper, mid, -3, 0, -3, 3, 3, 3, Blocks.STONE);
		fill(helper, mid, -2, 0, -2, 2, 2, 2, Blocks.AIR);
		fill(helper, mid, 0, 0, 3, 0, 1, 3, Blocks.AIR);
		reaches(helper, "in a house with a doorway", mid, mid, false);
		for (int i = 0; i < 4; i++) {
			reaches(helper, "in a house, from its roof " + i, mid, mid, false, mid.add(i - 1.5, 4.2, -i));
		}
		fill(helper, mid, -3, 0, -3, 3, 3, 3, Blocks.AIR);
		fill(helper, mid, -4, -5, -4, 4, -5, 4, Blocks.STONE);
		fill(helper, mid, -2, -4, -2, 2, -1, 2, Blocks.AIR);
		reaches(helper, "in a hole", mid, mid.add(0, -4, 0), false);
		helper.succeed();
	}

	private static void reaches(GameTestHelper helper, String where, Vec3 mid, Vec3 stand, boolean flying) {
		reaches(helper, where, mid, stand, flying, mid.add(0.7, 0.2, 14));
	}

	private static void reaches(GameTestHelper helper, String where, Vec3 mid, Vec3 stand, boolean flying, Vec3 from) {
		ViltrumiteEntity v = make(helper, ViltrumKind.REGULAR, from);
		Husk h = target(helper, stand);
		int[] n = new int[3];
		run(v, h, stand, flying, 1600, i -> {
			n[0] += i > 400 && v.distanceTo(h) <= 3.5 ? 1 : 0;
			n[1] += helper.getLevel().noCollision(v, v.getBoundingBox().deflate(0.05)) ? 0 : 1;
			n[2] += v.getY() < TOP - 4.1 ? 1 : 0;
		});
		ProjectHeroMod.LOGGER.info("[viltrum height] {}: in reach {}% of the time", where, n[0] / 12);
		helper.assertTrue(n[0] > 360, where + ": in reach for only " + n[0] + " of 1200 ticks");
		helper.assertTrue(n[1] == 0 && n[2] == 0, where + ": inside blocks for " + n[1] + " ticks, underground for " + n[2]);
		v.discard();
		h.discard();
	}

	/** After a move from the air it is beside you, on your level, and starts nothing for a second. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void aDiveEndsWithAChanceToHit(GameTestHelper helper) {
		Vec3 mid = field(helper, 2);
		ViltrumiteBossEntity v = (ViltrumiteBossEntity) make(helper, ViltrumKind.THULA, mid.add(0, 0.3, 6));
		Husk h = target(helper, mid);
		v.setTarget(h);
		v.specialForTest(ViltrumiteBossEntity.S_TWINDIVE);
		boolean[] high = { false }, over = { false };
		int[] calm = { 0 };
		run(v, h, mid, false, 200, i -> {
			high[0] |= v.getY() > mid.y + 4;
			if (high[0] && !v.busyForTest() && !over[0]) {
				if (v.opening()) {
					calm[0] += v.distanceTo(h) <= 3.5 && Math.abs(v.getY() - h.getY()) <= 1.2 ? 1 : 0;
				} else {
					over[0] = true;
				}
			}
		});
		helper.assertTrue(high[0], "she dives from above");
		helper.assertTrue(calm[0] >= 15, "then stays in reach without attacking, got " + calm[0] + " ticks");
		v.discard();
		h.discard();
		helper.succeed();
	}

	/** One sent away flies off, also after a reload; one out where nothing moves is simply gone instead of hanging there. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theyReallyLeave(GameTestHelper helper) {
		ViltrumiteEntity near = make(helper, ViltrumKind.THRAGG, helper.absoluteVec(new Vec3(4.5, 2, 4.5)));
		helper.getLevel().addFreshEntity(near);
		near.leave();
		helper.assertTrue(near.leaving() && !near.isRemoved(), "one close by flies off");
		ViltrumiteEntity back = make(helper, ViltrumKind.THRAGG, near.position());
		back.load(near.saveWithoutId(new CompoundTag()));
		helper.assertTrue(back.leaving(), "and still does after a reload");
		ViltrumiteEntity far = make(helper, ViltrumKind.THRAGG, new Vec3(9000.5, 200, 9000.5));
		helper.assertFalse(helper.getLevel().isPositionEntityTicking(far.blockPosition()), "precondition: nothing moves out there");
		far.leave();
		helper.assertTrue(far.isRemoved(), "one far off is gone at once");
		near.discard();
		back.discard();
		helper.succeed();
	}

	/** The named ones heal half a percent a second and only 10 s after the last hit; a soldier 1% after 5 s. One blow takes about 130 at most. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theNamedOnesHealSlowly(GameTestHelper helper) {
		helper.assertTrue(ViltrumKind.THRAGG.health == 2600 && ViltrumKind.CONQUEST.health == 2200, "Thragg has 2600 health, Conquest 2200");
		for (ViltrumKind k : ViltrumKind.values()) {
			if (k == ViltrumKind.THRAGG || k == ViltrumKind.CONQUEST) {
				helper.assertTrue(Math.abs(k.health * k.hitCap - 131) < 1.5, k + ": one blow takes " + k.health * k.hitCap);
			}
			ViltrumiteEntity v = make(helper, k, helper.absoluteVec(new Vec3(4.5, 2, 4.5)));
			v.tickCount = 1000;
			v.setHealth(v.getMaxHealth() * 0.5f);
			v.hurt(helper.getLevel().damageSources().generic(), 1);
			float hurt = v.getHealth();
			int from = v.tickCount, first = -1;
			float second = 0;
			for (int i = 0; i < 300; i++) {
				float before = v.getHealth();
				v.tickCount++;
				v.tick();
				if (v.getHealth() > before) {
					first = first < 0 ? v.tickCount - from : first;
					second = v.getHealth() - before;
				}
			}
			int wait = k.boss() ? 200 : 100;
			helper.assertTrue(hurt < v.getMaxHealth() * 0.5f, "precondition: " + k + " was hurt");
			helper.assertTrue(first >= wait && first < wait + 25, k + " starts healing after " + first + " ticks, wanted " + wait);
			helper.assertTrue(Math.abs(second / v.getMaxHealth() - (k.boss() ? 0.005 : 0.01)) < 0.0002, k + " heals " + second + " a second");
			v.discard();
		}
		helper.succeed();
	}

	/** No armour, today's numbers; and one from an older save gets them too, with its share of health and Thragg's scaling kept. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void noArmourAndTheNewNumbersInOldSavesToo(GameTestHelper helper) {
		helper.assertTrue(ViltrumKind.REGULAR.health == 150 && ViltrumKind.REGULAR.punch == 16, "a soldier has 150 health and hits for 16");
		for (ViltrumKind k : ViltrumKind.values()) {
			ViltrumiteEntity old = make(helper, k, helper.absoluteVec(new Vec3(4.5, 2, 4.5)));
			int fighters = k == ViltrumKind.THRAGG ? 3 : 1;
			if (old instanceof ViltrumiteBossEntity b && fighters > 1) {
				b.scaleForFighters(fighters);
			}
			double max = ViltrumiteBossEntity.healthFor(k, fighters);
			helper.assertTrue(old.getArmorValue() == 0 && old.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 0 && old.getMaxHealth() == (float) max
					&& old.getAttributeValue(Attributes.ATTACK_DAMAGE) == k.punch, k + " has no armour and its own numbers");
			// what a world from before saved
			double oldMax = switch (k) {
				case REGULAR -> 250;
				case CONQUEST -> 2600;
				case THRAGG -> 3200 * (1 + 0.65 * 2);
				default -> max;
			};
			old.getAttribute(Attributes.MAX_HEALTH).setBaseValue(oldMax);
			old.getAttribute(Attributes.ARMOR).setBaseValue(20);
			old.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(10);
			old.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(38);
			old.setHealth((float) (oldMax * 0.4));
			CompoundTag tag = old.saveWithoutId(new CompoundTag());
			if (k.boss()) {
				tag.putInt("Numbers", 2); // the last build before the two were lowered
			} else {
				tag.remove("Numbers");
			}
			ViltrumiteEntity now = make(helper, k, old.position());
			now.load(tag);
			helper.assertTrue(now.getArmorValue() == 0 && now.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 0, k + " from an old save loses its armour");
			helper.assertTrue(now.getAttributeValue(Attributes.ATTACK_DAMAGE) == k.punch, k + " from an old save hits for " + now.getAttributeValue(Attributes.ATTACK_DAMAGE));
			helper.assertTrue(Math.abs(now.getMaxHealth() - max) < 0.01, k + " from an old save has " + now.getMaxHealth() + " max health instead of " + max);
			helper.assertTrue(Math.abs(now.getHealth() / now.getMaxHealth() - 0.4) < 0.001, k + " keeps its share of health: " + now.getHealth());
			// one saved today is left alone (a command may have changed it)
			now.getAttribute(Attributes.MAX_HEALTH).setBaseValue(77);
			ViltrumiteEntity again = make(helper, k, old.position());
			again.load(now.saveWithoutId(new CompoundTag()));
			helper.assertTrue(again.getMaxHealth() == 77, k + ": numbers saved today stay");
			old.discard();
			now.discard();
			again.discard();
		}
		helper.succeed();
	}
}
