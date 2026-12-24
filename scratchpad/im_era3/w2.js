const B='src/main/java/com/projecthero/mod/ironman/',C='src/client/java/com/projecthero/mod/client/';
const S=B+'entity/IronManSentryEntity.java',W='com.projecthero.mod.ironman.ability.era1.EraThreeWraith';
module.exports=[
[B+'suit/IronManSuits.java',`			EraThree.Def d = EraThree.def(id);
			register(comicKit(IronManSuit.Builder.of(id), com.projecthero.mod.ironman.ability.IronManComicKit.SLOT_C)
`,`			EraThree.Def d = EraThree.def(id);
			IronManSuit.Builder own = comicKit(IronManSuit.Builder.of(id), com.projecthero.mod.ironman.ability.IronManComicKit.SLOT_C);
			if (EraThree.WRAITH.equals(id)) {
				own.stealth(); // silent steps, jets and landings; sculk hears nothing
			}
			register(own
`],
[S,`		updateLight(level);
		if (boltCooldown > 0) {
			boltCooldown--;
		}
		if (isOpen()) {`,`		boolean wraith = ${W}.SUIT.equals(suitId());
		if (!wraith) {
			updateLight(level);
		}
		if (boltCooldown > 0) {
			boltCooldown--;
		}
		if (isOpen()) {`],
[S,`		boolean retarget = target == null || !target.isAlive() || tickCount % RETARGET_TICKS == 0;
		if (mode == REGULAR) {
			if (retarget || distanceTo(target) > stayRange()) {
				target = pickStayTarget(level, owner);
			}`,`		boolean retarget = target == null || !target.isAlive() || tickCount % RETARGET_TICKS == 0;
		if (wraith && tickCount % ${W}.SCOUT_EVERY == 0) {
			${W}.sentryScout(this, owner);
		}
		boolean holdFire = wraith && mode != DEFENSIVE; // the scout stays hidden until something hits its owner
		if (mode == REGULAR) {
			if (holdFire) {
				target = hurtOwner(owner);
			} else if (retarget || distanceTo(target) > stayRange()) {
				target = pickStayTarget(level, owner);
			}`],
[S,`			if (retarget) {
				target = pickGuardTarget(level, owner);
			}
			if (mode == DEFENSIVE && target`,`			if (holdFire) {
				target = hurtOwner(owner);
			} else if (retarget) {
				target = pickGuardTarget(level, owner);
			}
			if (mode == DEFENSIVE && target`],
[S,`		if (target != null) {
			engageCenturion(level, owner, target);
		}
	}

	/** v0.18.11 Era III: pay a share`,`		if (target != null) {
			com.projecthero.mod.ironman.ability.era1.EraThreeCommon.sentryActing = true;
			try {
				engageCenturion(level, owner, target);
			} finally {
				com.projecthero.mod.ironman.ability.era1.EraThreeCommon.sentryActing = false;
			}
		}
	}

	/** v0.18.11 Mk XII Wraith: whoever hit the owner lately, near enough to shoot; null = nobody. */
	private LivingEntity hurtOwner(ServerPlayer owner) {
		LivingEntity e = owner.getLastHurtByMob();
		return e != null && owner.tickCount - owner.getLastHurtByMobTimestamp() < HeroTargets.RECENT_ATTACK_TICKS && validTarget(owner, e)
				&& distanceTo(e) <= ${W}.SCOUT_RANGE ? e : null;
	}

	/** v0.18.11: a parked, running Mk XII Wraith can't be seen; its owner and their squad see a ghost of it ({@code IronManSentryRenderer}). */
	private void hideWraith() {
		boolean hide = ${W}.SUIT.equals(suitId()) && phase == PHASE_IDLE && powered() && !isOpen() && !busy();
		if (isInvisible() != hide) {
			setInvisible(hide);
		}
	}

	/** v0.18.11 Era III: pay a share`],
[S,`if (boltCooldown <= 0 && distanceTo(t) > com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.SENTRY_ROCKET_MIN_RANGE) {
			com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.sentryRockets(owner, shoulders, right, t, d.rocket());`,`if (d.rocketTicks() > 0 && boltCooldown <= 0 && distanceTo(t) > com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.SENTRY_ROCKET_MIN_RANGE) {
			com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.sentryRockets(owner, shoulders, right, t, d.rocket());`],
[S,`			fireCooldown = d.repulsorTicks();
			IronManSounds.play(this, IronManSounds.REPULSOR_BLAST, 0.9f, 0.9f);`,`			fireCooldown = d.repulsorTicks();
			if (!${W}.SUIT.equals(suitId())) { // the Wraith's shots are silent
				IronManSounds.play(this, IronManSounds.REPULSOR_BLAST, 0.9f, 0.9f);
			}`],
[S,`	private void tickReactor(ServerPlayer owner) {
`,`	private void tickReactor(ServerPlayer owner) {
		hideWraith();
`],
[S,`	private void thrusterFx(float hspeed) {
`,`	private void thrusterFx(float hspeed) {
		if (isInvisible()) {
			return;
		}
`],
[C+'ironman/IronManHoloDecoyRenderer.java','	private static final class Tinted implements','	static final class Tinted implements'],
[C+'ironman/IronManSentryRenderer.java',`		if (sentry.level() == null) {
			return;
		}
`,`		if (sentry.level() == null || sentry.isInvisible() && !seesGhost(sentry)) {
			return;
		}
`],
[C+'ironman/IronManSentryRenderer.java',`			dispatcher.render(stand, 0.0, 0.0, 0.0, 0.0f, partialTick, pose, buffers, packedLight);
`,`			dispatcher.render(stand, 0.0, 0.0, 0.0, 0.0f, partialTick, pose, sentry.isInvisible() ? ghost(buffers) : buffers, packedLight);
`],
[C+'ironman/IronManSentryRenderer.java',`	/** v0.18.11 Era III: the five suits`,`	/** v0.18.11 Mk XII Wraith: only its owner and their squad see the parked, cloaked suit. */
	private static boolean seesGhost(IronManSentryEntity sentry) {
		var me = Minecraft.getInstance().player;
		java.util.UUID owner = sentry.ownerId();
		return me != null && owner != null && (owner.equals(me.getUUID())
				|| com.projecthero.mod.client.squad.SquadClient.get().members().stream().anyMatch(m -> owner.equals(m.id())));
	}

	private static final java.util.regex.Pattern TEXTURE = java.util.regex.Pattern.compile("([a-z0-9_.-]+:[a-z0-9_./-]+\\\\.png)");
	private static final Map<net.minecraft.client.renderer.RenderType, net.minecraft.client.renderer.RenderType> GHOST_TYPES = new java.util.HashMap<>();

	/** The same armour, see-through with a violet cast: each layer's own texture on a translucent render type. */
	private static MultiBufferSource ghost(MultiBufferSource buffers) {
		return type -> new IronManHoloDecoyRenderer.Tinted(buffers.getBuffer(GHOST_TYPES.computeIfAbsent(type, t -> {
			var m = TEXTURE.matcher(t.toString());
			return m.find() ? net.minecraft.client.renderer.RenderType.entityTranslucent(ResourceLocation.parse(m.group(1))) : t;
		})), 0x70B9A6FF, true);
	}

	/** v0.18.11 Era III: the five suits`],
[C+'ironman/IronManSentryRenderer.java','return sentry.eraThree() && !sentry.busy()','return sentry.eraThree() && !sentry.busy() && (!sentry.isInvisible() || seesGhost(sentry))'],
];
