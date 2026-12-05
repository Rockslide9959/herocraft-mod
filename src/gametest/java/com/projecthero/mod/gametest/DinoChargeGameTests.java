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
import com.projecthero.mod.miraculous.Kwami;
import com.projecthero.mod.miraculous.KwamiKit;
import com.projecthero.mod.miraculous.Miraculous;
import com.projecthero.mod.miraculous.MiraculousKits;
import com.projecthero.mod.miraculous.MiraculousPhrases;
import com.projecthero.mod.miraculous.MiraculousSequence;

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

/** v0.18.2 Power Rangers Dino Charge: the wiring, the 90 s recharge, Super Charge, bonding, moves, the Zord, the temple, the Trial. */
public class DinoChargeGameTests implements FabricGameTest {
	private static final Kwami[] RANGERS = { Kwami.RED_ENERGEM, Kwami.BLACK_ENERGEM, Kwami.BLUE_ENERGEM, Kwami.GREEN_ENERGEM, Kwami.PINK_ENERGEM };

	@SuppressWarnings("removal")
	private static ServerPlayer player(GameTestHelper helper) {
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
	private static ServerPlayer ranger(GameTestHelper helper, Kwami k) {
		ServerPlayer p = player(helper);
		helper.assertTrue(Miraculous.grant(p, k), k + " is granted");
		Miraculous.transform(p);
		long now = helper.getLevel().getGameTime();
		Miraculous.edit(p, n -> n.formChangeAt = now - 200L);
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
		for (Kwami k : RANGERS) {
			helper.assertTrue(k.ranger(), k + " is a Ranger");
			helper.assertTrue(MiraculousPhrases.match(k, "Dino Charger, ready! Energize!") == MiraculousPhrases.Spoken.TRANSFORM, "the call morphs " + k);
			helper.assertTrue(MiraculousPhrases.match(k, "Energize!") == MiraculousPhrases.Spoken.TRANSFORM, "the short call");
			helper.assertTrue(MiraculousPhrases.match(k, "Power down!") == MiraculousPhrases.Spoken.DETRANSFORM, "the way back");
			helper.assertTrue(Miraculous.foodOf(k) == Items.AIR, "no food");
			helper.assertTrue(MiraculousSequence.of(k) == null, "no long scene");
			helper.assertTrue(DinoChargeItems.energemOf(k) != null, "an Energem item");
			KwamiKit kit = MiraculousKits.of(k);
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

	/** User: the Chargers recharge after 90 seconds. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theChargerRechargesInNinetySeconds(GameTestHelper helper) {
		ServerPlayer p = ranger(helper, Kwami.RED_ENERGEM);
		long now = helper.getLevel().getGameTime();
		Miraculous.detransform(p, false);
		helper.assertTrue(Miraculous.state(p).hungry, "the Charger is spent");
		helper.assertTrue(Miraculous.state(p).val(DinoCharge.V_RECHARGE_AT) - now == DinoCharge.RECHARGE_TICKS, "90 s to recharge");
		Miraculous.transform(p);
		helper.assertTrue(!Miraculous.transformed(p), "no morphing while it recharges");
		Miraculous.edit(p, n -> {
			n.vals.put(DinoCharge.V_RECHARGE_AT, now - 1L);
			n.formChangeAt = now - 200L;
		});
		helper.assertTrue(DinoCharge.rechargeDone(p, Miraculous.state(p)), "the time is up");
		helper.runAfterDelay(3, () -> {
			if (Miraculous.state(p).hungry) {
				Miraculous.tick(p); // (in case the mock player was not ticked)
			}
			helper.assertTrue(!Miraculous.state(p).hungry, "recharged by time, no food");
			Miraculous.edit(p, n -> n.formChangeAt = helper.getLevel().getGameTime() - 200L);
			Miraculous.transform(p);
			helper.assertTrue(Miraculous.transformed(p), "and it morphs again");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void superChargeIsOnceAMorph(GameTestHelper helper) {
		ServerPlayer p = ranger(helper, Kwami.GREEN_ENERGEM);
		KwamiKit kit = MiraculousKits.of(Kwami.GREEN_ENERGEM);
		helper.assertTrue(Math.abs(DinoCharge.damageScale(p) - 1f) < 1.0e-4f, "plain damage first");
		kit.handle(p, AbilitySlot.SLOT_5, true, true);
		helper.assertTrue(DinoCharge.superCharged(p), "Super Charge on");
		helper.assertTrue(Math.abs(DinoCharge.damageScale(p) - DinoCharge.SUPER_DAMAGE) < 1.0e-4f, "+25%");
		helper.assertTrue(Miraculous.countdownLeft(p) > 0, "it starts the countdown");
		long until = Miraculous.state(p).val(DinoCharge.V_SUPER_UNTIL);
		kit.handle(p, AbilitySlot.SLOT_5, true, true);
		helper.assertTrue(Miraculous.state(p).val(DinoCharge.V_SUPER_UNTIL) == until, "a second press does not restart it");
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
		helper.assertTrue(DinoCharge.ranger(p) == Kwami.PINK_ENERGEM, "bonded: it answers");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void instantMovesLand(GameTestHelper helper) {
		Object[][] cases = { { Kwami.RED_ENERGEM, AbilitySlot.SLOT_4, false }, { Kwami.BLUE_ENERGEM, AbilitySlot.SLOT_2, false },
				{ Kwami.BLACK_ENERGEM, AbilitySlot.SLOT_2, false }, { Kwami.PINK_ENERGEM, AbilitySlot.SLOT_2, false } };
		for (Object[] c : cases) {
			Kwami k = (Kwami) c[0];
			ServerPlayer p = ranger(helper, k);
			Zombie z = zombie(helper, 2, 4);
			float hp = z.getHealth();
			MiraculousKits.of(k).handle(p, (AbilitySlot) c[1], true, (Boolean) c[2]);
			helper.assertTrue(z.getHealth() < hp, k + " " + c[1] + " lands");
			z.discard();
			Miraculous.revoke(p);
		}
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void hitsAreCappedAndBossesCappedHarder(GameTestHelper helper) {
		helper.assertTrue(DinoCharge.MAX_HIT == 30f && DinoCharge.MAX_HIT_SUPER == 36f, "the City-tier caps");
		ServerPlayer p = ranger(helper, Kwami.RED_ENERGEM);
		helper.assertTrue(DinoCharge.maxHit(p) == 30f, "30 normally");
		MiraculousKits.of(Kwami.RED_ENERGEM).handle(p, AbilitySlot.SLOT_5, true, true);
		helper.assertTrue(DinoCharge.maxHit(p) == 36f, "36 in Super Charge");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theZordStrikeComesOnceAndHits(GameTestHelper helper) {
		ServerPlayer p = ranger(helper, Kwami.PINK_ENERGEM);
		Zombie z = zombie(helper, 2, 5);
		float hp = z.getHealth();
		MiraculousKits.of(Kwami.PINK_ENERGEM).handle(p, AbilitySlot.SLOT_4, true, true);
		var zords = helper.getLevel().getEntitiesOfClass(ZordStrikeEntity.class, p.getBoundingBox().inflate(6));
		helper.assertTrue(zords.size() == 1 && zords.get(0).kind() == ZordStrikeEntity.Kind.TRICERA, "the Tricera Zord appears");
		helper.assertTrue(Miraculous.countdownLeft(p) > 0, "the countdown starts");
		MiraculousKits.of(Kwami.PINK_ENERGEM).handle(p, AbilitySlot.SLOT_4, true, true);
		helper.assertTrue(helper.getLevel().getEntitiesOfClass(ZordStrikeEntity.class, p.getBoundingBox().inflate(6)).size() == 1, "only once a morph");
		helper.runAfterDelay(12, () -> {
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
		helper.assertTrue(DinoTempleWorldgen.rangerOf(altar) == Kwami.BLUE_ENERGEM, "holding the rolled Energem");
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
		helper.assertTrue(EnergemTrial.startQuest(p, helper.getLevel(), altar, Kwami.BLUE_ENERGEM, be) != null, "the quest starts");
		helper.assertTrue(!helper.getLevel().getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(10)).isEmpty(), "the Messenger appears");
		EnergemTrial.forceWin(p);
		helper.runAfterDelay(5, () -> {
			helper.assertTrue(DinoCharge.ranger(p) == Kwami.BLUE_ENERGEM, "the Energem bonds");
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
		helper.assertTrue(EnergemTrial.startQuest(p, helper.getLevel(), altar, Kwami.RED_ENERGEM, be) != null, "the quest starts");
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
		helper.assertTrue(v != null && v.getMaxHealth() == 30f, "a Vivix has 30 health");
		v.makeBrute();
		helper.assertTrue(v.brute() && v.getMaxHealth() == 90f, "a Brute has 90");
		helper.succeed();
	}
}
