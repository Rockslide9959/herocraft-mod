package com.projecthero.mod.gametest;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.data.StarkPlatformRegistry;
import com.projecthero.mod.ironman.data.StarkSentryRegistry;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManChunkTickets;
import com.projecthero.mod.ironman.suit.IronManSuitCall;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.suit.MicroRepeaterCall;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule;
import com.projecthero.mod.network.IronManSuitListPayload;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user: "make it so that you can call suits from anywhere in the same dimension, even if its in unloaded chunks please, this
 * has to work"): the Micro-Repeaters call a Mk VI+ suit off a platform ~1,500 blocks away in an unloaded chunk (loaded under a ticket,
 * taken at once, parts in from its bearing after the distance's travel time, integrity / energy kept, nothing duplicated), and recall a
 * sentry standing in an unloaded chunk (its chunk loaded under a ticket, the entity found by UUID, the registry cleaned up). The player
 * is isolated in a force-loaded chunk of its own far from the test grid, like {@code IronManV01429CallGameTests}.
 */
public class IronManMicroRepeaterFarGameTests implements FabricGameTest {
	private static final ArmorItem.Type[] ALL = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	private static ServerPlayer tony(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		StarkGearV0177GameTests.wearRealRepeaters(p);
		p.setOnGround(true);
		return p;
	}

	private static ChunkPos isolate(GameTestHelper h, ServerPlayer p, int offset) {
		ServerLevel level = h.getLevel();
		BlockPos base = h.absolutePos(new BlockPos(2, 2, 2)).offset(offset, 0, offset);
		ChunkPos cp = new ChunkPos(base);
		level.setChunkForced(cp.x, cp.z, true);
		level.getChunk(cp.x, cp.z);
		p.moveTo(cp.getMiddleBlockX() + 0.5, base.getY(), cp.getMiddleBlockZ() + 0.5, 0f, 0f);
		return cp;
	}

	private static boolean unloaded(ServerLevel level, BlockPos pos) {
		ChunkPos cp = new ChunkPos(pos);
		return level.getChunkSource().getChunkNow(cp.x, cp.z) == null;
	}

	private static boolean wearingAll(ServerPlayer p, String suit) {
		for (EquipmentSlot s : SLOTS) {
			if (!(p.getItemBySlot(s).getItem() instanceof IronManArmorItem a) || !a.suitId().equals(suit)) {
				return false;
			}
		}
		return true;
	}

