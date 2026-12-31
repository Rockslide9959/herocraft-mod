# Squad knockdown & revive (v0.17.5)

User request: squad members who get killed are knocked down first and crawl; 75 s knockdown; no damage and no aggro
while knocked; a teammate holds right-click on them for 5 s to revive; the only on-screen indication is a vanilla-style
bar slowly draining at the top; while being revived the countdown pauses and a second bar in the middle shows the progress.

Code: `squad/SquadKnockdown` (server rules, all tuning constants), `squad/SquadKnockdownHudPayload`,
`squad/SquadKnockdownGiveUpPayload`, `client/squad/SquadKnockdownClient` (middle bar, give-up hold, outline test),
mixins `SquadKnockdownPlayerMixin` (crawl pose + `canBeSeenAsEnemy`), `SquadKnockdownMobTargetMixin` (`Mob#setTarget`),
`SquadKnockdownPayloadMixin` (drops power packets), `SquadKnockdownHealMixin` (no healing while knocked), client `SquadKnockdownInputMixin` (no jump/sneak),
`SquadKnockdownGlowMixin` + `SquadKnockdownGlowColorMixin` (squad-only red outline). Tests: `SquadKnockdownGameTests`.

## Rules

| | |
|---|---|
| When | A killing blow on a squad member, **if at least one other squad member is online, alive, not a spectator, not knocked, in the same dimension**. Otherwise a normal death. |
| Order | Last death check: runs in an `ALLOW_DEATH` phase after `DEFAULT` (every power death save, Phoenix, Symbiote, Wolverine, Hulk, ...) and before the Galactus orbit grave. A Totem of Undying in either hand fires instead. Anything tagged `bypasses_invulnerability` (`/kill`, the void, serum rejection, Omnitrix extraction) is never a knockdown. The main death hook's power cleanup (`clearTransient` etc.) has already run, so flight, suits, constructs and held moves drop as they would on death; a Sentry Void takeover ends (`VoidTakeover.End.DIED`). |
| Knocked | 1 health (half a heart), absorption cleared, health held there (`LivingEntity#heal` refused by `SquadKnockdownHealMixin`, so no regen, potions or heal powers, and no heart-bar blinking), hunger and air frozen, fire put out, no fall damage. **No damage taken** (except `/kill` and the void) and **none dealt** (any damage whose attacker is a knocked player is vetoed). |
| Aggro | `Player#canBeSeenAsEnemy` false (every vanilla target goal/sensor), `Mob#setTarget(knocked)` becomes `null`, mobs within 64 blocks that were on them let go (incl. brain `ATTACK_TARGET` / `ANGRY_AT`), `BossTargets.isVictim` false (so `BossThreat` never records or keeps them), `HeroTargets.canHarm` false (no ability grabs/shoves). |
| Body | Vanilla swim/crawl pose (0.6 box) forced both sides; vanilla crawl speed (sneak speed, 30% of walking). Jump strength x0, jump/sneak inputs cleared, sprint off. Dismounted, elytra closed, survival flight off. |
| Hands | No attacking, using items/blocks/entities, placing, breaking, or opening containers (Fabric callbacks, both sides). Every `projecthero:` C2S packet except `squad_*` ones is dropped (one gate for all power keys, H included). Look around, crawl, chat, own inventory: allowed. |
| Countdown | 75 s. **Re-knocked within 60 s of a revive: 45 s, then 25 s** (stays 25 s while the chain continues). |
| Revive | A squadmate holds right-click on the knocked player for 5 s straight, within 3.5 blocks (eyes to body); **v0.18.2:** a taller body gets a block more for every block its eyes sit above a normal player's (`extraEyeHeight`; a Titan Shifter and a Hard-Light Mech pilot are measured from their Titan's / mech's feet), small bodies keep 3.5. The client sends its own `squad_revive_hold` packet from the head of `startUseItem` (`SquadReviveInputMixin`), so reach attributes and other right-click hooks don't get in the way. Someone whose body is being driven for them (`bodyTaken`: Hulk rampage, the Void, Khaji-Da, Nabu) can't revive and doesn't count as standing. Vanilla resends the interact every 4 ticks while the button is held; the hold breaks if none arrives for 6 ticks (let go / looked away), if they step out of reach, are knocked, or die. **v0.18.2 (user): getting hurt no longer breaks it.** A broken hold restarts from 0. **v0.18.2 (user): several revivers at once, faster** -- progress is out of `REVIVE_UNITS` 600, +6 a tick with one reviver (5 s), +9 with two (3.3 s), +12 with three or more (2.5 s, the cap). Every reviver gets the shared bar; one letting go only slows it, it resets when nobody is left holding. A reviver can still revive one player at a time (holding on someone else drops the first) and cannot attack while holding. Only squadmates; anyone else's right-click is a normal interaction. |
| Paused | While a revive is in progress the countdown does not tick and the "nobody left" timer is reset. |
| Revived | Stands up (vanilla picks standing/crouching/crawling by the room there) with **6 hearts**, **Resistance II + Regeneration I for 5 s**, **2 s** in which nothing can hurt them (except `/kill`/void), soft totem particles + quiet totem/level-up sound, squad chat line. |
| Bleed out | Countdown out, or **give up (hold jump 3 s, not while being revived)**, or **nobody left standing for 5 s** (all others knocked, dead, offline or in another dimension = team wipe), or logging out while knocked. Real death via `projecthero:bled_out` (bypasses armour/effects/invulnerability, no knockback): items drop per gamerules, death screen, "<player> bled out". |
| Logout | **Logout = bleed out** (like most games), so nobody dodges it by leaving. Exceptions: the single-player/LAN **host** closing the world, and a **server stopping**: the knockdown is saved (`squad_knocked_saved` attachment) and resumes on the next join, with 30 s (instead of 5 s) for a squadmate to show up before the "nobody left" rule. |
| Reset | All static tables (`KNOCKED_PLAYERS`, `RECENT`, `SHIELD_UNTIL`, and the boss bars that hold players) cleared by `ServerStateReset` on server stop. |

