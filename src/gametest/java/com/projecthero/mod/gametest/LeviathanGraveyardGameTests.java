package com.projecthero.mod.gametest;

import java.util.List;
import java.util.function.Predicate;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.leviathan.LeviathanEntityTypes;
import com.projecthero.mod.leviathan.LeviathanGuards;
import com.projecthero.mod.leviathan.LeviathanMod;
import com.projecthero.mod.leviathan.LeviathanState;
import com.projecthero.mod.leviathan.block.GlowNodeBlock;
import com.projecthero.mod.leviathan.block.LeviathanBlocks;
import com.projecthero.mod.leviathan.block.RiptideVentBlock;
import com.projecthero.mod.leviathan.block.RiptideVentBlockEntity;
import com.projecthero.mod.leviathan.entity.BoneLeviathanBoss;
import com.projecthero.mod.leviathan.entity.BoneSpearEntity;
import com.projecthero.mod.leviathan.entity.DrownedCultist;
import com.projecthero.mod.leviathan.worldgen.GraveyardBuilder;
import com.projecthero.mod.leviathan.worldgen.GraveyardPiece;
import com.projecthero.mod.loot.HeroVault;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 underwater Tier 4 dungeon, <b>Leviathan's Graveyard</b>: the structure is registered and tagged; it builds whole
 * (skull, neck, rib halls, heart cavern, the Litany nodes, the riptide vents, both reliquary seals, the secret vault, the
 * guards and the Bone Leviathan); the Litany solves in its order, a wrong node resets it, and the solved Litany opens the
 * skull's hatch; the vents surge on their cycle and push along their strip; the boss keeps a shared threat table and switches
 * targets, his moves hit, his rage at half health makes him immune, his summons stay under the cap, and his death clears the
 * graveyard and turns both reliquary seals into Tier 4 Dungeon Vaults.
 *
 * <p>The graveyard is built 60 blocks above each test (own batches, own slot), driven synchronously, and cleared after.
 */
public class LeviathanGraveyardGameTests implements FabricGameTest {
	private static final java.util.Map<java.util.UUID, Float> HITS = new java.util.concurrent.ConcurrentHashMap<>();

