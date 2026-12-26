// v0.18.11 Vision moves: one-off edits, CRLF-safe; every anchor must match exactly once.
const fs = require('fs');
const B = 'src/main/java/com/projecthero/mod/';
const out = [];
function edit(file, pairs) {
  let s = fs.readFileSync(file, 'utf8'); const crlf = s.includes('\r\n'); s = s.replace(/\r\n/g, '\n');
  for (const [a, b] of pairs) {
    const n = s.split(a).length - 1;
    if (n !== 1) throw new Error(file + ': ' + n + ' matches for: ' + a.slice(0, 90));
    s = s.replace(a, () => b);
  }
  out.push([file, crlf ? s.replace(/\n/g, '\r\n') : s]);
}
function cut(s, from, to) { const i = s.indexOf(from), j = s.indexOf(to, i); if (i < 0 || j < 0) throw new Error('cut ' + from); return s.slice(i, j); }
const read = f => fs.readFileSync(f, 'utf8').replace(/\r\n/g, '\n');

// ---- settings
const cfg = B + 'vision/VisionConfig.java', c = read(cfg);
edit(cfg, [
  [cut(c, '	public static final int LANCE_CHARGE_TICKS', '	public static final double LANCE_RANGE'),
`	/** The shortest charge (a tap) and the full one; the damage grows evenly between them. */
	public static final int LANCE_CHARGE_TICKS = 12;
	public static final int LANCE_FULL_TICKS = 2 * S;
	public static final float LANCE_DAMAGE = 20f;
	public static final float LANCE_FULL_DAMAGE = 40f;
`],
  ['	// ---------------------------------------------------------------- Shift+R: Solar Lance',
`	// ---------------------------------------------------------------- R (tap): the quick shot
	/** R let go within this long is a shot; held longer it becomes the beam. */
	public static final int SHOT_TAP_TICKS = 5;
	public static final float SHOT_COST = 4f;
	public static final float SHOT_DAMAGE = 9f;
	public static final int SHOT_COOLDOWN = 8;

	// ---------------------------------------------------------------- Shift+R: Solar Lance`],
  [cut(c, '	// ---------------------------------------------------------------- G: Density Punch', '	public static final double PUNCH_REACH'),
`	// ---------------------------------------------------------------- G: Density Combo (light, phased, diamond slam)
	public static final float COMBO_LIGHT_COST = 4f;
	public static final float COMBO_LIGHT_DAMAGE = 10f;
	public static final float COMBO_PHASED_COST = 6f;
	/** Ignores armour. */
	public static final float COMBO_PHASED_DAMAGE = 11f;
	/** Between two hits, and how long he has to throw the next one. */
	public static final int COMBO_GAP = 8;
	public static final int COMBO_WINDOW = 30;
	/** The slam: 18 to its target, this much to everything else round it. */
	public static final double COMBO_SLAM_RADIUS = 3.0;
	public static final float COMBO_SLAM_SPLASH = 8f;
	public static final float PUNCH_COST = 10f;
	public static final float PUNCH_DAMAGE = 18f;
`],
  [cut(c, '	// ---------------------------------------------------------------- Z: Mind Stone Pulse', '	// ---------------------------------------------------------------- Shift+Z'),
`	/** What he can lift: not bosses or players, up to this much health. G throws it, R blasts it point-blank. */
	public static final float HOLD_MAX_HEALTH = 120f;
	public static final int HOLD_MAX_TICKS = 3 * S;
	public static final double HOLD_THROW_SPEED = 2.4;
	public static final float HOLD_IMPACT_DAMAGE = 10f;
	public static final int HOLD_IMPACT_TICKS = 2 * S;
	public static final float HOLD_BLAST_DAMAGE = 22f;
	public static final float HOLD_BLAST_COST = 10f;

	/** From this much health a creature counts as a boss for Mind Control, Entomb and the lift. */
	public static final float BOSS_HEALTH = 150f;

	// ---------------------------------------------------------------- Z: Mind Control
	public static final float MIND_COST = 35f;
	public static final double MIND_RANGE = 24.0;
	public static final int MIND_TICKS = 20 * S;
	public static final double MIND_HUNT_RADIUS = 16.0;
	public static final int MIND_COOLDOWN = 45 * S;

`],
  ['	public static final int UNLEASH_COOLDOWN = 2 * 60 * S;',
`	/** The finish: the beam doubles for its last moments, then goes up where it points. No blocks are harmed. */
	public static final int UNLEASH_FINISH_TICKS = 12;
	public static final float UNLEASH_BLAST_DAMAGE = 30f;
	public static final double UNLEASH_BLAST_RADIUS = 5.0;
	public static final int UNLEASH_COOLDOWN = 2 * 60 * S;`],
  [cut(c, '	// ---------------------------------------------------------------- C: Synthezoid Grip', '	// ---------------------------------------------------------------- Shift+C'),
`	// ---------------------------------------------------------------- C: Entomb
	public static final float ENTOMB_COST = 20f;
	public static final double ENTOMB_RANGE = 16.0;
	public static final float ENTOMB_DAMAGE = 10f;
	public static final int ENTOMB_TICKS = 5 * S;
	/** A player is only rooted, and only this long. */
	public static final int ENTOMB_PLAYER_TICKS = 30;
	public static final int ENTOMB_SINK_TICKS = 6;
	public static final int ENTOMB_COOLDOWN = 10 * S;

`],
  ['	// ---------------------------------------------------------------- V: Human Hologram (toggle)',
`	/** Landing as diamond from this high shakes the ground. */
	public static final double QUAKE_MIN_FALL = 2.5;
	public static final float QUAKE_DAMAGE = 6f;
	public static final float QUAKE_PER_BLOCK = 0.5f;
	public static final float QUAKE_MAX_DAMAGE = 16f;
	public static final double QUAKE_RADIUS = 4.5;

	// ---------------------------------------------------------------- V: Phase Veil
	public static final float VEIL_COST = 40f;
	public static final double VEIL_RADIUS = 8.0;
	public static final int VEIL_TICKS = 3 * S;
	public static final int VEIL_COOLDOWN = 60 * S;

	// ---------------------------------------------------------------- H: Human Hologram (toggle)`],
  ['	public static final int PHASE_TOGGLE_COOLDOWN = S;',
`	public static final int PHASE_TOGGLE_COOLDOWN = S;
	/** Whoever hits him by hand through it is dazed this long. */
	public static final int PHASE_STUN_TICKS = S;`],
]);

