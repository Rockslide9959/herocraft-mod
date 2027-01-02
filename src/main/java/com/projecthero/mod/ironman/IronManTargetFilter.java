package com.projecthero.mod.ironman;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves;
import com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity;
import com.projecthero.mod.ironman.entity.SentryBody;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.network.IronManTargetKindsPayload;
import com.projecthero.mod.squad.Squads;
import com.projecthero.mod.titanshifter.entity.TitanFormEntity;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.12 (user: "change the targetting to filter hostile mobs and stuff"): the ONE answer to "who does my suit go for?". The outline
 * ({@link IronManHighlight}), the lock-on ({@link IronManTargeting}) and every weapon of a WORN suit that picks its own target ask
 * here; what you aim at by hand never does. Suits in Sentry Mode, drones and area effects keep {@link HeroTargets#isHostile}.
 *
 * <p>The choice belongs to the player, not to a suit ({@link ModAttachments#IRON_MAN_TARGET_FILTER}): a {@link Preset} and the groups of
 * Custom, packed into one number. Friends ({@link Kind#FRIEND}) are never a target; whoever you are fighting ({@link Kind#FIGHT})
 * always is, until the suit is set to Off.
 *
 * <p>A client can't know who is angry at you, who is in your squad or who you are fighting, so the server tells the WEARER ALONE where
 * {@link #guess} is wrong ({@link IronManTargetKindsPayload}). Nothing is ever set on the mob: see {@link IronManHighlight}.
 */
public final class IronManTargetFilter {
	/** The five switches, in the order of the Targeting page. */
	public enum Group {
		HOSTILE, NEUTRAL, ANIMALS, VILLAGERS, PLAYERS;

		public final int bit = 1 << ordinal();

		public String key() {
			return "projecthero.targeting.group." + name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	/** In the order they are flicked through. */
	public enum Preset {
		HOSTILE(1), HOSTILE_PLAYERS(1 | 16), EVERYTHING(31), CUSTOM(0), OFF(0);

		final int mask;

		Preset(int mask) {
			this.mask = mask;
		}

		public String key() {
			return "projecthero.targeting.preset." + name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	/** What one creature is to one wearer. */
	public enum Kind {
		HOSTILE(Group.HOSTILE), NEUTRAL(Group.NEUTRAL), ANIMAL(Group.ANIMALS), VILLAGER(Group.VILLAGERS), PLAYER(Group.PLAYERS),
		/** You hit it, or it hit you or your squad, a moment ago. */
		FIGHT(null),
		/** You, your squad, your pets and suits, and display stands. */
		FRIEND(null);

		final Group group;

		Kind(Group group) {
			this.group = group;
		}
	}

	private static final Preset[] PRESETS = Preset.values();
	private static final Kind[] KINDS = Kind.values();
	private static final int ALL_GROUPS = 31;
	/** Hostile, with no own ticks made yet. */
	public static final int DEFAULT = 0;
	/** How often (ticks) the wearer hears who is angry, friend or in the fight. */
	private static final int TELL_EVERY = 10;
	/** What each wearer was told last. Weak: a relog or a respawn is a new player, who is told again. */
	private static final Map<ServerPlayer, List<Integer>> TOLD = new WeakHashMap<>();

	private IronManTargetFilter() {
	}

	// ================================================================== the choice

	public static int packed(Player p) {
		return p.getAttachedOrElse(ModAttachments.IRON_MAN_TARGET_FILTER, DEFAULT);
	}

	public static Preset preset(int packed) {
		return PRESETS[Math.floorMod(packed & 7, PRESETS.length)];
	}

	/** The groups ticked for Custom (0 = never used). */
	public static int custom(int packed) {
		return packed >> 3 & ALL_GROUPS;
	}

	public static int pack(Preset preset, int custom) {
		return preset.ordinal() | (custom & ALL_GROUPS) << 3;
	}

	/** The groups that are on. */
	public static int mask(int packed) {
		Preset preset = preset(packed);
		return preset == Preset.CUSTOM ? custom(packed) : preset.mask;
	}

	/** The next preset ({@code step} 1) or the one before (-1). Custom is passed over until it has a tick. */
	public static int flick(int packed, int step) {
		int at = preset(packed).ordinal();
		do {
			at = Math.floorMod(at + step, PRESETS.length);
		} while (PRESETS[at] == Preset.CUSTOM && custom(packed) == 0);
		return pack(PRESETS[at], custom(packed));
	}

	/** One switch of the Targeting page: always your own ticks from then on, starting from what was on. */
	public static int toggle(int packed, Group group) {
		return pack(Preset.CUSTOM, mask(packed) ^ group.bit);
	}

	/** A preset button. Custom opened for the first time starts from what was on. */
	public static int choose(int packed, Preset preset) {
		int custom = custom(packed);
		return pack(preset, preset == Preset.CUSTOM && custom == 0 ? mask(packed) : custom);
	}

	/** Server: what the client asked for, whatever it sent. */
	public static void set(ServerPlayer p, int packed) {
		int clean = pack(preset(packed), custom(packed));
		if (packed(p) != clean) {
			p.setAttached(ModAttachments.IRON_MAN_TARGET_FILTER, clean);
		}
	}

	// ================================================================== who is who

	/** Does this choice go for that kind? */
	public static boolean wants(int packed, Kind kind) {
		if (kind == Kind.FRIEND || preset(packed) == Preset.OFF) {
			return false;
		}
		return kind == Kind.FIGHT || (mask(packed) & kind.group.bit) != 0;
	}

	/** From the creature alone, on either side. Players count as friends until the server says otherwise. */
	public static Kind guess(Player viewer, Entity e) {
		if (e == viewer || e instanceof Player || e instanceof ArmorStand || e instanceof SentryBody
				|| e instanceof OwnableEntity pet && viewer != null && viewer.getUUID().equals(pet.getOwnerUUID())) {
			return Kind.FRIEND;
		}
		if (e instanceof TitanFormEntity) {
			return Kind.PLAYER;
		}
		if (e instanceof IronGolem) {
			return Kind.VILLAGER;
		}
		if (e instanceof NeutralMob || e instanceof Piglin) {
			return Kind.NEUTRAL;
		}
		if (e instanceof Enemy) {
			return Kind.HOSTILE;
		}
		if (e instanceof Animal || e instanceof WaterAnimal || e instanceof AmbientCreature || e instanceof Allay) {
			return Kind.ANIMAL;
		}
		return Kind.VILLAGER; // villagers, traders, golems and the mod's own people
	}

	/** Server: the truth, with squads, pets, anger and the running fight. */
	public static Kind kind(Player p, LivingEntity e) {
		if (e == p || e instanceof ArmorStand || Squads.areAllies(p, e) || e instanceof IronManHoloDecoyEntity decoy && decoy.isAlliedTo(p)) {
			return Kind.FRIEND;
		}
		UUID owner = HeroTargets.ownerOf(e);
		if (owner != null && (owner.equals(p.getUUID()) || Squads.protectsPet(p, owner))) {
			return Kind.FRIEND;
		}
		if (HeroTargets.hunts(p, e)) {
			return Kind.HOSTILE;
		}
		Kind kind = e instanceof Player || e instanceof SentryBody ? Kind.PLAYER : guess(p, e);
		if (kind != Kind.PLAYER && kind != Kind.HOSTILE && EraOneMk5Moves.boss(e)) {
			return Kind.HOSTILE;
		}
		return kind != Kind.HOSTILE && HeroTargets.fighting(p, e) ? Kind.FIGHT : kind;
	}

	/** Server: may a weapon of {@code p}'s worn suit pick {@code e} by itself? */
	public static boolean picks(Player p, LivingEntity e) {
		return HeroTargets.canHarm(p, e) && wants(packed(p), kind(p, e));
	}

	/** Everything in {@code box} a worn suit's weapon may pick by itself. */
	public static List<LivingEntity> picks(Level level, Player p, AABB box) {
		return level.getEntitiesOfClass(LivingEntity.class, box, e -> picks(p, e));
	}

	/** The same within {@code radius} of {@code centre}. */
	public static List<LivingEntity> around(ServerPlayer p, Vec3 centre, double radius) {
		return com.projecthero.mod.hero.power.AbilityHelpers.living(p.serverLevel(), centre, radius, e -> picks(p, e));
	}

	// ================================================================== telling the wearer

	/** Every tick for everybody; {@code suit} is null for who has no helmet on. */
	public static void tick(ServerPlayer p, IronManSuit suit) {
		if (suit == null) {
			if (TOLD.remove(p) != null) {
				ServerPlayNetworking.send(p, new IronManTargetKindsPayload(List.of()));
			}
			return;
		}
		if ((p.tickCount + p.getId()) % TELL_EVERY != 0) {
			return;
		}
		List<Integer> now = preset(packed(p)) == Preset.OFF ? List.of() : exceptions(p, Math.max(suit.targetScanRange(), suit.passiveHighlightRange()));
		if (!now.equals(TOLD.put(p, now))) {
			ServerPlayNetworking.send(p, new IronManTargetKindsPayload(now));
		}
	}

	/** Who around {@code p} is not what {@link #guess} says, nearest first. Somebody invisible or cloaked is never given away. */
	static List<Integer> exceptions(ServerPlayer p, double range) {
		List<LivingEntity> odd = p.level().getEntitiesOfClass(LivingEntity.class, HeroTargets.around(IronManHighlight.sphereCentre(p), range),
				e -> e != p && !(e instanceof SentryBody) && e.isAlive() && !e.isSpectator()
						&& !(e instanceof Player other && (other.isInvisible() || SuitCloak.hides(other))) && kind(p, e) != guess(p, e));
		if (odd.size() > IronManTargetKindsPayload.MAX) {
			odd.sort(java.util.Comparator.comparingDouble(p::distanceToSqr));
			odd = odd.subList(0, IronManTargetKindsPayload.MAX);
		}
		List<Integer> out = new ArrayList<>(odd.size());
		for (LivingEntity e : odd) {
			out.add(e.getId() << 3 | kind(p, e).ordinal());
		}
		return out;
	}

	public static void clearSessionState() {
		TOLD.clear();
	}

	// ---- the wearer's own client

	private static Map<Integer, Kind> clientKinds = Map.of();

	/** Client: the whole list, in place of the last one. */
	public static void clientKinds(List<Integer> packed) {
		Map<Integer, Kind> kinds = new java.util.HashMap<>();
		for (int one : packed) {
			kinds.put(one >> 3, KINDS[Math.min(one & 7, KINDS.length - 1)]);
		}
		clientKinds = kinds;
	}

	/** Either side: what {@code e} is to {@code viewer}, as far as that side knows. */
	public static Kind seen(Player viewer, LivingEntity e) {
		if (!e.level().isClientSide()) {
			return kind(viewer, e);
		}
		Kind told = clientKinds.get(e.getId());
		return told != null ? told : guess(viewer, e);
	}
}
