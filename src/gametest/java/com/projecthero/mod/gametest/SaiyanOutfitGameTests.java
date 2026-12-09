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
 * regenerate and charge 30% faster. Every check measures one {@link Saiyan#tick} step, never a total over time.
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

	/** The Ki one tick adds, from 100. */
	private static float step(ServerPlayer p) {
		Saiyan.setKi(p, 100f);
		float before = Saiyan.ki(p);
		Saiyan.tick(p);
		return Saiyan.ki(p) - before;
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void thereAreNoHeadpieces(GameTestHelper helper) {
		for (String o : new String[] { "goku", "vegeta" }) {
			helper.assertFalse(BuiltInRegistries.ITEM.containsKey(com.projecthero.mod.ProjectHeroMod.id(o + "_outfit_helmet")), o + " has no headpiece");
			for (String t : new String[] { "chestplate", "leggings", "boots" }) {
				helper.assertTrue(piece(o + "_outfit_" + t).getItem() instanceof SaiyanOutfitItem, o + " " + t + " exists");
			}
		}
		helper.assertTrue(SaiyanOutfitItem.ALL.size() == 6, "six pieces, got " + SaiyanOutfitItem.ALL.size());
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aFullSetRegeneratesKi30PercentFaster(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		float bare = step(p);
		near(helper, bare, SaiyanConfig.KI_REGEN / 20f, 0.005, "Base regen without the outfit");
		wear(p, "goku_outfit_chestplate", "goku_outfit_leggings", null);
		near(helper, step(p), bare, 0.005, "two pieces give nothing");
		wear(p, "goku_outfit_chestplate", "goku_outfit_leggings", "goku_outfit_boots");
		float goku = step(p);
		near(helper, goku / bare, SaiyanConfig.OUTFIT_KI_BONUS, 0.02, "Goku's full set");
		wear(p, "vegeta_outfit_chestplate", "goku_outfit_leggings", "vegeta_outfit_boots");
		near(helper, step(p) / bare, SaiyanConfig.OUTFIT_KI_BONUS, 0.02, "a mixed set counts");
		helper.assertTrue(Math.abs(SaiyanConfig.OUTFIT_KI_BONUS - 1.3f) < 1e-4, "the bonus is 30%");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aFullSetChargesKi30PercentFaster(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Saiyan.setCharging(p, true);
		helper.assertTrue(Saiyan.charging(p), "charging");
		float bare = step(p);
		near(helper, bare, SaiyanConfig.CHARGE_RATE / 20f, 0.005, "the charge without the outfit");
		wear(p, "vegeta_outfit_chestplate", "vegeta_outfit_leggings", "vegeta_outfit_boots");
		near(helper, step(p) / bare, SaiyanConfig.OUTFIT_KI_BONUS, 0.02, "Vegeta's full set");
		Saiyan.setCharging(p, false);
		helper.succeed();
	}
}
