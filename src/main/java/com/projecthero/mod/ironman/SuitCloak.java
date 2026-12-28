package com.projecthero.mod.ironman;

import java.util.Set;

import com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Stealth;
import com.projecthero.mod.ironman.ability.era1.EraThreeWraith;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11 (user: "when the suit is cloaked but youre still wearing it ... your name stays as iron man when it should go back to normal,
 * there should be no indicator of you wearing the armour"): the one question everything that could give a cloaked wearer away asks. It
 * covers the Mk V's and Mk XII's armour-only Cloak, the Mk V's Active Camo and the Mk XII's Full Cloak, each only while it really hides
 * the suit (an attack that shows the wearer shows all of it again).
 */
public final class SuitCloak {
	/** The suit's own noises, which only its wearer hears while it is cloaked. The sounds of a move somebody makes are not in here. */
	private static final Set<SoundEvent> INNER = Set.of(IronManSounds.HUD_ON, IronManSounds.HUD_OFF, IronManSounds.SCAN, IronManSounds.SCAN_CHIRP,
			IronManSounds.TARGET_LOCK, IronManSounds.POWER_FAIL, IronManSounds.FACEPLATE_OPEN, IronManSounds.FACEPLATE_SEAL,
			IronManSuitUpSounds.FACEPLATE_OPEN, IronManSuitUpSounds.FACEPLATE_SHUT);

	private SuitCloak() {
	}

	/** Either side: is {@code p} wearing a suit nobody can see? */
	public static boolean hides(Player p) {
		if (p == null) {
			return false;
		}
		if (EraOneMk5Cloak.cloaked(p)) {
			return true;
		}
		if (p instanceof ServerPlayer sp) {
			return EraThreeWraith.cloakHidden(sp) || com.projecthero.mod.ironman.ability.era1.ExtremisArsenal.cloakHidden(sp) || EraOneMk5Stealth.camoHidden(sp);
		}
		String worn = IronManArmor.wornSuitId(p);
		return p.isInvisible() && (EraOneMk5Cloak.has(worn) || com.projecthero.mod.ironman.suit.EraFour.EXTREMIS.equals(worn)); // clients are only told that they are invisible
	}

	/** Server: plays {@code event} to a cloaked wearer alone. False: they are not cloaked, so it is for everybody. */
	public static boolean whisper(Entity at, SoundEvent event, float volume, float pitch) {
		if (!(at instanceof ServerPlayer p) || !hides(p)) {
			return false;
		}
		p.playNotifySound(event, SoundSource.PLAYERS, volume, pitch);
		return true;
	}

	/** The same, only for the suit's own noises. */
	static boolean whisperInner(Entity at, SoundEvent event, float volume, float pitch) {
		return INNER.contains(event) && whisper(at, event, volume, pitch);
	}
}
