package com.projecthero.mod.hulk;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.firearm.Firearms;
import com.projecthero.mod.hulk.antigamma.AntiGammaItems;
import com.projecthero.mod.hulk.data.HulkState;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import org.joml.Vector3f;

/**
 * v0.18.11 (user): anti-gamma, what beats the Hulk at his first knockdown. Every anti-gamma hit adds a dose; {@code dosePerLevel} points
 * are one suppression level. The levels add up:
 * <ol>
 *   <li>his regeneration is halved,</li>
 *   <li>he builds no rage,</li>
 *   <li>he shrugs off only 25% of a hit,</li>
 *   <li>he does not regenerate (or heal) at all, and running out of health beats him instead of knocking him down.</li>
 * </ol>
 * They hold for 10 s after the last hit, then one fades every 10 s. The state is in the synced {@link HulkState.Rules}.
 */
public final class AntiGamma {
	public static final int LEVEL_REGEN = 1;
	public static final int LEVEL_RAGE = 2;
	public static final int LEVEL_SHRUG = 3;
	public static final int MAX_LEVEL = 4;
	/** The most he shrugs off from {@link #LEVEL_SHRUG}. */
	public static final float SUPPRESSED_SHRUG = 0.25f;

	/** The look of anything anti-gamma: a pale violet, so it never reads as the Hulk's own green. */
	public static final DustParticleOptions DUST = new DustParticleOptions(new Vector3f(0.72f, 0.45f, 1.0f), 1.1f);

	/** When each Hulkbuster pilot last spent a round on a hit. */
	private static final Map<UUID, Long> LAST_SUIT_ROUND = new ConcurrentHashMap<>();

	private AntiGamma() {
	}

	static void clearSessionState() {
		LAST_SUIT_ROUND.clear();
	}

	static void clear(HulkState n) {
		n.rules.gammaLevel = 0;
		n.rules.gammaDose = 0.0f;
		n.rules.gammaFadeAt = 0L;
	}

