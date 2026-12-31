package com.projecthero.mod.gametest;

import com.projecthero.mod.combat.MeleeBonus;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManHandEquip;
import com.projecthero.mod.ironman.IronManPassives;
import com.projecthero.mod.ironman.IronManSuitTicker;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicAccess;
import com.projecthero.mod.ironman.ability.RepulsorArm;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.item.ModDataComponents;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user): "when shooting with the repulsors make it a 50% chance for which arm the player shoots with" (since: "just make it alternating hands"), "make it so
 * that youre able to put on the armours as if they were regular armour", and the per-suit melee (bare punch N, a weapon its
 * damage + N, through {@link MeleeBonus}).
 */
public class IronManEquipMeleeV0177GameTests implements FabricGameTest {
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final double EPS = 1.0e-6;

	private static ServerPlayer tony(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = h.absoluteVec(new Vec3(2.5, 2.0, 2.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		return p;
	}

	private static ItemStack piece(String suit, ArmorItem.Type t) {
		return new ItemStack(IronManItems.armor(suit, t));
	}

	private static int countPieces(ServerPlayer p, String suit) {
		int n = 0;
		for (ItemStack s : p.getInventory().items) {
			if (s.getItem() instanceof IronManArmorItem a && suit.equals(a.suitId())) {
				n += s.getCount();
			}
		}
		for (EquipmentSlot slot : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET }) {
			if (p.getItemBySlot(slot).getItem() instanceof IronManArmorItem a && suit.equals(a.suitId())) {
				n++;
			}
		}
		ItemStack carried = p.containerMenu.getCarried();
		if (carried.getItem() instanceof IronManArmorItem a && suit.equals(a.suitId())) {
			n += carried.getCount();
		}
		return n;
	}

	// ------------------------------------------------------------------ repulsor arm

	@GameTest(template = EMPTY_STRUCTURE)
	public void repulsorShotsAlternateArms(GameTestHelper h) {
		ServerPlayer p = tony(h);
		for (ArmorItem.Type t : TYPES) {
			p.setItemSlot(IronManSuitUpManager.slotFor(t), piece("mark_6", t));
		}
		RepulsorArm.reset(p);
		h.assertTrue(RepulsorArm.lastLeft(p) == null, "no shot yet");
		// user: "just make it alternating hands" -- right, left, right, left... starting with the right hand
		for (int i = 0; i < 12; i++) {
			IronManComicAccess.repulsor(p, 1f, 30.0, IronManComicAccess.BEAM_REPULSOR);
			Boolean got = RepulsorArm.lastLeft(p);
			h.assertTrue(got != null && got == (i % 2 == 1), "shot " + i + " is the " + (i % 2 == 1 ? "left" : "right") + " hand, got " + got);
		}
		// per player: a second player starts on their own right hand and leaves the first player's hand alone
		ServerPlayer q = tony(h);
		RepulsorArm.reset(q);
		h.assertFalse(RepulsorArm.pick(q), "the other player starts with the right hand");
		h.assertTrue(RepulsorArm.lastLeft(p) == Boolean.TRUE, "the first player's last shot (12th) is still the left hand");
		h.assertFalse(RepulsorArm.pick(p), "so the first player's next shot is the right hand");
		// the hand drives the beam origin and the synced pose
		Vec3 look = p.getLookAngle();
		Vec3 right = com.projecthero.mod.ironman.ability.EraOneMk34Access.rightOf(p, look);
		Vec3 l = RepulsorArm.palm(p, true);
		Vec3 r = RepulsorArm.palm(p, false);
		h.assertTrue(r.subtract(l).dot(right) > 0.5, "the right palm is to the right of the left palm");
		h.assertTrue(r.distanceTo(com.projecthero.mod.ironman.ability.EraOneMk34Access.palm(p)) < 1.0e-6, "the right palm is the old palm");
		h.assertTrue(l.distanceTo(com.projecthero.mod.ironman.ability.EraOneMk34Access.leftPalm(p)) < 1.0e-6, "the left palm mirrors it");
		h.assertTrue(RepulsorArm.pose(true) == IronManAbilityFx.REPULSOR_LEFT && RepulsorArm.pose(false) == IronManAbilityFx.REPULSOR,
				"left / right repulsor poses");
		h.assertTrue(RepulsorArm.mk3Pose(true) == IronManAbilityFx.MK3_REPULSOR_LEFT && IronManAbilityFx.isMkThreePose(IronManAbilityFx.MK3_REPULSOR_LEFT),
				"the Mk III left Repulsor Ray is a Mk III pose");
		// the pick itself always switches hands
		boolean prev = RepulsorArm.pick(p);
		for (int i = 0; i < 6; i++) {
			boolean next = RepulsorArm.pick(p);
			h.assertTrue(next != prev, "pick " + i + " switches hands");
			prev = next;
		}
		h.succeed();
	}

	// ------------------------------------------------------------------ equip like vanilla armour

	@GameTest(template = EMPTY_STRUCTURE)
	public void equippingByHandActivatesTheSuitAndRemovalDeactivates(GameTestHelper h) {
		ServerPlayer p = tony(h);
		IronManHandEquip.tick(p); // the watcher has seen the player (bare)
		IronManEnergy.setIntegrity(p, "mark_iii", 900f);
		// four Mk III pieces that came off a suit at 450 integrity, put into the armour slots by hand (InventoryMenu 5..8)
		for (int i = 0; i < 4; i++) {
			ItemStack s = piece("mark_iii", TYPES[i]);
			IronManEnergy.stampStack(s, 600f, 450f);
			Slot slot = p.inventoryMenu.getSlot(5 + i);
			h.assertTrue(slot.mayPlace(s), TYPES[i] + ": its armour slot takes it");
			slot.setByPlayer(s);
		}
		h.assertTrue(IronManArmor.wearingFullSuit(p, "mark_iii"), "the whole Mk III is on");
		IronManSuitTicker.tick(p);
		h.assertTrue(Math.abs(IronManEnergy.integrity(p, "mark_iii") - 450f) < 0.01f,
				"the suit adopted the integrity its pieces carry: " + IronManEnergy.integrity(p, "mark_iii"));
		h.assertTrue("mark_iii".equals(TonyStark.activeSuitId(p)), "it is the active suit");
		var atk = p.getAttribute(Attributes.ATTACK_DAMAGE);
		h.assertTrue(atk.getModifier(IronManPassives.meleeModifierId()) != null, "the suit is online: its melee is on");
		h.assertTrue(p.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE) != null, "and its full-suit Resistance I");
		// it takes damage, then comes off by hand piece by piece (shift-click out of the armour slots)
		IronManEnergy.setIntegrity(p, "mark_iii", 400f);
		IronManSuitTicker.tick(p); // keeps the worn pieces stamped
		for (int i = 0; i < 4; i++) {
			Slot slot = p.inventoryMenu.getSlot(5 + i);
			h.assertTrue(slot.mayPickup(p), TYPES[i] + ": it can be taken out");
			p.inventoryMenu.quickMoveStack(p, 5 + i);
		}
		h.assertFalse(IronManArmor.wearingAnyIronMan(p), "nothing worn");
		IronManSuitTicker.tick(p);
		h.assertTrue(TonyStark.activeSuitId(p).isEmpty(), "the suit is down");
		h.assertTrue(atk.getModifier(IronManPassives.meleeModifierId()) == null, "its melee is gone");
		h.assertTrue(countPieces(p, "mark_iii") == 4, "exactly four pieces, no dupes: " + countPieces(p, "mark_iii"));
		for (ItemStack s : p.getInventory().items) {
			if (s.getItem() instanceof IronManArmorItem) {
				Float carried = s.get(ModDataComponents.SUIT_INTEGRITY);
				h.assertTrue(carried != null && Math.abs(carried - 400f) < 0.01f, "a removed piece carries the suit's 400: " + carried);
			}
		}
		// worn again by hand later: the 400 comes back from the pieces even if the pool moved meanwhile
		IronManEnergy.setIntegrity(p, "mark_iii", 900f);
		for (int i = 0; i < 4; i++) {
			int idx = -1;
			for (int j = 0; j < p.getInventory().items.size(); j++) {
				if (p.getInventory().items.get(j).getItem() == IronManItems.armor("mark_iii", TYPES[i])) {
					idx = j;
				}
			}
			p.inventoryMenu.quickMoveStack(p, idx < 9 ? 36 + idx : idx); // InventoryMenu: 9..35 main, 36..44 hotbar
		}
		h.assertTrue(IronManArmor.wearingFullSuit(p, "mark_iii"), "shift-click puts all four back on");
		IronManSuitTicker.tick(p);
		h.assertTrue(Math.abs(IronManEnergy.integrity(p, "mark_iii") - 400f) < 0.01f, "400 again: " + IronManEnergy.integrity(p, "mark_iii"));
		h.assertTrue(countPieces(p, "mark_iii") == 4, "still exactly four pieces");
		h.succeed();
	}

