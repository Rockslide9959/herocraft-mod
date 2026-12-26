# Phase flight (v0.18.11)

User: "Ghostfreaks Phasing in the mod is perfect, the other characters who can fly and phase should have Phasing that functions the
same". One rule, `flight/PhaseFlight`, taken from Ghostfreak's code. He uses it himself and moves exactly as before.

## The rule

- **Sideways**: every move ignores blocks.
- **Up** (Space, flying up, a jump): ignores blocks.
- **Down**: ignores blocks while Shift is held. Without Shift every floor holds, also the block edges inside rock, and touching one ends the flight as it does anywhere (double-tap Space takes off again).
- He stays upright, does not suffocate, is not shoved toward open space and has no block texture over the screen.
- **Ending inside a block**: `PhaseFlight.settle` puts him in the nearest open space (4 blocks round him, up before down), else straight up, else on the surface.
- Bedrock, dungeon walls and the like are blocks as any other: Ghostfreak passes them, so they all do.

Only for the others (`PhaseFlight.active`), because Ghostfreak must not change:

- Their keys are Shift + something, so the Shift that starts the phase does not sink them until it has been let go once.
- They never sink below the world's lowest block, and `settle` never picks a spot under it. (Ghostfreak can still sink out of the bottom of the world.)
- With the camera in a solid block smart culling is off (`VisionPhaseCullMixin`), as Vision and the Surfer already had.

Keys, costs, time limits, cooldowns, immunities, looks and sounds are each hero's own.

## Who

| Phaser | Flies while phasing | Rule |
|---|---|---|
| Ghostfreak: Phase, Ecto Rush | yes | the reference, unchanged |
| Vision: Intangibility | yes | PhaseFlight. Switching it off inside a block (or going Diamond Density) used to be refused; now it pushes him out |
| Silver Surfer: Molecular Phase | yes | PhaseFlight |
| Big Chill: Phase | yes | PhaseFlight |
| Density Manipulation: Phase | only on another power's or a suit's flight | then PhaseFlight at that flight's speed, without the 2-block height cap; on its own unchanged |
| Super Speed, Speed Force Speedster: Phase | only on another flight (a suit) | then PhaseFlight; on foot unchanged (their own level) |
| Wildvine: Root Burrow | no | unchanged (block by block, `AlienKit.passesBlock`) |
| Geokinesis: Burrow | no | unchanged (rides a burrow entity) |
| Vision's Phase Dash and Density Dive, Density's Intangible Dodge, Teleportation's Phase Jump, Shadow Step | steps and dashes | unchanged |
| Light Manipulation: Sparkling Flight | flies, does not phase | unchanged |
| Raven: Soul Self | the soul bird flies through walls, not she | unchanged |

A new flying phaser: add its check to `PhaseFlight.active` (an alien needs nothing: `AlienKit.phasing` is enough), call `settle` where
the phase ends, and add it to `FLIERS` in `PhaseFlightGameTests`.

## How

Mixins: `PhaseFlightCollideMixin` (the movement, both sides), `PhaseFlightMoveCheckMixin` (the server accepts a move that ends in a
block), `PhaseFlightPoseMixin` (upright; tracks the starting Shift every tick), client `PhaseFlightShoveMixin` and
`PhaseFlightSightMixin`. `SuperSpeedPhaseCollideMixin` and `SpeedForcePhaseCollideMixin` step aside while `active`.
