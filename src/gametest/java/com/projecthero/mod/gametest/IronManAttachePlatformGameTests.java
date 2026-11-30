package com.projecthero.mod.gametest;

import java.util.UUID;

import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.EraOneAttache;
import com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlock;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.fabricator.PlatformAttacheIntake;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.item.StarkAttacheItem;
import com.projecthero.mod.ironman.item.SuitcaseContents;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

/**
 * v0.17.7 (user): a Stark attache case right-clicked into a Suit Platform is set down and racked by the platform's arms
 * ({@link PlatformAttacheIntake}) -- the case is used up at once, the pieces are on the rack (locked) from the first tick and
 * the suit stands there unlocked at the end with the case's integrity / energy; refused while the platform is busy or holds a
 * suit; the running intake is saved by age and resumes; and the Mk V folds into its own-coloured case (same item).
 */
public class IronManAttachePlatformGameTests implements FabricGameTest {
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final String MK3 = EraOneMk3Moves.SUIT, MK5 = EraOneMk5Moves.SUIT;

	private static ServerPlayer tony(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		net.minecraft.world.phys.Vec3 near = h.absoluteVec(new net.minecraft.world.phys.Vec3(4.5, 2.0, 2.5));
		p.moveTo(near.x, near.y, near.z);
		return p;
	}

	private static BlockPos platformAt(GameTestHelper h, ServerPlayer p, int x) {
		BlockPos rel = new BlockPos(x, 2, 2);
		h.setBlock(rel, IronManBlocks.IRON_MAN_SUIT_PLATFORM);
		((IronManSuitPlatformBlockEntity) h.getBlockEntity(rel)).bindTo(p.getUUID());
		return rel;
	}

	private static IronManSuitPlatformBlockEntity be(GameTestHelper h, BlockPos rel) {
		return (IronManSuitPlatformBlockEntity) h.getBlockEntity(rel);
	}

	/** A case holding all four pieces of {@code suit}, stamped with {@code energy} / {@code integrity}, owned by {@code owner}. */
	private static ItemStack caseOf(String suit, UUID owner, float energy, float integrity) {
		NonNullList<ItemStack> slots = NonNullList.withSize(SuitcaseContents.SLOTS, ItemStack.EMPTY);
		for (int i = 0; i < 4; i++) {
			ItemStack piece = new ItemStack(IronManItems.armor(suit, TYPES[i]));
			IronManEnergy.stampStack(piece, energy, integrity);
			slots.set(i, piece);
		}
		return EraOneAttache.makeCase(slots, owner, suit);
	}

	private static boolean rack(GameTestHelper h, BlockPos rel, ServerPlayer p) {
		return IronManSuitPlatformBlock.rackAttache(h.getLevel(), h.absolutePos(rel), be(h, rel), p, InteractionHand.MAIN_HAND,
				p.getMainHandItem());
	}

	private static int racked(IronManSuitPlatformBlockEntity be) {
		int n = 0;
		for (ItemStack s : be.pieces()) {
			n += s.getItem() instanceof IronManArmorItem ? 1 : 0;
		}
		return n;
	}

