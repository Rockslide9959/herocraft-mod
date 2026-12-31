package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.tony;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.projecthero.mod.gametest.IronManSendHomeGameTests.Pad;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.ability.era1.LegionCalls;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryDuty;
import com.projecthero.mod.ironman.entity.SentryFall;
import com.projecthero.mod.ironman.gear.StarkGear;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.HouseParty;
import com.projecthero.mod.ironman.suit.PartyWear;
import com.projecthero.mod.ironman.suit.SuitErrands;
import com.projecthero.mod.ironman.suit.SuitStatus;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.entity.EntityTypeTest;

/** v0.18.11 (user): a House Party goes on until it is ended or nobody stands; who falls lies there and is brought home, never lost or doubled. */
public class IronManPartyFallGameTests implements FabricGameTest {
	private static final String[] SUITS = { "mark_6", "mark_vii", "mark_9" };

	private static List<IronManSentryEntity> theirs(ServerPlayer p) {
		return List.copyOf(p.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class), s -> !s.isRemoved() && s.isOwner(p)));
	}

	/** One party: its racks, its owner in the middle, and every tick a count of all the pieces. */
	private static final class Scene {
		final GameTestHelper h;
		final ServerPlayer p;
		final List<Pad> pads = new ArrayList<>();
		final int suits;
		boolean begun, all;
		String before = "";
		int since;

		Scene(GameTestHelper h, int suits, int x, int z) {
			this.h = h;
			this.suits = suits;
			p = tony(h);
			for (int i = 0; i < suits; i++) {
				Pad pad = Pad.of(h, p, x + 48 * i, z);
				pad.rack(SUITS[i]);
				pads.add(pad);
			}
			BlockPos at = pads.get(0).pos().offset(0, 0, 3);
			p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
			StarkGear.setGear(p, new ItemStack(IronManItems.HOUSE_PARTY_PROTOCOL));
		}

		/** {@code then} runs once, when all of them are with their owner. */
		void run(Consumer<List<IronManSentryEntity>> then) {
			h.onEachTick(() -> {
				if (p.isRemoved()) {
					return;
				}
				boolean loaded = true;
				for (Pad pad : pads) {
					LegionCalls.ticket(h.getLevel(), pad.pos());
					loaded &= h.getLevel().isPositionEntityTicking(pad.pos());
				}
				if (!begun) {
					if (loaded) {
						begun = true;
						h.assertTrue(HouseParty.start(p) == suits, "all come: " + SuitErrands.takeLastSaid(p));
					}
					return;
				}
				SuitErrands.tickPlayer(p);
				count();
				List<IronManSentryEntity> now = theirs(p);
				if (!all && now.size() == suits && now.stream().allMatch(s -> s.distanceTo(p) < 8 && s.duty() != null && s.duty().job() == SentryDuty.Job.PARTY)) {
					if (++since > 5) {
						all = true;
						then.accept(now);
					}
				}
			});
		}

		void count() {
			int n = theirs(p).stream().mapToInt(IronManSentryEntity::pieceCount).sum()
					+ pads.stream().mapToInt(pad -> pad.be() == null ? 0 : (int) pad.be().pieces().stream().filter(i -> !i.isEmpty()).count()).sum();
			h.assertTrue(n == suits * 4, "always " + suits * 4 + " pieces: " + n + " " + where() + ", before that: " + before);
			before = theirs(p).stream().map(s -> s.suitId() + " stage " + s.downStage() + " tick " + s.tickCount + " " + s.position().subtract(p.position()) + " dock " + s.homeDock() + " " + s.saveWithoutId(new CompoundTag()).getCompound("Fall")).toList().toString();
		}

		String where() {
			return theirs(p).stream().map(s -> s.suitId() + " " + SuitStatus.state(s) + " stage " + s.downStage() + " " + s.blockPosition().subtract(p.blockPosition())).toList()
					+ " with them " + p.getInventory().items.stream().filter(i -> i.getItem() instanceof net.minecraft.world.item.ArmorItem).count() + " racked " + pads.stream().map(pad -> pad.be() != null && pad.be().isFull()).toList() + " party " + HouseParty.running(p);
		}

		boolean racked() {
			return all && pads.stream().allMatch(pad -> pad.be().isFull()) && theirs(p).isEmpty();
		}

		void end() {
			theirs(p).forEach(IronManSentryEntity::discard);
			leave(h, p);
			pads.forEach(Pad::end);
		}
	}

	private static void empty(IronManSentryEntity s) {
		s.drain(100000f);
	}

	private static void wreck(IronManSentryEntity s) {
		s.setIntegrity(0f);
	}

	/** Reads it back from its own save, as a restart would. */
	private static void again(IronManSentryEntity s) {
		s.load(s.saveWithoutId(new CompoundTag()));
	}

	/** Past the old 60 seconds; the button ends it; everybody is racked, and worn out. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000)
	public void itGoesOnUntilTheButton(GameTestHelper h) {
		Scene sc = new Scene(h, 2, 60, 700);
		int[] ticks = { 0 };
		float[] charge = { 0 };
		sc.run(now -> charge[0] = now.get(0).reactorCharge());
		h.onEachTick(() -> {
			if (sc.all && ++ticks[0] == 1400) {
				h.assertTrue(HouseParty.standing(sc.p) == 2, "70 seconds on: " + sc.where());
				h.assertTrue(theirs(sc.p).get(0).reactorCharge() > charge[0], "waiting, it charges like a worn one (user); fighting is what costs");
				h.assertTrue(theirs(sc.p).stream().allMatch(s -> PartyWear.on(s.stack(1))), "marked");
				HouseParty.press(sc.p);
				h.assertTrue(!HouseParty.running(sc.p) && HouseParty.wait(sc.p) > HouseParty.COOLDOWN - 40, "over, and the wait begins now");
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(ticks[0] > 1400 && sc.racked(), sc.where());
			h.assertTrue(sc.pads.stream().allMatch(pad -> pad.be().suitIntegrity() >= pad.be().pieces().size() || PartyWear.on(pad.be().pieces().get(1))), "marked until whole");
			sc.end();
		});
	}

	/** One empty, one destroyed, one whole: both lie down, nothing goes for them, each stage survives a save; the whole one takes one, drones the other. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000)
	public void theFallenAreBroughtHome(GameTestHelper h) {
		Scene sc = new Scene(h, 3, 60, 760);
		boolean[] pressed = { false }, carried = { false }, drones = { false }, held = { false }, came = { false }, fell = { false };
		IronManSentryEntity[] down = new IronManSentryEntity[2];
		sc.run(now -> {
			empty(now.get(0));
			wreck(now.get(1));
			down[0] = now.get(0);
			down[1] = now.get(1);
		});
		h.onEachTick(() -> {
			if (!sc.all || sc.p.isRemoved()) {
				return;
			}
			if (!pressed[0]) {
				if (!fell[0] && down[1].downStage() == SentryFall.FALL) {
					fell[0] = true;
					again(down[1]);
					h.assertTrue(down[1].fallen(), "still falling when it is loaded again");
				}
				if (down[0].downStage() != SentryFall.REST || down[1].downStage() != SentryFall.REST) {
					return;
				}
				h.assertTrue(down[0].downKind() == SentryFall.EMPTY && down[1].downKind() == SentryFall.DESTROYED, "one of each");
				h.assertTrue(SuitStatus.state(down[0]) == SuitStatus.State.DOWN_EMPTY && SuitStatus.state(down[1]) == SuitStatus.State.DOWN_DESTROYED, "the menu says so");
				h.assertTrue(HouseParty.standing(sc.p) == 1 && HouseParty.running(sc.p), "one goes on alone");
				h.assertTrue(!down[0].isAttackable() && !down[0].hurt(sc.p.damageSources().generic(), 5f) && !down[0].powered(), "out of it");
				again(down[0]);
				h.assertTrue(down[0].downStage() == SentryFall.REST && down[0].downKind() == SentryFall.EMPTY, "lies there when it is loaded again");
				pressed[0] = true;
				HouseParty.press(sc.p);
			}
			for (IronManSentryEntity s : theirs(sc.p)) {
				carried[0] |= s.load() != null;
				if (!held[0] && s.load() != null) {
					held[0] = true;
					h.assertTrue(!s.load().shouldBeSaved(), "saved with its carrier, not by itself too");
					h.assertTrue(s.saveWithoutId(new CompoundTag()).getList("Passengers", 10).size() == 1, "and it is in there");
				}
				if (s.downStage() == SentryFall.COME || s.downStage() == SentryFall.LIFT) {
					drones[0] = true;
					if (!came[0]) {
						came[0] = true;
						again(s);
						h.assertTrue(s.fallen(), "the drones come again when it is loaded");
					}
				}
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(sc.racked(), sc.where());
			h.assertTrue(carried[0] && drones[0], "one carried " + carried[0] + ", one by the drones " + drones[0]);
			sc.end();
		});
	}

	/** Nobody left standing: over by itself, and the drones bring everybody. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000)
	public void theLastOneDownEndsIt(GameTestHelper h) {
		Scene sc = new Scene(h, 2, 60, 820);
		sc.run(now -> now.forEach(now.get(0).getId() % 2 == 0 ? IronManPartyFallGameTests::empty : IronManPartyFallGameTests::wreck));
		h.succeedWhen(() -> {
			h.assertTrue(sc.racked() && !HouseParty.running(sc.p), sc.where());
			sc.end();
		});
	}

	/** Its platform is gone and there is no other: it is set down beside its owner and stays there. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000)
	public void withoutAPlatformItComesToItsOwner(GameTestHelper h) {
		noPlatform(h, 880);
	}

	private static void noPlatform(GameTestHelper h, int z) {
		Scene sc = new Scene(h, 1, 60, z);
		IronManSentryEntity[] s = { null };
		boolean[] lifted = { false };
		sc.run(now -> {
			s[0] = now.get(0);
			BlockPos at = sc.pads.get(0).pos();
			h.getLevel().removeBlock(at, false);
			com.projecthero.mod.ironman.data.StarkPlatformRegistry.get(h.getLevel()).remove(h.getLevel(), at);
			wreck(s[0]);
		});
		h.onEachTick(() -> lifted[0] |= s[0] != null && s[0].downStage() == SentryFall.LIFT);
		h.succeedWhen(() -> {
			h.assertTrue(lifted[0] && s[0].downStage() == SentryFall.REST && s[0].distanceTo(sc.p) < 8, sc.where());
			sc.end();
		});
	}

	/** Lying there: iron mends a destroyed one and up it gets; an empty one is packed into its four pieces. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 3000)
	public void byHand(GameTestHelper h) {
		Scene sc = new Scene(h, 1, 60, 940);
		IronManSentryEntity[] s = { null };
		boolean[] done = { false };
		sc.run(now -> wreck(s[0] = now.get(0)));
		h.onEachTick(() -> {
			if (s[0] == null || done[0] || sc.p.isRemoved() || s[0].downStage() != SentryFall.REST) {
				return;
			}
			done[0] = true;
			HouseParty.press(sc.p); // (it may be over already)
			s[0].use(sc.p, false);
			h.assertTrue(s[0].fallen(), "it needs iron first");
			h.assertTrue(PartyWear.on(s[0].stack(1)), "worn out");
			s[0].setIntegrity(IronManEnergy.maxIntegrity(s[0].suitId()) * 0.3f);
			s[0].use(sc.p, false);
			h.assertTrue(!s[0].fallen() && s[0].powered(), "up it gets");
			s[0].goDown(SentryFall.EMPTY, 0);
		});
		h.succeedWhen(() -> {
			h.assertTrue(done[0] && (sc.racked() || s[0].downStage() == SentryFall.REST), sc.where());
			sc.end();
		});
	}
}