## Iron Man suits (v0.18.11, user)

A suit that can help (`ironman/entity/SentryRevive`, rules in `IRONMAN_REFERENCE.md`) counts like a standing squadmate: the blow knocks down instead of killing, also with no squad, and
the "nobody left" timer stays at 0 while it is on its way. Kneeling it is one more reviver (`Knock.suit`). If none can come any more and nobody stands, the usual 5 s run.
The knocked player reads "<suit> is coming to help" under the bar. /kill, the void, death saves and the Totem are as before.

## /revive (v0.18.2)

`/revive [players]` (permission level 2, cheats): every named player who is knocked stands up through `SquadKnockdown.revive`, exactly as after a squadmate's revive (health, buffs, protection, chain counter). No argument = yourself. A player who isn't knocked gets a message; the dead are left dead.

## UI

- **Knocked player**: a real vanilla boss bar at the top, red, titled "Knocked down", draining over the countdown (client-side
  interpolation is vanilla's). It turns **white while paused** (being revived). Stacks with raid/boss bars like any other.
  The squad Locator Bar hides while you are knocked so the top is the bar's alone. No vignette, no text, no other overlay.
- **Middle bar** (only while something is happening), boss-bar sprites, 182 px, 24 px under the crosshair, label above:
  green "Being revived" (knocked player) / "Reviving <name>" (reviver), filling over 5 s; red "Giving up" while the knocked
  player holds jump. Label trimmed to the bar's width (never sprawls).
- **Squadmates**: knocked squadmates are outlined soft red on squadmates' screens only (local `shouldEntityAppearGlowing`,
  never the broadcast glow flag), their Locator Bar face is washed red with a pulsing red frame, and the squad screen (P)
  card says `KNOCKED 52s` (red chip, red pulsing strip) with a tooltip line.
- Chat (squadmates): "<name> is down! Hold right-click on them to revive them." and "<reviver> got <name> back on their
  feet." The knocked player only gets the revive line.

**v0.18.2 HUD (user):** the knocked player's countdown is no longer a boss bar: "Knocked down  52s" and the same red / white bar sit right under the crosshair, with "Being revived" (or "Giving up") below it; the reviver's "Reviving <name>" bar starts at the same spot. Labels wrap to the bar's width.

## Sync

`squad_knocked` attachment (synced to self + trackers, not saved) is what clients read for the pose, input lock and
outline. The server's own source of truth is `SquadKnockdown.KNOCKED_PLAYERS` (concurrent: the packet filter reads it on
the network thread). The roster payload (`SquadInfoPayload.Member.knockedTicks`) carries the seconds for the P screen and
the Locator Bar. `SquadKnockdownHudPayload` goes every tick to the knocked player and the reviver only.

## Not covered / choices

- Two revivers don't speed it up (simpler to read; matches the "hold for 5 s" rule exactly).
- Drowning: no damage while knocked, and air is held full, so you can't drown while down.
- A power death save that triggers on the bleed-out itself is allowed to save you (the save had its chance at the fatal
  hit too; if it was on cooldown then and is ready now, it wins).
- Squad friendly fire on does not let squadmates finish a knocked player (knocked players take no damage at all).

## Lose-control powers end on a knockdown (v0.18.7)

User: "for the powers where players lose control of themselves when they get downed they should go back down into their base form,
for exmaple when a great ape gets downed he keeps rampaging and just becomes immortal".

**One hook:** `SquadKnockdown.KNOCKED_DOWN` (Fabric event, `KnockedDown#onKnockedDown(ServerPlayer)`), fired from `start()` for a
fresh knockdown and a resumed one, right after the player is in `KNOCKED_PLAYERS` (so `isKnocked` is already true) and before the
1 health, crawl and the rest. Each power registers from its own setup and ends its state through its own end path; a listener
that throws is logged and skipped. Scale modifiers come off through those paths, so the vanilla crawl box (0.6) is measured on the
base body (the ape and the Hulk ease down over about a second while already crawling).

