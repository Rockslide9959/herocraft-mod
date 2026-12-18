package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.gambit.Gambit;
import com.projecthero.mod.gambit.GambitAbilityManager;
import com.projecthero.mod.gambit.GambitConfig;
import com.projecthero.mod.gambit.GambitDamage;
import com.projecthero.mod.gambit.GambitMoves;
import com.projecthero.mod.gambit.data.GambitAttachments;
import com.projecthero.mod.gambit.item.GambitSuitItem;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.PowerGrants;
import com.projecthero.mod.mutant.Mutants;
import com.projecthero.mod.supersoldier.SuperSoldier;
import com.projecthero.mod.supersoldier.SuperSoldierConfig;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** v0.18.2 Gambit: the rules that matter. Damage checks use ratios. */
public class GambitGameTests implements FabricGameTest {
	private static ServerPlayer gambit(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(2.5, 2.0, 2.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		helper.assertTrue(Gambit.grant(p), "the grant works");
		// the grant plays his 20-tick awakening pose, which holds every move back: skip past it
		com.projecthero.mod.gambit.data.GambitState s = Gambit.state(p).copy();
		s.move = com.projecthero.mod.gambit.data.GambitState.NONE;
		s.moveStart = 0L;
		p.setAttached(GambitAttachments.STATE, s);
		return p;
	}

	private static Zombie zombie(GameTestHelper helper, double x, double z) {
		Zombie zb = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(x, 2.0, z));
		zb.getAttribute(Attributes.MAX_HEALTH).setBaseValue(140);
		zb.getAttribute(Attributes.ARMOR).setBaseValue(0);
		zb.setHealth(140f);
		return zb;
	}

