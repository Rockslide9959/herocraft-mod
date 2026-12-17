package com.projecthero.mod.gametest;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.ares.AresArena;
import com.projecthero.mod.space.ares.AresColossusEntity;
import com.projecthero.mod.space.ares.AresData;
import com.projecthero.mod.space.block.SpaceMarkerBlockEntity;
import com.projecthero.mod.space.gear.SpaceGear;
import com.projecthero.mod.space.loot.SquadLoot;
import com.projecthero.mod.space.loot.SquadLootContainer;
import com.projecthero.mod.space.loot.SquadLootData;
import com.projecthero.mod.space.mars.rover.RoverData;
import com.projecthero.mod.space.mars.rover.RoverWrecks;
import com.projecthero.mod.space.mars.worm.SandwormConfig;
import com.projecthero.mod.space.mars.worm.WormHunt;
import com.projecthero.mod.space.mob.SpacePirateEntity;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 (space replayable for every team): the Ares Colossus re-arms and rewards each fighter, space chests roll per squad (and a solo
 * player is a squad of one) and hoppers can't drain them, the outpost guards wait out their day and an empty outpost, a rover site re-arms a
 * day after its rover leaves, and the Sandworm's quiet spell is per player.
 */
public class SpaceReplayGameTests implements FabricGameTest {
	private static final ResourceKey<net.minecraft.world.level.storage.loot.LootTable> VAULT = ResourceKey.create(Registries.LOOT_TABLE,
			ProjectHeroMod.id("chests/space/pirate_vault"));