	/** Every piece of {@code suit} worn, carried or lying about near the player. */
	private static int around(GameTestHelper h, ServerPlayer p, String suit) {
		int n = 0;
		for (EquipmentSlot s : SLOTS) {
			n += p.getItemBySlot(s).getItem() instanceof IronManArmorItem a && a.suitId().equals(suit) ? 1 : 0;
		}
		for (ItemStack s : p.getInventory().items) {
			n += s.getItem() instanceof IronManArmorItem a && a.suitId().equals(suit) ? s.getCount() : 0;
		}
		for (ItemStack s : MicroRepeaterCall.inFlight(p)) {
			n += s.getItem() instanceof IronManArmorItem a && a.suitId().equals(suit) ? 1 : 0;
		}
		n += h.getLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(64),
				e -> e.getItem().getItem() instanceof IronManArmorItem a && a.suitId().equals(suit)).size();
		return n;
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1600)
	public void aSuitOnAnUnloadedPlatformFarAwayIsCalledInTwelveParts(GameTestHelper h) {
		ServerPlayer p = tony(h);
		ChunkPos home = isolate(h, p, 3300);
		ServerLevel level = h.getLevel();
		String suit = "mark_6";
		float cap = IronManSuits.byId(suit).energyCapacity(), maxI = IronManEnergy.maxIntegrity(suit);
		BlockPos far = p.blockPosition().offset(1100, 0, 1100); // ~1,560 blocks
		IronManChunkTickets.hold(level, far);
		level.setBlockAndUpdate(far, IronManBlocks.IRON_MAN_SUIT_PLATFORM.defaultBlockState());
		IronManSuitPlatformBlockEntity rack = (IronManSuitPlatformBlockEntity) level.getBlockEntity(far);
		rack.bindTo(p.getUUID());
		for (ArmorItem.Type t : ALL) {
			ItemStack s = new ItemStack(IronManItems.armor(suit, t));
			IronManEnergy.stampStack(s, 0.9f * cap, 0.7f * maxI);
			h.assertTrue(rack.store(s), "the far platform takes the " + t);
		}
		h.startSequence()
				.thenWaitUntil(() -> h.assertTrue(unloaded(level, far), "the far platform's chunk unloads"))
				.thenExecute(() -> {
					h.assertTrue(IronManSuitCall.repeaterOptions(p).stream().anyMatch(o -> o.suitId().equals(suit)
							&& o.source() == IronManSuitListPayload.SOURCE_PLATFORM && o.distance() > 1400), "the picker lists it, 1,500+ blocks away");
					IronManSuitCall.execute(p, suit, IronManSuitListPayload.SOURCE_PLATFORM);
					MicroRepeaterCall.State st = MicroRepeaterCall.state(p);
					h.assertTrue(st != null, "the twelve-part call starts at once");
					h.assertTrue(st.kind() == MicroRepeaterSchedule.KIND_FAR && st.travel() == MicroRepeaterSchedule.MAX_TRAVEL,
							"from its bearing, after the (capped) travel time: " + st.travel());
					Vec3 dir = st.origin().subtract(p.position());
					h.assertTrue(dir.x > 0 && dir.z > 0, "the parts come from the platform's direction");
					h.assertTrue(StarkPlatformRegistry.get(level).at(level, far).map(StarkPlatformRegistry.Entry::pieceMask).orElse(-1) == 0,
							"the registry shows the platform empty");
					h.assertTrue(around(h, p, suit) == 4, "all four pieces are on the player's store, none left behind");
					double dist = Math.sqrt(far.distSqr(p.blockPosition()));
					float expected = (0.9f - MicroRepeaterCall.costFraction(IronManSuits.byId(suit), dist)) * cap;
					h.assertTrue(Math.abs(IronManEnergy.energy(p, suit) - expected) < 2f, "energy kept, less the distance cost");
					h.assertTrue(Math.abs(IronManEnergy.integrity(p, suit) - 0.7f * maxI) < 1f, "integrity kept");
					// a second call meanwhile takes nothing
					IronManSuitCall.execute(p, suit, IronManSuitListPayload.SOURCE_PLATFORM);
					h.assertTrue(around(h, p, suit) == 4, "no duplicate from a second press");
					MicroRepeaterCall.finishNow(p); // (skip the 30 s trip: what is tested is the reach, not the flight)
				})
				.thenWaitUntil(() -> h.assertFalse(IronManSuitUpManager.inTransition(p), "the suit-up finishes"))
				.thenExecute(() -> {
					h.assertTrue(wearingAll(p, suit), "the whole suit is on");
					h.assertTrue(around(h, p, suit) == 4, "exactly four pieces");
					IronManSuitPlatformBlockEntity be = IronManChunkTickets.loadPlatform(level, far);
					h.assertTrue(be != null && be.isEmptyPlatform(), "and the platform itself is empty");
					level.setChunkForced(home.x, home.z, false);
				})
				.thenSucceed();
	}

	/** Ticks a vanilla free fall from rest takes to drop {@code blocks} (gravity 0.08, drag 0.98 a tick). */
	static int fallTicks(double blocks) {
		double v = 0, y = 0;
		int n = 0;
		while (y < blocks) {
			v = (v + 0.08) * 0.98;
			y += v;
			n++;
		}
		return n;
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void fallingFarFromTheSuitTheBootsAndGauntletsRushInFirst(GameTestHelper h) {
		// v0.17.7 (user): "if player is far from the suit and falling ... have the flight parts come a lot faster than the rest"
		ServerPlayer p = tony(h);
		ChunkPos home = isolate(h, p, 3600);
		ServerLevel level = h.getLevel();
		String suit = "mark_6";
		BlockPos far = p.blockPosition().offset(1100, 0, 1100); // ~1,560 blocks: the 30 s travel cap
		IronManChunkTickets.hold(level, far);
		level.setBlockAndUpdate(far, IronManBlocks.IRON_MAN_SUIT_PLATFORM.defaultBlockState());
		IronManSuitPlatformBlockEntity rack = (IronManSuitPlatformBlockEntity) level.getBlockEntity(far);
		rack.bindTo(p.getUUID());
		for (ArmorItem.Type t : ALL) {
			ItemStack s = new ItemStack(IronManItems.armor(suit, t));
			IronManEnergy.stampStack(s, IronManSuits.byId(suit).energyCapacity(), IronManEnergy.maxIntegrity(suit));
			rack.store(s);
		}
		long[] start = { -1 }, bootsAt = { -1 };
		boolean[] flew = { false };
		h.startSequence()
				.thenExecute(() -> {
					MicroRepeaterCall.forceSituation(p, MicroRepeaterSchedule.FALLING);
					p.setOnGround(false);
					IronManSuitCall.execute(p, suit, IronManSuitListPayload.SOURCE_PLATFORM);
					MicroRepeaterCall.State st = MicroRepeaterCall.state(p);
					h.assertTrue(st != null && st.kind() == MicroRepeaterSchedule.KIND_FAR && st.rescue() == 0, "a far call, rescue from the start");
					MicroRepeaterSchedule.Timing t = st.timing();
					int boots = t.equipAt(EquipmentSlot.FEET);
					int fall40 = fallTicks(40);
					h.assertTrue(boots <= 20 && boots < fall40, "the boots are on in " + boots + " ticks, before a 40-block fall lands (" + fall40 + ")");
					h.assertTrue(t.done(MicroRepeaterSchedule.Part.LEFT_GAUNTLET) <= 24 && t.done(MicroRepeaterSchedule.Part.RIGHT_GAUNTLET) <= 24,
							"flight (the gauntlets) right after");
					h.assertTrue(t.arrive(MicroRepeaterSchedule.Part.CHEST) >= st.travel() && t.arrive(MicroRepeaterSchedule.Part.HELMET) >= st.travel(),
							"the rest still take the normal trip (" + st.travel() + " ticks)");
					start[0] = level.getGameTime();
				})
				.thenWaitUntil(() -> {
					if (bootsAt[0] < 0 && p.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof IronManArmorItem) {
						bootsAt[0] = level.getGameTime();
					}
					if (com.projecthero.mod.ironman.IronManFlight.isFlying(p)) {
						flew[0] = true;
					}
					h.assertTrue(flew[0], "flying");
				})
				.thenExecute(() -> {
					h.assertTrue(bootsAt[0] >= 0 && bootsAt[0] - start[0] <= 22, "the real boots went on " + (bootsAt[0] - start[0]) + " ticks in");
					h.assertTrue(level.getGameTime() - start[0] <= 28, "real flight started by itself once the gauntlets were on");
					h.assertTrue(MicroRepeaterCall.active(p) && !(p.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof IronManArmorItem),
							"mid-call: the rest are still on their way");
					MicroRepeaterCall.forceSituation(p, null);
					MicroRepeaterCall.finishNow(p);
				})
				.thenWaitUntil(() -> h.assertFalse(IronManSuitUpManager.inTransition(p), "the suit-up finishes"))
				.thenExecute(() -> {
					h.assertTrue(wearingAll(p, suit) && around(h, p, suit) == 4, "the whole suit on, four pieces");
					level.setChunkForced(home.x, home.z, false);
				})
				.thenSucceed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aFallMidCallRushesTheFlightPartsPastTheTrip(GameTestHelper h) {
		MicroRepeaterSchedule.Part[] calm = MicroRepeaterSchedule.situationalOrder(MicroRepeaterSchedule.CALM, 3L);
		MicroRepeaterSchedule.Timing slow = new MicroRepeaterSchedule.Timing(calm, 20, MicroRepeaterSchedule.KIND_FAR, 600, false, -1);
		MicroRepeaterSchedule.Timing fell = new MicroRepeaterSchedule.Timing(calm, 20, MicroRepeaterSchedule.KIND_FAR, 600, false, 100);
		h.assertTrue(fell.equipAt(EquipmentSlot.FEET) <= 120, "a fall 5 s into a 30 s trip: boots on 20 ticks later (" + fell.equipAt(EquipmentSlot.FEET) + ")");
		h.assertTrue(fell.done(MicroRepeaterSchedule.Part.RIGHT_GAUNTLET) <= 124 && fell.done(MicroRepeaterSchedule.Part.LEFT_GAUNTLET) <= 124, "gauntlets right after");
		h.assertTrue(fell.launch(MicroRepeaterSchedule.Part.RIGHT_BOOT) >= 100, "nothing leaves before the fall started");
		for (MicroRepeaterSchedule.Part p : new MicroRepeaterSchedule.Part[] { MicroRepeaterSchedule.Part.CHEST, MicroRepeaterSchedule.Part.HELMET,
				MicroRepeaterSchedule.Part.FACEPLATE, MicroRepeaterSchedule.Part.LEFT_HIP }) {
			h.assertTrue(fell.arrive(p) == slow.arrive(p), "the " + p + " keeps its time");
		}
		h.assertTrue(fell.total() == slow.total(), "the whole call ends when it would have");
		// a part already on its way is never pulled back
		MicroRepeaterSchedule.Timing late = new MicroRepeaterSchedule.Timing(calm, 20, MicroRepeaterSchedule.KIND_FAR, 0, false, 30);
		MicroRepeaterSchedule.Timing none = new MicroRepeaterSchedule.Timing(calm, 20, MicroRepeaterSchedule.KIND_FAR, 0, false, -1);
		for (MicroRepeaterSchedule.Part p : MicroRepeaterSchedule.RESCUE_PARTS) {
			if (none.launch(p) <= 30) {
				h.assertTrue(late.arrive(p) == none.arrive(p), p + " already left: unchanged");
			} else {
				h.assertTrue(late.arrive(p) <= none.arrive(p) && late.launch(p) >= 30, p + " rushed, never before the fall");
			}
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1600)
	public void aSentryInAnUnloadedChunkFarAwayIsRecalled(GameTestHelper h) {
		ServerPlayer p = tony(h);
		ChunkPos home = isolate(h, p, 3600);
		ServerLevel level = h.getLevel();
		String suit = "mark_vii";
		BlockPos far = p.blockPosition().offset(1100, 0, -1100);
		ChunkPos farChunk = new ChunkPos(far);
		Vec3 back = p.position();
		java.util.UUID[] id = { null };
		h.startSequence()
				.thenExecute(() -> {
					// stand out there, step out into Sentry Mode, come back, let that chunk unload
					level.setChunkForced(farChunk.x, farChunk.z, true);
					level.getChunk(farChunk.x, farChunk.z);
					int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, far.getX(), far.getZ());
					p.moveTo(far.getX() + 0.5, y, far.getZ() + 0.5, 0f, 0f);
					for (int i = 0; i < 4; i++) {
						p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(suit, ALL[i])));
					}
					TonyStark.setActiveSuit(p, suit);
					IronManEnergy.setEnergy(p, suit, IronManEnergy.capacity(suit));
					IronManEnergy.setIntegrity(p, suit, 1000f);
					IronManSentryEntity s = IronManSentryEntity.deploy(p);
					h.assertTrue(s != null, "stepped out into Sentry Mode out there");
					id[0] = s.getUUID();
				})
				.thenWaitUntil(() -> h.assertTrue(StarkSentryRegistry.get(level.getServer()).get(id[0]).isPresent(), "the sentry records where it stands"))
				.thenExecute(() -> {
					p.moveTo(back.x, back.y, back.z, 0f, 0f);
					level.setChunkForced(farChunk.x, farChunk.z, false);
				})
				.thenWaitUntil(() -> {
					h.assertTrue(unloaded(level, far), "the sentry's chunk unloads");
					h.assertTrue(level.getEntity(id[0]) == null, "and the sentry with it");
				})
				.thenExecute(() -> {
					h.assertTrue(StarkSentryRegistry.get(level.getServer()).get(id[0]).isPresent(), "its record survives the unload");
					h.assertTrue(MicroRepeaterCall.farSentries(p).stream().anyMatch(e -> e.sentry().equals(id[0])), "it is a far sentry");
					h.assertTrue(IronManSuitCall.repeaterOptions(p).stream().anyMatch(o -> o.source() == IronManSuitListPayload.SOURCE_SENTRY
							&& o.suitId().equals(suit) && o.distance() > 1400), "the picker lists it");
					h.assertTrue(IronManSuitCall.repeaterKey(p), "C: the sentry you stepped out of comes back");
					h.assertTrue(MicroRepeaterCall.locating(p) || MicroRepeaterCall.active(p), "its chunk loads and it is found");
				})
				.thenWaitUntil(() -> h.assertTrue(MicroRepeaterCall.active(p), "found and called"))
				.thenExecute(() -> {
					MicroRepeaterCall.State st = MicroRepeaterCall.state(p);
					h.assertTrue(st.kind() == MicroRepeaterSchedule.KIND_FAR && st.travel() > 300, "from far away, after the travel time");
					h.assertTrue(StarkSentryRegistry.get(level.getServer()).get(id[0]).isEmpty(), "the record is gone with the sentry");
					h.assertTrue(around(h, p, suit) == 4, "four pieces on their way");
					h.assertTrue(Math.abs(IronManEnergy.integrity(p, suit) - 1000f) < 20f, "the sentry's integrity came with it");
					MicroRepeaterCall.finishNow(p);
				})
				.thenWaitUntil(() -> h.assertFalse(IronManSuitUpManager.inTransition(p), "the suit-up finishes"))
				.thenExecute(() -> {
					h.assertTrue(wearingAll(p, suit) && IronManArmor.wearingFullSuit(p, suit), "the Mk VIII is back on");
					h.assertTrue(around(h, p, suit) == 4, "exactly four pieces (no duplicate)");
					level.setChunkForced(farChunk.x, farChunk.z, true);
					level.getChunk(farChunk.x, farChunk.z);
				})
				.thenIdle(5)
				.thenExecute(() -> {
					h.assertTrue(level.getEntity(id[0]) == null, "no sentry left out there when its chunk loads again");
					level.setChunkForced(farChunk.x, farChunk.z, false);
					level.setChunkForced(home.x, home.z, false);
				})
				.thenSucceed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void suitsInAnotherDimensionAreRefusedWithAMessage(GameTestHelper h) {
		ServerPlayer p = tony(h);
		java.util.UUID ghost = java.util.UUID.randomUUID();
		StarkSentryRegistry reg = StarkSentryRegistry.get(h.getLevel().getServer());
		reg.put(ghost, p.getUUID(), "mark_9", net.minecraft.world.level.Level.NETHER, BlockPos.ZERO, 0L);
		try {
			h.assertTrue(MicroRepeaterCall.farSentries(p).stream().noneMatch(e -> e.sentry().equals(ghost)), "a Nether sentry is not callable from here");
			h.assertTrue(MicroRepeaterCall.suitsOnlyInOtherDimensions(p), "...and the refusal says it is in another dimension");
			h.assertFalse(MicroRepeaterCall.recallFarSentry(p, reg.get(ghost).get()), "a direct recall is refused too");
			h.assertFalse(MicroRepeaterCall.locating(p) || MicroRepeaterCall.active(p), "nothing starts");
		} finally {
			reg.remove(ghost);
		}
		h.succeed();
	}
}
