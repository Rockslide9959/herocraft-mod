package com.projecthero.mod.shangchi.dojo;

import java.util.UUID;

import com.projecthero.mod.shangchi.temple.KungFuFoe;
import com.projecthero.mod.shangchi.temple.MasterTrial;
import com.projecthero.mod.shangchi.temple.Trial;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Shang-Chi: one player in one of the martial artist's first two lessons. Any number of players at once, each in their own. */
public abstract class Lesson implements Trial {
	protected final MartialArtist teacher;
	protected final ServerPlayer p;
	private int away;
	protected boolean ended;

	Lesson(MartialArtist teacher, ServerPlayer p) {
		this.teacher = teacher;
		this.p = p;
	}

	public static Lesson of(ServerPlayer p) {
		return MasterTrial.of(p) instanceof Lesson l ? l : null;
	}

	/** Once a tick, from the teacher. False: it is over. */
	final boolean step() {
		if (ended) {
			return false;
		}
		if (p.isRemoved() || !p.isAlive() || p.isCreative() || p.isSpectator() || p.level() != teacher.level()) {
			leave(p.getUUID(), p, null);
			return false;
		}
		MasterTrial.hold(p);
		if (p.isFallFlying()) {
			p.stopFallFlying();
		}
		if (p.getAbilities().mayfly || p.getAbilities().flying) {
			p.getAbilities().mayfly = p.getAbilities().flying = false;
			p.onUpdateAbilities();
		}
		if (teacher.inYard(p.position())) {
			away = 0;
		} else if (++away > 60) {
			leave(p.getUUID(), p, "left");
			return false;
		}
		tick();
		return !ended;
	}

	protected abstract void tick();

	/** Whatever this lesson showed them is put away. */
	protected void clean() {
	}

	protected final void passed() {
		end();
		teacher.passed(p);
	}

	private void end() {
		if (!ended) {
			ended = true;
			clean();
			MasterTrial.remove(p.getUUID(), p);
		}
	}

	@Override
	public void leave(UUID id, ServerPlayer who, String key) {
		boolean was = ended;
		end();
		if (!was && who != null && key != null) {
			teacher.say(who, key);
		}
	}

	@Override
	public void fall(ServerPlayer who) {
		KungFuFoe.mend(who);
	}

	@Override
	public boolean over() {
		return teacher.isRemoved();
	}

	@Override
	public Level trialLevel() {
		return teacher.level();
	}

	@Override
	public Vec3 trialPosition() {
		return teacher.position();
	}

	protected void bar(String key, Object... args) {
		p.displayClientMessage(Component.translatable("message.projecthero.martial_artist." + key, args).withStyle(ChatFormatting.GOLD), true);
	}

	/** Only for their ears. */
	protected void note(SoundEvent s, BlockPos at, float volume, float pitch) {
		p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(s), SoundSource.NEUTRAL, at.getX() + 0.5,
				at.getY() + 0.5, at.getZ() + 0.5, volume, pitch, 0));
	}
}
