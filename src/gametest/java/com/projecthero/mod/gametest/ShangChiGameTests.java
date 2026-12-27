package com.projecthero.mod.gametest;

import java.util.function.Consumer;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.HeroNames;
import com.projecthero.mod.hero.PowerSuppression;
import com.projecthero.mod.shangchi.RingColour;
import com.projecthero.mod.shangchi.RingConstructs;
import com.projecthero.mod.shangchi.ShangAbilityManager;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.dojo.BalanceLesson;
import com.projecthero.mod.shangchi.dojo.DojoBuilder;
import com.projecthero.mod.shangchi.dojo.DojoPiece;
import com.projecthero.mod.shangchi.dojo.FocusLesson;
import com.projecthero.mod.shangchi.dojo.Lesson;
import com.projecthero.mod.shangchi.dojo.MartialArtist;
import com.projecthero.mod.shangchi.dojo.TrainingPostBlock;
import com.projecthero.mod.shangchi.item.ShangOutfitItem;
import com.projecthero.mod.shangchi.item.TenRingsItem;
import com.projecthero.mod.shangchi.rings.Ring;
import com.projecthero.mod.shangchi.rings.RingHome;
import com.projecthero.mod.shangchi.rings.RingPaths;
import com.projecthero.mod.shangchi.rings.RingShape;
import com.projecthero.mod.shangchi.rings.Rings;
import com.projecthero.mod.shangchi.rings.RingsState;
import com.projecthero.mod.shangchi.temple.MasterTrial;
import com.projecthero.mod.shangchi.temple.RingTempleBuilder;
import com.projecthero.mod.shangchi.temple.RingTemplePiece;
import com.projecthero.mod.shangchi.temple.RingTempleWorldgen;
import com.projecthero.mod.shangchi.temple.MasterArena;
import com.projecthero.mod.shangchi.temple.MasterScenes;
import com.projecthero.mod.shangchi.temple.TempleMaster;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Shang-Chi (docs/SHANG_CHI_DESIGN.md): ten rings, always, and the temple's trial that never costs anybody anything. */
public class ShangChiGameTests implements FabricGameTest {
	/** A survival player (vanilla's own mock always answers isCreative() true, and the master turns creative players away). */
	private static ServerPlayer mock(GameTestHelper helper, double x, double z) {
		var level = helper.getLevel();
		var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "ring-tester"), false);
		ServerPlayer p = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation()) {
			@Override
			public boolean isSpectator() {
				return false;
			}

			@Override
			public boolean isCreative() {
				return false;
			}
		};
		var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
		new io.netty.channel.embedded.EmbeddedChannel(connection);
		level.getServer().getPlayerList().placeNewPlayer(connection, p, cookie);
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(x, 2.0, z));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.setOnGround(true);
		p.getAbilities().invulnerable = false;
		try { // a fresh mock player is spawn-protected
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	private static ServerPlayer shang(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 4.5, 2.5);
		helper.assertTrue(ShangChi.grant(p), "the grant works");
		helper.assertTrue(ShangChi.giveRings(p), "and the rings");
		return p;
	}

	/** The martial artist's pupil: the power, no rings. */
	private static ServerPlayer pupil(GameTestHelper helper, double x, double z) {
		ServerPlayer p = mock(helper, x, z);
		helper.assertTrue(ShangChi.grant(p) && !ShangChi.hasRings(p), "the kung fu alone");
		return p;
	}

	private static Zombie zombie(GameTestHelper helper, double x, double z) {
		Zombie zb = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(x, 2.0, z));
		zb.getAttribute(Attributes.MAX_HEALTH).setBaseValue(140);
		zb.setHealth(140f);
		return zb;
	}

	private static void done(GameTestHelper helper, ServerPlayer p) {
		ShangChi.revoke(p);
		p.discard();
		helper.succeed();
	}

	/** Ten, each somewhere, and none in a shape that isn't there. */
	private static void ten(GameTestHelper helper, ServerPlayer p, String when) {
		RingsState s = Rings.peek(p);
		helper.assertTrue(RingsState.COUNT == 10, "ten rings");
		for (int i = 0; i < RingsState.COUNT; i++) {
			Ring r = s.ring(i);
			helper.assertTrue(r != null, "ring " + i + " is somewhere " + when);
			helper.assertTrue(r.mode() != Ring.SHAPE || s.shape(r.shape()) != null, "ring " + i + " belongs to a construct that is there " + when);
		}
		helper.assertTrue(Rings.onArms(p) >= 0 && Rings.onArms(p) <= 10, "no more than ten on his arms " + when);
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theTenRingsMakeHimShangChi(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 4.5, 4.5);
		com.projecthero.mod.adamwarlock.AdamWarlock.grant(p);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TenRingsItem.TEN_RINGS));
		TenRingsItem.TEN_RINGS.use(helper.getLevel(), p, InteractionHand.MAIN_HAND);
		helper.assertFalse(ShangChi.hasPower(p), "the rings don't answer somebody without the kung fu");
		helper.assertTrue(p.getMainHandItem().is(TenRingsItem.TEN_RINGS), "and are not used up");
		ShangChi.grant(p);
		helper.assertFalse(com.projecthero.mod.adamwarlock.AdamWarlock.hasPower(p), "the kung fu takes the Primary's place");
		helper.assertFalse(ShangChi.hasRings(p), "without rings");
		TenRingsItem.TEN_RINGS.use(helper.getLevel(), p, InteractionHand.MAIN_HAND);
		helper.assertTrue(ShangChi.hasRings(p) && p.getMainHandItem().isEmpty(), "now they are on his arms");
		helper.assertTrue(Rings.onArms(p) == 10, "ten on his arms: " + Rings.onArms(p));
		dress(p);
		helper.assertTrue(HeroNames.heroName(p) != null, "Shang-Chi on the name tag");
		done(helper, p);
	}

	private static void dress(ServerPlayer p) {
		p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ShangOutfitItem.HEADBAND));
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ShangOutfitItem.JACKET));
		p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ShangOutfitItem.TROUSERS));
		p.setItemSlot(EquipmentSlot.FEET, new ItemStack(ShangOutfitItem.SHOES));
	}

	private static float hurtBy(ServerPlayer p, float amount) {
		p.setHealth(p.getMaxHealth());
		p.invulnerableTime = 0;
		float was = p.getHealth();
		p.hurt(p.damageSources().generic(), amount);
		return was - p.getHealth();
	}

	private static net.minecraft.world.effect.MobEffectInstance resist(ServerPlayer p) {
		return p.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE);
	}

	/** One tick of him, then: {@code taken} of a hit of 10, and our Resistance I or none. */
	private static void takes(GameTestHelper helper, ServerPlayer p, float taken, boolean resistance, String when) {
		ShangChi.tick(p);
		float got = hurtBy(p, 10);
		helper.assertTrue(Math.abs(got - taken) < 0.01f, when + ": " + taken + " of 10, took " + got);
		helper.assertTrue((resist(p) != null) == resistance && (resist(p) == null || resist(p).getAmplifier() == 0), when + ": " + resist(p));
	}

	/** User: Resistance I and nothing else without the rings; 30% less instead of it from the moment they are his. Never both. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void resistanceFirstThenThirtyPercentWithTheRings(GameTestHelper helper) {
		var effect = net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE;
		ServerPlayer p = pupil(helper, 4.5, 4.5);
		takes(helper, p, 8f, true, "no rings");
		dress(p);
		helper.assertTrue(ShangChi.damageTaken(p) == 1f, "the outfit takes nothing off");
		takes(helper, p, 8f, true, "no rings, in the robe");
		ShangChi.giveRings(p);
		helper.assertTrue(resist(p) == null, "ours is off the moment he has them: " + resist(p));
		takes(helper, p, 7f, false, "with the rings");
		ShangChi.toggle(p);
		helper.assertTrue(!ShangChi.ringed(p) && ShangChi.hasRings(p), "off with H, still his");
		takes(helper, p, 7f, false, "rings put away");
		ShangChi.toggle(p);
		ShangChi.seal(p, true);
		takes(helper, p, 7f, false, "the master holds them still");
		ShangChi.seal(p, false);
		// death and a new world: the effects are gone, the state stays
		p.removeAllEffects();
		ShangChi.clearTransient(p);
		ShangChi.reconcile(p);
		takes(helper, p, 7f, false, "after dying with the rings");
		// an older save of someone with the rings: our Resistance is still on him when he logs in
		p.addEffect(new net.minecraft.world.effect.MobEffectInstance(effect, 290, 0, true, false, true));
		ShangChi.onPlayerJoin(p);
		takes(helper, p, 7f, false, "logged in from an older save");
		// somebody else's Resistance stays, on top of the rings
		p.addEffect(new net.minecraft.world.effect.MobEffectInstance(effect, 200, 0));
		takes(helper, p, 5.6f, true, "a potion");
		p.removeEffect(effect);
		p.addEffect(new net.minecraft.world.effect.MobEffectInstance(effect, 200, 0, true, true));
		takes(helper, p, 5.6f, true, "a beacon");
		p.removeEffect(effect);
		// taken away by the command, and given again: from the start
		ShangChi.revoke(p);
		helper.assertTrue(resist(p) == null && Math.abs(hurtBy(p, 10) - 10f) < 0.01f, "nothing without the power");
		ShangChi.grant(p);
		takes(helper, p, 8f, true, "the kung fu again");
		p.removeAllEffects();
		ShangChi.onPlayerJoin(p);
		takes(helper, p, 8f, true, "logged in without rings");
		p.addEffect(new net.minecraft.world.effect.MobEffectInstance(effect, 2000, 0));
		ShangChi.giveRings(p);
		helper.assertTrue(resist(p) != null && !resist(p).isAmbient(), "a potion he drank before stays when he gets them");
		p.removeEffect(effect);
		ShangChi.revoke(p);
		ShangChi.grant(p);
		ShangChi.tick(p);
		ShangChi.revoke(p);
		helper.assertTrue(resist(p) == null, "ours goes with the power");
		done(helper, p);
	}

	/** A Super Soldier's body; the rings and the outfit add no health or armour of their own. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aSuperSoldiersBodyWithOrWithoutTheRings(GameTestHelper helper) {
		ServerPlayer p = pupil(helper, 2.5, 2.5), soldier = mock(helper, 6.5, 6.5);
		helper.assertTrue(com.projecthero.mod.supersoldier.SuperSoldier.grant(soldier), "a Super Soldier");
		float life = p.getMaxHealth();
		helper.assertTrue(life == soldier.getMaxHealth(), "the same health: " + life + " / " + soldier.getMaxHealth());
		double armour = p.getAttributeValue(Attributes.ARMOR), tough = p.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
		ShangChi.giveRings(p);
		helper.assertTrue(p.getMaxHealth() == life && p.getAttributeValue(Attributes.ARMOR) == armour && p.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == tough, "no health or armour from them");
		dress(p);
		helper.assertTrue(ShangChi.damageTaken(p) == com.projecthero.mod.shangchi.ShangTable.RINGS_TAKEN, "the outfit takes nothing more off");
		helper.assertTrue(ShangOutfitItem.ringDamage(p) == 1.15f && ShangOutfitItem.ringReturn(p) == 1.30f, "all four: harder rings, faster home");
		p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ShangOutfitItem.FILM_TROUSERS));
		helper.assertTrue(ShangOutfitItem.ringDamage(p) == 1f && ShangOutfitItem.ringReturn(p) == 1f, "a film piece among them: nothing extra");
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ShangOutfitItem.FILM_TOP));
		helper.assertTrue(ShangOutfitItem.dressed(p) && !ShangOutfitItem.fullSet(p), "the film suit is an outfit too, without the bonus");
		soldier.discard();
		done(helper, p);
	}

	/** Netherite's numbers, diamond's for the film suit, and only for him. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void onlyHeWearsTheOutfit(GameTestHelper helper) {
		ItemStack[] netherite = { new ItemStack(net.minecraft.world.item.Items.NETHERITE_HELMET), new ItemStack(net.minecraft.world.item.Items.NETHERITE_CHESTPLATE),
				new ItemStack(net.minecraft.world.item.Items.NETHERITE_LEGGINGS), new ItemStack(net.minecraft.world.item.Items.NETHERITE_BOOTS),
				new ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE), new ItemStack(net.minecraft.world.item.Items.DIAMOND_LEGGINGS) };
		ShangOutfitItem[] his = { ShangOutfitItem.HEADBAND, ShangOutfitItem.JACKET, ShangOutfitItem.TROUSERS, ShangOutfitItem.SHOES,
				ShangOutfitItem.FILM_TOP, ShangOutfitItem.FILM_TROUSERS };
		for (int i = 0; i < his.length; i++) {
			var like = (net.minecraft.world.item.ArmorItem) netherite[i].getItem();
			helper.assertTrue(his[i].getDefense() == like.getDefense() && his[i].getToughness() == like.getToughness(), "like the real thing: " + his[i]);
			helper.assertTrue(new ItemStack(his[i]).getMaxDamage() == netherite[i].getMaxDamage(), "lasts as long: " + his[i]);
			var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(his[i]);
			var recipe = helper.getLevel().getRecipeManager().byKey(id);
			helper.assertTrue(recipe.isPresent() && recipe.get().value().getResultItem(helper.getLevel().registryAccess()).is(his[i]), "can be crafted: " + id);
		}
		ServerPlayer p = mock(helper, 4.5, 4.5);
		dress(p);
		ShangOutfitItem.enforce(p);
		helper.assertFalse(ShangOutfitItem.anyWorn(p), "it comes off somebody else");
		int kept = 0;
		for (ShangOutfitItem o : his) {
			kept += p.getInventory().countItem(o);
		}
		helper.assertTrue(kept == 4, "and nothing is lost: " + kept);
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ShangOutfitItem.FILM_TOP));
		ShangOutfitItem.enforce(p);
		helper.assertFalse(ShangOutfitItem.anyWorn(p), "nor the film suit");
		done(helper, p);
	}

	/** From before the rings had to be won: he keeps them. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void anOldSaveKeepsTheRings(GameTestHelper helper) {
		ServerPlayer p = pupil(helper, 4.5, 4.5);
		net.minecraft.nbt.CompoundTag t = ShangChi.state(p).toTag();
		helper.assertFalse(com.projecthero.mod.shangchi.data.ShangState.fromTag(t).rings, "a new pupil has none");
		t.remove("rings");
		helper.assertTrue(com.projecthero.mod.shangchi.data.ShangState.fromTag(t).rings, "an old Shang-Chi has his");
		done(helper, p);
	}

	/** Without rings every key does something, and no ring is ever out. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 400)
	public void theBareHandsHaveAMoveOnEveryKey(GameTestHelper helper) {
		ServerPlayer p = pupil(helper, 4.5, 2.5);
		AbilitySlot[] keys = { AbilitySlot.SLOT_1, AbilitySlot.SLOT_2, AbilitySlot.SLOT_3, AbilitySlot.SLOT_4, AbilitySlot.SLOT_6 };
		Zombie z = zombie(helper, 4.5, 4.5);
		for (int i = 0; i < keys.length * 2; i++) {
			AbilitySlot k = keys[i / 2];
			boolean shift = i % 2 == 1;
			helper.runAfterDelay(2 + 36L * i, () -> {
				ShangChi.clearTransient(p);
				ShangChi.clearCooldowns(p);
				Vec3 at = helper.absoluteVec(new Vec3(4.5, 2, 2.5)), zat = helper.absoluteVec(new Vec3(4.5, 2, 4.5));
				p.moveTo(at.x, at.y, at.z, 0, 0);
				z.moveTo(zat.x, zat.y, zat.z);
				z.setHealth(140);
				p.setOnGround(true);
				p.setShiftKeyDown(shift);
				ShangAbilityManager.handle(p, k, true);
			});
			helper.runAfterDelay(4 + 36L * i, () -> {
				helper.assertTrue(ShangChi.state(p).anim != com.projecthero.mod.shangchi.ShangAnim.NONE || ShangChi.charging(p), (shift ? "Shift+" : "") + k + " does something");
				helper.assertTrue(Rings.onArms(p) == 10, "no ring out");
				ShangAbilityManager.handle(p, k, false);
				p.setShiftKeyDown(false);
			});
		}
		helper.runAfterDelay(2 + 36L * keys.length * 2, () -> done(helper, p));
	}

	/** N: the ring colour is his own: kept in the save, through death and through losing the power; orange until he picks one. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theRingColourIsKept(GameTestHelper helper) {
		ServerPlayer p = shang(helper);
		helper.assertTrue(java.util.Arrays.stream(RingColour.COLOURS).anyMatch(c -> c == RingColour.of(p)), "one of the colours to begin with: " + Integer.toHexString(RingColour.of(p)));
		RingColour.pick(p, RingColour.BLUE);
		helper.assertTrue(RingColour.of(p) == RingColour.BLUE, "blue now: " + Integer.toHexString(RingColour.of(p)));
		helper.assertTrue(com.projecthero.mod.shangchi.data.ShangState.fromTag(ShangChi.state(p).toTag()).ringColour == RingColour.BLUE, "saved");
		net.minecraft.nbt.CompoundTag old = ShangChi.state(p).toTag();
		old.remove("ring_colour");
		helper.assertTrue(com.projecthero.mod.shangchi.data.ShangState.fromTag(old).ringColour == RingColour.ORANGE, "an older save has the film's orange");
		ShangChi.clearTransient(p);
		helper.assertTrue(RingColour.of(p) == RingColour.BLUE, "kept through death");
		ShangChi.revoke(p);
		helper.assertTrue(ShangChi.grant(p) && RingColour.of(p) == RingColour.BLUE, "kept when the power is lost and found again");
		RingColour.pick(p, 0x000000);
		float[] dark = RingColour.hsv(RingColour.of(p));
		helper.assertTrue(dark[2] > 0.3f, "never too dark to see: " + dark[2]);
		done(helper, p);
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
	public void thrownRingsAllComeBack(GameTestHelper helper) {
		ServerPlayer p = shang(helper);
		Zombie z = zombie(helper, 4.5, 6.5);
		ShangAbilityManager.handle(p, AbilitySlot.SLOT_2, true);
		ShangAbilityManager.handle(p, AbilitySlot.SLOT_2, false);
		boolean[] left = { false };
		helper.onEachTick(() -> {
			ten(helper, p, "in flight");
			left[0] |= Rings.onArms(p) < 10;
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(left[0], "they left his arms");
			helper.assertTrue(Rings.onArms(p) == 10, "all ten home: " + Rings.onArms(p));
			helper.assertTrue(z.getHealth() < 140f, "and hit on the way");
			ShangChi.revoke(p);
			p.discard();
		});
	}

	/** Every construct of the wheel, put away and changed for the next: ten rings throughout. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 400)
	public void everyConstructUsesTheSameTenRings(GameTestHelper helper) {
		ServerPlayer p = shang(helper);
		p.setYRot(0);
		zombie(helper, 4.5, 6.0);
		for (int k = 0; k < RingConstructs.COUNT; k++) {
			int what = k;
			helper.runAfterDelay(4 + 14L * k, () -> {
				ShangChi.clearCooldowns(p);
				RingConstructs.pick(p, what);
				ten(helper, p, "picking " + RingConstructs.IDS[what]);
			});
			helper.runAfterDelay(12 + 14L * k, () -> ten(helper, p, "with " + RingConstructs.IDS[what]));
		}
		helper.runAfterDelay(8 + 14L * RingConstructs.COUNT, () -> Rings.recall(p, 1));
		helper.runAfterDelay(20 + 14L * RingConstructs.COUNT, () -> helper.succeedWhen(() -> {
			helper.assertTrue(Rings.onArms(p) == 10, "all ten home: " + Rings.onArms(p));
			ShangChi.revoke(p);
			p.discard();
		}));
	}

	/** With the rings: tapped, with Shift, held, and both, every key does its own thing, and it is still ten rings. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void everyRingKeyTappedAndHeld(GameTestHelper helper) {
		ServerPlayer p = shang(helper);
		Zombie[] foe = { zombie(helper, 4.5, 6.0) };
		AbilitySlot[] keys = { AbilitySlot.SLOT_1, AbilitySlot.SLOT_2, AbilitySlot.SLOT_4, AbilitySlot.SLOT_6 };
		int n = 0;
		for (AbilitySlot k : keys) {
			for (int how = 0; how < 4; how++) {
				String id = ShangAbilityManager.idsOf(k, true)[how];
				if (id.isEmpty() || id.equals(ShangAbilityManager.DRAGON)) {
					continue;
				}
				boolean shift = how % 2 == 1, hold = how > 1;
				long t = 4 + 44L * n++;
				helper.runAfterDelay(t, () -> {
					ShangChi.clearTransient(p);
					ShangChi.clearCooldowns(p);
					// on the ground both: the zombie falls and a mock player doesn't, and then he looks over its head
					Vec3 at = helper.absoluteVec(new Vec3(4.5, 0, 3.0)), zat = helper.absoluteVec(new Vec3(4.5, 0, 6.0));
					p.moveTo(at.x, at.y, at.z, 0, 0);
					if (!foe[0].isAlive()) { // (the beams are strong)
						foe[0] = zombie(helper, 4.5, 6.0);
					}
					foe[0].setDeltaMovement(Vec3.ZERO);
					foe[0].moveTo(zat.x, zat.y, zat.z);
					foe[0].setHealth(140);
					p.setOnGround(true);
					p.setShiftKeyDown(shift);
					ShangAbilityManager.handle(p, k, true);
				});
				helper.runAfterDelay(t + 2, () -> {
					if (!hold) {
						ShangAbilityManager.handle(p, k, false);
						p.setShiftKeyDown(false);
						helper.assertTrue(ShangChi.state(p).anim != com.projecthero.mod.shangchi.ShangAnim.NONE, id + " does something");
					}
				});
				helper.runAfterDelay(t + 14, () -> {
					ten(helper, p, "during " + id);
					if (hold) {
						helper.assertTrue(ShangChi.state(p).anim != com.projecthero.mod.shangchi.ShangAnim.NONE || ShangChi.charging(p), id + " held does something (the zombie: " + foe[0].isAlive() + " at " + foe[0].position().subtract(p.position()) + ", looking " + p.getLookAngle() + ")");
						helper.assertTrue(Rings.onArms(p) < 10, id + " uses the rings");
						ShangAbilityManager.handle(p, k, false);
						p.setShiftKeyDown(false);
					}
				});
			}
		}
		helper.runAfterDelay(8 + 44L * n, () -> done(helper, p));
	}

	/** The user's rule: whatever a move asks for, no ring is wider than one block. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void noRingIsEverWiderThanABlock(GameTestHelper helper) {
		for (float r = 0; r < 6; r += 0.01f) {
			float w = com.projecthero.mod.shangchi.rings.RingPaths.width(com.projecthero.mod.shangchi.rings.RingPaths.fit(r));
			helper.assertTrue(w <= com.projecthero.mod.shangchi.rings.RingPaths.WIDEST, "asked for " + r + ": " + w + " wide");
		}
		helper.succeed();
	}

	/** H: off his arms and his own hands again; on: all ten back. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
	public void theRingsComeOffAndOn(GameTestHelper helper) {
		ServerPlayer p = shang(helper);
		helper.assertTrue(ShangChi.toggle(p) && !ShangChi.ringed(p) && ShangChi.hasRings(p), "off, but still his");
		helper.runAfterDelay(30, () -> {
			helper.assertTrue(Rings.onArms(p) == 0, "none on his arms: " + Rings.onArms(p));
			ShangAbilityManager.handle(p, AbilitySlot.SLOT_2, true);
			ShangAbilityManager.handle(p, AbilitySlot.SLOT_2, false);
			helper.assertTrue(ShangChi.state(p).anim == com.projecthero.mod.shangchi.ShangAnim.CRESCENT, "his own kick, not the rings' throw");
			helper.assertTrue(ShangChi.toggle(p) && ShangChi.ringed(p), "on again");
			helper.succeedWhen(() -> {
				helper.assertTrue(Rings.onArms(p) == 10, "all ten home: " + Rings.onArms(p));
				ShangChi.revoke(p);
				p.discard();
			});
		});
	}

	/** The heap is kept in the save, is seen by everyone, and he calls it back from where it lies. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
	public void theHeapStaysWhereItFell(GameTestHelper helper) {
		ServerPlayer p = shang(helper);
		p.setYRot(0);
		p.setXRot(40);
		helper.assertTrue(ShangChi.drop(p) && !ShangChi.ringed(p), "dropped");
		var s = com.projecthero.mod.shangchi.data.ShangState.fromTag(ShangChi.state(p).toTag());
		helper.assertTrue(!s.on && s.pileIn.equals(helper.getLevel().dimension().location().toString()), "saved: " + s.pileIn);
		helper.assertTrue(com.projecthero.mod.shangchi.rings.RingHeaps.in(helper.getLevel()).stream().anyMatch(h -> h.owner().equals(p.getUUID())), "in the world for everyone");
		helper.runAfterDelay(30, () -> {
			ShangChi.clearTransient(p); // death
			helper.assertTrue(Rings.onArms(p) == 0 && !ShangChi.state(p).pileIn.isEmpty(), "it lies there through his death");
			helper.assertTrue(ShangChi.toggle(p), "called");
			helper.assertTrue(com.projecthero.mod.shangchi.rings.RingHeaps.in(helper.getLevel()).stream().noneMatch(h -> h.owner().equals(p.getUUID())), "no heap left");
			helper.succeedWhen(() -> {
				helper.assertTrue(Rings.onArms(p) == 10, "all ten home: " + Rings.onArms(p));
				ShangChi.revoke(p);
				p.discard();
			});
		});
	}

	/** Right-click: one ring brings the stack and what lies beside it, but nothing kept for somebody else. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
	public void aRingFetchesWhatLiesThere(GameTestHelper helper) {
		ServerPlayer p = shang(helper);
		Vec3 at = helper.absoluteVec(new Vec3(4.5, 2.1, 6.5));
		var items = new net.minecraft.world.item.Item[] { net.minecraft.world.item.Items.DIAMOND, net.minecraft.world.item.Items.BREAD, net.minecraft.world.item.Items.EMERALD };
		for (int k = 0; k < 3; k++) {
			var e = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(), at.x + k * 0.3, at.y, at.z, new ItemStack(items[k], 3), 0, 0, 0);
			if (k == 2) {
				e.setTarget(java.util.UUID.randomUUID());
			}
			helper.getLevel().addFreshEntity(e);
		}
		helper.runAfterDelay(5, () -> {
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, at);
			helper.assertTrue(com.projecthero.mod.shangchi.ShangMoves.fetch(p), "a ring goes for them");
			helper.succeedWhen(() -> {
				helper.assertTrue(p.getInventory().countItem(items[0]) == 3 && p.getInventory().countItem(items[1]) == 3, "both are his");
				helper.assertTrue(p.getInventory().countItem(items[2]) == 0, "not somebody else's");
				helper.assertTrue(Rings.onArms(p) == 10, "and the ring is home");
				ShangChi.revoke(p);
				p.discard();
			});
		});
	}

	private void cutShort(GameTestHelper helper, String how, Consumer<ServerPlayer> cut) {
		ServerPlayer p = shang(helper);
		RingConstructs.pick(p, RingConstructs.PLATFORM);
		helper.runAfterDelay(8, () -> {
			helper.assertTrue(Rings.onArms(p) < 10, "the rings are out");
			cut.accept(p);
			helper.assertTrue(Rings.onArms(p) == 10, how + ": all ten on his arms at once, " + Rings.onArms(p));
			helper.assertTrue(Rings.peek(p).shape(RingShape.PLATFORM) == null, how + ": no construct left");
			done(helper, p);
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aNewWorldBringsTheRingsHome(GameTestHelper helper) {
		cutShort(helper, "dimension change", p -> net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.invoker()
				.afterChangeWorld(p, p.serverLevel(), p.serverLevel()));
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void deathBringsTheRingsHome(GameTestHelper helper) {
		cutShort(helper, "death", p -> net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.invoker().afterDeath(p, p.damageSources().generic()));
	}

	/** Too far to fly: the rings still come home, and none twice. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
	public void ringsLeftFarBehindComeHome(GameTestHelper helper) {
		ServerPlayer p = shang(helper);
		RingConstructs.pick(p, RingConstructs.BRIDGE);
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(Rings.onArms(p) < 10, "the bridge is out");
			p.setPos(p.position().add(0, 90, 0));
			Rings.recall(p, 1);
			ten(helper, p, "left behind");
			p.setNoGravity(true);
			helper.succeedWhen(() -> {
				helper.assertTrue(Rings.onArms(p) == 10, "all ten home: " + Rings.onArms(p));
				ShangChi.revoke(p);
				p.discard();
			});
		});
	}

	/** The bridge carries people and is gone when it ends. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theBridgeIsAFloorOnlyWhileItIsThere(GameTestHelper helper) {
		ServerPlayer p = shang(helper);
		p.setYRot(0);
		p.setXRot(0);
		RingConstructs.pick(p, RingConstructs.BRIDGE);
		helper.runAfterDelay(24, () -> {
			RingsState s = Rings.peek(p);
			helper.assertTrue(s.shape(RingShape.BRIDGE) != null, "a bridge");
			Vec3 on = s.ring(0).b();
			Zombie z = EntityType.ZOMBIE.create(helper.getLevel());
			z.setPos(on.x, on.y + 0.1, on.z);
			helper.assertFalse(RingConstructs.floors(z, z.getBoundingBox()).isEmpty(), "it carries anybody");
			Rings.reset(p);
			helper.assertTrue(RingConstructs.floors(z, z.getBoundingBox()).isEmpty(), "and is gone with its rings");
			done(helper, p);
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aBossIsHitButNotHeld(GameTestHelper helper) {
		ServerPlayer p = shang(helper);
		Zombie z = zombie(helper, 4.5, 5.5);
		helper.assertTrue(ShangChi.canHold(p, z), "a zombie can be grabbed");
		z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
		helper.assertFalse(ShangChi.canHold(p, z), "a boss can't");
		helper.assertTrue(ShangChi.hit(p, z, 5), "but it takes the hit");
		done(helper, p);
	}

	/** How many rings are in the stilts, how many on his right arm, on his left. */
	private static String split(ServerPlayer p) {
		RingsState s = Rings.peek(p);
		int in = 0, right = 0, left = 0;
		for (int i = 0; i < RingsState.COUNT; i++) {
			in += s.ring(i).mode() == com.projecthero.mod.shangchi.rings.Ring.SHAPE && s.ring(i).shape() == RingShape.STILTS ? 1 : 0;
			right += i < RingsState.PER_ARM && s.ring(i).home() ? 1 : 0;
			left += i >= RingsState.PER_ARM && s.ring(i).home() ? 1 : 0;
		}
		return in + " " + right + " " + left;
	}

	/** User: lower stilts give some rings back, "so that they can still fight a little bit". Each step down and up again, with a little slack. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 500)
	public void lowerStiltsGiveRingsBack(GameTestHelper helper) {
		ServerPlayer p = shang(helper);
		helper.assertTrue(RingConstructs.pick(p, RingConstructs.STILTS) && split(p).equals("10 0 0"), "all ten: " + split(p));
		Object[][] steps = { { 4.9, "10 0 0" }, { 4.6, "8 1 1" }, { 4.9, "8 1 1" }, { 3.8, "8 1 1" }, { 3.6, "6 2 2" }, { 2.7, "4 3 3" }, { -50.0, "4 3 3" }, { 2.95, "4 3 3" }, { 3.05, "6 2 2" },
				{ 4.0, "8 1 1" }, { 5.0, "10 0 0" }, { 1.5, "4 3 3" }, { 99.0, "10 0 0" }, { Double.NaN, "10 0 0" } };
		int[] at = { 0, 0 };
		helper.onEachTick(() -> {
			if (at[0] < steps.length && at[1]++ % 22 == 0) {
				RingConstructs.height(p, (Double) steps[at[0]][0]);
			} else if (at[0] < steps.length && at[1] % 22 == 0) {
				helper.assertTrue(split(p).equals(steps[at[0]][1]), "at " + steps[at[0]][0] + ": " + split(p) + ", not " + steps[at[0]][1]);
				helper.assertTrue(RingConstructs.stomps(p) == split(p).startsWith("10"), "R stomps with all ten only");
				at[0]++;
			}
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(at[0] == steps.length, "every step: " + at[0]);
			p.discard();
		});
	}

	/** A throw from low stilts takes the arms' six; raised meanwhile, the stilts wait for them, stay up, and there are always ten. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 400)
	public void lowStiltsStillFight(GameTestHelper helper) {
		ServerPlayer p = shang(helper);
		RingConstructs.pick(p, RingConstructs.STILTS);
		RingConstructs.height(p, 2);
		int[] at = { 0, 0 };
		helper.onEachTick(() -> {
			RingShape s = Rings.peek(p).shape(RingShape.STILTS);
			if (at[1] == 0) {
				helper.assertTrue(s != null && s.n() >= 4 && s.n() % 2 == 0, "the stilts carry him all along");
			}
			int t = ++at[0];
			if (t == 20) {
				helper.assertTrue(split(p).equals("4 3 3"), "low: " + split(p));
				ShangAbilityManager.handle(p, AbilitySlot.SLOT_2, true);
				ShangAbilityManager.handle(p, AbilitySlot.SLOT_2, false);
				helper.assertTrue(ShangChi.cooldown(p, ShangAbilityManager.THROW) > 0, "the throw goes off");
			} else if (t == 32) {
				helper.assertTrue(split(p).equals("4 0 0"), "all six are out: " + split(p));
				RingConstructs.height(p, 9);
			} else if (t == 34) {
				helper.assertTrue(split(p).startsWith("4"), "it waits for them: " + split(p));
			} else if (t > 200 && split(p).equals("10 0 0") && at[1] == 0) {
				at[1] = 1;
				ShangChi.clearTransient(p); // what logging out does
			}
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(at[1] == 1, "and has all ten again: " + split(p));
			helper.assertTrue(split(p).equals("0 5 5") && Rings.peek(p).shapes().isEmpty(), "logged out: " + split(p));
			p.discard();
		});
	}

	/** Logging out on low stilts: ten on his arms, none left standing. X on low stilts leaves them as it always did. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
	public void leavingLowStilts(GameTestHelper helper) {
		ServerPlayer p = shang(helper);
		RingConstructs.pick(p, RingConstructs.STILTS);
		RingConstructs.height(p, 1.5);
		helper.runAfterDelay(30, () -> {
			helper.assertTrue(split(p).equals("4 3 3"), "low: " + split(p));
			ShangChi.clearTransient(p);
			helper.assertTrue(split(p).equals("0 5 5"), "logged out: " + split(p));
			RingConstructs.pick(p, RingConstructs.STILTS);
			helper.assertTrue(split(p).equals("10 0 0"), "new stilts begin high: " + split(p));
			RingConstructs.height(p, 1.5);
		});
		helper.runAfterDelay(60, () -> {
			ShangAbilityManager.handle(p, AbilitySlot.SLOT_3, true);
			ShangAbilityManager.handle(p, AbilitySlot.SLOT_3, false);
			helper.assertTrue(Rings.peek(p).shape(RingShape.STILTS) == null, "the launch takes him off them");
			done(helper, p);
		});
	}

	// ================================================================ the temple

	/** The next blow comes whenever the last one is over. */
	private static void blow(TempleMaster m, ServerPlayer p, float amount) {
		m.invulnerableTime = 0;
		m.hurt(p.damageSources().playerAttack(p), amount);
	}

	private static TempleMaster master(GameTestHelper helper) {
		TempleMaster m = helper.spawn(RingTempleWorldgen.MASTER, new BlockPos(4, 2, 6));
		m.settle(m.blockPosition(), 0, helper.absolutePos(new BlockPos(1, 2, 1)), helper.absolutePos(new BlockPos(6, 2, 6)));
		return m;
	}

	private static void leave(GameTestHelper helper, TempleMaster m, ServerPlayer... all) {
		m.discard();
		for (ServerPlayer p : all) {
			p.discard();
		}
		helper.succeed();
	}

	/** Nobody can hurt him before the fight; the first click only tells the rules. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theMasterTellsTheRulesFirst(GameTestHelper helper) {
		TempleMaster m = master(helper);
		ServerPlayer p = mock(helper, 4.5, 3.5);
		helper.assertFalse(m.hurt(p.damageSources().playerAttack(p), 10), "he turns blows aside");
		m.talk(p);
		helper.assertTrue(m.mode() == TempleMaster.WAITING && !MasterTrial.in(p), "only the rules so far");
		helper.runAfterDelay(12, () -> {
			m.talk(p);
			helper.assertTrue(m.mode() == TempleMaster.WAITING && !MasterTrial.in(p), "not for somebody without the kung fu");
			ShangChi.grant(p);
			m.talk(p);
			helper.assertTrue(m.mode() == TempleMaster.WAITING, "now he tells the rules");
		});
		helper.runAfterDelay(24, () -> {
			m.talk(p);
			helper.assertTrue(m.mode() == TempleMaster.FIGHTING && MasterTrial.in(p), "the second click is a yes");
			helper.assertTrue(PowerSuppression.isSuppressed(p), "powers off");
			helper.assertFalse(MasterTrial.blocksPayload(p, com.projecthero.mod.ProjectHeroMod.id("ability_input")), "but the kung fu stays");
			helper.assertTrue(MasterTrial.blocksPayload(p, com.projecthero.mod.ProjectHeroMod.id("some_gadget")), "and the gadgets are off too");
			leave(helper, m, p);
			helper.assertFalse(MasterTrial.in(p), "gone with him");
		});
	}

	/** A deadly blow: alive, healed, at the gate, everything still there. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
	public void losingCostsNothing(GameTestHelper helper) {
		TempleMaster m = master(helper);
		ServerPlayer p = pupil(helper, 4.5, 3.5);
		p.getInventory().setItem(5, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 7));
		m.enter(p);
		boolean[] done = { false };
		helper.onEachTick(() -> {
			if (done[0] || m.scene()) { // (nothing hurts anybody while he only shows himself)
				return;
			}
			done[0] = true;
			p.setHealth(1f);
			p.hurt(p.damageSources().mobAttack(m), 500f);
			helper.assertTrue(p.isAlive() && p.getHealth() == p.getMaxHealth(), "healed: " + p.getHealth());
			helper.assertTrue(p.getInventory().getItem(5).getCount() == 7, "nothing lost");
			helper.assertTrue(p.blockPosition().closerThan(helper.absolutePos(new BlockPos(1, 2, 1)), 1.8), "outside the gate");
			helper.assertFalse(MasterTrial.in(p), "out of the trial");
			helper.assertFalse(PowerSuppression.isSuppressed(p), "with their powers back");
			helper.assertTrue(m.mode() == TempleMaster.WAITING && m.getHealth() == m.getMaxHealth(), "and he waits for the next");
			leave(helper, m, p);
		});
	}

	/** The whole of it: the temple, the clearing, the sky, the last piece. Beaten, everyone who fought gets the rings, once, everyone is home again and he rests. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "shang_master_win", timeoutTicks = 1200)
	public void winningGivesTheRingsOnce(GameTestHelper helper) {
		TempleMaster m = master(helper);
		ServerPlayer a = pupil(helper, 3.5, 3.5), b = pupil(helper, 5.5, 3.5), c = pupil(helper, 2.5, 6.5);
		var level = helper.getLevel();
		Vec3 gate = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1)));
		m.enter(a);
		m.enter(b);
		float full = m.getHealth();
		helper.assertTrue(full == TempleMaster.HEALTH, "he is strong: " + full);
		blow(m, a, 10);
		helper.assertTrue(m.getHealth() == full, "nobody hurts him while the court changes");
		float well = a.getHealth();
		a.hurt(a.damageSources().generic(), 5);
		helper.assertTrue(m.scene() && a.getHealth() == well, "and nothing hurts them");
		int[] step = { 0, 0 };
		helper.onEachTick(() -> {
			TempleMaster f = m.fighting();
			step[1]++;
			if (step[0] < 9) {
				a.setHealth(a.getMaxHealth());
				b.setHealth(b.getMaxHealth());
			}
			if (step[0] == 0 && m.phase() == 1 && !m.scene()) {
				blow(m, c, 10);
				helper.assertTrue(m.getHealth() == full, "somebody outside the fight does nothing");
				m.skipTo(3);
				step[0] = 1;
			} else if (step[0] == 1 && f != m && f.phase() == 3 && !f.scene()) {
				helper.assertTrue(m.mode() == TempleMaster.AWAY && m.hidden(), "he is not in his temple");
				// (by distance: the test server has no arena dimension, and the arena's place beside the overworld can lie on either side of a test)
				helper.assertTrue(MasterArena.inside(a) && MasterArena.inside(b) && b.position().distanceTo(f.middle()) < 200 && c.position().distanceTo(f.middle()) > 200, "both are with him, nobody else");
				helper.assertTrue(MasterTrial.in(a) && MasterTrial.in(b), "still his fight");
				helper.assertTrue(a.position().distanceTo(f.middle()) < MasterArena.CLEARING, "in the clearing");
				BlockPos ground = BlockPos.containing(f.middle()).below();
				helper.assertFalse(level.getServer().getLevel(f.level().dimension()).getBlockState(ground).isAir(), "with ground under it");
				f.skipTo(4);
				step[0] = 2;
			} else if (step[0] == 2 && f.phase() == 4 && !f.scene()) {
				helper.assertTrue(f.alive() == MasterArena.ALL, "all pieces are up: " + f.alive());
				for (int i = 0; i < MasterArena.COUNT; i++) {
					BlockPos top = BlockPos.containing(MasterArena.piece(f.middle(), i)).below();
					helper.assertFalse(f.level().getBlockState(top).isAir(), "piece " + i + " is there");
				}
				Vec3 from = a.position();
				a.teleportTo(from.x, f.middle().y - 22, from.z);
				step[0] = 3;
				step[1] = 0;
			} else if (step[0] == 3 && step[1] > 3) {
				helper.assertTrue(a.getY() > f.middle().y - 5 && MasterTrial.in(a), "caught and set down again: " + (a.getY() - f.middle().y));
				f.setHealth(f.getMaxHealth() * 0.24f);
				step[0] = 4;
			} else if (step[0] == 4 && Integer.bitCount(f.alive()) <= 4) { // they break as he is hurt
				f.skipTo(5);
				step[0] = 5;
			} else if (step[0] == 5 && f.phase() == TempleMaster.PHASES && !f.scene()) {
				helper.assertTrue(f.alive() == 1, "one piece is left: " + f.alive());
				float was = f.getHealth();
				blow(f, a, 5000);
				helper.assertTrue(was - f.getHealth() <= TempleMaster.MOST, "one blow, at most " + TempleMaster.MOST + ": " + (was - f.getHealth()));
				f.setHealth(1);
				step[0] = 6;
			} else if (step[0] == 6 && f != m && !f.scene()) {
				blow(f, b, 50); // (till one gets through his guard)
			} else if (step[0] == 6) {
				step[0] = 9;
			}
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(step[0] == 9, "how far they are: " + step[0] + ", phase " + m.fighting().phase());
			helper.assertTrue(m.isAlive() && m.mode() == TempleMaster.RESTING && m.gave(), "he yields, mode " + m.mode());
			helper.assertTrue(a.getInventory().contains(new ItemStack(TenRingsItem.TEN_RINGS)), "the rings for the one who asked");
			helper.assertTrue(b.getInventory().countItem(TenRingsItem.TEN_RINGS) == 1, "and for who fought beside them");
			helper.assertFalse(c.getInventory().contains(new ItemStack(TenRingsItem.TEN_RINGS)), "not for who only watched");
			helper.assertFalse(MasterTrial.in(a) || MasterTrial.in(b), "the trial is over");
			for (ServerPlayer p : new ServerPlayer[] { a, b }) {
				helper.assertTrue(p.level() == level && p.position().distanceTo(gate) < 4, "home at the gate: " + p.position().distanceTo(gate));
			}
			m.talk(a);
			helper.assertTrue(m.mode() == TempleMaster.RESTING, "not again until he has rested");
			m.discard();
			for (ServerPlayer p : new ServerPlayer[] { a, b, c }) {
				p.discard();
			}
		});
	}

	/** Losing in the other world, or his going: home, whole, with everything they had. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "shang_master_lose", timeoutTicks = 600)
	public void whoLosesFarAwayIsHomeAgain(GameTestHelper helper) {
		TempleMaster m = master(helper);
		ServerPlayer a = pupil(helper, 3.5, 3.5);
		Vec3 gate = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1)));
		a.getInventory().add(new ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
		m.enter(a);
		m.skipTo(4);
		boolean[] hit = { false };
		helper.onEachTick(() -> {
			TempleMaster f = m.fighting();
			if (!hit[0] && f != m && f.phase() == 4 && !f.scene()) {
				hit[0] = true;
				a.setHealth(1);
				a.invulnerableTime = 0;
				a.hurt(a.damageSources().mobAttack(f), 100);
			}
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(hit[0], "the fight in the sky");
			helper.assertTrue(a.isAlive() && a.getHealth() == a.getMaxHealth() && !MasterTrial.in(a), "whole again");
			helper.assertTrue(a.level() == helper.getLevel() && a.position().distanceTo(gate) < 4, "at the gate: " + a.position().distanceTo(gate));
			helper.assertTrue(a.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) == 3, "with everything");
			helper.assertTrue(m.mode() == TempleMaster.WAITING && m.getHealth() == m.getMaxHealth(), "and he waits in his temple: " + m.mode());
			m.discard();
			a.discard();
		});
	}

	/** One from a world where he had 600: 250 a phase from the moment he loads, more than vanilla's 1024 allows, and so is the one who goes on far away. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "shang_master_health", timeoutTicks = 600)
	public void anOldMasterGetsHisNewHealth(GameTestHelper helper) {
		TempleMaster m = master(helper);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(600);
		m.setHealth(600);
		var tag = new net.minecraft.nbt.CompoundTag();
		m.saveWithoutId(tag);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(600);
		m.load(tag);
		helper.assertTrue(TempleMaster.HEALTH == 250 * TempleMaster.PHASES && m.getMaxHealth() == 1250 && m.getHealth() == 1250, "raised: " + m.getHealth() + " of " + m.getMaxHealth());
		ServerPlayer a = pupil(helper, 3.5, 3.5);
		m.enter(a);
		int[] n = { 0, 0 };
		helper.onEachTick(() -> {
			a.setHealth(a.getMaxHealth());
			if (n[1] == 0 && m.phase() == 1 && !m.scene()) {
				n[0]++;
				if (m.getHealth() > 1000) {
					blow(m, a, 20);
					helper.assertTrue(m.getHealth() >= 1000, "it stops at the phase's end: " + m.getHealth());
				}
				if (m.getHealth() == 1000) {
					n[1] = 1;
				}
			} else if (n[1] == 1 && m.phase() == 2 && !m.scene()) {
				helper.assertTrue(m.getHealth() == 1000, "the second begins at 1000: " + m.getHealth());
				m.skipTo(4);
				n[1] = 2;
			}
		});
		helper.succeedWhen(() -> {
			TempleMaster f = m.fighting();
			helper.assertTrue(n[1] == 2 && f != m && f.phase() == 4 && !f.scene(), "on to the sky: " + n[1] + ", phase " + f.phase());
			helper.assertTrue(f.getMaxHealth() == 1250 && f.getHealth() == 500, "the one there: " + f.getHealth() + " of " + f.getMaxHealth());
			helper.assertTrue(n[0] >= 13, "250 at 20 a blow: " + n[0]);
			m.discard();
			a.discard();
		});
	}

	/** Both hurt him: whoever does more becomes his target (the shared threat table). */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "shang_master_threat", timeoutTicks = 500)
	public void heGoesForWhoeverHurtsHimMost(GameTestHelper helper) {
		TempleMaster m = master(helper);
		ServerPlayer a = pupil(helper, 2.5, 3.5), b = pupil(helper, 6.5, 3.5);
		m.enter(a);
		m.enter(b);
		helper.assertTrue(m.getTarget() == a, "first the one who asked");
		helper.onEachTick(() -> {
			a.setHealth(a.getMaxHealth());
			b.setHealth(b.getMaxHealth());
			if (m.phase() == 1 && m.getHealth() > TempleMaster.HEALTH - 40) {
				blow(m, b, 20);
			}
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(m.getTarget() == b, "then the one who hurts");
			m.discard();
			a.discard();
			b.discard();
		});
	}

	/** The whole temple in the sky: its master, his pedestal, a way in from the gate to the circle. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theTempleStands(GameTestHelper helper) {
		BlockPos origin = new BlockPos(helper.absolutePos(BlockPos.ZERO).getX(), 210, helper.absolutePos(BlockPos.ZERO).getZ());
		RingTemplePiece piece = new RingTemplePiece(origin, Rotation.NONE);
		piece.buildAll(helper.getLevel());
		var all = helper.getLevel().getEntitiesOfClass(TempleMaster.class, new AABB(origin).inflate(30));
		helper.assertTrue(all.size() == 1, "one master: " + all.size());
		TempleMaster m = all.get(0);
		helper.assertTrue(helper.getLevel().getBlockState(m.pedestal()).is(Blocks.CHISELED_POLISHED_BLACKSTONE), "the rings' pedestal");
		for (int z = RingTempleBuilder.GATE.getZ(); z <= RingTempleBuilder.MASTER.getZ(); z++) {
			for (int y = 1; y <= 2; y++) {
				BlockPos b = origin.offset(0, y, z);
				helper.assertTrue(helper.getLevel().getBlockState(b).getCollisionShape(helper.getLevel(), b).isEmpty(), "the way in is free at " + y + " " + z);
			}
			helper.assertFalse(helper.getLevel().getBlockState(origin.offset(0, 0, z)).isAir(), "and has a floor at " + z);
		}
		m.discard();
		for (BlockPos b : BlockPos.betweenClosed(origin.offset(-20, -20, -36), origin.offset(20, 26, 24))) {
			if (!helper.getLevel().getBlockState(b).isAir()) {
				helper.getLevel().setBlock(b, Blocks.AIR.defaultBlockState(), 2);
			}
		}
		helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(origin).inflate(40)).forEach(net.minecraft.world.entity.Entity::discard);
		var reg = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
		helper.assertTrue(reg.get(com.projecthero.mod.ProjectHeroMod.id("ten_rings_temple")) != null, "and it generates");
		helper.succeed();
	}

	/** A big build reaches past the chunks the test itself keeps running (the runner lets them go after the batch). */
	private static void keepRunning(net.minecraft.server.level.ServerLevel level, BlockPos middle, int r) {
		for (int x = middle.getX() - r >> 4; x <= middle.getX() + r >> 4; x++) {
			for (int z = middle.getZ() - r >> 4; z <= middle.getZ() + r >> 4; z++) {
				level.setChunkForced(x, z, true);
			}
		}
	}

	/** A cutscene holds everyone, hurts nobody, waits its full length the first time, and can be skipped once it has been seen. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "shang_scene", timeoutTicks = 500)
	public void aCutsceneHoldsThemAndCanBeSkippedOnceSeen(GameTestHelper helper) {
		BlockPos home = new BlockPos(helper.absolutePos(new BlockPos(4, 0, 4)).getX(), 160, helper.absolutePos(new BlockPos(4, 0, 4)).getZ());
		var level = helper.getLevel();
		keepRunning(level, home, 15);
		java.util.List<BlockPos> floor = new java.util.ArrayList<>();
		for (BlockPos b : BlockPos.betweenClosed(home.offset(-14, -1, -14), home.offset(14, -1, 14))) {
			floor.add(b.immutable());
			level.setBlock(b, Blocks.SMOOTH_STONE.defaultBlockState(), 2);
		}
		TempleMaster m = RingTempleWorldgen.MASTER.create(level);
		m.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0, 0);
		m.setPersistenceRequired();
		level.addFreshEntity(m);
		m.settle(home, 0, home.offset(0, 0, 10), home.offset(0, 0, -10));
		ServerPlayer p = pupil(helper, 4.5, 3.5);
		p.moveTo(home.getX() + 2.5, home.getY(), home.getZ() + 0.5, 0, 0);
		p.setHealth(p.getMaxHealth());
		MasterScenes.always = p.getUUID();
		var skip = new com.projecthero.mod.shangchi.network.MasterSkipPayload(m.getId());
		m.enter(p);
		helper.runAfterDelay(6, () -> {
			p.invulnerableTime = 0;
			p.hurt(level.damageSources().generic(), 5);
			helper.assertTrue(m.scene() && p.getHealth() == p.getMaxHealth(), "nothing hurts them in a cutscene");
			p.moveTo(home.getX() + 9.5, home.getY(), home.getZ() + 0.5, 0, 0);
			MasterScenes.skip(p, skip); // (not seen yet)
		});
		helper.runAfterDelay(12, () -> helper.assertTrue(m.scene() && m.phase() == 0 && p.distanceToSqr(m.middle()) < 16, "held in their place, and the first time it is not skipped"));
		helper.runAfterDelay(240, () -> {
			helper.assertTrue(m.phase() == 1 && !m.scene() && (ShangChi.peek(p).scenes & 2) != 0, "it is over, and seen");
			ShangChi.sawScene(p, 2);
			m.skipTo(2);
		});
		helper.runAfterDelay(250, () -> {
			helper.assertTrue(m.scene() && m.changedBlocks() == 0, "the second one plays");
			MasterScenes.skip(p, skip);
		});
		helper.runAfterDelay(260, () -> helper.assertTrue(m.phase() == 2 && m.changedBlocks() > 600, "skipped: the pillars stand at once: " + m.changedBlocks()));
		helper.runAfterDelay(290, () -> {
			helper.assertTrue(!m.scene(), "and he fights on");
			MasterScenes.always = null;
			m.fall(p);
			m.discard();
			p.discard();
		});
		helper.runAfterDelay(310, () -> {
			floor.forEach(b -> level.setBlock(b, Blocks.AIR.defaultBlockState(), 2));
			helper.succeed();
		});
	}

	/** The court he tears up is whole again, block for block, when the fight ends, and when he is simply gone. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "shang_court", timeoutTicks = 700)
	public void theCourtIsPutBack(GameTestHelper helper) {
		BlockPos home = new BlockPos(helper.absolutePos(new BlockPos(4, 0, 4)).getX(), 160, helper.absolutePos(new BlockPos(4, 0, 4)).getZ());
		var level = helper.getLevel();
		int n = 14;
		keepRunning(level, home, n + 1);
		java.util.List<BlockPos> floor = new java.util.ArrayList<>();
		for (BlockPos b : BlockPos.betweenClosed(home.offset(-n, -3, -n), home.offset(n, -1, n))) {
			floor.add(b.immutable());
		}
		floor.forEach(b -> level.setBlock(b, (b.getX() + b.getZ()) % 3 == 0 ? Blocks.OAK_STAIRS.defaultBlockState() : Blocks.SMOOTH_STONE.defaultBlockState(), 2));
		java.util.function.Supplier<Integer> wrong = () -> {
			int k = 0;
			for (BlockPos b : BlockPos.betweenClosed(home.offset(-n, -3, -n), home.offset(n, TempleMaster.TALL + 1, n))) {
				var want = b.getY() >= home.getY() ? Blocks.AIR : (b.getX() + b.getZ()) % 3 == 0 ? Blocks.OAK_STAIRS : Blocks.SMOOTH_STONE;
				k += level.getBlockState(b).is(want) ? 0 : 1;
			}
			return k;
		};
		TempleMaster m = RingTempleWorldgen.MASTER.create(level);
		m.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0, 0);
		m.setPersistenceRequired();
		level.addFreshEntity(m);
		m.settle(home, 0, home.offset(0, 0, 10), home.offset(0, 0, -10));
		ServerPlayer p = pupil(helper, 4.5, 3.5);
		Runnable in = () -> {
			p.moveTo(home.getX() + 2.5, home.getY(), home.getZ() + 0.5, 0, 0);
			p.setHealth(p.getMaxHealth());
		};
		in.run();
		int change = TempleMaster.CHANGE_TICKS + TempleMaster.HOP + 6;
		m.enter(p);
		m.skipTo(2);
		helper.runAfterDelay(change, () -> {
			helper.assertTrue(m.phase() == 2 && m.changedBlocks() > 600 && wrong.get() == m.changedBlocks(), "the pillars stand: " + m.changedBlocks() + " / " + wrong.get());
			m.fall(p);
			helper.assertTrue(m.mode() == TempleMaster.WAITING && wrong.get() == 0, "lost: every block back, wrong: " + wrong.get());
			in.run();
			m.enter(p);
			m.skipTo(2);
		});
		helper.runAfterDelay(2L * change, () -> {
			helper.assertTrue(m.changedBlocks() > 600, "torn once more");
			m.discard();
			p.discard();
		});
		helper.runAfterDelay(2L * change + 24, () -> {
			helper.assertTrue(wrong.get() == 0, "he is gone: the court heals by itself, wrong: " + wrong.get());
			floor.forEach(b -> level.setBlock(b, Blocks.AIR.defaultBlockState(), 2));
			helper.succeed();
		});
	}

	// ================================================================ the dojo

	/** The whole way: the dojo stands, three lessons, and the kung fu without the rings. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "shang_dojo", timeoutTicks = 1500)
	public void threeLessonsMakeHimShangChi(GameTestHelper helper) {
		var level = helper.getLevel();
		BlockPos o = new BlockPos(helper.absolutePos(BlockPos.ZERO).getX(), 270, helper.absolutePos(BlockPos.ZERO).getZ());
		keepRunning(level, o, 26);
		new DojoPiece(o, Rotation.NONE).buildAll(level);
		var all = level.getEntitiesOfClass(MartialArtist.class, new AABB(o).inflate(20));
		helper.assertTrue(all.size() == 1, "one martial artist: " + all.size());
		MartialArtist m = all.get(0);
		for (BlockPos b : DojoBuilder.POSTS) {
			helper.assertTrue(level.getBlockState(o.offset(b)).is(TrainingPostBlock.BLOCK), "a post at " + b);
		}
		var reg = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
		helper.assertTrue(reg.get(com.projecthero.mod.ProjectHeroMod.id("martial_dojo")) != null && reg.get(com.projecthero.mod.ProjectHeroMod.id("village_dojo")) != null, "and they generate");

		ServerPlayer p = mock(helper, 4.5, 4.5);
		p.moveTo(o.getX() + 0.5, o.getY() + 1, o.getZ() + 0.5, 0, 0);
		m.begin(p, 0);
		int[] step = { 0, 0 };
		helper.onEachTick(() -> {
			p.setOnGround(true);
			Lesson l = Lesson.of(p);
			if (step[0] == 0 && l instanceof FocusLesson f && f.wanted() != null) {
				if (step[1]++ == 0) { // one wrong post first
					for (BlockPos b : DojoBuilder.POSTS) {
						if (!o.offset(b).equals(f.wanted())) {
							f.struck(o.offset(b));
							helper.assertTrue(f.wanted() == null, "a wrong post: they are shown again");
							break;
						}
					}
				} else {
					helper.assertTrue(f.struck(f.wanted()), "that was a post");
				}
			} else if (step[0] == 0 && MartialArtist.learned(p) == 1) {
				step[0] = 1;
				step[1] = 0;
				helper.assertFalse(MasterTrial.in(p) || PowerSuppression.isSuppressed(p), "free between the lessons");
				m.begin(p, 1);
			} else if (step[0] == 1 && l instanceof BalanceLesson b) {
				if (b.pole() == 3 && step[1] == 0) { // down once
					step[1] = 1;
					BlockPos w = o.offset(DojoBuilder.POLES[3]);
					p.moveTo(w.getX() + 0.5, o.getY() - 1, w.getZ() + 0.5);
					return;
				}
				BlockPos to = o.offset(b.pole() < 0 ? DojoBuilder.START : b.pole() >= DojoBuilder.POLES.length ? DojoBuilder.GOAL : DojoBuilder.POLES[b.pole()]);
				p.moveTo(to.getX() + 0.5, to.getY() + 1, to.getZ() + 0.5);
			} else if (step[0] == 1 && MartialArtist.learned(p) == 2) {
				helper.assertTrue(step[1] == 1, "he fell once and began again");
				step[0] = 2;
				p.moveTo(o.getX() + 0.5, o.getY() + 1, o.getZ() - 5.5);
				m.begin(p, 2);
				helper.assertTrue(MasterTrial.in(p) && PowerSuppression.isSuppressed(p), "a fair fight");
				p.setHealth(1);
				p.hurt(p.damageSources().mobAttack(m), 100);
				helper.assertTrue(p.isAlive() && p.getHealth() == p.getMaxHealth() && !MasterTrial.in(p), "losing costs nothing");
				helper.assertFalse(ShangChi.hasPower(p), "but teaches nothing either");
				p.moveTo(o.getX() + 0.5, o.getY() + 1, o.getZ() - 5.5);
				m.begin(p, 2);
			} else if (step[0] == 2 && !ShangChi.hasPower(p)) {
				p.setHealth(p.getMaxHealth());
				m.invulnerableTime = 0;
				m.hurt(p.damageSources().playerAttack(p), 9);
			}
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(ShangChi.hasPower(p), "he is Shang-Chi (lessons: " + MartialArtist.learned(p) + ")");
			helper.assertFalse(ShangChi.hasRings(p), "without the rings");
			helper.assertFalse(MasterTrial.in(p), "and the fight is over");
			m.discard();
			ShangChi.revoke(p);
			p.discard();
			for (BlockPos b : BlockPos.betweenClosed(o.offset(-14, -26, -24), o.offset(14, 14, 16))) {
				if (!level.getBlockState(b).isAir()) {
					level.setBlock(b, Blocks.AIR.defaultBlockState(), 2 | 16);
				}
			}
			level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(o).inflate(40)).forEach(net.minecraft.world.entity.Entity::discard);
		});
	}

	/** An arm held out, for the rings that fly home to it. */
	private record Hand(Vec3 gate, Vec3 axis, Vec3 feet, Vec3 side, boolean right) implements RingHome.Arm {
		static Hand of(Vec3 feet, double yaw, boolean right) {
			Vec3 f = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), s = RingPaths.side(f);
			return new Hand(feet.add(0, 1.35, 0).add(s.scale(right ? 0.33 : -0.33)).add(f.scale(0.85)), f, feet, s, right);
		}

		@Override
		public double height() {
			return 1.8;
		}

		@Override
		public float size() {
			return 0.25f;
		}
	}

	/** How a flight home begins: where each ring is, when it goes, and how he moves meanwhile. */
	private record Return(String what, int rings, java.util.function.IntFunction<Vec3> from, double apartAfter, java.util.function.IntToDoubleFunction leaves, Vec3 run, double turn, double most) {
	}

	/**
	 * The user's: rings that fly back together must never look like one. All ten, from one spot and from all round him, standing, running and
	 * turning, at a steady 20, 60 and 144 frames a second and at a stumbling rate: between any two there is always air, and all land in time.
	 */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void ringsNeverFlyHomeInsideOneAnother(GameTestHelper helper) {
		// level ground at his feet
		RingHome.Sight open = (a, b) -> b.y >= 0 || a.y <= b.y ? Double.MAX_VALUE : Math.max(0, a.y) / (a.y - b.y) * a.distanceTo(b);
		Vec3 still = Vec3.ZERO;
		// (from the very same point they need a moment to draw apart; "most" is how much later than one alone the last may land)
		Return[] all = { new Return("one spot", 10, i -> new Vec3(0, 1.5, 15), 5, i -> 0, still, 0, 7), new Return("a tight crowd", 10, i -> new Vec3(Math.cos(i * 2.4) * i * 0.09, 1.6 + Math.sin(i * 2.4) * i * 0.09, 11), 5, i -> 0, still, 0, 9),
				new Return("far off", 10, i -> new Vec3(3, 4, 40), 5, i -> 0, still, 0, 7),
				new Return("hanging in a heap till called", 10, i -> new Vec3(1 + i % 4 * 0.2, 0.5 + i / 4 * 0.15, 11), 5, i -> 1 + i % 5 * 1.5, still, 0, 16),
				new Return("called one by one", 10, i -> new Vec3(0, 1.5, 14), 5, i -> 9 - i, still, 0, 11), new Return("one late", 10, i -> new Vec3(0, 1.5, 16), 5, i -> i == 4 ? 6 : 0, still, 0, 8),
				new Return("side by side", 10, i -> new Vec3((i % 5 - 2) * 0.8, 1 + i / 5 * 0.8, 12), 0, i -> 0, still, 0, 8),
				new Return("round him", 10, i -> new Vec3(Math.cos(i * 0.628) * 2, 1.3, Math.sin(i * 0.628) * 2), 0, i -> 0, still, 0, 14),
				new Return("he runs and turns", 10, i -> new Vec3(2, 1.5, 18), 5, i -> 0, new Vec3(-0.28, 0, -0.1), 0.06, 11) };
		for (Return c : all) {
			for (int fps : c == all[0] ? new int[] { 20, 60, 144, 0 } : new int[] { 20, 60, 0 }) {
				double alone = fly(helper, c, fps, true, open), together = fly(helper, c, fps, false, open);
				helper.assertTrue(together - alone <= c.most, c.what + " at " + fps + " fps: the last lands " + (together - alone) + " ticks after one alone");
			}
		}
		helper.succeed();
	}

	/** When the last one sits (ticks). */
	private static double fly(GameTestHelper helper, Return c, int fps, boolean alone, RingHome.Sight sight) {
		RingHome[] f = new RingHome[c.rings];
		RingHome.Flock flock = new RingHome.Flock();
		java.util.Random rnd = new java.util.Random(5);
		int landed = 0, first = alone ? 4 : 0, end = alone ? 5 : c.rings;
		double t = 0;
		boolean[] sits = new boolean[c.rings];
		while (landed < end - first) {
			t += fps > 0 ? 20.0 / fps : 0.1 + rnd.nextDouble() * rnd.nextDouble() * 2.2;
			if (t >= 120) {
				helper.fail(c.what + " at " + fps + " fps: only " + landed + " are home");
			}
			java.util.List<RingHome> flying = new java.util.ArrayList<>();
			for (int i = first; i < end; i++) {
				boolean hangs = c.what.startsWith("hanging");
				if (f[i] != null && f[i].waits() && t >= c.leaves.applyAsDouble(i)) {
					f[i].turn(Vec3.ZERO, java.util.List.of());
				}
				if (f[i] == null && (hangs || t >= c.leaves.applyAsDouble(i))) {
					f[i] = new RingHome(sight, i, c.from.apply(i), Vec3.ZERO, java.util.List.of(), 1).was(new org.joml.Quaternionf(), RingHome.FLY, RingHome.FLY * RingHome.BAND);
					if (hangs) {
						f[i].waiting();
					}
				}
				if (f[i] != null && !sits[i]) {
					flying.add(f[i]);
				}
			}
			Vec3 feet = c.run.scale(t);
			flock.step(t, Hand.of(feet, c.turn * t, true), Hand.of(feet, c.turn * t, false), flying);
			for (RingHome a : flying) {
				if (a.landed(t)) {
					sits[a.ring] = true;
					landed++;
				}
				for (RingHome b : flying) {
					if (b.ring > a.ring && !(a.onArm() && b.onArm()) && t - (c.what.startsWith("hanging") ? 0 : 1) * Math.max(c.leaves.applyAsDouble(a.ring), c.leaves.applyAsDouble(b.ring)) >= c.apartAfter) {
						double air = RingHome.apart(a, b);
						if (air <= 0.01) {
							helper.fail(c.what + " at " + fps + " fps, tick " + t + ": " + a.ring + " and " + b.ring + " touch (" + air + ")");
						}
					}
				}
			}
		}
		return t;
	}
}
