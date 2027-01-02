package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.tapH;
import static com.projecthero.mod.gametest.EraThreeTestKit.tony;

import java.util.List;
import java.util.function.Consumer;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.ability.era1.EraThreeLegion;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.IronManSuitPartEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.storage.BoxWatch;
import com.projecthero.mod.ironman.storage.StorageCall;
import com.projecthero.mod.ironman.storage.StoredSuits;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManSuitCall;
import com.projecthero.mod.network.IronManSuitListPayload;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.LockCode;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.phys.AABB;

/** v0.18.11 (user): suits fly to their owner out of chests; each piece exists once all the time, and nobody else's come. */
public class IronManStorageCallGameTests implements FabricGameTest {
	private static final String SUIT = "mark_2";

	/** A container on a stone floor in the open air, {@code z} blocks from the player. */
	private record Box(ServerLevel level, BlockPos pos) {
		static Box of(GameTestHelper h, ServerPlayer p, Block block, int z) {
			ServerLevel level = h.getLevel();
			BlockPos pos = p.blockPosition().offset(0, 12, z);
			level.getChunk(pos);
			for (BlockPos b : BlockPos.betweenClosed(pos.offset(-4, -1, -4), pos.offset(4, 5, 4))) {
				level.setBlock(b, (b.getY() < pos.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2);
			}
			level.setBlockAndUpdate(pos, block.defaultBlockState());
			IronManSentinelGameTests.openAbove(level, p.blockPosition());
			return new Box(level, pos);
		}

		Container box() {
			return level.getBlockEntity(pos) instanceof Container c ? c : null;
		}

		void open(ServerPlayer p) {
			BoxWatch.clicked(p, pos);
			p.openMenu((MenuProvider) level.getBlockEntity(pos));
			BoxWatch.tick(p);
		}

		static void close(ServerPlayer p) {
			p.closeContainer();
			BoxWatch.tick(p);
		}

		/** {@code p} puts {@code suit} into it. */
		void put(ServerPlayer p, String suit, float charge, ArmorItem.Type... types) {
			open(p);
			for (ArmorItem.Type t : types) {
				ItemStack st = new ItemStack(IronManItems.armor(suit, t));
				IronManEnergy.stampStack(st, IronManEnergy.capacity(suit) * charge, IronManEnergy.maxIntegrity(suit) * 0.8f);
				st.set(DataComponents.CUSTOM_NAME, Component.literal("mine"));
				for (int i = 0; i < box().getContainerSize(); i++) {
					if (box().getItem(i).isEmpty()) {
						box().setItem(i, st);
						break;
					}
				}
			}
			close(p);
		}

		int mask(ServerPlayer p, String suit) {
			return StoredSuits.get(level.getServer()).find(p.getUUID(), GlobalPos.of(level.dimension(), pos), suit).map(StoredSuits.Note::mask).orElse(0);
		}

		int inside() {
			int n = 0;
			for (int i = 0; box() != null && i < box().getContainerSize(); i++) {
				n += ours(box().getItem(i));
			}
			return n;
		}

		void end() {
			if (box() != null) {
				box().clearContent();
			}
			level.removeBlock(pos, false);
		}
	}

	private static int ours(ItemStack st) {
		return st.getItem() instanceof IronManArmorItem && st.has(DataComponents.CUSTOM_NAME) ? st.getCount() : 0;
	}

	/** Every one of the named pieces, wherever it is. */
	private static int pieces(Box b, ServerPlayer p) {
		int n = b.inside();
		AABB all = new AABB(b.pos()).minmax(p.getBoundingBox()).inflate(60);
		for (IronManSuitPartEntity e : b.level().getEntitiesOfClass(IronManSuitPartEntity.class, all)) {
			n += ours(e.piece());
		}
		for (IronManSentryEntity s : b.level().getEntitiesOfClass(IronManSentryEntity.class, all)) {
			for (int i = 0; i < 4; i++) {
				n += ours(s.stack(i));
			}
		}
		for (ItemEntity e : b.level().getEntitiesOfClass(ItemEntity.class, all)) {
			n += ours(e.getItem());
		}
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			n += ours(p.getInventory().getItem(i));
		}
		return n;
	}

	private static void eachTick(GameTestHelper h, Box b, ServerPlayer p, int all) {
		h.onEachTick(() -> h.assertTrue(b.level().getEntity(p.getUUID()) == null || pieces(b, p) == all, "each piece exactly once: " + pieces(b, p) + " of " + all));
	}