	/** v0.18.11: a piece taken off into the pack folds away for all to see; one that goes anywhere else does not. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void armourTakenOffFoldsAway(GameTestHelper h) {
		ServerPlayer p = tony(h);
		for (ArmorItem.Type t : TYPES) {
			p.setItemSlot(IronManSuitUpManager.slotFor(t), piece("mark_iii", t));
		}
		TonyStark.setActiveSuit(p, "mark_iii");
		IronManHandEquip.tick(p);
		p.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY); // (into a stand, a platform ...)
		IronManHandEquip.tick(p);
		var shed = com.projecthero.mod.attachment.ModAttachments.IRON_MAN_SHED;
		h.assertTrue(p.getAttached(shed) == null, "the boots went somewhere else");
		for (int i = 0; i < 2; i++) {
			EquipmentSlot slot = IronManSuitUpManager.slotFor(TYPES[i]);
			p.getInventory().add(p.getItemBySlot(slot).copy());
			p.setItemSlot(slot, ItemStack.EMPTY);
		}
		IronManHandEquip.tick(p);
		var s = p.getAttached(shed);
		h.assertTrue(s != null && s.mask() == 3 && s.suit().equals("mark_iii"), "helmet and chestplate fold away: " + s);
		var at = new com.projecthero.mod.ironman.gantry.SuitFilm.Place();
		float[] key = new float[com.projecthero.mod.ironman.suit.IronManSuitPoses.SIZE];
		key[com.projecthero.mod.ironman.suit.IronManSuitPoses.RAX] = -1f; // an arm held out: its plates leave from there
		for (int part : new int[] { 0, 1, 2, 3, 8, 9 }) {
			for (var piece : new com.projecthero.mod.ironman.suit.SuitShed.Moment(s, 0f, key).pieces(part)) {
				org.joml.Vector3f was = null;
				for (float t = 0f; t <= s.total(); t += 1f) {
					new com.projecthero.mod.ironman.suit.SuitShed.Moment(s, t, key).place(piece, at);
					h.assertTrue(t > 0f || at.home, piece.name + " starts on the body");
					h.assertTrue(t < s.total() || at.hidden, piece.name + " is gone at the end");
					if (at.loose) {
						var now = at.m.transformPosition(new org.joml.Vector3f(piece.c).div(16f));
						h.assertTrue(was == null || was.distance(now) < 0.45f, piece.name + " jumps at " + t);
						was = now;
					}
				}
			}
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void rightClickEquipSwapsWithTheWornPiece(GameTestHelper h) {
		ServerPlayer p = tony(h);
		ItemStack old = piece("mark_iii", ArmorItem.Type.HELMET);
		IronManEnergy.stampStack(old, 600f, 3000f);
		p.setItemSlot(EquipmentSlot.HEAD, old);
		p.setItemInHand(InteractionHand.MAIN_HAND, piece("mark_6", ArmorItem.Type.HELMET));
		var r = p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
		p.setItemInHand(InteractionHand.MAIN_HAND, r.getObject()); // what the use hands back goes in the hand (as vanilla does)
		h.assertTrue(r.getResult().consumesAction(), "the right-click equips");
		h.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).getItem() == IronManItems.armor("mark_6", ArmorItem.Type.HELMET), "the Mk VII helmet is on");
		h.assertTrue(p.getMainHandItem().getItem() == IronManItems.armor("mark_iii", ArmorItem.Type.HELMET), "the Mk III helmet is in the hand");
		Float carried = p.getMainHandItem().get(ModDataComponents.SUIT_INTEGRITY);
		h.assertTrue(carried != null && carried == 3000f, "with its integrity on it");

		// anyone without Tony Stark's power is refused
		ServerPlayer q = h.makeMockServerPlayerInLevel();
		q.setGameMode(GameType.SURVIVAL);
		q.setItemInHand(InteractionHand.MAIN_HAND, piece("mark_iii", ArmorItem.Type.BOOTS));
		var rq = q.getMainHandItem().use(h.getLevel(), q, InteractionHand.MAIN_HAND);
		h.assertFalse(rq.getResult().consumesAction(), "a non-Stark right-click does nothing");
		h.assertTrue(q.getItemBySlot(EquipmentSlot.FEET).isEmpty(), "no boots on");
		q.setItemSlot(EquipmentSlot.FEET, piece("mark_iii", ArmorItem.Type.BOOTS)); // forced on: the enforcement hands it back
		IronManSuitTicker.tick(q);
		h.assertTrue(q.getItemBySlot(EquipmentSlot.FEET).isEmpty(), "the enforcement takes it off a non-Stark");

		// mid suit-up the slots are hands-off (no racing a build into a dupe)
		TonyStark.state(p).transitionSuit = "mark_6";
		try {
			h.assertTrue(IronManHandEquip.locked(p), "locked while a suit-up runs");
			h.assertFalse(p.inventoryMenu.getSlot(6).mayPlace(piece("mark_6", ArmorItem.Type.CHESTPLATE)), "no placing");
			h.assertFalse(p.inventoryMenu.getSlot(5).mayPickup(p), "no taking");
			p.setItemInHand(InteractionHand.MAIN_HAND, piece("mark_6", ArmorItem.Type.CHESTPLATE));
			p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
			h.assertTrue(p.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "no right-click equip either");
		} finally {
			TonyStark.state(p).transitionSuit = "";
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void dispensersPutIronManArmourOn(GameTestHelper h) {
		ServerPlayer p = tony(h);
		BlockPos rel = new BlockPos(2, 2, 1);
		h.setBlock(rel, net.minecraft.world.level.block.Blocks.DISPENSER.defaultBlockState()
				.setValue(net.minecraft.world.level.block.DispenserBlock.FACING, net.minecraft.core.Direction.SOUTH));
		BlockPos abs = h.absolutePos(rel);
		var be = (net.minecraft.world.level.block.entity.DispenserBlockEntity) h.getLevel().getBlockEntity(abs);
		var source = new net.minecraft.core.dispenser.BlockSource(h.getLevel(), abs, h.getLevel().getBlockState(abs), be);
		ItemStack chest = piece("mark_iii", ArmorItem.Type.CHESTPLATE);
		IronManHandEquip.DISPENSE.dispense(source, chest);
		h.assertTrue(p.getItemBySlot(EquipmentSlot.CHEST).getItem() == IronManItems.armor("mark_iii", ArmorItem.Type.CHESTPLATE),
				"the dispenser fits the chestplate");
		h.assertTrue(chest.isEmpty(), "and used it up (no copy)");
		h.succeed();
	}

	// ------------------------------------------------------------------ melee

	private static double fist(GameTestHelper h) {
		return h.makeMockServerPlayerInLevel().getAttributeValue(Attributes.ATTACK_DAMAGE);
	}

	private static double weapon(double fist, Item item) {
		double[] add = { 0.0 };
		new ItemStack(item).forEachModifier(EquipmentSlot.MAINHAND, (attr, mod) -> {
			if (attr.is(Attributes.ATTACK_DAMAGE) && mod.operation() == AttributeModifier.Operation.ADD_VALUE) {
				add[0] += mod.amount();
			}
		});
		return fist + add[0];
	}

	private static void hold(ServerPlayer p, Item item) {
		p.getMainHandItem().forEachModifier(EquipmentSlot.MAINHAND, (attr, mod) -> p.getAttribute(attr).removeModifier(mod.id()));
		ItemStack stack = item == null ? ItemStack.EMPTY : new ItemStack(item);
		p.setItemInHand(InteractionHand.MAIN_HAND, stack);
		stack.forEachModifier(EquipmentSlot.MAINHAND, (attr, mod) -> p.getAttribute(attr).addOrUpdateTransientModifier(mod));
		MeleeBonus.reconcile(p);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everySuitHasTheUsersMeleeNumbers(GameTestHelper h) {
		// id -> display: mark_1 Mk I, mark_1_v2 Mk II, mark_iii Mk III, mark_4 Mk IV, mark_v Mk V, mark_2 Mk VI Suitcase,
		// mark_6 Mk VII Centurion, mark_vii Mk VIII Space, mark_9 Mk IX Inferno, mark_8 the Hulkbuster ("Mark 10")
		String[] ids = { "mark_1", "mark_1_v2", "mark_iii", "mark_4", "mark_v", "mark_2", "mark_6", "mark_vii", "mark_9", "mark_8", "mark_11", "mark_12", "mark_14", "mark_15", "hulkbuster_2", "mark_16", "mark_17", "mark_18", "mark_19", "mark_20" };
		float[] melee = { 6, 6, 7, 6, 6, 8, 9, 7, 7, 24, 9, 9, 9, 9, 26, 10, 11, 11, 12, 13 }; // v0.18.11: + the Mk XI Sentinel // v0.17.7 (user): the Hulkbuster is S tier (melee 21-28)
		h.assertTrue(IronManSuits.all().size() == ids.length, "twenty suits, the Hulkbuster the tenth");
		for (int i = 0; i < ids.length; i++) {
			h.assertTrue(IronManSuits.byId(ids[i]).strengthBonus() == melee[i], ids[i] + " melee " + melee[i]);
			h.assertTrue(IronManSuits.byId(ids[i]).progressionIndex() == i, ids[i] + " is suit " + (i + 1) + " in order");
		}
		h.assertTrue(MeleeBonus.isRegistered(IronManPassives.meleeModifierId()), "the suit melee is a MeleeBonus");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void suitMeleePunchesNAndAddsNToASword(GameTestHelper h) {
		double fist = fist(h);
		String[] ids = { "mark_1", "mark_iii", "mark_2", "mark_6", "mark_8" };
		double[] n = { 6, 7, 8, 9, 24 };
		for (int i = 0; i < ids.length; i++) {
			ServerPlayer p = tony(h);
			for (ArmorItem.Type t : TYPES) {
				p.setItemSlot(IronManSuitUpManager.slotFor(t), piece(ids[i], t));
			}
			IronManPassives.tick(p);
			double bare = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
			h.assertTrue(Math.abs(bare - (fist - 1.0 + n[i])) < EPS, ids[i] + " bare punch " + n[i] + ", got " + bare);
			hold(p, Items.DIAMOND_SWORD);
			double sword = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
			h.assertTrue(Math.abs(sword - (weapon(fist, Items.DIAMOND_SWORD) + n[i])) < EPS,
					ids[i] + " diamond sword 7 + " + n[i] + ", got " + sword);
			hold(p, Items.IRON_AXE);
			h.assertTrue(Math.abs(p.getAttributeValue(Attributes.ATTACK_DAMAGE) - (weapon(fist, Items.IRON_AXE) + n[i])) < EPS,
					ids[i] + " an axe counts too");
			// suit off: no bonus, no top-up
			for (ArmorItem.Type t : TYPES) {
				p.setItemSlot(IronManSuitUpManager.slotFor(t), ItemStack.EMPTY);
			}
			IronManPassives.tick(p);
			h.assertTrue(Math.abs(p.getAttributeValue(Attributes.ATTACK_DAMAGE) - weapon(fist, Items.IRON_AXE)) < EPS,
					ids[i] + " off: the axe's own damage");
			p.discard();
		}
		h.succeed();
	}
}
