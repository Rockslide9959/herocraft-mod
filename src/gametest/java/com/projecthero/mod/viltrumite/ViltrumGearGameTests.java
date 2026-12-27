package com.projecthero.mod.viltrumite;

import java.util.List;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.viltrum.ViltrumItems;
import com.projecthero.mod.viltrumite.gear.ViltrumGear;
import com.projecthero.mod.viltrumite.gear.ViltrumiteSet;
import com.projecthero.mod.viltrumite.gear.ViltrumiteWeaponItem;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: Viltrumite Plating gear (recipes, repair, set bonus, specials) and the invasion's rewards (everyone who fought, nobody else). */
public class ViltrumGearGameTests implements FabricGameTest {

	private static ServerPlayer player(GameTestHelper helper, Vec3 rel) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.getAbilities().instabuild = false; // creative inventories swallow what doesn't fit
		p.getAbilities().invulnerable = true;
		p.getInventory().clearContent();
		p.setPos(helper.absoluteVec(rel));
		return p;
	}

	private static int count(ServerPlayer p, Item i) {
		return p.getInventory().countItem(i);
	}

	private static ItemStack craft(GameTestHelper helper, int w, String... rows) {
		List<ItemStack> in = new java.util.ArrayList<>();
		for (String r : rows) {
			for (char c : r.toCharArray()) {
				in.add(c == 'P' ? new ItemStack(ViltrumItems.VILTRUMITE_PLATING) : c == 'N' ? new ItemStack(Items.NETHERITE_INGOT)
						: c == 'B' ? new ItemStack(Items.BLAZE_ROD) : ItemStack.EMPTY);
			}
		}
		CraftingInput grid = CraftingInput.of(w, rows.length, in);
		ServerLevel l = helper.getLevel();
		return l.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, l).map(r -> r.value().assemble(grid, l.registryAccess()))
				.orElse(ItemStack.EMPTY);
	}

	private static ViltrumiteBossEntity boss(GameTestHelper helper, ViltrumKind k) {
		helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		ViltrumiteBossEntity b = ViltrumiteMod.boss(k).create(helper.getLevel());
		b.moveTo(helper.absoluteVec(new Vec3(4.5, 2, 4.5)), 0, 0);
		b.setNoAi(true);
		b.setPersistenceRequired();
		helper.getLevel().addFreshEntity(b);
		return b;
	}

	private static void kill(GameTestHelper helper, LivingEntity e, ServerPlayer by) {
		for (int i = 0; i < 60 && e.isAlive(); i++) {
			e.invulnerableTime = 0;
			e.setHealth(1);
			e.hurt(helper.getLevel().damageSources().playerAttack(by), 1000);
		}
		helper.assertTrue(!e.isAlive(), e.getType().toShortString() + " should be dead");
	}

	// ---------------------------------------------------------------- crafting

	@GameTest(template = EMPTY_STRUCTURE)
	public void platingCraftsTheWholeSetAndThreeWeapons(GameTestHelper helper) {
		helper.assertTrue(craft(helper, 3, "PPP", "PNP").is(ViltrumGear.HELMET), "helmet");
		helper.assertTrue(craft(helper, 3, "PNP", "PPP", "PPP").is(ViltrumGear.CHESTPLATE), "chestplate");
		helper.assertTrue(craft(helper, 3, "PPP", "PNP", "P P").is(ViltrumGear.LEGGINGS), "leggings");
		helper.assertTrue(craft(helper, 3, "PPP", "PNP", " PP").is(ViltrumGear.GAUNTLET), "gauntlet");
		helper.assertTrue(craft(helper, 3, "PNP", "P P").is(ViltrumGear.BOOTS), "boots");
		helper.assertTrue(craft(helper, 3, " PP", "PPP", "NP ").is(ViltrumGear.WAR_BLADE), "war blade");
		helper.assertTrue(craft(helper, 3, " PP", "PNP", "B  ").is(ViltrumGear.SPEAR), "spear");
		// no two recipes may share a pattern: every craftable item must come out of its own
		java.util.Set<String> seen = new java.util.HashSet<>();
		for (Item i : List.of(ViltrumGear.HELMET, ViltrumGear.CHESTPLATE, ViltrumGear.LEGGINGS, ViltrumGear.BOOTS, ViltrumGear.WAR_BLADE, ViltrumGear.GAUNTLET,
				ViltrumGear.SPEAR)) {
			var r = helper.getLevel().getServer().getRecipeManager().byKey(BuiltInRegistries.ITEM.getKey(i)).orElse(null);
			helper.assertTrue(r != null && r.value().getResultItem(helper.getLevel().registryAccess()).is(i), "a recipe for " + i);
			StringBuilder b = new StringBuilder();
			var shaped = (net.minecraft.world.item.crafting.ShapedRecipe) r.value();
			b.append(shaped.getWidth()).append('x').append(shaped.getHeight());
			shaped.getIngredients().forEach(g -> b.append(g.isEmpty() ? '_' : BuiltInRegistries.ITEM.getKey(g.getItems()[0].getItem()).getPath().charAt(0)));
			helper.assertTrue(seen.add(b.toString()), i + " shares its pattern with another recipe");
			helper.assertTrue(helper.getLevel().getServer().getAdvancements().get(ProjectHeroMod.id("recipes/" + BuiltInRegistries.ITEM.getKey(i).getPath())) != null,
					"the recipe book learns " + i);
		}
		for (Item won : List.of(ViltrumGear.REGENT_CUIRASS, ViltrumGear.BRAID_BLADE, ViltrumGear.CONQUESTS_GAUNTLET)) {
			helper.assertTrue(helper.getLevel().getServer().getRecipeManager().getRecipes().stream()
					.noneMatch(r -> r.value().getResultItem(helper.getLevel().registryAccess()).is(won)), won + " is only won");
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everythingIsRepairedWithPlatingAndBeatsNetherite(GameTestHelper helper) {
		ItemStack plate = new ItemStack(ViltrumItems.VILTRUMITE_PLATING);
		List<Item> all = new java.util.ArrayList<>(ViltrumGear.armour());
		all.addAll(ViltrumGear.weapons());
		for (Item i : all) {
			ItemStack s = new ItemStack(i);
			helper.assertTrue(i.isValidRepairItem(s, plate) && !i.isValidRepairItem(s, new ItemStack(Items.IRON_INGOT)), i + " is repaired with Plating");
			helper.assertTrue(s.isDamageableItem() && s.isEnchantable(), i + " wears and takes enchantments");
		}
		helper.assertTrue(new ItemStack(ViltrumGear.CHESTPLATE).getMaxDamage() > new ItemStack(Items.NETHERITE_CHESTPLATE).getMaxDamage(), "lasts longer than netherite");
		helper.assertTrue(ViltrumGear.MATERIAL.value().toughness() > 3f && ViltrumGear.MATERIAL.value().toughness() < 4f, "between netherite and Celestial");
		helper.succeed();
	}

	// ---------------------------------------------------------------- set bonus

	private static void dress(ServerPlayer p, Item chest) {
		p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ViltrumGear.HELMET));
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(chest));
		p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ViltrumGear.LEGGINGS));
		p.setItemSlot(EquipmentSlot.FEET, new ItemStack(ViltrumGear.BOOTS));
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theFullSetHealsOnlyWhenCalm(GameTestHelper helper) {
		ServerPlayer p = player(helper, new Vec3(4.5, 2, 4.5));
		helper.assertTrue(ViltrumiteSet.healing(p) == 0, "nothing without the set");
		dress(p, ViltrumGear.CHESTPLATE);
		helper.assertTrue(ViltrumiteSet.healing(p) == ViltrumiteSet.HEAL, "the set heals");
		p.setHealth(10);
		helper.assertTrue(ViltrumiteSet.pulse(p) == ViltrumiteSet.HEAL && p.getHealth() == 10 + ViltrumiteSet.HEAL, "by " + ViltrumiteSet.HEAL);
		ViltrumiteSet.hurt(p);
		helper.assertTrue(ViltrumiteSet.healing(p) == 0, "not right after a hit");
		ServerPlayer q = player(helper, new Vec3(2.5, 2, 2.5));
		dress(q, ViltrumGear.REGENT_CUIRASS);
		helper.assertTrue(ViltrumiteSet.healing(q) == ViltrumiteSet.HEAL * 2, "the Regent's Cuirass counts as the chestplate and doubles it");
		q.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
		helper.assertTrue(ViltrumiteSet.healing(q) == 0, "three pieces do nothing");
		helper.succeed();
	}

	/** The armour is for players without powers; the weapons, the trophies and the full-set advancement are for everyone. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void onlyTheArmourIsPowerless(GameTestHelper helper) {
		ServerPlayer p = player(helper, new Vec3(4.5, 2, 4.5));
		com.projecthero.mod.kryptonian.Kryptonian.grant(p);
		for (Item i : ViltrumGear.armour()) {
			helper.assertTrue(com.projecthero.mod.armor.TransformArmourLock.refuses(p, new ItemStack(i)), i + " is refused with a power");
		}
		List<Item> open = new java.util.ArrayList<>(ViltrumGear.weapons());
		ViltrumGear.TROPHIES.values().forEach(b -> open.add(b.asItem()));
		for (Item i : open) {
			helper.assertTrue(!com.projecthero.mod.armor.PowerlessArmour.powerlessOnly(new ItemStack(i)), i + " is for everyone");
		}
		for (Item i : List.of(ViltrumGear.HELMET, ViltrumGear.REGENT_CUIRASS, ViltrumGear.LEGGINGS, ViltrumGear.BOOTS)) {
			p.getInventory().add(new ItemStack(i));
		}
		p.inventoryMenu.broadcastChanges();
		var a = helper.getLevel().getServer().getAdvancements().get(ProjectHeroMod.id("viltrum_armour"));
		for (ItemStack s : List.copyOf(p.getInventory().items)) {
			net.minecraft.advancements.CriteriaTriggers.INVENTORY_CHANGED.trigger(p, p.getInventory(), s);
		}
		helper.assertTrue(p.getAdvancements().getOrStartProgress(a).isDone(), "holding the pieces earns the full-set advancement, no wearing needed");
		helper.succeed();
	}

	// ---------------------------------------------------------------- specials

	@GameTest(template = EMPTY_STRUCTURE)
	public void everySpecialHitsInFrontAndSparesPets(GameTestHelper helper) {
		ServerLevel l = helper.getLevel();
		ServerPlayer p = player(helper, new Vec3(4.5, 2, 2.0));
		p.setYRot(0);
		p.setYHeadRot(0);
		p.setXRot(10);
		for (Item i : ViltrumGear.weapons()) {
			Husk front = EntityType.HUSK.create(l), behind = EntityType.HUSK.create(l);
			front.moveTo(helper.absoluteVec(new Vec3(4.5, 2, 4.4)), 0, 0);
			behind.moveTo(helper.absoluteVec(new Vec3(4.5, 2, 1.1)), 0, 0);
			net.minecraft.world.entity.animal.Wolf wolf = EntityType.WOLF.create(l);
			wolf.moveTo(helper.absoluteVec(new Vec3(5.3, 2, 4.0)), 0, 0);
			wolf.setTame(true, true);
			wolf.setOwnerUUID(p.getUUID());
			for (var e : List.of(front, behind, wolf)) {
				e.setNoAi(true);
				l.addFreshEntity(e);
			}
			front.setHealth(front.getMaxHealth());
			float wolfWas = wolf.getHealth();
			p.setPos(helper.absoluteVec(new Vec3(4.5, 2, 2.0)));
			List<LivingEntity> hit = ((ViltrumiteWeaponItem) i).strike(p, 1f);
			helper.assertTrue(hit.contains(front) && front.getHealth() < front.getMaxHealth(), i + " hits what is in front, got " + hit);
			helper.assertTrue(!hit.contains(behind), i + " leaves what is behind alone");
			helper.assertTrue(!hit.contains(wolf) && wolf.getHealth() == wolfWas, i + " spares your own wolf");
			front.discard();
			behind.discard();
			wolf.discard();
		}
		helper.succeed();
	}

	// ---------------------------------------------------------------- against Viltrumites

	private static float loss(LivingEntity e, net.minecraft.world.damagesource.DamageSource s, float damage) {
		e.setHealth(e.getMaxHealth());
		e.invulnerableTime = 0;
		e.hurt(s, damage);
		return e.getMaxHealth() - e.getHealth();
	}

	private static LivingEntity viltrumite(GameTestHelper helper, ViltrumKind k) {
		if (k.boss()) {
			return boss(helper, k);
		}
		ViltrumiteEntity v = ViltrumiteMod.VILTRUMITE.create(helper.getLevel());
		v.moveTo(helper.absoluteVec(new Vec3(4.5, 2, 4.5)), 0, 0);
		v.setNoAi(true);
		helper.getLevel().addFreshEntity(v);
		return v;
	}

	/** What a full swing of {@code i} does, and how many a second (1 and 4 are a player's own). */
	private static double attribute(Item i, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double base) {
		double[] sum = { base };
		new ItemStack(i).getOrDefault(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS, net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY)
				.forEach(EquipmentSlot.MAINHAND, (h, m) -> sum[0] += h.equals(a) ? m.amount() : 0);
		return sum[0];
	}

	/** Every rank and boss, every weapon, with and without a power. Prints the hits to kill (docs/VILTRUMITE_GEAR_REFERENCE.md has the table). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void viltrumiteWeaponsAreTheBestAgainstViltrumites(GameTestHelper helper) {
		ServerPlayer p = player(helper, new Vec3(2.5, 2, 2.5));
		var sources = helper.getLevel().damageSources();
		var dmg = net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE;
		var spd = net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED;
		for (ViltrumKind k : ViltrumKind.values()) {
			LivingEntity e = viltrumite(helper, k);
			for (boolean powered : new boolean[] { false, true }) {
				p.setItemSlot(EquipmentSlot.CHEST, powered ? new ItemStack(ViltrumGear.CHESTPLATE) : ItemStack.EMPTY); // counts as powered here
				helper.assertTrue(ViltrumiteEntity.powered(p) == powered, "precondition: powered " + powered);
				double bestOther = 0, sword = 0, worstOurs = 1e9;
				StringBuilder line = new StringBuilder();
				for (Item i : List.of(Items.NETHERITE_SWORD, com.projecthero.mod.gear.GearItems.VIBRANIUM_BLADE, com.projecthero.mod.gear.GearItems.CELESTIAL_WARHAMMER,
						ViltrumGear.WAR_BLADE, ViltrumGear.GAUNTLET, ViltrumGear.SPEAR, ViltrumGear.BRAID_BLADE, ViltrumGear.CONQUESTS_GAUNTLET)) {
					float d = (float) attribute(i, dmg, 1);
					double rate = attribute(i, spd, 4);
					float plain = loss(e, sources.playerAttack(p), d);
					var swing = sources.playerAttack(p);
					i.getAttackDamageBonus(e, d, swing);
					float now = loss(e, swing, d);
					if (i instanceof ViltrumiteWeaponItem) {
						float want = d * (k.boss() ? ViltrumiteEntity.PLATING_DAMAGE_NAMED : ViltrumiteEntity.PLATING_DAMAGE);
						helper.assertTrue(Math.abs(now - want) < 0.05, k + " " + i + ": " + now + " instead of " + want);
						worstOurs = Math.min(worstOurs, now * rate);
					} else {
						helper.assertTrue(Math.abs(now - plain) < 0.01, i + " gets nothing extra");
						float want = Math.min(d * (powered ? 1 : ViltrumiteEntity.POWERLESS_DAMAGE), 1e6f);
						helper.assertTrue(Math.abs(now - want) < 0.05, k + " wears no armour: " + i + " does " + now + " instead of " + want);
						bestOther = Math.max(bestOther, now * rate);
						sword = i == Items.NETHERITE_SWORD ? now * rate : sword;
					}
					line.append(String.format(java.util.Locale.ROOT, " | %s %d>%d (%.0fs)", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i).getPath(),
							(int) Math.ceil(e.getMaxHealth() / plain), (int) Math.ceil(e.getMaxHealth() / now), e.getMaxHealth() / now / rate));
				}
				ProjectHeroMod.LOGGER.info("[viltrum hits] {} {}{}", k, powered ? "powered" : "powerless", line);
				// without a power ours are far ahead of anything; with one, the extra still puts every one of ours over a netherite sword
				helper.assertTrue(powered ? worstOurs > sword * 1.1 : worstOurs > bestOther * 1.5,
						k + " powered " + powered + ": the weakest of ours " + worstOurs + " a second, a netherite sword " + sword + ", the best other weapon " + bestOther);
			}
			e.discard();
		}
		helper.succeed();
	}

	/** The extra belongs to the weapon's own blows: not to a power used while holding it, and not to anything but Viltrumites. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void onlyTheWeaponsOwnBlowsGetTheExtra(GameTestHelper helper) {
		ServerLevel l = helper.getLevel();
		ServerPlayer p = player(helper, new Vec3(4.5, 2, 2.4));
		p.setYRot(0);
		p.setYHeadRot(0);
		p.setXRot(0);
		p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ViltrumGear.WAR_BLADE));
		LivingEntity v = viltrumite(helper, ViltrumKind.REGULAR);
		float fist = loss(v, l.damageSources().playerAttack(p), 20);
		helper.assertTrue(Math.abs(fist - 5) < 0.05, "a power's blow while holding the blade stays a powerless one, got " + fist);
		// a real swing, through vanilla's own attack
		p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).setBaseValue(9);
		v.setHealth(v.getMaxHealth());
		v.invulnerableTime = 0;
		float charge = p.getAttackStrengthScale(0.5f), want = (float) p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)
				* (0.2f + charge * charge * 0.8f) * ViltrumiteEntity.PLATING_DAMAGE;
		p.attack(v);
		float swing = v.getMaxHealth() - v.getHealth();
		helper.assertTrue(Math.abs(swing - want) < 0.1, "a swing does " + swing + " instead of " + want);
		// and the special
		v.setHealth(v.getMaxHealth());
		v.invulnerableTime = 0;
		((ViltrumiteWeaponItem) ViltrumGear.WAR_BLADE).strike(p, 1f);
		float special = v.getMaxHealth() - v.getHealth();
		helper.assertTrue(Math.abs(special - ViltrumiteWeaponItem.Special.CLEAVE.maxDamage * ViltrumiteEntity.PLATING_DAMAGE) < 0.1, "the special does " + special);
		v.discard();
		Husk husk = EntityType.HUSK.create(l);
		husk.moveTo(helper.absoluteVec(new Vec3(4.5, 2, 4.5)), 0, 0);
		husk.setNoAi(true);
		l.addFreshEntity(husk);
		float plain = loss(husk, l.damageSources().playerAttack(p), 8);
		var s = l.damageSources().playerAttack(p);
		ViltrumGear.WAR_BLADE.getAttackDamageBonus(husk, 8, s);
		helper.assertTrue(loss(husk, s, 8) == plain, "nothing extra against a husk");
		husk.discard();
		helper.succeed();
	}

	/** The cap on one blow still holds, and players with the Viltrumite power take three times what another weapon does. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theCapHoldsAndThePowerFeelsIt(GameTestHelper helper) {
		ServerLevel l = helper.getLevel();
		ServerPlayer p = player(helper, new Vec3(2.5, 2, 2.5));
		ViltrumiteBossEntity b = boss(helper, ViltrumKind.CONQUEST);
		var s = l.damageSources().playerAttack(p);
		ViltrumGear.WAR_BLADE.getAttackDamageBonus(b, 9, s);
		float most = loss(b, s, 5000);
		helper.assertTrue(most <= b.getMaxHealth() * ViltrumKind.CONQUEST.hitCap + 0.1, "never more than the cap, got " + most);
		b.discard();
		ServerPlayer t = player(helper, new Vec3(5.5, 2, 5.5));
		t.getAbilities().invulnerable = false;
		try { // a fresh mock player is spawn-protected
			var spawn = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			spawn.setAccessible(true);
			spawn.setInt(t, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		com.projecthero.mod.viltrumitepower.ViltrumitePower.grant(t);
		if (com.projecthero.mod.viltrumitepower.ViltrumitePower.hasPower(t) && !com.projecthero.mod.viltrumitepower.ViltrumitePower.awakening(t)) {
			boolean pvp = l.getServer().isPvpAllowed();
			l.getServer().setPvpAllowed(true); // off on the test server
			float other = loss(t, l.damageSources().playerAttack(p), 8);
			s = l.damageSources().playerAttack(p);
			ViltrumGear.WAR_BLADE.getAttackDamageBonus(t, 8, s);
			float ours = loss(t, s, 8);
			l.getServer().setPvpAllowed(pvp);
			ProjectHeroMod.LOGGER.info("[viltrum hits] player with the power: {} from another weapon, {} from ours, of {}", other, ours, t.getMaxHealth());
			helper.assertTrue(other > 0 && Math.abs(ours - other * ViltrumiteWeaponItem.VERSUS_POWER) < 0.1, "three times: " + other + " and " + ours);
		} else {
			helper.fail("the power wasn't granted, or he is still awakening");
		}
		com.projecthero.mod.viltrumitepower.ViltrumitePower.revoke(t);
		t.discard();
		p.discard();
		helper.succeed();
	}

	/** On Earth the last blow brings Thragg to his knees for his scene; a weapon with extra damage must not kill him past it. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "viltrum_thragg_falls_v01811")
	public void theLastBlowStillStartsThraggsScene(GameTestHelper helper) {
		ServerLevel l = helper.getLevel();
		ServerPlayer p = player(helper, new Vec3(2.5, 2, 2.5));
		ViltrumState st = ViltrumState.get(l);
		UUID was = st.thraggId;
		ViltrumiteBossEntity t = boss(helper, ViltrumKind.THRAGG);
		try {
			st.thraggId = t.getUUID();
			t.setHealth(10); // 9 damage: only the weapon's extra makes this the last blow
			var s = l.damageSources().playerAttack(p);
			ViltrumGear.WAR_BLADE.getAttackDamageBonus(t, 9, s);
			t.hurt(s, 9);
			helper.assertTrue(t.isAlive() && t.getHealth() == 1f, "he kneels instead of dying, health " + t.getHealth());
			helper.assertTrue(count(p, ViltrumGear.REGENT_CUIRASS) == 0, "and nothing is handed out yet");
		} finally {
			st.thraggId = was;
			t.discard();
			p.discard();
		}
		helper.succeed();
	}

	// ---------------------------------------------------------------- rewards

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyoneWhoFoughtABossGetsTheirOwnShare(GameTestHelper helper) {
		ServerPlayer killer = player(helper, new Vec3(2.5, 2, 2.5)), helped = player(helper, new Vec3(6.5, 2, 2.5)), poked = player(helper, new Vec3(2.5, 2, 6.5)),
				watched = player(helper, new Vec3(6.5, 2, 6.5));
		ViltrumiteBossEntity b = boss(helper, ViltrumKind.CONQUEST);
		b.credit(killer, b.getMaxHealth() * 0.4f);
		b.credit(helped, b.getMaxHealth() * 0.05f);
		b.credit(poked, b.getMaxHealth() * 0.005f);
		kill(helper, b, killer);
		for (ServerPlayer p : List.of(killer, helped)) {
			helper.assertTrue(count(p, ViltrumGear.CONQUESTS_GAUNTLET) == 1, "his gauntlet for each fighter");
			helper.assertTrue(count(p, ViltrumGear.TROPHIES.get(ViltrumKind.CONQUEST).asItem()) == 1, "his trophy for each fighter");
			helper.assertTrue(count(p, ViltrumItems.COORDINATE_FRAGMENT) == 1, "a fragment for each fighter");
			helper.assertTrue(count(p, ViltrumItems.VILTRUMITE_PLATING) >= 9, "a full share of Plating, got " + count(p, ViltrumItems.VILTRUMITE_PLATING));
		}
		for (ServerPlayer p : List.of(poked, watched)) {
			helper.assertTrue(p.getInventory().isEmpty(), "nothing for someone who didn't really fight");
		}
		helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, b.getBoundingBox().inflate(6), e -> e.getItem().is(ViltrumItems.VILTRUMITE_PLATING)).isEmpty(),
				"and nothing lies on the ground");
		helper.succeed();
	}

	/** One blow from full health to dead: the killing blow must count before the loot is handed out. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aSingleKillingBlowStillCounts(GameTestHelper helper) {
		ServerPlayer p = player(helper, new Vec3(2.5, 2, 2.5));
		ViltrumiteBossEntity b = boss(helper, ViltrumKind.KREGG);
		b.setHealth(1); // even a last hit that took next to nothing, when nobody else fought
		b.hurt(helper.getLevel().damageSources().playerAttack(p), 100000);
		helper.assertTrue(!b.isAlive(), "one blow kills");
		helper.assertTrue(count(p, ViltrumGear.TROPHIES.get(ViltrumKind.KREGG).asItem()) == 1 && count(p, ViltrumItems.VILTRUMITE_PLATING) >= 6, "and pays");
		ViltrumiteEntity v = ViltrumiteMod.VILTRUMITE.create(helper.getLevel());
		v.moveTo(helper.absoluteVec(new Vec3(5.5, 2, 5.5)), 0, 0);
		v.setNoAi(true);
		helper.getLevel().addFreshEntity(v);
		v.hurt(helper.getLevel().damageSources().playerAttack(p), 100000);
		helper.assertTrue(!v.isAlive() && v.damagers(ViltrumRewards.CREW_SHARE).contains(p.getUUID()), "a soldier killed in one blow counts as fought");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spoilsWaitForTheDeadAndSurviveASave(GameTestHelper helper) {
		ServerLevel l = helper.getLevel();
		ServerPlayer p = player(helper, new Vec3(4.5, 2, 4.5));
		p.setHealth(0);
		ViltrumRewards.give(l.getServer(), p.getUUID(), List.of(new ItemStack(ViltrumItems.VILTRUMITE_PLATING, 7)), null);
		ViltrumState st = ViltrumState.get(l);
		helper.assertTrue(p.getInventory().isEmpty() && st.pending.containsKey(p.getUUID()), "kept while dead");
		ViltrumState back = ViltrumState.load(st.save(new net.minecraft.nbt.CompoundTag(), l.registryAccess()), l.registryAccess());
		List<ItemStack> saved = back.pending.get(p.getUUID());
		helper.assertTrue(saved != null && saved.size() == 1 && saved.get(0).getCount() == 7, "and saved with the world");
		p.setHealth(20);
		ViltrumRewards.deliver(l.getServer(), p.getUUID());
		helper.assertTrue(count(p, ViltrumItems.VILTRUMITE_PLATING) == 7 && !st.pending.containsKey(p.getUUID()), "handed over once alive");
		// full inventory: at their feet, and only theirs
		for (int i = 0; i < 36; i++) {
			p.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
		}
		ViltrumRewards.give(l.getServer(), p.getUUID(), List.of(new ItemStack(ViltrumGear.WAR_BLADE)), null);
		List<ItemEntity> feet = l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(3), e -> e.getItem().is(ViltrumGear.WAR_BLADE));
		helper.assertTrue(feet.size() == 1, "a full inventory drops it at their feet, got " + feet.size());
		feet.forEach(ItemEntity::discard);
		p.getAbilities().instabuild = true; // creative with a full inventory: vanilla would delete it
		ViltrumRewards.give(l.getServer(), p.getUUID(), List.of(new ItemStack(ViltrumGear.REGENT_CUIRASS)), null);
		feet = l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(3), e -> e.getItem().is(ViltrumGear.REGENT_CUIRASS));
		helper.assertTrue(feet.size() == 1, "in creative too, got " + feet.size());
		feet.forEach(ItemEntity::discard);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void anOutpostPaysItsHelpersAndItsSoldiersRunOut(GameTestHelper helper) {
		ServerLevel l = helper.getLevel();
		ViltrumState st = ViltrumState.get(l);
		ServerPlayer a = player(helper, new Vec3(2.5, 2, 2.5)), b = player(helper, new Vec3(6.5, 2, 2.5)), c = player(helper, new Vec3(2.5, 2, 6.5));
		ViltrumState.Outpost o = new ViltrumState.Outpost();
		o.id = UUID.randomUUID();
		o.core = helper.absolutePos(new net.minecraft.core.BlockPos(4, 2, 4));
		st.outposts.add(o);
		try {
			int gave = 0;
			for (int i = 0; i < ViltrumRewards.CREW_WITH_LOOT + 10; i++) {
				gave += ViltrumRewards.crewDrops(l, o.id) ? 1 : 0;
			}
			helper.assertTrue(gave == ViltrumRewards.CREW_WITH_LOOT, "only the first " + ViltrumRewards.CREW_WITH_LOOT + " soldiers carry Plating, got " + gave);
			helper.assertTrue(ViltrumRewards.crewDrops(l, null), "a Viltrumite without an outpost always does");
			ViltrumRewards.helped(l, o.id, List.of(a.getUUID(), b.getUUID()));
			ViltrumRewards.cache(l, o);
		} finally {
			st.outposts.remove(o);
		}
		helper.assertTrue(count(a, ViltrumItems.VILTRUMITE_PLATING) >= 3 && count(b, ViltrumItems.VILTRUMITE_PLATING) >= 3, "a cache for each helper");
		helper.assertTrue(c.getInventory().isEmpty(), "none for a bystander");
		ViltrumRewards.cache(l, o);
		helper.assertTrue(o.helpers.isEmpty(), "and it pays once");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void thraggIsTheBestAndHisArenaPaysThePrizesOnce(GameTestHelper helper) {
		ServerPlayer p = player(helper, new Vec3(2.5, 2, 2.5));
		int before = 0;
		for (int round = 0; round < 2; round++) {
			ViltrumiteBossEntity t = boss(helper, ViltrumKind.THRAGG);
			t.setArena(t.blockPosition());
			t.credit(p, t.getMaxHealth());
			t.dropFromLootTable(helper.getLevel().damageSources().playerAttack(p), true);
			t.discard();
			helper.assertTrue(count(p, ViltrumGear.REGENT_CUIRASS) == 1 && count(p, ViltrumGear.TROPHIES.get(ViltrumKind.THRAGG).asItem()) == 1,
					"cuirass and trophy once, round " + round);
			helper.assertTrue(count(p, ViltrumItems.VILTRUMITE_PLATING) - before >= 18, "Plating every time");
			before = count(p, ViltrumItems.VILTRUMITE_PLATING);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void laterBossesPayMoreAndEveryTableWorks(GameTestHelper helper) {
		ServerLevel l = helper.getLevel();
		float last = 0;
		for (ViltrumKind k : List.of(ViltrumKind.SCOUT, ViltrumKind.KREGG, ViltrumKind.THULA, ViltrumKind.CONQUEST, ViltrumKind.THRAGG)) {
			ViltrumiteBossEntity b = boss(helper, k);
			LootTable table = l.getServer().reloadableRegistries().getLootTable(b.getLootTable());
			float plates = 0;
			for (int i = 0; i < 60; i++) {
				for (ItemStack s : table.getRandomItems(new LootParams.Builder(l).withParameter(LootContextParams.THIS_ENTITY, b)
						.withParameter(LootContextParams.ORIGIN, b.position()).withParameter(LootContextParams.DAMAGE_SOURCE, l.damageSources().generic())
						.create(LootContextParamSets.ENTITY))) {
					plates += s.is(ViltrumItems.VILTRUMITE_PLATING) ? s.getCount() / 60f : 0;
				}
			}
			helper.assertTrue(plates > last, k + " gives more Plating than the one before: " + plates + " vs " + last);
			last = plates;
			b.discard();
		}
		for (String id : List.of("chests/viltrumite_cache", "chests/viltrumite_cache_fortified")) {
			LootTable t = l.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ProjectHeroMod.id(id)));
			helper.assertTrue(t != LootTable.EMPTY, id + " exists");
		}
		for (Block b : ViltrumGear.TROPHIES.values()) {
			helper.assertTrue(l.getServer().reloadableRegistries().getLootTable(b.getLootTable()) != LootTable.EMPTY, b + " drops itself");
		}
		for (String a : List.of("viltrum_scout", "viltrum_outpost", "viltrum_named", "viltrum_thragg", "viltrum_armour")) {
			helper.assertTrue(l.getServer().getAdvancements().get(ProjectHeroMod.id(a)) != null, "advancement " + a);
		}
		helper.succeed();
	}
}
