# Old and new drawing, side by side, without the game

Draws the player at 21 moments from three sides on the processor, once with the drawing of v0.18.11 before the speed-up (`Old`, the classes of commit af0c16994) and once with the present one
(`New`), and measures the difference per picture (`Diff <dir> [names for sheet.png]`: mean difference, signed red, share of pixels off by more than 12 of 255). Compile each with the matching
`client/ironman/nano` classes in the same package and Minecraft (remapped) on the class path; run from the repository root with `-Dhalo=<nano_halo.png>`.
