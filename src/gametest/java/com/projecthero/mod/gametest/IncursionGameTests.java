package com.projecthero.mod.gametest;

import com.projecthero.mod.incursion.GateTimes;
import com.projecthero.mod.incursion.Incursion;
import com.projecthero.mod.incursion.IncursionConfig;
import com.projecthero.mod.incursion.IncursionItems;
import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.entity.HeliodorEntity;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 The Incursion, part 1: the machine, the countdown's numbers and saving, the scene's times, Heliodor and her shard. */
public class IncursionGameTests implements FabricGameTest {
	private static HeliodorEntity witch(GameTestHelper h) {
		HeliodorEntity e = IncursionItems.HELIODOR.create(h.getLevel());
		Vec3 at = h.absoluteVec(new Vec3(4.5, 2, 4.5));
		e.setHome(at, 0);
		e.setNoAi(true);
		h.getLevel().addFreshEntity(e);
		return e;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void recipeAndDrops(GameTestHelper h) {
		h.assertTrue(h.getLevel().getRecipeManager().byKey(BuiltInRegistries.ITEM.getKey(IncursionItems.GATE_ITEM)).isPresent(), "the Multiverse Gate can be crafted");
		h.assertTrue(!IncursionItems.SHARD.getDescription().getString().isEmpty(), "the shard has a name");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theGateNeedsRoom(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
		level.setBlock(at, IncursionItems.GATE.defaultBlockState(), 3);
		boolean ran = IncursionState.get(level.getServer()).running();
		if (!ran) {
			h.assertTrue(Incursion.refusal(level, at, Direction.NORTH, false) != null, "eight blocks between walls are not enough");
		}
		h.assertTrue(IncursionState.get(level.getServer()).running() == ran, "asking starts nothing");
		level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theCountdownIsSaved(GameTestHelper h) {
		IncursionState a = new IncursionState();
		a.phase = IncursionState.Phase.COUNTDOWN;
		a.gate = new BlockPos(3, 70, -9);
		a.facing = Direction.WEST;
		a.total = IncursionConfig.get().countdownTicks();
		a.remaining = a.total - Incursion.DAY - 1;
		a.witchBeaten = true;
		h.assertTrue(a.total == IncursionConfig.get().countdownDays * 24000, "days are 24000 ticks");
		h.assertTrue(a.day() == 2, "one day and a tick in: day 2, not " + a.day());
		IncursionState b = IncursionState.load(a.save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
		h.assertTrue(b.phase == a.phase && b.remaining == a.remaining && b.total == a.total && b.gate.equals(a.gate) && b.facing == a.facing && b.witchBeaten, "everything comes back after a restart");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void bothScenesRunForwards(GameTestHelper h) {
		for (GateTimes.Reel r : new GateTimes.Reel[] { GateTimes.FULL, GateTimes.SHORT }) {
			float last = 0;
			for (int t = 0; t <= r.length; t++) {
				h.assertTrue(r.at(t) >= last, r.id + " goes back at tick " + t);
				last = r.at(t);
			}
			h.assertTrue(Math.abs(last - GateTimes.END) < 0.1, r.id + " ends at " + last);
			h.assertTrue(GateTimes.lift(GateTimes.HOLD + 1.5f) > 0.4 && GateTimes.lift(GateTimes.END) == 0, "the held are let go");
		}
		h.assertTrue(GateTimes.SHORT.length < GateTimes.FULL.length / 1.5, "the short one is short");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void oneBlowNeverKillsHeliodor(GameTestHelper h) {
		HeliodorEntity e = witch(h);
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		float before = e.getHealth();
		e.hurt(h.getLevel().damageSources().playerAttack(p), 1.0e6f);
		h.assertTrue(e.isAlive() && before - e.getHealth() <= e.most() + 0.01f && e.getHealth() < before, "a blow takes at most " + e.most() + ", took " + (before - e.getHealth()));
		h.assertTrue(!e.getType().canSerialize(), "she is never written to disk");
		e.discard();
		p.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sheHidesBehindFaces(GameTestHelper h) {
		HeliodorEntity e = witch(h);
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.moveTo(e.getX(), e.getY(), e.getZ() - 1.5);
		e.begin(h.getLevel(), HeliodorEntity.FACE, p);
		h.assertTrue(!e.wears().isEmpty() && !e.copy(), "she wears a face");
		long copies = h.getLevel().getEntitiesOfClass(HeliodorEntity.class, e.getBoundingBox().inflate(16)).stream().filter(HeliodorEntity::copy).count();
		h.assertTrue(copies == 3, "three copies, not " + copies);
		e.hurt(h.getLevel().damageSources().playerAttack(p), 5);
		h.assertTrue(e.wears().isEmpty() && e.action() == HeliodorEntity.STUN, "found: her own face again, and stunned");
		copies = h.getLevel().getEntitiesOfClass(HeliodorEntity.class, e.getBoundingBox().inflate(16)).stream().filter(HeliodorEntity::copy).count();
		h.assertTrue(copies == 0, "the copies are gone");
		e.discard();
		p.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theShardLeadsNowhereYet(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		ItemStack s = new ItemStack(IncursionItems.SHARD);
		p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, s);
		Vec3 before = p.position();
		s.use(h.getLevel(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
		h.assertTrue(p.level() == h.getLevel() && p.position().equals(before), "it takes nobody anywhere");
		h.assertTrue(p.getMainHandItem().is(IncursionItems.SHARD) && p.getMainHandItem().getCount() == 1, "and it is kept");
		p.discard();
		h.succeed();
	}

	/** Nothing the event puts in the world may stay behind by itself. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void nothingIsSaved(GameTestHelper h) {
		for (var t : new net.minecraft.world.entity.EntityType<?>[] { IncursionItems.HELIODOR, IncursionItems.BOLT }) {
			Entity e = t.create(h.getLevel());
			h.assertTrue(!t.canSerialize() && e != null, t + " is not saved");
		}
		h.succeed();
	}
}
