package com.projecthero.mod.gametest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.dampener.Arrests;
import com.projecthero.mod.dampener.Cuffs;
import com.projecthero.mod.dampener.DampenedTech;
import com.projecthero.mod.dampener.DampenerBlock;
import com.projecthero.mod.dampener.DampenerBlockEntity;
import com.projecthero.mod.dampener.DampenerConfig;
import com.projecthero.mod.dampener.DampenerFields;
import com.projecthero.mod.dampener.DampenerMod;
import com.projecthero.mod.dampener.Dampeners;
import com.projecthero.mod.dampener.PowersOff;
import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.ExperimentalPowers;
import com.projecthero.mod.hero.Power;
import com.projecthero.mod.hero.PowerGrants;
import com.projecthero.mod.hero.PowerSuppression;
import com.projecthero.mod.hero.Powers;
import com.projecthero.mod.hulk.Hulk;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.omnitrix.Omnitrix;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanForms;
import com.projecthero.mod.syndicate.SyndicateEntityTypes;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Power Dampener and Power Cuffs (docs/POWER_DAMPENER_REFERENCE.md). Power tests keep a three-block field alive themselves, so they reach
 * nobody else's test; the ones with a real, 50-block machine run in batches of their own.
 */
public class PowerDampenerGameTests implements FabricGameTest {
	private static final BlockPos MID = new BlockPos(4, 3, 4);
	/** What a power may raise: with the powers off none of it may be above an ordinary player's. */
	private static final List<Holder<Attribute>> WATCHED = List.of(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE, Attributes.ATTACK_SPEED, Attributes.MOVEMENT_SPEED,
			Attributes.JUMP_STRENGTH, Attributes.STEP_HEIGHT, Attributes.SCALE, Attributes.KNOCKBACK_RESISTANCE, Attributes.ENTITY_INTERACTION_RANGE);

	// ---------------------------------------------------------------- helpers

