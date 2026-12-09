package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.SaiyanTestKit.saiyan;

import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.potara.Potara;
import com.projecthero.mod.saiyan.potara.PotaraConfig;
import com.projecthero.mod.saiyan.potara.PotaraEarringItem;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** v0.18.2 Potara Earrings: two Saiyans fuse (health added, +30% Power, the partner rides along as a spectator) and split cleanly. */
public class PotaraGameTests implements FabricGameTest {

	private static ServerPlayer wearer(GameTestHelper helper, double x) {
		ServerPlayer p = saiyan(helper);
		Vec3 at = helper.absoluteVec(new Vec3(x, 2.0, 3.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(PotaraEarringItem.EARRING));
		return p;
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void fusionAddsHealthAndSplitsCleanly(GameTestHelper helper) {
		ServerPlayer a = wearer(helper, 2.5), b = wearer(helper, 4.5);
		a.setHealth(14f);
		b.setHealth(10f);
		float aMax = a.getMaxHealth(), bMax = b.getMaxHealth(), power = Saiyan.power(a);
		Potara.Fusion f = Potara.fuse(a, b);
		helper.assertTrue(Potara.controlling(a) == f && Potara.ridingIn(b) == f, "a controls, b rides along");
		helper.assertTrue(a.getMaxHealth() == aMax + bMax, "both health bars: " + a.getMaxHealth());
		helper.assertTrue(Math.abs(a.getHealth() - 24f) < 0.01f, "current health added: " + a.getHealth());
		helper.assertTrue(Math.abs(Saiyan.power(a) - power - PotaraConfig.POWER_BONUS) < 1e-4f, "+30% Power: " + Saiyan.power(a));
		helper.assertTrue(b.gameMode.getGameModeForPlayer() == GameType.SPECTATOR && b.getCamera() == a, "the partner watches from the fused body");
		a.setHealth(30f);
		Potara.split(helper.getLevel().getServer(), f, false);
		helper.assertTrue(Potara.controlling(a) == null && Potara.ridingIn(b) == null, "the fusion is over");
		helper.assertTrue(a.getMaxHealth() == aMax, "max health back: " + a.getMaxHealth());
		helper.assertTrue(Math.abs(a.getHealth() + b.getHealth() - 30f) < 0.01f, "the health left is shared: " + a.getHealth() + " + " + b.getHealth());
		helper.assertTrue(b.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && b.getCamera() == b, "the partner is back, in survival");
		helper.assertTrue(b.distanceTo(a) < 3f, "side by side: " + b.distanceTo(a));
		helper.assertFalse(PotaraEarringItem.worn(a) || PotaraEarringItem.worn(b), "both earrings are used up");
		helper.assertTrue(Potara.cooldownLeft(a) > 0 && Potara.cooldownLeft(b) > 0, "both wait");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void beatenFusionSplitsInsteadOfDying(GameTestHelper helper) {
		ServerPlayer a = wearer(helper, 2.5), b = wearer(helper, 4.5);
		Potara.Fusion f = Potara.fuse(a, b);
		a.invulnerableTime = 0;
		a.hurt(a.damageSources().generic(), 5000f);
		helper.assertTrue(a.isAlive() && b.isAlive(), "nobody dies");
		helper.assertTrue(Potara.controlling(a) == null, "the fusion ended");
		helper.assertTrue(a.getHealth() == PotaraConfig.BEATEN_HEALTH && b.getHealth() == PotaraConfig.BEATEN_HEALTH,
				"both left low: " + a.getHealth() + ", " + b.getHealth());
		helper.assertTrue(b.gameMode.getGameModeForPlayer() == GameType.SURVIVAL, "the partner is back");
		helper.assertTrue(f.partner().equals(b.getUUID()), "the right partner");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void fusedNamesBlendBothNames(GameTestHelper helper) {
		helper.assertTrue(Potara.fuseNames("Goku", "Vegeta").equals("Gogeta"), "Goku + Vegeta = " + Potara.fuseNames("Goku", "Vegeta"));
		helper.assertTrue(!Potara.fuseNames("A", "B").isEmpty(), "short names still make a name");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 60)
	public void twoWearersCloseTogetherFuseOnTheirOwn(GameTestHelper helper) {
		ServerPlayer a = wearer(helper, 2.5), b = wearer(helper, 4.5);
		helper.succeedWhen(() -> {
			Potara.Fusion f = Potara.controlling(a) != null ? Potara.controlling(a) : Potara.controlling(b);
			helper.assertTrue(f != null, "they fused");
			Potara.split(helper.getLevel().getServer(), f, false);
		});
	}
}
