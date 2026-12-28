package com.projecthero.mod.gametest;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.projecthero.mod.incursion.other.OtherEarth;
import com.projecthero.mod.incursion.other.SpiderBotEntity;
import com.projecthero.mod.incursion.other.SuperiorEntity;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: the Superior Spider-Man's fight, each on a roof of its own far from the other tests: he needs room, and hits everybody near him. */
public class SuperiorGameTests implements FabricGameTest {
	private static final int Y = 100, R = 24;

	/** A flat roof with four towers on it. */
	private static final class Arena {
		final ServerLevel level;
		final Vec3 middle;
		final int x0;

		Arena(GameTestHelper h, int number) {
			level = h.getLevel();
			x0 = 40000 + number * 512;
			middle = new Vec3(x0 + 0.5, Y, 0.5);
			chunks(true);
			for (int x = -R; x <= R; x++) {
				for (int z = -R; z <= R; z++) {
					boolean tower = Math.abs(Math.abs(x) - 15) <= 2 && Math.abs(Math.abs(z) - 15) <= 2;
					for (int y = -1; y < (tower ? 16 : 0); y++) {
						level.setBlock(new BlockPos(x0 + x, Y + y, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
					}
				}
			}
		}

		private void chunks(boolean on) {
			ChunkPos c = new ChunkPos(new BlockPos(x0, Y, 0));
			for (int x = -3; x <= 3; x++) {
				for (int z = -3; z <= 3; z++) {
					level.setChunkForced(c.x + x, c.z + z, on);
					if (on) {
						level.getChunk(c.x + x, c.z + z);
					}
				}
			}
		}

		ServerPlayer player(GameTestHelper h, Vec3 at) {
			ServerPlayer p = h.makeMockServerPlayerInLevel();
			p.setGameMode(GameType.SURVIVAL);
			p.teleportTo(level, at.x, at.y, at.z, 0, 0);
			return p;
		}

		List<SpiderBotEntity> bots() {
			return level.getEntitiesOfClass(SpiderBotEntity.class, new AABB(BlockPos.containing(middle)).inflate(90), SpiderBotEntity::isAlive);
		}

		void done(GameTestHelper h, ServerPlayer p, SuperiorEntity s) {
			s.discard();
			bots().forEach(SpiderBotEntity::discard);
			if (p != null) {
				p.discard();
			}
			chunks(false);
			h.succeed();
		}
	}

	/** It tells them where to go, and neither whose Earth it is nor who waits there. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void arrivalOnlyNamesTheRoof(GameTestHelper h) {
		JsonObject lang = JsonParser.parseReader(new InputStreamReader(OtherEarth.class.getResourceAsStream("/assets/projecthero_doom/lang/en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
		for (String key : OtherEarth.ARRIVAL) {
			String s = lang.get(key).getAsString();
			h.assertTrue(s.contains("glowing rooftop"), key + " says where to go: " + s);
			h.assertTrue(!s.contains("Superior") && !s.contains("Spider") && !s.contains("Earth"), key + " gives something away: " + s);
		}
		h.assertTrue(lang.get(OtherEarth.ARRIVAL[0]).getAsString().length() <= 28, "a subtitle doesn't wrap");
		h.assertTrue(!lang.has("title.projecthero.other_earth"), "no title with the name of his world");
		h.succeed();
	}

	/** He changes place on his webs within seconds and doesn't stay on the ground. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1000)
	public void heSwings(GameTestHelper h) {
		Arena a = new Arena(h, 0);
		ServerPlayer p = a.player(h, a.middle.add(0, 0, 6));
		SuperiorEntity s = SuperiorEntity.spawn(a.level, a.middle.add(0, 0, -5), 0, 1, SuperiorEntity.FOE);
		int[] n = new int[4]; // swings, their ticks on a block, ticks off the ground, ticks
		int[] key = { -1 };
		h.onEachTick(() -> {
			if (s.isRemoved()) {
				return;
			}
			p.setHealth(p.getMaxHealth());
			n[3]++;
			n[2] += s.getY() > Y + 0.5 ? 1 : 0;
			if (s.action() == SuperiorEntity.SWING && s.actionKey() != key[0]) {
				key[0] = s.actionKey();
				n[0]++;
				BlockPos on = BlockPos.containing(s.anchor());
				for (BlockPos b : BlockPos.betweenClosed(on.offset(-1, -1, -1), on.offset(1, 1, 1))) {
					if (!a.level.getBlockState(b).isAir()) {
						n[1]++;
						break;
					}
				}
			}
			if (n[3] == 900) {
				System.out.println("[superior] swings " + n[0] + ", threads on a block " + n[1] + ", ticks up " + n[2]);
				h.assertTrue(n[0] >= 7, "he swung only " + n[0] + " times in 45 seconds");
				h.assertTrue(n[1] == n[0], "a thread hung in the air: " + n[1] + " of " + n[0]);
				h.assertTrue(n[2] >= 225, "he left the ground for only " + n[2] + " ticks");
				a.done(h, p, s);
			}
		});
	}

	/** Somebody hovering high over the roof is caught up with and hit up there. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void flyingIsNoEscape(GameTestHelper h) {
		Arena a = new Arena(h, 1);
		Vec3 up = a.middle.add(0, 18, 4);
		ServerPlayer p = a.player(h, up);
		SuperiorEntity s = SuperiorEntity.spawn(a.level, a.middle.add(0, 0, -5), 0, 1, SuperiorEntity.FOE);
		int[] n = new int[3];
		h.onEachTick(() -> {
			if (s.isRemoved()) {
				return;
			}
			n[0]++;
			if (p.getHealth() < p.getMaxHealth() && s.distanceTo(p) < 4.5 && s.getY() > Y + 9) {
				n[1]++;
			}
			n[2] += s.action() == SuperiorEntity.AIR ? 1 : 0;
			p.setHealth(p.getMaxHealth());
			p.getAbilities().flying = p.getAbilities().mayfly = true;
			p.moveTo(up.x + Math.sin(n[0] * 0.05) * 5, up.y, up.z + Math.cos(n[0] * 0.05) * 5);
			p.setOnGround(false);
			if (n[1] >= 3 && n[2] > 0) {
				a.done(h, p, s);
			} else if (n[0] == 860) {
				h.fail("hit " + n[1] + " times up there, " + n[2] + " ticks of blows in the air");
			}
		});
	}

	/** Some from the start, never more than eight, and none when he is beaten. Three stages, with his arms out in all of them. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1600)
	public void stagesAndRobots(GameTestHelper h) {
		Arena a = new Arena(h, 2);
		ServerPlayer p = a.player(h, a.middle.add(0, 0, 6));
		SuperiorEntity s = SuperiorEntity.spawn(a.level, a.middle.add(0, 0, -5), 0, 1, SuperiorEntity.FOE);
		int[] n = new int[5], most = new int[4];
		h.onEachTick(() -> {
			if (s.isRemoved()) {
				return;
			}
			n[0]++;
			p.setHealth(p.getMaxHealth());
			int bots = a.bots().size();
			h.assertTrue(bots <= 8, bots + " robots at once");
			if (s.mood() == SuperiorEntity.FOE) {
				most[s.stage()] = Math.max(most[s.stage()], bots);
				if (n[0] > 40 && s.isAggressive()) {
					h.assertTrue(s.armsOut(), "his arms are in, in stage " + s.stage());
				}
			}
			if (n[0] < 400) {
				s.setHealth(s.getMaxHealth());
			} else if (n[0] < 750) {
				s.setHealth(s.getMaxHealth() * 0.6f);
			} else if (n[0] < 1200) {
				s.setHealth(s.getMaxHealth() * 0.3f);
			} else if (s.mood() == SuperiorEntity.FOE) {
				s.setHealth(1);
				s.hurt(a.level.damageSources().explosion(p, p), 40);
			} else if (n[4]++ > 5) {
				h.assertTrue(most[1] >= 1 && most[2] >= 1 && most[3] >= 2, "robots by stage: " + most[1] + ", " + most[2] + ", " + most[3]);
				h.assertTrue(s.mood() == SuperiorEntity.BEATEN && s.isAlive(), "he kneels");
				h.assertTrue(bots == 0, bots + " robots are left");
				h.assertTrue(!s.armsOut(), "his arms are still out");
				a.done(h, p, s);
			}
		});
	}

	/** On our side he uses the same moves, and never on us. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
	public void heHelps(GameTestHelper h) {
		Arena a = new Arena(h, 3);
		ServerPlayer p = a.player(h, a.middle.add(3, 0, 6));
		SuperiorEntity s = SuperiorEntity.spawn(a.level, a.middle.add(0, 0, -8), 0, 1, SuperiorEntity.ALLY);
		s.post(a.middle);
		var friend = EntityType.IRON_GOLEM.create(a.level); // no enemy of his: stays whole
		friend.moveTo(a.middle.x + 6, Y, a.middle.z);
		friend.setNoAi(true);
		a.level.addFreshEntity(friend);
		var foe = EntityType.RAVAGER.create(a.level);
		foe.moveTo(a.middle.x, Y, a.middle.z + 4);
		foe.setNoAi(true);
		foe.setPersistenceRequired();
		a.level.addFreshEntity(foe);
		int[] n = { 0, 0 };
		h.onEachTick(() -> {
			if (s.isRemoved()) {
				return;
			}
			n[0]++;
			n[1] += s.action() == SuperiorEntity.SWING ? 1 : 0;
			if (foe.isAlive() && foe.getHealth() > 60 && n[0] < 650) {
				return;
			}
			System.out.println("[superior] helped: ravager " + foe.getHealth() + " after " + n[0] + ", player " + p.getHealth() + ", golem " + friend.getHealth() + ", swinging " + n[1]);
			h.assertTrue(foe.getHealth() <= 60, "the ravager still has " + foe.getHealth());
			h.assertTrue(p.getHealth() >= p.getMaxHealth() && friend.getHealth() >= friend.getMaxHealth(), "he hit a friend");
			foe.discard();
			friend.discard();
			a.done(h, p, s);
		});
	}

	/** With a machine on his back he goes straight there, past everybody, and keeps his arms in. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void theThiefGetsAway(GameTestHelper h) {
		Arena a = new Arena(h, 4);
		ServerPlayer p = a.player(h, a.middle);
		SuperiorEntity s = SuperiorEntity.spawn(a.level, a.middle.add(0, 0, -20), 0, 1, SuperiorEntity.FOE);
		Vec3 to = a.middle.add(0, 0, 20);
		s.errand(to, true);
		h.succeedWhen(() -> {
			h.assertTrue(!s.armsOut(), "his arms are out");
			h.assertTrue(s.distanceToSqr(to) < 36, "he is still " + s.position().distanceTo(to) + " away");
			a.done(h, p, s);
		});
	}
}
