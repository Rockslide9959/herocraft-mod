package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanForms;
import com.projecthero.mod.saiyan.data.SaiyanState;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Shared by the Saiyan gametests (not a test class). Everything stays inside the 8x8 barrier box. */
final class SaiyanTestKit {
	/** A target's health: under 300, so the kit doesn't take it for a boss. */
	static final float HP = 299f;

	private SaiyanTestKit() {
	}

	/** A survival player at 3.5, 2, 1.5 facing +z, without spawn protection. */
	static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(3.5, 2.0, 1.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.setYHeadRot(0f);
		p.yBodyRot = 0f;
		try {
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	static ServerPlayer saiyan(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		helper.assertTrue(Saiyan.grant(p), "the grant works");
		return p;
	}

	/** In {@code form} with every form unlocked and full Ki. */
	static ServerPlayer saiyan(GameTestHelper helper, SaiyanForm form) {
		ServerPlayer p = saiyan(helper);
		SaiyanForms.unlockAll(p, true);
		SaiyanForms.set(p, form);
		return p;
	}

	static void edit(ServerPlayer p, java.util.function.Consumer<SaiyanState> change) {
		SaiyanState n = Saiyan.state(p).copy();
		change.accept(n);
		p.setAttached(ModAttachments.SAIYAN_STATE, n);
	}

	/** A still, armourless zombie {@code dx}/{@code dz} blocks from the player's spot, facing back at it. */
	static Zombie target(GameTestHelper helper, double dx, double dz) {
		Zombie z = helper.spawn(EntityType.ZOMBIE, new BlockPos(3, 2, 3));
		z.setNoAi(true);
		z.setNoGravity(true);
		z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
		z.getAttribute(Attributes.ARMOR).setBaseValue(0);
		z.setHealth(HP);
		z.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100000, 0, false, false)); // daylight must not burn it
		Vec3 at = helper.absoluteVec(new Vec3(3.5 + dx, 2.0, 1.5 + dz));
		z.moveTo(at.x, at.y, at.z, 180f, 0f);
		z.setYHeadRot(180f);
		z.yHeadRotO = 180f;
		z.yBodyRot = 180f;
		return z;
	}

	static float taken(Zombie z) {
		return HP - z.getHealth();
	}

	static void near(GameTestHelper helper, double got, double want, double eps, String what) {
		helper.assertTrue(Math.abs(got - want) <= eps, what + ": " + got + ", not " + want);
	}

	static void hit(ServerPlayer p, Zombie by, float amount) {
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().mobAttack(by), amount);
	}
}
