package com.projecthero.mod.city.lair;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.projecthero.mod.city.big.LairPlaces;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** v0.18.11 City v2 part 6: the hidden bases of the big Cities. */
public class LairGameTests implements FabricGameTest {
	private static boolean open(LairDesign d, BlockPos p) {
		BlockState s = d.state(p.getX(), p.getY(), p.getZ(), 0);
		return s != null && s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
	}

	/** From the way in one can walk to the boss, the guards' places and the cells, whatever the hall looks like. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void everyHallCanBeWalked(GameTestHelper helper) {
		for (LairKind kind : LairKind.values()) {
			if (kind == LairKind.PENTHOUSE) {
				continue;
			}
			for (int drop : kind.door() ? new int[] {5, 6} : new int[] {12, 13}) {
				for (long seed = 1; seed < 8; seed++) {
					LairDesign d = LairDesign.hall(kind, drop, seed);
					String name = kind + " " + drop + " " + seed;
					helper.assertTrue(d.at("hatch").size() == (kind.door() ? 4 : 8), name + ": way in " + d.at("hatch"));
					Set<BlockPos> seen = new HashSet<>();
					Deque<BlockPos> todo = new ArrayDeque<>(d.at("inside"));
					while (!todo.isEmpty()) {
						BlockPos b = todo.poll();
						if (!seen.add(b)) {
							continue;
						}
						for (Direction dir : Direction.Plane.HORIZONTAL) {
							for (int dy = 1; dy >= -1; dy--) {
								BlockPos c = b.relative(dir).above(dy);
								if (open(d, c) && open(d, c.above()) && !open(d, c.below())) {
									todo.add(c);
								}
							}
						}
					}
					for (String what : new String[] {"boss", "guard", "foot", "middle"}) {
						for (BlockPos p : d.at(what)) {
							helper.assertTrue(seen.contains(p), name + ": no way to the " + what + " at " + p.toShortString());
						}
					}
					for (BlockPos p : d.at("cell_door")) {
						helper.assertTrue(seen.contains(p.west()), name + ": no way to the cell " + p.toShortString());
						helper.assertFalse(seen.contains(p.east()), name + ": the cell stands open");
					}
					helper.assertFalse(seen.contains(d.at("vault").get(0).west()), name + ": the strongroom stands open");
				}
			}
		}
		helper.succeed();
	}

	/** A base is dug, saved, loaded and closed again: every block is as before, what a player left in a chest lies outside, and what a player built stays. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void aBaseLeavesNothingBehind(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos zero = helper.absolutePos(new BlockPos(0, 0, 0)).atY(level.getMaxBuildHeight() - 24);
		int[] flat = {17, 4, 15};
		for (int x = -32; x <= 32; x += 16) {
			for (int z = -32; z <= 32; z += 16) {
				level.getChunk(zero.offset(x, 0, z));
			}
		}
		Map<BlockPos, BlockState> before = new HashMap<>();
		LairPlaces.Site site = new LairPlaces.Site(LairKind.PENTHOUSE, 0, zero, 1, 1, flat, zero.offset(3, 6, 3));
		Lair l = new Lair(1, 7, site, 5, 0);
		for (int x = 0; x < flat[0]; x++) {
			for (int z = 0; z < flat[2]; z++) {
				for (int y = 0; y <= flat[1]; y++) {
					BlockPos w = l.world(new BlockPos(x, y, z));
					BlockState s = y == 0 ? Blocks.OAK_PLANKS.defaultBlockState() : (x * 7 + z * 3 + y) % 11 == 0 ? Blocks.BOOKSHELF.defaultBlockState() : Blocks.AIR.defaultBlockState();
					level.setBlock(w, s, 2);
					before.put(w, s);
				}
			}
		}
		for (int i = 0; i < 20 && !l.dig(level); i++) {
			helper.assertTrue(i < 19, "never done");
		}
		helper.assertTrue(level.getBlockState(l.one("vault")).is(com.projecthero.mod.loot.LootItems.HERO_VAULT), "no vault");
		helper.assertTrue(l.covers(l.one("boss")) && l.inside(l.one("boss").getCenter()) && !l.covers(l.world(new BlockPos(-1, 1, 3))), "its bounds are off");
		BlockPos chest = l.world(new BlockPos(8, 1, 8));
		level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
		((ChestBlockEntity) level.getBlockEntity(chest)).setItem(0, new ItemStack(Items.DIAMOND, 3));
		CompoundTag t = l.save();
		Lair again = Lair.load(t, level.registryAccess().lookupOrThrow(Registries.BLOCK));
		helper.assertTrue(again.save().equals(t), "not the same after a restart");
		for (int i = 0; i < 20 && !again.fillIn(level); i++) {
			helper.assertTrue(i < 19, "never closed");
		}
		before.forEach((w, s) -> {
			if (!w.equals(chest)) {
				helper.assertTrue(level.getBlockState(w) == s, w.toShortString() + " is " + level.getBlockState(w) + ", was " + s);
			}
		});
		helper.assertTrue(level.getBlockState(chest).is(Blocks.CHEST), "took away what a player put there");
		before.keySet().forEach(w -> level.setBlock(w, Blocks.AIR.defaultBlockState(), 2));
		level.getEntitiesOfClass(ItemEntity.class, new AABB(zero).inflate(40)).forEach(e -> e.discard());
		helper.succeed();
	}

	/** Each of the four has a skin, a name and health of their own, goes for whoever hurts them most, and has nothing left of vanilla's hit-back. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theFourBossesUseTheThreatTable(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		p.setInvulnerable(true);
		for (LairBoss.Kind k : LairBoss.Kind.values()) {
			LairBoss b = LairBoss.TYPE.create(level);
			b.setKind(k);
			b.setNoAi(true);
			b.moveTo(helper.absolutePos(new BlockPos(3, 2, 3)).getCenter());
			level.addFreshEntity(b);
			p.moveTo(helper.absolutePos(new BlockPos(5, 2, 3)).getCenter());
			helper.assertTrue(b.kind() == k && b.getHealth() == b.getMaxHealth() && b.getMaxHealth() > 100, k + " has " + b.getHealth());
			helper.assertTrue(b.getName().getString().equals(k.title().getString()), k + " is called " + b.getName().getString());
			Zombie z = EntityType.ZOMBIE.create(level);
			z.moveTo(b.position().add(1, 0, 1));
			b.hurt(level.damageSources().mobAttack(z), 4);
			b.invulnerableTime = 0;
			b.hurt(level.damageSources().playerAttack(p), 30);
			helper.assertTrue(b.threat().threatOf(p) > b.threat().threatOf(z), k + " fears " + b.threat().threatOf(p) + " and " + b.threat().threatOf(z));
			b.discard();
		}
		p.discard();
		helper.succeed();
	}

	/** Three clues, and the same light seen twice is still one. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void threeCluesGiveItAway(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos at = helper.absolutePos(BlockPos.ZERO);
		Lair l = new Lair(2, 8, new LairPlaces.Site(LairKind.WAREHOUSE, 0, at, 0, 13, null, at), 5, 0);
		Lairs all = Lairs.get(level);
		helper.assertTrue(all.clue(level, l, Lairs.LIGHTS, null) && !all.clue(level, l, Lairs.LIGHTS, null), "the same light counts twice");
		helper.assertTrue(all.clue(level, l, Lairs.TALK, null) && !l.known(), "known after two");
		helper.assertTrue(all.clue(level, l, Lairs.TALK, null) && l.known() && l.clues().equals(List.of(0, 2, 2)), "not known after three");
		helper.assertFalse(all.clue(level, l, Lairs.MAP, null), "a fourth");
		helper.succeed();
	}
}
