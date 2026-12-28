package com.projecthero.mod.gametest;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.ArmourySpec;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;
import com.projecthero.mod.ironman.drone.IronManDroneEntity;
import com.projecthero.mod.ironman.drone.IronManDrones;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.extremis.Extremis;
import com.projecthero.mod.ironman.extremis.MindLink;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraFour;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Mind Link: into a standing suit and out of it, by every way it can break. No suit is ever lost or doubled. */
public class IronManMindLinkGameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
	private static final String SUIT = EraFour.EXTREMIS, OTHER = "mark_6";

	private static ServerPlayer tony(GameTestHelper h, boolean virus) {
		h.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		BlockPos at = h.absolutePos(new BlockPos(2, 2, 2));
		p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
		p.setOnGround(true);
		BlackPantherGameTests.noSpawnProtection(p);
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
		p.setHealth(200f);
		if (virus) {
			Extremis.give(p);
		}
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(SUIT, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, SUIT);
		IronManEnergy.setIntegrity(p, SUIT, IronManEnergy.maxIntegrity(SUIT));
		IronManEnergy.setEnergy(p, SUIT, IronManEnergy.capacity(SUIT));
		return p;
	}

	private static IronManSentryEntity stands(GameTestHelper h, ServerPlayer p, String suit, int x, int z) {
		List<ItemStack> all = new ArrayList<>();
		for (ArmorItem.Type t : TYPES) {
			ItemStack s = new ItemStack(IronManItems.armor(suit, t));
			IronManEnergy.stampStack(s, IronManEnergy.capacity(suit), IronManEnergy.maxIntegrity(suit));
			all.add(s);
		}
		IronManSentryEntity s = IronManSentryEntity.standInCrate(h.getLevel(), p.getUUID(), suit, all, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(x, 2, z))), 0f,
				IronManEnergy.maxIntegrity(suit));
		s.setCrated(false);
		return s;
	}

	private static List<? extends IronManSentryEntity> standing(ServerPlayer p) {
		return p.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class), s -> s.isOwner(p) && !s.isRemoved());
	}

	private static void done(GameTestHelper h, ServerPlayer p) {
		IronManDroneEntity d = IronManDrones.droneOf(p);
		if (d != null) {
			d.discard();
		}
		standing(p).forEach(s -> s.discard());
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
		h.succeed();
	}

	private static void outAgain(GameTestHelper h, ServerPlayer p, String how) {
		h.assertTrue(IronManDrones.droneOf(p) == null && !MindLink.linked(p), how + ": the link is over");
		h.assertTrue(standing(p).size() == 1 && standing(p).get(0).pieceCount() == 4 && standing(p).get(0).suitId().equals(OTHER), how + ": the suit is there, whole and once: " + standing(p).size());
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void itIsOnTheWheelAndNeedsTheVirus(GameTestHelper h) {
		ServerPlayer p = tony(h, false);
		IronManSentryEntity s = stands(h, p, OTHER, 5, 5);
		h.assertTrue(IronManArmoury.selectWeapon(p, ArmourySpec.W_X_MIND), "on the wheel");
		com.projecthero.mod.hero.AbilityRouter.handleInput(p, 5, true);
		h.assertTrue(!MindLink.linked(p) && !s.isRemoved(), "nothing without the virus");
		Extremis.give(p);
		com.projecthero.mod.hero.AbilityRouter.handleInput(p, 5, true);
		h.assertTrue(MindLink.linked(p) && s.isRemoved(), "V: he is in it");
		IronManDroneEntity d = IronManDrones.linkedDrone(p);
		h.assertTrue(d.pieceCount() == 4 && d.suitId().equals(OTHER) && standing(p).isEmpty(), "the same suit, nothing doubled");
		h.assertTrue(TonyStark.abilityCooldownRemaining(p, SUIT, ArmourySpec.W_X_MIND) > 0, "its own cooldown");
		IronManDrones.endLink(p, null);
		outAgain(h, p, "V");
		done(h, p);
	}

	/** Its weapons, each pressed for one message only, with another one right behind it in the same tick. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void everyPressIsAShot(GameTestHelper h) {
		ServerPlayer p = tony(h, true);
		stands(h, p, OTHER, 4, 1);
		var husk = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.HUSK, new BlockPos(4, 2, 6));
		husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
		husk.setHealth(400f);
		h.assertTrue(MindLink.start(p), "in it");
		int[] flags = { com.projecthero.mod.network.IronManDroneInputPayload.FIRE, com.projecthero.mod.network.IronManDroneInputPayload.ROCKETS, com.projecthero.mod.network.IronManDroneInputPayload.UNIBEAM };
		float[] last = { 400f };
		for (int i = 0; i < 3; i++) {
			int n = i;
			h.runAfterDelay(5 + 25 * i, () -> {
				Vec3 to = husk.position().add(0, 1, 0).subtract(IronManDrones.linkedDrone(p).getEyePosition());
				float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
				last[0] = husk.getHealth();
				IronManDrones.onInput(p, new com.projecthero.mod.network.IronManDroneInputPayload(0f, 0f, yaw, pitch, flags[n]));
				IronManDrones.onInput(p, new com.projecthero.mod.network.IronManDroneInputPayload(0f, 0f, yaw, pitch, 0));
			});
			h.runAfterDelay(27 + 25 * i, () -> h.assertTrue(husk.getHealth() < last[0] - 5f, "shot " + n + " hits: " + last[0] + " " + husk.getHealth()));
		}
		h.runAfterDelay(85, () -> done(h, p));
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theOneHeLooksAtComesFirst(GameTestHelper h) {
		ServerPlayer p = tony(h, true);
		stands(h, p, OTHER, 4, 2);
		stands(h, p, "mark_9", 2, 6); // he looks to +z
		h.assertTrue(MindLink.start(p) && IronManDrones.linkedDrone(p).suitId().equals("mark_9"), "the one in front of him");
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void noSuitNoLinkAndNoHulkbuster(GameTestHelper h) {
		ServerPlayer p = tony(h, true);
		h.assertTrue(!MindLink.start(p), "none stands");
		stands(h, p, "mark_8", 5, 5);
		h.assertTrue(!MindLink.start(p), "not a Hulkbuster");
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void anyHitPullsHimBack(GameTestHelper h) {
		ServerPlayer p = tony(h, true);
		stands(h, p, OTHER, 5, 5);
		h.assertTrue(MindLink.start(p), "linked");
		p.invulnerableTime = 0;
		p.hurt(h.getLevel().damageSources().generic(), 4f);
		outAgain(h, p, "a hit");
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aCutLinkPullsHimBack(GameTestHelper h) {
		ServerPlayer p = tony(h, true);
		stands(h, p, OTHER, 5, 5);
		h.assertTrue(MindLink.start(p), "linked");
		Extremis.emp(p);
		Extremis.tick(p);
		outAgain(h, p, "cut");
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void deathAndLoggingOutPutTheSuitBack(GameTestHelper h) {
		ServerPlayer p = tony(h, true);
		stands(h, p, OTHER, 5, 5);
		h.assertTrue(MindLink.start(p), "linked");
		IronManDroneEntity d = IronManDrones.linkedDrone(p);
		p.setHealth(0f);
		d.tick();
		outAgain(h, p, "death");
		p.setHealth(200f);
		standing(p).get(0).discard();
		stands(h, p, OTHER, 5, 5);
		h.assertTrue(MindLink.start(p), "linked again");
		IronManDrones.onDisconnect(p);
		outAgain(h, p, "logging out");
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void brokenItStaysWhereItIs(GameTestHelper h) {
		ServerPlayer p = tony(h, true);
		stands(h, p, OTHER, 5, 5);
		h.assertTrue(MindLink.start(p), "linked");
		IronManDroneEntity d = IronManDrones.linkedDrone(p);
		float full = d.integrity();
		d.hurt(h.getLevel().damageSources().generic(), 100f);
		h.assertTrue(Math.abs(full - d.integrity() - 100f) < 0.01f, "1:1, as standing: " + (full - d.integrity()));
		d.hurt(h.getLevel().damageSources().generic(), 1.0e6f);
		outAgain(h, p, "broken");
		h.assertTrue(standing(p).get(0).integrity() == 0f && standing(p).get(0).duty() == null, "broken down on the spot");
		done(h, p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void itOutlivesARestartAsAStandingSuit(GameTestHelper h) {
		ServerPlayer p = tony(h, true);
		stands(h, p, OTHER, 5, 5);
		h.assertTrue(MindLink.start(p), "linked");
		IronManDroneEntity d = IronManDrones.linkedDrone(p);
		CompoundTag t = new CompoundTag();
		d.saveWithoutId(t);
		d.discard();
		IronManDroneEntity again = new IronManDroneEntity(IronManDrones.DRONE, h.getLevel());
		again.load(t);
		h.assertTrue(again.mind() && !again.isPiloted(), "saved as what it was");
		h.getLevel().addFreshEntity(again);
		again.tick();
		h.assertTrue(again.isRemoved(), "gone");
		outAgain(h, p, "a restart");
		h.assertTrue(standing(p).get(0).duty() != null, "and it goes back to its spot");
		done(h, p);
	}
}