| Power | Listener | What happens | Guard while knocked |
|---|---|---|---|
| Saiyan Great Ape / Golden Great Ape | `SaiyanApeControl.knockedDown` (SaiyanMod) | Power Ball cutscene cut, charge and kit move cancelled, `SaiyanMoon.end(p, false, false)`: shrinks back, form Base, the ape's usual cooldown, Chain Break / rampage HUD off | `SaiyanMoon.transform` refuses; the moon stops counting |
| Hulk (rampage, takeover, mind rampage, World Breaker) | `Hulk.knockedDown` (HulkDamage) | `Hulk.revert(p, false)` (World Breaker stops, grab/charge let go, rampage cleared); a willing Hulk gets the usual hold-H cooldown, as an H change back would; as Banner his warning / half-held hold-H drop | `Hulk.tick` returns early (no warning, rampage, Banner's clock); `Hulk.transform` refuses |
| Blue Beetle Khaji-Da Unleashed | `BlueBeetleAbilities.knockedDown` (BlueBeetleMod) | `endUnleashed` (energy 0, slow regen after, the cooldown that started with it); suit stays on | power keys are dropped |
| Dark Shadow Berserk / Abyssal Black Body | `DarkShadowMoves.knockedDown` (DarkShadowMod) | `endBerserk` (meter settles), `blackBodyEnd`, `stopAll` (scale off) | `DarkShadowMoves.tick` returns before the meter: Shadow holds, no Berserk |
| Doctor Fate, Nabu's possession | lambda in `DoctorFateDamage` | `DoctorFatePossession.end` (helmet falls, 60 s lockout, Dominion 70) | possession won't start (`DoctorFatePossession.tick`) |
| Ghostfreak possessing a player | `GhostfreakKit::releaseVictim` | Ghostfreak slips out (his usual cooldown) | a knocked player can't be possessed |
| Sentry, the Void | lambda in `SquadKnockdown.initialize` | `VoidTakeover.end(DIED)` (was inline in `start`) | power keys are dropped |

**Death saves vs. the knockdown.** Nabu's possession held a dying Fate at 1 HP in the DEFAULT phase, so a possessed Fate could never
be knocked down. `DoctorFateDamage.allowDeath` now steps aside when `SquadKnockdown.wouldKnock(p, source)` (a squadmate is standing):
the LATE knockdown catches the blow and ends the possession. Alone, the user's "player cant die in this state" still stands.
The Hulk's own death save turns a dying Hulk into the downed Banner sequence before any knockdown (unchanged); a Great Ape, Khaji-Da
and Dark Shadow have no death save, so outside a squad they die normally (gametest `aGreatApeWithNoSquadDiesNormally`).

Checked and left alone (the player keeps control): Symbiote Let It Take Over / Monster form, Wolverine Berserker Rage, Titan
Shifter / Emergency Titan (already `forceEnd` in the main death hook), Ghost Rider, Moon Knight Fracture, Wildmutt / Benwolf
frenzies, Alien X, Omnitrix aliens in general (the failsafe reverts them before any knockdown).

Tests: `DownedTakeoverGameTests` (Great Ape, Hulk takeover, Khaji-Da, solo ape death).

## Forced finishes respect the knockdown (v0.18.7)

User: Tusk Act 4's Infinite Rotation killed a squadded player outright instead of knocking them down.

`SquadKnockdown.sparedFromFinish(target, source)`: any move that finishes off whatever lived through its blow (`setHealth(0)` + `die`,
or `kill()`) asks this first. True (leave them be) when the target is a knocked player, or a player some other death save kept up
while a squadmate stands (they are knocked down there and then). False for mobs and for players with nobody standing.

| Move | Was | Now |
|---|---|---|
| Tusk Infinite Rotation (`TuskFinale.finalPunch`) | owed damage, then `setHealth(0)` + `die` on anything still alive | guarded; and `hit` no longer strips a player's health to 0 itself for damage that didn't land (PvP off, armour): a player floors at 1 and the finish decides |
| Tusk Spin Charge (`tickCharge`) | (knocked players already took no damage) | carried by a knocked victim, but its clock waits: the first tick is 5 s after the revive; bleeding out ends it with the death |
| Alien X Unmake (`AlienXActions`) | `kill()` after the 1000-damage hit | guarded |
| Symbiote Devour, both (`SymbioteAbilityManager`, `SymbioteMonsterMoves`) | `kill()` after the burst | guarded |

Checked and fine: Spin Ball Breaker (150 through `Spin.hit` / `hurtBurst`, no finish), Wolverine claw cost / Raven Soul Restoration /
Rogue friend drain (floored above 0), every entity's own `super.die`. Left alone: Doctor Doom's Throne World fall penalty
(`fellOutOfWorld` damage, which the knockdown treats as the void on purpose).

Tests: `TuskFinaleKnockdownGameTests` (squadded victim knocked + Spin Charge waits, solo victim dies, mob dies).
