package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.SaiyanTestKit.near;
import static com.projecthero.mod.gametest.SaiyanTestKit.saiyan;

import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanConfig;
import com.projecthero.mod.saiyan.item.SaiyanOutfitItem;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.2 Goku and Vegeta outfits, play-test round: no headpieces, and a full set (top, trousers, boots, mixed is fine) makes Ki
 * regenerate and charge 30% faster. Every check measures one {@link Saiyan#tick} step (it runs once a game tick whoever calls it, so
 * each step gets its own pair of ticks), never a total over time.
 */
public class SaiyanOutfitGameTests implements FabricGameTest {

	private static ItemStack piece(String id) {
		return new ItemStack(BuiltInRegistries.ITEM.get(com.projecthero.mod.ProjectHeroMod.id(id)));
	}

	private static void wear(ServerPlayer p, String chest, String legs, String feet) {
		p.setItemSlot(EquipmentSlot.CHEST, chest == null ? ItemStack.EMPTY : piece(chest));
		p.setItemSlot(EquipmentSlot.LEGS, legs == null ? ItemStack.EMPTY : piece(legs));
		p.setItemSlot(EquipmentSlot.FEET, feet == null ? ItemStack.EMPTY : piece(feet));
	}

	/** Wears {@code set} at tick {@code at}, then puts the Ki one tick adds (from 50, under the 100 bar) into {@code out}. */
	private static void step(GameTestHelper helper, ServerPlayer p, int at, String[] set, float[] out, int slot) {
		float[] before = { 0f };
		helper.runAfterDelay(at, () -> {
			wear(p, set[0], set[1], set[2]);
			Saiyan.tick(p);
			Saiyan.setKi(p, 50f);
			before[0] = Saiyan.ki(p);
		});
		helper.runAfterDelay(at + 1, () -> {
			Saiyan.tick(p);
			out[slot] = Saiyan.ki(p) - before[0];
		});
	}

	private static final String[] NONE = { null, null, null };
	private static final String[] TWO = { "goku_outfit_chestplate", "goku_outfit_leggings", null };
	private static final String[] GOKU = { "goku_outfit_chestplate", "goku_outfit_leggings", "goku_outfit_boots" };
	private static final String[] MIXED = { "vegeta_outfit_chestplate", "goku_outfit_leggings", "vegeta_outfit_boots" };
	private static final String[] VEGETA = { "vegeta_outfit_chestplate", "vegeta_outfit_leggings", "vegeta_outfit_boots" };

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void thereAreNoHeadpieces(GameTestHelper helper) {
		for (String o : new String[] { "goku", "vegeta" }) {
			helper.assertFalse(BuiltInRegistries.ITEM.containsKey(com.projecthero.mod.ProjectHeroMod.id(o + "_outfit_helmet")), o + " has no headpiece");
			for (String t : new String[] { "chestplate", "leggings", "boots" }) {
				helper.assertTrue(piece(o + "_outfit_" + t).getItem() instanceof SaiyanOutfitItem, o + " " + t + " exists");
			}
		}
		helper.assertTrue(SaiyanOutfitItem.ALL.size() == 6, "six pieces, got " + SaiyanOutfitItem.ALL.size());
		helper.assertTrue(Math.abs(SaiyanConfig.OUTFIT_KI_BONUS - 1.3f) < 1e-4, "the bonus is 30%");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 60)
	public void aFullSetRegeneratesKi30PercentFaster(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		float[] got = new float[4];
		step(helper, p, 2, NONE, got, 0);
		step(helper, p, 6, TWO, got, 1);
		step(helper, p, 10, GOKU, got, 2);
		step(helper, p, 14, MIXED, got, 3);
		helper.runAfterDelay(18, () -> {
			near(helper, got[0], SaiyanConfig.KI_REGEN / 20f, 0.005, "Base regen without the outfit");
			near(helper, got[1], got[0], 0.005, "two pieces give nothing");
			near(helper, got[2] / got[0], SaiyanConfig.OUTFIT_KI_BONUS, 0.02, "Goku's full set");
			near(helper, got[3] / got[0], SaiyanConfig.OUTFIT_KI_BONUS, 0.02, "a mixed set counts");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 60)
	public void aFullSetChargesKi30PercentFaster(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Saiyan.setCharging(p, true);
		helper.assertTrue(Saiyan.charging(p), "charging");
		float[] got = new float[2];
		step(helper, p, 2, NONE, got, 0);
		step(helper, p, 6, VEGETA, got, 1);
		helper.runAfterDelay(10, () -> {
			near(helper, got[0], SaiyanConfig.CHARGE_RATE / 20f, 0.005, "the charge without the outfit");
			near(helper, got[1] / got[0], SaiyanConfig.OUTFIT_KI_BONUS, 0.02, "Vegeta's full set");
			Saiyan.setCharging(p, false);
			helper.succeed();
		});
	}
}