// ---- state: one map for the newer synced marks (the codec has room for 16 fields)
const st = B + 'vision/data/VisionState.java';
edit(st, [
  ['	public VisionState() {\n', `	/** v0.18.11: small synced marks by name ({@link #ANIM}, {@link #ANIM_START}, {@link #HELD}); absent = none. */
	public Map<String, Long> marks = new HashMap<>();
	public static final String ANIM = "anim";
	public static final String ANIM_START = "anim_start";
	public static final String HELD = "held";
	// the move clips (VisionPose)
	public static final int ANIM_SHOT = 1, ANIM_LANCE = 2, ANIM_LIGHT = 3, ANIM_PHASED = 4, ANIM_SLAM = 5, ANIM_REACH = 6, ANIM_THROW = 7,
			ANIM_BLAST = 8, ANIM_MIND = 9, ANIM_DASH = 10, ANIM_DIVE = 11, ANIM_ENTOMB = 12, ANIM_DIAMOND = 13, ANIM_VEIL = 14, ANIM_LAND = 15,
			ANIM_FINISH = 16;

	public long mark(String name) {
		return marks.getOrDefault(name, 0L);
	}

	public VisionState() {
`],
  ['		return new VisionState(hasPower, energy, flying, beam, unleash, unleashStart, lanceStart, hologram, holoChangeAt, intangible, density,\n				dashUntil, diveUntil, abilityReadyAt);',
   '		VisionState n = new VisionState(hasPower, energy, flying, beam, unleash, unleashStart, lanceStart, hologram, holoChangeAt, intangible,\n				density, dashUntil, diveUntil, abilityReadyAt);\n		n.marks = new HashMap<>(marks);\n		return n;'],
  ['					.forGetter(s -> new HashMap<>(s.abilityReadyAt))\n	).apply(i, VisionState::new));',
   `					.forGetter(s -> new HashMap<>(s.abilityReadyAt)),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("marks", Map.of()).forGetter(s -> new HashMap<>(s.marks))
	).apply(i, (power, energy, flying, beam, unleash, unleashStart, lance, holo, holoAt, ghost, dense, dash, dive, ready, marks) -> {
		VisionState s = new VisionState(power, energy, flying, beam, unleash, unleashStart, lance, holo, holoAt, ghost, dense, dash, dive, ready);
		s.marks = new HashMap<>(marks);
		return s;
	}));`],
]);
edit(B + 'vision/data/VisionAttachments.java', [
  ['	private VisionAttachments() {', `	/** v0.18.11, on a mob: who controls its mind. Never saved, so an unload or a restart frees it. */
	public static final AttachmentType<java.util.UUID> CONTROLLER = AttachmentRegistry.create(ProjectHeroMod.id("vision_controller"),
			builder -> builder.syncWith(net.minecraft.core.UUIDUtil.STREAM_CODEC, AttachmentSyncPredicate.all()));
	/** v0.18.11, on anyone under a Phase Veil: when it ends. Never saved. */
	public static final AttachmentType<Long> VEIL_UNTIL = AttachmentRegistry.create(ProjectHeroMod.id("vision_veil_until"),
			builder -> builder.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));
	/** v0.18.11, on an entombed creature: the height it stood at. Saved, so it is put back on top after an unload or a restart. */
	public static final AttachmentType<Double> ENTOMBED_Y = AttachmentRegistry.create(ProjectHeroMod.id("vision_entombed_y"),
			builder -> builder.persistent(com.mojang.serialization.Codec.DOUBLE));

	private VisionAttachments() {`],
]);