	/** What you put in is yours, what is taken out is forgotten, and a visitor's look changes nothing. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "storage_call")
	public void itRemembersWhoPutThemThere(GameTestHelper h) {
		ServerPlayer p = tony(h), q = tony(h), none = h.makeMockServerPlayerInLevel();
		for (Block block : new Block[] { Blocks.CHEST, Blocks.BARREL, Blocks.TRAPPED_CHEST, Blocks.SHULKER_BOX }) {
			Box b = Box.of(h, p, block, 20);
			b.put(p, SUIT, 1f, EraThreeTestKit.TYPES);
			h.assertTrue(b.mask(p, SUIT) == 15, block + ": known, " + b.mask(p, SUIT));
			b.open(q);
			Box.close(q);
			h.assertTrue(b.mask(q, SUIT) == 0 && StorageCall.options(q).isEmpty() && StorageCall.options(p).size() == 1, "not the visitor's");
			b.open(q);
			b.box().setItem(0, ItemStack.EMPTY);
			Box.close(q);
			h.assertTrue(b.mask(p, SUIT) == 14, "one piece gone: " + b.mask(p, SUIT));
			b.box().clearContent();
			h.assertTrue(StorageCall.options(p).isEmpty() && b.mask(p, SUIT) == 0, "emptied by a hopper: forgotten when looked at");
			for (int i = 0; i < 4; i++) {
				b.box().setItem(i, new ItemStack(IronManItems.armor(SUIT, EraThreeTestKit.TYPES[i])));
			}
			b.open(none);
			Box.close(none);
			b.open(p);
			Box.close(p);
			h.assertTrue(b.mask(none, SUIT) == 0 && b.mask(p, SUIT) == 15, "there before this version: known once opened");
			b.end();
			StoredSuits.get(h.getLevel().getServer()).drop(p.getUUID(), GlobalPos.of(h.getLevel().dimension(), b.pos()), SUIT, 15);
		}
		leave(h, p);
		leave(h, q);
		leave(h, none);
		h.succeed();
	}

	private static void comes(GameTestHelper h, Block block, Consumer<ServerPlayer> call, ArmorItem.Type... types) {
		ServerPlayer p = tony(h);
		Box b = Box.of(h, p, block, 28);
		b.put(p, SUIT, 0.9f, types);
		eachTick(h, b, p, types.length);
		h.runAfterDelay(5, () -> {
			call.accept(p);
			h.assertTrue(StorageCall.coming(p), "it comes: " + StorageCall.takeLastSaid(p));
		});
		h.succeedWhen(() -> {
			h.assertTrue(SUIT.equals(IronManArmor.wornSuitId(p)), "worn");
			int on = 0;
			for (var slot : EraThreeTestKit.SLOTS) {
				on += ours(p.getItemBySlot(slot));
			}
			h.assertTrue(on == types.length && b.inside() == 0, "all of it: " + on);
			float charge = IronManEnergy.energy(p, SUIT) / IronManEnergy.capacity(SUIT), whole = IronManEnergy.integrity(p, SUIT) / IronManEnergy.maxIntegrity(SUIT);
			h.assertTrue(charge > 0.8f && charge < 0.9f && whole > 0.78f && whole < 0.82f, "with its charge less the way, and its integrity: " + charge + " " + whole);
			h.assertTrue(StorageCall.options(p).isEmpty(), "and no longer in there");
			b.end();
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1500, batch = "storage_call_h")
	public void aTapOfHBringsItOutOfAChest(GameTestHelper h) {
		comes(h, Blocks.CHEST, p -> tapH(p, false), EraThreeTestKit.TYPES);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1500, batch = "storage_call_menu")
	public void theMenuBringsItOutOfAShulkerBox(GameTestHelper h) {
		comes(h, Blocks.SHULKER_BOX, p -> {
			h.assertTrue(IronManSuitCall.hOptions(p).stream().anyMatch(o -> o.source() == IronManSuitListPayload.SOURCE_STORED && o.suitId().equals(SUIT)), "on the list");
			IronManSuitCall.execute(p, SUIT, IronManSuitListPayload.SOURCE_STORED);
		}, EraThreeTestKit.TYPES);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1500, batch = "storage_call_half")
	public void whatIsThereOfItComes(GameTestHelper h) {
		comes(h, Blocks.BARREL, p -> tapH(p, false), ArmorItem.Type.CHESTPLATE, ArmorItem.Type.BOOTS);
	}

	/** Somebody else's, a locked one, one without its chestplate, an empty one: none of them moves. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "storage_call")
	public void whatMustNotComeStays(GameTestHelper h) {
		ServerPlayer p = tony(h), q = tony(h);
		Box b = Box.of(h, p, Blocks.CHEST, 36);
		b.put(p, SUIT, 0.9f, EraThreeTestKit.TYPES);
		h.assertFalse(StorageCall.call(q, SUIT), "not to somebody else");
		h.assertTrue("gone".equals(StorageCall.takeLastSaid(q)) && !StorageCall.callAny(q), "nor by H");
		BaseContainerBlockEntity be = (BaseContainerBlockEntity) b.level().getBlockEntity(b.pos());
		List<ItemStack> kept = new java.util.ArrayList<>();
		for (int i = 0; i < 4; i++) {
			kept.add(be.getItem(i).copy());
		}
		be.applyComponents(net.minecraft.core.component.DataComponentMap.EMPTY, net.minecraft.core.component.DataComponentPatch.builder()
				.set(DataComponents.LOCK, new LockCode("key")).build()); // (that empties it, too)
		for (int i = 0; i < 4; i++) {
			be.setItem(i, kept.get(i));
		}
		StorageCall.call(p, SUIT);
		h.runAfterDelay(20, () -> {
			String said = StorageCall.takeLastSaid(p);
			h.assertTrue("locked".equals(said) && b.inside() == 4 && !StorageCall.coming(p), "locked: " + said + " " + b.inside());
			b.end();
			Box c = Box.of(h, p, Blocks.CHEST, 36);
			c.put(p, SUIT, 0.001f, EraThreeTestKit.TYPES);
			h.assertTrue(!StorageCall.call(p, SUIT) && "low_charge".equals(StorageCall.takeLastSaid(p)) && !StorageCall.any(p), "no charge");
			c.end();
			Box d = Box.of(h, p, Blocks.CHEST, 36);
			d.put(p, SUIT, 1f, ArmorItem.Type.HELMET, ArmorItem.Type.BOOTS);
			h.assertTrue(StorageCall.options(p).isEmpty() && !StorageCall.any(p) && d.mask(p, SUIT) != 0, "no reactor");
			d.end();
			leave(h, p);
			leave(h, q);
			h.succeed();
		});
	}

	private static void halfWay(GameTestHelper h, Box b, ServerPlayer p, Runnable then) {
		h.runAfterDelay(5, () -> h.assertTrue(StorageCall.call(p, SUIT), "called: " + StorageCall.takeLastSaid(p)));
		boolean[] done = { false };
		h.onEachTick(() -> {
			if (!done[0] && h.getTick() > 6 && b.inside() == 2) {
				done[0] = true;
				then.run();
			}
		});
	}

	/** The chest is broken with half of it out: what is out goes to its owner, the rest lies there. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400, batch = "storage_call_broken")
	public void aBrokenChestLosesNothing(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Box b = Box.of(h, p, Blocks.CHEST, 28);
		b.put(p, SUIT, 0.9f, EraThreeTestKit.TYPES);
		eachTick(h, b, p, 4);
		boolean[] broken = { false };
		halfWay(h, b, p, () -> {
			b.level().destroyBlock(b.pos(), true);
			broken[0] = true;
		});
		h.succeedWhen(() -> {
			h.assertTrue(broken[0] && !StorageCall.coming(p), "over");
			int has = 0;
			for (ItemStack st : p.getInventory().items) {
				has += ours(st);
			}
			h.assertTrue(has == 2 && pieces(b, p) == 4, "two with him, two on the ground: " + has);
			b.level().getEntitiesOfClass(ItemEntity.class, new AABB(b.pos()).inflate(8)).forEach(ItemEntity::discard);
			leave(h, p);
		});
	}

	/** Logged out, or dead, half way: all of it is back in the chest and known again. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400, batch = "storage_call_logout")
	public void loggingOutPutsItBack(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Box b = Box.of(h, p, Blocks.CHEST, 28);
		b.put(p, SUIT, 0.9f, EraThreeTestKit.TYPES);
		boolean[] gone = { false };
		halfWay(h, b, p, () -> {
			leave(h, p);
			gone[0] = true;
		});
		h.succeedWhen(() -> {
			h.assertTrue(gone[0] && b.inside() == 4 && b.mask(p, SUIT) == 15, "back: " + b.inside());
			b.end();
			StoredSuits.get(h.getLevel().getServer()).drop(p.getUUID(), GlobalPos.of(h.getLevel().dimension(), b.pos()), SUIT, 15);
		});
	}

	/** The server stopped with a piece in the air: loaded again, it belongs to no call and goes back in. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "storage_call")
	public void aSavedPieceGoesBackIn(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Box b = Box.of(h, p, Blocks.CHEST, 44);
		com.projecthero.mod.ironman.ability.era1.LegionCalls.ticket(b.level(), b.pos());
		ItemStack st = new ItemStack(IronManItems.armor(SUIT, ArmorItem.Type.CHESTPLATE));
		st.set(DataComponents.CUSTOM_NAME, Component.literal("mine"));
		var at = b.pos().above().getCenter();
		IronManSuitPartEntity e = IronManSuitPartEntity.outOfBox(b.level(), p, st, b.pos(), at, at, 0f);
		CompoundTag tag = new CompoundTag();
		h.assertTrue(e.save(tag), "saved");
		e.discard();
		b.level().addFreshEntity(EntityType.loadEntityRecursive(tag, b.level(), x -> x));
		h.succeedWhen(() -> {
			h.assertTrue(b.inside() == 1 && b.mask(p, SUIT) == 2, "in the chest");
			b.end();
			StoredSuits.get(h.getLevel().getServer()).drop(p.getUUID(), GlobalPos.of(h.getLevel().dimension(), b.pos()), SUIT, 15);
			leave(h, p);
		});
	}

	/** Two alike, one parked and one in a chest: the parked one is the one on the list. And the notes survive a save. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "storage_call")
	public void theParkedOneComesFirst(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		IronManSentryEntity s = EraThreeTestKit.park(h, p);
		Box b = Box.of(h, p, Blocks.CHEST, 52);
		b.put(p, SUIT, 1f, EraThreeTestKit.TYPES);
		List<IronManSuitListPayload.Option> all = IronManSuitCall.hOptions(p);
		h.assertTrue(all.size() == 1 && all.get(0).source() == IronManSuitListPayload.SOURCE_SENTRY, "the parked one: " + all);
		CompoundTag tag = StoredSuits.get(h.getLevel().getServer()).save(new CompoundTag(), h.getLevel().registryAccess());
		h.assertTrue(tag.getList("Suits", 10).stream().anyMatch(t -> t.toString().contains(SUIT)), "saved: " + tag);
		s.discard();
		b.end();
		h.assertTrue(StorageCall.options(p).isEmpty(), "gone with its chest");
		leave(h, p);
		h.succeed();
	}

	/** The Legion's order takes one out of a chest when no other is to be had. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1500, batch = "storage_call_legion")
	public void itJoinsTheLegionsSquad(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.LEGION);
		Box b = Box.of(h, p, Blocks.CHEST, 28);
		b.put(p, SUIT, 0.9f, EraThreeTestKit.TYPES);
		h.onEachTick(() -> EraThreeLegion.tickForTests(p));
		h.runAfterDelay(5, () -> {
			p.setXRot(-85f);
			com.projecthero.mod.ironman.TonyStark.state(p).abilityReadyAt.clear();
			h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraThreeCommon.cKeyForTests(p, 2), "ordered");
		});
		h.succeedWhen(() -> {
			List<IronManSentryEntity> led = EraThreeLegion.commanded(p, p.getUUID());
			h.assertTrue(led.size() == 1 && !led.get(0).joiningSquad() && b.inside() == 0, "in the squad: " + led.size());
			led.forEach(IronManSentryEntity::discard);
			b.end();
			leave(h, p);
		});
	}

	/** v0.18.12 (user: "only show armours that are in sentry mode"): the HUD never lists a suit in a chest, only one in Sentry Mode. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "storage_call_hud")
	public void theHudShowsOnlySentrySuits(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.LEGION);
		Box b = Box.of(h, p, Blocks.CHEST, 28);
		b.put(p, SUIT, 0.9f, EraThreeTestKit.TYPES);
		h.assertTrue(com.projecthero.mod.ironman.suit.HudSuits.find(p).rows().isEmpty(), "a suit in a chest doesn't show");
		IronManSentryEntity s = EraThreeTestKit.park(h, p);
		var near = com.projecthero.mod.ironman.suit.HudSuits.find(p).rows();
		h.assertTrue(near.size() == 1 && near.get(0).suitId().equals(EraThree.LEGION) && near.get(0).wearer().isEmpty(), "one in Sentry Mode does: " + near);
		s.discard();
		h.assertTrue(com.projecthero.mod.ironman.suit.HudSuits.find(p).rows().isEmpty(), "gone again");
		b.end();
		leave(h, p);
		h.succeed();
	}
}
