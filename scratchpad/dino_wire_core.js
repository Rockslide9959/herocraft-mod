const fs = require('fs');
function edit(f, pairs) {
  let s = fs.readFileSync(f, 'utf8'); const crlf = s.includes('\r\n'); s = s.replace(/\r\n/g, '\n');
  for (const [a, b] of pairs) { if (!s.includes(a)) { console.log('MISS', f, a.slice(0, 80)); continue; } s = s.replace(a, b); }
  fs.writeFileSync(f, crlf ? s.replace(/\n/g, '\r\n') : s); console.log('ok', f);
}
const M = 'src/main/java/com/projecthero/mod/miraculous/Miraculous.java';
edit(M, [
  // feed: Rangers have nothing to eat
  [`		boolean favourite = stack.is(foodOf(k));`, `		if (k.ranger()) {
			return false; // v0.18.2: a Ranger's Charger recharges on its own
		}
		boolean favourite = stack.is(foodOf(k));`],
  // N hide: not for Rangers
  [`		if (!s.hasPower || k == null || !player.isAlive() || player.isSpectator()) {
			return;
		}
		if (s.transformed) {
			say(player, "message.projecthero.miraculous.kwami_in_jewel"`, `		if (!s.hasPower || k == null || k.ranger() || !player.isAlive() || player.isSpectator()) {
			return;
		}
		if (s.transformed) {
			say(player, "message.projecthero.miraculous.kwami_in_jewel"`],
  // transform: the Charger recharge
  [`		if (s.kwamiHidden) {
			// v0.16.6 (user): only with the Kwami out`, `		if (k.ranger() && s.hungry) {
			// v0.18.2 (user): the Dino Charger recharges for 90 s after every power-down
			say(player, "message.projecthero.dinocharge.recharging", ChatFormatting.GOLD,
					com.projecthero.mod.dinocharge.DinoCharge.rechargeSecondsLeft(player));
			return;
		}
		if (s.kwamiHidden) {
			// v0.16.6 (user): only with the Kwami out`],
  // detransform: start the recharge
  [`			n.vals.clear();
			n.vecs.clear();
		});
		MiraculousStats.reconcile(player);
		KwamiCompanion.mood(player, KwamiEntity.MODE_POP_TIRED, MiraculousConfig.POP_TIRED_TICKS);`, `			n.vals.clear();
			n.vecs.clear();
			if (Kwami.byId(s.kwami) != null && Kwami.byId(s.kwami).ranger()) {
				n.vals.put(com.projecthero.mod.dinocharge.DinoCharge.V_RECHARGE_AT, now + com.projecthero.mod.dinocharge.DinoCharge.RECHARGE_TICKS); // v0.18.2
			}
		});
		MiraculousStats.reconcile(player);
		KwamiCompanion.mood(player, KwamiEntity.MODE_POP_TIRED, MiraculousConfig.POP_TIRED_TICKS);`],
  [`		if (k != null && !exhausted) {
			KwamiCompanion.say(player, "message.projecthero.miraculous.tired." + k.id);`, `		if (k != null && !exhausted && !k.ranger()) {
			KwamiCompanion.say(player, "message.projecthero.miraculous.tired." + k.id);`],
  // tick: the recharge ends
  [`		// v0.16.6: the end of a meal
		long eatUntil = s.val(V_EAT_UNTIL);`, `		// v0.18.2: a Ranger's Charger is recharged
		if (s.hungry && !s.transformed && com.projecthero.mod.dinocharge.DinoCharge.rechargeDone(player, s)) {
			edit(player, n -> {
				n.hungry = false;
				n.vals.remove(com.projecthero.mod.dinocharge.DinoCharge.V_RECHARGE_AT);
			});
			com.projecthero.mod.dinocharge.DinoCharge.onRecharged(player);
			s = state(player);
		}
		// v0.16.6: the end of a meal
		long eatUntil = s.val(V_EAT_UNTIL);`],
  // respawn: the recharge after dying morphed
  [`		edit(player, n -> {
			n.hungry = n.hungry || n.transformed;
			n.transformed = false;
			n.formChangeAt = 0L;
			n.countdownEnd = 0L;
			n.animId = MiraculousState.ANIM_NONE;
			n.abilityReadyAt.clear();
			n.vals.clear();
			n.vecs.clear();
		});`, `		long now = player.level().getGameTime();
		boolean ranger = Kwami.byId(s.kwami) != null && Kwami.byId(s.kwami).ranger();
		edit(player, n -> {
			boolean wasMorphed = n.transformed;
			n.hungry = n.hungry || n.transformed;
			n.transformed = false;
			n.formChangeAt = 0L;
			n.countdownEnd = 0L;
			n.animId = MiraculousState.ANIM_NONE;
			n.abilityReadyAt.clear();
			n.vals.clear();
			n.vecs.clear();
			if (ranger && n.hungry) {
				// v0.18.2: dying morphed spends the Charger too (a fresh 90 s from the respawn)
				n.vals.put(com.projecthero.mod.dinocharge.DinoCharge.V_RECHARGE_AT, now + (wasMorphed || s.val(com.projecthero.mod.dinocharge.DinoCharge.V_RECHARGE_AT) == 0L
						? com.projecthero.mod.dinocharge.DinoCharge.RECHARGE_TICKS : Math.max(0L, s.val(com.projecthero.mod.dinocharge.DinoCharge.V_RECHARGE_AT) - now)));
			}
		});`],
  // take off: the Energem comes back bonded to you
  [`		ItemStack jewel = new ItemStack(com.projecthero.mod.miraculous.item.MiraculousItems.jewelOf(k));`, `		ItemStack jewel = new ItemStack(com.projecthero.mod.miraculous.item.MiraculousItems.jewelOf(k));
		if (k.ranger()) {
			com.projecthero.mod.dinocharge.DinoChargeItems.bond(jewel, player); // v0.18.2: yours to put back on, no new Trial
		}`],
]);
edit('src/main/java/com/projecthero/mod/miraculous/KwamiCompanion.java', [
  [`		Kwami kwami = Miraculous.kwami(player);
		if (kwami == null) {
			return null;
		}
		MiraculousState st = Miraculous.peek(player);`, `		Kwami kwami = Miraculous.kwami(player);
		if (kwami == null || kwami.ranger()) {
			return null; // v0.18.2: a Ranger has no Kwami
		}
		MiraculousState st = Miraculous.peek(player);`],
]);
edit('src/main/java/com/projecthero/mod/miraculous/MiraculousPhrases.java', [
  [`		String prefix = k.id + " ";`, `		String prefix = k.id + " ";
		if (k.ranger()) {
			// v0.18.2: "Dino Charger, ready! Energize!" -- or just "Energize!" -- and "Power down!"
			if (m.equals(on) || m.equals("energize") || m.equals(on + " unleash the power") || m.equals("dino charger ready")) {
				return Spoken.TRANSFORM;
			}
			return m.equals(normalize(detransformPhrase(k))) ? Spoken.DETRANSFORM : null;
		}`],
]);
