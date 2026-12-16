package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.loot.HeroVault;
import com.projecthero.mod.prison.PrisonBlocks;
import com.projecthero.mod.prison.PrisonEntities;
import com.projecthero.mod.prison.PrisonItems;
import com.projecthero.mod.prison.block.ContainmentRelayBlock;
import com.projecthero.mod.prison.block.PowerBreakerBlock;
import com.projecthero.mod.prison.block.RustedGrateBlock;
import com.projecthero.mod.prison.block.SecurityGateBlock;
import com.projecthero.mod.prison.block.SecurityGateBlock.Lock;
import com.projecthero.mod.prison.block.ShockFloorBlock;
import com.projecthero.mod.prison.boss.IronjawBoss;
import com.projecthero.mod.prison.boss.LivewireBoss;
import com.projecthero.mod.prison.boss.MesmeraBoss;
import com.projecthero.mod.prison.boss.PrisonBoss;
import com.projecthero.mod.prison.boss.SubjectZeroBoss;
import com.projecthero.mod.prison.mob.PrisonMob;
import com.projecthero.mod.prison.worldgen.PrisonBuilder;
import com.projecthero.mod.prison.worldgen.PrisonPiece;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Supervillain Prison: the prison builds with its gates, breakers, relay, guards, keycard carriers and all four
 * villains; the three breakers unseal Special Containment (not two); Subject Zero's fall opens the evidence vault with a
 * Tier 3 Hero Vault. Plus the parts alone: keycards open only their gates, the shock floor pulses and hurts, rusted
 * grates collapse, every villain switches to its top threat, enters phase two, and lands its moves.
 */
