package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.tony;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.projecthero.mod.gametest.IronManSendHomeGameTests.Pad;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.data.SuitOrders;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryCatch;
import com.projecthero.mod.ironman.entity.SentryDuty;
import com.projecthero.mod.ironman.gear.StarkGear;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.HouseParty;
import com.projecthero.mod.ironman.suit.SuitErrands;
import com.projecthero.mod.ironman.suit.SuitHold;
import com.projecthero.mod.ironman.suit.SuitMenuOrders;
import com.projecthero.mod.ironman.suit.SuitStatus;
import com.projecthero.mod.network.SuitOrderPayload;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 (user), round two of the suit calls: patrols, cargo, the House Party and coming down hard. */
public class IronManHousePartyGameTests implements FabricGameTest {
	private static void order(ServerPlayer p, int action, String suit, String text) {
		SuitErrands.takeLastSaid(p);
		SuitMenuOrders.handle(p, new SuitOrderPayload(action, suit, 0, text));
	}

	private static List<IronManSentryEntity> theirs(ServerPlayer p) {
		return List.copyOf(p.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class), s -> !s.isRemoved() && s.isOwner(p)));
	}

	private static void put(ServerPlayer p, BlockPos at) {
		p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
	}

	private static Container chest(Pad pad, ItemStack... in) {
		BlockPos at = pad.pos().east();
		pad.level().setBlockAndUpdate(at, Blocks.CHEST.defaultBlockState());
		Container c = (Container) pad.level().getBlockEntity(at);
		for (int i = 0; i < in.length; i++) {
			c.setItem(i, in[i]);
		}
		return c;
	}

	private static int count(Container c, Item item) {
		return c == null ? 0 : c.countItem(item);
	}

	private static int held(ItemStack chestplate, Item item) {
		return SuitHold.read(chestplate).stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
	}

	/** Points saved where they stood; round and round it goes, breaks off for a zombie, leaves the villager alone and goes on. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1600)
	public void itWalksItsRoundsAndFightsWhatItFinds(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		BlackPantherGameTests.noSpawnProtection(p);
		IronManSentryEntity s = park(h, p);
		IronManSentinelGameTests.openAbove(h.getLevel(), s.blockPosition());
		Pad pad = Pad.of(h, p, 120, 40);
		List<BlockPos> points = List.of(pad.pos().offset(-3, 0, -3), pad.pos().offset(3, 0, -3), pad.pos().offset(0, 0, 3));
		for (BlockPos b : points) {
			put(p, b);
			order(p, SuitOrderPayload.ROUTE_ADD, "", "Yard");
			h.assertTrue("point".equals(SuitErrands.takeLastSaid(p)), "saved");
			order(p, SuitOrderPayload.ROUTE_ADD, "", "Yard");
			h.assertTrue("point_near".equals(SuitErrands.takeLastSaid(p)), "not twice");
		}
		put(p, pad.pos().above());
		order(p, SuitOrderPayload.ROUTE_GO, EraThree.SENTINEL, "Yard");
		h.assertTrue(s.duty() != null && s.duty().job() == SentryDuty.Job.PATROL && SuitStatus.state(s) == SuitStatus.State.GOING, "off it goes: " + SuitErrands.takeLastSaid(p));
		Set<BlockPos> been = new HashSet<>();
		Zombie[] z = { null };
		Villager[] v = { null };
		boolean[] again = { false };
		h.onEachTick(() -> {
			if (h.getTick() % 40 == 1) {
				com.projecthero.mod.ironman.ability.era1.LegionCalls.ticket(h.getLevel(), pad.pos());
			}
			points.stream().filter(b -> s.position().distanceTo(Vec3.atBottomCenterOf(b)) < 0.7).forEach(been::add);
			if (z[0] == null && been.size() == 3) {
				been.clear();
				z[0] = EntityType.ZOMBIE.create(h.getLevel());
				z[0].moveTo(pad.pos().getX() + 3.5, pad.pos().getY(), pad.pos().getZ() + 2.5, 0f, 0f);
				z[0].setNoAi(true);
				z[0].setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
				h.getLevel().addFreshEntity(z[0]);
				v[0] = EntityType.VILLAGER.create(h.getLevel());
				v[0].moveTo(pad.pos().getX() + 1.5, pad.pos().getY(), pad.pos().getZ() + 3.5, 0f, 0f);
				v[0].setNoAi(true);
				h.getLevel().addFreshEntity(v[0]);
			} else if (z[0] != null && !z[0].isAlive() && !again[0]) {
				again[0] = true;
				been.clear();
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(z[0] == null || SuitStatus.state(s) == SuitStatus.State.PATROLLING || SuitStatus.state(s) == SuitStatus.State.FIGHTING, "on its rounds: " + SuitStatus.state(s));
			h.assertTrue(again[0], "it finishes the zombie; it has been to " + been.size() + ", the zombie is " + z[0]);
			h.assertTrue(been.size() == 3, "and walks on round all three");
			h.assertTrue(v[0].isAlive() && v[0].getHealth() == v[0].getMaxHealth(), "nothing for the villager");
			s.load(s.saveWithoutId(new CompoundTag()));
			h.assertTrue(s.duty().job() == SentryDuty.Job.PATROL && s.duty().name().equals("Yard"), "still on it when it is loaded again");
			s.discard();
			v[0].discard();
			pad.end();
			leave(h, p);
		});
	}

	/** Off its rack, out of the chest beside it, to its owner, home again; not one item more or less than there were. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void itFetchesWhatIsOnItsList(GameTestHelper h) {
		ServerPlayer p = tony(h);
		IronManSentinelGameTests.openAbove(h.getLevel(), p.blockPosition());
		Pad pad = Pad.of(h, p, 60, 100);
		pad.rack("mark_6");
		Container c = chest(pad, new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.DIRT, 64), new ItemStack(Items.IRON_INGOT, 40), new ItemStack(Items.BREAD, 10));
		order(p, SuitOrderPayload.FETCH, "mark_6", "");
		h.assertTrue("want_none".equals(SuitErrands.takeLastSaid(p)), "it asks for a list first");
		for (Item i : List.of(Items.IRON_INGOT, Items.BREAD)) {
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(i));
			order(p, SuitOrderPayload.WANT, "mark_6", "");
		}
		p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		h.assertTrue(SuitOrders.of(p).wanted().get("mark_6").size() == 2, "two kinds on it");
		order(p, SuitOrderPayload.FETCH, "mark_6", "");
		h.onEachTick(() -> {
			if (!p.isRemoved()) {
				SuitErrands.tickPlayer(p);
				int iron = count(c, Items.IRON_INGOT) + p.getInventory().countItem(Items.IRON_INGOT) + held(pad.be().pieces().get(1), Items.IRON_INGOT)
						+ theirs(p).stream().mapToInt(s -> held(s.stack(1), Items.IRON_INGOT)).sum();
				h.assertTrue(iron == 104, "iron, always 104: " + iron);
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(p.getInventory().countItem(Items.IRON_INGOT) == 104 && p.getInventory().countItem(Items.BREAD) == 10, "brought: " + SuitErrands.takeLastSaid(p));
			h.assertTrue(p.getInventory().countItem(Items.DIRT) == 0 && count(c, Items.DIRT) == 64, "only what is on the list");
			h.assertTrue(pad.be().isFull() && theirs(p).isEmpty(), "and home again");
			leave(h, p);
			pad.level().removeBlock(pad.pos().east(), false);
			pad.end();
		});
	}

	/** On its rack it empties into the chest beside it; what has no room stays in it; destroyed, it lies on the ground. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 3000)
	public void cargoIsNeverLostOrDoubled(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		s.hold(List.of(new ItemStack(Items.DIAMOND, 7), ItemStack.EMPTY, new ItemStack(Items.EMERALD, 3)));
		h.assertTrue(SuitHold.used(s.stack(1)) == 2 && held(s.stack(1), Items.DIAMOND) == 7, "in its hold");
		h.assertTrue(!SuitHold.fits(new ItemStack(Items.SHULKER_BOX)), "no box in a box");
		s.load(s.saveWithoutId(new CompoundTag()));
		h.assertTrue(held(s.stack(1), Items.DIAMOND) == 7, "saved with it");
		Pad pad = Pad.of(h, p, 40, 60);
		Container c = chest(pad);
		for (int i = 1; i < c.getContainerSize(); i++) {
			c.setItem(i, new ItemStack(Items.DIRT, 64));
		}
		pad.rack("mark_6");
		SuitHold.write(pad.be().pieces().get(1), List.of(new ItemStack(Items.GOLD_INGOT, 20), new ItemStack(Items.APPLE, 5)));
		s.hurt(p.damageSources().genericKill(), Float.MAX_VALUE);
		h.onEachTick(() -> { // (the platform only ticks on land that is kept loaded)
			if (h.getTick() % 40 == 1 && !p.isRemoved()) {
				com.projecthero.mod.ironman.ability.era1.LegionCalls.ticket(h.getLevel(), pad.pos());
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(count(c, Items.GOLD_INGOT) == 20 && held(pad.be().pieces().get(1), Items.GOLD_INGOT) == 0, "unloaded");
			h.assertTrue(held(pad.be().pieces().get(1), Items.APPLE) == 5, "no room: it keeps them");
			if (s.isRemoved()) {
				int d = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(s.blockPosition()).inflate(6)).stream().map(ItemEntity::getItem)
						.mapToInt(i -> i.is(Items.DIAMOND) ? i.getCount() : held(i, Items.DIAMOND)).sum();
				h.assertTrue(d == 7, "seven diamonds on the ground: " + d);
			}
			s.discard();
			leave(h, p);
			pad.level().removeBlock(pad.pos().east(), false);
			pad.end();
		});
	}

	/** Only with the gear on; off the racks and out of Sentry Mode they come; the gear off, it is over and everybody goes back where they were. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1400)
	public void thePartyComesAndGoes(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		Pad one = Pad.of(h, p, 60, 60), two = Pad.of(h, p, 60, 130);
		put(p, one.pos().offset(-3, 0, -3));
		IronManSentryEntity s = EraThreeTestKit.park(h, p);
		Vec3 post = s.position();
		one.rack("mark_6");
		two.rack("mark_vii");
		put(p, two.pos().offset(0, 0, 3));
		boolean[] all = { false }, begun = { false };
		h.onEachTick(() -> {
			if (begun[0] || !h.getLevel().isPositionEntityTicking(one.pos()) || !h.getLevel().isPositionEntityTicking(two.pos()) || h.getLevel().getEntity(s.getUUID()) == null) {
				com.projecthero.mod.ironman.ability.era1.LegionCalls.ticket(h.getLevel(), one.pos());
				com.projecthero.mod.ironman.ability.era1.LegionCalls.ticket(h.getLevel(), two.pos());
				return;
			}
			begun[0] = true;
			begin(h, p, s);
		});
		h.onEachTick(() -> {
			if (p.isRemoved() || !begun[0]) {
				return;
			}
			SuitErrands.tickPlayer(p);
			List<IronManSentryEntity> now = theirs(p);
			if (!all[0] && now.size() == 3 && now.stream().allMatch(x -> x.distanceTo(p) < 7 && SuitStatus.state(x) == SuitStatus.State.PARTY)) {
				all[0] = true;
				StarkGear.setGear(p, ItemStack.EMPTY);
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(all[0], "all three with them: " + theirs(p).stream().map(x -> x.suitId() + " " + (int) x.distanceTo(p)).toList());
			h.assertTrue(one.be().isFull() && two.be().isFull(), "two on their racks again");
			h.assertTrue(theirs(p).size() == 1 && s.position().distanceTo(post) < 1.5 && s.duty() == null, "the third back at its post, " + s.position().distanceTo(post) + " off");
			s.discard();
			leave(h, p);
			one.end();
			two.end();
		});
	}

	private static void begin(GameTestHelper h, ServerPlayer p, IronManSentryEntity s) {
		h.assertTrue(HouseParty.start(p) == 0, "not without the gear");
		StarkGear.setGear(p, new ItemStack(IronManItems.HOUSE_PARTY_PROTOCOL));
		h.assertTrue(StarkGear.hasParty(p) && !StarkGear.hasRepeaters(p), "one gear at a time");
		float charge = s.reactorCharge();
		order(p, SuitOrderPayload.PARTY, "", "");
		h.assertTrue("party_on".equals(SuitErrands.takeLastSaid(p)), "it is on");
		h.assertTrue(Math.abs(charge - s.reactorCharge() - IronManEnergy.capacity(EraThree.SENTINEL) * HouseParty.COST) < IronManEnergy.capacity(EraThree.SENTINEL) * 0.01f, "a quarter each");
		h.assertTrue(HouseParty.start(p) == 0 && HouseParty.running(p), "one at a time");
	}

	/** Sent into a fight it lands on them: they are hurt and thrown back, the villager beside them is not, and the ground stays whole. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 6000)
	public void itComesDownHardAmongEnemies(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		BlackPantherGameTests.noSpawnProtection(p);
		IronManSentryEntity s = park(h, p);
		IronManSentinelGameTests.openAbove(h.getLevel(), s.blockPosition());
		Pad pad = Pad.of(h, p, 40, 40);
		BlockPos spot = pad.pos().offset(2, 0, 2);
		Zombie z = EntityType.ZOMBIE.create(h.getLevel());
		z.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0f, 0f);
		z.setNoAi(true);
		z.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
		h.getLevel().addFreshEntity(z);
		Villager v = EntityType.VILLAGER.create(h.getLevel());
		v.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() - 1.5, 0f, 0f);
		v.setNoAi(true);
		h.getLevel().addFreshEntity(v);
		SuitOrders.change(p, o -> o.places(List.of(new SuitOrders.Place("Yard", GlobalPos.of(h.getLevel().dimension(), spot), 0f))));
		boolean[] hit = { false }, sent = { false };
		h.onEachTick(() -> { // (CI runs the ticks faster than land loads: the way there is kept loaded, and it is sent once it is)
			if (h.getTick() % 40 == 1) {
				for (int i = 0; i < 27; i++) { // (every chunk on the way and beside it: it stands still for good in one that doesn't run)
					com.projecthero.mod.ironman.ability.era1.LegionCalls.ticket(h.getLevel(), BlockPos.containing(p.position().lerp(Vec3.atCenterOf(spot), i / 3 / 8.0)).offset(i % 3 * 16 - 16, 0, 0));
				}
			}
			for (int i = 0; i < 27 && !sent[0]; i++) {
				if (!h.getLevel().isPositionEntityTicking(BlockPos.containing(p.position().lerp(Vec3.atCenterOf(spot), i / 3 / 8.0)).offset(i % 3 * 16 - 16, 0, 0))) {
					return;
				}
			}
			if (!sent[0]) {
				sent[0] = true;
				order(p, SuitOrderPayload.PLACE_GO, EraThree.SENTINEL, "Yard");
			}
			hit[0] |= s.duty() != null && s.duty().under() && z.getHealth() < z.getMaxHealth();
		});
		h.succeedWhen(() -> {
			h.assertTrue(hit[0], "it lands on the zombie; sent " + sent[0] + ", it is " + (int) s.position().distanceTo(z.position()) + " off, zombie " + z.getHealth() + " " + z.position() + ", at " + s.position() + " phase " + s.phase() + " job " + (s.duty() == null ? null : s.duty().job()) + " waits " + s.waitingOutside() + ", under " + (s.duty() != null && s.duty().under()));
			h.assertTrue(v.getHealth() == v.getMaxHealth(), "not on the villager");
			for (BlockPos b : BlockPos.betweenClosed(pad.pos().offset(-4, -1, -4), pad.pos().offset(4, -1, 4))) {
				h.assertTrue(h.getLevel().getBlockState(b).is(Blocks.STONE), "the ground stays whole");
			}
			z.discard();
			v.discard();
			s.discard();
			pad.end();
			leave(h, p);
		});
	}

	/** Each of the three catches ends the right way up, and starts and ends on the straight line. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theThreeCatchesEndUpright(GameTestHelper h) {
		for (int m = 0; m < SentryCatch.MOVES; m++) {
			float end = SentryCatch.pitch(true, 200, 20, false, m);
			h.assertTrue(Math.abs(end % 360f) < 0.01f, m + " ends upright: " + end);
			h.assertTrue(Math.abs(SentryCatch.pitch(false, 20, 20, false, m) - SentryCatch.pitch(true, 0, 20, false, m)) < 0.01f, m + ": no jump when it starts to close");
			h.assertTrue(SentryCatch.detour(m, 0, 40f).length() < 0.001 && SentryCatch.detour(m, 1, 40f).length() < 0.001, m + " begins and ends on the line");
		}
		h.succeed();
	}
}
