package com.projecthero.mod.gametest;

import com.projecthero.mod.antman.AntMan;
import com.projecthero.mod.antman.AntManConfig;
import com.projecthero.mod.antman.AntManItems;
import com.projecthero.mod.antman.data.AntManState;
import com.projecthero.mod.hero.ReleaseGate;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "i want to add ant man to the mod as a secondary power, his suit would be created and you'd get the powers
 * while the suit is active"): the suit is a Secondary power. Wearing it grants the kit, V shrinks (Red), Shift+V grows into
 * Giant-Man (Blue, Scott bigger than Hank), and taking it off puts him back to full size with no kit. Ant-Man was held back
 * while it was built (the tests still open the gate, harmlessly); since 2026-12-25 he is public. Mock players are not ticked by the server, so the tests drive {@link AntMan#tick} themselves.
 */
public class AntManGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(4.5, 2.0, 4.5));
		p.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
		return p;
	}

	/** All four pieces of {@code suit} on {@code p}. */
	static void wear(ServerPlayer p, int suit) {
		java.util.List<ItemStack> set = AntManItems.freshSet(suit);
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(AntManItems.ARMOUR_SLOTS[i], set.get(i));
		}
	}

	/**
	 * v0.18.11 (user: "when putting on the armour 1 piece at a time like normal armour dont do the suitup animation"): the set put on
	 * piece by piece switches the kit on at once, helmet on, no suit-up; V shrinks; one piece off ends it.
	 */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void wearingTheSuitGrantsTheKitAndTakingItOffEndsIt(GameTestHelper helper) {
		ReleaseGate.forceForTests(true);
		ServerPlayer p = mock(helper);
		helper.assertFalse(AntMan.hasPower(p), "no suit: no kit");
		wear(p, AntManState.SUIT_HANK);
		AntMan.tick(p);
		helper.assertTrue(AntMan.state(p).anim == AntManState.ANIM_NONE, "piece by piece: no suit-up");
		helper.assertTrue(AntMan.hasPower(p) && AntMan.ownsKeys(p), "the set is on: the kit owns the keys straight away");
		helper.assertTrue(AntMan.helmetShut(AntMan.state(p), p.level().getGameTime()), "the helmet he put on is on");
		helper.runAfterDelay(2, () -> {
			try {
				AntMan.tick(p);
				AntMan.setTanks(p, AntManConfig.TANK_MAX, AntManConfig.TANK_MAX);
				float red = AntMan.state(p).red;
				com.projecthero.mod.antman.AntManAbilities.v(p, false);
				helper.assertTrue(AntMan.tiny(p), "V shrinks");
				helper.assertTrue(AntMan.state(p).red < red, "shrinking spends Red");
				AntManState s = AntMan.state(p);
				helper.assertTrue(Math.abs(AntMan.scaleAt(s, s.sizeStart + AntManConfig.RESIZE_TICKS) - (float) AntManConfig.TINY_SCALE) < 1.0e-4f,
						"the ease ends at the tiny scale");
				com.projecthero.mod.antman.AntManAbilities.v(p, false);
				helper.assertTrue(AntMan.size(p) == AntManState.SIZE_NORMAL, "V again: back to full size");
				p.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
				AntMan.tick(p);
				helper.assertFalse(AntMan.hasPower(p) || AntMan.ownsKeys(p), "a piece off: no kit");
			} finally {
				ReleaseGate.forceForTests(null);
			}
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void onePieceIsNotTheSuit(GameTestHelper helper) {
		ReleaseGate.forceForTests(true);
		try {
			ServerPlayer p = mock(helper);
			p.setItemSlot(EquipmentSlot.CHEST, com.projecthero.mod.antman.item.AntManSuitItem.mark(new ItemStack(AntManItems.HANK_SUIT)));
			AntMan.tick(p);
			helper.assertTrue(AntManItems.suitWorn(p) == AntManState.SUIT_NONE, "a chestplate alone is not the suit");
			helper.assertFalse(AntMan.hasPower(p), "no kit from one piece");
			// a mixed set is not a suit either
			wear(p, AntManState.SUIT_HANK);
			p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(AntManItems.piece(AntManState.SUIT_SCOTT, net.minecraft.world.item.ArmorItem.Type.HELMET)));
			helper.assertTrue(AntManItems.suitWorn(p) == AntManState.SUIT_NONE, "Hank's set with Scott's helmet is not a suit");
		} finally {
			ReleaseGate.forceForTests(null);
		}
		helper.succeed();
	}

	/** v0.18.11 (user: "make hank pyms suit have Iron level armour please and scotts suit diamond level armour"). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void hankIsIronAndScottIsDiamondArmour(GameTestHelper helper) {
		net.minecraft.world.item.ArmorItem[] iron = { (net.minecraft.world.item.ArmorItem) net.minecraft.world.item.Items.IRON_HELMET,
				(net.minecraft.world.item.ArmorItem) net.minecraft.world.item.Items.IRON_CHESTPLATE,
				(net.minecraft.world.item.ArmorItem) net.minecraft.world.item.Items.IRON_LEGGINGS,
				(net.minecraft.world.item.ArmorItem) net.minecraft.world.item.Items.IRON_BOOTS };
		net.minecraft.world.item.ArmorItem[] dia = { (net.minecraft.world.item.ArmorItem) net.minecraft.world.item.Items.DIAMOND_HELMET,
				(net.minecraft.world.item.ArmorItem) net.minecraft.world.item.Items.DIAMOND_CHESTPLATE,
				(net.minecraft.world.item.ArmorItem) net.minecraft.world.item.Items.DIAMOND_LEGGINGS,
				(net.minecraft.world.item.ArmorItem) net.minecraft.world.item.Items.DIAMOND_BOOTS };
		for (int suit : new int[] { AntManState.SUIT_HANK, AntManState.SUIT_SCOTT }) {
			net.minecraft.world.item.ArmorItem[] diamond = suit == AntManState.SUIT_HANK ? iron : dia;
			for (int i = 0; i < 4; i++) {
				var piece = AntManItems.piece(suit, AntManItems.TYPES[i]);
				helper.assertTrue(piece.getDefense() == diamond[i].getDefense(), piece + ": armour " + piece.getDefense() + " = vanilla's " + diamond[i].getDefense());
				helper.assertTrue(piece.getToughness() == diamond[i].getToughness(), piece + ": toughness " + piece.getToughness());
				helper.assertTrue(new ItemStack(piece).getMaxDamage() == new ItemStack(diamond[i]).getMaxDamage(), piece + ": durability");
				helper.assertTrue(piece.getEnchantmentValue() == diamond[i].getEnchantmentValue(), piece + ": enchantability");
			}
		}
		helper.succeed();
	}

	/**
	 * v0.18.11 round 10 (user: "H shrinks the suit into a miniature ... right click and it gets equipped"): nothing is lost either way --
	 * the pieces keep their wear, name and enchantments, armour already worn goes to the inventory, and with the inventory full it is
	 * dropped, never deleted.
	 */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void theMiniatureRoundTripLosesNothing(GameTestHelper helper) {
		ReleaseGate.forceForTests(true);
		ServerPlayer p = mock(helper);
		wear(p, AntManState.SUIT_SCOTT);
		ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
		chest.setDamageValue(37);
		chest.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Lucky"));
		var reg = p.level().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
		chest.enchant(reg.getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.PROTECTION), 3);
		helper.assertTrue(com.projecthero.mod.antman.AntManSuitUp.pack(p), "H packs a worn set");
		helper.runAfterDelay(AntManConfig.SUIT_OFF_TICKS + 2, () -> {
			AntMan.tick(p);
			for (EquipmentSlot slot : AntManItems.ARMOUR_SLOTS) {
				helper.assertTrue(p.getItemBySlot(slot).isEmpty(), slot + " is empty after packing");
			}
			ItemStack mini = p.getMainHandItem();
			helper.assertTrue(mini.is(AntManItems.SCOTT_MINIATURE), "the miniature is in his hand");
			var inside = com.projecthero.mod.antman.item.MiniatureSuitItem.contents(mini);
			helper.assertTrue(inside.size() == 4, "all four pieces are inside, got " + inside.size());
			ItemStack c = inside.stream().filter(st -> st.is(AntManItems.SCOTT_SUIT)).findFirst().orElse(ItemStack.EMPTY);
			helper.assertTrue(c.getDamageValue() == 37 && "Lucky".equals(c.getHoverName().getString()) && c.isEnchanted(),
					"the chestplate kept its wear, name and enchantment");
			// a diamond helmet on, and every inventory slot full: it is dropped, not deleted
			p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.DIAMOND_HELMET));
			for (int i = 0; i < 36; i++) {
				if (i != p.getInventory().selected) {
					p.getInventory().setItem(i, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 64));
				}
			}
			com.projecthero.mod.antman.AntManSuitUp.unpack(p, net.minecraft.world.InteractionHand.MAIN_HAND);
			helper.assertTrue(p.getMainHandItem().isEmpty() || !p.getMainHandItem().is(AntManItems.SCOTT_MINIATURE), "the miniature went on");
			helper.assertTrue(AntManItems.suitWorn(p) == AntManState.SUIT_SCOTT, "the whole set is on");
			helper.assertTrue(p.getItemBySlot(EquipmentSlot.CHEST).getDamageValue() == 37, "the worn chestplate still has its wear");
			boolean helmetSafe = p.getInventory().contains(new ItemStack(net.minecraft.world.item.Items.DIAMOND_HELMET))
					|| !p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(4),
							e -> e.getItem().is(net.minecraft.world.item.Items.DIAMOND_HELMET)).isEmpty();
			helper.assertTrue(helmetSafe, "the diamond helmet he had on is in his inventory or at his feet");
			helper.assertTrue(AntMan.state(p).anim == AntManState.ANIM_SUIT_ON, "the suit-up plays");
			ReleaseGate.forceForTests(null);
			helper.succeed();
		});
	}

	/**
	 * v0.18.11 (user: "dont let the player take off the suit while shrunken or take off the helmet"): tiny, the worn pieces stay in
	 * their slots whichever way he tries, N and H refuse; the suit going another way (/clear) puts him back to full size.
	 */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void theSuitStaysOnWhileTiny(GameTestHelper helper) {
		ReleaseGate.forceForTests(true);
		try {
			ServerPlayer p = mock(helper);
			wear(p, AntManState.SUIT_SCOTT);
			AntMan.tick(p);
			AntMan.setTanks(p, AntManConfig.TANK_MAX, AntManConfig.TANK_MAX);
			com.projecthero.mod.antman.AntManAbilities.v(p, false);
			helper.assertTrue(AntMan.tiny(p), "V shrinks");
			var menu = p.inventoryMenu;
			for (int slot = 5; slot <= 8; slot++) {
				helper.assertFalse(menu.getSlot(slot).mayPickup(p), "armour slot " + slot + " can't be emptied (click, shift-click, number keys, drop key)");
			}
			// clicks through the menu itself: a pickup, a shift-click, a number-key swap and the drop key
			menu.clicked(5, 0, net.minecraft.world.inventory.ClickType.PICKUP, p);
			menu.clicked(6, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE, p);
			menu.clicked(7, 0, net.minecraft.world.inventory.ClickType.SWAP, p);
			menu.clicked(8, 1, net.minecraft.world.inventory.ClickType.THROW, p);
			helper.assertTrue(AntManItems.suitWorn(p) == AntManState.SUIT_SCOTT && menu.getCarried().isEmpty(), "every piece is still on");
			// right-clicking other armour on would swap the helmet off
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.IRON_HELMET));
			p.getMainHandItem().use(p.level(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
			helper.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof com.projecthero.mod.antman.item.AntManSuitItem, "right-click doesn't swap the helmet off");
			// the creative inventory
			p.setGameMode(GameType.CREATIVE);
			p.connection.handleSetCreativeModeSlot(new net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket(5, ItemStack.EMPTY));
			helper.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof com.projecthero.mod.antman.item.AntManSuitItem, "the creative inventory can't take it either");
			p.setGameMode(GameType.SURVIVAL);
			// N and H refuse
			AntMan.toggleHelmet(p);
			helper.assertTrue(AntMan.state(p).helmetOn, "N: the helmet stays on while tiny");
			helper.assertFalse(com.projecthero.mod.antman.AntManSuitUp.pack(p), "H: can't pack the suit while tiny");
			// /clear still works, and he is put back to full size
			p.getInventory().clearContent();
			AntMan.tick(p);
			helper.assertTrue(AntMan.size(p) == AntManState.SIZE_NORMAL, "the suit gone: back to full size");
		} finally {
			ReleaseGate.forceForTests(null);
		}
		helper.succeed();
	}

	/**
	 * v0.18.11 (user: "player shouldnt be able to shrink or grow if the helmet isnt turned on, helmet should auto equip first"): V with
	 * the helmet folded closes it and only shrinks once it is shut; a moment's shrink (Pym Leap) snaps it shut.
	 */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void theHelmetClosesBeforeHeChangesSize(GameTestHelper helper) {
		ReleaseGate.forceForTests(true);
		ServerPlayer p = mock(helper);
		wear(p, AntManState.SUIT_HANK);
		AntMan.tick(p);
		AntMan.setTanks(p, AntManConfig.TANK_MAX, AntManConfig.TANK_MAX);
		AntMan.toggleHelmet(p);
		helper.assertFalse(AntMan.state(p).helmetOn, "N folds the helmet away");
		helper.runAfterDelay(AntManConfig.HELMET_TICKS + 1, () -> {
			AntMan.tick(p);
			float red = AntMan.state(p).red;
			com.projecthero.mod.antman.AntManAbilities.v(p, false);
			com.projecthero.mod.antman.AntManAbilities.v(p, false); // a repeat press while it closes
			helper.assertTrue(AntMan.size(p) == AntManState.SIZE_NORMAL, "no size change with the helmet off");
			helper.assertTrue(AntMan.state(p).helmetOn, "V closes the helmet first");
			helper.assertTrue(AntMan.state(p).red == red, "nothing spent yet");
			helper.runAfterDelay(AntManConfig.HELMET_TICKS + 1, () -> {
				try {
					AntMan.tick(p);
					helper.assertTrue(AntMan.tiny(p), "the helmet shut: the shrink started by itself");
					helper.assertTrue(AntMan.state(p).red < red && AntMan.state(p).red > red - 2f * AntManConfig.SHRINK_COST,
							"one shrink was paid for (not two)");
				} finally {
					ReleaseGate.forceForTests(null);
				}
				helper.succeed();
			});
		});
	}

	/** v0.18.11 (user: "whats up with the gap on the side of the head?"): the helmet's fold slices cover the head exactly once. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theHelmetSlicesCoverTheHeadWithNoGaps(GameTestHelper helper) {
		int faults = com.projecthero.mod.antman.AntManHelmetShape.coverageFaults();
		helper.assertTrue(faults == 0, faults + " sample points on the head are in no slice or in two");
		helper.succeed();
	}

	/** Curse of Binding: a bound piece never comes off, so that suit can't be packed. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aBoundSuitCannotBePacked(GameTestHelper helper) {
		ReleaseGate.forceForTests(true);
		try {
			ServerPlayer p = mock(helper);
			wear(p, AntManState.SUIT_HANK);
			var reg = p.level().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
			p.getItemBySlot(EquipmentSlot.LEGS).enchant(reg.getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.BINDING_CURSE), 1);
			helper.assertFalse(com.projecthero.mod.antman.AntManSuitUp.pack(p), "a cursed piece: H refuses");
			helper.assertTrue(AntManItems.suitWorn(p) == AntManState.SUIT_HANK, "the set is still worn");
		} finally {
			ReleaseGate.forceForTests(null);
		}
		helper.succeed();
	}

	/** A pre-round-10 suit (one chestplate) hands over the other three pieces the first time it ticks. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void anOldSingleSuitBecomesAFullSet(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		ItemStack old = new ItemStack(AntManItems.HANK_SUIT);
		p.getInventory().setItem(3, old);
		old.inventoryTick(p.level(), p, 3, false);
		for (var type : new net.minecraft.world.item.ArmorItem.Type[] { net.minecraft.world.item.ArmorItem.Type.HELMET,
				net.minecraft.world.item.ArmorItem.Type.LEGGINGS, net.minecraft.world.item.ArmorItem.Type.BOOTS }) {
			helper.assertTrue(p.getInventory().countItem(AntManItems.piece(AntManState.SUIT_HANK, type)) == 1, "got the " + type); // by item: the pieces carry the set tag
		}
		int before = p.getInventory().countItem(AntManItems.piece(AntManState.SUIT_HANK, net.minecraft.world.item.ArmorItem.Type.BOOTS));
		old.inventoryTick(p.level(), p, 3, false);
		helper.assertTrue(p.getInventory().countItem(AntManItems.piece(AntManState.SUIT_HANK, net.minecraft.world.item.ArmorItem.Type.BOOTS)) == before,
				"only once");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void scottsGiantManIsBiggerThanHanks(GameTestHelper helper) {
		float hank = AntMan.scaleOf(AntManState.SIZE_GIANT, AntManState.SUIT_HANK);
		float scott = AntMan.scaleOf(AntManState.SIZE_GIANT, AntManState.SUIT_SCOTT);
		helper.assertTrue(scott > hank && hank > 1f, "Giant-Man: Scott " + scott + " > Hank " + hank + " > 1");
		helper.assertTrue(AntMan.scaleOf(AntManState.SIZE_TINY, AntManState.SUIT_HANK) < 0.2f, "tiny is ant-sized");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theSuitWorksInAPublicInstall(GameTestHelper helper) {
		// 2026-12-25 (user: "dont make ant man held back anymore please"): a public install (gate off) gets the full power
		ReleaseGate.forceForTests(false);
		try {
			ServerPlayer p = mock(helper);
			wear(p, AntManState.SUIT_HANK);
			AntMan.tick(p);
			helper.assertTrue(AntMan.hasPower(p), "a public install: the worn suit gives the power");
		} finally {
			ReleaseGate.forceForTests(null);
		}
		helper.succeed();
	}
	/** v0.18.11 round 6 (user: "make ant mans tiny form 1 pixel tall"): the scale attribute's floor no longer clamps the tiny form. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void tinyFormIsOnePixelTall(GameTestHelper helper) {
		var scale = (net.minecraft.world.entity.ai.attributes.RangedAttribute) net.minecraft.world.entity.ai.attributes.Attributes.SCALE.value();
		helper.assertTrue(scale.sanitizeValue(AntManConfig.TINY_SCALE) == AntManConfig.TINY_SCALE, "generic.scale keeps the 1 px tiny scale");
		double px = 1.8 * AntManConfig.TINY_SCALE * 16.0;
		helper.assertTrue(px > 0.9 && px < 1.1, "tiny is about one pixel tall, got " + px + " px");
		helper.succeed();
	}

	/**
	 * v0.18.11 round 3 (user: "it doesnt have shifted move variants for all keys"): every Giant-Man key and Shift key has its own move.
	 * Round 10: V is the size key (back to full size / Size Surge) and C the ants', the same at every size; the attack keys all cool down.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void giantManHasAMoveOnEveryKey(GameTestHelper helper) {
		java.util.Set<String> seen = new java.util.HashSet<>();
		for (com.projecthero.mod.hero.AbilitySlot slot : new com.projecthero.mod.hero.AbilitySlot[] { com.projecthero.mod.hero.AbilitySlot.SLOT_1,
				com.projecthero.mod.hero.AbilitySlot.SLOT_2, com.projecthero.mod.hero.AbilitySlot.SLOT_3, com.projecthero.mod.hero.AbilitySlot.SLOT_4,
				com.projecthero.mod.hero.AbilitySlot.SLOT_5, com.projecthero.mod.hero.AbilitySlot.SLOT_6 }) {
			String[] ids = com.projecthero.mod.antman.AntManAbilityManager.idsOf(slot, AntManState.SIZE_GIANT);
			helper.assertTrue(ids.length == 2 && ids[0] != null && ids[1] != null, slot + " has a plain and a Shift giant move");
			helper.assertTrue(seen.add(ids[0]) && seen.add(ids[1]), slot + ": no move on two keys (" + ids[0] + ", " + ids[1] + ")");
			if (slot != com.projecthero.mod.hero.AbilitySlot.SLOT_5) {
				helper.assertTrue(com.projecthero.mod.antman.AntManAbilityManager.maxCooldown(ids[0]) > 1
						&& com.projecthero.mod.antman.AntManAbilityManager.maxCooldown(ids[1]) > 1, slot + ": both have a cooldown");
			}
		}
		helper.succeed();
	}

	/** Looks {@code p} straight at {@code at}. */
	private static void lookAt(ServerPlayer p, Vec3 at) {
		Vec3 d = at.subtract(p.getEyePosition());
		p.setYRot((float) (Math.toDegrees(Math.atan2(-d.x, d.z))));
		p.setXRot((float) Math.toDegrees(-Math.atan2(d.y, Math.hypot(d.x, d.z))));
	}

	/**
	 * v0.18.11 round 10 (user: "giant man should be able to hit something in the air or on the ground or above them"): the giant aim
	 * picks what the crosshair is on, at the feet, level or overhead, and not something behind a wall.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void giantAimHitsWhatHeLooksAt(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		var feet = net.minecraft.world.entity.EntityType.ZOMBIE.create(helper.getLevel());
		var above = net.minecraft.world.entity.EntityType.PHANTOM.create(helper.getLevel());
		Vec3 me = p.position();
		feet.moveTo(me.x, me.y, me.z + 1.5, 0f, 0f);
		above.moveTo(me.x, me.y + 5.5, me.z + 1.0, 0f, 0f);
		java.util.List<net.minecraft.world.entity.LivingEntity> both = java.util.List.of(feet, above);
		lookAt(p, feet.getBoundingBox().getCenter());
		var a = com.projecthero.mod.antman.GiantAim.aim(p, 6, 1, both);
		helper.assertTrue(a.target() == feet, "looking down at his feet: the zombie, got " + a.target());
		lookAt(p, above.getBoundingBox().getCenter());
		a = com.projecthero.mod.antman.GiantAim.aim(p, 6, 1, both);
		helper.assertTrue(a.target() == above, "looking up: the phantom, got " + a.target());
		helper.assertTrue(a.pitch() < 0, "looking up is a negative pitch");
		// a wall between him and the zombie: no target through it
		BlockPos wall = BlockPos.containing(me.x, me.y + 1, me.z + 0.9);
		helper.getLevel().setBlockAndUpdate(wall, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
		helper.getLevel().setBlockAndUpdate(wall.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
		var far = net.minecraft.world.entity.EntityType.ZOMBIE.create(helper.getLevel());
		far.moveTo(me.x, me.y, me.z + 3.0, 0f, 0f);
		lookAt(p, far.getBoundingBox().getCenter());
		a = com.projecthero.mod.antman.GiantAim.aim(p, 6, 0.5, java.util.List.of(far));
		helper.assertTrue(a.target() == null && a.block() != null, "behind a wall: the wall, not the zombie");
		helper.succeed();
	}

	private static com.projecthero.mod.antman.block.AnthillBlockEntity hill(GameTestHelper helper, BlockPos rel) {
		helper.setBlock(rel.below(), net.minecraft.world.level.block.Blocks.GRASS_BLOCK);
		helper.setBlock(rel, AntManItems.ANTHILL);
		return (com.projecthero.mod.antman.block.AnthillBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(rel));
	}

	/**
	 * v0.18.11 round 10 (user: "an ant saturation bar must be filled for a mushroom to spawn in ... ants favour sweet things"): food fills
	 * the bar (sweets more than the rest), and only a full bar owes a mushroom, one, then the bar empties.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void anthillBarFillsBeforeAMushroom(GameTestHelper helper) {
		var be = hill(helper, new BlockPos(4, 2, 4));
		int sugar = com.projecthero.mod.antman.block.AnthillBlockEntity.points(new ItemStack(net.minecraft.world.item.Items.SUGAR));
		int bread = com.projecthero.mod.antman.block.AnthillBlockEntity.points(new ItemStack(net.minecraft.world.item.Items.BREAD));
		int beef = com.projecthero.mod.antman.block.AnthillBlockEntity.points(new ItemStack(net.minecraft.world.item.Items.COOKED_BEEF));
		helper.assertTrue(sugar > bread && sugar >= 15 && bread >= 6 && bread <= 16, "sugar " + sugar + " fills more than bread " + bread);
		helper.assertTrue(beef > bread, "more filling food fills more: beef " + beef + " > bread " + bread);
		be.feed(new ItemStack(net.minecraft.world.item.Items.BREAD));
		helper.assertTrue(be.pendingCount() == 0 && be.saturation() == bread, "one food is not a mushroom");
		int n = 1;
		while (be.pendingCount() == 0 && n < 40) {
			be.feed(new ItemStack(net.minecraft.world.item.Items.COOKIE));
			n++;
		}
		helper.assertTrue(be.pendingCount() == 1, "a full bar owes one mushroom");
		helper.assertTrue(be.saturation() == 0, "and empties");
		helper.assertTrue(n > 3, "it took " + n + " foods, not one");
		helper.succeed();
	}

	/** Round 10 (user: "make the ant go inside the ant hill ... similar to how bees act"): in, saved, counted, out angry when broken. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void antsGoInsideAndComeOutWhenTheHillBreaks(GameTestHelper helper) {
		ReleaseGate.forceForTests(true);
		try {
			BlockPos rel = new BlockPos(4, 2, 4);
			var be = hill(helper, rel);
			var ant = com.projecthero.mod.antman.entity.AntEntity.spawnWild(helper.getLevel(), com.projecthero.mod.antman.entity.AntKind.FIRE,
					helper.absolutePos(rel));
			helper.assertTrue(ant != null, "a wild ant");
			be.enter(ant);
			helper.assertTrue(be.insideCount() == 1 && ant.isRemoved(), "it went in");
			var tag = be.saveWithoutMetadata(helper.getLevel().registryAccess());
			helper.assertTrue(tag.getList("inside", 10).size() == 1, "the ant inside is saved with the anthill");
			ServerPlayer p = mock(helper);
			be.releaseAll(p);
			var out = helper.getLevel().getEntitiesOfClass(com.projecthero.mod.antman.entity.AntEntity.class,
					new net.minecraft.world.phys.AABB(helper.absolutePos(rel)).inflate(3));
			helper.assertTrue(out.size() == 1 && be.insideCount() == 0, "broken: it came out");
			helper.assertTrue(out.get(0).getTarget() == p, "angry at whoever broke it");
		} finally {
			ReleaseGate.forceForTests(null);
		}
		helper.succeed();
	}

	/** Round 10 (user: "if you drop food on the ground they also pick it up and take it back to the ant hill"). */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void wildAntsFetchDroppedFood(GameTestHelper helper) {
		ReleaseGate.forceForTests(true);
		BlockPos rel = new BlockPos(2, 2, 2);
		hill(helper, rel);
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				if (helper.getBlockState(new BlockPos(x, 1, z)).isAir()) {
					helper.setBlock(new BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.GRASS_BLOCK);
				}
			}
		}
		var ant = com.projecthero.mod.antman.entity.AntEntity.spawnWild(helper.getLevel(), com.projecthero.mod.antman.entity.AntKind.FIRE,
				helper.absolutePos(rel));
		var food = helper.spawnItem(net.minecraft.world.item.Items.SUGAR, 5.5f, 2f, 5.5f);
		helper.succeedWhen(() -> {
			helper.assertTrue(!ant.carried().isEmpty() || ant.isRemoved(), "the ant picked up the sugar");
			helper.assertTrue(food.getItem().getCount() < 1 || food.isRemoved(), "one sugar taken from the ground");
			ReleaseGate.forceForTests(null);
		});
	}
}
