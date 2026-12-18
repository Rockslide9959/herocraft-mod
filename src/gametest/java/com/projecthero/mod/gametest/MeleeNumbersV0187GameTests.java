package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.SaiyanTestKit.near;
import static com.projecthero.mod.gametest.SaiyanTestKit.saiyan;
import static com.projecthero.mod.gametest.SaiyanTestKit.taken;
import static com.projecthero.mod.gametest.SaiyanTestKit.target;

import java.util.UUID;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.item.ModItems;
import com.projecthero.mod.kryptonian.KryptonianConfig;
import com.projecthero.mod.power.ThorKit;
import com.projecthero.mod.power.ThorPassives;
import com.projecthero.mod.power.ThorState;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.kit.SaiyanKit;
import com.projecthero.mod.saiyan.kit.SaiyanKitConfig;
import com.projecthero.mod.worthiness.Worthiness;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.GameType;

/**
 * v0.18.7 melee numbers (user: "make ssb deal 15 damage per punch same as kryptonian and thors damage should also be 15 unarmed,
 * make mjolnir deal 9 damage and stormbreaker deal 11"). The weapons go on top of Thor's 15: Mjolnir 24, Stormbreaker 26. The Saiyan
 * ladder is scaled as a whole, so Super Saiyan Blue punches exactly 15. Landed damage is on an armourless zombie: a player's hit on a
 * mob is not scaled by difficulty.
 */
public class MeleeNumbersV0187GameTests implements FabricGameTest {
	private static final double EPS = 0.05;

	private static void punches(GameTestHelper helper, SaiyanForm form, double want) {
		ServerPlayer p = saiyan(helper, form);
		Zombie z = target(helper, 0, 2);
		SaiyanKit.attack(p);
		near(helper, taken(z), want, EPS, form + " punch");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void superSaiyanBluePunchesFifteen(GameTestHelper helper) {
		punches(helper, SaiyanForm.SSB, 15.0);
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void basePunchFollowsTheLadder(GameTestHelper helper) {
		punches(helper, SaiyanForm.BASE, 7.0 * 15.0 / 12.6);
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void masteredUltraInstinctPunchFollowsTheLadder(GameTestHelper helper) {
		punches(helper, SaiyanForm.MASTERED_UI, 14.0 * 15.0 / 12.6);
	}

	/** Every form moved by the same 15 / 12.6, the second value still twice the first (SSJ2's crit), nothing near the caps. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theWholeLadderScalesTheSame(GameTestHelper helper) {
		float k = 15f / 12.6f;
		helper.assertTrue(Math.abs(SaiyanKitConfig.PUNCH[0] - 7f * k) < 1e-3 && Math.abs(SaiyanKitConfig.PUNCH[1] - 14f * k) < 1e-3, "punch x 15/12.6");
		helper.assertTrue(Math.abs(SaiyanKitConfig.FINISHER[0] - 11f * k) < 1e-3 && Math.abs(SaiyanKitConfig.FINISHER[1] - 22f * k) < 1e-3,
				"finisher x 15/12.6");
		helper.assertTrue(Math.abs(SaiyanKitConfig.PUNCH[1] - 2f * SaiyanKitConfig.PUNCH[0]) < 1e-4
				&& Math.abs(SaiyanKitConfig.FINISHER[1] - 2f * SaiyanKitConfig.FINISHER[0]) < 1e-4, "still twice at 100%");
		for (SaiyanForm f : SaiyanForm.values()) {
			// the most a form gets: Ultra Ego's 10 stacks (+50%) or a Potara fusion (+30%) on top
			float power = f.power + 0.5f;
			float finisher = SaiyanKitConfig.FINISHER[0] + (SaiyanKitConfig.FINISHER[1] - SaiyanKitConfig.FINISHER[0]) * power;
			helper.assertTrue(finisher < SaiyanKitConfig.MAX_HIT, f + " finisher under the 60 cap: " + finisher);
		}
		helper.succeed();
	}

	private static ServerPlayer thor(GameTestHelper helper, Item main) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Worthiness.setScore(p, Worthiness.TEST_WORTHY_SCORE);
		p.setAttached(ModAttachments.BOUND_HAMMER_ID, UUID.randomUUID());
		p.getInventory().selected = 0;
		p.setItemInHand(InteractionHand.MAIN_HAND, main == null ? ItemStack.EMPTY : new ItemStack(main));
		ItemStack held = p.getMainHandItem();
		held.forEachModifier(net.minecraft.world.entity.EquipmentSlot.MAINHAND, (attr, mod) -> p.getAttribute(attr).addOrUpdateTransientModifier(mod));
		ThorPassives.reconcile(p);
		ThorKit.reconcileMelee(p); // mock players are never ticked
		return p;
	}

	/** Thor's left click is the whole attack-damage value: 15 bare, Mjolnir 15 + 9, Stormbreaker 15 + 11. Kryptonian stays 15. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void thorFifteenAndTheWeaponsOnTop(GameTestHelper helper) {
		Item[] hands = { null, ModItems.MJOLNIR, ModItems.STORMBREAKER };
		ThorState[] states = { ThorState.UNARMED, ThorState.MJOLNIR, ThorState.STORMBREAKER };
		double[] want = { 15, 24, 26 };
		for (int i = 0; i < hands.length; i++) {
			ServerPlayer p = thor(helper, hands[i]);
			helper.assertTrue(ThorState.of(p) == states[i], "state " + states[i]);
			double dmg = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
			helper.assertTrue(Math.abs(dmg - want[i]) < 0.01, states[i] + " hits " + want[i] + " (got " + dmg + ")");
			p.discard();
		}
		helper.assertTrue(1.0 + KryptonianConfig.ATTACK_BONUS == 15.0, "the Kryptonian's punch is still 15");
		helper.succeed();
	}

	private static double itemDamage(Item item) {
		ItemAttributeModifiers mods = new ItemStack(item).get(DataComponents.ATTRIBUTE_MODIFIERS);
		double d = 1.0; // a player's base
		for (ItemAttributeModifiers.Entry e : mods.modifiers()) {
			if (e.attribute().equals(Attributes.ATTACK_DAMAGE)) {
				d += e.modifier().amount();
			}
		}
		return d;
	}

	/** The tooltips' "Attack Damage": what anyone else swings them for. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void mjolnirNineStormbreakerEleven(GameTestHelper helper) {
		helper.assertTrue(Math.abs(itemDamage(ModItems.MJOLNIR) - 9.0) < 1e-6, "Mjolnir 9, got " + itemDamage(ModItems.MJOLNIR));
		helper.assertTrue(Math.abs(itemDamage(ModItems.STORMBREAKER) - 11.0) < 1e-6, "Stormbreaker 11, got " + itemDamage(ModItems.STORMBREAKER));
		helper.succeed();
	}
}
