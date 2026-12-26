package com.projecthero.mod.gametest;

import java.util.function.Consumer;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.HeroNames;
import com.projecthero.mod.hero.PowerSuppression;
import com.projecthero.mod.shangchi.RingColour;
import com.projecthero.mod.shangchi.RingConstructs;
import com.projecthero.mod.shangchi.ShangAbilityManager;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.item.TenRingsItem;
import com.projecthero.mod.shangchi.rings.Ring;
import com.projecthero.mod.shangchi.rings.RingShape;
import com.projecthero.mod.shangchi.rings.Rings;
import com.projecthero.mod.shangchi.rings.RingsState;
import com.projecthero.mod.shangchi.temple.MasterTrial;
import com.projecthero.mod.shangchi.temple.RingTempleBuilder;
import com.projecthero.mod.shangchi.temple.RingTemplePiece;
import com.projecthero.mod.shangchi.temple.RingTempleWorldgen;
import com.projecthero.mod.shangchi.temple.TempleMaster;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Shang-Chi (docs/SHANG_CHI_DESIGN.md): ten rings, always, and the temple's trial that never costs anybody anything. */
public class ShangChiGameTests implements FabricGameTest {
	/** A survival player (vanilla's own mock always answers isCreative() true, and the master turns creative players away). */
	private static ServerPlayer mock(GameTestHelper helper, double x, double z) {
		var level = helper.getLevel();
		var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "ring-tester"), false);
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
		var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
		new io.netty.channel.embedded.EmbeddedChannel(connection);
		level.getServer().getPlayerList().placeNewPlayer(connection, p, cookie);
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(x, 2.0, z));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.setOnGround(true);
		p.getAbilities().invulnerable = false;
		try { // a fresh mock player is spawn-protected
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	private static ServerPlayer shang(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 4.5, 2.5);
		helper.assertTrue(ShangChi.grant(p), "the grant works");
		return p;
	}

	private static Zombie zombie(GameTestHelper helper, double x, double z) {
		Zombie zb = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(x, 2.0, z));
		zb.getAttribute(Attributes.MAX_HEALTH).setBaseValue(140);
		zb.setHealth(140f);
		return zb;
	}

	private static void done(GameTestHelper helper, ServerPlayer p) {
		ShangChi.revoke(p);
		p.discard();
		helper.succeed();
	}

	/** Ten, each somewhere, and none in a shape that isn't there. */
	private static void ten(GameTestHelper helper, ServerPlayer p, String when) {
		RingsState s = Rings.peek(p);
		helper.assertTrue(RingsState.COUNT == 10, "ten rings");
		for (int i = 0; i < RingsState.COUNT; i++) {
			Ring r = s.ring(i);
			helper.assertTrue(r != null, "ring " + i + " is somewhere " + when);
			helper.assertTrue(r.mode() != Ring.SHAPE || s.shape(r.shape()) != null, "ring " + i + " belongs to a construct that is there " + when);
		}
		helper.assertTrue(Rings.onArms(p) >= 0 && Rings.onArms(p) <= 10, "no more than ten on his arms " + when);
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theTenRingsMakeHimShangChi(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 4.5, 4.5);
		com.projecthero.mod.adamwarlock.AdamWarlock.grant(p);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TenRingsItem.TEN_RINGS));
		TenRingsItem.TEN_RINGS.use(helper.getLevel(), p, InteractionHand.MAIN_HAND);
		helper.assertTrue(ShangChi.hasPower(p), "the rings give the power");
		helper.assertFalse(com.projecthero.mod.adamwarlock.AdamWarlock.hasPower(p), "and take the Primary's place");
		helper.assertTrue(p.getMainHandItem().isEmpty(), "they are on his arms now");
		helper.assertTrue(HeroNames.heroName(p) != null, "Shang-Chi on the name tag");
		helper.assertTrue(Rings.onArms(p) == 10, "ten on his arms: " + Rings.onArms(p));
		done(helper, p);
	}

	/** N: the ring colour is his own: kept in the save, through death and through losing the power; orange until he picks one. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theRingColourIsKept(GameTestHelper helper) {
		ServerPlayer p = shang(helper);
		helper.assertTrue(RingColour.of(p) == RingColour.ORANGE, "orange to begin with: " + Integer.toHexString(RingColour.of(p)));
		RingColour.pick(p, RingColour.BLUE);
		helper.assertTrue(RingColour.of(p) == RingColour.BLUE, "blue now: " + Integer.toHexString(RingColour.of(p)));
		helper.assertTrue(com.projecthero.mod.shangchi.data.ShangState.fromTag(ShangChi.state(p).toTag()).ringColour == RingColour.BLUE, "saved");
		net.minecraft.nbt.CompoundTag old = ShangChi.state(p).toTag();
		old.remove("ring_colour");
		helper.assertTrue(com.projecthero.mod.shangchi.data.ShangState.fromTag(old).ringColour == RingColour.ORANGE, "an older save has the film's orange");
		ShangChi.clearTransient(p);
		helper.assertTrue(RingColour.of(p) == RingColour.BLUE, "kept through death");
		ShangChi.revoke(p);
		helper.assertTrue(ShangChi.grant(p) && RingColour.of(p) == RingColour.BLUE, "kept when the power is lost and found again");
		RingColour.pick(p, 0x000000);
		float[] dark = RingColour.hsv(RingColour.of(p));
		helper.assertTrue(dark[2] > 0.3f, "never too dark to see: " + dark[2]);
		done(helper, p);
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
	public void thrownRingsAllComeBack(GameTestHelper helper) {
		ServerPlayer p = shang(helper);
		Zombie z = zombie(helper, 4.5, 6.5);
		ShangAbilityManager.handle(p, AbilitySlot.SLOT_2, true);
		ShangAbilityManager.handle(p, AbilitySlot.SLOT_2, false);
		boolean[] left = { false };
		helper.onEachTick(() -> {
			ten(helper, p, "in flight");
			left[0] |= Rings.onArms(p) < 10;
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(left[0], "they left his arms");
			helper.assertTrue(Rings.onArms(p) == 10, "all ten home: " + Rings.onArms(p));
			helper.assertTrue(z.getHealth() < 140f, "and hit on the way");
			ShangChi.revoke(p);
			p.discard();
		});
	}

	/** Every construct of the wheel, put away and changed for the next: ten rings throughout. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 400)
	public void everyConstructUsesTheSameTenRings(GameTestHelper helper) {
		ServerPlayer p = shang(helper);
		p.setYRot(0);
		zombie(helper, 4.5, 6.0);
		for (int k = 0; k < RingConstructs.COUNT; k++) {
			int what = k;
			helper.runAfterDelay(4 + 14L * k, () -> {
				ShangChi.clearCooldowns(p);
				RingConstructs.pick(p, what);
				ten(helper, p, "picking " + RingConstructs.IDS[what]);
			});
			helper.runAfterDelay(12 + 14L * k, () -> ten(helper, p, "with " + RingConstructs.IDS[what]));
		}
		helper.runAfterDelay(8 + 14L * RingConstructs.COUNT, () -> Rings.recall(p, 1));
		helper.runAfterDelay(20 + 14L * RingConstructs.COUNT, () -> helper.succeedWhen(() -> {
			helper.assertTrue(Rings.onArms(p) == 10, "all ten home: " + Rings.onArms(p));
			ShangChi.revoke(p);
			p.discard();
		}));
	}

	private void cutShort(GameTestHelper helper, String how, Consumer<ServerPlayer> cut) {
		ServerPlayer p = shang(helper);
		RingConstructs.pick(p, RingConstructs.PLATFORM);
		helper.runAfterDelay(8, () -> {
			helper.assertTrue(Rings.onArms(p) < 10, "the rings are out");
			cut.accept(p);
			helper.assertTrue(Rings.onArms(p) == 10, how + ": all ten on his arms at once, " + Rings.onArms(p));
			helper.assertTrue(Rings.peek(p).shape(RingShape.PLATFORM) == null, how + ": no construct left");
			done(helper, p);
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aNewWorldBringsTheRingsHome(GameTestHelper helper) {
		cutShort(helper, "dimension change", p -> net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.invoker()
				.afterChangeWorld(p, p.serverLevel(), p.serverLevel()));
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void deathBringsTheRingsHome(GameTestHelper helper) {
		cutShort(helper, "death", p -> net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.invoker().afterDeath(p, p.damageSources().generic()));
	}

	/** Too far to fly: the rings still come home, and none twice. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
	public void ringsLeftFarBehindComeHome(GameTestHelper helper) {
		ServerPlayer p = shang(helper);
		RingConstructs.pick(p, RingConstructs.BRIDGE);
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(Rings.onArms(p) < 10, "the bridge is out");
			p.setPos(p.position().add(0, 90, 0));
			Rings.recall(p, 1);
			ten(helper, p, "left behind");
			p.setNoGravity(true);
			helper.succeedWhen(() -> {
				helper.assertTrue(Rings.onArms(p) == 10, "all ten home: " + Rings.onArms(p));
				ShangChi.revoke(p);
				p.discard();
			});
		});
	}

	/** The bridge carries people and is gone when it ends. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theBridgeIsAFloorOnlyWhileItIsThere(GameTestHelper helper) {
		ServerPlayer p = shang(helper);
		p.setYRot(0);
		p.setXRot(0);
		RingConstructs.pick(p, RingConstructs.BRIDGE);
		helper.runAfterDelay(24, () -> {
			RingsState s = Rings.peek(p);
			helper.assertTrue(s.shape(RingShape.BRIDGE) != null, "a bridge");
			Vec3 on = s.ring(0).b();
			Zombie z = EntityType.ZOMBIE.create(helper.getLevel());
			z.setPos(on.x, on.y + 0.1, on.z);
			helper.assertFalse(RingConstructs.floors(z, z.getBoundingBox()).isEmpty(), "it carries anybody");
			Rings.reset(p);
			helper.assertTrue(RingConstructs.floors(z, z.getBoundingBox()).isEmpty(), "and is gone with its rings");
			done(helper, p);
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aBossIsHitButNotHeld(GameTestHelper helper) {
		ServerPlayer p = shang(helper);
		Zombie z = zombie(helper, 4.5, 5.5);
		helper.assertTrue(ShangChi.canHold(p, z), "a zombie can be grabbed");
		z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
		helper.assertFalse(ShangChi.canHold(p, z), "a boss can't");
		helper.assertTrue(ShangChi.hit(p, z, 5), "but it takes the hit");
		done(helper, p);
	}

	// ================================================================ the temple

	private static TempleMaster master(GameTestHelper helper) {
		TempleMaster m = helper.spawn(RingTempleWorldgen.MASTER, new BlockPos(4, 2, 6));
		m.settle(m.blockPosition(), 0, helper.absolutePos(new BlockPos(1, 2, 1)), helper.absolutePos(new BlockPos(6, 2, 6)));
		return m;
	}

	private static void leave(GameTestHelper helper, TempleMaster m, ServerPlayer... all) {
		m.discard();
		for (ServerPlayer p : all) {
			p.discard();
		}
		helper.succeed();
	}

	/** Nobody can hurt him before the fight; the first click only tells the rules. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theMasterTellsTheRulesFirst(GameTestHelper helper) {
		TempleMaster m = master(helper);
		ServerPlayer p = mock(helper, 4.5, 3.5);
		helper.assertFalse(m.hurt(p.damageSources().playerAttack(p), 10), "he turns blows aside");
		m.talk(p);
		helper.assertTrue(m.mode() == TempleMaster.WAITING && !MasterTrial.in(p), "only the rules so far");
		helper.runAfterDelay(12, () -> {
			m.talk(p);
			helper.assertTrue(m.mode() == TempleMaster.FIGHTING && MasterTrial.in(p), "the second click is a yes");
			helper.assertTrue(PowerSuppression.isSuppressed(p), "powers off");
			helper.assertTrue(MasterTrial.blocksPayload(p, com.projecthero.mod.ProjectHeroMod.id("ability_input")), "and the keys with them");
			leave(helper, m, p);
			helper.assertFalse(MasterTrial.in(p), "gone with him");
		});
	}

	/** A deadly blow: alive, healed, at the gate, everything still there. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void losingCostsNothing(GameTestHelper helper) {
		TempleMaster m = master(helper);
		ServerPlayer p = mock(helper, 4.5, 3.5);
		p.getInventory().setItem(5, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 7));
		m.enter(p);
		p.setHealth(1f);
		p.hurt(p.damageSources().mobAttack(m), 500f);
		helper.assertTrue(p.isAlive() && p.getHealth() == p.getMaxHealth(), "healed: " + p.getHealth());
		helper.assertTrue(p.getInventory().getItem(5).getCount() == 7, "nothing lost");
		helper.assertTrue(p.blockPosition().closerThan(helper.absolutePos(new BlockPos(1, 2, 1)), 1.8), "outside the gate");
		helper.assertFalse(MasterTrial.in(p), "out of the trial");
		helper.assertFalse(PowerSuppression.isSuppressed(p), "with their powers back");
		helper.assertTrue(m.mode() == TempleMaster.WAITING && m.getHealth() == m.getMaxHealth(), "and he waits for the next");
		leave(helper, m, p);
	}

	/** Beaten he doesn't die: the one who asked gets the rings, once, and he rests. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void winningGivesTheRingsOnce(GameTestHelper helper) {
		TempleMaster m = master(helper);
		ServerPlayer a = mock(helper, 3.5, 3.5), b = mock(helper, 5.5, 3.5), c = mock(helper, 2.5, 6.5);
		m.enter(a);
		m.enter(b);
		float full = m.getHealth();
		helper.assertFalse(m.hurt(c.damageSources().playerAttack(c), 10), "somebody outside the fight does nothing");
		m.hurt(a.damageSources().playerAttack(a), 5000);
		helper.assertTrue(full - m.getHealth() <= TempleMaster.MOST && m.getHealth() < full, "one blow, at most " + TempleMaster.MOST + ": " + m.getHealth());
		m.setHealth(2);
		m.invulnerableTime = 0;
		m.hurt(b.damageSources().playerAttack(b), 50);
		helper.assertTrue(m.isAlive() && m.mode() == TempleMaster.RESTING, "he yields");
		helper.assertTrue(a.getInventory().contains(new ItemStack(TenRingsItem.TEN_RINGS)), "the rings for the one who asked");
		helper.assertFalse(b.getInventory().contains(new ItemStack(TenRingsItem.TEN_RINGS)), "and only them");
		helper.assertFalse(MasterTrial.in(a) || MasterTrial.in(b), "the trial is over");
		m.talk(a);
		helper.assertTrue(m.mode() == TempleMaster.RESTING, "not again until he has rested");
		leave(helper, m, a, b, c);
	}

	/** Both hurt him: whoever does more becomes his target (the shared threat table). */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
	public void heGoesForWhoeverHurtsHimMost(GameTestHelper helper) {
		TempleMaster m = master(helper);
		ServerPlayer a = mock(helper, 2.5, 3.5), b = mock(helper, 6.5, 3.5);
		m.enter(a);
		m.enter(b);
		helper.assertTrue(m.getTarget() == a, "first the one who asked");
		m.hurt(b.damageSources().playerAttack(b), 20);
		helper.succeedWhen(() -> {
			helper.assertTrue(m.getTarget() == b, "then the one who hurts");
			m.discard();
			a.discard();
			b.discard();
		});
	}

	/** The whole temple in the sky: its master, his pedestal, a way in from the gate to the circle. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theTempleStands(GameTestHelper helper) {
		BlockPos origin = new BlockPos(helper.absolutePos(BlockPos.ZERO).getX(), 210, helper.absolutePos(BlockPos.ZERO).getZ());
		RingTemplePiece piece = new RingTemplePiece(origin, Rotation.NONE);
		piece.buildAll(helper.getLevel());
		var all = helper.getLevel().getEntitiesOfClass(TempleMaster.class, new AABB(origin).inflate(30));
		helper.assertTrue(all.size() == 1, "one master: " + all.size());
		TempleMaster m = all.get(0);
		helper.assertTrue(helper.getLevel().getBlockState(m.pedestal()).is(Blocks.CHISELED_POLISHED_BLACKSTONE), "the rings' pedestal");
		for (int z = RingTempleBuilder.GATE.getZ(); z <= RingTempleBuilder.MASTER.getZ(); z++) {
			for (int y = 1; y <= 2; y++) {
				BlockPos b = origin.offset(0, y, z);
				helper.assertTrue(helper.getLevel().getBlockState(b).getCollisionShape(helper.getLevel(), b).isEmpty(), "the way in is free at " + y + " " + z);
			}
			helper.assertFalse(helper.getLevel().getBlockState(origin.offset(0, 0, z)).isAir(), "and has a floor at " + z);
		}
		m.discard();
		for (BlockPos b : BlockPos.betweenClosed(origin.offset(-20, -20, -36), origin.offset(20, 26, 24))) {
			if (!helper.getLevel().getBlockState(b).isAir()) {
				helper.getLevel().setBlock(b, Blocks.AIR.defaultBlockState(), 2);
			}
		}
		helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(origin).inflate(40)).forEach(net.minecraft.world.entity.Entity::discard);
		var reg = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
		helper.assertTrue(reg.get(com.projecthero.mod.ProjectHeroMod.id("ten_rings_temple")) != null, "and it generates");
		helper.succeed();
	}
}
