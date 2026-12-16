package com.projecthero.mod.gametest;

import java.util.List;
import java.util.function.Predicate;

import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.ghostrider.GhostRider;
import com.projecthero.mod.ghostrider.GhostRiderAbilities;
import com.projecthero.mod.ghostrider.GhostRiderConfig;
import com.projecthero.mod.hellgate.HellGateGuards;
import com.projecthero.mod.hellgate.block.BrittleBasaltBlock;
import com.projecthero.mod.hellgate.block.HellGateBlocks;
import com.projecthero.mod.hellgate.block.HellfireVentBlockEntity;
import com.projecthero.mod.hellgate.block.HiddenLatchBlock;
import com.projecthero.mod.hellgate.block.InfernalContractBlock;
import com.projecthero.mod.hellgate.block.InfernalGateBlock;
import com.projecthero.mod.hellgate.block.SoulChainAnchorBlock;
import com.projecthero.mod.hellgate.block.SoulChainAnchorBlockEntity;
import com.projecthero.mod.hellgate.entity.MephistoBoss;
import com.projecthero.mod.hellgate.item.HellGateItems;
import com.projecthero.mod.hellgate.item.TornContractItem;
import com.projecthero.mod.hellgate.worldgen.HellGateBuilder;
import com.projecthero.mod.hellgate.worldgen.HellGatePiece;
import com.projecthero.mod.loot.HeroVault;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Tier 4 dungeon, <b>Mephisto's Hell Gate</b> (Nether): it builds whole (contracts, gates, traps, vault seals, guards,
 * Mephisto); the contract puzzle (a wrong burn mends them all, the due ones open the throne door) and the secret latch; the
 * hellfire vents, soul-chain anchors and brittle basalt fire; Mephisto's shared threat table switches targets; his death opens
 * the hoard as Tier 4 vaults; the Ghost Rider bonus (multiplier, threat, Penance, drain backlash, the Torn Contract).
 *
 * <p>The Gate is built 60 blocks above each test (own slot, own batch), driven synchronously, and cleared after.
 */
public class HellGateGameTests implements FabricGameTest {
	/** Damage each test player was dealt (counted on the attempt: fresh players ignore hits for 3 s). */
	private static final java.util.Map<java.util.UUID, Float> HITS = new java.util.concurrent.ConcurrentHashMap<>();

