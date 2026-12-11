package com.projecthero.mod.rogue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;

/**
 * v0.18.2 Rogue: the whole power for one player, synced to everyone. Only {@link Rogue} changes it, always through a {@link #copy()}.
 * {@link #kinds}, {@link #awakened} and the permanent {@link #psyches} stay when the power is lost. Times are game times.
 *
 * <p>v0.18.5 moveset rework: up to {@link RogueConfig#BORROWED_SLOTS} {@link #borrowed} moves (each for a minute), up to
 * {@link RogueConfig#PSYCHE_SLOTS} permanent {@link #psyches} from Total Drains, which one C uses ({@link #selected}), the psyches a
 * Total Drain offers her to keep ({@link #offer}) and the memories she took ({@link #memories}).
 */
public final class RogueState {
	public boolean hasPower;
	public boolean awakened;
	public boolean flying;
	public boolean bare;
	/** The move being played ("" = none), since when, and on whom (entity id, -1 = nobody). */
	public String move = "";
	public long moveAt;
	public int target = -1;
	/** Stolen moves she holds for a while, oldest first. */
	public List<Borrowed> borrowed = new ArrayList<>();
	/** Moves she keeps for good. */
	public List<Psyche> psyches = new ArrayList<>();
	/** The stolen move on C ("" = the newest borrowed one). */
	public String selected = "";
	/** A Total Drain's choice: what she may keep, from whom, until when. */
	public List<String> offer = new ArrayList<>();
	public String offerFrom = "";
	public long offerUntil;
	/** What she saw in other heads, newest first. */
	public List<Memory> memories = new ArrayList<>();
	/** Entity types drained on the way to the second awakening. */
	public List<String> kinds = new ArrayList<>();
	public Map<String, Long> readyAt = new HashMap<>();

