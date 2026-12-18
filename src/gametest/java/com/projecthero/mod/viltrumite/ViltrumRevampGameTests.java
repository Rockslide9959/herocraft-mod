package com.projecthero.mod.viltrumite;

import java.util.UUID;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.8: the Viltrumite revamp. Powerless players deal a quarter, a clash staggers, Shield Pylons shield the core, pushback shrinks
 * territory, every boss signature move starts and ends, a drag never leaves anyone inside blocks, and scene numbers survive negative
 * heights. Assertions are on step sizes and ratios, never on elapsed totals.
 */
public class ViltrumRevampGameTests implements FabricGameTest {

	private static ViltrumiteEntity viltrumite(GameTestHelper helper, Vec3 rel, boolean ai) {
		helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		ViltrumiteEntity v = ViltrumiteMod.VILTRUMITE.create(helper.getLevel());
		v.moveTo(helper.absoluteVec(rel), 0f, 0f);
		v.setNoAi(!ai);
		v.setPersistenceRequired();
		helper.getLevel().addFreshEntity(v);
		return v;
	}

	private static Husk dummy(GameTestHelper helper, Vec3 rel) {
		Husk h = EntityType.HUSK.create(helper.getLevel());
		h.moveTo(helper.absoluteVec(rel), 0f, 0f);
		h.setNoAi(true);
		h.setInvulnerable(true);
		h.setPersistenceRequired();
		helper.getLevel().addFreshEntity(h);
		return h;
	}

	private static void bare(ViltrumiteEntity v) {
		v.getAttribute(Attributes.ARMOR).setBaseValue(0);
		v.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
	}

	private static float hit(ViltrumiteEntity v, net.minecraft.world.damagesource.DamageSource src, float amount) {
		v.invulnerableTime = 0;
		v.setHealth(v.getMaxHealth());
		float before = v.getHealth();
		v.hurt(src, amount);
		return before - v.getHealth();
	}

	// ---------------------------------------------------------------- powerless and the clash

