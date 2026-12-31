package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.lost;
import static com.projecthero.mod.gametest.EraThreeTestKit.mob;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.wear;

import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.gametest.IronManSendHomeGameTests.Pad;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.ability.era1.EraThreeCommon;
import com.projecthero.mod.ironman.ability.era1.EraThreeLegion;
import com.projecthero.mod.ironman.ability.era1.LegionCalls;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraThree;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 (user): the Mk XIV's order calls whole suits off the wearer's Suit Platforms; they fight, and rack themselves afterwards. */
public class IronManLegionCallGameTests implements FabricGameTest {
	private static void rack(Pad pad, String suit, float charge) {
		for (ArmorItem.Type t : EraThreeTestKit.TYPES) {
			ItemStack st = new ItemStack(IronManItems.armor(suit, t));
			IronManEnergy.stampStack(st, IronManEnergy.capacity(suit) * charge, IronManEnergy.maxIntegrity(suit));
			pad.be().store(st);
		}
	}

	private static List<IronManSentryEntity> led(ServerPlayer p) {
		return EraThreeLegion.commanded(p, p.getUUID());
	}

	private static boolean order(ServerPlayer p, float yaw, float pitch) {
		p.setYRot(yaw);
		p.setYHeadRot(yaw);
		p.setXRot(pitch);
		com.projecthero.mod.ironman.TonyStark.state(p).abilityReadyAt.clear();
		return EraThreeCommon.cKeyForTests(p, 2);
	}

