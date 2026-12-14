package com.projecthero.mod.asta;

/**
 * v0.18.7 the anti-magic swords drawn from the five-leaf grimoire (V switches). Each flavours the moves:
 * <ul>
 *   <li><b>Demon-Slayer</b>: the huge greatsword. +20% damage, slower cooldowns, its hits break shields (a raised shield goes on cooldown,
 *   anti-magic barriers are cut by every sword anyway).</li>
 *   <li><b>Demon-Dweller</b>: the thin sword. Soaks up half of every magic hit into {@code stored} magic; its slashes carry some of it and
 *   hold G fires all of it back.</li>
 *   <li><b>Demon-Destroyer</b>: its cuts clear harmful effects (curses, poisons, slowness...) from him and squadmates nearby.</li>
 *   <li><b>Demon-Slayer Katana</b>: fast, long-reach slashes (reach +2, cooldowns x0.7, damage x0.9). Unlocked through training.</li>
 * </ul>
 */
public enum AstaSword {
	SLAYER("demon_slayer", 1.2f, 1.15f, 0.0),
	DWELLER("demon_dweller", 0.95f, 1.0f, 0.0),
	DESTROYER("demon_destroyer", 1.0f, 1.0f, 0.0),
	KATANA("demon_slayer_katana", 0.9f, 0.7f, 2.0);

	public final String id;
	public final float damage;
	public final float cooldown;
	public final double reach;

	AstaSword(String id, float damage, float cooldown, double reach) {
		this.id = id;
		this.damage = damage;
		this.cooldown = cooldown;
		this.reach = reach;
	}

	public String nameKey() {
		return "item.projecthero." + id;
	}

	public static AstaSword of(int ordinal) {
		AstaSword[] v = values();
		return v[Math.max(0, Math.min(v.length - 1, ordinal))];
	}
}