	@GameTest(template = EMPTY_STRUCTURE)
	public void powerlessPlayersDealAQuarter(GameTestHelper helper) {
		ViltrumiteEntity v = viltrumite(helper, new Vec3(4.5, 2, 4.5), false);
		bare(v);
		Husk h = dummy(helper, new Vec3(2.5, 2, 2.5));
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		helper.assertTrue(!ViltrumiteEntity.powered(p), "a fresh player has no power");
		float mob = hit(v, helper.getLevel().damageSources().mobAttack(h), 20f);
		float player = hit(v, helper.getLevel().damageSources().playerAttack(p), 20f);
		helper.assertTrue(mob > 0 && Math.abs(player / mob - ViltrumiteEntity.POWERLESS_DAMAGE) < 0.01f,
				"a powerless player's blow is worth a quarter, got " + player + " vs " + mob);
		v.discard();
		h.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aClashStaggersAndStaggeredTakesMore(GameTestHelper helper) {
		ViltrumiteEntity v = viltrumite(helper, new Vec3(4.5, 2, 4.5), false);
		bare(v);
		Husk h = dummy(helper, new Vec3(2.5, 2, 2.5));
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setPos(helper.absoluteVec(new Vec3(2.5, 2, 4.5)));
		float plain = hit(v, helper.getLevel().damageSources().mobAttack(h), 10f);
		v.clashForTest(p);
		helper.assertTrue(v.staggered(), "a clash staggers it");
		helper.assertTrue(v.getDeltaMovement().horizontalDistance() > 0.5 && p.getDeltaMovement().horizontalDistance() > 0.5,
				"and both fly apart");
		float reeling = hit(v, helper.getLevel().damageSources().mobAttack(h), 10f);
		helper.assertTrue(Math.abs(reeling / plain - ViltrumiteEntity.STAGGER_DAMAGE) < 0.01f,
				"staggered it takes " + ViltrumiteEntity.STAGGER_DAMAGE + "x, got " + reeling + " vs " + plain);
		v.discard();
		h.discard();
		helper.succeed();
	}

	// ---------------------------------------------------------------- drag

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void aDragNeverEndsInsideBlocks(GameTestHelper helper) {
		ViltrumiteEntity v = viltrumite(helper, new Vec3(4.5, 2, 4.5), true);
		Husk h = dummy(helper, new Vec3(5.5, 2, 4.5));
		v.setTarget(h);
		v.dragForTest(h);
		boolean[] inWall = { false };
		for (int i = 1; i <= 80; i++) {
			helper.runAfterDelay(i, () -> {
				ServerLevel l = helper.getLevel();
				if (!l.noCollision(h, h.getBoundingBox().deflate(0.05))) {
					inWall[0] = true;
				}
			});
		}
		helper.runAfterDelay(81, () -> {
			helper.assertTrue(!inWall[0], "the dragged mob was never left inside a block");
			v.discard();
			h.discard();
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- boss signatures

	private static void signaturesOf(GameTestHelper helper, ViltrumKind k) {
		helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		int[] moves = ViltrumiteBossEntity.signatures(k);
		helper.assertTrue(moves.length > 0, k + " has signature moves");
		ViltrumiteBossEntity b = ViltrumiteMod.boss(k).create(helper.getLevel());
		b.moveTo(helper.absoluteVec(new Vec3(4.5, 2, 4.5)), 0f, 0f);
		b.setPersistenceRequired();
		helper.getLevel().addFreshEntity(b);
		Husk h = dummy(helper, new Vec3(2.5, 2, 2.5));
		b.setTarget(h);
		int[] idx = { 0 };
		int[] started = { 0 };
		int[] waited = { 0 };
		int[] ended = { 0 };
		boolean[] begun = { false };
		helper.onEachTick(() -> {
			if (idx[0] >= moves.length) {
				return;
			}
			b.setHealth(b.getMaxHealth());
			if (b.getTarget() != h) {
				b.setTarget(h);
			}
			if (!begun[0]) {
				b.specialForTest(moves[idx[0]]);
				if (b.specialNow() == moves[idx[0]]) {
					started[0]++;
				}
				begun[0] = true;
				waited[0] = 0;
				return;
			}
			waited[0]++;
			if (b.specialNow() == 0) {
				ended[0]++;
				idx[0]++;
				begun[0] = false;
			} else if (waited[0] > 400) {
				idx[0]++; // counted as not ending
				begun[0] = false;
			}
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(idx[0] >= moves.length, "still running " + k + " move " + idx[0]);
			helper.assertTrue(started[0] == moves.length, k + ": every signature starts, " + started[0] + "/" + moves.length);
			helper.assertTrue(ended[0] == moves.length, k + ": every signature ends within 20 s, " + ended[0] + "/" + moves.length);
			b.discard();
			h.discard();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1800)
	public void anissaSignaturesStartAndEnd(GameTestHelper helper) {
		signaturesOf(helper, ViltrumKind.ANISSA);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1800)
	public void lucanSignaturesStartAndEnd(GameTestHelper helper) {
		signaturesOf(helper, ViltrumKind.LUCAN);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1800)
	public void kreggSignaturesStartAndEnd(GameTestHelper helper) {
		signaturesOf(helper, ViltrumKind.KREGG);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2200)
	public void thulaSignaturesStartAndEnd(GameTestHelper helper) {
		signaturesOf(helper, ViltrumKind.THULA);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2200)
	public void conquestSignaturesStartAndEnd(GameTestHelper helper) {
		signaturesOf(helper, ViltrumKind.CONQUEST);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2200)
	public void thraggSignaturesStartAndEnd(GameTestHelper helper) {
		signaturesOf(helper, ViltrumKind.THRAGG);
	}

	// ---------------------------------------------------------------- outposts

	@GameTest(template = EMPTY_STRUCTURE)
	public void pushbackShrinksTerritoryButNeverBelowTheStart(GameTestHelper helper) {
		ViltrumState.Outpost o = new ViltrumState.Outpost();
		o.id = UUID.randomUUID();
		o.core = helper.absolutePos(new BlockPos(4, 2, 4));
		o.landedDay = 0;
		int day3 = ViltrumOutposts.radius(o, 3.5);
		int day4 = ViltrumOutposts.radius(o, 4.5);
		helper.assertTrue(day4 - day3 == ViltrumOutposts.GROW_PER_DAY, "grows a step a day, got " + (day4 - day3));
		o.pushback += ViltrumOutposts.KILL_PUSHBACK;
		helper.assertTrue(day4 - ViltrumOutposts.radius(o, 4.5) == ViltrumOutposts.KILL_PUSHBACK, "a kill pushes it back a step");
		o.pushback += ViltrumOutposts.PYLON_PUSHBACK;
		helper.assertTrue(day4 - ViltrumOutposts.radius(o, 4.5) == ViltrumOutposts.KILL_PUSHBACK + ViltrumOutposts.PYLON_PUSHBACK,
				"a pylon pushes it back a bigger step");
		o.pushback = 10_000;
		helper.assertTrue(ViltrumOutposts.radius(o, 4.5) == ViltrumOutposts.BASE_RADIUS, "never below where it started");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "viltrum_pylons")
	public void pylonsShieldTheCore(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ViltrumState st = ViltrumState.get(level);
		ViltrumState.Outpost o = new ViltrumState.Outpost();
		o.id = UUID.randomUUID();
		o.core = helper.absolutePos(new BlockPos(4, 2, 4));
		o.fortified = false;
		st.outposts.add(o);
		try {
			for (int i = 0; i < 20 && !ViltrumOutposts.built(o); i++) {
				ViltrumOutposts.buildSome(level, o, 1000);
			}
			int planned = ViltrumOutposts.pylonsPlanned(o);
			helper.assertTrue(planned == 4, "a plain outpost has 4 pylons, got " + planned);
			int placed = 0;
			for (ViltrumOutposts.Planned pl : ViltrumOutposts.plan(o.core, false)) {
				if (pl.block() == ViltrumiteMod.PYLON && o.placed.contains(pl.pos().asLong())) {
					placed++;
				}
			}
			helper.assertTrue(placed > 0 && ViltrumOutposts.pylonsLeft(level, o) == placed, "every pylon it placed is standing, " + placed);
			ServerPlayer p = helper.makeMockServerPlayerInLevel();
			helper.assertTrue(!ViltrumInvasion.mayBreakCore(level, o.core, p), "the core is shielded while a pylon stands");
			int shrink = 0;
			for (ViltrumOutposts.Planned pl : ViltrumOutposts.plan(o.core, false)) {
				if (pl.block() == ViltrumiteMod.PYLON && o.placed.contains(pl.pos().asLong())) {
					int before = o.pushback;
					level.removeBlock(pl.pos(), false);
					ViltrumInvasion.onPylonBroken(level, pl.pos(), p);
					shrink = o.pushback - before;
				}
			}
			helper.assertTrue(shrink == ViltrumOutposts.PYLON_PUSHBACK, "each pylon pushes the border back, got " + shrink);
			helper.assertTrue(ViltrumOutposts.pylonsLeft(level, o) == 0, "no pylons left");
			helper.assertTrue(ViltrumInvasion.mayBreakCore(level, o.core, p), "the core can be broken now");
			for (int i = 0; i < 20 && !ViltrumOutposts.collapseSome(level, o, 1000); i++) {
			}
		} finally {
			st.outposts.remove(o);
			st.setDirty();
		}
		helper.succeed();
	}

	// ---------------------------------------------------------------- scenes

	@GameTest(template = EMPTY_STRUCTURE)
	public void sceneNumbersSurviveNegativeHeights(GameTestHelper helper) {
		double[][] cases = { { 12, 40 }, { 30, -8 }, { 0, -50 }, { 99, 49 }, { 5.5, 0 } };
		for (double[] c : cases) {
			float packed = ViltrumScenes.pack(c[0], c[1]);
			helper.assertTrue(Math.abs(ViltrumScenes.forward(packed) - c[0]) < 0.11, "forward " + c[0] + " came back " + ViltrumScenes.forward(packed));
			helper.assertTrue(Math.abs(ViltrumScenes.up(packed) - c[1]) < 0.11, "up " + c[1] + " came back " + ViltrumScenes.up(packed));
		}
		helper.succeed();
	}
}