	/** A survival player (the vanilla mock is creative, and the graveyard leaves creative players alone). */
	private static ServerPlayer survivor(GameTestHelper helper, BlockPos at, boolean invulnerable) {
		ServerLevel level = helper.getLevel();
		net.minecraft.server.network.CommonListenerCookie cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
				new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "leviathan-tester"), false);
		ServerPlayer p = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation()) {
			@Override
			public boolean isSpectator() {
				return false;
			}

			@Override
			public boolean isCreative() {
				return false;
			}

			@Override
			public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
				HITS.merge(getUUID(), amount, Float::sum);
				return super.hurt(source, amount);
			}
		};
		net.minecraft.network.Connection connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
		new io.netty.channel.embedded.EmbeddedChannel(connection);
		level.getServer().getPlayerList().placeNewPlayer(connection, p, cookie);
		p.setGameMode(GameType.SURVIVAL);
		p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
		p.setOnGround(true);
		p.getAbilities().invulnerable = invulnerable;
		return p;
	}

	private static void leave(GameTestHelper helper, ServerPlayer p) {
		HITS.remove(p.getUUID());
		helper.getLevel().getServer().getPlayerList().remove(p);
	}

	/** Each test builds in its own slot (64 blocks apart along x) so its chunks are fresh. */
	private static GraveyardPiece build(GameTestHelper helper, int slot) {
		ServerLevel level = helper.getLevel();
		level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
		BlockPos origin = helper.absolutePos(new BlockPos(20 + slot * 64, 60, 14));
		GraveyardPiece piece = new GraveyardPiece(origin, Rotation.NONE);
		clear(level, piece);
		piece.buildAll(level);
		return piece;
	}

	private static AABB area(GraveyardPiece piece) {
		BoundingBox b = piece.getBoundingBox();
		return new AABB(b.minX(), b.minY(), b.minZ(), b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1);
	}

	private static void clear(ServerLevel level, GraveyardPiece piece) {
		AABB box = area(piece);
		for (Entity e : level.getEntitiesOfClass(Entity.class, box.inflate(8), e -> !(e instanceof Player))) {
			e.discard();
		}
		BlockPos.betweenClosedStream(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX - 1, box.maxY - 1, box.maxZ - 1))
				.forEach(p -> {
					if (!level.getBlockState(p).isAir()) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
					}
				});
	}

	private static int count(ServerLevel level, GraveyardPiece piece, Predicate<BlockState> what) {
		AABB box = area(piece);
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX - 1, box.maxY - 1, box.maxZ - 1))) {
			if (what.test(level.getBlockState(p))) {
				n++;
			}
		}
		return n;
	}

	private static BlockPos w(GraveyardPiece piece, BlockPos local) {
		return piece.world(local);
	}

	// ================================================================ registration

	@GameTest(template = EMPTY_STRUCTURE, batch = "leviathan_reg")
	public void structureIsRegisteredAndTagged(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
		ResourceKey<Structure> key = ResourceKey.create(Registries.STRUCTURE, LeviathanMod.STRUCTURE_ID);
		helper.assertTrue(structures.containsKey(key), "the leviathan_graveyard structure is registered");
		var holder = structures.getHolderOrThrow(key);
		helper.assertTrue(holder.is(TagKey.create(Registries.STRUCTURE, ProjectHeroMod.id("locator/tier4"))), "it is a Tier 4 locator target");
		helper.assertTrue(holder.is(TagKey.create(Registries.STRUCTURE, ProjectHeroMod.id("underwater_dungeons"))), "it is an underwater dungeon");
		helper.assertTrue(level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).containsKey(ProjectHeroMod.id("leviathan_graveyard")),
				"it has its own structure set");
		helper.assertTrue(LeviathanEntityTypes.CULTIST.is(net.minecraft.tags.EntityTypeTags.CAN_BREATHE_UNDER_WATER)
				&& LeviathanEntityTypes.BONE_LEVIATHAN.is(net.minecraft.tags.EntityTypeTags.CAN_BREATHE_UNDER_WATER), "cultists and the boss never drown");
		helper.succeed();
	}

	// ================================================================ the whole graveyard

	@GameTest(template = EMPTY_STRUCTURE, batch = "leviathan_build", timeoutTicks = 400)
	public void graveyardBuildsWhole(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		GraveyardPiece piece = build(helper, 0);
		try {
			AABB box = area(piece);
			helper.assertTrue(count(level, piece, s -> s.is(LeviathanBlocks.GLOW_NODE)) == GraveyardBuilder.NODES.length, "five glow nodes");
			helper.assertTrue(count(level, piece, s -> s.is(LeviathanBlocks.GLOW_NODE) && s.getValue(GlowNodeBlock.LIT)) == 0, "all dark at the start");
			helper.assertTrue(count(level, piece, s -> s.is(LeviathanBlocks.RIPTIDE_VENT)) == GraveyardBuilder.VENTS.length, "every riptide vent");
			helper.assertTrue(count(level, piece, s -> s.is(LeviathanBlocks.RELIQUARY_SEAL)) == 2, "two reliquary seals");
			helper.assertTrue(level.getBlockState(w(piece, GraveyardBuilder.HATCH)).is(LeviathanBlocks.BONE_SEAL), "the skull's hatch is sealed with bone");
			helper.assertTrue(count(level, piece, s -> s.is(Blocks.BONE_BLOCK)) >= 600, "a colossal skeleton (" + count(level, piece, s -> s.is(Blocks.BONE_BLOCK)) + " bone)");
			helper.assertTrue(count(level, piece, s -> s.is(Blocks.WATER)) >= 3000, "it lies under water");
			helper.assertTrue(level.getBlockState(w(piece, new BlockPos(0, 4, 14))).isAir(), "the skull chamber is an air pocket");
			helper.assertTrue(level.getBlockState(w(piece, new BlockPos(0, HEART_INSIDE_Y, GraveyardBuilder.HEART_Z + 4))).isAir(), "the heart cavern is an air pocket");
			helper.assertTrue(HeroVault.tierAt(level, w(piece, GraveyardBuilder.SECRET_VAULT)) == 4, "a Tier 4 vault hides in the secret chamber");
			for (int i = 0; i < GraveyardBuilder.MURAL_X.length; i++) {
				BlockState m = level.getBlockState(w(piece, new BlockPos(GraveyardBuilder.MURAL_X[i], 5, GraveyardBuilder.MURAL_Z)));
				helper.assertTrue(m.getBlock() instanceof net.minecraft.world.level.block.Block && !m.isAir(), "mural colour " + i);
			}
			// guards and boss
			List<Mob> guards = level.getEntitiesOfClass(Mob.class, box.inflate(4), LeviathanGuards::isGuard);
			helper.assertTrue(guards.size() >= 14, "at least 14 guards (got " + guards.size() + ")");
			helper.assertTrue(guards.stream().allMatch(Mob::isPersistenceRequired), "all persistent");
			helper.assertTrue(guards.stream().anyMatch(m -> m.getType() == EntityType.GUARDIAN), "sea creatures stand guard");
			helper.assertTrue(guards.stream().anyMatch(m -> m instanceof DrownedCultist c && c.kind() == DrownedCultist.Kind.PRIEST)
					&& guards.stream().anyMatch(m -> m instanceof DrownedCultist c && c.kind() == DrownedCultist.Kind.BONEMASK)
					&& guards.stream().anyMatch(m -> m instanceof DrownedCultist c && c.kind() == DrownedCultist.Kind.CULTIST), "cultists, bonemasks and tide priests");
			List<BoneLeviathanBoss> bosses = level.getEntitiesOfClass(BoneLeviathanBoss.class, box, Entity::isAlive);
			helper.assertTrue(bosses.size() == 1 && piece.bossHome().equals(bosses.get(0).home()), "one Bone Leviathan bound to the heart pool");
			helper.assertTrue(bosses.get(0).isPersistenceRequired() && !bosses.get(0).awake(), "persistent and asleep");
		} finally {
			clear(level, piece);
		}
		helper.succeed();
	}

	/** A y inside the heart cavern's air (its floor is at HEART_F). */
	private static final int HEART_INSIDE_Y = GraveyardBuilder.HEART_F + 3;

	// ================================================================ the Litany and the currents

	@GameTest(template = EMPTY_STRUCTURE, batch = "leviathan_puzzle", timeoutTicks = 400)
	public void litanyOpensTheHatchAndVentsSurge(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		GraveyardPiece piece = build(helper, 1);
		ServerPlayer p = survivor(helper, w(piece, new BlockPos(0, 1, 11)), true);
		try {
			List<BlockPos> nodes = piece.nodes();
			int[] litany = piece.litany();
			helper.assertTrue(litany.length == GraveyardBuilder.MURAL_X.length, "a three-node litany");
			// a decoy (not in the litany) resets and stings
			int decoy = -1;
			for (int i = 0; i < nodes.size() && decoy < 0; i++) {
				boolean used = false;
				for (int k : litany) {
					used |= k == i;
				}
				if (!used) {
					decoy = i;
				}
			}
			helper.assertTrue(decoy >= 0, "the litany leaves decoys");
			helper.assertTrue(GlowNodeBlock.touch(level, nodes.get(litany[0]), p) == GlowNodeBlock.Touch.LIT, "the first node lights");
			helper.assertTrue(GlowNodeBlock.touch(level, nodes.get(decoy), p) == GlowNodeBlock.Touch.WRONG, "a decoy is wrong");
			helper.assertTrue(count(level, piece, s -> s.is(LeviathanBlocks.GLOW_NODE) && s.getValue(GlowNodeBlock.LIT)) == 0, "and puts every node out");
			// out of order is wrong too
			helper.assertTrue(GlowNodeBlock.touch(level, nodes.get(litany[1]), p) == GlowNodeBlock.Touch.WRONG, "the second node first is wrong");
			for (int k = 0; k < litany.length; k++) {
				GlowNodeBlock.Touch t = GlowNodeBlock.touch(level, nodes.get(litany[k]), p);
				helper.assertTrue(t == (k == litany.length - 1 ? GlowNodeBlock.Touch.SOLVED : GlowNodeBlock.Touch.LIT), "litany step " + k + " -> " + t);
			}
			BlockState hatch = level.getBlockState(w(piece, GraveyardBuilder.HATCH));
			helper.assertFalse(hatch.is(LeviathanBlocks.BONE_SEAL), "the solved litany opens the hatch (" + hatch + ")");
			helper.assertTrue(GlowNodeBlock.touch(level, nodes.get(decoy), p) == GlowNodeBlock.Touch.ALREADY, "a solved litany stays solved");

			// the vents: a fixed cycle, a surge window, a push along their facing
			BlockPos vent = w(piece, GraveyardBuilder.VENTS[0]);
			Direction f = level.getBlockState(vent).getValue(RiptideVentBlock.FACING);
			int surging = 0;
			for (long t = 0; t < RiptideVentBlockEntity.CYCLE; t++) {
				if (RiptideVentBlockEntity.surging(vent, t)) {
					surging++;
				}
			}
			helper.assertTrue(surging == RiptideVentBlockEntity.SURGE, "each cycle surges for " + RiptideVentBlockEntity.SURGE + " ticks (" + surging + ")");
			helper.assertTrue(RiptideVentBlockEntity.surging(vent, 5) == RiptideVentBlockEntity.surging(vent, 5 + RiptideVentBlockEntity.CYCLE), "the cycle repeats");
			BlockPos in = vent.relative(f, 3);
			helper.assertTrue(RiptideVentBlockEntity.strip(vent, f).contains(Vec3.atCenterOf(in)), "the strip covers the corridor in front");
			p.setDeltaMovement(Vec3.ZERO);
			RiptideVentBlockEntity.push(p, f);
			Vec3 v1 = p.getDeltaMovement();
			double along1 = v1.x * f.getStepX() + v1.z * f.getStepZ();
			RiptideVentBlockEntity.push(p, f);
			Vec3 v2 = p.getDeltaMovement();
			double along2 = v2.x * f.getStepX() + v2.z * f.getStepZ();
			helper.assertTrue(Math.abs(along1 - RiptideVentBlockEntity.PUSH) < 1e-6 && Math.abs((along2 - along1) - RiptideVentBlockEntity.PUSH) < 1e-6,
					"a surge pushes a fixed step a tick (" + along1 + ", " + along2 + ")");
			for (int i = 0; i < 20; i++) {
				RiptideVentBlockEntity.push(p, f);
			}
			Vec3 v3 = p.getDeltaMovement();
			helper.assertTrue(v3.x * f.getStepX() + v3.z * f.getStepZ() <= RiptideVentBlockEntity.MAX_SPEED + 1e-6, "never past its top speed");
		} finally {
			leave(helper, p);
			clear(level, piece);
		}
		helper.succeed();
	}

	// ================================================================ the Bone Leviathan

	@GameTest(template = EMPTY_STRUCTURE, batch = "leviathan_boss", timeoutTicks = 400)
	public void bossThreatMovesRageAndClearing(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		LeviathanState.get(level).resetForTest();
		GraveyardPiece piece = build(helper, 2);
		BlockPos home = piece.bossHome();
		ServerPlayer a = survivor(helper, home.north(6).above(1), false);
		ServerPlayer b = survivor(helper, home.south(6).above(1), false);
		try {
			BoneLeviathanBoss boss = level.getEntitiesOfClass(BoneLeviathanBoss.class, area(piece), Entity::isAlive).get(0);
			// the shared threat table: records the attacker, wakes him, and switches to the bigger threat
			boss.hurt(level.damageSources().playerAttack(a), 6f);
			helper.assertTrue(boss.awake(), "a hit wakes him");
			helper.assertTrue(boss.threat().threatOf(a) > 0, "the shared threat table records the attacker");
			boss.threat().applyNow();
			helper.assertTrue(boss.getTarget() == a, "he turns on the first attacker");
			boss.threat().add(b, 200f);
			boss.threat().ageForTest(40); // past the switch lockout
			boss.threat().applyNow();
			helper.assertTrue(boss.getTarget() == b, "and switches to the bigger threat");
			// the Tier 4 hit cap
			float before = boss.getHealth();
			boss.invulnerableTime = 0;
			boss.hurt(level.damageSources().playerAttack(a), 500f);
			helper.assertTrue(before - boss.getHealth() <= BoneLeviathanBoss.HIT_CAP + 0.01f, "no hit takes more than " + BoneLeviathanBoss.HIT_CAP);

			// the bone-spear volley
			boss.setTarget(a);
			int spears = boss.spearsThrown;
			boss.startMove(BoneLeviathanBoss.MOVE_VOLLEY);
			boss.stepForTest(BoneLeviathanBoss.VOLLEY_TICKS + 1);
			helper.assertTrue(boss.spearsThrown >= spears + 5, "a volley throws at least five spears (" + (boss.spearsThrown - spears) + ")");
			helper.assertTrue(!level.getEntitiesOfClass(BoneSpearEntity.class, area(piece).inflate(16), Entity::isAlive).isEmpty(), "the spears fly");
			helper.assertTrue(boss.move() == BoneLeviathanBoss.MOVE_NONE, "the volley ends");

			// the jaw lunge: a straight strip in front of him
			Vec3 dir = Vec3.atBottomCenterOf(a.blockPosition()).subtract(boss.position()).multiply(1, 0, 1).normalize();
			helper.assertTrue(boss.inLungePath(level, dir).contains(a), "a player straight ahead is in the lunge path");
			helper.assertFalse(boss.inLungePath(level, dir).contains(b), "one behind him is not");

			// the whirlpool pulls a fixed step a tick
			helper.assertTrue(boss.whirlPull() > 0, "the whirlpool pulls");

			// summons stay under the cap
			int raised = boss.summon(level, 9);
			helper.assertTrue(raised >= 1 && boss.liveMinions() <= BoneLeviathanBoss.MAX_MINIONS, "he calls cultists, never past the cap (" + boss.liveMinions() + ")");

			// half health: rage, immune while it lasts, then phase 2 with the heart awake
			boss.setHealth((float) (BoneLeviathanBoss.MAX_HEALTH * 0.5) + 5f);
			boss.invulnerableTime = 0;
			boss.hurt(level.damageSources().playerAttack(a), 10f);
			helper.assertTrue(boss.move() == BoneLeviathanBoss.MOVE_RAGE, "half health: he rages");
			boss.invulnerableTime = 0;
			helper.assertFalse(boss.hurt(level.damageSources().playerAttack(a), 10f), "immune while he rages");
			boss.stepForTest(BoneLeviathanBoss.RAGE_TICKS + 1);
			helper.assertTrue(boss.phase() == 2 && boss.heartAwake(), "phase 2: the heart wakes");

			// death clears the graveyard, takes his summons with him and opens the reliquary
			Predicate<DrownedCultist> summoned = c -> c.isAlive() && !LeviathanGuards.isGuard(c);
			helper.assertTrue(!level.getEntitiesOfClass(DrownedCultist.class, area(piece).inflate(8), summoned).isEmpty(), "his summons are out");
			boss.kill();
			helper.assertTrue(LeviathanState.get(level).cleared(home), "his death marks the graveyard cleared");
			helper.assertTrue(level.getEntitiesOfClass(DrownedCultist.class, area(piece).inflate(8), summoned).isEmpty(), "his summons go with him");
			for (BlockPos v : piece.reliquary()) {
				helper.assertTrue(HeroVault.tierAt(level, v) == 4, "a Tier 4 Dungeon Vault at " + v);
			}
		} finally {
			leave(helper, a);
			leave(helper, b);
			clear(level, piece);
			LeviathanState.get(level).resetForTest();
		}
		helper.succeed();
	}
}