	/** Three of five racked suits come, the fit ones; looking up again sends all three home onto their racks. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1500, batch = "legion_call")
	public void threeRackedSuitsComeAndGoHome(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.LEGION);
		Pad[] pads = { Pad.of(h, p, 0, 200), Pad.of(h, p, 48, 200), Pad.of(h, p, -48, 200), Pad.of(h, p, 0, 248), Pad.of(h, p, 48, 248), Pad.of(h, p, -48, 248) };
		IronManSentinelGameTests.openAbove(h.getLevel(), p.blockPosition());
		String[] suits = { "mark_2", EraThree.SENTINEL, "mark_9", EraThree.LEGION, "mark_v", EraThree.WRAITH };
		for (int i = 0; i < 6; i++) {
			rack(pads[i], suits[i], i == 5 ? 0.02f : 0.9f);
		}
		h.assertTrue(order(p, 0f, -85f), "ordered");
		int[] step = { 0 };
		h.onEachTick(() -> EraThreeLegion.tickForTests(p));
		h.succeedWhen(() -> {
			if (step[0] == 0) {
				h.assertTrue(led(p).size() == 3, "three: " + led(p).size());
				h.assertTrue(pads[0].be().isEmptyPlatform() && pads[1].be().isEmptyPlatform() && pads[2].be().isEmptyPlatform(), "off their racks");
				h.assertTrue(pads[3].be().isFull() && pads[4].be().isFull() && pads[5].be().isFull(), "no second Legion, no Mk V, not the empty one");
				h.assertTrue(led(p).stream().noneMatch(IronManSentryEntity::joiningSquad), "with him");
				p.tickCount = 20;
				EraThreeLegion.tickForTests(p);
				var r = p.getAttached(ModAttachments.LEGION_ROSTER);
				h.assertTrue(r != null && r.mates().size() == 3 && r.mates().get(0).state() == 1, "on his HUD: " + r);
				h.assertTrue(order(p, 0f, -85f), "dismissed");
				h.assertTrue(led(p).isEmpty(), "no orders left");
				step[0] = 1;
			}
			for (int i = 0; i < 3; i++) {
				h.assertTrue(pads[i].be().isFull() && suits[i].equals(pads[i].be().storedSuitId()), suits[i] + " is back");
			}
			h.assertTrue(h.getLevel().getEntitiesOfClass(IronManSentryEntity.class, p.getBoundingBox().inflate(400), s -> s.isOwner(p)).isEmpty(), "none left over");
			for (Pad pad : pads) {
				pad.end();
			}
			leave(h, p);
		});
	}

	private static void next(GameTestHelper h, ServerPlayer p, com.projecthero.mod.ironman.ability.era1.LegionCalls.Up up, int count) {
		p.tickCount = 20;
		EraThreeLegion.tickForTests(p);
		var r = p.getAttached(ModAttachments.LEGION_ROSTER);
		h.assertTrue(r != null && r.up() == up.ordinal() && r.count() == count, "C looking up: " + up + " " + count + ", got " + r + " " + com.projecthero.mod.ironman.data.StarkPlatformRegistry.get(h.getLevel()).platformsFor(p.getUUID(), h.getLevel().dimension()).stream().map(e -> e.suitId() + " " + e.blockPos().subtract(p.blockPosition()).toShortString() + " " + e.ownedBy(p.getUUID())).toList());
	}

	/** The HUD says what C looking up does, and it does that: call in while there is one to be had, else send back; a walled-in suit doesn't block it. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200, batch = "legion_call")
	public void theHudNamesTheNextTap(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.LEGION);
		IronManSentinelGameTests.openAbove(h.getLevel(), p.blockPosition());
		Pad[] pads = { Pad.of(h, p, 0, 200), Pad.of(h, p, 48, 200) };
		rack(pads[0], "mark_2", 0.9f);
		next(h, p, com.projecthero.mod.ironman.ability.era1.LegionCalls.Up.CALL, 1);
		h.assertTrue(order(p, 0f, -85f), "ordered");
		int[] step = { 0 };
		h.onEachTick(() -> EraThreeLegion.tickForTests(p));
		h.succeedWhen(() -> {
			if (step[0] == 0) {
				h.assertTrue(led(p).size() == 1, "one");
				next(h, p, com.projecthero.mod.ironman.ability.era1.LegionCalls.Up.DISMISS, 1);
				rack(pads[1], EraThree.SENTINEL, 0.9f);
				h.getLevel().setBlockAndUpdate(pads[1].be().getBlockPos().above(), Blocks.STONE.defaultBlockState());
				h.getLevel().setBlockAndUpdate(pads[1].be().getBlockPos().above(2), Blocks.STONE.defaultBlockState());
				next(h, p, com.projecthero.mod.ironman.ability.era1.LegionCalls.Up.CALL, 1);
				h.assertTrue(order(p, 0f, -85f), "one more");
				step[0] = 1;
			}
			if (step[0] == 1) {
				h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraThreeLegion.waitingForTests(p) == 0, "it can't leave");
				h.assertTrue(pads[1].be().isFull() && led(p).size() == 1, "still racked");
				next(h, p, com.projecthero.mod.ironman.ability.era1.LegionCalls.Up.DISMISS, 1);
				h.assertTrue(order(p, 0f, -85f) && led(p).isEmpty(), "sent back");
				step[0] = 2;
			}
			h.assertTrue(pads[0].be().isFull(), "racked");
			for (int i = 1; i < 3; i++) {
				h.getLevel().setBlockAndUpdate(pads[1].be().getBlockPos().above(i), Blocks.AIR.defaultBlockState());
			}
			pads[0].end();
			pads[1].end();
			leave(h, p);
		});
	}

	/** Off with the Legion before its suit has lifted off, and after: racked either way. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200, batch = "legion_call")
	public void takingItOffSendsThemHome(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.LEGION);
		IronManSentinelGameTests.openAbove(h.getLevel(), p.blockPosition());
		Pad pad = Pad.of(h, p, 0, 320);
		rack(pad, EraThree.SENTINEL, 0.9f);
		h.assertTrue(order(p, 0f, -85f), "ordered");
		int[] step = { 0 };
		h.onEachTick(() -> EraThreeLegion.tickForTests(p));
		h.succeedWhen(() -> {
			if (step[0] == 0) {
				h.assertTrue(led(p).size() == 1 && led(p).get(0).distanceTo(p) < 200, "in the air");
				wear(p, "mark_2");
				step[0] = 1;
			}
			h.assertTrue(pad.be().isFull(), "racked");
			pad.end();
			leave(h, p);
		});
	}

	/** Saved in the squad, it has no order when it comes back: home. Its platform stays its own meanwhile. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "legion_call")
	public void savedInTheSquadItGoesHome(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.LEGION);
		BlockPos dock = p.blockPosition().offset(0, 0, 900);
		Pad pad = Pad.of(h, p, 0, 384);
		List<ItemStack> pieces = new java.util.ArrayList<>();
		for (ArmorItem.Type t : EraThreeTestKit.TYPES) {
			pieces.add(new ItemStack(IronManItems.armor("mark_2", t)));
		}
		IronManSentryEntity s = IronManSentryEntity.offPlatform(h.getLevel(), p, "mark_2", pieces, p.position().add(2, 0, 2), 500f, 400f, dock);
		s.setCommand(new EraThreeLegion.Command(EraThreeLegion.Kind.REGROUP, p.getUUID(), null, null, 0, 0L, null));
		CompoundTag tag = new CompoundTag();
		h.assertTrue(s.save(tag), "saved");
		s.discard();
		h.assertTrue(EntityType.loadEntityRecursive(tag, h.getLevel(), e -> e) instanceof IronManSentryEntity again && again.command() == null
				&& dock.equals(again.fromDock()) && again.goBackToRack(h.getLevel(), p) && pad.pos().equals(again.homeDock()), "home, to one that is there");
		pad.end();
		leave(h, p);
		h.succeed();
	}

	/** On open ground: they keep moving, hit what he fights, and leave the villager and the pet beside it alone. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 6000, batch = "legion_call")
	public void theyFightRoundTheirTarget(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.LEGION);
		Pad pad = Pad.of(h, p, 0, 480);
		for (BlockPos b : BlockPos.betweenClosed(pad.pos().offset(-16, -1, -16), pad.pos().offset(16, -1, 16))) {
			h.getLevel().setBlock(b, Blocks.STONE.defaultBlockState(), 2);
		}
		Vec3 o = Vec3.atBottomCenterOf(pad.pos().offset(0, 0, -8));
		p.teleportTo(o.x, o.y, o.z);
		IronManSentryEntity[] suits = new IronManSentryEntity[2];
		LivingEntity[] foe = new LivingEntity[2]; // the one to fight, and the villager beside it
		double[] way = { 0, 0 };
		Vec3[] was = new Vec3[2];
		h.onEachTick(() -> {
			for (int i = 0; i < 9 && h.getTick() % 40 == 1; i++) {
				LegionCalls.ticket(h.getLevel(), pad.pos().offset(i % 3 * 16 - 16, 0, i / 3 * 16 - 16));
			}
			for (int i = 0; i < 2 && suits[1] != null; i++) {
				way[i] += was[i] == null ? 0 : suits[i].position().distanceTo(was[i]);
				was[i] = suits[i].position();
			}
		});
		Runnable fought = () -> {
			Mob m = (Mob) foe[0];
			LivingEntity v = foe[1];
			h.assertTrue(lost(m) > 60, "they fight: " + lost(m));
			h.assertTrue(v.getHealth() == v.getMaxHealth() && p.getHealth() == p.getMaxHealth(), "and hit nobody else: " + v.getHealth());
			for (int i = 0; i < 2; i++) {
				h.assertTrue(way[i] > 15 && suits[i].distanceTo(m) < 16, "it keeps moving round it: " + way[i] + ", off " + suits[i].distanceTo(m));
			}
			for (Entity e : new Entity[] { suits[0], suits[1], m, v }) {
				e.discard();
			}
			pad.end();
			leave(h, p);
			h.succeed();
		};
		boolean[] begun = { false };
		long[] from = { Long.MAX_VALUE };
		h.onEachTick(() -> { // (where they fly to is chance: they get 700 ticks to cover the distance; one that stands still never does)
			if (h.getTick() >= from[0] && (Math.min(way[0], way[1]) > 15 || h.getTick() >= from[0] + 395)) {
				from[0] = Long.MAX_VALUE;
				fought.run();
			}
		});
		h.onEachTick(() -> {
			if (begun[0] || p.isRemoved()) {
				return;
			}
			for (int i = 0; i < 9; i++) { // (CI runs the ticks faster than land loads, and a suit stands still where it doesn't run)
				if (!h.getLevel().isPositionEntityTicking(pad.pos().offset(i % 3 * 16 - 16, 0, i / 3 * 16 - 16))) {
					return;
				}
			}
			begun[0] = true;
			for (int i = 0; i < 2; i++) {
				List<ItemStack> pieces = new java.util.ArrayList<>();
				String id = i == 0 ? EraThree.SENTINEL : "mark_2";
				for (ArmorItem.Type t : EraThreeTestKit.TYPES) {
					pieces.add(new ItemStack(IronManItems.armor(id, t)));
				}
				suits[i] = IronManSentryEntity.standAgain(p, id, pieces, o.add(i * 6 - 3, 0.9, 0), 0f, 400f);
				suits[i].setMode(IronManSentryEntity.REGULAR);
			}
			Mob m = mob(h, o.add(0, 0, 12));
			Villager v = EntityType.VILLAGER.create(h.getLevel());
			v.moveTo(o.x + 1.6, o.y, o.z + 12, 0f, 0f);
			v.setNoAi(true);
			h.getLevel().addFreshEntity(v);
			foe[0] = m;
			foe[1] = v;
			h.runAfterDelay(5, () -> h.assertTrue(order(p, 0f, 2f) && suits[0].command() != null && suits[1].command() != null, "sent in"));
			from[0] = h.getTick() + 305;
		});
	}
}
