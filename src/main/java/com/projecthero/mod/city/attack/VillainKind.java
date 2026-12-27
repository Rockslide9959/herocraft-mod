package com.projecthero.mod.city.attack;

import java.util.List;
import java.util.Locale;

import com.projecthero.mod.syndicate.entity.SyndicateSkin;

import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;

/** City v2 part 7: the supervillains who attack a City. Each has an army of their own, and likes some plans more than others. */
public enum VillainKind {
	CRYPT_LORD(SyndicateSkin.CITY_CRYPT_LORD, SyndicateSkin.CRYPT_SOLDIER, 900, 1.45, true, 0x9A3CF0, BossEvent.BossBarColor.PURPLE, false,
			AttackGoal.Type.HOSTAGES, AttackGoal.Type.RAMPAGE, AttackGoal.Type.BANK, AttackGoal.Type.BOMBS),
	OVERLOAD(SyndicateSkin.OVERLOAD, SyndicateSkin.VOLT_TROOPER, 820, 1.35, true, 0x3CC8FF, BossEvent.BossBarColor.BLUE, true,
			AttackGoal.Type.BOMBS, AttackGoal.Type.RAMPAGE, AttackGoal.Type.HOSTAGES, AttackGoal.Type.BANK),
	CINDER_QUEEN(SyndicateSkin.CINDER_QUEEN, SyndicateSkin.CINDER_RAIDER, 820, 1.35, true, 0xFF7A1E, BossEvent.BossBarColor.YELLOW, true,
			AttackGoal.Type.RAMPAGE, AttackGoal.Type.BANK, AttackGoal.Type.HOSTAGES, AttackGoal.Type.BOMBS),
	LANDSLIDE(SyndicateSkin.LANDSLIDE, SyndicateSkin.LANDSLIDE_CREW, 1050, 2.3, false, 0xB08A5A, BossEvent.BossBarColor.RED, true,
			AttackGoal.Type.BANK, AttackGoal.Type.RAMPAGE, AttackGoal.Type.BOMBS, AttackGoal.Type.HOSTAGES);

	public final SyndicateSkin skin;
	final SyndicateSkin army;
	final double health;
	final double scale;
	/** Flies, and comes down to the street now and then; or stays on the ground. */
	final boolean flies;
	public final int colour;
	final BossEvent.BossBarColor bar;
	/** Does the army have guns? */
	final boolean guns;
	/** What they like to do, best first. */
	final List<AttackGoal.Type> plans;

	VillainKind(SyndicateSkin skin, SyndicateSkin army, double health, double scale, boolean flies, int colour, BossEvent.BossBarColor bar, boolean guns, AttackGoal.Type... plans) {
		this.skin = skin;
		this.army = army;
		this.health = health;
		this.scale = scale;
		this.flies = flies;
		this.colour = colour;
		this.bar = bar;
		this.guns = guns;
		this.plans = List.of(plans);
	}

	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}

	public Component title() {
		return Component.translatable("entity.projecthero.city_villain." + key());
	}

	/** Something they say: {@code arrive}, {@code floor}, {@code last}, {@code won}, {@code beaten}. */
	Component line(String when) {
		return Component.translatable("event.projecthero.attack.says", title(), Component.translatable("event.projecthero.attack.line." + key() + "." + when));
	}

	public static VillainKind of(String key) {
		for (VillainKind k : values()) {
			if (k.key().equals(key)) {
				return k;
			}
		}
		return null;
	}
}