// ---- damage
edit(B + 'vision/VisionDamage.java', [
  ['		if (!(entity instanceof ServerPlayer victim) || !Vision.hasPower(victim)) {', `		if (!lethalAdmin) {
			if (VisionVeil.veiled(entity) || source.is(DamageTypes.IN_WALL) && VisionEntomb.entombed(entity)) {
				return false;
			}
			// a controlled creature never harms the one who controls it, his squad or their pets
			java.util.UUID master = VisionMind.controller(source.getEntity());
			if (master != null && entity.level().getPlayerByUUID(master) instanceof ServerPlayer owner
					&& (entity == owner || com.projecthero.mod.squad.Squads.areAllies(owner, entity)
							|| com.projecthero.mod.combat.HeroTargets.isFriendlyPet(owner, entity))) {
				return false;
			}
		}
		if (!(entity instanceof ServerPlayer victim) || !Vision.hasPower(victim)) {`],
  ['		if (Vision.phased(victim)) {\n', `		if (Vision.phased(victim)) {
			if (Vision.intangible(victim) && source.getDirectEntity() instanceof LivingEntity by && by == source.getEntity()
					&& com.projecthero.mod.combat.HeroTargets.canHarm(victim, by) && !VisionMind.isBoss(by)) {
				VisionMoves.stun(by, VisionConfig.PHASE_STUN_TICKS); // his body passes through theirs
			}
`],
]);
edit(B + 'combat/HeroTargets.java', [
  ['	public static UUID ownerOf(Entity e) {\n', `	public static UUID ownerOf(Entity e) {
		UUID master = com.projecthero.mod.vision.VisionMind.controller(e);
		if (master != null) {
			return master; // v0.18.11: Vision's Mind Control
		}
`],
]);

// ---- the H key's request
edit(B + 'vision/network/VisionActionPayload.java', [
  ['	public static final int TOGGLE_FLIGHT = 0;', '	public static final int TOGGLE_FLIGHT = 0;\n	/** v0.18.11: H, the Human Hologram. */\n	public static final int HOLOGRAM = 1;'],
]);
edit(B + 'vision/VisionMod.java', [
  ['					VisionFlight.toggle(p);\n				}\n', '					VisionFlight.toggle(p);\n				} else if (payload.action() == VisionActionPayload.HOLOGRAM) {\n					VisionAbilityManager.pressHologram(p);\n				}\n'],
  ['		VisionDamage.initialize();\n', '		VisionDamage.initialize();\n		VisionEntomb.initialize();\n'],
]);

// ---- keys
const am = B + 'vision/VisionAbilityManager.java', a = read(am);
edit(am, [
  [cut(a, ' *   R  Mind Stone Beam (hold)', ' * </pre>'),
` *   R  quick shot (tap) / Mind Stone Beam (hold)   Shift+R  Solar Lance (hold to charge)
 *   G  Density Combo            Shift+G  Phase Strike (then G throws, R blasts)
 *   Z  Mind Control             Shift+Z  Mind Stone Unleashed
 *   X  Phase Dash               Shift+X  Density Dive
 *   C  Entomb                   Shift+C  Diamond Density (toggle)
 *   V  Phase Veil               Shift+V  Intangibility (toggle)
 *   H  Human Hologram (toggle; Shift+H is the power selector)
`],
  ['H stays the power selector and N does nothing for him.', 'N does nothing for him.'],
  ['	public static final String PULSE = "mind_pulse";', '	public static final String MIND = "mind_control";'],
  ['	public static final String GRIP = "grip";', '	public static final String ENTOMB = "entomb";\n	public static final String VEIL = "phase_veil";'],
  ['	static void tick(ServerPlayer player) {\n	}\n', `	static void tick(ServerPlayer player) {
	}

	/** H (sent by the client when Vision is the power the keys drive). */
	public static void pressHologram(ServerPlayer player) {
		if (hasContext(player) && player.isAlive() && !player.isSpectator()) {
			VisionMoves.use(player, HOLOGRAM);
		}
	}
`],
  ['	/** R (the Mind Stone Beam) is a hold. */\n	public static boolean isHold(String id) {\n		return BEAM.equals(id);', '	/** R (shot or beam) and Shift+R (the lance) act on the release too. */\n	public static boolean isHold(String id) {\n		return BEAM.equals(id) || LANCE.equals(id);'],
  ['shift ? UNLEASH : PULSE;', 'shift ? UNLEASH : MIND;'],
  ['shift ? PHASE : HOLOGRAM;', 'shift ? PHASE : VEIL;'],
  ['shift ? DENSITY : GRIP;', 'shift ? DENSITY : ENTOMB;'],
  ['			case BEAM -> VisionConfig.BEAM_START_COST;', '			case BEAM -> VisionConfig.SHOT_COST;'],
  ['			case PUNCH -> VisionConfig.PUNCH_COST;', '			case PUNCH -> VisionConfig.COMBO_LIGHT_COST;'],
  ['			case PULSE -> VisionConfig.PULSE_COST;', '			case MIND -> VisionConfig.MIND_COST;'],
  ['			case GRIP -> VisionConfig.GRIP_COST;', '			case ENTOMB -> VisionConfig.ENTOMB_COST;\n			case VEIL -> VisionConfig.VEIL_COST;'],
  ['			case PULSE -> VisionConfig.PULSE_COOLDOWN;', '			case MIND -> VisionConfig.MIND_COOLDOWN;'],
  ['			case GRIP -> VisionConfig.GRIP_COOLDOWN;', '			case ENTOMB -> VisionConfig.ENTOMB_COOLDOWN;\n			case VEIL -> VisionConfig.VEIL_COOLDOWN;'],
]);