	/** {@code uses} -1 = as often as the cooldown allows. */
	public record Borrowed(String id, String from, long until, int uses) {
		static final Codec<Borrowed> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("id").forGetter(Borrowed::id),
				Codec.STRING.optionalFieldOf("from", "").forGetter(Borrowed::from), Codec.LONG.fieldOf("until").forGetter(Borrowed::until),
				Codec.INT.optionalFieldOf("uses", -1).forGetter(Borrowed::uses)).apply(i, Borrowed::new));

		Borrowed used() {
			return new Borrowed(id, from, until, uses < 0 ? -1 : Math.max(0, uses - 1));
		}
	}

	public record Psyche(String id, String from) {
		static final Codec<Psyche> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("id").forGetter(Psyche::id),
				Codec.STRING.optionalFieldOf("from", "").forGetter(Psyche::from)).apply(i, Psyche::new));
	}

	public record Memory(Component text, long at) {
		static final Codec<Memory> CODEC = RecordCodecBuilder.create(i -> i.group(ComponentSerialization.CODEC.fieldOf("text").forGetter(Memory::text),
				Codec.LONG.fieldOf("at").forGetter(Memory::at)).apply(i, Memory::new));
	}

	private record Move(String id, long at, int target) {
		static final Codec<Move> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("id").forGetter(Move::id),
				Codec.LONG.fieldOf("at").forGetter(Move::at), Codec.INT.fieldOf("target").forGetter(Move::target)).apply(i, Move::new));
	}

	private record Offer(List<String> ids, String from, long until) {
		static final Codec<Offer> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.listOf().fieldOf("ids").forGetter(Offer::ids),
				Codec.STRING.optionalFieldOf("from", "").forGetter(Offer::from), Codec.LONG.optionalFieldOf("until", 0L).forGetter(Offer::until))
				.apply(i, Offer::new));
	}

	/** The v0.18.2 single stolen move: read once into {@link #borrowed}. */
	private record Held(String id, String from, long until, int uses) {
		static final Codec<Held> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("id").forGetter(Held::id),
				Codec.STRING.fieldOf("from").forGetter(Held::from), Codec.LONG.fieldOf("until").forGetter(Held::until),
				Codec.INT.fieldOf("uses").forGetter(Held::uses)).apply(i, Held::new));
	}

	private record Stolen(List<Borrowed> borrowed, List<Psyche> psyches, String selected, Offer offer, List<Memory> memories) {
		static final Codec<Stolen> CODEC = RecordCodecBuilder.create(i -> i.group(
				Borrowed.CODEC.listOf().optionalFieldOf("borrowed", List.of()).forGetter(Stolen::borrowed),
				Psyche.CODEC.listOf().optionalFieldOf("psyches", List.of()).forGetter(Stolen::psyches),
				Codec.STRING.optionalFieldOf("selected", "").forGetter(Stolen::selected),
				Offer.CODEC.optionalFieldOf("offer", new Offer(List.of(), "", 0L)).forGetter(Stolen::offer),
				Memory.CODEC.listOf().optionalFieldOf("memories", List.of()).forGetter(Stolen::memories)).apply(i, Stolen::new));
	}

	private static RogueState of(boolean hasPower, boolean awakened, boolean flying, boolean bare, Move move, Held held, Stolen stolen,
			List<String> kinds, Map<String, Long> readyAt) {
		RogueState s = new RogueState();
		s.hasPower = hasPower;
		s.awakened = awakened;
		s.flying = flying;
		s.bare = bare;
		s.move = move.id;
		s.moveAt = move.at;
		s.target = move.target;
		s.borrowed = new ArrayList<>(stolen.borrowed);
		if (!held.id.isEmpty() && s.borrowed.isEmpty()) {
			s.borrowed.add(new Borrowed(held.id, held.from, held.until, held.uses));
		}
		s.psyches = new ArrayList<>(stolen.psyches);
		s.selected = stolen.selected;
		s.offer = new ArrayList<>(stolen.offer.ids);
		s.offerFrom = stolen.offer.from;
		s.offerUntil = stolen.offer.until;
		s.memories = new ArrayList<>(stolen.memories);
		s.kinds = new ArrayList<>(kinds);
		s.readyAt = new HashMap<>(readyAt);
		return s;
	}

	public RogueState copy() {
		return of(hasPower, awakened, flying, bare, new Move(move, moveAt, target), new Held("", "", 0L, -1),
				new Stolen(borrowed, psyches, selected, new Offer(offer, offerFrom, offerUntil), memories), kinds, readyAt);
	}

	public static final Codec<RogueState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("has_power", false).forGetter(s -> s.hasPower),
			Codec.BOOL.optionalFieldOf("awakened", false).forGetter(s -> s.awakened),
			Codec.BOOL.optionalFieldOf("flying", false).forGetter(s -> s.flying),
			Codec.BOOL.optionalFieldOf("bare", false).forGetter(s -> s.bare),
			Move.CODEC.optionalFieldOf("move", new Move("", 0L, -1)).forGetter(s -> new Move(s.move, s.moveAt, s.target)),
			Held.CODEC.optionalFieldOf("held", new Held("", "", 0L, -1)).forGetter(s -> new Held("", "", 0L, -1)),
			Stolen.CODEC.optionalFieldOf("stolen", new Stolen(List.of(), List.of(), "", new Offer(List.of(), "", 0L), List.of()))
					.forGetter(s -> new Stolen(s.borrowed, s.psyches, s.selected, new Offer(s.offer, s.offerFrom, s.offerUntil), s.memories)),
			Codec.STRING.listOf().optionalFieldOf("kinds", List.of()).forGetter(s -> new ArrayList<>(s.kinds)),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("ready_at", Map.of()).forGetter(s -> new HashMap<>(s.readyAt))
	).apply(i, RogueState::of));

	public static final AttachmentType<RogueState> STATE = AttachmentRegistry.create(ProjectHeroMod.id("rogue_state"),
			b -> b.persistent(CODEC).copyOnDeath().syncWith(ByteBufCodecs.fromCodecWithRegistries(CODEC), AttachmentSyncPredicate.all()));

	static void initialize() {
		// loading the class registers the attachment
	}
}