	/** A survival player (vanilla's mock always answers isCreative() true, and the traps ignore creative players). */
	private static ServerPlayer survivor(GameTestHelper helper, BlockPos at, String name) {
		ServerLevel level = helper.getLevel();
		net.minecraft.server.network.CommonListenerCookie cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
				new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), name), false);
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
		try {
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			// dev names only: in production the HITS bookkeeping still counts attempts
		}
		return p;
	}

	private static void leave(GameTestHelper helper, ServerPlayer p) {
		HITS.remove(p.getUUID());
		helper.getLevel().getServer().getPlayerList().remove(p);
	}

	private static HellGatePiece build(GameTestHelper helper, int slot) {
		ServerLevel level = helper.getLevel();
		level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
		BlockPos origin = helper.absolutePos(new BlockPos(30 + slot * 64, 60, 24));
		HellGatePiece piece = new HellGatePiece(origin, Rotation.NONE);
		clear(level, piece);
		piece.buildAll(level);
		return piece;
	}

	private static AABB area(HellGatePiece piece) {
		BoundingBox b = piece.getBoundingBox();
		return new AABB(b.minX(), b.minY(), b.minZ(), b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1);
	}

	private static void clear(ServerLevel level, HellGatePiece piece) {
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

	private static int count(ServerLevel level, HellGatePiece piece, Predicate<BlockState> what) {
		AABB box = area(piece);
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX - 1, box.maxY - 1, box.maxZ - 1))) {
			if (what.test(level.getBlockState(p))) {
				n++;
			}
		}
		return n;
	}

	/** Full health and no hit cooldown, so the next hit lands and nobody dies mid-test. */
	private static void heal(ServerPlayer... ps) {
		for (ServerPlayer p : ps) {
			p.setHealth(p.getMaxHealth());
			p.invulnerableTime = 0;
			p.clearFire();
		}
	}

	/**
	 * Runs {@code body} once Mephisto is visible (a freshly built chunk's entities show up a few ticks late), then cleans up and
	 * succeeds; cleans up and fails if he never shows within 5 s, or if the body throws.
	 */
	private static void afterLordLoads(GameTestHelper helper, HellGatePiece piece, Runnable cleanup, java.util.function.Consumer<MephistoBoss> body) {
		int[] tries = { 0 };
		Runnable[] check = new Runnable[1];
		check[0] = () -> {
			MephistoBoss m = lord(helper.getLevel(), piece);
			if (m == null) {
				if (++tries[0] > 50) {
					cleanup.run();
					helper.fail("Mephisto never loaded at his throne");
				}
				helper.runAfterDelay(2, check[0]);
				return;
			}
			try {
				body.accept(m);
			} finally {
				cleanup.run();
			}
			helper.succeed();
		};
		check[0].run();
	}

	private static MephistoBoss lord(ServerLevel level, HellGatePiece piece) {
		List<MephistoBoss> lords = level.getEntitiesOfClass(MephistoBoss.class, area(piece), Entity::isAlive);
		return lords.isEmpty() ? null : lords.get(0);
	}

	// ================================================================ the whole Gate

	@GameTest(template = EMPTY_STRUCTURE, batch = "hellgate_build", timeoutTicks = 400)
	public void hellGateBuildsWhole(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		HellGatePiece piece = build(helper, 0);
		ServerPlayer watcher = survivor(helper, piece.lordHome().north(4), "hellgate-watcher"); // loads the throne's chunks
		watcher.getAbilities().invulnerable = true;
		afterLordLoads(helper, piece, () -> {
			leave(helper, watcher);
			clear(level, piece);
		}, m -> {
			helper.assertTrue(count(level, piece, s -> s.is(HellGateBlocks.CONTRACT)) == 6, "six infernal contracts");
			int due = 0;
			for (boolean e : piece.expired()) {
				due += e ? 1 : 0;
			}
			helper.assertTrue(due == 3, "exactly three debts have fallen due, got " + due);
			for (int k = 0; k < 6; k++) {
				BlockState s = level.getBlockState(piece.contracts().get(k));
				helper.assertTrue(s.is(HellGateBlocks.CONTRACT) && s.getValue(InfernalContractBlock.EXPIRED) == piece.expired()[k],
						"contract " + k + " carries its due/not-due mark");
			}
			helper.assertTrue(count(level, piece, s -> s.is(HellGateBlocks.VAULT_SEAL)) == 3, "three sealed hoard vaults");
			helper.assertTrue(count(level, piece, s -> s.is(HellGateBlocks.VENT)) >= 20, "a courtyard of hellfire vents");
			helper.assertTrue(count(level, piece, s -> s.is(HellGateBlocks.ANCHOR)) == HellGateBuilder.ANCHORS.length, "every soul-chain anchor");
			helper.assertTrue(count(level, piece, s -> s.is(HellGateBlocks.BRITTLE_BASALT)) >= 60, "a brittle bridge");
			helper.assertTrue(count(level, piece, s -> s.is(HellGateBlocks.LATCH)) == 1, "one hidden latch");
			for (InfernalGateBlock.Group g : InfernalGateBlock.Group.values()) {
				helper.assertTrue(count(level, piece, s -> s.is(HellGateBlocks.GATE) && s.getValue(InfernalGateBlock.GROUP) == g) >= 3, "a " + g + " gate");
			}
			helper.assertTrue(count(level, piece, s -> s.is(Blocks.LAVA)) >= 200, "lava moats and a lava lake");
			helper.assertTrue(level.getBlockState(piece.world(HellGateBuilder.LEDGER)).is(Blocks.LECTERN), "the Ledger of Debts lectern");
			helper.assertTrue(level.getBlockState(piece.world(HellGateBuilder.LECTERN_WARNING)).is(Blocks.LECTERN), "the Warning at the Gate lectern");
			helper.assertTrue(level.getBlockState(piece.world(HellGateBuilder.SECRET_CHEST)).is(Blocks.CHEST), "the secret room's chest");
			// the bridge's solid path really crosses
			for (int z = HellGateBuilder.BRIDGE_Z0; z <= HellGateBuilder.BRIDGE_Z1; z++) {
				boolean any = false;
				for (int x = -6; x <= 6; x++) {
					any |= HellGateBuilder.safe(x, z);
				}
				helper.assertTrue(any, "a safe step on bridge row " + z);
			}
			helper.assertTrue(m.home().equals(piece.lordHome()), "Mephisto waits at his throne");
			helper.assertTrue(m.getMaxHealth() >= 1100f - 0.1f && m.getArmorValue() >= 14 && m.isPersistenceRequired(), "a Tier 4 lord: 1100 HP, 14 armour, persistent");
			List<Mob> guards = level.getEntitiesOfClass(Mob.class, area(piece), e -> e.getTags().contains(HellGateGuards.TAG));
			helper.assertTrue(guards.size() >= 10, "demons and the damned hold the fortress (" + guards.size() + ")");
		});
	}

	// ================================================================ worldgen reach

	/** Vanilla only generates the parts of a structure within 8 chunks of its start chunk: the whole Gate must fit, every rotation. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "hellgate_reach")
	public void wholeGateFitsInsideTheStartChunksReach(GameTestHelper helper) {
		net.minecraft.world.level.ChunkPos start = new net.minecraft.world.level.ChunkPos(40, -25);
		for (Rotation rot : Rotation.values()) {
			BlockPos origin = com.projecthero.mod.hellgate.worldgen.HellGateStructure.originFor(start, rot, 50);
			BoundingBox box = HellGatePiece.box(origin, rot);
			int reach = 8;
			helper.assertTrue((box.minX() >> 4) >= start.x - reach && (box.maxX() >> 4) <= start.x + reach
					&& (box.minZ() >> 4) >= start.z - reach && (box.maxZ() >> 4) <= start.z + reach,
					"the Gate (" + box + ") stays within 8 chunks of its start chunk " + start + " at " + rot);
		}
		helper.succeed();
	}

	// ================================================================ the contracts and the secret room

	@GameTest(template = EMPTY_STRUCTURE, batch = "hellgate_puzzle", timeoutTicks = 400)
	public void contractsOpenTheThroneAndAWrongBurnMendsThem(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		HellGatePiece piece = build(helper, 1);
		ServerPlayer p = survivor(helper, piece.world(HellGateBuilder.LEDGER).south(4), "hellgate-signer");
		try {
			p.getAbilities().invulnerable = true;
			BlockPos throne = piece.world(HellGateBuilder.THRONE_GATE);
			helper.assertTrue(level.getBlockState(throne).is(HellGateBlocks.GATE), "the throne door starts shut");
			int right = -1, wrong = -1;
			for (int k = 0; k < 6; k++) {
				if (piece.expired()[k] && right < 0) {
					right = k;
				}
				if (!piece.expired()[k] && wrong < 0) {
					wrong = k;
				}
			}
			// burn one due debt, then one not yet due: everything mends
			BlockPos rp = piece.contracts().get(right);
			helper.assertTrue(InfernalContractBlock.interact(level, rp, level.getBlockState(rp), p) == InfernalContractBlock.SIGNED, "the first use signs it");
			helper.assertTrue(InfernalContractBlock.interact(level, rp, level.getBlockState(rp), p) == InfernalContractBlock.BURNED, "the second burns a due debt");
			BlockPos wp = piece.contracts().get(wrong);
			InfernalContractBlock.interact(level, wp, level.getBlockState(wp), p);
			InfernalContractBlock.interact(level, wp, level.getBlockState(wp), p);
			for (BlockPos c : piece.contracts()) {
				helper.assertTrue(level.getBlockState(c).getValue(InfernalContractBlock.STAGE) == InfernalContractBlock.UNSIGNED, "a wrong burn mends every contract");
			}
			helper.assertTrue(level.getBlockState(throne).is(HellGateBlocks.GATE), "the door stays shut after a wrong burn");
			// burn the three due debts: the door opens, the not-due ones stay
			for (int k = 0; k < 6; k++) {
				if (!piece.expired()[k]) {
					continue;
				}
				BlockPos c = piece.contracts().get(k);
				InfernalContractBlock.interact(level, c, level.getBlockState(c), p);
				InfernalContractBlock.interact(level, c, level.getBlockState(c), p);
			}
			helper.assertTrue(level.getBlockState(throne).isAir(), "every due debt burned opens the throne door");
			// the secret room: shut until the latch is pressed
			BlockPos secret = piece.world(HellGateBuilder.SECRET_GATE);
			helper.assertTrue(level.getBlockState(secret).is(HellGateBlocks.GATE), "the secret wall starts shut");
			helper.assertTrue(HiddenLatchBlock.press(level, piece.world(HellGateBuilder.LATCH), p) >= 3, "the latch opens the secret wall");
			helper.assertTrue(level.getBlockState(secret).isAir(), "the secret room is open");
		} finally {
			leave(helper, p);
			clear(level, piece);
		}
		helper.succeed();
	}

	// ================================================================ the traps

	@GameTest(template = EMPTY_STRUCTURE, batch = "hellgate_traps", timeoutTicks = 400)
	public void ventsAnchorsAndBrittleBasaltFire(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		HellGatePiece piece = build(helper, 2);
		ServerPlayer p = survivor(helper, piece.world(HellGateBuilder.LECTERN_WARNING), "hellgate-runner");
		try {
			// vents: a fixed 80-tick cycle, the jet window inside it, staggered across the courtyard
			BlockPos vent = null;
			AABB box = area(piece);
			for (BlockPos q : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX - 1, box.maxY - 1, box.maxZ - 1))) {
				if (level.getBlockState(q).is(HellGateBlocks.VENT)) {
					vent = q.immutable();
					break;
				}
			}
			helper.assertTrue(vent != null, "a vent to test");
			int jets = 0;
			for (long t = 0; t < HellfireVentBlockEntity.CYCLE; t++) {
				jets += HellfireVentBlockEntity.jetting(vent, t) ? 1 : 0;
			}
			helper.assertTrue(jets == HellfireVentBlockEntity.CYCLE - HellfireVentBlockEntity.JET_AT, "the jet lasts its window each cycle (" + jets + ")");
			helper.assertTrue(HellfireVentBlockEntity.offset(vent) != HellfireVentBlockEntity.offset(vent.east()), "neighbouring vents fire out of step");
			p.moveTo(Vec3.atBottomCenterOf(vent.above()));
			HITS.remove(p.getUUID());
			helper.assertTrue(HellfireVentBlockEntity.burn(level, vent) >= 1, "the jet catches a player standing in it");
			helper.assertTrue(HITS.getOrDefault(p.getUUID(), 0f) >= HellfireVentBlockEntity.DAMAGE - 0.01f && p.getRemainingFireTicks() > 0, "it burns and sets alight");
			// anchors: lash a survival player crossing the chain's line
			int[] a = HellGateBuilder.ANCHORS[0];
			BlockPos anchor = piece.world(new BlockPos(a[0], a[1], a[2]));
			BlockState as = level.getBlockState(anchor);
			helper.assertTrue(as.is(HellGateBlocks.ANCHOR), "the first anchor stands where listed");
			Direction facing = as.getValue(SoulChainAnchorBlock.FACING);
			helper.assertTrue(SoulChainAnchorBlockEntity.reach(level, anchor, facing) >= 3, "the anchor sees down the bridge");
			BlockPos inLine = anchor.relative(facing, 2).below();
			p.moveTo(Vec3.atBottomCenterOf(inLine));
			p.clearFire();
			HITS.remove(p.getUUID());
			helper.assertTrue(SoulChainAnchorBlockEntity.lash(level, anchor, as) == p, "the chain lashes the player in its line");
			helper.assertTrue(p.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "and slows them");
			// brittle basalt: shakes, falls away
			BlockPos brittle = null;
			for (int z = HellGateBuilder.BRIDGE_Z0; z <= HellGateBuilder.BRIDGE_Z1 && brittle == null; z++) {
				for (int x = -6; x <= 6; x++) {
					BlockPos q = piece.world(new BlockPos(x, 0, z));
					if (level.getBlockState(q).is(HellGateBlocks.BRITTLE_BASALT)) {
						brittle = q;
						break;
					}
				}
			}
			helper.assertTrue(brittle != null, "brittle basalt on the bridge");
			BrittleBasaltBlock.shake(level, brittle, level.getBlockState(brittle));
			helper.assertTrue(level.getBlockState(brittle).getValue(BrittleBasaltBlock.STAGE) == 1, "it shakes when stepped on");
			// its scheduled tick (driven here so the test does not wait on block ticks in far chunks)
			level.getBlockState(brittle).tick(level, brittle, level.getRandom());
			helper.assertTrue(level.getBlockState(brittle).getValue(BrittleBasaltBlock.STAGE) == 2
					&& level.getBlockState(brittle).getCollisionShape(level, brittle).isEmpty(), "then falls away");
		} finally {
			leave(helper, p);
			clear(level, piece);
		}
		helper.succeed();
	}

	// ================================================================ Mephisto: threat, moves, death

	@GameTest(template = EMPTY_STRUCTURE, batch = "hellgate_boss", timeoutTicks = 400)
	public void mephistoSwitchesTargetsAndHisDeathOpensTheHoard(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		HellGatePiece piece = build(helper, 3);
		BlockPos home = piece.lordHome();
		ServerPlayer a = survivor(helper, home.north(6), "hellgate-a");
		ServerPlayer b = survivor(helper, home.north(6).east(3), "hellgate-b");
		afterLordLoads(helper, piece, () -> {
			leave(helper, a);
			leave(helper, b);
			clear(level, piece);
		}, m -> {
			BossThreat t = m.threat();
			m.invulnerableTime = 0;
			m.hurt(level.damageSources().playerAttack(a), 20f);
			helper.assertTrue(m.awake(), "a hit wakes him");
			t.applyNow();
			helper.assertTrue(m.getTarget() == a, "the shared threat table takes the first attacker, got " + m.getTarget());
			t.ageForTest(BossThreat.SWITCH_LOCKOUT_TICKS);
			m.invulnerableTime = 0;
			m.hurt(level.damageSources().playerAttack(b), 80f);
			t.applyNow();
			helper.assertTrue(t.threatOf(b) > t.threatOf(a) * BossThreat.SWITCH_MARGIN && m.getTarget() == b,
					"a much bigger threat takes him (A " + t.threatOf(a) + ", B " + t.threatOf(b) + ", target " + m.getTarget() + ")");
			// moves: brands under the players, chains, a drain that heals him, summons capped
			m.startMove(MephistoBoss.MOVE_BRAND);
			m.stepForTest(1);
			helper.assertTrue(m.brands().size() >= 2, "a brand under each player (" + m.brands().size() + ")");
			m.stepForTest(MephistoBoss.BRAND_TICKS);
			heal(a, b);
			helper.assertTrue(m.lash(level) >= 1, "the chains catch a player");
			heal(a, b);
			m.setHealth(m.getMaxHealth() - 100f);
			float before = m.getHealth();
			helper.assertTrue(m.drainPulse(level) >= 1 && m.getHealth() > before, "Soul Drain heals him off the living");
			heal(a, b);
			int raised = m.summon(level, 6);
			helper.assertTrue(raised >= 1 && m.liveMinions() <= MephistoBoss.MAX_MINIONS, "he summons the damned, never past " + MephistoBoss.MAX_MINIONS);
			// half health: the True Form, immune while he rises
			m.setHealth((float) (MephistoBoss.MAX_HEALTH * 0.5) + 5f);
			m.invulnerableTime = 0;
			m.hurt(level.damageSources().playerAttack(a), 20f);
			helper.assertTrue(m.move() == MephistoBoss.MOVE_RISE, "half health: he sheds his mask");
			m.invulnerableTime = 0;
			helper.assertFalse(m.hurt(level.damageSources().playerAttack(a), 20f), "he can't be hurt while he rises");
			heal(a, b);
			m.stepForTest(MephistoBoss.RISE_TICKS + 1);
			helper.assertTrue(m.phase() == 2, "True Form");
			// death: the minions crumble, the hoard opens as Tier 4 vaults
			m.kill();
			helper.assertTrue(m.liveMinions() == 0, "his summons crumble with him");
			helper.assertTrue(level.getBlockState(piece.world(HellGateBuilder.VAULT_GATE)).isAir(), "the hoard gate opens");
			for (BlockPos v : piece.vaults()) {
				helper.assertTrue(HeroVault.tierAt(level, v) == 4, "a Tier 4 Dungeon Vault at " + v);
			}
		});
	}

	// ================================================================ the Ghost Rider tie-in

	@GameTest(template = EMPTY_STRUCTURE, batch = "hellgate_rider", timeoutTicks = 400)
	public void ghostRiderHurtsHimMostAndTearsHisContract(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		HellGatePiece piece = build(helper, 4);
		BlockPos home = piece.lordHome();
		GhostRider.testDayTime = 18000L; // the full Spirit rises by night
		ServerPlayer rider = survivor(helper, home.north(5), "hellgate-rider");
		ServerPlayer plain = survivor(helper, home.north(5).east(3), "hellgate-plain");
		afterLordLoads(helper, piece, () -> {
			GhostRider.revoke(rider);
			GhostRider.testDayTime = null;
			leave(helper, rider);
			leave(helper, plain);
			clear(level, piece);
		}, m -> {
			heal(rider, plain); // not invulnerable: the threat table skips invulnerable players
			helper.assertTrue(GhostRider.grant(rider), "the Spirit is granted");
			GhostRider.transform(rider);
			helper.assertTrue(GhostRider.transformed(rider), "the Rider is out");
			helper.assertTrue(MephistoBoss.riderMultiplier(rider) > 1.2f && MephistoBoss.riderMultiplier(plain) == 1f, "Rider hits count extra, others don't");
			m.invulnerableTime = 0;
			m.hurt(level.damageSources().playerAttack(plain), 10f);
			m.invulnerableTime = 0;
			m.hurt(level.damageSources().playerAttack(rider), 10f);
			helper.assertTrue(m.threat().threatOf(rider) > m.threat().threatOf(plain) * 1.4f,
					"he wants his Rider most (rider " + m.threat().threatOf(rider) + ", plain " + m.threat().threatOf(plain) + ")");
			helper.assertTrue(m.riders().contains(rider.getUUID()), "the Rider is remembered");
			// the Penance Stare: flat damage past the boss cap, and a stagger
			helper.assertTrue(GhostRiderAbilities.penanceDamage(rider, m) == MephistoBoss.PENANCE_DAMAGE, "the Penance Stare judges him in full");
			m.penance(rider);
			helper.assertTrue(m.staggered(), "the Stare staggers him");
			m.stepForTest(MephistoBoss.PENANCE_STAGGER + 1);
			// Soul Drain backfires on a Rider
			m.setHealth(m.getMaxHealth() - 200f);
			plain.moveTo(Vec3.atBottomCenterOf(home.south(30))); // out of range: only the Rider is near
			float before = m.getHealth();
			m.invulnerableTime = 0;
			HITS.remove(rider.getUUID());
			m.drainPulse(level);
			helper.assertTrue(m.getHealth() < before, "draining the Spirit burns him instead (" + before + " -> " + m.getHealth() + ")");
			helper.assertTrue(HITS.getOrDefault(rider.getUUID(), 0f) == 0f, "and the Rider is not drained");
			// his death: a Torn Contract for the Rider
			m.kill();
			ItemStack contract = ItemStack.EMPTY;
			for (int i = 0; i < rider.getInventory().getContainerSize(); i++) {
				if (rider.getInventory().getItem(i).is(HellGateItems.TORN_CONTRACT)) {
					contract = rider.getInventory().getItem(i);
				}
			}
			helper.assertTrue(!contract.isEmpty(), "the Rider gets a Torn Contract");
			for (int i = 0; i < plain.getInventory().getContainerSize(); i++) {
				helper.assertFalse(plain.getInventory().getItem(i).is(HellGateItems.TORN_CONTRACT), "only Riders get one");
			}
			GhostRider.setHellfire(rider, 0f);
			GhostRider.setVengeance(rider, 0f);
			helper.assertTrue(TornContractItem.invoke(rider, contract), "the Rider burns it");
			helper.assertTrue(GhostRider.hellfire(rider) >= GhostRiderConfig.HELLFIRE_MAX - 0.01f
					&& GhostRider.vengeance(rider) >= GhostRiderConfig.VENGEANCE_MAX - 0.01f, "full Hellfire and Vengeance");
			helper.assertFalse(TornContractItem.invoke(rider, contract), "then it smoulders for five minutes");
			helper.assertFalse(TornContractItem.invoke(plain, new ItemStack(HellGateItems.TORN_CONTRACT)), "only a Rider can burn it");
		});
	}
}
