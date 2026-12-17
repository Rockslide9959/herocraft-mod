package com.projecthero.mod.gametest;

import com.projecthero.mod.dinocharge.DinoCharge;
import com.projecthero.mod.dinocharge.DinoChargeEntities;
import com.projecthero.mod.dinocharge.DinoChargeItems;
import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity;
import com.projecthero.mod.dinocharge.kit.RangerKit;
import com.projecthero.mod.dinocharge.temple.DinoTemplePiece;
import com.projecthero.mod.dinocharge.temple.DinoTempleWorldgen;
import com.projecthero.mod.dinocharge.temple.EnergemAltarBlock;
import com.projecthero.mod.dinocharge.temple.EnergemAltarBlockEntity;
import com.projecthero.mod.dinocharge.trial.EnergemTrial;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.dinocharge.Energem;
import com.projecthero.mod.dinocharge.RangerKitApi;
import com.projecthero.mod.dinocharge.RangerKits;
import com.projecthero.mod.dinocharge.RangerPhrases;
import com.projecthero.mod.dinocharge.Rangers;
import com.projecthero.mod.dinocharge.data.RangerState;
import com.projecthero.mod.miraculous.Kwami;
import com.projecthero.mod.miraculous.Miraculous;
import com.projecthero.mod.miraculous.data.MiraculousState;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Power Rangers Dino Charge: the wiring, Super Charge, bonding, moves, the Zord Strike, the temple, the Trial. v0.18.7: its own
 * power (no Miraculous core), no countdown, Super Charge cooldown, and the move from an old Miraculous save.
 */
public class DinoChargeGameTests implements FabricGameTest {
	private static final Energem[] RANGERS = Energem.values();