// ---- moves
const mv = B + 'vision/VisionMoves.java', m = read(mv);
const gripBlock = cut(m, '	// ================================================================ C: Synthezoid Grip', '	// ================================================================ shared');
const newHold = `	// ================================================================ the creature on his arm (Phase Strike)

	/** What he is holding up, or null. */
	public static LivingEntity gripped(ServerPlayer p) {
		Run r = RUNS.get(p.getUUID());
		return r == null ? null : r.gripped;
	}

	/** Not a boss, not a player, up to 120 health. */
	public static boolean grippable(ServerPlayer p, LivingEntity t) {
		return !(t instanceof net.minecraft.world.entity.player.Player) && !VisionMind.isBoss(t) && t.getMaxHealth() <= VisionConfig.HOLD_MAX_HEALTH
				&& !t.isPassenger() && !VisionEntomb.entombed(t) && HeroTargets.canHarm(p, t) && t.getBbHeight() <= 3.5f;
	}

	private static void setHeld(ServerPlayer p, Run r, LivingEntity t) {
		r.gripped = t;
		VisionState n = Vision.state(p).copy();
		if (t == null) {
			n.marks.remove(VisionState.HELD);
		} else {
			r.gripStart = Vision.now(p);
			n.marks.put(VisionState.HELD, (long) t.getId() + 1);
		}
		Vision.save(p, n);
	}

	private static void holdGripped(ServerPlayer p, Run r, long now) {
		LivingEntity t = r.gripped;
		if (t == null) {
			return;
		}
		if (!t.isAlive() || t.isRemoved() || t.level() != p.level() || t.distanceToSqr(p) > 100 || now - r.gripStart > VisionConfig.HOLD_MAX_TICKS) {
			dropGripped(p, r);
			return;
		}
		Vec3 look = p.getLookAngle();
		Vec3 flat = new Vec3(look.x, 0, look.z);
		flat = flat.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : flat.normalize();
		double up = Math.min(1.0, (now - r.gripStart) / 8.0) * 0.7;
		Vec3 at = p.position().add(flat.scale(1.0 + t.getBbWidth() * 0.5)).add(0, up, 0);
		t.setPos(at.x, at.y, at.z);
		t.setDeltaMovement(Vec3.ZERO);
		t.resetFallDistance();
		t.hurtMarked = true;
		if (now % 4 == 0) {
			((ServerLevel) p.level()).sendParticles(Vision.dust(Vision.GOLD, 0.8f), t.getX(), t.getY() + t.getBbHeight() * 0.6, t.getZ(), 3, 0.15,
					0.2, 0.15, 0.0);
		}
	}

	/** G while holding: thrown along his look; it takes 10 when it hits something in the next 2 s, and so does what it hits. */
	static boolean hurl(ServerPlayer p, Run r) {
		LivingEntity t = r.gripped;
		setHeld(p, r, null);
		anim(p, VisionState.ANIM_THROW);
		t.setDeltaMovement(p.getLookAngle().scale(VisionConfig.HOLD_THROW_SPEED).add(0, 0.25, 0));
		t.hurtMarked = true;
		t.resetFallDistance();
		r.thrown = t;
		r.thrownUntil = Vision.now(p) + VisionConfig.HOLD_IMPACT_TICKS;
		Vision.startCooldown(p, VisionAbilityManager.PUNCH, VisionConfig.PUNCH_COOLDOWN);
		Vision.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 0.7f);
		return true;
	}

	/** R while holding: the Mind Stone goes off in its face, 22 and a launch. */
	static boolean pointBlank(ServerPlayer p, Run r) {
		if (!Vision.spend(p, VisionConfig.HOLD_BLAST_COST)) {
			return false;
		}
		LivingEntity t = r.gripped;
		setHeld(p, r, null);
		anim(p, VisionState.ANIM_BLAST);
		t.invulnerableTime = 0;
		Vision.hit(p, t, VisionConfig.HOLD_BLAST_DAMAGE);
		Vec3 look = p.getLookAngle();
		t.setDeltaMovement(look.x * 1.5, 0.35, look.z * 1.5);
		t.hurtMarked = true;
		ServerLevel level = p.serverLevel();
		Vec3 at = t.position().add(0, t.getBbHeight() * 0.7, 0);
		level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(Vision.dust(Vision.GOLD, 1.8f), at.x, at.y, at.z, 30, 0.3, 0.3, 0.3, 0.0);
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 16, 0.2, 0.2, 0.2, 0.2);
		Vision.sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 0.4f, 1.6f);
		Vision.sound(level, at, SoundEvents.BEACON_DEACTIVATE, 0.5f, 2.0f);
		Vision.startCooldown(p, VisionAbilityManager.BEAM, VisionConfig.BEAM_COOLDOWN);
		return true;
	}

	private static void dropGripped(ServerPlayer p, Run r) {
		LivingEntity t = r.gripped;
		if (t == null) {
			return;
		}
		setHeld(p, r, null);
		if (t.isAlive()) {
			t.setDeltaMovement(Vec3.ZERO);
			t.hurtMarked = true;
		}
	}

` + gripBlock.slice(gripBlock.indexOf("\tprivate static void tickThrown")).replace(/GRIP_IMPACT/g, "HOLD_IMPACT");
const pulseBlock = cut(m, '	// ================================================================ Z: Mind Stone Pulse', '	// ================================================================ Shift+Z');
const mindBlock = `	// ================================================================ Z: Mind Control

	static boolean mindControl(ServerPlayer p) {
		LivingEntity target = lookTarget(p, VisionConfig.MIND_RANGE, 0.8);
		if (target == null) {
			Vision.say(p, "message.projecthero.vision.no_target", ChatFormatting.GRAY);
			return false;
		}
		if (!VisionMind.controllable(p, target)) {
			Vision.say(p, "message.projecthero.vision.mind_resisted", ChatFormatting.GRAY);
			return false;
		}
		if (!Vision.spend(p, VisionConfig.MIND_COST)) {
			return false;
		}
		Run r = run(p);
		freeMind(r);
		r.mind = (Mob) target;
		r.mindUntil = Vision.now(p) + VisionConfig.MIND_TICKS;
		VisionMind.take(p, r.mind);
		anim(p, VisionState.ANIM_MIND);
		ServerLevel level = p.serverLevel();
		Vec3 from = Vision.stonePos(p);
		Vec3 to = target.getEyePosition();
		for (int i = 0; i <= 20; i++) {
			Vec3 at = from.lerp(to, i / 20.0).add(0, Math.sin(i / 20.0 * Math.PI) * 0.4, 0);
			level.sendParticles(Vision.dust(Vision.GOLD, 0.8f), at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.0);
		}
		Vision.sound(p, SoundEvents.ILLUSIONER_CAST_SPELL, 0.6f, 1.3f);
		Vision.sound(level, to, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 0.7f);
		Vision.startCooldown(p, VisionAbilityManager.MIND, VisionConfig.MIND_COOLDOWN);
		return true;
	}

	/** Who fights for him, or null. */
	public static Mob controlled(ServerPlayer p) {
		Run r = RUNS.get(p.getUUID());
		return r == null ? null : r.mind;
	}

	private static void freeMind(Run r) {
		if (r.mind != null) {
			VisionMind.free(r.mind);
			r.mind = null;
		}
	}

	private static void tickMind(ServerPlayer p, Run r, long now) {
		if (r.mind == null) {
			return;
		}
		if (!r.mind.isAlive() || r.mind.isRemoved() || r.mind.level() != p.level() || now >= r.mindUntil) {
			freeMind(r);
			return;
		}
		VisionMind.tick(p, r.mind);
	}

	// ================================================================ C: Entomb

	static boolean entomb(ServerPlayer p) {
		LivingEntity target = lookTarget(p, VisionConfig.ENTOMB_RANGE, 0.8);
		if (target == null) {
			Vision.say(p, "message.projecthero.vision.no_target", ChatFormatting.GRAY);
			return false;
		}
		if (!VisionEntomb.entombable(p, target)) {
			Vision.say(p, "message.projecthero.vision.entomb_refused", ChatFormatting.GRAY);
			return false;
		}
		if (!Vision.spend(p, VisionConfig.ENTOMB_COST)) {
			return false;
		}
		Run r = run(p);
		releaseEntombed(r);
		anim(p, VisionState.ANIM_ENTOMB);
		Vision.hit(p, target, VisionConfig.ENTOMB_DAMAGE);
		if (target.isAlive()) {
			r.entombed = target;
			r.entombAt = target.position();
			r.entombStart = Vision.now(p);
			VisionEntomb.sink(target);
			stun(target, VisionEntomb.ticksFor(target));
		}
		Vision.sound(p.serverLevel(), target.position(), SoundEvents.ROOTED_DIRT_BREAK, 1.2f, 0.6f);
		Vision.sound(p.serverLevel(), target.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.6f, 0.7f);
		Vision.startCooldown(p, VisionAbilityManager.ENTOMB, VisionConfig.ENTOMB_COOLDOWN);
		return true;
	}

	private static void releaseEntombed(Run r) {
		if (r.entombed != null) {
			VisionEntomb.raise(r.entombed);
			r.entombed = null;
		}
	}

	private static void tickEntombed(Run r, long now) {
		LivingEntity t = r.entombed;
		if (t == null) {
			return;
		}
		if (t.isRemoved()) {
			r.entombed = null; // unloaded: its saved height puts it back on top when it loads
		} else if (!t.isAlive() || now - r.entombStart >= VisionEntomb.ticksFor(t)) {
			releaseEntombed(r);
		} else {
			VisionEntomb.hold(t, r.entombAt, (int) (now - r.entombStart));
		}
	}

	// ================================================================ V: Phase Veil

	static boolean veil(ServerPlayer p) {
		if (!Vision.spend(p, VisionConfig.VEIL_COST)) {
			return false;
		}
		anim(p, VisionState.ANIM_VEIL);
		VisionVeil.cast(p);
		Vision.startCooldown(p, VisionAbilityManager.VEIL, VisionConfig.VEIL_COOLDOWN);
		return true;
	}

`;
const punchFn = cut(m, '	static boolean punch(ServerPlayer p) {', '	/** The punch lands:');
const comboFn = `	/** Which hit of the combo comes next: 0 light, 1 phased, 2 the diamond slam. */
	public static int comboStep(ServerPlayer p) {
		Run r = run(p);
		return Vision.now(p) <= r.comboUntil ? r.combo : 0;
	}

	static boolean punch(ServerPlayer p) {
		LivingEntity target = lookTarget(p, VisionConfig.PUNCH_REACH, 0.6);
		if (target == null || !HeroTargets.canHarm(p, target)) {
			Vision.say(p, "message.projecthero.vision.no_target", ChatFormatting.GRAY);
			return false;
		}
		int step = comboStep(p);
		if (!Vision.spend(p, step == 0 ? VisionConfig.COMBO_LIGHT_COST : step == 1 ? VisionConfig.COMBO_PHASED_COST : VisionConfig.PUNCH_COST)) {
			return false;
		}
		target.invulnerableTime = 0; // each blow of the combo lands
		ServerLevel level = p.serverLevel();
		Vec3 at = target.position().add(0, target.getBbHeight() * 0.6, 0);
		if (step == 0) {
			Vision.hit(p, target, VisionConfig.COMBO_LIGHT_DAMAGE);
			level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 8, 0.2, 0.2, 0.2, 0.2);
			Vision.sound(level, at, SoundEvents.PLAYER_ATTACK_STRONG, 0.9f, 1.1f);
		} else if (step == 1) {
			Vision.hit(p, target, VisionConfig.COMBO_PHASED_DAMAGE, p.damageSources().indirectMagic(p, p));
			level.sendParticles(Vision.dust(Vision.GOLD, 1.0f), at.x, at.y, at.z, 14, 0.2, 0.3, 0.2, 0.0);
			Vision.sound(level, at, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.6f, 1.5f);
		} else {
			punchHit(p, target);
			slamSplash(p, target);
		}
		anim(p, step == 0 ? VisionState.ANIM_LIGHT : step == 1 ? VisionState.ANIM_PHASED : VisionState.ANIM_SLAM);
		Run r = run(p);
		r.combo = step == 2 ? 0 : step + 1;
		r.comboUntil = Vision.now(p) + VisionConfig.COMBO_WINDOW;
		Vision.startCooldown(p, VisionAbilityManager.PUNCH, step == 2 ? VisionConfig.PUNCH_COOLDOWN : VisionConfig.COMBO_GAP);
		return true;
	}

	/** The slam's shock: 8 to everything else within 3 blocks of its target. */
	private static void slamSplash(ServerPlayer p, LivingEntity target) {
		ServerLevel level = p.serverLevel();
		for (LivingEntity e : HeroTargets.harmable(level, p, target.getBoundingBox().inflate(VisionConfig.COMBO_SLAM_RADIUS))) {
			if (e != target && Vision.hit(p, e, VisionConfig.COMBO_SLAM_SPLASH)) {
				e.push(0, 0.35, 0);
				e.hurtMarked = true;
			}
		}
		shake(p, 0.5f, 6, 8);
	}

`;
edit(mv, [
  [cut(m, '		// C: Synthezoid Grip\n', '		LivingEntity thrown;'), `		// Shift+G: the creature on his arm
		LivingEntity gripped;
		long gripStart;
		// R held, not yet a beam (0 = no); G: the combo
		long shotAt;
		int combo;
		long comboUntil;
		// Z, C
		Mob mind;
		long mindUntil;
		LivingEntity entombed;
		Vec3 entombAt = Vec3.ZERO;
		long entombStart;
		// Shift+R let go; Shift+C: the highest point of a fall
		boolean lanceReleased;
		double fallTop = Double.NaN;
`],
  ['			dropGripped(p, r, false);\n', '			dropGripped(p, r);\n			freeMind(r);\n			releaseEntombed(r);\n			r.shotAt = 0L;\n			r.combo = 0;\n			r.fallTop = Double.NaN;\n'],
  ['		dropGripped(p, r, true);\n		r.diveMode', '		dropGripped(p, r);\n		r.shotAt = 0L;\n		r.diveMode'],
  ['			case VisionAbilityManager.LANCE -> lance(p);\n', ''],
  ['			case VisionAbilityManager.PUNCH -> punch(p);', '			case VisionAbilityManager.PUNCH -> gripped(p) != null ? hurl(p, run(p)) : punch(p);'],
  ['			case VisionAbilityManager.PULSE -> pulse(p);', '			case VisionAbilityManager.MIND -> mindControl(p);'],
  ['			case VisionAbilityManager.GRIP -> grip(p);', '			case VisionAbilityManager.ENTOMB -> entomb(p);\n			case VisionAbilityManager.VEIL -> veil(p);'],
  [cut(m, '		if (VisionAbilityManager.BEAM.equals(id) && canAct(p, id)) {', '	private static boolean ready('), `		if (!canAct(p, id)) {
			return false;
		}
		if (VisionAbilityManager.LANCE.equals(id)) {
			return lance(p);
		}
		if (gripped(p) != null) {
			pointBlank(p, run(p));
			return false;
		}
		if (!Vision.hasEnergy(p, VisionConfig.SHOT_COST)) {
			return Vision.spend(p, VisionConfig.SHOT_COST); // says why
		}
		run(p).shotAt = Vision.now(p);
		return true;
	}

	public static void release(ServerPlayer p, String id) {
		Run r = run(p);
		if (VisionAbilityManager.LANCE.equals(id)) {
			r.lanceReleased = true;
		} else if (VisionAbilityManager.BEAM.equals(id)) {
			if (r.shotAt > 0L) {
				r.shotAt = 0L;
				quickShot(p);
			}
			stopBeam(p);
		}
	}

	/** Plays a move's clip on every client ({@code VisionPose}). */
	static void anim(ServerPlayer p, int id) {
		VisionState n = Vision.state(p).copy();
		n.marks.put(VisionState.ANIM, (long) id);
		n.marks.put(VisionState.ANIM_START, Vision.now(p));
		Vision.save(p, n);
	}

	private static void shake(ServerPlayer p, float intensity, int ticks, double radius) {
		for (ServerPlayer o : p.serverLevel().players()) {
			double d = o.distanceTo(p);
			if (d < radius) {
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(o,
						new com.projecthero.mod.network.TitanShakePayload((float) (intensity * (1.0 - d / radius)), ticks));
			}
		}
	}

	/** R tapped: one bolt of light, 9 to the first creature on the line. Public for the tests. */
	public static boolean quickShot(ServerPlayer p) {
		if (!canAct(p, VisionAbilityManager.BEAM) || !Vision.spend(p, VisionConfig.SHOT_COST)) {
			return false;
		}
		Vec3 from = Vision.stonePos(p);
		Vec3 end = beamEnd(p, from, p.getLookAngle(), VisionConfig.BEAM_RANGE);
		LivingEntity target = beamTarget(p, from, end, 1.0);
		if (target != null) {
			end = target.position().add(0, target.getBbHeight() * 0.6, 0);
			Vision.hit(p, target, VisionConfig.SHOT_DAMAGE);
		}
		anim(p, VisionState.ANIM_SHOT);
		ServerLevel level = p.serverLevel();
		int n = (int) Math.max(4, from.distanceTo(end) * 2);
		for (int i = 1; i <= n; i++) {
			Vec3 at = from.lerp(end, i / (double) n);
			level.sendParticles(Vision.dust(Vision.GOLD, 0.9f), at.x, at.y, at.z, 1, 0.01, 0.01, 0.01, 0.0);
		}
		level.sendParticles(ParticleTypes.END_ROD, end.x, end.y, end.z, 4, 0.05, 0.05, 0.05, 0.05);
		Vision.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.35f, 2.0f);
		Vision.startCooldown(p, VisionAbilityManager.BEAM, VisionConfig.SHOT_COOLDOWN);
		return true;
	}

`],
  ['	private static void tickBeam(ServerPlayer p, Run r, long now) {\n', `	private static void tickBeam(ServerPlayer p, Run r, long now) {
		if (r.shotAt > 0L && now - r.shotAt >= VisionConfig.SHOT_TAP_TICKS) {
			r.shotAt = 0L; // still held: the beam
			startBeam(p);
		}
`],
  ['		n.lanceStart = Vision.now(p);\n		Vision.save(p, n);\n		Vision.startCooldown(p, VisionAbilityManager.LANCE, VisionConfig.LANCE_COOLDOWN);', '		n.lanceStart = Vision.now(p);\n		Vision.save(p, n);\n		run(p).lanceReleased = false;'],
  ['		if (now - s.lanceStart < VisionConfig.LANCE_CHARGE_TICKS) {', '		long charged = now - s.lanceStart;\n		if (charged < VisionConfig.LANCE_CHARGE_TICKS || !run(p).lanceReleased && charged < VisionConfig.LANCE_FULL_TICKS) {'],
  ['		Vision.save(p, n);\n		fireLance(p);\n', '		Vision.save(p, n);\n		Vision.startCooldown(p, VisionAbilityManager.LANCE, VisionConfig.LANCE_COOLDOWN);\n		anim(p, VisionState.ANIM_LANCE);\n		fireLance(p, lanceDamage(charged));\n'],
  ['	/** The lance: 20 to every creature on the 48-block line (blocks stop it). Public for the tests. Returns how many it hit. */\n	public static int fireLance(ServerPlayer p) {', `	/** 20 after the shortest charge, 40 after two seconds. */
	public static float lanceDamage(long charged) {
		float t = Mth.clamp((charged - VisionConfig.LANCE_CHARGE_TICKS) / (float) (VisionConfig.LANCE_FULL_TICKS - VisionConfig.LANCE_CHARGE_TICKS), 0f, 1f);
		return Mth.lerp(t, VisionConfig.LANCE_DAMAGE, VisionConfig.LANCE_FULL_DAMAGE);
	}

	/** The lance: {@code damage} to every creature on the 48-block line (blocks stop it). Public for the tests. Returns how many it hit. */
	public static int fireLance(ServerPlayer p, float damage) {`],
  ['Vision.hit(p, e, VisionConfig.LANCE_DAMAGE)', 'Vision.hit(p, e, damage)'],
  [punchFn, comboFn],
  ['		p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);\n		strikeHit(p, target);\n', `		anim(p, VisionState.ANIM_REACH);
		strikeHit(p, target);
		if (target.isAlive() && grippable(p, target)) {
			setHeld(p, run(p), target);
		}
`],
  ['	static boolean phaseStrike(ServerPlayer p) {\n', '	static boolean phaseStrike(ServerPlayer p) {\n		if (gripped(p) != null) {\n			return false;\n		}\n'],
  [pulseBlock, mindBlock],
  ['		if (age % 2 == 0) {\n			level.sendParticles(Vision.dust(Vision.GOLD, 2.2f)', `		if (age == VisionConfig.UNLEASH_TICKS - VisionConfig.UNLEASH_FINISH_TICKS) {
			anim(p, VisionState.ANIM_FINISH);
			Vision.sound(level, from, SoundEvents.WARDEN_SONIC_CHARGE, 0.5f, 2.0f);
		}
		if (age == VisionConfig.UNLEASH_TICKS - 1) {
			unleashBlast(p, end);
		}
		if (age % 2 == 0) {
			level.sendParticles(Vision.dust(Vision.GOLD, 2.2f)`],
  ['	static void endUnleash(ServerPlayer p, Run r) {', `	/** The finish: 30 to everything within 5 blocks of where the beam points, less toward the edge. No blocks are harmed. */
	public static int unleashBlast(ServerPlayer p, Vec3 at) {
		ServerLevel level = p.serverLevel();
		double rad = VisionConfig.UNLEASH_BLAST_RADIUS;
		int n = 0;
		for (LivingEntity e : HeroTargets.harmable(level, p, new AABB(at, at).inflate(rad))) {
			double d = e.getBoundingBox().getCenter().distanceTo(at);
			if (d > rad + 0.5) {
				continue;
			}
			e.invulnerableTime = 0;
			if (Vision.hit(p, e, VisionConfig.UNLEASH_BLAST_DAMAGE * (float) (1.0 - 0.5 * Math.min(1.0, d / rad)))) {
				n++;
			}
			Vec3 out = e.position().subtract(at);
			Vec3 h = out.horizontalDistanceSqr() < 1.0e-4 ? Vec3.ZERO : new Vec3(out.x, 0, out.z).normalize();
			e.push(h.x * 1.2, 0.6, h.z * 1.2);
			e.hurtMarked = true;
		}
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 2, 0.5, 0.5, 0.5, 0);
		level.sendParticles(Vision.dust(Vision.GOLD, 3.0f), at.x, at.y, at.z, 90, rad * 0.4, rad * 0.3, rad * 0.4, 0.0);
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 60, 0.4, 0.4, 0.4, 0.45);
		Vision.sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 0.8f);
		shake(p, 0.8f, 12, 24);
		return n;
	}

	static void endUnleash(ServerPlayer p, Run r) {`],
  ['		r.dashDir = p.getLookAngle().normalize();', '		anim(p, VisionState.ANIM_DASH);\n		r.dashDir = p.getLookAngle().normalize();'],
  ['		r.diveTicks = 0;\n		r.diveTarget = null;\n', '		anim(p, VisionState.ANIM_DIVE);\n		r.diveTicks = 0;\n		r.diveTarget = null;\n'],
  ['		s.diveUntil = Vision.now(p) + 3;\n		Vision.save(p, s);\n', '		s.diveUntil = Vision.now(p) + 3;\n		Vision.save(p, s);\n		anim(p, VisionState.ANIM_LAND);\n		shake(p, 0.9f, 10, 16);\n'],
  [gripBlock, newHold],
  ['		tickUnleash(p, r, now);\n	}\n}', `		tickUnleash(p, r, now);
		tickMind(p, r, now);
		tickEntombed(r, now);
		tickQuake(p, r);
		VisionVeil.tick(p);
	}

	/** Diamond Density: a landing from 2.5 blocks or more shakes the ground (the meteor drop has its own impact). */
	private static void tickQuake(ServerPlayer p, Run r) {
		if (!Vision.dense(p) || r.diveMode != DIVE_NONE || p.isInWater() || p.getAbilities().flying) {
			r.fallTop = Double.NaN;
			return;
		}
		if (!p.onGround()) {
			r.fallTop = Double.isNaN(r.fallTop) ? p.getY() : Math.max(r.fallTop, p.getY());
			return;
		}
		double fell = Double.isNaN(r.fallTop) ? 0.0 : r.fallTop - p.getY();
		r.fallTop = Double.NaN;
		if (fell >= VisionConfig.QUAKE_MIN_FALL) {
			quake(p, fell);
		}
	}

	public static float quakeDamage(double fell) {
		return (float) Math.min(VisionConfig.QUAKE_MAX_DAMAGE, VisionConfig.QUAKE_DAMAGE + VisionConfig.QUAKE_PER_BLOCK * Math.max(0.0, fell));
	}

	/** Public for the tests. Returns how many it hit. */
	public static int quake(ServerPlayer p, double fell) {
		ServerLevel level = p.serverLevel();
		Vec3 c = p.position();
		double rad = VisionConfig.QUAKE_RADIUS;
		int n = 0;
		for (LivingEntity e : HeroTargets.harmable(level, p, new AABB(c, c).inflate(rad, 1.5, rad))) {
			if (e.onGround() && e.distanceToSqr(c) <= rad * rad && Vision.hit(p, e, quakeDamage(fell))) {
				e.push(0, 0.5, 0);
				e.hurtMarked = true;
				n++;
			}
		}
		anim(p, VisionState.ANIM_LAND);
		var ground = level.getBlockState(p.getOnPos());
		if (!ground.isAir()) {
			level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, ground), c.x, c.y + 0.1, c.z, 80, rad * 0.45, 0.1,
					rad * 0.45, 0.2);
		}
		Vision.sound(level, c, SoundEvents.ANVIL_LAND, 0.4f, 0.4f);
		Vision.sound(level, c, SoundEvents.GENERIC_EXPLODE.value(), 0.4f, 0.6f);
		shake(p, 0.7f, 8, 14);
		return n;
	}
}`],
]);
edit(B + 'vision/Vision.java', [
  ['	/** V: the hologram of his own skin goes up', '	/** H: the hologram of his own skin goes up'],
  ['		VisionState n = state(player).copy();\n		n.density = on;\n		save(player, n);\n', '		VisionState n = state(player).copy();\n		n.density = on;\n		save(player, n);\n		if (on) {\n			VisionMoves.anim(player, VisionState.ANIM_DIAMOND);\n		}\n'],
  ['	public static void onPlayerJoin(ServerPlayer player) {\n		if (hasPower(player)) {\n', '	public static void onPlayerJoin(ServerPlayer player) {\n		if (hasPower(player)) {\n			// v0.18.11: saves from the old key layout carry cooldowns of moves that are gone\n			state(player).abilityReadyAt.keySet().removeAll(java.util.List.of("mind_pulse", "grip"));\n			state(player).marks.clear();\n'],
]);
for (const [f, s] of out) fs.writeFileSync(f, s);
console.log('edited', out.length, 'files');