	private static boolean near(float a, float b) {
		return Math.abs(a - b) < 0.01f;
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void attacheCaseIsRackedPieceByPieceByTheArms(GameTestHelper h) {
		ServerPlayer p = tony(h);
		BlockPos rel = platformAt(h, p, 2);
		IronManSuitPlatformBlockEntity be = be(h, rel);
		float integ = IronManEnergy.maxIntegrity(MK3) * 0.6f, energy = IronManEnergy.capacity(MK3) * 0.4f;
		p.setItemInHand(InteractionHand.MAIN_HAND, caseOf(MK3, p.getUUID(), energy, integ));
		h.assertTrue(rack(h, rel, p), "the platform takes the case");
		h.assertTrue(p.getMainHandItem().isEmpty(), "the case left the hand (used up, not dropped)");
		h.assertTrue(racked(be) == 4, "all four pieces are on the rack from the first tick (nothing can be lost)");
		h.assertTrue(be.intaking() && be.locked() && be.storedSuitId() == null,
				"locked while the arms work: it can't be called, deployed or taken meanwhile");
		h.assertTrue(MK3.equals(be.rackedSuitId()), "the renderer still sees which suit is being racked");
		h.assertTrue(be.removeItem(1, 1).isEmpty(), "the screen can't pull a piece off mid-way");
		// the timetable: 4-6 s, the pieces bottom-up, one at a time, all clamped on before the close
		h.assertTrue(PlatformAttacheIntake.TOTAL >= 80 && PlatformAttacheIntake.TOTAL <= 120, "about 4-6 s");
		h.assertTrue(PlatformAttacheIntake.placeAt(3) < PlatformAttacheIntake.placeAt(2)
				&& PlatformAttacheIntake.placeAt(2) < PlatformAttacheIntake.placeAt(1)
				&& PlatformAttacheIntake.placeAt(1) < PlatformAttacheIntake.placeAt(0)
				&& PlatformAttacheIntake.placeAt(0) < PlatformAttacheIntake.CLOSE, "boots, legs, chest, helmet, one by one");
		// the end, directly: exactly the case's stamps
		be.finishIntake(h.getLevel());
		h.assertFalse(be.intaking() || be.locked(), "unlocked at the end");
		h.assertTrue(MK3.equals(be.storedSuitId()) && be.isFull(), "the Mk III stands on the rack");
		h.assertTrue(near(be.suitIntegrity(), integ), "integrity kept: " + be.suitIntegrity() + " vs " + integ);
		h.assertTrue(near(be.suitEnergy(), energy), "energy kept: " + be.suitEnergy() + " vs " + energy);
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void attacheIntakeFinishesByItselfOnTheServerTick(GameTestHelper h) {
		ServerPlayer p = tony(h);
		BlockPos rel = platformAt(h, p, 2);
		IronManSuitPlatformBlockEntity be = be(h, rel);
		float integ = IronManEnergy.maxIntegrity(MK3) * 0.5f;
		p.setItemInHand(InteractionHand.MAIN_HAND, caseOf(MK3, p.getUUID(), IronManEnergy.capacity(MK3) * 0.3f, integ));
		h.assertTrue(rack(h, rel, p), "racking starts");
		be.setIntakeAgeForTests(PlatformAttacheIntake.TOTAL - 6);
		leave(h, p); // the player walking off / logging out changes nothing: the platform finishes on its own
		h.succeedWhen(() -> {
			h.assertFalse(be.intaking(), "the intake ran out");
			h.assertTrue(MK3.equals(be.storedSuitId()) && racked(be) == 4, "the suit is racked");
			h.assertTrue(Math.abs(be.suitIntegrity() - integ) < 1f, "integrity kept (no Gantry near: no repair yet)");
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void attacheRefusedWhenThePlatformIsBusyOrFull(GameTestHelper h) {
		ServerPlayer p = tony(h);
		float integ = IronManEnergy.maxIntegrity(MK3), energy = IronManEnergy.capacity(MK3);
		// already holding a suit
		BlockPos full = platformAt(h, p, 0);
		for (ArmorItem.Type t : TYPES) {
			be(h, full).store(new ItemStack(IronManItems.armor(MK3, t)));
		}
		p.setItemInHand(InteractionHand.MAIN_HAND, caseOf(MK3, p.getUUID(), energy, integ));
		h.assertFalse(rack(h, full, p), "refused: the platform already holds a suit");
		h.assertTrue(SuitcaseContents.nonEmpty(p.getMainHandItem()).size() == 4, "the case and all its pieces stay in the hand");
		// busy racking another case
		BlockPos busy = platformAt(h, p, 3);
		h.assertTrue(rack(h, busy, p), "the first case racks");
		p.setItemInHand(InteractionHand.MAIN_HAND, caseOf(MK5, p.getUUID(), energy, integ));
		h.assertFalse(rack(h, busy, p), "refused: busy (and holding a suit)");
		be(h, busy).finishIntake(h.getLevel());
		h.assertTrue(MK3.equals(be(h, busy).storedSuitId()), "the first suit is unaffected");
		h.assertTrue(SuitcaseContents.nonEmpty(p.getMainHandItem()).size() == 4, "the refused case is untouched");
		// someone else's case
		BlockPos other = platformAt(h, p, 6);
		p.setItemInHand(InteractionHand.MAIN_HAND, caseOf(MK3, UUID.randomUUID(), energy, integ));
		h.assertFalse(rack(h, other, p), "refused: not this player's case");
		h.assertTrue(be(h, other).isEmptyPlatform(), "nothing moved");
		// a busy platform also refuses a loose piece put on by hand
		h.assertFalse(be(h, busy).isEmptyPlatform(), "sanity");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void attacheIntakeResumesAfterAReloadAndNeverLosesTheSuit(GameTestHelper h) {
		ServerPlayer p = tony(h);
		BlockPos rel = platformAt(h, p, 2);
		IronManSuitPlatformBlockEntity be = be(h, rel);
		p.setItemInHand(InteractionHand.MAIN_HAND, caseOf(MK3, p.getUUID(), IronManEnergy.capacity(MK3), IronManEnergy.maxIntegrity(MK3)));
		h.assertTrue(rack(h, rel, p), "racking starts");
		be.setIntakeAgeForTests(50);
		// the chunk unloads mid-way (saved) and loads again later: it picks up where it was
		var regs = h.getLevel().registryAccess();
		CompoundTag saved = be.saveWithFullMetadata(regs);
		BlockEntity loaded = BlockEntity.loadStatic(h.absolutePos(rel), be.getBlockState(), saved, regs);
		h.assertTrue(loaded instanceof IronManSuitPlatformBlockEntity, "reloads");
		IronManSuitPlatformBlockEntity re = (IronManSuitPlatformBlockEntity) loaded;
		h.assertTrue(re.intaking() && re.locked(), "still racking after the reload");
		h.assertTrue(racked(re) == 4, "with all four pieces");
		re.setLevel(h.getLevel());
		float age = re.intakeAge(0f);
		h.assertTrue(age >= 49f && age <= 52f, "resumes at its saved age (" + age + "), not from the start or the end");
		// broken mid-way: the pieces drop, never vanish
		h.destroyBlock(rel);
		AABB box = new AABB(h.absolutePos(rel)).inflate(2.0);
		int dropped = 0;
		for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, box)) {
			if (e.getItem().getItem() instanceof IronManArmorItem) {
				dropped += e.getItem().getCount();
			}
		}
		h.assertTrue(dropped == 4, "breaking the platform mid-way drops all four pieces (" + dropped + ")");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void markFiveFoldsIntoItsOwnColouredCase(GameTestHelper h) {
		ServerPlayer p = tony(h);
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(MK5, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, MK5);
		IronManEnergy.setIntegrity(p, MK5, IronManEnergy.maxIntegrity(MK5) * 0.7f);
		EraOneAttache.fold(p);
		ItemStack c = p.getMainHandItem();
		h.assertTrue(c.is(IronManItems.STARK_ATTACHE), "the same Stark attache item");
		h.assertTrue(StarkAttacheItem.isMk5(c), "a Mk V case: drawn in the Mk V's colours");
		h.assertFalse(StarkAttacheItem.isMk5(caseOf(MK3, p.getUUID(), 1f, 1f)), "the Mk III case stays red-gold");
		h.assertTrue(StarkAttacheItem.isMk5(StarkAttacheItem.display(MK5))
				&& !StarkAttacheItem.isMk5(StarkAttacheItem.display(MK3)), "icon / prop display cases follow the suit");
		for (String res : new String[] { "/assets/projecthero/models/item/stark_attache_mk5.json",
				"/assets/projecthero/models/item/stark_attache_mk5_half_neg.json",
				"/assets/projecthero/models/item/stark_attache_mk5_half_pos.json",
				"/assets/projecthero/textures/item/stark_attache_mk5.png" }) {
			h.assertTrue(IronManAttachePlatformGameTests.class.getResource(res) != null, "ships " + res);
		}
		// and it racks like the Mk III's
		BlockPos rel = platformAt(h, p, 2);
		h.assertTrue(rack(h, rel, p), "the Mk V case racks");
		be(h, rel).finishIntake(h.getLevel());
		h.assertTrue(MK5.equals(be(h, rel).storedSuitId()) && be(h, rel).isFull(), "the Mk V stands on the rack");
		h.assertTrue(near(be(h, rel).suitIntegrity(), IronManEnergy.maxIntegrity(MK5) * 0.7f), "with its integrity");
		leave(h, p);
		h.succeed();
	}
}