	@SuppressWarnings("removal")
	static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(2.5, 2.0, 2.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.setYHeadRot(0f);
		try {
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	/** A morphed Ranger facing +Z, the morph finished. */
	static ServerPlayer ranger(GameTestHelper helper, Energem k) {
		ServerPlayer p = player(helper);
		helper.assertTrue(Rangers.grant(p, k), k + " is granted");
		Rangers.transform(p);
		long now = helper.getLevel().getGameTime();
		Rangers.edit(p, n -> n.formChangeAt = now - 200L);
		helper.assertTrue(DinoCharge.morphed(p), "morphed");
		return p;
	}

	private static Zombie zombie(GameTestHelper helper, int x, int z) {
		Zombie e = helper.spawn(EntityType.ZOMBIE, new BlockPos(x, 2, z));
		e.setNoAi(true);
		return e;
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theFiveRangersAreWired(GameTestHelper helper) {
		helper.assertTrue(RangerPhrases.match("Dino Charger, ready! Energize!") == RangerPhrases.Spoken.TRANSFORM, "the call morphs");
		helper.assertTrue(RangerPhrases.match("Energize!") == RangerPhrases.Spoken.TRANSFORM, "the short call");
		helper.assertTrue(RangerPhrases.match("Power down!") == RangerPhrases.Spoken.DETRANSFORM, "the way back");
		helper.assertTrue(RangerPhrases.match("Megazord Formation!") == RangerPhrases.Spoken.MEGAZORD, "the Megazord call");
		for (com.projecthero.mod.miraculous.Kwami k : com.projecthero.mod.miraculous.Kwami.values()) {
			helper.assertTrue(Energem.byId(k.id) == null, k.id + ": no Energem left among the Kwami (v0.18.7)");
		}
		for (Energem k : RANGERS) {
			helper.assertTrue(DinoChargeItems.energemOf(k) != null, "an Energem item");
			RangerKitApi kit = RangerKits.of(k);
			helper.assertTrue(kit instanceof RangerKit, "a Ranger kit");
			for (AbilitySlot slot : new AbilitySlot[] { AbilitySlot.SLOT_1, AbilitySlot.SLOT_2, AbilitySlot.SLOT_3, AbilitySlot.SLOT_4, AbilitySlot.SLOT_5,
					AbilitySlot.SLOT_6 }) {
				String[] ids = kit.idsOf(slot);
				helper.assertTrue(ids.length == 2 && ids[0] != null && ids[1] != null, k + " has two moves on " + slot);
			}
			helper.assertTrue(kit.idsOf(AbilitySlot.SLOT_5)[1].equals(RangerKit.SUPER), "Shift+V is Super Charge");
		}
		helper.succeed();
	}

	/** v0.18.7 (user): "power rangers dont detransform unless they choose to" -- no countdown, no recharge; "Power down!" works. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
	public void theMorphHasNoTimer(GameTestHelper helper) {
		ServerPlayer p = ranger(helper, Energem.RED_ENERGEM);
		Rangers.edit(p, n -> n.formChangeAt = helper.getLevel().getGameTime() - 20L * 60 * 10); // ten minutes morphed
		Rangers.tick(p);
		helper.assertTrue(Rangers.transformed(p), "still morphed after ten minutes");
		RangerKits.of(Energem.RED_ENERGEM).handle(p, AbilitySlot.SLOT_5, true, true); // Super Charge does not start a countdown either
		helper.runAfterDelay(100, () -> {
			Rangers.tick(p);
			helper.assertTrue(Rangers.transformed(p), "no forced power-down");
			Rangers.detransform(p);
			helper.assertTrue(!Rangers.transformed(p), "Power down! works");
			Rangers.edit(p, n -> n.formChangeAt = helper.getLevel().getGameTime() - 200L);
			Rangers.transform(p);
			helper.assertTrue(Rangers.transformed(p), "and it morphs again at once (no 90 s recharge)");
			helper.succeed();
		});
	}

	/** v0.18.7: an old save with a Ranger in the Miraculous state moves over on join with nothing lost. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void anOldMiraculousSaveMigrates(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		MiraculousState old = new MiraculousState();
		old.hasPower = true;
		old.kwami = Energem.BLUE_ENERGEM.id;
		old.transformed = true;
		old.vals.put(DinoCharge.V_BOND, 2L);
		old.vals.put("dc_super_used", 1L);
		old.abilityReadyAt.put("blue_stego_shield", 12345L);
		p.setAttached(ModAttachments.MIRACULOUS_STATE, old);
		p.removeAttached(ModAttachments.RANGER_STATE);
		helper.assertTrue(Rangers.migrate(p), "it migrates");
		RangerState s = Rangers.state(p);
		helper.assertTrue(s.hasPower && Energem.BLUE_ENERGEM.id.equals(s.energem), "the same Ranger");
		helper.assertTrue(s.transformed, "still morphed");
		helper.assertTrue(s.val(DinoCharge.V_BOND) == 2L, "Team Bond kept");
		helper.assertTrue(s.val("dc_super_used") == 0L, "the old once-a-morph flag dropped");
		helper.assertTrue(s.abilityReadyAt.getOrDefault("blue_stego_shield", 0L) == 12345L, "cooldowns kept");
		helper.assertTrue(!Miraculous.hasPower(p), "no Miraculous left behind");
		helper.assertTrue(!Rangers.migrate(p), "and only once");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void superChargeHasItsOwnCooldown(GameTestHelper helper) {
		ServerPlayer p = ranger(helper, Energem.GREEN_ENERGEM);
		RangerKitApi kit = RangerKits.of(Energem.GREEN_ENERGEM);
		helper.assertTrue(Math.abs(DinoCharge.damageScale(p) - 1f) < 1.0e-4f, "plain damage first");
		long now = helper.getLevel().getGameTime();
		kit.handle(p, AbilitySlot.SLOT_5, true, true);
		helper.assertTrue(DinoCharge.superCharged(p), "Super Charge on");
		helper.assertTrue(Math.abs(DinoCharge.damageScale(p) - DinoCharge.SUPER_DAMAGE) < 1.0e-4f, "+25%");
		long until = Rangers.state(p).val(DinoCharge.V_SUPER_UNTIL);
		helper.assertTrue(until - now == DinoCharge.SUPER_TICKS, "45 s");
		kit.handle(p, AbilitySlot.SLOT_5, true, true);
		helper.assertTrue(Rangers.state(p).val(DinoCharge.V_SUPER_UNTIL) == until, "a second press does not restart it");
		int cd = Rangers.cooldownRemaining(p, RangerKit.SUPER);
		helper.assertTrue(cd == DinoCharge.SUPER_TICKS + DinoCharge.SUPER_COOLDOWN_TICKS, "then 3 minutes after it ends: " + cd);
		// it ends: still on cooldown, so pressing again does nothing
		Rangers.edit(p, n -> n.vals.put(DinoCharge.V_SUPER_UNTIL, helper.getLevel().getGameTime() - 1L));
		kit.handle(p, AbilitySlot.SLOT_5, true, true);
		helper.assertTrue(!DinoCharge.superCharged(p), "refused while it cools down");
		// cooldown over: it comes again, in the same morph
		Rangers.edit(p, n -> n.abilityReadyAt.put(RangerKit.SUPER, helper.getLevel().getGameTime() - 1L));
		kit.handle(p, AbilitySlot.SLOT_5, true, true);
		helper.assertTrue(DinoCharge.superCharged(p), "again after the cooldown, without powering down");
		helper.succeed();
	}

	/** User: an Energem bonds only with someone who passed its Trial. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void anUnbondedEnergemRefuses(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		ItemStack gem = new ItemStack(DinoChargeItems.PINK_ENERGEM);
		p.setItemInHand(InteractionHand.MAIN_HAND, gem);
		gem.getItem().use(helper.getLevel(), p, InteractionHand.MAIN_HAND);
		helper.assertTrue(DinoCharge.ranger(p) == null, "refused while unbonded");
		DinoChargeItems.bond(gem, p);
		gem.getItem().use(helper.getLevel(), p, InteractionHand.MAIN_HAND);
		helper.assertTrue(DinoCharge.ranger(p) == Energem.PINK_ENERGEM, "bonded: it answers");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void instantMovesLand(GameTestHelper helper) {
		Object[][] cases = { { Energem.RED_ENERGEM, AbilitySlot.SLOT_4, false }, { Energem.BLUE_ENERGEM, AbilitySlot.SLOT_2, false },
				{ Energem.BLACK_ENERGEM, AbilitySlot.SLOT_2, false }, { Energem.PINK_ENERGEM, AbilitySlot.SLOT_2, false } };
		for (Object[] c : cases) {
			Energem k = (Energem) c[0];
			ServerPlayer p = ranger(helper, k);
			Zombie z = zombie(helper, 2, 4);
			float hp = z.getHealth();
			RangerKits.of(k).handle(p, (AbilitySlot) c[1], true, (Boolean) c[2]);
			helper.assertTrue(z.getHealth() < hp, k + " " + c[1] + " lands");
			z.discard();
			Rangers.revoke(p);
		}
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void hitsAreCappedAndBossesCappedHarder(GameTestHelper helper) {
		helper.assertTrue(DinoCharge.MAX_HIT == 30f && DinoCharge.MAX_HIT_SUPER == 36f, "the City-tier caps");
		ServerPlayer p = ranger(helper, Energem.RED_ENERGEM);
		helper.assertTrue(DinoCharge.maxHit(p) == 30f, "30 normally");
		RangerKits.of(Energem.RED_ENERGEM).handle(p, AbilitySlot.SLOT_5, true, true);
		helper.assertTrue(DinoCharge.maxHit(p) == 36f, "36 in Super Charge");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theZordStrikeHitsAndCoolsDown(GameTestHelper helper) {
		ServerPlayer p = ranger(helper, Energem.PINK_ENERGEM);
		Zombie z = zombie(helper, 2, 5);
		float hp = z.getHealth();
		((RangerKit) RangerKits.of(Energem.PINK_ENERGEM)).zordStrike(p);
		var zords = helper.getLevel().getEntitiesOfClass(ZordStrikeEntity.class, p.getBoundingBox().inflate(6));
		helper.assertTrue(zords.size() == 1 && zords.get(0).kind() == ZordStrikeEntity.Kind.TRICERA, "the Tricera Zord appears");
		helper.assertTrue(ZordStrikeEntity.Kind.TRICERA.life() >= 40, "it stays twice as long (v0.18.7)");
		((RangerKit) RangerKits.of(Energem.PINK_ENERGEM)).zordStrike(p);
		helper.assertTrue(helper.getLevel().getEntitiesOfClass(ZordStrikeEntity.class, p.getBoundingBox().inflate(6)).size() == 1, "then a cooldown");
		helper.assertTrue(Rangers.transformed(p), "and no countdown");
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(z.getHealth() < hp, "the charge hits");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theTempleBuilds(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		// far from every other test (the temple is 27 blocks across)
		BlockPos base = helper.absolutePos(BlockPos.ZERO);
		int x = base.getX() + 4000, z = base.getZ() + 4000;
		DinoTemplePiece piece = DinoTemplePiece.buildAt(level, x, 120, z, false, 2);
		BlockState altar = level.getBlockState(piece.altarPos());
		helper.assertTrue(altar.getBlock() instanceof EnergemAltarBlock, "the altar is in the chamber");
		helper.assertTrue(DinoTempleWorldgen.rangerOf(altar) == Energem.BLUE_ENERGEM, "holding the rolled Energem");
		helper.assertTrue(level.getBlockEntity(piece.altarPos()) instanceof EnergemAltarBlockEntity be && be.entrance() != null, "it knows the doorway");
		int sand = 0;
		for (int dx = -9; dx <= 9; dx++) {
			for (int dz = -9; dz <= 9; dz++) {
				if (level.getBlockState(piece.center().offset(dx, -7, dz)).is(Blocks.SUSPICIOUS_SAND)) {
					sand++;
				}
			}
		}
		helper.assertTrue(sand == DinoTemplePiece.suspiciousCount() && sand >= 10, "suspicious sand in the gallery floor: " + sand);
		helper.assertTrue(level.getBlockState(piece.center().offset(9, -6, 8)).is(Blocks.TRIPWIRE), "the visible tripwire");
		helper.assertTrue(level.getBlockState(piece.center().offset(7, -5, 8)).is(Blocks.DISPENSER), "the arrow trap");
		helper.assertTrue(level.getBlockState(piece.center().offset(-9, -6, -9)).is(Blocks.CHEST), "a gallery chest");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
	public void protectingTheMessengerBondsTheEnergem(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		BlockPos altar = helper.absolutePos(new BlockPos(5, 2, 5));
		helper.getLevel().setBlock(altar, DinoTempleWorldgen.ALTAR.defaultBlockState().setValue(EnergemAltarBlock.COLOR, 2), 3);
		EnergemAltarBlockEntity be = (EnergemAltarBlockEntity) helper.getLevel().getBlockEntity(altar);
		helper.assertTrue(EnergemTrial.startQuest(p, helper.getLevel(), altar, Energem.BLUE_ENERGEM, be) != null, "the quest starts");
		helper.assertTrue(!helper.getLevel().getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(10)).isEmpty(), "the Messenger appears");
		EnergemTrial.forceWin(p);
		helper.runAfterDelay(5, () -> {
			helper.assertTrue(DinoCharge.ranger(p) == Energem.BLUE_ENERGEM, "the Energem bonds");
			helper.assertTrue(helper.getLevel().getBlockState(altar).getValue(EnergemAltarBlock.PHASE) == EnergemAltarBlock.EMPTY, "the altar is spent");
			helper.assertTrue(EnergemTrial.questOf(p) == null, "the quest is over");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
	public void theTrialFailsWhenTheMessengerFalls(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		BlockPos altar = helper.absolutePos(new BlockPos(5, 2, 5));
		helper.getLevel().setBlock(altar, DinoTempleWorldgen.ALTAR.defaultBlockState().setValue(EnergemAltarBlock.COLOR, 0), 3);
		EnergemAltarBlockEntity be = (EnergemAltarBlockEntity) helper.getLevel().getBlockEntity(altar);
		helper.assertTrue(EnergemTrial.startQuest(p, helper.getLevel(), altar, Energem.RED_ENERGEM, be) != null, "the quest starts");
		for (Villager v : helper.getLevel().getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(10), v -> v.getTags().contains("projecthero_messenger"))) {
			v.kill();
		}
		helper.runAfterDelay(5, () -> {
			helper.assertTrue(EnergemTrial.questOf(p) == null, "the quest is over");
			helper.assertTrue(DinoCharge.ranger(p) == null, "no Energem");
			helper.assertTrue(be.fails() == 1, "a failed run counts");
			helper.assertTrue(helper.getLevel().getEntitiesOfClass(com.projecthero.mod.dinocharge.entity.VivixEntity.class, p.getBoundingBox().inflate(30))
					.isEmpty(), "no Vivix left behind");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void vivixAreRegistered(GameTestHelper helper) {
		var v = DinoChargeEntities.VIVIX.create(helper.getLevel());
		helper.assertTrue(v != null && v.getMaxHealth() == 20f, "a Vivix has 20 health");
		v.makeBrute();
		helper.assertTrue(v.brute() && v.getMaxHealth() == 60f, "a Brute has 60");
		helper.succeed();
	}

	/**
	 * v0.18.7 review: a throw at eye height hits the creature's body. {@code RangerCombat.around} measured to the feet, so the Dino
	 * Spike Throw and the Chopper Boomerang only hit when they passed within about 0.3 blocks of a creature's feet.
	 */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void eyeHeightThrowsHitTheBody(GameTestHelper helper) {
		ServerPlayer p = ranger(helper, Energem.RED_ENERGEM);
		Zombie z = helper.spawn(EntityType.ZOMBIE, new BlockPos(4, 2, 4));
		z.setNoAi(true);
		Vec3 chest = z.position().add(0.0, 1.6, 0.9); // the spear's path at eye height, 0.9 in front of it
		helper.assertTrue(com.projecthero.mod.dinocharge.RangerCombat.around(p, chest, 1.3).contains(z), "the spear at chest height hits it");
		helper.assertFalse(com.projecthero.mod.dinocharge.RangerCombat.around(p, z.position().add(0.0, 4.0, 0.0), 1.3).contains(z),
				"but not when it flies 2 blocks over its head");
		helper.assertTrue(com.projecthero.mod.dinocharge.RangerCombat.around(p, z.position().add(2.5, 0.0, 0.0), 3.0).contains(z),
				"a ground burst still reaches 3 blocks");
		helper.succeed();
	}
}