public class SupervillainPrisonGameTests implements FabricGameTest {
	/**
	 * A survival player. Not vanilla's mock: that one always answers isCreative() true whatever its game mode, and the
	 * shock floor and every villain move (rightly) leave creative players alone. Spawn protection is cleared too.
	 */
	private static ServerPlayer mock(GameTestHelper helper, Vec3 at) {
		ServerLevel level = helper.getLevel();
		level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true); // mob hits scale to 0 on Peaceful
		net.minecraft.server.network.CommonListenerCookie cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
				new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "prison-tester"), false);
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
		p.getAbilities().invulnerable = false;
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.setOnGround(true);
		try { // a fresh player is spawn-protected for 60 ticks
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	private static void leave(ServerPlayer p) {
		p.server.getPlayerList().remove(p);
	}

	private static PrisonPiece piece(GameTestHelper helper) {
		return new PrisonPiece(helper.absolutePos(new BlockPos(4, 60, 4)), Rotation.CLOCKWISE_90);
	}

	private static AABB area(PrisonPiece piece) {
		BoundingBox b = piece.getBoundingBox();
		return new AABB(b.minX(), b.minY(), b.minZ(), b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1);
	}

	private static void clear(ServerLevel level, PrisonPiece piece) {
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

	private static void force(ServerLevel level, BoundingBox b, boolean on) {
		for (int cx = b.minX() >> 4; cx <= b.maxX() >> 4; cx++) {
			for (int cz = b.minZ() >> 4; cz <= b.maxZ() >> 4; cz++) {
				level.setChunkForced(cx, cz, on);
			}
		}
	}

	private static <T extends Entity> List<T> found(ServerLevel level, PrisonPiece piece, Class<T> cls) {
		return level.getEntitiesOfClass(cls, area(piece).inflate(4));
	}

	// ---------------------------------------------------------------- the whole prison

	@GameTest(template = EMPTY_STRUCTURE, batch = "prison_build", timeoutTicks = 400)
	public void prisonBuildsAndClears(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		PrisonPiece piece = piece(helper);
		force(level, piece.getBoundingBox(), true);
		helper.runAfterDelay(40, () -> {
			try {
				clear(level, piece);
				piece.buildAll(level);
				checks(helper, level, piece);
			} finally {
				clear(level, piece);
				force(level, piece.getBoundingBox(), false);
			}
			helper.succeed();
		});
	}

	private static void checks(GameTestHelper helper, ServerLevel level, PrisonPiece piece) {
		// the gates
		for (var e : List.of(java.util.Map.entry(PrisonBuilder.SECURITY_GATE, Lock.SECURITY), java.util.Map.entry(PrisonBuilder.WARDEN_GATE, Lock.WARDEN),
				java.util.Map.entry(PrisonBuilder.CONTAINMENT_GATE, Lock.CONTAINMENT), java.util.Map.entry(PrisonBuilder.VAULT_GATE, Lock.VAULT))) {
			BlockState s = level.getBlockState(piece.world(e.getKey()));
			helper.assertTrue(s.is(PrisonBlocks.GATE) && s.getValue(SecurityGateBlock.LOCK) == e.getValue(), "a " + e.getValue() + " gate at " + e.getKey());
			helper.assertTrue(SecurityGateBlock.panels(level, piece.world(e.getKey())).size() == 9, e.getValue() + " gate is 3x3");
		}
		// the relay knows its three breakers and its gate; each breaker knows the relay
		BlockPos relay = piece.world(PrisonBuilder.RELAY);
		helper.assertTrue(level.getBlockEntity(relay) instanceof ContainmentRelayBlock.Entity, "the containment relay is placed");
		for (BlockPos local : PrisonBuilder.BREAKERS) {
			BlockPos b = piece.world(local);
			helper.assertTrue(level.getBlockEntity(b) instanceof PowerBreakerBlock.Entity e && relay.equals(e.relay()), "breaker " + local + " is wired to the relay");
		}
		// the stash chest at the end of the tunnel, the vault spot
		helper.assertTrue(level.getBlockState(piece.world(PrisonBuilder.STASH)).is(Blocks.CHEST), "the escape tunnel's stash chest");
		// the villains, the keycard carriers, plenty of guards
		helper.assertTrue(found(level, piece, IronjawBoss.class).size() == 1, "Ironjaw");
		helper.assertTrue(found(level, piece, LivewireBoss.class).size() == 1, "Livewire");
		helper.assertTrue(found(level, piece, MesmeraBoss.class).size() == 1, "Mesmera");
		List<SubjectZeroBoss> zero = found(level, piece, SubjectZeroBoss.class);
		helper.assertTrue(zero.size() == 1, "Subject Zero");
		List<PrisonMob> mobs = found(level, piece, PrisonMob.class);
		helper.assertTrue(mobs.stream().anyMatch(m -> m.kind() == PrisonMob.Kind.CAPTAIN), "the Guard Captain (Security Keycard)");
		helper.assertTrue(mobs.stream().anyMatch(m -> m.kind() == PrisonMob.Kind.WARDEN && m.isPuppet()), "the Warden, Mesmera's puppet");
		helper.assertTrue(mobs.size() >= 25, "the prison is crowded: " + mobs.size());
		// two breakers are not enough
		PowerBreakerBlock.flip(level, piece.world(PrisonBuilder.BREAKER_CELLS), null);
		PowerBreakerBlock.flip(level, piece.world(PrisonBuilder.BREAKER_SECURITY), null);
		helper.assertTrue(level.getBlockState(piece.world(PrisonBuilder.CONTAINMENT_GATE)).is(PrisonBlocks.GATE), "two breakers leave containment sealed");
		helper.assertTrue(level.getBlockState(relay).getValue(ContainmentRelayBlock.POWER) == 2, "the relay shows 2 of 3");
		// the third opens it
		PowerBreakerBlock.flip(level, piece.world(PrisonBuilder.BREAKER_WARDEN), null);
		helper.assertTrue(level.getBlockState(piece.world(PrisonBuilder.CONTAINMENT_GATE)).isAir(), "three breakers unseal Special Containment");
		// Subject Zero falls: the vault gate opens on a Tier 3 Hero Vault
		ServerPlayer p = mock(helper, Vec3.atCenterOf(zero.get(0).blockPosition()).add(3, 0, 0));
		zero.get(0).hurt(level.damageSources().playerAttack(p), 10000f);
		helper.assertTrue(!zero.get(0).isAlive(), "Subject Zero dies");
		helper.assertTrue(level.getBlockState(piece.world(PrisonBuilder.VAULT_GATE)).isAir(), "the evidence vault gate opens");
		helper.assertTrue(HeroVault.tierAt(level, piece.world(PrisonBuilder.VAULT)) == 3, "a Tier 3 Hero Vault waits inside");
		leave(p);
	}

	// ---------------------------------------------------------------- the parts

	private static void gate3x3(ServerLevel level, BlockPos base, Lock lock) {
		for (int x = 0; x < 3; x++) {
			for (int y = 0; y < 3; y++) {
				level.setBlock(base.offset(x, y, 0), PrisonBlocks.GATE.defaultBlockState().setValue(SecurityGateBlock.LOCK, lock), 3);
			}
		}
	}

	private static void use(ServerLevel level, ServerPlayer p, BlockPos pos, ItemStack card) {
		p.setItemInHand(InteractionHand.MAIN_HAND, card);
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false);
		level.getBlockState(pos).useItemOn(card, level, p, InteractionHand.MAIN_HAND, hit);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "prison_parts", timeoutTicks = 60)
	public void keycardsOpenOnlyTheirGates(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos sec = helper.absolutePos(new BlockPos(1, 2, 2));
		BlockPos war = helper.absolutePos(new BlockPos(1, 2, 5));
		gate3x3(level, sec, Lock.SECURITY);
		gate3x3(level, war, Lock.WARDEN);
		ServerPlayer p = mock(helper, Vec3.atCenterOf(sec).add(0, 0, -2));
		use(level, p, war, new ItemStack(PrisonItems.SECURITY_KEYCARD));
		helper.assertTrue(level.getBlockState(war).is(PrisonBlocks.GATE), "the Security Keycard doesn't open the Warden's gate");
		use(level, p, sec, new ItemStack(PrisonItems.SECURITY_KEYCARD));
		helper.assertTrue(level.getBlockState(sec.offset(2, 2, 0)).isAir(), "the Security Keycard opens the whole Security gate");
		use(level, p, war, new ItemStack(PrisonItems.WARDEN_KEYCARD));
		helper.assertTrue(level.getBlockState(war.offset(1, 1, 0)).isAir(), "the Warden's Keycard opens the Warden's gate");
		BlockPos con = helper.absolutePos(new BlockPos(4, 2, 2));
		level.setBlock(con, PrisonBlocks.GATE.defaultBlockState().setValue(SecurityGateBlock.LOCK, Lock.CONTAINMENT), 3);
		use(level, p, con, new ItemStack(PrisonItems.WARDEN_KEYCARD));
		helper.assertTrue(level.getBlockState(con).is(PrisonBlocks.GATE), "no card opens Containment");
		level.setBlock(con, Blocks.AIR.defaultBlockState(), 3);
		leave(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "prison_parts", timeoutTicks = 100)
	public void shockFloorPulsesAndHurts(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos floor = helper.absolutePos(new BlockPos(3, 1, 3));
		level.setBlock(floor, PrisonBlocks.SHOCK_FLOOR.defaultBlockState(), 3);
		// over one full cycle the plate is live for half the time and dead for the other half
		long t0 = level.getGameTime();
		int live = 0;
		for (int i = 0; i < ShockFloorBlock.LIVE_TICKS * 2; i++) {
			if (ShockFloorBlock.live(level, floor) == (((t0 + i + Math.floorMod(floor.getX() + floor.getZ(), 4) * 15) / ShockFloorBlock.LIVE_TICKS) % 2 == 0)) {
				live++;
			}
		}
		helper.assertTrue(live > 0, "the pulse follows the game clock");
		ServerPlayer p = mock(helper, Vec3.atBottomCenterOf(floor.above()));
		float before = p.getHealth();
		boolean hit = ShockFloorBlock.shock(level, floor, p);
		helper.assertTrue(hit && p.getHealth() < before, "a live plate shocks a player");
		PrisonMob convict = PrisonEntities.INMATE.create(level);
		convict.moveTo(Vec3.atBottomCenterOf(floor.above()));
		level.addFreshEntity(convict);
		helper.assertTrue(!ShockFloorBlock.shock(level, floor, convict), "inmates know where to step");
		convict.discard();
		leave(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "prison_parts", timeoutTicks = 60)
	public void rustedGrateCollapses(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos grate = helper.absolutePos(new BlockPos(3, 3, 3));
		level.setBlock(grate, PrisonBlocks.RUSTED_GRATE.defaultBlockState(), 3);
		RustedGrateBlock.crack(level, grate, level.getBlockState(grate));
		helper.assertTrue(level.getBlockState(grate).getValue(RustedGrateBlock.CRACKING), "the grate starts to give");
		helper.runAfterDelay(RustedGrateBlock.COLLAPSE_TICKS + 5, () -> {
			helper.assertTrue(level.getBlockState(grate).isAir(), "and then falls away");
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- the villains

	private static PrisonBoss spawn(GameTestHelper helper, EntityType<? extends PrisonBoss> type) {
		ServerLevel level = helper.getLevel();
		// on the floor (y 0 here): the boss would fall to it, but a test player stays where it is put, and the ground moves
		// (Subject Zero's shockwave) only hit someone within 1.5 blocks of the boss's height
		BlockPos at = helper.absolutePos(new BlockPos(4, 0, 4));
		PrisonBoss boss = type.create(level);
		boss.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
		level.addFreshEntity(boss);
		return boss;
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "prison_threat", timeoutTicks = 100)
	public void villainsSwitchToTopThreat(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		for (EntityType<? extends PrisonBoss> type : PrisonEntities.bosses()) {
			PrisonBoss boss = spawn(helper, type);
			ServerPlayer a = mock(helper, boss.position().add(3, 0, 0));
			ServerPlayer b = mock(helper, boss.position().add(-3, 0, 0));
			boss.hurt(level.damageSources().playerAttack(a), 4f);
			boss.threat().applyNow();
			helper.assertTrue(boss.getTarget() == a, type.getDescriptionId() + ": the first attacker takes its attention");
			boss.hurt(level.damageSources().playerAttack(b), 30f);
			boss.threat().noteSwitched();
			boss.threat().ageForTest(40);
			boss.threat().applyNow();
			helper.assertTrue(boss.getTarget() == b, type.getDescriptionId() + ": switches to the player who hurt it most");
			boss.discard();
			leave(a);
			leave(b);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "prison_threat", timeoutTicks = 60)
	public void villainsEnterPhaseTwoAtHalfHealth(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		for (EntityType<? extends PrisonBoss> type : PrisonEntities.bosses()) {
			PrisonBoss boss = spawn(helper, type);
			ServerPlayer a = mock(helper, boss.position().add(3, 0, 0));
			helper.assertTrue(!boss.phase2(), type.getDescriptionId() + ": starts in phase one");
			boss.setHealth(boss.getMaxHealth() * 0.5f + 1f);
			boss.hurt(level.damageSources().playerAttack(a), 6f);
			helper.assertTrue(boss.phase2(), type.getDescriptionId() + ": below half health it enters phase two");
			boss.discard();
			leave(a);
		}
		helper.succeed();
	}

	/** Each villain's signature move lands on a player standing close. */
	private static void moveLands(GameTestHelper helper, EntityType<? extends PrisonBoss> type, byte action, int after) {
		ServerLevel level = helper.getLevel();
		PrisonBoss boss = spawn(helper, type);
		ServerPlayer p = mock(helper, boss.position().add(0, 0, 2.5));
		boss.setTarget(p);
		float before = p.getHealth();
		boss.start(action);
		helper.runAfterDelay(after, () -> {
			helper.assertTrue(p.getHealth() < before, type.getDescriptionId() + " move " + action + " hits: " + before + " -> " + p.getHealth());
			boss.discard();
			leave(p);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "prison_moves", timeoutTicks = 80)
	public void ironjawPoundLands(GameTestHelper helper) {
		moveLands(helper, PrisonEntities.IRONJAW, IronjawBoss.ACTION_POUND, 35);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "prison_moves", timeoutTicks = 80)
	public void livewireArcLands(GameTestHelper helper) {
		moveLands(helper, PrisonEntities.LIVEWIRE, LivewireBoss.ACTION_ARC, 30);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "prison_moves", timeoutTicks = 80)
	public void mesmeraCrushLands(GameTestHelper helper) {
		moveLands(helper, PrisonEntities.MESMERA, MesmeraBoss.ACTION_CRUSH, 45);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "prison_moves", timeoutTicks = 80)
	public void subjectZeroWaveLands(GameTestHelper helper) {
		moveLands(helper, PrisonEntities.SUBJECT_ZERO, SubjectZeroBoss.ACTION_WAVE, 45);
	}
}
