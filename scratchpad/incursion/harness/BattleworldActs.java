package com.projecthero.mod.client;

import static com.projecthero.mod.client.IncursionFilm.*;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.incursion.battleworld.BattleworldScenes;
import com.projecthero.mod.incursion.battleworld.BattleworldState;
import com.projecthero.mod.incursion.battleworld.ClosedWorld;
import com.projecthero.mod.incursion.battleworld.GodArena;
import com.projecthero.mod.incursion.battleworld.Lands;
import com.projecthero.mod.incursion.entity.IncursionDoomEntity;
import com.projecthero.mod.incursion.entity.WarSoldierEntity;

import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/** TEMP-HARNESS: Battleworld (part 4): its scenes, the camp, the wars, the god, and whether the old world comes back whole. */
final class BattleworldActs {
	private static void prepare() {
		at(20, () -> {
			own();
			mc.options.renderDistance().set(14);
			mc.options.broadcastOptions();
			mc.options.simulationDistance().set(8);
			cmd("gamerule doWeatherCycle false");
		});
	}

	private static void me(String c) {
		server(p -> p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), c));
	}

	private static void told(String what) {
		server(p -> {
			BattleworldState st = BattleworldState.get(p.server);
			System.out.println("[HARNESS] " + what + ": " + p.level().dimension().location() + " " + BlockPos.containing(p.position()) + " closed " + st.closed + " land " + st.faction + " scene " + Cinematics.scene(p) + " hp " + p.getHealth());
		});
	}

	private static void go(Lands.Site s, double dx, double dz, float yaw) {
		server(p -> {
			BlockPos at = Lands.feet(BattleworldState.get(p.server).epoch, s, dx, dz);
			p.teleportTo(p.serverLevel(), at.getX() + .5, at.getY(), at.getZ() + .5, yaw, 0);
		});
	}

	// ---------------------------------------------------------------- the scenes and the camp

	static void scenes() {
		prepare();
		at(60, () -> film("s15_the_earths_collide", 1.5, 10));
		at(4, () -> me("battleworld crash"));
		at(320, () -> {
			stop();
			told("after the crash");
		});
		at(1, () -> film("s16_battleworld", 1.5, 10));
		at(330, () -> {
			stop();
			told("after waking");
		});
		at(120, () -> told("in the camp"));
		at(20, () -> shot("camp_eyes"));
		for (int i = 0; i < 4; i++) {
			int l = i;
			for (String kind : new String[] { "camp", "field", "vault", "pit" }) {
				Lands.Site s = (switch (kind) {
					case "camp" -> Lands.CAMPS;
					case "field" -> Lands.FIELDS;
					case "vault" -> Lands.VAULTS;
					default -> Lands.PITS;
				})[l];
				at(5, () -> server(p -> {
					p.setGameMode(GameType.SPECTATOR);
					BlockPos at = Lands.feet(BattleworldState.get(p.server).epoch, s, 0, s.r() + 8);
					p.teleportTo(p.serverLevel(), at.getX(), at.getY() + 24, at.getZ(), 180, 34);
				}));
				at(170, () -> shot(kind + "_" + Lands.NAMES[l]));
			}
		}
		at(5, () -> server(p -> p.teleportTo(p.serverLevel(), Lands.originX(BattleworldState.get(p.server).epoch), 175, 250, 180, 18)));
		at(200, () -> shot("castle"));
		at(5, () -> server(p -> {
			p.setGameMode(GameType.SURVIVAL);
			p.getInventory().add(new ItemStack(com.projecthero.mod.incursion.battleworld.BattleworldItems.MARK, 40));
			BlockPos at = Lands.feet(BattleworldState.get(p.server).epoch, Lands.CAMPS[BattleworldState.get(p.server).faction], 0, 14);
			p.teleportTo(p.serverLevel(), at.getX() + .5, at.getY(), at.getZ() + .5, 180, 0);
		}));
		at(100, () -> server(p -> {
			for (BlockPos b : BlockPos.betweenClosed(p.blockPosition().offset(-40, -3, -40), p.blockPosition().offset(40, 5, 40))) {
				String n = p.level().getBlockState(b).getBlock().getDescriptionId();
				if (n.contains("war_table") || n.contains("camp_supplies") || n.contains("battleworld_market")) {
					BlockPos at = b.immutable();
					System.out.println("[HARNESS] " + n + " at " + at);
					TABLES.add(at);
				}
			}
		}));
		for (int i = 0; i < 3; i++) {
			int n = i;
			at(20, () -> server(p -> {
				if (n < TABLES.size()) {
					BlockPos b = TABLES.get(n);
					p.level().getBlockState(b).useWithoutItem(p.level(), p, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(b), net.minecraft.core.Direction.UP, b, false));
				}
			}));
			at(20, () -> shot("screen_" + n));
			at(4, () -> mc.setScreen(null));
		}
		at(20, () -> mc.stop());
	}

	private static final List<BlockPos> TABLES = new ArrayList<>();

	// ---------------------------------------------------------------- the wars

	private static void fightOn(ServerPlayer p, double reach, float blow) {
		LivingEntity best = null;
		for (Entity e : p.serverLevel().getEntities(p, p.getBoundingBox().inflate(reach), x -> x instanceof WarSoldierEntity s && !s.ours() && s.isAlive())) {
			if (best == null || e.distanceToSqr(p) < best.distanceToSqr(p)) {
				best = (LivingEntity) e;
			}
		}
		if (best != null) {
			best.invulnerableTime = 0;
			best.hurt(p.damageSources().playerAttack(p), blow);
			Vec3 d = best.position().subtract(p.position());
			p.connection.teleport(p.getX(), p.getY(), p.getZ(), (float) Math.toDegrees(Math.atan2(-d.x, d.z)), 5);
		}
	}

	static void wars() {
		prepare();
		at(60, () -> me("battleworld begin"));
		at(40, () -> server(p -> Cinematics.stop(p)));
		at(100, () -> {
			told("in the camp");
			heal = true;
			server(p -> {
				p.setGameMode(GameType.SURVIVAL);
				p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
			});
		});
		String[] kinds = { "banners", "defend", "raid", "duel" };
		for (int k = what.endsWith("duel") ? 3 : 0; k < 4; k++) {
			String kind = kinds[k];
			int n = k;
			at(40, () -> server(p -> {
				int land = (BattleworldState.get(p.server).faction + 1 + n % 3) % 4;
				p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), "battleworld war " + kind + " " + Lands.NAMES[land]);
				p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), "battleworld front");
			}));
			if (n == 3) {
				at(80, () -> server(p -> {
					Lands.Site f = Lands.FIELDS[(BattleworldState.get(p.server).faction + 1) % 4];
					BlockPos at = Lands.feet(BattleworldState.get(p.server).epoch, f, 0, 3);
					p.teleportTo(p.serverLevel(), at.getX() + .5, at.getY(), at.getZ() + .5, 180, 0);
				}));
			}
			at(n == 3 ? 20 : 200, () -> film("war_" + kind, 1, 20));
			for (int i = 0; i < 24; i++) {
				at(10, () -> server(p -> fightOn(p, 7, 14)));
			}
			at(1, IncursionFilm::stop);
			for (int i = 0; i < 20; i++) {
				int j = i;
				at(20, () -> {
					server(p -> {
						fightOn(p, 60, 60);
						if (j % 5 == 0) {
							System.out.println("[HARNESS] " + kind + " " + j + " s: soldiers " + p.serverLevel().getEntities(p, p.getBoundingBox().inflate(120), x -> x instanceof WarSoldierEntity).size() + " at " + p.position());
						}
					});
					if (j % 5 == 0) {
						shot("war_" + kind + "_" + j);
					}
				});
			}
		}
		at(20, () -> mc.stop());
	}

	// ---------------------------------------------------------------- the god

	private static BlockPos put = BlockPos.ZERO;

	static void god() {
		prepare();
		at(160, () -> server(p -> { // somebody who has only just come is sent to the world's beginning later, not back here
			put = p.blockPosition().offset(2, 0, 0);
			p.level().setBlockAndUpdate(put, Blocks.GOLD_BLOCK.defaultBlockState());
		}));
		at(5, () -> me("battleworld begin"));
		at(40, () -> server(p -> Cinematics.stop(p)));
		at(60, () -> server(p -> {
			p.setGameMode(GameType.SURVIVAL);
			p.teleportTo(p.serverLevel(), Lands.originX(BattleworldState.get(p.server).epoch) + .5, 122, 129.5, 180, 0);
		}));
		at(200, () -> {
			told("before the door");
			me("battleworld sources");
		});
		at(60, () -> shot("door_with_sources"));
		at(2, () -> server(BattleworldActs::knock));
		at(20, () -> film("s18_the_door", 1.5, 10));
		at(4, () -> server(BattleworldActs::knock));
		at(330, () -> {
			stop();
			told("in the throne world");
			heal = true;
		});
		int[][] moves = { { IncursionDoomEntity.REWRITE, 130 }, { IncursionDoomEntity.ERASE, 110 }, { IncursionDoomEntity.KNEEL, 130 }, { IncursionDoomEntity.SUN, 170 } };
		String[] names = { "god_rewrite", "god_erase", "god_kneel", "god_sun" };
		for (int i = what.equals("bwend") ? 4 : 0; i < 4; i++) {
			int[] m = moves[i];
			String name = names[i];
			at(30, () -> server(p -> {
				Vec3 o = Vec3.atBottomCenterOf(GodArena.O);
				p.teleportTo(p.serverLevel(), o.x, o.y, o.z + 12, 180, 0);
				if (doom(p) instanceof IncursionDoomEntity d) {
					d.teleportTo(o.x, o.y, o.z - 6);
				}
			}));
			at(6, () -> {
				Vec3 o = Vec3.atBottomCenterOf(GodArena.O);
				mc.options.hideGui = true;
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
				camPos = o.add(17, 11, 24);
				camLook = o.add(0, 2, -3);
				film(name, 1, 14);
			});
			at(2, () -> server(p -> {
				if (doom(p) instanceof IncursionDoomEntity d) {
					d.begin(p.serverLevel(), m[0], p);
				}
			}));
			at(m[1], () -> {
				stop();
				own();
				mc.options.hideGui = false;
			});
		}
		for (int i = 0; i < 260; i++) {
			int n = i;
			at(10, () -> server(p -> smite(p, n)));
		}
		at(20, () -> mc.stop());
	}

	private static void knock(ServerPlayer p) {
		for (BlockPos b : BlockPos.betweenClosed(p.blockPosition().offset(-6, -2, -22), p.blockPosition().offset(6, 8, 3))) {
			if (p.level().getBlockState(b).getBlock().getDescriptionId().contains("doom_door")) {
				BlockPos at = b.immutable();
				p.level().getBlockState(at).useWithoutItem(p.level(), p, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(at), net.minecraft.core.Direction.SOUTH, at, false));
				return;
			}
		}
		System.out.println("[HARNESS] no door near " + p.blockPosition());
	}

	private static IncursionDoomEntity doom(ServerPlayer p) {
		for (Entity e : p.serverLevel().getAllEntities()) {
			if (e instanceof IncursionDoomEntity d && d.isAlive()) {
				return d;
			}
		}
		return null;
	}

	private static String was = "";
	private static boolean ending, gone;

	private static void smite(ServerPlayer p, int n) {
		String scene = String.valueOf(Cinematics.scene(p));
		if (!scene.equals(was)) {
			was = scene;
			told("scene");
		}
		if (scene.startsWith("projecthero:battleworld_beaten") || scene.startsWith("battleworld_beaten")) {
			if (!ending) {
				ending = true;
				mc.execute(() -> film("s17_the_world_comes_back", 1.5, 10));
			}
			return;
		}
		if (Cinematics.playing(p)) {
			return;
		}
		if (ending && ClosedWorld.open(p.level().dimension()) == false && !gone) {
			gone = true;
			mc.execute(IncursionFilm::stop);
			System.out.println("[HARNESS] home, the gold block is there: " + p.level().getBlockState(put).is(Blocks.GOLD_BLOCK) + " at " + put.toShortString() + ", player at " + p.blockPosition().toShortString() + " marks " + com.projecthero.mod.incursion.battleworld.Market.marks(p));
			mc.execute(() -> shot("home"));
			return;
		}
		IncursionDoomEntity d = doom(p);
		if (d == null) {
			return;
		}
		if (n % 10 == 0) {
			System.out.println("[HARNESS] god " + d.getHealth() + "/" + d.getMaxHealth() + " me " + p.position().subtract(Vec3.atBottomCenterOf(GodArena.O)));
			mc.execute(() -> shot("g_" + n));
		}
		for (Entity e : p.serverLevel().getAllEntities()) {
			if (e instanceof com.projecthero.mod.incursion.entity.LoadEntity l && l.isAlive()) {
				p.teleportTo(p.serverLevel(), l.getX(), l.getY(), l.getZ(), 180, 0);
			}
		}
		if (n > 20) { // made for four now: the last blow is what is filmed here
			d.mortal(true, 0);
			d.setHealth(1);
		}
		d.invulnerableTime = 0;
		d.hurt(p.damageSources().playerAttack(p), 60);
	}

	// ---------------------------------------------------------------- does everything come back?

	private static TreeMap<String, String> before;
	private static String pocket;
	private static ChunkPos middle;

	private static TreeMap<String, String> print(ServerLevel l) {
		TreeMap<String, String> m = new TreeMap<>();
		var reg = l.registryAccess();
		for (int x = -5; x <= 5; x++) {
			for (int z = -5; z <= 5; z++) {
				LevelChunk c = l.getChunk(middle.x + x, middle.z + z);
				long h = 7;
				for (BlockPos b : BlockPos.betweenClosed(c.getPos().getMinBlockX(), l.getMinBuildHeight(), c.getPos().getMinBlockZ(), c.getPos().getMaxBlockX(), l.getMaxBuildHeight() - 1, c.getPos().getMaxBlockZ())) {
					h = h * 31 + net.minecraft.world.level.block.Block.getId(c.getBlockState(b));
				}
				m.put("chunk " + c.getPos(), Long.toHexString(h));
				for (BlockEntity e : c.getBlockEntities().values()) {
					m.put("block entity " + e.getBlockPos().toShortString(), e.saveWithFullMetadata(reg).toString());
				}
			}
		}
		for (Entity e : l.getAllEntities()) {
			if (!(e instanceof net.minecraft.world.entity.player.Player) && Math.abs(e.chunkPosition().x - middle.x) <= 5 && Math.abs(e.chunkPosition().z - middle.z) <= 5) {
				m.put("entity " + e.getUUID(), e.getType().toShortString() + " " + e.position() + (e instanceof LivingEntity v ? " " + v.getHealth() : " " + e.tickCount));
			}
		}
		return m;
	}

	private static String pocket(ServerPlayer p) {
		return p.getInventory().save(new net.minecraft.nbt.ListTag()).toString().hashCode() + " / " + p.getEnderChestInventory().createTag(p.registryAccess()).toString().hashCode();
	}

	/** What the save files say about every animal and thing in that land, loaded or not. */
	private static TreeMap<String, String> disk(ServerPlayer p) {
		TreeMap<String, String> m = new TreeMap<>();
		var info = new net.minecraft.world.level.chunk.storage.RegionStorageInfo("check", net.minecraft.world.level.Level.OVERWORLD, "entities");
		java.nio.file.Path at = p.server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("entities");
		try (var store = new net.minecraft.world.level.chunk.storage.SimpleRegionStorage(info, at, p.server.getFixerUpper(), false, net.minecraft.util.datafix.DataFixTypes.ENTITY_CHUNK)) {
			for (int x = -6; x <= 6; x++) {
				for (int z = -6; z <= 6; z++) {
					store.read(new ChunkPos(middle.x + x, middle.z + z)).join().ifPresent(t -> {
						for (net.minecraft.nbt.Tag e : t.getList("Entities", 10)) {
							var c = (net.minecraft.nbt.CompoundTag) e;
							m.put("entity " + c.getUUID("UUID"), line(c));
						}
					});
				}
			}
		} catch (java.io.IOException e) {
			System.out.println("[HARNESS] can't read the save " + e);
		}
		return m;
	}

	private static String line(net.minecraft.nbt.CompoundTag c) {
		var at = c.getList("Pos", 6);
		return c.getString("id") + "|" + c.getFloat("Health") + "|" + c.getCompound("Item") + c.getList("Items", 10) + c.getCompound("Offers") + "|" + at.getDouble(0) + "|" + at.getDouble(1) + "|" + at.getDouble(2);
	}

	/** Every animal and thing: the loaded ones as they are, the others as they are saved. */
	private static void living(ServerPlayer p, String when) {
		p.server.saveEverything(true, true, true);
		TreeMap<String, String> now = disk(p);
		for (Entity e : p.server.overworld().getAllEntities()) {
			net.minecraft.nbt.CompoundTag c = new net.minecraft.nbt.CompoundTag();
			if (e.save(c)) {
				now.put("entity " + e.getUUID(), line(c));
			}
		}
		int lost = 0, other = 0;
		double far = 0;
		for (var e : alive.entrySet()) {
			String is = now.get(e.getKey());
			if (is == null) {
				lost++;
				System.out.println("[HARNESS] LOST " + when + " " + e);
				continue;
			}
			String[] a = e.getValue().split("\\|"), b = is.split("\\|");
			if (!a[0].equals(b[0]) || !a[1].equals(b[1]) || !a[2].equals(b[2])) {
				other++;
				System.out.println("[HARNESS] CHANGED " + when + " " + e + "\n   is " + is);
			}
			far = Math.max(far, new Vec3(Double.parseDouble(a[3]) - Double.parseDouble(b[3]), Double.parseDouble(a[4]) - Double.parseDouble(b[4]), Double.parseDouble(a[5]) - Double.parseDouble(b[5])).length());
		}
		System.out.println("[HARNESS] " + when + ": " + alive.size() + " animals and things, " + lost + " lost, " + other + " changed, moved at most " + far + " blocks");
	}

	private static TreeMap<String, String> alive = new TreeMap<>();

	private static void compare(ServerPlayer p, String when) {
		living(p, when);
		TreeMap<String, String> now = print(p.server.overworld());
		int bad = 0;
		for (var e : before.entrySet()) {
			String is = now.remove(e.getKey());
			if (!e.getValue().equals(is) && ++bad < 12) {
				System.out.println("[HARNESS] DIFFERENT " + when + " " + e.getKey() + "\n   was " + e.getValue() + "\n   is  " + is);
			}
		}
		System.out.println("[HARNESS] " + when + ": " + before.size() + " things compared, " + bad + " different, " + now.size() + " new " + now.keySet().stream().limit(5).toList());
	}

	static void save() {
		prepare();
		at(100, () -> server(p -> { // a busy little place
			ServerLevel l = p.serverLevel();
			p.setGameMode(GameType.SURVIVAL);
			BlockPos b = p.blockPosition();
			middle = p.chunkPosition();
			l.setBlockAndUpdate(b.offset(2, 0, 0), Blocks.CHEST.defaultBlockState());
			if (l.getBlockEntity(b.offset(2, 0, 0)) instanceof ChestBlockEntity c) {
				for (int i = 0; i < 27; i++) {
					c.setItem(i, new ItemStack(i % 2 == 0 ? Items.DIAMOND : Items.NETHERITE_SWORD, i % 2 == 0 ? i + 1 : 1));
				}
			}
			l.setBlockAndUpdate(b.offset(3, 0, 0), Blocks.FURNACE.defaultBlockState());
			if (l.getBlockEntity(b.offset(3, 0, 0)) instanceof FurnaceBlockEntity f) {
				f.setItem(0, new ItemStack(Items.RAW_IRON, 64));
				f.setItem(1, new ItemStack(Items.COAL, 64));
			}
			for (int x = 0; x < 5; x++) {
				l.setBlockAndUpdate(b.offset(x, -1, 5), Blocks.FARMLAND.defaultBlockState());
				l.setBlockAndUpdate(b.offset(x, 0, 5), Blocks.WHEAT.defaultBlockState());
			}
			l.setBlockAndUpdate(b.offset(-3, 4, 0), Blocks.WATER.defaultBlockState());
			for (EntityType<? extends Mob> t : List.of(EntityType.COW, EntityType.VILLAGER, EntityType.CHICKEN, EntityType.SHEEP)) {
				Mob m = t.create(l);
				m.moveTo(b.getX() + 1, b.getY(), b.getZ() - 4, 0, 0);
				m.setPersistenceRequired();
				l.addFreshEntity(m);
			}
			net.minecraft.world.entity.animal.Wolf dog = EntityType.WOLF.create(l);
			dog.moveTo(b.getX() + 1, b.getY(), b.getZ() + 1, 0, 0);
			dog.tame(p);
			l.addFreshEntity(dog);
			p.getInventory().add(new ItemStack(Items.NETHERITE_CHESTPLATE));
			p.getInventory().add(new ItemStack(Items.EMERALD, 33));
			p.getEnderChestInventory().setItem(3, new ItemStack(Items.NETHER_STAR, 5));
			p.setRespawnPosition(l.dimension(), b.offset(1, 0, 1), 0, true, false);
		}));
		at(200, () -> server(p -> {
			middle = p.chunkPosition();
			for (Entity e : p.serverLevel().getAllEntities()) { // the dog comes along, so it isn't there to compare
				if (e instanceof net.minecraft.world.entity.animal.Wolf w) {
					System.out.println("[HARNESS] dog " + w.position() + " me " + p.position());
				}
			}
			pocket = pocket(p);
			before = print(p.serverLevel());
			before.values().removeIf(v -> v.startsWith("wolf"));
			for (Entity e : p.serverLevel().getAllEntities()) {
				net.minecraft.nbt.CompoundTag c = new net.minecraft.nbt.CompoundTag();
				if (before.containsKey("entity " + e.getUUID()) && e.save(c)) {
					alive.put("entity " + e.getUUID(), line(c));
				}
			}
			before.keySet().removeIf(k -> k.startsWith("entity"));
			com.projecthero.mod.incursion.battleworld.Battleworld.begin(p.server);
			System.out.println("[HARNESS] home was " + p.position() + " pocket " + pocket);
		}));
		at(60, () -> server(p -> Cinematics.stop(p)));
		at(100, () -> told("over there"));
		at(400, () -> server(p -> {
			compare(p, "while it is closed");
			for (var dim : List.of(net.minecraft.world.level.Level.OVERWORLD, net.minecraft.world.level.Level.NETHER)) { // every way out
				p.changeDimension(new net.minecraft.world.level.portal.DimensionTransition(p.server.getLevel(dim), new Vec3(0, 90, 0), Vec3.ZERO, 0, 0, net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING));
				p.teleportTo(p.server.getLevel(dim), 0, 90, 0, 0, 0);
				System.out.println("[HARNESS] tried " + dim.location() + ", still in " + p.level().dimension().location());
			}
			for (Entity e : p.serverLevel().getAllEntities()) {
				if (e instanceof net.minecraft.world.entity.animal.Wolf w) {
					System.out.println("[HARNESS] the dog came along: " + w.position());
				}
			}
			p.giveExperienceLevels(12);
			p.kill();
		}));
		at(40, () -> mc.player.respawn());
		at(40, () -> {
			told("after a death");
			server(p -> System.out.println("[HARNESS] pocket after a death " + pocket(p) + " (was " + pocket + ") levels " + p.experienceLevel));
		});
		at(20, () -> { // out and in again, as after a restart
			String name = mc.getSingleplayerServer().getWorldData().getLevelName();
			mc.level.disconnect();
			mc.disconnect(new net.minecraft.client.gui.screens.TitleScreen());
			System.out.println("[HARNESS] closed the game's world " + name);
			mc.createWorldOpenFlows().openWorld(name, () -> {
			});
		});
		at(200, () -> told("after the restart"));
		at(100, () -> server(p -> {
			compare(p, "after a restart");
			com.projecthero.mod.incursion.battleworld.Battleworld.finish(p.server);
			compare(p, "the moment it opens");
			System.out.println("[HARNESS] pocket " + pocket(p) + " (was " + pocket + ") bed " + p.getRespawnPosition() + " at " + p.position());
		}));
		at(200, () -> {
			told("home");
			server(p -> {
				if (p.serverLevel().getBlockEntity(p.blockPosition().offset(3, 0, 0)) instanceof FurnaceBlockEntity f) {
					System.out.println("[HARNESS] furnace works on: " + f.getItem(0) + " -> " + f.getItem(2));
				}
			});
			shot("home_again");
		});
		at(20, () -> mc.stop());
	}
}