	private static boolean near(float got, float expected) {
		return got / expected > 0.85f && got / expected < 1.15f;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void gambitIsAMutantAndAHero(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		helper.assertTrue(HeroTiers.holdsHero(p, Gambit.KEY) && Mutants.isMutant(p), "Gambit is a Hero-Tier Mutant");
		helper.assertTrue(Mutants.byKey(Gambit.KEY) != null, "and in the X-Gene's pool");
		helper.assertTrue(Mutants.candidates(p).stream().noneMatch(m -> m.key().equals(Gambit.KEY)), "the X-Gene never gives him Gambit again");
		helper.assertTrue(PowerGrants.NOT_FROM_SERUMS.contains(Gambit.KEY), "never from a random serum");
		Gambit.revoke(p);
		helper.assertTrue(!Gambit.hasPower(p), "revoke takes it back");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyTenthCardIsAnAce(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		for (int i = 1; i <= 30; i++) {
			helper.assertTrue(Gambit.drawCard(p) == (i % 10 == 0), "card " + i);
		}
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void movingFillsTheBar(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		Gambit.setCharge(p, 10f);
		GambitMoves.walked(p, 0.0);
		helper.assertTrue(Gambit.state(p).charge == 10f, "standing still gives nothing");
		GambitMoves.walked(p, 0.4);
		float step = Gambit.state(p).charge - 10f;
		helper.assertTrue(near(step, 0.4f * GambitConfig.CHARGE_PER_BLOCK), "0.4 blocks gave " + step);
		GambitMoves.walked(p, 40.0);
		helper.assertTrue(near(Gambit.state(p).charge - 10f, step), "a teleport gives nothing");
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void dodgesOnlyOnTheMoveAndBestAtRange(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		Zombie z = zombie(helper, 2.5, 4.0);
		var blow = p.damageSources().mobAttack(z);
		helper.assertTrue(GambitDamage.dodgeChance(p, blow, false) == 0f, "standing still he dodges nothing");
		helper.assertTrue(GambitDamage.dodgeChance(p, blow, true) == GambitConfig.DODGE_CLOSE, "hard to dodge up close");
		z.moveTo(p.getX() + 5.5, p.getY(), p.getZ());
		helper.assertTrue(GambitDamage.dodgeChance(p, blow, true) == GambitConfig.DODGE_FAR, "easier from a distance");
		helper.assertTrue(GambitDamage.dodgeChance(p, p.damageSources().lava(), true) == 0f, "lava can't be dodged");
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aVolleyStopsAtItsLimit(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		Zombie z = zombie(helper, 2.5, 5.0);
		GambitMoves.Volley v = new GambitMoves.Volley(GambitConfig.PICKUP_MAX_PER_TARGET);
		for (int i = 0; i < 52; i++) {
			GambitMoves.cardHit(p, z, i % 10 == 9 ? 4f : 2f, v);
		}
		helper.assertTrue(near(140f - z.getHealth(), 36f), "52 Pickup did " + (140f - z.getHealth()));
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void staffComboHits(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		Zombie z = zombie(helper, 2.5, 4.5);
		float[] want = GambitConfig.STAFF_DAMAGE;
		for (int i = 0; i < 3; i++) {
			float before = z.getHealth();
			GambitMoves.staffHit(p, i);
			helper.assertTrue(near(before - z.getHealth(), want[i]), "hit " + (i + 1) + " did " + (before - z.getHealth()));
		}
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void chargedItemUsesUpExactlyOne(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE, 3));
		var e = GambitMoves.throwItem(p);
		helper.assertTrue(p.getMainHandItem().getCount() == 2 && e.stack().getCount() == 1, "one apple of three");
		e.discard();
		helper.assertTrue(!GambitMoves.chargeable(new ItemStack(Items.DIAMOND_SWORD)) && !GambitMoves.chargeable(new ItemStack(Items.SHULKER_BOX))
				&& !GambitMoves.chargeable(new ItemStack(Items.NETHER_STAR)), "never a tool, a box or a star");
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void chargedBlockSparesChestsAndBedrock(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		BlockPos at = new BlockPos(5, 2, 5);
		BlockPos abs = helper.absolutePos(at);
		for (var block : List.of(Blocks.CHEST, Blocks.BEDROCK, Blocks.OBSIDIAN)) {
			helper.setBlock(at, block);
			GambitMoves.blockGoesOff(p, abs, helper.getBlockState(at));
			helper.assertBlockPresent(block, at);
		}
		helper.setBlock(at, Blocks.OAK_PLANKS);
		GambitMoves.blockGoesOff(p, abs, Blocks.STONE.defaultBlockState());
		helper.assertBlockPresent(Blocks.OAK_PLANKS, at); // the block changed since it was charged
		Gambit.revoke(p);
		helper.succeed();
	}

	// ================================================================ v0.18.7 rework

	@GameTest(template = EMPTY_STRUCTURE)
	public void royalFlushNeedsNoMasterMold(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		p.setAttached(GambitAttachments.ROYAL_FLUSH, false); // never fought Master Mold
		Gambit.setCharge(p, 100f);
		helper.assertTrue(GambitMoves.use(p, GambitAbilityManager.ROYAL, false), "Royal Flush goes off with no Master Mold kill");
		helper.assertTrue(near(Gambit.state(p).charge, 100f - GambitConfig.ROYAL_COST), "and costs its 60");
		float sum = 0f;
		for (float d : GambitConfig.ROYAL_DAMAGE) {
			sum += d;
		}
		helper.assertTrue(sum == 40f, "40 in all");
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void bodyIsSuperSoldiers(GameTestHelper helper) {
		ServerPlayer g = gambit(helper);
		ServerPlayer s = helper.makeMockServerPlayerInLevel();
		s.setGameMode(GameType.SURVIVAL);
		helper.assertTrue(com.projecthero.mod.hero.UniquePowers.forced(() -> SuperSoldier.grant(s)), "Super Soldier granted");
		for (var a : List.of(Attributes.MOVEMENT_SPEED, Attributes.MAX_HEALTH, Attributes.JUMP_STRENGTH, Attributes.SAFE_FALL_DISTANCE,
				Attributes.KNOCKBACK_RESISTANCE, Attributes.ATTACK_SPEED)) {
			double gv = g.getAttributeValue(a), sv = s.getAttributeValue(a);
			helper.assertTrue(Math.abs(gv - sv) < 1.0e-6, a.getRegisteredName() + ": Gambit " + gv + ", Super Soldier " + sv);
		}
		helper.assertTrue(g.getAttributeValue(Attributes.ATTACK_DAMAGE) > s.getAttributeValue(Attributes.ATTACK_DAMAGE),
				"his punch beats Super Soldier's: " + g.getAttributeValue(Attributes.ATTACK_DAMAGE) + " vs " + s.getAttributeValue(Attributes.ATTACK_DAMAGE));
		helper.assertTrue(GambitConfig.DAMAGE_TAKEN == SuperSoldierConfig.DAMAGE_TAKEN_FACTOR, "30% less damage, like him");
		Gambit.tick(g);
		var res = g.getEffect(MobEffects.DAMAGE_RESISTANCE);
		helper.assertTrue(res != null && res.getAmplifier() == 0, "Resistance I");
		helper.assertTrue(g.hasEffect(MobEffects.REGENERATION) && g.hasEffect(MobEffects.MOVEMENT_SPEED), "Regeneration I and Speed I");
		Gambit.revoke(g);
		helper.assertTrue(!g.hasEffect(MobEffects.DAMAGE_RESISTANCE), "Resistance goes with the power");
		SuperSoldier.revoke(s);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void freeMovesBeatSuperSoldiers(GameTestHelper helper) {
		// each free move against the Super Soldier move it matches: a little higher (10-20%)
		float[][] pairs = { { GambitConfig.CARD_DAMAGE, SuperSoldierConfig.COMBO_HIT_2_DAMAGE }, { GambitConfig.STAFF_DAMAGE[0], SuperSoldierConfig.COMBO_HIT_2_DAMAGE },
				{ GambitConfig.STAFF_DAMAGE[2], SuperSoldierConfig.KICK_DAMAGE }, { GambitConfig.PIERCE_DAMAGE, SuperSoldierConfig.UPPERCUT_DAMAGE },
				{ GambitConfig.SWEEP_DAMAGE, SuperSoldierConfig.ROUNDHOUSE_DAMAGE }, { (float) GambitConfig.MELEE, (float) SuperSoldierConfig.MELEE } };
		for (float[] pr : pairs) {
			helper.assertTrue(pr[0] / pr[1] > 1.05f && pr[0] / pr[1] < 1.25f, pr[0] + " vs Super Soldier's " + pr[1]);
		}
		// and a charge move still beats a free one
		helper.assertTrue(GambitConfig.FAN_DAMAGE * GambitConfig.FAN_MAX_PER_TARGET > GambitConfig.STAFF_DAMAGE[2]
				&& GambitConfig.ITEM_DAMAGE > GambitConfig.STAFF_DAMAGE[2] && GambitConfig.ACE_DAMAGE > GambitConfig.ITEM_DAMAGE, "the ladder");
		ServerPlayer p = gambit(helper);
		Zombie z = zombie(helper, 2.5, 4.5);
		float before = z.getHealth();
		GambitMoves.staffHit(p, 2);
		helper.assertTrue((before - z.getHealth()) / SuperSoldierConfig.KICK_DAMAGE > 1.05f, "the finisher out-hits the Flying Kick: " + (before - z.getHealth()));
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void suitIsNeverPutOnHim(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		helper.assertTrue(!GambitSuitItem.anyWorn(p), "a grant gives no suit");
		com.projecthero.mod.gambit.GambitMoves.walked(p, 0.0);
		Gambit.tick(p);
		helper.assertTrue(!GambitSuitItem.anyWorn(p), "nor does a tick");
		Gambit.revoke(p);
		helper.succeed();
	}

	/** v0.18.7 suit v2: the flat suit leaves the wearer's own face and skin showing, in both fits; on the head only the navy cowl. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void suitLeavesTheWearersOwnSkin(GameTestHelper helper) {
		for (boolean slim : new boolean[] { false, true }) {
			String path = "/assets/projecthero/textures/entity/gambit/suit_" + (slim ? "slim" : "wide") + ".png";
			java.awt.image.BufferedImage img;
			try (java.io.InputStream in = GambitGameTests.class.getResourceAsStream(path)) {
				helper.assertTrue(in != null, path + " ships");
				img = javax.imageio.ImageIO.read(in);
			} catch (java.io.IOException e) {
				throw new net.minecraft.gametest.framework.GameTestAssertException(path + ": " + e);
			}
			int s = img.getWidth() / 64, cowl = 0, notCowl = 0, face = 0, skin = 0, body = 0;
			for (int y = 0; y < 64 * s; y++) {
				for (int x = 0; x < 64 * s; x++) {
					int argb = img.getRGB(x, y);
					if ((argb >>> 24) == 0) {
						continue;
					}
					if (y < 16 * s) {
						int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
						if (Math.max(r, Math.max(g, b)) < 0x50 && b >= r) {
							cowl++; // navy
						} else {
							notCowl++;
						}
						if (x >= 10 * s && x < 14 * s && y >= 10 * s) {
							face++; // the middle of the face (base layer front)
						}
					} else {
						body++;
						int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
						if (r > 200 && g > 110 && b > 100 && r - b > 50) { // a skin tone
							skin++;
						}
					}
				}
			}
			helper.assertTrue(cowl > 100 && notCowl == 0, (slim ? "slim" : "wide") + ": the head is only the navy cowl (" + cowl + " navy, " + notCowl + " other)");
			helper.assertTrue(face == 0, (slim ? "slim" : "wide") + ": the face is open, found " + face);
			helper.assertTrue(skin == 0, (slim ? "slim" : "wide") + ": no bare skin, found " + skin);
			helper.assertTrue(body > 600, (slim ? "slim" : "wide") + ": the suit itself is there (" + body + " px)");
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void suitIsDiamondAndFillsTheBarFaster(GameTestHelper helper) {
		GambitSuitItem[] suit = { GambitSuitItem.HEAD, GambitSuitItem.COAT, GambitSuitItem.TROUSERS, GambitSuitItem.BOOTS };
		ArmorItem[] diamond = { (ArmorItem) Items.DIAMOND_HELMET, (ArmorItem) Items.DIAMOND_CHESTPLATE, (ArmorItem) Items.DIAMOND_LEGGINGS, (ArmorItem) Items.DIAMOND_BOOTS };
		EquipmentSlot[] slots = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
		for (int i = 0; i < 4; i++) {
			helper.assertTrue(suit[i].getDefense() == diamond[i].getDefense() && suit[i].getToughness() == diamond[i].getToughness()
					&& suit[i].getMaterial().value().knockbackResistance() == diamond[i].getMaterial().value().knockbackResistance()
					&& new ItemStack(suit[i]).getMaxDamage() == new ItemStack(diamond[i]).getMaxDamage(), "piece " + i + " is diamond-level");
		}
		ServerPlayer p = gambit(helper);
		Gambit.setCharge(p, 10f);
		GambitMoves.walked(p, 0.4);
		float plain = Gambit.state(p).charge - 10f;
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(slots[i], new ItemStack(suit[i]));
		}
		helper.assertTrue(GambitSuitItem.fullSet(p), "the full set is on");
		Gambit.setCharge(p, 10f);
		GambitMoves.walked(p, 0.4);
		float suited = Gambit.state(p).charge - 10f;
		helper.assertTrue(Math.abs(suited / plain - GambitConfig.SUIT_CHARGE_MULT) < 0.02f, "x1.3 in the suit: " + plain + " -> " + suited);
		p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		helper.assertTrue(Gambit.chargeMultiplier(p) == 1f, "three pieces: no bonus");
		Gambit.revoke(p);
		helper.succeed();
	}

	/** One Shift move from a fresh Gambit at 100 charge: it goes off, costs what it says, starts its cooldown. */
	private static ServerPlayer shiftMove(GameTestHelper helper, String key, String cooldown, float cost) {
		ServerPlayer p = gambit(helper);
		Gambit.setCharge(p, 100f);
		helper.assertTrue(GambitMoves.use(p, key, true), "Shift+" + key + " goes off");
		helper.assertTrue(near(100f - Gambit.state(p).charge + 1f, cost + 1f), "Shift+" + key + " cost " + (100f - Gambit.state(p).charge));
		helper.assertTrue(Gambit.cooldownRemaining(p, cooldown) > 0, "Shift+" + key + " is cooling down");
		return p;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shiftRTapIsAFreePiercingCard(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		Gambit.setCharge(p, 100f);
		helper.assertTrue(GambitMoves.startHold(p, true), "Shift+R held");
		GambitMoves.releaseHold(p, true); // let go at once: the tap
		helper.assertTrue(Gambit.state(p).charge == 100f, "free");
		helper.assertTrue(Gambit.cooldownRemaining(p, GambitAbilityManager.PIERCE) > 0 && Gambit.cooldownRemaining(p, GambitAbilityManager.CARDS) == 0,
				"its own cooldown, not R's");
		helper.assertTrue(Gambit.state(p).move == com.projecthero.mod.gambit.data.GambitState.PIERCE, "the Piercing Card plays");
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shiftRHoldIsTheCardVolley(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		Gambit.setCharge(p, 100f);
		helper.assertTrue(GambitMoves.volley(p), "the volley goes");
		helper.assertTrue(near(100f - Gambit.state(p).charge, GambitConfig.VOLLEY_COST), "12 charge");
		helper.assertTrue(Gambit.state(p).move == com.projecthero.mod.gambit.data.GambitState.VOLLEY, "the Card Volley plays");
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shiftGSweepsAllRound(GameTestHelper helper) {
		ServerPlayer p = shiftMove(helper, GambitAbilityManager.STAFF, GambitAbilityManager.SWEEP, 0f);
		Zombie behind = zombie(helper, 2.5, 0.8); // behind him (he faces +z)
		Zombie front = zombie(helper, 2.5, 4.5);
		helper.assertTrue(GambitMoves.sweepHit(p) == 2, "both, front and back");
		helper.assertTrue(near(140f - behind.getHealth(), GambitConfig.SWEEP_DAMAGE) && near(140f - front.getHealth(), GambitConfig.SWEEP_DAMAGE),
				"12.5 each: " + (140f - behind.getHealth()) + ", " + (140f - front.getHealth()));
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shiftZIsTheHouseOfCards(GameTestHelper helper) {
		ServerPlayer p = shiftMove(helper, GambitAbilityManager.PICKUP, GambitAbilityManager.RING, GambitConfig.RING_COST);
		helper.assertTrue(Gambit.cooldownRemaining(p, GambitAbilityManager.PICKUP) == 0, "52 Pickup is still ready");
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shiftXVaultsBackwards(GameTestHelper helper) {
		ServerPlayer p = shiftMove(helper, GambitAbilityManager.VAULT, GambitAbilityManager.VAULT, GambitConfig.VAULT_COST);
		int angle = Gambit.state(p).moveArg;
		helper.assertTrue(Math.abs(Math.abs(angle) - 180) <= 1, "straight back: " + angle);
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shiftCIsTheAceOfSpades(GameTestHelper helper) {
		ServerPlayer p = shiftMove(helper, GambitAbilityManager.ROYAL, GambitAbilityManager.ACE, GambitConfig.ACE_COST);
		helper.assertTrue(Gambit.cooldownRemaining(p, GambitAbilityManager.ROYAL) == 0, "Royal Flush is still ready");
		Zombie z = zombie(helper, 2.5, 6.0);
		int cards = Gambit.state(p).cards;
		var card = GambitMoves.aceCard(p, z);
		helper.assertTrue(Gambit.state(p).cards == cards, "never counted for Lucky Draw");
		card.discard();
		helper.assertTrue(GambitConfig.ACE_DAMAGE == 30f, "30");
		Gambit.revoke(p);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shiftVIsAlwaysTheBlock(GameTestHelper helper) {
		ServerPlayer p = gambit(helper);
		Gambit.setCharge(p, 100f);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE, 3));
		p.setXRot(90f); // looking at the floor
		GambitMoves.use(p, GambitAbilityManager.OBJECT, true);
		helper.assertTrue(p.getMainHandItem().getCount() == 3, "the apple stays in his hand");
		Gambit.revoke(p);
		helper.succeed();
	}
}