	/**
	 * An anti-gamma hit on {@code target}: nothing for anyone but a Hulk {@code attacker} may harm. Counts while he is knocked down;
	 * reaching the top level then beats him on the spot.
	 */
	public static boolean hit(Entity target, LivingEntity attacker, float dose) {
		if (!(target instanceof ServerPlayer hulk) || dose <= 0.0f || !HeroTargets.canHarm(attacker, hulk)) {
			return false;
		}
		HulkState s = Hulk.state(hulk);
		long now = hulk.level().getGameTime();
		if (!s.hasPower || !s.hulk || s.dying() || (Hulk.changing(s, now) && !s.down())) {
			return false;
		}
		HulkConfig.AntiGammaRules cfg = HulkConfig.antiGamma();
		float per = Math.max(1.0f, cfg.dosePerLevel);
		HulkState n = s.copy();
		n.rules.gammaDose += dose;
		while (n.rules.gammaDose >= per && n.rules.gammaLevel < MAX_LEVEL) {
			n.rules.gammaDose -= per;
			n.rules.gammaLevel++;
		}
		if (n.rules.gammaLevel >= MAX_LEVEL) {
			n.rules.gammaDose = 0.0f;
		}
		n.rules.gammaFadeAt = now + Math.max(1, cfg.lingerTicks);
		Hulk.save(hulk, n);
		boolean up = n.rules.gammaLevel > s.rules.gammaLevel;
		ServerLevel level = (ServerLevel) hulk.level();
		level.sendParticles(DUST, hulk.getX(), hulk.getY() + hulk.getBbHeight() * 0.55, hulk.getZ(), up ? 40 : 8, hulk.getBbWidth() * 0.4,
				hulk.getBbHeight() * 0.25, hulk.getBbWidth() * 0.4, 0.0);
		if (up) {
			level.playSound(null, hulk.getX(), hulk.getY(), hulk.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.4f,
					0.8f + 0.15f * n.rules.gammaLevel);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, hulk.getX(), hulk.getY() + hulk.getBbHeight() * 0.6, hulk.getZ(), 10,
					hulk.getBbWidth() * 0.4, hulk.getBbHeight() * 0.2, hulk.getBbWidth() * 0.4, 0.01);
			hulk.displayClientMessage(Component.translatable("message.projecthero.hulk.suppressed." + n.rules.gammaLevel)
					.withStyle(ChatFormatting.LIGHT_PURPLE), true);
		}
		if (attacker instanceof ServerPlayer shooter) {
			shooter.displayClientMessage(n.rules.gammaLevel >= MAX_LEVEL
					? Component.translatable("message.projecthero.hulk.suppression_full").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
					: Component.translatable("message.projecthero.hulk.suppression", n.rules.gammaLevel, MAX_LEVEL,
							Math.round(n.rules.gammaDose / per * 100.0f)).withStyle(ChatFormatting.LIGHT_PURPLE), true);
		}
		if (n.down() && n.rules.gammaLevel >= MAX_LEVEL) {
			Hulk.startDeathFall(hulk);
		}
		return true;
	}

	/** Every tick for a Gamma player: 10 s after the last hit one level goes, then one every 10 s. */
	static void tick(ServerPlayer player, long now) {
		HulkState s = Hulk.state(player);
		if (s.rules.gammaLevel <= 0 && s.rules.gammaDose <= 0.0f) {
			return;
		}
		HulkConfig.AntiGammaRules cfg = HulkConfig.antiGamma();
		boolean foreign = s.rules.gammaFadeAt - now > Math.max(cfg.lingerTicks, cfg.fadeTicks) + 20L; // another world's clock
		if (now < s.rules.gammaFadeAt && !foreign) {
			return;
		}
		HulkState n = s.copy();
		n.rules.gammaLevel = Math.max(0, s.rules.gammaLevel - 1);
		n.rules.gammaDose = 0.0f;
		n.rules.gammaFadeAt = n.rules.gammaLevel == 0 ? 0L : now + Math.max(1, cfg.fadeTicks);
		Hulk.save(player, n);
	}

	// ---------------------------------------------------------------- the rounds

	/** The dose one hit of this firearm adds with an Anti-Gamma Round (per pellet for the shotgun). */
	public static float gunDose(String weaponId) {
		HulkConfig.AntiGammaRules cfg = HulkConfig.antiGamma();
		return switch (weaponId) {
			case Firearms.PISTOL -> cfg.pistolDose;
			case Firearms.SHOTGUN -> cfg.shotgunDose;
			case Firearms.SNIPER -> cfg.sniperDose;
			default -> cfg.rifleDose;
		};
	}

	/** A gun was fired: with Anti-Gamma Rounds in the other hand one is used up and the shot is an anti-gamma one. */
	public static boolean useOffhandRound(ServerPlayer player) {
		ItemStack off = player.getItemInHand(InteractionHand.OFF_HAND);
		if (!off.is(AntiGammaItems.ROUNDS)) {
			return false;
		}
		if (!player.hasInfiniteMaterials()) {
			off.shrink(1);
		}
		return true;
	}

	/** Has the player this ammo (creative always has)? */
	public static boolean hasAmmo(Player player, Item ammo) {
		return player.hasInfiniteMaterials() || player.getInventory().contains(new ItemStack(ammo));
	}

	/** Uses up one {@code ammo} from the inventory; false if there is none. */
	public static boolean useAmmo(Player player, Item ammo) {
		if (player.hasInfiniteMaterials()) {
			return true;
		}
		var inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (inv.getItem(i).is(ammo)) {
				inv.removeItem(i, 1);
				return true;
			}
		}
		return false;
	}

	/** v0.18.11 (user): a Hulkbuster with Anti-Gamma Rounds in its pilot's inventory loads one into every hit on the Hulk. */
	static void hulkbusterHit(ServerPlayer hulk, DamageSource source) {
		if (!(source.getEntity() instanceof ServerPlayer pilot) || pilot == hulk) {
			return;
		}
		String suitId = IronManArmor.wornSuitId(pilot);
		IronManSuit suit = suitId == null ? null : IronManSuits.byId(suitId);
		if (suit == null || !suit.hulkbuster()) {
			return;
		}
		// an anti-gamma weapon fired from inside the suit already pays and doses by itself
		if (pilot.getMainHandItem().getItem() instanceof com.projecthero.mod.hulk.antigamma.AntiGammaWeaponItem) {
			return;
		}
		HulkConfig.AntiGammaRules cfg = HulkConfig.antiGamma();
		long now = hulk.level().getGameTime();
		Long last = LAST_SUIT_ROUND.get(pilot.getUUID());
		if (last != null && now >= last && now - last < cfg.hulkbusterGapTicks || !hasAmmo(pilot, AntiGammaItems.ROUNDS)) {
			return;
		}
		if (hit(hulk, pilot, cfg.hulkbusterDose)) {
			LAST_SUIT_ROUND.put(pilot.getUUID(), now);
			useAmmo(pilot, AntiGammaItems.ROUNDS);
		}
	}
}
