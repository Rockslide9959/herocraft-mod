package com.projecthero.mod.client;

import static com.projecthero.mod.client.IncursionFilm.*;

import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.incursion.Incursion;
import com.projecthero.mod.incursion.IncursionItems;
import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.battleworld.BattleworldState;
import com.projecthero.mod.incursion.battleworld.GodArena;
import com.projecthero.mod.incursion.battleworld.Lands;
import com.projecthero.mod.incursion.entity.HaazarethEntity;
import com.projecthero.mod.incursion.entity.HeliodorEntity;
import com.projecthero.mod.incursion.entity.HexEntity;
import com.projecthero.mod.incursion.entity.LoadEntity;
import com.projecthero.mod.incursion.latveria.Latveria;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** TEMP-HARNESS "story": the whole Incursion by one player without a power, in diamond, who walks up to everybody and hits and never dodges. */
final class StoryActs {
	private static int stage, age, falls, clock, vault;
	private static long began;
	private static BlockPos gate;
	private static Vec3 last;
	private static boolean dead, late, away;
	private static int tries;
	/** "storycastle": the castle's part alone, filmed from behind him: he runs over the bridge, through the court and into the hall. */
	private static boolean film, rolling;
	private static volatile Vec3 push = Vec3.ZERO;
	private static Vec3 lastSpot = Vec3.ZERO;

