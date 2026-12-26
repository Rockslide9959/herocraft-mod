package com.projecthero.mod.dampener;

import java.util.Set;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.combat.MeleeBonus;
import com.projecthero.mod.falcon.Falcon;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.RepulsorBoots;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.entity.LentFlight;
import com.projecthero.mod.powerarmour.PowerArmour;
import com.projecthero.mod.punisher.PunisherAbilityManager;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/**
 * v0.18.11: machines and villains near a Power Dampener. The user: Iron Man suits are weakened, not shut down.
 * <ul>
 *   <li><b>Weakened</b> (stays on, no flight, weapons at half damage): every Iron Man suit, worn, lent or standing on its own, Power Armour
 *       and the Falcon's gear. Bare Repulsor boots don't fly.</li>
 *   <li><b>Untouched</b>: the Punisher's guns, everyone's plain weapons, bows and tools.</li>
 *   <li><b>Off like a power</b>: everything else, also where a machine is the power (Doctor Doom, Ant-Man, Cyborg, Blue Beetle, Max Steel).</li>
 *   <li><b>Small villains</b> ({@link #VILLAINS}) hit half as hard and keep their special moves to themselves. Bosses don't care.</li>
 * </ul>
 */
public final class DampenedTech {
	public static final float WEAKENED = 0.5f;
	/** The small villains and criminals a dampener weakens. No boss is in it. */
	public static final TagKey<EntityType<?>> VILLAINS = TagKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id("dampened_villains"));
	/** Hero items whose right-click does nothing with the powers off. They still swing as the weapon they are. */
	public static final TagKey<Item> ITEMS = TagKey.create(Registries.ITEM, ProjectHeroMod.id("dampened_items"));

	/** The packages whose entities are a player's power taking shape. */
	private static final Set<String> POWER_PACKAGES = Set.of("adamwarlock", "allmight", "arthur", "asta", "beastboy", "bluebeetle", "cyborg", "doctorfate",
			"doomarmour", "gambit", "ghostrider", "greenlantern", "hero", "hulk", "kryptonian", "luffy", "maxsteel", "miraculous", "moonknight", "nova",
			"omnitrix", "power", "quirk", "raven", "rogue", "saiyan", "sentry", "shangchi", "shazam", "silversurfer", "speedforce", "spider", "spin", "stand",
			"starfire", "supersoldier", "symbiote", "undead", "viltrumitepower", "vision");
	private static final Set<String> POWER_DAMAGE = Set.of("alien_fire", "alien_strike", "golden_spin", "sentry_light", "sentry_void", "shazam_lightning",
			"spin_charge", "tusk_finale", "tusk_nail");
	private static final String ROOT = "com.projecthero.mod.";
	private static final ClassValue<Boolean> POWER_CLASS = new ClassValue<>() {
		@Override
		protected Boolean computeValue(Class<?> type) {
			String n = type.getName();
			if (!n.startsWith(ROOT)) {
				return false;
			}
			int dot = n.indexOf('.', ROOT.length());
			// what a player threw and gets back, or is part of him, flies on
			return dot > 0 && POWER_PACKAGES.contains(n.substring(ROOT.length(), dot)) && !n.contains("SteelBall") && !n.contains("Shield") && !n.contains("UndeadPart");
		}
	};

	private DampenedTech() {
	}

	/** In a suit that is a machine: an Iron Man suit of their own or a lent one, or Power Armour. */
	public static boolean suited(Player p) {
		return IronManArmor.wearingAnyIronMan(p) || LentFlight.suitId(p) != null || PowerArmour.wearing(p);
	}

	private static boolean weakened(ServerPlayer p) {
		return suited(p) || Falcon.ownsKeys(p);
	}

	/** No jets with the powers off: whatever is flying them lets go. */
	static void ground(ServerPlayer p) {
		if (IronManFlight.isFlying(p)) {
			IronManFlight.setFlying(p, false);
		}
		if (RepulsorBoots.isFlying(p)) {
			RepulsorBoots.setFlying(p, false);
		}
		if (Falcon.flying(p)) {
			Falcon.stopFlying(p);
		}
	}

	public static boolean smallVillain(Entity e) {
		return e instanceof Mob && e.getType().is(VILLAINS);
	}

	/** Is this entity a player's power, not a thing? */
	public static boolean powerThing(Entity e) {
		return e != null && POWER_CLASS.get(e.getClass());
	}

	private static boolean powerDamage(DamageSource s) {
		ResourceLocation id = s.typeHolder().unwrapKey().map(k -> k.location()).orElse(null);
		return id != null && ProjectHeroMod.MOD_ID.equals(id.getNamespace()) && POWER_DAMAGE.contains(id.getPath());
	}

	/** A hit that must not land: made by a power, and either whoever made it has theirs off or it reached into a field from outside. */
	static boolean refusesHit(LivingEntity victim, DamageSource s) {
		if (!(s.getEntity() instanceof ServerPlayer dealer)) {
			return false;
		}
		if (s.getDirectEntity() == dealer && victim != dealer && PowersOff.cuffed(dealer)) {
			return true; // hands tied: guns and suit weapons too
		}
		boolean power = powerDamage(s) || s.getDirectEntity() != dealer && powerThing(s.getDirectEntity())
				|| PowersOff.acting(dealer) && !weakened(dealer) && !PunisherAbilityManager.hasContext(dealer);
		return power && (PowersOff.off(dealer) || DampenerFields.covers(victim));
	}

	/** {@code DampenedHitMixin}: what is left of a landed hit from a weakened machine or villain. */
	public static float scale(LivingEntity victim, DamageSource s, float amount) {
		Entity dealer = s.getEntity(), direct = s.getDirectEntity();
		if (dealer == null || victim.level().isClientSide()) {
			return amount;
		}
		if (direct instanceof IronManSentryEntity || dealer instanceof IronManSentryEntity) {
			return DampenerFields.covers(direct instanceof IronManSentryEntity ? direct : dealer) ? amount * WEAKENED : amount;
		}
		if (dealer instanceof ServerPlayer p) {
			if (!PowersOff.off(p) || !weakened(p)) {
				return amount;
			}
			boolean plain = direct == p ? s.is(DamageTypes.PLAYER_ATTACK) && MeleeBonus.isWeapon(p.getMainHandItem()) && !PowersOff.acting(p)
					: direct != null && !ProjectHeroMod.MOD_ID.equals(BuiltInRegistries.ENTITY_TYPE.getKey(direct.getType()).getNamespace());
			return plain ? amount : amount * WEAKENED;
		}
		// a pet in an Iron Man suit bites for half like the suit's own weapons
		return (smallVillain(dealer) || dealer instanceof LivingEntity pet && SentryLend.onPet(pet) != null) && DampenerFields.covers(dealer) ? amount * WEAKENED : amount;
	}

	/** A shot from the shoulders of a pet's suit counts as its owner's hit, so it is the pet that has to be in a field (and never half of a half). */
	public static float petShot(ServerPlayer owner, LivingEntity pet, float amount) {
		return DampenerFields.covers(pet) && !(PowersOff.off(owner) && weakened(owner)) ? amount * WEAKENED : amount;
	}
}
