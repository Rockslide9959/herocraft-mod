package com.projecthero.mod.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import com.projecthero.mod.asta.Asta;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.combat.HeroToughness;
import com.projecthero.mod.ghostrider.GhostRider;
import com.projecthero.mod.greenlantern.GreenLantern;
import com.projecthero.mod.greenlantern.GreenLanternAutoProtect;
import com.projecthero.mod.greenlantern.GreenLanternConfig;
import com.projecthero.mod.greenlantern.data.GreenLanternState;
import com.projecthero.mod.hero.UniquePowers;
import com.projecthero.mod.kryptonian.Kryptonian;
import com.projecthero.mod.luffy.Luffy;
import com.projecthero.mod.power.ThorPassives;
import com.projecthero.mod.sentry.Sentry;
import com.projecthero.mod.supersoldier.SuperSoldier;
import com.projecthero.mod.supersoldier.SuperSoldierConfig;
import com.projecthero.mod.vision.Vision;
import com.projecthero.mod.worthiness.Worthiness;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 fix: a cut hit is re-issued through {@code Player#hurt}, which scales a mob's hit by the difficulty before the cut sees it and
 * would scale the re-issued share again (Hard: a 60% cut let in 0.6 of the hit, not 0.4). For every cancel-and-reissue tier -- the
 * shared {@link HeroToughness#cut} (Luffy, Asta, Ghost Rider's Half Spirit) and the powers' own (Thor, the Kryptonian, Super Soldier's 30%, the Green Lantern's Blind-Side Guard) -- plus two powers that
 * already unscaled (Sentry, Vision) as a control, each difficulty asserts health lost / vanilla's scaled hit == the tier's factor.
 * Armour is taken off first (it applies to the re-issued hit and would hide the ratio). A plain player checks the vanilla formula itself (ratio 1). Ratios only; each difficulty is its own batch so nothing else runs on it.
 */
public class HeroToughnessDifficultyGameTests implements FabricGameTest {
	private static final float EPS = 0.02f;
	private static final float RAW = 10f;

	private static ServerPlayer mock(GameTestHelper helper, double x) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(x, 2.0, 5.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		unprotect(p);
		return p;
	}

	/** A fresh player is spawn-protected for 3 s. */
	private static void unprotect(ServerPlayer p) {
		try { 
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/**
	 * A real survival player for the Green Lantern (the mock answers isCreative() true, and Auto-Protect never runs for creative), as
	 * GreenLanternAutoProtectGameTests. Placed facing +Z with the zombie (z = 1) behind him: the Blind-Side Guard's 40% cut.
	 */
	private static ServerPlayer lantern(GameTestHelper helper) {
		net.minecraft.server.level.ServerLevel level = helper.getLevel();
		net.minecraft.server.network.CommonListenerCookie cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
				new com.mojang.authlib.GameProfile(UUID.randomUUID(), "test-lantern"), false);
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
		net.minecraft.network.Connection connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
		new io.netty.channel.embedded.EmbeddedChannel(connection);
		level.getServer().getPlayerList().placeNewPlayer(connection, p, cookie);
		p.setGameMode(GameType.SURVIVAL);
		p.getAbilities().invulnerable = false;
		Vec3 at = helper.absoluteVec(new Vec3(6.5, 2.0, 4.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.setYHeadRot(0f);
		GreenLantern.bond(p);
		GreenLanternState s = GreenLantern.state(p).copy();
		s.ringCharge = GreenLanternConfig.MAX_RING_CHARGE * 0.5f;
		s.autoProtectOff = 0;
		GreenLantern.save(p, s);
		GreenLanternAutoProtect.resetCooldowns(p);
		unprotect(p);
		return p;
	}

	/** Vanilla's {@code Player#hurt} difficulty scaling of a mob's hit. */
	private static float vanilla(Difficulty d, float a) {
		return switch (d) {
			case PEACEFUL -> 0f;
			case EASY -> Math.min(a / 2f + 1f, a);
			case HARD -> a * 1.5f;
			default -> a;
		};
	}

	private record Case(String who, float factor, Function<GameTestHelper, ServerPlayer> make) {
	}

	private static final List<Case> CASES = List.of(
			new Case("plain player", 1f, h -> mock(h, 1.5)),
			new Case("Luffy (A tier)", HeroToughness.A_TIER_FACTOR, h -> {
				ServerPlayer p = mock(h, 2.5);
				h.assertTrue(UniquePowers.forced(() -> Luffy.grant(p)), "Luffy granted");
				return p;
			}),
			new Case("Asta (Base: a Super Soldier, v0.18.8)", com.projecthero.mod.asta.AstaConfig.BASE_TAKEN, h -> {
				ServerPlayer p = mock(h, 3.5);
				h.assertTrue(UniquePowers.forced(() -> Asta.grant(p)), "Asta granted");
				return p;
			}),
			new Case("Ghost Rider Half Spirit (A tier)", HeroToughness.A_TIER_FACTOR, h -> {
				ServerPlayer p = mock(h, 4.5);
				h.assertTrue(UniquePowers.forced(() -> GhostRider.grant(p)), "Ghost Rider granted");
				GhostRider.testDayTime = 6000L; // day: the Half Spirit
				GhostRider.transform(p, true);
				h.assertTrue(GhostRider.halfSpirit(p), "in the Half Spirit");
				return p;
			}),
			new Case("Thor", ThorPassives.DAMAGE_TAKEN_FACTOR, h -> {
				ServerPlayer p = mock(h, 5.5);
				Worthiness.setScore(p, Worthiness.TEST_WORTHY_SCORE);
				p.setAttached(ModAttachments.BOUND_HAMMER_ID, UUID.randomUUID());
				h.assertTrue(ThorPassives.hasPowerOfThor(p), "the Power of Thor");
				return p;
			}),
			new Case("Kryptonian", HeroToughness.DAMAGE_TAKEN_FACTOR, h -> {
				ServerPlayer p = mock(h, 6.5);
				h.assertTrue(UniquePowers.forced(() -> Kryptonian.grant(p)), "Kryptonian granted");
				return p;
			}),
			new Case("Super Soldier", SuperSoldierConfig.DAMAGE_TAKEN_FACTOR, h -> {
				ServerPlayer p = mock(h, 3.5);
				h.assertTrue(UniquePowers.forced(() -> SuperSoldier.grant(p)), "Super Soldier granted");
				return p;
			}),
			new Case("Green Lantern Blind-Side Guard", 1f - GreenLanternConfig.AUTO_BLIND_REDUCTION, h -> {
				ServerPlayer p = lantern(h);
				h.assertTrue(GreenLantern.hasPower(p), "the ring is bonded");
				return p;
			}),
			new Case("Adam Warlock (70%, own cut)", 0.3f, h -> { // v0.18.7
				ServerPlayer p = mock(h, 4.5);
				h.assertTrue(UniquePowers.forced(() -> com.projecthero.mod.adamwarlock.AdamWarlock.grant(p)), "Adam Warlock granted");
				return p;
			}),
			new Case("Sentry (control)", HeroToughness.DAMAGE_TAKEN_FACTOR, h -> {
				ServerPlayer p = mock(h, 1.5);
				h.assertTrue(UniquePowers.forced(() -> Sentry.grant(p)), "Sentry granted");
				return p;
			}),
			new Case("Vision (control)", HeroToughness.DAMAGE_TAKEN_FACTOR, h -> {
				ServerPlayer p = mock(h, 2.5);
				h.assertTrue(UniquePowers.forced(() -> Vision.grant(p)), "Vision granted");
				return p;
			}));

	private static void run(GameTestHelper helper, Difficulty d) {
		var server = helper.getLevel().getServer();
		Difficulty was = server.getWorldData().getDifficulty();
		server.setDifficulty(d, true);
		try {
			Zombie z = helper.spawn(EntityType.ZOMBIE, new BlockPos(6, 2, 1));
			z.setNoAi(true);
			List<String> bad = new ArrayList<>();
			StringBuilder all = new StringBuilder("[toughness " + d + "]");
			for (Case c : CASES) {
				ServerPlayer p = c.make().apply(helper);
				// armour applies to the re-issued hit (the Half Spirit's +20 would hide the ratio): measure bare
				p.getAttribute(Attributes.ARMOR).removeModifiers();
				p.getAttribute(Attributes.ARMOR_TOUGHNESS).removeModifiers();
				p.setHealth(p.getMaxHealth());
				p.invulnerableTime = 0;
				float before = p.getHealth();
				DamageSource src = p.damageSources().mobAttack(z);
				p.hurt(src, RAW);
				float ratio = (before - p.getHealth()) / vanilla(d, RAW);
				all.append(String.format(" %s=%.3f(want %.2f)", c.who(), ratio, c.factor()));
				if (Math.abs(ratio - c.factor()) > EPS) {
					bad.add(String.format("%s took %.3f of the %s hit, want %.2f", c.who(), ratio, d, c.factor()));
				}
				if (server.getPlayerList().getPlayer(p.getUUID()) == p) {
					server.getPlayerList().remove(p); // the Lantern was a real (connectionless) player
				} else {
					p.discard();
				}
			}
			System.out.println(all);
			helper.assertTrue(bad.isEmpty(), String.join("; ", bad));
		} finally {
			server.setDifficulty(was, true);
			GhostRider.testDayTime = null;
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "toughness_easy")
	public void cutsHoldOnEasy(GameTestHelper helper) {
		run(helper, Difficulty.EASY);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "toughness_normal")
	public void cutsHoldOnNormal(GameTestHelper helper) {
		run(helper, Difficulty.NORMAL);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "toughness_hard")
	public void cutsHoldOnHard(GameTestHelper helper) {
		run(helper, Difficulty.HARD);
	}
}
