package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.SaiyanTestKit.player;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.item.SaiyanBloodRecipe;
import com.projecthero.mod.saiyan.item.SaiyanItems;
import com.projecthero.mod.saiyan.trial.VegetaEntity;
import com.projecthero.mod.saiyan.trial.VegetaScenes;
import com.projecthero.mod.saiyan.trial.VegetaTrial;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: Saiyan Blood's new recipe (the Golden Apple in the centre, the ring in any order) and Vegeta's trial: the bottle taken in
 * the intro, refusals (no safe spot, a second trial), the win (65 damage in 25 s: the power and the glass bottle), the loss (time up: the
 * bottle gone, no power; dying too), the 40% dodge as a ratio over many hits, and only the trial player's hits counting.
 */
public class VegetaTrialGameTests implements FabricGameTest {
	/** A stone floor across the test (y 1) with air over it, and a player on it at the near edge facing +z. */
	private static ServerPlayer onFloor(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
				for (int y = 2; y < 5; y++) {
					helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
				}
			}
		}
		ServerPlayer p = player(helper);
		Vec3 at = helper.absoluteVec(new Vec3(4.0, 2.0, 1.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.setYHeadRot(0f);
		p.yBodyRot = 0f;
		return p;
	}

	private static List<ItemStack> grid(String rows) {
		List<ItemStack> out = new ArrayList<>();
		for (char c : rows.replace(" ", "").toCharArray()) {
			out.add(switch (c) {
				case 'A' -> new ItemStack(Items.GOLDEN_APPLE);
				case 'P' -> new ItemStack(Items.BLAZE_POWDER);
				case 'I' -> new ItemStack(Items.GOLD_INGOT);
				case 'D' -> new ItemStack(Items.DIAMOND);
				case 'T' -> new ItemStack(Items.GHAST_TEAR);
				case 'B' -> new ItemStack(Items.GLASS_BOTTLE);
				case 'S' -> new ItemStack(Items.STONE);
				default -> ItemStack.EMPTY;
			});
		}
		return out;
	}

	private static boolean crafts(GameTestHelper helper, String rows) {
		ServerLevel level = helper.getLevel();
		CraftingInput in = CraftingInput.of(3, 3, grid(rows));
		return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, in, level)
				.map(h -> h.value().assemble(in, level.registryAccess()).is(SaiyanItems.SAIYAN_BLOOD)).orElse(false);
	}

	private static int bloods(ServerPlayer p) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (s.is(SaiyanItems.SAIYAN_BLOOD)) {
				n += s.getCount();
			}
		}
		return n;
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void saiyanBloodTakesTheAppleInTheCentreAndTheRingInAnyOrder(GameTestHelper helper) {
		for (String ok : new String[] { "IPI TAB .D.", "PIT .AI DB.", "..I BAD TPI", "DTB IA. P.I", "BD. TAP II." }) {
			helper.assertTrue(SaiyanBloodRecipe.matchesGrid(grid(ok)), "the ring in any order: " + ok);
			helper.assertTrue(crafts(helper, ok), "the crafting table makes Saiyan Blood from " + ok);
		}
		for (String no : new String[] { "AIP .TI DB.", "IPI T.B ADB", "IAI PBP .D.", "IPI .AB .D.", "IPI TAB SD.", "IPI TAB DD.", "IPI TAB .DB" }) {
			helper.assertTrue(!SaiyanBloodRecipe.matchesGrid(grid(no)), "not Saiyan Blood: " + no);
			helper.assertTrue(!crafts(helper, no), "the table makes no Saiyan Blood from " + no + " (the old recipe, the apple off-centre, missing or extra items)");
		}
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
	public void drinkingStartsTheIntroAndVegetaTakesTheBottle(GameTestHelper helper) {
		ServerPlayer p = onFloor(helper);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SaiyanItems.SAIYAN_BLOOD, 2));
		helper.assertTrue(VegetaTrial.begin(p, InteractionHand.MAIN_HAND) == VegetaTrial.Result.STARTED, "the trial starts");
		helper.assertTrue(Cinematics.playing(p) && VegetaScenes.INTRO.id.equals(Cinematics.scene(p)), "the intro cutscene plays");
		helper.assertTrue(bloods(p) == 2, "nothing taken yet");
		helper.runAfterDelay(VegetaScenes.I_SNATCH + 3, () -> {
			VegetaEntity v = VegetaTrial.vegeta(p);
			helper.assertTrue(v != null, "Vegeta is there");
			helper.assertTrue(bloods(p) == 1, "he took one bottle: " + bloods(p));
			helper.assertTrue(v.getItemBySlot(EquipmentSlot.MAINHAND).is(SaiyanItems.SAIYAN_BLOOD), "and holds it");
			helper.assertTrue(!Saiyan.hasPower(p), "no power yet");
			Cinematics.stop(p); // cut short after the snatch: lost, nothing else taken
			helper.assertTrue(!VegetaTrial.active(p) && bloods(p) == 1, "cut short: the trial ends, the other bottle stays");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void noSafeSpotRefusesAndKeepsTheBottle(GameTestHelper helper) {
		ServerPlayer p = onFloor(helper);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SaiyanItems.SAIYAN_BLOOD));
		BlockPos feet = BlockPos.containing(p.position());
		helper.getLevel().setBlockAndUpdate(feet, Blocks.WATER.defaultBlockState());
		helper.assertTrue(VegetaTrial.begin(p, InteractionHand.MAIN_HAND) == VegetaTrial.Result.UNSAFE, "in water: refused");
		helper.getLevel().setBlockAndUpdate(feet, Blocks.AIR.defaultBlockState());
		p.teleportTo(p.getX(), p.getY() + 3, p.getZ());
		helper.assertTrue(VegetaTrial.begin(p, InteractionHand.MAIN_HAND) == VegetaTrial.Result.UNSAFE, "mid-air: refused");
		helper.assertTrue(!VegetaTrial.active(p) && !Cinematics.playing(p) && bloods(p) == 1, "nothing starts, the bottle stays");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 400)
	public void sixtyFiveDamageWinsThePower(GameTestHelper helper) {
		ServerPlayer p = onFloor(helper);
		helper.assertTrue(VegetaTrial.startFightForTest(p), "the fight starts");
		helper.assertTrue(VegetaTrial.GOAL == 65f && VegetaTrial.FIGHT_TICKS == 25 * 20 && VegetaTrial.DODGE == 0.4f,
				"v0.18.7 (user): 65 damage in 25 seconds, 40% dodged");
		for (int i = 0; i < 100 && VegetaTrial.dealt(p) < VegetaTrial.GOAL; i++) {
			VegetaTrial.landForTest(p, 12.5f);
		}
		helper.assertTrue(VegetaTrial.dealt(p) >= VegetaTrial.GOAL && !Saiyan.hasPower(p), "65 counted, not granted yet (the scene first)");
		helper.succeedWhen(() -> {
			helper.assertTrue(Saiyan.hasPower(p), "won: a Saiyan");
			helper.assertTrue(!VegetaTrial.active(p), "the trial is over");
			helper.assertTrue(p.getInventory().contains(new ItemStack(Items.GLASS_BOTTLE)), "the empty bottle comes back");
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 300)
	public void timeUpLosesTheBottle(GameTestHelper helper) {
		ServerPlayer p = onFloor(helper);
		helper.assertTrue(VegetaTrial.startFightForTest(p), "the fight starts");
		VegetaTrial.landForTest(p, 10f);
		VegetaEntity v = VegetaTrial.vegeta(p);
		VegetaTrial.timeUpForTest(p);
		helper.succeedWhen(() -> {
			helper.assertTrue(!VegetaTrial.active(p), "time up: over");
			helper.assertTrue(!Saiyan.hasPower(p) && bloods(p) == 0, "no power, no bottle");
			helper.assertTrue(v == null || v.isRemoved(), "he left");
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void dyingFailsTheTrial(GameTestHelper helper) {
		ServerPlayer p = onFloor(helper);
		helper.assertTrue(VegetaTrial.startFightForTest(p), "the fight starts");
		p.kill();
		helper.runAfterDelay(3, () -> {
			helper.assertTrue(!VegetaTrial.active(p) && !Saiyan.hasPower(p), "died: failed, no power");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void fortyPercentOfHitsAreDodged(GameTestHelper helper) {
		ServerPlayer p = onFloor(helper);
		helper.assertTrue(VegetaTrial.startFightForTest(p), "the fight starts");
		int n = 2000, dodged = 0;
		for (int i = 0; i < n; i++) {
			if (VegetaTrial.landForTest(p, 0.001f)) {
				dodged++;
			}
		}
		float ratio = dodged / (float) n;
		helper.assertTrue(ratio > 0.36f && ratio < 0.44f, "about 40% dodged: " + ratio);
		helper.assertTrue(VegetaTrial.dodges(p) + VegetaTrial.hits(p) == n, "every hit is a dodge or counted");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void oneTrialAndOnlyTheTrialPlayersHitsCount(GameTestHelper helper) {
		ServerPlayer p = onFloor(helper);
		ServerPlayer other = player(helper);
		helper.assertTrue(VegetaTrial.startFightForTest(p), "the fight starts");
		int before = VegetaTrial.count();
		helper.assertTrue(!VegetaTrial.startFightForTest(p), "a second trial for the same player is refused");
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SaiyanItems.SAIYAN_BLOOD));
		helper.assertTrue(VegetaTrial.begin(p, InteractionHand.MAIN_HAND) == VegetaTrial.Result.BUSY, "drinking again mid-trial: busy");
		helper.assertTrue(VegetaTrial.count() == before && bloods(p) == 1, "still one trial, the bottle kept");
		VegetaEntity v = VegetaTrial.vegeta(p);
		v.hurt(other.damageSources().playerAttack(other), 20f);
		helper.assertTrue(VegetaTrial.dealt(p) == 0f && VegetaTrial.hits(p) + VegetaTrial.dodges(p) == 0, "another player's hit does nothing");
		v.hurt(p.damageSources().playerAttack(p), 6f);
		helper.assertTrue(VegetaTrial.hits(p) + VegetaTrial.dodges(p) == 1, "the trial player's hit is counted (or dodged)");
		v.hurt(p.damageSources().playerAttack(p), 6f);
		helper.assertTrue(VegetaTrial.hits(p) + VegetaTrial.dodges(p) == 1, "a second hit in the same instant isn't");
		helper.assertTrue(v.isAlive() && v.getHealth() == v.getMaxHealth(), "he never loses health");
		helper.succeed();
	}
}