	private static void run() {
		Vec3 v = push;
		if (v.lengthSqr() < 1e-4 || mc.player == null || com.projecthero.mod.client.cinematic.CinematicClient.active()) {
			return;
		}
		boolean stuck = mc.player.horizontalCollision && mc.player.onGround();
		mc.player.setDeltaMovement(v.x, stuck ? .42 : mc.player.getDeltaMovement().y, v.z);
		mc.player.setYRot(mc.player.getYRot() + net.minecraft.util.Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-v.x, v.z)) - mc.player.getYRot()) * .35f);
		mc.player.setXRot(mc.player.getXRot() + (10 - mc.player.getXRot()) * .2f);
	}

	static void plan() {
		film = IncursionFilm.what.equals("storycastle");
		at(20, () -> {
			own();
			if (film) {
				mc.options.renderDistance().set(16);
				mc.options.broadcastOptions();
				mc.options.simulationDistance().set(8);
			}
			cmd("gamerule doMobSpawning false");
			cmd("gamerule projectheroSpawnCallings false");
			server(p -> gate = p.blockPosition());
		});
		for (int i = 0; i < 30000; i++) {
			at(1, () -> {
				if (film) {
					run();
				}
			});
			at(1, () -> {
				clock += 2;
				if (film) {
					run();
				}
				if (mc.player.isDeadOrDying()) {
					mc.player.respawn();
				}
				if (clock % 160 == 0) {
					shot(String.format("story_%04d_stage%02d", clock / 160, stage));
				}
				server(StoryActs::tick);
			});
		}
	}

	private static void next(ServerPlayer p, String what) {
		System.out.println("[HARNESS] stage " + stage + " done after " + age / 20 + " s, falls " + falls + ": " + what + " | " + p.level().dimension().location() + " " + p.blockPosition() + " hp " + p.getHealth() + " scene " + Cinematics.scene(p));
		stage++;
		if (stage == 5 && IncursionFilm.what.equals("storygod")) {
			stage = 8; // straight to the door
		}
		if (stage == 3 && (film || IncursionFilm.what.equals("storydoom"))) {
			stage = 14; // straight to his castle
		}
		age = falls = 0;
		late = false;
	}

	private static void gear(ServerPlayer p) {
		p.setGameMode(GameType.SURVIVAL);
		p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
		p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
		p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
		p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
	}

	private static void strong(ServerPlayer p, int n) {
		p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 40000, Math.min(n - 1, 3)));
		p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST, 40000, 2));
		p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 40000, 1));
	}

	private static boolean foe(Mob m) {
		String n = m.getClass().getName();
		return m.isAlive() && !m.isInvisible() && (n.contains(".incursion.") || n.contains("Doombot")) && !(m instanceof HaazarethEntity h && h.down()) && !(m instanceof HeliodorEntity w && w.copy());
	}

	/** Walks to the nearest enemy (or {@code to}) and hits. */
	private static void fight(ServerPlayer p, Vec3 to) {
		p.getFoodData().setFoodLevel(20);
		p.getMainHandItem().setDamageValue(0);
		Mob m = p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(44, 24, 44), StoryActs::foe).stream().min(java.util.Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
		Vec3 goal = to != null ? to : m == null ? null : m.position();
		if (goal == null || p.isPassenger()) {
			return;
		}
		Vec3 d = goal.subtract(p.position());
		double far = d.horizontalDistance(), stop = to != null ? 0.4 : 2.2;
		if (film) {
			push = far > 2.4 ? new Vec3(d.x / far * .3, 0, d.z / far * .3) : new Vec3(d.x / far * .01 + .001, 0, d.z / far * .01);
			if (m != null && p.distanceToSqr(m) < 3.6 * 3.6 && p.getAttackStrengthScale(0) >= 1) {
				p.attack(m);
				p.swing(InteractionHand.MAIN_HAND, true);
			}
			return;
		}
		p.lookAt(EntityAnchorArgument.Anchor.EYES, goal.add(0, 1.2, 0));
		if (far > stop) {
			double s = Math.min(far - stop + .1, .56);
			p.teleportTo(p.serverLevel(), p.getX() + d.x / far * s, Math.abs(d.y) > .6 ? goal.y : p.getY(), p.getZ() + d.z / far * s, p.getYRot(), p.getXRot());
		}
		if (m != null && p.distanceToSqr(m) < 3.6 * 3.6 && p.getAttackStrengthScale(0) >= 1) {
			p.attack(m);
			p.swing(InteractionHand.MAIN_HAND, true);
		}
	}

	static void door(ServerPlayer p) {
		for (BlockPos b : BlockPos.betweenClosed(p.blockPosition().offset(-6, -2, -22), p.blockPosition().offset(6, 8, 3))) {
			if (p.level().getBlockState(b).getBlock().getDescriptionId().contains("doom_door")) {
				touch(p, b.immutable());
				return;
			}
		}
	}

	private static void touch(ServerPlayer p, BlockPos b) {
		p.level().getBlockState(b).useWithoutItem(p.level(), p, new BlockHitResult(Vec3.atCenterOf(b), Direction.SOUTH, b, false));
	}

	/** A fight that lasts too long is cut short, so that the story goes on. */
	private static void hurry(ServerPlayer p, int secs) {
		if (age > secs * 20 && age % (film ? 6 : 20) == 0) {
			for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(60, 40, 60), StoryActs::foe)) {
				if (!late) {
					System.out.println("[HARNESS]   too long, cut short: " + m.getClass().getSimpleName() + " " + Math.round(m.getHealth()) + "/" + m.getMaxHealth());
				}
				m.invulnerableTime = 0;
				m.hurt(p.damageSources().playerAttack(p), 4000);
			}
			late = true;
		}
	}

	private static void tick(ServerPlayer p) {
		IncursionState st = IncursionState.get(p.server);
		BattleworldState bw = BattleworldState.get(p.server);
		ServerLevel l = p.serverLevel();
		age += 2;
		if (gate == null) {
			return;
		}
		if (p.isDeadOrDying() || last != null && stage >= 13 && p.position().distanceTo(last) > 700) {
			if (!dead) {
				falls++;
				System.out.println("[HARNESS]   fell in stage " + stage + " after " + age / 20 + " s");
			}
			dead = true;
			if (p.isDeadOrDying()) {
				last = p.position();
				return;
			}
		} else {
			if (dead) {
				gear(p);
			}
			dead = false;
		}
		last = p.position();
		if (Cinematics.playing(p)) {
			return;
		}
		switch (stage) {
			case 0, 11 -> { // the gate
				if (stage == 11) {
					st.rest = 0;
				}
				gear(p);
				p.serverLevel().setBlock(gate, IncursionItems.GATE.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH), 3);
				p.teleportTo(l, gate.getX() + 2.2, gate.getY(), gate.getZ() + 1.4, 105, 18);
				Incursion.press(p, gate, l.getBlockState(gate));
				next(p, "first press, phase " + st.phase);
			}
			case 1, 12 -> {
				if (age == 30) {
					Incursion.press(p, gate, l.getBlockState(gate));
				}
				if (st.phase == IncursionState.Phase.COUNTDOWN) {
					next(p, "countdown " + st.remaining + " of " + st.total);
				} else if (age > 2400) {
					next(p, "NO COUNTDOWN, phase " + st.phase);
				}
			}
			case 2, 13 -> {
				fight(p, null);
				hurry(p, film ? 8 : 240);
				if (st.witchBeaten) {
					next(p, "Heliodor fled");
				}
			}
			case 3 -> {
				ItemEntity e = l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(40), x -> x.getItem().is(IncursionItems.SHARD)).stream().findFirst().orElse(null);
				if (e != null) {
					p.teleportTo(e.getX(), e.getY(), e.getZ());
				}
				if (p.getInventory().countItem(IncursionItems.SHARD) > 0 || age > 400) {
					l.setBlockAndUpdate(gate.offset(3, 0, 3), Blocks.GOLD_BLOCK.defaultBlockState());
					st.remaining = 300; // the last seconds of the countdown, for real
					next(p, "shards " + p.getInventory().countItem(IncursionItems.SHARD));
				}
			}
			case 4 -> {
				if (bw.closed && p.level().dimension().location().getPath().equals("battleworld") && age > 200) {
					next(p, "awake in " + Lands.NAMES[bw.faction] + ", next war in " + bw.nextWar / 20 + " s");
				} else if (age > 3000) {
					next(p, "NO CRASH");
				}
			}
			case 5, 6, 7 -> { // the three vaults
				int land = (bw.faction + stage - 4) % 4;
				BlockPos v = Lands.feet(bw.epoch, Lands.VAULTS[land], 0, 0);
				if (age == 2 || p.blockPosition().distManhattan(v) > 60) {
					p.teleportTo(l, v.getX() + .5, v.getY() + 1, v.getZ() + 14.5, 180, 0);
				}
				if (age > 60) {
					fight(p, null);
					hurry(p, 180);
				}
				if (bw.witches[land] && age % 20 == 0) {
					touch(p, v.above(2));
					if (bw.sources[land] == BattleworldState.CARRIED) {
						next(p, "took the source of " + Lands.NAMES[land]);
						if (stage < 8) { // carriers can't teleport: put it down in the camp the short way
							for (LoadEntity e : l.getEntitiesOfClass(LoadEntity.class, p.getBoundingBox().inflate(8))) {
								e.discard();
							}
							bw.sources[land] = BattleworldState.VAULT;
						}
					}
				} else if (age > 6000) {
					next(p, "VAULT NOT OPEN");
				}
			}
			case 8 -> {
				if (age == 60) {
					gear(p);
					if (++tries > 1) { // about what a power is worth
						System.out.println("[HARNESS]   try " + tries + ", stronger");
						strong(p, tries);
					}
				}
				if (age == 2) {
					for (LoadEntity e : l.getEntitiesOfClass(LoadEntity.class, p.getBoundingBox().inflate(8))) {
						e.discard();
					}
				}
				if (age == 60) {
					p.teleportTo(l, Lands.originX(bw.epoch) + .5, 122, 129.5, 180, 0);
				}
				if (age == 260) {
					p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), "battleworld sources");
				}
				if (age == 320 || age == 360) {
					for (BlockPos b : BlockPos.betweenClosed(p.blockPosition().offset(-6, -2, -22), p.blockPosition().offset(6, 8, 3))) {
						if (l.getBlockState(b).getBlock().getDescriptionId().contains("doom_door")) {
							touch(p, b.immutable());
							break;
						}
					}
				}
				if (age > 380 && !p.level().dimension().location().getPath().equals("battleworld")) {
					next(p, "in the throne world");
				} else if (age > 2400) {
					next(p, "THE DOOR STAYS SHUT");
				}
			}
			case 9 -> { // the god
				LoadEntity light = l.getEntitiesOfClass(LoadEntity.class, new AABB(GodArena.O).inflate(60)).stream().findFirst().orElse(null);
				if (!bw.closed) {
					next(p, "the world is back");
				} else if (p.level().dimension().location().getPath().equals("battleworld") && com.projecthero.mod.incursion.battleworld.GodThrone.running()) {
					if (!away) {
						away = true;
						falls++;
						System.out.println("[HARNESS]   fell before the god after " + age / 20 + " s");
					}
				} else if (p.level().dimension().location().getPath().equals("battleworld")) { // thrown out: in again
					stage = 8;
					age = 58;
				} else {
					away = false;
					fight(p, light == null ? null : light.position());
					if (age % 600 == 0) {
						l.getEntitiesOfClass(Mob.class, new AABB(GodArena.O).inflate(60), StoryActs::foe).forEach(m -> System.out.println("[HARNESS]   the god after " + age / 20 + " s: " + Math.round(m.getHealth()) + "/" + m.getMaxHealth()));
					}
					hurry(p, 900);
				}
			}
			case 10 -> {
				if (age > 300) {
					next(p, "home: phase " + st.phase + " rest " + st.rest + " gold block " + p.server.overworld().getBlockState(gate.offset(3, 0, 3)).is(Blocks.GOLD_BLOCK) + " shards " + p.getInventory().countItem(IncursionItems.SHARD) + " levels " + p.experienceLevel);
				}
			}
			case 14 -> { // the shard's way
				if (age == 20) {
					ItemStack s = new ItemStack(IncursionItems.SHARD);
					p.setItemInHand(InteractionHand.OFF_HAND, s);
					s.use(l, p, InteractionHand.OFF_HAND);
				}
				HexEntity g = l.getEntitiesOfClass(HexEntity.class, p.getBoundingBox().inflate(12)).stream().findFirst().orElse(null);
				if (g != null && age > 60) {
					p.teleportTo(g.getX(), g.getY(), g.getZ());
				}
				if (Latveria.in(p) && age > 300) {
					last = null;
					if (film) {
						st.castle = 0;
						strong(p, 3);
						IncursionFilm.heal = true;
						Vec3 hill = Latveria.at(l, Latveria.places(l).hill());
						p.teleportTo(l, hill.x, hill.y, hill.z + 6, 180, 0);
					}
					next(p, "in Latveria");
				} else if (age > 3000) {
					next(p, "THE SHARD LEADS NOWHERE");
				}
			}
			case 15, 16, 17 -> { // the bridge, the court, the throne
				int k = stage - 15;
				if (film && age < 160 && k == 0) { // the land comes first
					return;
				}
				if (film && !rolling) {
					rolling = true;
					mc.execute(() -> {
						mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
						IncursionFilm.film("g_castle_story", .75, 14);
					});
				}
				if (IncursionFilm.what.equals("storydoom") && st.castle < 2) {
					st.castle = 2;
					strong(p, 4);
				}
				if (k == 2 && age % 100 == 0) {
					for (com.projecthero.mod.incursion.entity.IncursionDoomEntity d : l.getEntitiesOfClass(com.projecthero.mod.incursion.entity.IncursionDoomEntity.class, p.getBoundingBox().inflate(70))) {
						System.out.println("[HARNESS]   doom " + Math.round(d.getHealth()) + " action " + d.action() + " age " + d.actionAge() + " stage " + d.stage() + " " + d.blockPosition() + " me " + p.blockPosition() + " on " + p.getVehicle() + " target " + (d.getTarget() == null ? null : d.getTarget().getName().getString()) + " hp " + p.getHealth());
					}
				}
				push = Vec3.ZERO;
				if (k < 2 && st.castle > k) {
					next(p, k == 0 ? "past Heliodor" : "past the two witches");
					last = null;
					return;
				}
				if (k == 2 && st.phase == IncursionState.Phase.NONE) {
					if (film) {
						if (!late) {
							late = true;
							age = 0;
							System.out.println("[HARNESS] beaten, step " + com.projecthero.mod.incursion.latveria.LatveriaDefence.step() + " at " + p.blockPosition());
						}
						if (age < 160) {
							return;
						}
						mc.execute(IncursionFilm::stop);
					}
					next(p, "Doom is beaten: rest " + st.rest + " visits " + st.visits + " levels " + p.experienceLevel);
					return;
				}
				com.projecthero.mod.incursion.latveria.LatveriaPlaces q = Latveria.places(l);
				Vec3 at = Latveria.at(l, k == 0 ? q.hill() : k == 1 ? q.court() : q.hall().add(0, 0, 15));
				if (film) {
					Vec3 here = Latveria.local(l, p.position()), goal = k == 0 ? q.hill() : k == 1 ? q.court() : q.hall().add(0, 0, 15);
					if (here.distanceTo(goal) > 260) { // thrown out: back again
						p.teleportTo(l, at.x, at.y, at.z, 180, 0);
						last = null;
						return;
					}
					if (k > 0 && here.z > goal.z + 2) { // runs there himself; steers for the middle
						push = new Vec3(net.minecraft.util.Mth.clamp((goal.x - here.x) * .1, -.25, .25), 0, -.5);
						if (age % 100 == 0) {
							System.out.println("[HARNESS]   runs, at " + here + (here.distanceTo(lastSpot) < 1 ? " STUCK" : ""));
							lastSpot = here;
						}
						return;
					}
				} else if (age == 2 || p.position().distanceTo(at) > 90) {
					p.teleportTo(l, at.x, at.y, at.z, 180, 0);
					last = at;
				}
				if (age > 40) {
					fight(p, null);
					hurry(p, film ? k == 0 ? 25 : k == 1 ? 40 : 30 : k == 2 ? 600 : 300);
				}
				if (age % 1200 == 0) {
					l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(50), StoryActs::foe).forEach(m -> System.out.println("[HARNESS]   " + m.getClass().getSimpleName() + " after " + age / 20 + " s: " + Math.round(m.getHealth()) + "/" + m.getMaxHealth()));
				}
			}
			default -> {
				if (age > 200) {
					System.out.println("[HARNESS] the story is over");
					mc.execute(() -> mc.stop());
				}
			}
		}
	}
}
