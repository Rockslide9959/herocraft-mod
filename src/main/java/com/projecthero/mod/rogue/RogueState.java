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

import net.minecraft.network.codec.ByteBufCodecs;

/**
 * v0.18.2 Rogue: the whole power for one player, synced to everyone. Only {@link Rogue} changes it, always through a {@link #copy()}.
 * {@link #kinds} and {@link #awakened} stay when the power is lost. Times are game times.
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
	/** What she stole ({@link RogueSteal}, "" = nothing), from whom, until when, and how often she can still use it (-1 = no limit). */
	public String held = "";
	public String from = "";
	public long heldUntil;
	public int uses = -1;
	/** Entity types drained on the way to the second awakening. */
	public List<String> kinds = new ArrayList<>();
	public Map<String, Long> readyAt = new HashMap<>();

	private record Move(String id, long at, int target) {
		static final Codec<Move> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("id").forGetter(Move::id),
				Codec.LONG.fieldOf("at").forGetter(Move::at), Codec.INT.fieldOf("target").forGetter(Move::target)).apply(i, Move::new));
	}

	private record Held(String id, String from, long until, int uses) {
		static final Codec<Held> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("id").forGetter(Held::id),
				Codec.STRING.fieldOf("from").forGetter(Held::from), Codec.LONG.fieldOf("until").forGetter(Held::until),
				Codec.INT.fieldOf("uses").forGetter(Held::uses)).apply(i, Held::new));
	}

	private static RogueState of(boolean hasPower, boolean awakened, boolean flying, boolean bare, Move move, Held held, List<String> kinds,
			Map<String, Long> readyAt) {
		RogueState s = new RogueState();
		s.hasPower = hasPower;
		s.awakened = awakened;
		s.flying = flying;
		s.bare = bare;
		s.move = move.id;
		s.moveAt = move.at;
		s.target = move.target;
		s.held = held.id;
		s.from = held.from;
		s.heldUntil = held.until;
		s.uses = held.uses;
		s.kinds = new ArrayList<>(kinds);
		s.readyAt = new HashMap<>(readyAt);
		return s;
	}

	public RogueState copy() {
		return of(hasPower, awakened, flying, bare, new Move(move, moveAt, target), new Held(held, from, heldUntil, uses), kinds, readyAt);
	}

	public static final Codec<RogueState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("has_power", false).forGetter(s -> s.hasPower),
			Codec.BOOL.optionalFieldOf("awakened", false).forGetter(s -> s.awakened),
			Codec.BOOL.optionalFieldOf("flying", false).forGetter(s -> s.flying),
			Codec.BOOL.optionalFieldOf("bare", false).forGetter(s -> s.bare),
			Move.CODEC.optionalFieldOf("move", new Move("", 0L, -1)).forGetter(s -> new Move(s.move, s.moveAt, s.target)),
			Held.CODEC.optionalFieldOf("held", new Held("", "", 0L, -1)).forGetter(s -> new Held(s.held, s.from, s.heldUntil, s.uses)),
			Codec.STRING.listOf().optionalFieldOf("kinds", List.of()).forGetter(s -> new ArrayList<>(s.kinds)),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("ready_at", Map.of()).forGetter(s -> new HashMap<>(s.readyAt))
	).apply(i, RogueState::of));

	public static final AttachmentType<RogueState> STATE = AttachmentRegistry.create(ProjectHeroMod.id("rogue_state"),
			b -> b.persistent(CODEC).copyOnDeath().syncWith(ByteBufCodecs.fromCodecWithRegistries(CODEC), AttachmentSyncPredicate.all()));

	static void initialize() {
		// loading the class registers the attachment
	}
}
