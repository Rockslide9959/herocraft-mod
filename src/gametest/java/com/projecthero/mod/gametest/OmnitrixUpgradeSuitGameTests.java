package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.omnitrix.Omnitrix;
import com.projecthero.mod.omnitrix.alien.Aliens;
import com.projecthero.mod.omnitrix.alien.upgrade.UpgradeKit;
import com.projecthero.mod.omnitrix.alien.upgrade.UpgradeKit.MergeKind;
import com.projecthero.mod.omnitrix.alien.upgrade.UpgradeSuits;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: Ben 10's Upgrade in Iron Man suits ({@link UpgradeSuits}): asking, riding in a worn one, piloting an empty one, and everybody getting everything back. */
public class OmnitrixUpgradeSuitGameTests implements FabricGameTest {
	private static UpgradeKit kit() {
		return (UpgradeKit) Aliens.kit(UpgradeKit.ID);
	}

	/** An Upgrade 2.5 blocks from {@code at}, looking at it. */
	private static ServerPlayer upgrade(GameTestHelper h, Vec3 at) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.moveTo(at.x, at.y, at.z + 2.5, 180f, 0f);
		p.setYHeadRot(180f);
		BlackPantherGameTests.noSpawnProtection(p);
		h.assertTrue(Omnitrix.grant(p), "the Omnitrix goes on");
		Omnitrix.select(p, UpgradeKit.ID);
		h.assertTrue(Omnitrix.transform(p), "he is Upgrade");
		p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, at.add(0, 1.0, 0));
		return p;
	}

	private static void c(ServerPlayer p) {
		kit().press(p, AbilitySlot.SLOT_6, false);
	}

	private static void swap(ServerPlayer p, boolean sneaking) {
		p.setShiftKeyDown(sneaking);
		UpgradeSuits.swapKey(p);
		p.setShiftKeyDown(false);
	}

	private static ServerPlayer inside(GameTestHelper h, ServerPlayer host) {
		ServerPlayer up = upgrade(h, host.position());
		c(up);
		h.assertTrue(UpgradeKit.merge(up) == null, "a stranger is asked first");
		swap(host, false);
		h.assertTrue(UpgradeSuits.kindOf(up) == MergeKind.SUIT && up.getVehicle() == host, "yes lets him in");
		return up;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aStrangerIsAskedAndNoMeansNo(GameTestHelper h) {
		ServerPlayer host = suited(h, "mark_iii");
		ServerPlayer up = upgrade(h, host.position());
		h.assertFalse(UpgradeSuits.swapKey(host), "with nothing asked the key swaps hands as ever");
		c(up);
		swap(host, true);
		h.assertTrue(UpgradeKit.merge(up) == null && !up.isPassenger(), "he stays out");
		c(up);
		swap(host, false);
		h.assertTrue(UpgradeKit.merge(up) == null, "and can't ask again at once");
		leave(h, up);
		leave(h, host);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void insideASuitItIsOverclockedAndHeIsSafe(GameTestHelper h) {
		ServerPlayer host = suited(h, "mark_iii");
		ServerPlayer up = inside(h, host);
		h.assertTrue(UpgradeSuits.damage(host) == UpgradeSuits.DAMAGE && UpgradeSuits.flight(host) == UpgradeSuits.FLIGHT, "faster and stronger");
		h.assertTrue(Math.abs(up.getEyeY() - host.getEyeY()) < 0.05 && up.position().subtract(host.position()).horizontalDistance() < 0.05,
				"his eyes are at its eyes: " + up.getEyePosition().subtract(host.getEyePosition()));
		h.assertFalse(up.isPickable(), "nothing can aim at him");
		h.assertFalse(up.hurt(h.getLevel().damageSources().generic(), 5f), "nothing hurts him");
		IronManEnergy.setIntegrity(host, "mark_iii", 100f);
		kit().press(up, AbilitySlot.SLOT_2, false);
		h.assertTrue(IronManEnergy.integrity(host, "mark_iii") > 100f, "the pulse mends it");
		float left = UpgradeSuits.charge(up);
		h.assertTrue(left > 80f && left < 86f, "and costs 15 of the Charge: " + left);
		swap(host, true);
		h.assertTrue(UpgradeKit.merge(up) == null && !up.isPassenger() && UpgradeSuits.damage(host) == 1f, "Sneak and the key send him out");
		h.assertTrue(Math.abs(up.getY() - host.getY()) < 0.6 && up.position().distanceTo(host.position()) > 0.8, "beside whoever wears it, not on their head: " + up.position().subtract(host.position()));
		leave(h, up);
		leave(h, host);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aWornHulkbusterIsNotMended(GameTestHelper h) {
		ServerPlayer host = suited(h, "mark_8");
		ServerPlayer up = inside(h, host);
		IronManEnergy.setIntegrity(host, "mark_8", 100f);
		kit().press(up, AbilitySlot.SLOT_2, false);
		h.assertTrue(IronManEnergy.integrity(host, "mark_8") == 100f && UpgradeSuits.charge(up) > 99f, "no repair, and nothing spent");
		leave(h, up);
		leave(h, host);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void takingTheSuitOffPutsHimOut(GameTestHelper h) {
		ServerPlayer host = suited(h, "mark_iii");
		ServerPlayer up = inside(h, host);
		host.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		h.runAfterDelay(1, () -> {
			kit().tick(up, Omnitrix.state(up), up.level().getGameTime());
			h.assertTrue(UpgradeKit.merge(up) == null && !up.isPassenger(), "no suit, no merge");
			leave(h, up);
			leave(h, host);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theBlasterSparesItsWearer(GameTestHelper h) {
		ServerPlayer host = suited(h, "mark_iii");
		ServerPlayer up = inside(h, host);
		Husk husk = EntityType.HUSK.create(h.getLevel());
		husk.setNoAi(true);
		husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
		husk.setHealth(200f);
		husk.moveTo(host.getX(), host.getY(), host.getZ() + 3, 0f, 0f);
		h.getLevel().addFreshEntity(husk);
		up.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, husk.position().add(0, 1, 0));
		float hp = host.getHealth(), hull = IronManEnergy.integrity(host, "mark_iii");
		kit().press(up, AbilitySlot.SLOT_1, false);
		h.assertTrue(husk.getHealth() < 200f, "the blaster hits what he looks at");
		kit().press(up, AbilitySlot.SLOT_4, false);
		h.assertTrue(husk.getHealth() < 175f, "so does the EMP: " + husk.getHealth());
		h.assertTrue(host.getHealth() == hp && IronManEnergy.integrity(host, "mark_iii") >= hull, "and the suit he is in feels neither");
		husk.discard();
		leave(h, up);
		leave(h, host);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void anEmptySuitIsPilotedAndHandedBack(GameTestHelper h) {
		ServerPlayer owner = suited(h, "mark_2");
		IronManSentryEntity suit = park(h, owner);
		ServerPlayer up = upgrade(h, suit.position());
		float hull = suit.integrity();
		c(up);
		h.assertTrue(UpgradeKit.merge(up) == null, "the owner is asked");
		swap(owner, false);
		h.assertTrue("mark_2".equals(UpgradeSuits.pilotSuit(up)) && suit.away() && !suit.isPickable() && UpgradeSuits.holds(suit), "he is the suit now");
		h.assertTrue(UpgradeSuits.pilotFlight(up) != null && up.getAbilities().mayfly, "and flies as it does");
		Vec3 there = up.position().add(2, 0, 1);
		up.teleportTo(there.x, there.y, there.z);
		h.runAfterDelay(1, () -> {
			kit().tick(up, Omnitrix.state(up), up.level().getGameTime());
			h.assertTrue(suit.position().distanceTo(there) < 0.1, "the suit goes where he goes");
			c(up);
			h.assertTrue(UpgradeKit.merge(up) == null && !suit.away() && suit.pieceCount() == 4 && suit.integrity() == hull, "whole, and its owner's again");
			h.assertTrue(suit.position().distanceTo(there) < 1.5 && suit.isOwner(owner), "standing where he left it");
			h.assertFalse(up.getAbilities().mayfly, "he can't fly without it");
			h.assertFalse(up.hurt(h.getLevel().damageSources().playerAttack(owner), 3f), "the suit, on guard again, can't shoot him in the back");
			suit.discard();
			leave(h, up);
			leave(h, owner);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void withItsOwnerGoneTheSuitGoesBackWhereItStood(GameTestHelper h) {
		ServerPlayer owner = suited(h, "mark_2");
		IronManSentryEntity suit = park(h, owner);
		Vec3 home = suit.position();
		ServerPlayer up = upgrade(h, home);
		c(up);
		swap(owner, false);
		h.assertTrue(UpgradeSuits.piloting(up), "in");
		leave(h, owner);
		suit.moveTo(home.x + 2, home.y, home.z);
		up.teleportTo(home.x + 2, home.y, home.z);
		Omnitrix.revert(up, Omnitrix.Reason.SHIFT_V);
		h.assertTrue(UpgradeKit.merge(up) == null && suit.position().distanceTo(home) < 0.1, "turning back sets it down at home");
		suit.discard();
		leave(h, up);
		h.succeed();
	}
}
