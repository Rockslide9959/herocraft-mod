package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.SLOTS;
import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.near;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.tapH;
import static com.projecthero.mod.gametest.EraThreeTestKit.wear;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.nano.NanoClip;
import com.projecthero.mod.ironman.nano.NanoUnit;
import com.projecthero.mod.ironman.suit.EraThree;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.11 Mk XII nanotech: into the chest unit, out of it, saving, death, power loss -- and at every step exactly four suit pieces in the
 * world. The clip is moved on by dating its start back, so nothing here waits on the server's clock.
 */
public class IronManNanotechGameTests implements FabricGameTest {
	private static final String SUIT = EraThree.WRAITH;

	/** Every piece of the suit there is: worn, carried, in the unit, lying about. */
	private static int pieces(GameTestHelper h, ServerPlayer p) {
		int n = NanoUnit.pieces(p).size();
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			n += suit(p.getInventory().getItem(i));
		}
		for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(p.blockPosition()).inflate(5))) {
			n += suit(e.getItem());
		}
		return n;
	}

	private static int suit(ItemStack s) {
		return s.getItem() instanceof IronManArmorItem a && SUIT.equals(a.armorSetId()) ? s.getCount() : 0;
	}

	/** The running clip as if {@code seconds} had passed. */
	private static void skip(ServerPlayer p, double seconds) {
		NanoClip c = NanoClip.of(p);
		long back = Math.round(seconds * 20);
		p.setAttached(ModAttachments.NANO_CLIP, new NanoClip(c.unit(), c.kind(), c.start() - back, c.rush() == 0 ? 0 : c.rush() - back, c.from(), c.done()));
		NanoUnit.tick(p);
	}

	private static void folded(GameTestHelper h, ServerPlayer p) {
		h.assertTrue(NanoUnit.fold(p), "Nanotech picked");
		skip(p, NanoClip.DOWN_DONE + 0.1);
		h.assertTrue(NanoUnit.has(p), "in the unit");
		skip(p, 1);
		h.assertTrue(!NanoClip.of(p).active() && NanoClip.of(p).unit(), "only the unit is left to see");
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void foldsIntoTheUnitAndGrowsBackTheSameSuit(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		p.getItemBySlot(EquipmentSlot.CHEST).set(DataComponents.CUSTOM_NAME, Component.literal("Ghost"));
		IronManEnergy.setIntegrity(p, SUIT, 777f);
		IronManEnergy.setEnergy(p, SUIT, 321f);
		h.assertTrue(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.CLOAK), "cloaked");
		h.assertTrue(NanoUnit.fold(p) && !EraOneMk5Cloak.cloaked(p), "folding ends the cloak");
		h.assertFalse(NanoUnit.fold(p), "not twice at once");
		skip(p, 1.5);
		h.assertTrue(IronManArmor.wearingFullSuit(p, SUIT) && !NanoUnit.has(p), "still worn while it runs off");
		h.assertTrue(pieces(h, p) == 4, "four pieces: " + pieces(h, p));
		skip(p, NanoClip.DOWN_DONE - 1.5 - 0.1);
		h.assertTrue(IronManArmor.wearingFullSuit(p, SUIT) && !NanoUnit.has(p), "to the last moment");
		skip(p, 0.2);
		h.assertTrue(NanoUnit.has(p) && !IronManArmor.wearingAnyIronMan(p) && TonyStark.activeSuitId(p).isEmpty(), "into the unit, all at once");
		h.assertTrue(pieces(h, p) == 4, "four pieces: " + pieces(h, p));
		skip(p, 1);
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
		tapH(p, false);
		h.assertTrue(IronManArmor.wearingFullSuit(p, SUIT) && !NanoUnit.has(p), "tap H: worn from the first moment");
		h.assertTrue(p.getInventory().contains(new ItemStack(Items.DIAMOND_CHESTPLATE)), "the other chestplate is in the inventory");
		h.assertTrue(NanoClip.of(p).up() && NanoClip.of(p).running() && NanoClip.of(p).from() == 0f, "the long version, in peace");
		h.assertTrue(near(IronManEnergy.integrity(p, SUIT), 777) && near(IronManEnergy.energy(p, SUIT), 321),
				"integrity and energy kept: " + IronManEnergy.integrity(p, SUIT) + " / " + IronManEnergy.energy(p, SUIT));
		h.assertTrue("Ghost".equals(p.getItemBySlot(EquipmentSlot.CHEST).getHoverName().getString()), "and the piece's own data");
		h.assertTrue(pieces(h, p) == 4, "four pieces: " + pieces(h, p));
		skip(p, NanoClip.UP_DONE + 0.05);
		h.assertTrue(NanoClip.of(p).done(), "online");
		skip(p, 2);
		h.assertTrue(NanoClip.of(p).equals(NanoClip.IDLE), "and over");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void refusesWithAReason(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		p.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
		h.assertFalse(NanoUnit.fold(p), "not without its boots");
		wear(p, SUIT);
		folded(h, p);
		wear(p, SUIT);
		h.assertFalse(NanoUnit.fold(p), "one suit to a unit");
		h.assertFalse(NanoUnit.unfold(p), "and none grows over a worn suit");
		h.assertTrue(NanoUnit.has(p), "it stays where it is");
		wear(p, EraThree.SENTINEL);
		h.assertFalse(NanoUnit.fold(p), "the Mk XII only");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aFoldCutShortLeavesTheSuitOn(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		h.assertTrue(NanoUnit.fold(p), "folding");
		skip(p, 1);
		ItemStack helmet = p.getItemBySlot(EquipmentSlot.HEAD).copy();
		p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		p.getInventory().add(helmet);
		NanoUnit.tick(p);
		h.assertTrue(!NanoClip.of(p).active() && !NanoUnit.has(p), "stopped");
		h.assertTrue(pieces(h, p) == 4, "four pieces: " + pieces(h, p));
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void dangerMakesItQuick(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		folded(h, p);
		p.setLastHurtByMob(EraThreeTestKit.mob(h, p.position().add(2, 0, 3)));
		tapH(p, false);
		NanoClip c = NanoClip.of(p);
		h.assertTrue(c.up() && c.from() == NanoClip.COMBAT_FROM && c.rush() != 0L, "the combat version");
		double secs = (NanoClip.UP_DONE - NanoClip.COMBAT_FROM) / NanoClip.RUSH;
		h.assertTrue(secs > 1.6 && secs < 2.0 && Math.abs(c.time(c.start() + secs * 20) - NanoClip.UP_DONE) < 0.05, "1.7 s: " + secs);
		h.assertTrue(NanoClip.UP_DONE == 4f && NanoClip.DOWN_DONE == 4f && NanoClip.UP_END - NanoClip.UP_DONE < 0.3f && NanoClip.DOWN_END - NanoClip.DOWN_DONE < 0.3f,
				"in peace four seconds each way, with no long tail");
		skip(p, 1);
		float before = p.getHealth();
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().generic(), 6f);
		h.assertTrue(p.getHealth() < before || IronManEnergy.integrity(p, SUIT) < IronManEnergy.maxIntegrity(SUIT), "a hit lands on the way");
		h.assertTrue(IronManArmor.wearingFullSuit(p, SUIT) && NanoClip.of(p).running(), "and stops nothing");
		leave(h, p);

		ServerPlayer q = suited(h, SUIT);
		folded(h, q);
		tapH(q, false);
		h.assertTrue(NanoClip.of(q).rush() == 0L, "slow, in peace");
		NanoUnit.hurry(q);
		h.assertTrue(NanoClip.of(q).rush() != 0L && NanoClip.of(q).running(), "hurt half-way: the rest goes faster");
		leave(h, q);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theUnitIsSavedWithThePlayer(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		IronManEnergy.setIntegrity(p, SUIT, 650f);
		folded(h, p);
		CompoundTag tag = p.saveWithoutId(new CompoundTag());
		leave(h, p);
		ServerPlayer again = EraThreeTestKit.tony(h);
		again.load(tag);
		h.assertTrue(NanoUnit.has(again), "still in the unit after a relog");
		NanoUnit.tick(again);
		h.assertTrue(NanoClip.of(again).unit(), "and seen on the chest");
		h.assertTrue(NanoUnit.unfold(again) && IronManArmor.wearingFullSuit(again, SUIT), "it grows back");
		h.assertTrue(near(IronManEnergy.integrity(again, SUIT), 650), "as damaged as it was: " + IronManEnergy.integrity(again, SUIT));
		// logging out half-way: the clip is not saved, the suit is simply worn
		tag = again.saveWithoutId(new CompoundTag());
		leave(h, again);
		ServerPlayer third = EraThreeTestKit.tony(h);
		third.load(tag);
		h.assertTrue(IronManArmor.wearingFullSuit(third, SUIT) && !NanoUnit.has(third) && !NanoClip.of(third).active(), "worn, once");
		leave(h, third);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "nanotech_death") // alone: it turns keepInventory on and off
	public void deathFollowsAWornSuit(GameTestHelper h) {
		var rule = h.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
		boolean was = rule.get();
		rule.set(true, h.getLevel().getServer());
		ServerPlayer p = suited(h, SUIT);
		folded(h, p);
		p.kill();
		h.assertTrue(NanoUnit.has(p), "keepInventory: the unit stays on");
		ServerPlayer back = h.getLevel().getServer().getPlayerList().respawn(p, false, net.minecraft.world.entity.Entity.RemovalReason.KILLED);
		h.assertTrue(NanoUnit.pieces(back).size() == 4, "through the respawn");
		leave(h, back);
		rule.set(false, h.getLevel().getServer());
		ServerPlayer q = suited(h, SUIT);
		folded(h, q);
		q.kill();
		int left = pieces(h, q);
		ServerPlayer again = h.getLevel().getServer().getPlayerList().respawn(q, false, net.minecraft.world.entity.Entity.RemovalReason.KILLED);
		boolean none = !NanoUnit.has(again);
		rule.set(was, h.getLevel().getServer());
		h.assertTrue(none && left == 0 && pieces(h, again) == 4, "v0.18.11 (user): without it the four pieces are back in the pack after the respawn, once: " + left + " / " + pieces(h, again));
		leave(h, again);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void losingThePowerGivesTheSuitBack(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		folded(h, p);
		TonyStark.revoke(p);
		NanoUnit.tick(p);
		h.assertTrue(!NanoUnit.has(p) && pieces(h, p) == 4, "four pieces in the inventory: " + pieces(h, p));
		h.assertFalse(NanoClip.of(p).unit(), "no unit on the chest");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theUnitNeverCallsAStandingSuit(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		var stands = park(h, p);
		h.assertFalse(NanoUnit.unfold(p), "nothing in the unit");
		wear(p, SUIT);
		folded(h, p);
		tapH(p, false);
		h.assertTrue(IronManArmor.wearingFullSuit(p, SUIT) && !NanoUnit.has(p) && stands.isAlive() && !stands.isRemoved(),
				"the one in the unit comes, the one in Sentry Mode stays standing");
		stands.discard();
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theClipSurvivesTheWire(GameTestHelper h) {
		var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess());
		for (NanoClip c : new NanoClip[] { NanoClip.IDLE, NanoClip.idle(true), new NanoClip(true, NanoClip.DOWN, 1234L, 1250L, 0f, true),
				new NanoClip(false, NanoClip.UP, 99L, 0L, .52f, false) }) {
			NanoClip.STREAM_CODEC.encode(buf, c);
			h.assertTrue(c.equals(NanoClip.STREAM_CODEC.decode(buf)), "same: " + c);
		}
		h.assertTrue(SLOTS.length == 4, "four pieces to a suit");
		h.succeed();
	}
}
