package com.projecthero.mod.gametest;

import java.util.List;
import java.util.function.Predicate;

import com.projecthero.mod.ghostgalleon.GalleonBlocks;
import com.projecthero.mod.ghostgalleon.GalleonEntityTypes;
import com.projecthero.mod.ghostgalleon.block.BarnacledGateBlock;
import com.projecthero.mod.ghostgalleon.block.CaptainsLockBlock;
import com.projecthero.mod.ghostgalleon.block.LooseCannonBlock;
import com.projecthero.mod.ghostgalleon.block.RottedDeckBlock;
import com.projecthero.mod.ghostgalleon.entity.GhostCaptainBoss;
import com.projecthero.mod.ghostgalleon.entity.GhostPirate;
import com.projecthero.mod.ghostgalleon.worldgen.GhostGalleonPiece;
import com.projecthero.mod.ghostgalleon.worldgen.GhostGalleonStructure;
import com.projecthero.mod.loot.HeroVault;
import com.projecthero.mod.loot.UnderwaterVaults;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Ghost Galleon Wreck: it builds (hull, the dry air pocket and cabin over flooded decks, the log-page chests, the lock and
 * portcullis, the traps, the secret room, the Tier 3 vault, the captain bound to his cabin, the crew); it is in the Tier 3 Locator and
 * underwater-dungeon tags; the lock lifts the portcullis on the third page and not before; a rotted deck collapses and drops the hung
 * cannons; Captain Vane switches to his top threat, his curse drains breath in steps, his roar makes him untouchable and starts phase 2.
 *
 * <p>Each test is its own batch; the wreck is built high above its test and everything is cleared after.
 */
