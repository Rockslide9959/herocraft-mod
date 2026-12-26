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
import com.projecthero.mod.ironman.suit.flight.SuitFlight;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user: "make it so that you can call suits from anywhere in the same dimension, even if its in unloaded chunks please, this
 * has to work"): the Micro-Repeaters call a Mk VI+ suit off a platform ~1,500 blocks away in an unloaded chunk (loaded under a ticket,
 * the suit then flies the whole way, integrity / energy kept, nothing duplicated), and recall a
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
					h.assertTrue(MicroRepeaterCall.locating(p) || MicroRepeaterCall.active(p), "its land is asked for, without a wait on the server");
				})
				.thenWaitUntil(() -> h.assertTrue(MicroRepeaterCall.active(p), "found and called"))
				.thenExecute(() -> {
					MicroRepeaterCall.State st = MicroRepeaterCall.state(p);
					h.assertTrue(st.kind() == MicroRepeaterSchedule.KIND_PLATFORM && st.origin().distanceTo(Vec3.atCenterOf(far)) < 3, "it sets off from its own platform");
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
					MicroRepeaterCall.finishNow(p); // (skip the trip: what is tested here is the reach; the flights are flown in the trials)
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
	public void fallingTheBootsAndGauntletsRushInFirst(GameTestHelper h) {
		// v0.17.7 (user): "if player is far from the suit and falling ... have the flight parts come a lot faster than the rest"
		ServerPlayer p = tony(h);
		ChunkPos home = isolate(h, p, 3600);
		ServerLevel level = h.getLevel();
		String suit = "mark_6";
		BlockPos far = p.blockPosition().offset(5, 0, 5);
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
					h.assertTrue(st != null && st.rush(), "a rushed call");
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
					h.assertTrue(bootsAt[0] >= 0 && bootsAt[0] - start[0] <= 40, "the real boots went on " + (bootsAt[0] - start[0]) + " ticks in");
					h.assertTrue(level.getGameTime() - bootsAt[0] <= 6, "and real flight started by itself on them alone");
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
					h.assertTrue(st.sentry() && st.origin().distanceTo(p.position()) > 1400, "from where it stands, far away");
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

	/** v0.18.11: doors that open and shut by themselves, one at a time: the pieces go from one to the next, and none is left behind. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 9000)
	public void aSuitInPiecesGetsThroughARowOfMovingDoors(GameTestHelper h) {
		ServerPlayer p = tony(h);
		ChunkPos home = isolate(h, p, 4300);
		ServerLevel level = h.getLevel();
		BlockPos o = p.blockPosition();
		for (int c = -1; c <= 4; c++) {
			for (int k = -1; k <= 1; k++) {
				level.setChunkForced(home.x - c, home.z + k, true);
				level.getChunk(home.x - c, home.z + k);
			}
		}
		// a closed corridor, five wide and five high: the suit starts in the first room, the player stands in the last
		int[] doors = { -48, -36, -24, -12 };
		BlockState wall = Blocks.BEDROCK.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
		for (int x = -58; x <= 6; x++) {
			for (int y = -1; y <= 5; y++) {
				for (int z = -3; z <= 3; z++) {
					level.setBlock(o.offset(x, y, z), x == -58 || x == 6 || y < 0 || y == 5 || Math.abs(z) == 3 ? wall : air, 2);
				}
			}
		}
		Vec3 feet = Vec3.atBottomCenterOf(o.offset(-54, 0, 0));
		SuitFlight f = SuitFlight.burst(p, feet, -90f, feet, 5L, Vec3.ZERO, false);
		h.assertTrue(f != null, "there is room for the suit to come apart");
		SuitFlight.Host nobody = new SuitFlight.Host() {
			@Override
			public MicroRepeaterSchedule.Part next(java.util.function.Predicate<MicroRepeaterSchedule.Part> ready) {
				return null;
			}

			@Override
			public void landed(MicroRepeaterSchedule.Part part, boolean fast) {
			}
		};
		int[] clock = { 0 };
		boolean[] gone = { false };
		boolean[] in = { false };
		h.onEachTick(() -> {
			if (in[0]) {
				return;
			}
			int t = clock[0]++ % 600;
			double last = f.boxes().stream().mapToDouble(b -> b.minX).min().orElse(0) - o.getX();
			gone[0] |= f.undone() && last > doors[0] + 1;
			for (int i = 0; i < doors.length; i++) {
				// all open until the last piece is through the first; then they take turns, the one furthest on first
				int from = (doors.length - 1 - i) * 150;
				boolean open = !gone[0] || t >= from && t < from + 130;
				for (int y = 0; y < 3; y++) {
					for (int z = -1; z <= 1; z++) {
						BlockPos at = o.offset(doors[i], y, z);
						if (open || f.boxes().stream().noneMatch(b -> b.intersects(new AABB(at)))) { // (never shut on one)
							level.setBlock(at, open ? air : wall, 2);
						}
					}
				}
				for (int y = 0; y < 5; y++) {
					for (int z = -2; z <= 2; z++) {
						if (y >= 3 || Math.abs(z) == 2) {
							level.setBlock(o.offset(doors[i], y, z), wall, 2);
						}
					}
				}
			}
			f.tick(p, nobody);
			in[0] = f.undone() && f.boxes().stream().allMatch(b -> b.minX > o.getX() + doors[3] + 1);
		});
		h.succeedWhen(() -> {
			h.assertTrue(in[0], "all twelve pieces get to the player's room: " + clock[0] + " " + f.describe());
			h.assertTrue(f.overlaps == 0 && f.safeguards == 0, "never inside a block, and no piece had to be brought after the others: " + f.report());
		});
	}
}
