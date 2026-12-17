# v0.18.7 dungeon mobs: model and texture review

Stills of every mob and boss from the 9 new dungeons, taken for the user to review before any retexture.
Nothing in the game was changed. Each dungeon folder has:

- `00_lineup.png`: all of its mobs side by side, front view, labelled
- `00_contact_sheet.png`: one row per mob (front / side / back), labelled
- `NN_<mob>_front|side|back.png`: the stills (960x720, grey concrete studio, AI off, default pose, usual weapon)

Harness: `scratchpad/MobPhotoHarness.v0187.java.txt`. Sheets: `scratchpad/v0187/mob_photo_sheets.ps1`.
All texture paths are under `src/main/resources/assets/projecthero/textures/entity/` unless noted.

| Mob | Dungeon | Model | Texture | Size |
|---|---|---|---|---|
| Atlantean Soldier A | Sunken Atlantean City | player model (wide) | `atlantis/soldier_a.png` | 64x64 |
| Atlantean Soldier B | Sunken Atlantean City | player model (wide) | `atlantis/soldier_b.png` | 64x64 |
| Tide Captain | Sunken Atlantean City | player model (wide) | `atlantis/tide_captain.png` | 64x64 |
| Sentry Eye (trap block, not a mob) | Sunken Atlantean City | block | `../block/atlantis/sentry_eye.png` | 16x16 |
| Charybdis (boss) | Sunken Atlantean City | GeckoLib `geo/charybdis.geo.json` | `charybdis.png` (+ `_glowmask`) | 256x240 |
| Charybdis enraged (phase 2) | Sunken Atlantean City | GeckoLib | `charybdis_enraged.png` (+ `_glowmask`) | 256x240 |
| Drowned Cultist | Leviathan's Graveyard | player model (wide) | `leviathan/cultist_a.png` | 64x64 |
| Bonemask | Leviathan's Graveyard | player model (wide) | `leviathan/bonemask.png` | 64x64 |
| Tide Priest | Leviathan's Graveyard | player model (wide) | `leviathan/tide_priest.png` | 64x64 |
| Bone Leviathan (boss) | Leviathan's Graveyard | GeckoLib `geo/bone_leviathan.geo.json` | `bone_leviathan.png` (+ `_glowmask`) | 256x224 |
| Bone Leviathan heart awake (phase 2) | Leviathan's Graveyard | GeckoLib | `bone_leviathan_heart.png` (+ `_glowmask`) | 256x224 |
| Mercenary Diver (knife) | Abyssal Research Rig | player model (wide) | `abyssal_rig/diver_a.png` | 64x64 |
| Mercenary Diver (harpoon) | Abyssal Research Rig | player model (wide) | `abyssal_rig/diver_b.png` | 64x64 |
| Dive Chief | Abyssal Research Rig | player model (wide) | `abyssal_rig/diver_chief.png` | 64x64 |
| Mutant Specimen (angler) | Abyssal Research Rig | player model (wide) | `abyssal_rig/mutant_angler.png` | 64x64 |
| Mutant Specimen (eel) | Abyssal Research Rig | player model (wide) | `abyssal_rig/mutant_eel.png` | 64x64 |
| Doctor Benthos (boss) | Abyssal Research Rig | GeckoLib `geo/doctor_benthos.geo.json` | `doctor_benthos.png` (+ `_glowmask`) | 128x96 |
| Ghost Pirate A | Ghost Galleon Wreck | player model (GhostModel) + glow layer | `ghost_galleon/ghost_pirate_a.png` (+ `_glow`) | 64x64 |
| Ghost Pirate B | Ghost Galleon Wreck | player model (GhostModel) + glow layer | `ghost_galleon/ghost_pirate_b.png` (+ `_glow`) | 64x64 |
| Drowned Sailor | Ghost Galleon Wreck | vanilla Drowned (named, trident + chain helmet) | vanilla `minecraft:textures/entity/zombie/drowned.png` | 64x64 |
| Captain Mordecai Vane (boss) | Ghost Galleon Wreck | player model (GhostModel) + glow layer | `ghost_galleon/ghost_captain.png` (+ `_glow`) | 64x64 |
| Tide Cultist (acolyte, sword) | Coral Temple of the Tide | player model (wide) | `coral_temple/cultist_acolyte.png` | 64x64 |
| Tide Cultist (harpooner, trident) | Coral Temple of the Tide | player model (wide) | `coral_temple/cultist_harpooner.png` | 64x64 |
| Coral Guardian | Coral Temple of the Tide | vanilla Guardian model | `coral_temple/coral_guardian.png` | 64x64 |
| Tide Priestess (boss) | Coral Temple of the Tide | player model (slim), x1.25 | `coral_temple/tide_priestess.png` | 64x64 |
| Drowned Sailor | Sunken Submarine Pen | player model (wide) | `sub_pen/drowned_sailor.png` | 64x64 |
| Salvage Mercenary | Sunken Submarine Pen | player model (Syndicate renderer) | `syndicate/sub_pen/salvage_merc.png` | 64x64 |
| Salvage Gunner (pistol) | Sunken Submarine Pen | player model (Syndicate renderer) | `syndicate/sub_pen/salvage_gunner.png` | 64x64 |
| Commander Varga (boss) | Sunken Submarine Pen | player model (Syndicate renderer) | `syndicate/sub_pen/commander_varga.png` | 64x64 |
| Hell Demon A | Mephisto's Hell Gate | player model (wide) | `hellgate/demon_a.png` | 64x64 |
| Hell Demon B | Mephisto's Hell Gate | player model (wide) | `hellgate/demon_b.png` | 64x64 |
| Demon Brute | Mephisto's Hell Gate | player model (wide) | `hellgate/demon_brute.png` | 64x64 |
| The Damned A | Mephisto's Hell Gate | player model (wide) | `hellgate/damned_a.png` | 64x64 |
| The Damned B | Mephisto's Hell Gate | player model (wide) | `hellgate/damned_b.png` | 64x64 |
| Mephisto (boss) | Mephisto's Hell Gate | GeckoLib `geo/mephisto.geo.json` | `mephisto.png` (+ `_glowmask`) | 256x144 |
| Mephisto True Form (phase 2) | Mephisto's Hell Gate | GeckoLib | `mephisto_true.png` (+ `_glowmask`) | 256x144 |
| Convict (3 faces) | Supervillain Prison | player model (wide) | `prison/convict_0.png`, `convict_1.png`, `convict_2.png` | 64x64 |
| Brawler | Supervillain Prison | player model (wide) | `prison/brawler.png` | 64x64 |
| Lifer | Supervillain Prison | player model (wide) | `prison/lifer.png` | 64x64 |
| Rogue Guard | Supervillain Prison | player model (wide) | `prison/guard.png` | 64x64 |
| Riot Guard | Supervillain Prison | player model (wide) | `prison/riot.png` | 64x64 |
| Marksman | Supervillain Prison | player model (wide) | `prison/marksman.png` | 64x64 |
| Guard Captain | Supervillain Prison | player model (wide) | `prison/captain.png` | 64x64 |
| Warden | Supervillain Prison | player model (wide) | `prison/warden.png` | 64x64 |
| Ironjaw (boss) | Supervillain Prison | player model (wide), x1.5 | `prison/ironjaw.png` | 64x64 |
| Livewire (boss) | Supervillain Prison | player model (wide) | `prison/livewire.png` | 64x64 |
| Mesmera (boss) | Supervillain Prison | player model (wide) | `prison/mesmera.png` | 64x64 |
| Subject Zero (boss) | Supervillain Prison | player model (wide), x2 | `prison/subject_zero.png` | 64x64 |
| Kree Trooper A / B (rifle) | Kree Warship | player model (wide) + glow layer | `kree/trooper_a.png`, `trooper_b.png` (+ `_glow`) | 64x64 |
| Kree Shield Guard A / B | Kree Warship | player model (wide) + glow layer | `kree/guard_a.png`, `guard_b.png` (+ `_glow`) | 64x64 |
| Commander Kal-Vorr (boss) | Kree Warship | GeckoLib `geo/kree_commander.geo.json` | `kree_commander.png` (+ `_glowmask`) | 256x144 |
| Kal-Vorr surge (phase 2) | Kree Warship | GeckoLib | `kree_commander_surge.png` (+ `_glowmask`) | 256x144 |

Not photographed: Mesmera's Mirror Images (`PrisonMob.Kind.ILLUSION`, copies of her), the vanilla Guardians the Leviathan's
Graveyard can also spawn (`LeviathanGuards.Role.GUARDIAN`, vanilla texture), and projectiles (bone spear, torpedo, tide jet).
Texture painters: `scratchpad/v0187/gen_*.js` (atlantis, leviathan, abyssal_rig, benthos, hellgate, mephisto, prison, kree_warship, sub_pen).