public class GhostGalleonGameTests implements FabricGameTest {
	private static ServerPlayer survivor(GameTestHelper helper, Vec3 at) {
		ServerLevel level = helper.getLevel();
		net.minecraft.server.network.CommonListenerCookie cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
				new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "galleon-tester"), false);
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
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		return p;
	}

	private static void leave(GameTestHelper helper, ServerPlayer p) {
		helper.getLevel().getServer().getPlayerList().remove(p);
	}

	private static AABB area(BoundingBox b) {
		return new AABB(b.minX(), b.minY(), b.minZ(), b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1);
	}

	private static void clear(ServerLevel level, BoundingBox b) {
		AABB box = area(b).inflate(2);
		for (Entity e : level.getEntitiesOfClass(Entity.class, box.inflate(8), e -> !(e instanceof Player))) {
			e.discard();
		}
		BlockPos.betweenClosedStream(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))
				.forEach(p -> {
					if (!level.getBlockState(p).isAir()) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
					}
				});
	}

	private static int count(ServerLevel level, BoundingBox b, Predicate<BlockState> test) {
		int[] n = { 0 };
		BlockPos.betweenClosedStream(b).forEach(p -> {
			if (test.test(level.getBlockState(p))) {
				n[0]++;
			}
		});
		return n[0];
	}

	private static void platform(ServerLevel level, BlockPos centre, int r) {
		for (int x = -r; x <= r; x++) {
			for (int z = -r; z <= r; z++) {
				level.setBlockAndUpdate(centre.offset(x, -1, z), Blocks.STONE.defaultBlockState());
			}
		}
	}

	private static String tableOf(ServerLevel level, BlockPos p) {
		return level.getBlockEntity(p) instanceof RandomizableContainerBlockEntity c && c.getLootTable() != null ? c.getLootTable().location().getPath() : "";
	}

	/** The whole wreck: layout, wet and dry spots, puzzle pieces, traps, the vault, the crew and the captain; the tags. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "galleon_build", timeoutTicks = 400)
	public void galleonBuilds(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
		BlockPos origin = helper.absolutePos(new BlockPos(4, 60, 4));
		GhostGalleonPiece piece = new GhostGalleonPiece(origin, Rotation.CLOCKWISE_90, origin.getY() + 40);
		BoundingBox box = piece.getBoundingBox();
		clear(level, box);
		piece.buildAll(level);
		try {
			// the vault, the puzzle
			helper.assertTrue(HeroVault.tierAt(level, piece.world(GhostGalleonPiece.VAULT)) == 3, "a Tier 3 Hero Vault in the treasure room");
			helper.assertTrue(level.getBlockState(piece.world(GhostGalleonPiece.LOCK)).is(GalleonBlocks.CAPTAINS_LOCK), "the Captain's Lock by the portcullis");
			int gates = count(level, box, s -> s.is(GalleonBlocks.BARNACLED_GATE));
			helper.assertTrue(gates == 9, "a 3x3 Barnacled Portcullis (got " + gates + ")");
			helper.assertTrue(tableOf(level, piece.world(GhostGalleonPiece.GUN_DECK_PAGE_CHEST)).equals("chests/ghost_galleon/gun_deck"), "the gun deck's page chest");
			helper.assertTrue(tableOf(level, piece.world(GhostGalleonPiece.BRIG_PAGE_CHEST)).equals("chests/ghost_galleon/brig"), "the brig's page chest");
			helper.assertTrue(tableOf(level, piece.world(GhostGalleonPiece.CARGO_CHEST)).equals("chests/ghost_galleon/cargo"), "the secret cargo chest");
			helper.assertTrue(level.getBlockState(piece.world(GhostGalleonPiece.FALSE_HULL)).is(GalleonBlocks.FALSE_HULL), "the False Hull in front of it");
			// air pockets over flooded decks
			helper.assertTrue(level.getBlockState(piece.world(GhostGalleonPiece.HOLD_AIR)).isAir(), "the hold's air pocket");
			BlockPos holdWater = piece.world(GhostGalleonPiece.HOLD_AIR.getX(), 3, GhostGalleonPiece.HOLD_AIR.getZ());
			helper.assertTrue(level.getFluidState(holdWater).isSource(), "water in the bottom of the hold");
			helper.assertTrue(level.getBlockState(piece.world(GhostGalleonPiece.CABIN_AIR)).isAir(), "the dry captain's cabin");
			helper.assertTrue(level.getFluidState(piece.world(0, 10, 0)).isSource(), "the flooded gun deck");
			// traps
			helper.assertTrue(count(level, box, s -> s.is(GalleonBlocks.ROTTED_DECK)) == 18, "two 3x3 rotted deck patches");
			helper.assertTrue(count(level, box, s -> s.is(GalleonBlocks.LOOSE_CANNON) && s.getValue(LooseCannonBlock.HUNG)) == 2, "two cannons lashed under the beams");
			helper.assertTrue(count(level, box, s -> s.is(GalleonBlocks.LOOSE_CANNON) && !s.getValue(LooseCannonBlock.HUNG)) >= 8, "the gun deck's cannons");
			// the crew and the captain
			AABB all = area(box);
			List<GhostCaptainBoss> bosses = level.getEntitiesOfClass(GhostCaptainBoss.class, all);
			helper.assertTrue(bosses.size() == 1, "one Captain Vane (got " + bosses.size() + ")");
			helper.assertTrue(piece.world(GhostGalleonPiece.CAPTAIN).equals(bosses.get(0).home()), "bound to his cabin");
			int pirates = level.getEntitiesOfClass(GhostPirate.class, all).size();
			helper.assertTrue(pirates >= 8, "a ghost crew (got " + pirates + ")");
			int sailors = level.getEntitiesOfClass(Drowned.class, all, d -> d.getTags().contains(GhostGalleonPiece.SAILOR_TAG)).size();
			helper.assertTrue(sailors >= 5, "drowned sailors (got " + sailors + ")");
			// the tags
			var reg = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
			var holder = reg.getHolderOrThrow(GhostGalleonStructure.KEY);
			helper.assertTrue(holder.is(UnderwaterVaults.TAG), "listed as an underwater dungeon (the vault bonus)");
			helper.assertTrue(holder.is(TagKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath("projecthero", "locator/tier3"))),
					"found by the Tier 3 Locator");
		} finally {
			clear(level, box);
		}
		helper.succeed();
	}

	/** Two pages leave the portcullis down; the third lifts all of it. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "galleon_lock", timeoutTicks = 60)
	public void logPagesLiftPortcullis(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos lock = helper.absolutePos(new BlockPos(2, 2, 2));
		level.setBlockAndUpdate(lock, GalleonBlocks.CAPTAINS_LOCK.defaultBlockState());
		for (int x = 0; x < 3; x++) {
			for (int y = 0; y < 3; y++) {
				level.setBlockAndUpdate(lock.offset(x + 1, y, 1), GalleonBlocks.BARNACLED_GATE.defaultBlockState().setValue(BarnacledGateBlock.WATERLOGGED, y == 0));
			}
		}
		helper.assertTrue(CaptainsLockBlock.insertPage(level, lock, null) == 1, "one page in");
		helper.assertTrue(CaptainsLockBlock.insertPage(level, lock, null) == 2, "two pages in");
		helper.assertTrue(level.getBlockState(lock.offset(1, 0, 1)).is(GalleonBlocks.BARNACLED_GATE), "still shut with two");
		helper.assertTrue(CaptainsLockBlock.insertPage(level, lock, null) == 3, "the third page");
		for (int x = 0; x < 3; x++) {
			for (int y = 0; y < 3; y++) {
				helper.assertFalse(level.getBlockState(lock.offset(x + 1, y, 1)).is(GalleonBlocks.BARNACLED_GATE), "the portcullis is up");
			}
		}
		helper.assertTrue(level.getFluidState(lock.offset(1, 0, 1)).isSource(), "a waterlogged bar leaves water behind");
		helper.succeed();
	}

	/** A rotted deck patch gives way and the hung cannon over it drops. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "galleon_trap", timeoutTicks = 80)
	public void rottedDeckDropsCannons(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos deck = helper.absolutePos(new BlockPos(3, 2, 3));
		for (int x = -1; x <= 1; x++) {
			level.setBlockAndUpdate(deck.offset(x, 0, 0), GalleonBlocks.ROTTED_DECK.defaultBlockState());
		}
		BlockPos cannon = deck.above(4);
		level.setBlockAndUpdate(cannon.above(), Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(cannon, GalleonBlocks.LOOSE_CANNON.defaultBlockState().setValue(LooseCannonBlock.HUNG, true));
		helper.assertTrue(level.getBlockState(cannon).is(GalleonBlocks.LOOSE_CANNON), "a hung cannon stays put over open air");
		int fell = RottedDeckBlock.collapse(level, deck);
		helper.assertTrue(fell == 3, "the whole 3-block patch gives way (got " + fell + ")");
		helper.assertFalse(level.getBlockState(deck.offset(1, 0, 0)).is(GalleonBlocks.ROTTED_DECK), "no deck left");
		helper.assertFalse(level.getBlockState(cannon).is(GalleonBlocks.LOOSE_CANNON), "the cannon is cut loose");
		helper.assertTrue(!level.getEntitiesOfClass(FallingBlockEntity.class, new AABB(cannon).inflate(2)).isEmpty(), "and is falling");
		level.setBlockAndUpdate(cannon.above(), Blocks.AIR.defaultBlockState());
		helper.runAfterDelay(40, () -> {
			level.getEntitiesOfClass(FallingBlockEntity.class, new AABB(deck).inflate(8)).forEach(Entity::discard);
			BlockPos.betweenClosed(deck.offset(-2, -3, -2), deck.offset(2, 6, 2)).forEach(p -> {
				if (level.getBlockState(p).is(GalleonBlocks.LOOSE_CANNON)) {
					level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
				}
			});
			helper.succeed();
		});
	}

	/** Captain Vane: threat switching, the curse drains breath in steps, the roar (untouchable) opens phase 2, the crew summon. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "galleon_captain", timeoutTicks = 200)
	public void captainThreatCurseAndPhase(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
		BlockPos at = helper.absolutePos(new BlockPos(4, 30, 4));
		platform(level, at, 10);
		GhostCaptainBoss boss = GalleonEntityTypes.GHOST_CAPTAIN.create(level);
		boss.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
		boss.setHome(at);
		level.addFreshEntity(boss);
		ServerPlayer a = survivor(helper, Vec3.atBottomCenterOf(at).add(6, 0, 0));
		ServerPlayer b = survivor(helper, Vec3.atBottomCenterOf(at).add(-6, 0, 0));
		for (ServerPlayer s : new ServerPlayer[] { a, b }) {
			s.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 2000, 4, false, false));
		}
		boss.hurt(level.damageSources().playerAttack(a), 8f);
		boss.threat().applyNow();
		helper.assertTrue(boss.getTarget() == a, "the first attacker takes his attention");
		boss.hurt(level.damageSources().playerAttack(b), 60f);
		boss.threat().noteSwitched();
		boss.threat().ageForTest(40);
		boss.threat().applyNow();
		helper.assertTrue(boss.getTarget() == b, "he switches to the player who hurt him most");
		// the curse: breath drops by the drain every tick (in the air a player gets 4 back a tick)
		b.setAirSupply(b.getMaxAirSupply());
		boss.curse(b);
		helper.assertTrue(boss.isCursed(b), "the curse lands");
		int[] air = { b.getAirSupply() };
		helper.runAfterDelay(10, () -> {
			int now = b.getAirSupply();
			int lost = air[0] - now;
			// step sizes, not totals (CI ticks mock players differently): at least half the drain per tick net of air recovery
			helper.assertTrue(lost >= 10 * (GhostCaptainBoss.CURSE_DRAIN - 4) / 2, "the curse drains breath (lost " + lost + " in 10 ticks)");
			// the roar at half health: untouchable, then phase 2
			boss.setHealth(boss.getMaxHealth() * 0.5f - 1f);
		});
		helper.runAfterDelay(14, () -> {
			helper.assertTrue(boss.action() == GhostCaptainBoss.ROAR, "he roars at half health");
			float hp = boss.getHealth();
			helper.assertFalse(boss.hurt(level.damageSources().playerAttack(b), 20f), "untouchable while he roars");
			helper.assertTrue(boss.getHealth() == hp, "no damage taken mid-roar");
		});
		helper.runAfterDelay(60, () -> {
			helper.assertTrue(boss.secondPhase(), "phase 2 after the roar");
			int before = boss.crewNear();
			boss.start(GhostCaptainBoss.SUMMON);
			helper.runAfterDelay(30, () -> {
				helper.assertTrue(boss.crewNear() > before, "All Hands calls up Ghost Pirates");
				helper.assertTrue(boss.crewNear() <= GhostCaptainBoss.CREW_CAP, "never more than the cap");
				level.getEntitiesOfClass(Entity.class, new AABB(at).inflate(24), e -> e instanceof GhostPirate || e instanceof GhostCaptainBoss).forEach(Entity::discard);
				leave(helper, a);
				leave(helper, b);
				helper.succeed();
			});
		});
	}

}
