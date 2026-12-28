# Old and new drawing, side by side, without the game

Draws the player at 21 moments from three sides on the processor, once with the drawing of v0.18.11 before the speed-up (`Old`, the classes of commit af0c16994) and once with the present one
(`New`), and measures the difference per picture (`Diff <dir> [names for sheet.png]`: mean difference, signed red, share of pixels off by more than 12 of 255). Compile each with the matching
`client/ironman/nano` classes in the same package and Minecraft (remapped) on the class path; run from the repository root with `-Dhalo=<nano_halo.png>`.

`Bench` (cold / rehearsed): the suit-down at 70 frames a second without a window, the faces it makes and what the render thread needs for body and HUD figure. Compile it with the matching
`client/ironman/nano` classes, Gradle's client class path behind them. It says nothing about the graphics card or the rest of the game; the one long first frame (70-80 ms) is Java loading the game's own drawing classes.