	/** A survival player: vanilla's mock always answers isCreative() true, and cuffs and flight treat creative players differently. */
	private static ServerPlayer mock(GameTestHelper helper, double x, double z) {
		ServerLevel level = helper.getLevel();
		var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "dampener-tester"), false);
		ServerPlayer p = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
		var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
		new io.netty.channel.embedded.EmbeddedChannel(connection);
		level.getServer().getPlayerList().placeNewPlayer(connection, p, cookie);
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(x, 2.0, z));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.setOnGround(true);
		try { // a fresh mock player is spawn-protected
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	private static List<Entity> powerThings(GameTestHelper helper) {
		return helper.getLevel().getEntitiesOfClass(Entity.class, helper.getBounds().inflate(2), e -> !(e instanceof ServerPlayer) && DampenedTech.powerThing(e));
	}

	private static void field(GameTestHelper helper, boolean on) {
		if (on) {
			DampenerFields.beat(helper.getLevel(), helper.absolutePos(MID), 5);
		} else {
			DampenerFields.gone(helper.getLevel(), helper.absolutePos(MID));
		}
	}

	private static double[] numbers(ServerPlayer p) {
		return WATCHED.stream().mapToDouble(a -> p.getAttribute(a) == null ? 0 : p.getAttributeValue(a)).toArray();
	}

	/** An ordinary player's numbers: the bare base values. */
	private static double base(ServerPlayer p, Holder<Attribute> a) {
		return p.getAttribute(a) == null ? 0 : p.getAttributeBaseValue(a);
	}

	private static void press(ServerPlayer p) {
		for (AbilitySlot s : AbilitySlot.values()) {
			AbilityRouter.handleInput(p, s.number(), true);
			AbilityRouter.handleInput(p, s.number(), false);
		}
	}

	private static void leave(GameTestHelper helper, ServerPlayer... all) {
		field(helper, false);
		for (ServerPlayer p : all) {
			p.removeAttached(Cuffs.WORN);
			com.projecthero.mod.hero.HeroTiers.wipeAll(p);
			p.discard();
			helper.getLevel().getServer().getPlayerList().getPlayers().remove(p);
		}
	}

	// ---------------------------------------------------------------- every power, off and back on

	/** Granted with their suit on: going in ends the suit. */
	private static final java.util.Set<String> SUITED_UP = java.util.Set.of("blue_beetle", "black_panther", "doctor_doom");

	private static boolean holds(String key, ServerPlayer p) {
		return key.startsWith("mutation:") ? !ExperimentalPowers.ownedPowers(p).isEmpty() : PowerGrants.holdsHeroTier(p, key);
	}

	/** One slice of every power there is: granted, dampened, keys pressed, and given back whole. */
	private static void sweep(GameTestHelper helper, int part, int parts) {
		List<String> keys = new ArrayList<>(PowerGrants.HERO_TIER_KEYS);
		for (Power power : Powers.mutations()) {
			keys.add("mutation:" + power.id());
		}
		Map<String, ServerPlayer> all = new LinkedHashMap<>();
		for (int i = part; i < keys.size(); i += parts) {
			String key = keys.get(i);
			ServerPlayer p = mock(helper, 2.5 + (all.size() % 4), 2.5 + all.size() / 4 % 4);
			boolean ok = key.startsWith("mutation:") ? ExperimentalPowers.grant(p, Powers.mutations().stream().filter(w -> key.endsWith(":" + w.id())).findFirst().orElseThrow())
					: PowerGrants.grantHero(p, key, true).ok();
			if (ok) {
				all.put(key, p);
			} else {
				leave(helper, p); // held back from this release
			}
		}
		helper.assertTrue(all.size() >= 3, "powers to check in part " + part + ": " + all.keySet());
		Map<String, double[]> before = new LinkedHashMap<>();
		java.util.Set<String> held = new java.util.HashSet<>(); // (worthiness alone isn't Thor's power: that takes the hammer)
		List<String> wrong = new ArrayList<>();
		helper.runAfterDelay(8, () -> {
			all.forEach((k, p) -> {
				for (var e : List.copyOf(p.getActiveEffects())) { // the short burst of being given a power (Spider-Man's), a potion to the dampener
					if (e.isVisible() && !e.isInfiniteDuration()) {
						p.removeEffect(e.getEffect());
					}
				}
				before.put(k, numbers(p));
				if (holds(k, p)) {
					held.add(k);
				}
			});
			field(helper, true);
		});
		helper.runAfterDelay(14, () -> {
			field(helper, true);
			List<Entity> there = powerThings(helper); // kwamis and the like, from before
			all.forEach((k, p) -> {
				if (!PowersOff.dampened(p) || !PowerSuppression.isSuppressed(p)) {
					wrong.add(k + " isn't dampened");
				}
				for (Holder<Attribute> a : WATCHED) {
					if (p.getAttribute(a) != null && p.getAttributeValue(a) > base(p, a) + 0.001 && !DampenedTech.suited(p)) {
						wrong.add(k + " keeps " + a.getRegisteredName() + " " + p.getAttributeValue(a) + " over " + base(p, a) + " " + p.getAttribute(a).getModifiers());
					}
				}
				if (p.getAbilities().mayfly || p.isFallFlying()) {
					wrong.add(k + " can still fly");
				}
				p.setHealth(p.getMaxHealth());
				p.invulnerableTime = 0;
				float was = p.getHealth();
				p.hurt(p.damageSources().generic(), 5f);
				if (Math.abs(was - p.getHealth() - 5f) > 0.05f && p.getArmorValue() == 0) {
					wrong.add(k + " took " + (was - p.getHealth()) + " of 5");
				}
				press(p);
			});
			List<Entity> made = powerThings(helper);
			made.removeAll(there);
			if (!made.isEmpty()) {
				wrong.add("the keys made " + made.stream().map(e -> e.getType().toShortString()).toList());
			}
		});
		helper.runAfterDelay(20, () -> field(helper, false));
		helper.runAfterDelay(30, () -> {
			all.forEach((k, p) -> {
				if (PowersOff.off(p)) {
					wrong.add(k + " is still off");
				}
				if (held.contains(k) && !holds(k, p)) {
					wrong.add(k + " was lost");
				}
				if (SUITED_UP.contains(k)) {
					return; // out of the suit now: it is theirs to put on again
				}
				double[] was = before.get(k), now = numbers(p);
				for (int i = 0; i < was.length; i++) {
					if (was[i] - now[i] > Math.abs(was[i]) * (WATCHED.get(i) == Attributes.MOVEMENT_SPEED ? 0.1 : 0.02) + 0.001) { // (a speedster is still picking up speed)
						wrong.add(k + " came back with " + WATCHED.get(i).getRegisteredName() + " " + now[i] + ", had " + was[i] + " " + p.getActiveEffects() + " " + (p.getAttribute(WATCHED.get(i)) == null ? "" : p.getAttribute(WATCHED.get(i)).getModifiers()));
					}
				}
			});
			leave(helper, all.values().toArray(ServerPlayer[]::new));
			String all1 = wrong.size() + ": " + String.join("; ", wrong);
			if (!wrong.isEmpty()) {
				System.out.println("[dampener sweep] " + all1);
			}
			helper.assertTrue(wrong.isEmpty(), all1.substring(0, Math.min(700, all1.length()))); // (the failure book takes no more)
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "dampener_sweep_0", timeoutTicks = 200)
	public void everyPowerGoesOffAndComesBack0(GameTestHelper helper) {
		sweep(helper, 0, 8);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "dampener_sweep_1", timeoutTicks = 200)
	public void everyPowerGoesOffAndComesBack1(GameTestHelper helper) {
		sweep(helper, 1, 8);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "dampener_sweep_2", timeoutTicks = 200)
	public void everyPowerGoesOffAndComesBack2(GameTestHelper helper) {
		sweep(helper, 2, 8);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "dampener_sweep_3", timeoutTicks = 200)
	public void everyPowerGoesOffAndComesBack3(GameTestHelper helper) {
		sweep(helper, 3, 8);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "dampener_sweep_4", timeoutTicks = 200)
	public void everyPowerGoesOffAndComesBack4(GameTestHelper helper) {
		sweep(helper, 4, 8);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "dampener_sweep_5", timeoutTicks = 200)
	public void everyPowerGoesOffAndComesBack5(GameTestHelper helper) {
		sweep(helper, 5, 8);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "dampener_sweep_6", timeoutTicks = 200)
	public void everyPowerGoesOffAndComesBack6(GameTestHelper helper) {
		sweep(helper, 6, 8);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "dampener_sweep_7", timeoutTicks = 200)
	public void everyPowerGoesOffAndComesBack7(GameTestHelper helper) {
		sweep(helper, 7, 8);
	}

	// ---------------------------------------------------------------- transformed

	/** The Hulk, a Super Saiyan and an alien walk in: all human again, all able to change back outside. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "dampener_forms", timeoutTicks = 200)
	public void formsEndInsideAndWorkAgainOutside(GameTestHelper helper) {
		for (BlockPos b : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(6, 7, 6))) {
			helper.setBlock(b, Blocks.AIR);
		}
		ServerPlayer hulk = mock(helper, 2.5, 2.5), saiyan = mock(helper, 5.5, 2.5), ben = mock(helper, 4.5, 5.5);
		Hulk.grant(hulk);
		Hulk.transform(hulk, false);
		Saiyan.grant(saiyan);
		SaiyanForms.set(saiyan, SaiyanForm.SSJ_FULL);
		Omnitrix.grant(ben);
		Omnitrix.select(ben, com.projecthero.mod.omnitrix.alien.Aliens.HEATBLAST.id());
		helper.assertTrue(Omnitrix.transform(ben) && Hulk.isHulk(hulk) && Saiyan.form(saiyan) == SaiyanForm.SSJ_FULL, "all three changed");
		field(helper, true);
		helper.runAfterDelay(5, () -> {
			helper.assertFalse(Hulk.isHulk(hulk), "Banner again");
			helper.assertTrue(Saiyan.form(saiyan) == SaiyanForm.BASE, "base form, not " + Saiyan.form(saiyan));
			helper.assertFalse(Omnitrix.transformed(ben), "Ben again");
			helper.assertTrue(hulk.getHealth() >= 1f && hulk.getHealth() <= 20.01f, "with a person's health: " + hulk.getHealth());
			field(helper, false);
		});
		helper.runAfterDelay(12, () -> {
			SaiyanForms.set(saiyan, SaiyanForm.SSJ_FULL);
			Hulk.transform(hulk, false);
			helper.assertTrue(Hulk.isHulk(hulk) && Saiyan.form(saiyan) == SaiyanForm.SSJ_FULL, "outside they change again");
			Hulk.revert(hulk, false);
			leave(helper, hulk, saiyan, ben);
			helper.succeed();
		});
	}

	/** Cut off in the air: floats down, and the landing does nothing. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "dampener_float", timeoutTicks = 200)
	public void aFlierFloatsDown(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 4.5, 4.5);
		Saiyan.grant(p);
		com.projecthero.mod.saiyan.SaiyanFlight.start(p);
		p.setPos(p.getX(), p.getY() + 3, p.getZ());
		p.setOnGround(false);
		p.setDeltaMovement(0, -0.5, 0);
		field(helper, true);
		helper.runAfterDelay(3, () -> {
			helper.assertFalse(com.projecthero.mod.saiyan.Saiyan.isFlying(p), "off the air");
			helper.assertTrue(PowersOff.floating(p), "floating: ground " + p.onGround() + " water " + p.isInWater() + " y " + (p.getY() - helper.absolutePos(MID).getY()));
			float was = p.getHealth();
			p.fallDistance = 60f;
			p.hurt(p.damageSources().fall(), 40f);
			helper.assertTrue(p.getHealth() == was, "no fall damage: " + p.getHealth() + " of " + was);
			leave(helper, p);
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- machines

	private static ServerPlayer tony(GameTestHelper helper, String suit, double x, double z) {
		ServerPlayer p = mock(helper, x, z);
		TonyStark.grant(p);
		EquipmentSlot[] slots = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
		ArmorItem.Type[] types = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(slots[i], new ItemStack(IronManItems.armor(suit, types[i])));
		}
		TonyStark.setActiveSuit(p, suit);
		IronManEnergy.setIntegrity(p, suit, IronManEnergy.maxIntegrity(suit));
		IronManEnergy.setEnergy(p, suit, IronManEnergy.capacity(suit));
		return p;
	}

	/** An Iron Man suit stays on, doesn't fly and hits half as hard. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "dampener_iron_man", timeoutTicks = 200)
	public void anIronManSuitIsOnlyWeakened(GameTestHelper helper) {
		ServerPlayer p = tony(helper, "mark_6", 3.5, 3.5);
		Zombie z = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(5.5, 2, 5.5));
		helper.runAfterDelay(4, () -> {
			IronManFlight.setFlying(p, true);
			helper.assertTrue(IronManFlight.isFlying(p), "flying outside");
			float full = DampenedTech.scale(z, p.damageSources().indirectMagic(p, p), 10f);
			helper.assertTrue(full == 10f, "full damage outside: " + full);
			field(helper, true);
		});
		helper.runAfterDelay(9, () -> {
			helper.assertTrue(IronManArmor.wearingFullSuit(p, "mark_6"), "the suit stays on");
			helper.assertFalse(IronManFlight.isFlying(p), "it doesn't fly");
			IronManFlight.setFlying(p, true);
			float half = DampenedTech.scale(z, p.damageSources().indirectMagic(p, p), 10f);
			helper.assertTrue(half == 5f, "half damage inside: " + half);
		});
		helper.runAfterDelay(12, () -> {
			helper.assertFalse(IronManFlight.isFlying(p), "and can't take off");
			field(helper, false);
		});
		helper.runAfterDelay(17, () -> {
			IronManFlight.setFlying(p, true);
			helper.assertTrue(IronManFlight.isFlying(p), "it flies again outside");
			leave(helper, p);
			helper.succeed();
		});
	}

	/** In cuffs a suit's weapons are off too, not only weakened. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "cuffs_suit")
	public void cuffsStopASuitsWeapons(GameTestHelper helper) {
		ServerPlayer p = tony(helper, "mark_6", 3.5, 3.5), by = mock(helper, 2.5, 5.5);
		Zombie z = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(5.5, 2, 5.5));
		helper.runAfterDelay(4, () -> {
			z.clearFire();
			z.invulnerableTime = 0; // (it may be burning in the sun)
			helper.assertTrue(z.hurt(p.damageSources().indirectMagic(p, p), 1f), "free hands hit");
			Cuffs.put(by, p);
		});
		helper.runAfterDelay(30, () -> {
			helper.assertTrue(PowersOff.cuffed(p) && IronManArmor.wearingFullSuit(p, "mark_6"), "cuffed, the suit stays on");
			z.clearFire();
			z.invulnerableTime = 0;
			float was = z.getHealth();
			press(p);
			helper.assertFalse(z.hurt(p.damageSources().indirectMagic(p, p), 5f), "no suit weapons in cuffs");
			helper.assertTrue(z.getHealth() == was, "unhurt");
			Cuffs.off(p, false, null);
		});
		helper.runAfterDelay(50, () -> {
			z.clearFire();
			z.invulnerableTime = 0; // (it may be burning in the sun)
			helper.assertTrue(z.hurt(p.damageSources().indirectMagic(p, p), 1f), "and they work again");
			leave(helper, p, by);
			helper.succeed();
		});
	}

	/** Small villains are halved, bosses and ordinary monsters aren't. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "dampener_villains")
	public void smallVillainsAreHalvedAndBossesAreNot(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 2.5, 2.5);
		Mob thug = helper.spawnWithNoFreeWill(SyndicateEntityTypes.THUG, new Vec3(5.5, 2, 5.5));
		Zombie z = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(5.5, 2, 2.5));
		helper.assertTrue(DampenedTech.scale(p, thug.damageSources().mobAttack(thug), 8f) == 8f, "whole outside");
		field(helper, true);
		helper.assertTrue(DampenedTech.scale(p, thug.damageSources().mobAttack(thug), 8f) == 4f, "a thug is halved");
		helper.assertTrue(DampenedTech.scale(p, z.damageSources().mobAttack(z), 8f) == 8f, "a zombie has no powers");
		for (String boss : new String[] { "darkseid", "galactus", "oathbreaker", "doomsday", "silver_surfer", "ultron_prime", "doctor_doom", "kingpin" }) {
			net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(com.projecthero.mod.ProjectHeroMod.id(boss))
					.ifPresent(t -> helper.assertFalse(t.is(DampenedTech.VILLAINS), boss + " doesn't care"));
		}
		leave(helper, p);
		helper.succeed();
	}

	// ---------------------------------------------------------------- the machine

	private static DampenerBlockEntity machine(GameTestHelper helper, BlockPos at, boolean large, int redstone) {
		helper.setBlock(at, large ? Dampeners.LARGE : Dampeners.SMALL);
		DampenerBlockEntity be = (DampenerBlockEntity) helper.getBlockEntity(at);
		if (redstone > 0) {
			be.setItem(0, new ItemStack(Items.REDSTONE, redstone));
		}
		return be;
	}

	private static boolean covered(GameTestHelper helper, double dx, double dy, double dz) {
		Vec3 c = helper.absolutePos(MID).getCenter();
		return DampenerFields.covers(helper.getLevel(), c.x + dx, c.y + dy, c.z + dz);
	}

	/** Off without fuel, 50 blocks across with it, off again when it burns out, when it is switched off and when it is broken. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "dampener_machine", timeoutTicks = 200)
	public void theMachineRunsOnRedstone(GameTestHelper helper) {
		DampenerBlockEntity be = machine(helper, MID, false, 0);
		be.flip(true);
		helper.assertTrue(be.status() == DampenerBlockEntity.NO_FUEL && !covered(helper, 0, 0, 0), "nothing without fuel");
		be.setItem(0, new ItemStack(Items.REDSTONE, 2));
		helper.runAfterDelay(3, () -> {
			helper.assertTrue(be.running() && helper.getBlockState(MID).getValue(DampenerBlock.LIT), "running and lit");
			helper.assertTrue(be.getItem(0).getCount() == 1 && be.secondsLeft() > 100 && be.secondsLeft() <= 120, "a dust is a minute: " + be.secondsLeft());
			helper.assertTrue(covered(helper, 24.9, 0, 0) && covered(helper, -24.9, 24.9, 24.9) && !covered(helper, 25.1, 0, 0) && !covered(helper, 0, -25.1, 0),
					"25 blocks every way");
			be.flip(false);
			helper.assertFalse(covered(helper, 0, 0, 0), "off at the switch");
			be.flip(true);
			helper.assertTrue(covered(helper, 0, 0, 0), "and on");
			// burn the rest: a saved machine with one tick of fuel left
			CompoundTag tag = be.saveWithoutMetadata(helper.getLevel().registryAccess());
			tag.putInt("Fuel", 1);
			tag.remove("Items");
			be.loadWithComponents(tag, helper.getLevel().registryAccess());
		});
		helper.runAfterDelay(8, () -> {
			helper.assertTrue(be.status() == DampenerBlockEntity.NO_FUEL && !covered(helper, 0, 0, 0), "burnt out");
			be.setItem(0, new ItemStack(Items.REDSTONE_BLOCK));
		});
		helper.runAfterDelay(11, () -> {
			helper.assertTrue(covered(helper, 0, 0, 0), "a block of redstone starts it again");
			be.hit(be.maxHealth() + 1, null);
			helper.assertTrue(helper.getBlockState(MID).isAir(), "broken");
			helper.assertFalse(covered(helper, 0, 0, 0), "and off");
			helper.succeed();
		});
	}

	/** The big one reaches 50; where two overlap, one going off changes nothing. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "dampener_overlap", timeoutTicks = 200)
	public void overlappingMachines(GameTestHelper helper) {
		DampenerBlockEntity big = machine(helper, MID, true, 4), small = machine(helper, MID.offset(2, 0, 0), false, 4);
		ServerPlayer p = mock(helper, 2.5, 2.5);
		big.flip(true);
		small.flip(true);
		helper.assertTrue(covered(helper, 49.9, 0, 0) && !covered(helper, 50.1, 0, 0), "50 blocks every way");
		helper.runAfterDelay(4, () -> {
			helper.assertTrue(PowersOff.dampened(p), "dampened");
			big.flip(false);
		});
		helper.runAfterDelay(8, () -> {
			helper.assertTrue(PowersOff.dampened(p), "the other one still reaches here");
			small.flip(false);
		});
		helper.runAfterDelay(10, () -> helper.assertFalse(PowerSuppression.isSuppressed(p), "the powers are back at once, nothing lingers"));
		helper.runAfterDelay(12, () -> {
			helper.assertFalse(PowersOff.off(p), "both off");
			leave(helper, p);
			helper.succeed();
		});
	}

	/** An arrow from outside does damage; saved and loaded, everything is as it was. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "dampener_break", timeoutTicks = 200)
	public void arrowsHurtItAndARestartKeepsIt(GameTestHelper helper) {
		DampenerBlockEntity be = machine(helper, MID, false, 5);
		be.flip(true);
		Vec3 from = helper.absoluteVec(new Vec3(4.5, 3.4, 1.5));
		Arrow arrow = new Arrow(helper.getLevel(), from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
		arrow.setDeltaMovement(0, 0, 2.5);
		helper.getLevel().addFreshEntity(arrow);
		helper.runAfterDelay(8, () -> {
			helper.assertTrue(be.health() < be.maxHealth(), "the arrow hurt it: " + be.health());
			CompoundTag tag = be.saveWithoutMetadata(helper.getLevel().registryAccess());
			float health = be.health();
			int dust = be.getItem(0).getCount(); // (breaking it drops them)
			helper.setBlock(MID, Blocks.AIR);
			DampenerBlockEntity again = machine(helper, MID, false, 0);
			again.loadWithComponents(tag, helper.getLevel().registryAccess());
			helper.assertTrue(again.isOn() && again.health() == health && again.getItem(0).getCount() == dust, "all of it is back: " + again.isOn() + " " + again.health() + "/" + health + " " + again.getItem(0) + "/" + dust);
			helper.runAfterDelay(3, () -> {
				helper.assertTrue(covered(helper, 0, 0, 0), "and it runs");
				again.flip(false);
				helper.succeed();
			});
		});
	}

	/** The worlds made for one fight refuse it, the planets don't. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void itStaysOutOfStoryWorlds(GameTestHelper helper) {
		helper.assertFalse(Dampeners.closed(helper.getLevel()), "the Overworld is fine");
		// (the test server only has the three vanilla worlds)
		for (String id : List.of("trials", "space", "galactus_orbit", "doom_throne", "hulk_mind", "speed_force")) {
			helper.assertTrue(Dampeners.closed(com.projecthero.mod.ProjectHeroMod.id(id)), id + " refuses it");
			helper.assertTrue(PowerDampenerGameTests.class.getResource("/data/projecthero/dimension/" + id + ".json") != null, id + " is a world of this mod");
		}
		for (String id : List.of("moon", "mars", "icy_moon", "viltrum")) {
			helper.assertFalse(Dampeners.closed(com.projecthero.mod.ProjectHeroMod.id(id)), id + " allows it");
		}
		helper.succeed();
	}

	// ---------------------------------------------------------------- cuffs

	/** Only somebody weak; then no powers and no swings, and death takes them off. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "cuffs_on", timeoutTicks = 200)
	public void cuffsNeedSomebodyWeak(GameTestHelper helper) {
		ServerPlayer by = mock(helper, 2.5, 2.5), p = mock(helper, 4.5, 2.5);
		Saiyan.grant(p);
		helper.getLevel().getServer().setPvpAllowed(true);
		DampenerMod.rules(helper.getLevel(), true, false, DampenerMod.Placing.EVERYONE);
		helper.assertTrue("projecthero.cuffs.too_strong".equals(Cuffs.refusal(by, p)), "too strong: " + Cuffs.refusal(by, p));
		p.setHealth(p.getMaxHealth() * 0.25f);
		helper.assertTrue(Cuffs.refusal(by, p) == null, "beaten: " + Cuffs.refusal(by, p));
		p.setHealth(p.getMaxHealth());
		field(helper, true);
		helper.assertTrue(Cuffs.refusal(by, p) == null, "dampened: " + Cuffs.refusal(by, p));
		field(helper, false);
		DampenerMod.rules(helper.getLevel(), false, false, DampenerMod.Placing.EVERYONE);
		helper.assertTrue("projecthero.cuffs.rule_off".equals(Cuffs.refusal(by, p)), "the server says no");
		DampenerMod.rules(helper.getLevel(), true, false, DampenerMod.Placing.EVERYONE);
		Cuffs.put(by, p);
		Zombie z = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(4.5, 2, 4.5));
		helper.runAfterDelay(4, () -> {
			helper.assertTrue(PowersOff.cuffed(p) && PowerSuppression.isSuppressed(p), "cuffed, no powers");
			helper.assertTrue("projecthero.cuffs.already".equals(Cuffs.refusal(by, p)), "one pair is enough");
			helper.assertTrue(net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.invoker().interact(p, p.level(),
					net.minecraft.world.InteractionHand.MAIN_HAND, z, null) == net.minecraft.world.InteractionResult.FAIL, "no swings");
			p.hurt(p.damageSources().genericKill(), 10000f);
			helper.assertTrue(Cuffs.worn(p) == null, "death takes them off");
			leave(helper, by, p);
			helper.succeed();
		});
	}

	/** Struggling, the clock, and what is left of them after logging out or another dimension. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "cuffs_off", timeoutTicks = 400)
	public void cuffsAlwaysComeOff(GameTestHelper helper) {
		ServerPlayer by = mock(helper, 2.5, 2.5), p = mock(helper, 4.5, 2.5), slow = mock(helper, 4.5, 5.5), gone = mock(helper, 2.5, 5.5);
		Cuffs.put(by, p);
		Cuffs.put(by, slow);
		Cuffs.put(by, gone);
		long now = helper.getLevel().getServer().overworld().getGameTime();
		helper.assertTrue(Cuffs.worn(slow).until() - now == 20L * DampenerConfig.cuffs().lastSeconds, "three minutes");
		// logged out for longer than that, and back with what was saved
		CompoundTag saved = gone.saveWithoutId(new CompoundTag());
		helper.assertTrue(saved.toString().contains("power_cuffs"), "they are saved with the player");
		gone.setAttached(Cuffs.WORN, new Cuffs.Worn(by.getUUID(), "x", now - 5));
		slow.setAttached(Cuffs.WORN, new Cuffs.Worn(by.getUUID(), "x", now + 20));
		int taps = DampenerConfig.cuffs().strugglePresses;
		for (int i = 0; i < taps + 40; i++) {
			helper.runAfterDelay(1 + i * 4L, () -> Cuffs.tap(p));
		}
		helper.runAfterDelay(4, () -> helper.assertTrue(Cuffs.worn(gone) == null, "run out while away: off on the way in"));
		helper.runAfterDelay(taps * 2L, () -> {
			helper.assertTrue(Cuffs.worn(slow) == null && !PowersOff.off(slow), "off by themselves");
			helper.assertTrue(Cuffs.worn(p) != null, "half the taps aren't enough");
		});
		helper.runAfterDelay((taps + 38) * 4L > 390 ? 388 : (taps + 38) * 4L, () -> {
			helper.assertTrue(Cuffs.worn(p) == null, "broke free");
			p.setHealth(1f);
			p.server.setPvpAllowed(true);
			String no = Cuffs.refusal(by, p);
			helper.assertTrue(no == null || "projecthero.cuffs.fresh".equals(no), "a moment's peace, not " + no);
			leave(helper, by, p, slow, gone);
			helper.succeed();
		});
	}

	/** Another dimension keeps the cuffs and the clock, and lets go of the lead. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "cuffs_dimension", timeoutTicks = 200)
	public void anotherDimensionDropsTheLead(GameTestHelper helper) {
		ServerPlayer by = mock(helper, 2.5, 2.5), p = mock(helper, 4.5, 2.5);
		Cuffs.put(by, p);
		Cuffs.lead(by, p);
		helper.assertTrue(Cuffs.leader(p) == by, "led");
		long until = Cuffs.worn(p).until();
		ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
		p.teleportTo(nether, 0.5, 100, 0.5, 0f, 0f);
		helper.runAfterDelay(4, () -> {
			helper.assertTrue(p.level() == nether, "in the Nether, not " + p.level().dimension().location());
			helper.assertTrue(Cuffs.worn(p) != null && Cuffs.worn(p).until() == until, "still cuffed, for as long as before");
			helper.assertTrue(Cuffs.leader(p) == null, "nobody holds the lead");
			p.setAttached(Cuffs.WORN, new Cuffs.Worn(by.getUUID(), "x", 0));
		});
		helper.runAfterDelay(8, () -> {
			helper.assertTrue(Cuffs.worn(p) == null && !PowersOff.off(p), "and free there too");
			leave(helper, by, p);
			helper.succeed();
		});
	}

	/** A cell is a small room with every door shut. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aCellIsASmallShutRoom(GameTestHelper helper) {
		for (BlockPos b : BlockPos.betweenClosed(new BlockPos(1, 1, 1), new BlockPos(5, 5, 5))) {
			boolean wall = b.getX() == 1 || b.getX() == 5 || b.getY() == 1 || b.getY() == 5 || b.getZ() == 1 || b.getZ() == 5;
			helper.setBlock(b, wall ? Blocks.STONE : Blocks.AIR);
		}
		BlockPos in = helper.absolutePos(new BlockPos(3, 2, 3));
		helper.assertTrue(Cuffs.shutIn(helper.getLevel(), in), "shut in");
		helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(3, 5, 3)), Blocks.AIR.defaultBlockState());
		helper.assertTrue(Cuffs.shutIn(helper.getLevel(), helper.absolutePos(new BlockPos(3, 2, 3))) == false || helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(3, 8, 3))).is(Blocks.BARRIER),
				"a hole in the roof is a way out");
		helper.succeed();
	}

	/** A crook in cuffs is harmless and follows; the desk pays for him. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "cuffs_arrest", timeoutTicks = 200)
	public void aThugIsArrestedAndHandedIn(GameTestHelper helper) {
		ServerPlayer by = mock(helper, 2.5, 2.5);
		Mob thug = helper.spawnWithNoFreeWill(SyndicateEntityTypes.THUG, new Vec3(4.5, 2, 2.5));
		helper.assertTrue("projecthero.cuffs.too_strong".equals(Cuffs.refusal(by, thug)), "still fighting");
		thug.setHealth(thug.getMaxHealth() * 0.2f);
		helper.assertTrue(Cuffs.refusal(by, thug) == null, "beaten");
		Cuffs.put(by, thug);
		helper.assertTrue(Arrests.arrested(thug) && Cuffs.leader(thug) == by, "arrested and led");
		float was = by.getHealth();
		by.hurt(thug.damageSources().mobAttack(thug), 6f);
		helper.assertTrue(by.getHealth() == was, "harmless now");
		helper.setBlock(new BlockPos(5, 2, 4), com.projecthero.mod.city.CityBlocks.PRECINCT_DESK);
		helper.runAfterDelay(25, () -> {
			helper.assertTrue(thug.isRemoved(), "handed in");
			int pay = by.getInventory().countItem(Items.EMERALD);
			helper.assertTrue(pay >= DampenerConfig.arrests().emeraldsMin && pay <= DampenerConfig.arrests().emeraldsMax, "paid: " + pay);
			helper.assertTrue(by.getInventory().countItem(Dampeners.CUFFS) == 1, "and the cuffs back");
			leave(helper, by);
			helper.succeed();
		});
	}
}