	/** A survival player in the player list (vanilla's mock player always answers isCreative() true; markers ignore creative players). */
	private static ServerPlayer survivalPlayer(GameTestHelper helper, BlockPos rel) {
		ServerLevel level = helper.getLevel();
		net.minecraft.server.network.CommonListenerCookie cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
				new com.mojang.authlib.GameProfile(UUID.randomUUID(), "replay-tester"), false);
		ServerPlayer p = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation()) {
			@Override
			public boolean isSpectator() {
				return false;
			}

			@Override
			public boolean isCreative() {
				return false;
			}
		};
		net.minecraft.network.Connection connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
		new io.netty.channel.embedded.EmbeddedChannel(connection);
		level.getServer().getPlayerList().placeNewPlayer(connection, p, cookie);
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(rel));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.getAbilities().invulnerable = true;
		return p;
	}

	private static int count(ServerPlayer p, net.minecraft.world.item.Item item) {
		int n = 0;
		for (ItemStack s : p.getInventory().items) {
			if (s.is(item)) {
				n += s.getCount();
			}
		}
		return n;
	}

	// ---------------------------------------------------------------- the Ares Colossus

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void aresMarkerRearmsAfterAKillAndRewardsEachFighter(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos rel = new BlockPos(4, 1, 4);
		h.setBlock(rel, SpaceBlocks.ARES_COLOSSUS_MARKER);
		BlockPos abs = h.absolutePos(rel);
		ServerPlayer a = survivalPlayer(h, new BlockPos(1, 1, 1));
		ServerPlayer b = survivalPlayer(h, new BlockPos(6, 1, 1));
		UUID[] first = new UUID[1];
		boolean[] killed = new boolean[1];
		h.onEachTick(() -> {
			if (killed[0] || !(level.getBlockEntity(abs) instanceof SpaceMarkerBlockEntity be) || !be.data().hasUUID("Colossus")) {
				return;
			}
			if (level.getEntity(be.data().getUUID("Colossus")) instanceof AresColossusEntity e) {
				killed[0] = true;
				first[0] = e.getUUID();
				e.hurt(level.damageSources().playerAttack(a), 5f);
				e.die(level.damageSources().playerAttack(b));
				h.assertTrue(e.fighters().containsAll(Set.of(a.getUUID(), b.getUUID())), "both players are its fighters");
				h.assertTrue(AresData.get(level.getServer()).owed(a.getUUID()) == 1 && AresData.get(level.getServer()).owed(b.getUUID()) == 1,
						"each fighter is owed their own reward");
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(killed[0], "a Colossus was raised and killed");
			h.assertTrue(count(a, SpaceGear.ARES_CRYSTAL_CORE) >= 1 && count(b, SpaceGear.ARES_CRYSTAL_CORE) >= 1, "each fighter got their own Core");
			SpaceMarkerBlockEntity be = (SpaceMarkerBlockEntity) level.getBlockEntity(abs);
			h.assertTrue(be.data().hasUUID("Colossus") && !be.data().getUUID("Colossus").equals(first[0]), "the marker re-armed and raised a new one");
			List<AresColossusEntity> alive = level.getEntitiesOfClass(AresColossusEntity.class, new AABB(abs).inflate(40), Entity::isAlive);
			h.assertTrue(alive.size() == 1, "only one Colossus at a time (" + alive.size() + ")");
			alive.forEach(Entity::discard);
			level.getServer().getPlayerList().remove(a);
			level.getServer().getPlayerList().remove(b);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void aresMarkerRaisesOnlyOneWhileItLives(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos rel = new BlockPos(4, 1, 4);
		h.setBlock(rel, SpaceBlocks.ARES_COLOSSUS_MARKER);
		BlockPos abs = h.absolutePos(rel);
		ServerPlayer p = survivalPlayer(h, new BlockPos(1, 1, 1));
		h.runAfterDelay(120, () -> {
			List<AresColossusEntity> raised = level.getEntitiesOfClass(AresColossusEntity.class, new AABB(abs).inflate(40), e -> abs.equals(e.home()));
			level.getServer().getPlayerList().remove(p);
			raised.forEach(Entity::discard);
			h.assertTrue(raised.size() == 1, "exactly one Colossus over six seconds with a player near: " + raised.size());
			h.assertTrue(level.getBlockState(abs).getValue(com.projecthero.mod.space.block.SpaceMarkerBlock.AWAKE), "the marker shows it is out");
			h.succeed();
		});
	}

	// ---------------------------------------------------------------- squad chests

	private static ChestBlockEntity squadChest(GameTestHelper h, BlockPos rel, long seed) {
		h.setBlock(rel, Blocks.CHEST);
		ChestBlockEntity be = (ChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(rel));
		be.setLootTable(VAULT, seed);
		return be;
	}

	private static String contents(SimpleContainer c) {
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < c.getContainerSize(); i++) {
			ItemStack s = c.getItem(i);
			b.append(s.isEmpty() ? "-" : s.getItem() + "x" + s.getCount()).append(',');
		}
		return b.toString();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceChestsRollPerSquadAndForSoloPlayers(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		ChestBlockEntity be = squadChest(h, new BlockPos(2, 1, 2), 12345L);
		h.assertTrue(be.getLootTable() == null && SquadLoot.isSquadChest(be), "the space table is taken off vanilla and kept per squad");
		h.assertTrue(SquadLoot.data(be).seed == 12345L, "with its seed");
		SquadManager sm = SquadManager.get(level.getServer());
		ServerPlayer a1 = h.makeMockServerPlayerInLevel(), a2 = h.makeMockServerPlayerInLevel(), b1 = h.makeMockServerPlayerInLevel(),
				solo = h.makeMockServerPlayerInLevel();
		Squad sa = sm.create("replay-a-" + UUID.randomUUID().toString().substring(0, 6), a1.getUUID());
		sm.addMember(sa, a2.getUUID());
		Squad sb = sm.create("replay-b-" + UUID.randomUUID().toString().substring(0, 6), b1.getUUID());
		try {
			SquadLootContainer ca = SquadLoot.open(be, a1);
			SquadLootContainer cb = SquadLoot.open(be, b1);
			SquadLootContainer cs = SquadLoot.open(be, solo);
			h.assertTrue(!ca.isEmpty() && !cb.isEmpty() && !cs.isEmpty(), "every squad gets loot");
			h.assertTrue(ca != cb && ca != cs && cb != cs, "three separate copies");
			h.assertTrue(SquadLoot.open(be, a2) == ca, "a squadmate sees the same copy");
			String before = contents(cb);
			for (int i = 0; i < ca.getContainerSize(); i++) {
				ca.removeItemNoUpdate(i); // squad A empties theirs
			}
			h.assertTrue(contents(cb).equals(before) && !cs.isEmpty(), "taking from one copy leaves the others alone");
			h.assertTrue(be.isEmpty(), "the chest's own inventory stays empty");
			h.assertTrue(SquadLoot.data(be).copies() == 3, "one roll per squad (and the solo player): " + SquadLoot.data(be).copies());
			// leaving the squad doesn't roll the chest again for them
			sm.removeMember(sa, a2.getUUID());
			h.assertTrue(SquadLoot.open(be, a2) == ca && SquadLoot.data(be).copies() == 3, "a player stays tied to the copy they first saw");
			// a new player joining squad B sees B's copy
			ServerPlayer b2 = h.makeMockServerPlayerInLevel();
			sm.addMember(sb, b2.getUUID());
			h.assertTrue(SquadLoot.open(be, b2) == cb, "a new squadmate sees their squad's copy");
			// saved and loaded with the chest
			CompoundTag tag = be.saveWithoutMetadata(level.registryAccess());
			ChestBlockEntity copy = new ChestBlockEntity(be.getBlockPos(), be.getBlockState());
			copy.loadWithComponents(tag, level.registryAccess());
			SquadLootData d = SquadLoot.data(copy);
			h.assertTrue(d != null && d.copies() == 3 && d.boundKey(b2.getUUID()) != null && copy.getLootTable() == null, "the copies survive a save");
			h.assertTrue(contents(d.copy(d.boundKey(b1.getUUID()))).equals(before), "with their items");
		} finally {
			sm.disband(sa);
			sm.disband(sb);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void ordinaryChestsStayVanilla(GameTestHelper h) {
		h.setBlock(new BlockPos(2, 1, 2), Blocks.CHEST);
		ChestBlockEntity be = (ChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(2, 1, 2)));
		h.assertFalse(SquadLoot.isSquadChest(be), "a placed chest is an ordinary chest");
		ResourceKey<net.minecraft.world.level.storage.loot.LootTable> dungeon = ResourceKey.create(Registries.LOOT_TABLE,
				net.minecraft.resources.ResourceLocation.withDefaultNamespace("chests/simple_dungeon"));
		be.setLootTable(dungeon, 7L);
		h.assertTrue(be.getLootTable() == dungeon && !SquadLoot.isSquadChest(be), "and vanilla tables stay vanilla");
		h.assertTrue(SquadLoot.isSquadTable(ResourceKey.create(Registries.LOOT_TABLE, ProjectHeroMod.id("chests/mars_city_home"))), "Mars city tables are squad tables");
		h.assertTrue(SquadLoot.isSquadTable(ResourceKey.create(Registries.LOOT_TABLE, ProjectHeroMod.id("chests/vault_tier1"))), "v0.18.7: Earth structure chests are too");
		h.assertFalse(SquadLoot.isSquadTable(ResourceKey.create(Registries.LOOT_TABLE, ProjectHeroMod.id("chests/finds/rooftop_stash"))), "world finds are not");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void hoppersCantDrainOrFillSquadChests(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos chestRel = new BlockPos(3, 2, 3);
		h.setBlock(chestRel.below(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
		ChestBlockEntity be = squadChest(h, chestRel, 99L);
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		SquadLootContainer mine = SquadLoot.open(be, p);
		String before = contents(mine);
		h.assertFalse(be.canPlaceItem(0, new ItemStack(Items.DIRT)), "the chest's own inventory refuses items");
		ItemStack left = HopperBlockEntity.addItem(new SimpleContainer(1), be, new ItemStack(Items.DIRT), Direction.UP);
		h.assertTrue(left.getCount() == 1 && be.isEmpty(), "a hopper can't push items in");
		h.runAfterDelay(60, () -> {
			HopperBlockEntity hopper = (HopperBlockEntity) level.getBlockEntity(h.absolutePos(chestRel.below()));
			h.assertTrue(hopper.isEmpty(), "the hopper under it took nothing");
			h.assertTrue(contents(mine).equals(before), "and the squad's copy is untouched");
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void explosionsSpareSquadChests(GameTestHelper h) {
		ChestBlockEntity be = squadChest(h, new BlockPos(3, 1, 3), 5L);
		ServerLevel level = h.getLevel();
		BlockPos at = be.getBlockPos();
		level.explode(null, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 1.5, 3f, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
		h.assertTrue(level.getBlockState(at).is(Blocks.CHEST) && SquadLoot.isSquadChest(level.getBlockEntity(at)), "the squad chest survives the blast");
		h.succeed();
	}

	// ---------------------------------------------------------------- the outpost's guards

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void outpostGuardsReturnAfterTheirDayOnlyWithNobodyNear(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos rel = new BlockPos(4, 1, 4);
		h.setBlock(rel, SpaceBlocks.PIRATE_SPAWNER_MARKER);
		BlockPos abs = h.absolutePos(rel);
		int oldRadius = AresArena.guardQuietRadiusForTest;
		AresArena.guardQuietRadiusForTest = 3; // other tests' players are further than this
		ServerPlayer p = survivalPlayer(h, new BlockPos(5, 1, 4)); // 1 block off: "near"
		SpaceMarkerBlockEntity be = (SpaceMarkerBlockEntity) level.getBlockEntity(abs);
		be.data().putBoolean("V2", true);
		be.data().putLong("RespawnAt", level.getGameTime() + 40);
		int[] stage = { 0 };
		long[] mark = { 0 };
		h.onEachTick(() -> {
			List<SpacePirateEntity> crew = level.getEntitiesOfClass(SpacePirateEntity.class, new AABB(abs).inflate(8));
			long now = level.getGameTime();
			switch (stage[0]) {
				case 0 -> { // timer over, but a player stands by: nobody comes
					if (now > be.data().getLong("RespawnAt") + 60) {
						h.assertTrue(crew.isEmpty(), "no guards while a player is near");
						p.teleportTo(level, abs.getX() + 20.5, abs.getY(), abs.getZ() + 0.5, 0f, 0f);
						stage[0] = 1;
					}
				}
				case 1 -> { // the player walks off: the crew is back
					if (crew.size() >= AresArena.OUTPOST_GUARDS) {
						crew.forEach(e -> e.hurt(level.damageSources().fellOutOfWorld(), 1000f));
						mark[0] = now;
						stage[0] = 2;
					}
				}
				case 2 -> { // all dead: the next crew waits one Minecraft day
					long at = be.data().getLong("RespawnAt");
					if (at > 0 && be.data().getList("Guards", 10).isEmpty()) {
						h.assertTrue(Math.abs(at - mark[0] - AresArena.GUARD_RESPAWN_TICKS) <= 40, "the next crew is a day away: " + (at - mark[0]));
						stage[0] = 3;
					}
				}
				default -> {
				}
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(stage[0] == 3, "stage " + stage[0]);
			AresArena.guardQuietRadiusForTest = oldRadius;
			level.getServer().getPlayerList().remove(p);
			level.getEntitiesOfClass(SpacePirateEntity.class, new AABB(abs).inflate(8)).forEach(Entity::discard);
		});
	}

	// ---------------------------------------------------------------- rover sites

	@GameTest(template = EMPTY_STRUCTURE)
	public void roverSiteRearmsADayAfterItsRoverLeaves(GameTestHelper h) {
		RoverData d = new RoverData();
		long site = net.minecraft.world.level.ChunkPos.asLong(3, -2);
		d.claim(site);
		h.assertTrue(d.claimed(site) && !d.rearmReady(site, 1_000_000L), "a claimed site with its wreck still there stays claimed");
		RoverData.Record r = d.create(UUID.randomUUID());
		r.site = site;
		d.release(r, 1000L);
		h.assertTrue(r.site == null, "the rover lets go of its site");
		h.assertFalse(d.rearmReady(site, 1000L + RoverWrecks.REARM_TICKS - 1), "not before a Minecraft day");
		h.assertTrue(d.rearmReady(site, 1000L + RoverWrecks.REARM_TICKS), "a new wreck may lie there after one");
		d.claim(site);
		h.assertFalse(d.rearmReady(site, 1_000_000L), "placing the new wreck uses the site again");
		// a wreck destroyed outright (/kill) starts its day at the next check
		RoverData.Record w = d.create(UUID.randomUUID());
		w.site = site;
		d.remove(w.id);
		h.assertFalse(d.rearmReady(site, 5000L), "the day starts now");
		h.assertFalse(d.rearmReady(site, 5000L + RoverWrecks.REARM_TICKS - 1), "and runs a full day");
		h.assertTrue(d.rearmReady(site, 5000L + RoverWrecks.REARM_TICKS), "then the site is ready");
		h.succeed();
	}

	// ---------------------------------------------------------------- the Sandworm's quiet spell

	@GameTest(template = EMPTY_STRUCTURE)
	public void sandwormQuietSpellIsPerPlayer(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		UUID fought = UUID.randomUUID(), elsewhere = UUID.randomUUID();
		WormHunt.ended(level, Set.of(fought));
		long step = WormHunt.quietUntil(fought) - level.getGameTime();
		h.assertTrue(step == SandwormConfig.noise().cooldownTicks, "the fighter gets the full quiet spell: " + step);
		h.assertTrue(WormHunt.quietUntil(elsewhere) == 0L, "a player on the other side of Mars doesn't");
		h.succeed();
	}
}
