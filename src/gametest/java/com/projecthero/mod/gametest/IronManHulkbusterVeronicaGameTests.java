package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.ironman.HulkbusterInnerSuit;
import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.HulkbusterPlateSchedule;
import com.projecthero.mod.ironman.HulkbusterShield;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.IronManDamage;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicRouter;
import com.projecthero.mod.ironman.crate.HulkbusterCrate;
import com.projecthero.mod.ironman.crate.HulkbusterCrateEntity;
import com.projecthero.mod.ironman.crate.HulkbusterOrbit;
import com.projecthero.mod.ironman.entity.HulkbusterPodEntity;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.item.SuitcaseContents;
import com.projecthero.mod.ironman.suit.IronManPlatformReturn;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.16.7 (user) Hulkbuster "Veronica" overhaul: the single-use Uplink and the suit's way home, per-part damage and the
 * moves it takes offline, the Replacement Pod's timing (3 s in, ~8 s of repair, worn and on a wrecked Sentry), the inner
 * suit kept under the Hulkbuster across every way out (Sentry step-out, wreck, death with / without keepInventory, a
 * save / load, a revoke, a slot already taken), and the mid-air build. See {@code docs/HULKBUSTER_V0167.md}.
 */
public class IronManHulkbusterVeronicaGameTests implements FabricGameTest {
	private static final String HB = "mark_8";
	private static final String MK3 = "mark_iii";
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };

	private static void floor(GameTestHelper h) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
	}

	private static ServerPlayer tony(GameTestHelper h, BlockPos rel) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(rel));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.setOnGround(true);
		return p;
	}

	private static void wear(ServerPlayer p, String suit, float integrity) {
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(suit, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, suit);
		IronManEnergy.setIntegrity(p, suit, integrity);
		IronManEnergy.setEnergy(p, suit, IronManEnergy.capacity(suit));
	}

	/** Mk III on (333 integrity, 444 energy), then the Hulkbuster put on over it the way the step-in does. */
	private static void hulkbusterOverMk3(ServerPlayer p, float hbIntegrity) {
		wear(p, MK3, 333f);
		IronManEnergy.setEnergy(p, MK3, 444f);
		HulkbusterInnerSuit.stash(p);
		wear(p, HB, hbIntegrity);
	}

	private static boolean wearsMk3(ServerPlayer p) {
		return IronManArmor.wearingFullSuit(p, MK3);
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		for (IronManSentryEntity s : h.getLevel().getEntities(IronManEntityTypes.SENTRY, new AABB(p.position(), p.position()).inflate(40),
				s -> p.getUUID().equals(s.ownerId()))) {
			s.discard();
		}
		for (HulkbusterPodEntity pod : h.getLevel().getEntities(IronManEntityTypes.HULKBUSTER_POD,
				new AABB(p.position(), p.position()).inflate(80), pod -> p.getUUID().equals(pod.ownerUuid()))) {
			pod.discard();
		}
		HulkbusterShield.forget(p.getUUID());
		if (p.isPassenger()) {
			p.stopRiding();
		}
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	private static int count(ServerPlayer p, String suit) {
		int n = 0;
		for (ItemStack s : p.getInventory().items) {
			n += s.getItem() instanceof IronManArmorItem a && suit.equals(a.suitId()) ? 1 : 0;
		}
		return n;
	}

	// ================================================================== 1. the reusable Uplink and the orbit

	private static ItemStack onlyUplink(ServerPlayer p) {
		ItemStack up = ItemStack.EMPTY;
		for (ItemStack st : p.getInventory().items) {
			if (st.is(IronManItems.HULKBUSTER_UPLINK)) {
				h_assert(up.isEmpty(), "only one Uplink");
				up = st;
			}
		}
		return up;
	}

	private static void h_assert(boolean ok, String what) {
		if (!ok) {
			throw new net.minecraft.gametest.framework.GameTestAssertException(what);
		}
	}

	private static int uplinks(ServerPlayer p) {
		int n = 0;
		for (ItemStack st : p.getInventory().items) {
			n += st.is(IronManItems.HULKBUSTER_UPLINK) ? 1 : 0;
		}
		return n;
	}

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true)
	public void theUplinkIsReusableAndTheSuitGoesBackToOrbitUnhealed(GameTestHelper h) {
		floor(h);
		ServerPlayer p = tony(h, new BlockPos(0, 2, 0));
		h.setBlock(new BlockPos(7, 2, 7), IronManBlocks.IRON_MAN_SUIT_PLATFORM);
		IronManSuitPlatformBlockEntity be = (IronManSuitPlatformBlockEntity) h.getBlockEntity(new BlockPos(7, 2, 7));
		be.bindTo(p.getUUID());
		for (ArmorItem.Type t : TYPES) {
			ItemStack piece = new ItemStack(IronManItems.armor(HB, t));
			IronManEnergy.stampStack(piece, IronManEnergy.FULL, 3000f);
			h.assertTrue(be.store(piece), "racked");
		}
		// the Uplink tab: the suit leaves the platform for orbit, the player gets its Uplink (a key)
		h.assertTrue(be.packUplink(p) && be.isEmptyPlatform(), "the Uplink tab");
		HulkbusterOrbit orbit = HulkbusterOrbit.get(h.getLevel().getServer());
		ItemStack up = onlyUplink(p);
		HulkbusterOrbit.Slot slot = orbit.slotOfKey(up);
		h.assertTrue(slot != null && slot.inOrbit && slot.pieces().size() == 4, "the suit is in orbit");
		h.assertTrue(slot.pieces().stream().allMatch(s -> slot.id.equals(HulkbusterOrbit.linkOf(s))), "every piece knows its slot");
		h.assertTrue(SuitcaseContents.isLegacyEmpty(up), "the Uplink holds no stacks itself");
		// calling it does NOT use it up
		// v0.17.7 (user) the Uplink HUD line: "ready to deploy" only, until it has been called once since it left the platform
		HulkbusterOrbit.hudView(onlyUplink(p), slot, p);
		h.assertFalse(slot.called || onlyUplink(p).get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag().contains(HulkbusterOrbit.HUD_PCT_KEY),
				"not called yet: no integrity / pods on the HUD");
		h.assertTrue(HulkbusterCrate.callTo(p, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 2, 4)))), "called");
		HulkbusterOrbit.hudView(onlyUplink(p), slot, p);
		net.minecraft.nbt.CompoundTag hud = onlyUplink(p).get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag();
		h.assertTrue(slot.called && hud.getBoolean(HulkbusterOrbit.HUD_CALLED_KEY), "called once: the HUD shows its integrity and pods from now on");
		h.assertTrue(uplinks(p) == 1 && orbit.slotOfKey(onlyUplink(p)) == slot, "the Uplink stays, still the live key");
		h.assertTrue(!slot.inOrbit && slot.pieces().isEmpty(), "the suit left orbit");
		h.assertFalse(HulkbusterCrate.callTo(p, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 2, 4)))), "no second suit");
		HulkbusterCrateEntity crate = h.getLevel().getEntities(IronManEntityTypes.HULKBUSTER_CRATE,
				new AABB(p.position(), p.position()).inflate(40), c -> p.getUUID().equals(c.ownerId())).get(0);
		h.assertTrue(slot.id.equals(crate.carriedLink()), "the crate carries that suit");
		crate.kill(); // a crate cleared away mid-flight: the suit goes back up, never lost
		h.assertTrue(slot.inOrbit && slot.pieces().size() == 4, "back in orbit");
		// worn and damaged, then folded: it goes back to ORBIT (not the platform) exactly as damaged
		List<ItemStack> pieces = orbit.takeDown(slot);
		HulkbusterParts.setPieces(pieces.get(1), (1 << HulkbusterParts.RARM) | (1 << HulkbusterParts.LLEG), 0); // v0.17.7: two destroyed pieces
		HulkbusterCrate.toOrbit(h.getLevel(), p, pieces, 800f, p.position()); // what the fold's lift ends with
		h.assertTrue(slot.inOrbit && Math.abs(slot.integrity - 800f) < 1f, "in orbit at 2000 integrity, unhealed (" + slot.integrity + ")");
		h.assertTrue(HulkbusterParts.brokenPieces(slot.stacks[1]) == ((1 << HulkbusterParts.RARM) | (1 << HulkbusterParts.LLEG)), "the destroyed pieces kept");
		h.assertTrue(be.isEmptyPlatform(), "it did not fly home to the platform");
		h.assertTrue(uplinks(p) == 1, "no extra Uplink");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theUplinkBackInAPlatformRacksTheSuitAndIsUsedUp(GameTestHelper h) {
		floor(h);
		ServerPlayer p = tony(h, new BlockPos(0, 2, 0));
		h.setBlock(new BlockPos(6, 2, 6), IronManBlocks.IRON_MAN_SUIT_PLATFORM);
		IronManSuitPlatformBlockEntity be = (IronManSuitPlatformBlockEntity) h.getBlockEntity(new BlockPos(6, 2, 6));
		be.bindTo(p.getUUID());
		HulkbusterOrbit orbit = HulkbusterOrbit.get(h.getLevel().getServer());
		ItemStack up = new ItemStack(IronManItems.HULKBUSTER_UPLINK);
		List<ItemStack> fresh = new java.util.ArrayList<>();
		for (ArmorItem.Type t : TYPES) {
			fresh.add(new ItemStack(IronManItems.armor(HB, t)));
		}
		HulkbusterOrbit.Slot slot = orbit.create(p.getUUID(), fresh, 600f);
		HulkbusterOrbit.bindKey(up, slot);
		p.getInventory().items.set(0, up);
		// while the suit is down the platform refuses (it would double it)
		List<ItemStack> down = orbit.takeDown(slot);
		h.assertFalse(be.storeUplink(p, up), "refused while the suit is down");
		h.assertTrue(HulkbusterCrate.rackRefusal(h.getLevel().getServer(), up).equals("uplink_down"), "and says why");
		h.assertTrue(be.isEmptyPlatform() && !up.isEmpty(), "nothing moved");
		orbit.store(slot, down, 600f);
		// in orbit: it comes home onto the rack, as damaged as it was, and the Uplink is used up
		h.assertTrue(be.storeUplink(p, up), "racked");
		h.assertTrue(be.holdsHulkbuster() && Math.abs(be.suitIntegrity() - 600f) < 1f, "the whole suit on the rack (" + be.suitIntegrity() + ")");
		h.assertTrue(up.isEmpty() && uplinks(p) == 0, "the Uplink is used up");
		h.assertTrue(orbit.slot(slot.id) == null, "the orbit slot is closed");
		for (int i = 0; i < 4; i++) {
			h.assertTrue(HulkbusterOrbit.linkOf(be.getItem(i)) == null, "the racked pieces carry no orbit slot any more");
		}
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void noUplinkDuplicatesTheSuit(GameTestHelper h) {
		floor(h);
		ServerPlayer p = tony(h, new BlockPos(0, 2, 0));
		HulkbusterOrbit orbit = HulkbusterOrbit.get(h.getLevel().getServer());
		List<ItemStack> fresh = new java.util.ArrayList<>();
		for (ArmorItem.Type t : TYPES) {
			fresh.add(new ItemStack(IronManItems.armor(HB, t)));
		}
		HulkbusterOrbit.Slot slot = orbit.create(p.getUUID(), fresh, 4000f);
		ItemStack up = new ItemStack(IronManItems.HULKBUSTER_UPLINK);
		HulkbusterOrbit.bindKey(up, slot);
		ItemStack copy = up.copy(); // a copied key (creative middle-click)
		h.setBlock(new BlockPos(6, 2, 6), IronManBlocks.IRON_MAN_SUIT_PLATFORM);
		IronManSuitPlatformBlockEntity a = (IronManSuitPlatformBlockEntity) h.getBlockEntity(new BlockPos(6, 2, 6));
		h.setBlock(new BlockPos(3, 2, 6), IronManBlocks.IRON_MAN_SUIT_PLATFORM);
		IronManSuitPlatformBlockEntity b = (IronManSuitPlatformBlockEntity) h.getBlockEntity(new BlockPos(3, 2, 6));
		h.assertTrue(a.storeUplink(p, up), "the first key brings the suit home");
		h.assertFalse(b.storeUplink(p, copy), "the copy brings nothing: there is one suit");
		h.assertTrue(b.isEmptyPlatform(), "the second rack stays empty");
		// a second set of pieces claiming a slot that already holds its suit is never merged into it
		List<ItemStack> again = new java.util.ArrayList<>();
		for (ArmorItem.Type t : TYPES) {
			again.add(new ItemStack(IronManItems.armor(HB, t)));
		}
		HulkbusterOrbit.Slot s2 = orbit.create(p.getUUID(), again, 4000f);
		List<ItemStack> clones = new java.util.ArrayList<>();
		for (ItemStack s : s2.stacks) {
			clones.add(s.copy());
		}
		HulkbusterCrate.toOrbit(h.getLevel(), p, clones, 4000f, p.position());
		h.assertTrue(s2.pieces().size() == 4, "the slot still holds just its own four");
		h.assertTrue(count(p, HB) == 4 && clones.stream().allMatch(c -> c.isEmpty() || HulkbusterOrbit.linkOf(c) == null),
				"the extra set comes back loose and unlinked (" + count(p, HB) + ")");
		// Re-link: a lost key is replaced and the old one goes dead
		ItemStack lost = new ItemStack(IronManItems.HULKBUSTER_UPLINK);
		HulkbusterOrbit.bindKey(lost, s2);
		h.assertTrue(orbit.keyless(p) == s2, "a Hulkbuster whose key isn't carried");
		ItemStack fresh2 = HulkbusterCrate.relink(p);
		h.assertTrue(fresh2 != null && orbit.slotOfKey(fresh2) == s2, "a new key");
		h.assertTrue(orbit.slotOfKey(lost) == null, "the lost one is dead");
		h.assertTrue(orbit.keyless(p) == null, "nothing more to re-link");
		h.assertTrue(HulkbusterCrate.rackRefusal(h.getLevel().getServer(), lost).equals("uplink_dead"), "a dead key racks nothing");
		leave(h, p);
		h.succeed();
	}

	// ================================================================== 2. per-part damage


	// ================================================================== 3. the Replacement Pod

	// (v0.17.7: the worn suit's whole-suit Replacement Pod is gone -- V swaps one part, IronManHulkbusterMovesetGameTests; the wreck pod stays)

	// (v0.17.7 (user): a wrecked Hulkbuster is field-repaired with all 3 pod charges -- IronManHulkbusterMovesetGameTests.atZeroThePilotIsOutAndThreeChargesFieldRepairIt)

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true, timeoutTicks = 400)
	public void theUplinkRecallsAWreckToOrbitAsAWreck(GameTestHelper h) {
		floor(h);
		ServerPlayer p = tony(h, new BlockPos(4, 2, 4));
		HulkbusterOrbit orbit = HulkbusterOrbit.get(h.getLevel().getServer());
		List<ItemStack> fresh = new java.util.ArrayList<>();
		for (ArmorItem.Type t : TYPES) {
			fresh.add(new ItemStack(IronManItems.armor(HB, t)));
		}
		HulkbusterOrbit.Slot slot = orbit.create(p.getUUID(), fresh, 15f);
		ItemStack key = new ItemStack(IronManItems.HULKBUSTER_UPLINK);
		HulkbusterOrbit.bindKey(key, slot);
		p.getInventory().items.set(3, key);
		List<ItemStack> worn = orbit.takeDown(slot); // called down and stepped into
		for (ItemStack piece : worn) {
			p.setItemSlot(IronManSuitUpManagerSlots.of(piece), piece);
		}
		TonyStark.setActiveSuit(p, HB);
		IronManEnergy.setIntegrity(p, HB, 15f);
		IronManEnergy.setEnergy(p, HB, IronManEnergy.capacity(HB));
		h.assertFalse(IronManDamage.onAllowDamage(p, h.getLevel().damageSources().generic(), 40f), "wrecked");
		IronManSentryEntity s = h.getLevel().getEntities(IronManEntityTypes.SENTRY, new AABB(p.position(), p.position()).inflate(8),
				e -> p.getUUID().equals(e.ownerId())).get(0);
		h.assertTrue(s.wrecked(), "a wreck standing in the world");
		Vec3 away = s.position().add(0, 0, -6);
		p.teleportTo(h.getLevel(), away.x, away.y, away.z, 0f, 0f);
		h.assertTrue(HulkbusterCrate.use(p, key, false), "the Uplink recalls the wreck");
		h.assertTrue(com.projecthero.mod.ironman.entity.HulkbusterPodEntity.recalling(h.getLevel(), s) != null, "a Veronica pod is coming for it (v0.17.7)");
		h.succeedWhen(() -> {
			h.assertTrue(slot.inOrbit && slot.pieces().size() == 4, "back in orbit");
			h.assertTrue(slot.integrity < 1f, "still a wreck up there: nothing repairs it in orbit (" + slot.integrity + ")");
			h.assertTrue(s.isRemoved(), "the wreck left the world");
			h.assertTrue(uplinks(p) == 1, "the Uplink stays");
			leave(h, p);
		});
	}

	/** Which armour slot a piece goes in. */
	private static final class IronManSuitUpManagerSlots {
		static EquipmentSlot of(ItemStack piece) {
			return ((ArmorItem) piece.getItem()).getEquipmentSlot();
		}
	}

	// ================================================================== 4. the inner suit

	@GameTest(template = EMPTY_STRUCTURE)
	public void theInnerSuitComesBackOnTheSentryStepOut(GameTestHelper h) {
		floor(h);
		ServerPlayer p = tony(h, new BlockPos(3, 2, 3));
		hulkbusterOverMk3(p, 3000f);
		h.assertTrue(HulkbusterInnerSuit.has(p) && MK3.equals(HulkbusterInnerSuit.stashedSuit(p)), "the Mk III is kept");
		h.assertTrue(IronManArmor.wearingFullSuit(p, HB), "the Hulkbuster on top");
		HulkbusterInnerSuit.tick(p);
		h.assertTrue(HulkbusterInnerSuit.has(p), "nothing comes back while the Hulkbuster is on");
		h.assertTrue(IronManSentryEntity.deploy(p) != null, "Sentry Mode: climb out");
		HulkbusterInnerSuit.tick(p);
		h.assertTrue(wearsMk3(p) && !HulkbusterInnerSuit.has(p), "back in the Mk III");
		h.assertTrue(Math.abs(IronManEnergy.integrity(p, MK3) - 333f) < 1f, "with its integrity (" + IronManEnergy.integrity(p, MK3) + ")");
		h.assertTrue(Math.abs(IronManEnergy.energy(p, MK3) - 444f) < 1f, "and its energy (" + IronManEnergy.energy(p, MK3) + ")");
		h.assertTrue(MK3.equals(TonyStark.state(p).activeSuit), "the Mk III is the active suit again");
		// and the Hulkbuster closes round it again, keeping it
		IronManSentryEntity s = h.getLevel().getEntities(IronManEntityTypes.SENTRY, new AABB(p.position(), p.position()).inflate(8),
				e -> p.getUUID().equals(e.ownerId())).get(0);
		h.assertTrue(s.canWrap(p), "the Hulkbuster may close round a worn suit");
		s.equipOnto(p);
		h.assertTrue(IronManArmor.wearingFullSuit(p, HB) && HulkbusterInnerSuit.has(p), "in the Hulkbuster again, the Mk III underneath");
		h.assertTrue(count(p, MK3) == 0, "nothing of the Mk III spilled into the pack");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theInnerSuitComesBackWhenTheHulkbusterIsWrecked(GameTestHelper h) {
		floor(h);
		ServerPlayer p = tony(h, new BlockPos(3, 2, 3));
		hulkbusterOverMk3(p, 15f);
		h.assertFalse(IronManDamage.onAllowDamage(p, h.getLevel().damageSources().generic(), 40f), "the killing blow");
		h.assertFalse(IronManArmor.wearingFullSuit(p, HB), "thrown out");
		HulkbusterInnerSuit.tick(p);
		h.assertTrue(wearsMk3(p), "in the Mk III");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void deathDropsTheInnerSuitUnlessKeepInventory(GameTestHelper h) {
		ServerPlayer p = tony(h, new BlockPos(3, 2, 3));
		GameRules.BooleanValue rule = h.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
		boolean old = rule.get();
		try {
			rule.set(true, h.getLevel().getServer());
			hulkbusterOverMk3(p, 3000f);
			HulkbusterInnerSuit.onDeath(p);
			h.assertTrue(HulkbusterInnerSuit.has(p), "keepInventory keeps it (copied to the respawned player)");
			rule.set(false, h.getLevel().getServer());
			HulkbusterInnerSuit.onDeath(p);
			h.assertFalse(HulkbusterInnerSuit.has(p), "otherwise it drops");
			List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(3),
					e -> e.getItem().getItem() instanceof IronManArmorItem a && MK3.equals(a.suitId()));
			h.assertTrue(drops.size() == 4, "all four Mk III pieces on the ground (" + drops.size() + ")");
			drops.forEach(ItemEntity::discard);
		} finally {
			rule.set(old, h.getLevel().getServer());
		}
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theInnerSuitSurvivesASaveAndLoad(GameTestHelper h) {
		ServerPlayer p = tony(h, new BlockPos(3, 2, 3));
		hulkbusterOverMk3(p, 3000f);
		CompoundTag tag = new CompoundTag();
		p.saveWithoutId(tag);
		p.removeAttached(com.projecthero.mod.attachment.ModAttachments.HULKBUSTER_INNER_SUIT);
		h.assertFalse(HulkbusterInnerSuit.has(p), "cleared");
		p.load(tag);
		h.assertTrue(HulkbusterInnerSuit.has(p) && MK3.equals(HulkbusterInnerSuit.stashedSuit(p)), "back after a load (logout / login)");
		ItemStack chest = HulkbusterInnerSuit.stashed(p, 1);
		h.assertTrue(chest.getItem() instanceof IronManArmorItem a && MK3.equals(a.suitId())
				&& Math.abs(IronManEnergy.stackIntegrity(chest, MK3) - 333f) < 1f, "whole, integrity stamped");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aRevokeOrATakenSlotNeverDeletesTheInnerSuit(GameTestHelper h) {
		ServerPlayer p = tony(h, new BlockPos(3, 2, 3));
		hulkbusterOverMk3(p, 3000f);
		TonyStark.revoke(p);
		IronManArmor.enforce(p); // the armour is rejected (into the pack)
		HulkbusterInnerSuit.tick(p);
		h.assertFalse(HulkbusterInnerSuit.has(p), "restored");
		h.assertFalse(IronManArmor.wearingAnyIronMan(p), "nothing Iron Man worn without the power");
		h.assertTrue(count(p, MK3) == 4 && count(p, HB) == 4, "both suits in the pack (" + count(p, MK3) + ", " + count(p, HB) + ")");
		// a slot already taken: that piece goes to the pack instead
		ServerPlayer q = tony(h, new BlockPos(5, 2, 5));
		hulkbusterOverMk3(q, 3000f);
		for (EquipmentSlot s : SLOTS) {
			q.setItemSlot(s, ItemStack.EMPTY);
		}
		q.setItemSlot(EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.DIAMOND_HELMET));
		HulkbusterInnerSuit.tick(q);
		h.assertTrue(q.getItemBySlot(EquipmentSlot.HEAD).is(net.minecraft.world.item.Items.DIAMOND_HELMET), "the helmet slot left alone");
		h.assertTrue(count(q, MK3) == 1, "the Mk III helmet in the pack");
		h.assertTrue(q.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof IronManArmorItem a && MK3.equals(a.suitId()), "the rest on");
		leave(h, q);
		leave(h, p);
		h.succeed();
	}

	// ================================================================== 5. the mid-air build

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void theMidAirBuildPutsTheHulkbusterOnOverTheWornSuit(GameTestHelper h) {
		floor(h);
		ServerPlayer p = tony(h, new BlockPos(3, 16, 3));
		p.setOnGround(false);
		wear(p, MK3, 333f);
		IronManFlight.setFlying(p, true);
		p.getInventory().items.set(0, new ItemStack(IronManItems.HULKBUSTER_UPLINK)); // fresh
		p.getInventory().selected = 0;
		h.assertTrue(com.projecthero.mod.ironman.item.HulkbusterUplinkItem.airborne(p), "in the air");
		h.assertTrue(HulkbusterCrate.buildInAir(p), "the Uplink, used in the air, calls the build pod");
		HulkbusterOrbit.Slot slot = HulkbusterOrbit.get(h.getLevel().getServer()).slotOfKey(p.getInventory().items.get(0));
		h.assertTrue(slot != null && !slot.inOrbit, "the Uplink stays (v0.16.7 (user): reusable); its suit is on its way down");
		HulkbusterPodEntity pod = h.getLevel().getEntities(IronManEntityTypes.HULKBUSTER_POD, new AABB(p.position(), p.position()).inflate(80), x -> p.getUUID().equals(x.ownerUuid())).get(0);
		h.assertTrue(slot.id.equals(pod.carriedLink()), "the pod carries that suit");
		h.assertTrue(p.getVehicle() == null && HulkbusterPodEntity.building(p), "v0.18.11: held by the pod, not riding it");
		h.assertTrue(com.projecthero.mod.ironman.suit.IronManSuitUpManager.assembling(p) && com.projecthero.mod.ironman.IronManDamage.suitUpImmune(p), "and protected");
		h.assertTrue(wearsMk3(p), "the Mk III stays on while the pieces go on over it");
		h.assertTrue(pod.goingOn() && pod.plan().hovering() && pod.track().pod(), "the pod has flown up to hold them in the air");
		Vec3 held = pod.hold();
		HulkbusterInnerSuit.tick(p);
		h.assertFalse(HulkbusterInnerSuit.has(p), "nothing stashed yet");
		h.runAtTickTime(h.getTick() + 40, () -> h.assertTrue(p.position().distanceTo(held) < 0.5 && p.fallDistance == 0f, "they don't fall meanwhile"));
		h.runAtTickTime(h.getTick() + HulkbusterPodEntity.BUILD_DONE + 3, () -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, HB), "the Hulkbuster built round them");
			h.assertTrue(HulkbusterInnerSuit.has(p) && MK3.equals(HulkbusterInnerSuit.stashedSuit(p)), "the Mk III kept underneath");
			h.assertFalse(p.isPassenger() || HulkbusterPodEntity.building(p), "let go");
			h.assertTrue(IronManFlight.isFlying(p), "flying in the Hulkbuster");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void aLogoutMidBuildFinishesIt(GameTestHelper h) {
		ServerPlayer p = tony(h, new BlockPos(3, 9, 3));
		p.setOnGround(false);
		p.getInventory().items.set(0, new ItemStack(IronManItems.HULKBUSTER_UPLINK));
		h.assertTrue(HulkbusterCrate.buildInAir(p), "build started");
		HulkbusterPodEntity.completeFor(p); // what the disconnect hook does
		h.assertTrue(IronManArmor.wearingFullSuit(p, HB) && !HulkbusterPodEntity.building(p), "the suit goes on at once");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theBuildOnPlaysOnlyForTheCallOverAnotherSuit(GameTestHelper h) {
		ServerPlayer p = tony(h, new BlockPos(3, 2, 3));
		h.assertFalse(HulkbusterPodEntity.buildsOnOverArmour(p), "no suit on: the pieces fly on whole, no build-on");
		wear(p, MK3, 333f);
		h.assertTrue(HulkbusterPodEntity.buildsOnOverArmour(p), "over the Mk III: the per-texel build-on plays");
		wear(p, HB, 4000f);
		h.assertFalse(HulkbusterPodEntity.buildsOnOverArmour(p), "the Hulkbuster itself is never 'another suit'");
		// stepping in is never a pod build (the client only builds on for a pod): the Sentry closes round you
		for (EquipmentSlot s : SLOTS) {
			p.setItemSlot(s, ItemStack.EMPTY);
		}
		TonyStark.setActiveSuit(p, "");
		List<ItemStack> pieces = new java.util.ArrayList<>();
		for (ArmorItem.Type t : TYPES) {
			pieces.add(new ItemStack(IronManItems.armor(HB, t)));
		}
		IronManSentryEntity s = IronManSentryEntity.standInCrate(h.getLevel(), p.getUUID(), HB, pieces, p.position(), 0f, 4000f);
		s.equipOnto(p);
		h.assertTrue(IronManArmor.wearingFullSuit(p, HB), "stepped in");
		h.assertFalse(HulkbusterPodEntity.building(p) || p.getVehicle() instanceof HulkbusterPodEntity, "no build pod: nothing rebuilds");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void aBuildCutShortSendsTheSuitBackToOrbit(GameTestHelper h) {
		ServerPlayer p = tony(h, new BlockPos(3, 9, 3));
		p.setOnGround(false);
		p.getInventory().items.set(0, new ItemStack(IronManItems.HULKBUSTER_UPLINK));
		h.assertTrue(HulkbusterCrate.buildInAir(p), "build started");
		HulkbusterOrbit.Slot slot = HulkbusterOrbit.get(h.getLevel().getServer()).slotOfKey(p.getInventory().items.get(0));
		HulkbusterPodEntity pod = h.getLevel().getEntities(IronManEntityTypes.HULKBUSTER_POD, new AABB(p.position(), p.position()).inflate(80), x -> p.getUUID().equals(x.ownerUuid())).get(0);
		BlockPos podAt = pod.blockPosition();
		pod.discard(); // the pod gone (cleared away / its chunk destroyed) before the pieces went on
		h.assertTrue(slot.inOrbit && slot.pieces().size() == 4, "the pieces went back up into the slot");
		h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(podAt).inflate(4)).isEmpty(), "nothing dropped");
		h.assertFalse(IronManArmor.wearingAnyIronMan(p), "and nothing was put on");
		leave(h, p);
		h.succeed();
	}
	// ------------------------------------------------------------------ v0.18.11: the workshop pod's timetable

	/**
	 * v0.18.11 ("the pod is the workshop"): the pod has its arms on the pilot before the first piece, the inner layer goes on before the big
	 * plates, the helmet and faceplate last, the lights after it, and the pilot is let go at 7.5 s in a suit already theirs.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theWorkshopBuildsTheSuitInOrder(GameTestHelper h) {
		for (int v : new int[] { com.projecthero.mod.ironman.hulkbuster1.WorkshopClip.GROUND, com.projecthero.mod.ironman.hulkbuster1.WorkshopClip.AIR, com.projecthero.mod.ironman.hulkbuster1.WorkshopClip.HOVER, com.projecthero.mod.ironman.hulkbuster1.WorkshopClip.BARE }) {
			com.projecthero.mod.ironman.hulkbuster1.WorkshopClip.Track k = com.projecthero.mod.ironman.hulkbuster1.WorkshopClip.track(v);
			h.assertTrue(k.visor < k.light && k.light < k.eyes && k.eyes < k.end && k.end <= k.length, k.name + ": shut, powered, worn, let go, over");
			h.assertTrue(k.pod() == (v != com.projecthero.mod.ironman.hulkbuster1.WorkshopClip.BARE), k.name + ": only the short one has no pod");
			h.assertTrue(k.pod() ? Math.round(k.end) == HulkbusterPodEntity.BUILD_DONE : k.end <= 80f, k.name + ": 7.5 s, or a short one without the pod");
			float leg = first(k, "legF"), chest = first(k, "chestF"), helm = first(k, "helm"), visor = first(k, "visor"), whole = first(k, "suit_chest");
			h.assertTrue(leg <= chest && chest < helm && helm <= visor + 12f && visor < whole, k.name + ": legs, chest, helmet, faceplate, whole: " + leg + " " + chest + " "
					+ helm + " " + visor + " " + whole);
			h.assertTrue(whole >= k.visor - 0.5f, k.name + ": the whole suit only once the faceplate is shut");
			h.assertTrue(k.pilot(com.projecthero.mod.ironman.hulkbuster1.WorkshopClip.PILOT, 0f) != null && k.pilot(com.projecthero.mod.ironman.hulkbuster1.WorkshopClip.PILOT, k.end) == null, k.name + ": the pilot is seen until they are shut in");
			for (float t = 0f; t <= k.length; t += 1f) {
				h.assertTrue(k.pilot(com.projecthero.mod.ironman.hulkbuster1.WorkshopClip.EYE, t) != null, k.name + ": first person has eyes at " + t);
			}
			h.assertTrue(k.light(0, k.visor - 1f) == 0f && k.light(1, k.visor - 1f) == 0f && k.light(0, k.end) == 1f && k.light(1, k.end) == 1f, k.name + ": dark while it builds, lit at the end");
		}
		// one clock for everybody: the same three numbers give the same moment, hurrying never jumps, off is on backwards and shorter
		com.projecthero.mod.ironman.hulkbuster1.WorkshopClip.Track g = com.projecthero.mod.ironman.hulkbuster1.WorkshopClip.track(com.projecthero.mod.ironman.hulkbuster1.WorkshopClip.GROUND);
		h.assertTrue(com.projecthero.mod.ironman.hulkbuster1.WorkshopTime.clip(1050, 1000, 0, true, g) == 50f, "50 ticks in");
		float before = com.projecthero.mod.ironman.hulkbuster1.WorkshopTime.clip(1050, 1000, 1050, true, g), after = com.projecthero.mod.ironman.hulkbuster1.WorkshopTime.clip(1051, 1000, 1050, true, g);
		h.assertTrue(before == 50f && Math.abs(after - before - com.projecthero.mod.ironman.hulkbuster1.WorkshopTime.RUSH) < 1e-3f, "in danger it speeds up from where it is");
		h.assertTrue(com.projecthero.mod.ironman.hulkbuster1.WorkshopTime.clip(1000, 1000, 0, false, g) == g.length && com.projecthero.mod.ironman.hulkbuster1.WorkshopTime.clip(1010, 1000, 0, false, g) < g.length, "coming off it runs back");
		int off = com.projecthero.mod.ironman.hulkbuster1.WorkshopTime.ticks(false, g);
		h.assertTrue(off >= 60 && off <= 90, "off you in 3-4.5 s: " + off);
		// the pilot's own size inside the suit (unchanged): the neck on the top of its torso, the head in the helmet
		float headLow = HulkbusterPlateSchedule.PILOT_NECK + HulkbusterPlateSchedule.PILOT_LIFT, headHigh = 2.001f * 0.9375f + HulkbusterPlateSchedule.PILOT_LIFT;
		h.assertTrue(headLow >= 35.45f / 16f && headHigh <= 48.55f / 16f && Math.abs(headLow - 36.6f / 16f) < 0.02f, "the pilot's head sits in the helmet: " + headLow);
		h.succeed();
	}

	/** The clip time at which the first piece called {@code name}... shows. */
	private static float first(com.projecthero.mod.ironman.hulkbuster1.WorkshopClip.Track k, String name) {
		for (float t = 0f; t <= k.length; t += 0.5f) {
			for (com.projecthero.mod.ironman.hulkbuster1.WorkshopClip.Placed q : k.play(t)) {
				if (q.shape().name().startsWith(name)) {
					return t;
				}
			}
		}
		return Float.MAX_VALUE;
	}

	/** Coming off: 4 pieces go up to orbit at the moment the faceplate opens, what was worn underneath is back, the pilot is let go. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void theUplinkTakesTheWornSuitBackToOrbit(GameTestHelper h) {
		floor(h);
		ServerPlayer p = tony(h, new BlockPos(3, 9, 3));
		p.setOnGround(false);
		wear(p, MK3, 333f);
		ItemStack key = new ItemStack(IronManItems.HULKBUSTER_UPLINK);
		p.getInventory().items.set(0, key);
		h.assertTrue(HulkbusterCrate.buildInAir(p), "called");
		HulkbusterPodEntity.completeFor(p);
		h.assertTrue(IronManArmor.wearingFullSuit(p, HB) && HulkbusterInnerSuit.has(p), "worn over the Mk III");
		HulkbusterOrbit.Slot slot = HulkbusterOrbit.get(h.getLevel().getServer()).slotOfKey(p.getInventory().items.get(0));
		p.setOnGround(true);
		IronManFlight.setFlying(p, false);
		h.runAfterDelay(30, () -> {
			h.assertTrue(HulkbusterCrate.use(p, p.getInventory().items.get(0), false), "the Uplink, used in the suit, brings the pod back");
			h.assertTrue(HulkbusterPodEntity.building(p) && IronManArmor.wearingFullSuit(p, HB), "held, still in it");
			h.assertFalse(HulkbusterCrate.use(p, p.getInventory().items.get(0), false), "not twice at once");
		});
		h.runAfterDelay(30 + 60, () -> {
			h.assertTrue(wearsMk3(p) && !HulkbusterInnerSuit.has(p), "back in the Mk III");
			h.assertTrue(slot != null && slot.inOrbit && slot.pieces().size() == 4, "all four pieces in orbit");
		});
		h.runAfterDelay(30 + 90, () -> {
			h.assertFalse(HulkbusterPodEntity.building(p), "let go");
			leave(h, p);
			h.succeed();
		});
	}

	/** Dying in the pod's arms before the suit is theirs: it goes back up, nothing is dropped or doubled. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void aDeathInThePodSendsTheSuitBackToOrbit(GameTestHelper h) {
		floor(h);
		ServerPlayer p = tony(h, new BlockPos(3, 2, 3));
		p.getInventory().items.set(0, new ItemStack(IronManItems.HULKBUSTER_UPLINK));
		h.assertTrue(HulkbusterCrate.buildInAir(p), "called");
		HulkbusterOrbit.Slot slot = HulkbusterOrbit.get(h.getLevel().getServer()).slotOfKey(p.getInventory().items.get(0));
		h.runAfterDelay(20, () -> p.setHealth(0f));
		h.runAfterDelay(25, () -> {
			h.assertTrue(slot.inOrbit && slot.pieces().size() == 4, "the four pieces are back in orbit");
			h.assertFalse(HulkbusterPodEntity.building(p), "nobody held");
			leave(h, p);
			h.succeed();
		});
	}

	/** Tight places: a wall behind turns the pod round, no room at all builds the suit without it. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void thePodTurnsToAFreeSideOrStaysAway(GameTestHelper h) {
		floor(h);
		ServerPlayer p = tony(h, new BlockPos(3, 2, 3));
		for (BlockPos q : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(5, 6, 5))) {
			if (Math.abs(q.getX() - 3) > 1 || Math.abs(q.getZ() - 3) > 1 || q.getY() > 5) {
				h.setBlock(q, net.minecraft.world.level.block.Blocks.STONE);
			}
		}
		h.assertTrue(com.projecthero.mod.ironman.hulkbuster1.WorkshopRoom.find(p).variant() == com.projecthero.mod.ironman.hulkbuster1.WorkshopClip.BARE, "walled in: no pod");
		p.getInventory().items.set(0, new ItemStack(IronManItems.HULKBUSTER_UPLINK));
		h.assertTrue(HulkbusterCrate.use(p, p.getInventory().items.get(0), false), "but the call still works");
		HulkbusterPodEntity.completeFor(p);
		h.assertTrue(IronManArmor.wearingFullSuit(p, HB), "and the suit goes on");
		leave(h, p);
		h.succeed();
	}

	/** The whole suit the pod leaves you in has every face of the real body. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theFinishedSuitHasEveryFaceOfTheBody(GameTestHelper h) {
		com.google.gson.JsonObject root;
		try (java.io.InputStream in = IronManHulkbusterVeronicaGameTests.class
				.getResourceAsStream("/assets/projecthero/geo/ironman/hulkbuster_body.geo.json")) {
			h.assertTrue(in != null, "the body geo is on the classpath");
			root = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))
					.getAsJsonObject();
		} catch (java.io.IOException e) {
			throw new net.minecraft.gametest.framework.GameTestAssertException("geo unreadable: " + e);
		}
		int faces = 0;
		for (com.google.gson.JsonElement be : root.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
			com.google.gson.JsonObject bone = be.getAsJsonObject();
			if (!bone.has("cubes")) {
				continue;
			}
			String name = bone.get("name").getAsString();
			java.util.Set<String> want = new java.util.TreeSet<>();
			for (com.google.gson.JsonElement ce : bone.getAsJsonArray("cubes")) {
				want.addAll(ce.getAsJsonObject().getAsJsonObject("uv").keySet());
			}
			// the plates are thick now (their rims are faces too): what counts is that every side of the bone is closed
			var have = com.projecthero.mod.ironman.hulkbuster1.WorkshopClip.get().shapes.stream().filter(s -> s.name().equals("suit_" + name)).flatMap(s -> s.quads().stream()).filter(q -> q.skin()).toList();
			for (String side : want) {
				var n = net.minecraft.core.Direction.byName(side).getNormal();
				h.assertTrue(have.stream().anyMatch(q -> q.normal()[0] * n.getX() + q.normal()[1] * n.getY() + q.normal()[2] * n.getZ() > 0.9f), name + ": its " + side + " side is open");
			}
			faces += have.size();
		}
		h.assertTrue(faces > 100, "the whole body is covered (" + faces + " faces)");
		h.succeed();
	}
}
