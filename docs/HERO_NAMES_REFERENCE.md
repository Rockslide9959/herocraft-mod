# Hero names (v0.18.11)

User: "make it so that wearing any super suit changes your name to that hero".

`hero/HeroNames` is the only place that decides it. `MiraculousIdentityMixin` (`getDisplayName`: name tag, chat, death messages,
mod messages), `MiraculousTabListMixin` (tab list) and `Squads.snapshot` (squad screen) ask it.

## Rules

- By the suit **worn** (whole set) or the form that is **out**. Owning the power is not enough. First match in `HeroNames.SUITS`
  wins: other bodies, then worn suits, then looks on the player's own body.
- The account name never changes: `getName`, `getScoreboardName` and the profile are untouched, so commands, whispers, `/squad`,
  saves and lookups work as before. Hover or click a hero name in chat to reach the account.
- Team prefix and colour stay, a worn title goes in front.
- **Bare** names (Miraculous, Ben 10 aliens, Potara fusions) are the older secret identities: no title, team colour or click.
- A form or suit that takes time to go keeps its name until the last of its look is gone, and has it from the moment the change
  starts: Hulk (shrinking and losing the green), Ghost Rider, All Might (while he shrinks), Beast Boy, Rangers, the Symbiote monster's
  cocoon and melt, Fate's helmet, the Void's fade, Titans (until out of the nape), and the suits that come off in an animation (Black
  Panther, Blue Beetle, Nova, Moon Knight, Max Steel, Green Lantern, Sentry, Thor). `HeroNames.leaving` reads the clock the renderer
  draws the change from. Shazam changes in one tick, behind the bolt.
- Dead players keep the name they died under until they respawn (`LAST`).
- `ArmourLook`, mannequins and mobs don't count. Held powers (`ReleaseGate`) give no name.
- `"heroNames": false` in `config/projecthero.json` turns all of them off, Miraculous, aliens and fusions included. Titles stay.

## How it travels

The server works the name out once a tick per player and sends the synced attachment `projecthero:hero_name` only when it changes,
together with a tab list update. Clients only read it, so the server's switch and release gate count for everybody. On the server a
question is answered fresh. On a client the finished text is kept for the tick (name tags ask every frame).

One tag only: GeckoLib's `GeoReplacedEntityRenderer` (the Hulk, the Symbiote monster, the Hulkbuster, Wildmutt) draws the name tag in
`renderFinal` and once more in `postRender`, smaller and lower. `GeoReplacedOneNameTagMixin` drops the second.
`BigPlayerNameTagMixin` lifts the tag a little over a player who has grown (vanilla's half block hid it in the Hulk's hair).

## Names

| Worn or out | Name |
|---|---|
| Any Iron Man Mark, both Hulkbusters, a lent suit (`SentryLend.wornBy`, nothing in the armour slots) | Iron Man; the own name while the suit is cloaked (`SuitCloak.hides`), and until the respawn for somebody killed cloaked |
| Hulk (World Breaker, Gladiator) | Hulk |
| Titan Shifter | Attack / Armoured / Female / Beast Titan |
| Beast Boy as an animal | Beast Boy |
| Sentry suit / Void takeover or merge | Sentry / The Void |
| Ghost Rider, Shazam (and family), All Might's full power form, Fate's helmet | Ghost Rider, Shazam, All Might, Doctor Fate |
| Dino Charge suits | Red / Black / Blue / Green / Pink Ranger |
| Symbiote suit or monster form / Agent Venom armour | Venom / Agent Venom |
| Every Spider-Man suit, the black one too | Spider-Man |
| Moon Knight: Marc, Jake / Steven | Moon Knight / Mr. Knight |
| Thor's armour (3 pieces), Superman suit (2), Punisher (3), Undead (3) | Thor, Superman, The Punisher, Undead |
| Max Steel, Green Lantern, Black Panther, Blue Beetle, Nova, Flash, Captain America (both), Wolverine, Falcon, Adam Warlock, Gambit, Rogue, Gyro | the hero |
| Quirk costumes | Endeavor, Overhaul, Ingenium, Tsukuyomi, Eraser Head, Ground Zero, Uravity |
| Saiyan outfits (3 matching pieces) | Goku / Vegeta |
| Arthur's uniform | Arthur Pendragon |
| Raven's Wrath or ascension, Starfire's Radiance | Raven, Starfire |
| Silver Surfer, Cyborg, Vision (always look it; a hologram disguise gives the own name) | the hero |
| Held for now: Ant-Man suits, Asta's forms, Luffy's gears | Ant-Man, Asta, Luffy |

Not heroes: Power Armour, space suits, Star Alloy / Hero Alloy / Vibranium / Celestial gear, the gladiator set, Super Saiyan forms
without the outfit, Stands, mutations.

## Adding a suit

One `suit("id", worn-check)` line in `HeroNames` (with `leaving(...)` if it comes off over some ticks), one `projecthero.hero_name.id` line in `en_us.json`, one row here.
