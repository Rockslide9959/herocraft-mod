package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.tapH;
import static com.projecthero.mod.gametest.EraThreeTestKit.tony;

import java.util.List;

import com.projecthero.mod.gametest.IronManSendHomeGameTests.Pad;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.data.SuitOrders;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryDuty;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.SuitErrands;
import com.projecthero.mod.ironman.suit.SuitMenuOrders;
import com.projecthero.mod.ironman.suit.SuitStatus;
import com.projecthero.mod.network.SuitOrderPayload;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 (user), round two of the suit calls: the jobs a suit does by itself. */
public class IronManSuitJobsGameTests implements FabricGameTest {
	private static void order(ServerPlayer p, int action, String suit, int number, String text) {
		SuitErrands.takeLastSaid(p);
		SuitMenuOrders.handle(p, new SuitOrderPayload(action, suit, number, text));
	}

	private static List<IronManSentryEntity> theirs(ServerPlayer p) {
		return List.copyOf(p.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class), s -> !s.isRemoved() && s.isOwner(p)));
	}

	private static IronManSentryEntity open(GameTestHelper h, ServerPlayer p) {
		IronManSentryEntity s = park(h, p);
		IronManSentinelGameTests.openAbove(h.getLevel(), s.blockPosition());
		return s;
	}

	/** Saved where they stood, sent from the menu: it flies there, stands guard there and is still on it when it is loaded again. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void itFliesToAPlaceAndGuardsIt(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = open(h, p);
		Pad pad = Pad.of(h, p, 300, 40);
		BlockPos spot = pad.pos().offset(3, 0, 3);
		Vec3 home = p.position();
		p.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 90f, 0f);
		order(p, SuitOrderPayload.PLACE_SAVE, "", 0, "  Front gate  ");
		p.moveTo(home.x, home.y, home.z, 0f, 0f);
		h.assertTrue(SuitOrders.of(p).places().size() == 1 && SuitOrders.of(p).places().get(0).name().equals("Front gate"), "saved: " + SuitOrders.of(p).places());
		float charge = s.reactorCharge();
		order(p, SuitOrderPayload.PLACE_GO, EraThree.SENTINEL, 0, "Front gate");
		h.assertTrue(s.duty() != null && s.duty().under() && SuitStatus.state(s) == SuitStatus.State.GOING, "off it goes: " + SuitErrands.takeLastSaid(p));
		h.assertTrue(s.reactorCharge() < charge, "for a price");
		h.succeedWhen(() -> {
			h.assertTrue(s.position().distanceTo(Vec3.atBottomCenterOf(spot)) < 1.0 && !s.duty().under(), "there; it is " + s.position() + " " + s.tripForTests());
			h.assertTrue(SuitStatus.state(s) == SuitStatus.State.GUARDING && s.mode() == IronManSentryEntity.REGULAR, "on guard");
			CompoundTag saved = s.saveWithoutId(new CompoundTag());
			s.load(saved);
			h.assertTrue(s.duty() != null && s.duty().name().equals("Front gate") && !s.duty().under(), "and still is once it is loaded again");
			s.cycleMode(p);
			h.runAfterDelay(3, () -> h.assertTrue(s.duty() == null, "another order ends it"));
			s.discard();
			pad.end();
			leave(h, p);
		});
	}

	/** Off a platform it goes there too, and no more than one suit ever comes of it. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void aRackedSuitGoesToAPlaceToo(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Pad pad = Pad.of(h, p, 40, 300);
		pad.rack("mark_6");
		BlockPos spot = pad.pos().offset(-3, 0, 3);
		SuitOrders.change(p, o -> o.places(List.of(new SuitOrders.Place("Roof", net.minecraft.core.GlobalPos.of(h.getLevel().dimension(), spot), 0f))));
		order(p, SuitOrderPayload.PLACE_GO, "mark_6", 0, "Roof");
		h.onEachTick(() -> {
			if (!p.isRemoved()) {
				SuitErrands.tickPlayer(p);
				h.assertTrue(theirs(p).stream().mapToInt(IronManSentryEntity::pieceCount).sum() + pad.be().pieces().stream().filter(i -> !i.isEmpty()).count() == 4, "one suit, always");
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(theirs(p).size() == 1 && !theirs(p).get(0).duty().under(), "it stands there");
			h.assertTrue(theirs(p).get(0).position().distanceTo(Vec3.atBottomCenterOf(spot)) < 1.0 && theirs(p).get(0).fromDock() == null, "at the place, to stay");
			theirs(p).forEach(IronManSentryEntity::discard);
			leave(h, p);
			pad.end();
		});
	}

	/** Nearly empty: home, charged, and back to its post. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 3000)
	public void aLowSuitChargesAtHomeAndComesBack(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = open(h, p);
		Vec3 post = s.position();
		Pad pad = Pad.of(h, p, 60, 60);
		s.setEnergy(IronManEnergy.capacity(EraThree.SENTINEL) * 0.12f);
		int[] stage = { 0 };
		h.runAfterDelay(100, () -> {
			h.assertTrue(!s.isRemoved() && !s.homebound(), "not unless it was told to");
			order(p, SuitOrderPayload.GO_HOME_LOW, EraThree.SENTINEL, 1, "");
			s.setEnergy(IronManEnergy.capacity(EraThree.SENTINEL) * 0.12f);
			stage[0] = 1;
		});
		h.onEachTick(() -> {
			if (h.getTick() % 40 == 1 && !p.isRemoved()) { // (the platform only counts on land that is kept loaded)
				com.projecthero.mod.ironman.ability.era1.LegionCalls.ticket(h.getLevel(), pad.pos());
			}
			if (stage[0] == 1 && pad.be() != null && pad.be().isFull()) {
				h.assertTrue(SuitOrders.of(p).posts().containsKey(EraThree.SENTINEL), "it knows where it belongs");
				h.assertTrue(pad.be().suitEnergy() < IronManEnergy.capacity(EraThree.SENTINEL) * 0.5f, "empty as it was");
				pad.be().pieces().forEach(i -> IronManEnergy.stampStack(i, IronManEnergy.capacity(EraThree.SENTINEL) * 0.95f, IronManEnergy.maxIntegrity(EraThree.SENTINEL)));
				stage[0] = 2;
			}
			if (stage[0] > 0 && !p.isRemoved()) {
				SuitErrands.tickPlayer(p);
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(stage[0] == 2, "it went home to charge");
			List<IronManSentryEntity> now = theirs(p);
			h.assertTrue(now.size() == 1 && pad.be().pieces().stream().allMatch(net.minecraft.world.item.ItemStack::isEmpty), "one suit, off the platform again");
			h.assertTrue(now.get(0).duty() == null && now.get(0).position().distanceTo(post) < 1.5, "back at its post; it is " + now.get(0).position().distanceTo(post) + " off");
			h.assertTrue(SuitOrders.of(p).posts().isEmpty(), "and that is written off");
			now.forEach(IronManSentryEntity::discard);
			leave(h, p);
			pad.end();
		});
	}

	/** Nothing parked: a tap of H brings the favourite off its platform, without any gear; the one for this kind of place first. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void aTapBringsTheFavourite(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Pad pad = Pad.of(h, p, 0, 60), other = Pad.of(h, p, 60, 0);
		pad.rack(EraThree.SENTINEL);
		other.rack("mark_vii");
		h.assertTrue(SuitErrands.favourite(p) == null, "none picked, none comes");
		order(p, SuitOrderPayload.FAVOURITE, "mark_vii", 1, "");
		h.assertTrue(SuitErrands.favourite(p) == null, "that one is for the Nether");
		order(p, SuitOrderPayload.FAVOURITE, EraThree.SENTINEL, 0, "");
		h.assertTrue(EraThree.SENTINEL.equals(SuitErrands.favourite(p)), "the everyday one");
		tapH(p, false);
		h.onEachTick(() -> {
			if (!p.isRemoved()) {
				SuitErrands.tickPlayer(p);
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(theirs(p).size() == 1 && theirs(p).get(0).calledIn() && theirs(p).get(0).suitId().equals(EraThree.SENTINEL), "on its way: " + theirs(p));
			h.assertTrue(other.be().isFull(), "the other stays");
			theirs(p).forEach(IronManSentryEntity::discard);
			leave(h, p);
			pad.end();
			other.end();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void placesAreCheckedAndLimited(GameTestHelper h) {
		ServerPlayer p = tony(h);
		for (int i = 0; i < SuitOrders.MAX_PLACES + 2; i++) {
			order(p, SuitOrderPayload.PLACE_SAVE, "", 0, "Place " + i);
		}
		h.assertTrue(SuitOrders.of(p).places().size() == SuitOrders.MAX_PLACES && "places_full".equals(SuitErrands.takeLastSaid(p)), "eight, and a word about it");
		order(p, SuitOrderPayload.PLACE_SAVE, "", 0, "Place 0");
		h.assertTrue(SuitOrders.of(p).places().size() == SuitOrders.MAX_PLACES, "the same name moves it");
		order(p, SuitOrderPayload.PLACE_DROP, "", 0, "Place 0");
		order(p, SuitOrderPayload.PLACE_SAVE, "", 0, "A name that is a good deal too long for it");
		h.assertTrue(SuitOrders.of(p).places().get(SuitOrders.MAX_PLACES - 1).name().length() == SuitOrders.NAME_LENGTH, "cut to fit");
		order(p, SuitOrderPayload.PLACE_SAVE, "", 0, "   ");
		h.assertTrue(SuitOrders.of(p).places().size() == SuitOrders.MAX_PLACES, "no empty names");
		order(p, SuitOrderPayload.PLACE_GO, EraThree.SENTINEL, 0, "Place 1");
		h.assertTrue("not_here".equals(SuitErrands.takeLastSaid(p)), "a suit they don't have");
		SentryDuty duty = SentryDuty.back(BlockPos.ZERO, 0f, 0);
		h.assertTrue(duty.under() && duty.name().isEmpty(), "a way back has no name");
		leave(h, p);
		h.succeed();
	}
}
