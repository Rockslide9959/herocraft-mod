package com.projecthero.mod.syndicate.entity;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.resources.ResourceLocation;

/**
 * v0.14.25: the Syndicate's faces -- player skins from The Skindex (minecraftskins.com), credited in
 * {@code docs/SYNDICATE_REFERENCE.md}. {@code slim} skins have 3-pixel arms (the renderer swaps to the slim player model).
 */
public enum SyndicateSkin {
	/** "Malak gang thug 1" by Bakugo417: a bald bruiser in a flannel. */
	THUG_A("thug_a", false),
	/** "Malak gang thug 5" by Bakugo417: a bald heavy in a blue track jacket. */
	THUG_C("thug_c", false),
	/** "thug" by KINGJS189: beanie, black jacket. The pistol gunman. */
	GUNMAN("gunman", true),
	/** "thug" by hell1234568789: balaclava and a striped jumper. The shotgunner. */
	MASKED("masked", false),
	/** "thug" by Danroc: a dark hood. The sniper. */
	HOOD("hood", false),
	/** "Wilson Fisk - MCU" by wolflywood01: the white suit. */
	KINGPIN("kingpin", false),
	/**
	 * v0.17.5: Kingpin's Enforcer, the Kingpin's Front mini-boss -- painted procedurally from {@code thug_a} (black
	 * three-piece suit, gold chain, dark glasses) by {@code scratchpad/gen_hideouts_v0175.js}.
	 */
	HIDEOUT_ENFORCER("hideout_enforcer", false),
	/**
	 * v0.17.5 Tier 2 Sites: a government agent (dark suit, white shirt, black tie, glasses, earpiece) -- painted
	 * procedurally from {@code thug_c} by {@code scratchpad/gen_sites_v0175.js}. Government Site / Kryptonite Crater guards.
	 */
	SITE_AGENT("site_agent", false),
	/** v0.17.5: a soldier in olive fatigues, webbing and a helmet -- recoloured from {@code masked}. Gamma Lab guards. */
	SITE_SOLDIER("site_soldier", false),
	/** v0.17.5: a hooded cultist in a deep purple robe with gold trim -- recoloured from {@code hood}. Tomb / Temple guards. */
	SITE_CULTIST("site_cultist", false),
	/** v0.17.5 The Vault: an escaped inmate in an orange jumpsuit (recolour of {@code thug_a}, {@code scratchpad/gen_vault_v0175.js}). */
	VAULT_INMATE_A("vault/inmate_a", false),
	/** v0.17.5 The Vault: a second inmate (recolour of {@code thug_c}, shaved head, orange jumpsuit). */
	VAULT_INMATE_B("vault/inmate_b", false),
	/** v0.17.5 The Vault: a riot warden -- black tactical armour, riot helmet and visor (painted over {@code thug_c}). */
	VAULT_RIOT_WARDEN("vault/riot_warden", false),
	/** v0.17.5 The Vault: a riot gunner -- the warden kit with a grey ballistic vest. */
	VAULT_RIOT_GUNNER("vault/riot_gunner", false),
	/** v0.17.5 The Vault: Warden Kross -- charcoal greatcoat, red trim, peaked officer cap, scarred face (over {@code thug_a}). */
	VAULT_WARDEN_KROSS("vault/warden_kross", false),
	/** v0.17.7 The Vault: the Riot Captain -- the riot kit in white and gold, captain chevrons, a striped helmet (over {@code thug_c}). */
	VAULT_RIOT_CAPTAIN("vault/riot_captain", false),
	// v0.18.7 borrowed skins (The Skindex, shipped publicly like every other skin; the _glow layers are made from them):
	//   textures/entity/syndicate/sub_pen/salvage_merc.png <- https://www.minecraftskins.com/skin/22909750/wagner-mercenary/
	//   textures/entity/syndicate/sub_pen/salvage_gunner.png <- https://www.minecraftskins.com/skin/24456763/aquatic-assasin/
	//   textures/entity/syndicate/sub_pen/commander_varga.png <- https://www.minecraftskins.com/skin/15792416/anti-commander/
	/** v0.18.7 Sunken Submarine Pen: a salvage mercenary -- orange/black dry suit, diving mask (over {@code thug_c}, {@code scratchpad/v0187/gen_sub_pen.js}). */
	SUB_PEN_MERC("sub_pen/salvage_merc", false),
	/** v0.18.7 Sunken Submarine Pen: a salvage gunner -- the merc dry suit with a grey harness and a blue mask. */
	SUB_PEN_GUNNER("sub_pen/salvage_gunner", false),
	/** v0.18.7 Sunken Submarine Pen: Commander Varga -- black wetsuit, a steel cyborg arm, a brass diving helmet with a red visor (over {@code thug_a}). */
	SUB_PEN_COMMANDER("sub_pen/commander_varga", false),
	// v0.18.11 City v2 part 6 (painted by scratchpad/v01811/bigcity/base_assets.js)
	/** A robber: ski mask, dark work clothes, gloves, a bag's strap across the chest. */
	CITY_ROBBER("city/robber", false),
	/** The two gangs of a street fight: red bandana and leather, blue cap and hooded jumper. */
	GANG_RED("city/gang_red", false),
	GANG_BLUE("city/gang_blue", false),
	/** The hidden bases of the Cities: the guards and three of the four who run them (the fourth is Commander Varga). */
	LAIR_GUARD("city/lair_guard", false),
	DOCTOR_VEX("city/doctor_vex", false),
	GUTTER_KING("city/gutter_king", false),
	MADAME_ONYX("city/madame_onyx", false),
	// v0.18.11 City v2 part 7 (painted by scratchpad/v01811/bigcity/attack_assets.js; the Crypt Lord is the hideout boss skin of v0.17.5)
	/** The supervillains who attack Cities, and their soldiers. */
	CITY_CRYPT_LORD("city/crypt_lord", false),
	CRYPT_SOLDIER("city/crypt_soldier", false),
	OVERLOAD("city/overload", false),
	VOLT_TROOPER("city/volt_trooper", false),
	CINDER_QUEEN("city/cinder_queen", false),
	CINDER_RAIDER("city/cinder_raider", false),
	LANDSLIDE("city/landslide", false),
	LANDSLIDE_CREW("city/landslide_crew", false);

	private final ResourceLocation texture;
	private final boolean slim;

	SyndicateSkin(String name, boolean slim) {
		this.texture = ProjectHeroMod.id("textures/entity/syndicate/" + name + ".png");
		this.slim = slim;
	}

	public ResourceLocation texture() {
		return texture;
	}

	public boolean slim() {
		return slim;
	}
}
